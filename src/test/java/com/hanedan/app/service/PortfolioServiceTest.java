package com.hanedan.app.service;

import com.hanedan.app.domain.*;
import com.hanedan.app.persistence.Database;
import com.hanedan.app.persistence.HanedanRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PortfolioServiceTest {
    @TempDir
    Path tempDirectory;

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
    void renewsDailyTermWithCompoundedBalanceUntilItIsSoldToTry() {
        FamilyMember member = new FamilyMember(UUID.randomUUID(), "Vadeli Üye", "#E3B75F", true, Instant.now());
        Asset deposit = termDeposit(TermPeriod.DAILY, "36.5");
        LocalDate start = LocalDate.of(2026, 1, 1);
        PortfolioTransaction contribution = transaction(member.id(), deposit.id(), TransactionType.ADD,
                "100000", "1", start);
        HanedanRepository repository = repository();
        repository.saveMember(member);
        repository.saveAsset(deposit);
        repository.saveTransaction(contribution);
        PortfolioService service = new PortfolioService(repository);

        assertEquals(start.plusDays(1), deposit.termDepositTerms().resultDate(start));
        assertEquals(new BigDecimal("100082.5000000000"),
                deposit.termDepositTerms().netBalanceAtResult(new BigDecimal("100000"), start));
        LocalDate valuationDate = start.plusDays(11);
        assertEquals(false, service.settleMaturedTermInterest(valuationDate));
        assertEquals(false, service.settleMaturedTermInterest(valuationDate));
        BigDecimal compounded = deposit.termDepositTerms().balanceWithAutomaticRenewal(
                new BigDecimal("100000"), start, valuationDate);
        List<TermDepositAccount> accounts = service.termDepositAccounts(valuationDate);
        List<PortfolioTransaction> transactions = repository.findTransactions();
        PortfolioOverview result = PortfolioService.calculate(repository.findMembers(), repository.findAssets(),
                transactions, valuationDate);

        assertEquals(1, transactions.size());
        assertEquals(1, accounts.size());
        assertEquals(compounded.setScale(2, java.math.RoundingMode.HALF_UP), accounts.get(0).currentBalance());
        assertEquals(start.plusDays(12), accounts.get(0).nextResultDate());
        assertEquals(new BigDecimal("100000.00"), result.netContribution());
        assertEquals(compounded.setScale(2, java.math.RoundingMode.HALF_UP), result.totalValue());
        assertEquals(compounded.subtract(new BigDecimal("100000")).setScale(2, java.math.RoundingMode.HALF_UP),
                result.marketGain());
        assertEquals(compounded.setScale(2, java.math.RoundingMode.HALF_UP),
                allocation(result, AssetType.TERM_DEPOSIT).setScale(2, java.math.RoundingMode.HALF_UP));

        assertThrows(IllegalArgumentException.class, () -> service.closeTermDeposit(
                member.id(), deposit.id(), start.plusDays(10), "Hafta sonu vade satışı"));
        service.closeTermDeposit(member.id(), deposit.id(), valuationDate, "Günlük vade satışı");
        List<PortfolioTransaction> closedTransactions = repository.findTransactions();
        PortfolioOverview afterClose = PortfolioService.calculate(repository.findMembers(), repository.findAssets(),
                closedTransactions, valuationDate);

        assertEquals(3, closedTransactions.size());
        assertEquals(compounded.setScale(2, java.math.RoundingMode.HALF_UP), afterClose.totalValue());
        assertEquals(BigDecimal.ZERO.setScale(2), allocation(afterClose, AssetType.TERM_DEPOSIT).setScale(2));
        assertEquals(compounded.setScale(2, java.math.RoundingMode.HALF_UP),
                allocation(afterClose, AssetType.CASH).setScale(2, java.math.RoundingMode.HALF_UP));
        assertEquals(1, closedTransactions.stream()
                .filter(item -> item.type() == TransactionType.TERM_CLOSE_CASH_IN).count());
    }

    @Test
    void fridayDailyTermStaysOpenThroughWeekendAndEarnsThreeDaysInterest() {
        TermDepositTerms terms = new TermDepositTerms(TermPeriod.DAILY, new BigDecimal("36.5"),
                TermDepositTerms.DEFAULT_WITHHOLDING_RATE);
        LocalDate friday = LocalDate.of(2026, 1, 2);
        LocalDate sunday = friday.plusDays(2);
        LocalDate monday = friday.plusDays(3);
        BigDecimal principal = new BigDecimal("100000");

        assertEquals(monday, terms.resultDate(friday));
        assertEquals(0, terms.completedPeriods(friday, sunday));
        assertEquals(1, terms.completedPeriods(friday, monday));
        assertEquals(0, terms.completedInterestDays(friday, sunday));
        assertEquals(3, terms.completedInterestDays(friday, monday));
        assertEquals(new BigDecimal("100000.0000000000"),
                terms.balanceWithAutomaticRenewal(principal, friday, sunday));
        assertEquals(new BigDecimal("100247.5000000000"), terms.netBalanceAtResult(principal, friday));
        assertEquals(new BigDecimal("100247.5000000000"),
                terms.expectedBalanceAtNextResult(principal, friday, sunday));
        assertEquals(monday, terms.nextResultDate(friday, sunday));
        assertEquals(monday.plusDays(1), terms.nextResultDate(friday, monday));
    }

    @Test
    void dailyTermCannotBeFundedOnWeekend() {
        FamilyMember member = new FamilyMember(UUID.randomUUID(), "Vadeli Üye", "#E3B75F", true, Instant.now());
        Asset deposit = termDeposit(TermPeriod.DAILY, "36.5");
        HanedanRepository repository = repository();
        repository.saveMember(member);
        repository.saveAsset(deposit);
        PortfolioService service = new PortfolioService(repository);
        Asset cash = service.ensureTryCashAsset();
        repository.saveTransaction(transaction(member.id(), cash.id(), TransactionType.ADD, "1000", "1"));

        assertThrows(IllegalArgumentException.class, () -> service.fundTermDepositFromCash(
                member.id(), deposit.id(), new BigDecimal("500"), LocalDate.of(2026, 1, 3),
                "Hafta sonu aktarımı"));
        assertEquals(new BigDecimal("1000"), service.availableQuantity(member.id(), cash.id(), null));
    }

    @Test
    void waitsForCompletedThirtyTwoDayTermsBeforeTransferringInterestToTry() {
        FamilyMember member = new FamilyMember(UUID.randomUUID(), "Vadeli Üye", "#E3B75F", true, Instant.now());
        Asset deposit = termDeposit(TermPeriod.THIRTY_TWO_DAYS, "36.5");
        LocalDate start = LocalDate.of(2026, 1, 1);
        PortfolioTransaction contribution = transaction(member.id(), deposit.id(), TransactionType.ADD,
                "100000", "1", start);
        HanedanRepository repository = repository();
        repository.saveMember(member);
        repository.saveAsset(deposit);
        repository.saveTransaction(contribution);
        PortfolioService service = new PortfolioService(repository);

        assertEquals(false, service.settleMaturedTermInterest(start.plusDays(31)));
        PortfolioOverview beforeMaturity = PortfolioService.calculate(repository.findMembers(), repository.findAssets(),
                repository.findTransactions(), start.plusDays(31));
        assertEquals(true, service.settleMaturedTermInterest(start.plusDays(70)));
        PortfolioOverview afterTwoTerms = PortfolioService.calculate(repository.findMembers(), repository.findAssets(),
                repository.findTransactions(), start.plusDays(70));

        assertEquals(new BigDecimal("0.00"), beforeMaturity.marketGain());
        assertEquals(new BigDecimal("5280.00"), afterTwoTerms.marketGain());
        assertEquals(new BigDecimal("105280.00"), afterTwoTerms.totalValue());
        assertEquals(new BigDecimal("5280.00"), allocation(afterTwoTerms, AssetType.CASH).setScale(2));
    }

    @Test
    void saleMovesValueToTryWithoutChangingContributionAndWithdrawalCanMakeContributionNegative() {
        FamilyMember member = new FamilyMember(UUID.randomUUID(), "Satış Üyesi", "#5B8DEF", true, Instant.now());
        Asset stock = asset("TEST", AssetType.STOCK, "100");
        HanedanRepository repository = repository();
        repository.saveMember(member);
        repository.saveAsset(stock);
        repository.saveTransaction(transaction(member.id(), stock.id(), TransactionType.ADD, "10", "80"));
        PortfolioService service = new PortfolioService(repository);

        service.sellAsset(member.id(), stock.id(), new BigDecimal("10"), new BigDecimal("120"),
                LocalDate.now(), "Tam satış");
        PortfolioOverview afterSale = service.overview();

        assertEquals(new BigDecimal("1200.00"), afterSale.totalValue());
        assertEquals(new BigDecimal("800.00"), afterSale.netContribution());
        assertEquals(new BigDecimal("1200.00"), allocation(afterSale, AssetType.CASH).setScale(2));
        assertEquals(2, repository.findTransactions().stream()
                .filter(item -> item.type() == TransactionType.SALE_OUT
                        || item.type() == TransactionType.SALE_CASH_IN).count());

        service.withdrawCash(member.id(), new BigDecimal("1000"), LocalDate.now(), "Kişisel çekim");
        PortfolioOverview afterWithdrawal = service.overview();
        MemberAllocation allocation = afterWithdrawal.memberAllocations().get(0);

        assertEquals(new BigDecimal("-200.00"), afterWithdrawal.netContribution());
        assertEquals(new BigDecimal("-200"), allocation.netContribution());
        assertEquals(new BigDecimal("200.00"), afterWithdrawal.totalValue());
        PortfolioTransaction withdrawal = repository.findTransactions().stream()
                .filter(item -> item.type() == TransactionType.REMOVE).findFirst().orElseThrow();
        assertEquals(member.id(), withdrawal.memberId());
        assertEquals("Kişisel çekim", withdrawal.note());
    }

    @Test
    void withdrawalKeepsFullContributionImpactOnWithdrawerAndUsesLinkedCashCoverage() {
        FamilyMember contributor = new FamilyMember(UUID.randomUUID(), "Yatırımcı", "#5B8DEF", true, Instant.now());
        FamilyMember withdrawer = new FamilyMember(UUID.randomUUID(), "Çeken Üye", "#D6A954", true, Instant.now());
        HanedanRepository repository = repository();
        repository.saveMember(contributor);
        repository.saveMember(withdrawer);
        PortfolioService service = new PortfolioService(repository);
        Asset cash = service.ensureTryCashAsset();
        repository.saveTransaction(transaction(contributor.id(), cash.id(), TransactionType.ADD, "1000", "1"));

        assertThrows(IllegalArgumentException.class, () -> service.withdrawCash(withdrawer.id(),
                new BigDecimal("100"), LocalDate.now(), "  "));
        assertThrows(IllegalArgumentException.class, () -> service.withdrawCash(withdrawer.id(),
                new BigDecimal("400"), LocalDate.now(), "Karşılayan seçilmemiş çekim"));
        service.withdrawCash(withdrawer.id(), contributor.id(), new BigDecimal("400"),
                LocalDate.now(), "Ortak kasadan çekim");
        PortfolioOverview overview = service.overview();
        MemberAllocation withdrawerAllocation = overview.memberAllocations().stream()
                .filter(item -> item.member().id().equals(withdrawer.id())).findFirst().orElseThrow();
        MemberAllocation contributorAllocation = overview.memberAllocations().stream()
                .filter(item -> item.member().id().equals(contributor.id())).findFirst().orElseThrow();

        assertEquals(new BigDecimal("600"), service.totalAvailableQuantity(cash.id()));
        PortfolioTransaction withdrawal = repository.findTransactions().stream()
                .filter(item -> item.type() == TransactionType.REMOVE).findFirst().orElseThrow();
        assertEquals(new BigDecimal("1000"), service.totalAvailableQuantity(cash.id(), withdrawal.id()));
        assertEquals(BigDecimal.ZERO, service.availableQuantity(withdrawer.id(), cash.id(), null));
        assertEquals(new BigDecimal("600"), service.availableQuantity(contributor.id(), cash.id(), null));
        assertEquals(BigDecimal.ZERO, withdrawerAllocation.currentValue());
        assertEquals(new BigDecimal("-400"), withdrawerAllocation.netContribution());
        assertEquals(new BigDecimal("1000"), contributorAllocation.netContribution());
        assertEquals(new BigDecimal("600.00"), overview.totalValue());
        assertEquals(new BigDecimal("600.00"), overview.netContribution());
        List<PortfolioTransaction> coverage = repository.findTransactions().stream()
                .filter(item -> item.type() == TransactionType.CASH_COVER_OUT
                        || item.type() == TransactionType.CASH_COVER_IN).toList();
        assertEquals(2, coverage.size());
        assertEquals(BigDecimal.ZERO, coverage.stream().map(PortfolioTransaction::signedContribution)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        assertEquals(2, coverage.stream().filter(item -> withdrawal.id().equals(item.sourceTransactionId())).count());
        assertThrows(IllegalArgumentException.class, () -> service.withdrawCash(withdrawer.id(), contributor.id(),
                new BigDecimal("700"), LocalDate.now(), "Ortak kasa limitini aşan çekim"));
    }

    @Test
    void foreignCurrencyCanBeSoldIntoTryCash() {
        FamilyMember member = new FamilyMember(UUID.randomUUID(), "Döviz Üyesi", "#46B692", true, Instant.now());
        Asset usd = new Asset(UUID.randomUUID(), "USD", "Amerikan Doları", AssetType.CASH, "USD",
                QuoteProviderType.MANUAL, "USD", new BigDecimal("32"), new BigDecimal("31"), null, true);
        HanedanRepository repository = repository();
        repository.saveMember(member);
        repository.saveAsset(usd);
        repository.saveTransaction(transaction(member.id(), usd.id(), TransactionType.ADD, "100", "30"));
        PortfolioService service = new PortfolioService(repository);

        service.sellAsset(member.id(), usd.id(), new BigDecimal("25"), new BigDecimal("32"),
                LocalDate.now(), "USD bozdurma");
        PortfolioOverview overview = service.overview();

        assertEquals(new BigDecimal("800.00"), allocation(overview, AssetType.CASH).subtract(
                overview.positions().stream().filter(item -> item.asset().id().equals(usd.id()))
                        .findFirst().orElseThrow().currentValue()).setScale(2));
        assertEquals(new BigDecimal("3000.00"), overview.netContribution());
        assertEquals(new BigDecimal("75"), service.availableQuantity(member.id(), usd.id(), null));
    }

    @Test
    void soldAssetProceedsCanFundTermDepositWithoutCreatingNewContribution() {
        FamilyMember member = new FamilyMember(UUID.randomUUID(), "Vadeye Geçen Üye", "#E3B75F", true, Instant.now());
        Asset stock = asset("SAT", AssetType.STOCK, "100");
        Asset deposit = termDeposit(TermPeriod.DAILY, "36.5");
        HanedanRepository repository = repository();
        repository.saveMember(member);
        repository.saveAsset(stock);
        repository.saveAsset(deposit);
        repository.saveTransaction(transaction(member.id(), stock.id(), TransactionType.ADD, "10", "80"));
        PortfolioService service = new PortfolioService(repository);

        service.sellAsset(member.id(), stock.id(), new BigDecimal("10"), new BigDecimal("120"),
                LocalDate.now(), "Hisse satışı");
        service.fundTermDepositFromCash(member.id(), deposit.id(), new BigDecimal("1000"),
                LocalDate.now(), "Satış geliri vadeye");
        PortfolioOverview overview = service.overview();
        TermDepositAccount account = service.termDepositAccounts(LocalDate.now()).get(0);

        assertEquals(new BigDecimal("800.00"), overview.netContribution());
        assertEquals(new BigDecimal("1200.00"), overview.totalValue());
        assertEquals(new BigDecimal("1000.00"), account.principal());
        Asset tryCash = repository.findAssets().stream()
                .filter(item -> item.symbol().equals("TRY")).findFirst().orElseThrow();
        assertEquals(new BigDecimal("200"), service.availableQuantity(member.id(), tryCash.id(), null));
        List<PortfolioTransaction> transfers = repository.findTransactions().stream()
                .filter(item -> item.type() == TransactionType.TERM_FUND_CASH_OUT
                        || item.type() == TransactionType.TERM_FUND_IN).toList();
        assertEquals(2, transfers.size());
        PortfolioTransaction cashOut = transfers.stream()
                .filter(item -> item.type() == TransactionType.TERM_FUND_CASH_OUT).findFirst().orElseThrow();
        PortfolioTransaction termIn = transfers.stream()
                .filter(item -> item.type() == TransactionType.TERM_FUND_IN).findFirst().orElseThrow();
        assertEquals(cashOut.id(), termIn.sourceTransactionId());
        assertEquals(BigDecimal.ZERO, transfers.stream().map(PortfolioTransaction::signedContribution)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    @Test
    void termFundingCannotExceedCommonTryWhenAnotherMemberHasNegativeCash() {
        FamilyMember contributor = new FamilyMember(UUID.randomUUID(), "Vadeye Aktaran", "#E3B75F", true, Instant.now());
        FamilyMember withdrawer = new FamilyMember(UUID.randomUUID(), "Ortak Kasadan Çeken", "#5B8DEF", true, Instant.now());
        Asset deposit = termDeposit(TermPeriod.DAILY, "36.5");
        HanedanRepository repository = repository();
        repository.saveMember(contributor);
        repository.saveMember(withdrawer);
        repository.saveAsset(deposit);
        PortfolioService service = new PortfolioService(repository);
        Asset cash = service.ensureTryCashAsset();
        repository.saveTransaction(transaction(contributor.id(), cash.id(), TransactionType.ADD, "1000", "1"));
        LocalDate monday = LocalDate.of(2026, 1, 5);

        repository.saveTransaction(transaction(withdrawer.id(), cash.id(), TransactionType.REMOVE, "400", "1", monday));

        assertEquals(new BigDecimal("1000"), service.availableQuantity(contributor.id(), cash.id(), null));
        assertEquals(new BigDecimal("600"), service.totalAvailableQuantity(cash.id()));
        assertThrows(IllegalArgumentException.class, () -> service.fundTermDepositFromCash(
                contributor.id(), deposit.id(), new BigDecimal("700"), monday, "Ortak limiti aşan aktarım"));

        service.fundTermDepositFromCash(contributor.id(), deposit.id(), new BigDecimal("600"),
                monday, "Ortak kasada kalan tutar");

        assertEquals(BigDecimal.ZERO, service.totalAvailableQuantity(cash.id()));
        assertEquals(new BigDecimal("400"), service.availableQuantity(contributor.id(), cash.id(), null));
        assertEquals(new BigDecimal("600.00"), service.termDepositAccounts(monday).get(0).principal());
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

    private HanedanRepository repository() {
        Database database = new Database(tempDirectory);
        database.initialize();
        return new HanedanRepository(database);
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
