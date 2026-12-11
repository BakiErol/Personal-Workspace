package com.workspace.app.adapter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.workspace.core.tasks.domain.TaskId;
import com.workspace.core.tasks.domain.TaskItem;
import com.workspace.core.tasks.domain.TaskPriority;
import com.workspace.core.tasks.port.TaskRepository;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

public class JsonTaskRepository implements TaskRepository {

    private static final Logger LOGGER = Logger.getLogger(JsonTaskRepository.class.getName());

    private final Path filePath;
    private final ObjectMapper mapper;
    private final AtomicJsonWriter atomicWriter;
    private final FileBackupSupport backupSupport;
    private final Clock clock;
    private final Object fileLock = new Object();
    private List<TaskItem> cache = new ArrayList<>();

    public JsonTaskRepository() {
        this(defaultStoragePath(), Clock.systemDefaultZone());
    }

    public JsonTaskRepository(Path filePath) {
        this(filePath, Clock.systemDefaultZone());
    }

    public JsonTaskRepository(Path filePath, Clock clock) {
        this.filePath = Objects.requireNonNull(filePath, "Dosya yolu null olamaz.");
        this.clock = Objects.requireNonNull(clock, "Clock null olamaz.");
        this.mapper = JsonMapperFactory.create();
        this.atomicWriter = new AtomicJsonWriter(mapper);
        this.backupSupport = new FileBackupSupport(clock);
        loadFromDisk();
    }

    public static Path defaultStoragePath() {
        return Path.of(System.getProperty("user.home"), ".personal-workspace", "tasks.json");
    }

    @Override
    public List<TaskItem> findAll() {
        synchronized (fileLock) {
            return new ArrayList<>(cache);
        }
    }

    @Override
    public void saveAll(List<TaskItem> tasks) {
        Objects.requireNonNull(tasks, "Görev listesi null olamaz.");
        synchronized (fileLock) {
            cache = new ArrayList<>(tasks);
            List<TaskRecord> records = cache.stream().map(TaskRecord::fromDomain).toList();
            atomicWriter.write(records, filePath);
        }
    }

    private void loadFromDisk() {
        synchronized (fileLock) {
            cache.clear();
            if (Files.notExists(filePath)) {
                return;
            }

            JsonNode root;
            try {
                root = mapper.readTree(filePath.toFile());
                if (root == null || !root.isArray()) {
                    throw new IOException("Görev dosyasının kökü bir dizi olmalıdır.");
                }
            } catch (IOException | RuntimeException ex) {
                cache.clear();
                backupSupport.backupCorruptedMove(filePath, ex);
                return;
            }

            int skipped = 0;
            LocalDateTime fallbackTime = LocalDateTime.now(clock);
            for (JsonNode node : root) {
                try {
                    TaskRecord record = mapper.treeToValue(node, TaskRecord.class);
                    if (record == null) {
                        throw new IOException("Görev dosyası null kayıt içeremez.");
                    }
                    cache.add(record.toDomain(fallbackTime));
                } catch (IOException | RuntimeException ex) {
                    skipped++;
                    LOGGER.log(Level.WARNING, "Bozuk görev kaydı atlandı: " + ex.getMessage(), ex);
                }
            }

            if (skipped > 0) {
                backupSupport.backupPartialCopy(filePath);
            }
        }
    }

    private record TaskRecord(
            UUID id,
            String text,
            boolean completed,
            String priority,
            LocalDate dueDate,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
        private static TaskRecord fromDomain(TaskItem item) {
            return new TaskRecord(
                    item.id().value(),
                    item.text(),
                    item.isCompleted(),
                    item.priority().name(),
                    item.dueDate(),
                    item.createdAt(),
                    item.updatedAt()
            );
        }

        private TaskItem toDomain(LocalDateTime fallbackTime) {
            if (id == null || text == null || text.isBlank()) {
                throw new IllegalArgumentException("Zorunlu görev alanları eksik (id veya text).");
            }
            LocalDateTime created = createdAt != null ? createdAt : fallbackTime;
            LocalDateTime updated = updatedAt != null ? updatedAt : created;
            return new TaskItem(
                    new TaskId(id),
                    text,
                    completed,
                    TaskPriority.fromString(priority),
                    dueDate,
                    created,
                    updated
            );
        }
    }
}
