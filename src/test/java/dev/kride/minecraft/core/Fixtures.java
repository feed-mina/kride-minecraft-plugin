package dev.kride.minecraft.core;

/** 시험에서 쓰는 KRIDE 서버의 답 흉내. 실제 서버(KMovement)의 답 모양과 같다. */
public final class Fixtures {
    private Fixtures() {}

    public static final String CATALOG = """
            {"version":1,
             "palette":[{"block":"minecraft:white_concrete","color":"#cfd5d6"},{"block":"minecraft:red_concrete","color":"#8e2121"},
                        {"block":"minecraft:black_concrete","color":"#080a0f"},{"block":"not a block","color":"#000000"},{"block":"minecraft:x","color":"red"}],
             "shapes":{
               "gate":{"name":"일주문","size":[2,2,1],"palette":["#8e2121","#ffffff"],"voxels":[[0,0,0,0],[1,0,0,0],[0,1,0,1]],
                       "materials":["minecraft:red_concrete","minecraft:white_concrete"]},
               "broken":{"name":"깨진 모양","size":[1,1,1],"voxels":[[5,0,0,0]],"materials":["minecraft:stone"]},
               "huge":{"name":"너무 큼","size":[17,1,1],"voxels":[[0,0,0,0]],"materials":["minecraft:stone"]}
             }}""";

    public static final String BLOCKS = """
            {"status":"success","data":{
              "souvenirs":[
                {"placeKey":"kride-media-1","blockId":"gate","title":"조계사","collectedAtMs":1800000000000,"verifiedBy":"LOCATION"},
                {"placeKey":"kride-media-2","blockId":"gate","title":"북악팔각정","collectedAtMs":1800000000001,"verifiedBy":"VISIT_CHECK"},
                {"placeKey":"kride-media-3","blockId":"unknown","title":"모르는 모양","collectedAtMs":1,"verifiedBy":"LOCATION"},
                {"placeKey":"kride-media-4","title":"번호 없음"}
              ],
              "photoBlocks":[
                {"clientId":"photo-a","name":"작은 집","size":[2,1,1],"palette":["#f0f0f0","#101010"],"voxels":[[0,0,0,0],[1,0,0,1]],"madeAtMs":1800000000002},
                {"clientId":"photo-bad","name":"깨진 집","size":[1,1,1],"palette":["#f0f0f0"],"voxels":[[0,0,0,3]],"madeAtMs":1}
              ]}}""";
}
