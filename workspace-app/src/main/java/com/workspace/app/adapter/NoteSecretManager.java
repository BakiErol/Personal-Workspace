package com.workspace.app.adapter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.workspace.core.notes.port.NoteSecretVault;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Gizli notlar için PBKDF2WithHmacSHA256 parola doğrulama ve AES-256-GCM içerik şifreleme yöneticisi.
 * Tüm dosya yazımları atomiktir; bozuk security.json dosyası .bak olarak yedeklenir.
 */
public class NoteSecretManager implements NoteSecretVault {

    private static final Logger LOGGER = Logger.getLogger(NoteSecretManager.class.getName());
    private static final String KDF_ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final String CIPHER_ALGORITHM = "AES/GCM/NoPadding";
    private static final String CIPHER_PREFIX = "v1:";
    private static final int DEFAULT_ITERATIONS = 210_000;
    private static final int KEY_BITS = 256;
    private static final int SALT_BYTES = 16;
    private static final int GCM_IV_BYTES = 12;
    private static final int GCM_TAG_BITS = 128;

    private final Path securityFilePath;
    private final ObjectMapper mapper;
    private final AtomicJsonWriter atomicWriter;
    private final FileBackupSupport backupSupport;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();
    private final Object lock = new Object();

    private byte[] activeEncryptionKey = null;
    private Instant lastActivityAt = null;

    public NoteSecretManager() {
        this(defaultStoragePath(), Clock.systemDefaultZone());
    }

    public NoteSecretManager(Path securityFilePath) {
        this(securityFilePath, Clock.systemDefaultZone());
    }

    public NoteSecretManager(Path securityFilePath, Clock clock) {
        this.securityFilePath = Objects.requireNonNull(securityFilePath, "securityFilePath null olamaz.");
        this.clock = Objects.requireNonNull(clock, "Clock null olamaz.");
        this.mapper = JsonMapperFactory.create();
        this.atomicWriter = new AtomicJsonWriter(mapper);
        this.backupSupport = new FileBackupSupport(clock);
    }

    public static Path defaultStoragePath() {
        return Path.of(System.getProperty("user.home"), ".personal-workspace", "security.json");
    }

    @Override
    public boolean hasPasswordConfigured() {
        synchronized (lock) {
            return loadConfig() != null;
        }
    }

    @Override
    public void setPassword(String rawPassword) {
        if (rawPassword == null || rawPassword.trim().length() < 4) {
            throw new IllegalArgumentException("Parola en az 4 karakter olmalıdır.");
        }
        String normalized = rawPassword.trim();
        byte[] authSalt = randomBytes(SALT_BYTES);
        byte[] encSalt = randomBytes(SALT_BYTES);
        byte[] authHash = deriveKey(normalized, authSalt, DEFAULT_ITERATIONS);
        byte[] encKey = deriveKey(normalized, encSalt, DEFAULT_ITERATIONS);

        SecurityConfig config = new SecurityConfig(
                KDF_ALGORITHM,
                DEFAULT_ITERATIONS,
                Base64.getEncoder().encodeToString(authSalt),
                Base64.getEncoder().encodeToString(encSalt),
                Base64.getEncoder().encodeToString(authHash)
        );

        synchronized (lock) {
            atomicWriter.write(config, securityFilePath);
            replaceActiveKey(encKey);
            lastActivityAt = clock.instant();
        }
    }

    @Override
    public boolean verifyPassword(String rawPassword) {
        if (rawPassword == null || rawPassword.isBlank()) {
            return false;
        }
        synchronized (lock) {
            SecurityConfig cfg = loadConfig();
            if (cfg == null) {
                return false;
            }
            return verifyAgainstConfig(rawPassword.trim(), cfg);
        }
    }

    @Override
    public boolean unlockWithPassword(String rawPassword) {
        if (rawPassword == null || rawPassword.isBlank()) {
            return false;
        }
        String normalized = rawPassword.trim();
        synchronized (lock) {
            SecurityConfig cfg = loadConfig();
            if (cfg == null || !verifyAgainstConfig(normalized, cfg)) {
                return false;
            }
            int iterations = cfg.iterations() > 0 ? cfg.iterations() : DEFAULT_ITERATIONS;
            byte[] encSalt;
            if (cfg.encryptionSalt() != null && !cfg.encryptionSalt().isBlank()) {
                encSalt = Base64.getDecoder().decode(cfg.encryptionSalt());
            } else {
                // Eski tek tuzlu yapılandırmayı güvenli PBKDF2 + şifreleme tuzuna yükselt
                setPassword(normalized);
                return true;
            }
            byte[] derivedEncKey = deriveKey(normalized, encSalt, iterations);
            replaceActiveKey(derivedEncKey);
            lastActivityAt = clock.instant();
            return true;
        }
    }

    @Override
    public boolean isUnlocked() {
        synchronized (lock) {
            return activeEncryptionKey != null;
        }
    }

    @Override
    public void lockAll() {
        synchronized (lock) {
            replaceActiveKey(null);
            lastActivityAt = null;
        }
    }

    @Override
    public void touchActivity() {
        synchronized (lock) {
            if (activeEncryptionKey != null) {
                lastActivityAt = clock.instant();
            }
        }
    }

    @Override
    public boolean lockIfExpired(Duration inactivityTimeout) {
        Objects.requireNonNull(inactivityTimeout, "inactivityTimeout null olamaz.");
        synchronized (lock) {
            if (activeEncryptionKey == null || lastActivityAt == null) {
                return false;
            }
            if (!clock.instant().isBefore(lastActivityAt.plus(inactivityTimeout))) {
                replaceActiveKey(null);
                lastActivityAt = null;
                return true;
            }
            return false;
        }
    }

    @Override
    public Optional<String> encryptContent(String plaintext) {
        if (plaintext == null) {
            return Optional.empty();
        }
        synchronized (lock) {
            if (activeEncryptionKey == null) {
                return Optional.empty();
            }
            try {
                byte[] iv = randomBytes(GCM_IV_BYTES);
                SecretKey key = new SecretKeySpec(activeEncryptionKey, "AES");
                Cipher cipher = Cipher.getInstance(CIPHER_ALGORITHM);
                cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
                byte[] encrypted = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
                String encoded = CIPHER_PREFIX
                        + Base64.getEncoder().encodeToString(iv)
                        + ":"
                        + Base64.getEncoder().encodeToString(encrypted);
                return Optional.of(encoded);
            } catch (GeneralSecurityException ex) {
                throw new IllegalStateException("Gizli not şifrelenemedi.", ex);
            }
        }
    }

    @Override
    public Optional<String> decryptContent(String ciphertext) {
        if (ciphertext == null || !ciphertext.startsWith(CIPHER_PREFIX)) {
            return Optional.empty();
        }
        synchronized (lock) {
            if (activeEncryptionKey == null) {
                return Optional.empty();
            }
            String payload = ciphertext.substring(CIPHER_PREFIX.length());
            int sep = payload.indexOf(':');
            if (sep <= 0 || sep >= payload.length() - 1) {
                return Optional.empty();
            }
            try {
                byte[] iv = Base64.getDecoder().decode(payload.substring(0, sep));
                byte[] encrypted = Base64.getDecoder().decode(payload.substring(sep + 1));
                SecretKey key = new SecretKeySpec(activeEncryptionKey, "AES");
                Cipher cipher = Cipher.getInstance(CIPHER_ALGORITHM);
                cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
                byte[] decrypted = cipher.doFinal(encrypted);
                return Optional.of(new String(decrypted, StandardCharsets.UTF_8));
            } catch (GeneralSecurityException | IllegalArgumentException ex) {
                LOGGER.log(Level.WARNING, "Şifreli not çözülemedi (yanlış anahtar veya bozuk veri).", ex);
                return Optional.empty();
            }
        }
    }

    private boolean verifyAgainstConfig(String normalizedPassword, SecurityConfig cfg) {
        try {
            byte[] salt = Base64.getDecoder().decode(cfg.salt());
            byte[] expected = Base64.getDecoder().decode(cfg.passwordHash());
            byte[] candidate;
            if (KDF_ALGORITHM.equals(cfg.kdf()) && cfg.iterations() > 0) {
                candidate = deriveKey(normalizedPassword, salt, cfg.iterations());
            } else {
                // Eski SHA-256 security.json dosyaları için geriye dönük doğrulama
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                digest.update(salt);
                candidate = digest.digest(normalizedPassword.getBytes(StandardCharsets.UTF_8));
            }
            return MessageDigest.isEqual(expected, candidate);
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            return false;
        }
    }

    private SecurityConfig loadConfig() {
        if (Files.notExists(securityFilePath)) {
            return null;
        }
        try {
            SecurityConfig cfg = mapper.readValue(securityFilePath.toFile(), SecurityConfig.class);
            if (cfg != null && cfg.salt() != null && !cfg.salt().isBlank()
                    && cfg.passwordHash() != null && !cfg.passwordHash().isBlank()) {
                return cfg;
            }
            backupSupport.backupCorruptedMove(securityFilePath, new IllegalStateException("Eksik güvenlik alanları."));
            return null;
        } catch (Exception ex) {
            LOGGER.log(Level.WARNING, "Bozuk security.json yedekleniyor: " + securityFilePath, ex);
            backupSupport.backupCorruptedMove(securityFilePath, ex);
            return null;
        }
    }

    private byte[] deriveKey(String password, byte[] salt, int iterations) {
        char[] chars = password.toCharArray();
        PBEKeySpec spec = new PBEKeySpec(chars, salt, iterations, KEY_BITS);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance(KDF_ALGORITHM);
            return factory.generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Parola anahtarı türetilemedi.", ex);
        } finally {
            spec.clearPassword();
            Arrays.fill(chars, '\0');
        }
    }

    private byte[] randomBytes(int length) {
        byte[] bytes = new byte[length];
        secureRandom.nextBytes(bytes);
        return bytes;
    }

    private void replaceActiveKey(byte[] newKey) {
        if (activeEncryptionKey != null) {
            Arrays.fill(activeEncryptionKey, (byte) 0);
        }
        activeEncryptionKey = newKey;
    }

    private record SecurityConfig(
            String kdf,
            int iterations,
            String salt,
            String encryptionSalt,
            String passwordHash
    ) {
    }
}
