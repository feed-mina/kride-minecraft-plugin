package dev.kride.minecraft.paper;

import dev.kride.minecraft.core.BuildPlan;
import dev.kride.minecraft.core.Catalog;
import dev.kride.minecraft.core.HttpKrideBackend;
import dev.kride.minecraft.core.KrideBackend;
import dev.kride.minecraft.core.PlayerBlocks;
import dev.kride.minecraft.core.PlotLayout;
import dev.kride.minecraft.core.PlotRegistry;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

/**
 * KRIDE 블록 기념품 플러그인.
 * /kride <코드> : 웹에서 받은 연결 코드로 KRIDE 계정을 잇고 내 자리에 블록을 세운다.
 * /kride        : 내 블록을 새로 받아 세우고 내 자리로 간다.
 * 이어진 사람이 접속하면 새로 받은 블록을 알아서 세운다. 전시 월드에서는 운영자만 블록을 놓거나 부술 수 있다.
 */
public class KridePlugin extends JavaPlugin implements Listener {
    private static final long CATALOG_FRESH_MS = 5 * 60_000L;
    private static final long COOLDOWN_MS = 5_000L;

    private KrideBackend backend;
    private PlotRegistry plots;
    private PlotBuilder builder;
    private PlotLayout layout;
    private BuildPlan.Floors floors;
    private String worldName;
    private Catalog catalog;
    private long catalogAt;
    /** 지금 세우는 중인 사람. 겹쳐 세우지 않는다. */
    private final Set<UUID> busy = new HashSet<>();
    /** 세우는 중에 다시 요청한 사람. 끝나면 한 번 더 세운다(접속하자마자 코드를 입력한 경우). */
    private final Set<UUID> again = new HashSet<>();
    private final Map<UUID, Long> lastUse = new HashMap<>();
    /** 이번에 서버가 켜진 뒤 그 사람 자리에 세운 칸 수. 모르면 모든 칸을 비우고 세운다. */
    private final Map<UUID, Integer> builtSlots = new HashMap<>();

    /** 시험에서 흉내 낸 서버를 넣는다. onEnable 전에 부른다. */
    static KrideBackend backendForTest;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        worldName = getConfig().getString("world", "kride");
        layout = new PlotLayout(getConfig().getInt("base-y", -60));
        floors = new BuildPlan.Floors(
                getConfig().getString("floor.located", BuildPlan.Floors.DEFAULT.located()),
                getConfig().getString("floor.visit-check", BuildPlan.Floors.DEFAULT.visitCheck()),
                getConfig().getString("floor.photo", BuildPlan.Floors.DEFAULT.photo()));
        builder = new PlotBuilder(this, getConfig().getInt("blocks-per-tick", 4000));
        try {
            plots = new PlotRegistry(getDataFolder().toPath().resolve("plots.properties"));
        } catch (IOException e) {
            getLogger().log(Level.SEVERE, "plots.properties 를 읽지 못했습니다. 플러그인을 끕니다.", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        backend = backendForTest != null ? backendForTest : configuredBackend();
        if (backend == null) getLogger().warning("config.yml 의 api-base-url 과 api-token 을 채워야 KRIDE 와 이어집니다.");
        getServer().getPluginManager().registerEvents(this, this);
    }

    private KrideBackend configuredBackend() {
        String url = getConfig().getString("api-base-url", ""), token = getConfig().getString("api-token", "");
        if (url == null || url.isBlank() || token == null || token.isBlank()) return null;
        try {
            return new HttpKrideBackend(url, token);
        } catch (IllegalArgumentException e) {
            getLogger().warning("config.yml 의 api-base-url 이 주소 모양이 아닙니다.");
            return null;
        }
    }

    private World world() {
        World world = Bukkit.getWorld(worldName);
        return world != null ? world : new WorldCreator(worldName).type(WorldType.FLAT).generateStructures(false).createWorld();
    }

    private static Component note(String text) { return Component.text("[KRIDE] " + text, NamedTextColor.GRAY); }
    private static Component good(String text) { return Component.text("[KRIDE] " + text, NamedTextColor.GREEN); }
    private static Component bad(String text) { return Component.text("[KRIDE] " + text, NamedTextColor.RED); }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("게임 안에서 쓰는 명령입니다.");
            return true;
        }
        if (backend == null) {
            player.sendMessage(bad("아직 KRIDE 와 이어지지 않은 서버예요. 운영자에게 알려 주세요."));
            return true;
        }
        long now = System.currentTimeMillis();
        Long last = lastUse.get(player.getUniqueId());
        if (last != null && now - last < COOLDOWN_MS) {
            player.sendMessage(note("잠시 후 다시 해 주세요."));
            return true;
        }
        lastUse.put(player.getUniqueId(), now);

        if (args.length == 0) {
            refresh(player, true, true);
            return true;
        }
        String code = args[0].strip().toUpperCase(Locale.ROOT);
        if (args.length != 1 || !code.matches("[A-Z0-9]{8}")) {
            player.sendMessage(bad("연결 코드는 8글자예요. KRIDE 도감 화면에서 받은 코드를 /kride 코드 로 입력해 주세요."));
            return true;
        }
        UUID id = player.getUniqueId();
        String name = player.getName();
        player.sendMessage(note("연결 코드를 확인하는 중이에요…"));
        Bukkit.getScheduler().runTaskAsynchronously(this, () -> {
            KrideBackend.LinkResult result = backend.link(code, id, name);
            Bukkit.getScheduler().runTask(this, () -> {
                Player online = Bukkit.getPlayer(id);
                if (online == null) return;
                switch (result) {
                    case LINKED -> {
                        online.sendMessage(good("KRIDE 계정과 이어졌어요. 내 블록을 세울게요."));
                        refresh(online, true, true);
                    }
                    case WRONG_CODE -> online.sendMessage(bad("코드가 틀렸거나 시간이 지났어요. KRIDE 도감 화면에서 코드를 새로 받아 주세요."));
                    case NOT_OPEN -> online.sendMessage(bad("지금은 연결할 수 없어요. 운영자에게 알려 주세요."));
                    case FAILED -> online.sendMessage(bad("KRIDE 서버에 연결하지 못했어요. 잠시 후 다시 해 주세요."));
                }
            });
        });
        return true;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (backend != null) refresh(event.getPlayer(), false, false);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        lastUse.remove(event.getPlayer().getUniqueId());
        again.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (protectedFrom(event.getPlayer(), event.getBlock().getWorld())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (protectedFrom(event.getPlayer(), event.getBlock().getWorld())) event.setCancelled(true);
    }

    private boolean protectedFrom(Player player, World world) {
        return world.getName().equals(worldName) && !player.hasPermission("kride.build");
    }

    /**
     * 그 사람의 블록을 KRIDE 에서 받아 자리에 세운다.
     * talk: 진행 상황과 "이어지지 않음"을 알려 줄지(접속할 때는 조용히). teleport: 끝나면 자리로 옮길지.
     */
    private void refresh(Player player, boolean talk, boolean teleport) {
        UUID id = player.getUniqueId();
        if (!busy.add(id)) {
            if (talk) again.add(id);
            return;
        }
        Bukkit.getScheduler().runTaskAsynchronously(this, () -> {
            Optional<PlayerBlocks> blocks;
            Catalog shapes;
            try {
                blocks = backend.blocks(id);
                shapes = blocks.isPresent() ? freshCatalog() : null;
            } catch (RuntimeException e) {
                getLogger().warning("KRIDE 서버에서 블록을 받지 못했습니다: " + e.getMessage());
                Bukkit.getScheduler().runTask(this, () -> {
                    finish(id);
                    Player online = Bukkit.getPlayer(id);
                    if (online != null && talk) online.sendMessage(bad("KRIDE 서버에 연결하지 못했어요. 잠시 후 다시 해 주세요."));
                });
                return;
            }
            Bukkit.getScheduler().runTask(this, () -> apply(id, blocks.orElse(null), shapes, talk, teleport));
        });
    }

    /** 세우기가 끝났다. 그사이 다시 요청이 있었으면 한 번 더 세운다. */
    private void finish(UUID id) {
        busy.remove(id);
        Player player = again.remove(id) ? Bukkit.getPlayer(id) : null;
        if (player != null) refresh(player, true, true);
    }

    private synchronized Catalog freshCatalog() {
        long now = System.currentTimeMillis();
        if (catalog == null || now - catalogAt > CATALOG_FRESH_MS) {
            catalog = backend.catalog();
            catalogAt = now;
        }
        return catalog;
    }

    private void apply(UUID id, PlayerBlocks blocks, Catalog shapes, boolean talk, boolean teleport) {
        Player player = Bukkit.getPlayer(id);
        if (player == null || blocks == null) {
            if (player != null && talk && !again.contains(id)) player.sendMessage(note("아직 KRIDE 계정과 이어지지 않았어요. KRIDE 도감 화면에서 연결 코드를 받아 /kride 코드 로 입력해 주세요."));
            finish(id);
            return;
        }
        int plot;
        try {
            plot = plots.assign(id);
        } catch (IOException e) {
            finish(id);
            getLogger().log(Level.SEVERE, "자리 번호를 저장하지 못했습니다.", e);
            if (talk) player.sendMessage(bad("자리를 만들지 못했어요. 운영자에게 알려 주세요."));
            return;
        }
        World world = world();
        BuildPlan plan = BuildPlan.of(plot, layout, shapes, blocks, floors);
        int clear = Math.max(plan.built(), builtSlots.getOrDefault(id, PlotLayout.SLOTS));
        if (talk) player.sendMessage(note("블록 " + plan.built() + "개를 세우는 중이에요…"));
        builder.build(world, layout, plan, clear, () -> {
            builtSlots.put(id, plan.built());
            Player online = Bukkit.getPlayer(id);
            if (online == null) { finish(id); return; }
            if (teleport) online.teleport(new Location(world, layout.plotX(plot) + 2.5, layout.floorY() + 1, layout.plotZ(plot) - 2.5, 0f, 0f));
            if (talk || plan.built() > 0) {
                String more = plan.skipped() > 0 ? " (자리가 모자라 " + plan.skipped() + "개는 세우지 못했어요)" : "";
                online.sendMessage(good("내 자리에 블록 " + plan.built() + "개를 세웠어요." + more + (teleport ? "" : " /kride 로 내 자리에 갈 수 있어요.")));
            }
            finish(id);
        });
    }
}
