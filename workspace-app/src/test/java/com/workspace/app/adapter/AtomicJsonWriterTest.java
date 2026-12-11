package com.workspace.app.adapter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class AtomicJsonWriterTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldCreateParentDirectoriesAndWriteCleanlyWithoutTempArtifacts() throws IOException {
        Path target = tempDir.resolve("nested/dir/data.json");
        AtomicJsonWriter writer = new AtomicJsonWriter(JsonMapperFactory.create());

        writer.write(Map.of("key", "değer", "count", 42), target);

        assertTrue(Files.exists(target));
        String content = Files.readString(target);
        assertTrue(content.contains("\"key\" : \"değer\""));
        assertTrue(content.contains("\"count\" : 42"));

        try (Stream<Path> files = Files.list(target.getParent())) {
            List<String> names = files.map(p -> p.getFileName().toString()).toList();
            assertEquals(List.of("data.json"), names);
        }
    }

    @Test
    void shouldReplaceExistingFileAtomically() throws IOException {
        Path target = tempDir.resolve("state.json");
        AtomicJsonWriter writer = new AtomicJsonWriter(JsonMapperFactory.create());

        writer.write(Map.of("v", 1), target);
        writer.write(Map.of("v", 2), target);

        assertTrue(Files.readString(target).contains("2"));
    }
}
