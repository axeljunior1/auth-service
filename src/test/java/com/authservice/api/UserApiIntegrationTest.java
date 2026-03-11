package com.authservice.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Tests d'intégration des endpoints users : permissions, cas d'échec.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UserApiIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper objectMapper;

    @Nested
    @DisplayName("GET /api/users (liste)")
    class ListUsers {

        @Test
        void withoutAuth_returns401() throws Exception {
            mvc.perform(get("/api/users"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void withUserReadPermission_returns200() throws Exception {
            createUser("listuser", "password123", "USER");
            String token = loginAndGetAccessToken("listuser", "password123");
            mvc.perform(get("/api/users")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content").isArray())
                    .andExpect(jsonPath("$.totalElements").isNumber());
        }
    }

    @Nested
    @DisplayName("GET /api/users/{id}")
    class GetById {

        @Test
        void withoutAuth_returns401() throws Exception {
            mvc.perform(get("/api/users/" + java.util.UUID.randomUUID()))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void withValidIdAndPermission_returns200() throws Exception {
            createUser("getbyiduser", "password123", "USER");
            String token = loginAndGetAccessToken("getbyiduser", "password123");
            String userId = getCurrentUserId(token);
            mvc.perform(get("/api/users/" + userId)
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.username").value("getbyiduser"));
        }

        @Test
        void withUnknownId_returns404() throws Exception {
            createUser("get404user", "password123", "USER");
            String token = loginAndGetAccessToken("get404user", "password123");
            mvc.perform(get("/api/users/00000000-0000-0000-0000-000000000000")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("PUT /api/users/{id} (permission user:write)")
    class UpdateUser {

        @Test
        void withUserRole_onlyRead_returns403() throws Exception {
            createUser("put403user", "password123", "USER");
            String token = loginAndGetAccessToken("put403user", "password123");
            String userId = getCurrentUserId(token);
            mvc.perform(put("/api/users/" + userId)
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("email", "new@example.com"))))
                    .andExpect(status().isForbidden());
        }

        @Test
        void withAdminRole_returns200() throws Exception {
            createUser("adminwriter", "password123", "ADMIN");
            String token = loginAndGetAccessToken("adminwriter", "password123");
            String userId = getCurrentUserId(token);
            mvc.perform(put("/api/users/" + userId)
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("email", "admin@example.com"))))
                    .andExpect(status().isOk());
        }
    }

    @Nested
    @DisplayName("POST /api/users (création, public)")
    class CreateUser {

        @Test
        void validRequest_returns201() throws Exception {
            String username = "createuser-" + System.currentTimeMillis();
            mvc.perform(post("/api/users")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "username", username,
                                    "password", "password123",
                                    "roles", List.of("USER")))))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.username").value(username))
                    .andExpect(jsonPath("$.password").doesNotExist());
        }

        @Test
        void duplicateUsername_returns409() throws Exception {
            createUser("dupuser", "password123", "USER");
            mvc.perform(post("/api/users")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "username", "dupuser",
                                    "password", "other123",
                                    "roles", List.of("USER")))))
                    .andExpect(status().isConflict());
        }
    }

    @Nested
    @DisplayName("Login avec compte désactivé")
    class DisabledAccount {

        @Test
        void afterDisablingUser_loginReturns403() throws Exception {
            String targetId = createUserAndGetId("tobedisabled", "password123", "USER");
            createUser("adminfordisable", "password123", "ADMIN");
            String adminToken = loginAndGetAccessToken("adminfordisable", "password123");

            mvc.perform(put("/api/users/" + targetId)
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("enabled", false))))
                    .andExpect(status().isOk());

            mvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "username", "tobedisabled",
                                    "password", "password123"))))
                    .andExpect(status().isForbidden());
        }
    }

    private void createUser(String username, String password, String role) throws Exception {
        mvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", username,
                                "password", password,
                                "roles", List.of(role)))))
                .andExpect(status().isCreated());
    }

    private String createUserAndGetId(String username, String password, String role) throws Exception {
        ResultActions res = mvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", username,
                                "password", password,
                                "roles", List.of(role)))))
                .andExpect(status().isCreated());
        return objectMapper.readTree(res.andReturn().getResponse().getContentAsString()).get("id").asText();
    }

    private String loginAndGetAccessToken(String username, String password) throws Exception {
        ResultActions res = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", username, "password", password))))
                .andExpect(status().isOk());
        return objectMapper.readTree(res.andReturn().getResponse().getContentAsString()).get("accessToken").asText();
    }

    private String getCurrentUserId(String accessToken) throws Exception {
        ResultActions res = mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk());
        return objectMapper.readTree(res.andReturn().getResponse().getContentAsString()).get("id").asText();
    }
}
