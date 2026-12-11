package com.workspace.core.notes.event;

import com.workspace.core.common.event.DomainEvent;
import com.workspace.core.notes.dto.NoteView;

import java.time.LocalDateTime;
import java.util.Objects;

public record NoteUpdatedEvent(
        NoteView note,
        LocalDateTime occurredAt
) implements DomainEvent {
    public NoteUpdatedEvent {
        Objects.requireNonNull(note, "note null olamaz.");
        Objects.requireNonNull(occurredAt, "occurredAt null olamaz.");
    }
}
