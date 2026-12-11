package com.workspace.app.ui;

import com.workspace.core.notes.dto.NoteView;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class NoteMarkdownExportTest {

    @Test
    void shouldFormatNoteAsCleanMarkdownAndSanitizeFileName() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 11, 18, 0);
        NoteView note = new NoteView(
                UUID.randomUUID(),
                "Haftalık Plan: 2026/12",
                "Görevler tamamlanacak.",
                new LinkedHashSet<>(List.of("plan", "java")),
                false,
                false,
                "SKY",
                "#5CB8E6",
                now,
                now,
                false,
                false
        );

        String md = NotesController.formatNoteAsMarkdown(note);
        assertTrue(md.startsWith("# Haftalık Plan: 2026/12\n\n"));
        assertTrue(md.contains("#plan #java\n\n"));
        assertTrue(md.endsWith("Görevler tamamlanacak.\n"));

        assertEquals("Haftalık_Plan-_2026-12", NotesController.sanitizeFileName(note.title()));
        assertEquals("basliksiz-not", NotesController.sanitizeFileName("   "));
    }
}
