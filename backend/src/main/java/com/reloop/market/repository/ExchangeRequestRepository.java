package com.reloop.market.repository;

import com.reloop.market.entity.ExchangeRequest;
import com.reloop.market.entity.enums.ExchangeRequestStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ExchangeRequestRepository extends JpaRepository<ExchangeRequest, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM ExchangeRequest r WHERE r.id = :id")
    Optional<ExchangeRequest> findByIdForUpdate(@Param("id") Long id);

    List<ExchangeRequest> findByListingSupplierIdOrderByUpdatedAtDesc(Long supplierId);
    List<ExchangeRequest> findByBuyerIdOrderByUpdatedAtDesc(Long buyerId);
    List<ExchangeRequest> findByListingIdAndStatusIn(Long listingId, List<ExchangeRequestStatus> statuses);
    boolean existsByListingIdAndStatus(Long listingId, ExchangeRequestStatus status);
}
