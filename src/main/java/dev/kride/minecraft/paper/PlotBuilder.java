package dev.kride.minecraft.paper;

import dev.kride.minecraft.core.BlockShape;
import dev.kride.minecraft.core.BuildPlan;
import dev.kride.minecraft.core.PlotLayout;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 계획(BuildPlan)대로 월드에 블록을 놓는다. 한꺼번에 놓으면 서버가 멈추니 틱마다 조금씩 놓는다.
 * 먼저 앞서 세운 칸을 비우고(지운 블록이 남지 않게) 새로 세운다. 서버의 주 스레드에서만 부른다.
 */
final class PlotBuilder {
    private final Plugin plugin;
    private final int perTick;
    private final Map<String, Material> materials = new HashMap<>();

    PlotBuilder(Plugin plugin, int perTick) {
        this.plugin = plugin;
        this.perTick = Math.max(100, perTick);
    }

    /** "minecraft:red_concrete" → Material. 모르는 이름이나 블록이 아닌 것은 돌. */
    Material material(String name) {
        return materials.computeIfAbsent(name, key -> {
            Material found = Material.matchMaterial(key);
            return found != null && found.isBlock() ? found : Material.STONE;
        });
    }

    /** clearSlots 개의 칸을 비운 뒤 계획을 세운다. 끝나면 done 을 부른다. */
    void build(World world, PlotLayout layout, BuildPlan plan, int clearSlots, Runnable done) {
        List<BuildPlan.Placement> work = new ArrayList<>();
        int top = Math.min(world.getMaxHeight() - 1, layout.floorY() + BlockShape.MAX_SIDE);
        for (int slot = 0; slot < Math.min(clearSlots, PlotLayout.SLOTS); slot++) {
            int x0 = layout.slotX(plan.plot(), slot) + PlotLayout.MARGIN, z0 = layout.slotZ(plan.plot(), slot) + PlotLayout.MARGIN;
            // 이름표가 서는 한 줄(z0 + 16)까지 비운다.
            for (int y = layout.floorY(); y <= top; y++) {
                for (int dx = 0; dx < BlockShape.MAX_SIDE; dx++) {
                    for (int dz = 0; dz <= BlockShape.MAX_SIDE; dz++) work.add(new BuildPlan.Placement(x0 + dx, y, z0 + dz, BuildPlan.AIR));
                }
            }
        }
        work.addAll(plan.placements());

        new BukkitRunnable() {
            private int index;

            @Override
            public void run() {
                int end = Math.min(work.size(), index + perTick);
                for (; index < end; index++) {
                    BuildPlan.Placement p = work.get(index);
                    if (p.y() < world.getMinHeight() || p.y() >= world.getMaxHeight()) continue;
                    Block block = world.getBlockAt(p.x(), p.y(), p.z());
                    Material material = material(p.block());
                    if (block.getType() != material) block.setType(material, false);
                }
                if (index < work.size()) return;
                cancel();
                for (BuildPlan.Label label : plan.labels()) label(world, label);
                done.run();
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void label(World world, BuildPlan.Label label) {
        if (label.y() < world.getMinHeight() || label.y() >= world.getMaxHeight()) return;
        Block block = world.getBlockAt(label.x(), label.y(), label.z());
        block.setType(Material.OAK_SIGN, false);
        if (!(block.getState() instanceof Sign sign)) return;
        // 이름표 한 줄에 들어가는 만큼만 나눠 적는다.
        String title = label.title();
        int cut = Math.min(title.length(), 10);
        sign.getSide(Side.FRONT).line(0, Component.text(title.substring(0, cut)));
        sign.getSide(Side.FRONT).line(1, Component.text(title.substring(cut, Math.min(title.length(), 20))));
        sign.getSide(Side.FRONT).line(3, Component.text(label.note()));
        sign.update(true, false);
    }
}
