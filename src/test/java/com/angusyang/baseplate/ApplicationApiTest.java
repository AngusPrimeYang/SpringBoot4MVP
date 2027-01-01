package com.angusyang.baseplate;

import com.angusyang.baseplate.platform.audit.AuditLogRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ApplicationApiTest {

    @Autowired MockMvc mockMvc;
    @Autowired AuditLogRepository auditLogs;

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"%s\",\"password\":\"%s\"}"
                                .formatted(username, password)))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
    }

    private long createApplication(String token, String title) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/applications")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"%s\",\"description\":\"demo\"}".formatted(title)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andReturn();
        Number id = JsonPath.read(result.getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }

    @Test
    void unauthenticatedRequestReturns401ProblemDetail() throws Exception {
        mockMvc.perform(get("/api/applications"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.traceId").exists());
    }

    @Test
    void loginIssuesJwtAndGrantsAccess() throws Exception {
        String token = login("user", "user123");
        mockMvc.perform(get("/api/applications").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void wrongPasswordReturns401WithoutLeakingWhichField() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"user\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("INVALID_CREDENTIALS"));
    }

    @Test
    void validationFailureReturnsProblemDetailWithErrors() throws Exception {
        String token = login("user", "user123");
        mockMvc.perform(post("/api/applications")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"\",\"description\":\"x\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[0]").exists())
                .andExpect(jsonPath("$.traceId").exists());
    }

    @Test
    void legalTransitionFlowDraftSubmittedApproved() throws Exception {
        String user = login("user", "user123");
        String admin = login("admin", "admin123");
        long id = createApplication(user, "legal-flow");

        mockMvc.perform(post("/api/applications/{id}/submit", id)
                        .header("Authorization", "Bearer " + user))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"));

        mockMvc.perform(post("/api/applications/{id}/approve", id)
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }

    @Test
    void illegalTransitionReturns409() throws Exception {
        String admin = login("admin", "admin123");
        String user = login("user", "user123");
        long id = createApplication(user, "illegal-flow");

        // DRAFT cannot be approved directly; must be SUBMITTED first.
        mockMvc.perform(post("/api/applications/{id}/approve", id)
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("INVALID_STATE_TRANSITION"));
    }

    @Test
    void userCannotApproveReturns403() throws Exception {
        String user = login("user", "user123");
        long id = createApplication(user, "forbidden-flow");
        mockMvc.perform(post("/api/applications/{id}/submit", id)
                        .header("Authorization", "Bearer " + user))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/applications/{id}/approve", id)
                        .header("Authorization", "Bearer " + user))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
    }

    @Test
    void auditedActionWritesAuditLog() throws Exception {
        String user = login("user", "user123");
        long before = auditLogs.findByAction("CREATE_APPLICATION").size();
        createApplication(user, "audit-flow");
        var logs = auditLogs.findByAction("CREATE_APPLICATION");
        assertThat(logs.size()).isEqualTo(before + 1);
        assertThat(logs.get(logs.size() - 1).getActor()).isEqualTo("user");
        assertThat(logs.get(logs.size() - 1).getSource()).isEqualTo("REST");
        assertThat(logs.get(logs.size() - 1).getResult()).isEqualTo("SUCCESS");
    }

    @Test
    void invalidSortFieldReturns400() throws Exception {
        String user = login("user", "user123");
        mockMvc.perform(get("/api/applications?sort=passwordHash")
                        .header("Authorization", "Bearer " + user))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_SORT"));
    }
}
