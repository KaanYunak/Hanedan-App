package com.hanedan.app.service;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hanedan.app.domain.Asset;
import com.hanedan.app.domain.QuoteProviderType;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;

public final class TefasQuoteProvider implements QuoteProvider {
    static final URI ENDPOINT = URI.create("https://www.tefas.gov.tr/api/funds/fonFiyatBilgiGetir");
    private final HttpClient client;

    public TefasQuoteProvider(HttpClient client) {
        this.client = client;
    }

    @Override
    public QuoteProviderType type() {
        return QuoteProviderType.TEFAS;
    }

    @Override
    public Quote fetch(Asset asset) throws Exception {
        String fundCode = asset.quoteSymbol().strip().toUpperCase();
        String requestJson = "{\"fonKodu\":\"" + fundCode.replace("\"", "") + "\",\"dil\":\"TR\",\"periyod\":0}";
        HttpRequest request = HttpRequest.newBuilder(ENDPOINT)
                .timeout(Duration.ofSeconds(20))
                .header("Accept", "application/json")
                .header("Content-Type", "application/json; charset=UTF-8")
                .header("Origin", "https://www.tefas.gov.tr")
                .header("Referer", "https://www.tefas.gov.tr/tr/fon-detayli-analiz/" + fundCode)
                .header("User-Agent", "Mozilla/5.0 Hanedan/1.0")
                .POST(HttpRequest.BodyPublishers.ofString(requestJson))
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) throw new IllegalStateException("TEFAS HTTP " + response.statusCode());
        return new Quote(parseLatestPrice(response.body(), fundCode), Instant.now());
    }

    public static BigDecimal parseLatestPrice(String json, String expectedFundCode) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        if (root.has("errorCode") && !root.get("errorCode").isJsonNull()) {
            String message = root.has("errorMessage") && !root.get("errorMessage").isJsonNull()
                    ? root.get("errorMessage").getAsString() : "TEFAS veri hatası";
            throw new IllegalStateException(message);
        }
        JsonArray results = root.getAsJsonArray("resultList");
        if (results == null || results.isEmpty()) throw new IllegalStateException("Fon için TEFAS fiyatı bulunamadı.");
        JsonObject latest = results.asList().stream()
                .map(JsonElement::getAsJsonObject)
                .filter(item -> !item.has("fonKodu") || expectedFundCode.equalsIgnoreCase(item.get("fonKodu").getAsString()))
                .max(Comparator.comparing(item -> LocalDate.parse(item.get("tarih").getAsString())))
                .orElseThrow(() -> new IllegalStateException("Fon koduyla eşleşen TEFAS fiyatı bulunamadı."));
        BigDecimal price = latest.get("fiyat").getAsBigDecimal();
        if (price.signum() <= 0) throw new IllegalStateException("TEFAS geçersiz fiyat döndürdü.");
        return price;
    }
}
