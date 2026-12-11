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
        Note activePinned = Note.createNew("Mimari Not", "Detaylar #java #hexagonal", NoteColor.SKY, createdAt);
        activePinned.pin(createdAt.plusMinutes(5));

        Note trashedUntitled = Note.createNew(null, "Silinecek taslak", NoteColor.CORAL, createdAt.plusHours(1));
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
        assertEquals(NoteColor.SKY, reloadedPinned.get().color());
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
        Note second = Note.createNew("İkinci", "İçerik 2", NoteColor.EMERALD, now);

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

        repo.save(Note.createNew("Atomik Test", "İçerik", NoteColor.AMBER, LocalDateTime.now()));

        try (Stream<Path> files = Files.list(tempDir)) {
            List<String> fileNames = files.map(p -> p.getFileName().toString()).toList();
            assertEquals(List.of("notes.json"), fileNames);
        }
    }

    private static final String VALID_RECORD = """
            {"id":"%s","title":"%s","content":"içerik","pinned":false,"archived":false,
             "color":"%s","createdAt":"2026-11-20T10:00:00","updatedAt":"2026-11-20T10:00:00",
             "deletedAt":null%s}""";

    @Test
    void shouldIgnoreUnknownJsonPropertiesInsteadOfTreatingFileAsCorrupted() throws IOException {
        Path storageFile = tempDir.resolve("notes.json");
        String id = java.util.UUID.randomUUID().toString();
        Files.writeString(storageFile, "[" + VALID_RECORD.formatted(id, "Gelecek sürüm", "BRASS",
                ",\"checklist\":[{\"text\":\"x\",\"done\":true}]") + "]");

        JsonNoteRepository repo = new JsonNoteRepository(storageFile);

        assertEquals(1, repo.findAll().size());
        assertEquals(NoteColor.AMBER, repo.findAll().get(0).color());
        assertFalse(Files.exists(tempDir.resolve("notes.json.bak")));
    }

    @Test
    void shouldSkipOnlyBrokenRecordAndKeepValidNotes() throws IOException {
        Path storageFile = tempDir.resolve("notes.json");
        String goodId = java.util.UUID.randomUUID().toString();
        String badId = java.util.UUID.randomUUID().toString();
        Files.writeString(storageFile, "[" + VALID_RECORD.formatted(goodId, "Sağlam", "SAGE", "") + ","
                + VALID_RECORD.formatted(badId, "Bozuk renk", "PEMBE", "") + "]");

        JsonNoteRepository repo = new JsonNoteRepository(storageFile);

        assertEquals(1, repo.findAll().size());
        assertEquals("Sağlam", repo.findAll().get(0).title());
        try (Stream<Path> files = Files.list(tempDir)) {
            assertTrue(files.anyMatch(p -> p.getFileName().toString().contains(".partial-")));
        }
    }

    @Test
    void shouldNotOverwriteExistingBackupWhenFileIsCorruptedAgain() throws IOException {
        Path storageFile = tempDir.resolve("notes.json");
        Path firstBackup = tempDir.resolve("notes.json.bak");
        Files.writeString(firstBackup, "eski-yedek");
        Files.writeString(storageFile, "{ yine bozuk");

        new JsonNoteRepository(storageFile);

        assertEquals("eski-yedek", Files.readString(firstBackup));
        try (Stream<Path> files = Files.list(tempDir)) {
            long backups = files.filter(p -> p.getFileName().toString().endsWith(".bak")).count();
            assertEquals(2, backups);
        }
    }

    @Test
    void shouldEncryptSecretNotesOnDiskAndPreserveCiphertextWhenLocked() throws IOException {
        Path notesFile = tempDir.resolve("notes.json");
        Path secFile = tempDir.resolve("security.json");
        java.time.Clock clock = java.time.Clock.systemDefaultZone();

        NoteSecretManager vault = new NoteSecretManager(secFile, clock);
        vault.setPassword("kasa-parola-123");

        JsonNoteRepository writerRepo = new JsonNoteRepository(notesFile, clock, vault);
        LocalDateTime now = LocalDateTime.of(2026, 12, 11, 16, 0);
        Note secretNote = Note.createNew("Kasa", "Çok gizli banka şifresi #gizli", NoteColor.AMBER, now);
        writerRepo.save(secretNote);

        // Diskte düz metin bulunmamalı
        String diskJson = Files.readString(notesFile);
        assertFalse(diskJson.contains("banka şifresi"), "Gizli not içeriği diskte şifreli saklanmalı");
        assertTrue(diskJson.contains("\"encrypted\" : true"));

        // Kilitliyken yeniden yüklenince içerik boş/maskeli dönmeli, meta değişiklikte şifreli metin korunmalı
        NoteSecretManager lockedVault = new NoteSecretManager(secFile, clock);
        JsonNoteRepository lockedRepo = new JsonNoteRepository(notesFile, clock, lockedVault);
        Note loadedLocked = lockedRepo.findById(secretNote.id()).orElseThrow();
        assertTrue(loadedLocked.isSecret());
        assertEquals("", loadedLocked.content());

        loadedLocked.pin(now.plusMinutes(2));
        lockedRepo.save(loadedLocked);

        // Parola açılıp senkronize edilince orijinal içerik geri gelmeli
        assertTrue(lockedVault.unlockWithPassword("kasa-parola-123"));
        lockedRepo.syncSecrets();
        Note unlocked = lockedRepo.findById(secretNote.id()).orElseThrow();
        assertEquals("Çok gizli banka şifresi #gizli", unlocked.content());
        assertTrue(unlocked.isPinned());
    }
}
