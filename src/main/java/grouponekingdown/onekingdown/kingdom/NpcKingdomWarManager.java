package grouponekingdown.onekingdown.kingdom;

import grouponekingdown.onekingdown.network.KingDialoguePayload;
import grouponekingdown.onekingdown.structure.StructureHealthManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class NpcKingdomWarManager {
    private static final String TAG_WAR_RAIDER = "onekingdown_war_raider";
    private static final String TAG_WAR_ATTACKER_UUID = "onekingdown_war_attacker";
    private static final String TAG_WAR_TARGET_UUID = "onekingdown_war_target";
    private static final String TAG_WAR_TARGET_X = "onekingdown_war_tx";
    private static final String TAG_WAR_TARGET_Z = "onekingdown_war_tz";
    private static final String TAG_WAR_LAST_DIST = "onekingdown_war_last_dist";
    private static final String TAG_WAR_STUCK = "onekingdown_war_stuck";

    private static final int RAID_INTERVAL_SECONDS = 90;
    private static final int MAX_ACTIVE_RAIDERS = 10;

    private static int raidCooldownSeconds = 45;
    private static final Set<UUID> activeRaiders = new HashSet<>();
    private static final Set<ChunkPos> forcedChunks = new HashSet<>();

    private NpcKingdomWarManager() {}

    public static void tick(ServerLevel level, MinecraftServer server, List<KingdomData.Room> rooms) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) return;

        Set<ChunkPos> neededChunks = new HashSet<>();
        List<UUID> snapshot = new ArrayList<>(activeRaiders);

        for (UUID uuid : snapshot) {
            Entity entity = level.getEntity(uuid);
            if (!(entity instanceof Mob mob) || !mob.isAlive()) {
                activeRaiders.remove(uuid);
                continue;
            }

            HealthBarHelper.updateEntityHealthBar(mob);
            neededChunks.add(new ChunkPos(mob.getBlockX() >> 4, mob.getBlockZ() >> 4));
            guideRaider(level, mob, rooms, neededChunks);
        }

        syncForcedChunks(level, neededChunks);

        raidCooldownSeconds--;
        if (raidCooldownSeconds <= 0) {
            raidCooldownSeconds = RAID_INTERVAL_SECONDS;
            if (activeRaiders.size() < MAX_ACTIVE_RAIDERS) {
                tryLaunchNpcRaid(level, server, rooms);
            }
        }
    }

    private static void tryLaunchNpcRaid(ServerLevel level, MinecraftServer server, List<KingdomData.Room> rooms) {
        RandomSource random = level.getRandom();

        for (KingdomData.Room room : rooms) {
            if (room.kingdoms.size() < 2) continue;

            List<KingdomData.Kingdom> npcAttackers = new ArrayList<>();
            for (KingdomData.Kingdom k : room.kingdoms) {
                if (isNpcKingdom(room, k) && k.guardsCount >= 2) {
                    npcAttackers.add(k);
                }
            }
            if (npcAttackers.isEmpty()) continue;

            KingdomData.Kingdom attacker = npcAttackers.get(random.nextInt(npcAttackers.size()));

            List<KingdomData.Kingdom> possibleTargets = new ArrayList<>();
            for (KingdomData.Kingdom k : room.kingdoms) {
                if (!k.ownerUuid.equals(attacker.ownerUuid)) {
                    possibleTargets.add(k);
                }
            }
            if (possibleTargets.isEmpty()) continue;

            KingdomData.Kingdom target = possibleTargets.get(random.nextInt(possibleTargets.size()));
            spawnWarSquad(level, server, room, attacker, target);
            return;
        }
    }

    private static void spawnWarSquad(ServerLevel level, MinecraftServer server, KingdomData.Room room,
                                      KingdomData.Kingdom attacker, KingdomData.Kingdom target) {
        RandomSource random = level.getRandom();
        int squadSize = Math.min(5, Math.max(2, 1 + attacker.currentTier));

        double dirX = target.centerX - attacker.centerX;
        double dirZ = target.centerZ - attacker.centerZ;
        double len = Math.max(1.0, Math.hypot(dirX, dirZ));
        int startDist = Math.max(18, (attacker.sideSize / 2) + 4);

        int baseSpawnX = attacker.centerX + (int) Math.round((dirX / len) * startDist);
        int baseSpawnZ = attacker.centerZ + (int) Math.round((dirZ / len) * startDist);

        EntityType<?> raiderType = BuiltInRegistries.ENTITY_TYPE.getValue(
                Identifier.fromNamespaceAndPath("minecraft", "vindicator"));

        int spawned = 0;
        for (int i = 0; i < squadSize; i++) {
            int sx = baseSpawnX + (random.nextInt(7) - 3);
            int sz = baseSpawnZ + (random.nextInt(7) - 3);

            ensureChunkForced(level, sx >> 4, sz >> 4);
            level.getChunk(sx >> 4, sz >> 4);
            int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sx, sz);
            int sy = KingdomNpcManager.findSafeStandingY(level, sx, surfaceY - 2, sz);

            Entity created = raiderType.create(level, EntitySpawnReason.EVENT);
            if (!(created instanceof Mob mob)) continue;

            mob.setPos(sx + 0.5, sy, sz + 0.5);
            mob.setPersistenceRequired();
            mob.setCustomName(Component.literal("§c[" + attacker.ownerName + "] Soldado"));
            mob.setCustomNameVisible(true);

            var followAttr = mob.getAttribute(Attributes.FOLLOW_RANGE);
            if (followAttr != null) followAttr.setBaseValue(64.0);

            var maxHpAttr = mob.getAttribute(Attributes.MAX_HEALTH);
            if (maxHpAttr != null) {
                double hp = 24.0 + (attacker.currentTier * 6.0);
                maxHpAttr.setBaseValue(hp);
                mob.setHealth((float) hp);
            }

            ItemStack weapon = attacker.currentTier >= 3
                    ? new ItemStack(Items.DIAMOND_SWORD)
                    : new ItemStack(Items.IRON_SWORD);
            mob.setItemSlot(EquipmentSlot.MAINHAND, weapon);
            mob.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 20 * 600, 0, false, false));

            CompoundTag data = mob.getPersistentData();
            data.putBoolean(TAG_WAR_RAIDER, true);
            data.putString(KingdomNpcManager.TAG_OWNER, attacker.ownerUuid);
            data.putString(KingdomNpcManager.TAG_BASE_NAME, "§c[" + attacker.ownerName + "] Soldado");
            data.putString(TAG_WAR_ATTACKER_UUID, attacker.ownerUuid);
            data.putString(TAG_WAR_TARGET_UUID, target.ownerUuid);
            data.putInt(TAG_WAR_TARGET_X, target.centerX);
            data.putInt(TAG_WAR_TARGET_Z, target.centerZ);
            data.putDouble(TAG_WAR_LAST_DIST, Math.hypot(target.centerX - sx, target.centerZ - sz));
            data.putInt(TAG_WAR_STUCK, 0);

            if (level.addFreshEntity(mob) && mob.isAlive()) {
                activeRaiders.add(mob.getUUID());
                moveStepToward(level, mob, target.centerX, target.centerZ, 1.30);
                spawned++;
            }
        }

        if (spawned == 0) return;

        boolean targetIsNpc = isNpcKingdom(room, target);
        String msg = "§c§l[GUERRA] §e" + attacker.ownerName + " §fenviou §c" + spawned
                + " soldado(s) §fpara atacar §e" + target.ownerName + "§f!";
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            player.sendSystemMessage(Component.literal(msg));
        }

        if (!targetIsNpc) {
            try {
                ServerPlayer targetPlayer = server.getPlayerList().getPlayer(UUID.fromString(target.ownerUuid));
                if (targetPlayer != null) {
                    PacketDistributor.sendToPlayer(targetPlayer, KingDialoguePayload.of(
                            KingDialoguePose.EMERGENCY,
                            "ATAQUE DE REINO RIVAL!",
                            attacker.ownerName + " enviou tropas contra nossas muralhas!",
                            120
                    ));
                }
            } catch (Exception ignored) {
            }
        }
    }

    private static void guideRaider(ServerLevel level, Mob mob, List<KingdomData.Room> rooms, Set<ChunkPos> neededChunks) {
        CompoundTag data = mob.getPersistentData();
        if (!data.getBoolean(TAG_WAR_RAIDER).orElse(false)) return;

        String attackerUuid = data.getString(TAG_WAR_ATTACKER_UUID).orElse("");
        String targetUuid = data.getString(TAG_WAR_TARGET_UUID).orElse("");
        int targetX = data.getInt(TAG_WAR_TARGET_X).orElse(0);
        int targetZ = data.getInt(TAG_WAR_TARGET_Z).orElse(0);

        double distToKingdom = Math.hypot(targetX - mob.getX(), targetZ - mob.getZ());

        if (distToKingdom <= 65.0) {
            rallyKingdomDefenders(level, mob, targetUuid);

            LivingEntity currentTarget = mob.getTarget();
            if (currentTarget != null && currentTarget.isAlive() && mob.distanceToSqr(currentTarget) <= 40.0 * 40.0) {
                return;
            }

            AABB aggroBox = mob.getBoundingBox().inflate(40.0, 16.0, 40.0);
            LivingEntity bestTarget = null;
            double bestDistSq = Double.MAX_VALUE;

            for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class, aggroBox, LivingEntity::isAlive)) {
                if (candidate == mob) continue;
                String candOwner = candidate.getPersistentData().getString(KingdomNpcManager.TAG_OWNER).orElse("");
                if (attackerUuid.equals(candOwner)) continue;
                if (candidate.getPersistentData().getBoolean(KingdomNpcManager.TAG_PROTECTED).orElse(false)) continue;

                boolean isTargetNpc = targetUuid.equals(candOwner);
                boolean isTargetPlayer = candidate instanceof ServerPlayer sp
                        && sp.getUUID().toString().equals(targetUuid)
                        && !sp.isCreative() && !sp.isSpectator();

                if (isTargetNpc || isTargetPlayer) {
                    double dSq = mob.distanceToSqr(candidate);
                    if (dSq < bestDistSq) {
                        bestDistSq = dSq;
                        bestTarget = candidate;
                    }
                }
            }

            KingdomData.Kingdom targetKingdom = findKingdomByOwner(rooms, targetUuid);
            KingdomData.OccupiedArea nearestStruct = (targetKingdom != null)
                    ? StructureHealthManager.findNearestAliveStructure(targetKingdom, mob.blockPosition())
                    : null;
            double structDistSq = (nearestStruct != null)
                    ? StructureHealthManager.distanceSqToArea(nearestStruct, mob.getX(), mob.getZ())
                    : Double.MAX_VALUE;

            if (bestTarget != null && (bestDistSq <= 10.0 * 10.0 || bestDistSq <= structDistSq)) {
                mob.setTarget(bestTarget);
                mob.getNavigation().moveTo(bestTarget, 1.30);
                return;
            }

            if (targetKingdom != null && nearestStruct != null) {
                BlockPos hitBlock = StructureHealthManager.getClosestSolidBlock(level, nearestStruct, mob.getX(), mob.getZ());
                double distToWall = Math.hypot((hitBlock.getX() + 0.5) - mob.getX(), (hitBlock.getZ() + 0.5) - mob.getZ());

                if (distToWall <= 2.4) {
                    mob.getNavigation().stop();
                    data.putInt(TAG_WAR_STUCK, 0);
                    mob.getLookControl().setLookAt(hitBlock.getX() + 0.5, hitBlock.getY() + 0.5, hitBlock.getZ() + 0.5);
                    mob.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
                    StructureHealthManager.damageStructure(level, targetKingdom, nearestStruct, 8, mob);
                } else {
                    handleUnstuck(level, mob, data, hitBlock.getX(), hitBlock.getZ(), distToWall, 2.4);
                    if (distToWall <= 14.0) {
                        mob.getNavigation().moveTo(hitBlock.getX() + 0.5, hitBlock.getY(), hitBlock.getZ() + 0.5, 1.30);
                    } else {
                        moveStepToward(level, mob, hitBlock.getX(), hitBlock.getZ(), 1.30);
                    }
                }
                return;
            }
        }

        handleUnstuck(level, mob, data, targetX, targetZ, distToKingdom, 12.0);
        if (distToKingdom > 3.5) {
            int[] step = moveStepToward(level, mob, targetX, targetZ, 1.30);
            neededChunks.add(new ChunkPos(step[0] >> 4, step[1] >> 4));
        }
    }

    private static void rallyKingdomDefenders(ServerLevel level, Mob raider, String targetUuid) {
        if (targetUuid == null || targetUuid.isEmpty()) return;

        AABB defenseBox = raider.getBoundingBox().inflate(45.0, 16.0, 45.0);
        for (Mob defender : level.getEntitiesOfClass(Mob.class, defenseBox, Mob::isAlive)) {
            if (defender == raider) continue;
            CompoundTag dTag = defender.getPersistentData();
            if (dTag.getBoolean(TAG_WAR_RAIDER).orElse(false)) continue;
            if (dTag.getBoolean(KingdomNpcManager.TAG_PROTECTED).orElse(false)) continue;
            if (!targetUuid.equals(dTag.getString(KingdomNpcManager.TAG_OWNER).orElse(""))) continue;

            if (defender.getAttribute(Attributes.ATTACK_DAMAGE) == null) continue;

            LivingEntity current = defender.getTarget();
            if (current == null || !current.isAlive()) {
                defender.setTarget(raider);
                defender.getNavigation().moveTo(raider, 1.25);
            }
        }
    }

    private static void handleUnstuck(ServerLevel level, Mob mob, CompoundTag data,
                                      int goalX, int goalZ, double currentDist, double minUnstuckDist) {
        double lastDist = data.getDouble(TAG_WAR_LAST_DIST).orElse(currentDist);
        int stuck = data.getInt(TAG_WAR_STUCK).orElse(0);

        if (lastDist - currentDist < 0.8) {
            stuck += mob.isInWater() ? 2 : 1;
        } else {
            stuck = 0;
        }
        data.putDouble(TAG_WAR_LAST_DIST, currentDist);

        if (stuck >= 3 && currentDist > minUnstuckDist) {
            double dx = goalX - mob.getX();
            double dz = goalZ - mob.getZ();
            double jumpDist = Math.min(16.0, Math.max(6.0, currentDist - 3.0));
            double ratio = jumpDist / Math.max(0.001, currentDist);

            int ax = (int) Math.round(mob.getX() + dx * ratio);
            int az = (int) Math.round(mob.getZ() + dz * ratio);
            ensureChunkForced(level, ax >> 4, az >> 4);
            level.getChunk(ax >> 4, az >> 4);
            int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ax, az);
            int ay = KingdomNpcManager.findSafeStandingY(level, ax, surfaceY - 2, az);

            mob.getNavigation().stop();
            mob.teleportTo(ax + 0.5, ay, az + 0.5);
            data.putDouble(TAG_WAR_LAST_DIST, Math.hypot(goalX - ax, goalZ - az));
            stuck = 0;
        }
        data.putInt(TAG_WAR_STUCK, stuck);
    }

    private static int[] moveStepToward(ServerLevel level, Mob mob, int targetX, int targetZ, double speed) {
        double dx = targetX - mob.getX();
        double dz = targetZ - mob.getZ();
        double dist = Math.hypot(dx, dz);

        int nextX = dist > 14.0 ? (int) Math.round(mob.getX() + dx * (14.0 / dist)) : targetX;
        int nextZ = dist > 14.0 ? (int) Math.round(mob.getZ() + dz * (14.0 / dist)) : targetZ;

        ensureChunkForced(level, nextX >> 4, nextZ >> 4);
        level.getChunk(nextX >> 4, nextZ >> 4);
        int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, nextX, nextZ);
        int nextY = KingdomNpcManager.findSafeStandingY(level, nextX, surfaceY - 2, nextZ);
        mob.getNavigation().moveTo(nextX + 0.5, nextY, nextZ + 0.5, speed);
        return new int[]{nextX, nextZ};
    }

    private static KingdomData.Kingdom findKingdomByOwner(List<KingdomData.Room> rooms, String ownerUuid) {
        for (KingdomData.Room room : rooms) {
            for (KingdomData.Kingdom k : room.kingdoms) {
                if (k.ownerUuid.equals(ownerUuid)) return k;
            }
        }
        return null;
    }

    private static boolean isNpcKingdom(KingdomData.Room room, KingdomData.Kingdom kingdom) {
        return room.isSlotNpc(kingdom.slotIndex)
                || (kingdom.ownerName != null && kingdom.ownerName.startsWith("Reino NPC"));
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
}
