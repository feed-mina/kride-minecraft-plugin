package dev.kride.minecraft.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * KRIDE 서버의 답(JSON)을 읽는다. 바깥에서 온 값이라 하나씩 검사하고, 어긋난 블록은 그 블록만 건너뛴다.
 * 답 전체가 읽을 수 없는 모양이면 IllegalArgumentException.
 */
public final class KrideJson {
    private KrideJson() {}

    /** GET /api/kride/minecraft/catalog 의 답. */
    public static Catalog catalog(String body) {
        JsonObject root = object(parse(body));
        List<Catalog.PaletteEntry> palette = new ArrayList<>();
        for (JsonElement item : array(root.get("palette"))) {
            if (!item.isJsonObject()) continue;
            String block = text(item.getAsJsonObject().get("block"));
            int[] rgb = Catalog.parseHex(text(item.getAsJsonObject().get("color")));
            if (isBlockName(block) && rgb != null) palette.add(new Catalog.PaletteEntry(block, rgb[0], rgb[1], rgb[2]));
        }
        Map<String, BlockShape> shapes = new LinkedHashMap<>();
        JsonElement rawShapes = root.get("shapes");
        if (rawShapes != null && rawShapes.isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : rawShapes.getAsJsonObject().entrySet()) {
                try {
                    JsonObject shape = object(entry.getValue());
                    List<String> materials = new ArrayList<>();
                    for (JsonElement m : array(shape.get("materials"))) materials.add(isBlockName(text(m)) ? text(m) : Catalog.FALLBACK_BLOCK);
                    int[] size = size(shape.get("size"));
                    shapes.put(entry.getKey(), new BlockShape(text(shape.get("name")), size[0], size[1], size[2], materials, voxels(shape.get("voxels"))));
                } catch (RuntimeException skipped) {
                    // 이 모양 하나만 건너뛴다.
                }
            }
        }
        return new Catalog(shapes, palette);
    }

    /** GET /api/v1/game/minecraft/players/{uuid}/blocks 의 답 ({ data: { souvenirs, photoBlocks } }). */
    public static PlayerBlocks playerBlocks(String body) {
        JsonObject data = object(object(parse(body)).get("data"));
        List<PlayerBlocks.Souvenir> souvenirs = new ArrayList<>();
        for (JsonElement item : array(data.get("souvenirs"))) {
            try {
                JsonObject s = object(item);
                String placeKey = text(s.get("placeKey")), blockId = text(s.get("blockId")), title = text(s.get("title"));
                if (placeKey == null || blockId == null || title == null) continue;
                souvenirs.add(new PlayerBlocks.Souvenir(placeKey, blockId, title, "LOCATION".equals(text(s.get("verifiedBy"))), number(s.get("collectedAtMs"))));
            } catch (RuntimeException skipped) {
                // 이 블록 하나만 건너뛴다.
            }
        }
        List<PlayerBlocks.PhotoBlock> photoBlocks = new ArrayList<>();
        for (JsonElement item : array(data.get("photoBlocks"))) {
            try {
                JsonObject p = object(item);
                String id = text(p.get("clientId")), name = text(p.get("name"));
                int[] size = size(p.get("size"));
                List<String> palette = new ArrayList<>();
                for (JsonElement c : array(p.get("palette"))) palette.add(text(c));
                List<int[]> voxels = voxels(p.get("voxels"));
                if (id == null || name == null || palette.isEmpty()) continue;
                // 크기와 칸을 BlockShape 의 규칙으로 한 번 검사한다(색 이름 자리는 임시로 채운다).
                new BlockShape(name, size[0], size[1], size[2], palette.stream().map(c -> Catalog.FALLBACK_BLOCK).toList(), voxels);
                photoBlocks.add(new PlayerBlocks.PhotoBlock(id, name, size[0], size[1], size[2], palette, voxels, number(p.get("madeAtMs"))));
            } catch (RuntimeException skipped) {
                // 이 블록 하나만 건너뛴다.
            }
        }
        return new PlayerBlocks(souvenirs, photoBlocks);
    }

    private static JsonElement parse(String body) {
        try {
            return JsonParser.parseString(body == null ? "" : body);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Answer is not JSON", e);
        }
    }

    private static JsonObject object(JsonElement value) {
        if (value == null || !value.isJsonObject()) throw new IllegalArgumentException("Expected an object");
        return value.getAsJsonObject();
    }

    private static JsonArray array(JsonElement value) {
        return value != null && value.isJsonArray() ? value.getAsJsonArray() : new JsonArray();
    }

    private static String text(JsonElement value) {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) return null;
        String text = value.getAsString().strip();
        return text.isEmpty() ? null : text;
    }

    private static long number(JsonElement value) {
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber() ? value.getAsLong() : 0L;
    }

    private static int whole(JsonElement value) {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException("Expected a number");
        double number = value.getAsDouble();
        if (number != Math.rint(number) || Math.abs(number) > 1_000_000) throw new IllegalArgumentException("Expected a whole number");
        return (int) number;
    }

    private static int[] size(JsonElement value) {
        JsonArray size = array(value);
        if (size.size() != 3) throw new IllegalArgumentException("size must be 3 numbers");
        return new int[] { whole(size.get(0)), whole(size.get(1)), whole(size.get(2)) };
    }

    private static List<int[]> voxels(JsonElement value) {
        JsonArray raw = array(value);
        if (raw.size() > BlockShape.MAX_SIDE * BlockShape.MAX_SIDE * BlockShape.MAX_SIDE) throw new IllegalArgumentException("Too many voxels");
        List<int[]> voxels = new ArrayList<>(raw.size());
        for (JsonElement item : raw) {
            JsonArray v = array(item);
            if (v.size() != 4) throw new IllegalArgumentException("voxel must be 4 numbers");
            voxels.add(new int[] { whole(v.get(0)), whole(v.get(1)), whole(v.get(2)), whole(v.get(3)) });
        }
        return voxels;
    }

    private static boolean isBlockName(String value) {
        return value != null && value.matches("minecraft:[a-z0-9_]{1,60}");
    }
}
