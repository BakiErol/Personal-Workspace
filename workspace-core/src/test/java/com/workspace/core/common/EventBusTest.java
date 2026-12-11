package com.workspace.core.common;

import com.workspace.core.common.event.DomainEvent;
import com.workspace.core.common.event.EventBus;
import com.workspace.core.common.event.Subscription;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EventBusTest {

    private static final LocalDateTime FIXED_TIME = LocalDateTime.of(2026, 12, 11, 10, 0);

    private record SampleEvent(String payload, LocalDateTime occurredAt) implements DomainEvent {
    }

    private record OtherEvent(LocalDateTime occurredAt) implements DomainEvent {
    }

    @Test
    void shouldNotifyAllSubscribersOfMatchingEventType() {
        EventBus bus = new EventBus();
        List<String> received = new ArrayList<>();

        bus.subscribe(SampleEvent.class, e -> received.add("L1:" + e.payload()));
        bus.subscribe(SampleEvent.class, e -> received.add("L2:" + e.payload()));
        bus.subscribe(OtherEvent.class, e -> received.add("OTHER"));

        bus.publish(new SampleEvent("TEST", FIXED_TIME));

        assertEquals(List.of("L1:TEST", "L2:TEST"), received);
    }

    @Test
    void shouldIsolateFailingListenerAndContinueNotifyingOthers() {
        EventBus bus = new EventBus();
        List<String> executed = new ArrayList<>();

        bus.subscribe(SampleEvent.class, e -> {
            executed.add("first");
            throw new IllegalStateException("Dinleyici hatası");
        });
        bus.subscribe(SampleEvent.class, e -> executed.add("second"));

        assertDoesNotThrow(() -> bus.publish(new SampleEvent("DATA", FIXED_TIME)));
        assertEquals(List.of("first", "second"), executed);
    }

    @Test
    void shouldStopReceivingEventsAfterCancelAndBeIdempotent() {
        EventBus bus = new EventBus();
        List<String> received = new ArrayList<>();

        Subscription sub = bus.subscribe(SampleEvent.class, e -> received.add(e.payload()));
        bus.publish(new SampleEvent("ONCE", FIXED_TIME));

        sub.cancel();
        sub.cancel(); // İkinci çağrı güvenli olmalı
        bus.publish(new SampleEvent("AFTER", FIXED_TIME));

        assertEquals(List.of("ONCE"), received);
    }

    @Test
    void shouldUnsubscribeAutomaticallyWithTryWithResources() {
        EventBus bus = new EventBus();
        List<String> received = new ArrayList<>();

        try (Subscription ignored = bus.subscribe(SampleEvent.class, e -> received.add(e.payload()))) {
            bus.publish(new SampleEvent("INSIDE", FIXED_TIME));
        }

        bus.publish(new SampleEvent("OUTSIDE", FIXED_TIME));

        assertEquals(List.of("INSIDE"), received);
    }
}
