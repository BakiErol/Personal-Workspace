package com.workspace.core.tasks.port;

import com.workspace.core.tasks.domain.TaskItem;

import java.util.List;

public interface TaskRepository {

    List<TaskItem> findAll();

    void saveAll(List<TaskItem> tasks);

    String sourceDescription();
}
