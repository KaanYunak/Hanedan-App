package com.hanedan.app.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

public record AssetSnapshot(LocalDate date, AssetType type, BigDecimal totalValue) { }
