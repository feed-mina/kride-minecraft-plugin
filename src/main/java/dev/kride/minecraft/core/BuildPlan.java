package dev.kride.minecraft.core;

import java.util.ArrayList;
import java.util.List;

/**
 * 한 사람의 자리에 무엇을 어디에 놓을지 정한 목록. 마인크래프트를 몰라도 계산할 수 있게 블록 이름과 좌표만 담는다.
 * 순서: 받은 블록(받은 순서) → 사진 블록(새것부터). 40칸을 넘는 블록은 놓지 않고 skipped 로 센다.
 */
public record BuildPlan(int plot, List<Placement> placements, List<Label> labels, int built, int skipped) {
    public record Placement(int x, int y, int z, String block) {}
    /** 칸 앞에 세우는 이름표. */
    public record Label(int x, int y, int z, String title, String note) {}

    /** 받침 블록. 받은 방법을 받침 색으로 구분한다. */
    public record Floors(String located, String visitCheck, String photo) {
        public static final Floors DEFAULT = new Floors("minecraft:smooth_quartz", "minecraft:smooth_stone", "minecraft:light_gray_concrete");
    }

    public static final String AIR = "minecraft:air";

    public static BuildPlan of(int plot, PlotLayout layout, Catalog catalog, PlayerBlocks blocks, Floors floors) {
        List<Placement> placements = new ArrayList<>();
        List<Label> labels = new ArrayList<>();
        int slot = 0, skipped = 0;

        for (PlayerBlocks.Souvenir souvenir : blocks.souvenirs()) {
            BlockShape shape = catalog.shapes().get(souvenir.blockId());
            if (shape == null || slot >= PlotLayout.SLOTS) { skipped++; continue; }
            place(placements, labels, layout, plot, slot++, shape, souvenir.located() ? floors.located() : floors.visitCheck(),
                    souvenir.title(), souvenir.located() ? "위치 확인됨" : "방문 체크");
        }
        for (PlayerBlocks.PhotoBlock photo : blocks.photoBlocks()) {
            if (slot >= PlotLayout.SLOTS) { skipped++; continue; }
            BlockShape shape = new BlockShape(photo.name(), photo.sizeX(), photo.sizeY(), photo.sizeZ(),
                    photo.palette().stream().map(catalog::nearestBlock).toList(), photo.voxels());
            place(placements, labels, layout, plot, slot++, shape, floors.photo(), photo.name(), "사진 블록");
        }
        return new BuildPlan(plot, List.copyOf(placements), List.copyOf(labels), slot, skipped);
    }

    private static void place(List<Placement> placements, List<Label> labels, PlotLayout layout, int plot, int slot, BlockShape shape,
            String floor, String title, String note) {
        int x0 = layout.slotX(plot, slot) + PlotLayout.MARGIN, z0 = layout.slotZ(plot, slot) + PlotLayout.MARGIN, y0 = layout.floorY();
        for (int dx = 0; dx < BlockShape.MAX_SIDE; dx++) {
            for (int dz = 0; dz < BlockShape.MAX_SIDE; dz++) placements.add(new Placement(x0 + dx, y0, z0 + dz, floor));
        }
        // 받침 가운데에 맞춰 세운다. 웹의 z(깊이)는 뒤쪽이 0이라 남쪽(이름표 쪽)이 앞이 되도록 그대로 쓴다.
        int ox = x0 + (BlockShape.MAX_SIDE - shape.sizeX()) / 2, oz = z0 + (BlockShape.MAX_SIDE - shape.sizeZ()) / 2;
        for (int[] v : shape.voxels()) placements.add(new Placement(ox + v[0], y0 + 1 + v[1], oz + v[2], shape.materials().get(v[3])));
        labels.add(new Label(x0 + BlockShape.MAX_SIDE / 2, y0 + 1, z0 + BlockShape.MAX_SIDE, title, note));
    }
}
