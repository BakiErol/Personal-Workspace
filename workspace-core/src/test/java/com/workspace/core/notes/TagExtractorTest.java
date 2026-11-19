package com.workspace.core.notes;

import com.workspace.core.notes.domain.TagExtractor;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TagExtractorTest {

    @ParameterizedTest(name = "[{index}] Girdi: \"{0}\" -> Beklenen etiketler: {1}")
    @MethodSource("tagExtractionCases")
    void shouldExtractAndNormalizeTagsProperly(String content, Set<String> expectedTags) {
        assertEquals(expectedTags, TagExtractor.extract(content));
    }

    static Stream<Arguments> tagExtractionCases() {
        return Stream.of(
                Arguments.of("Toplantı notları #is #alisveris", Set.of("is", "alisveris")),
                Arguments.of("Noktalama testi: #is, #alisveris! (#plan).", Set.of("is", "alisveris", "plan")),
                Arguments.of("Tekrar temizleme: #Java #java #JAVA #hesap", Set.of("java", "hesap")),
                Arguments.of("Türkçe karakterler: #İstanbul #Işık #Şehir_Planı", Set.of("istanbul", "ışık", "şehir_planı")),
                Arguments.of("# Markdown Başlığı\nTek başına # ve ## işaretleri", Set.of()),
                Arguments.of("E-posta veya bitişik metin ornek#etiket sayılmaz", Set.of()),
                Arguments.of("   ", Set.of()),
                Arguments.of(null, Set.of())
        );
    }
}