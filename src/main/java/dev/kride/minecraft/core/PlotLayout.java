package dev.kride.minecraft.core;

/**
 * 사람마다 받는 자리(plot)와 그 안에서 블록 하나가 서는 칸(slot)의 위치 계산. 마인크래프트 좌표(x 동서, y 높이, z 남북)로 답한다.
 *
 * 자리 하나는 칸 8개 x 5줄 = 40칸이다. 칸 하나는 가로 · 세로 20칸이고 그 가운데 16칸에 블록이 선다.
 * 자리는 한 줄에 16개씩 놓고, 자리 사이에 20칸을 띄운다.
 */
public record PlotLayout(int baseY) {
    public static final int SLOT = 20;
    public static final int SLOT_COLUMNS = 8;
    public static final int SLOT_ROWS = 5;
    public static final int SLOTS = SLOT_COLUMNS * SLOT_ROWS;
    public static final int PLOT_WIDTH = SLOT * SLOT_COLUMNS;
    public static final int PLOT_DEPTH = SLOT * SLOT_ROWS;
    public static final int GAP = 20;
    public static final int PLOTS_PER_ROW = 16;
    /** 칸 안에서 블록이 서는 곳까지의 여백. */
    public static final int MARGIN = (SLOT - BlockShape.MAX_SIDE) / 2;

    /** 자리의 북서쪽 모서리. */
    public int plotX(int plot) { return (plot % PLOTS_PER_ROW) * (PLOT_WIDTH + GAP); }
    public int plotZ(int plot) { return (plot / PLOTS_PER_ROW) * (PLOT_DEPTH + GAP); }

    /** 칸의 북서쪽 모서리. */
    public int slotX(int plot, int slot) { return plotX(plot) + (slot % SLOT_COLUMNS) * SLOT; }
    public int slotZ(int plot, int slot) { return plotZ(plot) + (slot / SLOT_COLUMNS) * SLOT; }

    /** 받침이 깔리는 높이. 블록은 그 위(baseY + 1)부터 선다. */
    public int floorY() { return baseY; }
}
