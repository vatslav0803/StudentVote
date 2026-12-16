package ua.polissia.studentvote;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Спільні методи для інтеграційних тестів API. */
public abstract class ApiTestSupport {
    protected static final String D = "@polissiauniver.edu.ua";

    @Autowired protected MockMvc mvc;
    @Autowired protected ObjectMapper json;
    @Autowired protected MutableClock clock;

    protected String body(Object o) throws Exception {
        return json.writeValueAsString(o);
    }

    protected JsonNode read(ResultActions r) throws Exception {
        return json.readTree(r.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
    }

    protected ResultActions call(MockHttpServletRequestBuilder req, String token, Object payload) throws Exception {
        if (token != null) req.header("Authorization", "Bearer " + token);
        if (payload != null) req.contentType(MediaType.APPLICATION_JSON).content(body(payload));
        return mvc.perform(req);
    }

    /** Повний вхід через пошту: запит коду (у демо-режимі код повертається у відповіді) і підтвердження. */
    protected String login(String email) throws Exception {
        JsonNode ch = read(call(post("/api/auth/email/request"), null, Map.of("email", email)).andExpect(status().isOk()));
        JsonNode res = read(call(post("/api/auth/email/verify"), null,
                Map.of("challengeId", ch.get("challengeId").asText(), "code", ch.get("demoCode").asText()))
                .andExpect(status().isOk()));
        return res.get("token").asText();
    }

    /** Створює й оприлюднює голосування, що почнеться через годину. Повертає [electionId, cand1, cand2]. */
    protected long[] prepareElection(String admin, List<String> voterEmails) throws Exception {
        Instant start = clock.instant().plus(Duration.ofHours(1));
        long id = read(call(post("/api/admin/elections"), admin, Map.of("title", "Тестові вибори " + System.nanoTime(),
                "description", "опис", "startsAt", start.toString(), "endsAt", start.plus(Duration.ofDays(1)).toString()))
                .andExpect(status().isOk())).get("id").asLong();
        long c1 = read(call(post("/api/admin/elections/" + id + "/candidates"), admin,
                Map.of("fullName", "Кандидат А", "program", "Програма А")).andExpect(status().isOk())).get("id").asLong();
        long c2 = read(call(post("/api/admin/elections/" + id + "/candidates"), admin,
                Map.of("fullName", "Кандидат Б", "program", "Програма Б")).andExpect(status().isOk())).get("id").asLong();
        call(post("/api/admin/elections/" + id + "/registry"), admin, Map.of("emails", voterEmails, "allActiveStudents", false))
                .andExpect(status().isOk());
        call(post("/api/admin/elections/" + id + "/open"), admin, null).andExpect(status().isOk());
        return new long[]{id, c1, c2};
    }

    protected ResultActions vote(String token, long electionId, long candidateId) throws Exception {
        return call(post("/api/elections/" + electionId + "/vote"), token, Map.of("candidateId", candidateId));
    }
}
