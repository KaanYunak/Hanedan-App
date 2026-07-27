package com.hanedan.app.domain;

public enum AssetType {
    STOCK("Hisse", "#5B8DEF"),
    FUND("Fon", "#9B7EDE"),
    CASH("Nakit / Döviz", "#46B692"),
    TERM_DEPOSIT("Vadeli TL", "#E3B75F"),
    PRECIOUS_METAL("Değerli Metal", "#D6A954");

    private final String label;
    private final String color;

    AssetType(String label, String color) {
        this.label = label;
        this.color = color;
    }

    public String label() {
        return label;
    }

    public String color() {
        return color;
    }

    @Override
    public String toString() {
        return label;
    }
}
