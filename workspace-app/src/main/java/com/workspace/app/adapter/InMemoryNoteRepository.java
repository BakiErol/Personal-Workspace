package com.workspace.app.adapter;

import com.workspace.core.notes.domain.Note;
import com.workspace.core.notes.domain.NoteId;
import com.workspace.core.notes.port.NoteRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryNoteRepository implements NoteRepository {

    private final Map<NoteId, Note> storage = new ConcurrentHashMap<>();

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
