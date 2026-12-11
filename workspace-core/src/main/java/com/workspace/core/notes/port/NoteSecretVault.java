package com.workspace.core.notes.port;

import java.time.Duration;
import java.util.Optional;

/**
 * Gizli (#gizli) notlar için parola yönetimi, oturum kilidi ve içerik şifreleme portu.
 */
public interface NoteSecretVault {

    boolean hasPasswordConfigured();

    void setPassword(String rawPassword);

    boolean verifyPassword(String rawPassword);

    boolean unlockWithPassword(String rawPassword);

    boolean isUnlocked();

    void lockAll();

    void touchActivity();

    boolean lockIfExpired(Duration inactivityTimeout);

    Optional<String> encryptContent(String plaintext);

    Optional<String> decryptContent(String ciphertext);
}
