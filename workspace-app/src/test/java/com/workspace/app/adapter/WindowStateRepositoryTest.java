package com.workspace.app.adapter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class WindowStateRepositoryTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldSaveAndReloadWindowBoundsAndActiveModule() {
        Path stateFile = tempDir.resolve("window-state.json");
        WindowStateRepository repo = new WindowStateRepository(stateFile);

        assertTrue(repo.load().isEmpty());

        WindowStateRepository.WindowState saved = new WindowStateRepository.WindowState(
                1320.0, 840.0, 120.0, 80.0, false, "tasks"
        );
        repo.save(saved);

        Optional<WindowStateRepository.WindowState> loaded = repo.load();
        assertTrue(loaded.isPresent());
        assertEquals(1320.0, loaded.get().width());
        assertEquals(840.0, loaded.get().height());
        assertEquals("tasks", loaded.get().activeModuleId());
    }

    @Test
    void shouldBackupCorruptedWindowStateAndIgnoreUnknownFields() throws IOException {
        Path badFile = tempDir.resolve("bad-window.json");
        Files.writeString(badFile, "{ bozuk");
        WindowStateRepository badRepo = new WindowStateRepository(badFile);
        assertTrue(badRepo.load().isEmpty());
        assertTrue(Files.exists(tempDir.resolve("bad-window.json.bak")));

        Path futureFile = tempDir.resolve("future-window.json");
        Files.writeString(futureFile, """
                {
                  "width": 1200,
                  "height": 760,
                  "maximized": true,
                  "activeModuleId": "dashboard",
                  "futureThemeScale": 1.25
                }
                """);
        WindowStateRepository futureRepo = new WindowStateRepository(futureFile);
        WindowStateRepository.WindowState state = futureRepo.load().orElseThrow();
        assertTrue(state.maximized());
        assertEquals("dashboard", state.activeModuleId());
    }
}
