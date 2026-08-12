package com.hanedan.app.domain;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.DayOfWeek;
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
        Objects.requireNonNull(startDate, "startDate");
        Objects.requireNonNull(valuationDate, "valuationDate");
        if (period == TermPeriod.DAILY) {
            return Math.max(0, ChronoUnit.DAYS.between(startDate,
                    lastCompletedResultDate(startDate, valuationDate)));
        }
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

    public LocalDate resultDate(LocalDate startDate) {
        Objects.requireNonNull(startDate, "startDate");
        if (period == TermPeriod.DAILY) {
            return switch (startDate.getDayOfWeek()) {
                case FRIDAY -> startDate.plusDays(3);
                case SATURDAY -> startDate.plusDays(2);
                default -> startDate.plusDays(1);
            };
        }
        return startDate.plusDays(period.days());
    }

    public BigDecimal netBalanceAtResult(BigDecimal principal, LocalDate startDate) {
        Objects.requireNonNull(principal, "principal");
        LocalDate resultDate = resultDate(startDate);
        return principal.add(netInterest(principal, startDate, resultDate));
    }

    public long completedPeriods(LocalDate startDate, LocalDate valuationDate) {
        Objects.requireNonNull(startDate, "startDate");
        Objects.requireNonNull(valuationDate, "valuationDate");
        if (period == TermPeriod.DAILY) {
            if (valuationDate.isBefore(startDate)) return 0;
            long periods = 0;
            LocalDate periodEnd = resultDate(startDate);
            while (!periodEnd.isAfter(valuationDate)) {
                periods++;
                periodEnd = resultDate(periodEnd);
            }
            return periods;
        }
        return completedInterestDays(startDate, valuationDate) / period.days();
    }

    public LocalDate nextResultDate(LocalDate startDate, LocalDate valuationDate) {
        Objects.requireNonNull(startDate, "startDate");
        Objects.requireNonNull(valuationDate, "valuationDate");
        if (period == TermPeriod.DAILY) {
            LocalDate nextResult = resultDate(startDate);
            while (!nextResult.isAfter(valuationDate)) {
                nextResult = resultDate(nextResult);
            }
            return nextResult;
        }
        long nextPeriod = completedPeriods(startDate, valuationDate) + 1;
        return startDate.plusDays(nextPeriod * period.days());
    }

    public BigDecimal balanceWithAutomaticRenewal(BigDecimal principal, LocalDate startDate,
                                                  LocalDate valuationDate) {
        Objects.requireNonNull(principal, "principal");
        if (period != TermPeriod.DAILY || principal.signum() <= 0) return principal;
        if (valuationDate.isBefore(startDate) || annualInterestRate.signum() == 0) return principal;
        BigDecimal balance = principal;
        LocalDate periodStart = startDate;
        LocalDate periodEnd = resultDate(periodStart);
        while (!periodEnd.isAfter(valuationDate)) {
            balance = balance.add(netInterest(balance, periodStart, periodEnd), MathContext.DECIMAL128);
            periodStart = periodEnd;
            periodEnd = resultDate(periodStart);
        }
        return balance.setScale(10, RoundingMode.HALF_UP);
    }

    public BigDecimal expectedBalanceAtNextResult(BigDecimal principal, LocalDate startDate,
                                                  LocalDate valuationDate) {
        if (period == TermPeriod.DAILY) {
            BigDecimal renewed = balanceWithAutomaticRenewal(principal, startDate, valuationDate);
            LocalDate nextDate = nextResultDate(startDate, valuationDate);
            LocalDate currentPeriodStart = lastCompletedResultDate(startDate, valuationDate);
            return renewed.add(netInterest(renewed, currentPeriodStart, nextDate));
        }
        LocalDate nextDate = nextResultDate(startDate, valuationDate);
        return principal.add(netInterest(principal, nextDate.minusDays(period.days()), nextDate));
    }

    public static boolean isBankBusinessDay(LocalDate date) {
        Objects.requireNonNull(date, "date");
        return date.getDayOfWeek() != DayOfWeek.SATURDAY && date.getDayOfWeek() != DayOfWeek.SUNDAY;
    }

    private LocalDate lastCompletedResultDate(LocalDate startDate, LocalDate valuationDate) {
        if (period != TermPeriod.DAILY || valuationDate.isBefore(startDate)) return startDate;
        LocalDate completedResult = startDate;
        LocalDate nextResult = resultDate(startDate);
        while (!nextResult.isAfter(valuationDate)) {
            completedResult = nextResult;
            nextResult = resultDate(nextResult);
        }
        return completedResult;
    }
}
