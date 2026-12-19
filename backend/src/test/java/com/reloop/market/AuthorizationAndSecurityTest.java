package com.reloop.market;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.reloop.market.entity.User;
import com.reloop.market.entity.enums.Role;
import com.reloop.market.repository.UserRepository;
import com.reloop.market.support.TestDataHelper;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthorizationAndSecurityTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestDataHelper testDataHelper;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    private TestDataHelper.UserWithToken orgA;
    private TestDataHelper.UserWithToken orgB;
    private TestDataHelper.UserWithToken verifier;

    @BeforeEach
    void setup() {
        testDataHelper.resetDatabase();
        orgA = testDataHelper.createUser("Org A Owner", "orga@reloop.local", Role.ORGANIZATION, "Org A");
        orgB = testDataHelper.createUser("Org B Partner", "orgb@reloop.local", Role.ORGANIZATION, "Org B");
        verifier = testDataHelper.createUser("Network Verifier", "verifier@reloop.local", Role.VERIFIER, "ReLoop Assurance");
    }

    private SecretKey signingKey() {
        try {
            byte[] decoded = Decoders.BASE64.decode(jwtSecret);
            return Keys.hmacShaKeyFor(decoded.length >= 32 ? decoded : jwtSecret.getBytes(StandardCharsets.UTF_8));
        } catch (RuntimeException ex) {
            return Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
        }
    }

    @Test
    void registerLoginWrongPasswordAndDuplicateEmailFlow() throws Exception {
        // 1. Register new ORGANIZATION without specifying role
        String regJson = """
            {
              "organizationName": "Circular Metals Co.",
              "businessType": "Fabricator",
              "serviceArea": "West Zone",
              "email": "NewOrg@ReLoop.local",
              "password": "StrongPassword123!"
            }
            """;
        MvcResult regRes = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(regJson))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.user.role").value("ORGANIZATION"))
            .andExpect(jsonPath("$.user.email").value("neworg@reloop.local"))
            .andExpect(jsonPath("$.businessProfile.organizationName").value("Circular Metals Co."))
            .andExpect(jsonPath("$.businessProfile.verificationStatus").value("PENDING"))
            .andReturn();

        String regToken = objectMapper.readTree(regRes.getResponse().getContentAsString()).get("token").asText();
        Claims claims = Jwts.parser().verifyWith(signingKey()).build().parseSignedClaims(regToken).getPayload();
        assertEquals("ORGANIZATION", claims.get("role", String.class));
        assertNotNull(claims.get("orgId"));

        // 2. Duplicate email registration returns 409 Conflict
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(regJson))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.message", containsString("already exists")));

        // 3. Newly registered org logs in successfully -> 200
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"neworg@reloop.local\", \"password\": \"StrongPassword123!\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.user.role").value("ORGANIZATION"))
            .andExpect(jsonPath("$.token").isNotEmpty());

        // 4. Verifier logs in successfully -> 200 with VERIFIER claim
        MvcResult verLogin = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"verifier@reloop.local\", \"password\": \"TestPass123!\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.user.role").value("VERIFIER"))
            .andReturn();
        String verToken = objectMapper.readTree(verLogin.getResponse().getContentAsString()).get("token").asText();
        Claims verClaims = Jwts.parser().verifyWith(signingKey()).build().parseSignedClaims(verToken).getPayload();
        assertEquals("VERIFIER", verClaims.get("role", String.class));

        // 5. Wrong password returns 401 with exact message "Invalid email or password" (not "Bad credentials")
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"neworg@reloop.local\", \"password\": \"WrongPassword!\"}"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.message").value("Invalid email or password"));

        // 6. Unknown email also returns 401 with "Invalid email or password"
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"nobody@reloop.local\", \"password\": \"TestPass123!\"}"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    @Test
    void unauthenticatedAndExpiredTokensReturn401() throws Exception {
        mockMvc.perform(get("/api/material-listings"))
            .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/reports/circularity"))
            .andExpect(status().isUnauthorized());

        String expiredJwt = Jwts.builder()
            .subject(orgA.user().getEmail())
            .issuedAt(new Date(System.currentTimeMillis() - 120_000))
            .expiration(new Date(System.currentTimeMillis() - 60_000))
            .signWith(signingKey(), Jwts.SIG.HS256)
            .compact();

        mockMvc.perform(get("/api/auth/me")
                .header("Authorization", "Bearer " + expiredJwt))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void roleAndCrossOrganizationChecksReturn403() throws Exception {
        // Self-registration as VERIFIER blocked -> 403
        String verifierReg = """
            {
              "name": "Fake Verifier",
              "email": "fake.ver@reloop.local",
              "password": "Password123!",
              "role": "VERIFIER",
              "organizationName": "Fake",
              "businessType": "Audit",
              "serviceArea": "Metro"
            }
            """;
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(verifierReg))
            .andExpect(status().isForbidden());

        // VERIFIER cannot create material listings (only ORGANIZATION can) -> 403
        String listingJson = """
            {
              "title": "Test Pallets",
              "category": "WOOD",
              "description": "Clean pallets",
              "composition": "Pine",
              "quantity": 10,
              "unit": "PALLETS",
              "conditionGrade": "GOOD",
              "location": "Dock 1",
              "pickupTerms": "Mon-Fri",
              "pickupWindowStart": "2026-12-20T09:00:00",
              "pickupWindowEnd": "2026-12-28T17:00:00"
            }
            """;
        mockMvc.perform(post("/api/material-listings")
                .header("Authorization", "Bearer " + verifier.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(listingJson))
            .andExpect(status().isForbidden());

        // Org B cannot edit Org A's listing -> 403
        MvcResult created = mockMvc.perform(post("/api/material-listings")
                .header("Authorization", "Bearer " + orgA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(listingJson))
            .andExpect(status().isCreated())
            .andReturn();
        long listingId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(put("/api/material-listings/{id}", listingId)
                .header("Authorization", "Bearer " + orgB.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(listingJson))
            .andExpect(status().isForbidden());

        // Organization cannot access verifier-only endpoints -> 403
        mockMvc.perform(get("/api/verifier/flags")
                .header("Authorization", "Bearer " + orgA.token()))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/verifier/disputes")
                .header("Authorization", "Bearer " + orgA.token()))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/verifier/profiles/pending")
                .header("Authorization", "Bearer " + orgA.token()))
            .andExpect(status().isForbidden());

        // Spoofed PNG upload must be rejected (400)
        MockMultipartFile fakePng = new MockMultipartFile(
            "files", "spoof.png", "image/png", "not-actually-a-png".getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/api/material-listings/{id}/images", listingId)
                .file(fakePng)
                .header("Authorization", "Bearer " + orgA.token()))
            .andExpect(status().isBadRequest());
    }

    @Test
    void passwordIsHashedWithBCryptMatchesSeedHashAndNeverReturnedInApi() throws Exception {
        User persisted = userRepository.findById(orgA.user().getId()).orElseThrow();
        assertNotEquals("TestPass123!", persisted.getPasswordHash());
        assertTrue(persisted.getPasswordHash().startsWith("$2"));
        assertTrue(passwordEncoder.matches("DemoPass123!", "$2a$10$Gz27lU2.eksAsuPz/2ID4.Dx0DNWSDJpkLvHd92bRke7N8EAs9Tja"),
            "Seed BCrypt hash must verify DemoPass123!");

        MvcResult meRes = mockMvc.perform(get("/api/auth/me")
                .header("Authorization", "Bearer " + orgA.token()))
            .andExpect(status().isOk())
            .andReturn();
        String body = meRes.getResponse().getContentAsString();
        assertFalse(body.contains("passwordHash"));
        assertFalse(body.contains("TestPass123!"));
    }

    @Test
    void verifierAndOrganizationCanUpdateEmailAndPassword() throws Exception {
        String payload = """
            {
              "currentPassword": "TestPass123!",
              "newEmail": "lead.verifier@reloop.local",
              "newPassword": "NewVerifierPass123!"
            }
            """;

        // Unauthenticated call -> 401
        mockMvc.perform(put("/api/auth/credentials")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isUnauthorized());

        // Wrong current password -> 400 with clear message
        mockMvc.perform(put("/api/auth/credentials")
                .header("Authorization", "Bearer " + verifier.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\": \"WrongCurrent1!\", \"newPassword\": \"NewVerifierPass123!\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Current password is incorrect"));

        // Duplicate email -> 409 Conflict
        mockMvc.perform(put("/api/auth/credentials")
                .header("Authorization", "Bearer " + verifier.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\": \"TestPass123!\", \"newEmail\": \"orga@reloop.local\"}"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.message", containsString("already exists")));

        // Valid verifier email + password change -> 200 with fresh token & preserved VERIFIER role
        MvcResult updatedRes = mockMvc.perform(put("/api/auth/credentials")
                .header("Authorization", "Bearer " + verifier.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.user.email").value("lead.verifier@reloop.local"))
            .andExpect(jsonPath("$.user.role").value("VERIFIER"))
            .andExpect(jsonPath("$.token").isNotEmpty())
            .andReturn();

        String freshToken = objectMapper.readTree(updatedRes.getResponse().getContentAsString()).get("token").asText();
        Claims updatedClaims = Jwts.parser().verifyWith(signingKey()).build().parseSignedClaims(freshToken).getPayload();
        assertEquals("lead.verifier@reloop.local", updatedClaims.getSubject());
        assertEquals("VERIFIER", updatedClaims.get("role", String.class));

        // Fresh token works immediately for /api/auth/me and verifier-only queue endpoints
        mockMvc.perform(get("/api/auth/me")
                .header("Authorization", "Bearer " + freshToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.user.email").value("lead.verifier@reloop.local"));

        mockMvc.perform(get("/api/verifier/flags")
                .header("Authorization", "Bearer " + freshToken))
            .andExpect(status().isOk());

        // Old verifier email and old password no longer sign in
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"verifier@reloop.local\", \"password\": \"TestPass123!\"}"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.message").value("Invalid email or password"));

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"lead.verifier@reloop.local\", \"password\": \"TestPass123!\"}"))
            .andExpect(status().isUnauthorized());

        // New verifier email and password sign in cleanly
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"Lead.Verifier@ReLoop.local\", \"password\": \"NewVerifierPass123!\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.user.email").value("lead.verifier@reloop.local"))
            .andExpect(jsonPath("$.user.role").value("VERIFIER"));

        // Organization password-only change (keeping existing email) works too
        mockMvc.perform(put("/api/auth/credentials")
                .header("Authorization", "Bearer " + orgA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\": \"TestPass123!\", \"newPassword\": \"OrgUpdatedPass123!\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.user.email").value("orga@reloop.local"));

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"orga@reloop.local\", \"password\": \"OrgUpdatedPass123!\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.user.role").value("ORGANIZATION"));
    }
}
