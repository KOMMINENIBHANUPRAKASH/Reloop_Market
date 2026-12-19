package com.reloop.market.repository;

import com.reloop.market.entity.BusinessProfile;
import com.reloop.market.entity.enums.VerificationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BusinessProfileRepository extends JpaRepository<BusinessProfile, Long> {
    Optional<BusinessProfile> findByUserId(Long userId);
    List<BusinessProfile> findByVerificationStatusOrderByCreatedAtAsc(VerificationStatus status);
}
