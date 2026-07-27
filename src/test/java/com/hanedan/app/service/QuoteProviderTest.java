package com.hanedan.app.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class QuoteProviderTest {
    @Test
    void readsTheNewestMatchingTefasPrice() {
        String response = """
                {
                  "errorCode": null,
                  "errorMessage": null,
                  "resultList": [
                    {"fonKodu":"MAC","tarih":"2026-07-24","fiyat":0.784446},
                    {"fonKodu":"MAC","tarih":"2026-07-27","fiyat":0.777807},
                    {"fonKodu":"AFT","tarih":"2026-07-28","fiyat":1.234567}
                  ]
                }
                """;

        assertEquals(new BigDecimal("0.777807"), TefasQuoteProvider.parseLatestPrice(response, "MAC"));
    }

    @Test
    void rejectsAnEmptyTefasResult() {
        String response = "{\"errorCode\":null,\"errorMessage\":null,\"resultList\":[]}";

        assertThrows(IllegalStateException.class,
                () -> TefasQuoteProvider.parseLatestPrice(response, "MAC"));
    }

    @Test
    void convertsUsdPerTroyOunceToTryPerGram() {
        BigDecimal result = MetalQuoteProvider.convertUsdPerOunceToTryPerGram(
                new BigDecimal("2400"), new BigDecimal("33"));

        assertEquals(new BigDecimal("2546.339128"), result);
    }

    @Test
    void convertsGoldQuoteIntoEveryCatalogUnit() {
        BigDecimal ounceUsd = new BigDecimal("2400");
        BigDecimal usdTry = new BigDecimal("33");

        assertEquals(new BigDecimal("2546.339128"), MetalQuoteProvider.convertToTry(ounceUsd, usdTry, "GRAM24"));
        assertEquals(new BigDecimal("2333.974445"), MetalQuoteProvider.convertToTry(ounceUsd, usdTry, "GRAM22"));
        assertEquals(new BigDecimal("79200.000000"), MetalQuoteProvider.convertToTry(ounceUsd, usdTry, "OUNCE"));
        assertEquals(new BigDecimal("4466.278831"), MetalQuoteProvider.convertToTry(ounceUsd, usdTry, "QUARTER24"));
    }

    @Test
    void readsTurkishFormattedCertificatePagePrice() {
        String html = "<meta name=\"description\" content=\"ORNEKS1 hissesinin fiyatı 1.269,35 liradır.\">";

        assertEquals(new BigDecimal("1269.35"), DovizComStockQuoteProvider.parsePrice(html));
    }

    @Test
    void rejectsNonPositiveMetalConversionInputs() {
        assertThrows(IllegalArgumentException.class,
                () -> MetalQuoteProvider.convertUsdPerOunceToTryPerGram(BigDecimal.ZERO, BigDecimal.ONE));
    }
}
