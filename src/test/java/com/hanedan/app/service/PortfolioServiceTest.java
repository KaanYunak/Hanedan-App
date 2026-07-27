package com.hanedan.app.service;

import com.hanedan.app.domain.*;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PortfolioServiceTest {
    @Test
    void separatesNetContributionFromCurrentMarketValue() {
        UUID memberId = UUID.randomUUID();
        UUID assetId = UUID.randomUUID();
        FamilyMember member = new FamilyMember(memberId, "Test Üye", "#5B8DEF", true, Instant.now());
        Asset asset = new Asset(assetId, "TEST", "Test Hissesi", AssetType.STOCK, "TRY",
                QuoteProviderType.MANUAL, "TEST", new BigDecimal("100"), new BigDecimal("95"), Instant.now(), true);
        PortfolioTransaction add = transaction(memberId, assetId, TransactionType.ADD, "10", "80");
        PortfolioTransaction remove = transaction(memberId, assetId, TransactionType.REMOVE, "2", "25");

        PortfolioOverview result = PortfolioService.calculate(List.of(member), List.of(asset), List.of(add, remove));

        assertEquals(new BigDecimal("800.00"), result.totalValue());
        assertEquals(new BigDecimal("750.00"), result.netContribution());
        assertEquals(new BigDecimal("50.00"), result.marketGain());
        assertEquals(new BigDecimal("8"), result.positions().get(0).quantity());
        assertEquals(new BigDecimal("800.00"), result.memberAllocations().get(0).currentValue().setScale(2));
    }

    @Test
    void groupsCurrentValueByAssetType() {
        UUID memberId = UUID.randomUUID();
        FamilyMember member = new FamilyMember(memberId, "Test Üye", "#46B692", true, Instant.now());
        Asset cash = asset("TRY", AssetType.CASH, "1");
        Asset gold = asset("ALTIN", AssetType.PRECIOUS_METAL, "2500");

        PortfolioOverview result = PortfolioService.calculate(List.of(member), List.of(cash, gold), List.of(
                transaction(memberId, cash.id(), TransactionType.ADD, "1000", "1"),
                transaction(memberId, gold.id(), TransactionType.ADD, "2", "2200")
        ));

        assertEquals(new BigDecimal("6000.00"), result.totalValue());
        assertEquals(new BigDecimal("1000"), allocation(result, AssetType.CASH));
        assertEquals(new BigDecimal("5000"), allocation(result, AssetType.PRECIOUS_METAL));
    }

    @Test
    void calculatesAvailableQuantityWhileExcludingEditedTransaction() {
        UUID memberId = UUID.randomUUID();
        UUID assetId = UUID.randomUUID();
        PortfolioTransaction first = transaction(memberId, assetId, TransactionType.ADD, "10", "5");
        PortfolioTransaction second = transaction(memberId, assetId, TransactionType.REMOVE, "3", "5");

        assertEquals(new BigDecimal("7"), PortfolioService.availableQuantity(List.of(first, second), memberId, assetId, null));
        assertEquals(new BigDecimal("10"), PortfolioService.availableQuantity(List.of(first, second), memberId, assetId, second.id()));
    }

    @Test
    void calculatesAndRanksMonthlyContributionForEachMember() {
        FamilyMember first = new FamilyMember(UUID.randomUUID(), "Birinci", "#5B8DEF", true, Instant.now());
        FamilyMember second = new FamilyMember(UUID.randomUUID(), "İkinci", "#D6A954", true, Instant.now());
        Asset cash = asset("TRY", AssetType.CASH, "1");
        LocalDate previousMonth = YearMonth.now().minusMonths(1).atDay(1);

        PortfolioOverview result = PortfolioService.calculate(List.of(first, second), List.of(cash), List.of(
                transaction(first.id(), cash.id(), TransactionType.ADD, "100", "1", LocalDate.now()),
                transaction(first.id(), cash.id(), TransactionType.ADD, "900", "1", previousMonth),
                transaction(second.id(), cash.id(), TransactionType.ADD, "250", "1", LocalDate.now())
        ));

        MemberAllocation firstAllocation = result.memberAllocations().stream()
                .filter(item -> item.member().id().equals(first.id())).findFirst().orElseThrow();
        MemberAllocation secondAllocation = result.memberAllocations().stream()
                .filter(item -> item.member().id().equals(second.id())).findFirst().orElseThrow();
        assertEquals(new BigDecimal("100"), firstAllocation.currentMonthContribution());
        assertEquals(new BigDecimal("250"), secondAllocation.currentMonthContribution());
        assertEquals(new BigDecimal("1000"), firstAllocation.netContribution());
    }

    @Test
    void creditsDailyTermInterestAsGainAfterWithholding() {
        FamilyMember member = new FamilyMember(UUID.randomUUID(), "Vadeli Üye", "#E3B75F", true, Instant.now());
        Asset deposit = termDeposit(TermPeriod.DAILY, "36.5");
        LocalDate start = LocalDate.of(2026, 1, 1);
        PortfolioTransaction contribution = transaction(member.id(), deposit.id(), TransactionType.ADD,
                "100000", "1", start);

        PortfolioOverview result = PortfolioService.calculate(List.of(member), List.of(deposit),
                List.of(contribution), start.plusDays(10));

        assertEquals(new BigDecimal("100000.00"), result.netContribution());
        assertEquals(new BigDecimal("100825.00"), result.totalValue());
        assertEquals(new BigDecimal("825.00"), result.marketGain());
    }

    @Test
    void waitsForCompletedThirtyTwoDayTermsBeforeCreditingInterest() {
        FamilyMember member = new FamilyMember(UUID.randomUUID(), "Vadeli Üye", "#E3B75F", true, Instant.now());
        Asset deposit = termDeposit(TermPeriod.THIRTY_TWO_DAYS, "36.5");
        LocalDate start = LocalDate.of(2026, 1, 1);
        PortfolioTransaction contribution = transaction(member.id(), deposit.id(), TransactionType.ADD,
                "100000", "1", start);

        PortfolioOverview beforeMaturity = PortfolioService.calculate(List.of(member), List.of(deposit),
                List.of(contribution), start.plusDays(31));
        PortfolioOverview afterTwoTerms = PortfolioService.calculate(List.of(member), List.of(deposit),
                List.of(contribution), start.plusDays(70));

        assertEquals(new BigDecimal("0.00"), beforeMaturity.marketGain());
        assertEquals(new BigDecimal("5280.00"), afterTwoTerms.marketGain());
        assertEquals(new BigDecimal("105280.00"), afterTwoTerms.totalValue());
    }

    private BigDecimal allocation(PortfolioOverview overview, AssetType type) {
        return overview.assetAllocations().stream().filter(item -> item.type() == type).findFirst().orElseThrow().currentValue();
    }

    private Asset asset(String symbol, AssetType type, String price) {
        return new Asset(UUID.randomUUID(), symbol, symbol, type, "TRY", QuoteProviderType.MANUAL, symbol,
                new BigDecimal(price), new BigDecimal(price), null, true);
    }

    private Asset termDeposit(TermPeriod period, String annualInterestRate) {
        return new Asset(UUID.randomUUID(), "VADE", "Vadeli TL", AssetType.TERM_DEPOSIT, "TRY",
                QuoteProviderType.MANUAL, "VADE", BigDecimal.ONE, BigDecimal.ONE, null, true,
                new TermDepositTerms(period, new BigDecimal(annualInterestRate),
                        TermDepositTerms.DEFAULT_WITHHOLDING_RATE));
    }

    private PortfolioTransaction transaction(UUID memberId, UUID assetId, TransactionType type, String quantity, String price) {
        return transaction(memberId, assetId, type, quantity, price, LocalDate.now());
    }

    private PortfolioTransaction transaction(UUID memberId, UUID assetId, TransactionType type, String quantity,
                                             String price, LocalDate date) {
        return new PortfolioTransaction(UUID.randomUUID(), memberId, assetId, type, new BigDecimal(quantity),
                new BigDecimal(price), date, "", Instant.now());
    }
}
