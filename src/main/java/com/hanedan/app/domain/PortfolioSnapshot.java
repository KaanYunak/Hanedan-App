package com.hanedan.app.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PortfolioSnapshot(LocalDate date, BigDecimal totalValue, BigDecimal netContribution) { }
