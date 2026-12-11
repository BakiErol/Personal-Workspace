package com.workspace.core.common.event;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

public class EventBus {

    private static final Logger LOGGER = Logger.getLogger(EventBus.class.getName());

    private final Map<Class<? extends DomainEvent>, List<ListenerEntry<DomainEvent>>> listeners =
            new ConcurrentHashMap<>();

    public <T extends DomainEvent> Subscription subscribe(Class<T> eventType, Consumer<T> listener) {
        Objects.requireNonNull(eventType, "Event tipi null olamaz.");
        Objects.requireNonNull(listener, "Dinleyici (listener) null olamaz.");

        ListenerEntry<DomainEvent> entry = new ListenerEntry<>(
                event -> listener.accept(eventType.cast(event))
        );

        listeners.computeIfAbsent(eventType, key -> new CopyOnWriteArrayList<>()).add(entry);

        AtomicBoolean cancelled = new AtomicBoolean(false);
        return () -> {
            if (cancelled.compareAndSet(false, true)) {
                List<ListenerEntry<DomainEvent>> list = listeners.get(eventType);
                if (list != null) {
                    list.remove(entry);
                }
            }
        };
    }

    public void publish(DomainEvent event) {
        Objects.requireNonNull(event, "Yayınlanacak event null olamaz.");

        List<ListenerEntry<DomainEvent>> eventListeners = listeners.get(event.getClass());
        if (eventListeners != null) {
            for (ListenerEntry<DomainEvent> entry : eventListeners) {
                try {
                    entry.consumer().accept(event);
                } catch (RuntimeException ex) {
                    LOGGER.log(Level.WARNING, "Dinleyici hatası yoksayıldı: " + ex.getMessage(), ex);
                }
            }
        }
    }

    private record ListenerEntry<E>(Consumer<E> consumer) {
    }
}
