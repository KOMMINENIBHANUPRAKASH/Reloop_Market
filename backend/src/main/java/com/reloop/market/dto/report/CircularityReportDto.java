package com.reloop.market.dto.report;

import java.util.List;

public record CircularityReportDto(
    CircularitySummaryDto summary,
    List<CategoryCircularityDto> byCategory,
    List<PeriodCircularityDto> byPeriod,
    List<StatusCircularityDto> byStatus,
    List<ExchangeReportRowDto> records,
    String methodologyNote
) {}
