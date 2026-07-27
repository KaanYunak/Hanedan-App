package com.hanedan.app;

import com.hanedan.app.persistence.AppPaths;
import com.hanedan.app.persistence.Database;
import com.hanedan.app.persistence.HanedanRepository;
import com.hanedan.app.service.PortfolioService;
import com.hanedan.app.service.QuoteUpdateService;
import com.hanedan.app.service.QuoteUpdateSummary;
import javafx.beans.property.ReadOnlyLongProperty;
import javafx.beans.property.ReadOnlyLongWrapper;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.application.Platform;

import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class AppContext implements AutoCloseable {
    private final Database database;
    private final HanedanRepository repository;
    private final PortfolioService portfolioService;
    private final QuoteUpdateService quoteUpdateService;
    private final ReadOnlyLongWrapper dataVersion = new ReadOnlyLongWrapper(0);
    private final ReadOnlyStringWrapper quoteStatus = new ReadOnlyStringWrapper("Son kayıtlı fiyatlar");
    private final ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "hanedan-quote-updater");
        thread.setDaemon(true);
        return thread;
    });

    public AppContext() {
        database = new Database(AppPaths.dataDirectory());
        database.initialize();
        repository = new HanedanRepository(database);
        portfolioService = new PortfolioService(repository);
        quoteUpdateService = new QuoteUpdateService(repository);
        portfolioService.captureTodaySnapshot();
    }

    public HanedanRepository repository() {
        return repository;
    }

    public PortfolioService portfolioService() {
        return portfolioService;
    }

    public Path databaseFile() {
        return database.databaseFile();
    }

    public ReadOnlyLongProperty dataVersionProperty() {
        return dataVersion.getReadOnlyProperty();
    }

    public ReadOnlyStringProperty quoteStatusProperty() {
        return quoteStatus.getReadOnlyProperty();
    }

    public void dataChanged() {
        portfolioService.captureTodaySnapshot();
        dataVersion.set(dataVersion.get() + 1);
    }

    public CompletableFuture<QuoteUpdateSummary> refreshQuotes() {
        quoteStatus.set("Piyasa verileri kontrol ediliyor…");
        return CompletableFuture.supplyAsync(quoteUpdateService::updateAll, executor)
                .whenComplete((summary, error) -> {
                    if (error == null) portfolioService.captureTodaySnapshot();
                    runOnFxThread(() -> {
                        if (error == null) {
                            quoteStatus.set(summary.statusText());
                            dataVersion.set(dataVersion.get() + 1);
                        } else {
                            quoteStatus.set("Fiyat servisine ulaşılamadı · son değerler kullanılıyor");
                        }
                    });
                });
    }

    private void runOnFxThread(Runnable action) {
        if (Platform.isFxApplicationThread()) action.run();
        else Platform.runLater(action);
    }

    @Override
    public void close() {
        executor.shutdownNow();
    }
}
