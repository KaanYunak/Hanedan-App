package com.hanedan.app.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record FamilyMember(
        UUID id,
        String name,
        String colorHex,
        boolean active,
        Instant createdAt
) {
    public FamilyMember {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(colorHex, "colorHex");
        Objects.requireNonNull(createdAt, "createdAt");
        if (name.isBlank()) throw new IllegalArgumentException("Üye adı boş olamaz.");
        if (!colorHex.matches("#[0-9A-Fa-f]{6}")) throw new IllegalArgumentException("Geçersiz renk.");
    }

    @Override
    public String toString() {
        return name;
    }
}
