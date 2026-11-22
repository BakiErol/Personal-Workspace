package com.workspace.core.tasks.service;

import com.workspace.core.common.event.EventBus;
import com.workspace.core.tasks.domain.TaskItem;
import com.workspace.core.tasks.dto.TaskItemView;
import com.workspace.core.tasks.event.TasksChangedEvent;
import com.workspace.core.tasks.port.TaskRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class TaskService {

    private final TaskRepository taskRepository;
    private final EventBus eventBus;
    private final Clock clock;

    public TaskService(TaskRepository taskRepository, EventBus eventBus, Clock clock) {
        this.taskRepository = Objects.requireNonNull(taskRepository, "TaskRepository null olamaz.");
        this.eventBus = Objects.requireNonNull(eventBus, "EventBus null olamaz.");
        this.clock = Objects.requireNonNull(clock, "Clock null olamaz.");
    }

    public TaskService(TaskRepository taskRepository, EventBus eventBus) {
        this(taskRepository, eventBus, Clock.systemDefaultZone());
    }

    public List<TaskItemView> listTasks() {
        return taskRepository.findAll().stream()
            .map(this::toView)
            .toList();
    }

    public TaskItemView addTask(String text) {
        List<TaskItem> tasks = new ArrayList<>(taskRepository.findAll());
        TaskItem created = TaskItem.createNew(text);
        tasks.add(created);
        persistAndNotify(tasks);
        return toView(created);
    }

    public TaskItemView toggleTask(UUID id) {
        Objects.requireNonNull(id, "Task id null olamaz.");
        List<TaskItem> tasks = new ArrayList<>(taskRepository.findAll());
        TaskItem target = findById(tasks, id);
        target.toggle();
        persistAndNotify(tasks);
        return toView(target);
    }

    public TaskItemView updateTask(UUID id, String newText) {
        Objects.requireNonNull(id, "Task id null olamaz.");
        List<TaskItem> tasks = new ArrayList<>(taskRepository.findAll());
        TaskItem target = findById(tasks, id);
        target.rename(newText);
        persistAndNotify(tasks);
        return toView(target);
    }

    public void deleteTask(UUID id) {
        Objects.requireNonNull(id, "Task id null olamaz.");
        List<TaskItem> tasks = new ArrayList<>(taskRepository.findAll());
        boolean removed = tasks.removeIf(item -> item.id().equals(id));
        if (removed) {
            persistAndNotify(tasks);
        }
    }

    public List<TaskItemView> reloadFromSource() {
        List<TaskItemView> current = listTasks();
        eventBus.publish(new TasksChangedEvent(current, LocalDateTime.now(clock)));
        return current;
    }

    public String sourceDescription() {
        return taskRepository.sourceDescription();
    }

    private void persistAndNotify(List<TaskItem> tasks) {
        taskRepository.saveAll(tasks);
        List<TaskItemView> views = tasks.stream().map(this::toView).toList();
        eventBus.publish(new TasksChangedEvent(views, LocalDateTime.now(clock)));
    }

    private TaskItem findById(List<TaskItem> tasks, UUID id) {
        return tasks.stream()
            .filter(item -> item.id().equals(id))
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Görev bulunamadı: " + id));
    }

    private TaskItemView toView(TaskItem item) {
        return new TaskItemView(item.id(), item.text(), item.isCompleted());
    }
}
