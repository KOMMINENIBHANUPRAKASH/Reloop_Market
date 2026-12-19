package com.reloop.market.controller;

import com.reloop.market.repository.MaterialListingRepository;
import com.reloop.market.repository.UserRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/api/health")
public class HealthController {

    private final UserRepository userRepository;
    private final MaterialListingRepository listingRepository;

    public HealthController(UserRepository userRepository, MaterialListingRepository listingRepository) {
        this.userRepository = userRepository;
        this.listingRepository = listingRepository;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> health() {
        long users = userRepository.count();
        long listings = listingRepository.count();
        return ResponseEntity.ok(Map.of(
            "status", "UP",
            "service", "reloop-market-api",
            "database", "CONNECTED",
            "seedCounts", Map.of(
                "users", users,
                "materialListings", listings
            ),
            "timestamp", Instant.now()
        ));
    }
}
