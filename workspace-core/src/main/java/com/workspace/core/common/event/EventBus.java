package com.workspace.core.common.event;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

public class EventBus {

    private static final Logger LOGGER = Logger.getLogger(EventBus.class.getName());

    /**
     * Her event tipi için kayıtlı sarmalayıcı dinleyicilerin listesi.
     * Sarmalayıcı (ListenerEntry), orijinal Consumer'ı ve unsubscribe için kimlik referansını saklar.
     */
    private final Map<Class<? extends DomainEvent>, List<ListenerEntry<DomainEvent>>> listeners =
            new ConcurrentHashMap<>();

    /**
     * Verilen event tipine dinleyici ekler ve aboneliği iptal etmek için
     * bir {@link Subscription} token'ı döndürür.
     *
     * <p>Dönen token'ın {@code cancel()} (ya da try-with-resources ile {@code close()}) metodu
     * çağrıldığında dinleyici listeden güvenle çıkarılır; profil değişimlerinde widget
     * dinleyicilerinin bellekte kalması (sızıntı) önlenir.
     */
    public <T extends DomainEvent> Subscription subscribe(Class<T> eventType, Consumer<T> listener) {
        Objects.requireNonNull(eventType, "Event tipi null olamaz.");
        Objects.requireNonNull(listener, "Dinleyici (listener) null olamaz.");

        @SuppressWarnings("unchecked")
        ListenerEntry<DomainEvent> entry = new ListenerEntry<>(
                event -> listener.accept(eventType.cast(event))
        );

        listeners.computeIfAbsent(eventType, key -> new CopyOnWriteArrayList<>()).add(entry);

        return new Subscription() {
            private volatile boolean cancelled = false;

            @Override
            public void cancel() {
                if (!cancelled) {
                    cancelled = true;
                    List<ListenerEntry<DomainEvent>> list = listeners.get(eventType);
                    if (list != null) {
                        list.remove(entry);
                    }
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

    /** Dinleyiciyi ve unsubscribe için referansını bir arada tutan değer nesnesi. */
    private record ListenerEntry<E>(Consumer<E> consumer) {}
}
