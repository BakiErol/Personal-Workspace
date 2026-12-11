package com.workspace.app.adapter;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.workspace.core.notes.domain.Note;
import com.workspace.core.notes.domain.NoteColor;
import com.workspace.core.notes.domain.NoteId;
import com.workspace.core.notes.port.NoteRepository;
import com.workspace.core.notes.port.NoteSecretVault;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public class JsonNoteRepository implements NoteRepository {

    private static final Logger LOGGER = Logger.getLogger(JsonNoteRepository.class.getName());

    private final Path filePath;
    private final ObjectMapper objectMapper;
    private final AtomicJsonWriter atomicWriter;
    private final FileBackupSupport backupSupport;
    private final NoteSecretVault secretVault;
    private final Map<NoteId, Note> storage = new ConcurrentHashMap<>();
    /** Kilitliyken diskten okunan şifreli gövdeleri veri kaybı olmadan bellekte saklar. */
    private final Map<NoteId, String> lockedCiphertexts = new ConcurrentHashMap<>();
    private final Object fileLock = new Object();

    public JsonNoteRepository() {
        this(defaultStoragePath(), Clock.systemDefaultZone(), null);
    }

    public JsonNoteRepository(Path filePath) {
        this(filePath, Clock.systemDefaultZone(), null);
    }

    public JsonNoteRepository(Path filePath, Clock clock) {
        this(filePath, clock, null);
    }

    public JsonNoteRepository(Path filePath, Clock clock, NoteSecretVault secretVault) {
        this.filePath = Objects.requireNonNull(filePath, "Dosya yolu null olamaz.");
        Objects.requireNonNull(clock, "Clock null olamaz.");
        this.secretVault = secretVault;
        this.objectMapper = JsonMapperFactory.create();
        this.atomicWriter = new AtomicJsonWriter(objectMapper);
        this.backupSupport = new FileBackupSupport(clock);
        loadFromDisk();
    }

    public static Path defaultStoragePath() {
        return Path.of(System.getProperty("user.home"), ".personal-workspace", "notes.json");
    }

    /**
     * Kasa açıldığında kilitli bekleyen gizli notları çözer ve düz metin kalmış gizli notları şifreler;
     * kasa kilitlendiğinde şifreli içerikleri bellekten gizler.
     */
    public void syncSecrets() {
        if (secretVault == null) {
            return;
        }
        synchronized (fileLock) {
            if (secretVault.isUnlocked()) {
                boolean needsPersist = false;
                for (Map.Entry<NoteId, Note> entry : storage.entrySet()) {
                    NoteId noteId = entry.getKey();
                    Note note = entry.getValue();
                    String ciphertext = lockedCiphertexts.remove(noteId);
                    if (ciphertext != null) {
                        Optional<String> decrypted = secretVault.decryptContent(ciphertext);
                        if (decrypted.isPresent()) {
                            Note unlockedNote = new Note(
                                    note.id(),
                                    note.title(),
                                    decrypted.get(),
                                    note.explicitTags(),
                                    note.isPinned(),
                                    note.isArchived(),
                                    note.color(),
                                    note.createdAt(),
                                    note.updatedAt(),
                                    note.deletedAt()
                            );
                            storage.put(noteId, unlockedNote);
                        } else {
                            lockedCiphertexts.put(noteId, ciphertext);
                        }
                    } else if (note.isSecret()) {
                        needsPersist = true;
                    }
                }
                if (needsPersist) {
                    persistToDisk();
                }
            } else {
                // Kilitlenince bellekten diskteki son güvenli durumu tekrar yükle
                loadFromDisk();
            }
        }
    }

    @Override
    public void save(Note note) {
        Objects.requireNonNull(note, "Kaydedilecek not null olamaz.");
        synchronized (fileLock) {
            if (secretVault != null && secretVault.isUnlocked() && note.isSecret()) {
                lockedCiphertexts.remove(note.id());
            }
            storage.put(note.id(), note);
            persistToDisk();
        }
    }

    @Override
    public Optional<Note> findById(NoteId id) {
        Objects.requireNonNull(id, "NoteId null olamaz.");
        return Optional.ofNullable(storage.get(id));
    }

    @Override
    public List<Note> findAll() {
        return new ArrayList<>(storage.values());
    }

    @Override
    public void deleteById(NoteId id) {
        Objects.requireNonNull(id, "NoteId null olamaz.");
        synchronized (fileLock) {
            lockedCiphertexts.remove(id);
            if (storage.remove(id) != null) {
                persistToDisk();
            }
        }
    }

    private void loadFromDisk() {
        synchronized (fileLock) {
            storage.clear();
            lockedCiphertexts.clear();
            if (Files.notExists(filePath)) {
                return;
            }

            JsonNode root;
            try {
                root = objectMapper.readTree(filePath.toFile());
                if (root == null || !root.isArray()) {
                    throw new IOException("Not dosyasının kökü bir dizi olmalıdır.");
                }
            } catch (IOException | RuntimeException ex) {
                storage.clear();
                backupSupport.backupCorruptedMove(filePath, ex);
                return;
            }

            int skipped = 0;
            for (JsonNode node : root) {
                try {
                    NoteRecord record = objectMapper.treeToValue(node, NoteRecord.class);
                    if (record == null) {
                        throw new IOException("Not dosyası null kayıt içeremez.");
                    }
                    Note note = toDomain(record);
                    storage.put(note.id(), note);
                } catch (IOException | RuntimeException ex) {
                    skipped++;
                    LOGGER.log(Level.WARNING, "Bozuk not kaydı atlandı: " + ex.getMessage(), ex);
                }
            }

            if (skipped > 0) {
                backupSupport.backupPartialCopy(filePath);
            }
        }
    }

    private Note toDomain(NoteRecord record) {
        if (record.id() == null || record.createdAt() == null || record.updatedAt() == null) {
            throw new IllegalArgumentException("Zorunlu not alanları eksik (id, createdAt veya updatedAt null).");
        }
        NoteColor parsedColor = NoteColor.fromString(record.color());
        Set<String> loadedTags = new LinkedHashSet<>();
        if (record.tags() != null) {
            for (String tag : record.tags()) {
                if (tag != null && !tag.isBlank()) {
                    loadedTags.add(tag);
                }
            }
        }

        NoteId noteId = new NoteId(record.id());
        String resolvedContent = record.content() == null ? "" : record.content();

        if (record.encrypted()) {
            // Şifreli notun gizli statüsünü kaybetmemek için gizli etiketi metaveride koru
            if (loadedTags.isEmpty()) {
                loadedTags.add(Note.SECRET_TAG);
            }
            if (secretVault != null && secretVault.isUnlocked()) {
                Optional<String> decrypted = secretVault.decryptContent(resolvedContent);
                if (decrypted.isPresent()) {
                    resolvedContent = decrypted.get();
                } else {
                    lockedCiphertexts.put(noteId, resolvedContent);
                    resolvedContent = "";
                }
            } else {
                lockedCiphertexts.put(noteId, resolvedContent);
                resolvedContent = "";
            }
        }

        return new Note(
                noteId,
                record.title(),
                resolvedContent,
                loadedTags,
                record.pinned(),
                record.archived(),
                parsedColor,
                record.createdAt(),
                record.updatedAt(),
                record.deletedAt()
        );
    }

    private void persistToDisk() {
        List<NoteRecord> records = storage.values().stream()
                .map(this::fromDomain)
                .toList();
        atomicWriter.write(records, filePath);
    }

    private NoteRecord fromDomain(Note note) {
        String contentToStore = note.content();
        boolean isEncrypted = false;
        Set<String> tagsToStore = new LinkedHashSet<>(note.explicitTags());

        if (note.isSecret()) {
            String preservedCiphertext = lockedCiphertexts.get(note.id());
            if (preservedCiphertext != null) {
                // Kilitliyken meta veri (ör. renk/sabitleme) değişirse şifreli içerik asla bozulmamalı
                contentToStore = preservedCiphertext;
                isEncrypted = true;
                tagsToStore.add(Note.SECRET_TAG);
            } else if (secretVault != null && secretVault.isUnlocked()) {
                Optional<String> encrypted = secretVault.encryptContent(note.content());
                if (encrypted.isPresent()) {
                    contentToStore = encrypted.get();
                    isEncrypted = true;
                    // Gövde şifrelendiği için tüm etiketleri açık metaveriye kopyala (ADR 004)
                    tagsToStore.addAll(note.tags());
                }
            }
        }

        return new NoteRecord(
                note.id().value(),
                note.title(),
                contentToStore,
                List.copyOf(tagsToStore),
                note.isPinned(),
                note.isArchived(),
                note.color().name(),
                note.createdAt(),
                note.updatedAt(),
                note.deletedAt(),
                isEncrypted
        );
    }

    private record NoteRecord(
            UUID id,
            String title,
            String content,
            @JsonAlias({"explicitTags", "tags"})
            List<String> tags,
            boolean pinned,
            boolean archived,
            String color,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            LocalDateTime deletedAt,
            boolean encrypted
    ) {
    }
}
