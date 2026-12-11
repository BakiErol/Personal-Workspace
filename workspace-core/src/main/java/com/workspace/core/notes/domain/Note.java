package com.workspace.core.notes.domain;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

public class Note {

    public static final String SECRET_TAG = "gizli";

    private final NoteId id;
    private String title;
    private String content;
    private final Set<String> explicitTags;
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
        this(id, title, content, Set.of(), pinned, archived, color, createdAt, updatedAt, deletedAt);
    }

    public Note(
            NoteId id,
            String title,
            String content,
            Set<String> explicitTags,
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
        this.explicitTags = new LinkedHashSet<>();
        if (explicitTags != null) {
            for (String tag : explicitTags) {
                String normalized = TagExtractor.normalizeValidTag(tag);
                if (!normalized.isEmpty() && !TagExtractor.containsTag(this.explicitTags, normalized)) {
                    this.explicitTags.add(normalized);
                }
            }
        }
        this.pinned = pinned;
        this.archived = archived;
        this.color = color == null ? NoteColor.DEFAULT : color;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt null olamaz.");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt null olamaz.");
        this.deletedAt = deletedAt;
    }

    public static Note createNew(String title, String content, NoteColor color, LocalDateTime now) {
        return createNew(title, content, Set.of(), color, now);
    }

    public static Note createNew(
            String title,
            String content,
            Set<String> explicitTags,
            NoteColor color,
            LocalDateTime now
    ) {
        Objects.requireNonNull(now, "Oluşturulma zamanı null olamaz.");
        return new Note(
                NoteId.generate(),
                title,
                content,
                explicitTags,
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

    public boolean addTag(String rawTag, LocalDateTime now) {
        Objects.requireNonNull(now, "Güncellenme zamanı null olamaz.");
        String normalized = TagExtractor.normalizeValidTag(rawTag);
        if (!normalized.isEmpty() && !TagExtractor.containsTag(explicitTags, normalized)) {
            explicitTags.add(normalized);
            this.updatedAt = now;
            return true;
        }
        return false;
    }

    public boolean removeTag(String rawTag, LocalDateTime now) {
        Objects.requireNonNull(now, "Güncellenme zamanı null olamaz.");
        if (rawTag == null || rawTag.isBlank()) {
            return false;
        }
        boolean removedExplicit = explicitTags.removeIf(existing -> TagExtractor.matches(existing, rawTag));
        String strippedContent = TagExtractor.stripInlineTag(this.content, rawTag);
        boolean removedInline = !strippedContent.equals(this.content);
        if (removedInline) {
            this.content = strippedContent;
        }
        if (removedExplicit || removedInline) {
            this.updatedAt = now;
            return true;
        }
        return false;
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
        Set<String> combined = new LinkedHashSet<>(explicitTags);
        for (String inlineTag : TagExtractor.extract(content)) {
            if (!TagExtractor.containsTag(combined, inlineTag)) {
                combined.add(inlineTag);
            }
        }
        return Collections.unmodifiableSet(combined);
    }

    public Set<String> explicitTags() {
        return Collections.unmodifiableSet(explicitTags);
    }

    public boolean isSecret() {
        return TagExtractor.containsTag(tags(), SECRET_TAG);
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
