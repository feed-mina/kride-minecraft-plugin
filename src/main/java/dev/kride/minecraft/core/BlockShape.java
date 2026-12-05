package dev.kride.minecraft.core;

import java.util.List;

/**
 * 블록 기념품 한 개의 모양. KRIDE 웹과 같은 좌표다: x 가로, y 높이(위쪽), z 깊이.
 * materials 는 색 번호와 같은 순서의 마인크래프트 블록 이름("minecraft:red_concrete")이다.
 */
public record BlockShape(String name, int sizeX, int sizeY, int sizeZ, List<String> materials, List<int[]> voxels) {
    /** 한 변과 높이의 최대 칸 수. 이보다 큰 모양은 자리(Slot)에 들어가지 않아 받지 않는다. */
    public static final int MAX_SIDE = 16;

    public BlockShape {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("name is required");
        if (sizeX < 1 || sizeX > MAX_SIDE || sizeY < 1 || sizeY > MAX_SIDE || sizeZ < 1 || sizeZ > MAX_SIDE) throw new IllegalArgumentException("size is out of range");
        if (materials == null || materials.isEmpty()) throw new IllegalArgumentException("materials are required");
        if (voxels == null || voxels.isEmpty() || voxels.size() > sizeX * sizeY * sizeZ) throw new IllegalArgumentException("voxels are out of range");
        for (int[] v : voxels) {
            if (v == null || v.length != 4 || v[0] < 0 || v[0] >= sizeX || v[1] < 0 || v[1] >= sizeY || v[2] < 0 || v[2] >= sizeZ
                    || v[3] < 0 || v[3] >= materials.size()) throw new IllegalArgumentException("voxel is out of range");
        }
        materials = List.copyOf(materials);
        voxels = List.copyOf(voxels);
    }
}
