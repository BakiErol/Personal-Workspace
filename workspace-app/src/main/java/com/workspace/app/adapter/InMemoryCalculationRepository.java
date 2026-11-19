package com.workspace.app.adapter;

import com.workspace.core.calculator.dto.CalculationResult;
import com.workspace.core.calculator.port.CalculationHistoryRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public class InMemoryCalculationRepository implements CalculationHistoryRepository {

    private final List<CalculationResult> storage = new ArrayList<>();

    @Override
    public void save(CalculationResult result) {
        Objects.requireNonNull(result, "Kaydedilecek sonuç null olamaz.");
        storage.add(result);
    }

    @Override
    public List<CalculationResult> findRecent(int limit) {
        if (limit <= 0) {
            return List.of();
        }
        int size = storage.size();
        int fromIndex = Math.max(0, size - limit);

        List<CalculationResult> recent = new ArrayList<>(storage.subList(fromIndex, size));
        Collections.reverse(recent);
        return List.copyOf(recent);
    }

    @Override
    public void clear() {
        storage.clear();
    }

}

