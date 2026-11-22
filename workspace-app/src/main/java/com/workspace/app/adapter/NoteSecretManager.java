package com.workspace.app.adapter;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public class NoteSecretManager {

    private final Path securityFilePath;
    private final ObjectMapper mapper = new ObjectMapper();
    private final Set<UUID> unlockedNoteIds = new HashSet<>();

    public NoteSecretManager() {
        this(Path.of(System.getProperty("user.home"), ".personal-workspace", "security.json"));
    }

    public NoteSecretManager(Path securityFilePath) {
        this.securityFilePath = Objects.requireNonNull(securityFilePath, "securityFilePath null olamaz.");
    }

    public boolean hasPasswordConfigured() {
        return loadConfig() != null;
    }

    public void setPassword(String rawPassword) {
        if (rawPassword == null || rawPassword.trim().length() < 4) {
            throw new IllegalArgumentException("Parola en az 4 karakter olmalıdır.");
        }
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        String saltB64 = Base64.getEncoder().encodeToString(salt);
        String hashB64 = hash(rawPassword.trim(), salt);

        try {
            if (securityFilePath.getParent() != null) {
                Files.createDirectories(securityFilePath.getParent());
            }
            mapper.writerWithDefaultPrettyPrinter()
                .writeValue(securityFilePath.toFile(), new SecurityConfig(saltB64, hashB64));
        } catch (IOException ex) {
            throw new IllegalStateException("Parola kaydedilemedi.", ex);
        }
    }

    public boolean verifyPassword(String rawPassword) {
        if (rawPassword == null || rawPassword.isBlank()) {
            return false;
        }
        SecurityConfig cfg = loadConfig();
        if (cfg == null) {
            return false;
        }
        byte[] salt = Base64.getDecoder().decode(cfg.salt());
        String candidateHash = hash(rawPassword.trim(), salt);
        return MessageDigest.isEqual(
            cfg.passwordHash().getBytes(StandardCharsets.UTF_8),
            candidateHash.getBytes(StandardCharsets.UTF_8)
        );
    }

    public boolean isUnlocked(UUID noteId) {
        return noteId != null && unlockedNoteIds.contains(noteId);
    }

    public void unlock(UUID noteId) {
        if (noteId != null) {
            unlockedNoteIds.add(noteId);
        }
    }

    public void lock(UUID noteId) {
        if (noteId != null) {
            unlockedNoteIds.remove(noteId);
        }
    }

    public void lockAll() {
        unlockedNoteIds.clear();
    }

    private SecurityConfig loadConfig() {
        try {
            if (Files.exists(securityFilePath)) {
                SecurityConfig cfg = mapper.readValue(securityFilePath.toFile(), SecurityConfig.class);
                if (cfg != null && cfg.salt() != null && cfg.passwordHash() != null) {
                    return cfg;
                }
            }
        } catch (Exception ignored) {
            return null;
        }
        return null;
    }

    private String hash(String password, byte[] salt) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(salt);
            byte[] hashed = digest.digest(password.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(hashed);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algoritması bulunamadı.", ex);
        }
    }

    private record SecurityConfig(String salt, String passwordHash) {
    }
}
