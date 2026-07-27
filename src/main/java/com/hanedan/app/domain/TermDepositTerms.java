package com.hanedan.app.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

public record TermDepositTerms(
        TermPeriod period,
        BigDecimal annualInterestRate,
        BigDecimal withholdingRate
) {
    public static final BigDecimal DEFAULT_WITHHOLDING_RATE = new BigDecimal("17.5");
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final BigDecimal DAYS_IN_YEAR = new BigDecimal("365");

    public TermDepositTerms {
        Objects.requireNonNull(period, "period");
        Objects.requireNonNull(annualInterestRate, "annualInterestRate");
        Objects.requireNonNull(withholdingRate, "withholdingRate");
        if (annualInterestRate.signum() < 0) {
            throw new IllegalArgumentException("Yıllık faiz oranı negatif olamaz.");
        }
        if (withholdingRate.signum() < 0 || withholdingRate.compareTo(ONE_HUNDRED) > 0) {
            throw new IllegalArgumentException("Stopaj oranı 0 ile 100 arasında olmalıdır.");
        }
    }

    public long completedInterestDays(LocalDate startDate, LocalDate valuationDate) {
        long elapsedDays = Math.max(0, ChronoUnit.DAYS.between(startDate, valuationDate));
        return (elapsedDays / period.days()) * period.days();
    }

    public BigDecimal netInterest(BigDecimal principal, LocalDate startDate, LocalDate valuationDate) {
        long interestDays = completedInterestDays(startDate, valuationDate);
        if (principal.signum() <= 0 || interestDays == 0 || annualInterestRate.signum() == 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal grossInterest = principal
                .multiply(annualInterestRate)
                .multiply(BigDecimal.valueOf(interestDays))
                .divide(ONE_HUNDRED.multiply(DAYS_IN_YEAR), 10, RoundingMode.HALF_UP);
        BigDecimal netFactor = ONE_HUNDRED.subtract(withholdingRate)
                .divide(ONE_HUNDRED, 10, RoundingMode.HALF_UP);
        return grossInterest.multiply(netFactor).setScale(10, RoundingMode.HALF_UP);
    }
}
