package com.workspace.app.adapter;

import com.workspace.app.layout.WidgetDefinition;
import com.workspace.app.layout.WidgetSpan;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WorkspaceLayoutRepositoryTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldLoadDefaultStateWhenFileDoesNotExist() {
        Path layoutFile = tempDir.resolve("layouts.json");
        WorkspaceLayoutRepository repo = new WorkspaceLayoutRepository(layoutFile);

        WorkspaceLayoutRepository.LayoutState state = repo.load();

        assertNotNull(state);
        assertEquals(WorkspaceLayoutRepository.WORKSPACE_1, state.activeWorkspace());
        assertTrue(state.workspaces().containsKey(WorkspaceLayoutRepository.WORKSPACE_1));
        assertTrue(Files.exists(layoutFile));
    }

    @Test
    void shouldSaveAndLoadStateAtomically() {
        Path layoutFile = tempDir.resolve("layouts.json");
        WorkspaceLayoutRepository repo = new WorkspaceLayoutRepository(layoutFile);

        WorkspaceLayoutRepository.LayoutState customState = new WorkspaceLayoutRepository.LayoutState(
                "Özel Alan",
                java.util.Map.of("Özel Alan", List.of("OVERVIEW", "ANALYTICS"))
        );

        repo.save(customState);
        WorkspaceLayoutRepository.LayoutState loaded = repo.load();

        assertEquals("Özel Alan", loaded.activeWorkspace());
        assertEquals(List.of("OVERVIEW", "ANALYTICS"), loaded.workspaces().get("Özel Alan"));
    }

    @Test
    void shouldBackupCorruptedFileAndReturnDefaults() throws IOException {
        Path layoutFile = tempDir.resolve("layouts.json");
        Files.writeString(layoutFile, "{ bozuk json verisi");

        WorkspaceLayoutRepository repo = new WorkspaceLayoutRepository(layoutFile);
        WorkspaceLayoutRepository.LayoutState state = repo.load();

        assertNotNull(state);
        assertEquals(WorkspaceLayoutRepository.WORKSPACE_1, state.activeWorkspace());
        assertTrue(Files.exists(tempDir.resolve("layouts.json.bak")));
    }

    @Test
    void shouldHaveValidWidgetDefinitionsAndPlaceholders() {
        assertTrue(WidgetDefinition.ANALYTICS.isPlaceholder());
        assertTrue(WidgetDefinition.MUSIC.isPlaceholder());
        assertTrue(WidgetDefinition.AI.isPlaceholder());
        assertFalse(WidgetDefinition.OVERVIEW.isPlaceholder());

        assertEquals(WidgetSpan.WIDE, WidgetDefinition.OVERVIEW.defaultSpan());
        assertEquals(WidgetSpan.SINGLE, WidgetDefinition.CALCULATOR.defaultSpan());
    }
}
