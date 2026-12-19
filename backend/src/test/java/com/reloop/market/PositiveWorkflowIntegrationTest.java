package com.reloop.market;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.reloop.market.entity.enums.Role;
import com.reloop.market.support.TestDataHelper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PositiveWorkflowIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestDataHelper testDataHelper;

    @BeforeEach
    void setup() {
        testDataHelper.resetDatabase();
    }

    @Test
    void fullEndToEndWorkflowWithCounterOfferDiscrepancyAndCircularityReporting() throws Exception {
        // 1. Register two ORGANIZATION accounts publicly (omitting role -> defaults to ORGANIZATION)
        String orgAReg = """
            {
              "name": "Alice TimberCraft",
              "email": "alice.e2e@reloop.local",
              "password": "Password123!",
              "organizationName": "TimberCraft E2E",
              "businessType": "Manufacturer",
              "serviceArea": "North Industrial",
              "areaCode": "560001"
            }
            """;
        MvcResult supRes = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(orgAReg))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.user.role").value("ORGANIZATION"))
            .andExpect(jsonPath("$.businessProfile.verificationStatus").value("PENDING"))
            .andReturn();
        String orgAToken = objectMapper.readTree(supRes.getResponse().getContentAsString()).get("token").asText();

        // Second organization registers without explicit name (derived from organizationName)
        String orgBReg = """
            {
              "email": "bob.e2e@reloop.local",
              "password": "Password123!",
              "role": "ORGANIZATION",
              "organizationName": "GreenBuild Workshop",
              "businessType": "Makerspace",
              "serviceArea": "East Commons",
              "areaCode": "560008"
            }
            """;
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(orgBReg))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.user.role").value("ORGANIZATION"))
            .andExpect(jsonPath("$.user.name").value("GreenBuild Workshop"));

        // Verify newly registered organization can log in cleanly via POST /api/auth/login
        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"bob.e2e@reloop.local\", \"password\": \"Password123!\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.user.role").value("ORGANIZATION"))
            .andReturn();
        String orgBToken = objectMapper.readTree(loginRes.getResponse().getContentAsString()).get("token").asText();

        TestDataHelper.UserWithToken verifier = testDataHelper.createUser(
            "Elena Verifier", "verifier.e2e@reloop.local", Role.VERIFIER, "ReLoop Assurance"
        );

        // 2. Org A posts listing + valid PNG image (acting as Supplier)
        String listingBody = """
            {
              "title": "Baltic Birch Offcuts",
              "category": "WOOD",
              "description": "Clean dry cabinetry birch sheets",
              "composition": "100% Baltic Birch",
              "dimensions": "60cm x 40cm x 18mm",
              "quantity": 100.0,
              "unit": "KG",
              "conditionGrade": "GOOD",
              "location": "North Industrial Bay 4",
              "areaCode": "560001",
              "pickupTerms": "Weekdays 09:00-17:00",
              "pickupWindowStart": "2026-12-20T09:00:00",
              "pickupWindowEnd": "2026-12-30T17:00:00"
            }
            """;
        MvcResult listRes = mockMvc.perform(post("/api/material-listings")
                .header("Authorization", "Bearer " + orgAToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(listingBody))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.availableQuantity").value(100.0))
            .andExpect(jsonPath("$.status").value("ACTIVE"))
            .andReturn();
        long listingId = objectMapper.readTree(listRes.getResponse().getContentAsString()).get("id").asLong();

        // Org B ALSO posts its own listing, and Org A requests Org B's listing (dual supplier/buyer capability)
        String orgBListingBody = """
            {
              "title": "Surplus Canvas Rolls",
              "category": "TEXTILES",
              "description": "Clean cotton canvas offcuts",
              "composition": "100% cotton",
              "quantity": 40.0,
              "unit": "SQ_METERS",
              "conditionGrade": "LIKE_NEW",
              "location": "East Commons Bay 2",
              "areaCode": "560008",
              "pickupTerms": "Weekdays 10:00-16:00",
              "pickupWindowStart": "2026-12-20T10:00:00",
              "pickupWindowEnd": "2026-12-30T16:00:00"
            }
            """;
        MvcResult orgBListRes = mockMvc.perform(post("/api/material-listings")
                .header("Authorization", "Bearer " + orgBToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(orgBListingBody))
            .andExpect(status().isCreated())
            .andReturn();
        long orgBListingId = objectMapper.readTree(orgBListRes.getResponse().getContentAsString()).get("id").asLong();

        // Org A requests from Org B's listing -> 201
        mockMvc.perform(post("/api/material-listings/{id}/requests", orgBListingId)
                .header("Authorization", "Bearer " + orgAToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"requestedQty\": 10, \"proposedTerms\": \"Org A acting as buyer\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.buyerOrganizationName").value("TimberCraft E2E"))
            .andExpect(jsonPath("$.supplierOrganizationName").value("GreenBuild Workshop"));

        byte[] pngHeader = new byte[] {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52
        };
        MockMultipartFile pngFile = new MockMultipartFile("files", "sample.png", "image/png", pngHeader);
        mockMvc.perform(multipart("/api/material-listings/{id}/images", listingId)
                .file(pngFile)
                .header("Authorization", "Bearer " + orgAToken))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$[0].fileUrl", startsWith("/api/files/")));

        // 3. Org B requests 40 kg; Org A counters with 30 kg; Org B accepts
        MvcResult reqRes = mockMvc.perform(post("/api/material-listings/{id}/requests", listingId)
                .header("Authorization", "Bearer " + orgBToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"requestedQty\": 40, \"proposedTerms\": \"Collect Monday\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("PENDING"))
            .andReturn();
        long requestId = objectMapper.readTree(reqRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(patch("/api/exchange-requests/{id}", requestId)
                .header("Authorization", "Bearer " + orgAToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"action\": \"COUNTER\", \"revisedQty\": 30, \"proposedTerms\": \"30 kg dry stack ready\", \"note\": \"Partial stack\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("COUNTERED"))
            .andExpect(jsonPath("$.pendingActorRole").value("BUYER"))
            .andExpect(jsonPath("$.history", hasSize(2)));

        MvcResult acceptRes = mockMvc.perform(patch("/api/exchange-requests/{id}", requestId)
                .header("Authorization", "Bearer " + orgBToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"action\": \"ACCEPT\", \"note\": \"Agreed 30 kg\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ACCEPTED"))
            .andExpect(jsonPath("$.exchangeStatus").value("RESERVED"))
            .andExpect(jsonPath("$.history", hasSize(3)))
            .andReturn();
        long exchangeId = objectMapper.readTree(acceptRes.getResponse().getContentAsString()).get("exchangeId").asLong();

        // Circularity report BEFORE verification: listed=140 (100+40), reserved=30, verified=0
        mockMvc.perform(get("/api/reports/circularity")
                .header("Authorization", "Bearer " + verifier.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.summary.listedQuantity").value(140.0))
            .andExpect(jsonPath("$.summary.reservedQuantity").value(30.0))
            .andExpect(jsonPath("$.summary.verifiedExchangedQuantity").value(0));

        // 4. Schedule pickup + two-party handover with discrepancy (30 vs 27.5) -> DISPUTED
        mockMvc.perform(post("/api/exchanges/{id}/schedule", exchangeId)
                .header("Authorization", "Bearer " + orgBToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"pickupSlot\": \"2026-12-22T10:30:00\", \"pickupNotes\": \"Bay 4 gate\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("SCHEDULED"));

        mockMvc.perform(post("/api/exchanges/{id}/handover", exchangeId)
                .header("Authorization", "Bearer " + orgAToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"confirmedQty\": 30.0, \"notes\": \"Staged 30 kg\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("IN_HANDOVER"));

        mockMvc.perform(post("/api/exchanges/{id}/handover", exchangeId)
                .header("Authorization", "Bearer " + orgBToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"confirmedQty\": 27.5, \"notes\": \"Removed 2.5 kg damp edge\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("DISPUTED"))
            .andExpect(jsonPath("$.handoverProof.discrepancyFlag").value(true));

        // Circularity report while DISPUTED: verified MUST still be 0
        mockMvc.perform(get("/api/reports/circularity")
                .header("Authorization", "Bearer " + verifier.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.summary.reservedQuantity").value(30.0))
            .andExpect(jsonPath("$.summary.verifiedExchangedQuantity").value(0))
            .andExpect(jsonPath("$.summary.disputedEventsCount").value(1));

        // 5. Verifier resolves dispute at 27.5 kg -> VERIFIED; Circularity report now shows 27.5 verified
        mockMvc.perform(post("/api/verifier/exchanges/{id}/resolve", exchangeId)
                .header("Authorization", "Bearer " + verifier.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"action\": \"VERIFY\", \"verifiedQty\": 27.5, \"resolutionNotes\": \"Scale ticket confirmed\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("VERIFIED"))
            .andExpect(jsonPath("$.handoverProof.verifiedQty").value(27.5));

        MvcResult reportAfter = mockMvc.perform(get("/api/reports/circularity")
                .header("Authorization", "Bearer " + verifier.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.summary.reservedQuantity").value(0))
            .andExpect(jsonPath("$.summary.verifiedExchangedQuantity").value(27.5))
            .andExpect(jsonPath("$.summary.verifiedEventsCount").value(1))
            .andReturn();

        JsonNode reportJson = objectMapper.readTree(reportAfter.getResponse().getContentAsString());
        assertEquals(1, reportJson.get("records").size());

        // 6. Export CSV reflects the single verified row
        MvcResult csvRes = mockMvc.perform(get("/api/reports/circularity/export")
                .header("Authorization", "Bearer " + orgAToken))
            .andExpect(status().isOk())
            .andExpect(header().string("Content-Type", containsString("text/csv")))
            .andReturn();
        String csv = csvRes.getResponse().getContentAsString();
        assertTrue(csv.contains("Baltic Birch Offcuts"));
        assertTrue(csv.contains("27.500"));
    }
}
