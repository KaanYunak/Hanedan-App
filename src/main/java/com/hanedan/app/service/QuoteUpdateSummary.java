package com.hanedan.app.service;

import java.time.Instant;
import java.util.List;

public record QuoteUpdateSummary(int updated, int skipped, List<String> errors, Instant finishedAt) {
    public boolean successful() {
        return errors.isEmpty();
    }

    public String statusText() {
        if (successful()) return updated + " fiyat güncellendi";
        return updated + " güncel · " + errors.size() + " hata";
    }
}
