package com.hanedan.app.service;

import com.hanedan.app.domain.*;
import com.hanedan.app.persistence.HanedanRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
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

    public PortfolioOverview overview() {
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
        Deque<DepositLot> lots = new ArrayDeque<>();
        transactions.stream()
                .sorted(Comparator.comparing(PortfolioTransaction::transactionDate)
                        .thenComparing(PortfolioTransaction::createdAt))
                .forEach(transaction -> {
                    if (transaction.type() == TransactionType.ADD) {
                        lots.addLast(new DepositLot(transaction.quantity(), transaction.unitPriceTry(),
                                transaction.transactionDate()));
                        return;
                    }
                    BigDecimal quantityToRemove = transaction.quantity();
                    while (quantityToRemove.signum() > 0 && !lots.isEmpty()) {
                        DepositLot lot = lots.peekFirst();
                        BigDecimal removed = quantityToRemove.min(lot.remainingQuantity);
                        lot.remainingQuantity = lot.remainingQuantity.subtract(removed);
                        quantityToRemove = quantityToRemove.subtract(removed);
                        if (lot.remainingQuantity.signum() == 0) lots.removeFirst();
                    }
                });

        return lots.stream().map(lot -> {
            BigDecimal principal = lot.remainingQuantity.multiply(lot.unitPriceTry);
            return principal.add(terms.netInterest(principal, lot.startDate, valuationDate));
        }).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private record MemberAssetKey(UUID memberId, UUID assetId) { }

    private static final class DepositLot {
        private BigDecimal remainingQuantity;
        private final BigDecimal unitPriceTry;
        private final LocalDate startDate;

        private DepositLot(BigDecimal remainingQuantity, BigDecimal unitPriceTry, LocalDate startDate) {
            this.remainingQuantity = remainingQuantity;
            this.unitPriceTry = unitPriceTry;
            this.startDate = startDate;
        }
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
