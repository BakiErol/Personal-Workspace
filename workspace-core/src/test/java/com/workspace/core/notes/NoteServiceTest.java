package com.workspace.core.notes;

import com.workspace.core.common.event.EventBus;
import com.workspace.core.notes.domain.Note;
import com.workspace.core.notes.domain.NoteColor;
import com.workspace.core.notes.domain.NoteId;
import com.workspace.core.notes.dto.CreateNoteRequest;
import com.workspace.core.notes.dto.NoteView;
import com.workspace.core.notes.dto.UpdateNoteRequest;
import com.workspace.core.notes.event.NoteCreatedEvent;
import com.workspace.core.notes.event.NoteDeletedEvent;
import com.workspace.core.notes.event.NoteUpdatedEvent;
import com.workspace.core.notes.exception.NoteNotFoundException;
import com.workspace.core.notes.port.NoteRepository;
import com.workspace.core.notes.service.NoteService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class NoteServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Europe/Istanbul");
    private static final Instant START_INSTANT = Instant.parse("2026-11-19T09:00:00Z");

    private MutableClock clock;
    private EventBus eventBus;
    private NoteService noteService;

    private List<NoteCreatedEvent> createdEvents;
    private List<NoteUpdatedEvent> updatedEvents;
    private List<NoteDeletedEvent> deletedEvents;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(START_INSTANT, ZONE);
        eventBus = new EventBus();
        NoteRepository repository = new InMemoryStubNoteRepository();
        noteService = new NoteService(repository, eventBus, clock);

        createdEvents = new ArrayList<>();
        updatedEvents = new ArrayList<>();
        deletedEvents = new ArrayList<>();

        eventBus.subscribe(NoteCreatedEvent.class, createdEvents::add);
        eventBus.subscribe(NoteUpdatedEvent.class, updatedEvents::add);
        eventBus.subscribe(NoteDeletedEvent.class, deletedEvents::add);
    }

    @Test
    void shouldUseInjectedClockForCreatedAtAndUpdatedAt() {
        LocalDateTime expectedCreated = LocalDateTime.ofInstant(START_INSTANT, ZONE);
        NoteView created = noteService.createNote(new CreateNoteRequest("Mimari", "Hexagonal kurallar"));

        assertEquals(expectedCreated, created.createdAt());
        assertEquals(expectedCreated, created.updatedAt());

        clock.advance(Duration.ofHours(3));
        LocalDateTime expectedUpdated = LocalDateTime.ofInstant(START_INSTANT.plus(Duration.ofHours(3)), ZONE);
        NoteView updated = noteService.updateNote(created.id(), new UpdateNoteRequest("Mimari v2", "Güncel kurallar"));

        assertEquals(expectedCreated, updated.createdAt());
        assertEquals(expectedUpdated, updated.updatedAt());
    }

    @Test
    void shouldCreateUntitledNoteWhenTitleIsNullOrBlank() {
        NoteView created = noteService.createNote(new CreateNoteRequest("   ", "Hızlı fikir #tasarım #JAVA"));

        assertEquals("", created.title());
        assertEquals("Hızlı fikir #tasarım #JAVA", created.content());
        assertEquals(Set.of("tasarım", "java"), created.tags());
    }

    @Test
    void shouldUpdateContentOnlyAndKeepTitle() {
        NoteView created = noteService.createNote(new CreateNoteRequest("Orijinal Başlık", "Eski İçerik"));
        clock.advance(Duration.ofMinutes(10));

        NoteView updated = noteService.updateContent(created.id(), "Yeni Güncel İçerik #yeni");

        assertEquals("Orijinal Başlık", updated.title());
        assertEquals("Yeni Güncel İçerik #yeni", updated.content());
        assertTrue(updated.tags().contains("yeni"));
        assertEquals(1, updatedEvents.size());
    }

    @Test
    void shouldKeepPinnedNotesAtTopOrderedByMostRecentlyUpdated() {
        NoteView first = noteService.createNote(new CreateNoteRequest("Birinci", "İçerik 1"));

        clock.advance(Duration.ofMinutes(10));
        NoteView second = noteService.createNote(new CreateNoteRequest("İkinci", "İçerik 2"));

        clock.advance(Duration.ofMinutes(10));
        NoteView third = noteService.createNote(new CreateNoteRequest("Üçüncü", "İçerik 3"));

        assertEquals(List.of(third.id(), second.id(), first.id()),
                noteService.listActive().stream().map(NoteView::id).toList());

        clock.advance(Duration.ofMinutes(5));
        noteService.pin(first.id());
        assertEquals(List.of(first.id(), third.id(), second.id()),
                noteService.listActive().stream().map(NoteView::id).toList());

        clock.advance(Duration.ofMinutes(5));
        noteService.pin(second.id());
        assertEquals(List.of(second.id(), first.id(), third.id()),
                noteService.listActive().stream().map(NoteView::id).toList());
    }

    @Test
    void shouldExcludeArchivedNotesFromActiveListButKeepInSearch() {
        NoteView note = noteService.createNote(new CreateNoteRequest("Eski Fatura", "Elektrik ödemesi #finans"));
        noteService.archive(note.id());

        assertTrue(noteService.listActive().isEmpty());
        assertEquals(1, noteService.listArchived().size());

        List<NoteView> searchResults = noteService.search("#finans");
        assertEquals(1, searchResults.size());
        assertEquals(note.id(), searchResults.get(0).id());
        assertTrue(searchResults.get(0).archived());
    }

    @Test
    void shouldHandleTrashRestoreAndPurgeAfterThirtyDays() {
        NoteView oldNote = noteService.createNote(new CreateNoteRequest("Eski Çöp", "Silinecek"));
        noteService.moveToTrash(oldNote.id());

        clock.advance(Duration.ofDays(5));
        NoteView recentNote = noteService.createNote(new CreateNoteRequest("Yeni Çöp", "Geri yüklenecek"));
        noteService.moveToTrash(recentNote.id());

        clock.advance(Duration.ofDays(25));
        assertEquals(0, noteService.purgeExpired());
        assertEquals(2, noteService.listTrashed().size());

        clock.advance(Duration.ofMinutes(1));
        int purgedCount = noteService.purgeExpired();

        assertEquals(1, purgedCount);
        assertEquals(1, deletedEvents.size());
        assertEquals(oldNote.id(), deletedEvents.get(0).noteId());

        noteService.restore(recentNote.id());
        assertTrue(noteService.listTrashed().isEmpty());
        assertEquals(List.of(recentNote.id()), noteService.listActive().stream().map(NoteView::id).toList());
    }

    @Test
    void shouldSearchWithTurkishCaseInsensitivityAndTagFolding() {
        NoteView n1 = noteService.createNote(new CreateNoteRequest("Işık Hızı", "Fizik notları"));
        NoteView n2 = noteService.createNote(new CreateNoteRequest("Gezi", "İstanbul boğaz turu"));
        NoteView n3 = noteService.createNote(new CreateNoteRequest("Plan", "Akşam toplantısı #İŞ"));
        NoteView n4 = noteService.createNote(new CreateNoteRequest("Kasa", "Özel kayıt #GIZLI"));

        assertEquals(List.of(n1.id()), noteService.search("ışık").stream().map(NoteView::id).toList());
        assertEquals(List.of(n2.id()), noteService.search("istanbul").stream().map(NoteView::id).toList());
        assertEquals(List.of(n3.id()), noteService.search("AKŞAM").stream().map(NoteView::id).toList());
        assertEquals(List.of(n3.id()), noteService.search("#iş").stream().map(NoteView::id).toList());
        assertEquals(List.of(n4.id()), noteService.search("#gizli").stream().map(NoteView::id).toList());
        assertEquals(List.of(n4.id()), noteService.search("#GİZLİ").stream().map(NoteView::id).toList());
    }

    @Test
    void shouldMarkAsciiUppercaseGizliTagAsSecretInNoteView() {
        NoteView asciiSecret = noteService.createNote(new CreateNoteRequest("Kasa 1", "İçerik #GIZLI"));
        NoteView turkishSecret = noteService.createNote(new CreateNoteRequest("Kasa 2", "İçerik #GİZLİ"));
        NoteView normal = noteService.createNote(new CreateNoteRequest("Normal", "İçerik #plan"));

        assertTrue(asciiSecret.secret(), "#GIZLI Türkçe ı/i katlamasıyla gizli sayılmalı");
        assertTrue(turkishSecret.secret(), "#GİZLİ gizli sayılmalı");
        assertFalse(normal.secret());
    }

    @Test
    void shouldPreserveTagInsertionOrderInNoteView() {
        Set<String> ordered = new LinkedHashSet<>(List.of("birinci", "ikinci", "ucuncu"));
        NoteView created = noteService.createNote(new CreateNoteRequest("Sıra", "Metin #dorduncu", "SKY", ordered));

        assertEquals(List.of("birinci", "ikinci", "ucuncu", "dorduncu"), new ArrayList<>(created.tags()));
    }

    @Test
    void shouldMapLegacyAtelierNoirColorNamesBackwardsCompatibly() {
        assertEquals(NoteColor.AMBER, NoteColor.fromString("BRASS"));
        assertEquals(NoteColor.EMERALD, NoteColor.fromString("SAGE"));
        assertEquals(NoteColor.CORAL, NoteColor.fromString("RUST"));
        assertEquals(NoteColor.SKY, NoteColor.fromString("SLATE"));
        assertEquals(NoteColor.DEFAULT, NoteColor.fromString(null));
        assertThrows(IllegalArgumentException.class, () -> NoteColor.fromString("PEMBE"));
    }

    @Test
    void shouldPublishDomainEventsOnCreateUpdateAndDelete() {
        NoteView created = noteService.createNote(new CreateNoteRequest("Olay Testi", "İlk içerik"));
        assertEquals(1, createdEvents.size());
        assertEquals(created.id(), createdEvents.get(0).note().id());

        noteService.updateNote(created.id(), new UpdateNoteRequest("Olay Testi", "İkinci içerik"));
        noteService.setColor(created.id(), "SKY");
        noteService.moveToTrash(created.id());
        assertEquals(3, updatedEvents.size());

        clock.advance(Duration.ofDays(31));
        noteService.purgeExpired();
        assertEquals(1, deletedEvents.size());
        assertEquals(created.id(), deletedEvents.get(0).noteId());
    }

    @Test
    void shouldThrowNoteNotFoundExceptionForUnknownId() {
        UUID randomId = UUID.randomUUID();

        assertThrows(NoteNotFoundException.class,
                () -> noteService.updateNote(randomId, new UpdateNoteRequest("Başlık", "İçerik")));
        assertThrows(NoteNotFoundException.class, () -> noteService.pin(randomId));
        assertThrows(NoteNotFoundException.class, () -> noteService.archive(randomId));
        assertThrows(NoteNotFoundException.class, () -> noteService.moveToTrash(randomId));
        assertThrows(NoteNotFoundException.class, () -> noteService.restore(randomId));
        assertThrows(NoteNotFoundException.class, () -> noteService.setColor(randomId, "EMERALD"));
    }

    @Test
    void shouldAddExplicitTagAndAvoidDuplicateOrInvalidTagEvents() {
        NoteView note = noteService.createNote(new CreateNoteRequest("Tag Testi", "İçerik"));
        int eventsBefore = updatedEvents.size();

        noteService.addTag(note.id(), "java");
        noteService.addTag(note.id(), "JAVA"); // Tekrar — yeni olay üretmemeli
        noteService.addTag(note.id(), "gecersiz etiket!"); // Geçersiz karakter — yoksayılmalı

        NoteView refreshed = noteService.findById(note.id()).orElseThrow();
        assertTrue(refreshed.tags().contains("java"));
        assertEquals(1, refreshed.tags().size());
        assertEquals(eventsBefore + 1, updatedEvents.size(), "Yalnızca gerçek ekleme NoteUpdatedEvent üretmeli");
    }

    @Test
    void shouldRemoveExplicitAndInlineTagsWithTurkishFolding() {
        NoteView note = noteService.createNote(new CreateNoteRequest("Sil Testi", "Önemli toplantı #GIZLI yarın"));
        noteService.addTag(note.id(), "kotlin");
        int eventsBefore = updatedEvents.size();

        noteService.removeTag(note.id(), "kotlin");
        noteService.removeTag(note.id(), "gizli"); // Satır içi #GIZLI'yı da temizlemeli
        noteService.removeTag(note.id(), "olmayan"); // Değişiklik yok — olay üretmemeli

        NoteView refreshed = noteService.findById(note.id()).orElseThrow();
        assertFalse(refreshed.tags().contains("kotlin"));
        assertFalse(refreshed.secret());
        assertEquals("Önemli toplantı yarın", refreshed.content());
        assertEquals(eventsBefore + 2, updatedEvents.size());
    }

    @Test
    void shouldEmptyAllTrashedNotesImmediatelyWithoutTouchingActiveNotes() {
        NoteView activeNote = noteService.createNote(new CreateNoteRequest("Aktif Not", "Korunmalı"));
        NoteView trash1 = noteService.createNote(new CreateNoteRequest("Çöp 1", "Silinecek 1"));
        NoteView trash2 = noteService.createNote(new CreateNoteRequest("Çöp 2", "Silinecek 2"));

        noteService.moveToTrash(trash1.id());
        noteService.moveToTrash(trash2.id());

        int deletedCount = noteService.emptyTrash();

        assertEquals(2, deletedCount);
        assertTrue(noteService.listTrashed().isEmpty());
        assertEquals(List.of(activeNote.id()), noteService.listActive().stream().map(NoteView::id).toList());
        assertEquals(2, deletedEvents.size());
    }

    private static final class InMemoryStubNoteRepository implements NoteRepository {
        private final Map<NoteId, Note> store = new LinkedHashMap<>();

        @Override
        public void save(Note note) {
            store.put(note.id(), note);
        }

        @Override
        public Optional<Note> findById(NoteId id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public List<Note> findAll() {
            return new ArrayList<>(store.values());
        }

        @Override
        public void deleteById(NoteId id) {
            store.remove(id);
        }
    }

    private static final class MutableClock extends Clock {
        private Instant currentInstant;
        private final ZoneId zone;

        MutableClock(Instant initialInstant, ZoneId zone) {
            this.currentInstant = initialInstant;
            this.zone = zone;
        }

        void advance(Duration duration) {
            this.currentInstant = this.currentInstant.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return zone;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return new MutableClock(currentInstant, zone);
        }

        @Override
        public Instant instant() {
            return currentInstant;
        }
    }
}
