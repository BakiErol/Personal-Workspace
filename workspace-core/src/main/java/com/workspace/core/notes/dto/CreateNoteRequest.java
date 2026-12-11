package com.workspace.core.notes.dto;

import java.util.Collections;
import java.util.LinkedHashSet;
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
        if (tags == null || tags.isEmpty()) {
            tags = Set.of();
        } else {
            Set<String> ordered = new LinkedHashSet<>();
            for (String tag : tags) {
                if (tag != null && !tag.isBlank()) {
                    ordered.add(tag);
                }
            }
            tags = Collections.unmodifiableSet(ordered);
        }
    }

    public CreateNoteRequest(String title, String content, String colorName) {
        this(title, content, colorName, Set.of());
    }

    public CreateNoteRequest(String title, String content) {
        this(title, content, "DEFAULT", Set.of());
    }
}
