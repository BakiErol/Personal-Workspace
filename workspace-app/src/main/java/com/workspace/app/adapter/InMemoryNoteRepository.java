package com.workspace.app.adapter;

import com.workspace.core.notes.domain.Note;
import com.workspace.core.notes.domain.NoteColor;
import com.workspace.core.notes.domain.NoteId;
import com.workspace.core.notes.port.NoteRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryNoteRepository implements NoteRepository {

    private final Map<NoteId, Note> storage = new ConcurrentHashMap<>();

    public static InMemoryNoteRepository withDemoSeed() {
        return withDemoSeed(Clock.systemDefaultZone());
    }

    public static InMemoryNoteRepository withDemoSeed(Clock clock) {
        Objects.requireNonNull(clock, "Clock null olamaz.");
        InMemoryNoteRepository repository = new InMemoryNoteRepository();
        populateDemoSeed(repository, clock);
        return repository;
    }

    public static void populateDemoSeed(NoteRepository repository, Clock clock) {
        Objects.requireNonNull(repository, "NoteRepository null olamaz.");
        Objects.requireNonNull(clock, "Clock null olamaz.");

        LocalDateTime baseTime = LocalDateTime.now(clock);

        Note welcomeNote = Note.createNew(
                "Personal Workspace'e Hoş Geldin",
                "Bu alan günlük notların ve hızlı fikirlerin için tasarlandı.\n" +
                        "Metin içine #fikir veya #plan gibi etiketler yazarak otomatik gruplama yapabilirsin.",
                NoteColor.BRASS,
                baseTime.minusHours(2)
        );
        welcomeNote.pin(baseTime.minusHours(2));

        Note untitledQuickNote = Note.createNew(
                null,
                "Aylık bütçe kontrolü: 12.500 + 18% KDV hesabı yapılacak #finans #hesap",
                NoteColor.SAGE,
                baseTime.minusHours(1)
        );

        Note architectureNote = Note.createNew(
                "Mimari Hatırlatma",
                "workspace-core yalnızca saf Java sınıflarından oluşur; UI ve depolama adaptörleri workspace-app katmanında yaşar. #mimari #java",
                NoteColor.DEFAULT,
                baseTime.minusMinutes(15)
        );

        repository.save(welcomeNote);
        repository.save(untitledQuickNote);
        repository.save(architectureNote);
    }

    @Override
    public void save(Note note) {
        Objects.requireNonNull(note, "Kaydedilecek not null olamaz.");
        storage.put(note.id(), note);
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
        storage.remove(id);
    }
}