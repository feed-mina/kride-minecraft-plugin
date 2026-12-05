package dev.kride.minecraft.core;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CoreTest {
    private final Catalog catalog = KrideJson.catalog(Fixtures.CATALOG);
    private final PlayerBlocks blocks = KrideJson.playerBlocks(Fixtures.BLOCKS);
    private final PlotLayout layout = new PlotLayout(-60);

    @Test
    void 자료에서_쓸_수_있는_모양과_색만_읽는다() {
        assertEquals(Set.of("gate"), catalog.shapes().keySet());
        assertEquals(3, catalog.palette().size());
        BlockShape gate = catalog.shapes().get("gate");
        assertEquals("일주문", gate.name());
        assertEquals(List.of("minecraft:red_concrete", "minecraft:white_concrete"), gate.materials());
        assertEquals(3, gate.voxels().size());
    }

    @Test
    void 읽을_수_없는_답은_오류로_알린다() {
        assertThrows(IllegalArgumentException.class, () -> KrideJson.catalog("<html>"));
        assertThrows(IllegalArgumentException.class, () -> KrideJson.catalog("[]"));
        assertThrows(IllegalArgumentException.class, () -> KrideJson.playerBlocks("{\"status\":\"error\"}"));
        assertThrows(IllegalArgumentException.class, () -> KrideJson.playerBlocks(null));
    }

    @Test
    void 가장_가까운_색의_블록을_고르고_색이_잘못되면_돌을_고른다() {
        assertEquals("minecraft:white_concrete", catalog.nearestBlock("#f0f0f0"));
        assertEquals("minecraft:black_concrete", catalog.nearestBlock("#101010"));
        assertEquals("minecraft:red_concrete", catalog.nearestBlock("#A02020"));
        assertEquals(Catalog.FALLBACK_BLOCK, catalog.nearestBlock("red"));
        assertEquals(Catalog.FALLBACK_BLOCK, new Catalog(java.util.Map.of(), List.of()).nearestBlock("#ffffff"));
    }

    @Test
    void 블록_목록에서_어긋난_것만_건너뛴다() {
        assertEquals(List.of("조계사", "북악팔각정", "모르는 모양"), blocks.souvenirs().stream().map(PlayerBlocks.Souvenir::title).toList());
        assertTrue(blocks.souvenirs().get(0).located());
        assertFalse(blocks.souvenirs().get(1).located());
        assertEquals(List.of("photo-a"), blocks.photoBlocks().stream().map(PlayerBlocks.PhotoBlock::id).toList());
    }

    @Test
    void 자리와_칸이_서로_겹치지_않는다() {
        Set<String> corners = new HashSet<>();
        for (int plot = 0; plot < 40; plot++) {
            for (int slot = 0; slot < PlotLayout.SLOTS; slot++) assertTrue(corners.add(layout.slotX(plot, slot) + "," + layout.slotZ(plot, slot)));
        }
        assertEquals(0, layout.plotX(0));
        assertEquals(PlotLayout.PLOT_WIDTH + PlotLayout.GAP, layout.plotX(1));
        assertEquals(0, layout.plotX(PlotLayout.PLOTS_PER_ROW));
        assertEquals(PlotLayout.PLOT_DEPTH + PlotLayout.GAP, layout.plotZ(PlotLayout.PLOTS_PER_ROW));
        assertEquals(layout.plotX(3) + PlotLayout.SLOT, layout.slotX(3, 1));
        assertEquals(layout.plotZ(3) + PlotLayout.SLOT, layout.slotZ(3, PlotLayout.SLOT_COLUMNS));
    }

    @Test
    void 받은_블록_다음에_사진_블록을_놓고_받은_방법을_받침으로_구분한다() {
        BuildPlan plan = BuildPlan.of(2, layout, catalog, blocks, BuildPlan.Floors.DEFAULT);

        assertEquals(3, plan.built());
        assertEquals(1, plan.skipped(), "모양을 모르는 블록은 세우지 않는다");
        assertEquals(List.of("조계사", "북악팔각정", "작은 집"), plan.labels().stream().map(BuildPlan.Label::title).toList());
        assertEquals(List.of("위치 확인됨", "방문 체크", "사진 블록"), plan.labels().stream().map(BuildPlan.Label::note).toList());

        int floor = 16 * 16;
        assertEquals(3 * floor + 3 + 3 + 2, plan.placements().size());
        assertEquals("minecraft:smooth_quartz", plan.placements().get(0).block());
        assertEquals("minecraft:smooth_stone", plan.placements().get(floor + 3).block());
        assertEquals("minecraft:light_gray_concrete", plan.placements().get(2 * (floor + 3)).block());

        // 첫 칸: 받침은 자리 모서리에서 여백만큼 들어간 곳, 블록은 받침 바로 위 가운데.
        BuildPlan.Placement firstFloor = plan.placements().get(0);
        assertEquals(layout.plotX(2) + PlotLayout.MARGIN, firstFloor.x());
        assertEquals(-60, firstFloor.y());
        BuildPlan.Placement firstVoxel = plan.placements().get(floor);
        assertEquals(new BuildPlan.Placement(layout.plotX(2) + PlotLayout.MARGIN + 7, -59, layout.plotZ(2) + PlotLayout.MARGIN + 7, "minecraft:red_concrete"), firstVoxel);

        // 사진 블록의 색은 색 대응표로 바뀐다.
        List<String> photo = plan.placements().subList(plan.placements().size() - 2, plan.placements().size()).stream().map(BuildPlan.Placement::block).toList();
        assertEquals(List.of("minecraft:white_concrete", "minecraft:black_concrete"), photo);
    }

    @Test
    void 모든_블록이_자기_칸_안에_놓인다() {
        BuildPlan plan = BuildPlan.of(5, layout, catalog, blocks, BuildPlan.Floors.DEFAULT);
        int x0 = layout.plotX(5), z0 = layout.plotZ(5);
        for (BuildPlan.Placement p : plan.placements()) {
            assertTrue(p.x() >= x0 && p.x() < x0 + PlotLayout.PLOT_WIDTH && p.z() >= z0 && p.z() < z0 + PlotLayout.PLOT_DEPTH, p.toString());
            assertTrue(p.y() >= -60 && p.y() <= -60 + BlockShape.MAX_SIDE, p.toString());
        }
    }

    @Test
    void 칸_수를_넘는_블록은_세우지_않고_센다() {
        List<PlayerBlocks.PhotoBlock> many = new ArrayList<>();
        for (int i = 0; i < PlotLayout.SLOTS + 3; i++) {
            many.add(new PlayerBlocks.PhotoBlock("photo-" + i, "집", 1, 1, 1, List.of("#ffffff"), List.of(new int[] { 0, 0, 0, 0 }), i));
        }
        BuildPlan plan = BuildPlan.of(0, layout, catalog, new PlayerBlocks(List.of(), many), BuildPlan.Floors.DEFAULT);
        assertEquals(PlotLayout.SLOTS, plan.built());
        assertEquals(3, plan.skipped());
    }

    @Test
    void 자리_번호는_한_번_정하면_바뀌지_않고_파일에_남는다(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("data").resolve("plots.properties");
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        PlotRegistry registry = new PlotRegistry(file);
        assertEquals(-1, registry.find(a));
        assertEquals(0, registry.assign(a));
        assertEquals(1, registry.assign(b));
        assertEquals(0, registry.assign(a));

        PlotRegistry reopened = new PlotRegistry(file);
        assertEquals(1, reopened.find(b));
        assertEquals(2, reopened.assign(UUID.randomUUID()));
        assertFalse(Files.readString(file).contains("token"));
    }
}
