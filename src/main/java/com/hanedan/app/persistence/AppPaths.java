package com.hanedan.app.persistence;

import java.nio.file.Path;

public final class AppPaths {
    private AppPaths() { }

    public static Path dataDirectory() {
        String override = System.getProperty("hanedan.data.dir");
        if (override != null && !override.isBlank()) return Path.of(override);

        String localAppData = System.getenv("LOCALAPPDATA");
        if (localAppData != null && !localAppData.isBlank()) {
            return Path.of(localAppData, "Hanedan", "data");
        }
        return Path.of(System.getProperty("user.home"), ".hanedan", "data");
    }
}
