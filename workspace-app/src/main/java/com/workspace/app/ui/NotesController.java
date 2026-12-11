package com.workspace.app.ui;

import com.workspace.core.common.event.EventBus;
import com.workspace.core.common.event.Subscription;
import com.workspace.core.notes.dto.CreateNoteRequest;
import com.workspace.core.notes.dto.NoteView;
import com.workspace.core.notes.dto.UpdateNoteRequest;
import com.workspace.core.notes.event.NoteCreatedEvent;
import com.workspace.core.notes.event.NoteDeletedEvent;
import com.workspace.core.notes.event.NoteUpdatedEvent;
import com.workspace.core.notes.port.NoteSecretVault;
import com.workspace.core.notes.service.NoteService;
import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.OverrunStyle;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import javafx.util.Duration;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class NotesController {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    private static final Duration AUTOSAVE_DELAY = Duration.millis(650);
    private static final Duration AUTOSAVE_RETRY_DELAY = Duration.seconds(3);
    private static final java.time.Duration SECRET_INACTIVITY_TIMEOUT = java.time.Duration.ofMinutes(5);
    private static final Pattern SOLO_TAG_LINE = Pattern.compile("^#([\\p{L}][\\p{L}\\p{N}_-]*)\\s*$");

    private static final List<ColorOption> NOTE_COLOR_OPTIONS = List.of(
            new ColorOption("DEFAULT", "Varsayılan"),
            new ColorOption("SKY", "Gökyüzü"),
            new ColorOption("EMERALD", "Zümrüt"),
            new ColorOption("CORAL", "Mercan"),
            new ColorOption("AMBER", "Kehribar")
    );

    private final NoteService noteService;
    private final EventBus eventBus;
    private final NoteSecretVault secretVault;
    private final Runnable onVaultStateChanged;
    private final Consumer<String> onToast;
    private final PauseTransition autosaveTimer = new PauseTransition(AUTOSAVE_DELAY);
    private final PauseTransition emptyTrashConfirmTimer = new PauseTransition(Duration.seconds(3));
    private final Timeline inactivityLockTimer = new Timeline(new KeyFrame(Duration.seconds(30), e -> checkSecretInactivity()));
    private final List<Subscription> subscriptions = new ArrayList<>();

    private UUID selectedNoteId;
    private boolean selectedNoteTrashed = false;
    private boolean selectedNoteLocked = false;
    private boolean isPopulatingEditor = false;
    private boolean hasPendingChanges = false;
    private boolean awaitingEmptyTrashConfirm = false;

    @FXML private TextField searchField;
    @FXML private ToggleButton filterActiveBtn;
    @FXML private ToggleButton filterArchivedBtn;
    @FXML private ToggleButton filterTrashBtn;
    @FXML private Button emptyTrashBtn;
    @FXML private ListView<NoteView> notesListView;

    @FXML private VBox editorBox;
    @FXML private ToggleButton previewToggleBtn;
    @FXML private Button lockSecretsBtn;
    @FXML private Label statusLabel;
    @FXML private TextField titleField;
    @FXML private FlowPane tagsContainer;
    @FXML private TextArea contentArea;
    @FXML private ScrollPane markdownPreviewScroll;

    @FXML private VBox secretLockOverlay;
    @FXML private Label lockTitleLabel;
    @FXML private Label lockSubtitleLabel;
    @FXML private PasswordField secretPasswordField;
    @FXML private PasswordField secretPasswordConfirmField;
    @FXML private Label lockErrorLabel;
    @FXML private Button unlockSubmitBtn;

    /** Henüz kaydedilmemiş taslak notun geçici etiketleri. */
    private final Set<String> draftTags = new LinkedHashSet<>();

    public NotesController(
            NoteService noteService,
            EventBus eventBus,
            NoteSecretVault secretVault,
            Runnable onVaultStateChanged,
            Consumer<String> onToast
    ) {
        this.noteService = Objects.requireNonNull(noteService, "NoteService null olamaz.");
        this.eventBus = Objects.requireNonNull(eventBus, "EventBus null olamaz.");
        this.secretVault = secretVault;
        this.onVaultStateChanged = onVaultStateChanged != null ? onVaultStateChanged : () -> {
        };
        this.onToast = onToast != null ? onToast : msg -> {
        };
    }

    @FXML
    public void initialize() {
        setupListCellFactory();
        setupAutosave();
        setupEmptyTrashConfirmTimer();
        setupSearchListener();
        setupSelectionListener();
        subscribeToDomainEvents();

        inactivityLockTimer.setCycleCount(Timeline.INDEFINITE);
        inactivityLockTimer.play();

        refreshList(true);
        Platform.runLater(() -> contentArea.requestFocus());
    }

    public void dispose() {
        flushPendingAutosave();
        autosaveTimer.stop();
        emptyTrashConfirmTimer.stop();
        inactivityLockTimer.stop();
        for (Subscription subscription : subscriptions) {
            subscription.cancel();
        }
        subscriptions.clear();
    }

    public void handleKeyPressed(KeyEvent event) {
        touchSecretActivity();
        if (event.isControlDown() && !event.isAltDown() && event.getCode() == KeyCode.N) {
            onNewNoteClick();
            event.consume();
            return;
        }
        if (event.isControlDown() && !event.isAltDown() && event.getCode() == KeyCode.P) {
            previewToggleBtn.fire();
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

        NoteView current = selectedNoteId != null
                ? noteService.findById(selectedNoteId).orElse(null)
                : null;

        if (current == null || current.trashed() || isLocked(current) || !filterActiveBtn.isSelected()) {
            onNewNoteClick();
            contentArea.setText(calculationText);
        } else {
            String existing = contentArea.getText();
            String updatedContent = (existing == null || existing.isBlank())
                    ? calculationText
                    : existing + "\n" + calculationText;
            contentArea.setText(updatedContent);
        }
        saveCurrentEditorState();
        contentArea.positionCaret(contentArea.getText().length());
        onToast.accept("Hesap sonucu nota aktarıldı");
    }

    public void focusSearchFromShell() {
        if (searchField != null) {
            searchField.requestFocus();
            searchField.selectAll();
        }
    }

    public void flushPendingAutosave() {
        if (hasPendingChanges && !selectedNoteTrashed && !selectedNoteLocked) {
            autosaveTimer.stop();
            saveCurrentEditorState();
        }
    }

    public void selectNoteById(UUID noteId) {
        if (noteId == null) {
            return;
        }
        flushPendingAutosave();
        if (!filterActiveBtn.isSelected()) {
            filterActiveBtn.setSelected(true);
        }
        if (!searchField.getText().isEmpty()) {
            searchField.clear();
        }
        selectedNoteId = noteId;
        refreshList(false);
        noteService.findById(noteId).ifPresent(this::populateEditor);
    }

    @FXML
    private void onToggleMarkdownPreview() {
        boolean previewMode = previewToggleBtn.isSelected();
        if (previewMode) {
            flushPendingAutosave();
            markdownPreviewScroll.setContent(MarkdownPreviewRenderer.render(contentArea.getText()));
        }
        titleField.setEditable(!previewMode && !selectedNoteTrashed);
        markdownPreviewScroll.setVisible(previewMode);
        markdownPreviewScroll.setManaged(previewMode);
        contentArea.setVisible(!previewMode);
        contentArea.setManaged(!previewMode);
    }

    @FXML
    private void onNewNoteClick() {
        flushPendingAutosave();
        resetEmptyTrashConfirmation();
        if (previewToggleBtn.isSelected()) {
            previewToggleBtn.setSelected(false);
            onToggleMarkdownPreview();
        }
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
        onToast.accept(deletedCount + " not çöp kutusundan kalıcı silindi");
    }

    @FXML
    private void onSecretUnlockSubmit() {
        if (secretVault == null) {
            return;
        }
        String password = secretPasswordField.getText();
        hideLockError();

        if (!secretVault.hasPasswordConfigured()) {
            String confirm = secretPasswordConfirmField.getText();
            if (password == null || password.trim().length() < 4) {
                showLockError("Parola en az 4 karakter olmalıdır.");
                return;
            }
            if (!password.trim().equals(confirm == null ? "" : confirm.trim())) {
                showLockError("Parolalar birbiriyle eşleşmiyor.");
                return;
            }
            secretVault.setPassword(password);
            onToast.accept("Kasa parolası oluşturuldu ve gizli notlar açıldı");
        } else if (!secretVault.unlockWithPassword(password)) {
            showLockError("Parola hatalı, tekrar deneyin.");
            secretPasswordField.selectAll();
            return;
        } else {
            onToast.accept("Gizli not kasası açıldı");
        }

        secretPasswordField.clear();
        secretPasswordConfirmField.clear();
        onVaultStateChanged.run();
        refreshList(false);
        if (selectedNoteId != null) {
            noteService.findById(selectedNoteId).ifPresent(this::populateEditor);
        }
    }

    @FXML
    private void onLockSecretsClick() {
        if (secretVault == null || !secretVault.isUnlocked()) {
            return;
        }
        flushPendingAutosave();
        secretVault.lockAll();
        onVaultStateChanged.run();
        refreshList(false);
        if (selectedNoteId != null) {
            noteService.findById(selectedNoteId).ifPresent(this::populateEditor);
        }
        onToast.accept("Gizli notlar kilitlendi");
    }

    private void exportNoteAsMarkdown(NoteView note) {
        if (isLocked(note)) {
            onToast.accept("Kilitli not dışa aktarılamaz; önce kilidi açın");
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Notu Markdown Olarak Dışa Aktar");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Markdown Dosyası (*.md)", "*.md"));
        chooser.setInitialFileName(sanitizeFileName(note.title()) + ".md");

        Window owner = notesListView.getScene() != null ? notesListView.getScene().getWindow() : null;
        File chosen = chooser.showSaveDialog(owner);
        if (chosen == null) {
            return;
        }
        try {
            Files.writeString(chosen.toPath(), formatNoteAsMarkdown(note), StandardCharsets.UTF_8);
            onToast.accept("Not dışa aktarıldı: " + chosen.getName());
        } catch (IOException ex) {
            onToast.accept("Dışa aktarma başarısız: " + ex.getMessage());
        }
    }

    static String formatNoteAsMarkdown(NoteView note) {
        StringBuilder sb = new StringBuilder();
        if (!note.title().isBlank()) {
            sb.append("# ").append(note.title()).append("\n\n");
        }
        if (!note.tags().isEmpty()) {
            String tagsLine = note.tags().stream()
                    .map(t -> "#" + t)
                    .collect(Collectors.joining(" "));
            sb.append(tagsLine).append("\n\n");
        }
        sb.append(note.content());
        if (!note.content().endsWith("\n")) {
            sb.append('\n');
        }
        return sb.toString();
    }

    static String sanitizeFileName(String rawTitle) {
        if (rawTitle == null || rawTitle.isBlank()) {
            return "basliksiz-not";
        }
        String sanitized = rawTitle.trim().replaceAll("[\\\\/:*?\"<>|]+", "-").replaceAll("\\s+", "_");
        if (sanitized.length() > 64) {
            sanitized = sanitized.substring(0, 64);
        }
        return sanitized.isBlank() ? "basliksiz-not" : sanitized;
    }

    private void checkSecretInactivity() {
        if (secretVault != null && secretVault.lockIfExpired(SECRET_INACTIVITY_TIMEOUT)) {
            flushPendingAutosave();
            onVaultStateChanged.run();
            refreshList(false);
            if (selectedNoteId != null) {
                noteService.findById(selectedNoteId).ifPresent(this::populateEditor);
            }
            onToast.accept("Hareketsizlik nedeniyle gizli notlar otomatik kilitlendi");
        }
    }

    private void touchSecretActivity() {
        if (secretVault != null && secretVault.isUnlocked()) {
            secretVault.touchActivity();
        }
    }

    private boolean isLocked(NoteView note) {
        return note != null && note.secret() && secretVault != null && !secretVault.isUnlocked();
    }

    private void showSecretLockOverlay() {
        boolean configured = secretVault != null && secretVault.hasPasswordConfigured();
        lockTitleLabel.setText(configured ? "🔒 Gizli Not Kilitli" : "🔒 Kasa Parolası Oluştur");
        lockSubtitleLabel.setText(configured
                ? "Bu #gizli notun şifreli içeriğini açmak için parolanızı girin."
                : "Gizli notları AES-256-GCM ile korumak için en az 4 karakterli bir parola belirleyin.");
        secretPasswordConfirmField.setVisible(!configured);
        secretPasswordConfirmField.setManaged(!configured);
        unlockSubmitBtn.setText(configured ? "Kilidi Aç" : "Parolayı Kaydet ve Aç");
        secretPasswordField.clear();
        secretPasswordConfirmField.clear();
        hideLockError();

        editorBox.setVisible(false);
        editorBox.setManaged(false);
        secretLockOverlay.setVisible(true);
        secretLockOverlay.setManaged(true);
        Platform.runLater(() -> secretPasswordField.requestFocus());
    }

    private void hideSecretLockOverlay() {
        secretLockOverlay.setVisible(false);
        secretLockOverlay.setManaged(false);
        editorBox.setVisible(true);
        editorBox.setManaged(true);
    }

    private void showLockError(String message) {
        lockErrorLabel.setText(message);
        lockErrorLabel.setVisible(true);
        lockErrorLabel.setManaged(true);
    }

    private void hideLockError() {
        lockErrorLabel.setText("");
        lockErrorLabel.setVisible(false);
        lockErrorLabel.setManaged(false);
    }

    private void updateLockButtonVisibility(NoteView note) {
        boolean showLock = secretVault != null && secretVault.isUnlocked() && note != null && note.secret();
        lockSecretsBtn.setVisible(showLock);
        lockSecretsBtn.setManaged(showLock);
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

        contentArea.addEventFilter(KeyEvent.KEY_PRESSED, keyEvent -> {
            touchSecretActivity();
            if (selectedNoteTrashed || selectedNoteLocked || keyEvent.getCode() != KeyCode.ENTER) {
                return;
            }
            String text = contentArea.getText();
            int caret = contentArea.getCaretPosition();
            int lineStart = text.lastIndexOf('\n', caret - 1) + 1;
            String currentLine = text.substring(lineStart, caret);
            Matcher matcher = SOLO_TAG_LINE.matcher(currentLine.strip());
            if (!matcher.matches()) {
                return;
            }

            String tag = matcher.group(1);
            keyEvent.consume();
            int deleteFrom = lineStart > 0 ? lineStart - 1 : lineStart;
            int deleteTo = Math.min(caret, text.length());
            String newText = text.substring(0, deleteFrom) + text.substring(deleteTo);
            contentArea.setText(newText);
            contentArea.positionCaret(deleteFrom);

            if (selectedNoteId != null) {
                noteService.addTag(selectedNoteId, tag);
            } else {
                draftTags.add(tag);
                rebuildTagChips(draftTags, null, false);
            }
        });
    }

    private void onEditorTextChanged() {
        if (isPopulatingEditor || selectedNoteTrashed || selectedNoteLocked) {
            return;
        }
        touchSecretActivity();
        hasPendingChanges = true;
        statusLabel.setText("Yazılıyor...");
        restartAutosaveTimer(AUTOSAVE_DELAY);
    }

    private void saveCurrentEditorState() {
        if (selectedNoteTrashed || selectedNoteLocked) {
            hasPendingChanges = false;
            return;
        }
        hasPendingChanges = false;
        String title = titleField.getText();
        String content = contentArea.getText();

        try {
            if (selectedNoteId == null) {
                if ((title == null || title.isBlank()) && (content == null || content.isBlank())) {
                    statusLabel.setText("Hazır");
                    return;
                }
                NoteView created = noteService.createNote(
                        new CreateNoteRequest(title, content, "DEFAULT", new LinkedHashSet<>(draftTags))
                );
                selectedNoteId = created.id();
                selectedNoteTrashed = created.trashed();
                draftTags.clear();
                if (isLocked(created)) {
                    selectedNoteLocked = true;
                    isPopulatingEditor = true;
                    try {
                        titleField.clear();
                        contentArea.clear();
                        tagsContainer.getChildren().clear();
                    } finally {
                        isPopulatingEditor = false;
                    }
                    updateLockButtonVisibility(null);
                    showSecretLockOverlay();
                    return;
                }
                rebuildTagChips(created.tags(), created.id(), created.trashed());
                updateLockButtonVisibility(created);
            } else {
                NoteView updated = noteService.updateNote(selectedNoteId, new UpdateNoteRequest(title, content));
                if (isLocked(updated)) {
                    selectedNoteLocked = true;
                    isPopulatingEditor = true;
                    try {
                        titleField.clear();
                        contentArea.clear();
                        tagsContainer.getChildren().clear();
                    } finally {
                        isPopulatingEditor = false;
                    }
                    updateLockButtonVisibility(null);
                    showSecretLockOverlay();
                    return;
                }
                rebuildTagChips(updated.tags(), updated.id(), updated.trashed());
                updateLockButtonVisibility(updated);
            }
            statusLabel.setText("Kaydedildi");
        } catch (RuntimeException ex) {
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
        subscriptions.add(eventBus.subscribe(NoteCreatedEvent.class, event -> Platform.runLater(() -> {
            selectedNoteId = event.note().id();
            selectedNoteTrashed = event.note().trashed();
            refreshList(false);
            if (isLocked(event.note())) {
                selectedNoteLocked = true;
                showSecretLockOverlay();
            }
        })));

        subscriptions.add(eventBus.subscribe(NoteUpdatedEvent.class, event -> Platform.runLater(() -> {
            refreshList(false);
            if (selectedNoteId != null && selectedNoteId.equals(event.note().id())) {
                NoteView refreshed = findNoteInList(selectedNoteId);
                if (refreshed != null) {
                    if (isLocked(refreshed)) {
                        selectedNoteLocked = true;
                        showSecretLockOverlay();
                        return;
                    }
                    if (!hasPendingChanges && !contentArea.getText().equals(refreshed.content())) {
                        isPopulatingEditor = true;
                        try {
                            contentArea.setText(refreshed.content());
                        } finally {
                            isPopulatingEditor = false;
                        }
                    }
                    if (previewToggleBtn.isSelected()) {
                        markdownPreviewScroll.setContent(MarkdownPreviewRenderer.render(refreshed.content()));
                    }
                    rebuildTagChips(refreshed.tags(), refreshed.id(), refreshed.trashed());
                    updateLockButtonVisibility(refreshed);
                } else {
                    clearEditorForNewNote();
                }
            }
        })));

        subscriptions.add(eventBus.subscribe(NoteDeletedEvent.class, event -> Platform.runLater(() -> {
            if (selectedNoteId != null && selectedNoteId.equals(event.noteId())) {
                clearEditorForNewNote();
            }
            refreshList(false);
        })));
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
            selectedNoteTrashed = note.trashed();
            selectedNoteLocked = isLocked(note);

            if (selectedNoteLocked) {
                titleField.clear();
                contentArea.clear();
                tagsContainer.getChildren().clear();
                updateLockButtonVisibility(null);
                showSecretLockOverlay();
                return;
            }

            hideSecretLockOverlay();
            titleField.setEditable(!note.trashed());
            contentArea.setEditable(!note.trashed());
            titleField.setText(note.title());
            contentArea.setText(note.content());
            if (previewToggleBtn.isSelected()) {
                markdownPreviewScroll.setContent(MarkdownPreviewRenderer.render(note.content()));
            }
            rebuildTagChips(note.tags(), note.id(), note.trashed());
            updateLockButtonVisibility(note);
            statusLabel.setText(note.trashed()
                    ? "Çöp kutusunda (salt okunur)"
                    : "Son güncelleme: " + note.updatedAt().format(TIME_FORMATTER));
        } finally {
            isPopulatingEditor = false;
        }
    }

    private void clearEditorForNewNote() {
        isPopulatingEditor = true;
        try {
            hideSecretLockOverlay();
            notesListView.getSelectionModel().clearSelection();
            selectedNoteId = null;
            selectedNoteTrashed = false;
            selectedNoteLocked = false;
            titleField.setEditable(true);
            contentArea.setEditable(true);
            draftTags.clear();
            titleField.clear();
            contentArea.clear();
            tagsContainer.getChildren().clear();
            if (previewToggleBtn != null && previewToggleBtn.isSelected()) {
                markdownPreviewScroll.setContent(MarkdownPreviewRenderer.render(""));
            }
            updateLockButtonVisibility(null);
            statusLabel.setText("Yeni not");
        } finally {
            isPopulatingEditor = false;
        }
    }

    private void rebuildTagChips(Collection<String> tags, UUID noteId, boolean readOnly) {
        tagsContainer.getChildren().clear();
        for (String tag : tags) {
            HBox chip = new HBox(4);
            chip.getStyleClass().add("tag-chip");
            chip.setAlignment(Pos.CENTER_LEFT);

            Label lbl = new Label("#" + tag);
            lbl.getStyleClass().add("tag-chip-label");
            lbl.setOnMouseClicked(e -> searchField.setText("#" + tag));
            chip.getChildren().add(lbl);

            if (!readOnly) {
                Button removeBtn = new Button("×");
                removeBtn.getStyleClass().add("tag-chip-remove");
                removeBtn.setOnAction(e -> {
                    if (noteId != null) {
                        flushPendingAutosave();
                        noteService.removeTag(noteId, tag);
                    } else {
                        draftTags.remove(tag);
                        rebuildTagChips(draftTags, null, false);
                    }
                });
                chip.getChildren().add(removeBtn);
            }

            tagsContainer.getChildren().add(chip);
        }
    }

    private void populateCardContextMenu(ContextMenu menu, NoteView note) {
        menu.getItems().clear();

        if (note.trashed()) {
            MenuItem restoreItem = new MenuItem("Geri Yükle");
            restoreItem.setOnAction(e -> {
                flushPendingAutosave();
                noteService.restore(note.id());
            });
            menu.getItems().add(restoreItem);
            return;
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

        Menu colorMenu = new Menu("Renk");
        for (ColorOption option : NOTE_COLOR_OPTIONS) {
            boolean isCurrent = option.code().equalsIgnoreCase(note.colorName());
            MenuItem colorItem = new MenuItem((isCurrent ? "✓ " : "   ") + option.label());
            colorItem.setOnAction(e -> {
                flushPendingAutosave();
                noteService.setColor(note.id(), option.code());
            });
            colorMenu.getItems().add(colorItem);
        }

        MenuItem exportItem = new MenuItem("Dışa Aktar (.md)");
        exportItem.setOnAction(e -> {
            flushPendingAutosave();
            noteService.findById(note.id()).ifPresent(this::exportNoteAsMarkdown);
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

        menu.getItems().addAll(pinItem, colorMenu, exportItem, archiveItem, new SeparatorMenuItem(), trashItem);
    }

    private NoteView findNoteInList(UUID id) {
        return notesListView.getItems().stream()
                .filter(item -> item.id().equals(id))
                .findFirst()
                .orElse(null);
    }

    private void setupListCellFactory() {
        notesListView.setCellFactory(listView -> new NoteCardListCell(listView));
    }

    private record ColorOption(String code, String label) {
    }

    private final class NoteCardListCell extends ListCell<NoteView> {

        private final VBox card = new VBox(4);
        private final Label titleLbl = new Label();
        private final Label pinBadge = new Label("SABİT");
        private final Button moreBtn = new Button("⋮");
        private final Label previewLbl = new Label();
        private final Label tagsLbl = new Label();
        private final ContextMenu cardMenu = new ContextMenu();
        private final PauseTransition menuHideTimer = new PauseTransition(Duration.millis(220));
        private final AtomicBoolean menuHoverHooked = new AtomicBoolean(false);

        private String appliedColorClass = null;

        private NoteCardListCell(ListView<NoteView> listView) {
            card.getStyleClass().add("note-card");
            card.prefWidthProperty().bind(listView.widthProperty().subtract(16));
            card.maxWidthProperty().bind(listView.widthProperty().subtract(16));

            titleLbl.getStyleClass().add("note-card-title");
            titleLbl.setMinWidth(0);
            titleLbl.setMaxWidth(Double.MAX_VALUE);
            titleLbl.setTextOverrun(OverrunStyle.ELLIPSIS);
            HBox.setHgrow(titleLbl, Priority.ALWAYS);

            pinBadge.getStyleClass().add("note-pin-badge");
            pinBadge.setMinWidth(Region.USE_PREF_SIZE);

            moreBtn.getStyleClass().add("note-card-more-btn");
            moreBtn.setMinWidth(Region.USE_PREF_SIZE);
            moreBtn.setVisible(false);

            HBox topRow = new HBox(6, titleLbl, pinBadge, moreBtn);
            topRow.setAlignment(Pos.CENTER_LEFT);

            previewLbl.getStyleClass().add("note-card-preview");
            previewLbl.setMinWidth(0);
            previewLbl.setMaxWidth(Double.MAX_VALUE);
            previewLbl.setTextOverrun(OverrunStyle.ELLIPSIS);

            tagsLbl.getStyleClass().add("note-card-meta");
            tagsLbl.setMinWidth(0);
            tagsLbl.setMaxWidth(Double.MAX_VALUE);
            tagsLbl.setTextOverrun(OverrunStyle.ELLIPSIS);

            card.getChildren().addAll(topRow, previewLbl, tagsLbl);
            cardMenu.getStyleClass().add("note-card-menu");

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
                        if (menuHoverHooked.compareAndSet(false, true)) {
                            menuRoot.hoverProperty().addListener((obs, wasOver, isOver) -> {
                                if (isOver) {
                                    menuHideTimer.stop();
                                } else if (!moreBtn.isHover()) {
                                    menuHideTimer.playFromStart();
                                }
                            });
                        }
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
                    if (!cardMenu.isShowing() && getItem() != null) {
                        populateCardContextMenu(cardMenu, getItem());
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
                } else if (getItem() != null) {
                    populateCardContextMenu(cardMenu, getItem());
                    cardMenu.show(moreBtn, Side.BOTTOM, 0, 0);
                }
            });

            card.hoverProperty().addListener((obs, wasHovered, isHovered) ->
                    moreBtn.setVisible(isHovered || cardMenu.isShowing())
            );
        }

        @Override
        protected void updateItem(NoteView note, boolean empty) {
            super.updateItem(note, empty);
            if (empty || note == null) {
                cardMenu.hide();
                menuHideTimer.stop();
                setGraphic(null);
                setText(null);
                return;
            }

            String nextColorClass = "note-card-" + note.colorName().toLowerCase(Locale.ROOT);
            if (!nextColorClass.equals(appliedColorClass)) {
                if (appliedColorClass != null) {
                    card.getStyleClass().remove(appliedColorClass);
                }
                card.getStyleClass().add(nextColorClass);
                appliedColorClass = nextColorClass;
            }

            String baseTitle = note.title().isBlank() ? "Başlıksız Not" : note.title();
            titleLbl.setText(note.secret() ? "🔒 " + baseTitle : baseTitle);
            pinBadge.setVisible(note.pinned());
            pinBadge.setManaged(note.pinned());

            if (isLocked(note)) {
                previewLbl.setText("Gizli not içeriği kilitli");
            } else {
                String singleLinePreview = note.content().replace("\n", " ").trim();
                previewLbl.setText(singleLinePreview.isEmpty() ? "(Boş içerik)" : singleLinePreview);
            }

            if (note.tags().isEmpty()) {
                tagsLbl.setVisible(false);
                tagsLbl.setManaged(false);
            } else {
                String tagsText = note.tags().stream()
                        .limit(4)
                        .map(t -> "#" + t)
                        .collect(Collectors.joining(" "));
                tagsLbl.setText(tagsText);
                tagsLbl.setVisible(true);
                tagsLbl.setManaged(true);
            }

            moreBtn.setVisible(card.isHover() || cardMenu.isShowing());
            setText(null);
            setGraphic(card);
        }
    }
}
