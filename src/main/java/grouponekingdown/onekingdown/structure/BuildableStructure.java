package grouponekingdown.onekingdown.structure;

public enum BuildableStructure {
    // nome, arquivo .nbt, sizeX, sizeY, sizeZ, yOffset, tempoSeg, eraMinima, madeiraBase, minerioBase, isPerimeterWall
    WOOD_WALL("Muralha de Madeira", "", 120, 5, 120, 0, 25, 1, 40, 0, true),
    HOUSE_NV1("Casa Nv.1", "casa_nv1", 11, 9, 11, 0, 6, 1, 15, 5, false),
    CASTLE_NV1("Castelo Nv.1", "castelo_nv1", 17, 16, 17, 0, 15, 1, 30, 20, false),
    MINA_NV1("Mina Nv.1", "mina_nv1", 13, 10, 13, -6, 10, 1, 20, 10, false),
    FARM_NV1("Fazenda Nv.1", "fazenda_nv1", 13, 10, 13, 0, 8, 1, 15, 5, false),
    CARPENTER_NV1("Carpintaria Nv.1", "carpintaria_nv1", 13, 10, 13, 0, 8, 1, 15, 5, false),
    IGREJA_NV1("Igreja Nv.1", "igreja_nv1", 13, 15, 15, 0, 12, 1, 25, 15, false),
    CASTLE_NV2("Castelo Nv.2", "castelo_nv2", 21, 19, 21, 0, 20, 2, 40, 30, false),
    MINA_NV2("Mina Nv.2", "mina_nv2", 15, 12, 15, -7, 14, 2, 30, 20, false),
    FARM_NV2("Fazenda Nv.2", "fazenda_nv2", 15, 12, 15, 0, 10, 2, 20, 10, false),
    CARPENTER_NV2("Carpintaria Nv.2", "carpintaria_nv2", 15, 12, 15, 0, 10, 2, 20, 10, false),
    STABLE_NV2("Estábulo Nv.2", "estabulo_nv2", 13, 9, 13, 0, 10, 2, 20, 10, false),
    TORRE_VIGIA_NV2("Torre de Vigia Nv.2", "torre_vigia_nv2", 9, 16, 9, 0, 12, 2, 35, 25, false),
    TORRE_MAGO("Torre do Mago", "torre_mago", 11, 20, 11, 0, 14, 3, 30, 20, false),
    IGREJA_NV2("Igreja Nv.2", "igreja_nv2", 15, 18, 19, 0, 16, 2, 40, 30, false),
    CITY_WALL("Muralha de Pedra", "", 120, 7, 120, 0, 35, 3, 30, 50, true),
    CASTLE_NV3("Castelo Nv.3", "castelo_nv3", 25, 22, 25, 0, 25, 3, 45, 40, false),
    MINA_NV3("Mina Nv.3", "mina_nv3", 17, 14, 17, -8, 18, 3, 45, 35, false),
    FARM_NV3("Fazenda Nv.3", "fazenda_nv3", 17, 14, 17, 0, 14, 3, 30, 15, false),
    CARPENTER_NV3("Carpintaria Nv.3", "carpintaria_nv3", 17, 14, 17, 0, 14, 3, 30, 15, false),
    STABLE_NV3("Estábulo Nv.3", "estabulo_nv3", 15, 10, 15, 0, 12, 3, 25, 10, false),
    WORKSHOP_NV3("Oficina Nv.3", "workshop_nv3", 17, 12, 17, 0, 14, 3, 30, 15, false),
    CASTLE_NV4("Castelo Nv.4", "castelo_nv4", 31, 28, 31, 0, 35, 4, 60, 55, false),
    FARM_NV4("Fazenda Nv.4", "farm_house_nv4_by_norcik1", 21, 14, 21, 0, 15, 4, 35, 20, false),
    CASTLE_NV5("Castelo Nv.5", "castelo_nv5", 37, 34, 37, 0, 45, 5, 80, 75, false),
    FARM_NV5("Fazenda Nv.5", "farm_house_nv5", 25, 16, 25, 0, 20, 5, 45, 25, false),
    DARK_FORTRESS("Fortaleza Sombria", "dark_fortress_by_matheus", 45, 36, 45, 0, 55, 5, 100, 90, false);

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
        if (idx < 0 || idx >= values.length) return WOOD_WALL;
        return values[idx];
    }
}
