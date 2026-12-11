package com.workspace.core.notes.dto;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public record NoteView(
        UUID id,
        String title,
        String content,
        Set<String> tags,
        boolean pinned,
        boolean archived,
        String colorName,
        String colorHex,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        boolean trashed,
        boolean secret
) {
    private static final Locale TR_LOCALE = Locale.of("tr", "TR");

    public NoteView {
        Objects.requireNonNull(id, "id null olamaz.");
        title = title == null ? "" : title;
        content = content == null ? "" : content;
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
        Objects.requireNonNull(colorName, "colorName null olamaz.");
        Objects.requireNonNull(colorHex, "colorHex null olamaz.");
        Objects.requireNonNull(createdAt, "createdAt null olamaz.");
        Objects.requireNonNull(updatedAt, "updatedAt null olamaz.");
    }

    public NoteView(
            UUID id,
            String title,
            String content,
            Set<String> tags,
            boolean pinned,
            boolean archived,
            String colorName,
            String colorHex,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            boolean trashed
    ) {
        this(
                id,
                title,
                content,
                tags,
                pinned,
                archived,
                colorName,
                colorHex,
                createdAt,
                updatedAt,
                trashed,
                containsSecretTag(tags)
        );
    }

    private static boolean containsSecretTag(Set<String> tags) {
        if (tags == null || tags.isEmpty()) {
            return false;
        }
        for (String tag : tags) {
            if (tag == null) {
                continue;
            }
            String cleaned = tag.trim();
            while (cleaned.startsWith("#")) {
                cleaned = cleaned.substring(1);
            }
            if ("gizli".equals(cleaned.toLowerCase(TR_LOCALE).replace('ı', 'i'))) {
                return true;
            }
        }
        return false;
    }
}
