package com.hanedan.app.domain;

public enum QuoteProviderType {
    MANUAL("Manuel"),
    FX("Döviz (Frankfurter)"),
    YAHOO("Piyasa Sembolü (Yahoo)"),
    DOVIZ_COM_STOCK("BIST Sertifika (Doviz.com)"),
    TEFAS("Yatırım Fonu (TEFAS)"),
    METAL_OUNCE_USD("Metal Ons USD → Altın Birimi TRY");

    private final String label;

    QuoteProviderType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    @Override
    public String toString() {
        return label;
    }
}
