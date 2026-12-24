package grouponekingdown.onekingdown.structure;

public enum BuildableStructure {
    // nome, arquivo .nbt, sizeX, sizeY, sizeZ, yOffset, tempoSeg, nivelEstrutura, eraMinima, madeira, pedra, ouro, isPerimeterWall
    WOOD_WALL("Muralha de Madeira Nv.1", "", 120, 5, 120, 0, 25, 1, 1, 1200, 0, 0, true),
    WALL_NV2("Muralha Reforçada Nv.2", "", 120, 6, 120, 0, 30, 2, 2, 1600, 300, 0, true),
    CITY_WALL("Muralha de Pedra Nv.3", "", 120, 7, 120, 0, 35, 3, 3, 300, 1200, 0, true),
    WALL_NV4("Muralha Imperial Nv.4", "", 120, 8, 120, 0, 40, 4, 4, 500, 2000, 0, true),

    HOUSE_NV1("Casa Nv.1", "casa_nv1", 11, 9, 11, 0, 6, 1, 1, 100, 70, 0, false),
    HOUSE_NV2("Casa Nv.2", "casa_nv2", 13, 11, 13, 0, 10, 2, 2, 100, 200, 0, false),

    CASTLE_NV1("Castelo Nv.1", "castelo_nv1", 17, 16, 17, 0, 15, 1, 1, 600, 200, 0, false),
    CASTLE_NV2("Castelo Nv.2", "castelo_nv2", 21, 19, 21, 0, 20, 2, 2, 600, 800, 0, false),
    CASTLE_NV3("Castelo Nv.3", "castelo_nv3", 25, 22, 25, 0, 25, 3, 3, 700, 1600, 100, false),
    CASTLE_NV4("Castelo Nv.4", "castelo_nv4", 31, 28, 31, 0, 35, 4, 4, 700, 2000, 200, false),
    CASTLE_NV5("Castelo Nv.5", "castelo_nv5", 37, 34, 37, 0, 45, 5, 5, 800, 2500, 200, false),

    BARRACKS_NV1("Quartel Nv.1", "quartel_nv1", 13, 10, 13, 0, 10, 1, 1, 300, 0, 0, false),
    BARRACKS_NV2("Quartel Nv.2", "quartel_nv2", 15, 12, 15, 0, 14, 2, 2, 500, 500, 0, false),
    BARRACKS_NV3("Quartel Nv.3", "quartel_nv3", 17, 14, 17, 0, 18, 3, 3, 700, 1000, 0, false),

    MINA_NV1("Mina Nv.1", "mina_nv1", 13, 10, 13, -6, 10, 1, 1, 200, 500, 0, false),
    MINA_NV2("Mina Nv.2", "mina_nv2", 15, 12, 15, -7, 14, 2, 2, 300, 700, 0, false),
    MINA_NV3("Mina Nv.3", "mina_nv3", 17, 14, 17, -8, 18, 3, 3, 500, 1000, 0, false),

    FARM_NV1("Fazenda Nv.1", "fazenda_nv1", 13, 10, 13, 0, 8, 1, 1, 200, 0, 0, false),
    FARM_NV2("Fazenda Nv.2", "fazenda_nv2", 15, 12, 15, 0, 10, 2, 2, 400, 100, 0, false),
    FARM_NV3("Fazenda Nv.3", "fazenda_nv3", 17, 14, 17, 0, 14, 3, 3, 700, 300, 0, false),
    FARM_NV4("Fazenda Nv.4", "farm_house_nv4_by_norcik1", 21, 14, 21, 0, 15, 4, 4, 900, 500, 0, false),
    FARM_NV5("Fazenda Nv.5", "farm_house_nv5", 25, 16, 25, 0, 20, 5, 5, 1200, 800, 0, false),

    CARPENTER_NV1("Carpintaria Nv.1", "carpintaria_nv1", 13, 10, 13, 0, 8, 1, 1, 200, 50, 0, false),
    CARPENTER_NV2("Carpintaria Nv.2", "carpintaria_nv2", 15, 12, 15, 0, 10, 2, 2, 400, 100, 0, false),
    CARPENTER_NV3("Carpintaria Nv.3", "carpintaria_nv3", 17, 14, 17, 0, 14, 3, 3, 600, 400, 0, false),

    IGREJA_NV1("Igreja Nv.1", "igreja_nv1", 13, 15, 15, 0, 12, 1, 1, 300, 200, 0, false),
    IGREJA_NV2("Igreja Nv.2", "igreja_nv2", 15, 18, 19, 0, 16, 2, 2, 300, 700, 100, false),

    TORRE_VIGIA_NV2("Torre de Vigia Nv.2", "torre_vigia_nv2", 9, 16, 9, 0, 12, 2, 2, 600, 0, 0, false),
    TORRE_VIGIA_NV3("Torre de Vigia Nv.3", "torre_vigia_nv3", 11, 18, 11, 0, 16, 3, 3, 600, 600, 0, false),

    STABLE_NV2("Estábulo Nv.2", "estabulo_nv2", 13, 9, 13, 0, 10, 2, 2, 300, 100, 0, false),
    STABLE_NV3("Estábulo Nv.3", "estabulo_nv3", 15, 10, 15, 0, 12, 3, 3, 400, 400, 0, false),

    TORRE_MAGO("Torre do Mago Nv.3", "torre_mago", 11, 20, 11, 0, 14, 3, 3, 0, 800, 0, false),
    WORKSHOP_NV3("Oficina Nv.3", "workshop_nv3", 17, 12, 17, 0, 14, 3, 3, 400, 300, 0, false),
    DARK_FORTRESS("Fortaleza Sombria", "dark_fortress_by_matheus", 45, 36, 45, 0, 55, 5, 5, 1500, 2500, 300, false);

    public final String displayName;
    public final String nbtName;
    public final int sizeX;
    public final int sizeY;
    public final int sizeZ;
    public final int yOffset;
    public final int buildTimeSeconds;
    public final int structureLevel;
    public final int requiredTier;
    public final int baseWoodCost;
    public final int baseStoneCost;
    public final int baseGoldCost;
    public final int baseOreCost;
    public final boolean perimeterWall;

    BuildableStructure(String displayName, String nbtName, int sizeX, int sizeY, int sizeZ,
                       int yOffset, int buildTimeSeconds, int structureLevel, int requiredTier,
                       int baseWoodCost, int baseStoneCost, int baseGoldCost, boolean perimeterWall) {
        this.displayName = displayName;
        this.nbtName = nbtName;
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
        this.yOffset = yOffset;
        this.buildTimeSeconds = buildTimeSeconds;
        this.structureLevel = structureLevel;
        this.requiredTier = requiredTier;
        this.baseWoodCost = baseWoodCost;
        this.baseStoneCost = baseStoneCost;
        this.baseGoldCost = baseGoldCost;
        this.baseOreCost = baseStoneCost;
        this.perimeterWall = perimeterWall;
    }

    public boolean isUnlockedFor(int kingdomTier) {
        return Math.max(1, kingdomTier) >= this.requiredTier;
    }

    public int getWoodCost(int kingdomTier) {
        return baseWoodCost;
    }

    public int getStoneCost() {
        return baseStoneCost;
    }

    public int getGoldCost() {
        return baseGoldCost;
    }

    public int getOreCost(int kingdomTier) {
        return baseStoneCost;
    }

    public int getUpgradeWoodCost(BuildableStructure current) {
        return current == null ? baseWoodCost : Math.max(0, this.baseWoodCost - current.baseWoodCost);
    }

    public int getUpgradeStoneCost(BuildableStructure current) {
        return current == null ? baseStoneCost : Math.max(0, this.baseStoneCost - current.baseStoneCost);
    }

    public int getUpgradeGoldCost(BuildableStructure current) {
        return current == null ? baseGoldCost : Math.max(0, this.baseGoldCost - current.baseGoldCost);
    }

    public BuildableStructure getNextLevel() {
        return switch (this) {
            case WOOD_WALL -> WALL_NV2;
            case WALL_NV2 -> CITY_WALL;
            case CITY_WALL -> WALL_NV4;
            case HOUSE_NV1 -> HOUSE_NV2;
            case CASTLE_NV1 -> CASTLE_NV2;
            case CASTLE_NV2 -> CASTLE_NV3;
            case CASTLE_NV3 -> CASTLE_NV4;
            case CASTLE_NV4 -> CASTLE_NV5;
            case BARRACKS_NV1 -> BARRACKS_NV2;
            case BARRACKS_NV2 -> BARRACKS_NV3;
            case MINA_NV1 -> MINA_NV2;
            case MINA_NV2 -> MINA_NV3;
            case FARM_NV1 -> FARM_NV2;
            case FARM_NV2 -> FARM_NV3;
            case CARPENTER_NV1 -> CARPENTER_NV2;
            case CARPENTER_NV2 -> CARPENTER_NV3;
            case IGREJA_NV1 -> IGREJA_NV2;
            case TORRE_VIGIA_NV2 -> TORRE_VIGIA_NV3;
            case STABLE_NV2 -> STABLE_NV3;
            default -> null;
        };
    }

    public static BuildableStructure forCategoryAndLevel(String category, int level) {
        int lv = Math.max(1, level);
        return switch (category.toUpperCase()) {
            case "CASTLE" -> switch (lv) {
                case 1 -> CASTLE_NV1;
                case 2 -> CASTLE_NV2;
                case 3 -> CASTLE_NV3;
                case 4 -> CASTLE_NV4;
                default -> CASTLE_NV5;
            };
            case "BARRACKS", "GUARD" -> switch (lv) {
                case 1 -> BARRACKS_NV1;
                case 2 -> BARRACKS_NV2;
                default -> BARRACKS_NV3;
            };
            case "MINE" -> switch (lv) {
                case 1 -> MINA_NV1;
                case 2 -> MINA_NV2;
                default -> MINA_NV3;
            };
            case "FARM" -> switch (lv) {
                case 1 -> FARM_NV1;
                case 2 -> FARM_NV2;
                default -> FARM_NV3;
            };
            case "CARPENTER" -> switch (lv) {
                case 1 -> CARPENTER_NV1;
                case 2 -> CARPENTER_NV2;
                default -> CARPENTER_NV3;
            };
            case "CHURCH", "CLERIC" -> lv <= 1 ? IGREJA_NV1 : IGREJA_NV2;
            case "HOUSE" -> lv <= 1 ? HOUSE_NV1 : HOUSE_NV2;
            case "WALL" -> switch (lv) {
                case 1 -> WOOD_WALL;
                case 2 -> WALL_NV2;
                case 3 -> CITY_WALL;
                default -> WALL_NV4;
            };
            case "WATCHTOWER" -> lv <= 2 ? TORRE_VIGIA_NV2 : TORRE_VIGIA_NV3;
            case "STABLE" -> lv <= 2 ? STABLE_NV2 : STABLE_NV3;
            default -> null;
        };
    }

    public static BuildableStructure byOrdinal(int idx) {
        BuildableStructure[] values = values();
        if (idx < 0 || idx >= values.length) return WOOD_WALL;
        return values[idx];
    }
}
