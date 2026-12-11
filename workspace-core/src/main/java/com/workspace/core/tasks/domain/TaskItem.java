package com.workspace.core.tasks.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

public class TaskItem {

    private final TaskId id;
    private String text;
    private boolean completed;
    private TaskPriority priority;
    private LocalDate dueDate;
    private final LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public TaskItem(
            TaskId id,
            String text,
            boolean completed,
            TaskPriority priority,
            LocalDate dueDate,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
        this.id = Objects.requireNonNull(id, "TaskId null olamaz.");
        this.text = normalizeText(text);
        this.completed = completed;
        this.priority = priority == null ? TaskPriority.MEDIUM : priority;
        this.dueDate = dueDate;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt null olamaz.");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt null olamaz.");
    }

    public static TaskItem createNew(String text, TaskPriority priority, LocalDate dueDate, LocalDateTime now) {
        Objects.requireNonNull(now, "Oluşturulma zamanı null olamaz.");
        return new TaskItem(TaskId.generate(), text, false, priority, dueDate, now, now);
    }

    public static TaskItem createNew(String text, LocalDateTime now) {
        return createNew(text, TaskPriority.MEDIUM, null, now);
    }

    public void toggle(LocalDateTime now) {
        Objects.requireNonNull(now, "Güncellenme zamanı null olamaz.");
        this.completed = !this.completed;
        this.updatedAt = now;
    }

    public void setCompleted(boolean completed, LocalDateTime now) {
        Objects.requireNonNull(now, "Güncellenme zamanı null olamaz.");
        this.completed = completed;
        this.updatedAt = now;
    }

    public void rename(String newText, LocalDateTime now) {
        Objects.requireNonNull(now, "Güncellenme zamanı null olamaz.");
        this.text = normalizeText(newText);
        this.updatedAt = now;
    }

    public void changePriority(TaskPriority newPriority, LocalDateTime now) {
        Objects.requireNonNull(newPriority, "Öncelik null olamaz.");
        Objects.requireNonNull(now, "Güncellenme zamanı null olamaz.");
        this.priority = newPriority;
        this.updatedAt = now;
    }

    public void changeDueDate(LocalDate newDueDate, LocalDateTime now) {
        Objects.requireNonNull(now, "Güncellenme zamanı null olamaz.");
        this.dueDate = newDueDate;
        this.updatedAt = now;
    }

    public TaskId id() {
        return id;
    }

    public String text() {
        return text;
    }

    public boolean isCompleted() {
        return completed;
    }

    public TaskPriority priority() {
        return priority;
    }

    public LocalDate dueDate() {
        return dueDate;
    }

    public LocalDateTime createdAt() {
        return createdAt;
    }

    public LocalDateTime updatedAt() {
        return updatedAt;
    }

    private static String normalizeText(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Görev metni boş olamaz.");
        }
        return raw.trim();
    }
}
