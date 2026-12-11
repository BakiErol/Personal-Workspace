package com.workspace.app.adapter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class NoteSecretManagerTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldHashWithPbkdf2EncryptWithAesGcmAndLockOnInactivity() throws IOException {
        Path secFile = tempDir.resolve("security.json");
        MutableClock clock = new MutableClock(Instant.parse("2026-12-11T10:00:00Z"), ZoneId.of("Europe/Istanbul"));

        NoteSecretManager manager = new NoteSecretManager(secFile, clock);
        assertFalse(manager.hasPasswordConfigured());
        assertFalse(manager.isUnlocked());

        assertThrows(IllegalArgumentException.class, () -> manager.setPassword("123"));
        manager.setPassword("gizli-sifre-2026");

        assertTrue(manager.hasPasswordConfigured());
        assertTrue(manager.isUnlocked());

        String rawJson = Files.readString(secFile);
        assertTrue(rawJson.contains("PBKDF2WithHmacSHA256"));
        assertFalse(rawJson.contains("gizli-sifre-2026"));

        String encrypted = manager.encryptContent("Çok gizli IBAN ve notlar").orElseThrow();
        assertTrue(encrypted.startsWith("v1:"));
        assertFalse(encrypted.contains("IBAN"));
        assertEquals("Çok gizli IBAN ve notlar", manager.decryptContent(encrypted).orElseThrow());

        // Bozulmuş şifreli veri (GCM tag hatası) çözülememeli
        String tampered = encrypted.substring(0, encrypted.length() - 2) + "AA";
        assertTrue(manager.decryptContent(tampered).isEmpty());

        // 5 dakika hareketsizlikte otomatik kilitlenmeli
        clock.advance(Duration.ofMinutes(4));
        assertFalse(manager.lockIfExpired(Duration.ofMinutes(5)));
        assertTrue(manager.isUnlocked());

        clock.advance(Duration.ofMinutes(1));
        assertTrue(manager.lockIfExpired(Duration.ofMinutes(5)));
        assertFalse(manager.isUnlocked());
        assertTrue(manager.decryptContent(encrypted).isEmpty());

        // Yeni örnek ile doğru/yanlış parola denetimi
        NoteSecretManager reloaded = new NoteSecretManager(secFile, clock);
        assertFalse(reloaded.unlockWithPassword("yanlis"));
        assertTrue(reloaded.unlockWithPassword("gizli-sifre-2026"));
        assertEquals(Optional.of("Çok gizli IBAN ve notlar"), reloaded.decryptContent(encrypted));
    }

    @Test
    void shouldBackupCorruptedSecurityFileAndTreatAsUnconfigured() throws IOException {
        Path secFile = tempDir.resolve("security.json");
        Files.writeString(secFile, "{ bozuk-guvenlik");

        NoteSecretManager manager = new NoteSecretManager(secFile);
        assertFalse(manager.hasPasswordConfigured());
        assertTrue(Files.exists(tempDir.resolve("security.json.bak")));
    }

    private static final class MutableClock extends Clock {
        private Instant instant;
        private final ZoneId zone;

        MutableClock(Instant instant, ZoneId zone) {
            this.instant = instant;
            this.zone = zone;
        }

        void advance(Duration duration) {
            instant = instant.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return zone;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return new MutableClock(instant, zone);
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
