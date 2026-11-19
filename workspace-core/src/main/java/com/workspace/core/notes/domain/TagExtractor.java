package com.workspace.core.notes.domain;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TagExtractor {

    private static final Locale TR_LOCALE = Locale.of("tr", "TR");
    // Satır başı veya boşluk sonrası '#' ile başlayan, ardından harf gelen etiketleri yakalar (Markdown '# Başlık' hariç)
    private static final Pattern TAG_PATTERN = Pattern.compile("(?<=^|\\s)#([\\p{L}][\\p{L}\\p{N}_-]*)");

    private TagExtractor() {
    }

    public static Set<String> extract(String content) {
        if (content == null || content.isBlank()) {
            return Set.of();
        }

        Matcher matcher = TAG_PATTERN.matcher(content);
        Set<String> tags = new LinkedHashSet<>();

        while (matcher.find()) {
            String normalized = matcher.group(1).toLowerCase(TR_LOCALE);
            tags.add(normalized);
        }

        return Collections.unmodifiableSet(tags);
    }
}