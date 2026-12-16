package com.eventhub.user;

import com.eventhub.user.dto.request.ChangePasswordRequest;
import com.eventhub.user.dto.request.LoginRequest;
import com.eventhub.user.dto.request.RefreshTokenRequest;
import com.eventhub.user.dto.request.RegisterRequest;
import com.eventhub.user.dto.request.UpdateProfileRequest;
import com.eventhub.user.dto.request.UpdateUserRoleRequest;
import com.eventhub.user.dto.request.UpdateUserStatusRequest;
import com.eventhub.user.entity.Role;
import com.eventhub.user.entity.User;
import com.eventhub.user.entity.UserStatus;
import com.eventhub.user.repository.RefreshTokenRepository;
import com.eventhub.user.repository.UserRepository;
import com.eventhub.user.service.JwtService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class UserServiceIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @BeforeEach
    @AfterEach
    void cleanNonAdminUsers() {
        refreshTokenRepository.deleteAll();
        userRepository.findAll().stream()
            .filter(u -> u.getRole() != Role.ADMIN)
            .forEach(userRepository::delete);
    }

    private JsonNode registerUser(String email, Role role) throws Exception {
        RegisterRequest req = new RegisterRequest(
            "Test", "User", email, "StrongPass@123", "StrongPass@123", "+1-555-0101", role
        );
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.accessToken").isNotEmpty())
            .andExpect(jsonPath("$.refreshToken").isNotEmpty())
            .andExpect(jsonPath("$.tokenType").value("Bearer"))
            .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private String ensureAdminAndGetToken() {
        User admin = userRepository.findAll().stream()
            .filter(u -> u.getRole() == Role.ADMIN && u.getStatus() == UserStatus.ACTIVE)
            .findFirst()
            .orElseGet(() -> {
                User u = new User();
                u.setFirstName("Admin");
                u.setLastName("User");
                u.setEmail("integration-admin@eventhub.local");
                u.setPassword(passwordEncoder.encode("AdminPass@123!"));
                u.setRole(Role.ADMIN);
                u.setStatus(UserStatus.ACTIVE);
                u.setEmailVerified(true);
                return userRepository.save(u);
            });
        return jwtService.generateAccessToken(admin);
    }

    @Test
    void registerLoginRefreshLogoutFlow_succeedsEndToEnd() throws Exception {
        // 1. Register CUSTOMER
        JsonNode registered = registerUser("alice@example.com", Role.CUSTOMER);
        String accessToken = registered.get("accessToken").asText();
        String refreshToken = registered.get("refreshToken").asText();
        assertEquals("CUSTOMER", registered.get("user").get("role").asText());

        // 2. Duplicate registration rejected with 409
        RegisterRequest duplicate = new RegisterRequest(
            "Alice", "Again", "alice@example.com", "StrongPass@123", "StrongPass@123", null, null
        );
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(duplicate)))
            .andExpect(status().isConflict());

        // 3. Invalid password rejected with 401
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LoginRequest("alice@example.com", "WrongPass@123"))))
            .andExpect(status().isUnauthorized());

        // 4. Valid login returns tokens
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LoginRequest("alice@example.com", "StrongPass@123"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessToken").isNotEmpty())
            .andReturn();
        String loginRefresh = objectMapper.readTree(loginResult.getResponse().getContentAsString())
            .get("refreshToken").asText();

        // 5. Access /api/auth/me with Bearer token
        mockMvc.perform(get("/api/auth/me")
                .header("Authorization", "Bearer " + accessToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value("alice@example.com"));

        // 6. Refresh token rotation
        MvcResult refreshResult = mockMvc.perform(post("/api/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new RefreshTokenRequest(loginRefresh))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.refreshToken").isNotEmpty())
            .andReturn();
        String rotatedRefresh = objectMapper.readTree(refreshResult.getResponse().getContentAsString())
            .get("refreshToken").asText();
        assertNotEquals(loginRefresh, rotatedRefresh);

        // 7. Reusing old revoked refresh token fails with 401 AND revokes active family (rotatedRefresh)
        mockMvc.perform(post("/api/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new RefreshTokenRequest(loginRefresh))))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.message", containsString("revoked")));

        mockMvc.perform(post("/api/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new RefreshTokenRequest(rotatedRefresh))))
            .andExpect(status().isUnauthorized());

        // 8. Logout revokes active refresh token
        mockMvc.perform(post("/api/auth/logout")
                .header("Authorization", "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new RefreshTokenRequest(refreshToken))))
            .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new RefreshTokenRequest(refreshToken))))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void authorizationAndPrivilegeEscalationChecks_enforcedStrictly() throws Exception {
        // Unauthenticated requests to protected routes return 401
        mockMvc.perform(get("/api/users/me"))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/users"))
            .andExpect(status().isUnauthorized());

        // Invalid JWT rejected with 401
        mockMvc.perform(get("/api/users/me")
                .header("Authorization", "Bearer invalid.jwt.token"))
            .andExpect(status().isUnauthorized());

        // Admin self-registration blocked with 403
        RegisterRequest adminSelfReg = new RegisterRequest(
            "Evil", "Admin", "evil@example.com", "StrongPass@123", "StrongPass@123", null, Role.ADMIN
        );
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(adminSelfReg)))
            .andExpect(status().isForbidden());

        // Register CUSTOMER and ORGANIZER
        JsonNode customer = registerUser("customer@example.com", Role.CUSTOMER);
        JsonNode organizer = registerUser("organizer@example.com", Role.ORGANIZER);
        String customerToken = customer.get("accessToken").asText();
        String organizerToken = organizer.get("accessToken").asText();
        String customerId = customer.get("user").get("id").asText();
        String organizerId = organizer.get("user").get("id").asText();

        // Both CUSTOMER and ORGANIZER can access their own profile
        mockMvc.perform(get("/api/users/me").header("Authorization", "Bearer " + customerToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.role").value("CUSTOMER"));
        mockMvc.perform(get("/api/users/me").header("Authorization", "Bearer " + organizerToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.role").value("ORGANIZER"));

        // Neither CUSTOMER nor ORGANIZER can view the other's profile (IDOR protection)
        mockMvc.perform(get("/api/users/" + organizerId)
                .header("Authorization", "Bearer " + customerToken))
            .andExpect(status().isForbidden());

        // Owner can view own profile by ID
        mockMvc.perform(get("/api/users/" + customerId)
                .header("Authorization", "Bearer " + customerToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(customerId));

        // Non-ADMIN cannot list users or alter status/roles
        mockMvc.perform(get("/api/users").header("Authorization", "Bearer " + customerToken))
            .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/users").header("Authorization", "Bearer " + organizerToken))
            .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/users/" + customerId + "/role")
                .header("Authorization", "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new UpdateUserRoleRequest(Role.ADMIN))))
            .andExpect(status().isForbidden());

        // ADMIN can list users, view any user, update role and status
        String adminToken = ensureAdminAndGetToken();

        mockMvc.perform(get("/api/users")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").isNumber());

        mockMvc.perform(get("/api/users/" + customerId)
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value("customer@example.com"));

        mockMvc.perform(patch("/api/users/" + customerId + "/role")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new UpdateUserRoleRequest(Role.ORGANIZER))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.role").value("ORGANIZER"));

        mockMvc.perform(patch("/api/users/" + customerId + "/status")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new UpdateUserStatusRequest(UserStatus.SUSPENDED))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("SUSPENDED"));

        // Suspended user's existing JWT is rejected immediately
        mockMvc.perform(get("/api/users/me")
                .header("Authorization", "Bearer " + customerToken))
            .andExpect(status().isUnauthorized());

        // Non-existent user ID for ADMIN returns 404
        mockMvc.perform(get("/api/users/" + UUID.randomUUID())
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isNotFound());
    }

    @Test
    void profileUpdatePasswordChangeAndDeactivation_workCorrectly() throws Exception {
        JsonNode userNode = registerUser("bob@example.com", Role.CUSTOMER);
        String token = userNode.get("accessToken").asText();

        // Update profile
        mockMvc.perform(put("/api/users/me")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new UpdateProfileRequest("Bob", "Builder", "+1-555-9999"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.firstName").value("Bob"))
            .andExpect(jsonPath("$.lastName").value("Builder"))
            .andExpect(jsonPath("$.phone").value("+1-555-9999"));

        // Change password
        mockMvc.perform(patch("/api/users/me/password")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(
                    new ChangePasswordRequest("StrongPass@123", "NewStrongPass@456", "NewStrongPass@456"))))
            .andExpect(status().isOk());

        // Old password fails; new password succeeds
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LoginRequest("bob@example.com", "StrongPass@123"))))
            .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LoginRequest("bob@example.com", "NewStrongPass@456"))))
            .andExpect(status().isOk());

        // Self-deactivation blocks subsequent logins
        mockMvc.perform(patch("/api/users/me/deactivate")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LoginRequest("bob@example.com", "NewStrongPass@456"))))
            .andExpect(status().isForbidden());
    }

    @Test
    void openApiSpecification_isPublicAndDocumentsEndpoints() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.openapi", notNullValue()))
            .andExpect(jsonPath("$.paths['/api/auth/register']").exists())
            .andExpect(jsonPath("$.paths['/api/users/me']").exists())
            .andExpect(jsonPath("$.components.securitySchemes.bearerAuth").exists());
    }
}
