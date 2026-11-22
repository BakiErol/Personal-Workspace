package com.workspace.app.adapter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.workspace.app.layout.WidgetDefinition;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

public class WorkspaceLayoutRepository {

    private static final Logger LOGGER = Logger.getLogger(WorkspaceLayoutRepository.class.getName());
    private static final DateTimeFormatter BACKUP_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    public static final String WORKSPACE_1 = "1. Çalışma Alanım";
    public static final String WORKSPACE_2 = "2. Çalışma Alanım";

    private final Path layoutFilePath;
    private final ObjectMapper mapper;

    public WorkspaceLayoutRepository() {
        this(defaultStoragePath());
    }

    public WorkspaceLayoutRepository(Path layoutFilePath) {
        this.layoutFilePath = Objects.requireNonNull(layoutFilePath, "layoutFilePath null olamaz.");
        this.mapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
    }

    public static Path defaultStoragePath() {
        return Path.of(System.getProperty("user.home"), ".personal-workspace", "layouts.json");
    }

    public LayoutState load() {
        if (Files.exists(layoutFilePath)) {
            try {
                LayoutState state = mapper.readValue(layoutFilePath.toFile(), LayoutState.class);
                if (state != null && state.workspaces() != null && !state.workspaces().isEmpty()) {
                    return state;
                }
            } catch (Exception ex) {
                LOGGER.log(Level.WARNING, "Yerleşim dosyası okunamadı veya bozuk, yedekleniyor: " + layoutFilePath, ex);
                backupCorruptedFile(ex);
            }
        }
        LayoutState defaults = defaultState();
        save(defaults);
        return defaults;
    }

    public void save(LayoutState state) {
        Objects.requireNonNull(state, "LayoutState null olamaz.");
        Path tempFile = null;
        try {
            Path parentDir = layoutFilePath.getParent();
            if (parentDir != null) {
                Files.createDirectories(parentDir);
                tempFile = Files.createTempFile(parentDir, "layouts-", ".tmp");
            } else {
                tempFile = Files.createTempFile("layouts-", ".tmp");
            }

            mapper.writeValue(tempFile.toFile(), state);

            try {
                Files.move(tempFile, layoutFilePath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException atomicEx) {
                Files.move(tempFile, layoutFilePath, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            if (tempFile != null) {
                try {
                    Files.deleteIfExists(tempFile);
                } catch (IOException ignored) {
                }
            }
            throw new IllegalStateException("Yerleşim dosyası güvenli olarak kaydedilemedi: " + layoutFilePath, ex);
        }
    }

    private void backupCorruptedFile(Exception cause) {
        try {
            Path parent = layoutFilePath.getParent();
            String fileName = layoutFilePath.getFileName().toString();
            Path primaryBackup = parent != null ? parent.resolve(fileName + ".bak") : Path.of(fileName + ".bak");

            Path backupTarget = primaryBackup;
            if (Files.exists(primaryBackup)) {
                String stamp = LocalDateTime.now().format(BACKUP_STAMP);
                String timestampedName = fileName + ".bak-" + stamp;
                backupTarget = parent != null ? parent.resolve(timestampedName) : Path.of(timestampedName);
            }

            Files.move(layoutFilePath, backupTarget, StandardCopyOption.REPLACE_EXISTING);
            LOGGER.info("Bozuk yerleşim dosyası yedeklendi: " + backupTarget);
        } catch (IOException backupEx) {
            LOGGER.log(Level.SEVERE, "Bozuk yerleşim dosyası yedeklenirken hata oluştu", backupEx);
        }
    }

    public static LayoutState defaultState() {
        Map<String, List<String>> profiles = new LinkedHashMap<>();
        profiles.put(WORKSPACE_1, new ArrayList<>(List.of(
                WidgetDefinition.OVERVIEW.id(),
                WidgetDefinition.QUICK_NOTES.id(),
                WidgetDefinition.TASKS.id(),
                WidgetDefinition.CALCULATOR.id()
        )));
        profiles.put(WORKSPACE_2, new ArrayList<>(List.of(
                WidgetDefinition.TASKS.id(),
                WidgetDefinition.QUICK_NOTES.id(),
                WidgetDefinition.OVERVIEW.id()
        )));
        return new LayoutState(WORKSPACE_1, profiles);
    }

    public record LayoutState(
            String activeWorkspace,
            Map<String, List<String>> workspaces
    ) {
    }
}
