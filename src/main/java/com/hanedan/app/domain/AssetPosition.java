package com.hanedan.app.domain;

import java.math.BigDecimal;

public record AssetPosition(Asset asset, BigDecimal quantity, BigDecimal currentValue, BigDecimal contributionValue) { }
