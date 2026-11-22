package com.workspace.app.adapter;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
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
import java.time.format.DateTimeFormatter;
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
    private static final DateTimeFormatter BACKUP_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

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
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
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

            JsonNode root;
            try {
                root = objectMapper.readTree(filePath.toFile());
                if (root == null || !root.isArray()) {
                    throw new IOException("Not dosyasının kökü bir dizi olmalıdır.");
                }
            } catch (IOException | RuntimeException ex) {
                storage.clear();
                backupFile(".bak", ex);
                return;
            }

            // Tek bir bozuk kayıt tüm notları kaybettirmemeli: sağlam kayıtlar yüklenir.
            int skipped = 0;
            for (JsonNode node : root) {
                try {
                    NoteRecord record = objectMapper.treeToValue(node, NoteRecord.class);
                    if (record == null) {
                        throw new IOException("Not dosyası null kayıt içeremez.");
                    }
                    Note note = record.toDomain();
                    storage.put(note.id(), note);
                } catch (IOException | RuntimeException ex) {
                    skipped++;
                    LOGGER.log(Level.WARNING, "Bozuk not kaydı atlandı: " + ex.getMessage(), ex);
                }
            }

            if (skipped > 0) {
                // Atlanan kayıtlar bir sonraki kayıtta dosyadan düşecek; özgün dosyayı yedekle.
                backupCopy(".partial-" + LocalDateTime.now().format(BACKUP_STAMP) + ".bak");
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

    private void backupFile(String suffix, Exception cause) {
        Path backupPath = uniqueBackupPath(suffix);
        try {
            Files.move(filePath, backupPath, StandardCopyOption.REPLACE_EXISTING);
            LOGGER.log(Level.WARNING, "Bozuk not dosyası yedeklendi: " + backupPath, cause);
        } catch (IOException moveEx) {
            LOGGER.log(Level.SEVERE, "Bozuk not dosyası yedeklenemedi: " + filePath, moveEx);
        }
    }

    private void backupCopy(String suffix) {
        Path backupPath = uniqueBackupPath(suffix);
        try {
            Files.copy(filePath, backupPath, StandardCopyOption.REPLACE_EXISTING);
            LOGGER.log(Level.WARNING, "Kısmen okunan not dosyasının yedeği alındı: " + backupPath);
        } catch (IOException copyEx) {
            LOGGER.log(Level.SEVERE, "Not dosyası yedeklenemedi: " + filePath, copyEx);
        }
    }

    /** Var olan bir yedeğin üzerine yazmamak için gerekirse zaman damgası ekler. */
    private Path uniqueBackupPath(String suffix) {
        Path candidate = filePath.resolveSibling(filePath.getFileName().toString() + suffix);
        if (Files.notExists(candidate)) {
            return candidate;
        }
        return filePath.resolveSibling(filePath.getFileName().toString() + "."
                + LocalDateTime.now().format(BACKUP_STAMP) + suffix);
    }

    private record NoteRecord(
        UUID id,
        String title,
        String content,
        @JsonAlias({"explicitTags", "tags"})
        List<String> tags,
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
                List.copyOf(note.explicitTags()),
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
            java.util.Set<String> loadedTags = tags == null
                ? java.util.Set.of()
                : java.util.Set.copyOf(tags);

            return new Note(
                new NoteId(id),
                title,
                content,
                loadedTags,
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
