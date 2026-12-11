package com.workspace.app.adapter;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Pencere boyutu, konumu, tam ekran durumu ve son açık sekme bilgisini
 * ~/.personal-workspace/window-state.json dosyasında atomik olarak saklar.
 */
public class WindowStateRepository {

    private static final Logger LOGGER = Logger.getLogger(WindowStateRepository.class.getName());

    private final Path filePath;
    private final ObjectMapper mapper;
    private final AtomicJsonWriter atomicWriter;
    private final FileBackupSupport backupSupport;

    public WindowStateRepository() {
        this(defaultStoragePath(), Clock.systemDefaultZone());
    }

    public WindowStateRepository(Path filePath) {
        this(filePath, Clock.systemDefaultZone());
    }

    public WindowStateRepository(Path filePath, Clock clock) {
        this.filePath = Objects.requireNonNull(filePath, "Dosya yolu null olamaz.");
        Objects.requireNonNull(clock, "Clock null olamaz.");
        this.mapper = JsonMapperFactory.create();
        this.atomicWriter = new AtomicJsonWriter(mapper);
        this.backupSupport = new FileBackupSupport(clock);
    }

    public static Path defaultStoragePath() {
        return Path.of(System.getProperty("user.home"), ".personal-workspace", "window-state.json");
    }

    public Optional<WindowState> load() {
        if (Files.notExists(filePath)) {
            return Optional.empty();
        }
        try {
            WindowState state = mapper.readValue(filePath.toFile(), WindowState.class);
            if (state == null || state.width() < 400 || state.height() < 300) {
                return Optional.empty();
            }
            return Optional.of(state);
        } catch (Exception ex) {
            LOGGER.log(Level.WARNING, "Bozuk pencere durum dosyası yedekleniyor: " + filePath, ex);
            backupSupport.backupCorruptedMove(filePath, ex);
            return Optional.empty();
        }
    }

    public void save(WindowState state) {
        Objects.requireNonNull(state, "WindowState null olamaz.");
        atomicWriter.write(state, filePath);
    }

    public record WindowState(
            double width,
            double height,
            Double x,
            Double y,
            boolean maximized,
            String activeModuleId
    ) {
    }
}
