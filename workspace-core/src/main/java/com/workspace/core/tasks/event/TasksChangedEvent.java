package com.workspace.core.tasks.event;

import com.workspace.core.common.event.DomainEvent;
import com.workspace.core.tasks.dto.TaskItemView;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

public record TasksChangedEvent(
    List<TaskItemView> tasks,
    LocalDateTime occurredAt
) implements DomainEvent {
    public TasksChangedEvent {
        tasks = tasks == null ? List.of() : List.copyOf(tasks);
        Objects.requireNonNull(occurredAt, "occurredAt null olamaz.");
    }
}
