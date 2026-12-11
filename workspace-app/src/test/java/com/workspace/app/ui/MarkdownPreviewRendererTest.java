package com.workspace.app.ui;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MarkdownPreviewRendererTest {

    @Test
    void shouldParseHeadingsListsCheckboxesQuotesAndCodeBlocks() {
        String md = """
                # Ana Başlık
                ## Alt Başlık
                ### Üçüncü
                Normal **kalın** ve `kod` satırı.
                - Madde bir
                - [ ] Yapılacak
                - [x] Tamamlandı
                > Önemli alıntı
                ```java
                int x = 42;
                ```
                """;

        List<MarkdownPreviewRenderer.Block> blocks = MarkdownPreviewRenderer.parseBlocks(md);
        assertEquals(9, blocks.size());
        assertEquals(MarkdownPreviewRenderer.BlockType.H1, blocks.get(0).type());
        assertEquals("Ana Başlık", blocks.get(0).text());
        assertEquals(MarkdownPreviewRenderer.BlockType.H2, blocks.get(1).type());
        assertEquals(MarkdownPreviewRenderer.BlockType.H3, blocks.get(2).type());
        assertEquals(MarkdownPreviewRenderer.BlockType.PARAGRAPH, blocks.get(3).type());
        assertEquals(MarkdownPreviewRenderer.BlockType.BULLET, blocks.get(4).type());
        assertEquals(MarkdownPreviewRenderer.BlockType.CHECK_OPEN, blocks.get(5).type());
        assertEquals(MarkdownPreviewRenderer.BlockType.CHECK_DONE, blocks.get(6).type());
        assertEquals(MarkdownPreviewRenderer.BlockType.QUOTE, blocks.get(7).type());
        assertEquals(MarkdownPreviewRenderer.BlockType.CODE, blocks.get(8).type());
        assertEquals("int x = 42;", blocks.get(8).text());
    }
}
