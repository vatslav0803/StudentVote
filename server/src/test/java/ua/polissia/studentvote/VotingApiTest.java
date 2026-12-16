package ua.polissia.studentvote;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestClockConfig.class)
class VotingApiTest extends ApiTestSupport {

    @Autowired JdbcTemplate jdbc;

    @Test
    @DisplayName("Повний сценарій захисту: створення → голос → повторний голос відхилено → завершення → результати")
    void fullElectionScenario() throws Exception {
        String admin = login("admin" + D);
        long[] e = prepareElection(admin, List.of("student1" + D, "student2" + D, "student3" + D));
        String s1 = login("student1" + D), s2 = login("student2" + D), s3 = login("student3" + D);

        vote(s1, e[0], e[1]).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NOT_STARTED"));
        clock.advance(Duration.ofHours(2)); // голосування почалося

        JsonNode receipt = read(vote(s1, e[0], e[1]).andExpect(status().isOk()));
        vote(s1, e[0], e[2]).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ALREADY_VOTED"));
        vote(s2, e[0], e[2]).andExpect(status().isOk());
        vote(s3, e[0], e[2]).andExpect(status().isOk());

        call(get("/api/elections/" + e[0] + "/results"), s1, null).andExpect(status().isConflict());
        call(post("/api/admin/elections/" + e[0] + "/close"), admin, null).andExpect(status().isOk());
        call(get("/api/elections/" + e[0] + "/results"), s1, null)
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NOT_PUBLISHED"));
        vote(s1, e[0], e[1]).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("FINISHED"));

        call(post("/api/admin/elections/" + e[0] + "/publish"), admin, null).andExpect(status().isOk());
        JsonNode r = read(call(get("/api/elections/" + e[0] + "/results"), s1, null).andExpect(status().isOk()));
        assertThat(r.get("ballotsCount").asLong()).isEqualTo(3);
        assertThat(r.get("participated").asLong()).isEqualTo(3);
        assertThat(r.get("integrityOk").asBoolean()).isTrue();
        assertThat(r.get("candidates").get(0).get("fullName").asText()).isEqualTo("Кандидат Б");
        assertThat(r.get("candidates").get(0).get("votes").asLong()).isEqualTo(2);
        assertThat(r.get("candidates").get(0).get("winner").asBoolean()).isTrue();
        assertThat(r.get("turnoutPercent").asDouble()).isEqualTo(100.0);

        // квитанція підтверджує врахування, але не розкриває кандидата
        JsonNode check = read(call(post("/api/ballots/verify"), s1, Map.of("receipt", receipt.get("receipt").asText())));
        assertThat(check.get("counted").asBoolean()).isTrue();
        assertThat(check.toString()).doesNotContain("Кандидат");
        assertThat(read(call(post("/api/ballots/verify"), s1, Map.of("receipt", "AAAA-BBBB-CCCC"))).get("counted").asBoolean()).isFalse();

        String csv = call(get("/api/elections/" + e[0] + "/protocol.csv"), admin, null)
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(csv).contains("\"Кандидат Б\";2");
        byte[] pdf = call(get("/api/elections/" + e[0] + "/protocol.pdf"), admin, null)
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        assertThat(new String(pdf, 0, 4)).isEqualTo("%PDF");
    }

    @Test
    @DisplayName("Студент поза реєстром виборців не може проголосувати")
    void notInRegistry() throws Exception {
        String admin = login("admin" + D);
        long[] e = prepareElection(admin, List.of("student1" + D));
        clock.advance(Duration.ofHours(2));
        vote(login("student2" + D), e[0], e[1]).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_IN_REGISTRY"));
    }

    @Test
    @DisplayName("Відрахованого студента не можна додати до реєстру, і він не голосує")
    void inactiveStudentCannotVote() throws Exception {
        String admin = login("admin" + D);
        long[] e = prepareElection(admin, List.of("student1" + D, "student7" + D));
        JsonNode reg = read(call(get("/api/admin/elections/" + e[0] + "/registry"), admin, null));
        assertThat(reg.get("emails").toString()).doesNotContain("student7");
    }

    @Test
    @DisplayName("Не можна проголосувати за кандидата з іншого голосування")
    void foreignCandidateRejected() throws Exception {
        String admin = login("admin" + D);
        long[] a = prepareElection(admin, List.of("student1" + D));
        long[] b = prepareElection(admin, List.of("student1" + D));
        clock.advance(Duration.ofHours(2));
        vote(login("student1" + D), a[0], b[1]).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_CANDIDATE"));
    }

    @Test
    @DisplayName("10 одночасних запитів одного студента — враховано рівно один голос")
    void concurrentDoubleVote() throws Exception {
        String admin = login("admin" + D);
        long[] e = prepareElection(admin, List.of("student3" + D));
        clock.advance(Duration.ofHours(2));
        String token = login("student3" + D);
        ExecutorService pool = Executors.newFixedThreadPool(10);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            results.add(pool.submit(() -> {
                start.await();
                return vote(token, e[0], e[1]).andReturn().getResponse().getStatus();
            }));
        }
        start.countDown();
        int ok = 0;
        for (Future<Integer> f : results) if (f.get(30, TimeUnit.SECONDS) == 200) ok++;
        pool.shutdown();
        assertThat(ok).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from ballots where election_id = ?", Long.class, e[0])).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from participations where election_id = ?", Long.class, e[0])).isEqualTo(1);
    }

    @Test
    @DisplayName("Таємність: таблиця бюлетенів не містить ідентифікатора студента чи часу голосування")
    void ballotTableHasNoVoterLink() {
        List<String> columns = jdbc.queryForList(
                "select lower(column_name) from information_schema.columns where lower(table_name) = 'ballots'", String.class);
        assertThat(columns).containsExactlyInAnyOrder("id", "election_id", "candidate_id", "receipt_hash");
    }

    @Test
    @DisplayName("Особистий кабінет показує участь, але не вибір")
    void historyWithoutChoice() throws Exception {
        String admin = login("admin" + D);
        long[] e = prepareElection(admin, List.of("student2" + D));
        clock.advance(Duration.ofHours(2));
        String s2 = login("student2" + D);
        vote(s2, e[0], e[1]).andExpect(status().isOk());
        String me = call(get("/api/me"), s2, null).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(me).contains(String.valueOf(e[0])).doesNotContain("Кандидат А").doesNotContain("candidateId");
    }

    @Test
    @DisplayName("Не можна змінювати голосування після початку; не можна відкрити без кандидатів")
    void adminValidation() throws Exception {
        String admin = login("admin" + D);
        long id = read(call(post("/api/admin/elections"), admin, Map.of("title", "Порожнє",
                "startsAt", clock.instant().plusSeconds(3600).toString(), "endsAt", clock.instant().plusSeconds(7200).toString())))
                .get("id").asLong();
        call(post("/api/admin/elections/" + id + "/open"), admin, null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("NOT_ENOUGH_CANDIDATES"));
        call(post("/api/admin/elections"), admin, Map.of("title", "Дати навпаки",
                "startsAt", clock.instant().plusSeconds(7200).toString(), "endsAt", clock.instant().plusSeconds(3600).toString()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("BAD_DATES"));

        long[] e = prepareElection(admin, List.of("student1" + D));
        clock.advance(Duration.ofHours(2));
        call(post("/api/admin/elections/" + e[0] + "/candidates"), admin, Map.of("fullName", "Пізній кандидат"))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Журнал аудиту: ланцюжок цілий, підробка запису виявляється")
    void auditChainDetectsTampering() throws Exception {
        String admin = login("admin" + D);
        prepareElection(admin, List.of("student1" + D));
        String commission = login("komisiya" + D);
        call(get("/api/commission/audit/verify"), commission, null).andExpect(jsonPath("$.intact").value(true));
        String log = call(get("/api/commission/audit"), commission, null).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(log).contains("ELECTION_CREATE").doesNotContain("candidateId\":");

        Long id = jdbc.queryForObject("select min(id) from audit_log where action = 'ELECTION_CREATE'", Long.class);
        jdbc.update("update audit_log set details = 'підроблено' where id = ?", id);
        call(get("/api/commission/audit/verify"), commission, null).andExpect(jsonPath("$.intact").value(false));
        jdbc.update("delete from audit_log"); // відновлюємо стан для інших тестів
    }
}
