package com.hanedan.app.persistence;

import com.hanedan.app.domain.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class HanedanRepositoryTest {
    @TempDir
    Path tempDirectory;

    @Test
    void initializesAnEmptyPrivatePortfolio() {
        Database database = new Database(tempDirectory);
        database.initialize();
        HanedanRepository repository = new HanedanRepository(database);

        assertTrue(repository.findMembers().isEmpty());
        assertTrue(repository.findAssets().isEmpty());
        assertTrue(repository.findTransactions().isEmpty());

        database.initialize();

        assertTrue(repository.findMembers().isEmpty());
        assertTrue(repository.findAssets().isEmpty());
        assertTrue(repository.findTransactions().isEmpty());
    }

    @Test
    void persistsAnnualRateAndTermDepositSettings() {
        Database database = new Database(tempDirectory);
        database.initialize();
        HanedanRepository repository = new HanedanRepository(database);
        Asset deposit = new Asset(UUID.randomUUID(), "TEST_VADE", "Test Vadeli TL",
                AssetType.TERM_DEPOSIT, "TRY", QuoteProviderType.MANUAL, "TEST_VADE",
                BigDecimal.ONE, BigDecimal.ONE, null, true,
                new TermDepositTerms(TermPeriod.THIRTY_TWO_DAYS, new BigDecimal("41.25"),
                        TermDepositTerms.DEFAULT_WITHHOLDING_RATE));

        repository.saveAsset(deposit);
        Asset saved = repository.findAsset(deposit.id()).orElseThrow();

        assertEquals(TermPeriod.THIRTY_TWO_DAYS, saved.termDepositTerms().period());
        assertEquals(new BigDecimal("41.25"), saved.termDepositTerms().annualInterestRate());
        assertEquals(new BigDecimal("17.5"), saved.termDepositTerms().withholdingRate());
    }

    @Test
    void persistsLedgerAndArchivesReferencedRecords() {
        Database database = new Database(tempDirectory);
        database.initialize();
        HanedanRepository repository = new HanedanRepository(database);
        FamilyMember member = new FamilyMember(UUID.randomUUID(), "Test Üye", "#E06C9F", true, Instant.now());
        Asset asset = new Asset(UUID.randomUUID(), "TRY", "Türk Lirası", AssetType.CASH, "TRY",
                QuoteProviderType.MANUAL, "TRY", BigDecimal.ONE, BigDecimal.ONE, null, true);
        repository.saveMember(member);
        repository.saveAsset(asset);
        PortfolioTransaction transaction = new PortfolioTransaction(UUID.randomUUID(), member.id(), asset.id(),
                TransactionType.ADD, new BigDecimal("1250"), BigDecimal.ONE, LocalDate.now(), "Test katkısı", Instant.now());
        repository.saveTransaction(transaction);

        assertEquals(1, repository.findTransactions().size());
        assertEquals("Test katkısı", repository.findTransactions().get(0).note());
        assertTrue(repository.archiveOrDeleteMember(member.id()));
        assertFalse(repository.findMember(member.id()).orElseThrow().active());
        assertTrue(repository.archiveOrDeleteAsset(asset.id()));
        assertFalse(repository.findAsset(asset.id()).orElseThrow().active());
    }

    @Test
    void persistsLinkedLedgerEntriesAtomically() {
        Database database = new Database(tempDirectory);
        database.initialize();
        HanedanRepository repository = new HanedanRepository(database);
        FamilyMember member = new FamilyMember(UUID.randomUUID(), "Satış Üyesi", "#5B8DEF", true, Instant.now());
        Asset asset = new Asset(UUID.randomUUID(), "TEST", "Test Varlığı", AssetType.STOCK, "TRY",
                QuoteProviderType.MANUAL, "TEST", BigDecimal.TEN, BigDecimal.TEN, null, true);
        Asset cash = new Asset(UUID.randomUUID(), "TRY", "Türk Lirası", AssetType.CASH, "TRY",
                QuoteProviderType.MANUAL, "TRY", BigDecimal.ONE, BigDecimal.ONE, null, true);
        repository.saveMember(member);
        repository.saveAsset(asset);
        repository.saveAsset(cash);
        PortfolioTransaction sale = new PortfolioTransaction(UUID.randomUUID(), member.id(), asset.id(),
                TransactionType.SALE_OUT, BigDecimal.ONE, BigDecimal.TEN, LocalDate.now(), "Satış", Instant.now());
        PortfolioTransaction cashIn = new PortfolioTransaction(UUID.randomUUID(), member.id(), cash.id(),
                TransactionType.SALE_CASH_IN, BigDecimal.TEN, BigDecimal.ONE, LocalDate.now(),
                "Satış bedeli", Instant.now(), sale.id());

        repository.saveTransactions(List.of(sale, cashIn));

        List<PortfolioTransaction> saved = repository.findTransactions();
        assertEquals(2, saved.size());
        assertEquals(sale.id(), saved.stream().filter(item -> item.type() == TransactionType.SALE_CASH_IN)
                .findFirst().orElseThrow().sourceTransactionId());
    }

    @Test
    void upsertsDailyPortfolioAndAssetSnapshots() {
        Database database = new Database(tempDirectory);
        database.initialize();
        HanedanRepository repository = new HanedanRepository(database);
        LocalDate date = LocalDate.of(2026, 7, 27);

        repository.saveSnapshot(new PortfolioSnapshot(date, new BigDecimal("100"), new BigDecimal("90")),
                List.of(new AssetSnapshot(date, AssetType.CASH, new BigDecimal("100"))));
        repository.saveSnapshot(new PortfolioSnapshot(date, new BigDecimal("120"), new BigDecimal("90")),
                List.of(new AssetSnapshot(date, AssetType.CASH, new BigDecimal("120"))));

        assertEquals(1, repository.findPortfolioSnapshots().size());
        assertEquals(new BigDecimal("120"), repository.findPortfolioSnapshots().get(0).totalValue());
        assertEquals(new BigDecimal("120"), repository.findAssetSnapshots(AssetType.CASH).get(0).totalValue());
    }

}
