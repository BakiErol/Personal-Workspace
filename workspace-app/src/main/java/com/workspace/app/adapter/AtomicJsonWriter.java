package com.workspace.app.adapter;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Ortak atomik JSON yazıcı yardımcısı.
 *
 * <p>Geçici dosyaya yazar → atomik taşıma dener → desteklenmezse normal taşıma yapar.
 * Hata durumunda geçici dosyayı temizler. Her iki repository (notes + layouts)
 * bu sınıfı kullanarak kod tekrarını önler.
 */
public final class AtomicJsonWriter {

    private static final Logger LOGGER = Logger.getLogger(AtomicJsonWriter.class.getName());

    private final ObjectMapper objectMapper;

    public AtomicJsonWriter(ObjectMapper objectMapper) {
        this.objectMapper = Objects.requireNonNull(objectMapper, "ObjectMapper null olamaz.");
    }

    /**
     * {@code value}'yu {@code targetPath}'e atomik olarak yazar.
     *
     * @param value      serileştirilecek nesne
     * @param targetPath hedef dosya yolu (üst dizin otomatik oluşturulur)
     * @throws IllegalStateException yazma başarısız olursa
     */
    public void write(Object value, Path targetPath) {
        Objects.requireNonNull(value, "Yazılacak değer null olamaz.");
        Objects.requireNonNull(targetPath, "Hedef dosya yolu null olamaz.");

        Path tempFile = null;
        try {
            Path parentDir = targetPath.getParent();
            if (parentDir != null) {
                Files.createDirectories(parentDir);
                tempFile = Files.createTempFile(parentDir, ".tmp-", ".json");
            } else {
                tempFile = Files.createTempFile(".tmp-", ".json");
            }

            objectMapper.writerWithDefaultPrettyPrinter().writeValue(tempFile.toFile(), value);

            try {
                Files.move(tempFile, targetPath,
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
                tempFile = null; // başarılı taşıma — finally'de silme girişimi yapma
            } catch (AtomicMoveNotSupportedException ex) {
                LOGGER.log(Level.FINE, "Atomik taşıma desteklenmiyor, standart taşıma kullanılıyor: " + targetPath);
                Files.move(tempFile, targetPath, StandardCopyOption.REPLACE_EXISTING);
                tempFile = null;
            }

        } catch (IOException ex) {
            throw new IllegalStateException("Dosya güvenli olarak yazılamadı: " + targetPath, ex);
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
}
