package grouponekingdown.onekingdown.kingdom;

import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class KingdomData {

    public static class WorldState {
        public int nextRoomId = 1;
        public List<Room> rooms = new ArrayList<>();
    }

    public static class OccupiedArea {
        public String name;
        public int minX;
        public int maxX;
        public int minZ;
        public int maxZ;
        public int baseY = 63;
        public int level = 1;
        public int hp = 250;
        public int maxHp = 250;
        public boolean destroyed = false;
        public boolean coreStructure = false;

        public OccupiedArea() {}

        public OccupiedArea(String name, int minX, int maxX, int minZ, int maxZ) {
            this(name, minX, maxX, minZ, maxZ, 63, 250, false);
        }

        public OccupiedArea(String name, int minX, int maxX, int minZ, int maxZ,
                            int baseY, int maxHp, boolean coreStructure) {
            this.name = name;
            this.minX = minX;
            this.maxX = maxX;
            this.minZ = minZ;
            this.maxZ = maxZ;
            this.baseY = baseY;
            this.level = 1;
            this.maxHp = Math.max(1, maxHp);
            this.hp = this.maxHp;
            this.destroyed = false;
            this.coreStructure = coreStructure;
        }

        public boolean intersects(int otherMinX, int otherMaxX, int otherMinZ, int otherMaxZ) {
            return this.minX <= otherMaxX && this.maxX >= otherMinX
                    && this.minZ <= otherMaxZ && this.maxZ >= otherMinZ;
        }

        public int getCenterX() {
            return (minX + maxX) / 2;
        }

        public int getCenterZ() {
            return (minZ + maxZ) / 2;
        }
    }

    public static class Room {
        public int roomId;
        public int maxPlayers;
        public String roomCode = "";
        public boolean configured = false;
        public boolean mapOpen = true;
        public int kingdomSpacing = 300;
        public boolean centerInitialized = false;
        public int centerX = 0;
        public int centerZ = 0;
        public double circleBaseAngle = 0.0;
        public List<Integer> slotThemes = new ArrayList<>();
        public List<Integer> slotBanners = new ArrayList<>();
        public List<Integer> slotDeities = new ArrayList<>();
        public List<Boolean> slotNpc = new ArrayList<>();
        public List<Kingdom> kingdoms = new ArrayList<>();

        public Room() {}

        public Room(int roomId, int maxPlayers, String roomCode) {
            this.roomId = roomId;
            this.maxPlayers = maxPlayers;
            this.roomCode = roomCode;
        }

        public boolean hasSpace() {
            return kingdoms.size() < maxPlayers;
        }

        public int getThemeForSlot(int slotIndex) {
            if (slotIndex >= 0 && slotIndex < slotThemes.size()) {
                return slotThemes.get(slotIndex);
            }
            return slotIndex % KingdomTheme.values().length;
        }

        public int getBannerForSlot(int slotIndex) {
            if (slotIndex >= 0 && slotIndex < slotBanners.size()) {
                return slotBanners.get(slotIndex);
            }
            return slotIndex % KingdomTheme.BannerColor.values().length;
        }

        public int getDeityForSlot(int slotIndex) {
            if (slotIndex >= 0 && slotIndex < slotDeities.size()) {
                return slotDeities.get(slotIndex);
            }
            return slotIndex % KingdomDeity.values().length;
        }

        public boolean isSlotNpc(int slotIndex) {
            if (slotIndex >= 0 && slotIndex < slotNpc.size()) {
                return Boolean.TRUE.equals(slotNpc.get(slotIndex));
            }
            return false;
        }
    }

    public static class Kingdom {
        public String ownerUuid;
        public String ownerName;
        public int roomId;
        public int slotIndex;
        public int centerX;
        public int centerY;
        public int centerZ;
        public int sideSize;
        public int themeOrdinal = 0;
        public int bannerOrdinal = 0;
        public int deityOrdinal = 0;
        public int level = 1;
        public int xp = 0;
        public int currentTier = 1;
        public int wallLevel = 0;

        public int guardsCount = 4;
        public int minersCount = 1;
        public int farmersCount = 1;
        public int lumberjacksCount = 1;
        public int buildersCount = 1;
        public int clericsCount = 0;
        public int magesCount = 0;
        public int bonusCitizens = 0;
        public int extraMastersCount = 0;

        public boolean hasChurch = false;
        public int churchX = 0;
        public int churchY = 0;
        public int churchZ = 0;

        public boolean hasMageTower = false;
        public int mageTowerX = 0;
        public int mageTowerY = 0;
        public int mageTowerZ = 0;

        public List<OccupiedArea> builtStructures = new ArrayList<>();
        public List<OccupiedArea> coreStructures = new ArrayList<>();

        public Kingdom() {}

        public Kingdom(UUID ownerUuid, String ownerName, int roomId, int slotIndex,
                       int centerX, int centerY, int centerZ, int sideSize,
                       int themeOrdinal, int bannerOrdinal) {
            this.ownerUuid = ownerUuid.toString();
            this.ownerName = ownerName;
            this.roomId = roomId;
            this.slotIndex = slotIndex;
            this.centerX = centerX;
            this.centerY = centerY;
            this.centerZ = centerZ;
            this.sideSize = sideSize;
            this.themeOrdinal = themeOrdinal;
            this.bannerOrdinal = bannerOrdinal;
            this.deityOrdinal = 0;
            this.level = 1;
            this.xp = 0;
            this.currentTier = 1;
            this.wallLevel = 0;
            this.guardsCount = 4;
            this.minersCount = 1;
            this.farmersCount = 1;
            this.lumberjacksCount = 1;
            this.buildersCount = 1;
            this.clericsCount = 0;
            this.bonusCitizens = 0;
            this.hasChurch = false;
            this.churchX = 0;
            this.churchY = 0;
            this.churchZ = 0;
            this.builtStructures = new ArrayList<>();
        }

        public KingdomTheme getTheme() {
            return KingdomTheme.byOrdinal(themeOrdinal);
        }

        public KingdomTheme.BannerColor getBannerColor() {
            return KingdomTheme.BannerColor.byOrdinal(bannerOrdinal);
        }

        public KingdomDeity getDeity() {
            return KingdomDeity.byOrdinal(deityOrdinal);
        }

        public int getMinX() {
            return centerX - (sideSize / 2);
        }

        public int getMaxX() {
            return getMinX() + sideSize - 1;
        }

        public int getMinZ() {
            return centerZ - (sideSize / 2);
        }

        public int getMaxZ() {
            return getMinZ() + sideSize - 1;
        }

        public BlockPos getCenterPos() {
            return new BlockPos(centerX, centerY, centerZ);
        }

        public BlockPos getBarracksPos() {
            int offset = Math.max(22, (sideSize / 2) - 22);
            return new BlockPos(centerX + offset, centerY, centerZ);
        }

        public BlockPos getMinePos() {
            int offset = Math.max(22, (sideSize / 2) - 22);
            return new BlockPos(centerX - offset, centerY, centerZ);
        }

        public BlockPos getFarmPos() {
            int offset = Math.max(22, (sideSize / 2) - 22);
            return new BlockPos(centerX, centerY, centerZ - offset);
        }

        public BlockPos getCarpenterPos() {
            int offset = Math.max(22, (sideSize / 2) - 22);
            return new BlockPos(centerX, centerY, centerZ + offset);
        }

        public BlockPos getChurchPos() {
            if (hasChurch) {
                return new BlockPos(churchX, churchY, churchZ);
            }
            return new BlockPos(centerX - 6, centerY, centerZ + 2);
        }

        public void setChurchPos(BlockPos pos) {
            this.hasChurch = true;
            this.churchX = pos.getX();
            this.churchY = pos.getY();
            this.churchZ = pos.getZ();
        }

        public BlockPos getMageTowerPos() {
            if (hasMageTower) {
                return new BlockPos(mageTowerX, mageTowerY, mageTowerZ);
            }
            return new BlockPos(centerX + 6, centerY, centerZ + 2);
        }

        public void setMageTowerPos(BlockPos pos) {
            this.hasMageTower = true;
            this.mageTowerX = pos.getX();
            this.mageTowerY = pos.getY();
            this.mageTowerZ = pos.getZ();
        }

        public boolean isAreaOccupied(int minX, int maxX, int minZ, int maxZ) {
            if (intersectsBox(getCenterPos(), 16, minX, maxX, minZ, maxZ)) return true;
            if (intersectsBox(getBarracksPos(), 10, minX, maxX, minZ, maxZ)) return true;
            if (intersectsBox(getMinePos(), 10, minX, maxX, minZ, maxZ)) return true;
            if (intersectsBox(getFarmPos(), 13, minX, maxX, minZ, maxZ)) return true;
            if (intersectsBox(getCarpenterPos(), 10, minX, maxX, minZ, maxZ)) return true;

            if (builtStructures != null) {
                for (OccupiedArea area : builtStructures) {
                    if (area.intersects(minX, maxX, minZ, maxZ)) {
                        return true;
                    }
                }
            }
            return false;
        }

        public void registerOccupiedArea(String name, int minX, int maxX, int minZ, int maxZ) {
            registerOccupiedArea(name, minX, maxX, minZ, maxZ, 1);
        }

        public void registerOccupiedArea(String name, int minX, int maxX, int minZ, int maxZ, int structLevel) {
            if (builtStructures == null) {
                builtStructures = new ArrayList<>();
            }
            int lvl = Math.max(1, structLevel);
            int maxHp = computeDefaultStructureHp(name, lvl);
            OccupiedArea area = new OccupiedArea(name, minX, maxX, minZ, maxZ, centerY, maxHp, false);
            area.level = lvl;
            builtStructures.add(area);
        }

        public OccupiedArea findUpgradableArea(String keyword) {
            if (keyword == null || keyword.isEmpty()) return null;
            String key = keyword.toLowerCase();
            if (coreStructures != null) {
                for (OccupiedArea area : coreStructures) {
                    if (!area.destroyed && area.name != null && area.name.toLowerCase().contains(key)) {
                        return area;
                    }
                }
            }
            OccupiedArea lowest = null;
            if (builtStructures != null) {
                for (OccupiedArea area : builtStructures) {
                    if (!area.destroyed && area.name != null && area.name.toLowerCase().contains(key)) {
                        if (lowest == null || area.level < lowest.level) {
                            lowest = area;
                        }
                    }
                }
            }
            return lowest;
        }

        public int getStructureLevelByName(String keyword) {
            if (keyword == null || keyword.isEmpty()) return 1;
            String key = keyword.toLowerCase();
            int best = 1;
            if (coreStructures != null) {
                for (OccupiedArea area : coreStructures) {
                    if (!area.destroyed && area.name != null && area.name.toLowerCase().contains(key)) {
                        best = Math.max(best, Math.max(1, area.level));
                    }
                }
            }
            if (builtStructures != null) {
                for (OccupiedArea area : builtStructures) {
                    if (!area.destroyed && area.name != null && area.name.toLowerCase().contains(key)) {
                        best = Math.max(best, Math.max(1, area.level));
                    }
                }
            }
            return best;
        }

        public static int getMaxRecruitLevelForStructure(int structureLevel) {
            return Math.min(5, Math.max(1, structureLevel) + 1);
        }

        public static int computeDefaultStructureHp(String name, int structureLevel) {
            int lvl = Math.max(1, structureLevel);
            if (name == null) return 180 + (lvl * 120);
            String n = name.toLowerCase();
            if (n.contains("castelo") || n.contains("castle")) return 400 + (lvl * 250);
            if (n.contains("quartel") || n.contains("barracks") || n.contains("igreja")
                    || n.contains("torre") || n.contains("mago")) return 250 + (lvl * 150);
            if (n.contains("casa") || n.contains("house")) return 120 + (lvl * 80);
            return 180 + (lvl * 120);
        }

        private static boolean intersectsBox(BlockPos center, int radius, int minX, int maxX, int minZ, int maxZ) {
            int bMinX = center.getX() - radius;
            int bMaxX = center.getX() + radius;
            int bMinZ = center.getZ() - radius;
            int bMaxZ = center.getZ() + radius;
            return bMinX <= maxX && bMaxX >= minX && bMinZ <= maxZ && bMaxZ >= minZ;
        }

        public int getTotalCitizens() {
            return guardsCount + minersCount + farmersCount + lumberjacksCount + clericsCount + magesCount + extraMastersCount;
        }

        public int getMaxCitizens() {
            int deityBonus = (getDeity() == KingdomDeity.TEMPUS) ? 2 : 0;
            return 10 + (currentTier * 5) + bonusCitizens + deityBonus;
        }

        public boolean hasCitizenSpace() {
            return getTotalCitizens() < getMaxCitizens();
        }

        public int getMaxGuards() { return getMaxCitizens(); }
        public int getMaxMiners() { return getMaxCitizens(); }
        public int getMaxFarmers() { return getMaxCitizens(); }
        public int getMaxLumberjacks() { return getMaxCitizens(); }
        public int getMaxClerics() { return getMaxCitizens(); }

        public boolean contains(BlockPos pos) {
            return pos.getX() >= getMinX() && pos.getX() <= getMaxX()
                    && pos.getZ() >= getMinZ() && pos.getZ() <= getMaxZ();
        }

        public static int calculateTier(int level) {
            return (level / 10) + 1;
        }

        public boolean addXp(int amount, int xpPerLevel) {
            this.xp += amount;
            while (this.xp >= xpPerLevel) {
                this.xp -= xpPerLevel;
                this.level++;
            }
            int newTier = calculateTier(this.level);
            if (newTier > this.currentTier) {
                this.currentTier = newTier;
                return true;
            }
            return false;
        }
    }
}
