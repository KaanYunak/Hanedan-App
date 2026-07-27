package com.hanedan.app.domain;

import java.math.BigDecimal;

public enum TransactionType {
    ADD("Kasaya Ekle", BigDecimal.ONE),
    REMOVE("Kasadan Çıkar", BigDecimal.ONE.negate());

    private final String label;
    private final BigDecimal multiplier;

    TransactionType(String label, BigDecimal multiplier) {
        this.label = label;
        this.multiplier = multiplier;
    }

    public String label() {
        return label;
    }

    public BigDecimal apply(BigDecimal value) {
        return value.multiply(multiplier);
    }

    @Override
    public String toString() {
        return label;
    }
}
