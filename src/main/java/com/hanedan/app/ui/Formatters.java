package com.hanedan.app.ui;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class Formatters {
    public static final Locale TR = Locale.forLanguageTag("tr-TR");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", TR);
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("d MMM · HH:mm", TR);
    private static volatile boolean amountsHidden;

    private Formatters() { }

    public static String money(BigDecimal amount) {
        if (amountsHidden) return "••••••";
        NumberFormat format = NumberFormat.getCurrencyInstance(TR);
        format.setMinimumFractionDigits(2);
        format.setMaximumFractionDigits(2);
        return format.format(amount == null ? BigDecimal.ZERO : amount);
    }

    public static String compactMoney(BigDecimal amount) {
        if (amountsHidden) return "••••••";
        BigDecimal absolute = amount == null ? BigDecimal.ZERO : amount.abs();
        if (absolute.compareTo(new BigDecimal("1000000")) >= 0) {
            return decimal(amount.divide(new BigDecimal("1000000"))) + " Mn ₺";
        }
        if (absolute.compareTo(new BigDecimal("1000")) >= 0) {
            return decimal(amount.divide(new BigDecimal("1000"))) + " B ₺";
        }
        return money(amount);
    }

    public static String decimal(BigDecimal value) {
        NumberFormat format = NumberFormat.getNumberInstance(TR);
        format.setMaximumFractionDigits(2);
        format.setMinimumFractionDigits(0);
        return format.format(value == null ? BigDecimal.ZERO : value);
    }

    public static String quantity(BigDecimal value) {
        return amountsHidden ? "••••" : decimal(value);
    }

    public static String signedPercent(BigDecimal part, BigDecimal base) {
        if (amountsHidden) return "%•••";
        if (base == null || base.signum() == 0) return "%0,0";
        BigDecimal percentage = part.multiply(new BigDecimal("100")).divide(base.abs(), 1, java.math.RoundingMode.HALF_UP);
        return (percentage.signum() > 0 ? "+" : "") + "%" + decimal(percentage);
    }

    public static String date(LocalDate date) {
        return date == null ? "—" : DATE.format(date);
    }

    public static String instant(Instant instant) {
        return instant == null ? "Henüz güncellenmedi" : DATE_TIME.format(instant.atZone(ZoneId.systemDefault()));
    }

    public static void setAmountsHidden(boolean hidden) {
        amountsHidden = hidden;
    }

    public static boolean amountsHidden() {
        return amountsHidden;
    }
}
