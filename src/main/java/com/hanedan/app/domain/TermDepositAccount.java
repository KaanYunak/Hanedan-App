package com.hanedan.app.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

public record TermDepositAccount(
        FamilyMember member,
        Asset asset,
        BigDecimal principal,
        BigDecimal currentBalance,
        BigDecimal earnedInterest,
        LocalDate nextResultDate,
        BigDecimal expectedResultBalance
) { }
