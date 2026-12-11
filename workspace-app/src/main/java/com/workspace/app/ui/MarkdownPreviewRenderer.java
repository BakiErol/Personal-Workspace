package com.workspace.app.ui;

import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Harici WebView bağımlılığı olmadan temel Markdown sözdizimini (başlıklar, listeler,
 * görev kutuları, alıntı, kod bloğu, kalın/italik/satır içi kod) saf JavaFX düğümlerine dönüştürür.
 */
final class MarkdownPreviewRenderer {

    private static final Pattern INLINE_TOKEN = Pattern.compile(
            "(\\*\\*([^*]+)\\*\\*)|(`([^`]+)`)|(\\*([^*]+)\\*)"
    );

    private MarkdownPreviewRenderer() {
    }

    static VBox render(String title, String markdown) {
        VBox container = new VBox(8);
        container.getStyleClass().add("md-preview-root");

        if (title != null && !title.isBlank()) {
            Label titleLbl = new Label(title);
            titleLbl.getStyleClass().add("md-h1");
            titleLbl.setWrapText(true);
            container.getChildren().add(titleLbl);
        }

        List<Block> blocks = parseBlocks(markdown);
        if (blocks.isEmpty()) {
            Label empty = new Label("(Önizlenecek içerik yok)");
            empty.getStyleClass().add("empty-state-label");
            container.getChildren().add(empty);
            return container;
        }

        for (Block block : blocks) {
            container.getChildren().add(toNode(block));
        }
        return container;
    }

    static List<Block> parseBlocks(String markdown) {
        if (markdown == null || markdown.isBlank()) {
            return List.of();
        }
        List<Block> blocks = new ArrayList<>();
        String[] lines = markdown.replace("\r\n", "\n").split("\n", -1);
        boolean inCodeFence = false;
        StringBuilder codeBuf = new StringBuilder();

        for (String rawLine : lines) {
            String trimmed = rawLine.trim();
            if (trimmed.startsWith("```")) {
                if (inCodeFence) {
                    blocks.add(new Block(BlockType.CODE, codeBuf.toString().stripTrailing()));
                    codeBuf.setLength(0);
                    inCodeFence = false;
                } else {
                    inCodeFence = true;
                }
                continue;
            }
            if (inCodeFence) {
                codeBuf.append(rawLine).append('\n');
                continue;
            }
            if (trimmed.isEmpty()) {
                continue;
            }
            if (trimmed.startsWith("### ")) {
                blocks.add(new Block(BlockType.H3, trimmed.substring(4).trim()));
            } else if (trimmed.startsWith("## ")) {
                blocks.add(new Block(BlockType.H2, trimmed.substring(3).trim()));
            } else if (trimmed.startsWith("# ")) {
                blocks.add(new Block(BlockType.H1, trimmed.substring(2).trim()));
            } else if (trimmed.startsWith("- [x] ") || trimmed.startsWith("- [X] ")) {
                blocks.add(new Block(BlockType.CHECK_DONE, trimmed.substring(6).trim()));
            } else if (trimmed.startsWith("- [ ] ")) {
                blocks.add(new Block(BlockType.CHECK_OPEN, trimmed.substring(6).trim()));
            } else if (trimmed.startsWith("- ") || trimmed.startsWith("* ")) {
                blocks.add(new Block(BlockType.BULLET, trimmed.substring(2).trim()));
            } else if (trimmed.startsWith("> ")) {
                blocks.add(new Block(BlockType.QUOTE, trimmed.substring(2).trim()));
            } else {
                blocks.add(new Block(BlockType.PARAGRAPH, rawLine));
            }
        }

        if (inCodeFence && codeBuf.length() > 0) {
            blocks.add(new Block(BlockType.CODE, codeBuf.toString().stripTrailing()));
        }
        return blocks;
    }

    private static Node toNode(Block block) {
        return switch (block.type()) {
            case H1 -> styledLabel(block.text(), "md-h1");
            case H2 -> styledLabel(block.text(), "md-h2");
            case H3 -> styledLabel(block.text(), "md-h3");
            case CODE -> styledLabel(block.text(), "md-code-block");
            case QUOTE -> buildFlow("❝ " + block.text(), "md-quote");
            case BULLET -> buildFlow("•  " + block.text(), "md-bullet");
            case CHECK_OPEN -> buildFlow("☐  " + block.text(), "md-bullet");
            case CHECK_DONE -> buildFlow("☑  " + block.text(), "md-check-done");
            case PARAGRAPH -> buildFlow(block.text(), "md-paragraph");
        };
    }

    private static Label styledLabel(String text, String styleClass) {
        Label label = new Label(text);
        label.getStyleClass().add(styleClass);
        label.setWrapText(true);
        label.setMaxWidth(Double.MAX_VALUE);
        return label;
    }

    private static TextFlow buildFlow(String text, String styleClass) {
        TextFlow flow = new TextFlow();
        flow.getStyleClass().add(styleClass);

        Matcher matcher = INLINE_TOKEN.matcher(text);
        int last = 0;
        while (matcher.find()) {
            if (matcher.start() > last) {
                Text plain = new Text(text.substring(last, matcher.start()));
                plain.getStyleClass().add("md-text");
                flow.getChildren().add(plain);
            }
            if (matcher.group(2) != null) {
                Text bold = new Text(matcher.group(2));
                bold.getStyleClass().addAll("md-text", "md-bold");
                flow.getChildren().add(bold);
            } else if (matcher.group(4) != null) {
                Text code = new Text(" " + matcher.group(4) + " ");
                code.getStyleClass().add("md-inline-code");
                flow.getChildren().add(code);
            } else if (matcher.group(6) != null) {
                Text italic = new Text(matcher.group(6));
                italic.getStyleClass().addAll("md-text", "md-italic");
                flow.getChildren().add(italic);
            }
            last = matcher.end();
        }
        if (last < text.length()) {
            Text tail = new Text(text.substring(last));
            tail.getStyleClass().add("md-text");
            flow.getChildren().add(tail);
        }
        return flow;
    }

    enum BlockType {
        H1, H2, H3, PARAGRAPH, BULLET, CHECK_OPEN, CHECK_DONE, QUOTE, CODE
    }

    record Block(BlockType type, String text) {
    }
}
