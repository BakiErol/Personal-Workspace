package com.workspace.core.calculator.service;

import com.workspace.core.calculator.domain.CalculatorEngine;
import com.workspace.core.calculator.dto.CalculationRequest;
import com.workspace.core.calculator.dto.CalculationResult;
import com.workspace.core.calculator.event.CalculationHistoryClearedEvent;
import com.workspace.core.calculator.event.CalculationPerformedEvent;
import com.workspace.core.calculator.port.CalculationHistoryRepository;
import com.workspace.core.common.event.EventBus;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

public class CalculatorService {

    private final CalculatorEngine engine;
    private final CalculationHistoryRepository repository;
    private final EventBus eventBus;
    private final Clock clock;

    public CalculatorService(
            CalculatorEngine engine,
            CalculationHistoryRepository repository,
            EventBus eventBus,
            Clock clock
    ) {
        this.engine = Objects.requireNonNull(engine, "CalculatorEngine null olamaz.");
        this.repository = Objects.requireNonNull(repository, "Repository null olamaz.");
        this.eventBus = Objects.requireNonNull(eventBus, "EventBus null olamaz.");
        this.clock = Objects.requireNonNull(clock, "Clock null olamaz.");
    }

    public CalculatorService(
            CalculatorEngine engine,
            CalculationHistoryRepository repository,
            EventBus eventBus
    ) {
        this(engine, repository, eventBus, Clock.systemDefaultZone());
    }

    public static CalculatorService createDefault(
            CalculationHistoryRepository repository,
            EventBus eventBus,
            Clock clock
    ) {
        return new CalculatorService(
                CalculatorEngine.withDefaultOperators(),
                repository,
                eventBus,
                clock
        );
    }

    public CalculationResult calculate(CalculationRequest request) {
        Objects.requireNonNull(request, "CalculationRequest null olamaz.");

        BigDecimal evaluated = engine.evaluate(
                request.leftOperand(),
                request.operatorSymbol(),
                request.rightOperand()
        );

        String expression = formatNumber(request.leftOperand())
                + " " + request.operatorSymbol()
                + " " + formatNumber(request.rightOperand());

        LocalDateTime now = LocalDateTime.now(clock);
        CalculationResult result = new CalculationResult(expression, evaluated, now);

        repository.save(result);
        eventBus.publish(new CalculationPerformedEvent(result, now));

        return result;
    }

    public List<CalculationResult> getRecentHistory(int limit) {
        if (limit <= 0) {
            throw new IllegalArgumentException("Limit 0'dan büyük olmalıdır.");
        }
        return repository.findRecent(limit);
    }

    public void clearHistory() {
        repository.clear();
        eventBus.publish(new CalculationHistoryClearedEvent(LocalDateTime.now(clock)));
    }

    private String formatNumber(BigDecimal number) {
        return number.stripTrailingZeros().toPlainString();
    }
}
