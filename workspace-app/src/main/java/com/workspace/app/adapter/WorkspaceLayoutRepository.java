package com.workspace.app.adapter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.workspace.app.layout.WidgetDefinition;
import com.workspace.app.layout.WorkspaceLayoutStore;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

public class WorkspaceLayoutRepository implements WorkspaceLayoutStore {

    private static final Logger LOGGER = Logger.getLogger(WorkspaceLayoutRepository.class.getName());

    public static final String WORKSPACE_1 = "1. Çalışma Alanım";
    public static final String WORKSPACE_2 = "2. Çalışma Alanım";

    private final Path layoutFilePath;
    private final ObjectMapper mapper;
    private final AtomicJsonWriter atomicWriter;
    private final FileBackupSupport backupSupport;
    private LayoutState cachedState;

    public WorkspaceLayoutRepository() {
        this(defaultStoragePath(), Clock.systemDefaultZone());
    }

    public WorkspaceLayoutRepository(Path layoutFilePath) {
        this(layoutFilePath, Clock.systemDefaultZone());
    }

    public WorkspaceLayoutRepository(Path layoutFilePath, Clock clock) {
        this.layoutFilePath = Objects.requireNonNull(layoutFilePath, "layoutFilePath null olamaz.");
        Objects.requireNonNull(clock, "Clock null olamaz.");
        this.mapper = JsonMapperFactory.create();
        this.atomicWriter = new AtomicJsonWriter(mapper);
        this.backupSupport = new FileBackupSupport(clock);
    }

    public static Path defaultStoragePath() {
        return Path.of(System.getProperty("user.home"), ".personal-workspace", "layouts.json");
    }

    public LayoutState load() {
        if (Files.exists(layoutFilePath)) {
            try {
                LayoutState state = mapper.readValue(layoutFilePath.toFile(), LayoutState.class);
                if (state != null && state.workspaces() != null && !state.workspaces().isEmpty()) {
                    cachedState = state;
                    return state;
                }
            } catch (Exception ex) {
                LOGGER.log(Level.WARNING, "Yerleşim dosyası okunamadı veya bozuk, yedekleniyor: " + layoutFilePath, ex);
                backupSupport.backupCorruptedMove(layoutFilePath, ex);
            }
        }
        LayoutState defaults = defaultState();
        save(defaults);
        return defaults;
    }

    public void save(LayoutState state) {
        Objects.requireNonNull(state, "LayoutState null olamaz.");
        atomicWriter.write(state, layoutFilePath);
        cachedState = state;
    }

    @Override
    public String activeWorkspace() {
        LayoutState state = ensureLoaded();
        if (state.activeWorkspace() != null && state.workspaces().containsKey(state.activeWorkspace())) {
            return state.activeWorkspace();
        }
        return state.workspaces().keySet().iterator().next();
    }

    @Override
    public List<String> workspaceNames() {
        return List.copyOf(ensureLoaded().workspaces().keySet());
    }

    @Override
    public List<String> widgetsFor(String workspaceName) {
        LayoutState state = ensureLoaded();
        List<String> list = state.workspaces().get(workspaceName);
        return list == null ? List.of() : List.copyOf(list);
    }

    @Override
    public void selectWorkspace(String workspaceName) {
        Objects.requireNonNull(workspaceName, "workspaceName null olamaz.");
        LayoutState state = ensureLoaded();
        if (!state.workspaces().containsKey(workspaceName)) {
            return;
        }
        save(new LayoutState(workspaceName, new LinkedHashMap<>(state.workspaces())));
    }

    @Override
    public void setWidgets(String workspaceName, List<String> widgetIds) {
        Objects.requireNonNull(workspaceName, "workspaceName null olamaz.");
        Objects.requireNonNull(widgetIds, "widgetIds null olamaz.");
        LayoutState state = ensureLoaded();
        Map<String, List<String>> updated = new LinkedHashMap<>(state.workspaces());
        updated.put(workspaceName, new ArrayList<>(widgetIds));
        save(new LayoutState(state.activeWorkspace(), updated));
    }

    private LayoutState ensureLoaded() {
        if (cachedState == null) {
            return load();
        }
        return cachedState;
    }

    public static LayoutState defaultState() {
        Map<String, List<String>> profiles = new LinkedHashMap<>();
        profiles.put(WORKSPACE_1, new ArrayList<>(List.of(
                WidgetDefinition.OVERVIEW.id(),
                WidgetDefinition.QUICK_NOTES.id(),
                WidgetDefinition.TASKS.id(),
                WidgetDefinition.CALCULATOR.id()
        )));
        profiles.put(WORKSPACE_2, new ArrayList<>(List.of(
                WidgetDefinition.TASKS.id(),
                WidgetDefinition.QUICK_NOTES.id(),
                WidgetDefinition.OVERVIEW.id()
        )));
        return new LayoutState(WORKSPACE_1, profiles);
    }

    public record LayoutState(
            String activeWorkspace,
            Map<String, List<String>> workspaces
    ) {
    }
}
