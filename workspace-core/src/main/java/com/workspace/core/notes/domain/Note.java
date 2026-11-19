package com.workspace.core.notes.domain;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Set;

public class Note {

    private final NoteId id;
    private String title;
    private String content;
    private boolean pinned;
    private boolean archived;
    private NoteColor color;
    private final LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;

    public Note(
            NoteId id,
            String title,
            String content,
            boolean pinned,
            boolean archived,
            NoteColor color,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            LocalDateTime deletedAt
    ) {
        this.id = Objects.requireNonNull(id, "NoteId null olamaz.");
        this.title = normalizeTitle(title);
        this.content = content == null ? "" : content;
        this.pinned = pinned;
        this.archived = archived;
        this.color = color == null ? NoteColor.DEFAULT : color;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt null olamaz.");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt null olamaz.");
        this.deletedAt = deletedAt;
    }

    public static Note createNew(String title, String content, NoteColor color, LocalDateTime now) {
        Objects.requireNonNull(now, "Oluşturulma zamanı null olamaz.");
        return new Note(
                NoteId.generate(),
                title,
                content,
                false,
                false,
                color,
                now,
                now,
                null
        );
    }

    public void update(String newTitle, String newContent, LocalDateTime now) {
        Objects.requireNonNull(now, "Güncellenme zamanı null olamaz.");
        this.title = normalizeTitle(newTitle);
        this.content = newContent == null ? "" : newContent;
        this.updatedAt = now;
    }

    public void pin(LocalDateTime now) {
        Objects.requireNonNull(now, "Güncellenme zamanı null olamaz.");
        this.pinned = true;
        this.archived = false;
        this.updatedAt = now;
    }

    public void unpin(LocalDateTime now) {
        Objects.requireNonNull(now, "Güncellenme zamanı null olamaz.");
        this.pinned = false;
        this.updatedAt = now;
    }

    public void archive(LocalDateTime now) {
        Objects.requireNonNull(now, "Güncellenme zamanı null olamaz.");
        this.archived = true;
        this.pinned = false;
        this.updatedAt = now;
    }

    public void unarchive(LocalDateTime now) {
        Objects.requireNonNull(now, "Güncellenme zamanı null olamaz.");
        this.archived = false;
        this.updatedAt = now;
    }

    public void changeColor(NoteColor newColor, LocalDateTime now) {
        Objects.requireNonNull(newColor, "Renk null olamaz.");
        Objects.requireNonNull(now, "Güncellenme zamanı null olamaz.");
        this.color = newColor;
        this.updatedAt = now;
    }

    public void moveToTrash(LocalDateTime now) {
        Objects.requireNonNull(now, "Silinme zamanı null olamaz.");
        this.deletedAt = now;
        this.pinned = false;
        this.updatedAt = now;
    }

    public void restore(LocalDateTime now) {
        Objects.requireNonNull(now, "Geri yükleme zamanı null olamaz.");
        this.deletedAt = null;
        this.updatedAt = now;
    }

    public Set<String> tags() {
        return TagExtractor.extract(content);
    }

    public boolean isTrashed() {
        return deletedAt != null;
    }

    public NoteId id() {
        return id;
    }

    public String title() {
        return title;
    }

    public String content() {
        return content;
    }

    public boolean isPinned() {
        return pinned;
    }

    public boolean isArchived() {
        return archived;
    }

    public NoteColor color() {
        return color;
    }

    public LocalDateTime createdAt() {
        return createdAt;
    }

    public LocalDateTime updatedAt() {
        return updatedAt;
    }

    public LocalDateTime deletedAt() {
        return deletedAt;
    }

    private static String normalizeTitle(String rawTitle) {
        if (rawTitle == null || rawTitle.isBlank()) {
            return null;
        }
        return rawTitle.trim();
    }
}