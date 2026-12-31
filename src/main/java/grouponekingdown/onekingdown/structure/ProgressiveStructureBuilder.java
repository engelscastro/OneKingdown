package grouponekingdown.onekingdown.structure;

import grouponekingdown.onekingdown.Onekingdown;
import grouponekingdown.onekingdown.kingdom.CastleStructureBuilder;
import grouponekingdown.onekingdown.kingdom.KingdomData;
import grouponekingdown.onekingdown.kingdom.KingdomManager;
import grouponekingdown.onekingdown.kingdom.KingdomNpcManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class ProgressiveStructureBuilder {

    private static final List<ConstructionJob> ACTIVE_JOBS = new ArrayList<>();
    private static final int MAX_APPROACH_TICKS = 100; // 5s max para o Construtor chegar antes de iniciar

    private record BlockPlacement(BlockPos pos, BlockState state, int walkX, int walkZ) {}

    public static boolean isBuildingWallFor(String ownerUuid) {
        for (ConstructionJob job : ACTIVE_JOBS) {
            if (job.isWallJob && ownerUuid.equals(job.kingdomOwnerUuid)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Direcao nativa para onde a frente do .nbt aponta quando colocado com Rotation.NONE.
     */
    private static Direction getNativeFront(BuildableStructure structure) {
        return switch (structure) {
            case BARRACKS_NV1, BARRACKS_NV2, BARRACKS_NV3,
                 FARM_NV1, FARM_NV2, FARM_NV3,
                 MINA_NV1, MINA_NV2, MINA_NV3,
                 CARPENTER_NV1, CARPENTER_NV2, CARPENTER_NV3,
                 HOUSE_NV1,
                 IGREJA_NV1, IGREJA_NV2,
                 TORRE_MAGO,
                 CASTLE_NV3 -> Direction.NORTH;
            case HOUSE_NV2 -> Direction.EAST;
            default -> Direction.SOUTH;
        };
    }

    private static int dirIndex(Direction dir) {
        return switch (dir) {
            case SOUTH -> 0;
            case WEST -> 1;
            case NORTH -> 2;
            case EAST -> 3;
            default -> 0;
        };
    }

    private static float directionToYaw(Direction dir) {
        return switch (dir) {
            case SOUTH -> 0.0f;
            case WEST -> 90.0f;
            case NORTH -> 180.0f;
            case EAST -> -90.0f;
            default -> 0.0f;
        };
    }

    private static Rotation rotationBetween(Direction from, Direction to) {
        int steps = Math.floorMod(dirIndex(to) - dirIndex(from), 4);
        return switch (steps) {
            case 1 -> Rotation.CLOCKWISE_90;
            case 2 -> Rotation.CLOCKWISE_180;
            case 3 -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    public static boolean startConstruction(ServerLevel level, KingdomData.Kingdom kingdom, BuildableStructure structure,
                                            BlockPos center, Rotation rotation, ServerPlayer player) {
        return startConstructionInternal(level, kingdom, structure, center, null, player, false);
    }

    public static boolean startUpgrade(ServerLevel level, KingdomData.Kingdom kingdom, BuildableStructure structure,
                                       BlockPos center, Direction fixedFront, ServerPlayer player) {
        return startConstructionInternal(level, kingdom, structure, center, fixedFront, player, true);
    }

    private static boolean startConstructionInternal(ServerLevel level, KingdomData.Kingdom kingdom, BuildableStructure structure,
                                                     BlockPos center, Direction fixedFront, ServerPlayer player, boolean isUpgrade) {
        Mob builderNpc = KingdomNpcManager.getOrSpawnBuilder(level, kingdom);
        UUID builderNpcUuid = builderNpc != null ? builderNpc.getUUID() : null;
        double speedMult = kingdom.getDeity().getBuilderSpeedMultiplier(kingdom.currentTier);

        if (structure.perimeterWall) {
            List<BlockPlacement> placements = (structure == BuildableStructure.WOOD_WALL)
                    ? generateWoodWallPlacements(level, kingdom)
                    : generateCityWallPlacements(level, kingdom);
            if (placements.isEmpty()) return false;

            int totalTicks = Math.max(80, (int) Math.round((structure.buildTimeSeconds * 20 * 2.0) / speedMult));
            double blocksPerTick = Math.max(1.0, (double) placements.size() / totalTicks);

            ACTIVE_JOBS.add(ConstructionJob.forWall(
                    structure,
                    placements,
                    kingdom,
                    structure.displayName,
                    player.getUUID(),
                    builderNpcUuid,
                    blocksPerTick
            ));
            return true;
        }

        Identifier structureId = Identifier.fromNamespaceAndPath(Onekingdown.MODID, structure.nbtName);
        Optional<StructureTemplate> templateOpt = level.getStructureTemplateManager().get(structureId);
        if (templateOpt.isEmpty()) {
            return false;
        }

        StructureTemplate template = templateOpt.get();
        Vec3i size = template.getSize();
        int placeY;
        if (structure == BuildableStructure.MINA_NV1
                || structure == BuildableStructure.MINA_NV2
                || structure == BuildableStructure.MINA_NV3) {
            int above = (structure == BuildableStructure.MINA_NV1) ? 4
                    : (structure == BuildableStructure.MINA_NV2 ? 5 : 6);
            placeY = Math.max(level.getMinY() + 2, center.getY() + above - size.getY() + 1);
        } else {
            placeY = center.getY() + structure.yOffset;
        }
        BlockPos adjustedCenter = new BlockPos(center.getX(), placeY, center.getZ());
        BlockPos placeOrigin = new BlockPos(
                adjustedCenter.getX() - (size.getX() / 2),
                placeY,
                adjustedCenter.getZ() - (size.getZ() / 2)
        );

        // Usa a direcao fixa em upgrades ou orienta para o jogador em novas obras
        Direction desiredFront = (fixedFront != null) ? fixedFront : player.getDirection().getOpposite();
        Direction nativeFront = getNativeFront(structure);
        Rotation effectiveRotation = rotationBetween(nativeFront, desiredFront);

        List<ItemStack> savedItems = new ArrayList<>();

        int totalLayers = Math.max(1, size.getY());
        int totalTicks = Math.max(60, (int) Math.round((structure.buildTimeSeconds * 20 * 2.0) / speedMult));
        double ticksPerLayer = (double) totalTicks / totalLayers;

        ACTIVE_JOBS.add(ConstructionJob.forNbt(
                structure,
                structure.nbtName,
                template,
                size,
                center,
                adjustedCenter,
                placeOrigin,
                effectiveRotation,
                desiredFront,
                kingdom,
                structure.displayName,
                player.getUUID(),
                builderNpcUuid,
                ticksPerLayer,
                isUpgrade,
                savedItems
        ));
        return true;
    }

    public static void tick(ServerLevel level) {
        if (ACTIVE_JOBS.isEmpty()) return;

        Iterator<ConstructionJob> it = ACTIVE_JOBS.iterator();
        while (it.hasNext()) {
            ConstructionJob job = it.next();
            Mob builderNpc = resolveBuilderNpc(level, job);

            if (job.isWallJob) {
                if (tickWallJob(level, job, builderNpc)) {
                    onJobCompleted(level, job, builderNpc);
                    it.remove();
                }
            } else {
                if (tickNbtJob(level, job, builderNpc)) {
                    onJobCompleted(level, job, builderNpc);
                    it.remove();
                }
            }
        }
    }

    private static boolean tickWallJob(ServerLevel level, ConstructionJob job, Mob builderNpc) {
        if (job.nextBlockIndex >= job.wallPlacements.size()) {
            return true;
        }

        BlockPlacement current = job.wallPlacements.get(job.nextBlockIndex);

        if (!job.builderArrived && builderNpc != null) {
            job.approachTicks++;
            int wy = KingdomNpcManager.findSafeStandingY(level, current.walkX(), job.kingdomCenterY - 2, current.walkZ());
            if (job.approachTicks % 10 == 1) {
                KingdomNpcManager.moveNpcStepToward(level, builderNpc, current.walkX() + 0.5, wy, current.walkZ() + 0.5, 0.70);
            }
            double distSq = builderNpc.distanceToSqr(current.walkX() + 0.5, wy, current.walkZ() + 0.5);
            if (distSq <= 12.0 * 12.0 || job.approachTicks >= MAX_APPROACH_TICKS) {
                if (distSq > 24.0 * 24.0) {
                    builderNpc.teleportTo(current.walkX() + 0.5, wy, current.walkZ() + 0.5);
                }
                job.builderArrived = true;
            } else {
                return false;
            }
        }

        job.elapsedTicks++;
        int targetIndex = Math.min(job.wallPlacements.size(), (int) Math.ceil(job.elapsedTicks * job.blocksPerTick));

        BlockPlacement lastPlaced = current;
        while (job.nextBlockIndex < targetIndex) {
            BlockPlacement bp = job.wallPlacements.get(job.nextBlockIndex);
            level.getChunk(bp.pos().getX() >> 4, bp.pos().getZ() >> 4);
            if (level.getBlockEntity(bp.pos()) == null) {
                level.setBlock(bp.pos(), bp.state(), Block.UPDATE_ALL);
            }
            lastPlaced = bp;
            job.nextBlockIndex++;
        }

        if (builderNpc != null) {
            int wy = KingdomNpcManager.findSafeStandingY(level, lastPlaced.walkX(), job.kingdomCenterY - 2, lastPlaced.walkZ());
            if (job.elapsedTicks % 8 == 0) {
                double distSq = builderNpc.distanceToSqr(lastPlaced.walkX() + 0.5, wy, lastPlaced.walkZ() + 0.5);
                if (distSq > 28.0 * 28.0) {
                    builderNpc.teleportTo(lastPlaced.walkX() + 0.5, wy, lastPlaced.walkZ() + 0.5);
                } else {
                    KingdomNpcManager.moveNpcStepToward(level, builderNpc, lastPlaced.walkX() + 0.5, wy, lastPlaced.walkZ() + 0.5, 0.75);
                }
                builderNpc.getLookControl().setLookAt(
                        lastPlaced.pos().getX() + 0.5,
                        lastPlaced.pos().getY() + 0.5,
                        lastPlaced.pos().getZ() + 0.5
                );
                builderNpc.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
                level.playSound(null, lastPlaced.pos(), SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.55f, 1.0f);
            }
        }

        return job.nextBlockIndex >= job.wallPlacements.size();
    }

    private static boolean tickNbtJob(ServerLevel level, ConstructionJob job, Mob builderNpc) {
        int workX = job.placeOrigin.getX() + (job.size.getX() / 2);
        int workZ = job.placeOrigin.getZ() + job.size.getZ() + 2;
        int workY = KingdomNpcManager.findSafeStandingY(level, workX, job.placeOrigin.getY() - 2, workZ);

        if (!job.builderArrived && builderNpc != null) {
            job.approachTicks++;
            if (job.approachTicks % 10 == 1) {
                KingdomNpcManager.moveNpcStepToward(level, builderNpc, workX + 0.5, workY, workZ + 0.5, 0.70);
            }
            double distSq = builderNpc.distanceToSqr(workX + 0.5, workY, workZ + 0.5);
            if (distSq <= 12.0 * 12.0 || job.approachTicks >= MAX_APPROACH_TICKS) {
                if (distSq > 24.0 * 24.0) {
                    builderNpc.teleportTo(workX + 0.5, workY, workZ + 0.5);
                }
                job.builderArrived = true;
            } else {
                return false;
            }
        }

        if (job.isUpgrade && !job.upgradeCleaned) {
            job.upgradeCleaned = true;
            KingdomManager manager = KingdomManager.get();
            if (manager != null) {
                manager.getKingdomByPlayer(job.ownerPlayerUuid).ifPresent(kingdom -> {
                    boolean isMine = (job.structure == BuildableStructure.MINA_NV1
                            || job.structure == BuildableStructure.MINA_NV2
                            || job.structure == BuildableStructure.MINA_NV3);
                    int clearRadius = Math.max(12, (Math.max(job.size.getX(), job.size.getZ()) / 2) + 3);
                    int clearDepth = isMine ? Math.max(24, job.size.getY() + 2) : 2;
                    int saveRadius = Math.max(16, clearRadius + 3);

                    job.savedChestItems.addAll(collectAndClearChestsInArea(level, job.surfaceCenter, saveRadius, 2));
                    evacuateNpcsFromUpgradeArea(level, kingdom, job.surfaceCenter, clearRadius + 2, clearDepth, job.frontDirection);
                });
            }
        }

        job.elapsedTicks++;

        if (builderNpc != null && job.elapsedTicks % 10 == 0) {
            double angle = (job.elapsedTicks * 0.06) % (Math.PI * 2.0);
            int halfR = (Math.max(job.size.getX(), job.size.getZ()) / 2) + 2;
            int orbitX = job.placeOrigin.getX() + (job.size.getX() / 2) + (int) Math.round(Math.cos(angle) * halfR);
            int orbitZ = job.placeOrigin.getZ() + (job.size.getZ() / 2) + (int) Math.round(Math.sin(angle) * halfR);
            int orbitY = KingdomNpcManager.findSafeStandingY(level, orbitX, job.placeOrigin.getY() - 2, orbitZ);
            KingdomNpcManager.moveNpcStepToward(level, builderNpc, orbitX + 0.5, orbitY, orbitZ + 0.5, 0.65);
            builderNpc.getLookControl().setLookAt(
                    job.placeOrigin.getX() + (job.size.getX() / 2.0),
                    job.placeOrigin.getY() + job.nextLayer + 0.5,
                    job.placeOrigin.getZ() + (job.size.getZ() / 2.0)
            );
            builderNpc.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
        }

        int targetLayer = (int) Math.floor(job.elapsedTicks / job.ticksPerLayer);
        while (job.nextLayer <= targetLayer && job.nextLayer < job.size.getY()) {
            placeNbtLayer(level, job, job.nextLayer);
            level.playSound(
                    null,
                    new BlockPos(job.placeOrigin.getX() + job.size.getX() / 2, job.placeOrigin.getY() + job.nextLayer, job.placeOrigin.getZ() + job.size.getZ() / 2),
                    SoundEvents.STONE_PLACE,
                    SoundSource.BLOCKS,
                    0.7f,
                    1.0f
            );
            job.nextLayer++;
        }

        return job.nextLayer >= job.size.getY();
    }

    private static BlockPos placeFrontChest(ServerLevel level, BlockPos pos) {
        level.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
        BlockPos chestPos = new BlockPos(pos.getX(), pos.getY(), pos.getZ());
        if (level.getBlockState(chestPos.below()).isAir() || !level.getFluidState(chestPos.below()).isEmpty()) {
            level.setBlock(chestPos.below(), Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_ALL);
        }
        level.setBlock(chestPos.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        return chestPos;
    }

    private static void evacuateNpcsFromUpgradeArea(ServerLevel level, KingdomData.Kingdom kingdom,
                                                    BlockPos center, int radius, int depth, Direction front) {
        AABB dangerBox = new AABB(
                center.getX() - radius, center.getY() - depth - 2, center.getZ() - radius,
                center.getX() + radius + 1, center.getY() + 36, center.getZ() + radius + 1
        );

        int safeDist = radius + 3;
        int safeX = center.getX() + front.getStepX() * safeDist;
        int safeZ = center.getZ() + front.getStepZ() * safeDist;
        int safeY = KingdomNpcManager.findSafeStandingY(level, safeX, center.getY() - 2, safeZ);

        for (Entity e : level.getEntities((Entity) null, dangerBox, ent ->
                ent instanceof LivingEntity && ent.isAlive() && !(ent instanceof Player))) {
            e.teleportTo(safeX + 0.5, safeY, safeZ + 0.5);
            if (e instanceof Mob mob) {
                mob.getNavigation().stop();
            }
        }
    }

    private static BlockPos findGroundFrontSpot(ServerLevel level, BlockPos center, Direction front, int startForward, int rightSide) {
        int groundY = center.getY() + 1;
        for (int offset = startForward; offset <= startForward + 8; offset++) {
            BlockPos candidate = offsetFrontSide(center, front, offset, rightSide);
            int x = candidate.getX();
            int z = candidate.getZ();
            level.getChunk(x >> 4, z >> 4);

            BlockPos floor = new BlockPos(x, groundY - 1, z);
            BlockPos feet = new BlockPos(x, groundY, z);
            BlockPos head = feet.above();
            BlockPos aboveHead = head.above();

            boolean hasFloor = !level.getBlockState(floor).getCollisionShape(level, floor).isEmpty();
            boolean feetFree = level.getBlockState(feet).getCollisionShape(level, feet).isEmpty();
            boolean headFree = level.getBlockState(head).getCollisionShape(level, head).isEmpty();
            boolean openSky = level.getBlockState(aboveHead).getCollisionShape(level, aboveHead).isEmpty();

            if (hasFloor && feetFree && headFree && openSky) {
                return feet;
            }
        }
        BlockPos fallback = offsetFrontSide(center, front, startForward, rightSide);
        return new BlockPos(fallback.getX(), groundY, fallback.getZ());
    }

    private static void repositionExtraMaster(ServerLevel level, KingdomData.Kingdom kingdom,
                                              BlockPos center, String role, Direction front, int startForward, int rightSide, float yaw) {
        AABB search = new AABB(
                center.getX() - 32, center.getY() - 8, center.getZ() - 32,
                center.getX() + 33, center.getY() + 28, center.getZ() + 33
        );
        BlockPos safePos = findGroundFrontSpot(level, center, front, startForward, rightSide);
        for (Entity e : level.getEntities((Entity) null, search, ent ->
                ent.isAlive()
                        && kingdom.ownerUuid.equals(ent.getPersistentData().getString(KingdomNpcManager.TAG_OWNER).orElse(""))
                        && ent.getPersistentData().getBoolean(KingdomNpcManager.TAG_EXTRA_MASTER).orElse(false)
                        && role.equals(ent.getPersistentData().getString(KingdomNpcManager.TAG_ROLE).orElse("")))) {
            e.teleportTo(safePos.getX() + 0.5, safePos.getY(), safePos.getZ() + 0.5);
            e.setYRot(yaw);
            e.setYHeadRot(yaw);
            if (e instanceof LivingEntity living) {
                living.setYBodyRot(yaw);
            }
            break;
        }
    }

    private static List<ItemStack> collectAndClearChestsInArea(ServerLevel level, BlockPos center, int radius, int depth) {
        List<ItemStack> items = new ArrayList<>();
        // Varre apenas a altura da superficie (onde fica o bau frontal), sem pegar dungeons no subsolo
        BlockPos min = center.offset(-radius, -2, -radius);
        BlockPos max = center.offset(radius, 8, radius);

        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            if (!level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) continue;
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof ChestBlockEntity container) {
                // Ignora baus com loot table vanilla (dungeons / mineshafts / estruturas)
                if (container.getLootTable() != null) continue;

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

    private static void restoreItemsIntoChest(ServerLevel level, BlockPos primaryChestPos, List<ItemStack> items) {
        if (items == null || items.isEmpty()) return;

        List<ItemStack> remaining = new ArrayList<>(items);
        insertAllIntoChest(level, primaryChestPos, remaining);

        // Se o bau principal encher, coloca baus extras ao lado para nao perder nada
        int[][] extraOffsets = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] off : extraOffsets) {
            if (remaining.isEmpty()) break;
            BlockPos extraPos = placeFrontChest(level, primaryChestPos.offset(off[0], 0, off[1]));
            insertAllIntoChest(level, extraPos, remaining);
        }
    }

    private static void insertAllIntoChest(ServerLevel level, BlockPos chestPos, List<ItemStack> remaining) {
        BlockEntity be = level.getBlockEntity(chestPos);
        if (!(be instanceof Container container)) return;

        Iterator<ItemStack> it = remaining.iterator();
        while (it.hasNext()) {
            ItemStack toInsert = it.next();
            if (toInsert.isEmpty()) {
                it.remove();
                continue;
            }
            for (int i = 0; i < container.getContainerSize() && !toInsert.isEmpty(); i++) {
                ItemStack slot = container.getItem(i);
                if (slot.isEmpty()) {
                    container.setItem(i, toInsert.copy());
                    toInsert.setCount(0);
                } else if (ItemStack.isSameItemSameComponents(slot, toInsert) && slot.getCount() < slot.getMaxStackSize()) {
                    int canAdd = Math.min(toInsert.getCount(), slot.getMaxStackSize() - slot.getCount());
                    slot.grow(canAdd);
                    toInsert.shrink(canAdd);
                }
            }
            if (toInsert.isEmpty()) {
                it.remove();
            }
        }
        be.setChanged();
    }

    private static BlockPos offsetFrontSide(BlockPos center, Direction front, int forward, int rightSide) {
        Direction right = front.getClockWise();
        return new BlockPos(
                center.getX() + front.getStepX() * forward + right.getStepX() * rightSide,
                center.getY() + 1,
                center.getZ() + front.getStepZ() * forward + right.getStepZ() * rightSide
        );
    }

    private static void onJobCompleted(ServerLevel level, ConstructionJob job, Mob builderNpc) {
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(job.ownerPlayerUuid);
        boolean churchCompleted = false;
        boolean mageTowerCompleted = false;

        if (!job.isWallJob && job.structure != null) {
            if (job.structure == BuildableStructure.TORRE_VIGIA_NV2) {
                emitWatchtowerLight(level, job.surfaceCenter, 25);
            }

            KingdomManager manager = KingdomManager.get();
            if (manager != null) {
                Optional<KingdomData.Kingdom> kingdomOpt = manager.getKingdomByPlayer(job.ownerPlayerUuid);
                if (kingdomOpt.isPresent()) {
                    KingdomData.Kingdom kingdom = kingdomOpt.get();
                    BlockPos center = job.surfaceCenter;
                    int halfMax = Math.max(job.size.getX(), job.size.getZ()) / 2;
                    Direction front = job.frontDirection;
                    float npcYaw = directionToYaw(front);
                    boolean modified = false;

                    switch (job.structure) {
                        case HOUSE_NV1, HOUSE_NV2 -> {
                            kingdom.bonusCitizens += 5;
                            if (player != null) {
                                player.sendSystemMessage(Component.literal(
                                        "§a[Reino] " + job.displayName + " concluida! Limite de cidadaos aumentado em §e+5 §a("
                                                + kingdom.getTotalCitizens() + "/" + kingdom.getMaxCitizens() + ")."
                                ));
                            }
                            modified = true;
                        }
                        case MINA_NV1, MINA_NV2, MINA_NV3 -> {
                            int above = (job.structure == BuildableStructure.MINA_NV1) ? 4
                                    : (job.structure == BuildableStructure.MINA_NV2 ? 5 : 6);
                            int frontOffset = (job.structure == BuildableStructure.MINA_NV1) ? 8
                                    : (job.structure == BuildableStructure.MINA_NV2 ? 11 : 13);

                            if (job.isUpgrade) {
                                job.savedChestItems.addAll(collectAndClearChestsInArea(level, center, 16, 24));
                            }
                            CastleStructureBuilder.tryPlaceMineNbt(level, job.structure.nbtName, center, job.rotation, above);
                            CastleStructureBuilder.removeChestsInArea(level, center, 16, 24);

                            BlockPos chestPos = placeFrontChest(level, offsetFrontSide(center, front, frontOffset, -3));
                            BlockPos masterPos = offsetFrontSide(center, front, frontOffset, 3);
                            if (job.isUpgrade) {
                                restoreItemsIntoChest(level, chestPos, job.savedChestItems);
                                repositionExtraMaster(level, kingdom, center, KingdomNpcManager.ROLE_MINE_MASTER, front, frontOffset, 3, npcYaw);
                                KingdomNpcManager.syncKingdomNpcs(level, kingdom);
                            } else {
                                KingdomNpcManager.spawnExtraStructureMaster(level, kingdom,
                                        KingdomNpcManager.ROLE_MINE_MASTER, "§b§lMestre da Mina", masterPos, npcYaw);
                            }
                            modified = true;
                        }
                        case FARM_NV1, FARM_NV2, FARM_NV3, FARM_NV4, FARM_NV5 -> {
                            int frontOffset = (job.structure == BuildableStructure.FARM_NV1) ? 8
                                    : (job.structure == BuildableStructure.FARM_NV2 ? 10 : 12);
                            if (job.isUpgrade) {
                                job.savedChestItems.addAll(collectAndClearChestsInArea(level, center, halfMax + 6, 4));
                            }
                            CastleStructureBuilder.removeChestsInArea(level, center, halfMax + 4, 2);

                            BlockPos chestPos = placeFrontChest(level, offsetFrontSide(center, front, frontOffset, -3));
                            BlockPos masterPos = offsetFrontSide(center, front, frontOffset, 3);
                            if (job.isUpgrade) {
                                restoreItemsIntoChest(level, chestPos, job.savedChestItems);
                                repositionExtraMaster(level, kingdom, center, KingdomNpcManager.ROLE_FARM_MASTER, front, frontOffset, 3, npcYaw);
                                KingdomNpcManager.syncKingdomNpcs(level, kingdom);
                            } else {
                                KingdomNpcManager.spawnExtraStructureMaster(level, kingdom,
                                        KingdomNpcManager.ROLE_FARM_MASTER, "§a§lMestre da Fazenda", masterPos, npcYaw);
                            }
                            modified = true;
                        }
                        case CARPENTER_NV1, CARPENTER_NV2, CARPENTER_NV3 -> {
                            int frontOffset = (job.structure == BuildableStructure.CARPENTER_NV1) ? 8
                                    : (job.structure == BuildableStructure.CARPENTER_NV2 ? 10 : 12);
                            if (job.isUpgrade) {
                                job.savedChestItems.addAll(collectAndClearChestsInArea(level, center, halfMax + 6, 4));
                            }
                            CastleStructureBuilder.removeChestsInArea(level, center, halfMax + 4, 2);

                            BlockPos chestPos = placeFrontChest(level, offsetFrontSide(center, front, frontOffset, -3));
                            BlockPos masterPos = offsetFrontSide(center, front, frontOffset, 3);
                            if (job.isUpgrade) {
                                restoreItemsIntoChest(level, chestPos, job.savedChestItems);
                                repositionExtraMaster(level, kingdom, center, KingdomNpcManager.ROLE_CARPENTER_MASTER, front, frontOffset, 3, npcYaw);
                                KingdomNpcManager.syncKingdomNpcs(level, kingdom);
                            } else {
                                KingdomNpcManager.spawnExtraStructureMaster(level, kingdom,
                                        KingdomNpcManager.ROLE_CARPENTER_MASTER, "§6§lMestre Carpinteiro", masterPos, npcYaw);
                            }
                            modified = true;
                        }
                        case BARRACKS_NV1, BARRACKS_NV2, BARRACKS_NV3, CASTLE_NV1, CASTLE_NV2, CASTLE_NV3, CASTLE_NV4, CASTLE_NV5 -> {
                            if (job.isUpgrade) {
                                KingdomNpcManager.syncKingdomNpcs(level, kingdom);
                            }
                            modified = true;
                        }
                        case IGREJA_NV1, IGREJA_NV2 -> {
                            BlockPos insidePos = KingdomNpcManager.findSafeChurchInteriorPos(level, center);

                            if (!kingdom.hasChurch) {
                                kingdom.hasChurch = true;
                                kingdom.setChurchPos(insidePos);
                                KingdomNpcManager.syncKingdomNpcs(level, kingdom);
                            } else if (!job.isUpgrade) {
                                KingdomNpcManager.spawnExtraStructureMaster(level, kingdom,
                                        KingdomNpcManager.ROLE_CLERIC_MASTER, "§d§lMestre Clérigo", insidePos, npcYaw);
                            }
                            churchCompleted = true;
                            modified = true;
                        }
                        case TORRE_MAGO -> {
                            BlockPos insidePos = KingdomNpcManager.findSafeChurchInteriorPos(level, center);

                            if (!kingdom.hasMageTower) {
                                kingdom.setMageTowerPos(insidePos);
                                KingdomNpcManager.syncKingdomNpcs(level, kingdom);
                            } else if (!job.isUpgrade) {
                                KingdomNpcManager.spawnExtraStructureMaster(level, kingdom,
                                        KingdomNpcManager.ROLE_MAGE_MASTER, "§b§lMago Mestre", insidePos, npcYaw);
                            }
                            mageTowerCompleted = true;
                            modified = true;
                        }
                        default -> {}
                    }

                    if (modified) {
                        manager.saveToDisk();
                        if (player != null) {
                            manager.sendHudSnapshot(level, player, kingdom);
                        }
                    }
                }
            }
        }

        if (builderNpc != null) {
            int homeX = job.kingdomCenterX + 3;
            int homeZ = job.kingdomCenterZ + 2;
            int homeY = KingdomNpcManager.findSafeStandingY(level, homeX, job.kingdomCenterY - 2, homeZ);
            KingdomNpcManager.moveNpcStepToward(level, builderNpc, homeX + 0.5, homeY, homeZ + 0.5, 0.65);
        }

        if (player != null) {
            player.sendSystemMessage(Component.literal(
                    "§a[Construtor] Obra de §e" + job.displayName + "§a concluida!"
            ));
            if (churchCompleted) {
                player.sendSystemMessage(Component.literal(
                        "§d[Igreja] O Mestre Clerigo chegou a sua Igreja! Interaja com ele para contratar Clerigos."
                ));
            }
            if (mageTowerCompleted) {
                player.sendSystemMessage(Component.literal(
                        "§b[Torre do Mago] O Mago Mestre assumiu a torre! Interaja com ele para invocar Magos Elementais."
                ));
            }
        }
    }

    private static void emitWatchtowerLight(ServerLevel level, BlockPos center, int radius) {
        int radiusSq = radius * radius;
        BlockState lightState = Blocks.LIGHT.defaultBlockState(); // Bloco invisivel com nivel de luz 15
        int baseY = center.getY();

        // 1. Ilumina a propria estrutura da torre de baixo ate o topo
        for (int dy = 2; dy <= 18; dy += 4) {
            for (int dx = -5; dx <= 5; dx += 5) {
                for (int dz = -5; dz <= 5; dz += 5) {
                    BlockPos towerPos = new BlockPos(center.getX() + dx, baseY + dy, center.getZ() + dz);
                    level.getChunk(towerPos.getX() >> 4, towerPos.getZ() >> 4);
                    if (level.getBlockState(towerPos).isAir()) {
                        level.setBlock(towerPos, lightState, Block.UPDATE_ALL);
                    }
                }
            }
        }

        // 2. Camada do chao e telhados no raio de 25 blocos
        for (int dx = -radius; dx <= radius; dx += 6) {
            for (int dz = -radius; dz <= radius; dz += 6) {
                if (dx * dx + dz * dz > radiusSq) continue;

                int x = center.getX() + dx;
                int z = center.getZ() + dz;
                level.getChunk(x >> 4, z >> 4);
                int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);

                BlockPos primaryPos = new BlockPos(x, surfaceY + 1, z);
                BlockPos fallbackPos = new BlockPos(x, surfaceY, z);

                if (level.getBlockState(primaryPos).isAir()) {
                    level.setBlock(primaryPos, lightState, Block.UPDATE_ALL);
                } else if (level.getBlockState(fallbackPos).isAir()) {
                    level.setBlock(fallbackPos, lightState, Block.UPDATE_ALL);
                }
            }
        }

        // 3. Domo aereo (+6 e +12 blocos de altura) para iluminar paredes altas, muralhas e arvores
        int[] extraHeights = {6, 12};
        for (int dy : extraHeights) {
            for (int dx = -radius; dx <= radius; dx += 8) {
                for (int dz = -radius; dz <= radius; dz += 8) {
                    if (dx * dx + dy * dy + dz * dz > radiusSq) continue;

                    int x = center.getX() + dx;
                    int z = center.getZ() + dz;
                    BlockPos airPos = new BlockPos(x, baseY + dy, z);
                    level.getChunk(x >> 4, z >> 4);

                    if (level.getBlockState(airPos).isAir()) {
                        level.setBlock(airPos, lightState, Block.UPDATE_ALL);
                    }
                }
            }
        }
    }

    private static Mob resolveBuilderNpc(ServerLevel level, ConstructionJob job) {
        if (job.builderNpcUuid != null) {
            Entity e = level.getEntity(job.builderNpcUuid);
            if (e instanceof Mob mob && mob.isAlive()) {
                return mob;
            }
        }
        return null;
    }

    private static boolean isCastleStructure(BuildableStructure structure) {
        return structure == BuildableStructure.CASTLE_NV1
                || structure == BuildableStructure.CASTLE_NV2
                || structure == BuildableStructure.CASTLE_NV3
                || structure == BuildableStructure.CASTLE_NV4
                || structure == BuildableStructure.CASTLE_NV5;
    }

    private static void placeNbtLayer(ServerLevel level, ConstructionJob job, int layerOffset) {
        int worldY = job.placeOrigin.getY() + layerOffset;
        int maxDim = Math.max(job.size.getX(), job.size.getZ()) + 4;

        // Em upgrades de Castelo, limpa apenas a fatia horizontal atual (acima do chao)
        // para que paredes/tetos do nivel anterior nao fiquem no meio do novo salao
        if (job.isUpgrade && isCastleStructure(job.structure) && worldY > job.surfaceCenter.getY()) {
            boolean rotated90 = (job.rotation == Rotation.CLOCKWISE_90 || job.rotation == Rotation.COUNTERCLOCKWISE_90);
            int halfX = ((rotated90 ? job.size.getZ() : job.size.getX()) / 2) + 1;
            int halfZ = ((rotated90 ? job.size.getX() : job.size.getZ()) / 2) + 1;
            int cx = job.surfaceCenter.getX();
            int cz = job.surfaceCenter.getZ();
            BlockState air = Blocks.AIR.defaultBlockState();
            BlockPos.MutableBlockPos mPos = new BlockPos.MutableBlockPos();
            for (int x = cx - halfX; x <= cx + halfX; x++) {
                for (int z = cz - halfZ; z <= cz + halfZ; z++) {
                    mPos.set(x, worldY, z);
                    if (!level.getBlockState(mPos).isAir()) {
                        level.removeBlockEntity(mPos);
                        level.setBlock(mPos, air, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    }
                }
            }
        }

        // Restringe a colocacao apenas a fatia horizontal atual (worldY), sempre de baixo para cima
        BoundingBox sliceBox = new BoundingBox(
                job.placeOrigin.getX() - maxDim,
                worldY,
                job.placeOrigin.getZ() - maxDim,
                job.placeOrigin.getX() + maxDim * 2,
                worldY,
                job.placeOrigin.getZ() + maxDim * 2
        );

        StructurePlaceSettings settings = new StructurePlaceSettings()
                .setRotation(job.rotation)
                .setRotationPivot(new BlockPos(job.size.getX() / 2, 0, job.size.getZ() / 2))
                .setIgnoreEntities(true)
                .setBoundingBox(sliceBox);

        job.template.placeInWorld(level, job.placeOrigin, job.placeOrigin, settings, level.getRandom(), Block.UPDATE_ALL);
    }

    private static List<int[]> buildPerimeterOrder(int minX, int maxX, int minZ, int maxZ) {
        List<int[]> perimeterOrder = new ArrayList<>();
        // Norte (esq -> dir)
        for (int x = minX; x <= maxX; x++) {
            perimeterOrder.add(new int[]{x, minZ, clamp(x, minX + 3, maxX - 3), minZ + 3});
            perimeterOrder.add(new int[]{x, minZ + 1, clamp(x, minX + 3, maxX - 3), minZ + 3});
            if (x <= minX + 2 || x >= maxX - 2) {
                perimeterOrder.add(new int[]{x, minZ + 2, clamp(x, minX + 3, maxX - 3), minZ + 3});
            }
        }
        // Leste (cima -> baixo)
        for (int z = minZ + 2; z <= maxZ; z++) {
            perimeterOrder.add(new int[]{maxX, z, maxX - 3, clamp(z, minZ + 3, maxZ - 3)});
            perimeterOrder.add(new int[]{maxX - 1, z, maxX - 3, clamp(z, minZ + 3, maxZ - 3)});
            if (z <= minZ + 2 || z >= maxZ - 2) {
                perimeterOrder.add(new int[]{maxX - 2, z, maxX - 3, clamp(z, minZ + 3, maxZ - 3)});
            }
        }
        // Sul (dir -> esq)
        for (int x = maxX - 2; x >= minX; x--) {
            perimeterOrder.add(new int[]{x, maxZ, clamp(x, minX + 3, maxX - 3), maxZ - 3});
            perimeterOrder.add(new int[]{x, maxZ - 1, clamp(x, minX + 3, maxX - 3), maxZ - 3});
            if (x <= minX + 2 || x >= maxX - 2) {
                perimeterOrder.add(new int[]{x, maxZ - 2, clamp(x, minX + 3, maxX - 3), maxZ - 3});
            }
        }
        // Oeste (baixo -> cima)
        for (int z = maxZ - 2; z >= minZ + 2; z--) {
            perimeterOrder.add(new int[]{minX, z, minX + 3, clamp(z, minZ + 3, maxZ - 3)});
            perimeterOrder.add(new int[]{minX + 1, z, minX + 3, clamp(z, minZ + 3, maxZ - 3)});
            if (z <= minZ + 2 || z >= maxZ - 2) {
                perimeterOrder.add(new int[]{minX + 2, z, minX + 3, clamp(z, minZ + 3, maxZ - 3)});
            }
        }
        return perimeterOrder;
    }

    /**
     * Era 1: Muralha de Madeira (palicada com troncos, tabuas, cercas e torres de vigia de madeira nos cantos).
     */
    private static List<BlockPlacement> generateWoodWallPlacements(ServerLevel level, KingdomData.Kingdom kingdom) {
        CastleStructureBuilder.BiomePalette palette = CastleStructureBuilder.resolveBiomePalette(
                level, kingdom.centerX, kingdom.centerY, kingdom.centerZ, kingdom.sideSize
        );

        int minX = kingdom.getMinX();
        int maxX = kingdom.getMaxX();
        int minZ = kingdom.getMinZ();
        int maxZ = kingdom.getMaxZ();
        int baseY = kingdom.centerY + 1;
        int wallHeight = 4;
        int towerTopDy = 5;

        BlockState logBlock = palette.logBlock().defaultBlockState();
        BlockState planksBlock = palette.planksBlock().defaultBlockState();
        BlockState fenceBlock = palette.fenceBlock().defaultBlockState();
        BlockState lanternBlock = Blocks.LANTERN.defaultBlockState();

        List<BlockPos> roadHits = detectRoadBoundaryHits(level, minX, maxX, minZ, maxZ);
        List<int[]> perimeterOrder = buildPerimeterOrder(minX, maxX, minZ, maxZ);
        List<BlockPlacement> result = new ArrayList<>();

        for (int dy = 0; dy <= towerTopDy + 1; dy++) {
            Map<BlockPos, BlockPlacement> layerMap = new LinkedHashMap<>();

            for (int[] col : perimeterOrder) {
                int x = col[0];
                int z = col[1];
                int walkX = col[2];
                int walkZ = col[3];

                boolean nearWest = x <= minX + 2;
                boolean nearEast = x >= maxX - 2;
                boolean nearNorth = z <= minZ + 2;
                boolean nearSouth = z >= maxZ - 2;
                boolean isCornerTower = (nearWest || nearEast) && (nearNorth || nearSouth);

                BlockPos pos = new BlockPos(x, baseY + dy, z);
                if (layerMap.containsKey(pos)) continue;

                if (isCornerTower) {
                    boolean isTowerOuter = (x == minX || x == maxX || x == minX + 2 || x == maxX - 2
                            || z == minZ || z == maxZ || z == minZ + 2 || z == maxZ - 2);
                    boolean isTowerCenter = (x == minX + 1 || x == maxX - 1) && (z == minZ + 1 || z == maxZ - 1);
                    boolean isTowerCornerPillar = (x == minX || x == maxX || x == minX + 2 || x == maxX - 2)
                            && (z == minZ || z == maxZ || z == minZ + 2 || z == maxZ - 2);

                    BlockState st = null;
                    if (dy == 0) {
                        st = isTowerCornerPillar ? logBlock : planksBlock;
                    } else if (dy < towerTopDy) {
                        if (isTowerCornerPillar) {
                            st = logBlock;
                        } else if (isTowerOuter) {
                            st = (dy == towerTopDy - 1) ? fenceBlock : planksBlock;
                        } else if (isTowerCenter && dy == 3) {
                            st = planksBlock;
                        }
                    } else if (dy == towerTopDy) {
                        if (isTowerCornerPillar) {
                            st = logBlock;
                        } else if (isTowerOuter && ((x + z) % 2 == 0)) {
                            st = planksBlock;
                        } else if (isTowerCenter) {
                            st = planksBlock;
                        }
                    } else if (dy == towerTopDy + 1 && isTowerCenter) {
                        st = lanternBlock;
                    }

                    if (st != null) {
                        layerMap.put(pos, new BlockPlacement(pos, st, walkX, walkZ));
                    }
                    continue;
                }

                boolean isOuterEdge = (x == minX || x == maxX || z == minZ || z == maxZ);
                boolean isInnerEdge = (x == minX + 1 || x == maxX - 1 || z == minZ + 1 || z == maxZ - 1);
                if (!isOuterEdge && !isInnerEdge) continue;
                if (dy > wallHeight) continue;

                boolean isGate = isGateColumn(x, z, kingdom, minX, maxX, minZ, maxZ, roadHits);
                if (isGate && dy < 4) {
                    continue; // Abertura do portao
                }

                BlockState st = null;
                if (isOuterEdge) {
                    if (dy == 0) {
                        st = logBlock;
                    } else if (dy < wallHeight - 1) {
                        st = ((x + z) % 2 == 0) ? logBlock : planksBlock;
                    } else if (dy == wallHeight - 1) {
                        st = logBlock;
                    } else if (dy == wallHeight) {
                        st = ((x + z) % 2 == 0) ? logBlock : fenceBlock; // Estacas da palicada
                    }
                } else {
                    if (dy < wallHeight - 2) {
                        if ((x + z) % 3 == 0) {
                            st = logBlock;
                        }
                    } else if (dy == wallHeight - 2) {
                        st = planksBlock;
                    } else if (dy == wallHeight - 1 && ((x + z) % 2 == 0)) {
                        st = fenceBlock;
                    }
                }

                if (st != null) {
                    layerMap.put(pos, new BlockPlacement(pos, st, walkX, walkZ));
                }
            }

            result.addAll(layerMap.values());
        }

        return result;
    }

    /**
     * Era 3+: Muralha de Pedra reforcada ao redor de todo o perimetro do reino,
     * rigorosamente camada por camada (de baixo para cima), adaptada ao bioma natural.
     */
    private static List<BlockPlacement> generateCityWallPlacements(ServerLevel level, KingdomData.Kingdom kingdom) {
        CastleStructureBuilder.BiomePalette palette = CastleStructureBuilder.resolveBiomePalette(
                level, kingdom.centerX, kingdom.centerY, kingdom.centerZ, kingdom.sideSize
        );

        int minX = kingdom.getMinX();
        int maxX = kingdom.getMaxX();
        int minZ = kingdom.getMinZ();
        int maxZ = kingdom.getMaxZ();
        int baseY = kingdom.centerY + 1;
        int wallHeight = 4 + Math.min(Math.max(kingdom.currentTier, 3), 4); // 7 a 8 blocos (Era 3+)
        int towerTopDy = wallHeight + 1;

        BlockState baseStone = palette.stoneAccentBlock().defaultBlockState();
        BlockState wallBlock = palette.borderBlock().defaultBlockState();
        BlockState pillarBlock = palette.logBlock().defaultBlockState();
        BlockState walkwayBlock = palette.planksBlock().defaultBlockState();
        BlockState fenceBlock = palette.fenceBlock().defaultBlockState();
        BlockState lanternBlock = Blocks.LANTERN.defaultBlockState();
        BlockState airBlock = Blocks.AIR.defaultBlockState();

        List<BlockPos> roadHits = detectRoadBoundaryHits(level, minX, maxX, minZ, maxZ);
        List<int[]> perimeterOrder = buildPerimeterOrder(minX, maxX, minZ, maxZ);
        List<BlockPlacement> result = new ArrayList<>();

        for (int dy = 0; dy <= towerTopDy + 1; dy++) {
            Map<BlockPos, BlockPlacement> layerMap = new LinkedHashMap<>();

            for (int[] col : perimeterOrder) {
                int x = col[0];
                int z = col[1];
                int walkX = col[2];
                int walkZ = col[3];

                boolean nearWest = x <= minX + 2;
                boolean nearEast = x >= maxX - 2;
                boolean nearNorth = z <= minZ + 2;
                boolean nearSouth = z >= maxZ - 2;
                boolean isCornerTower = (nearWest || nearEast) && (nearNorth || nearSouth);

                BlockPos pos = new BlockPos(x, baseY + dy, z);
                if (layerMap.containsKey(pos)) continue;

                if (isCornerTower) {
                    boolean isTowerOuter = (x == minX || x == maxX || x == minX + 2 || x == maxX - 2
                            || z == minZ || z == maxZ || z == minZ + 2 || z == maxZ - 2);
                    boolean isTowerCenter = (x == minX + 1 || x == maxX - 1) && (z == minZ + 1 || z == maxZ - 1);
                    boolean isTowerCornerPillar = (x == minX || x == maxX || x == minX + 2 || x == maxX - 2)
                            && (z == minZ || z == maxZ || z == minZ + 2 || z == maxZ - 2);

                    BlockState st = null;
                    if (dy == 0) {
                        st = isTowerCornerPillar ? pillarBlock : baseStone;
                    } else if (dy < towerTopDy) {
                        if (isTowerCornerPillar) {
                            st = pillarBlock;
                        } else if (isTowerOuter) {
                            st = wallBlock;
                        } else if (dy == wallHeight - 2 || dy == towerTopDy - 1) {
                            st = walkwayBlock;
                        } else if (isTowerCenter) {
                            st = airBlock;
                        }
                    } else if (dy == towerTopDy) {
                        if (isTowerCornerPillar) {
                            st = wallBlock;
                        } else if (isTowerOuter && ((x + z) % 2 == 0)) {
                            st = wallBlock;
                        }
                    } else if (dy == towerTopDy + 1 && isTowerCenter) {
                        st = lanternBlock;
                    }

                    if (st != null) {
                        layerMap.put(pos, new BlockPlacement(pos, st, walkX, walkZ));
                    }
                    continue;
                }

                boolean isOuterEdge = (x == minX || x == maxX || z == minZ || z == maxZ);
                boolean isInnerEdge = (x == minX + 1 || x == maxX - 1 || z == minZ + 1 || z == maxZ - 1);
                if (!isOuterEdge && !isInnerEdge) continue;
                if (dy > wallHeight) continue;

                boolean isGate = isGateColumn(x, z, kingdom, minX, maxX, minZ, maxZ, roadHits);
                if (isGate && dy < 4) {
                    continue;
                }

                BlockState st = null;
                if (isOuterEdge) {
                    if (dy == 0) {
                        st = baseStone;
                    } else if (dy < wallHeight - 1) {
                        st = wallBlock;
                    } else if (dy == wallHeight - 1) {
                        st = wallBlock;
                    } else if (dy == wallHeight) {
                        if ((x + z) % 2 == 0) {
                            st = wallBlock;
                        }
                    }
                } else {
                    if (dy < wallHeight - 2) {
                        st = baseStone;
                    } else if (dy == wallHeight - 2) {
                        st = walkwayBlock;
                    } else if (dy == wallHeight - 1 && ((x + z) % 6 == 0)) {
                        st = fenceBlock;
                    }
                }

                if (st != null) {
                    layerMap.put(pos, new BlockPlacement(pos, st, walkX, walkZ));
                }
            }

            result.addAll(layerMap.values());
        }

        return result;
    }

    private static List<BlockPos> detectRoadBoundaryHits(ServerLevel level, int minX, int maxX, int minZ, int maxZ) {
        List<BlockPos> hits = new ArrayList<>();
        for (int x = minX; x <= maxX; x += 2) {
            if (hasMudAtSurface(level, x, minZ - 2)) hits.add(new BlockPos(x, 0, minZ));
            if (hasMudAtSurface(level, x, maxZ + 2)) hits.add(new BlockPos(x, 0, maxZ));
        }
        for (int z = minZ; z <= maxZ; z += 2) {
            if (hasMudAtSurface(level, minX - 2, z)) hits.add(new BlockPos(minX, 0, z));
            if (hasMudAtSurface(level, maxX + 2, z)) hits.add(new BlockPos(maxX, 0, z));
        }
        return hits;
    }

    private static boolean hasMudAtSurface(ServerLevel level, int x, int z) {
        level.getChunk(x >> 4, z >> 4);
        int topY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        BlockState st = level.getBlockState(new BlockPos(x, topY - 1, z));
        return st.is(Blocks.MUD) || st.is(Blocks.PACKED_MUD);
    }

    private static boolean isGateColumn(int x, int z, KingdomData.Kingdom kingdom,
                                        int minX, int maxX, int minZ, int maxZ, List<BlockPos> roadHits) {
        boolean northSouthEdge = (z <= minZ + 1 || z >= maxZ - 1);
        boolean eastWestEdge = (x <= minX + 1 || x >= maxX - 1);

        if (northSouthEdge && Math.abs(x - kingdom.centerX) <= 2) return true;
        if (eastWestEdge && Math.abs(z - kingdom.centerZ) <= 2) return true;

        for (BlockPos hit : roadHits) {
            if (Math.abs(x - hit.getX()) <= 2 && Math.abs(z - hit.getZ()) <= 2) {
                return true;
            }
        }
        return false;
    }

    private static int clamp(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }

    public static void reset() {
        ACTIVE_JOBS.clear();
    }

    private static class ConstructionJob {
        final BuildableStructure structure;
        final boolean isWallJob;
        final boolean isUpgrade;
        final String nbtName;
        final StructureTemplate template;
        final Vec3i size;
        final BlockPos surfaceCenter;
        final BlockPos targetCenter;
        final BlockPos placeOrigin;
        final Rotation rotation;
        final Direction frontDirection;
        final List<BlockPlacement> wallPlacements;
        final String kingdomOwnerUuid;
        final int kingdomCenterX;
        final int kingdomCenterY;
        final int kingdomCenterZ;
        final String displayName;
        final UUID ownerPlayerUuid;
        final UUID builderNpcUuid;
        final double ticksPerLayer;
        final double blocksPerTick;
        final List<ItemStack> savedChestItems;

        boolean builderArrived = false;
        boolean upgradeCleaned = false;
        int approachTicks = 0;
        int elapsedTicks = 0;
        int nextLayer = 0;
        int nextBlockIndex = 0;

        private ConstructionJob(BuildableStructure structure, boolean isWallJob, boolean isUpgrade, String nbtName,
                                StructureTemplate template, Vec3i size, BlockPos surfaceCenter,
                                BlockPos targetCenter, BlockPos placeOrigin, Rotation rotation,
                                Direction frontDirection, List<BlockPlacement> wallPlacements,
                                KingdomData.Kingdom kingdom, String displayName, UUID ownerPlayerUuid,
                                UUID builderNpcUuid, double ticksPerLayer, double blocksPerTick,
                                List<ItemStack> savedChestItems) {
            this.structure = structure;
            this.isWallJob = isWallJob;
            this.isUpgrade = isUpgrade;
            this.nbtName = nbtName;
            this.template = template;
            this.size = size;
            this.surfaceCenter = surfaceCenter;
            this.targetCenter = targetCenter;
            this.placeOrigin = placeOrigin;
            this.rotation = rotation;
            this.frontDirection = frontDirection;
            this.wallPlacements = wallPlacements;
            this.kingdomOwnerUuid = kingdom.ownerUuid;
            this.kingdomCenterX = kingdom.centerX;
            this.kingdomCenterY = kingdom.centerY;
            this.kingdomCenterZ = kingdom.centerZ;
            this.displayName = displayName;
            this.ownerPlayerUuid = ownerPlayerUuid;
            this.builderNpcUuid = builderNpcUuid;
            this.ticksPerLayer = ticksPerLayer;
            this.blocksPerTick = blocksPerTick;
            this.savedChestItems = savedChestItems;
        }

        static ConstructionJob forNbt(BuildableStructure structure, String nbtName, StructureTemplate template,
                                      Vec3i size, BlockPos surfaceCenter, BlockPos targetCenter,
                                      BlockPos placeOrigin, Rotation rotation, Direction frontDirection,
                                      KingdomData.Kingdom kingdom, String displayName, UUID ownerPlayerUuid,
                                      UUID builderNpcUuid, double ticksPerLayer, boolean isUpgrade,
                                      List<ItemStack> savedChestItems) {
            return new ConstructionJob(structure, false, isUpgrade, nbtName, template, size, surfaceCenter, targetCenter,
                    placeOrigin, rotation, frontDirection, List.of(), kingdom, displayName, ownerPlayerUuid,
                    builderNpcUuid, ticksPerLayer, 0.0, savedChestItems);
        }

        static ConstructionJob forWall(BuildableStructure structure, List<BlockPlacement> placements,
                                       KingdomData.Kingdom kingdom, String displayName, UUID ownerPlayerUuid,
                                       UUID builderNpcUuid, double blocksPerTick) {
            return new ConstructionJob(structure, true, false, "", null, Vec3i.ZERO, BlockPos.ZERO, BlockPos.ZERO,
                    BlockPos.ZERO, Rotation.NONE, Direction.SOUTH, placements, kingdom, displayName, ownerPlayerUuid,
                    builderNpcUuid, 0.0, blocksPerTick, new ArrayList<>());
        }
    }
}