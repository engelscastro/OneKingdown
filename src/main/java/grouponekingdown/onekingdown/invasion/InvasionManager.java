package grouponekingdown.onekingdown.invasion;

import grouponekingdown.onekingdown.Config;
import grouponekingdown.onekingdown.kingdom.KingDialoguePose;
import grouponekingdown.onekingdown.kingdom.HealthBarHelper;
import grouponekingdown.onekingdown.kingdom.KingdomData;
import grouponekingdown.onekingdown.kingdom.KingdomManager;
import grouponekingdown.onekingdown.kingdom.KingdomNpcManager;
import grouponekingdown.onekingdown.network.KingDialoguePayload;
import grouponekingdown.onekingdown.network.KingdomAudioPayload;
import grouponekingdown.onekingdown.structure.StructureHealthManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class InvasionManager {
    private static final String TAG_INV_TARGET_X = "onekingdown_inv_target_x";
    private static final String TAG_INV_TARGET_Z = "onekingdown_inv_target_z";
    private static final String TAG_INV_HAS_TARGET = "onekingdown_inv_has_target";
    private static final String TAG_INV_LAST_X = "onekingdown_inv_last_x";
    private static final String TAG_INV_LAST_Z = "onekingdown_inv_last_z";
    private static final String TAG_INV_LAST_DIST = "onekingdown_inv_last_dist";
    private static final String TAG_INV_STUCK_COUNT = "onekingdown_inv_stuck";
    private static final int FAST_BLOCK_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private static InvasionDefinition activeInvasion;
    private static BlockPos citadelPos;
    private static BlockPos citadelPlaceOrigin;
    private static Vec3i citadelSize;
    private static int activeRoomId = 1;
    private static int currentWave = 0;
    private static int marchTickCounter = 0;

    private static final Set<UUID> aliveEnemies = new HashSet<>();
    private static final Set<ChunkPos> forcedChunks = new HashSet<>();
    private static final Map<BlockPos, BlockState> savedOriginalBlocks = new HashMap<>();
    private static ServerBossEvent bossBar;

    private InvasionManager() {}

    public static void onCastleTierReached(ServerLevel level, BlockPos centerPos, int newTier) {
        if (isRunning()) return;
        InvasionRegistry.getByCastleTier(newTier)
                .ifPresent(def -> startInvasion(level, centerPos, def));
    }

    public static void onKingdomLevelReached(ServerLevel level, BlockPos centerPos, int newLevel) {
        if (isRunning()) return;
        if (newLevel == 7) {
            startInvasion(level, centerPos, InvasionRegistry.ORC_INVASION_LV1);
        } else if (newLevel == 12) {
            startInvasion(level, centerPos, InvasionRegistry.DROW_INVASION);
        }
    }

    public static boolean startInvasion(ServerLevel level, BlockPos originPos, InvasionDefinition definition) {
        if (isRunning()) {
            return false;
        }

        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            for (ServerPlayer player : level.players()) {
                player.sendSystemMessage(Component.literal(
                        "§c[INVASÃO] O mundo está na dificuldade Pacífico! Altere para Fácil, Normal ou Difícil para iniciar a invasão."
                ));
            }
            return false;
        }

        BlockPos centerPos = resolveCenteredGroundPos(level, originPos);
        forceCitadelAreaChunks(level, centerPos);

        if (!placeCenteredStructureWithFoundation(level, centerPos, definition)) {
            releaseAllForcedChunks(level);
            return false;
        }

        activeInvasion = definition;
        citadelPos = centerPos;
        activeRoomId = resolveRoomId(centerPos);
        currentWave = 0;
        marchTickCounter = 0;
        aliveEnemies.clear();

        List<KingdomData.Kingdom> targets = getTargetKingdoms();
        bossBar = new ServerBossEvent(
                UUID.randomUUID(),
                Component.literal(definition.displayName()),
                definition.barColor(),
                BossEvent.BossBarOverlay.PROGRESS
        );
        for (ServerPlayer player : level.players()) {
            bossBar.addPlayer(player);
            player.sendSystemMessage(Component.literal(
                    "§c[INVASÃO] " + definition.displayName() + " surgiu no centro em X:"
                            + centerPos.getX() + " Z:" + centerPos.getZ()
                            + " e está marchando contra " + Math.max(1, targets.size()) + " reino(s)!"
            ));
            PacketDistributor.sendToPlayer(player, KingDialoguePayload.of(
                    KingDialoguePose.EMERGENCY,
                    "EMERGÊNCIA!",
                    "O reino está sendo invadido! Defendam as muralhas!",
                    120
            ));
            PacketDistributor.sendToPlayer(player, new KingdomAudioPayload("INVASION", "HORN"));
            KingdomManager km = KingdomManager.get();
            if (km != null) {
                km.setPlayerAudioMode(player.getUUID(), "INVASION");
            }
        }

        spawnNextWave(level);

        if (aliveEnemies.isEmpty()) {
            finishInvasion(level, "§c[INVASÃO] Nenhum monstro pôde ser invocado (verifique a dificuldade ou regras do mundo).", false);
            return false;
        }

        return true;
    }

    private static int resolveRoomId(BlockPos centerPos) {
        KingdomManager manager = KingdomManager.get();
        if (manager != null) {
            int spacing = Math.max(1, Config.roomSpacing);
            int estimatedId = Math.max(1, Math.round((float) centerPos.getX() / spacing) + 1);
            if (manager.getRoom(estimatedId).isPresent()) {
                return estimatedId;
            }
            return manager.getOrCreatePrimaryRoom().roomId;
        }
        return 1;
    }

    private static List<KingdomData.Kingdom> getTargetKingdoms() {
        KingdomManager manager = KingdomManager.get();
        if (manager == null) return List.of();
        List<KingdomData.Kingdom> list = manager.getKingdomsInRoom(activeRoomId);
        if (!list.isEmpty()) return list;
        return manager.getOrCreatePrimaryRoom().kingdoms;
    }

    private static BlockPos resolveCenteredGroundPos(ServerLevel level, BlockPos origin) {
        level.getChunk(origin.getX() >> 4, origin.getZ() >> 4);
        return new BlockPos(origin.getX(), level.getSeaLevel(), origin.getZ());
    }

    private static boolean placeCenteredStructureWithFoundation(ServerLevel level, BlockPos centerPos, InvasionDefinition definition) {
        if (definition.structureId() == null) {
            citadelPlaceOrigin = null;
            citadelSize = null;
            savedOriginalBlocks.clear();
            return true;
        }

        Optional<StructureTemplate> templateOpt = level.getStructureTemplateManager().get(definition.structureId());
        if (templateOpt.isEmpty()) {
            return false;
        }

        StructureTemplate template = templateOpt.get();
        Vec3i size = template.getSize();
        BlockPos placeOrigin = new BlockPos(
                centerPos.getX() - (size.getX() / 2),
                centerPos.getY(),
                centerPos.getZ() - (size.getZ() / 2)
        );

        citadelPlaceOrigin = placeOrigin;
        citadelSize = size;
        savedOriginalBlocks.clear();

        int minX = placeOrigin.getX();
        int maxX = placeOrigin.getX() + Math.max(0, size.getX() - 1);
        int minZ = placeOrigin.getZ();
        int maxZ = placeOrigin.getZ() + Math.max(0, size.getZ() - 1);
        int baseY = placeOrigin.getY();

        // Pre-carrega todos os chunks da cidadela uma unica vez
        for (int cx = (minX >> 4); cx <= (maxX >> 4); cx++) {
            for (int cz = (minZ >> 4); cz <= (maxZ >> 4); cz++) {
                ensureChunkForced(level, cx, cz);
                level.getChunk(cx, cz);
            }
        }

        BlockState airBlock = Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        // 1. Limpa apenas blocos nao-ar a partir do nivel do mar (baseY) para cima, sem tocar em nada abaixo
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                int worldTopY = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                int clearTopY = Math.min(worldTopY + 1, baseY + size.getY() + 2);

                for (int y = clearTopY; y >= baseY; y--) {
                    pos.set(x, y, z);
                    BlockState prev = level.getBlockState(pos);
                    if (!prev.isAir()) {
                        savedOriginalBlocks.putIfAbsent(pos.immutable(), prev);
                        level.removeBlockEntity(pos);
                        level.setBlock(pos, airBlock, FAST_BLOCK_FLAGS);
                    }
                }
            }
        }

        // 2. Coloca o .nbt da cidadela com flags leves (sem atualizacao em cascata de vizinhos)
        StructurePlaceSettings settings = new StructurePlaceSettings()
                .setMirror(Mirror.NONE)
                .setRotation(Rotation.NONE)
                .setIgnoreEntities(true);

        template.placeInWorld(level, placeOrigin, placeOrigin, settings, level.getRandom(), FAST_BLOCK_FLAGS);

        clearDroppedItemsInCitadel(level);
        return true;
    }

    private static void restoreCitadelTerrain(ServerLevel level) {
        if (citadelPlaceOrigin != null && citadelSize != null) {
            clearDroppedItemsInCitadel(level);

            int minX = citadelPlaceOrigin.getX();
            int maxX = citadelPlaceOrigin.getX() + Math.max(0, citadelSize.getX() - 1);
            int minZ = citadelPlaceOrigin.getZ();
            int maxZ = citadelPlaceOrigin.getZ() + Math.max(0, citadelSize.getZ() - 1);
            int baseY = citadelPlaceOrigin.getY();
            int topY = baseY + citadelSize.getY() + 2;

            BlockState airBlock = Blocks.AIR.defaultBlockState();
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

            // 1. Remove os blocos da cidadela acima do solo
            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    for (int y = topY; y >= baseY; y--) {
                        pos.set(x, y, z);
                        if (!level.getBlockState(pos).isAir()) {
                            level.removeBlockEntity(pos);
                            level.setBlock(pos, airBlock, FAST_BLOCK_FLAGS);
                        }
                    }
                }
            }
        }

        // 2. Restaura apenas os blocos originais que haviam sido alterados
        if (!savedOriginalBlocks.isEmpty()) {
            for (Map.Entry<BlockPos, BlockState> entry : savedOriginalBlocks.entrySet()) {
                BlockPos pos = entry.getKey();
                level.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
                level.setBlock(pos, entry.getValue(), FAST_BLOCK_FLAGS);
            }
            savedOriginalBlocks.clear();
        }

        citadelPlaceOrigin = null;
        citadelSize = null;
    }

    private static void clearDroppedItemsInCitadel(ServerLevel level) {
        if (citadelPlaceOrigin == null || citadelSize == null) return;
        AABB box = new AABB(
                citadelPlaceOrigin.getX() - 2, citadelPlaceOrigin.getY() - 2, citadelPlaceOrigin.getZ() - 2,
                citadelPlaceOrigin.getX() + citadelSize.getX() + 3, citadelPlaceOrigin.getY() + citadelSize.getY() + 10, citadelPlaceOrigin.getZ() + citadelSize.getZ() + 3
        );
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, box)) {
            item.discard();
        }
    }

    private static void spawnNextWave(ServerLevel level) {
        currentWave++;
        aliveEnemies.clear();

        List<KingdomData.Kingdom> targets = getTargetKingdoms();
        int baseCount = activeInvasion.enemiesPerWaveBase() + (currentWave - 1) * 3;
        int count = targets.isEmpty()
                ? baseCount
                : Math.max(baseCount, targets.size() * (3 + currentWave));

        RandomSource random = level.getRandom();
        var pool = activeInvasion.enemyPool();

        for (int i = 0; i < count; i++) {
            EntityType<? extends Mob> type = pool.get(random.nextInt(pool.size())).get();

            int targetX = citadelPos.getX();
            int targetZ = citadelPos.getZ();
            boolean hasTarget = false;

            if (!targets.isEmpty()) {
                KingdomData.Kingdom assigned = targets.get(i % targets.size());
                targetX = assigned.centerX;
                targetZ = assigned.centerZ;
                hasTarget = true;
            }

            // Posiciona fora da cidadela ja alinhado com a estrada de barro do reino alvo
            int leadDist = (citadelSize != null) ? (Math.max(citadelSize.getX(), citadelSize.getZ()) / 2) + 4 : 18;
            double dirX = targetX - citadelPos.getX();
            double dirZ = targetZ - citadelPos.getZ();
            double len = Math.hypot(dirX, dirZ);
            int leadX = len > 0 ? (int) Math.round((dirX / len) * leadDist) : 0;
            int leadZ = len > 0 ? (int) Math.round((dirZ / len) * leadDist) : 0;

            int x = citadelPos.getX() + leadX + (random.nextInt(5) - 2);
            int z = citadelPos.getZ() + leadZ + (random.nextInt(5) - 2);
            ensureChunkForced(level, x >> 4, z >> 4);
            level.getChunk(x >> 4, z >> 4);
            int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            int y = KingdomNpcManager.findSafeStandingY(level, x, surfaceY - 2, z);

            Mob mob = type.create(level, EntitySpawnReason.EVENT);
            if (mob != null) {
                mob.setPos(x + 0.5, y, z + 0.5);
                mob.setPersistenceRequired();

                var followAttr = mob.getAttribute(Attributes.FOLLOW_RANGE);
                if (followAttr != null) {
                    followAttr.setBaseValue(64.0);
                }
                mob.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 20 * 900, 0, false, false));

                if (hasTarget) {
                    CompoundTag data = mob.getPersistentData();
                    data.putBoolean(TAG_INV_HAS_TARGET, true);
                    data.putInt(TAG_INV_TARGET_X, targetX);
                    data.putInt(TAG_INV_TARGET_Z, targetZ);
                    data.putDouble(TAG_INV_LAST_X, mob.getX());
                    data.putDouble(TAG_INV_LAST_Z, mob.getZ());
                    data.putDouble(TAG_INV_LAST_DIST, Math.hypot(targetX - mob.getX(), targetZ - mob.getZ()));
                    data.putInt(TAG_INV_STUCK_COUNT, 0);
                    moveInvaderStepToward(level, mob, targetX, targetZ, 1.35);
                }

                if (level.addFreshEntity(mob) && mob.isAlive()) {
                    aliveEnemies.add(mob.getUUID());
                }
            }
        }

        updateBossBar();
    }

    public static void tick(ServerLevel level) {
        if (!isRunning()) return;

        for (ServerPlayer player : level.players()) {
            bossBar.addPlayer(player);
        }

        marchTickCounter++;
        boolean updateMarch = marchTickCounter >= 20;
        if (updateMarch) {
            marchTickCounter = 0;
        }

        Set<ChunkPos> neededChunks = new HashSet<>();
        if (citadelPos != null) {
            int ccx = citadelPos.getX() >> 4;
            int ccz = citadelPos.getZ() >> 4;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    neededChunks.add(new ChunkPos(ccx + dx, ccz + dz));
                }
            }
        }

        List<UUID> snapshot = new ArrayList<>(aliveEnemies);
        for (UUID uuid : snapshot) {
            Entity entity = level.getEntity(uuid);
            if (entity == null || !entity.isAlive()) {
                aliveEnemies.remove(uuid);
                continue;
            }

            if (updateMarch && entity instanceof Mob mob) {
                HealthBarHelper.updateEntityHealthBar(mob);
                neededChunks.add(new ChunkPos(mob.getBlockX() >> 4, mob.getBlockZ() >> 4));
                guideInvaderToAssignedKingdom(level, mob, neededChunks);
            }
        }

        if (updateMarch) {
            syncForcedChunks(level, neededChunks);
        }

        updateBossBar();

        if (aliveEnemies.isEmpty()) {
            if (currentWave < activeInvasion.totalWaves()) {
                spawnNextWave(level);
                if (aliveEnemies.isEmpty()) {
                    finishInvasion(level, "§c[INVASÃO] Falha ao invocar a próxima onda.", false);
                }
            } else {
                finishInvasion(level, "§a[INVASÃO] " + activeInvasion.displayName() + " foi derrotada! O castelo invasor desapareceu.", true);
            }
        }
    }

    private static void guideInvaderToAssignedKingdom(ServerLevel level, Mob mob, Set<ChunkPos> neededChunks) {
        CompoundTag data = mob.getPersistentData();
        if (!data.getBoolean(TAG_INV_HAS_TARGET).orElse(false)) return;

        int targetX = data.getInt(TAG_INV_TARGET_X).orElse(citadelPos.getX());
        int targetZ = data.getInt(TAG_INV_TARGET_Z).orElse(citadelPos.getZ());

        double distToKingdom = Math.hypot(targetX - mob.getX(), targetZ - mob.getZ());

        if (distToKingdom <= 65.0) {
            LivingEntity currentTarget = mob.getTarget();
            if (currentTarget != null && currentTarget.isAlive() && mob.distanceToSqr(currentTarget) <= 48.0 * 48.0) {
                return;
            }

            AABB aggroBox = mob.getBoundingBox().inflate(48.0, 20.0, 48.0);
            LivingEntity bestTarget = null;
            double bestDistSq = Double.MAX_VALUE;

            for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class, aggroBox, LivingEntity::isAlive)) {
                if (candidate == mob || aliveEnemies.contains(candidate.getUUID())) continue;

                String ownerTag = candidate.getPersistentData().getString(KingdomNpcManager.TAG_OWNER).orElse("");
                boolean isKingdomMember = !ownerTag.isEmpty()
                        && !candidate.getPersistentData().getBoolean(KingdomNpcManager.TAG_PROTECTED).orElse(false);
                boolean isSurvivingPlayer = candidate instanceof ServerPlayer sp && !sp.isCreative() && !sp.isSpectator();

                if (isKingdomMember || isSurvivingPlayer) {
                    double dSq = mob.distanceToSqr(candidate);
                    if (dSq < bestDistSq) {
                        bestDistSq = dSq;
                        bestTarget = candidate;
                    }
                }
            }

            // Verifica tambem a estrutura viva mais proxima do reino alvo
            KingdomData.Kingdom targetKingdom = null;
            for (KingdomData.Kingdom k : getTargetKingdoms()) {
                if (k.centerX == targetX && k.centerZ == targetZ) {
                    targetKingdom = k;
                    break;
                }
            }
            KingdomData.OccupiedArea nearestStruct = (targetKingdom != null)
                    ? StructureHealthManager.findNearestAliveStructure(targetKingdom, mob.blockPosition())
                    : null;
            double structDistSq = (nearestStruct != null)
                    ? StructureHealthManager.distanceSqToArea(nearestStruct, mob.getX(), mob.getZ())
                    : Double.MAX_VALUE;

            // Se houver um alvo vivo muito proximo (<= 10 blocos) ou mais perto que a estrutura, ataca o alvo vivo
            if (bestTarget != null && (bestDistSq <= 10.0 * 10.0 || bestDistSq <= structDistSq)) {
                mob.setTarget(bestTarget);
                mob.getNavigation().moveTo(bestTarget, 1.30);
                return;
            }

            // Caso contrario, avanca ate encostar na estrutura antes de atacar
            if (targetKingdom != null && nearestStruct != null) {
                BlockPos edge = StructureHealthManager.getClosestEdgePoint(nearestStruct, mob.getX(), mob.getZ());
                double distToEdge = Math.hypot((edge.getX() + 0.5) - mob.getX(), (edge.getZ() + 0.5) - mob.getZ());

                if (structDistSq <= 2.2 * 2.2 && distToEdge <= 2.5) {
                    mob.getNavigation().stop();
                    data.putInt(TAG_INV_STUCK_COUNT, 0);
                    mob.getLookControl().setLookAt(edge.getX() + 0.5, edge.getY() + 1.0, edge.getZ() + 0.5);
                    mob.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
                    StructureHealthManager.damageStructure(level, targetKingdom, nearestStruct, 10, mob);
                } else {
                    handleProgressAndUnstuck(level, mob, data, edge.getX(), edge.getZ(), distToEdge, 2.5);
                    if (distToEdge <= 12.0) {
                        mob.getNavigation().moveTo(edge.getX() + 0.5, edge.getY(), edge.getZ() + 0.5, 1.30);
                    } else {
                        moveInvaderStepToward(level, mob, edge.getX(), edge.getZ(), 1.30);
                    }
                }
                return;
            }
        }

        handleProgressAndUnstuck(level, mob, data, targetX, targetZ, distToKingdom, 12.0);

        if (distToKingdom > 3.5) {
            int[] step = moveInvaderStepToward(level, mob, targetX, targetZ, 1.35);
            neededChunks.add(new ChunkPos(step[0] >> 4, step[1] >> 4));
        }
    }

    private static void handleProgressAndUnstuck(ServerLevel level, Mob mob, CompoundTag data,
                                                 int goalX, int goalZ, double currentDist, double minUnstuckDist) {
        double lastDist = data.getDouble(TAG_INV_LAST_DIST).orElse(currentDist);
        int stuckCount = data.getInt(TAG_INV_STUCK_COUNT).orElse(0);

        // Verifica se realmente se aproximou do destino (pega mobs andando de lado em rios/penhascos)
        if (lastDist - currentDist < 0.8) {
            stuckCount += mob.isInWater() ? 2 : 1;
        } else {
            stuckCount = 0;
        }

        data.putDouble(TAG_INV_LAST_DIST, currentDist);

        if (stuckCount >= 3 && currentDist > minUnstuckDist) {
            double dx = goalX - mob.getX();
            double dz = goalZ - mob.getZ();
            double jumpDist = Math.min(16.0, Math.max(6.0, currentDist - 3.0));
            double ratio = jumpDist / Math.max(0.001, currentDist);

            int advanceX = (int) Math.round(mob.getX() + dx * ratio);
            int advanceZ = (int) Math.round(mob.getZ() + dz * ratio);
            ensureChunkForced(level, advanceX >> 4, advanceZ >> 4);
            level.getChunk(advanceX >> 4, advanceZ >> 4);
            int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, advanceX, advanceZ);
            int advanceY = KingdomNpcManager.findSafeStandingY(level, advanceX, surfaceY - 2, advanceZ);

            mob.getNavigation().stop();
            mob.teleportTo(advanceX + 0.5, advanceY, advanceZ + 0.5);
            data.putDouble(TAG_INV_LAST_DIST, Math.hypot(goalX - advanceX, goalZ - advanceZ));
            stuckCount = 0;
        }

        data.putInt(TAG_INV_STUCK_COUNT, stuckCount);
    }

    private static int[] moveInvaderStepToward(ServerLevel level, Mob mob, int targetX, int targetZ, double speed) {
        double dx = targetX - mob.getX();
        double dz = targetZ - mob.getZ();
        double dist = Math.hypot(dx, dz);

        int nextX;
        int nextZ;
        if (dist > 14.0) {
            double ratio = 14.0 / dist;
            nextX = (int) Math.round(mob.getX() + dx * ratio);
            nextZ = (int) Math.round(mob.getZ() + dz * ratio);
        } else {
            nextX = targetX;
            nextZ = targetZ;
        }

        ensureChunkForced(level, nextX >> 4, nextZ >> 4);
        level.getChunk(nextX >> 4, nextZ >> 4);
        int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, nextX, nextZ);
        int nextY = KingdomNpcManager.findSafeStandingY(level, nextX, surfaceY - 2, nextZ);
        mob.getNavigation().moveTo(nextX + 0.5, nextY, nextZ + 0.5, speed);
        return new int[]{nextX, nextZ};
    }

    private static void forceCitadelAreaChunks(ServerLevel level, BlockPos centerPos) {
        int ccx = centerPos.getX() >> 4;
        int ccz = centerPos.getZ() >> 4;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                ensureChunkForced(level, ccx + dx, ccz + dz);
            }
        }
    }

    private static void ensureChunkForced(ServerLevel level, int cx, int cz) {
        ChunkPos cp = new ChunkPos(cx, cz);
        if (forcedChunks.add(cp)) {
            level.setChunkForced(cx, cz, true);
        }
    }

    private static void syncForcedChunks(ServerLevel level, Set<ChunkPos> neededChunks) {
        forcedChunks.removeIf(cp -> {
            if (!neededChunks.contains(cp)) {
                level.setChunkForced(cp.x(), cp.z(), false);
                return true;
            }
            return false;
        });
        for (ChunkPos cp : neededChunks) {
            if (forcedChunks.add(cp)) {
                level.setChunkForced(cp.x(), cp.z(), true);
            }
        }
    }

    private static void releaseAllForcedChunks(ServerLevel level) {
        for (ChunkPos cp : forcedChunks) {
            level.setChunkForced(cp.x(), cp.z(), false);
        }
        forcedChunks.clear();
    }

    private static void updateBossBar() {
        if (bossBar == null || activeInvasion == null) return;
        List<KingdomData.Kingdom> targets = getTargetKingdoms();
        int baseCount = activeInvasion.enemiesPerWaveBase() + (currentWave - 1) * 3;
        int totalForWave = targets.isEmpty() ? baseCount : Math.max(baseCount, targets.size() * (3 + currentWave));

        float progress = Math.max(0f, Math.min(1f, (float) aliveEnemies.size() / Math.max(1, totalForWave)));
        bossBar.setProgress(progress);
        bossBar.setName(Component.literal(
                activeInvasion.displayName() + " - Onda " + currentWave + "/" + activeInvasion.totalWaves()
        ));
    }

    public static void stopInvasion(ServerLevel level) {
        if (!isRunning()) return;
        for (UUID uuid : aliveEnemies) {
            Entity entity = level.getEntity(uuid);
            if (entity != null) entity.discard();
        }
        finishInvasion(level, "§e[INVASÃO] Invasão encerrada manualmente e castelo removido.", false);
    }

    private static void finishInvasion(ServerLevel level, String message, boolean victorious) {
        String defeatedName = activeInvasion != null ? activeInvasion.displayName() : "A invasão";
        if (bossBar != null) {
            bossBar.removeAllPlayers();
            bossBar = null;
        }
        restoreCitadelTerrain(level);
        releaseAllForcedChunks(level);

        KingdomManager km = KingdomManager.get();
        for (ServerPlayer player : level.players()) {
            player.sendSystemMessage(Component.literal(message));
            boolean inKingdom = km != null && km.findKingdomNear(player.blockPosition(), 16).isPresent();
            String nextMode = inKingdom ? "CITY" : "NONE";
            if (victorious) {
                PacketDistributor.sendToPlayer(player, KingDialoguePayload.of(
                        KingDialoguePose.NORMAL,
                        "Vitória do Reino!",
                        defeatedName + " foi derrotada e a cidadela inimiga desapareceu!",
                        100
                ));
                PacketDistributor.sendToPlayer(player, new KingdomAudioPayload(nextMode, "VICTORY"));
            } else {
                PacketDistributor.sendToPlayer(player, new KingdomAudioPayload(nextMode, ""));
            }
            if (km != null) {
                km.setPlayerAudioMode(player.getUUID(), nextMode);
            }
        }
        activeInvasion = null;
        citadelPos = null;
        currentWave = 0;
        marchTickCounter = 0;
        aliveEnemies.clear();
    }

    public static void reset() {
        if (bossBar != null) {
            bossBar.removeAllPlayers();
            bossBar = null;
        }
        activeInvasion = null;
        citadelPos = null;
        citadelPlaceOrigin = null;
        citadelSize = null;
        activeRoomId = 1;
        currentWave = 0;
        marchTickCounter = 0;
        aliveEnemies.clear();
        forcedChunks.clear();
        savedOriginalBlocks.clear();
    }

    public static boolean isRunning() {
        return activeInvasion != null;
    }

    public static BlockPos getCitadelPos() {
        return citadelPos;
    }

    public static String getActiveInvasionName() {
        return activeInvasion != null ? activeInvasion.displayName() : "";
    }

    public static String getStatusText() {
        if (!isRunning()) return "Nenhuma invasão ativa.";
        return activeInvasion.displayName() + " | Onda " + currentWave + "/" + activeInvasion.totalWaves()
                + " | Inimigos vivos: " + aliveEnemies.size();
    }
}
