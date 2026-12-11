package com.workspace.core.notes.exception;

import java.util.UUID;

public class NoteNotFoundException extends RuntimeException {

    public NoteNotFoundException(String message) {
        super(message);
    }

    public NoteNotFoundException(UUID noteId) {
        super("Not bulunamadı: " + noteId);
    }
}
