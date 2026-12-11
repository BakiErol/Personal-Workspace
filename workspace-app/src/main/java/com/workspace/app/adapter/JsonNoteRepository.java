package com.workspace.app.adapter;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.workspace.core.notes.domain.Note;
import com.workspace.core.notes.domain.NoteColor;
import com.workspace.core.notes.domain.NoteId;
import com.workspace.core.notes.port.NoteRepository;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public class JsonNoteRepository implements NoteRepository {

    private static final Logger LOGGER = Logger.getLogger(JsonNoteRepository.class.getName());

    private final Path filePath;
    private final ObjectMapper objectMapper;
    private final AtomicJsonWriter atomicWriter;
    private final FileBackupSupport backupSupport;
    private final Map<NoteId, Note> storage = new ConcurrentHashMap<>();
    private final Object fileLock = new Object();

    public JsonNoteRepository() {
        this(defaultStoragePath(), Clock.systemDefaultZone());
    }

    public JsonNoteRepository(Path filePath) {
        this(filePath, Clock.systemDefaultZone());
    }

    public JsonNoteRepository(Path filePath, Clock clock) {
        this.filePath = Objects.requireNonNull(filePath, "Dosya yolu null olamaz.");
        Objects.requireNonNull(clock, "Clock null olamaz.");
        this.objectMapper = JsonMapperFactory.create();
        this.atomicWriter = new AtomicJsonWriter(objectMapper);
        this.backupSupport = new FileBackupSupport(clock);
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
                backupSupport.backupCorruptedMove(filePath, ex);
                return;
            }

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
                backupSupport.backupPartialCopy(filePath);
            }
        }
    }

    private void persistToDisk() {
        List<NoteRecord> records = storage.values().stream()
                .map(NoteRecord::fromDomain)
                .toList();
        atomicWriter.write(records, filePath);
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
            NoteColor parsedColor = NoteColor.fromString(color);
            Set<String> loadedTags = new LinkedHashSet<>();
            if (tags != null) {
                for (String tag : tags) {
                    if (tag != null && !tag.isBlank()) {
                        loadedTags.add(tag);
                    }
                }
            }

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
