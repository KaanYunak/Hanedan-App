package com.hanedan.app.domain;

import java.math.BigDecimal;
import java.util.List;

public record PortfolioOverview(
        BigDecimal totalValue,
        BigDecimal netContribution,
        BigDecimal marketGain,
        BigDecimal currentMonthContribution,
        List<MemberAllocation> memberAllocations,
        List<AssetAllocation> assetAllocations,
        List<AssetPosition> positions
) { }
