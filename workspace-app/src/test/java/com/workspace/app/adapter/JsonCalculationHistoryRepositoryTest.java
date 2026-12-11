package com.workspace.app.adapter;

import com.workspace.core.calculator.dto.CalculationResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class JsonCalculationHistoryRepositoryTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldPersistEnforceMaxCapAndClearHistory() {
        Path file = tempDir.resolve("calc-history.json");
        JsonCalculationHistoryRepository repo = new JsonCalculationHistoryRepository(file, Clock.systemDefaultZone(), 3);

        LocalDateTime base = LocalDateTime.of(2026, 12, 11, 12, 0);
        for (int i = 1; i <= 5; i++) {
            repo.save(new CalculationResult(i + " + 1", BigDecimal.valueOf(i + 1), base.plusMinutes(i)));
        }

        JsonCalculationHistoryRepository reloaded = new JsonCalculationHistoryRepository(file, Clock.systemDefaultZone(), 3);
        List<CalculationResult> recent = reloaded.findRecent(10);
        assertEquals(3, recent.size());
        assertEquals("5 + 1", recent.get(0).formattedExpression());
        assertEquals("3 + 1", recent.get(2).formattedExpression());

        reloaded.clear();
        JsonCalculationHistoryRepository afterClear = new JsonCalculationHistoryRepository(file);
        assertTrue(afterClear.findRecent(10).isEmpty());
    }

    @Test
    void shouldBackupCorruptedHistoryFile() throws IOException {
        Path file = tempDir.resolve("calc-history.json");
        Files.writeString(file, "[ bozuk");

        JsonCalculationHistoryRepository repo = new JsonCalculationHistoryRepository(file);
        assertTrue(repo.findRecent(10).isEmpty());
        assertTrue(Files.exists(tempDir.resolve("calc-history.json.bak")));
    }
}
