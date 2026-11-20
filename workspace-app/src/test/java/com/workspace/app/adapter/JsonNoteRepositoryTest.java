package com.workspace.app.adapter;

import com.workspace.core.notes.domain.Note;
import com.workspace.core.notes.domain.NoteColor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class JsonNoteRepositoryTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldPersistAndReloadAllNoteFieldsAcrossRepositoryInstances() {
        Path storageFile = tempDir.resolve("notes.json");
        JsonNoteRepository writerRepo = new JsonNoteRepository(storageFile);

        LocalDateTime createdAt = LocalDateTime.of(2026, 11, 20, 10, 30);
        Note activePinned = Note.createNew("Mimari Not", "Detaylar #java #hexagonal", NoteColor.BRASS, createdAt);
        activePinned.pin(createdAt.plusMinutes(5));

        Note trashedUntitled = Note.createNew(null, "Silinecek taslak", NoteColor.RUST, createdAt.plusHours(1));
        trashedUntitled.moveToTrash(createdAt.plusHours(2));

        writerRepo.save(activePinned);
        writerRepo.save(trashedUntitled);

        // Yeni bir repository örneği diski sıfırdan okumalı
        JsonNoteRepository readerRepo = new JsonNoteRepository(storageFile);
        assertEquals(2, readerRepo.findAll().size());

        Optional<Note> reloadedPinned = readerRepo.findById(activePinned.id());
        assertTrue(reloadedPinned.isPresent());
        assertEquals("Mimari Not", reloadedPinned.get().title());
        assertEquals("Detaylar #java #hexagonal", reloadedPinned.get().content());
        assertTrue(reloadedPinned.get().isPinned());
        assertFalse(reloadedPinned.get().isArchived());
        assertEquals(NoteColor.BRASS, reloadedPinned.get().color());
        assertEquals(createdAt, reloadedPinned.get().createdAt());
        assertEquals(createdAt.plusMinutes(5), reloadedPinned.get().updatedAt());
        assertNull(reloadedPinned.get().deletedAt());

        Optional<Note> reloadedTrashed = readerRepo.findById(trashedUntitled.id());
        assertTrue(reloadedTrashed.isPresent());
        assertNull(reloadedTrashed.get().title());
        assertTrue(reloadedTrashed.get().isTrashed());
        assertEquals(createdAt.plusHours(2), reloadedTrashed.get().deletedAt());
    }

    @Test
    void shouldPersistDeletionWhenNoteIsRemoved() {
        Path storageFile = tempDir.resolve("notes.json");
        JsonNoteRepository repo = new JsonNoteRepository(storageFile);

        LocalDateTime now = LocalDateTime.of(2026, 11, 20, 11, 0);
        Note first = Note.createNew("Birinci", "İçerik 1", NoteColor.DEFAULT, now);
        Note second = Note.createNew("İkinci", "İçerik 2", NoteColor.SAGE, now);

        repo.save(first);
        repo.save(second);
        repo.deleteById(first.id());

        JsonNoteRepository reloaded = new JsonNoteRepository(storageFile);
        assertEquals(1, reloaded.findAll().size());
        assertTrue(reloaded.findById(first.id()).isEmpty());
        assertTrue(reloaded.findById(second.id()).isPresent());
    }

    @Test
    void shouldStartCleanlyWhenStorageFileDoesNotExistYet() {
        Path nestedMissingFile = tempDir.resolve("alt-klasor").resolve("notes.json");
        JsonNoteRepository repo = new JsonNoteRepository(nestedMissingFile);

        assertTrue(repo.findAll().isEmpty());
        assertFalse(Files.exists(nestedMissingFile));
    }

    @Test
    void shouldBackupCorruptedFileToBakAndOpenWithEmptyStorage() throws IOException {
        Path storageFile = tempDir.resolve("notes.json");
        String corruptedPayload = "{ bozuk-json-verisi: [1, 2, ";
        Files.writeString(storageFile, corruptedPayload);

        JsonNoteRepository repo = new JsonNoteRepository(storageFile);

        assertTrue(repo.findAll().isEmpty());
        assertFalse(Files.exists(storageFile));

        Path backupFile = tempDir.resolve("notes.json.bak");
        assertTrue(Files.exists(backupFile));
        assertEquals(corruptedPayload, Files.readString(backupFile));
    }

    @Test
    void shouldNotLeaveTemporaryFilesAfterAtomicWrite() throws IOException {
        Path storageFile = tempDir.resolve("notes.json");
        JsonNoteRepository repo = new JsonNoteRepository(storageFile);

        repo.save(Note.createNew("Atomik Test", "İçerik", NoteColor.SLATE, LocalDateTime.now()));

        try (Stream<Path> files = Files.list(tempDir)) {
            List<String> fileNames = files.map(p -> p.getFileName().toString()).toList();
            assertEquals(List.of("notes.json"), fileNames);
        }
    }
}