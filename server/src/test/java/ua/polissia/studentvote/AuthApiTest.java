package ua.polissia.studentvote;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestClockConfig.class)
class AuthApiTest extends ApiTestSupport {

    @Test
    @DisplayName("Пошта не університетського домену відхиляється")
    void foreignDomainRejected() throws Exception {
        call(post("/api/auth/email/request"), null, Map.of("email", "student@gmail.com"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DOMAIN_NOT_ALLOWED"));
    }

    @Test
    @DisplayName("Університетська пошта, якої немає в реєстрі, відхиляється")
    void unknownStudentRejected() throws Exception {
        call(post("/api/auth/email/request"), null, Map.of("email", "nobody" + D))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Некоректна адреса й порожній запит повертають 400")
    void malformedInput() throws Exception {
        call(post("/api/auth/email/request"), null, Map.of("email", "не пошта")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/auth/email/request").contentType("application/json").content("{bad json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Невірний код відхиляється, після 5 спроб — блокування")
    void wrongCodeAndAttemptLimit() throws Exception {
        JsonNode ch = read(call(post("/api/auth/email/request"), null, Map.of("email", "student2" + D)));
        String id = ch.get("challengeId").asText();
        String wrong = ch.get("demoCode").asText().equals("000000") ? "111111" : "000000";
        for (int i = 0; i < 5; i++) {
            call(post("/api/auth/email/verify"), null, Map.of("challengeId", id, "code", wrong))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("WRONG_CODE"));
        }
        call(post("/api/auth/email/verify"), null, Map.of("challengeId", id, "code", ch.get("demoCode").asText()))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    @DisplayName("Вхід через пошту видає токен, з яким доступний профіль")
    void emailLoginWorks() throws Exception {
        String token = login("student1" + D);
        call(get("/api/me"), token, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("student1" + D))
                .andExpect(jsonPath("$.activeStudent").value(true));
    }

    @Test
    @DisplayName("Дія (демо) і BankID (демо) ведуть до одного профілю студента")
    void demoProvidersMapToSameProfile() throws Exception {
        JsonNode diia = read(call(post("/api/auth/demo/DIIA_DEMO"), null, Map.of("subject", "DIIA-DEMO-0001"))
                .andExpect(status().isOk()));
        JsonNode bank = read(call(post("/api/auth/demo/BANKID_DEMO"), null, Map.of("subject", "BANKID-DEMO-0001"))
                .andExpect(status().isOk()));
        assertThat(diia.get("studentId").asLong()).isEqualTo(bank.get("studentId").asLong());
        assertThat(diia.get("demoIdentity").asBoolean()).isTrue();
    }

    @Test
    @DisplayName("Без токена — 401, студент не має доступу до адмін-панелі — 403")
    void accessControl() throws Exception {
        call(get("/api/elections"), null, null).andExpect(status().isUnauthorized());
        call(get("/api/elections"), "fake-token", null).andExpect(status().isUnauthorized());
        String token = login("student3" + D);
        call(post("/api/admin/elections"), token, Map.of("title", "x")).andExpect(status().isForbidden());
        call(get("/api/commission/audit"), token, null).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Після виходу токен більше не діє")
    void logoutInvalidatesToken() throws Exception {
        String token = login("student3" + D);
        call(post("/api/auth/logout"), token, null).andExpect(status().isOk());
        call(get("/api/me"), token, null).andExpect(status().isUnauthorized());
    }
}
