package com.hanedan.app.service;

import com.hanedan.app.domain.Asset;
import com.hanedan.app.domain.QuoteProviderType;
import com.hanedan.app.persistence.HanedanRepository;

import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class QuoteUpdateService {
    private final HanedanRepository repository;
    private final Map<QuoteProviderType, QuoteProvider> providers = new EnumMap<>(QuoteProviderType.class);

    public QuoteUpdateService(HanedanRepository repository) {
        this.repository = repository;
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(8))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        register(new FxQuoteProvider(client));
        register(new YahooQuoteProvider(client));
        register(new DovizComStockQuoteProvider(client));
        register(new TefasQuoteProvider(client));
        register(new MetalQuoteProvider(client));
    }

    private void register(QuoteProvider provider) {
        providers.put(provider.type(), provider);
    }

    public QuoteUpdateSummary updateAll() {
        int updated = 0;
        int skipped = 0;
        List<String> errors = new ArrayList<>();
        for (Asset asset : repository.findAssets()) {
            if (!asset.active() || asset.quoteProvider() == QuoteProviderType.MANUAL) {
                skipped++;
                continue;
            }
            QuoteProvider provider = providers.get(asset.quoteProvider());
            if (provider == null) {
                errors.add(asset.symbol() + ": fiyat sağlayıcısı bulunamadı");
                continue;
            }
            try {
                Quote quote = provider.fetch(asset);
                if (quote.priceTry().signum() <= 0) throw new IllegalStateException("Geçersiz fiyat");
                repository.updateAssetPrice(asset.id(), quote.priceTry(), quote.observedAt());
                updated++;
            } catch (Exception exception) {
                String detail = exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
                errors.add(asset.symbol() + ": " + detail);
            }
        }
        return new QuoteUpdateSummary(updated, skipped, List.copyOf(errors), Instant.now());
    }
}
