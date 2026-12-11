package com.workspace.core.tasks.domain;

import java.util.Objects;
import java.util.UUID;

public record TaskId(UUID value) {

    public TaskId {
        Objects.requireNonNull(value, "TaskId değeri null olamaz.");
    }

    public static TaskId generate() {
        return new TaskId(UUID.randomUUID());
    }

    public static TaskId fromString(String rawId) {
        Objects.requireNonNull(rawId, "TaskId metni null olamaz.");
        return new TaskId(UUID.fromString(rawId.trim()));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
