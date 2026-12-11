package com.workspace.core.tasks.exception;

import java.util.UUID;

public class TaskNotFoundException extends RuntimeException {

    public TaskNotFoundException(UUID taskId) {
        super("Görev bulunamadı: " + taskId);
    }
}
