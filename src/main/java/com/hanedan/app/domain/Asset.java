package com.hanedan.app.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record Asset(
        UUID id,
        String symbol,
        String name,
        AssetType type,
        String currency,
        QuoteProviderType quoteProvider,
        String quoteSymbol,
        BigDecimal currentPriceTry,
        BigDecimal previousPriceTry,
        Instant lastUpdated,
        boolean active,
        TermDepositTerms termDepositTerms
) {
    public Asset {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(symbol, "symbol");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(currency, "currency");
        Objects.requireNonNull(quoteProvider, "quoteProvider");
        Objects.requireNonNull(quoteSymbol, "quoteSymbol");
        Objects.requireNonNull(currentPriceTry, "currentPriceTry");
        if (symbol.isBlank() || name.isBlank()) throw new IllegalArgumentException("Varlık adı ve sembolü zorunludur.");
        if (currentPriceTry.signum() < 0) throw new IllegalArgumentException("Fiyat negatif olamaz.");
        if (type == AssetType.TERM_DEPOSIT && termDepositTerms == null) {
            throw new IllegalArgumentException("Vadeli TL varlığı için vade ve yıllık faiz zorunludur.");
        }
        if (type != AssetType.TERM_DEPOSIT && termDepositTerms != null) {
            throw new IllegalArgumentException("Vade bilgisi yalnızca Vadeli TL varlıklarında kullanılabilir.");
        }
        previousPriceTry = previousPriceTry == null ? currentPriceTry : previousPriceTry;
    }

    public Asset(UUID id, String symbol, String name, AssetType type, String currency,
                 QuoteProviderType quoteProvider, String quoteSymbol, BigDecimal currentPriceTry,
                 BigDecimal previousPriceTry, Instant lastUpdated, boolean active) {
        this(id, symbol, name, type, currency, quoteProvider, quoteSymbol, currentPriceTry,
                previousPriceTry, lastUpdated, active, null);
    }

    @Override
    public String toString() {
        return symbol + " · " + name;
    }
}
