package dev.kride.minecraft.core;

import java.util.List;

/** 한 플레이어가 KRIDE 에서 가진 블록. */
public record PlayerBlocks(List<Souvenir> souvenirs, List<PhotoBlock> photoBlocks) {
    /** 성지에서 받은 블록. 모양은 Catalog 의 blockId 로 찾는다. located 는 현장에서 위치로 확인하고 받았는지. */
    public record Souvenir(String placeKey, String blockId, String title, boolean located, long collectedAtMs) {}

    /** 사진으로 만든 블록. 색(palette)은 Catalog 의 색 대응표로 바꾼다. */
    public record PhotoBlock(String id, String name, int sizeX, int sizeY, int sizeZ, List<String> palette, List<int[]> voxels, long madeAtMs) {}

    public PlayerBlocks {
        souvenirs = List.copyOf(souvenirs);
        photoBlocks = List.copyOf(photoBlocks);
    }
}
