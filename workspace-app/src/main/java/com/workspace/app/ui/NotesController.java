package com.workspace.app.ui;

import com.workspace.core.common.event.EventBus;
import com.workspace.core.notes.dto.CreateNoteRequest;
import com.workspace.core.notes.dto.NoteView;
import com.workspace.core.notes.dto.UpdateNoteRequest;
import com.workspace.core.notes.event.NoteCreatedEvent;
import com.workspace.core.notes.event.NoteDeletedEvent;
import com.workspace.core.notes.event.NoteUpdatedEvent;
import com.workspace.core.notes.service.NoteService;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.geometry.Pos;
import javafx.util.Duration;

import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import javafx.scene.control.OverrunStyle;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;

public class NotesController {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private final NoteService noteService;
    private final EventBus eventBus;
    private static final Duration AUTOSAVE_DELAY = Duration.millis(650);
    private static final Duration AUTOSAVE_RETRY_DELAY = Duration.seconds(3);
    private final PauseTransition autosaveTimer = new PauseTransition(AUTOSAVE_DELAY);
    private final PauseTransition emptyTrashConfirmTimer = new PauseTransition(Duration.seconds(3));

    private UUID selectedNoteId;
    private boolean isPopulatingEditor = false;
    private boolean hasPendingChanges = false;
    private boolean awaitingEmptyTrashConfirm = false;

    @FXML private TextField searchField;
    @FXML private ToggleButton filterActiveBtn;
    @FXML private ToggleButton filterArchivedBtn;
    @FXML private ToggleButton filterTrashBtn;
    @FXML private Button emptyTrashBtn;
    @FXML private ListView<NoteView> notesListView;

    @FXML private Label statusLabel;

    @FXML private TextField titleField;
    @FXML private FlowPane tagsContainer;
    @FXML private TextArea contentArea;

    /** Henüz kaydedilmemiş taslak notun geçici etiketleri. */
    private final Set<String> draftTags = new LinkedHashSet<>();
    /** Satırın tamamı tek bir #etiket'ten oluştuğunda Enter ile yakalanır. */
    private static final Pattern SOLO_TAG_LINE =
            Pattern.compile("^#([\\p{L}][\\p{L}\\p{N}_-]*)\\s*$");

    public NotesController(NoteService noteService, EventBus eventBus) {
        this.noteService = Objects.requireNonNull(noteService, "NoteService null olamaz.");
        this.eventBus = Objects.requireNonNull(eventBus, "EventBus null olamaz.");
    }

    @FXML
    public void initialize() {
        setupListCellFactory();
        setupAutosave();
        setupEmptyTrashConfirmTimer();
        setupSearchListener();
        setupSelectionListener();
        subscribeToDomainEvents();

        refreshList(true);
        Platform.runLater(() -> contentArea.requestFocus());
    }

    public void handleKeyPressed(KeyEvent event) {
        if (event.isControlDown() && event.getCode() == KeyCode.N) {
            onNewNoteClick();
            event.consume();
            return;
        }

        if (event.getCode() == KeyCode.ESCAPE) {
            resetEmptyTrashConfirmation();
            if (searchField.isFocused() || !searchField.getText().isEmpty()) {
                searchField.clear();
                notesListView.requestFocus();
                event.consume();
            } else if (titleField.isFocused() || contentArea.isFocused()) {
                flushPendingAutosave();
                notesListView.requestFocus();
                event.consume();
            }
        }
    }

    public void appendCalculation(String calculationText) {
        if (calculationText == null || calculationText.isBlank()) {
            return;
        }
        flushPendingAutosave();

        NoteView current = selectedNoteId != null ? findNoteInList(selectedNoteId) : null;
        if (current == null || current.trashed() || !filterActiveBtn.isSelected()) {
            onNewNoteClick();
            contentArea.setText(calculationText);
        } else {
            String existing = contentArea.getText();
            String updatedContent = (existing == null || existing.isBlank())
                    ? calculationText
                    : existing + "\n" + calculationText;
            contentArea.setText(updatedContent);
        }
        contentArea.positionCaret(contentArea.getText().length());
        contentArea.requestFocus();
    }

    public void createNewNoteFromShell() {
        onNewNoteClick();
    }

    public void focusSearchFromShell() {
        if (searchField != null) {
            searchField.requestFocus();
            searchField.selectAll();
        }
    }

    @FXML
    private void onNewNoteClick() {
        flushPendingAutosave();
        resetEmptyTrashConfirmation();
        if (!filterActiveBtn.isSelected()) {
            filterActiveBtn.setSelected(true);
        }
        if (!searchField.getText().isEmpty()) {
            searchField.clear();
        }
        refreshList(false);
        clearEditorForNewNote();
        contentArea.requestFocus();
    }

    @FXML
    private void onFilterChanged() {
        flushPendingAutosave();
        resetEmptyTrashConfirmation();
        refreshList(true);
    }

    @FXML
    private void onEmptyTrashClick() {
        if (!filterTrashBtn.isSelected() || notesListView.getItems().isEmpty()) {
            return;
        }

        if (!awaitingEmptyTrashConfirm) {
            awaitingEmptyTrashConfirm = true;
            emptyTrashBtn.setText("Emin misin?");
            emptyTrashConfirmTimer.playFromStart();
            return;
        }

        resetEmptyTrashConfirmation();
        int deletedCount = noteService.emptyTrash();
        clearEditorForNewNote();
        refreshList(false);
        statusLabel.setText(deletedCount + " not kalıcı silindi");
    }

    private void setupEmptyTrashConfirmTimer() {
        emptyTrashConfirmTimer.setOnFinished(event -> resetEmptyTrashConfirmation());
    }

    private void resetEmptyTrashConfirmation() {
        emptyTrashConfirmTimer.stop();
        awaitingEmptyTrashConfirm = false;
        if (emptyTrashBtn != null) {
            emptyTrashBtn.setText("Temizle");
        }
    }

    private void setupAutosave() {
        autosaveTimer.setOnFinished(event -> saveCurrentEditorState());

        titleField.textProperty().addListener((obs, oldVal, newVal) -> onEditorTextChanged());
        contentArea.textProperty().addListener((obs, oldVal, newVal) -> onEditorTextChanged());

        // Enter tuşu: satırın tamamı tek bir #etiket ise metinden sil, etikete dönüştür
        contentArea.addEventFilter(KeyEvent.KEY_PRESSED, keyEvent -> {
            if (keyEvent.getCode() != KeyCode.ENTER) return;
            String text = contentArea.getText();
            int caret = contentArea.getCaretPosition();
            // Caret'in solundaki satırı bul
            int lineStart = text.lastIndexOf('\n', caret - 1) + 1;
            String currentLine = text.substring(lineStart, caret);
            Matcher m = SOLO_TAG_LINE.matcher(currentLine.strip());
            if (!m.matches()) return;

            String tag = m.group(1);
            keyEvent.consume();
            // Satırı ve varsa önceki \n'yi sil
            int deleteFrom = lineStart > 0 ? lineStart - 1 : lineStart;
            int deleteTo   = Math.min(caret, text.length());
            String newText = text.substring(0, deleteFrom) + text.substring(deleteTo);
            contentArea.setText(newText);
            contentArea.positionCaret(deleteFrom);

            if (selectedNoteId != null) {
                noteService.addTag(selectedNoteId, tag);
            } else {
                draftTags.add(tag);
                rebuildTagChips(draftTags, null);
            }
        });
    }

    private void onEditorTextChanged() {
        if (isPopulatingEditor) {
            return;
        }
        hasPendingChanges = true;
        statusLabel.setText("Yazılıyor...");
        restartAutosaveTimer(AUTOSAVE_DELAY);
    }

    private void flushPendingAutosave() {
        if (hasPendingChanges) {
            autosaveTimer.stop();
            saveCurrentEditorState();
        }
    }

    private void saveCurrentEditorState() {
        hasPendingChanges = false;
        String title = titleField.getText();
        String content = contentArea.getText();

        try {
            if (selectedNoteId == null) {
                if ((title == null || title.isBlank()) && (content == null || content.isBlank())) {
                    statusLabel.setText("Hazır");
                    return;
                }
                NoteView created = noteService.createNote(new CreateNoteRequest(title, content, "DEFAULT", new LinkedHashSet<>(draftTags)));
                selectedNoteId = created.id();
                draftTags.clear();
                rebuildTagChips(created.tags(), created.id());
            } else {
                NoteView updated = noteService.updateNote(selectedNoteId, new UpdateNoteRequest(title, content));
                rebuildTagChips(updated.tags(), updated.id());
            }
            statusLabel.setText("Kaydedildi");
        } catch (RuntimeException ex) {
            // Disk hatası vb.: değişiklik bekleyen olarak kalır, kullanıcı bilgilendirilir.
            hasPendingChanges = true;
            statusLabel.setText("Kaydedilemedi, tekrar denenecek");
            restartAutosaveTimer(AUTOSAVE_RETRY_DELAY);
        }
    }

    private void restartAutosaveTimer(Duration delay) {
        autosaveTimer.stop();
        autosaveTimer.setDuration(delay);
        autosaveTimer.playFromStart();
    }

    private void setupSearchListener() {
        searchField.textProperty().addListener((obs, oldQuery, newQuery) -> {
            flushPendingAutosave();
            resetEmptyTrashConfirmation();
            refreshList(false);
        });
    }

    private void setupSelectionListener() {
        notesListView.getSelectionModel().selectedItemProperty().addListener((obs, oldNote, newNote) -> {
            if (isPopulatingEditor) {
                return;
            }
            if (oldNote != null && newNote != null && !oldNote.id().equals(newNote.id())) {
                flushPendingAutosave();
            }
            if (newNote != null) {
                populateEditor(newNote);
            }
        });
    }

    private void subscribeToDomainEvents() {
        eventBus.subscribe(NoteCreatedEvent.class, event -> Platform.runLater(() -> {
            selectedNoteId = event.note().id();
            refreshList(false);
        }));

        eventBus.subscribe(NoteUpdatedEvent.class, event -> Platform.runLater(() -> {
            refreshList(false);
            if (selectedNoteId != null && selectedNoteId.equals(event.note().id())) {
                NoteView refreshed = findNoteInList(selectedNoteId);
                if (refreshed != null) {
                    rebuildTagChips(refreshed.tags(), refreshed.id());
                } else {
                    clearEditorForNewNote();
                }
            }
        }));

        eventBus.subscribe(NoteDeletedEvent.class, event -> Platform.runLater(() -> {
            if (selectedNoteId != null && selectedNoteId.equals(event.noteId())) {
                clearEditorForNewNote();
            }
            refreshList(false);
        }));
    }

    private void refreshList(boolean selectFirstIfEmpty) {
        String query = searchField.getText();
        boolean isSearching = query != null && !query.isBlank();
        boolean isTrashView = !isSearching && filterTrashBtn.isSelected();
        List<NoteView> items;

        if (isSearching) {
            items = noteService.search(query);
        } else if (filterArchivedBtn.isSelected()) {
            items = noteService.listArchived();
        } else if (isTrashView) {
            items = noteService.listTrashed();
        } else {
            items = noteService.listActive();
        }

        emptyTrashBtn.setVisible(isTrashView);
        emptyTrashBtn.setManaged(isTrashView);
        emptyTrashBtn.setDisable(items.isEmpty());

        isPopulatingEditor = true;
        try {
            notesListView.getItems().setAll(items);
            if (selectedNoteId != null) {
                for (NoteView item : items) {
                    if (item.id().equals(selectedNoteId)) {
                        notesListView.getSelectionModel().select(item);
                        break;
                    }
                }
            } else if (selectFirstIfEmpty && !items.isEmpty()) {
                NoteView first = items.get(0);
                notesListView.getSelectionModel().select(first);
                populateEditor(first);
            } else if (items.isEmpty()) {
                clearEditorForNewNote();
            }
        } finally {
            isPopulatingEditor = false;
        }
    }

    private void populateEditor(NoteView note) {
        isPopulatingEditor = true;
        try {
            selectedNoteId = note.id();
            titleField.setText(note.title());
            contentArea.setText(note.content());
            rebuildTagChips(note.tags(), note.id());
            statusLabel.setText("Son güncelleme: " + note.updatedAt().format(TIME_FORMATTER));
        } finally {
            isPopulatingEditor = false;
        }
    }

    private void clearEditorForNewNote() {
        isPopulatingEditor = true;
        try {
            notesListView.getSelectionModel().clearSelection();
            selectedNoteId = null;
            draftTags.clear();
            titleField.clear();
            contentArea.clear();
            tagsContainer.getChildren().clear();
            statusLabel.setText("Yeni not");
        } finally {
            isPopulatingEditor = false;
        }
    }

    /**
     * Verilen etiket kümesinden chip (rozet) node'larını oluşturup tagsContainer'ı yeniler.
     * Her chip: HBox → Label("#etiket") + Button("×").
     * Etikete tıklamak arama kutusunu filtreler; × etiket siler.
     *
     * @param tags    gösterilecek etiketler
     * @param noteId  kaydedilmiş notun id'si (null ise taslak → draftTags üzerinde çalışır)
     */
    private void rebuildTagChips(Collection<String> tags, UUID noteId) {
        tagsContainer.getChildren().clear();
        for (String tag : tags) {
            HBox chip = new HBox(4);
            chip.getStyleClass().add("tag-chip");
            chip.setAlignment(Pos.CENTER_LEFT);

            Label lbl = new Label("#" + tag);
            lbl.getStyleClass().add("tag-chip-label");
            lbl.setOnMouseClicked(e -> searchField.setText("#" + tag));

            Button removeBtn = new Button("×");
            removeBtn.getStyleClass().add("tag-chip-remove");
            removeBtn.setOnAction(e -> {
                if (noteId != null) {
                    noteService.removeTag(noteId, tag);
                } else {
                    draftTags.remove(tag);
                    rebuildTagChips(draftTags, null);
                }
            });

            chip.getChildren().addAll(lbl, removeBtn);
            tagsContainer.getChildren().add(chip);
        }
    }

    private ContextMenu buildCardContextMenu(NoteView note) {
        ContextMenu menu = new ContextMenu();
        menu.getStyleClass().add("note-card-menu");

        if (note.trashed()) {
            MenuItem restoreItem = new MenuItem("Geri Yükle");
            restoreItem.setOnAction(e -> {
                flushPendingAutosave();
                noteService.restore(note.id());
            });
            menu.getItems().add(restoreItem);
            return menu;
        }

        MenuItem pinItem = new MenuItem(note.pinned() ? "Sabitlemeyi Kaldır" : "Sabitle");
        pinItem.setOnAction(e -> {
            flushPendingAutosave();
            if (note.pinned()) {
                noteService.unpin(note.id());
            } else {
                noteService.pin(note.id());
            }
        });

        MenuItem archiveItem = new MenuItem(note.archived() ? "Arşivden Çıkar" : "Arşivle");
        archiveItem.setOnAction(e -> {
            flushPendingAutosave();
            if (note.archived()) {
                noteService.unarchive(note.id());
            } else {
                noteService.archive(note.id());
            }
        });

        MenuItem trashItem = new MenuItem("Çöpe Taşı");
        trashItem.setOnAction(e -> {
            flushPendingAutosave();
            noteService.moveToTrash(note.id());
        });

        menu.getItems().addAll(pinItem, archiveItem, trashItem);
        return menu;
    }

    private NoteView findNoteInList(UUID id) {
        return notesListView.getItems().stream()
                .filter(item -> item.id().equals(id))
                .findFirst()
                .orElse(null);
    }

    private void setupListCellFactory() {
        notesListView.setCellFactory(listView -> new ListCell<>() {
            @Override
            protected void updateItem(NoteView note, boolean empty) {
                super.updateItem(note, empty);
                if (empty || note == null) {
                    setGraphic(null);
                    setText(null);
                    return;
                }

                VBox card = new VBox(4);
                card.getStyleClass().addAll("note-card", "note-card-" + note.colorName().toLowerCase(Locale.ROOT));
                card.prefWidthProperty().bind(listView.widthProperty().subtract(16));
                card.maxWidthProperty().bind(listView.widthProperty().subtract(16));

                HBox topRow = new HBox(6);
                topRow.setAlignment(Pos.CENTER_LEFT);
                String displayTitle = note.title().isBlank() ? "Başlıksız Not" : note.title();
                Label titleLbl = new Label(displayTitle);
                titleLbl.getStyleClass().add("note-card-title");
                titleLbl.setMinWidth(0);
                titleLbl.setMaxWidth(Double.MAX_VALUE);
                titleLbl.setTextOverrun(OverrunStyle.ELLIPSIS);
                HBox.setHgrow(titleLbl, Priority.ALWAYS);
                topRow.getChildren().add(titleLbl);

                if (note.pinned()) {
                    Label pinBadge = new Label("SABİT");
                    pinBadge.getStyleClass().add("note-pin-badge");
                    pinBadge.setMinWidth(Region.USE_PREF_SIZE);
                    topRow.getChildren().add(pinBadge);
                }

                Button moreBtn = new Button("⋮");
                moreBtn.getStyleClass().add("note-card-more-btn");
                moreBtn.setMinWidth(Region.USE_PREF_SIZE);
                moreBtn.setVisible(false);

                ContextMenu cardMenu = buildCardContextMenu(note);
                PauseTransition menuHideTimer = new PauseTransition(Duration.millis(220));
                menuHideTimer.setOnFinished(e -> {
                    boolean overMenu = cardMenu.getScene() != null
                            && cardMenu.getScene().getRoot() != null
                            && cardMenu.getScene().getRoot().isHover();
                    if (!moreBtn.isHover() && !overMenu) {
                        cardMenu.hide();
                    }
                });

                cardMenu.setOnShown(e -> {
                    if (cardMenu.getScene() != null) {
                        cardMenu.getScene().setFill(Color.TRANSPARENT);
                        var menuRoot = cardMenu.getScene().getRoot();
                        if (menuRoot != null) {
                            if (!menuRoot.getStyleClass().contains("popup-transparent-root")) {
                                menuRoot.getStyleClass().add("popup-transparent-root");
                            }
                            menuRoot.hoverProperty().addListener((obs, wasOver, isOver) -> {
                                if (isOver) {
                                    menuHideTimer.stop();
                                } else if (!moreBtn.isHover()) {
                                    menuHideTimer.playFromStart();
                                }
                            });
                        }
                    }
                });

                cardMenu.setOnHidden(e -> {
                    menuHideTimer.stop();
                    if (!card.isHover()) {
                        moreBtn.setVisible(false);
                    }
                });

                moreBtn.hoverProperty().addListener((obs, wasOver, isOver) -> {
                    if (isOver) {
                        menuHideTimer.stop();
                        if (!cardMenu.isShowing()) {
                            cardMenu.show(moreBtn, Side.BOTTOM, 0, 0);
                        }
                    } else {
                        boolean overMenu = cardMenu.getScene() != null
                                && cardMenu.getScene().getRoot() != null
                                && cardMenu.getScene().getRoot().isHover();
                        if (!overMenu) {
                            menuHideTimer.playFromStart();
                        }
                    }
                });
                moreBtn.setOnAction(e -> {
                    e.consume();
                    menuHideTimer.stop();
                    if (cardMenu.isShowing()) {
                        cardMenu.hide();
                    } else {
                        cardMenu.show(moreBtn, Side.BOTTOM, 0, 0);
                    }
                });

                card.hoverProperty().addListener((obs, wasHovered, isHovered) -> {
                    moreBtn.setVisible(isHovered || cardMenu.isShowing());
                });

                topRow.getChildren().add(moreBtn);

                String singleLinePreview = note.content().replace("\n", " ").trim();
                Label previewLbl = new Label(singleLinePreview.isEmpty() ? "(Boş içerik)" : singleLinePreview);
                previewLbl.getStyleClass().add("note-card-preview");
                previewLbl.setMinWidth(0);
                previewLbl.setMaxWidth(Double.MAX_VALUE);
                previewLbl.setTextOverrun(OverrunStyle.ELLIPSIS);

                card.getChildren().addAll(topRow, previewLbl);

                if (!note.tags().isEmpty()) {
                    String tagsText = note.tags().stream()
                            .limit(4)
                            .map(t -> "#" + t)
                            .collect(Collectors.joining(" "));
                    Label tagsLbl = new Label(tagsText);
                    tagsLbl.getStyleClass().add("note-card-meta");
                    tagsLbl.setMinWidth(0);
                    tagsLbl.setMaxWidth(Double.MAX_VALUE);
                    tagsLbl.setTextOverrun(OverrunStyle.ELLIPSIS);
                    card.getChildren().add(tagsLbl);
                }

                setText(null);
                setGraphic(card);
            }
        });
    }
}