package com.hanedan.app.domain;

import java.util.Arrays;

public enum TermPeriod {
    DAILY(1, "Günlük"),
    THIRTY_TWO_DAYS(32, "32 Günlük");

    private final int days;
    private final String label;

    TermPeriod(int days, String label) {
        this.days = days;
        this.label = label;
    }

    public int days() {
        return days;
    }

    public static TermPeriod fromDays(int days) {
        return Arrays.stream(values())
                .filter(period -> period.days == days)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Desteklenmeyen vade süresi: " + days));
    }

    @Override
    public String toString() {
        return label;
    }
}
