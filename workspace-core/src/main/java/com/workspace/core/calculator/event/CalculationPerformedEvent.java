package com.workspace.core.calculator.event;

import com.workspace.core.calculator.dto.CalculationResult;
import com.workspace.core.common.event.DomainEvent;
import java.time.LocalDateTime;
import java.util.Objects;

public record CalculationPerformedEvent(
        CalculationResult result,
        LocalDateTime occurredAt
) implements DomainEvent {
    public CalculationPerformedEvent {
        Objects.requireNonNull(result, "CalculationResult null olamaz.");
        Objects.requireNonNull(occurredAt, "occurredAt null olamaz.");
    }
}
