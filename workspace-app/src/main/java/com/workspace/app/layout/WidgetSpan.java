package com.workspace.app.layout;

/**
 * Bento grid yerleşiminde bir widget'ın kapladığı sütun ve satır yayılımı (span).
 * Sıralı akış (auto-flow) bu boyutlara göre ızgarayı otomatik doldurur.
 */
public enum WidgetSpan {
    SINGLE(1, 1),
    WIDE(2, 1),
    TALL(1, 2),
    FULL(3, 2);

    private final int columnSpan;
    private final int rowSpan;

    WidgetSpan(int columnSpan, int rowSpan) {
        this.columnSpan = columnSpan;
        this.rowSpan = rowSpan;
    }

    public int columnSpan() {
        return columnSpan;
    }

    public int rowSpan() {
        return rowSpan;
    }
}
