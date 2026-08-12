package com.hanedan.app.service;

import com.hanedan.app.domain.*;
import com.hanedan.app.persistence.HanedanRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class PortfolioService {
    private final HanedanRepository repository;

    public PortfolioService(HanedanRepository repository) {
        this.repository = repository;
    }

    public synchronized PortfolioOverview overview() {
        settleMaturedTermInterest(LocalDate.now());
        return calculate(repository.findMembers(), repository.findAssets(), repository.findTransactions());
    }

    public static PortfolioOverview calculate(List<FamilyMember> members, List<Asset> assets,
                                               List<PortfolioTransaction> transactions) {
        return calculate(members, assets, transactions, LocalDate.now());
    }

    static PortfolioOverview calculate(List<FamilyMember> members, List<Asset> assets,
                                       List<PortfolioTransaction> transactions, LocalDate valuationDate) {
        Map<UUID, FamilyMember> membersById = members.stream()
                .collect(Collectors.toMap(FamilyMember::id, Function.identity()));
        Map<UUID, Asset> assetsById = assets.stream()
                .collect(Collectors.toMap(Asset::id, Function.identity()));

        Map<UUID, BigDecimal> quantitiesByAsset = new HashMap<>();
        Map<UUID, BigDecimal> contributionByAsset = new HashMap<>();
        Map<UUID, BigDecimal> valueByMember = new HashMap<>();
        Map<UUID, BigDecimal> contributionByMember = new HashMap<>();
        Map<UUID, BigDecimal> monthContributionByMember = new HashMap<>();
        Map<MemberAssetKey, List<PortfolioTransaction>> termTransactions = new HashMap<>();
        BigDecimal monthContribution = BigDecimal.ZERO;
        YearMonth currentMonth = YearMonth.from(valuationDate);

        for (PortfolioTransaction transaction : transactions) {
            if (!assetsById.containsKey(transaction.assetId()) || !membersById.containsKey(transaction.memberId())) continue;
            quantitiesByAsset.merge(transaction.assetId(), transaction.signedQuantity(), BigDecimal::add);
            contributionByAsset.merge(transaction.assetId(), transaction.signedContribution(), BigDecimal::add);
            contributionByMember.merge(transaction.memberId(), transaction.signedContribution(), BigDecimal::add);
            Asset transactionAsset = assetsById.get(transaction.assetId());
            if (transactionAsset.type() == AssetType.TERM_DEPOSIT) {
                termTransactions.computeIfAbsent(new MemberAssetKey(transaction.memberId(), transaction.assetId()),
                        ignored -> new ArrayList<>()).add(transaction);
            }
            if (YearMonth.from(transaction.transactionDate()).equals(currentMonth)) {
                monthContribution = monthContribution.add(transaction.signedContribution());
                monthContributionByMember.merge(transaction.memberId(), transaction.signedContribution(), BigDecimal::add);
            }
        }

        List<AssetPosition> positions = new ArrayList<>();
        Map<AssetType, BigDecimal> valuesByType = new EnumMap<>(AssetType.class);
        Map<UUID, BigDecimal> termValueByAsset = new HashMap<>();
        for (Map.Entry<MemberAssetKey, List<PortfolioTransaction>> entry : termTransactions.entrySet()) {
            Asset asset = assetsById.get(entry.getKey().assetId());
            BigDecimal currentValue = termDepositCurrentValue(entry.getValue(), asset.termDepositTerms(), valuationDate);
            valueByMember.merge(entry.getKey().memberId(), currentValue, BigDecimal::add);
            termValueByAsset.merge(entry.getKey().assetId(), currentValue, BigDecimal::add);
        }
        for (Asset asset : assets) {
            BigDecimal quantity = quantitiesByAsset.getOrDefault(asset.id(), BigDecimal.ZERO);
            BigDecimal currentValue = asset.type() == AssetType.TERM_DEPOSIT
                    ? termValueByAsset.getOrDefault(asset.id(), BigDecimal.ZERO)
                    : quantity.multiply(asset.currentPriceTry());
            BigDecimal contribution = contributionByAsset.getOrDefault(asset.id(), BigDecimal.ZERO);
            positions.add(new AssetPosition(asset, quantity, currentValue, contribution));
            valuesByType.merge(asset.type(), currentValue, BigDecimal::add);
        }

        for (PortfolioTransaction transaction : transactions) {
            Asset asset = assetsById.get(transaction.assetId());
            if (asset == null) continue;
            if (asset.type() == AssetType.TERM_DEPOSIT) continue;
            BigDecimal currentValue = transaction.signedQuantity().multiply(asset.currentPriceTry());
            valueByMember.merge(transaction.memberId(), currentValue, BigDecimal::add);
        }

        List<MemberAllocation> memberAllocations = members.stream()
                .map(member -> new MemberAllocation(member,
                        valueByMember.getOrDefault(member.id(), BigDecimal.ZERO),
                        contributionByMember.getOrDefault(member.id(), BigDecimal.ZERO),
                        monthContributionByMember.getOrDefault(member.id(), BigDecimal.ZERO)))
                .sorted(Comparator.comparing(MemberAllocation::currentValue).reversed())
                .toList();

        List<AssetAllocation> assetAllocations = Arrays.stream(AssetType.values())
                .map(type -> new AssetAllocation(type, valuesByType.getOrDefault(type, BigDecimal.ZERO)))
                .sorted(Comparator.comparing(AssetAllocation::currentValue).reversed())
                .toList();

        positions.sort(Comparator.comparing(AssetPosition::currentValue).reversed());
        BigDecimal totalValue = valuesByType.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal netContribution = contributionByMember.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        return new PortfolioOverview(money(totalValue), money(netContribution), money(totalValue.subtract(netContribution)),
                money(monthContribution), memberAllocations, assetAllocations, positions);
    }

    private static BigDecimal termDepositCurrentValue(List<PortfolioTransaction> transactions,
                                                      TermDepositTerms terms, LocalDate valuationDate) {
        return termDepositLots(transactions, valuationDate).stream()
                .filter(lot -> lot.remainingQuantity.signum() > 0)
                .map(lot -> currentLotBalance(lot, terms, valuationDate))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BigDecimal currentLotBalance(DepositLot lot, TermDepositTerms terms,
                                                LocalDate valuationDate) {
        BigDecimal principal = lot.remainingQuantity.multiply(lot.unitPriceTry);
        return terms.balanceWithAutomaticRenewal(principal, lot.startDate, valuationDate);
    }

    private static List<DepositLot> termDepositLots(List<PortfolioTransaction> transactions,
                                                    LocalDate valuationDate) {
        Deque<DepositLot> openLots = new ArrayDeque<>();
        List<DepositLot> allLots = new ArrayList<>();
        transactions.stream()
                .filter(transaction -> !transaction.transactionDate().isAfter(valuationDate))
                .sorted(Comparator.comparing(PortfolioTransaction::transactionDate)
                        .thenComparing(PortfolioTransaction::createdAt))
                .forEach(transaction -> {
                    if (transaction.type() == TransactionType.ADD
                            || transaction.type() == TransactionType.TERM_FUND_IN) {
                        DepositLot lot = new DepositLot(transaction);
                        openLots.addLast(lot);
                        allLots.add(lot);
                        return;
                    }
                    BigDecimal quantityToRemove = transaction.quantity();
                    while (quantityToRemove.signum() > 0 && !openLots.isEmpty()) {
                        DepositLot lot = openLots.peekFirst();
                        BigDecimal removed = quantityToRemove.min(lot.remainingQuantity);
                        lot.remove(removed, transaction.transactionDate());
                        quantityToRemove = quantityToRemove.subtract(removed);
                        if (lot.remainingQuantity.signum() == 0) openLots.removeFirst();
                    }
                });
        return allLots;
    }

    private record MemberAssetKey(UUID memberId, UUID assetId) { }

    private static final class DepositLot {
        private final PortfolioTransaction source;
        private final BigDecimal initialQuantity;
        private BigDecimal remainingQuantity;
        private final BigDecimal unitPriceTry;
        private final LocalDate startDate;
        private final List<LotRemoval> removals = new ArrayList<>();

        private DepositLot(PortfolioTransaction source) {
            this.source = source;
            this.initialQuantity = source.quantity();
            this.remainingQuantity = source.quantity();
            this.unitPriceTry = source.unitPriceTry();
            this.startDate = source.transactionDate();
        }

        private void remove(BigDecimal quantity, LocalDate date) {
            remainingQuantity = remainingQuantity.subtract(quantity);
            removals.add(new LotRemoval(date, quantity));
        }

        private BigDecimal quantityAt(LocalDate date) {
            BigDecimal removed = removals.stream()
                    .filter(removal -> !removal.date().isAfter(date))
                    .map(LotRemoval::quantity)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            return initialQuantity.subtract(removed).max(BigDecimal.ZERO);
        }
    }

    private record LotRemoval(LocalDate date, BigDecimal quantity) { }

    public synchronized Asset ensureTryCashAsset() {
        Optional<Asset> existing = repository.findAssets().stream()
                .filter(asset -> asset.type() == AssetType.CASH)
                .filter(asset -> asset.symbol().equalsIgnoreCase("TRY"))
                .filter(asset -> asset.currency().equalsIgnoreCase("TRY"))
                .findFirst();
        if (existing.isPresent()) {
            Asset asset = existing.get();
            if (asset.active() && asset.currentPriceTry().compareTo(BigDecimal.ONE) == 0) return asset;
            Asset normalized = new Asset(asset.id(), asset.symbol(), asset.name(), AssetType.CASH, "TRY",
                    QuoteProviderType.MANUAL, "TRY", BigDecimal.ONE, BigDecimal.ONE,
                    asset.lastUpdated(), true);
            repository.saveAsset(normalized);
            return normalized;
        }
        Asset cash = new Asset(UUID.nameUUIDFromBytes("hanedan:cash:TRY".getBytes(StandardCharsets.UTF_8)),
                "TRY", "Türk Lirası", AssetType.CASH, "TRY", QuoteProviderType.MANUAL, "TRY",
                BigDecimal.ONE, BigDecimal.ONE, null, true);
        repository.saveAsset(cash);
        return cash;
    }

    public synchronized void sellAsset(UUID memberId, UUID assetId, BigDecimal quantity,
                                       BigDecimal unitPriceTry, LocalDate transactionDate, String note) {
        Objects.requireNonNull(memberId, "memberId");
        Objects.requireNonNull(assetId, "assetId");
        Objects.requireNonNull(transactionDate, "transactionDate");
        requirePositive(quantity, "Satış miktarı");
        requirePositive(unitPriceTry, "Satış fiyatı");
        repository.findMember(memberId).orElseThrow(() -> new IllegalArgumentException("Aile üyesi bulunamadı."));
        Asset soldAsset = repository.findAsset(assetId)
                .orElseThrow(() -> new IllegalArgumentException("Satılacak varlık bulunamadı."));
        if (soldAsset.type() == AssetType.TERM_DEPOSIT || isTryCash(soldAsset)) {
            throw new IllegalArgumentException("TRY nakit ve vadeli TL bu satış akışında kullanılamaz.");
        }
        BigDecimal available = availableQuantity(memberId, assetId, null);
        if (quantity.compareTo(available) > 0) {
            throw new IllegalArgumentException("Satılabilir miktar " + available.stripTrailingZeros().toPlainString()
                    + " ile sınırlıdır.");
        }

        Asset cash = ensureTryCashAsset();
        BigDecimal proceeds = quantity.multiply(unitPriceTry);
        UUID saleId = UUID.randomUUID();
        String cleanNote = note == null ? "" : note.strip();
        String saleNote = cleanNote.isBlank() ? "Satış → TRY" : cleanNote + " · Satış → TRY";
        String cashNote = soldAsset.symbol() + " satış bedeli" + (cleanNote.isBlank() ? "" : " · " + cleanNote);
        Instant createdAt = Instant.now();
        PortfolioTransaction sale = new PortfolioTransaction(saleId, memberId, assetId,
                TransactionType.SALE_OUT, quantity, unitPriceTry, transactionDate, saleNote, createdAt, null);
        PortfolioTransaction cashIn = new PortfolioTransaction(UUID.randomUUID(), memberId, cash.id(),
                TransactionType.SALE_CASH_IN, proceeds, BigDecimal.ONE, transactionDate, cashNote,
                createdAt.plusNanos(1), saleId);
        repository.saveTransactions(List.of(sale, cashIn));
    }

    public synchronized void withdrawCash(UUID memberId, UUID coveringMemberId, BigDecimal amount,
                                          LocalDate transactionDate, String note) {
        Objects.requireNonNull(memberId, "memberId");
        Objects.requireNonNull(transactionDate, "transactionDate");
        requirePositive(amount, "Çekilecek tutar");
        String cleanNote = note == null ? "" : note.strip();
        if (cleanNote.isBlank()) {
            throw new IllegalArgumentException("Çekimin nereye veya ne için yapıldığını açıklamak zorunludur.");
        }
        FamilyMember withdrawingMember = repository.findMember(memberId)
                .orElseThrow(() -> new IllegalArgumentException("Aile üyesi bulunamadı."));
        Asset cash = ensureTryCashAsset();
        BigDecimal commonCash = totalAvailableQuantity(cash.id());
        if (amount.compareTo(commonCash) > 0) {
            throw new IllegalArgumentException("Ortak kasadaki çekilebilir TRY bakiyesi "
                    + commonCash.setScale(2, RoundingMode.HALF_UP).toPlainString() + " TL ile sınırlıdır.");
        }
        BigDecimal memberCash = availableQuantity(memberId, cash.id(), null);
        BigDecimal ownCashUsed = memberCash.max(BigDecimal.ZERO).min(amount);
        BigDecimal coverAmount = amount.subtract(ownCashUsed);
        UUID withdrawalId = UUID.randomUUID();
        Instant createdAt = Instant.now();
        PortfolioTransaction withdrawal = new PortfolioTransaction(withdrawalId, memberId, cash.id(),
                TransactionType.REMOVE, amount, BigDecimal.ONE, transactionDate,
                cleanNote, createdAt, null);
        if (coverAmount.signum() == 0) {
            repository.saveTransaction(withdrawal);
            return;
        }
        if (coveringMemberId == null || coveringMemberId.equals(memberId)) {
            throw new IllegalArgumentException("Kişinin TRY bakiyesi yetersiz; eksik tutarı karşılayacak farklı bir aile üyesi seçilmelidir.");
        }
        FamilyMember coveringMember = repository.findMember(coveringMemberId)
                .orElseThrow(() -> new IllegalArgumentException("Eksik tutarı karşılayacak aile üyesi bulunamadı."));
        BigDecimal coveringCash = availableQuantity(coveringMemberId, cash.id(), null);
        if (coverAmount.compareTo(coveringCash) > 0) {
            throw new IllegalArgumentException("Seçilen kişinin karşılayabileceği TRY bakiyesi "
                    + coveringCash.setScale(2, RoundingMode.HALF_UP).toPlainString() + " TL ile sınırlıdır.");
        }
        String coverOutNote = withdrawingMember.name() + " çekimi için TRY karşılama · " + cleanNote;
        String coverInNote = coveringMember.name() + " tarafından karşılanan TRY · " + cleanNote;
        PortfolioTransaction coverOut = new PortfolioTransaction(UUID.randomUUID(), coveringMemberId, cash.id(),
                TransactionType.CASH_COVER_OUT, coverAmount, BigDecimal.ONE, transactionDate,
                coverOutNote, createdAt.plusNanos(1), withdrawalId);
        PortfolioTransaction coverIn = new PortfolioTransaction(UUID.randomUUID(), memberId, cash.id(),
                TransactionType.CASH_COVER_IN, coverAmount, BigDecimal.ONE, transactionDate,
                coverInNote, createdAt.plusNanos(2), withdrawalId);
        repository.saveTransactions(List.of(withdrawal, coverOut, coverIn));
    }

    public synchronized void withdrawCash(UUID memberId, BigDecimal amount,
                                          LocalDate transactionDate, String note) {
        withdrawCash(memberId, null, amount, transactionDate, note);
    }

    public synchronized boolean settleMaturedTermInterest(LocalDate valuationDate) {
        Objects.requireNonNull(valuationDate, "valuationDate");
        List<Asset> assets = repository.findAssets();
        Map<UUID, Asset> termAssets = assets.stream()
                .filter(asset -> asset.type() == AssetType.TERM_DEPOSIT)
                .filter(asset -> asset.termDepositTerms().period() != TermPeriod.DAILY)
                .collect(Collectors.toMap(Asset::id, Function.identity()));
        if (termAssets.isEmpty()) return false;

        List<PortfolioTransaction> transactions = repository.findTransactions();
        Map<UUID, LocalDate> lastSettlementBySource = transactions.stream()
                .filter(transaction -> transaction.type() == TransactionType.TERM_INTEREST)
                .filter(transaction -> transaction.sourceTransactionId() != null)
                .collect(Collectors.toMap(PortfolioTransaction::sourceTransactionId,
                        PortfolioTransaction::transactionDate,
                        (first, second) -> first.isAfter(second) ? first : second));
        Map<MemberAssetKey, List<PortfolioTransaction>> byTermPosition = transactions.stream()
                .filter(transaction -> termAssets.containsKey(transaction.assetId()))
                .collect(Collectors.groupingBy(transaction ->
                        new MemberAssetKey(transaction.memberId(), transaction.assetId())));

        List<PendingInterest> pending = new ArrayList<>();
        for (Map.Entry<MemberAssetKey, List<PortfolioTransaction>> entry : byTermPosition.entrySet()) {
            Asset asset = termAssets.get(entry.getKey().assetId());
            TermDepositTerms terms = asset.termDepositTerms();
            for (DepositLot lot : termDepositLots(entry.getValue(), valuationDate)) {
                LocalDate periodEnd = Optional.ofNullable(lastSettlementBySource.get(lot.source.id()))
                        .map(date -> date.plusDays(terms.period().days()))
                        .orElse(lot.startDate.plusDays(terms.period().days()));
                BigDecimal totalInterest = BigDecimal.ZERO;
                int completedPeriods = 0;
                LocalDate latestPeriodEnd = null;
                while (!periodEnd.isAfter(valuationDate)) {
                    BigDecimal principal = lot.quantityAt(periodEnd).multiply(lot.unitPriceTry);
                    if (principal.signum() > 0) {
                        totalInterest = totalInterest.add(terms.netInterest(principal,
                                periodEnd.minusDays(terms.period().days()), periodEnd));
                        completedPeriods++;
                        latestPeriodEnd = periodEnd;
                    }
                    periodEnd = periodEnd.plusDays(terms.period().days());
                }
                if (totalInterest.signum() > 0 && latestPeriodEnd != null) {
                    pending.add(new PendingInterest(lot, asset, totalInterest, completedPeriods, latestPeriodEnd));
                }
            }
        }
        if (pending.isEmpty()) return false;

        Asset cash = ensureTryCashAsset();
        Instant createdAt = Instant.now();
        List<PortfolioTransaction> credits = new ArrayList<>();
        for (int index = 0; index < pending.size(); index++) {
            PendingInterest item = pending.get(index);
            String key = "hanedan:term-interest:" + item.lot().source.id() + ":" + item.periodEnd();
            String note = item.asset().symbol() + " vade faizi · " + item.completedPeriods()
                    + " tamamlanan dönem";
            credits.add(new PortfolioTransaction(UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)),
                    item.lot().source.memberId(), cash.id(), TransactionType.TERM_INTEREST,
                    item.interest(), BigDecimal.ONE, item.periodEnd(), note,
                    createdAt.plusNanos(index), item.lot().source.id()));
        }
        repository.saveTransactions(credits);
        return true;
    }

    public synchronized List<TermDepositAccount> termDepositAccounts(LocalDate valuationDate) {
        Objects.requireNonNull(valuationDate, "valuationDate");
        settleMaturedTermInterest(valuationDate);
        List<FamilyMember> members = repository.findMembers();
        List<Asset> assets = repository.findAssets();
        List<PortfolioTransaction> transactions = repository.findTransactions();
        Map<UUID, FamilyMember> membersById = members.stream()
                .collect(Collectors.toMap(FamilyMember::id, Function.identity()));
        Map<UUID, Asset> termAssets = assets.stream()
                .filter(asset -> asset.type() == AssetType.TERM_DEPOSIT)
                .collect(Collectors.toMap(Asset::id, Function.identity()));
        Map<MemberAssetKey, List<PortfolioTransaction>> byAccount = transactions.stream()
                .filter(transaction -> termAssets.containsKey(transaction.assetId()))
                .collect(Collectors.groupingBy(transaction ->
                        new MemberAssetKey(transaction.memberId(), transaction.assetId())));

        List<TermDepositAccount> result = new ArrayList<>();
        for (Map.Entry<MemberAssetKey, List<PortfolioTransaction>> entry : byAccount.entrySet()) {
            FamilyMember member = membersById.get(entry.getKey().memberId());
            Asset asset = termAssets.get(entry.getKey().assetId());
            if (member == null || asset == null) continue;
            TermDepositTerms terms = asset.termDepositTerms();
            List<DepositLot> lots = termDepositLots(entry.getValue(), valuationDate).stream()
                    .filter(lot -> lot.remainingQuantity.signum() > 0).toList();
            if (lots.isEmpty()) continue;
            BigDecimal principal = lots.stream()
                    .map(lot -> lot.remainingQuantity.multiply(lot.unitPriceTry))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal currentBalance = lots.stream()
                    .map(lot -> currentLotBalance(lot, terms, valuationDate))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal expectedBalance = lots.stream()
                    .map(lot -> terms.expectedBalanceAtNextResult(
                            lot.remainingQuantity.multiply(lot.unitPriceTry), lot.startDate, valuationDate))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            LocalDate nextResult = lots.stream()
                    .map(lot -> terms.nextResultDate(lot.startDate, valuationDate))
                    .min(LocalDate::compareTo).orElseThrow();
            result.add(new TermDepositAccount(member, asset, money(principal), money(currentBalance),
                    money(currentBalance.subtract(principal)), nextResult, money(expectedBalance)));
        }
        result.sort(Comparator.comparing(TermDepositAccount::currentBalance).reversed());
        return result;
    }

    public synchronized void closeTermDeposit(UUID memberId, UUID assetId, LocalDate transactionDate,
                                              String note) {
        Objects.requireNonNull(memberId, "memberId");
        Objects.requireNonNull(assetId, "assetId");
        Objects.requireNonNull(transactionDate, "transactionDate");
        repository.findMember(memberId).orElseThrow(() -> new IllegalArgumentException("Aile üyesi bulunamadı."));
        Asset asset = repository.findAsset(assetId)
                .orElseThrow(() -> new IllegalArgumentException("Vadeli hesap bulunamadı."));
        if (asset.type() != AssetType.TERM_DEPOSIT) {
            throw new IllegalArgumentException("Yalnızca vadeli TL hesabı bu akıştan satılabilir.");
        }
        if (asset.termDepositTerms().period() == TermPeriod.DAILY
                && !TermDepositTerms.isBankBusinessDay(transactionDate)) {
            throw new IllegalArgumentException("Günlük vade hafta sonu bozulamaz; para pazartesi sonucuna kadar vadede kalır.");
        }
        settleMaturedTermInterest(transactionDate);
        List<PortfolioTransaction> accountTransactions = repository.findTransactions().stream()
                .filter(transaction -> transaction.memberId().equals(memberId))
                .filter(transaction -> transaction.assetId().equals(assetId)).toList();
        List<DepositLot> lots = termDepositLots(accountTransactions, transactionDate).stream()
                .filter(lot -> lot.remainingQuantity.signum() > 0).toList();
        if (lots.isEmpty()) throw new IllegalArgumentException("Satılabilecek vadeli bakiye bulunmuyor.");
        BigDecimal quantity = lots.stream().map(lot -> lot.remainingQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal balance = lots.stream()
                .map(lot -> currentLotBalance(lot, asset.termDepositTerms(), transactionDate))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        Asset cash = ensureTryCashAsset();
        UUID closeId = UUID.randomUUID();
        String cleanNote = note == null ? "" : note.strip();
        String closeNote = asset.symbol() + " vadeli hesap satışı → TRY"
                + (cleanNote.isBlank() ? "" : " · " + cleanNote);
        Instant createdAt = Instant.now();
        PortfolioTransaction close = new PortfolioTransaction(closeId, memberId, assetId,
                TransactionType.TERM_CLOSE_OUT, quantity, BigDecimal.ONE, transactionDate,
                closeNote, createdAt, null);
        PortfolioTransaction cashIn = new PortfolioTransaction(UUID.randomUUID(), memberId, cash.id(),
                TransactionType.TERM_CLOSE_CASH_IN, balance, BigDecimal.ONE, transactionDate,
                asset.symbol() + " vadeli satış bedeli", createdAt.plusNanos(1), closeId);
        repository.saveTransactions(List.of(close, cashIn));
    }

    public synchronized void fundTermDepositFromCash(UUID memberId, UUID assetId, BigDecimal amount,
                                                     LocalDate transactionDate, String note) {
        Objects.requireNonNull(memberId, "memberId");
        Objects.requireNonNull(assetId, "assetId");
        Objects.requireNonNull(transactionDate, "transactionDate");
        requirePositive(amount, "Vadeye aktarılacak tutar");
        repository.findMember(memberId).orElseThrow(() -> new IllegalArgumentException("Aile üyesi bulunamadı."));
        Asset termAsset = repository.findAsset(assetId)
                .orElseThrow(() -> new IllegalArgumentException("Vadeli hesap bulunamadı."));
        if (termAsset.type() != AssetType.TERM_DEPOSIT) {
            throw new IllegalArgumentException("Aktarım hedefi vadeli TL hesabı olmalıdır.");
        }
        if (termAsset.termDepositTerms().period() == TermPeriod.DAILY
                && !TermDepositTerms.isBankBusinessDay(transactionDate)) {
            throw new IllegalArgumentException("Günlük vadeye aktarım hafta sonu yapılamaz; başlangıç için bir iş günü seçin.");
        }
        Asset cash = ensureTryCashAsset();
        BigDecimal memberCash = availableQuantity(memberId, cash.id(), null);
        if (amount.compareTo(memberCash) > 0) {
            throw new IllegalArgumentException("Kişinin aktarılabilir TRY bakiyesi "
                    + memberCash.setScale(2, RoundingMode.HALF_UP).toPlainString() + " TL ile sınırlıdır.");
        }
        BigDecimal commonCash = totalAvailableQuantity(cash.id());
        if (amount.compareTo(commonCash) > 0) {
            throw new IllegalArgumentException("Ortak TRY kasasındaki aktarılabilir bakiye "
                    + commonCash.setScale(2, RoundingMode.HALF_UP).toPlainString() + " TL ile sınırlıdır.");
        }
        UUID cashOutId = UUID.randomUUID();
        String cleanNote = note == null ? "" : note.strip();
        String transferNote = "TRY → " + termAsset.symbol()
                + (cleanNote.isBlank() ? "" : " · " + cleanNote);
        Instant createdAt = Instant.now();
        PortfolioTransaction cashOut = new PortfolioTransaction(cashOutId, memberId, cash.id(),
                TransactionType.TERM_FUND_CASH_OUT, amount, BigDecimal.ONE, transactionDate,
                transferNote, createdAt, null);
        PortfolioTransaction termIn = new PortfolioTransaction(UUID.randomUUID(), memberId, termAsset.id(),
                TransactionType.TERM_FUND_IN, amount, BigDecimal.ONE, transactionDate,
                transferNote, createdAt.plusNanos(1), cashOutId);
        repository.saveTransactions(List.of(cashOut, termIn));
    }

    private record PendingInterest(DepositLot lot, Asset asset, BigDecimal interest,
                                   int completedPeriods, LocalDate periodEnd) { }

    private static void requirePositive(BigDecimal value, String field) {
        if (value == null || value.signum() <= 0) {
            throw new IllegalArgumentException(field + " sıfırdan büyük olmalıdır.");
        }
    }

    private static boolean isTryCash(Asset asset) {
        return asset.type() == AssetType.CASH
                && asset.symbol().equalsIgnoreCase("TRY")
                && asset.currency().equalsIgnoreCase("TRY");
    }

    public void captureTodaySnapshot() {
        PortfolioOverview overview = overview();
        LocalDate today = LocalDate.now();
        List<AssetSnapshot> categories = overview.assetAllocations().stream()
                .map(item -> new AssetSnapshot(today, item.type(), money(item.currentValue())))
                .toList();
        repository.saveSnapshot(new PortfolioSnapshot(today, overview.totalValue(), overview.netContribution()), categories);
    }

    public List<PortfolioSnapshot> history() {
        return repository.findPortfolioSnapshots();
    }

    public List<AssetSnapshot> assetHistory(AssetType type) {
        return repository.findAssetSnapshots(type);
    }

    public BigDecimal availableQuantity(UUID memberId, UUID assetId, UUID excludedTransactionId) {
        return availableQuantity(repository.findTransactions(), memberId, assetId, excludedTransactionId);
    }

    public BigDecimal totalAvailableQuantity(UUID assetId) {
        return totalAvailableQuantity(assetId, null);
    }

    public BigDecimal totalAvailableQuantity(UUID assetId, UUID excludedTransactionId) {
        return repository.findTransactions().stream()
                .filter(transaction -> transaction.assetId().equals(assetId))
                .filter(transaction -> excludedTransactionId == null
                        || !transaction.id().equals(excludedTransactionId))
                .map(PortfolioTransaction::signedQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public static BigDecimal availableQuantity(List<PortfolioTransaction> transactions, UUID memberId,
                                               UUID assetId, UUID excludedTransactionId) {
        return transactions.stream()
                .filter(transaction -> transaction.memberId().equals(memberId))
                .filter(transaction -> transaction.assetId().equals(assetId))
                .filter(transaction -> excludedTransactionId == null || !transaction.id().equals(excludedTransactionId))
                .map(PortfolioTransaction::signedQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
