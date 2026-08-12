package com.hanedan.app.domain;

import java.math.BigDecimal;

public enum TransactionType {
    ADD("Kasaya Ekle", BigDecimal.ONE, BigDecimal.ONE, true),
    REMOVE("Para Çek / Kasadan Çıkar", BigDecimal.ONE.negate(), BigDecimal.ONE.negate(), true),
    SALE_OUT("Varlık Satışı", BigDecimal.ONE.negate(), BigDecimal.ZERO, false),
    SALE_CASH_IN("Satış Bedeli (TRY)", BigDecimal.ONE, BigDecimal.ZERO, false),
    CASH_COVER_OUT("Ortak Çekim Karşılama (TRY Çıkış)", BigDecimal.ONE.negate(), BigDecimal.ZERO, false),
    CASH_COVER_IN("Ortak Çekim Karşılama (TRY Giriş)", BigDecimal.ONE, BigDecimal.ZERO, false),
    TERM_INTEREST("Vade Faizi (TRY)", BigDecimal.ONE, BigDecimal.ZERO, false),
    TERM_FUND_CASH_OUT("Vadeye Aktarım (TRY Çıkış)", BigDecimal.ONE.negate(), BigDecimal.ZERO, false),
    TERM_FUND_IN("Vadeli Hesaba Aktarım", BigDecimal.ONE, BigDecimal.ZERO, false),
    TERM_CLOSE_OUT("Vadeli Hesap Satışı", BigDecimal.ONE.negate(), BigDecimal.ZERO, false),
    TERM_CLOSE_CASH_IN("Vadeli Satış Bedeli (TRY)", BigDecimal.ONE, BigDecimal.ZERO, false);

    private final String label;
    private final BigDecimal quantityMultiplier;
    private final BigDecimal contributionMultiplier;
    private final boolean userEditable;

    TransactionType(String label, BigDecimal quantityMultiplier, BigDecimal contributionMultiplier,
                    boolean userEditable) {
        this.label = label;
        this.quantityMultiplier = quantityMultiplier;
        this.contributionMultiplier = contributionMultiplier;
        this.userEditable = userEditable;
    }

    public String label() {
        return label;
    }

    public BigDecimal apply(BigDecimal value) {
        return value.multiply(quantityMultiplier);
    }

    public BigDecimal applyContribution(BigDecimal value) {
        return value.multiply(contributionMultiplier);
    }

    public boolean increasesQuantity() {
        return quantityMultiplier.signum() > 0;
    }

    public boolean affectsContribution() {
        return contributionMultiplier.signum() != 0;
    }

    public boolean userEditable() {
        return userEditable;
    }

    @Override
    public String toString() {
        return label;
    }
}
