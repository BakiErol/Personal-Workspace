package com.workspace.core.notes.domain;

import java.util.Objects;
import java.util.UUID;

public record NoteId(UUID value) {

    public NoteId {
        Objects.requireNonNull(value, "NoteId değeri null olamaz.");
    }

    public static NoteId generate() {
        return new NoteId(UUID.randomUUID());
    }

    public static NoteId fromString(String rawId) {
        Objects.requireNonNull(rawId, "NoteId metni null olamaz.");
        return new NoteId(UUID.fromString(rawId.trim()));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
