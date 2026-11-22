package com.workspace.core.tasks.domain;

import java.util.Objects;
import java.util.UUID;

public class TaskItem {

    private final UUID id;
    private String text;
    private boolean completed;

    public TaskItem(UUID id, String text, boolean completed) {
        this.id = Objects.requireNonNull(id, "Task id null olamaz.");
        this.text = normalizeText(text);
        this.completed = completed;
    }

    public static TaskItem createNew(String text) {
        return new TaskItem(UUID.randomUUID(), text, false);
    }

    public void toggle() {
        this.completed = !this.completed;
    }

    public void setCompleted(boolean completed) {
        this.completed = completed;
    }

    public void rename(String newText) {
        this.text = normalizeText(newText);
    }

    public UUID id() {
        return id;
    }

    public String text() {
        return text;
    }

    public boolean isCompleted() {
        return completed;
    }

    private static String normalizeText(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Görev metni boş olamaz.");
        }
        return raw.trim();
    }
}
