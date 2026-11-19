package com.workspace.core.notes.domain;

public enum NoteColor {
    DEFAULT("#16161E"),
    BRASS("#C5A880"),
    SAGE("#43634C"),
    RUST("#8C4A3C"),
    SLATE("#3B4D5E");

    private final String hexCode;

    NoteColor(String hexCode) {
        this.hexCode = hexCode;
    }

    public String hexCode() {
        return hexCode;
    }
}