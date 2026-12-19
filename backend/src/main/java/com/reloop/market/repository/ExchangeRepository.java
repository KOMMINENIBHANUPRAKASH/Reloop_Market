package com.reloop.market.repository;

import com.reloop.market.entity.Exchange;
import com.reloop.market.entity.enums.ExchangeStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ExchangeRepository extends JpaRepository<Exchange, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM Exchange e WHERE e.id = :id")
    Optional<Exchange> findByIdForUpdate(@Param("id") Long id);

    Optional<Exchange> findByRequestId(Long requestId);
    List<Exchange> findByStatusOrderByUpdatedAtDesc(ExchangeStatus status);
    List<Exchange> findAllByOrderByCreatedAtDesc();

    @Query("SELECT e FROM Exchange e WHERE e.request.listing.supplier.user.id = :userId OR e.request.buyer.user.id = :userId ORDER BY e.updatedAt DESC")
    List<Exchange> findByParticipantUserId(@Param("userId") Long userId);

    @Query("SELECT e FROM Exchange e WHERE e.request.listing.id = :listingId")
    List<Exchange> findByListingId(@Param("listingId") Long listingId);
}
