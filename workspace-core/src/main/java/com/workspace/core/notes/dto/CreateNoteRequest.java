package com.workspace.core.notes.dto;

import java.util.Locale;
import java.util.Set;

public record CreateNoteRequest(
    String title,
    String content,
    String colorName,
    Set<String> tags
) {
    public CreateNoteRequest {
        title = title == null ? "" : title.trim();
        content = content == null ? "" : content;
        colorName = (colorName == null || colorName.isBlank())
            ? "DEFAULT"
            : colorName.trim().toUpperCase(Locale.ROOT);
        tags = tags == null ? Set.of() : Set.copyOf(tags);
    }

    public CreateNoteRequest(String title, String content, String colorName) {
        this(title, content, colorName, Set.of());
    }

    public CreateNoteRequest(String title, String content) {
        this(title, content, "DEFAULT", Set.of());
    }
}
