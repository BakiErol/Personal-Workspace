package com.workspace.core.calculator.port;

import com.workspace.core.calculator.dto.CalculationResult;
import java.util.List;

public interface CalculationHistoryRepository {
    void save(CalculationResult result);
    List<CalculationResult> findRecent(int limit);
    void clear();
}
