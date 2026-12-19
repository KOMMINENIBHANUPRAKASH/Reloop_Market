package com.reloop.market;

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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class NegativeValidationAndBusinessRulesTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestDataHelper testDataHelper;

    private TestDataHelper.UserWithToken orgA;
    private TestDataHelper.UserWithToken orgB;

    @BeforeEach
    void setup() {
        testDataHelper.resetDatabase();
        orgA = testDataHelper.createUser("Org A Owner", "orgA.neg@reloop.local", Role.ORGANIZATION, "Org A Co");
        orgB = testDataHelper.createUser("Org B Requester", "orgB.neg@reloop.local", Role.ORGANIZATION, "Org B Co");
    }

    @Test
    void negativeValidationReturns400WithFieldErrors() throws Exception {
        String invalidListing = """
            {
              "title": "",
              "category": "WOOD",
              "description": "",
              "composition": "",
              "quantity": -10,
              "unit": "KG",
              "conditionGrade": "GOOD",
              "location": "North",
              "pickupTerms": "Morning",
              "pickupWindowStart": "2026-12-25T10:00:00",
              "pickupWindowEnd": "2026-12-20T10:00:00"
            }
            """;

        mockMvc.perform(post("/api/material-listings")
                .header("Authorization", "Bearer " + orgA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(invalidListing))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.title").exists())
            .andExpect(jsonPath("$.fieldErrors.quantity").exists())
            .andExpect(jsonPath("$.fieldErrors.validPickupWindow").exists());

        mockMvc.perform(get("/api/reports/circularity?fromDate=2026-12-25&toDate=2026-12-10")
                .header("Authorization", "Bearer " + orgA.token()))
            .andExpect(status().isBadRequest());
    }

    @Test
    void hazardousMaterialsSelfRequestsAndOverQuantityReturn422() throws Exception {
        String hazardousListing = """
            {
              "title": "Used Asbestos Shingles",
              "category": "OTHER",
              "description": "Removed roofing sheets containing asbestos fibers",
              "composition": "Fiber cement",
              "quantity": 15,
              "unit": "KG",
              "conditionGrade": "FAIR",
              "location": "Depot",
              "pickupTerms": "Dock",
              "pickupWindowStart": "2026-12-20T09:00:00",
              "pickupWindowEnd": "2026-12-25T17:00:00"
            }
            """;
        mockMvc.perform(post("/api/material-listings")
                .header("Authorization", "Bearer " + orgA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(hazardousListing))
            .andExpect(status().isUnprocessableEntity());

        // Create valid listing with qty 10 owned by Org A
        String validListing = """
            {
              "title": "Clean Aluminum Offcuts",
              "category": "METAL",
              "description": "6061 aluminum bars",
              "composition": "Aluminum alloy",
              "quantity": 10,
              "unit": "KG",
              "conditionGrade": "GOOD",
              "location": "Bay 2",
              "pickupTerms": "Weekdays",
              "pickupWindowStart": "2026-12-20T09:00:00",
              "pickupWindowEnd": "2026-12-28T17:00:00"
            }
            """;
        MvcResult createRes = mockMvc.perform(post("/api/material-listings")
                .header("Authorization", "Bearer " + orgA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(validListing))
            .andExpect(status().isCreated())
            .andReturn();
        long listingId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

        // Organization requesting its OWN listing -> 422 Unprocessable Entity
        mockMvc.perform(post("/api/material-listings/{id}/requests", listingId)
                .header("Authorization", "Bearer " + orgA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"requestedQty\": 2}"))
            .andExpect(status().isUnprocessableEntity());

        // Request > available qty from another org -> 422
        mockMvc.perform(post("/api/material-listings/{id}/requests", listingId)
                .header("Authorization", "Bearer " + orgB.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"requestedQty\": 25}"))
            .andExpect(status().isUnprocessableEntity());

        // Valid request + accept -> edit locked (409) & premature handover blocked (422)
        MvcResult reqRes = mockMvc.perform(post("/api/material-listings/{id}/requests", listingId)
                .header("Authorization", "Bearer " + orgB.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"requestedQty\": 5}"))
            .andExpect(status().isCreated())
            .andReturn();
        long requestId = objectMapper.readTree(reqRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult acceptRes = mockMvc.perform(patch("/api/exchange-requests/{id}", requestId)
                .header("Authorization", "Bearer " + orgA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"action\": \"ACCEPT\"}"))
            .andExpect(status().isOk())
            .andReturn();
        long exchangeId = objectMapper.readTree(acceptRes.getResponse().getContentAsString()).get("exchangeId").asLong();

        // Owning org cannot edit listing once quantity is reserved -> 409
        mockMvc.perform(put("/api/material-listings/{id}", listingId)
                .header("Authorization", "Bearer " + orgA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(validListing))
            .andExpect(status().isConflict());

        // Handover before scheduling -> 422
        mockMvc.perform(post("/api/exchanges/{id}/handover", exchangeId)
                .header("Authorization", "Bearer " + orgB.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"confirmedQty\": 5}"))
            .andExpect(status().isUnprocessableEntity());

        // Re-accepting finalized request -> 409
        mockMvc.perform(patch("/api/exchange-requests/{id}", requestId)
                .header("Authorization", "Bearer " + orgA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"action\": \"REJECT\"}"))
            .andExpect(status().isConflict());
    }

    @Test
    void imageUploadDetectsMagicBytesAndRejectsSpoofedFiles() throws Exception {
        String validListing = """
            {
              "title": "Clean Cardboard Stack",
              "category": "PACKAGING",
              "description": "Flat clean cartons",
              "composition": "Corrugated kraft",
              "quantity": 25,
              "unit": "BOXES",
              "conditionGrade": "GOOD",
              "location": "Dock A",
              "pickupTerms": "Weekdays",
              "pickupWindowStart": "2026-12-20T09:00:00",
              "pickupWindowEnd": "2026-12-28T17:00:00"
            }
            """;
        MvcResult createRes = mockMvc.perform(post("/api/material-listings")
                .header("Authorization", "Bearer " + orgA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(validListing))
            .andExpect(status().isCreated())
            .andReturn();
        long listingId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

        // Spoofed non-image bytes with image/png MIME -> 400
        MockMultipartFile spoofedFile = new MockMultipartFile(
            "files", "fake.png", "image/png", "NOT_A_REAL_PNG".getBytes()
        );
        mockMvc.perform(multipart("/api/material-listings/{id}/images", listingId)
                .file(spoofedFile)
                .header("Authorization", "Bearer " + orgA.token()))
            .andExpect(status().isBadRequest());

        // Real WebP bytes saved with .jpg name -> 201 and stored with verified .webp format
        byte[] webpHeader = new byte[] {
            'R', 'I', 'F', 'F', 0x24, 0x00, 0x00, 0x00, 'W', 'E', 'B', 'P',
            'V', 'P', '8', ' '
        };
        MockMultipartFile mismatchedWebp = new MockMultipartFile(
            "files", "downloaded-photo.jpg", "image/jpeg", webpHeader
        );
        MvcResult uploadRes = mockMvc.perform(multipart("/api/material-listings/{id}/images", listingId)
                .file(mismatchedWebp)
                .header("Authorization", "Bearer " + orgA.token()))
            .andExpect(status().isCreated())
            .andReturn();
        String content = uploadRes.getResponse().getContentAsString();
        org.junit.jupiter.api.Assertions.assertTrue(content.contains(".webp"));
        org.junit.jupiter.api.Assertions.assertTrue(content.contains("image/webp"));
    }
}
