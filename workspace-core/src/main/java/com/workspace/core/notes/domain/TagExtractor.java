package com.workspace.core.notes.domain;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TagExtractor {

    private static final Locale TR_LOCALE = Locale.of("tr", "TR");
    // Harf/rakam bitişiği (ornek#etiket) ve ## hariç; boşluk, satır başı veya parantez sonrası #etiketleri yakalar
    private static final Pattern TAG_PATTERN = Pattern.compile("(?<![\\p{L}\\p{N}_#])#([\\p{L}][\\p{L}\\p{N}_-]*)");
    private static final Pattern VALID_TAG_NAME = Pattern.compile("^[\\p{L}][\\p{L}\\p{N}_-]*$");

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

    /**
     * Ham etiketi normalize eder; geçersiz karakter/boşluk içeriyorsa boş metin döner.
     */
    public static String normalizeValidTag(String rawTag) {
        if (rawTag == null) {
            return "";
        }
        String trimmed = rawTag.trim();
        while (trimmed.startsWith("#")) {
            trimmed = trimmed.substring(1);
        }
        if (trimmed.isEmpty() || !VALID_TAG_NAME.matcher(trimmed).matches()) {
            return "";
        }
        return trimmed.toLowerCase(TR_LOCALE);
    }

    /**
     * İçerik metninde hedef etiketle (Türkçe ı/i duyarsız) eşleşen satır içi #etiket ifadelerini temizler.
     */
    public static String stripInlineTag(String content, String targetTag) {
        if (content == null || content.isEmpty() || targetTag == null || targetTag.isBlank()) {
            return content == null ? "" : content;
        }
        String foldedTarget = foldTurkishI(targetTag);
        if (foldedTarget.isEmpty()) {
            return content;
        }

        Matcher matcher = TAG_PATTERN.matcher(content);
        StringBuilder result = new StringBuilder(content.length());
        int lastEnd = 0;
        boolean modified = false;

        while (matcher.find()) {
            if (foldTurkishI(matcher.group(1)).equals(foldedTarget)) {
                result.append(content, lastEnd, matcher.start());
                lastEnd = matcher.end();
                modified = true;
            }
        }
        if (!modified) {
            return content;
        }
        result.append(content, lastEnd, content.length());

        // Yalnızca aynı satır içinde oluşan fazla boşlukları sadeleştir, satır sonlarını koru
        String[] lines = result.toString().split("\n", -1);
        StringBuilder cleaned = new StringBuilder(result.length());
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) {
                cleaned.append('\n');
            }
            cleaned.append(lines[i].replaceAll("[ \\t]{2,}", " ").stripTrailing());
        }
        return cleaned.toString().strip();
    }

    /**
     * Türkçe 'ı' -> 'i' katlaması yaparak etiketleri karşılaştırma için kanonik forma dönüştürür.
     * #GIZLI, #GİZLİ ve #gizli formlarının hepsi "gizli" sonucunu verir.
     */
    public static String foldTurkishI(String tag) {
        if (tag == null) {
            return "";
        }
        String cleaned = tag.trim();
        while (cleaned.startsWith("#")) {
            cleaned = cleaned.substring(1);
        }
        return cleaned.toLowerCase(TR_LOCALE).replace('ı', 'i');
    }

    /**
     * İki etiketin Türkçe büyük/küçük harf ve ı/i duyarsız olarak eşleşip eşleşmediğini denetler.
     */
    public static boolean matches(String tag1, String tag2) {
        if (tag1 == null || tag2 == null) {
            return false;
        }
        return foldTurkishI(tag1).equals(foldTurkishI(tag2));
    }

    /**
     * Verilen etiket kümesi içinde hedef etiketin bulunup bulunmadığını Türkçe ı/i katlamasıyla denetler.
     */
    public static boolean containsTag(Iterable<String> tags, String targetTag) {
        if (tags == null || targetTag == null) {
            return false;
        }
        String foldedTarget = foldTurkishI(targetTag);
        for (String tag : tags) {
            if (foldTurkishI(tag).equals(foldedTarget)) {
                return true;
            }
        }
        return false;
    }
}
