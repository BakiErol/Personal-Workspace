package com.workspace.core.tasks.domain;

import java.util.Locale;

public enum TaskPriority {
    LOW(1, "Düşük"),
    MEDIUM(2, "Orta"),
    HIGH(3, "Yüksek");

    private final int weight;
    private final String displayName;

    TaskPriority(int weight, String displayName) {
        this.weight = weight;
        this.displayName = displayName;
    }

    public int weight() {
        return weight;
    }

    public String displayName() {
        return displayName;
    }

    public static TaskPriority fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            return MEDIUM;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "LOW", "DUSUK", "DÜŞÜK" -> LOW;
            case "MEDIUM", "NORMAL", "ORTA" -> MEDIUM;
            case "HIGH", "YUKSEK", "YÜKSEK" -> HIGH;
            default -> throw new IllegalArgumentException("Geçersiz görev önceliği: " + raw);
        };
    }
}
