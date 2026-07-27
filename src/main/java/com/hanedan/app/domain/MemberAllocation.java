package com.hanedan.app.domain;

import java.math.BigDecimal;

public record MemberAllocation(
        FamilyMember member,
        BigDecimal currentValue,
        BigDecimal netContribution,
        BigDecimal currentMonthContribution
) { }
