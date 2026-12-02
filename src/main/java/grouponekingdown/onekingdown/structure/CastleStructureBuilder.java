package grouponekingdown.onekingdown.kingdom;

import com.mojang.logging.LogUtils;
import grouponekingdown.onekingdown.Onekingdown;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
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
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class CastleStructureBuilder {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int FAST_BLOCK_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    public static void buildOrUpgradeCastle(ServerLevel level, KingdomData.Kingdom kingdom) {
        int tier = kingdom.currentTier;
        KingdomTheme theme = kingdom.getTheme();

        // 1. Preservar itens separados por setor antes da reconstrucao
        List<ItemStack> savedFarmItems = collectAndClearArea(level, kingdom.getFarmPos(), 18);
        List<ItemStack> savedMineItems = collectAndClearArea(level, kingdom.getMinePos(), 18);
        List<ItemStack> savedBarracksItems = collectAndClearArea(level, kingdom.getBarracksPos(), 18);
        List<ItemStack> savedCastleItems = collectAndClearContainers(level, kingdom);

        // 2. Nivelar e limpar a plataforma completa do reino com o terreno escolhido
        prepareTerritoryPlatform(level, kingdom, theme);

        // 3. Construir Castelo no centro + Quartel (Leste) + Mina (Oeste) + Plantacao (Norte)
        String castleNbt = getCastleNbtForTier(tier);
        boolean placedCastle = (castleNbt != null) && tryPlaceNbt(level, castleNbt, kingdom.getCenterPos().below());
        if (!placedCastle) {
            placedCastle = tryPlaceNbt(level, "castle_tier_" + tier, kingdom.getCenterPos());
        }
        if (!placedCastle) {
            buildProceduralCastle(level, kingdom, tier);
        } else {
            clearContainersInArea(level, kingdom.getCenterPos(), 20);
        }

        if (!tryPlaceNbt(level, "barracks_tier_" + tier, kingdom.getBarracksPos())) {
            buildProceduralBarracks(level, kingdom.getBarracksPos(), tier);
        }

        if (!tryPlaceNbt(level, "mine_tier_" + tier, kingdom.getMinePos())) {
            buildProceduralMine(level, kingdom.getMinePos(), tier);
        }

        BlockPos farmChestPos = null;
        String farmNbt = getFarmNbtForTier(tier);
        Rotation farmRotation = (tier >= 4) ? Rotation.CLOCKWISE_180 : Rotation.NONE;
        Vec3i farmSize = (farmNbt != null) ? tryPlaceNbtWithSize(level, farmNbt, kingdom.getFarmPos(), farmRotation) : null;
        if (farmSize == null) {
            farmSize = tryPlaceNbtWithSize(level, "farm_tier_" + tier, kingdom.getFarmPos(), Rotation.NONE);
        }
        if (farmSize == null) {
            buildProceduralFarm(level, kingdom.getFarmPos(), tier);
        } else {
            clearContainersInArea(level, kingdom.getFarmPos(), 18);
            farmChestPos = placeChestNextToNbt(level, kingdom.getFarmPos(), farmSize, theme);
        }

        // 4. Caminhos tematicos ligando o Castelo as construcoes
        buildConnectingPaths(level, kingdom, theme);

        // 5. Estandartes (bandeiras) com a cor do reino
        placeKingdomBanners(level, kingdom);

        // 6. Restaurar cada setor apenas nos seus proprios baus
        if (farmChestPos != null && !savedFarmItems.isEmpty()) {
            BlockEntity be = level.getBlockEntity(farmChestPos);
            if (be instanceof Container container) {
                container.clearContent();
                insertIntoContainer(container, savedFarmItems);
                be.setChanged();
            }
        } else {
            restoreItemsToArea(level, kingdom.getFarmPos(), 18, savedFarmItems);
        }

        restoreItemsToArea(level, kingdom.getMinePos(), 18, savedMineItems);
        restoreItemsToArea(level, kingdom.getBarracksPos(), 18, savedBarracksItems);

        savedCastleItems.addAll(savedFarmItems);
        savedCastleItems.addAll(savedMineItems);
        savedCastleItems.addAll(savedBarracksItems);
        restoreItemsToArea(level, kingdom.getCenterPos(), 20, savedCastleItems);

        restoreFallbackChests(level, kingdom, savedCastleItems);

        // 7. Garante que nenhum item solto ficou no chao apos posicionar NBTs e caminhos
        clearDroppedItems(level, kingdom);
    }

    private static void placeKingdomBanners(ServerLevel level, KingdomData.Kingdom kingdom) {
        BlockState bannerState = kingdom.getBannerColor().getBannerBlock().defaultBlockState();
        int cx = kingdom.centerX;
        int cy = kingdom.centerY;
        int cz = kingdom.centerZ;
        int clampedTier = Math.min(kingdom.currentTier, 4);
        int radius = 5 + (clampedTier * 2);

        // Estandartes ao lado do trono
        level.setBlock(new BlockPos(cx - 2, cy + 1, cz), bannerState, Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx + 2, cy + 1, cz), bannerState, Block.UPDATE_ALL);

        // Estandartes nos portoes (Sul e Norte) do castelo
        int gateDist = radius + 2;
        level.setBlock(new BlockPos(cx - 2, cy + 1, cz + gateDist), bannerState, Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx + 2, cy + 1, cz + gateDist), bannerState, Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx - 2, cy + 1, cz - gateDist), bannerState, Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx + 2, cy + 1, cz - gateDist), bannerState, Block.UPDATE_ALL);
    }

    private static String getCastleNbtForTier(int tier) {
        if (tier == 3) {
            return "castelo_nv3";
        }
        return null;
    }

    private static String getFarmNbtForTier(int tier) {
        if (tier >= 4) {
            return "farm_house_nv4_by_norcik1";
        } else if (tier >= 2) {
            return "farm_house_nv2_by_potatoplaysgames";
        }
        return null;
    }

    private static boolean tryPlaceNbt(ServerLevel level, String name, BlockPos center) {
        return tryPlaceNbtWithSize(level, name, center, Rotation.NONE) != null;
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
        return null;
    }

    private static BlockPos placeChestNextToNbt(ServerLevel level, BlockPos center, Vec3i size, KingdomTheme theme) {
        int southEdgeZ = center.getZ() - (size.getZ() / 2) + size.getZ();
        BlockPos chestPos = new BlockPos(center.getX() + 2, center.getY() + 1, southEdgeZ);

        level.setBlock(chestPos.below(), theme.surfaceBlock.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(chestPos.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        return chestPos;
    }

    private static void clearContainersInArea(ServerLevel level, BlockPos center, int radius) {
        BlockPos min = center.offset(-radius, -2, -radius);
        BlockPos max = center.offset(radius, 25, radius);

        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof Container container) {
                container.clearContent();
                be.setChanged();
            }
        }
    }

    private static List<ItemStack> collectAndClearArea(ServerLevel level, BlockPos center, int radius) {
        List<ItemStack> items = new ArrayList<>();
        BlockPos min = center.offset(-radius, -2, -radius);
        BlockPos max = center.offset(radius, 25, radius);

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

    private static List<ItemStack> collectAndClearContainers(ServerLevel level, KingdomData.Kingdom kingdom) {
        List<ItemStack> items = new ArrayList<>();
        BlockPos min = new BlockPos(kingdom.getMinX(), kingdom.centerY - 2, kingdom.getMinZ());
        BlockPos max = new BlockPos(kingdom.getMaxX(), kingdom.centerY + 35, kingdom.getMaxZ());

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

    private static void restoreItemsToArea(ServerLevel level, BlockPos center, int radius, List<ItemStack> remaining) {
        if (remaining.isEmpty()) return;
        BlockPos min = center.offset(-radius, -1, -radius);
        BlockPos max = center.offset(radius, 25, radius);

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

    private static void prepareTerritoryPlatform(ServerLevel level, KingdomData.Kingdom kingdom, KingdomTheme theme) {
        int minX = kingdom.getMinX();
        int maxX = kingdom.getMaxX();
        int minZ = kingdom.getMinZ();
        int maxZ = kingdom.getMaxZ();
        int baseY = kingdom.centerY;
        int minFillY = Math.max(level.getMinY(), baseY - 18);

        BlockState subSurface = theme.subSurfaceBlock.defaultBlockState();
        BlockState borderState = theme.borderBlock.defaultBlockState();
        BlockState surfaceState = theme.surfaceBlock.defaultBlockState();
        BlockState airState = Blocks.AIR.defaultBlockState();

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                // 1. Limpa de cima para baixo ate o topo real do terreno
                int worldTopY = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                int clearTopY = Math.max(baseY + 26, worldTopY + 2);
                for (int y = clearTopY; y >= baseY + 1; y--) {
                    pos.set(x, y, z);
                    if (!level.getBlockState(pos).isAir()) {
                        level.setBlock(pos, airState, FAST_BLOCK_FLAGS);
                    }
                }

                // 2. Superficie e borda do reino
                boolean isBorder = (x == minX || x == maxX || z == minZ || z == maxZ);
                pos.set(x, baseY, z);
                level.setBlock(pos, isBorder ? borderState : surfaceState, FAST_BLOCK_FLAGS);

                // 3. Fundacao: 3 camadas fixas + preenchimento limitado ate o chao solido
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
                            break; // Encostou em terreno solido natural
                        }
                        level.setBlock(pos, subSurface, FAST_BLOCK_FLAGS);
                    }
                }
            }
        }

        // Remove qualquer semente, muda ou bloco que tenha dropado durante a limpeza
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

    private static void buildConnectingPaths(ServerLevel level, KingdomData.Kingdom kingdom, KingdomTheme theme) {
        int cx = kingdom.centerX;
        int cy = kingdom.centerY;
        int cz = kingdom.centerZ;

        int minPathX = Math.min(kingdom.getMinePos().getX(), cx);
        int maxPathX = Math.max(kingdom.getBarracksPos().getX(), cx);
        int minPathZ = Math.min(kingdom.getFarmPos().getZ(), cz);
        BlockState pathState = theme.pathBlock.defaultBlockState();

        // Caminho Leste-Oeste (Mina <-> Castelo <-> Quartel)
        for (int x = minPathX; x <= maxPathX; x++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos pos = new BlockPos(x, cy, cz + dz);
                if (level.getBlockState(pos).is(theme.surfaceBlock)) {
                    level.setBlock(pos, pathState, Block.UPDATE_ALL);
                }
            }
        }
        // Caminho Norte (Castelo <-> Plantacao)
        for (int z = minPathZ; z <= cz; z++) {
            for (int dx = -1; dx <= 1; dx++) {
                BlockPos pos = new BlockPos(cx + dx, cy, z);
                if (level.getBlockState(pos).is(theme.surfaceBlock)) {
                    level.setBlock(pos, pathState, Block.UPDATE_ALL);
                }
            }
        }
    }

    private static void buildProceduralCastle(ServerLevel level, KingdomData.Kingdom kingdom, int tier) {
        int clampedTier = Math.min(tier, 4);
        int radius = 5 + (clampedTier * 2);
        int wallHeight = 3 + (clampedTier * 2);

        BlockState wallBlock = switch (clampedTier) {
            case 1 -> Blocks.OAK_PLANKS.defaultBlockState();
            case 2 -> Blocks.COBBLESTONE.defaultBlockState();
            case 3 -> Blocks.STONE_BRICKS.defaultBlockState();
            default -> Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        };

        BlockState pillarBlock = switch (clampedTier) {
            case 1 -> Blocks.OAK_LOG.defaultBlockState();
            case 2 -> Blocks.STONE_BRICKS.defaultBlockState();
            case 3 -> Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
            default -> Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        };

        BlockState floorBlock = switch (clampedTier) {
            case 1 -> Blocks.COBBLESTONE.defaultBlockState();
            case 2 -> Blocks.STONE_BRICKS.defaultBlockState();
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

        // Trono do Rei e bau real
        level.setBlock(new BlockPos(cx, cy, cz), Blocks.GOLD_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx, cy + 1, cz - 2), Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx - 2, cy + 1, cz - 2), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx + 2, cy + 1, cz - 2), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_ALL);
    }

    private static void buildProceduralBarracks(ServerLevel level, BlockPos center, int tier) {
        int cx = center.getX();
        int cy = center.getY();
        int cz = center.getZ();
        int r = 4;

        BlockState wall = tier >= 2 ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState roof = Blocks.DARK_OAK_SLAB.defaultBlockState();

        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                level.setBlock(new BlockPos(x, cy, z), Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_ALL);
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
        level.setBlock(new BlockPos(cx, cy + 1, cz - 3), Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx, cy + 3, cz), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_ALL);
    }

    private static void buildProceduralMine(ServerLevel level, BlockPos center, int tier) {
        int cx = center.getX();
        int cy = center.getY();
        int cz = center.getZ();
        int r = 4;

        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                level.setBlock(new BlockPos(x, cy, z), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            }
        }

        for (int z = cz - 2; z <= cz + 2; z++) {
            level.setBlock(new BlockPos(cx - 2, cy + 1, z), Blocks.OAK_FENCE.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(new BlockPos(cx - 2, cy + 2, z), Blocks.OAK_FENCE.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(new BlockPos(cx - 2, cy + 3, z), Blocks.SPRUCE_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
        }

        level.setBlock(new BlockPos(cx - 3, cy + 1, cz - 1), Blocks.IRON_ORE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx - 3, cy + 1, cz + 1), Blocks.GOLD_ORE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx - 3, cy + 2, cz), Blocks.COAL_ORE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx - 1, cy + 1, cz), Blocks.RAIL.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx + 1, cy + 1, cz - 2), Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx + 1, cy + 1, cz + 2), Blocks.BLAST_FURNACE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx - 2, cy + 4, cz), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_ALL);
    }

    private static void buildProceduralFarm(ServerLevel level, BlockPos center, int tier) {
        int cx = center.getX();
        int cy = center.getY();
        int cz = center.getZ();
        int r = 4;

        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                boolean border = (x == cx - r || x == cx + r || z == cz - r || z == cz + r);
                boolean gate = (z == cz + r && Math.abs(x - cx) <= 1);
                if (border) {
                    level.setBlock(new BlockPos(x, cy, z), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                    if (!gate) {
                        level.setBlock(new BlockPos(x, cy + 1, z), Blocks.OAK_FENCE.defaultBlockState(), Block.UPDATE_ALL);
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

    private static void insertIntoContainer(Container container, List<ItemStack> remaining) {
        for (int i = 0; i < container.getContainerSize() && !remaining.isEmpty(); i++) {
            if (container.getItem(i).isEmpty()) {
                container.setItem(i, remaining.remove(0));
            }
        }
    }

    public static void applyKingdomBiome(ServerLevel level, KingdomData.Kingdom kingdom) {
        KingdomTheme theme = kingdom.getTheme();
        String biomePath = switch (theme) {
            case DESERT -> "desert";
            case ICE -> "snowy_plains";
            case TAIGA -> "taiga";
            case VOLCANIC -> "basalt_deltas";
            default -> "plains";
        };

        ResourceKey<Biome> biomeKey = ResourceKey.create(
                Registries.BIOME,
                Identifier.fromNamespaceAndPath("minecraft", biomePath)
        );

        Optional<Holder.Reference<Biome>> biomeOpt = level.registryAccess()
                .lookupOrThrow(Registries.BIOME)
                .get(biomeKey);
        if (biomeOpt.isEmpty()) return;

        Holder<Biome> targetBiome = biomeOpt.get();

        // Raio otimizado alem das muralhas para borda natural sem travar a geracao
        int extraRadius = 20;
        int halfSize = kingdom.sideSize / 2;
        int maxDist = halfSize + extraRadius;

        int minX = kingdom.centerX - maxDist;
        int maxX = kingdom.centerX + maxDist;
        int minZ = kingdom.centerZ - maxDist;
        int maxZ = kingdom.centerZ + maxDist;

        int minChunkX = minX >> 4;
        int maxChunkX = maxX >> 4;
        int minChunkZ = minZ >> 4;
        int maxChunkZ = maxZ >> 4;

        List<ChunkAccess> updatedChunks = new ArrayList<>();

        for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                LevelChunk chunk = level.getChunk(cx, cz);
                chunk.fillBiomesFromNoise((qx, qy, qz) -> {
                    int bx = QuartPos.toBlock(qx);
                    int bz = QuartPos.toBlock(qz);
                    double dist = Math.hypot(bx - kingdom.centerX, bz - kingdom.centerZ);
                    if (kingdom.contains(new BlockPos(bx, kingdom.centerY, bz)) || dist <= maxDist) {
                        return targetBiome;
                    }
                    return chunk.getNoiseBiome(qx, qy, qz);
                });

                chunk.markUnsaved();
                updatedChunks.add(chunk);
            }
        }

        if (!updatedChunks.isEmpty()) {
            level.getChunkSource().chunkMap.resendBiomesForChunks(updatedChunks);
        }

        // Transforma tambem os blocos da superficie ao redor do reino para combinar com o bioma
        blendSurroundingTerrain(level, kingdom, theme, extraRadius);
    }

    private static void blendSurroundingTerrain(ServerLevel level, KingdomData.Kingdom kingdom, KingdomTheme theme, int extraRadius) {
        int halfSize = kingdom.sideSize / 2;
        int outerRadius = halfSize + extraRadius;
        int minX = kingdom.centerX - outerRadius;
        int maxX = kingdom.centerX + outerRadius;
        int minZ = kingdom.centerZ - outerRadius;
        int maxZ = kingdom.centerZ + outerRadius;

        BlockState surface = theme.surfaceBlock.defaultBlockState();
        BlockState subSurface = theme.subSurfaceBlock.defaultBlockState();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                pos.set(x, kingdom.centerY, z);
                // Nao mexe no interior do reino (ja foi preparado pelo prepareTerritoryPlatform)
                if (kingdom.contains(pos)) continue;

                // Borda organica (ruido deterministico para nao ficar um circulo perfeito artificial)
                double dx = x - kingdom.centerX;
                double dz = z - kingdom.centerZ;
                double dist = Math.hypot(dx, dz);
                int jitter = ((x * 73856093 ^ z * 19349663) & 15) - 7;
                if (dist > outerRadius + jitter) continue;

                int topY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
                if (topY <= level.getMinY() + 1) continue;

                pos.set(x, topY, z);
                BlockState current = level.getBlockState(pos);

                // Se for agua no tema Gelo, congela a superficie
                if (!level.getFluidState(pos).isEmpty()) {
                    if (theme == KingdomTheme.ICE) {
                        level.setBlock(pos, Blocks.ICE.defaultBlockState(), FAST_BLOCK_FLAGS);
                    }
                    continue;
                }

                // Nao sobrescreve estradas de barro ja construidas
                if (current.is(Blocks.MUD) || current.is(Blocks.PACKED_MUD)) {
                    continue;
                }

                // Troca blocos naturais de superficie pelo bloco do bioma do reino
                if (isNaturalTerrainBlock(current)) {
                    level.setBlock(pos, surface, FAST_BLOCK_FLAGS);
                    pos.set(x, topY - 1, z);
                    if (isNaturalTerrainBlock(level.getBlockState(pos))) {
                        level.setBlock(pos, subSurface, FAST_BLOCK_FLAGS);
                    }

                    // Camada de neve fina em cima no tema Gelo
                    if (theme == KingdomTheme.ICE) {
                        pos.set(x, topY + 1, z);
                        if (level.getBlockState(pos).isAir()) {
                            level.setBlock(pos, Blocks.SNOW.defaultBlockState(), FAST_BLOCK_FLAGS);
                        }
                    }
                }
            }
        }
    }

    private static boolean isNaturalTerrainBlock(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK)
                || state.is(Blocks.DIRT)
                || state.is(Blocks.COARSE_DIRT)
                || state.is(Blocks.PODZOL)
                || state.is(Blocks.SAND)
                || state.is(Blocks.RED_SAND)
                || state.is(Blocks.SANDSTONE)
                || state.is(Blocks.SNOW_BLOCK)
                || state.is(Blocks.STONE)
                || state.is(Blocks.GRAVEL)
                || state.is(Blocks.MYCELIUM)
                || state.is(Blocks.TERRACOTTA);
    }

    public static void buildDirtRoadBetween(ServerLevel level, KingdomData.Kingdom from, KingdomData.Kingdom to) {
        int x0 = from.centerX;
        int z0 = from.centerZ;
        int x1 = to.centerX;
        int z1 = to.centerZ;

        int dx = x1 - x0;
        int dz = z1 - z0;
        int steps = Math.max(Math.abs(dx), Math.abs(dz));
        if (steps <= 0) return;

        int halfWidth = 2; // 5 blocos de largura
        boolean horizontal = Math.abs(dx) >= Math.abs(dz);
        BlockState mudBlock = Blocks.MUD.defaultBlockState();
        BlockState mudBase = Blocks.PACKED_MUD.defaultBlockState();

        for (int i = 0; i <= steps; i++) {
            int cx = x0 + Math.round((float) dx * i / steps);
            int cz = z0 + Math.round((float) dz * i / steps);

            BlockPos check = new BlockPos(cx, from.centerY, cz);
            if (from.contains(check) || to.contains(check)) {
                continue;
            }

            level.getChunk(cx >> 4, cz >> 4);

            for (int w = -halfWidth; w <= halfWidth; w++) {
                int rx = horizontal ? cx : cx + w;
                int rz = horizontal ? cz + w : cz;

                int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, rx, rz);
                BlockPos roadPos = new BlockPos(rx, surfaceY - 1, rz);

                // Se passar por agua ou vazio, cria base de barro compacto embaixo e barro em cima
                if (!level.getFluidState(roadPos).isEmpty() || level.getBlockState(roadPos.below()).isAir()) {
                    level.setBlock(roadPos.below(), mudBase, FAST_BLOCK_FLAGS);
                }
                level.setBlock(roadPos, mudBlock, FAST_BLOCK_FLAGS);

                for (int clearY = 1; clearY <= 4; clearY++) {
                    BlockPos above = roadPos.above(clearY);
                    if (!level.getBlockState(above).isAir()) {
                        level.setBlock(above, Blocks.AIR.defaultBlockState(), FAST_BLOCK_FLAGS);
                    }
                }
            }
        }
    }
    public static void buildDirtRoadToCenter(ServerLevel level, KingdomData.Kingdom from, int targetX, int targetZ) {
        int x0 = from.centerX;
        int z0 = from.centerZ;

        int dx = targetX - x0;
        int dz = targetZ - z0;
        int steps = Math.max(Math.abs(dx), Math.abs(dz));
        if (steps <= 0) return;

        int halfWidth = 2; // 5 blocos de largura
        boolean horizontal = Math.abs(dx) >= Math.abs(dz);
        BlockState mudBlock = Blocks.MUD.defaultBlockState();
        BlockState mudBase = Blocks.PACKED_MUD.defaultBlockState();

        for (int i = 0; i <= steps; i++) {
            int cx = x0 + Math.round((float) dx * i / steps);
            int cz = z0 + Math.round((float) dz * i / steps);

            // Nao invade o interior do reino de origem
            if (from.contains(new BlockPos(cx, from.centerY, cz))) {
                continue;
            }

            // Para a 16 blocos do centro exato para deixar a arena de invasao livre
            if (Math.abs(cx - targetX) <= 16 && Math.abs(cz - targetZ) <= 16) {
                continue;
            }

            level.getChunk(cx >> 4, cz >> 4);

            for (int w = -halfWidth; w <= halfWidth; w++) {
                int rx = horizontal ? cx : cx + w;
                int rz = horizontal ? cz + w : cz;

                int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, rx, rz);
                BlockPos roadPos = new BlockPos(rx, surfaceY - 1, rz);

                if (!level.getFluidState(roadPos).isEmpty() || level.getBlockState(roadPos.below()).isAir()) {
                    level.setBlock(roadPos.below(), mudBase, FAST_BLOCK_FLAGS);
                }
                level.setBlock(roadPos, mudBlock, FAST_BLOCK_FLAGS);

                for (int clearY = 1; clearY <= 4; clearY++) {
                    BlockPos above = roadPos.above(clearY);
                    if (!level.getBlockState(above).isAir()) {
                        level.setBlock(above, Blocks.AIR.defaultBlockState(), FAST_BLOCK_FLAGS);
                    }
                }
            }
        }
    }
}