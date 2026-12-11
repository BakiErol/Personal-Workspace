package com.workspace.core.tasks;

import com.workspace.core.common.event.EventBus;
import com.workspace.core.tasks.domain.TaskItem;
import com.workspace.core.tasks.dto.TaskItemView;
import com.workspace.core.tasks.event.TasksChangedEvent;
import com.workspace.core.tasks.exception.TaskNotFoundException;
import com.workspace.core.tasks.port.TaskRepository;
import com.workspace.core.tasks.service.TaskService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class TaskServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Europe/Istanbul");
    private static final Instant START = Instant.parse("2026-12-11T09:00:00Z");

    private MutableClock clock;
    private EventBus eventBus;
    private TaskService taskService;
    private List<TasksChangedEvent> events;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(START, ZONE);
        eventBus = new EventBus();
        events = new ArrayList<>();
        eventBus.subscribe(TasksChangedEvent.class, events::add);

        TaskRepository stubRepo = new TaskRepository() {
            private List<TaskItem> store = new ArrayList<>();

            @Override
            public List<TaskItem> findAll() {
                return new ArrayList<>(store);
            }

            @Override
            public void saveAll(List<TaskItem> tasks) {
                this.store = new ArrayList<>(tasks);
            }
        };

        taskService = new TaskService(stubRepo, eventBus, clock);
    }

    @Test
    void shouldOrderTasksByCompletionPriorityDueDateAndUpdatedAt() {
        TaskItemView low = taskService.addTask("Düşük öncelik", "LOW", LocalDate.of(2026, 12, 20));
        clock.advance(Duration.ofMinutes(5));
        TaskItemView highLater = taskService.addTask("Yüksek geç", "HIGH", LocalDate.of(2026, 12, 15));
        clock.advance(Duration.ofMinutes(5));
        TaskItemView highSoon = taskService.addTask("Yüksek yakın", "HIGH", LocalDate.of(2026, 12, 12));
        clock.advance(Duration.ofMinutes(5));
        TaskItemView doneHigh = taskService.addTask("Tamamlanan yüksek", "HIGH", LocalDate.of(2026, 12, 11));
        taskService.toggleTask(doneHigh.id());

        List<UUID> orderedIds = taskService.listTasks().stream().map(TaskItemView::id).toList();
        assertEquals(List.of(highSoon.id(), highLater.id(), low.id(), doneHigh.id()), orderedIds);
        assertEquals(3, taskService.countPending());
    }

    @Test
    void shouldRenameChangePriorityDueDateAndClearCompleted() {
        TaskItemView created = taskService.addTask("İlk görev");
        TaskItemView renamed = taskService.updateTask(created.id(), "Güncellenmiş görev");
        assertEquals("Güncellenmiş görev", renamed.text());

        TaskItemView high = taskService.changePriority(created.id(), "Yüksek");
        assertEquals("HIGH", high.priority());

        LocalDate due = LocalDate.of(2026, 12, 30);
        TaskItemView withDue = taskService.changeDueDate(created.id(), due);
        assertEquals(due, withDue.dueDate());

        taskService.toggleTask(created.id());
        assertEquals(0, taskService.countPending());

        int removed = taskService.clearCompleted();
        assertEquals(1, removed);
        assertTrue(taskService.listTasks().isEmpty());
        assertFalse(events.isEmpty());
    }

    @Test
    void shouldThrowTaskNotFoundExceptionAndRejectBlankText() {
        assertThrows(IllegalArgumentException.class, () -> taskService.addTask("   "));
        assertThrows(TaskNotFoundException.class, () -> taskService.toggleTask(UUID.randomUUID()));
        assertThrows(TaskNotFoundException.class, () -> taskService.updateTask(UUID.randomUUID(), "Yeni"));
        assertThrows(TaskNotFoundException.class, () -> taskService.changePriority(UUID.randomUUID(), "HIGH"));
    }

    private static final class MutableClock extends Clock {
        private Instant instant;
        private final ZoneId zone;

        MutableClock(Instant instant, ZoneId zone) {
            this.instant = instant;
            this.zone = zone;
        }

        void advance(Duration duration) {
            this.instant = this.instant.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return zone;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return new MutableClock(instant, zone);
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
