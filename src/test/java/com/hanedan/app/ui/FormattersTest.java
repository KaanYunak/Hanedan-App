package com.hanedan.app.ui;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class FormattersTest {
    @AfterEach
    void showAmountsForOtherTests() {
        Formatters.setAmountsHidden(false);
    }

    @Test
    void masksMoneyQuantityAndPerformanceWhenPrivacyIsEnabled() {
        Formatters.setAmountsHidden(true);

        assertEquals("••••••", Formatters.money(new BigDecimal("1250")));
        assertEquals("••••••", Formatters.compactMoney(new BigDecimal("1250")));
        assertEquals("••••", Formatters.quantity(new BigDecimal("12.5")));
        assertEquals("%•••", Formatters.signedPercent(BigDecimal.TEN, new BigDecimal("100")));
        assertFalse(Formatters.money(new BigDecimal("1250")).contains("1.250"));
    }
}
