package grouponekingdown.onekingdown.invasion;

import grouponekingdown.onekingdown.Config;
import grouponekingdown.onekingdown.kingdom.KingDialoguePose;
import grouponekingdown.onekingdown.kingdom.KingdomData;
import grouponekingdown.onekingdown.kingdom.KingdomManager;
import grouponekingdown.onekingdown.kingdom.KingdomNpcManager;
import grouponekingdown.onekingdown.network.KingDialoguePayload;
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

    /**
     * Chamado quando o castelo de qualquer reino sobe de tier.
     */
    public static void onCastleTierReached(ServerLevel level, BlockPos centerPos, int newTier) {
        if (isRunning()) return;
        InvasionRegistry.getByCastleTier(newTier)
                .ifPresent(def -> startInvasion(level, centerPos, def));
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
        int y = Math.max(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, origin.getX(), origin.getZ()), 64);
        return new BlockPos(origin.getX(), y, origin.getZ());
    }

    private static boolean placeCenteredStructureWithFoundation(ServerLevel level, BlockPos centerPos, InvasionDefinition definition) {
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
        int minFillY = Math.max(level.getMinY(), baseY - 24);

        BlockState foundationBlock = Blocks.BLACKSTONE.defaultBlockState();
        BlockState airBlock = Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        // 1. Salva terreno original, limpa espaco acima e preenche fundacao ate o chao solido
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                level.getChunk(x >> 4, z >> 4);
                int worldTopY = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                int clearTopY = Math.max(baseY + size.getY() + 4, worldTopY + 2);

                for (int y = clearTopY; y >= baseY; y--) {
                    pos.set(x, y, z);
                    BlockState prev = level.getBlockState(pos);
                    savedOriginalBlocks.putIfAbsent(pos.immutable(), prev);
                    if (!prev.isAir()) {
                        level.setBlock(pos, airBlock, FAST_BLOCK_FLAGS);
                    }
                }

                // Fundacao abaixo da estrutura ate encontrar terreno solido natural
                for (int y = baseY - 1; y >= minFillY; y--) {
                    pos.set(x, y, z);
                    BlockState existing = level.getBlockState(pos);
                    if (y == baseY - 1) {
                        savedOriginalBlocks.putIfAbsent(pos.immutable(), existing);
                        level.setBlock(pos, foundationBlock, FAST_BLOCK_FLAGS);
                    } else {
                        boolean needsFill = existing.isAir()
                                || !existing.getFluidState().isEmpty()
                                || existing.canBeReplaced();
                        if (!needsFill) {
                            break;
                        }
                        savedOriginalBlocks.putIfAbsent(pos.immutable(), existing);
                        level.setBlock(pos, foundationBlock, FAST_BLOCK_FLAGS);
                    }
                }
            }
        }

        // 2. Coloca o .nbt da cidadela invasora
        StructurePlaceSettings settings = new StructurePlaceSettings()
                .setMirror(Mirror.NONE)
                .setRotation(Rotation.NONE)
                .setIgnoreEntities(true);

        template.placeInWorld(level, placeOrigin, placeOrigin, settings, level.getRandom(), Block.UPDATE_CLIENTS);

        clearDroppedItemsInCitadel(level);
        return true;
    }

    private static void restoreCitadelTerrain(ServerLevel level) {
        if (citadelPlaceOrigin != null && citadelSize != null) {
            clearDroppedItemsInCitadel(level);
        }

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
                citadelPlaceOrigin.getX() - 2, citadelPlaceOrigin.getY() - 26, citadelPlaceOrigin.getZ() - 2,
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

                // Garante alcance de deteccao de 64 blocos e imunidade ao sol durante a marcha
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

        // Dentro do territorio do reino (raio de 65 blocos), busca o Rei, Guardas e Jogadores ativamente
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

                String role = candidate.getPersistentData().getString(KingdomNpcManager.TAG_ROLE).orElse("");
                boolean isKingOrGuard = KingdomNpcManager.ROLE_KING.equals(role)
                        || KingdomNpcManager.ROLE_GUARD_UNIT.equals(role);
                boolean isSurvivingPlayer = candidate instanceof ServerPlayer sp && !sp.isCreative() && !sp.isSpectator();

                if (isKingOrGuard || isSurvivingPlayer) {
                    double dSq = mob.distanceToSqr(candidate);
                    if (dSq < bestDistSq) {
                        bestDistSq = dSq;
                        bestTarget = candidate;
                    }
                }
            }

            if (bestTarget != null) {
                mob.setTarget(bestTarget);
                mob.getNavigation().moveTo(bestTarget, 1.30);
                return;
            }
        }

        // Verifica se o monstro ficou travado em obstaculo durante a marcha longa
        double lastX = data.getDouble(TAG_INV_LAST_X).orElse(mob.getX());
        double lastZ = data.getDouble(TAG_INV_LAST_Z).orElse(mob.getZ());
        int stuckCount = data.getInt(TAG_INV_STUCK_COUNT).orElse(0);

        if (Math.hypot(mob.getX() - lastX, mob.getZ() - lastZ) < 1.2) {
            stuckCount++;
        } else {
            stuckCount = 0;
        }
        data.putDouble(TAG_INV_LAST_X, mob.getX());
        data.putDouble(TAG_INV_LAST_Z, mob.getZ());

        // Se ficar preso por 4 segundos em barranco/agua, avanca 12 blocos na linha da estrada
        if (stuckCount >= 4 && distToKingdom > 16.0) {
            double dx = targetX - mob.getX();
            double dz = targetZ - mob.getZ();
            double ratio = 12.0 / distToKingdom;
            int advanceX = (int) Math.round(mob.getX() + dx * ratio);
            int advanceZ = (int) Math.round(mob.getZ() + dz * ratio);
            ensureChunkForced(level, advanceX >> 4, advanceZ >> 4);
            level.getChunk(advanceX >> 4, advanceZ >> 4);
            int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, advanceX, advanceZ);
            int advanceY = KingdomNpcManager.findSafeStandingY(level, advanceX, surfaceY - 2, advanceZ);
            mob.teleportTo(advanceX + 0.5, advanceY, advanceZ + 0.5);
            stuckCount = 0;
        }
        data.putInt(TAG_INV_STUCK_COUNT, stuckCount);

        if (distToKingdom > 3.5) {
            int[] step = moveInvaderStepToward(level, mob, targetX, targetZ, 1.35);
            neededChunks.add(new ChunkPos(step[0] >> 4, step[1] >> 4));
        }
    }

    private static int[] moveInvaderStepToward(ServerLevel level, Mob mob, int targetX, int targetZ, double speed) {
        double dx = targetX - mob.getX();
        double dz = targetZ - mob.getZ();
        double dist = Math.hypot(dx, dz);

        int nextX;
        int nextZ;
        if (dist > 20.0) {
            double ratio = 20.0 / dist;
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

        for (ServerPlayer player : level.players()) {
            player.sendSystemMessage(Component.literal(message));
            if (victorious) {
                PacketDistributor.sendToPlayer(player, KingDialoguePayload.of(
                        KingDialoguePose.NORMAL,
                        "Vitória do Reino!",
                        defeatedName + " foi derrotada e a cidadela inimiga desapareceu!",
                        100
                ));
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