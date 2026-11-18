package com.workspace.core.common.event;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

public class EventBus {

    private final Map<Class<? extends DomainEvent>, List<Consumer<DomainEvent>>> listeners = new HashMap<>();

    public <T extends DomainEvent> void subscribe(Class<T> eventType, Consumer<T> listener) {
        Objects.requireNonNull(eventType, "Event tipi null olamaz.");
        Objects.requireNonNull(listener, "Dinleyici (listener) null olamaz.");

        listeners
                .computeIfAbsent(eventType, key -> new ArrayList<>())
                .add(event -> listener.accept(eventType.cast(event)));
    }

    public void publish(DomainEvent event) {
        Objects.requireNonNull(event, "Yayınlanacak event null olamaz.");

        List<Consumer<DomainEvent>> eventListeners = listeners.get(event.getClass());
        if (eventListeners != null) {
            for (Consumer<DomainEvent> listener : List.copyOf(eventListeners)) {
                listener.accept(event);
            }
        }
    }
}