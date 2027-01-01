package com.angusyang.baseplate;

import com.angusyang.baseplate.auth.ApiToken;
import com.angusyang.baseplate.auth.ApiTokenRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class PersonalAccessTokenApiTest {

    @Autowired MockMvc mockMvc;
    @Autowired ApiTokenRepository apiTokens;

    /**
     * Test-only endpoint with no PAT scope declared anywhere. It stands in
     * for a future endpoint whose author forgets to declare PAT access:
     * PATs must be denied by default, JWTs unaffected.
     */
    @RestController
    static class ScopeProbeController {
        @GetMapping("/api/test-scope-probe")
        Map<String, String> probe() {
            return Map.of("status", "ok");
        }
    }

    @TestConfiguration
    static class ProbeConfig {
        @Bean
        ScopeProbeController scopeProbeController() {
            return new ScopeProbeController();
        }
    }

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"%s\",\"password\":\"%s\"}"
                                .formatted(username, password)))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
    }

    private record IssuedPat(long id, String plaintext) {}

    private IssuedPat createPat(String jwt, String scopesJson) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/tokens")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"test-token\",\"scopes\":%s}".formatted(scopesJson)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").value(
                        org.hamcrest.Matchers.startsWith("bp_pat_")))
                .andReturn();
        String body = result.getResponse().getContentAsString();
        Number id = JsonPath.read(body, "$.id");
        return new IssuedPat(id.longValue(), JsonPath.read(body, "$.token"));
    }

    @Test
    void readPatCanListApplications() throws Exception {
        String jwt = login("user", "user123");
        IssuedPat pat = createPat(jwt, "[\"applications:read\"]");
        mockMvc.perform(get("/api/applications")
                        .header("Authorization", "Bearer " + pat.plaintext()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void readPatCannotCreateApplication() throws Exception {
        String jwt = login("user", "user123");
        IssuedPat pat = createPat(jwt, "[\"applications:read\"]");
        mockMvc.perform(post("/api/applications")
                        .header("Authorization", "Bearer " + pat.plaintext())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"pat-write-attempt\",\"description\":\"x\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
    }

    @Test
    void writePatCanCreateButNotList() throws Exception {
        String jwt = login("user", "user123");
        IssuedPat pat = createPat(jwt, "[\"applications:write\"]");
        mockMvc.perform(post("/api/applications")
                        .header("Authorization", "Bearer " + pat.plaintext())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"pat-created\",\"description\":\"x\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.owner").value("user"));
        // Write scope does not imply read scope.
        mockMvc.perform(get("/api/applications")
                        .header("Authorization", "Bearer " + pat.plaintext()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
    }

    @Test
    void revokedPatReturns401() throws Exception {
        String jwt = login("user", "user123");
        IssuedPat pat = createPat(jwt, "[\"applications:read\"]");
        mockMvc.perform(delete("/api/auth/tokens/{id}", pat.id())
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/applications")
                        .header("Authorization", "Bearer " + pat.plaintext()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.traceId").exists());
    }

    @Test
    void patCannotManageTokens() throws Exception {
        String jwt = login("user", "user123");
        IssuedPat pat = createPat(jwt,
                "[\"applications:read\",\"applications:write\"]");
        mockMvc.perform(post("/api/auth/tokens")
                        .header("Authorization", "Bearer " + pat.plaintext())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"nested\",\"scopes\":[\"applications:read\"]}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
        mockMvc.perform(get("/api/auth/tokens")
                        .header("Authorization", "Bearer " + pat.plaintext()))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/auth/tokens/{id}", pat.id())
                        .header("Authorization", "Bearer " + pat.plaintext()))
                .andExpect(status().isForbidden());
    }

    @Test
    void listTokensExposesNeitherPlaintextNorHash() throws Exception {
        String jwt = login("user", "user123");
        IssuedPat pat = createPat(jwt, "[\"applications:read\"]");
        MvcResult result = mockMvc.perform(get("/api/auth/tokens")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == %d)].status".formatted(pat.id()))
                        .value("ACTIVE"))
                .andReturn();
        String body = result.getResponse().getContentAsString();
        String hash = apiTokens.findById(pat.id()).orElseThrow().getTokenHash();
        assertThat(body).doesNotContain(pat.plaintext());
        assertThat(body).doesNotContain(hash);
        assertThat(body).doesNotContain("tokenHash");
    }

    @Test
    void expiredPatReturns401() throws Exception {
        String jwt = login("user", "user123");
        IssuedPat pat = createPat(jwt, "[\"applications:read\"]");
        ApiToken token = apiTokens.findById(pat.id()).orElseThrow();
        token.setExpiresAt(Instant.now().minusSeconds(60));
        apiTokens.save(token);
        mockMvc.perform(get("/api/applications")
                        .header("Authorization", "Bearer " + pat.plaintext()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("UNAUTHENTICATED"));
    }

    @Test
    void unknownPatReturns401() throws Exception {
        mockMvc.perform(get("/api/applications")
                        .header("Authorization", "Bearer bp_pat_not-a-real-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.traceId").exists());
    }

    @Test
    void adminPatHasNoAdminPowersAndSeesOnlyOwnData() throws Exception {
        String userJwt = login("user", "user123");
        String adminJwt = login("admin", "admin123");
        // User creates and submits an application.
        MvcResult created = mockMvc.perform(post("/api/applications")
                        .header("Authorization", "Bearer " + userJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"admin-pat-isolation\",\"description\":\"x\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        Number appId = JsonPath.read(created.getResponse().getContentAsString(), "$.id");
        mockMvc.perform(post("/api/applications/{id}/submit", appId.longValue())
                        .header("Authorization", "Bearer " + userJwt))
                .andExpect(status().isOk());

        IssuedPat adminPat = createPat(adminJwt,
                "[\"applications:read\",\"applications:write\"]");
        // No ROLE_ADMIN: approve is forbidden even though the owner is admin.
        mockMvc.perform(post("/api/applications/{id}/approve", appId.longValue())
                        .header("Authorization", "Bearer " + adminPat.plaintext()))
                .andExpect(status().isForbidden());
        // Ownership still applies: admin's PAT lists only admin's own items.
        MvcResult list = mockMvc.perform(get("/api/applications?size=100")
                        .header("Authorization", "Bearer " + adminPat.plaintext()))
                .andExpect(status().isOk())
                .andReturn();
        List<String> titles = JsonPath.read(
                list.getResponse().getContentAsString(), "$.content[*].title");
        assertThat(titles).doesNotContain("admin-pat-isolation");
    }

    @Test
    void patDeniedByDefaultOnUndeclaredEndpoint() throws Exception {
        String jwt = login("user", "user123");
        IssuedPat pat = createPat(jwt,
                "[\"applications:read\",\"applications:write\"]");
        // No scope declared for this endpoint: even a read+write PAT is denied.
        mockMvc.perform(get("/api/test-scope-probe")
                        .header("Authorization", "Bearer " + pat.plaintext()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
        // JWT behavior is unchanged.
        mockMvc.perform(get("/api/test-scope-probe")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));
        // And unauthenticated is still 401, not 403.
        mockMvc.perform(get("/api/test-scope-probe"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void invalidScopeReturns400() throws Exception {
        String jwt = login("user", "user123");
        mockMvc.perform(post("/api/auth/tokens")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"bad\",\"scopes\":[\"applications:delete\"]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"));
    }

    @Test
    void revokingAnotherUsersTokenReturns404() throws Exception {
        String userJwt = login("user", "user123");
        String adminJwt = login("admin", "admin123");
        IssuedPat pat = createPat(userJwt, "[\"applications:read\"]");
        mockMvc.perform(delete("/api/auth/tokens/{id}", pat.id())
                        .header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("NOT_FOUND"));
    }
}
