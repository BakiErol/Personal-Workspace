package com.workspace.app.ui;

import com.workspace.core.common.event.EventBus;
import com.workspace.core.common.event.Subscription;
import com.workspace.core.tasks.dto.TaskItemView;
import com.workspace.core.tasks.event.TasksChangedEvent;
import com.workspace.core.tasks.service.TaskService;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.OverrunStyle;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class TasksController {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final List<PriorityOption> PRIORITY_OPTIONS = List.of(
            new PriorityOption("HIGH", "Yüksek"),
            new PriorityOption("MEDIUM", "Orta"),
            new PriorityOption("LOW", "Düşük")
    );

    private final TaskService taskService;
    private final EventBus eventBus;
    private final Clock clock;
    private final List<Subscription> subscriptions = new ArrayList<>();

    @FXML private Label summaryLabel;
    @FXML private ToggleButton filterAllBtn;
    @FXML private ToggleButton filterPendingBtn;
    @FXML private ToggleButton filterCompletedBtn;
    @FXML private Button clearCompletedBtn;
    @FXML private TextField taskInputField;
    @FXML private ComboBox<String> priorityComboBox;
    @FXML private DatePicker dueDatePicker;
    @FXML private ListView<TaskItemView> tasksListView;
    @FXML private Label emptyStateLabel;

    public TasksController(TaskService taskService, EventBus eventBus, Clock clock) {
        this.taskService = Objects.requireNonNull(taskService, "TaskService null olamaz.");
        this.eventBus = Objects.requireNonNull(eventBus, "EventBus null olamaz.");
        this.clock = Objects.requireNonNull(clock, "Clock null olamaz.");
    }

    @FXML
    public void initialize() {
        priorityComboBox.getItems().setAll("Yüksek", "Orta", "Düşük");
        priorityComboBox.getSelectionModel().select("Orta");

        tasksListView.setCellFactory(listView -> new TaskCardListCell(listView));

        subscriptions.add(eventBus.subscribe(TasksChangedEvent.class, event ->
                Platform.runLater(() -> renderTasks(event.tasks()))
        ));

        renderTasks(taskService.listTasks());
    }

    public void dispose() {
        for (Subscription subscription : subscriptions) {
            subscription.cancel();
        }
        subscriptions.clear();
    }

    public void focusNewTaskInput() {
        if (taskInputField != null) {
            taskInputField.requestFocus();
        }
    }

    public void handleKeyPressed(KeyEvent event) {
        if (event.isControlDown() && !event.isAltDown() && event.getCode() == KeyCode.N) {
            focusNewTaskInput();
            event.consume();
        } else if (event.getCode() == KeyCode.ESCAPE && taskInputField.isFocused()) {
            taskInputField.clear();
            dueDatePicker.setValue(null);
            tasksListView.requestFocus();
            event.consume();
        }
    }

    @FXML
    private void onAddTaskClick() {
        String text = taskInputField.getText();
        if (text == null || text.isBlank()) {
            return;
        }
        String priority = priorityComboBox.getValue() != null ? priorityComboBox.getValue() : "Orta";
        LocalDate dueDate = dueDatePicker.getValue();
        taskService.addTask(text, priority, dueDate);
        taskInputField.clear();
        dueDatePicker.setValue(null);
        taskInputField.requestFocus();
    }

    @FXML
    private void onFilterChanged() {
        renderTasks(taskService.listTasks());
    }

    @FXML
    private void onClearCompletedClick() {
        taskService.clearCompleted();
    }

    private void renderTasks(List<TaskItemView> allTasks) {
        long pendingCount = allTasks.stream().filter(t -> !t.completed()).count();
        long completedCount = allTasks.size() - pendingCount;

        summaryLabel.setText(pendingCount + " bekleyen • " + completedCount + " tamamlanan");
        clearCompletedBtn.setDisable(completedCount == 0);

        List<TaskItemView> filtered;
        if (filterPendingBtn.isSelected()) {
            filtered = allTasks.stream().filter(t -> !t.completed()).toList();
        } else if (filterCompletedBtn.isSelected()) {
            filtered = allTasks.stream().filter(TaskItemView::completed).toList();
        } else {
            filtered = allTasks;
        }

        tasksListView.getItems().setAll(filtered);
        boolean isEmpty = filtered.isEmpty();
        emptyStateLabel.setVisible(isEmpty);
        emptyStateLabel.setManaged(isEmpty);
    }

    private void openRenameDialog(TaskItemView task) {
        TextInputDialog dialog = new TextInputDialog(task.text());
        dialog.setTitle("Görevi Düzenle");
        dialog.setHeaderText(null);
        dialog.setContentText("Görev metni:");
        dialog.showAndWait().ifPresent(updated -> {
            if (!updated.isBlank()) {
                taskService.updateTask(task.id(), updated);
            }
        });
    }

    private String priorityLabel(String priorityCode) {
        return switch (priorityCode.toUpperCase(Locale.ROOT)) {
            case "HIGH" -> "Yüksek";
            case "LOW" -> "Düşük";
            default -> "Orta";
        };
    }

    private record PriorityOption(String code, String label) {
    }

    private final class TaskCardListCell extends ListCell<TaskItemView> {

        private final HBox row = new HBox(10);
        private final CheckBox checkBox = new CheckBox();
        private final Label textLbl = new Label();
        private final Label priorityBadge = new Label();
        private final Label dueBadge = new Label();
        private final Button moreBtn = new Button("⋮");
        private final ContextMenu menu = new ContextMenu();
        private boolean updatingCell = false;

        private TaskCardListCell(ListView<TaskItemView> listView) {
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("task-card");
            row.prefWidthProperty().bind(listView.widthProperty().subtract(8));
            row.maxWidthProperty().bind(listView.widthProperty().subtract(8));

            checkBox.getStyleClass().add("task-checkbox");
            checkBox.setOnAction(e -> {
                if (!updatingCell && getItem() != null) {
                    taskService.toggleTask(getItem().id());
                }
            });

            textLbl.getStyleClass().add("task-card-text");
            textLbl.setMinWidth(0);
            textLbl.setMaxWidth(Double.MAX_VALUE);
            textLbl.setTextOverrun(OverrunStyle.ELLIPSIS);
            HBox.setHgrow(textLbl, Priority.ALWAYS);

            priorityBadge.getStyleClass().add("task-priority-badge");
            priorityBadge.setMinWidth(Region.USE_PREF_SIZE);

            dueBadge.getStyleClass().add("task-due-badge");
            dueBadge.setMinWidth(Region.USE_PREF_SIZE);

            moreBtn.getStyleClass().add("note-card-more-btn");
            moreBtn.setMinWidth(Region.USE_PREF_SIZE);

            menu.getStyleClass().add("note-card-menu");
            menu.setOnShown(e -> {
                if (menu.getScene() != null) {
                    menu.getScene().setFill(Color.TRANSPARENT);
                    if (menu.getScene().getRoot() != null
                            && !menu.getScene().getRoot().getStyleClass().contains("popup-transparent-root")) {
                        menu.getScene().getRoot().getStyleClass().add("popup-transparent-root");
                    }
                }
            });

            moreBtn.setOnAction(e -> {
                e.consume();
                if (menu.isShowing()) {
                    menu.hide();
                } else if (getItem() != null) {
                    populateMenu(getItem());
                    menu.show(moreBtn, Side.BOTTOM, 0, 0);
                }
            });

            row.getChildren().addAll(checkBox, textLbl, priorityBadge, dueBadge, moreBtn);
        }

        private void populateMenu(TaskItemView task) {
            menu.getItems().clear();

            MenuItem renameItem = new MenuItem("Yeniden Adlandır");
            renameItem.setOnAction(e -> openRenameDialog(task));

            Menu priorityMenu = new Menu("Öncelik");
            for (PriorityOption option : PRIORITY_OPTIONS) {
                boolean current = option.code().equalsIgnoreCase(task.priority());
                MenuItem item = new MenuItem((current ? "✓ " : "   ") + option.label());
                item.setOnAction(e -> taskService.changePriority(task.id(), option.code()));
                priorityMenu.getItems().add(item);
            }

            MenuItem clearDueItem = new MenuItem("Son Tarihi Kaldır");
            clearDueItem.setDisable(task.dueDate() == null);
            clearDueItem.setOnAction(e -> taskService.changeDueDate(task.id(), null));

            MenuItem deleteItem = new MenuItem("Sil");
            deleteItem.setOnAction(e -> taskService.deleteTask(task.id()));

            menu.getItems().addAll(renameItem, priorityMenu, clearDueItem, new SeparatorMenuItem(), deleteItem);
        }

        @Override
        protected void updateItem(TaskItemView task, boolean empty) {
            super.updateItem(task, empty);
            if (empty || task == null) {
                menu.hide();
                setGraphic(null);
                setText(null);
                return;
            }

            updatingCell = true;
            try {
                checkBox.setSelected(task.completed());
            } finally {
                updatingCell = false;
            }

            textLbl.setText(task.text());
            textLbl.getStyleClass().remove("task-card-text-done");
            row.getStyleClass().remove("task-card-done");
            if (task.completed()) {
                textLbl.getStyleClass().add("task-card-text-done");
                row.getStyleClass().add("task-card-done");
            }

            priorityBadge.setText(priorityLabel(task.priority()));
            priorityBadge.getStyleClass().removeAll("priority-high", "priority-medium", "priority-low");
            priorityBadge.getStyleClass().add("priority-" + task.priority().toLowerCase(Locale.ROOT));

            if (task.dueDate() != null) {
                dueBadge.setText(task.dueDate().format(DATE_FORMATTER));
                dueBadge.setVisible(true);
                dueBadge.setManaged(true);
                dueBadge.getStyleClass().remove("task-due-overdue");
                if (!task.completed() && task.dueDate().isBefore(LocalDate.now(clock))) {
                    dueBadge.getStyleClass().add("task-due-overdue");
                }
            } else {
                dueBadge.setVisible(false);
                dueBadge.setManaged(false);
            }

            setText(null);
            setGraphic(row);
        }
    }
}
