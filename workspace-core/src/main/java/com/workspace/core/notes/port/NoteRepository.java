package com.workspace.core.notes.port;

import com.workspace.core.notes.domain.Note;
import com.workspace.core.notes.domain.NoteId;

import java.util.List;
import java.util.Optional;

public interface NoteRepository {

    void save(Note note);

    Optional<Note> findById(NoteId id);

    List<Note> findAll();

    void deleteById(NoteId id);
}
