package com.workspace.core.notes.dto;

public record UpdateNoteRequest(
        String title,
        String content
) {
    public UpdateNoteRequest {
        title = title == null ? "" : title.trim();
        content = content == null ? "" : content;
    }
}
