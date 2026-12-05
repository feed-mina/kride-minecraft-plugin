package dev.kride.minecraft.paper;

import dev.kride.minecraft.core.Catalog;
import dev.kride.minecraft.core.Fixtures;
import dev.kride.minecraft.core.KrideBackend;
import dev.kride.minecraft.core.KrideJson;
import dev.kride.minecraft.core.PlayerBlocks;
import dev.kride.minecraft.core.PlotLayout;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.event.block.BlockBreakEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 흉내 낸 마인크래프트 서버(MockBukkit)에 플러그인을 올려 명령어부터 블록이 놓이는 것까지 본다. KRIDE 서버는 흉내 낸 것이다. */
class KridePluginTest {
    /** 흉내 낸 KRIDE 서버. 코드 ABCD2345 로만 이어진다. */
    private static final class FakeBackend implements KrideBackend {
        final List<String> linked = new ArrayList<>();
        PlayerBlocks blocks = KrideJson.playerBlocks(Fixtures.BLOCKS);
        boolean down;

        @Override public LinkResult link(String code, UUID player, String playerName) {
            if (!code.equals("ABCD2345")) return LinkResult.WRONG_CODE;
            linked.add(player + ":" + playerName);
            return LinkResult.LINKED;
        }
        @Override public Optional<PlayerBlocks> blocks(UUID player) {
            if (down) throw new BackendException("down", null);
            return linked.stream().anyMatch(l -> l.startsWith(player.toString())) ? Optional.of(blocks) : Optional.empty();
        }
        @Override public Catalog catalog() { return KrideJson.catalog(Fixtures.CATALOG); }
    }

    private ServerMock server;
    private FakeBackend backend;
    private final PlotLayout layout = new PlotLayout(-60);

    @BeforeEach
    void start() {
        server = MockBukkit.mock();
        // 실제 서버처럼 높이가 -64 부터인 월드.
        WorldMock world = new WorldMock(Material.GRASS_BLOCK, -64, 320, -61);
        world.setName("kride");
        server.addWorld(world);
        backend = new FakeBackend();
        KridePlugin.backendForTest = backend;
        MockBukkit.load(KridePlugin.class);
    }

    @AfterEach
    void stop() {
        KridePlugin.backendForTest = null;
        MockBukkit.unmock();
    }

    /**
     * 다른 스레드의 일(서버 호출)과 틱마다 놓는 블록이 모두 끝날 만큼 서버 시간을 돌린다.
     * MockBukkit 의 waitAsyncTasksFinished 는 다른 스레드가 일을 넘기는 순간과 겹치면 서로 기다리며 멈춰서 쓰지 않는다.
     */
    private void settle() {
        try {
            for (int i = 0; i < 60; i++) {
                server.getScheduler().performTicks(5);
                Thread.sleep(5);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static List<String> messages(PlayerMock player) {
        List<String> all = new ArrayList<>();
        for (var message = player.nextComponentMessage(); message != null; message = player.nextComponentMessage()) {
            all.add(PlainTextComponentSerializer.plainText().serialize(message));
        }
        return all;
    }

    private Material at(int x, int y, int z) { return server.getWorld("kride").getBlockAt(x, y, z).getType(); }

    @Test
    void 코드를_입력하면_이어지고_내_자리에_블록이_선다() {
        PlayerMock player = server.addPlayer("Steve");
        settle();
        messages(player);

        assertTrue(player.performCommand("kride abcd2345"));
        settle();

        assertEquals(List.of(player.getUniqueId() + ":Steve"), backend.linked);
        List<String> said = messages(player);
        assertTrue(said.stream().anyMatch(m -> m.contains("이어졌어요")), said.toString());
        assertTrue(said.stream().anyMatch(m -> m.contains("블록 3개를 세웠어요")), said.toString());

        int x0 = layout.slotX(0, 0) + PlotLayout.MARGIN, z0 = layout.slotZ(0, 0) + PlotLayout.MARGIN;
        assertEquals(Material.SMOOTH_QUARTZ, at(x0, -60, z0), "위치로 확인한 블록의 받침");
        assertEquals(Material.RED_CONCRETE, at(x0 + 7, -59, z0 + 7));
        assertEquals(Material.WHITE_CONCRETE, at(x0 + 7, -58, z0 + 7));
        assertEquals(Material.SMOOTH_STONE, at(layout.slotX(0, 1) + PlotLayout.MARGIN, -60, z0), "방문 체크로 받은 블록의 받침");
        int photoX = layout.slotX(0, 2) + PlotLayout.MARGIN;
        assertEquals(Material.LIGHT_GRAY_CONCRETE, at(photoX, -60, z0), "사진 블록의 받침");
        assertEquals(Material.WHITE_CONCRETE, at(photoX + 7, -59, z0 + 7));
        assertEquals(Material.BLACK_CONCRETE, at(photoX + 8, -59, z0 + 7));

        World world = server.getWorld("kride");
        Sign sign = (Sign) world.getBlockAt(x0 + 8, -59, z0 + 16).getState();
        assertEquals("조계사", PlainTextComponentSerializer.plainText().serialize(sign.getSide(Side.FRONT).line(0)));
        assertEquals("위치 확인됨", PlainTextComponentSerializer.plainText().serialize(sign.getSide(Side.FRONT).line(3)));
        assertEquals("kride", player.getLocation().getWorld().getName());
    }

    @Test
    void 틀린_코드나_모양이_다른_코드는_이어지지_않는다() {
        PlayerMock player = server.addPlayer("Steve");
        settle();
        messages(player);

        player.performCommand("kride WRONG234");
        settle();
        assertTrue(messages(player).stream().anyMatch(m -> m.contains("코드가 틀렸거나")));

        PlayerMock other = server.addPlayer("Alex");
        settle();
        messages(other);
        other.performCommand("kride abc");
        settle();
        assertTrue(messages(other).stream().anyMatch(m -> m.contains("8글자")));
        assertTrue(backend.linked.isEmpty());
    }

    @Test
    void 이어지지_않은_사람이_명령만_치면_방법을_알려_준다() {
        PlayerMock player = server.addPlayer("Steve");
        settle();
        assertTrue(messages(player).isEmpty(), "접속할 때는 조용하다");

        player.performCommand("kride");
        settle();
        List<String> said = messages(player);
        assertTrue(said.stream().anyMatch(m -> m.contains("이어지지 않았어요")), said.toString());
    }

    @Test
    void 웹에서_지운_블록은_다음에_세울_때_사라진다() throws InterruptedException {
        PlayerMock player = server.addPlayer("Steve");
        player.performCommand("kride ABCD2345");
        settle();
        int photoX = layout.slotX(0, 2) + PlotLayout.MARGIN, z0 = layout.slotZ(0, 2) + PlotLayout.MARGIN;
        assertEquals(Material.WHITE_CONCRETE, at(photoX + 7, -59, z0 + 7));

        backend.blocks = new PlayerBlocks(backend.blocks.souvenirs(), List.of());
        Thread.sleep(5_100);
        player.performCommand("kride");
        settle();

        assertEquals(Material.AIR, at(photoX + 7, -59, z0 + 7));
        assertEquals(Material.AIR, at(photoX, -60, z0), "받침도 사라진다");
        assertEquals(Material.RED_CONCRETE, at(layout.slotX(0, 0) + PlotLayout.MARGIN + 7, -59, z0 + 7), "남은 블록은 그대로");
    }

    @Test
    void 다시_접속하면_새로_받은_블록이_알아서_선다() {
        UUID id = UUID.randomUUID();
        backend.linked.add(id + ":Steve");
        PlayerMock player = new PlayerMock(server, "Steve", id);
        server.addPlayer(player);
        settle();

        assertEquals(Material.RED_CONCRETE, at(layout.slotX(0, 0) + PlotLayout.MARGIN + 7, -59, layout.slotZ(0, 0) + PlotLayout.MARGIN + 7));
        assertTrue(messages(player).stream().anyMatch(m -> m.contains("/kride 로 내 자리에")));
    }

    @Test
    void 사람마다_다른_자리를_받는다() {
        PlayerMock steve = server.addPlayer("Steve");
        PlayerMock alex = server.addPlayer("Alex");
        steve.performCommand("kride ABCD2345");
        alex.performCommand("kride ABCD2345");
        settle();

        assertEquals(Material.RED_CONCRETE, at(layout.slotX(0, 0) + PlotLayout.MARGIN + 7, -59, PlotLayout.MARGIN + 7));
        assertEquals(Material.RED_CONCRETE, at(layout.slotX(1, 0) + PlotLayout.MARGIN + 7, -59, PlotLayout.MARGIN + 7));
    }

    @Test
    void 서버가_답하지_않으면_알리고_다음에_다시_할_수_있다() throws InterruptedException {
        PlayerMock player = server.addPlayer("Steve");
        player.performCommand("kride ABCD2345");
        settle();
        messages(player);

        backend.down = true;
        Thread.sleep(5_100);
        player.performCommand("kride");
        settle();
        assertTrue(messages(player).stream().anyMatch(m -> m.contains("연결하지 못했어요")));

        backend.down = false;
        Thread.sleep(5_100);
        player.performCommand("kride");
        settle();
        assertTrue(messages(player).stream().anyMatch(m -> m.contains("블록 3개를 세웠어요")));
    }

    @Test
    void 전시_월드에서는_운영자만_블록을_부술_수_있다() {
        PlayerMock player = server.addPlayer("Steve");
        World world = server.getWorld("kride");
        assertNotNull(world);

        BlockBreakEvent blocked = new BlockBreakEvent(world.getBlockAt(0, -60, 0), player);
        server.getPluginManager().callEvent(blocked);
        assertTrue(blocked.isCancelled());

        player.setOp(true);
        BlockBreakEvent allowed = new BlockBreakEvent(world.getBlockAt(0, -60, 0), player);
        server.getPluginManager().callEvent(allowed);
        assertFalse(allowed.isCancelled());

        player.setOp(false);
        BlockBreakEvent elsewhere = new BlockBreakEvent(server.addSimpleWorld("other").getBlockAt(0, 0, 0), player);
        server.getPluginManager().callEvent(elsewhere);
        assertFalse(elsewhere.isCancelled());
    }
}
