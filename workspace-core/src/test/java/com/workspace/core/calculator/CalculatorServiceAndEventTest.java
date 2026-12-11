package com.workspace.core.calculator;

import com.workspace.core.calculator.domain.CalculatorEngine;
import com.workspace.core.calculator.dto.CalculationRequest;
import com.workspace.core.calculator.dto.CalculationResult;
import com.workspace.core.calculator.event.CalculationHistoryClearedEvent;
import com.workspace.core.calculator.event.CalculationPerformedEvent;
import com.workspace.core.calculator.port.CalculationHistoryRepository;
import com.workspace.core.calculator.service.CalculatorService;
import com.workspace.core.common.event.EventBus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class CalculatorServiceAndEventTest {

    private static final ZoneId ZONE = ZoneId.of("Europe/Istanbul");
    private static final Instant FIXED_INSTANT = Instant.parse("2026-11-20T08:00:00Z");

    private EventBus eventBus;
    private CalculatorService service;

    @BeforeEach
    void setup() {
        eventBus = new EventBus();
        Clock fixedClock = Clock.fixed(FIXED_INSTANT, ZONE);

        CalculationHistoryRepository fakeRepo = new CalculationHistoryRepository() {
            private final List<CalculationResult> items = new ArrayList<>();

            @Override
            public void save(CalculationResult result) {
                items.add(result);
            }

            @Override
            public List<CalculationResult> findRecent(int limit) {
                int from = Math.max(0, items.size() - limit);
                List<CalculationResult> sub = new ArrayList<>(items.subList(from, items.size()));
                Collections.reverse(sub);
                return sub;
            }

            @Override
            public void clear() {
                items.clear();
            }
        };

        service = new CalculatorService(CalculatorEngine.withDefaultOperators(), fakeRepo, eventBus, fixedClock);
    }

    @Test
    void shouldCalculateSaveToHistoryAndPublishEventWithInjectedClock() {
        AtomicReference<CalculationPerformedEvent> receivedEvent = new AtomicReference<>();
        eventBus.subscribe(CalculationPerformedEvent.class, receivedEvent::set);

        CalculationResult result = service.calculate(
                new CalculationRequest(new BigDecimal("12"), "*", new BigDecimal("5"))
        );

        LocalDateTime expectedTimestamp = LocalDateTime.ofInstant(FIXED_INSTANT, ZONE);
        assertEquals(new BigDecimal("60"), result.result());
        assertEquals("12 * 5", result.formattedExpression());
        assertEquals(expectedTimestamp, result.timestamp());
        assertEquals(1, service.getRecentHistory(10).size());
        assertNotNull(receivedEvent.get());
        assertEquals(result, receivedEvent.get().result());
        assertEquals(expectedTimestamp, receivedEvent.get().occurredAt());
    }

    @Test
    void shouldReturnHistoryInReverseChronologicalOrderAndPublishClearedEvent() {
        AtomicReference<CalculationHistoryClearedEvent> clearedEvent = new AtomicReference<>();
        eventBus.subscribe(CalculationHistoryClearedEvent.class, clearedEvent::set);

        service.calculate(new CalculationRequest(BigDecimal.ONE, "+", BigDecimal.ONE));
        service.calculate(new CalculationRequest(BigDecimal.TEN, "-", BigDecimal.ONE));

        List<CalculationResult> history = service.getRecentHistory(5);
        assertEquals(2, history.size());
        assertEquals("10 - 1", history.get(0).formattedExpression());
        assertEquals("1 + 1", history.get(1).formattedExpression());

        service.clearHistory();
        assertTrue(service.getRecentHistory(5).isEmpty());
        assertNotNull(clearedEvent.get());
        assertEquals(LocalDateTime.ofInstant(FIXED_INSTANT, ZONE), clearedEvent.get().occurredAt());
    }
}
