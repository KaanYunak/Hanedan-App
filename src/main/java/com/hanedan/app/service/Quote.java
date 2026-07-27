package com.hanedan.app.service;

import java.math.BigDecimal;
import java.time.Instant;

public record Quote(BigDecimal priceTry, Instant observedAt) { }
