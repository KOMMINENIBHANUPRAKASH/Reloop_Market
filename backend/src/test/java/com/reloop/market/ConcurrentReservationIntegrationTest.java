package com.reloop.market;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.reloop.market.entity.MaterialListing;
import com.reloop.market.entity.enums.ListingStatus;
import com.reloop.market.entity.enums.Role;
import com.reloop.market.repository.ExchangeRepository;
import com.reloop.market.repository.MaterialListingRepository;
import com.reloop.market.support.TestDataHelper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ConcurrentReservationIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestDataHelper testDataHelper;
    @Autowired private MaterialListingRepository listingRepository;
    @Autowired private ExchangeRepository exchangeRepository;

    @BeforeEach
    void setup() {
        testDataHelper.resetDatabase();
    }

    @Test
    void concurrentAcceptanceOfSameRemainingQuantityPreventsOverCommitment() throws Exception {
        TestDataHelper.UserWithToken supplier = testDataHelper.createUser(
            "Concurrent Supplier", "sup.conc@reloop.local", Role.ORGANIZATION, "Concurrent Supply Co"
        );
        TestDataHelper.UserWithToken buyer1 = testDataHelper.createUser(
            "Buyer One", "buy1.conc@reloop.local", Role.ORGANIZATION, "Buyer One Co"
        );
        TestDataHelper.UserWithToken buyer2 = testDataHelper.createUser(
            "Buyer Two", "buy2.conc@reloop.local", Role.ORGANIZATION, "Buyer Two Co"
        );

        // Supplier posts 20 UNITS
        String listingJson = """
            {
              "title": "Modular Steel Truss Frames",
              "category": "METAL",
              "description": "Exhibition truss bars",
              "composition": "6082-T6 aluminum",
              "quantity": 20,
              "unit": "UNITS",
              "conditionGrade": "LIKE_NEW",
              "location": "Central Hub",
              "pickupTerms": "Appointment only",
              "pickupWindowStart": "2026-12-20T09:00:00",
              "pickupWindowEnd": "2026-12-30T17:00:00"
            }
            """;
        MvcResult listRes = mockMvc.perform(post("/api/material-listings")
                .header("Authorization", "Bearer " + supplier.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(listingJson))
            .andExpect(status().isCreated())
            .andReturn();
        long listingId = objectMapper.readTree(listRes.getResponse().getContentAsString()).get("id").asLong();

        // Buyer 1 and Buyer 2 both request the full remaining 20 UNITS
        MvcResult req1Res = mockMvc.perform(post("/api/material-listings/{id}/requests", listingId)
                .header("Authorization", "Bearer " + buyer1.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"requestedQty\": 20, \"proposedTerms\": \"Buyer 1 full lot\"}"))
            .andExpect(status().isCreated())
            .andReturn();
        long req1Id = objectMapper.readTree(req1Res.getResponse().getContentAsString()).get("id").asLong();

        MvcResult req2Res = mockMvc.perform(post("/api/material-listings/{id}/requests", listingId)
                .header("Authorization", "Bearer " + buyer2.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"requestedQty\": 20, \"proposedTerms\": \"Buyer 2 full lot\"}"))
            .andExpect(status().isCreated())
            .andReturn();
        long req2Id = objectMapper.readTree(req2Res.getResponse().getContentAsString()).get("id").asLong();

        // Fire both ACCEPT calls simultaneously across two threads using a CountDownLatch barrier
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);

        Callable<Integer> acceptTask1 = () -> {
            readyLatch.countDown();
            startLatch.await(5, TimeUnit.SECONDS);
            return mockMvc.perform(patch("/api/exchange-requests/{id}", req1Id)
                    .header("Authorization", "Bearer " + supplier.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"action\": \"ACCEPT\"}"))
                .andReturn()
                .getResponse()
                .getStatus();
        };

        Callable<Integer> acceptTask2 = () -> {
            readyLatch.countDown();
            startLatch.await(5, TimeUnit.SECONDS);
            return mockMvc.perform(patch("/api/exchange-requests/{id}", req2Id)
                    .header("Authorization", "Bearer " + supplier.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"action\": \"ACCEPT\"}"))
                .andReturn()
                .getResponse()
                .getStatus();
        };

        Future<Integer> future1 = executor.submit(acceptTask1);
        Future<Integer> future2 = executor.submit(acceptTask2);
        assertTrue(readyLatch.await(5, TimeUnit.SECONDS));
        startLatch.countDown();

        int status1 = future1.get(15, TimeUnit.SECONDS);
        int status2 = future2.get(15, TimeUnit.SECONDS);
        executor.shutdown();

        List<Integer> sorted = List.of(status1, status2).stream().sorted().toList();
        assertEquals(List.of(200, 409), sorted,
            "Exactly one concurrent reservation must succeed (200) and the other must fail (409)");

        MaterialListing finalListing = listingRepository.findById(listingId).orElseThrow();
        assertEquals(0, finalListing.getAvailableQuantity().compareTo(BigDecimal.ZERO));
        assertEquals(0, finalListing.getReservedQuantity().compareTo(new BigDecimal("20")));
        assertEquals(ListingStatus.LOCKED, finalListing.getStatus());
        assertEquals(1, exchangeRepository.findByListingId(listingId).size(),
            "Only one Exchange reservation row may exist for the 20 units");
    }
}
