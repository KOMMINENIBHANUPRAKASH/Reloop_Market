package com.reloop.market.repository;

import com.reloop.market.entity.HandoverProof;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface HandoverProofRepository extends JpaRepository<HandoverProof, Long> {
    Optional<HandoverProof> findByExchangeId(Long exchangeId);
    List<HandoverProof> findByDiscrepancyFlagTrueAndConfirmedAtIsNull();
}
