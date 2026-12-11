package com.workspace.core.notes.service;

import com.workspace.core.common.event.EventBus;
import com.workspace.core.notes.domain.Note;
import com.workspace.core.notes.domain.NoteColor;
import com.workspace.core.notes.domain.NoteId;
import com.workspace.core.notes.domain.TagExtractor;
import com.workspace.core.notes.dto.CreateNoteRequest;
import com.workspace.core.notes.dto.NoteView;
import com.workspace.core.notes.dto.UpdateNoteRequest;
import com.workspace.core.notes.event.NoteCreatedEvent;
import com.workspace.core.notes.event.NoteDeletedEvent;
import com.workspace.core.notes.event.NoteUpdatedEvent;
import com.workspace.core.notes.exception.NoteNotFoundException;
import com.workspace.core.notes.port.NoteRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public class NoteService {

    private static final Locale TR_LOCALE = Locale.of("tr", "TR");
    private static final int TRASH_RETENTION_DAYS = 30;
    private static final Comparator<Note> ACTIVE_NOTE_ORDER = Comparator
            .comparing(Note::isPinned).reversed()
            .thenComparing(Note::updatedAt, Comparator.reverseOrder());

    private final NoteRepository noteRepository;
    private final EventBus eventBus;
    private final Clock clock;

    public NoteService(NoteRepository noteRepository, EventBus eventBus, Clock clock) {
        this.noteRepository = Objects.requireNonNull(noteRepository, "NoteRepository null olamaz.");
        this.eventBus = Objects.requireNonNull(eventBus, "EventBus null olamaz.");
        this.clock = Objects.requireNonNull(clock, "Clock null olamaz.");
    }

    public NoteService(NoteRepository noteRepository, EventBus eventBus) {
        this(noteRepository, eventBus, Clock.systemDefaultZone());
    }

    public NoteView createNote(CreateNoteRequest request) {
        Objects.requireNonNull(request, "CreateNoteRequest null olamaz.");

        LocalDateTime now = LocalDateTime.now(clock);
        NoteColor color = parseColor(request.colorName());
        Note note = Note.createNew(request.title(), request.content(), request.tags(), color, now);

        noteRepository.save(note);
        NoteView view = toView(note);
        eventBus.publish(new NoteCreatedEvent(view, now));
        return view;
    }

    public Optional<NoteView> findById(UUID id) {
        Objects.requireNonNull(id, "Not kimliği (id) null olamaz.");
        return noteRepository.findById(new NoteId(id)).map(this::toView);
    }

    public NoteView updateNote(UUID id, UpdateNoteRequest request) {
        Objects.requireNonNull(request, "UpdateNoteRequest null olamaz.");

        Note note = findExistingNote(id);
        LocalDateTime now = LocalDateTime.now(clock);
        note.update(request.title(), request.content(), now);

        noteRepository.save(note);
        NoteView view = toView(note);
        eventBus.publish(new NoteUpdatedEvent(view, now));
        return view;
    }

    public NoteView updateContent(UUID id, String newContent) {
        Note note = findExistingNote(id);
        LocalDateTime now = LocalDateTime.now(clock);
        note.update(note.title(), newContent, now);

        noteRepository.save(note);
        NoteView view = toView(note);
        eventBus.publish(new NoteUpdatedEvent(view, now));
        return view;
    }

    public NoteView addTag(UUID id, String tag) {
        Note note = findExistingNote(id);
        LocalDateTime now = LocalDateTime.now(clock);
        if (note.addTag(tag, now)) {
            noteRepository.save(note);
            NoteView view = toView(note);
            eventBus.publish(new NoteUpdatedEvent(view, now));
            return view;
        }
        return toView(note);
    }

    public NoteView removeTag(UUID id, String tag) {
        Note note = findExistingNote(id);
        LocalDateTime now = LocalDateTime.now(clock);
        if (note.removeTag(tag, now)) {
            noteRepository.save(note);
            NoteView view = toView(note);
            eventBus.publish(new NoteUpdatedEvent(view, now));
            return view;
        }
        return toView(note);
    }

    public NoteView pin(UUID id) {
        Note note = findExistingNote(id);
        LocalDateTime now = LocalDateTime.now(clock);
        note.pin(now);

        noteRepository.save(note);
        NoteView view = toView(note);
        eventBus.publish(new NoteUpdatedEvent(view, now));
        return view;
    }

    public NoteView unpin(UUID id) {
        Note note = findExistingNote(id);
        LocalDateTime now = LocalDateTime.now(clock);
        note.unpin(now);

        noteRepository.save(note);
        NoteView view = toView(note);
        eventBus.publish(new NoteUpdatedEvent(view, now));
        return view;
    }

    public NoteView archive(UUID id) {
        Note note = findExistingNote(id);
        LocalDateTime now = LocalDateTime.now(clock);
        note.archive(now);

        noteRepository.save(note);
        NoteView view = toView(note);
        eventBus.publish(new NoteUpdatedEvent(view, now));
        return view;
    }

    public NoteView unarchive(UUID id) {
        Note note = findExistingNote(id);
        LocalDateTime now = LocalDateTime.now(clock);
        note.unarchive(now);

        noteRepository.save(note);
        NoteView view = toView(note);
        eventBus.publish(new NoteUpdatedEvent(view, now));
        return view;
    }

    public NoteView setColor(UUID id, String colorName) {
        Note note = findExistingNote(id);
        LocalDateTime now = LocalDateTime.now(clock);
        note.changeColor(parseColor(colorName), now);

        noteRepository.save(note);
        NoteView view = toView(note);
        eventBus.publish(new NoteUpdatedEvent(view, now));
        return view;
    }

    public NoteView moveToTrash(UUID id) {
        Note note = findExistingNote(id);
        LocalDateTime now = LocalDateTime.now(clock);
        note.moveToTrash(now);

        noteRepository.save(note);
        NoteView view = toView(note);
        eventBus.publish(new NoteUpdatedEvent(view, now));
        return view;
    }

    public NoteView restore(UUID id) {
        Note note = findExistingNote(id);
        LocalDateTime now = LocalDateTime.now(clock);
        note.restore(now);

        noteRepository.save(note);
        NoteView view = toView(note);
        eventBus.publish(new NoteUpdatedEvent(view, now));
        return view;
    }

    public int purgeExpired() {
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime expirationCutoff = now.minusDays(TRASH_RETENTION_DAYS);

        List<Note> expiredNotes = noteRepository.findAll().stream()
                .filter(Note::isTrashed)
                .filter(note -> note.deletedAt().isBefore(expirationCutoff))
                .toList();

        for (Note expired : expiredNotes) {
            noteRepository.deleteById(expired.id());
            eventBus.publish(new NoteDeletedEvent(expired.id().value(), now));
        }

        return expiredNotes.size();
    }

    public int emptyTrash() {
        LocalDateTime now = LocalDateTime.now(clock);
        List<Note> trashedNotes = noteRepository.findAll().stream()
                .filter(Note::isTrashed)
                .toList();

        for (Note note : trashedNotes) {
            noteRepository.deleteById(note.id());
            eventBus.publish(new NoteDeletedEvent(note.id().value(), now));
        }
        return trashedNotes.size();
    }

    public List<NoteView> listActive() {
        return noteRepository.findAll().stream()
                .filter(note -> !note.isArchived() && !note.isTrashed())
                .sorted(ACTIVE_NOTE_ORDER)
                .map(this::toView)
                .toList();
    }

    public List<NoteView> listArchived() {
        return noteRepository.findAll().stream()
                .filter(note -> note.isArchived() && !note.isTrashed())
                .sorted(Comparator.comparing(Note::updatedAt, Comparator.reverseOrder()))
                .map(this::toView)
                .toList();
    }

    public List<NoteView> listTrashed() {
        return noteRepository.findAll().stream()
                .filter(Note::isTrashed)
                .sorted(Comparator.comparing(Note::deletedAt, Comparator.reverseOrder()))
                .map(this::toView)
                .toList();
    }

    public List<NoteView> search(String query) {
        if (query == null || query.isBlank()) {
            return listActive();
        }

        String normalizedQuery = query.trim().toLowerCase(TR_LOCALE);
        String foldedTagQuery = TagExtractor.foldTurkishI(normalizedQuery);

        return noteRepository.findAll().stream()
                .filter(note -> !note.isTrashed())
                .filter(note -> matchesQuery(note, normalizedQuery, foldedTagQuery))
                .sorted(ACTIVE_NOTE_ORDER)
                .map(this::toView)
                .toList();
    }

    private boolean matchesQuery(Note note, String query, String foldedTagQuery) {
        boolean titleMatch = note.title() != null
                && note.title().toLowerCase(TR_LOCALE).contains(query);
        boolean contentMatch = note.content().toLowerCase(TR_LOCALE).contains(query);
        boolean tagMatch = !foldedTagQuery.isEmpty()
                && note.tags().stream().anyMatch(tag -> TagExtractor.foldTurkishI(tag).contains(foldedTagQuery));

        return titleMatch || contentMatch || tagMatch;
    }

    private Note findExistingNote(UUID id) {
        Objects.requireNonNull(id, "Not kimliği (id) null olamaz.");
        return noteRepository.findById(new NoteId(id))
                .orElseThrow(() -> new NoteNotFoundException(id));
    }

    private NoteColor parseColor(String colorName) {
        return NoteColor.fromString(colorName);
    }

    private NoteView toView(Note note) {
        return new NoteView(
                note.id().value(),
                note.title(),
                note.content(),
                note.tags(),
                note.isPinned(),
                note.isArchived(),
                note.color().name(),
                note.color().hexCode(),
                note.createdAt(),
                note.updatedAt(),
                note.isTrashed(),
                note.isSecret()
        );
    }
}
