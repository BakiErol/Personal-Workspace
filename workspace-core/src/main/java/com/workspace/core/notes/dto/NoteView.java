package com.workspace.core.notes.dto;

import java.time.LocalDateTime;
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
    public NoteView {
        Objects.requireNonNull(id, "id null olamaz.");
        title = title == null ? "" : title;
        content = content == null ? "" : content;
        tags = tags == null ? Set.of() : Set.copyOf(tags);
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
            tags != null && tags.contains("gizli")
        );
    }
}
