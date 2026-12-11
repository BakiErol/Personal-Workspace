package com.workspace.core.tasks.service;

import com.workspace.core.common.event.EventBus;
import com.workspace.core.tasks.domain.TaskId;
import com.workspace.core.tasks.domain.TaskItem;
import com.workspace.core.tasks.domain.TaskPriority;
import com.workspace.core.tasks.dto.TaskItemView;
import com.workspace.core.tasks.event.TasksChangedEvent;
import com.workspace.core.tasks.exception.TaskNotFoundException;
import com.workspace.core.tasks.port.TaskRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class TaskService {

    private static final Comparator<TaskItem> TASK_ORDER = Comparator
            .comparing(TaskItem::isCompleted)
            .thenComparing((TaskItem item) -> item.priority().weight(), Comparator.reverseOrder())
            .thenComparing(TaskItem::dueDate, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(TaskItem::updatedAt, Comparator.reverseOrder());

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
                .sorted(TASK_ORDER)
                .map(this::toView)
                .toList();
    }

    public long countPending() {
        return taskRepository.findAll().stream()
                .filter(item -> !item.isCompleted())
                .count();
    }

    public TaskItemView addTask(String text) {
        return addTask(text, "MEDIUM", null);
    }

    public TaskItemView addTask(String text, String priorityName, LocalDate dueDate) {
        List<TaskItem> tasks = new ArrayList<>(taskRepository.findAll());
        LocalDateTime now = LocalDateTime.now(clock);
        TaskPriority priority = TaskPriority.fromString(priorityName);
        TaskItem created = TaskItem.createNew(text, priority, dueDate, now);
        tasks.add(created);
        persistAndNotify(tasks, now);
        return toView(created);
    }

    public TaskItemView toggleTask(UUID id) {
        Objects.requireNonNull(id, "Task id null olamaz.");
        List<TaskItem> tasks = new ArrayList<>(taskRepository.findAll());
        TaskItem target = findById(tasks, id);
        LocalDateTime now = LocalDateTime.now(clock);
        target.toggle(now);
        persistAndNotify(tasks, now);
        return toView(target);
    }

    public TaskItemView updateTask(UUID id, String newText) {
        Objects.requireNonNull(id, "Task id null olamaz.");
        List<TaskItem> tasks = new ArrayList<>(taskRepository.findAll());
        TaskItem target = findById(tasks, id);
        LocalDateTime now = LocalDateTime.now(clock);
        target.rename(newText, now);
        persistAndNotify(tasks, now);
        return toView(target);
    }

    public TaskItemView changePriority(UUID id, String priorityName) {
        Objects.requireNonNull(id, "Task id null olamaz.");
        List<TaskItem> tasks = new ArrayList<>(taskRepository.findAll());
        TaskItem target = findById(tasks, id);
        LocalDateTime now = LocalDateTime.now(clock);
        target.changePriority(TaskPriority.fromString(priorityName), now);
        persistAndNotify(tasks, now);
        return toView(target);
    }

    public TaskItemView changeDueDate(UUID id, LocalDate dueDate) {
        Objects.requireNonNull(id, "Task id null olamaz.");
        List<TaskItem> tasks = new ArrayList<>(taskRepository.findAll());
        TaskItem target = findById(tasks, id);
        LocalDateTime now = LocalDateTime.now(clock);
        target.changeDueDate(dueDate, now);
        persistAndNotify(tasks, now);
        return toView(target);
    }

    public void deleteTask(UUID id) {
        Objects.requireNonNull(id, "Task id null olamaz.");
        List<TaskItem> tasks = new ArrayList<>(taskRepository.findAll());
        TaskId targetId = new TaskId(id);
        boolean removed = tasks.removeIf(item -> item.id().equals(targetId));
        if (removed) {
            persistAndNotify(tasks, LocalDateTime.now(clock));
        }
    }

    public int clearCompleted() {
        List<TaskItem> tasks = new ArrayList<>(taskRepository.findAll());
        int before = tasks.size();
        tasks.removeIf(TaskItem::isCompleted);
        int removed = before - tasks.size();
        if (removed > 0) {
            persistAndNotify(tasks, LocalDateTime.now(clock));
        }
        return removed;
    }

    public List<TaskItemView> reloadFromSource() {
        List<TaskItemView> current = listTasks();
        eventBus.publish(new TasksChangedEvent(current, LocalDateTime.now(clock)));
        return current;
    }

    private void persistAndNotify(List<TaskItem> tasks, LocalDateTime now) {
        taskRepository.saveAll(tasks);
        List<TaskItemView> views = tasks.stream()
                .sorted(TASK_ORDER)
                .map(this::toView)
                .toList();
        eventBus.publish(new TasksChangedEvent(views, now));
    }

    private TaskItem findById(List<TaskItem> tasks, UUID id) {
        TaskId targetId = new TaskId(id);
        return tasks.stream()
                .filter(item -> item.id().equals(targetId))
                .findFirst()
                .orElseThrow(() -> new TaskNotFoundException(id));
    }

    private TaskItemView toView(TaskItem item) {
        return new TaskItemView(
                item.id().value(),
                item.text(),
                item.isCompleted(),
                item.priority().name(),
                item.dueDate(),
                item.createdAt(),
                item.updatedAt()
        );
    }
}
