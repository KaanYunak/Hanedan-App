package com.hanedan.app.service;

import com.hanedan.app.domain.Asset;
import com.hanedan.app.domain.QuoteProviderType;

public interface QuoteProvider {
    QuoteProviderType type();
    Quote fetch(Asset asset) throws Exception;
}
