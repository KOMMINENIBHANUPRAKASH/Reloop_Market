package com.reloop.market.repository;

import com.reloop.market.entity.ExchangeRequestHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ExchangeRequestHistoryRepository extends JpaRepository<ExchangeRequestHistory, Long> {
    List<ExchangeRequestHistory> findByRequestIdOrderByCreatedAtAsc(Long requestId);
}
