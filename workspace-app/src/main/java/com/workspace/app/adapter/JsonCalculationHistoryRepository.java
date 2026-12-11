package com.workspace.app.adapter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.workspace.core.calculator.dto.CalculationResult;
import com.workspace.core.calculator.port.CalculationHistoryRepository;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Hesap makinesi geçmişini ~/.personal-workspace/calc-history.json dosyasında
 * atomik ve hata toleranslı biçimde saklayan kalıcı adaptör.
 */
public class JsonCalculationHistoryRepository implements CalculationHistoryRepository {

    private static final Logger LOGGER = Logger.getLogger(JsonCalculationHistoryRepository.class.getName());
    public static final int DEFAULT_MAX_ENTRIES = 200;

    private final Path filePath;
    private final int maxEntries;
    private final ObjectMapper mapper;
    private final AtomicJsonWriter atomicWriter;
    private final FileBackupSupport backupSupport;
    private final Object fileLock = new Object();
    private final List<CalculationResult> storage = new ArrayList<>();

    public JsonCalculationHistoryRepository() {
        this(defaultStoragePath(), Clock.systemDefaultZone(), DEFAULT_MAX_ENTRIES);
    }

    public JsonCalculationHistoryRepository(Path filePath) {
        this(filePath, Clock.systemDefaultZone(), DEFAULT_MAX_ENTRIES);
    }

    public JsonCalculationHistoryRepository(Path filePath, Clock clock, int maxEntries) {
        this.filePath = Objects.requireNonNull(filePath, "Dosya yolu null olamaz.");
        Objects.requireNonNull(clock, "Clock null olamaz.");
        if (maxEntries <= 0) {
            throw new IllegalArgumentException("maxEntries 0'dan büyük olmalıdır.");
        }
        this.maxEntries = maxEntries;
        this.mapper = JsonMapperFactory.create();
        this.atomicWriter = new AtomicJsonWriter(mapper);
        this.backupSupport = new FileBackupSupport(clock);
        loadFromDisk();
    }

    public static Path defaultStoragePath() {
        return Path.of(System.getProperty("user.home"), ".personal-workspace", "calc-history.json");
    }

    @Override
    public void save(CalculationResult result) {
        Objects.requireNonNull(result, "Kaydedilecek sonuç null olamaz.");
        synchronized (fileLock) {
            storage.add(result);
            while (storage.size() > maxEntries) {
                storage.remove(0);
            }
            persistToDisk();
        }
    }

    @Override
    public List<CalculationResult> findRecent(int limit) {
        if (limit <= 0) {
            return List.of();
        }
        synchronized (fileLock) {
            int size = storage.size();
            int fromIndex = Math.max(0, size - limit);
            List<CalculationResult> recent = new ArrayList<>(storage.subList(fromIndex, size));
            Collections.reverse(recent);
            return List.copyOf(recent);
        }
    }

    @Override
    public void clear() {
        synchronized (fileLock) {
            storage.clear();
            persistToDisk();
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
                root = mapper.readTree(filePath.toFile());
                if (root == null || !root.isArray()) {
                    throw new IOException("Hesap geçmişi dosyasının kökü bir dizi olmalıdır.");
                }
            } catch (IOException | RuntimeException ex) {
                storage.clear();
                backupSupport.backupCorruptedMove(filePath, ex);
                return;
            }

            int skipped = 0;
            for (JsonNode node : root) {
                try {
                    HistoryRecord record = mapper.treeToValue(node, HistoryRecord.class);
                    if (record == null || record.formattedExpression() == null
                            || record.result() == null || record.timestamp() == null) {
                        throw new IOException("Eksik hesap geçmişi kaydı.");
                    }
                    storage.add(new CalculationResult(
                            record.formattedExpression(),
                            record.result(),
                            record.timestamp()
                    ));
                } catch (IOException | RuntimeException ex) {
                    skipped++;
                    LOGGER.log(Level.WARNING, "Bozuk hesap geçmişi kaydı atlandı: " + ex.getMessage(), ex);
                }
            }

            while (storage.size() > maxEntries) {
                storage.remove(0);
            }

            if (skipped > 0) {
                backupSupport.backupPartialCopy(filePath);
            }
        }
    }

    private void persistToDisk() {
        List<HistoryRecord> records = storage.stream()
                .map(r -> new HistoryRecord(r.formattedExpression(), r.result(), r.timestamp()))
                .toList();
        atomicWriter.write(records, filePath);
    }

    private record HistoryRecord(
            String formattedExpression,
            BigDecimal result,
            LocalDateTime timestamp
    ) {
    }
}
