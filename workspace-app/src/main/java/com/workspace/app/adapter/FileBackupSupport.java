package com.workspace.app.adapter;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Bozuk veya kısmen okunabilen JSON dosyalarını var olan yedeğin üzerine yazmadan
 * zaman damgalı biçimde yedekleyen ortak yardımcı sınıf.
 */
public final class FileBackupSupport {

    private static final Logger LOGGER = Logger.getLogger(FileBackupSupport.class.getName());
    private static final DateTimeFormatter BACKUP_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final Clock clock;

    public FileBackupSupport(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "Clock null olamaz.");
    }

    public Path backupCorruptedMove(Path filePath, Exception cause) {
        Objects.requireNonNull(filePath, "Dosya yolu null olamaz.");
        Path backupPath = uniqueBackupPath(filePath, ".bak");
        try {
            Files.move(filePath, backupPath, StandardCopyOption.REPLACE_EXISTING);
            LOGGER.log(Level.WARNING, "Bozuk dosya yedeklendi: " + backupPath, cause);
            return backupPath;
        } catch (IOException moveEx) {
            LOGGER.log(Level.SEVERE, "Bozuk dosya yedeklenemedi: " + filePath, moveEx);
            return null;
        }
    }

    public Path backupPartialCopy(Path filePath) {
        Objects.requireNonNull(filePath, "Dosya yolu null olamaz.");
        String suffix = ".partial-" + LocalDateTime.now(clock).format(BACKUP_STAMP) + ".bak";
        Path backupPath = uniqueBackupPath(filePath, suffix);
        try {
            Files.copy(filePath, backupPath, StandardCopyOption.REPLACE_EXISTING);
            LOGGER.log(Level.WARNING, "Kısmen okunan dosyanın yedeği alındı: " + backupPath);
            return backupPath;
        } catch (IOException copyEx) {
            LOGGER.log(Level.SEVERE, "Kısmen okunan dosya yedeklenemedi: " + filePath, copyEx);
            return null;
        }
    }

    Path uniqueBackupPath(Path filePath, String suffix) {
        String fileName = filePath.getFileName().toString();
        Path candidate = filePath.resolveSibling(fileName + suffix);
        if (Files.notExists(candidate)) {
            return candidate;
        }
        String stamp = LocalDateTime.now(clock).format(BACKUP_STAMP);
        Path stamped = filePath.resolveSibling(fileName + "." + stamp + suffix);
        if (Files.notExists(stamped)) {
            return stamped;
        }
        int counter = 1;
        while (true) {
            Path numbered = filePath.resolveSibling(fileName + "." + stamp + "-" + counter + suffix);
            if (Files.notExists(numbered)) {
                return numbered;
            }
            counter++;
        }
    }
}
