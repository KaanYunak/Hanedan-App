package com.hanedan.app.service;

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

public final class FxQuoteProvider implements QuoteProvider {
    private final HttpClient client;

    public FxQuoteProvider(HttpClient client) {
        this.client = client;
    }

    @Override
    public QuoteProviderType type() {
        return QuoteProviderType.FX;
    }

    @Override
    public Quote fetch(Asset asset) throws Exception {
        String code = asset.quoteSymbol().strip().toUpperCase();
        if (code.equals("TRY")) return new Quote(BigDecimal.ONE, Instant.now());
        URI uri = URI.create("https://api.frankfurter.app/latest?from=" + code + "&to=TRY");
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(12))
                .header("Accept", "application/json")
                .header("User-Agent", "Hanedan/1.0")
                .GET().build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) throw new IllegalStateException("Döviz servisi HTTP " + response.statusCode());
        JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();
        BigDecimal price = json.getAsJsonObject("rates").get("TRY").getAsBigDecimal();
        return new Quote(price, Instant.now());
    }
}
