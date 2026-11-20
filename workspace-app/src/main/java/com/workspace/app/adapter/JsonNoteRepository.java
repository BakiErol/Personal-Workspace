package com.workspace.app.adapter;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.workspace.core.notes.domain.Note;
import com.workspace.core.notes.domain.NoteColor;
import com.workspace.core.notes.domain.NoteId;
import com.workspace.core.notes.port.NoteRepository;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public class JsonNoteRepository implements NoteRepository {

    private static final Logger LOGGER = Logger.getLogger(JsonNoteRepository.class.getName());

    private final Path filePath;
    private final ObjectMapper objectMapper;
    private final Map<NoteId, Note> storage = new ConcurrentHashMap<>();
    private final Object fileLock = new Object();

    public JsonNoteRepository() {
        this(defaultStoragePath());
    }

    public JsonNoteRepository(Path filePath) {
        this.filePath = Objects.requireNonNull(filePath, "Dosya yolu null olamaz.");
        this.objectMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        loadFromDisk();
    }

    public static Path defaultStoragePath() {
        return Path.of(System.getProperty("user.home"), ".personal-workspace", "notes.json");
    }

    @Override
    public void save(Note note) {
        Objects.requireNonNull(note, "Kaydedilecek not null olamaz.");
        synchronized (fileLock) {
            storage.put(note.id(), note);
            persistToDisk();
        }
    }

    @Override
    public Optional<Note> findById(NoteId id) {
        Objects.requireNonNull(id, "NoteId null olamaz.");
        return Optional.ofNullable(storage.get(id));
    }

    @Override
    public List<Note> findAll() {
        return new ArrayList<>(storage.values());
    }

    @Override
    public void deleteById(NoteId id) {
        Objects.requireNonNull(id, "NoteId null olamaz.");
        synchronized (fileLock) {
            if (storage.remove(id) != null) {
                persistToDisk();
            }
        }
    }

    private void loadFromDisk() {
        synchronized (fileLock) {
            storage.clear();
            if (Files.notExists(filePath)) {
                return;
            }

            try {
                List<NoteRecord> records = objectMapper.readValue(
                        filePath.toFile(),
                        new TypeReference<List<NoteRecord>>() {}
                );
                if (records == null) {
                    throw new IOException("Not dosyası kök dizisi null olamaz.");
                }
                for (NoteRecord record : records) {
                    if (record == null) {
                        throw new IOException("Not dosyası null kayıt içeremez.");
                    }
                    Note note = record.toDomain();
                    storage.put(note.id(), note);
                }
            } catch (IOException | RuntimeException ex) {
                storage.clear();
                backupCorruptedFile(ex);
            }
        }
    }

    private void persistToDisk() {
        Path tempFile = null;
        try {
            Path parentDir = filePath.getParent();
            if (parentDir != null) {
                Files.createDirectories(parentDir);
                tempFile = Files.createTempFile(parentDir, "notes-", ".tmp");
            } else {
                tempFile = Files.createTempFile("notes-", ".tmp");
            }

            List<NoteRecord> records = storage.values().stream()
                    .map(NoteRecord::fromDomain)
                    .toList();

            objectMapper.writerWithDefaultPrettyPrinter().writeValue(tempFile.toFile(), records);

            try {
                Files.move(tempFile, filePath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(tempFile, filePath, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Notlar diske yazılamadı: " + filePath, ex);
        } finally {
            if (tempFile != null) {
                try {
                    Files.deleteIfExists(tempFile);
                } catch (IOException ignored) {
                    // Geçici dosya temizleme hatası ana işlemi bozmamalı
                }
            }
        }
    }

    private void backupCorruptedFile(Exception cause) {
        Path backupPath = filePath.resolveSibling(filePath.getFileName().toString() + ".bak");
        try {
            Files.move(filePath, backupPath, StandardCopyOption.REPLACE_EXISTING);
            LOGGER.log(Level.WARNING, "Bozuk not dosyası yedeklendi: " + backupPath, cause);
        } catch (IOException moveEx) {
            LOGGER.log(Level.SEVERE, "Bozuk not dosyası yedeklenemedi: " + filePath, moveEx);
        }
    }

    private record NoteRecord(
            UUID id,
            String title,
            String content,
            boolean pinned,
            boolean archived,
            String color,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            LocalDateTime deletedAt
    ) {
        private static NoteRecord fromDomain(Note note) {
            return new NoteRecord(
                    note.id().value(),
                    note.title(),
                    note.content(),
                    note.isPinned(),
                    note.isArchived(),
                    note.color().name(),
                    note.createdAt(),
                    note.updatedAt(),
                    note.deletedAt()
            );
        }

        private Note toDomain() {
            if (id == null || createdAt == null || updatedAt == null) {
                throw new IllegalArgumentException("Zorunlu not alanları eksik (id, createdAt veya updatedAt null).");
            }
            NoteColor parsedColor = (color == null || color.isBlank())
                    ? NoteColor.DEFAULT
                    : NoteColor.valueOf(color.trim().toUpperCase(Locale.ROOT));

            return new Note(
                    new NoteId(id),
                    title,
                    content,
                    pinned,
                    archived,
                    parsedColor,
                    createdAt,
                    updatedAt,
                    deletedAt
            );
        }
    }
}