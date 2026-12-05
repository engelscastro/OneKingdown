package grouponekingdown.onekingdown.structure;

public enum BuildableStructure {
    // nome, arquivo .nbt, sizeX, sizeY, sizeZ, yOffset, tempoSeg, tierMinimo, madeiraBase, minerioBase, isPerimeterWall
    CITY_WALL("Muralha da Cidade", "", 120, 7, 120, 0, 35, 1, 30, 50, true),
    FARM_NV2("Fazenda Nv.2", "farm_house_nv2_by_potatoplaysgames", 15, 10, 15, 0, 8, 2, 20, 10, false),
    CASTLE_NV3("Castelo Nv.3", "castelo_nv3", 25, 22, 25, -1, 25, 3, 45, 40, false),
    FARM_NV4("Fazenda Nv.4", "farm_house_nv4_by_norcik1", 21, 14, 21, 0, 15, 4, 35, 20, false);

    public final String displayName;
    public final String nbtName;
    public final int sizeX;
    public final int sizeY;
    public final int sizeZ;
    public final int yOffset;
    public final int buildTimeSeconds;
    public final int requiredTier;
    public final int baseWoodCost;
    public final int baseOreCost;
    public final boolean perimeterWall;

    BuildableStructure(String displayName, String nbtName, int sizeX, int sizeY, int sizeZ,
                       int yOffset, int buildTimeSeconds, int requiredTier,
                       int baseWoodCost, int baseOreCost, boolean perimeterWall) {
        this.displayName = displayName;
        this.nbtName = nbtName;
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
        this.yOffset = yOffset;
        this.buildTimeSeconds = buildTimeSeconds;
        this.requiredTier = requiredTier;
        this.baseWoodCost = baseWoodCost;
        this.baseOreCost = baseOreCost;
        this.perimeterWall = perimeterWall;
    }

    public boolean isUnlockedFor(int kingdomTier) {
        return Math.max(1, kingdomTier) >= this.requiredTier;
    }

    public int getWoodCost(int kingdomTier) {
        return baseWoodCost * Math.max(1, kingdomTier);
    }

    public int getOreCost(int kingdomTier) {
        return baseOreCost * Math.max(1, kingdomTier);
    }

    public static BuildableStructure byOrdinal(int idx) {
        BuildableStructure[] values = values();
        if (idx < 0 || idx >= values.length) return CITY_WALL;
        return values[idx];
    }
}