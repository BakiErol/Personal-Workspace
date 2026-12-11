package com.workspace.core.calculator.event;

import com.workspace.core.common.event.DomainEvent;

import java.time.LocalDateTime;
import java.util.Objects;

public record CalculationHistoryClearedEvent(
        LocalDateTime occurredAt
) implements DomainEvent {
    public CalculationHistoryClearedEvent {
        Objects.requireNonNull(occurredAt, "occurredAt null olamaz.");
    }
}
