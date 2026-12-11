package com.workspace.app.layout;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Sistemde tanımlı widget'ların kimliği, başlığı, yayılımı ve yer tutucu durumunu belirler.
 */
public record WidgetDefinition(
        String id,
        String title,
        WidgetSpan defaultSpan,
        boolean isPlaceholder,
        String placeholderMessage
) {

    public static final WidgetDefinition OVERVIEW = new WidgetDefinition(
            "OVERVIEW", "Genel Bakış", WidgetSpan.WIDE, false, null
    );

    public static final WidgetDefinition QUICK_NOTES = new WidgetDefinition(
            "QUICK_NOTES", "Hızlı Notlar", WidgetSpan.SINGLE, false, null
    );

    public static final WidgetDefinition TASKS = new WidgetDefinition(
            "TASKS", "Görevler", WidgetSpan.SINGLE, false, null
    );

    public static final WidgetDefinition CALCULATOR = new WidgetDefinition(
            "CALCULATOR", "Hesap Makinesi", WidgetSpan.SINGLE, false, null
    );

    // Henüz servisi olmayan modüller için "Yakında" yer tutucuları
    public static final WidgetDefinition ANALYTICS = new WidgetDefinition(
            "ANALYTICS", "Analiz", WidgetSpan.WIDE, true, "Yakında"
    );

    public static final WidgetDefinition MUSIC = new WidgetDefinition(
            "MUSIC", "Müzik", WidgetSpan.SINGLE, true, "Yakında"
    );

    public static final WidgetDefinition AI = new WidgetDefinition(
            "AI", "Yapay Zeka Asistanı", WidgetSpan.WIDE, true, "Yakında"
    );

    private static final Map<String, WidgetDefinition> REGISTRY;

    static {
        Map<String, WidgetDefinition> map = new LinkedHashMap<>();
        map.put(OVERVIEW.id(), OVERVIEW);
        map.put(QUICK_NOTES.id(), QUICK_NOTES);
        map.put(TASKS.id(), TASKS);
        map.put(CALCULATOR.id(), CALCULATOR);
        map.put(ANALYTICS.id(), ANALYTICS);
        map.put(MUSIC.id(), MUSIC);
        map.put(AI.id(), AI);
        REGISTRY = Collections.unmodifiableMap(map);
    }

    public static Optional<WidgetDefinition> findById(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(REGISTRY.get(id.trim().toUpperCase(Locale.ROOT)));
    }

    public static Map<String, WidgetDefinition> all() {
        return REGISTRY;
    }
}
