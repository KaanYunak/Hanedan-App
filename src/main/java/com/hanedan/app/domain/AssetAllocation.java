package com.hanedan.app.domain;

import java.math.BigDecimal;

public record AssetAllocation(AssetType type, BigDecimal currentValue) { }
