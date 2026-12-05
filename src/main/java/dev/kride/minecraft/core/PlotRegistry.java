package dev.kride.minecraft.core;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;
import java.util.UUID;

/**
 * 누가 몇 번 자리를 쓰는지 적어 두는 파일(plots.properties). 한 번 받은 자리 번호는 바뀌지 않는다.
 * 파일에는 게임 계정 번호와 자리 번호만 있다.
 */
public final class PlotRegistry {
    private final Path file;
    private final Properties plots = new Properties();
    private int next;

    public PlotRegistry(Path file) throws IOException {
        this.file = file;
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) { plots.load(reader); }
        }
        for (String key : plots.stringPropertyNames()) {
            try {
                next = Math.max(next, Integer.parseInt(plots.getProperty(key).strip()) + 1);
            } catch (NumberFormatException broken) {
                plots.remove(key);
            }
        }
    }

    /** 이미 받은 자리가 있으면 그 번호(없으면 -1). */
    public synchronized int find(UUID player) {
        String value = plots.getProperty(player.toString());
        return value == null ? -1 : Integer.parseInt(value.strip());
    }

    /** 자리 번호. 처음이면 새 번호를 주고 파일에 적는다. */
    public synchronized int assign(UUID player) throws IOException {
        int found = find(player);
        if (found >= 0) return found;
        int plot = next++;
        plots.setProperty(player.toString(), Integer.toString(plot));
        Path temp = file.resolveSibling(file.getFileName() + ".tmp");
        if (file.getParent() != null) Files.createDirectories(file.getParent());
        try (Writer writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) { plots.store(writer, "KRIDE plots: player uuid = plot number"); }
        Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        return plot;
    }
}
