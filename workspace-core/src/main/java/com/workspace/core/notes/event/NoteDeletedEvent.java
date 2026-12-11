package com.workspace.core.notes.event;

import com.workspace.core.common.event.DomainEvent;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

public record NoteDeletedEvent(
        UUID noteId,
        LocalDateTime occurredAt
) implements DomainEvent {
    public NoteDeletedEvent {
        Objects.requireNonNull(noteId, "noteId null olamaz.");
        Objects.requireNonNull(occurredAt, "occurredAt null olamaz.");
    }
}
