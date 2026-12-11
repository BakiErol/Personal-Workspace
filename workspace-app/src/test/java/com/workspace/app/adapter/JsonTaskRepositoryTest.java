package com.workspace.app.adapter;

import com.workspace.core.tasks.domain.TaskItem;
import com.workspace.core.tasks.domain.TaskPriority;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class JsonTaskRepositoryTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldPersistAndReloadTasksWithPriorityAndDueDate() {
        Path tasksFile = tempDir.resolve("tasks.json");
        JsonTaskRepository repo = new JsonTaskRepository(tasksFile);

        LocalDateTime now = LocalDateTime.of(2026, 12, 11, 14, 0);
        TaskItem t1 = TaskItem.createNew("Sunum hazırla", TaskPriority.HIGH, LocalDate.of(2026, 12, 15), now);
        TaskItem t2 = TaskItem.createNew("Alışveriş", TaskPriority.LOW, null, now);
        t2.toggle(now.plusMinutes(10));

        repo.saveAll(List.of(t1, t2));

        JsonTaskRepository reloaded = new JsonTaskRepository(tasksFile);
        List<TaskItem> loaded = reloaded.findAll();
        assertEquals(2, loaded.size());
        assertEquals("Sunum hazırla", loaded.get(0).text());
        assertEquals(TaskPriority.HIGH, loaded.get(0).priority());
        assertEquals(LocalDate.of(2026, 12, 15), loaded.get(0).dueDate());
        assertTrue(loaded.get(1).isCompleted());
    }

    @Test
    void shouldBackupCorruptedFileAndSkipSingleBrokenRecord() throws IOException {
        Path badFile = tempDir.resolve("bad-tasks.json");
        Files.writeString(badFile, "{ bozuk");
        JsonTaskRepository badRepo = new JsonTaskRepository(badFile);
        assertTrue(badRepo.findAll().isEmpty());
        assertTrue(Files.exists(tempDir.resolve("bad-tasks.json.bak")));

        Path partialFile = tempDir.resolve("partial-tasks.json");
        Files.writeString(partialFile, """
                [
                  {"id":"11111111-1111-1111-1111-111111111111","text":"Sağlam","completed":false,"priority":"HIGH","futureField":true},
                  {"id":null,"text":"Bozuk"}
                ]
                """);
        JsonTaskRepository partialRepo = new JsonTaskRepository(partialFile);
        assertEquals(1, partialRepo.findAll().size());
        assertEquals("Sağlam", partialRepo.findAll().get(0).text());
        try (Stream<Path> files = Files.list(tempDir)) {
            assertTrue(files.anyMatch(p -> p.getFileName().toString().contains(".partial-")));
        }
    }
}
