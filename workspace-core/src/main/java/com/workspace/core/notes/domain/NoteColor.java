package com.workspace.core.notes.domain;

import java.util.Locale;

public enum NoteColor {
    DEFAULT("#64748B"),
    SKY("#5CB8E6"),
    EMERALD("#34A873"),
    CORAL("#E66A4E"),
    AMBER("#F0A830");

    private final String hexCode;

    NoteColor(String hexCode) {
        this.hexCode = hexCode;
    }

    public String hexCode() {
        return hexCode;
    }

    /**
     * Renk adını {@link NoteColor} değerine dönüştürür.
     * Eski tema (Atelier Noir & Brass) renk adlarını geriye dönük uyumluluk için eşler.
     */
    public static NoteColor fromString(String colorName) {
        if (colorName == null || colorName.isBlank()) {
            return DEFAULT;
        }
        String normalized = colorName.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "BRASS" -> AMBER;
            case "SAGE" -> EMERALD;
            case "RUST" -> CORAL;
            case "SLATE" -> SKY;
            default -> {
                try {
                    yield NoteColor.valueOf(normalized);
                } catch (IllegalArgumentException ex) {
                    throw new IllegalArgumentException("Geçersiz not rengi: " + colorName);
                }
            }
        };
    }
}
