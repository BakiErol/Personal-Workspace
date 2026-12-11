package com.workspace.core.tasks.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

public record TaskItemView(
        UUID id,
        String text,
        boolean completed,
        String priority,
        LocalDate dueDate,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public TaskItemView {
        Objects.requireNonNull(id, "id null olamaz.");
        Objects.requireNonNull(text, "text null olamaz.");
        priority = (priority == null || priority.isBlank()) ? "MEDIUM" : priority;
        Objects.requireNonNull(createdAt, "createdAt null olamaz.");
        Objects.requireNonNull(updatedAt, "updatedAt null olamaz.");
    }
}
