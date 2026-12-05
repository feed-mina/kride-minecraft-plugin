package dev.kride.minecraft.core;

import java.util.List;
import java.util.Map;

/**
 * KRIDE 웹의 공개 자료(/api/kride/minecraft/catalog).
 * shapes 는 도감에서 받는 블록의 모양, palette 는 색을 마인크래프트 블록으로 바꾸는 색 대응표다.
 */
public record Catalog(Map<String, BlockShape> shapes, List<PaletteEntry> palette) {
    public record PaletteEntry(String block, int red, int green, int blue) {}

    public static final String FALLBACK_BLOCK = "minecraft:stone";

    public Catalog {
        shapes = Map.copyOf(shapes);
        palette = List.copyOf(palette);
    }

    /**
     * '#rrggbb' 에 가장 가까운 마인크래프트 블록 이름. KRIDE 웹(lib/blocks/minecraftPalette.ts)과 같은 식이다.
     * 색 대응표가 비었거나 색이 잘못됐으면 돌(FALLBACK_BLOCK).
     */
    public String nearestBlock(String hex) {
        int[] rgb = parseHex(hex);
        if (rgb == null || palette.isEmpty()) return FALLBACK_BLOCK;
        double r = rgb[0] / 255.0, g = rgb[1] / 255.0, b = rgb[2] / 255.0;
        String best = FALLBACK_BLOCK;
        double bestDistance = Double.MAX_VALUE;
        for (PaletteEntry entry : palette) {
            double pr = entry.red() / 255.0, pg = entry.green() / 255.0, pb = entry.blue() / 255.0;
            double mean = (r + pr) / 2;
            double distance = (2 + mean) * (r - pr) * (r - pr) + 4 * (g - pg) * (g - pg) + (3 - mean) * (b - pb) * (b - pb);
            if (distance < bestDistance) { bestDistance = distance; best = entry.block(); }
        }
        return best;
    }

    /** '#rrggbb' → {빨강, 초록, 파랑} (0~255). 모양이 아니면 null. */
    public static int[] parseHex(String hex) {
        if (hex == null || !hex.matches("#[0-9a-fA-F]{6}")) return null;
        int n = Integer.parseInt(hex.substring(1), 16);
        return new int[] { (n >> 16) & 255, (n >> 8) & 255, n & 255 };
    }
}
