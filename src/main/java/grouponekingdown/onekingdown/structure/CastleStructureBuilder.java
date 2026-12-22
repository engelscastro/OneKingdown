package grouponekingdown.onekingdown.kingdom;

import com.mojang.logging.LogUtils;
import grouponekingdown.onekingdown.Onekingdown;
import grouponekingdown.onekingdown.structure.StructureHealthManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public class CastleStructureBuilder {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int FAST_BLOCK_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private static final int CASTLE_CLEAR_RADIUS = 22;
    private static final int BARRACKS_CLEAR_RADIUS = 12;
    private static final int MINE_CLEAR_RADIUS = 12;
    private static final int MINE_CLEAR_DEPTH = 24;
    private static final int FARM_CLEAR_RADIUS = 15;
    private static final int CARPENTER_CLEAR_RADIUS = 12;

    public record BiomePalette(
            String biomePath,
            String displayName,
            Block surfaceBlock,
            Block subSurfaceBlock,
            Block borderBlock,
            Block pathBlock,
            Block planksBlock,
            Block logBlock,
            Block slabBlock,
            Block fenceBlock,
            Block stoneAccentBlock
    ) {}

    public static void buildOrUpgradeCastle(ServerLevel level, KingdomData.Kingdom kingdom) {
        int tier = kingdom.currentTier;
        BiomePalette palette = resolveBiomePalette(level, kingdom.centerX, kingdom.centerY, kingdom.centerZ, kingdom.sideSize);

        boolean castleDestroyed = StructureHealthManager.isCoreStructureDestroyed(kingdom, "Castelo");
        boolean barracksDestroyed = StructureHealthManager.isCoreStructureDestroyed(kingdom, "Quartel");
        boolean mineDestroyed = StructureHealthManager.isCoreStructureDestroyed(kingdom, "Mina");
        boolean farmDestroyed = StructureHealthManager.isCoreStructureDestroyed(kingdom, "Fazenda");
        boolean carpenterDestroyed = StructureHealthManager.isCoreStructureDestroyed(kingdom, "Carpintaria");

        // 1. Preservar itens das construcoes originais (apenas das que nao foram destruidas)
        List<ItemStack> savedFarmItems = farmDestroyed ? new ArrayList<>()
                : collectAndClearArea(level, kingdom.getFarmPos(), FARM_CLEAR_RADIUS + 4, 2);
        List<ItemStack> savedMineItems = mineDestroyed ? new ArrayList<>()
                : collectAndClearArea(level, kingdom.getMinePos(), MINE_CLEAR_RADIUS + 4, MINE_CLEAR_DEPTH);
        List<ItemStack> savedBarracksItems = barracksDestroyed ? new ArrayList<>()
                : collectAndClearArea(level, kingdom.getBarracksPos(), BARRACKS_CLEAR_RADIUS + 4, 2);
        List<ItemStack> savedCarpenterItems = carpenterDestroyed ? new ArrayList<>()
                : collectAndClearArea(level, kingdom.getCarpenterPos(), CARPENTER_CLEAR_RADIUS + 4, 2);
        List<ItemStack> savedCastleItems = castleDestroyed ? new ArrayList<>()
                : collectAndClearArea(level, kingdom.getCenterPos(), CASTLE_CLEAR_RADIUS, 2);

        // 2. Terraplanagem completa apenas na criacao (Tier 1); nos upgrades limpa apenas as estruturas ainda vivas
        if (tier <= 1) {
            prepareTerritoryPlatform(level, kingdom, palette);
        } else {
            if (!castleDestroyed) {
                int castleRadius = resolveClearRadius(level, getCastleNbtForTier(tier), getCastleNbtForTier(tier - 1), CASTLE_CLEAR_RADIUS);
                int castleHeight = resolveClearHeight(level, getCastleNbtForTier(tier), getCastleNbtForTier(tier - 1), 45);
                clearStructureFootprint(level, kingdom, kingdom.getCenterPos(), castleRadius, castleHeight, 2, palette);
            }
            if (!barracksDestroyed) {
                int barracksRadius = resolveClearRadius(level, getBarracksNbtForTier(tier), getBarracksNbtForTier(tier - 1), BARRACKS_CLEAR_RADIUS);
                int barracksHeight = resolveClearHeight(level, getBarracksNbtForTier(tier), getBarracksNbtForTier(tier - 1), 24);
                clearStructureFootprint(level, kingdom, kingdom.getBarracksPos(), barracksRadius, barracksHeight, 2, palette);
            }
            if (!mineDestroyed) {
                int mineRadius = resolveClearRadius(level, getMineNbtForTier(tier), getMineNbtForTier(tier - 1), MINE_CLEAR_RADIUS);
                int mineDepth = resolveClearHeight(level, getMineNbtForTier(tier), getMineNbtForTier(tier - 1), MINE_CLEAR_DEPTH);
                clearStructureFootprint(level, kingdom, kingdom.getMinePos(), mineRadius, 14, mineDepth, palette);
            }
            if (!farmDestroyed) {
                int farmRadius = resolveClearRadius(level, getFarmNbtForTier(tier), getFarmNbtForTier(tier - 1), FARM_CLEAR_RADIUS);
                int farmHeight = resolveClearHeight(level, getFarmNbtForTier(tier), getFarmNbtForTier(tier - 1), 28);
                clearStructureFootprint(level, kingdom, kingdom.getFarmPos(), farmRadius, farmHeight, 2, palette);
            }
            if (!carpenterDestroyed) {
                int carpenterRadius = resolveClearRadius(level, getCarpenterNbtForTier(tier), getCarpenterNbtForTier(tier - 1), CARPENTER_CLEAR_RADIUS);
                int carpenterHeight = resolveClearHeight(level, getCarpenterNbtForTier(tier), getCarpenterNbtForTier(tier - 1), 24);
                clearStructureFootprint(level, kingdom, kingdom.getCarpenterPos(), carpenterRadius, carpenterHeight, 2, palette);
            }
        }

        // 3. Construir/evoluir apenas as estruturas principais que NAO foram destruidas
        if (!castleDestroyed) {
            String castleNbt = getCastleNbtForTier(tier);
            int castleYOffset = getCastleYOffsetForTier(tier);
            boolean placedCastle = (castleNbt != null)
                    && tryPlaceNbt(level, castleNbt, kingdom.getCenterPos().above(castleYOffset));
            if (!placedCastle) {
                placedCastle = tryPlaceNbt(level, "castle_tier_" + tier, kingdom.getCenterPos());
            }
            if (!placedCastle) {
                buildProceduralCastle(level, kingdom, tier, palette);
            } else {
                clearContainersInArea(level, kingdom.getCenterPos(), CASTLE_CLEAR_RADIUS, 2);
            }
        }

        // Quartel (Leste) - sem bau
        if (!barracksDestroyed) {
            String barracksNbt = getBarracksNbtForTier(tier);
            Rotation barracksRotation = getBarracksRotationForTier(tier);
            int barracksYOffset = getBarracksYOffsetForTier(tier);
            BlockPos barracksPlacePos = kingdom.getBarracksPos().above(barracksYOffset);
            Vec3i barracksSize = (barracksNbt != null)
                    ? tryPlaceNbtWithSize(level, barracksNbt, barracksPlacePos, barracksRotation)
                    : null;
            if (barracksSize == null) {
                barracksSize = tryPlaceNbtWithSize(level, "barracks_tier_" + tier, barracksPlacePos, Rotation.NONE);
            }
            if (barracksSize == null) {
                buildProceduralBarracks(level, kingdom.getBarracksPos(), tier, palette);
            } else {
                clearContainersInArea(level, kingdom.getBarracksPos(), BARRACKS_CLEAR_RADIUS, 2);
            }
            removeChestsInArea(level, kingdom.getBarracksPos(), BARRACKS_CLEAR_RADIUS + 4, 2);
        }

        // Mina (Oeste)
        BlockPos mineChestPos = null;
        if (!mineDestroyed) {
            String mineNbt = getMineNbtForTier(tier);
            Rotation mineRotation = getMineRotationForTier(tier);
            int mineAboveSurface = getMineBlocksAboveSurfaceForTier(tier);
            Vec3i mineSize = (mineNbt != null)
                    ? tryPlaceMineNbt(level, mineNbt, kingdom.getMinePos(), mineRotation, mineAboveSurface)
                    : null;
            if (mineSize == null) {
                mineSize = tryPlaceMineNbt(level, "mine_tier_" + tier, kingdom.getMinePos(), mineRotation, mineAboveSurface);
            }
            if (mineSize == null) {
                buildProceduralMine(level, kingdom.getMinePos(), tier, palette);
            } else {
                clearContainersInArea(level, kingdom.getMinePos(), MINE_CLEAR_RADIUS, MINE_CLEAR_DEPTH);
            }
            removeChestsInArea(level, kingdom.getMinePos(), MINE_CLEAR_RADIUS + 4, MINE_CLEAR_DEPTH);
            mineChestPos = placeMineFrontChest(level, kingdom, palette);
        }

        // Fazenda (Norte)
        BlockPos farmChestPos = null;
        if (!farmDestroyed) {
            String farmNbt = getFarmNbtForTier(tier);
            Rotation farmRotation = getFarmRotationForTier(tier);
            int farmYOffset = getFarmYOffsetForTier(tier);
            BlockPos farmPlacePos = kingdom.getFarmPos().above(farmYOffset);
            Vec3i farmSize = (farmNbt != null)
                    ? tryPlaceNbtWithSize(level, farmNbt, farmPlacePos, farmRotation)
                    : null;
            if (farmSize == null) {
                farmSize = tryPlaceNbtWithSize(level, "farm_tier_" + tier, farmPlacePos, Rotation.NONE);
            }
            if (farmSize == null) {
                buildProceduralFarm(level, kingdom.getFarmPos(), tier, palette);
            } else {
                clearContainersInArea(level, kingdom.getFarmPos(), FARM_CLEAR_RADIUS, 2);
            }
            removeChestsInArea(level, kingdom.getFarmPos(), FARM_CLEAR_RADIUS + 4, 2);
            farmChestPos = placeFarmFrontChest(level, kingdom, palette);
        }

        // Carpintaria (Sul)
        BlockPos carpenterChestPos = null;
        if (!carpenterDestroyed) {
            String carpenterNbt = getCarpenterNbtForTier(tier);
            Rotation carpenterRotation = getCarpenterRotationForTier(tier);
            int carpenterYOffset = getCarpenterYOffsetForTier(tier);
            BlockPos carpenterPlacePos = kingdom.getCarpenterPos().above(carpenterYOffset);
            Vec3i carpenterSize = (carpenterNbt != null)
                    ? tryPlaceNbtWithSize(level, carpenterNbt, carpenterPlacePos, carpenterRotation)
                    : null;
            if (carpenterSize == null) {
                carpenterSize = tryPlaceNbtWithSize(level, "carpenter_tier_" + tier, carpenterPlacePos, Rotation.NONE);
            }
            if (carpenterSize == null) {
                buildProceduralCarpenter(level, kingdom.getCarpenterPos(), tier, palette);
            } else {
                clearContainersInArea(level, kingdom.getCarpenterPos(), CARPENTER_CLEAR_RADIUS, 2);
            }
            removeChestsInArea(level, kingdom.getCarpenterPos(), CARPENTER_CLEAR_RADIUS + 4, 2);
            carpenterChestPos = placeCarpenterFrontChest(level, kingdom, palette);
        }

        // 4. Caminhos adaptados ao bioma ligando o Castelo as construcoes
        buildConnectingPaths(level, kingdom, palette);

        // 5. Estandartes (bandeiras) com a cor do reino (apenas se o Castelo estiver de pe)
        if (!castleDestroyed) {
            placeKingdomBanners(level, kingdom);
        }

        // 6. Restaurar cada setor apenas nos seus proprios baus
        if (farmChestPos != null && !savedFarmItems.isEmpty()) {
            BlockEntity be = level.getBlockEntity(farmChestPos);
            if (be instanceof Container container) {
                container.clearContent();
                insertIntoContainer(container, savedFarmItems);
                be.setChanged();
            }
        }
        if (!farmDestroyed) {
            restoreItemsToArea(level, kingdom.getFarmPos(), FARM_CLEAR_RADIUS + 4, 1, savedFarmItems);
        }

        if (mineChestPos != null && !savedMineItems.isEmpty()) {
            BlockEntity be = level.getBlockEntity(mineChestPos);
            if (be instanceof Container container) {
                container.clearContent();
                insertIntoContainer(container, savedMineItems);
                be.setChanged();
            }
        }
        if (!mineDestroyed) {
            restoreItemsToArea(level, kingdom.getMinePos(), MINE_CLEAR_RADIUS + 4, MINE_CLEAR_DEPTH, savedMineItems);
        }

        if (carpenterChestPos != null && !savedCarpenterItems.isEmpty()) {
            BlockEntity be = level.getBlockEntity(carpenterChestPos);
            if (be instanceof Container container) {
                container.clearContent();
                insertIntoContainer(container, savedCarpenterItems);
                be.setChanged();
            }
        }
        if (!carpenterDestroyed) {
            restoreItemsToArea(level, kingdom.getCarpenterPos(), CARPENTER_CLEAR_RADIUS + 4, 1, savedCarpenterItems);
        }

        savedCastleItems.addAll(savedFarmItems);
        savedCastleItems.addAll(savedMineItems);
        savedCastleItems.addAll(savedBarracksItems);
        savedCastleItems.addAll(savedCarpenterItems);
        if (!castleDestroyed) {
            restoreItemsToArea(level, kingdom.getCenterPos(), CASTLE_CLEAR_RADIUS, 1, savedCastleItems);
        }

        restoreFallbackChests(level, kingdom, savedCastleItems);

        // 7. Limpa itens soltos apenas nas areas modificadas
        if (tier <= 1) {
            clearDroppedItems(level, kingdom);
        } else {
            if (!castleDestroyed) clearDroppedItemsInArea(level, kingdom.getCenterPos(), CASTLE_CLEAR_RADIUS + 4);
            if (!barracksDestroyed) clearDroppedItemsInArea(level, kingdom.getBarracksPos(), BARRACKS_CLEAR_RADIUS + 2);
            if (!mineDestroyed) clearDroppedItemsInArea(level, kingdom.getMinePos(), MINE_CLEAR_RADIUS + 2);
            if (!farmDestroyed) clearDroppedItemsInArea(level, kingdom.getFarmPos(), FARM_CLEAR_RADIUS + 2);
            if (!carpenterDestroyed) clearDroppedItemsInArea(level, kingdom.getCarpenterPos(), CARPENTER_CLEAR_RADIUS + 2);
        }
    }

    private static int resolveClearRadius(ServerLevel level, String currentNbt, String prevNbt, int minRadius) {
        int radius = minRadius;
        for (String nbt : new String[]{currentNbt, prevNbt}) {
            if (nbt == null || nbt.isEmpty()) continue;
            Identifier id = Identifier.fromNamespaceAndPath(Onekingdown.MODID, nbt);
            Optional<StructureTemplate> opt = level.getStructureTemplateManager().get(id);
            if (opt.isPresent()) {
                Vec3i size = opt.get().getSize();
                int needed = (Math.max(size.getX(), size.getZ()) / 2) + 2;
                if (needed > radius) radius = needed;
            }
        }
        return radius;
    }

    private static int resolveClearHeight(ServerLevel level, String currentNbt, String prevNbt, int minHeight) {
        int height = minHeight;
        for (String nbt : new String[]{currentNbt, prevNbt}) {
            if (nbt == null || nbt.isEmpty()) continue;
            Identifier id = Identifier.fromNamespaceAndPath(Onekingdown.MODID, nbt);
            Optional<StructureTemplate> opt = level.getStructureTemplateManager().get(id);
            if (opt.isPresent()) {
                int needed = opt.get().getSize().getY() + 4;
                if (needed > height) height = needed;
            }
        }
        return height;
    }

    private static void clearStructureFootprint(ServerLevel level, KingdomData.Kingdom kingdom,
                                                BlockPos center, int radius, int clearHeight, int clearDepth,
                                                BiomePalette palette) {
        int safeMinX = kingdom.getMinX() + 3;
        int safeMaxX = kingdom.getMaxX() - 3;
        int safeMinZ = kingdom.getMinZ() + 3;
        int safeMaxZ = kingdom.getMaxZ() - 3;

        int minX = Math.max(safeMinX, center.getX() - radius);
        int maxX = Math.min(safeMaxX, center.getX() + radius);
        int minZ = Math.max(safeMinZ, center.getZ() - radius);
        int maxZ = Math.min(safeMaxZ, center.getZ() + radius);
        int baseY = kingdom.centerY;
        int minY = Math.max(level.getMinY() + 2, baseY - clearDepth);

        BlockState airState = Blocks.AIR.defaultBlockState();
        BlockState surfaceState = palette.surfaceBlock().defaultBlockState();
        BlockState subSurfaceState = palette.subSurfaceBlock().defaultBlockState();
        BlockState stoneState = Blocks.STONE.defaultBlockState();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                level.getChunk(x >> 4, z >> 4);

                for (int y = baseY + clearHeight; y >= baseY + 1; y--) {
                    pos.set(x, y, z);
                    if (!level.getBlockState(pos).isAir()) {
                        level.removeBlockEntity(pos);
                        level.setBlock(pos, airState, FAST_BLOCK_FLAGS);
                    }
                }

                pos.set(x, baseY, z);
                level.removeBlockEntity(pos);
                level.setBlock(pos, surfaceState, FAST_BLOCK_FLAGS);

                for (int y = baseY - 1; y >= minY; y--) {
                    pos.set(x, y, z);
                    level.removeBlockEntity(pos);
                    BlockState fill = (baseY - y <= 2) ? subSurfaceState : stoneState;
                    level.setBlock(pos, fill, FAST_BLOCK_FLAGS);
                }
            }
        }
    }

    private static void clearDroppedItemsInArea(ServerLevel level, BlockPos center, int radius) {
        AABB box = new AABB(
                center.getX() - radius, center.getY() - MINE_CLEAR_DEPTH, center.getZ() - radius,
                center.getX() + radius + 1, center.getY() + 48, center.getZ() + radius + 1
        );
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, box)) {
            item.discard();
        }
    }

    public static BiomePalette resolveBiomePalette(ServerLevel level, int centerX, int centerY, int centerZ, int sideSize) {
        BlockPos centerPos = new BlockPos(centerX, centerY, centerZ);
        Holder<Biome> biomeHolder = level.getBiome(centerPos);
        String fullId = biomeHolder.getRegisteredName().toLowerCase(Locale.ROOT);
        String biomePath = fullId.contains(":") ? fullId.substring(fullId.indexOf(':') + 1) : fullId;

        Block defaultSurface = Blocks.GRASS_BLOCK;
        Block defaultSubSurface = Blocks.DIRT;
        Block borderBlock = Blocks.STONE_BRICKS;
        Block pathBlock = Blocks.DIRT_PATH;
        Block planksBlock = Blocks.OAK_PLANKS;
        Block logBlock = Blocks.OAK_LOG;
        Block slabBlock = Blocks.OAK_SLAB;
        Block fenceBlock = Blocks.OAK_FENCE;
        Block stoneAccentBlock = Blocks.COBBLESTONE;

        if (biomePath.contains("badlands")) {
            defaultSurface = Blocks.RED_SAND;
            defaultSubSurface = Blocks.TERRACOTTA;
            borderBlock = Blocks.CHISELED_RED_SANDSTONE;
            pathBlock = Blocks.PACKED_MUD;
            planksBlock = Blocks.ACACIA_PLANKS;
            logBlock = Blocks.ACACIA_LOG;
            slabBlock = Blocks.ACACIA_SLAB;
            fenceBlock = Blocks.ACACIA_FENCE;
            stoneAccentBlock = Blocks.RED_SANDSTONE;
        } else if (biomePath.contains("desert") || biomePath.contains("beach")) {
            defaultSurface = Blocks.SAND;
            defaultSubSurface = Blocks.SANDSTONE;
            borderBlock = Blocks.CHISELED_SANDSTONE;
            pathBlock = Blocks.SMOOTH_SANDSTONE;
            planksBlock = Blocks.BIRCH_PLANKS;
            logBlock = Blocks.BIRCH_LOG;
            slabBlock = Blocks.SANDSTONE_SLAB;
            fenceBlock = Blocks.BIRCH_FENCE;
            stoneAccentBlock = Blocks.SANDSTONE;
        } else if (biomePath.contains("snow") || biomePath.contains("ice") || biomePath.contains("frozen")
                || biomePath.contains("grove") || biomePath.contains("jagged_peaks") || biomePath.contains("frozen_peaks")) {
            defaultSurface = Blocks.SNOW_BLOCK;
            defaultSubSurface = Blocks.DIRT;
            borderBlock = Blocks.DEEPSLATE_BRICKS;
            pathBlock = Blocks.PACKED_ICE;
            planksBlock = Blocks.SPRUCE_PLANKS;
            logBlock = Blocks.SPRUCE_LOG;
            slabBlock = Blocks.SPRUCE_SLAB;
            fenceBlock = Blocks.SPRUCE_FENCE;
            stoneAccentBlock = Blocks.COBBLED_DEEPSLATE;
        } else if (biomePath.contains("taiga") || biomePath.contains("old_growth_pine")
                || biomePath.contains("old_growth_spruce")) {
            defaultSurface = Blocks.PODZOL;
            defaultSubSurface = Blocks.COARSE_DIRT;
            borderBlock = Blocks.MOSSY_STONE_BRICKS;
            pathBlock = Blocks.COARSE_DIRT;
            planksBlock = Blocks.SPRUCE_PLANKS;
            logBlock = Blocks.SPRUCE_LOG;
            slabBlock = Blocks.SPRUCE_SLAB;
            fenceBlock = Blocks.SPRUCE_FENCE;
            stoneAccentBlock = Blocks.MOSSY_COBBLESTONE;
        } else if (biomePath.contains("cherry")) {
            planksBlock = resolveBlock("cherry_planks", Blocks.BIRCH_PLANKS);
            logBlock = resolveBlock("cherry_log", Blocks.BIRCH_LOG);
            slabBlock = resolveBlock("cherry_slab", Blocks.BIRCH_SLAB);
            fenceBlock = resolveBlock("cherry_fence", Blocks.BIRCH_FENCE);
        } else if (biomePath.contains("pale_garden")) {
            borderBlock = Blocks.MOSSY_STONE_BRICKS;
            pathBlock = Blocks.GRAVEL;
            planksBlock = resolveBlock("pale_oak_planks", Blocks.DARK_OAK_PLANKS);
            logBlock = resolveBlock("pale_oak_log", Blocks.DARK_OAK_LOG);
            slabBlock = resolveBlock("pale_oak_slab", Blocks.DARK_OAK_SLAB);
            fenceBlock = resolveBlock("pale_oak_fence", Blocks.DARK_OAK_FENCE);
            stoneAccentBlock = Blocks.MOSSY_COBBLESTONE;
        } else if (biomePath.contains("dark_forest")) {
            borderBlock = Blocks.MOSSY_STONE_BRICKS;
            pathBlock = Blocks.COARSE_DIRT;
            planksBlock = Blocks.DARK_OAK_PLANKS;
            logBlock = Blocks.DARK_OAK_LOG;
            slabBlock = Blocks.DARK_OAK_SLAB;
            fenceBlock = Blocks.DARK_OAK_FENCE;
        } else if (biomePath.contains("birch")) {
            planksBlock = Blocks.BIRCH_PLANKS;
            logBlock = Blocks.BIRCH_LOG;
            slabBlock = Blocks.BIRCH_SLAB;
            fenceBlock = Blocks.BIRCH_FENCE;
        } else if (biomePath.contains("savanna")) {
            defaultSubSurface = Blocks.COARSE_DIRT;
            planksBlock = Blocks.ACACIA_PLANKS;
            logBlock = Blocks.ACACIA_LOG;
            slabBlock = Blocks.ACACIA_SLAB;
            fenceBlock = Blocks.ACACIA_FENCE;
        } else if (biomePath.contains("jungle") || biomePath.contains("bamboo")) {
            borderBlock = Blocks.MOSSY_COBBLESTONE;
            pathBlock = Blocks.PACKED_MUD;
            planksBlock = Blocks.JUNGLE_PLANKS;
            logBlock = Blocks.JUNGLE_LOG;
            slabBlock = Blocks.JUNGLE_SLAB;
            fenceBlock = Blocks.JUNGLE_FENCE;
            stoneAccentBlock = Blocks.MOSSY_COBBLESTONE;
        } else if (biomePath.contains("mangrove")) {
            defaultSurface = Blocks.MUD;
            defaultSubSurface = Blocks.MUD;
            borderBlock = Blocks.MUD_BRICKS;
            pathBlock = Blocks.PACKED_MUD;
            planksBlock = resolveBlock("mangrove_planks", Blocks.DARK_OAK_PLANKS);
            logBlock = resolveBlock("mangrove_log", Blocks.DARK_OAK_LOG);
            slabBlock = resolveBlock("mangrove_slab", Blocks.DARK_OAK_SLAB);
            fenceBlock = resolveBlock("mangrove_fence", Blocks.DARK_OAK_FENCE);
            stoneAccentBlock = Blocks.MUD_BRICKS;
        } else if (biomePath.contains("swamp")) {
            defaultSubSurface = Blocks.MUD;
            borderBlock = Blocks.MUD_BRICKS;
            pathBlock = Blocks.PACKED_MUD;
            stoneAccentBlock = Blocks.MOSSY_COBBLESTONE;
        } else if (biomePath.contains("mushroom")) {
            defaultSurface = Blocks.MYCELIUM;
            borderBlock = Blocks.MOSSY_STONE_BRICKS;
            pathBlock = Blocks.COARSE_DIRT;
            planksBlock = Blocks.DARK_OAK_PLANKS;
            logBlock = Blocks.DARK_OAK_LOG;
            slabBlock = Blocks.DARK_OAK_SLAB;
            fenceBlock = Blocks.DARK_OAK_FENCE;
        } else if (biomePath.contains("stony") || biomePath.contains("windswept_gravelly")) {
            defaultSurface = Blocks.STONE;
            defaultSubSurface = Blocks.STONE;
            pathBlock = Blocks.GRAVEL;
            planksBlock = Blocks.SPRUCE_PLANKS;
            logBlock = Blocks.SPRUCE_LOG;
            slabBlock = Blocks.SPRUCE_SLAB;
            fenceBlock = Blocks.SPRUCE_FENCE;
        } else if (biomePath.contains("basalt") || biomePath.contains("nether") || biomePath.contains("crimson")
                || biomePath.contains("warped") || biomePath.contains("soul_sand")) {
            defaultSurface = Blocks.BLACKSTONE;
            defaultSubSurface = Blocks.BASALT;
            borderBlock = Blocks.POLISHED_BLACKSTONE_BRICKS;
            pathBlock = Blocks.POLISHED_BASALT;
            planksBlock = Blocks.CRIMSON_PLANKS;
            logBlock = Blocks.CRIMSON_STEM;
            slabBlock = Blocks.CRIMSON_SLAB;
            fenceBlock = Blocks.CRIMSON_FENCE;
            stoneAccentBlock = Blocks.BLACKSTONE;
        }

        boolean allowMudAsTerrain = biomePath.contains("mangrove") || biomePath.contains("swamp");
        Block[] sampled = sampleNaturalGroundAroundPerimeter(level, centerX, centerZ, sideSize, allowMudAsTerrain);
        Block finalSurface = sampled[0] != null ? sampled[0] : defaultSurface;
        Block finalSubSurface = sampled[1] != null ? sampled[1] : defaultSubSurface;

        return new BiomePalette(
                biomePath,
                formatBiomeDisplayName(biomePath),
                finalSurface,
                finalSubSurface,
                borderBlock,
                pathBlock,
                planksBlock,
                logBlock,
                slabBlock,
                fenceBlock,
                stoneAccentBlock
        );
    }

    private static Block[] sampleNaturalGroundAroundPerimeter(ServerLevel level, int centerX, int centerZ,
                                                              int sideSize, boolean allowMudAsTerrain) {
        Map<Block, Integer> surfaceCounts = new HashMap<>();
        Map<Block, Integer> subCounts = new HashMap<>();

        int half = Math.max(16, sideSize / 2);
        int[] radii = {half + 6, half + 14};

        for (int r : radii) {
            for (int i = 0; i < 8; i++) {
                double angle = (Math.PI * 2.0 * i) / 8.0;
                int x = centerX + (int) Math.round(Math.cos(angle) * r);
                int z = centerZ + (int) Math.round(Math.sin(angle) * r);
                level.getChunk(x >> 4, z >> 4);
                int topY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);

                BlockPos pos = new BlockPos(x, topY - 1, z);
                for (int step = 0; step < 6 && pos.getY() > level.getMinY(); step++) {
                    BlockState st = level.getBlockState(pos);
                    if (isValidNaturalTerrainBlock(level, pos, st, allowMudAsTerrain)) {
                        surfaceCounts.merge(st.getBlock(), 1, Integer::sum);
                        BlockPos belowPos = pos.below();
                        BlockState belowSt = level.getBlockState(belowPos);
                        if (isValidNaturalTerrainBlock(level, belowPos, belowSt, allowMudAsTerrain)) {
                            subCounts.merge(belowSt.getBlock(), 1, Integer::sum);
                        }
                        break;
                    }
                    pos = pos.below();
                }
            }
        }

        return new Block[]{
                mostFrequent(surfaceCounts),
                mostFrequent(subCounts)
        };
    }

    private static boolean isValidNaturalTerrainBlock(ServerLevel level, BlockPos pos, BlockState state, boolean allowMud) {
        if (state.isAir() || !state.getFluidState().isEmpty() || state.canBeReplaced()) {
            return false;
        }
        if (state.getCollisionShape(level, pos).isEmpty()) {
            return false;
        }
        Block block = state.getBlock();
        if (!allowMud && (block == Blocks.MUD || block == Blocks.PACKED_MUD)) {
            return false;
        }
        String path = BuiltInRegistries.BLOCK.getKey(block).getPath();
        return !path.contains("log")
                && !path.contains("wood")
                && !path.contains("leaves")
                && !path.contains("planks")
                && !path.contains("slab")
                && !path.contains("stairs")
                && !path.contains("fence")
                && !path.contains("wall")
                && !path.contains("bricks")
                && !path.contains("cobblestone")
                && !path.contains("mushroom_block")
                && !path.equals("snow")
                && !path.equals("ice")
                && !path.equals("bedrock");
    }

    private static Block mostFrequent(Map<Block, Integer> counts) {
        Block best = null;
        int max = 0;
        for (Map.Entry<Block, Integer> entry : counts.entrySet()) {
            if (entry.getValue() > max) {
                max = entry.getValue();
                best = entry.getKey();
            }
        }
        return best;
    }

    private static Block resolveBlock(String path, Block fallback) {
        Block block = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("minecraft", path));
        return (block != null && block != Blocks.AIR) ? block : fallback;
    }

    public static String formatBiomeDisplayName(String biomePath) {
        return switch (biomePath) {
            case "plains" -> "Planície";
            case "sunflower_plains" -> "Planície de Girassóis";
            case "meadow" -> "Prado";
            case "forest" -> "Floresta";
            case "flower_forest" -> "Floresta de Flores";
            case "birch_forest", "old_growth_birch_forest" -> "Floresta de Bétulas";
            case "dark_forest" -> "Floresta Escura";
            case "cherry_grove" -> "Bosque de Cerejeiras";
            case "pale_garden" -> "Jardim Pálido";
            case "taiga" -> "Taiga";
            case "snowy_taiga" -> "Taiga Nevada";
            case "old_growth_pine_taiga", "old_growth_spruce_taiga" -> "Taiga Antiga";
            case "savanna", "savanna_plateau", "windswept_savanna" -> "Savana";
            case "desert" -> "Deserto";
            case "beach", "snowy_beach" -> "Praia";
            case "stony_shore" -> "Costa Pedregosa";
            case "badlands", "eroded_badlands", "wooded_badlands" -> "Terras Áridas";
            case "jungle", "sparse_jungle", "bamboo_jungle" -> "Selva";
            case "swamp" -> "Pântano";
            case "mangrove_swamp" -> "Pântano de Mangue";
            case "snowy_plains", "ice_spikes", "grove" -> "Planície Nevada";
            case "mushroom_fields" -> "Ilha de Cogumelos";
            case "windswept_hills", "windswept_forest", "windswept_gravelly_hills" -> "Colinas Ventosas";
            default -> {
                String[] parts = biomePath.split("_");
                StringBuilder sb = new StringBuilder();
                for (String p : parts) {
                    if (p.isEmpty()) continue;
                    if (!sb.isEmpty()) sb.append(' ');
                    sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1));
                }
                yield sb.isEmpty() ? "Terras Naturais" : sb.toString();
            }
        };
    }

    private static void placeKingdomBanners(ServerLevel level, KingdomData.Kingdom kingdom) {
        BlockState bannerState = kingdom.getBannerColor().getBannerBlock().defaultBlockState();
        int cx = kingdom.centerX;
        int cy = kingdom.centerY;
        int cz = kingdom.centerZ;
        int clampedTier = Math.min(kingdom.currentTier, 4);
        int radius = 5 + (clampedTier * 2);

        level.setBlock(new BlockPos(cx - 2, cy + 1, cz), bannerState, Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx + 2, cy + 1, cz), bannerState, Block.UPDATE_ALL);

        int gateDist = radius + 2;
        level.setBlock(new BlockPos(cx - 2, cy + 1, cz + gateDist), bannerState, Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx + 2, cy + 1, cz + gateDist), bannerState, Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx - 2, cy + 1, cz - gateDist), bannerState, Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx + 2, cy + 1, cz - gateDist), bannerState, Block.UPDATE_ALL);
    }

    private static String getCastleNbtForTier(int tier) {
        return switch (tier) {
            case 1 -> "castelo_nv1";
            case 2 -> "castelo_nv2";
            case 3 -> "castelo_nv3";
            case 4 -> "castelo_nv4";
            default -> "castelo_nv5";
        };
    }

    private static int getCastleYOffsetForTier(int tier) {
        return 0;
    }

    private static String getBarracksNbtForTier(int tier) {
        return switch (tier) {
            case 1 -> "quartel_nv1";
            case 2 -> "quartel_nv2";
            default -> "quartel_nv3";
        };
    }

    private static Rotation getBarracksRotationForTier(int tier) {
        return Rotation.COUNTERCLOCKWISE_90;
    }

    private static int getBarracksYOffsetForTier(int tier) {
        return 0;
    }

    private static String getMineNbtForTier(int tier) {
        return switch (tier) {
            case 1 -> "mina_nv1";
            case 2 -> "mina_nv2";
            default -> "mina_nv3";
        };
    }

    private static Rotation getMineRotationForTier(int tier) {
        return Rotation.CLOCKWISE_90;
    }

    private static int getMineBlocksAboveSurfaceForTier(int tier) {
        return switch (tier) {
            case 1 -> 4;
            case 2 -> 5;
            default -> 6;
        };
    }

    private static String getFarmNbtForTier(int tier) {
        return switch (tier) {
            case 1 -> "fazenda_nv1";
            case 2 -> "fazenda_nv2";
            default -> "fazenda_nv3";
        };
    }

    private static Rotation getFarmRotationForTier(int tier) {
        return Rotation.CLOCKWISE_180;
    }

    private static int getFarmYOffsetForTier(int tier) {
        return 0;
    }

    private static String getCarpenterNbtForTier(int tier) {
        return switch (tier) {
            case 1 -> "carpintaria_nv1";
            case 2 -> "carpintaria_nv2";
            default -> "carpintaria_nv3";
        };
    }

    private static Rotation getCarpenterRotationForTier(int tier) {
        return Rotation.NONE;
    }

    private static int getCarpenterYOffsetForTier(int tier) {
        return 0;
    }

    private static boolean tryPlaceNbt(ServerLevel level, String name, BlockPos center) {
        return tryPlaceNbtWithSize(level, name, center, Rotation.NONE) != null;
    }

    public static Vec3i tryPlaceMineNbt(ServerLevel level, String name, BlockPos surfaceCenter,
                                        Rotation rotation, int blocksAboveSurface) {
        Identifier structureId = Identifier.fromNamespaceAndPath(Onekingdown.MODID, name);
        Optional<StructureTemplate> templateOpt = level.getStructureTemplateManager().get(structureId);
        if (templateOpt.isEmpty()) {
            LOGGER.warn("Mina NBT nao encontrada ou invalida: {}", structureId);
            return null;
        }

        StructureTemplate template = templateOpt.get();
        Vec3i size = template.getSize();

        int placeY = surfaceCenter.getY() + blocksAboveSurface - size.getY() + 1;
        placeY = Math.max(level.getMinY() + 2, placeY);

        boolean rotated90 = (rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90);
        int effSizeX = (rotated90 ? size.getZ() : size.getX()) + 2;
        int effSizeZ = (rotated90 ? size.getX() : size.getZ()) + 2;
        int sizeY = size.getY();

        int minX = surfaceCenter.getX() - (effSizeX / 2);
        int minZ = surfaceCenter.getZ() - (effSizeZ / 2);

        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState stone = Blocks.STONE.defaultBlockState();
        BlockPos.MutableBlockPos mPos = new BlockPos.MutableBlockPos();

        BlockState[][][] original = new BlockState[effSizeX][sizeY][effSizeZ];
        for (int dx = 0; dx < effSizeX; dx++) {
            for (int dz = 0; dz < effSizeZ; dz++) {
                level.getChunk((minX + dx) >> 4, (minZ + dz) >> 4);
                for (int dy = 0; dy < sizeY; dy++) {
                    mPos.set(minX + dx, placeY + dy, minZ + dz);
                    original[dx][dy][dz] = level.getBlockState(mPos);
                    level.removeBlockEntity(mPos);
                    level.setBlock(mPos, air, FAST_BLOCK_FLAGS);
                }
            }
        }

        BlockPos placeOrigin = new BlockPos(
                surfaceCenter.getX() - (size.getX() / 2),
                placeY,
                surfaceCenter.getZ() - (size.getZ() / 2)
        );
        StructurePlaceSettings settings = new StructurePlaceSettings()
                .setRotation(rotation)
                .setRotationPivot(new BlockPos(size.getX() / 2, 0, size.getZ() / 2))
                .setIgnoreEntities(true);

        template.placeInWorld(level, placeOrigin, placeOrigin, settings, level.getRandom(), FAST_BLOCK_FLAGS);

        boolean[][][] isNbt = new boolean[effSizeX][sizeY][effSizeZ];
        for (int dx = 0; dx < effSizeX; dx++) {
            for (int dz = 0; dz < effSizeZ; dz++) {
                for (int dy = 0; dy < sizeY; dy++) {
                    mPos.set(minX + dx, placeY + dy, minZ + dz);
                    BlockState st = level.getBlockState(mPos);
                    if (!st.isAir()) {
                        isNbt[dx][dy][dz] = true;
                        if (st.is(Blocks.GRAVEL)) {
                            level.setBlock(mPos, stone, Block.UPDATE_ALL);
                        }
                    }
                }
            }
        }

        int surfaceY = surfaceCenter.getY();
        for (int dx = 0; dx < effSizeX; dx++) {
            for (int dz = 0; dz < effSizeZ; dz++) {
                for (int dy = 0; dy < sizeY; dy++) {
                    if (isNbt[dx][dy][dz]) continue;

                    int worldY = placeY + dy;
                    if (worldY > surfaceY) continue;

                    boolean hasFloor = false;
                    for (int y = dy - 1; y >= 0; y--) {
                        if (isNbt[dx][y][dz]) { hasFloor = true; break; }
                    }

                    boolean hasCeiling = false;
                    for (int y = dy + 1; y < sizeY; y++) {
                        if (isNbt[dx][y][dz]) { hasCeiling = true; break; }
                    }

                    boolean hasWest = false, hasEast = false;
                    for (int x = dx - 1; x >= 0; x--) {
                        if (isNbt[x][dy][dz]) { hasWest = true; break; }
                    }
                    for (int x = dx + 1; x < effSizeX; x++) {
                        if (isNbt[x][dy][dz]) { hasEast = true; break; }
                    }

                    boolean hasNorth = false, hasSouth = false;
                    for (int z = dz - 1; z >= 0; z--) {
                        if (isNbt[dx][dy][z]) { hasNorth = true; break; }
                    }
                    for (int z = dz + 1; z < effSizeZ; z++) {
                        if (isNbt[dx][dy][z]) { hasSouth = true; break; }
                    }

                    boolean insideMine = (hasFloor && hasCeiling)
                            || (hasFloor && ((hasWest && hasEast) || (hasNorth && hasSouth)));

                    if (!insideMine) {
                        BlockState orig = original[dx][dy][dz];
                        if (!orig.isAir()) {
                            mPos.set(minX + dx, worldY, minZ + dz);
                            level.setBlock(mPos, orig.is(Blocks.GRAVEL) ? stone : orig, Block.UPDATE_ALL);
                        }
                    }
                }
            }
        }

        LOGGER.info("Mina NBT {} colocada em {} (baseY={}, altura={}, rotacao={})",
                structureId, surfaceCenter, placeY, sizeY, rotation);
        return size;
    }

    private static Vec3i tryPlaceNbtWithSize(ServerLevel level, String name, BlockPos center, Rotation rotation) {
        Identifier structureId = Identifier.fromNamespaceAndPath(Onekingdown.MODID, name);
        Optional<StructureTemplate> templateOpt = level.getStructureTemplateManager().get(structureId);
        if (templateOpt.isPresent()) {
            StructureTemplate template = templateOpt.get();
            Vec3i size = template.getSize();
            BlockPos placeOrigin = new BlockPos(
                    center.getX() - (size.getX() / 2),
                    center.getY(),
                    center.getZ() - (size.getZ() / 2)
            );
            StructurePlaceSettings settings = new StructurePlaceSettings()
                    .setRotation(rotation)
                    .setRotationPivot(new BlockPos(size.getX() / 2, 0, size.getZ() / 2))
                    .setIgnoreEntities(true);

            template.placeInWorld(level, placeOrigin, placeOrigin, settings, level.getRandom(), Block.UPDATE_ALL);
            LOGGER.info("Schematic NBT {} colocado em {} (rotacao {})", structureId, center, rotation);
            return size;
        }
        LOGGER.warn("Schematic NBT nao encontrado ou invalido: {}", structureId);
        return null;
    }

    public static BlockPos getMineFrontChestPos(KingdomData.Kingdom kingdom) {
        BlockPos minePos = kingdom.getMinePos();
        int eastOffset = switch (kingdom.currentTier) {
            case 1 -> 8;
            case 2 -> 11;
            default -> 13;
        };
        return new BlockPos(minePos.getX() + eastOffset, minePos.getY() + 1, minePos.getZ() - 3);
    }

    private static BlockPos placeMineFrontChest(ServerLevel level, KingdomData.Kingdom kingdom, BiomePalette palette) {
        BlockPos chestPos = getMineFrontChestPos(kingdom);
        level.getChunk(chestPos.getX() >> 4, chestPos.getZ() >> 4);
        level.setBlock(chestPos.below(), palette.surfaceBlock().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(chestPos.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        return chestPos;
    }

    public static BlockPos getFarmFrontChestPos(KingdomData.Kingdom kingdom) {
        BlockPos farmPos = kingdom.getFarmPos();
        int southOffset = switch (kingdom.currentTier) {
            case 1 -> 8;
            case 2 -> 10;
            default -> 12;
        };
        return new BlockPos(farmPos.getX() + 3, farmPos.getY() + 1, farmPos.getZ() + southOffset);
    }

    private static BlockPos placeFarmFrontChest(ServerLevel level, KingdomData.Kingdom kingdom, BiomePalette palette) {
        BlockPos chestPos = getFarmFrontChestPos(kingdom);
        level.getChunk(chestPos.getX() >> 4, chestPos.getZ() >> 4);
        level.setBlock(chestPos.below(), palette.surfaceBlock().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(chestPos.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        return chestPos;
    }

    public static BlockPos getCarpenterFrontChestPos(KingdomData.Kingdom kingdom) {
        BlockPos carpPos = kingdom.getCarpenterPos();
        int northOffset = switch (kingdom.currentTier) {
            case 1 -> 8;
            case 2 -> 10;
            default -> 12;
        };
        return new BlockPos(carpPos.getX() - 3, carpPos.getY() + 1, carpPos.getZ() - northOffset);
    }

    private static BlockPos placeCarpenterFrontChest(ServerLevel level, KingdomData.Kingdom kingdom, BiomePalette palette) {
        BlockPos chestPos = getCarpenterFrontChestPos(kingdom);
        level.getChunk(chestPos.getX() >> 4, chestPos.getZ() >> 4);
        level.setBlock(chestPos.below(), palette.surfaceBlock().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(chestPos.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        return chestPos;
    }

    public static void removeChestsInArea(ServerLevel level, BlockPos center, int radius, int depth) {
        BlockPos min = center.offset(-radius, -depth, -radius);
        BlockPos max = center.offset(radius, 35, radius);

        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof ChestBlockEntity) {
                level.removeBlockEntity(pos);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    private static void clearContainersInArea(ServerLevel level, BlockPos center, int radius, int depth) {
        BlockPos min = center.offset(-radius, -depth, -radius);
        BlockPos max = center.offset(radius, 35, radius);

        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof Container container) {
                container.clearContent();
                be.setChanged();
            }
        }
    }

    private static List<ItemStack> collectAndClearArea(ServerLevel level, BlockPos center, int radius, int depth) {
        List<ItemStack> items = new ArrayList<>();
        BlockPos min = center.offset(-radius, -depth, -radius);
        BlockPos max = center.offset(radius, 35, radius);

        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof Container container) {
                for (int i = 0; i < container.getContainerSize(); i++) {
                    ItemStack stack = container.getItem(i);
                    if (!stack.isEmpty()) {
                        items.add(stack.copy());
                    }
                }
                container.clearContent();
                be.setChanged();
            }
        }
        return items;
    }

    private static void restoreItemsToArea(ServerLevel level, BlockPos center, int radius, int depth, List<ItemStack> remaining) {
        if (remaining.isEmpty()) return;
        BlockPos min = center.offset(-radius, -depth, -radius);
        BlockPos max = center.offset(radius, 35, radius);

        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            if (remaining.isEmpty()) break;
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof ChestBlockEntity container) {
                insertIntoContainer(container, remaining);
                be.setChanged();
            }
        }
    }

    private static void restoreFallbackChests(ServerLevel level, KingdomData.Kingdom kingdom, List<ItemStack> remaining) {
        int offset = 0;
        while (!remaining.isEmpty() && offset < 10) {
            BlockPos fallbackPos = new BlockPos(kingdom.centerX + 2 + offset, kingdom.centerY + 1, kingdom.centerZ);
            level.setBlock(fallbackPos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
            BlockEntity be = level.getBlockEntity(fallbackPos);
            if (be instanceof Container container) {
                insertIntoContainer(container, remaining);
                be.setChanged();
            }
            offset++;
        }
    }

    private static void prepareTerritoryPlatform(ServerLevel level, KingdomData.Kingdom kingdom, BiomePalette palette) {
        int minX = kingdom.getMinX();
        int maxX = kingdom.getMaxX();
        int minZ = kingdom.getMinZ();
        int maxZ = kingdom.getMaxZ();
        int baseY = kingdom.centerY;
        int minFillY = Math.max(level.getMinY(), baseY - 18);

        BlockState subSurface = palette.subSurfaceBlock().defaultBlockState();
        BlockState borderState = palette.borderBlock().defaultBlockState();
        BlockState surfaceState = palette.surfaceBlock().defaultBlockState();
        BlockState airState = Blocks.AIR.defaultBlockState();

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                int worldTopY = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                int clearTopY = Math.max(baseY + 26, worldTopY + 2);
                for (int y = clearTopY; y >= baseY + 1; y--) {
                    pos.set(x, y, z);
                    if (!level.getBlockState(pos).isAir()) {
                        level.setBlock(pos, airState, FAST_BLOCK_FLAGS);
                    }
                }

                boolean isBorder = (x == minX || x == maxX || z == minZ || z == maxZ);
                pos.set(x, baseY, z);
                level.setBlock(pos, isBorder ? borderState : surfaceState, FAST_BLOCK_FLAGS);

                for (int y = baseY - 1; y >= minFillY; y--) {
                    pos.set(x, y, z);
                    if (y >= baseY - 3) {
                        level.setBlock(pos, subSurface, FAST_BLOCK_FLAGS);
                    } else {
                        BlockState existing = level.getBlockState(pos);
                        boolean needsFill = existing.isAir()
                                || !existing.getFluidState().isEmpty()
                                || existing.canBeReplaced();
                        if (!needsFill) {
                            break;
                        }
                        level.setBlock(pos, subSurface, FAST_BLOCK_FLAGS);
                    }
                }
            }
        }

        clearDroppedItems(level, kingdom);
    }

    private static void clearDroppedItems(ServerLevel level, KingdomData.Kingdom kingdom) {
        AABB box = new AABB(
                kingdom.getMinX() - 2, kingdom.centerY - 5, kingdom.getMinZ() - 2,
                kingdom.getMaxX() + 3, kingdom.centerY + 80, kingdom.getMaxZ() + 3
        );
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, box)) {
            item.discard();
        }
    }

    private static void buildConnectingPaths(ServerLevel level, KingdomData.Kingdom kingdom, BiomePalette palette) {
        int cx = kingdom.centerX;
        int cy = kingdom.centerY;
        int cz = kingdom.centerZ;

        int minPathX = Math.min(kingdom.getMinePos().getX(), cx);
        int maxPathX = Math.max(kingdom.getBarracksPos().getX(), cx);
        int minPathZ = Math.min(kingdom.getFarmPos().getZ(), cz);
        int maxPathZ = Math.max(kingdom.getCarpenterPos().getZ(), cz);
        BlockState pathState = palette.pathBlock().defaultBlockState();

        for (int x = minPathX; x <= maxPathX; x++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos pos = new BlockPos(x, cy, cz + dz);
                if (level.getBlockState(pos).is(palette.surfaceBlock())) {
                    level.setBlock(pos, pathState, Block.UPDATE_ALL);
                }
            }
        }
        for (int z = minPathZ; z <= cz; z++) {
            for (int dx = -1; dx <= 1; dx++) {
                BlockPos pos = new BlockPos(cx + dx, cy, z);
                if (level.getBlockState(pos).is(palette.surfaceBlock())) {
                    level.setBlock(pos, pathState, Block.UPDATE_ALL);
                }
            }
        }
        for (int z = cz; z <= maxPathZ; z++) {
            for (int dx = -1; dx <= 1; dx++) {
                BlockPos pos = new BlockPos(cx + dx, cy, z);
                if (level.getBlockState(pos).is(palette.surfaceBlock())) {
                    level.setBlock(pos, pathState, Block.UPDATE_ALL);
                }
            }
        }
    }

    private static void buildProceduralCastle(ServerLevel level, KingdomData.Kingdom kingdom, int tier, BiomePalette palette) {
        int clampedTier = Math.min(tier, 4);
        int radius = 5 + (clampedTier * 2);
        int wallHeight = 3 + (clampedTier * 2);

        BlockState wallBlock = switch (clampedTier) {
            case 1 -> palette.planksBlock().defaultBlockState();
            case 2 -> palette.stoneAccentBlock().defaultBlockState();
            case 3 -> palette.borderBlock().defaultBlockState();
            default -> Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        };

        BlockState pillarBlock = switch (clampedTier) {
            case 1 -> palette.logBlock().defaultBlockState();
            case 2 -> palette.borderBlock().defaultBlockState();
            case 3 -> Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
            default -> Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        };

        BlockState floorBlock = switch (clampedTier) {
            case 1 -> palette.stoneAccentBlock().defaultBlockState();
            case 2 -> palette.borderBlock().defaultBlockState();
            default -> Blocks.POLISHED_ANDESITE.defaultBlockState();
        };

        int cx = kingdom.centerX;
        int cy = kingdom.centerY;
        int cz = kingdom.centerZ;

        for (int x = cx - radius; x <= cx + radius; x++) {
            for (int z = cz - radius; z <= cz + radius; z++) {
                level.setBlock(new BlockPos(x, cy, z), floorBlock, Block.UPDATE_ALL);
            }
        }

        for (int x = cx - radius; x <= cx + radius; x++) {
            for (int z = cz - radius; z <= cz + radius; z++) {
                boolean isEdgeX = (x == cx - radius || x == cx + radius);
                boolean isEdgeZ = (z == cz - radius || z == cz + radius);
                if (!isEdgeX && !isEdgeZ) continue;

                boolean isCorner = isEdgeX && isEdgeZ;
                boolean isGate = ((z == cz + radius || z == cz - radius) && Math.abs(x - cx) <= 1)
                        || ((x == cx + radius || x == cx - radius) && Math.abs(z - cz) <= 1);

                for (int dy = 1; dy <= wallHeight; dy++) {
                    if (isGate && dy <= 3) continue;
                    level.setBlock(new BlockPos(x, cy + dy, z), isCorner ? pillarBlock : wallBlock, Block.UPDATE_ALL);
                }

                if (!isCorner && ((x + z) % 2 == 0)) {
                    level.setBlock(new BlockPos(x, cy + wallHeight + 1, z), wallBlock, Block.UPDATE_ALL);
                }
            }
        }

        level.setBlock(new BlockPos(cx, cy, cz), Blocks.GOLD_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx, cy + 1, cz - 2), Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx - 2, cy + 1, cz - 2), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx + 2, cy + 1, cz - 2), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_ALL);
    }

    private static void buildProceduralBarracks(ServerLevel level, BlockPos center, int tier, BiomePalette palette) {
        int cx = center.getX();
        int cy = center.getY();
        int cz = center.getZ();
        int r = 4;

        BlockState floor = palette.stoneAccentBlock().defaultBlockState();
        BlockState wall = tier >= 2 ? palette.borderBlock().defaultBlockState() : palette.planksBlock().defaultBlockState();
        BlockState roof = palette.slabBlock().defaultBlockState();

        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                level.setBlock(new BlockPos(x, cy, z), floor, Block.UPDATE_ALL);
                boolean edge = (x == cx - r || x == cx + r || z == cz - r || z == cz + r);
                boolean entrance = (x == cx - r && Math.abs(z - cz) <= 1);
                if (edge && !entrance) {
                    for (int dy = 1; dy <= 3; dy++) {
                        level.setBlock(new BlockPos(x, cy + dy, z), wall, Block.UPDATE_ALL);
                    }
                }
                level.setBlock(new BlockPos(x, cy + 4, z), roof, Block.UPDATE_ALL);
            }
        }

        level.setBlock(new BlockPos(cx + 2, cy + 1, cz - 2), Blocks.ANVIL.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx + 2, cy + 1, cz + 2), Blocks.SMITHING_TABLE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx, cy + 3, cz), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_ALL);
    }

    private static void buildProceduralMine(ServerLevel level, BlockPos center, int tier, BiomePalette palette) {
        int cx = center.getX();
        int cy = center.getY();
        int cz = center.getZ();
        int r = 4;

        BlockState fence = palette.fenceBlock().defaultBlockState();
        BlockState beam = palette.planksBlock().defaultBlockState();

        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                level.setBlock(new BlockPos(x, cy, z), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            }
        }

        for (int z = cz - 2; z <= cz + 2; z++) {
            level.setBlock(new BlockPos(cx - 2, cy + 1, z), fence, Block.UPDATE_ALL);
            level.setBlock(new BlockPos(cx - 2, cy + 2, z), fence, Block.UPDATE_ALL);
            level.setBlock(new BlockPos(cx - 2, cy + 3, z), beam, Block.UPDATE_ALL);
        }

        level.setBlock(new BlockPos(cx - 3, cy + 1, cz - 1), Blocks.IRON_ORE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx - 3, cy + 1, cz + 1), Blocks.GOLD_ORE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx - 3, cy + 2, cz), Blocks.COAL_ORE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx - 1, cy + 1, cz), Blocks.RAIL.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx + 1, cy + 1, cz - 2), Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx + 1, cy + 1, cz + 2), Blocks.BLAST_FURNACE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx - 2, cy + 4, cz), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_ALL);
    }

    private static void buildProceduralFarm(ServerLevel level, BlockPos center, int tier, BiomePalette palette) {
        int cx = center.getX();
        int cy = center.getY();
        int cz = center.getZ();
        int r = 4;

        BlockState borderGround = palette.surfaceBlock().defaultBlockState();
        BlockState fence = palette.fenceBlock().defaultBlockState();

        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                boolean border = (x == cx - r || x == cx + r || z == cz - r || z == cz + r);
                boolean gate = (z == cz + r && Math.abs(x - cx) <= 1);
                if (border) {
                    level.setBlock(new BlockPos(x, cy, z), borderGround, Block.UPDATE_ALL);
                    if (!gate) {
                        level.setBlock(new BlockPos(x, cy + 1, z), fence, Block.UPDATE_ALL);
                    }
                } else if (x == cx && z == cz) {
                    level.setBlock(new BlockPos(x, cy, z), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
                } else {
                    level.setBlock(new BlockPos(x, cy, z), Blocks.FARMLAND.defaultBlockState(), Block.UPDATE_ALL);
                    level.setBlock(new BlockPos(x, cy + 1, z), Blocks.WHEAT.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }

        level.setBlock(new BlockPos(cx - 2, cy + 1, cz + 3), Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx + 2, cy + 1, cz + 3), Blocks.SMOKER.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx + 3, cy + 1, cz + 3), Blocks.HAY_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
    }

    private static void buildProceduralCarpenter(ServerLevel level, BlockPos center, int tier, BiomePalette palette) {
        int cx = center.getX();
        int cy = center.getY();
        int cz = center.getZ();
        int r = 4;

        BlockState floor = palette.planksBlock().defaultBlockState();
        BlockState pillar = palette.logBlock().defaultBlockState();
        BlockState fence = palette.fenceBlock().defaultBlockState();
        BlockState roof = palette.slabBlock().defaultBlockState();

        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                level.setBlock(new BlockPos(x, cy, z), floor, Block.UPDATE_ALL);
                boolean isCorner = (x == cx - r || x == cx + r) && (z == cz - r || z == cz + r);
                boolean isEdge = (x == cx - r || x == cx + r || z == cz - r || z == cz + r);
                boolean entrance = (z == cz - r && Math.abs(x - cx) <= 1);

                if (isCorner) {
                    for (int dy = 1; dy <= 3; dy++) {
                        level.setBlock(new BlockPos(x, cy + dy, z), pillar, Block.UPDATE_ALL);
                    }
                } else if (isEdge && !entrance) {
                    level.setBlock(new BlockPos(x, cy + 1, z), fence, Block.UPDATE_ALL);
                }
                level.setBlock(new BlockPos(x, cy + 4, z), roof, Block.UPDATE_ALL);
            }
        }

        level.setBlock(new BlockPos(cx - 2, cy + 1, cz + 2), Blocks.CRAFTING_TABLE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx + 2, cy + 1, cz + 2), pillar, Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx + 2, cy + 2, cz + 2), pillar, Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx, cy + 1, cz + 3), Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx, cy + 3, cz), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_ALL);
    }

    private static void insertIntoContainer(Container container, List<ItemStack> remaining) {
        for (int i = 0; i < container.getContainerSize() && !remaining.isEmpty(); i++) {
            if (container.getItem(i).isEmpty()) {
                container.setItem(i, remaining.remove(0));
            }
        }
    }

    public static void buildDirtRoadToCenter(ServerLevel level, KingdomData.Kingdom from, int targetX, int targetZ) {
        buildSmoothRoad(level, from, null, targetX, targetZ, true);
    }

    private static void buildSmoothRoad(ServerLevel level, KingdomData.Kingdom from, KingdomData.Kingdom to,
                                        int targetX, int targetZ, boolean stopNearCenter) {
        int x0 = from.centerX;
        int z0 = from.centerZ;

        int dx = targetX - x0;
        int dz = targetZ - z0;
        int steps = Math.max(Math.abs(dx), Math.abs(dz));
        if (steps <= 0) return;

        final int halfWidth = 2;
        final int seaLevel = 63;
        final boolean horizontal = Math.abs(dx) >= Math.abs(dz);

        BlockState roadTop = Blocks.MUD.defaultBlockState();
        BlockState roadBase = Blocks.PACKED_MUD.defaultBlockState();
        BlockState pillarBlock = Blocks.COBBLESTONE.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();

        int currentY = Math.max(seaLevel, from.centerY);
        int stepsSinceSlope = 0;

        BlockPos.MutableBlockPos mPos = new BlockPos.MutableBlockPos();

        for (int i = 0; i <= steps; i++) {
            int cx = x0 + Math.round((float) dx * i / steps);
            int cz = z0 + Math.round((float) dz * i / steps);

            BlockPos check = new BlockPos(cx, from.centerY, cz);
            if (from.contains(check) || (to != null && to.contains(check))) {
                currentY = Math.max(seaLevel, from.centerY);
                stepsSinceSlope = 0;
                continue;
            }

            if (stopNearCenter && Math.abs(cx - targetX) <= 16 && Math.abs(cz - targetZ) <= 16) {
                continue;
            }

            level.getChunk(cx >> 4, cz >> 4);

            // Altura alvo do terreno no eixo central, mantendo sempre acima do nivel da agua
            int rawTerrainY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz) - 1;
            int desiredY = Math.max(seaLevel, rawTerrainY);

            // Se houver reino destino e estivermos perto, converge suavemente para a altura dele
            if (to != null && (steps - i) <= 24) {
                desiredY = Math.max(seaLevel, to.centerY);
            }

            // Limita a inclinacao a no maximo 1 bloco a cada 2 passos
            stepsSinceSlope++;
            if (stepsSinceSlope >= 2) {
                if (desiredY > currentY) {
                    currentY++;
                    stepsSinceSlope = 0;
                } else if (desiredY < currentY) {
                    currentY--;
                    stepsSinceSlope = 0;
                }
            }

            boolean placePillarRow = (i % 5 == 0);

            for (int w = -halfWidth; w <= halfWidth; w++) {
                int rx = horizontal ? cx : cx + w;
                int rz = horizontal ? cz + w : cz;

                level.getChunk(rx >> 4, rz >> 4);

                // 1. Piso nivelado da estrada
                mPos.set(rx, currentY, rz);
                level.setBlock(mPos, roadTop, FAST_BLOCK_FLAGS);

                // 2. Base solida logo abaixo do piso (evita buracos)
                mPos.set(rx, currentY - 1, rz);
                level.setBlock(mPos, roadBase, FAST_BLOCK_FLAGS);

                // 3. Pilares nas bordas a cada 5 passos quando estiver sobre ar ou agua (ponte)
                if (placePillarRow && (w == -halfWidth || w == halfWidth)) {
                    for (int py = currentY - 2; py >= Math.max(level.getMinY() + 2, currentY - 24); py--) {
                        mPos.set(rx, py, rz);
                        BlockState existing = level.getBlockState(mPos);
                        boolean emptyOrFluid = existing.isAir() || !existing.getFluidState().isEmpty() || existing.canBeReplaced();
                        if (!emptyOrFluid) {
                            break;
                        }
                        level.setBlock(mPos, pillarBlock, FAST_BLOCK_FLAGS);
                    }
                }

                // 4. Corte limpo acima da estrada (4 blocos de altura livre em morros e florestas)
                for (int clearY = 1; clearY <= 4; clearY++) {
                    mPos.set(rx, currentY + clearY, rz);
                    if (!level.getBlockState(mPos).isAir()) {
                        level.setBlock(mPos, air, FAST_BLOCK_FLAGS);
                    }
                }
            }
        }
    }
}
