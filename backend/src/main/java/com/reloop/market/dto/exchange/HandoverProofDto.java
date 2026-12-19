package com.reloop.market.dto.exchange;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record HandoverProofDto(
    Long id,
    BigDecimal supplierQty,
    BigDecimal buyerQty,
    LocalDateTime supplierConfirmedAt,
    LocalDateTime buyerConfirmedAt,
    String supplierNotes,
    String buyerNotes,
    String proofUrl,
    Boolean discrepancyFlag,
    Long verifierId,
    String verifierName,
    BigDecimal verifiedQty,
    String resolutionNotes,
    LocalDateTime confirmedAt
) {}
