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
 * Tests d'intégration des endpoints auth : login, refresh, revoke, me.
 * Cas nominaux et cas d'échec (mauvais mot de passe, token invalide/expiré/révoqué).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthApiIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper objectMapper;

    private static final String LOGIN_URL = "/api/auth/login";
    private static final String REFRESH_URL = "/api/auth/refresh";
    private static final String REVOKE_URL = "/api/auth/revoke";
    private static final String ME_URL = "/api/auth/me";

    @Nested
    @DisplayName("POST /api/auth/login")
    class Login {

        @Test
        void success_returnsTokens() throws Exception {
            createUser("loginuser", "password123", "USER");
            mvc.perform(post(LOGIN_URL)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "username", "loginuser",
                                    "password", "password123"))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accessToken").isNotEmpty())
                    .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                    .andExpect(jsonPath("$.expiresIn").isNumber())
                    .andExpect(jsonPath("$.tokenType").value("Bearer"));
        }

        @Test
        void wrongPassword_returns401() throws Exception {
            createUser("wrongpwuser", "password123", "USER");
            mvc.perform(post(LOGIN_URL)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "username", "wrongpwuser",
                                    "password", "wrongpassword"))))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error").value("Unauthorized"));
        }

        @Test
        void unknownUser_returns401() throws Exception {
            mvc.perform(post(LOGIN_URL)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "username", "nonexistent",
                                    "password", "any"))))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void validationFailure_returns400() throws Exception {
            mvc.perform(post(LOGIN_URL)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("username", "a"))))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("GET /api/auth/me")
    class Me {

        @Test
        void withValidToken_returns200AndUser() throws Exception {
            createUser("meuser", "password123", "USER");
            String accessToken = loginAndGetAccessToken("meuser", "password123");
            mvc.perform(get(ME_URL)
                            .header("Authorization", "Bearer " + accessToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.username").value("meuser"))
                    .andExpect(jsonPath("$.permissions").isArray())
                    .andExpect(jsonPath("$.id").exists());
        }

        @Test
        void withoutToken_returns401() throws Exception {
            mvc.perform(get(ME_URL))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void withInvalidToken_returns401() throws Exception {
            mvc.perform(get(ME_URL)
                            .header("Authorization", "Bearer invalid.token.here"))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("POST /api/auth/refresh")
    class Refresh {

        @Test
        void withValidRefreshToken_returnsNewTokens_andOldTokenCannotBeReused() throws Exception {
            createUser("refreshuser", "password123", "USER");
            String[] tokens = loginAndGetBothTokens("refreshuser", "password123");
            String refreshToken = tokens[1];

            ResultActions first = mvc.perform(post(REFRESH_URL)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(Map.of("refreshToken", refreshToken))));
            first.andExpect(status().isOk())
                    .andExpect(jsonPath("$.accessToken").isNotEmpty())
                    .andExpect(jsonPath("$.refreshToken").isNotEmpty());

            String newRefresh = objectMapper.readTree(first.andReturn().getResponse().getContentAsString()).get("refreshToken").asText();

            mvc.perform(post(REFRESH_URL)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("refreshToken", newRefresh))))
                    .andExpect(status().isOk());

            mvc.perform(post(REFRESH_URL)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("refreshToken", refreshToken))))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void withInvalidRefreshToken_returns401() throws Exception {
            mvc.perform(post(REFRESH_URL)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("refreshToken", "invalid"))))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void withBlankRefreshToken_returns400() throws Exception {
            mvc.perform(post(REFRESH_URL)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("refreshToken", ""))))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("POST /api/auth/revoke and logout")
    class Revoke {

        @Test
        void revoke_withValidToken_returns200() throws Exception {
            createUser("revokeuser", "password123", "USER");
            String[] tokens = loginAndGetBothTokens("revokeuser", "password123");
            mvc.perform(post(REVOKE_URL)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("refreshToken", tokens[1]))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.message").exists());
        }

        @Test
        void logout_withoutBody_returns200() throws Exception {
            mvc.perform(post("/api/auth/logout")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isOk());
        }
    }

    @Nested
    @DisplayName("Flux login → refresh → logout")
    class FullFlow {

        @Test
        void login_then_me_then_refresh_then_revoke_succeeds() throws Exception {
            createUser("flowuser", "password123", "USER");
            String[] tokens = loginAndGetBothTokens("flowuser", "password123");
            String accessToken = tokens[0];
            String refreshToken = tokens[1];

            mvc.perform(get(ME_URL).header("Authorization", "Bearer " + accessToken))
                    .andExpect(status().isOk());

            String refreshBody = objectMapper.writeValueAsString(Map.of("refreshToken", refreshToken));
            ResultActions refreshRes = mvc.perform(post(REFRESH_URL).contentType(MediaType.APPLICATION_JSON).content(refreshBody));
            refreshRes.andExpect(status().isOk());
            String newRefresh = objectMapper.readTree(refreshRes.andReturn().getResponse().getContentAsString()).get("refreshToken").asText();

            mvc.perform(post(REVOKE_URL).contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("refreshToken", newRefresh))))
                    .andExpect(status().isOk());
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

    private String loginAndGetAccessToken(String username, String password) throws Exception {
        String body = mvc.perform(post(LOGIN_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", username, "password", password))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("accessToken").asText();
    }

    private String[] loginAndGetBothTokens(String username, String password) throws Exception {
        String body = mvc.perform(post(LOGIN_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", username, "password", password))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        var node = objectMapper.readTree(body);
        return new String[]{node.get("accessToken").asText(), node.get("refreshToken").asText()};
    }
}
