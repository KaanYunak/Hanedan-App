package com.hanedan.app.service;

import com.hanedan.app.domain.Asset;
import com.hanedan.app.domain.QuoteProviderType;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class DovizComStockQuoteProvider implements QuoteProvider {
    private static final Pattern SLUG = Pattern.compile("[a-z0-9-]+");
    private static final Pattern PRICE = Pattern.compile(
            "hissesinin\\s+fiyatı\\s+([0-9.]+,[0-9]+)\\s+liradır",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private final HttpClient client;

    public DovizComStockQuoteProvider(HttpClient client) {
        this.client = client;
    }

    @Override
    public QuoteProviderType type() {
        return QuoteProviderType.DOVIZ_COM_STOCK;
    }

    @Override
    public Quote fetch(Asset asset) throws Exception {
        String slug = asset.quoteSymbol().strip().toLowerCase();
        if (!SLUG.matcher(slug).matches()) throw new IllegalArgumentException("Geçersiz BIST sayfa sembolü.");
        URI uri = URI.create("https://borsa.doviz.com/hisseler/" + slug);
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(15))
                .header("Accept", "text/html,application/xhtml+xml")
                .header("Accept-Language", "tr-TR,tr;q=0.9")
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) Hanedan/1.0")
                .GET().build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) throw new IllegalStateException("BIST sertifika servisi HTTP " + response.statusCode());
        return new Quote(parsePrice(response.body()), Instant.now());
    }

    public static BigDecimal parsePrice(String html) {
        Matcher matcher = PRICE.matcher(html);
        if (!matcher.find()) throw new IllegalStateException("BIST sertifika fiyatı sayfada bulunamadı.");
        return new BigDecimal(matcher.group(1).replace(".", "").replace(',', '.'));
    }
}
