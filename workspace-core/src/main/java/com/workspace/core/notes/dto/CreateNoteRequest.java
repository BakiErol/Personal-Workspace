package com.workspace.core.notes.dto;

import java.util.Locale;

public record CreateNoteRequest(
        String title,
        String content,
        String colorName
) {
    public CreateNoteRequest {
        title = title == null ? "" : title.trim();
        content = content == null ? "" : content;
        colorName = (colorName == null || colorName.isBlank())
                ? "DEFAULT"
                : colorName.trim().toUpperCase(Locale.ROOT);
    }

    public CreateNoteRequest(String title, String content) {
        this(title, content, "DEFAULT");
    }
}