package com.hanedan.app.service;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hanedan.app.domain.Asset;
import com.hanedan.app.domain.QuoteProviderType;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;

public final class YahooQuoteProvider implements QuoteProvider {
    private final HttpClient client;

    public YahooQuoteProvider(HttpClient client) {
        this.client = client;
    }

    @Override
    public QuoteProviderType type() {
        return QuoteProviderType.YAHOO;
    }

    @Override
    public Quote fetch(Asset asset) throws Exception {
        String symbol = URLEncoder.encode(asset.quoteSymbol().strip(), StandardCharsets.UTF_8);
        URI uri = URI.create("https://query1.finance.yahoo.com/v8/finance/chart/" + symbol + "?interval=1d&range=5d");
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(12))
                .header("Accept", "application/json")
                .header("User-Agent", "Mozilla/5.0 Hanedan/1.0")
                .GET().build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) throw new IllegalStateException("Piyasa servisi HTTP " + response.statusCode());
        JsonObject chart = JsonParser.parseString(response.body()).getAsJsonObject().getAsJsonObject("chart");
        JsonArray results = chart.getAsJsonArray("result");
        if (results == null || results.isEmpty()) throw new IllegalStateException("Sembol için fiyat bulunamadı.");
        JsonObject meta = results.get(0).getAsJsonObject().getAsJsonObject("meta");
        BigDecimal price = meta.get("regularMarketPrice").getAsBigDecimal();
        String currency = meta.has("currency") ? meta.get("currency").getAsString() : "TRY";
        if (!"TRY".equalsIgnoreCase(currency)) {
            throw new IllegalStateException("Sembol " + currency + " cinsinde; otomatik TRY dönüşümü tanımlı değil.");
        }
        return new Quote(price, Instant.now());
    }
}
