package grouponekingdown.onekingdown.structure;

public enum BuildableStructure {
    // nome, arquivo .nbt, sizeX, sizeY, sizeZ, yOffset, tempoDeConstrucaoEmSegundos
    FARM_NV2("Fazenda Nv.2", "farm_house_nv2_by_potatoplaysgames", 15, 10, 15, 0, 8),
    FARM_NV4("Fazenda Nv.4", "farm_house_nv4_by_norcik1", 21, 14, 21, 0, 15),
    CASTLE_NV3("Castelo Nv.3", "castelo_nv3", 25, 22, 25, -1, 25);

    public final String displayName;
    public final String nbtName;
    public final int sizeX;
    public final int sizeY;
    public final int sizeZ;
    public final int yOffset;
    public final int buildTimeSeconds;

    BuildableStructure(String displayName, String nbtName, int sizeX, int sizeY, int sizeZ, int yOffset, int buildTimeSeconds) {
        this.displayName = displayName;
        this.nbtName = nbtName;
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
        this.yOffset = yOffset;
        this.buildTimeSeconds = buildTimeSeconds;
    }

    public static BuildableStructure byOrdinal(int idx) {
        BuildableStructure[] values = values();
        if (idx < 0 || idx >= values.length) return FARM_NV2;
        return values[idx];
    }
}