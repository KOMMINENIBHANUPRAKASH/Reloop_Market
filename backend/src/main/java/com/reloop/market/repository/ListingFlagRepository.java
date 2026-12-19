package com.reloop.market.repository;

import com.reloop.market.entity.ListingFlag;
import com.reloop.market.entity.enums.FlagStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface ListingFlagRepository extends JpaRepository<ListingFlag, Long> {
    List<ListingFlag> findByStatusOrderByCreatedAtDesc(FlagStatus status);
    List<ListingFlag> findAllByOrderByCreatedAtDesc();
    List<ListingFlag> findByListingIdOrderByCreatedAtDesc(Long listingId);
    boolean existsByListingIdAndReporterIdAndStatusIn(Long listingId, Long reporterId, Collection<FlagStatus> statuses);
}
