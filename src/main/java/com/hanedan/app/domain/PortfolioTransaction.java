package com.hanedan.app.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

public record PortfolioTransaction(
        UUID id,
        UUID memberId,
        UUID assetId,
        TransactionType type,
        BigDecimal quantity,
        BigDecimal unitPriceTry,
        LocalDate transactionDate,
        String note,
        Instant createdAt,
        UUID sourceTransactionId
) {
    public PortfolioTransaction {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(memberId, "memberId");
        Objects.requireNonNull(assetId, "assetId");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(quantity, "quantity");
        Objects.requireNonNull(unitPriceTry, "unitPriceTry");
        Objects.requireNonNull(transactionDate, "transactionDate");
        Objects.requireNonNull(createdAt, "createdAt");
        note = note == null ? "" : note.strip();
        if (quantity.signum() <= 0) throw new IllegalArgumentException("Miktar sıfırdan büyük olmalıdır.");
        if (unitPriceTry.signum() < 0) throw new IllegalArgumentException("İşlem fiyatı negatif olamaz.");
    }

    public BigDecimal signedQuantity() {
        return type.apply(quantity);
    }

    public BigDecimal signedContribution() {
        return type.applyContribution(quantity.multiply(unitPriceTry));
    }

    public PortfolioTransaction(UUID id, UUID memberId, UUID assetId, TransactionType type,
                                BigDecimal quantity, BigDecimal unitPriceTry, LocalDate transactionDate,
                                String note, Instant createdAt) {
        this(id, memberId, assetId, type, quantity, unitPriceTry, transactionDate, note, createdAt, null);
    }
}
