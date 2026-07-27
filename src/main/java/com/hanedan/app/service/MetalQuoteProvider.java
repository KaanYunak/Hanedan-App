package com.hanedan.app.service;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hanedan.app.domain.Asset;
import com.hanedan.app.domain.QuoteProviderType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;

public final class MetalQuoteProvider implements QuoteProvider {
    private static final BigDecimal GRAMS_PER_TROY_OUNCE = new BigDecimal("31.1034768");
    private static final BigDecimal TWENTY_TWO_CARAT_FACTOR = new BigDecimal("0.9166");
    private static final BigDecimal QUARTER_GOLD_GRAMS = new BigDecimal("1.754");
    private final HttpClient client;

    private enum Unit {
        GRAM24,
        GRAM22,
        OUNCE,
        QUARTER24
    }

    private record MetalSymbol(String yahooSymbol, Unit unit) { }

    public MetalQuoteProvider(HttpClient client) {
        this.client = client;
    }

    @Override
    public QuoteProviderType type() {
        return QuoteProviderType.METAL_OUNCE_USD;
    }

    @Override
    public Quote fetch(Asset asset) throws Exception {
        MetalSymbol metalSymbol = parseMetalSymbol(asset.quoteSymbol());
        BigDecimal ounceUsd = fetchOunceUsd(metalSymbol.yahooSymbol());
        BigDecimal usdTry = fetchUsdTry();
        return new Quote(convertToTry(ounceUsd, usdTry, metalSymbol.unit()), Instant.now());
    }

    private MetalSymbol parseMetalSymbol(String value) {
        String[] parts = value.strip().split("\\|", 2);
        if (parts[0].isBlank()) throw new IllegalArgumentException("Metal kaynak sembolü boş olamaz.");
        Unit unit = parts.length == 1 ? Unit.GRAM24 : Unit.valueOf(parts[1].strip().toUpperCase());
        return new MetalSymbol(parts[0].strip(), unit);
    }

    private BigDecimal fetchOunceUsd(String quoteSymbol) throws Exception {
        String symbol = URLEncoder.encode(quoteSymbol.strip(), StandardCharsets.UTF_8);
        URI uri = URI.create("https://query1.finance.yahoo.com/v8/finance/chart/" + symbol + "?interval=1d&range=5d");
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(12))
                .header("Accept", "application/json")
                .header("User-Agent", "Mozilla/5.0 Hanedan/1.0")
                .GET().build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) throw new IllegalStateException("Metal servisi HTTP " + response.statusCode());
        JsonObject chart = JsonParser.parseString(response.body()).getAsJsonObject().getAsJsonObject("chart");
        JsonArray results = chart.getAsJsonArray("result");
        if (results == null || results.isEmpty()) throw new IllegalStateException("Metal sembolü için fiyat bulunamadı.");
        JsonObject meta = results.get(0).getAsJsonObject().getAsJsonObject("meta");
        String currency = meta.has("currency") ? meta.get("currency").getAsString() : "USD";
        if (!"USD".equalsIgnoreCase(currency)) throw new IllegalStateException("Metal sembolü USD cinsinde değil.");
        return meta.get("regularMarketPrice").getAsBigDecimal();
    }

    private BigDecimal fetchUsdTry() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("https://api.frankfurter.app/latest?from=USD&to=TRY"))
                .timeout(Duration.ofSeconds(12))
                .header("Accept", "application/json")
                .header("User-Agent", "Hanedan/1.0")
                .GET().build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) throw new IllegalStateException("Döviz servisi HTTP " + response.statusCode());
        return JsonParser.parseString(response.body()).getAsJsonObject()
                .getAsJsonObject("rates").get("TRY").getAsBigDecimal();
    }

    public static BigDecimal convertUsdPerOunceToTryPerGram(BigDecimal ounceUsd, BigDecimal usdTry) {
        if (ounceUsd.signum() <= 0 || usdTry.signum() <= 0) throw new IllegalArgumentException("Metal dönüşüm değerleri pozitif olmalıdır.");
        return ounceUsd.multiply(usdTry).divide(GRAMS_PER_TROY_OUNCE, 6, RoundingMode.HALF_UP);
    }

    public static BigDecimal convertToTry(BigDecimal ounceUsd, BigDecimal usdTry, String unitCode) {
        return convertToTry(ounceUsd, usdTry, Unit.valueOf(unitCode.strip().toUpperCase()));
    }

    private static BigDecimal convertToTry(BigDecimal ounceUsd, BigDecimal usdTry, Unit unit) {
        BigDecimal gram24 = convertUsdPerOunceToTryPerGram(ounceUsd, usdTry);
        return switch (unit) {
            case GRAM24 -> gram24;
            case GRAM22 -> gram24.multiply(TWENTY_TWO_CARAT_FACTOR).setScale(6, RoundingMode.HALF_UP);
            case OUNCE -> ounceUsd.multiply(usdTry).setScale(6, RoundingMode.HALF_UP);
            case QUARTER24 -> gram24.multiply(QUARTER_GOLD_GRAMS).setScale(6, RoundingMode.HALF_UP);
        };
    }
}
