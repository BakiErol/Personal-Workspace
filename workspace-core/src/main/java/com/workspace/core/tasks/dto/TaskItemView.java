package com.workspace.core.tasks.dto;

import java.util.Objects;
import java.util.UUID;

public record TaskItemView(
    UUID id,
    String text,
    boolean completed
) {
    public TaskItemView {
        Objects.requireNonNull(id, "id null olamaz.");
        Objects.requireNonNull(text, "text null olamaz.");
    }
}
