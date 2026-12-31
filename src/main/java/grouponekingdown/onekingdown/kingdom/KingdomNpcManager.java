package grouponekingdown.onekingdown.kingdom;

import grouponekingdown.onekingdown.network.KingDialoguePayload;
import grouponekingdown.onekingdown.network.OpenRecruiterPayload;
import grouponekingdown.onekingdown.npc.KingdomNpcEntity;
import grouponekingdown.onekingdown.npc.ModEntities;
import grouponekingdown.onekingdown.structure.BuildableStructure;
import grouponekingdown.onekingdown.structure.StructureHealthManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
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
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Optional;
import java.util.function.BiPredicate;

public class KingdomNpcManager {
    public static final String TAG_ROLE = "onekingdown_role";
    public static final String TAG_OWNER = "onekingdown_owner";
    public static final String TAG_PROTECTED = "onekingdown_protected";
    public static final String TAG_LEVEL = "onekingdown_level";
    public static final String TAG_STATUS = "onekingdown_status";
    public static final String TAG_BASE_NAME = "onekingdown_base_name";
    public static final String TAG_HEAL_COOLDOWN = "onekingdown_heal_cd";
    public static final String TAG_EXTRA_MASTER = "onekingdown_extra_master";
    public static final String TAG_HOME_X = "onekingdown_home_x";
    public static final String TAG_HOME_Y = "onekingdown_home_y";
    public static final String TAG_HOME_Z = "onekingdown_home_z";

    public static final String STATUS_IDLE = "IDLE";
    public static final String STATUS_GUARDING = "GUARDING";
    public static final String STATUS_PATROLLING = "PATROLLING";

    public static final String ROLE_KING = "KING";
    public static final String ROLE_GUARD_LEADER = "GUARD_LEADER";
    public static final String ROLE_MINE_MASTER = "MINE_MASTER";
    public static final String ROLE_FARM_MASTER = "FARM_MASTER";
    public static final String ROLE_CARPENTER_MASTER = "CARPENTER_MASTER";
    public static final String ROLE_CLERIC_MASTER = "CLERIC_MASTER";
    public static final String ROLE_MAGE_MASTER = "MAGE_MASTER";
    public static final String ROLE_BUILDER_UNIT = "BUILDER_UNIT";
    public static final String ROLE_HERO_UNIT = "HERO_UNIT";
    public static final String ROLE_GUARD_UNIT = "GUARD_UNIT";
    public static final String ROLE_MINER_UNIT = "MINER_UNIT";
    public static final String ROLE_FARMER_UNIT = "FARMER_UNIT";
    public static final String ROLE_LUMBERJACK_UNIT = "LUMBERJACK_UNIT";
    public static final String ROLE_CLERIC_UNIT = "CLERIC_UNIT";
    public static final String ROLE_MAGE_UNIT = "MAGE_UNIT";
    public static final String ROLE_WORKER_UNIT = "WORKER_UNIT";

    private static final java.util.Map<java.util.UUID, BlockPos> LAST_INTERACTED_NPC_POS =
            new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.Map<java.util.UUID, Boolean> LAST_INTERACTED_NPC_IS_EXTRA =
            new java.util.concurrent.ConcurrentHashMap<>();

    public static BlockPos getLastInteractedNpcPos(java.util.UUID playerUuid) {
        return LAST_INTERACTED_NPC_POS.get(playerUuid);
    }

    private static boolean matchesStructureKeyword(String areaName, String keyword) {
        if (areaName == null || keyword == null || keyword.isEmpty()) return false;
        String lower = areaName.toLowerCase();
        String key = keyword.toLowerCase();
        if (lower.contains(key)) return true;
        if ("fazenda".equals(key)) {
            return lower.contains("plantação") || lower.contains("plantacao") || lower.contains("farm");
        }
        if ("estábulo".equals(key)) {
            return lower.contains("estabulo");
        }
        return false;
    }

    public static KingdomData.OccupiedArea findNearestStructureByKeyword(KingdomData.Kingdom kingdom, String keyword, BlockPos refPos) {
        if (keyword == null || keyword.isEmpty() || refPos == null) return null;
        KingdomData.OccupiedArea best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (KingdomData.OccupiedArea candidate : StructureHealthManager.getAllStructures(kingdom)) {
            if (candidate.destroyed || !matchesStructureKeyword(candidate.name, keyword)) continue;
            double dSq = StructureHealthManager.distanceSqToArea(candidate, refPos.getX(), refPos.getZ());
            if (dSq < bestDistSq) {
                bestDistSq = dSq;
                best = candidate;
            }
        }
        return best;
    }

    private static void setNpcHomePos(Entity npc, BlockPos home) {
        if (home == null) return;
        CompoundTag tag = npc.getPersistentData();
        tag.putInt(TAG_HOME_X, home.getX());
        tag.putInt(TAG_HOME_Y, home.getY());
        tag.putInt(TAG_HOME_Z, home.getZ());
    }

    private static BlockPos getNpcHomePos(Entity npc, BlockPos fallback) {
        CompoundTag tag = npc.getPersistentData();
        if (tag.contains(TAG_HOME_X) && tag.contains(TAG_HOME_Y) && tag.contains(TAG_HOME_Z)) {
            return new BlockPos(
                    tag.getInt(TAG_HOME_X).orElse(fallback.getX()),
                    tag.getInt(TAG_HOME_Y).orElse(fallback.getY()),
                    tag.getInt(TAG_HOME_Z).orElse(fallback.getZ())
            );
        }
        return fallback;
    }

    private static BlockPos resolveStructureCenterForPlayer(KingdomData.Kingdom kingdom, ServerPlayer player,
                                                            String keyword, BlockPos defaultCenter) {
        BlockPos refPos = LAST_INTERACTED_NPC_POS.getOrDefault(player.getUUID(), player.blockPosition());
        boolean isExtra = LAST_INTERACTED_NPC_IS_EXTRA.getOrDefault(player.getUUID(), false);

        if (isExtra) {
            KingdomData.OccupiedArea bestExtra = null;
            double bestDistSq = Double.MAX_VALUE;
            for (KingdomData.OccupiedArea candidate : StructureHealthManager.getAllStructures(kingdom)) {
                if (candidate.destroyed || candidate.coreStructure || !matchesStructureKeyword(candidate.name, keyword)) {
                    continue;
                }
                double dSq = StructureHealthManager.distanceSqToArea(candidate, refPos.getX(), refPos.getZ());
                if (dSq < bestDistSq) {
                    bestDistSq = dSq;
                    bestExtra = candidate;
                }
            }
            if (bestExtra != null) {
                return new BlockPos(bestExtra.getCenterX(),
                        bestExtra.baseY > 0 ? bestExtra.baseY : kingdom.centerY,
                        bestExtra.getCenterZ());
            }
            // Fallback garantido: nasce ao lado do proprio Mestre extra, nunca na estrutura nativa
            return new BlockPos(refPos.getX(), kingdom.centerY, refPos.getZ());
        }

        KingdomData.OccupiedArea area = findNearestStructureByKeyword(kingdom, keyword, refPos);
        if (area != null && !area.coreStructure) {
            return new BlockPos(area.getCenterX(), area.baseY > 0 ? area.baseY : kingdom.centerY, area.getCenterZ());
        }
        return defaultCenter;
    }

    private static boolean isCombatantRole(String role) {
        return ROLE_GUARD_UNIT.equals(role)
                || ROLE_CLERIC_UNIT.equals(role)
                || ROLE_MAGE_UNIT.equals(role)
                || ROLE_HERO_UNIT.equals(role);
    }

    private static boolean matchesTargetFilter(String role, String targetType) {
        return switch (targetType) {
            case "GUARD" -> ROLE_GUARD_UNIT.equals(role);
            case "CLERIC" -> ROLE_CLERIC_UNIT.equals(role);
            case "MAGE" -> ROLE_MAGE_UNIT.equals(role);
            case "HERO" -> ROLE_HERO_UNIT.equals(role);
            case "BUILDER" -> ROLE_BUILDER_UNIT.equals(role);
            default -> isCombatantRole(role);
        };
    }

    public static String getGuardStatus(Mob guard) {
        String status = guard.getPersistentData().getString(TAG_STATUS).orElse("");
        return status.isEmpty() ? STATUS_IDLE : status;
    }

    private static int getGuardStatusPriority(Mob guard) {
        return switch (getGuardStatus(guard)) {
            case STATUS_IDLE -> 0;
            case STATUS_GUARDING -> 1;
            case STATUS_PATROLLING -> 2;
            default -> 0;
        };
    }

    public static void setGuardStatus(Mob guard, String status) {
        CompoundTag data = guard.getPersistentData();
        data.putString(TAG_STATUS, status);

        String baseName = data.getString(TAG_BASE_NAME).orElse("");
        if (baseName.isEmpty()) {
            baseName = guard.hasCustomName() ? guard.getCustomName().getString() : "§9Guarda Real";
            int bracketIdx = baseName.indexOf(" [");
            if (bracketIdx > 0) {
                baseName = baseName.substring(0, bracketIdx).trim();
            }
            data.putString(TAG_BASE_NAME, baseName);
        }

        String suffix = switch (status) {
            case STATUS_PATROLLING -> " §b[Patrulhando]";
            case STATUS_GUARDING -> " §e[Em Guarda]";
            default -> " §7[Ocioso]";
        };
        guard.setCustomName(Component.literal(baseName + suffix));
        guard.setCustomNameVisible(true);
    }

    private static Mob createMob(ServerLevel level, String entityId) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.fromNamespaceAndPath("minecraft", entityId));
        Entity entity = type.create(level, EntitySpawnReason.COMMAND);
        return entity instanceof Mob mob ? mob : null;
    }

    private static Mob createCustomNpcForRole(ServerLevel level, String role) {
        return switch (role) {
            case ROLE_KING -> ModEntities.KINGDOM_KING.get().create(level, EntitySpawnReason.COMMAND);
            case ROLE_GUARD_LEADER -> ModEntities.MASTER_GUARD.get().create(level, EntitySpawnReason.COMMAND);
            case ROLE_MINE_MASTER -> ModEntities.MASTER_MINE.get().create(level, EntitySpawnReason.COMMAND);
            case ROLE_FARM_MASTER -> ModEntities.MASTER_FARM.get().create(level, EntitySpawnReason.COMMAND);
            case ROLE_CARPENTER_MASTER -> ModEntities.MASTER_CARPENTER.get().create(level, EntitySpawnReason.COMMAND);
            case ROLE_CLERIC_MASTER -> ModEntities.MASTER_CLERIC.get().create(level, EntitySpawnReason.COMMAND);
            case ROLE_MAGE_MASTER -> ModEntities.MASTER_MAGE.get().create(level, EntitySpawnReason.COMMAND);
            case ROLE_CLERIC_UNIT -> ModEntities.KINGDOM_CLERIC.get().create(level, EntitySpawnReason.COMMAND);
            default -> createMob(level, "villager");
        };
    }

    private static void applyNpcFacing(Entity entity, float yaw) {
        entity.setYRot(yaw);
        entity.setYHeadRot(yaw);
        if (entity instanceof LivingEntity living) {
            living.setYBodyRot(yaw);
        }
    }

    private static void faceEntityToward(Entity npc, Entity target) {
        double dx = target.getX() - npc.getX();
        double dy = target.getEyeY() - npc.getEyeY();
        double dz = target.getZ() - npc.getZ();
        double horizDist = Math.hypot(dx, dz);

        if (horizDist < 1.0E-4) return;

        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) (-Math.toDegrees(Math.atan2(dy, horizDist)));
        pitch = Math.max(-45.0f, Math.min(45.0f, pitch));

        npc.setYRot(yaw);
        npc.setXRot(pitch);
        npc.setYHeadRot(yaw);
        if (npc instanceof LivingEntity living) {
            living.setYBodyRot(yaw);
        }
        if (npc instanceof Mob mob && !mob.isNoAi()) {
            mob.getLookControl().setLookAt(target.getX(), target.getEyeY(), target.getZ());
        }
    }

    public static int findSafeStandingY(ServerLevel level, int x, int startY, int z) {
        for (int y = startY; y <= startY + 20; y++) {
            BlockPos feet = new BlockPos(x, y, z);
            BlockPos head = feet.above();
            BlockPos floor = feet.below();

            boolean hasFloor = !level.getBlockState(floor).getCollisionShape(level, floor).isEmpty();
            boolean feetFree = level.getBlockState(feet).getCollisionShape(level, feet).isEmpty();
            boolean headFree = level.getBlockState(head).getCollisionShape(level, head).isEmpty();

            if (hasFloor && feetFree && headFree) {
                return y;
            }
        }
        return startY + 1;
    }

    private static BlockPos findSafeCastleGroundPos(ServerLevel level, KingdomData.Kingdom kingdom,
                                                    int preferredX, int preferredZ, int salt) {
        int baseY = kingdom.centerY;

        BlockPos preferred = tryGroundSpot(level, preferredX, baseY, preferredZ, false);
        if (preferred != null) {
            return preferred;
        }

        int[][] closeOffsets = {
                {1, 2}, {-1, 2}, {2, 2}, {-2, 2}, {0, 2},
                {1, 1}, {-1, 1}, {2, 1}, {-2, 1},
                {0, 3}, {1, 3}, {-1, 3}, {2, 3}, {-2, 3}
        };
        for (int i = 0; i < closeOffsets.length; i++) {
            int[] off = closeOffsets[Math.floorMod(i + salt, closeOffsets.length)];
            BlockPos candidate = tryGroundSpot(level, kingdom.centerX + off[0], baseY, kingdom.centerZ + off[1], false);
            if (candidate != null) {
                return candidate;
            }
        }

        int[] dxOrder = {0, 1, -1, 2, -2, 3, -3, 4, -4, 5, -5};
        for (int dz = 4; dz <= 18; dz++) {
            for (int i = 0; i < dxOrder.length; i++) {
                int dx = dxOrder[Math.floorMod(i + salt, dxOrder.length)];
                BlockPos candidate = tryGroundSpot(level, kingdom.centerX + dx, baseY, kingdom.centerZ + dz, true);
                if (candidate != null) {
                    return candidate;
                }
            }
        }

        return new BlockPos(kingdom.centerX, baseY + 1, kingdom.centerZ + 2);
    }

    private static BlockPos findSafeKingPos(ServerLevel level, KingdomData.Kingdom kingdom) {
        int baseY = kingdom.centerY;
        int[][] offsets = {
                {0, -1}, {0, 0}, {0, 1}, {0, 2},
                {1, -1}, {-1, -1}, {1, 0}, {-1, 0}, {1, 1}, {-1, 1}
        };
        for (int[] off : offsets) {
            BlockPos spot = tryGroundSpot(level, kingdom.centerX + off[0], baseY, kingdom.centerZ + off[1], false);
            if (spot != null) {
                return spot;
            }
        }
        return findSafeCastleGroundPos(level, kingdom, kingdom.centerX, kingdom.centerZ + 1, 0);
    }

    private static double getExactStandingY(ServerLevel level, BlockPos feetPos) {
        BlockPos floor = feetPos.below();
        var shape = level.getBlockState(floor).getCollisionShape(level, floor);
        if (!shape.isEmpty()) {
            return floor.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
        }
        return feetPos.getY();
    }

    private static BlockPos tryGroundSpot(ServerLevel level, int x, int baseY, int z, boolean requireOpenSky) {
        level.getChunk(x >> 4, z >> 4);
        for (int y = baseY; y <= baseY + 3; y++) {
            BlockPos feet = new BlockPos(x, y, z);
            BlockPos head = feet.above();
            BlockPos floor = feet.below();

            var floorState = level.getBlockState(floor);
            var feetState = level.getBlockState(feet);
            var headState = level.getBlockState(head);

            boolean hasFloor = !floorState.getCollisionShape(level, floor).isEmpty()
                    && floorState.getFluidState().isEmpty();
            boolean feetFree = feetState.getCollisionShape(level, feet).isEmpty()
                    && feetState.getFluidState().isEmpty();
            boolean headFree = headState.getCollisionShape(level, head).isEmpty()
                    && headState.getFluidState().isEmpty();

            if (!hasFloor || !feetFree || !headFree) continue;

            if (requireOpenSky) {
                boolean skyClear = true;
                for (int sy = y + 2; sy <= baseY + 24; sy++) {
                    BlockPos above = new BlockPos(x, sy, z);
                    if (!level.getBlockState(above).getCollisionShape(level, above).isEmpty()) {
                        skyClear = false;
                        break;
                    }
                }
                if (!skyClear) continue;
            }

            return feet;
        }
        return null;
    }

    public static BlockPos findSafeChurchInteriorPos(ServerLevel level, BlockPos center) {
        int baseY = center.getY();
        int[][] offsets = {
                {0, 0}, {0, 1}, {0, -1}, {1, 0}, {-1, 0},
                {1, 1}, {-1, 1}, {1, -1}, {-1, -1},
                {0, 2}, {0, -2}, {2, 0}, {-2, 0}
        };

        for (int[] off : offsets) {
            int x = center.getX() + off[0];
            int z = center.getZ() + off[1];
            level.getChunk(x >> 4, z >> 4);

            for (int y = baseY; y <= baseY + 4; y++) {
                BlockPos feet = new BlockPos(x, y, z);
                BlockPos head = feet.above();
                BlockPos floor = feet.below();

                boolean hasFloor = !level.getBlockState(floor).getCollisionShape(level, floor).isEmpty();
                boolean feetFree = level.getBlockState(feet).getCollisionShape(level, feet).isEmpty();
                boolean headFree = level.getBlockState(head).getCollisionShape(level, head).isEmpty();

                if (hasFloor && feetFree && headFree) {
                    return feet;
                }
            }
        }

        return new BlockPos(center.getX(), baseY + 1, center.getZ());
    }

    public static BlockPos getPlayerSpawnInFrontOfKing(ServerLevel level, KingdomData.Kingdom kingdom) {
        int spawnX = kingdom.centerX;
        int spawnZ = kingdom.centerZ + 1;
        int spawnY = findSafeStandingY(level, spawnX, kingdom.centerY, spawnZ);
        return new BlockPos(spawnX, spawnY, spawnZ);
    }

    private static BlockPos getGuardLeaderPos(ServerLevel level, KingdomData.Kingdom kingdom) {
        BlockPos barracksPos = kingdom.getBarracksPos();
        int startWest = switch (kingdom.getStructureLevelByName("quartel")) {
            case 1 -> 8;
            case 2 -> 10;
            default -> 12;
        };
        int groundY = barracksPos.getY() + 1;
        int z = barracksPos.getZ();

        for (int offset = startWest; offset <= startWest + 8; offset++) {
            int x = barracksPos.getX() - offset;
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

        return new BlockPos(barracksPos.getX() - startWest, groundY, z);
    }

    private static BlockPos getMineMasterPos(ServerLevel level, KingdomData.Kingdom kingdom) {
        BlockPos minePos = kingdom.getMinePos();
        int startEast = switch (kingdom.getStructureLevelByName("mina")) {
            case 1 -> 8;
            case 2 -> 11;
            default -> 13;
        };
        int groundY = minePos.getY() + 1;
        int z = minePos.getZ() + 3;

        for (int offset = startEast; offset <= startEast + 8; offset++) {
            int x = minePos.getX() + offset;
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

        return new BlockPos(minePos.getX() + startEast, groundY, z);
    }

    private static BlockPos getFarmMasterPos(ServerLevel level, KingdomData.Kingdom kingdom) {
        BlockPos farmPos = kingdom.getFarmPos();
        int startSouth = switch (kingdom.getStructureLevelByName("fazenda")) {
            case 1 -> 8;
            case 2 -> 10;
            default -> 12;
        };
        int groundY = farmPos.getY() + 1;
        int x = farmPos.getX() - 3;

        for (int offset = startSouth; offset <= startSouth + 8; offset++) {
            int z = farmPos.getZ() + offset;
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

        return new BlockPos(x, groundY, farmPos.getZ() + startSouth);
    }

    private static BlockPos getCarpenterMasterPos(ServerLevel level, KingdomData.Kingdom kingdom) {
        BlockPos carpPos = kingdom.getCarpenterPos();
        int startNorth = switch (kingdom.getStructureLevelByName("carpintaria")) {
            case 1 -> 8;
            case 2 -> 10;
            default -> 12;
        };
        int groundY = carpPos.getY() + 1;
        int x = carpPos.getX() + 3;

        for (int offset = startNorth; offset <= startNorth + 8; offset++) {
            int z = carpPos.getZ() - offset;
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

        return new BlockPos(x, groundY, carpPos.getZ() - startNorth);
    }

    private static BlockPos findSafeMineInteriorPos(ServerLevel level, KingdomData.Kingdom kingdom, int salt) {
        return findSafeMineInteriorPos(level, kingdom.getMinePos(), salt);
    }

    private static BlockPos findSafeMineInteriorPos(ServerLevel level, BlockPos minePos, int salt) {
        int minY = Math.max(level.getMinY() + 2, minePos.getY() - 20);
        int maxY = minePos.getY() + 1;

        List<BlockPos> candidates = new java.util.ArrayList<>();
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                int x = minePos.getX() + dx;
                int z = minePos.getZ() + dz;
                level.getChunk(x >> 4, z >> 4);

                for (int y = maxY; y >= minY; y--) {
                    BlockPos feet = new BlockPos(x, y, z);
                    BlockPos head = feet.above();
                    BlockPos floor = feet.below();

                    var floorState = level.getBlockState(floor);
                    var feetState = level.getBlockState(feet);
                    var headState = level.getBlockState(head);

                    boolean validFloor = !floorState.getCollisionShape(level, floor).isEmpty()
                            && floorState.getFluidState().isEmpty();
                    boolean feetFree = feetState.getCollisionShape(level, feet).isEmpty()
                            && feetState.getFluidState().isEmpty();
                    boolean headFree = headState.getCollisionShape(level, head).isEmpty()
                            && headState.getFluidState().isEmpty();

                    if (!validFloor || !feetFree || !headFree) continue;

                    boolean hasCeiling = false;
                    for (int cy = y + 2; cy <= minePos.getY() + 8; cy++) {
                        BlockPos ceilPos = new BlockPos(x, cy, z);
                        if (!level.getBlockState(ceilPos).getCollisionShape(level, ceilPos).isEmpty()) {
                            hasCeiling = true;
                            break;
                        }
                    }
                    if (hasCeiling) {
                        candidates.add(feet);
                    }
                }
            }
        }

        if (!candidates.isEmpty()) {
            return candidates.get(Math.floorMod(salt, candidates.size()));
        }

        return new BlockPos(minePos.getX(), minePos.getY() + 1, minePos.getZ());
    }

    public static boolean areAllKingdomChunksLoaded(ServerLevel level, KingdomData.Kingdom kingdom) {
        int minCx = kingdom.getMinX() >> 4;
        int maxCx = kingdom.getMaxX() >> 4;
        int minCz = kingdom.getMinZ() >> 4;
        int maxCz = kingdom.getMaxZ() >> 4;
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                if (!level.hasChunk(cx, cz)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static AABB getKingdomEntitySearchBox(KingdomData.Kingdom kingdom) {
        return new AABB(
                kingdom.getMinX() - 64, kingdom.centerY - 30, kingdom.getMinZ() - 64,
                kingdom.getMaxX() + 64, kingdom.centerY + 80, kingdom.getMaxZ() + 64
        );
    }

    public static boolean reconcileLiveNpcCounts(ServerLevel level, KingdomData.Kingdom kingdom) {
        if (!areAllKingdomChunksLoaded(level, kingdom)) {
            return false;
        }

        AABB searchBox = getKingdomEntitySearchBox(kingdom);

        int liveGuards = 0;
        int liveMiners = 0;
        int liveFarmers = 0;
        int liveLumberjacks = 0;
        int liveBuilders = 0;
        int liveClerics = 0;
        int liveMages = 0;
        int liveExtraMasters = 0;

        for (Entity e : level.getEntities((Entity) null, searchBox, ent ->
                ent.isAlive() && kingdom.ownerUuid.equals(ent.getPersistentData().getString(TAG_OWNER).orElse("")))) {
            if (e.getPersistentData().getBoolean(TAG_EXTRA_MASTER).orElse(false)) {
                liveExtraMasters++;
                continue;
            }
            String role = e.getPersistentData().getString(TAG_ROLE).orElse("");
            switch (role) {
                case ROLE_GUARD_UNIT -> liveGuards++;
                case ROLE_MINER_UNIT -> liveMiners++;
                case ROLE_FARMER_UNIT -> liveFarmers++;
                case ROLE_LUMBERJACK_UNIT -> liveLumberjacks++;
                case ROLE_BUILDER_UNIT -> liveBuilders++;
                case ROLE_CLERIC_UNIT -> liveClerics++;
                case ROLE_MAGE_UNIT -> liveMages++;
            }
        }

        boolean changed = false;
        if (liveGuards < kingdom.guardsCount) {
            kingdom.guardsCount = liveGuards;
            changed = true;
        }
        if (liveMiners < kingdom.minersCount) {
            kingdom.minersCount = liveMiners;
            changed = true;
        }
        if (liveFarmers < kingdom.farmersCount) {
            kingdom.farmersCount = liveFarmers;
            changed = true;
        }
        if (liveLumberjacks < kingdom.lumberjacksCount) {
            kingdom.lumberjacksCount = liveLumberjacks;
            changed = true;
        }
        int clampedBuilders = Math.min(1, liveBuilders);
        if (kingdom.buildersCount != clampedBuilders) {
            kingdom.buildersCount = clampedBuilders;
            changed = true;
        }
        if (liveClerics < kingdom.clericsCount) {
            kingdom.clericsCount = liveClerics;
            changed = true;
        }
        if (liveMages < kingdom.magesCount) {
            kingdom.magesCount = liveMages;
            changed = true;
        }
        if (kingdom.extraMastersCount != liveExtraMasters) {
            kingdom.extraMastersCount = liveExtraMasters;
            changed = true;
        }
        return changed;
    }

    public static void syncKingdomNpcs(ServerLevel level, KingdomData.Kingdom kingdom) {
        if (!areAllKingdomChunksLoaded(level, kingdom)) {
            return;
        }

        AABB searchBox = getKingdomEntitySearchBox(kingdom);
        List<Entity> existing = level.getEntities((Entity) null, searchBox,
                e -> kingdom.ownerUuid.equals(e.getPersistentData().getString(TAG_OWNER).orElse("")));

        boolean hasKing = false;
        boolean hasGuardLeader = false;
        boolean hasMineMaster = false;
        boolean hasFarmMaster = false;
        boolean hasCarpenterMaster = false;
        boolean hasClericMaster = false;
        boolean hasMageMaster = false;
        boolean hasBuilder = false;
        boolean hasHero = false;
        int currentGuards = 0;
        int currentMiners = 0;
        int currentFarmers = 0;
        int currentLumberjacks = 0;
        int currentClerics = 0;
        int currentMages = 0;

        BlockPos kingPos = findSafeKingPos(level, kingdom);
        double kingExactY = getExactStandingY(level, kingPos);
        BlockPos guardLeaderPos = getGuardLeaderPos(level, kingdom);
        int guardLeaderY = guardLeaderPos.getY();
        BlockPos mineMasterPos = getMineMasterPos(level, kingdom);
        int mineMasterY = mineMasterPos.getY();
        BlockPos farmMasterPos = getFarmMasterPos(level, kingdom);
        int farmMasterY = farmMasterPos.getY();
        BlockPos carpenterMasterPos = getCarpenterMasterPos(level, kingdom);
        int carpenterMasterY = carpenterMasterPos.getY();
        BlockPos churchPos = kingdom.getChurchPos();
        int churchY = findSafeStandingY(level, churchPos.getX(), churchPos.getY(), churchPos.getZ());
        BlockPos mageTowerPos = kingdom.getMageTowerPos();
        int mageTowerY = findSafeStandingY(level, mageTowerPos.getX(), mageTowerPos.getY(), mageTowerPos.getZ());

        for (Entity e : existing) {
            if (!e.isAlive()) continue;

            String preRole = e.getPersistentData().getString(TAG_ROLE).orElse("");
            if (ROLE_GUARD_LEADER.equals(preRole) || ROLE_MINE_MASTER.equals(preRole)
                    || ROLE_FARM_MASTER.equals(preRole) || ROLE_CARPENTER_MASTER.equals(preRole)
                    || ROLE_CLERIC_MASTER.equals(preRole) || ROLE_MAGE_MASTER.equals(preRole)) {
                e.getPersistentData().putBoolean(TAG_PROTECTED, false);
            }
            if (e instanceof LivingEntity living && living.getPersistentData().getBoolean(TAG_PROTECTED).orElse(false)) {
                living.setHealth(living.getMaxHealth());
            }

            if (e.getPersistentData().getBoolean(TAG_EXTRA_MASTER).orElse(false)) {
                if (!(e instanceof KingdomNpcEntity)) {
                    String extraRole = e.getPersistentData().getString(TAG_ROLE).orElse("");
                    String extraName = e.hasCustomName() ? e.getCustomName().getString() : "§6§lMestre";
                    BlockPos extraPos = e.blockPosition();
                    float extraYaw = e.getYRot();
                    e.discard();
                    spawnExtraMasterEntity(level, kingdom, extraRole, extraName, extraPos, extraYaw);
                }
                continue;
            }

            String role = e.getPersistentData().getString(TAG_ROLE).orElse("");
            switch (role) {
                case ROLE_KING -> {
                    if (hasKing || !(e instanceof KingdomNpcEntity)) {
                        e.discard();
                        continue;
                    }
                    hasKing = true;
                    e.teleportTo(kingPos.getX() + 0.5, kingExactY, kingPos.getZ() + 0.5);
                    applyNpcFacing(e, 0.0f);
                    if (e instanceof Mob kingMob) {
                        DeityPowerManager.applyUnitDeityBonuses(level, kingdom, kingMob, ROLE_KING);
                    }
                }
                case ROLE_GUARD_LEADER -> {
                    if (hasGuardLeader || !(e instanceof KingdomNpcEntity)) {
                        e.discard();
                        continue;
                    }
                    hasGuardLeader = true;
                    e.teleportTo(guardLeaderPos.getX() + 0.5, guardLeaderY, guardLeaderPos.getZ() + 0.5);
                    applyNpcFacing(e, 90.0f);
                }
                case ROLE_MINE_MASTER -> {
                    if (hasMineMaster || !(e instanceof KingdomNpcEntity)) {
                        e.discard();
                        continue;
                    }
                    hasMineMaster = true;
                    e.teleportTo(mineMasterPos.getX() + 0.5, mineMasterY, mineMasterPos.getZ() + 0.5);
                    applyNpcFacing(e, -90.0f);
                }
                case ROLE_FARM_MASTER -> {
                    if (hasFarmMaster || !(e instanceof KingdomNpcEntity)) {
                        e.discard();
                        continue;
                    }
                    hasFarmMaster = true;
                    e.teleportTo(farmMasterPos.getX() + 0.5, farmMasterY, farmMasterPos.getZ() + 0.5);
                    applyNpcFacing(e, 0.0f);
                }
                case ROLE_CARPENTER_MASTER -> {
                    if (hasCarpenterMaster || !(e instanceof KingdomNpcEntity)) {
                        e.discard();
                        continue;
                    }
                    hasCarpenterMaster = true;
                    e.teleportTo(carpenterMasterPos.getX() + 0.5, carpenterMasterY, carpenterMasterPos.getZ() + 0.5);
                    applyNpcFacing(e, 180.0f);
                }
                case ROLE_CLERIC_MASTER -> {
                    if (!kingdom.hasChurch || hasClericMaster || !(e instanceof KingdomNpcEntity)) {
                        e.discard();
                        continue;
                    }
                    hasClericMaster = true;
                    e.teleportTo(churchPos.getX() + 0.5, churchY, churchPos.getZ() + 0.5);
                    applyNpcFacing(e, 0.0f);
                }
                case ROLE_MAGE_MASTER -> {
                    if (!kingdom.hasMageTower || hasMageMaster || !(e instanceof KingdomNpcEntity)) {
                        e.discard();
                        continue;
                    }
                    hasMageMaster = true;
                    e.teleportTo(mageTowerPos.getX() + 0.5, mageTowerY, mageTowerPos.getZ() + 0.5);
                    applyNpcFacing(e, 0.0f);
                }
                case ROLE_BUILDER_UNIT -> {
                    if (hasBuilder) {
                        e.discard();
                        continue;
                    }
                    if (e instanceof Mob builderMob) {
                        var spd = builderMob.getAttribute(Attributes.MOVEMENT_SPEED);
                        if (spd != null && spd.getBaseValue() > 0.32) {
                            spd.setBaseValue(0.30);
                        }
                    }
                    hasBuilder = true;
                }
                case ROLE_HERO_UNIT -> {
                    if (hasHero) {
                        e.discard();
                        continue;
                    }
                    hasHero = true;
                    if (e.getY() > kingdom.centerY + 5
                            && Math.abs(e.getBlockX() - kingdom.centerX) <= 16
                            && Math.abs(e.getBlockZ() - kingdom.centerZ) <= 16) {
                        BlockPos groundPos = findSafeCastleGroundPos(level, kingdom, kingdom.centerX + 2, kingdom.centerZ + 2, 0);
                        e.teleportTo(groundPos.getX() + 0.5, groundPos.getY(), groundPos.getZ() + 0.5);
                    }
                    if (e instanceof Mob heroMob) {
                        DeityPowerManager.configureHeroForEra(level, kingdom, heroMob);
                    }
                }
                case ROLE_GUARD_UNIT -> {
                    if (currentGuards >= kingdom.guardsCount) {
                        e.discard();
                        continue;
                    }
                    if (e.getY() > kingdom.centerY + 5
                            && Math.abs(e.getBlockX() - kingdom.centerX) <= 16
                            && Math.abs(e.getBlockZ() - kingdom.centerZ) <= 16) {
                        BlockPos groundPos = findSafeCastleGroundPos(level, kingdom, kingdom.centerX, kingdom.centerZ + 4, currentGuards + 1);
                        e.teleportTo(groundPos.getX() + 0.5, groundPos.getY(), groundPos.getZ() + 0.5);
                    }
                    if (e instanceof Mob guardMob) {
                        DeityPowerManager.applyUnitDeityBonuses(level, kingdom, guardMob, ROLE_GUARD_UNIT);
                    }
                    currentGuards++;
                }
                case ROLE_MINER_UNIT -> {
                    if (currentMiners >= kingdom.minersCount) {
                        e.discard();
                        continue;
                    }
                    e.getPersistentData().putBoolean(TAG_PROTECTED, false);
                    BlockPos minerHome = getNpcHomePos(e, kingdom.getMinePos());
                    if (e.getY() >= minerHome.getY()) {
                        BlockPos insidePos = findSafeMineInteriorPos(level, minerHome, currentMiners);
                        e.teleportTo(insidePos.getX() + 0.5, insidePos.getY(), insidePos.getZ() + 0.5);
                    }
                    currentMiners++;
                }
                case ROLE_FARMER_UNIT -> {
                    if (currentFarmers >= kingdom.farmersCount) {
                        e.discard();
                        continue;
                    }
                    e.getPersistentData().putBoolean(TAG_PROTECTED, false);
                    currentFarmers++;
                }
                case ROLE_LUMBERJACK_UNIT -> {
                    if (currentLumberjacks >= kingdom.lumberjacksCount) {
                        e.discard();
                        continue;
                    }
                    e.getPersistentData().putBoolean(TAG_PROTECTED, false);
                    currentLumberjacks++;
                }
                case ROLE_CLERIC_UNIT -> {
                    if (currentClerics >= kingdom.clericsCount) {
                        e.discard();
                        continue;
                    }
                    if (!(e instanceof KingdomNpcEntity)) {
                        int lv = e.getPersistentData().getInt(TAG_LEVEL).orElse(1);
                        BlockPos oldPos = e.blockPosition();
                        e.discard();
                        spawnLeveledClericAt(level, kingdom, lv, oldPos);
                    } else {
                        e.getPersistentData().putBoolean(TAG_PROTECTED, false);
                    }
                    currentClerics++;
                }
                case ROLE_MAGE_UNIT -> {
                    if (currentMages >= kingdom.magesCount) {
                        e.discard();
                        continue;
                    }
                    currentMages++;
                }
                case ROLE_WORKER_UNIT -> {
                    e.getPersistentData().putBoolean(TAG_PROTECTED, false);
                    String customName = e.hasCustomName() ? e.getCustomName().getString() : "";
                    if (customName.contains("Mineiro")) {
                        if (currentMiners >= kingdom.minersCount) {
                            e.discard();
                            continue;
                        }
                        e.getPersistentData().putString(TAG_ROLE, ROLE_MINER_UNIT);
                        if (e.getY() >= kingdom.getMinePos().getY()) {
                            BlockPos insidePos = findSafeMineInteriorPos(level, kingdom, currentMiners);
                            e.teleportTo(insidePos.getX() + 0.5, insidePos.getY(), insidePos.getZ() + 0.5);
                        }
                        currentMiners++;
                    } else {
                        if (currentFarmers >= kingdom.farmersCount) {
                            e.discard();
                            continue;
                        }
                        e.getPersistentData().putString(TAG_ROLE, ROLE_FARMER_UNIT);
                        currentFarmers++;
                    }
                }
            }
        }

        if (!hasKing) {
            spawnStationaryNpc(level, kingdom, ROLE_KING, "§6§lRei de " + kingdom.ownerName,
                    kingPos.getX() + 0.5, kingExactY, kingPos.getZ() + 0.5, false, 0.0f);
        }

        if (!hasGuardLeader) {
            spawnStationaryNpc(level, kingdom, ROLE_GUARD_LEADER, "§c§lLíder da Guarda",
                    guardLeaderPos.getX() + 0.5, guardLeaderY, guardLeaderPos.getZ() + 0.5, false, 90.0f);
        }

        if (!hasMineMaster) {
            spawnStationaryNpc(level, kingdom, ROLE_MINE_MASTER, "§b§lMestre da Mina",
                    mineMasterPos.getX() + 0.5, mineMasterY, mineMasterPos.getZ() + 0.5, false, -90.0f);
        }

        if (!hasFarmMaster) {
            spawnStationaryNpc(level, kingdom, ROLE_FARM_MASTER, "§a§lMestre da Fazenda",
                    farmMasterPos.getX() + 0.5, farmMasterY, farmMasterPos.getZ() + 0.5, false, 0.0f);
        }

        if (!hasCarpenterMaster) {
            spawnStationaryNpc(level, kingdom, ROLE_CARPENTER_MASTER, "§6§lMestre Carpinteiro",
                    carpenterMasterPos.getX() + 0.5, carpenterMasterY, carpenterMasterPos.getZ() + 0.5, false, 180.0f);
        }

        if (kingdom.hasChurch && !hasClericMaster) {
            spawnStationaryNpc(level, kingdom, ROLE_CLERIC_MASTER, "§d§lMestre Clérigo",
                    churchPos.getX() + 0.5, churchY, churchPos.getZ() + 0.5, false, 0.0f);
        }

        if (kingdom.hasMageTower && !hasMageMaster) {
            spawnStationaryNpc(level, kingdom, ROLE_MAGE_MASTER, "§b§lMago Mestre",
                    mageTowerPos.getX() + 0.5, mageTowerY, mageTowerPos.getZ() + 0.5, false, 0.0f);
        }

        if (!hasBuilder) {
            spawnBuilderUnit(level, kingdom);
        }

        if (!hasHero && !DeityPowerManager.isHeroRespawning(level, kingdom)) {
            spawnDeityHero(level, kingdom);
        }

        for (int i = currentGuards; i < kingdom.guardsCount; i++) {
            spawnGuardUnit(level, kingdom, i);
        }

        for (int i = currentMiners; i < kingdom.minersCount; i++) {
            spawnLeveledWorker(level, kingdom, "MINER", 1);
        }

        for (int i = currentFarmers; i < kingdom.farmersCount; i++) {
            spawnLeveledWorker(level, kingdom, "FARMER", 1);
        }

        for (int i = currentLumberjacks; i < kingdom.lumberjacksCount; i++) {
            spawnLeveledWorker(level, kingdom, "LUMBERJACK", 1);
        }

        for (int i = currentClerics; i < kingdom.clericsCount; i++) {
            spawnLeveledCleric(level, kingdom, 1);
        }

        for (int i = currentMages; i < kingdom.magesCount; i++) {
            spawnLeveledMage(level, kingdom, "MAGE_FIRE", 1);
        }
    }

    public static void setUnitCount(ServerLevel overworld, ServerPlayer player, KingdomData.Kingdom kingdom,
                                    String tipo, int targetCount) {
        int clamped = Math.max(0, Math.min(50, targetCount));
        String role = switch (tipo.toLowerCase()) {
            case "guarda" -> {
                kingdom.guardsCount = clamped;
                yield ROLE_GUARD_UNIT;
            }
            case "mineiro" -> {
                kingdom.minersCount = clamped;
                yield ROLE_MINER_UNIT;
            }
            case "fazendeiro" -> {
                kingdom.farmersCount = clamped;
                yield ROLE_FARMER_UNIT;
            }
            case "madeireiro" -> {
                kingdom.lumberjacksCount = clamped;
                yield ROLE_LUMBERJACK_UNIT;
            }
            case "clerigo" -> {
                kingdom.clericsCount = clamped;
                yield ROLE_CLERIC_UNIT;
            }
            case "mago" -> {
                kingdom.magesCount = clamped;
                yield ROLE_MAGE_UNIT;
            }
            default -> "";
        };

        if (role.isEmpty()) {
            player.sendSystemMessage(Component.literal("§cUse: /reino definir <guarda|mineiro|fazendeiro|madeireiro|clerigo|mago> <qtd>"));
            return;
        }

        AABB searchBox = getKingdomEntitySearchBox(kingdom);
        List<Entity> units = new java.util.ArrayList<>(overworld.getEntities((Entity) null, searchBox, ent ->
                ent.isAlive()
                        && kingdom.ownerUuid.equals(ent.getPersistentData().getString(TAG_OWNER).orElse(""))
                        && role.equals(ent.getPersistentData().getString(TAG_ROLE).orElse(""))));
        units.sort((a, b) -> Integer.compare(
                b.getPersistentData().getInt(TAG_LEVEL).orElse(1),
                a.getPersistentData().getInt(TAG_LEVEL).orElse(1)
        ));
        for (int i = clamped; i < units.size(); i++) {
            units.get(i).discard();
        }

        syncKingdomNpcs(overworld, kingdom);
        KingdomManager manager = KingdomManager.get();
        if (manager != null) {
            manager.saveToDisk();
            manager.sendHudSnapshot(overworld, player, kingdom, false);
        }
        player.sendSystemMessage(Component.literal(
                "§a[OneKingdown] Quantidade de §e" + tipo + "§a ajustada para §f" + clamped + "§a."
        ));
    }

    public static void spawnExtraStructureMaster(ServerLevel level, KingdomData.Kingdom kingdom,
                                                 String role, String name, BlockPos pos, float facingYaw) {
        if (spawnExtraMasterEntity(level, kingdom, role, name, pos, facingYaw)) {
            kingdom.extraMastersCount++;
        }
    }

    private static boolean spawnExtraMasterEntity(ServerLevel level, KingdomData.Kingdom kingdom,
                                                  String role, String name, BlockPos pos, float facingYaw) {
        Mob npc = createCustomNpcForRole(level, role);
        if (npc == null) return false;

        int safeY = findSafeStandingY(level, pos.getX(), pos.getY(), pos.getZ());
        npc.setPos(pos.getX() + 0.5, safeY, pos.getZ() + 0.5);
        applyNpcFacing(npc, facingYaw);
        npc.setCustomName(Component.literal(name));
        npc.setCustomNameVisible(true);
        npc.setNoAi(true);
        npc.setPersistenceRequired();

        CompoundTag tag = npc.getPersistentData();
        tag.putString(TAG_ROLE, role);
        tag.putString(TAG_OWNER, kingdom.ownerUuid);
        tag.putBoolean(TAG_PROTECTED, false);
        tag.putBoolean(TAG_EXTRA_MASTER, true);

        level.addFreshEntity(npc);
        return true;
    }

    public static Mob getOrSpawnBuilder(ServerLevel level, KingdomData.Kingdom kingdom) {
        AABB searchBox = getKingdomEntitySearchBox(kingdom);
        List<Entity> found = level.getEntities((Entity) null, searchBox, e ->
                e instanceof Mob && e.isAlive()
                        && kingdom.ownerUuid.equals(e.getPersistentData().getString(TAG_OWNER).orElse(""))
                        && ROLE_BUILDER_UNIT.equals(e.getPersistentData().getString(TAG_ROLE).orElse("")));

        if (!found.isEmpty()) {
            return (Mob) found.get(0);
        }
        return spawnBuilderUnit(level, kingdom);
    }

    private static Mob spawnBuilderUnit(ServerLevel level, KingdomData.Kingdom kingdom) {
        Mob builder = createMob(level, "villager");
        if (builder == null) return null;

        BlockPos carpFront = getCarpenterMasterPos(level, kingdom);
        int bx = carpFront.getX() - 2;
        int bz = carpFront.getZ();
        int by = findSafeStandingY(level, bx, kingdom.getCarpenterPos().getY(), bz);

        builder.setPos(bx + 0.5, by, bz + 0.5);
        builder.setCustomName(Component.literal("§6§lConstrutor Real"));
        builder.setCustomNameVisible(true);
        builder.setPersistenceRequired();
        var spdAttr = builder.getAttribute(Attributes.MOVEMENT_SPEED);
        if (spdAttr != null) {
            spdAttr.setBaseValue(0.30);
        }
        builder.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_PICKAXE));

        CompoundTag tag = builder.getPersistentData();
        tag.putString(TAG_ROLE, ROLE_BUILDER_UNIT);
        tag.putString(TAG_OWNER, kingdom.ownerUuid);
        tag.putBoolean(TAG_PROTECTED, true);

        level.addFreshEntity(builder);
        return builder;
    }

    private static void spawnStationaryNpc(ServerLevel level, KingdomData.Kingdom kingdom,
                                           String role, String name, double x, double y, double z,
                                           boolean protectedNpc, float facingYaw) {
        Mob npc = createCustomNpcForRole(level, role);
        if (npc == null) return;

        npc.setPos(x, y, z);
        applyNpcFacing(npc, facingYaw);
        npc.setCustomName(Component.literal(name));
        npc.setCustomNameVisible(true);
        npc.setNoAi(true);
        npc.setPersistenceRequired();

        CompoundTag tag = npc.getPersistentData();
        tag.putString(TAG_ROLE, role);
        tag.putString(TAG_OWNER, kingdom.ownerUuid);
        tag.putBoolean(TAG_PROTECTED, protectedNpc);

        if (ROLE_KING.equals(role)) {
            DeityPowerManager.applyUnitDeityBonuses(level, kingdom, npc, ROLE_KING);
        }

        level.addFreshEntity(npc);
    }

    private static void spawnGuardUnit(ServerLevel level, KingdomData.Kingdom kingdom, int index) {
        Mob guard = ModEntities.KINGDOM_GUARD.get().create(level, EntitySpawnReason.COMMAND);
        if (guard == null) return;

        int offsetX = ((index % 4) - 2) * 2 + 1;
        int offsetZ = 4 + (index / 4) * 2;
        int gx = kingdom.centerX + offsetX;
        int gz = kingdom.centerZ + offsetZ;
        BlockPos spawnPos = findSafeCastleGroundPos(level, kingdom, gx, gz, index + 1);
        guard.setPos(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5);
        guard.setPersistenceRequired();
        equipUnitByLevel(guard, "WARRIOR", 1);

        CompoundTag tag = guard.getPersistentData();
        tag.putString(TAG_ROLE, ROLE_GUARD_UNIT);
        tag.putString(TAG_OWNER, kingdom.ownerUuid);
        tag.putInt(TAG_LEVEL, 1);
        tag.putString(TAG_BASE_NAME, "§9Guarda Real");
        setGuardStatus(guard, STATUS_IDLE);

        DeityPowerManager.applyUnitDeityBonuses(level, kingdom, guard, ROLE_GUARD_UNIT);

        level.addFreshEntity(guard);
    }

    public static Mob findLiveHero(ServerLevel level, KingdomData.Kingdom kingdom) {
        AABB searchBox = new AABB(
                kingdom.getMinX() - 128, kingdom.centerY - 40, kingdom.getMinZ() - 128,
                kingdom.getMaxX() + 128, kingdom.centerY + 80, kingdom.getMaxZ() + 128
        );
        List<Entity> found = level.getEntities((Entity) null, searchBox, e ->
                e instanceof Mob && e.isAlive()
                        && kingdom.ownerUuid.equals(e.getPersistentData().getString(TAG_OWNER).orElse(""))
                        && ROLE_HERO_UNIT.equals(e.getPersistentData().getString(TAG_ROLE).orElse("")));
        return found.isEmpty() ? null : (Mob) found.get(0);
    }

    public static Mob spawnDeityHero(ServerLevel level, KingdomData.Kingdom kingdom) {
        Mob existing = findLiveHero(level, kingdom);
        if (existing != null) {
            DeityPowerManager.configureHeroForEra(level, kingdom, existing);
            return existing;
        }

        KingdomDeity deity = kingdom.getDeity();
        Mob hero = ModEntities.getHeroTypeForDeity(deity).create(level, EntitySpawnReason.COMMAND);
        if (hero == null) return null;

        BlockPos spawnPos = findSafeCastleGroundPos(level, kingdom, kingdom.centerX + 2, kingdom.centerZ + 2, 0);
        hero.setPos(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5);
        hero.setPersistenceRequired();

        CompoundTag tag = hero.getPersistentData();
        tag.putString(TAG_ROLE, ROLE_HERO_UNIT);
        tag.putString(TAG_OWNER, kingdom.ownerUuid);
        tag.putString(TAG_STATUS, STATUS_IDLE);

        DeityPowerManager.configureHeroForEra(level, kingdom, hero);
        level.addFreshEntity(hero);
        return hero;
    }

    public static boolean handleNpcInteract(ServerLevel overworld, ServerPlayer player, Entity target) {
        String role = target.getPersistentData().getString(TAG_ROLE).orElse("");
        if (role.isEmpty()) return false;

        String ownerUuid = target.getPersistentData().getString(TAG_OWNER).orElse("");
        if (!ownerUuid.equals(player.getUUID().toString())) {
            player.sendSystemMessage(Component.literal("§c[OneKingdown] Este NPC responde apenas ao General do proprio reino!"));
            return true;
        }

        KingdomManager manager = KingdomManager.get();
        Optional<KingdomData.Kingdom> kingdomOpt = manager.getKingdomByPlayer(player.getUUID());
        if (kingdomOpt.isEmpty()) return true;
        KingdomData.Kingdom kingdom = kingdomOpt.get();

        faceEntityToward(target, player);
        LAST_INTERACTED_NPC_POS.put(player.getUUID(), target.blockPosition());
        LAST_INTERACTED_NPC_IS_EXTRA.put(player.getUUID(),
                target.getPersistentData().getBoolean(TAG_EXTRA_MASTER).orElse(false));

        ItemStack held = player.getMainHandItem();

        switch (role) {
            case ROLE_KING -> {
                if (held.is(Items.GOLD_INGOT) || held.is(Items.IRON_INGOT) || held.is(Items.EMERALD)) {
                    int xpGain = held.is(Items.EMERALD) ? 50 : (held.is(Items.GOLD_INGOT) ? 30 : 15);
                    held.shrink(1);
                    manager.addXpAndCheckUpgrade(overworld, player, xpGain);
                } else {
                    KingdomDeity deity = kingdom.getDeity();
                    PacketDistributor.sendToPlayer(player, KingDialoguePayload.of(
                            KingDialoguePose.NORMAL,
                            "Conselho Real — " + deity.displayName,
                            "General " + player.getName().getString()
                                    + ", estamos no Nível " + kingdom.level
                                    + " (Era " + kingdom.currentTier + ") sob a bênção de " + deity.displayName
                                    + ". Entregue-me Ouro, Ferro ou Esmeraldas para evoluir o reino!",
                            110
                    ));
                }
            }
            case ROLE_HERO_UNIT -> DeityPowerManager.sendHeroStatus(overworld, player, kingdom, false);
            case ROLE_BUILDER_UNIT -> openRecruiterGui(overworld, player, kingdom, "BUILDER");
            case ROLE_GUARD_LEADER -> openRecruiterGui(overworld, player, kingdom, "GUARD");
            case ROLE_MINE_MASTER -> openRecruiterGui(overworld, player, kingdom, "MINE");
            case ROLE_FARM_MASTER -> openRecruiterGui(overworld, player, kingdom, "FARM");
            case ROLE_CARPENTER_MASTER -> openRecruiterGui(overworld, player, kingdom, "CARPENTER");
            case ROLE_CLERIC_MASTER -> openRecruiterGui(overworld, player, kingdom, "CLERIC");
            case ROLE_MAGE_MASTER -> openRecruiterGui(overworld, player, kingdom, "MAGE");
        }
        return true;
    }

    // ==================== COBRANCA HIBRIDA (INVENTARIO + BAUS DO REINO) ====================

    public static int countHybridWood(ServerLevel overworld, ServerPlayer player, KingdomData.Kingdom kingdom) {
        return countInInventory(player, KingdomNpcManager::isWoodItem)
                + countInKingdomChests(overworld, kingdom, KingdomNpcManager::isWoodItem);
    }

    public static int countHybridOres(ServerLevel overworld, ServerPlayer player, KingdomData.Kingdom kingdom) {
        return countInInventory(player, KingdomNpcManager::isOreOrMetal)
                + countInKingdomChests(overworld, kingdom, KingdomNpcManager::isOreOrMetal);
    }

    public static int countHybridStone(ServerLevel overworld, ServerPlayer player, KingdomData.Kingdom kingdom) {
        return countInInventory(player, KingdomNpcManager::isStoneItem)
                + countInKingdomChests(overworld, kingdom, KingdomNpcManager::isStoneItem);
    }

    public static int countHybridGold(ServerLevel overworld, ServerPlayer player, KingdomData.Kingdom kingdom) {
        return countInInventory(player, KingdomNpcManager::isGoldItem)
                + countInKingdomChests(overworld, kingdom, KingdomNpcManager::isGoldItem);
    }

    public static boolean consumeHybridResources(ServerLevel overworld, ServerPlayer player, KingdomData.Kingdom kingdom,
                                                 int woodCost, int stoneCost, int goldCost) {
        if (countHybridWood(overworld, player, kingdom) < woodCost
                || countHybridStone(overworld, player, kingdom) < stoneCost
                || countHybridGold(overworld, player, kingdom) < goldCost) {
            return false;
        }
        if (woodCost > 0) {
            int rem = consumeFromInventory(player, woodCost, KingdomNpcManager::isWoodItem);
            if (rem > 0) consumeFromKingdomChests(overworld, kingdom, rem, KingdomNpcManager::isWoodItem);
        }
        if (stoneCost > 0) {
            int rem = consumeFromInventory(player, stoneCost, KingdomNpcManager::isStoneItem);
            if (rem > 0) consumeFromKingdomChests(overworld, kingdom, rem, KingdomNpcManager::isStoneItem);
        }
        if (goldCost > 0) {
            int rem = consumeFromInventory(player, goldCost, KingdomNpcManager::isGoldItem);
            if (rem > 0) consumeFromKingdomChests(overworld, kingdom, rem, KingdomNpcManager::isGoldItem);
        }
        return true;
    }

    private static boolean isGoldItem(Item item, String path) {
        return item == Items.GOLD_INGOT;
    }

    public static boolean consumeHybridResources(ServerLevel overworld, ServerPlayer player, KingdomData.Kingdom kingdom,
                                                 int woodCost, int oreCost) {
        if (countHybridWood(overworld, player, kingdom) < woodCost
                || countHybridOres(overworld, player, kingdom) < oreCost) {
            return false;
        }

        int remainingWood = consumeFromInventory(player, woodCost, KingdomNpcManager::isWoodItem);
        if (remainingWood > 0) {
            consumeFromKingdomChests(overworld, kingdom, remainingWood, KingdomNpcManager::isWoodItem);
        }

        int remainingOres = consumeFromInventory(player, oreCost, KingdomNpcManager::isOreOrMetal);
        if (remainingOres > 0) {
            consumeFromKingdomChests(overworld, kingdom, remainingOres, KingdomNpcManager::isOreOrMetal);
        }

        return true;
    }

    private static int countInInventory(ServerPlayer player, BiPredicate<Item, String> matcher) {
        int total = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.isEmpty()) continue;
            Item item = stack.getItem();
            String path = BuiltInRegistries.ITEM.getKey(item).getPath();
            if (matcher.test(item, path)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static int consumeFromInventory(ServerPlayer player, int amount, BiPredicate<Item, String> matcher) {
        int remaining = amount;
        for (int i = 0; i < player.getInventory().getContainerSize() && remaining > 0; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.isEmpty()) continue;
            Item item = stack.getItem();
            String path = BuiltInRegistries.ITEM.getKey(item).getPath();
            if (matcher.test(item, path)) {
                int take = Math.min(remaining, stack.getCount());
                stack.shrink(take);
                remaining -= take;
            }
        }
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
        return remaining;
    }

    private static int countInKingdomChests(ServerLevel overworld, KingdomData.Kingdom kingdom, BiPredicate<Item, String> matcher) {
        int total = 0;
        int minChunkX = kingdom.getMinX() >> 4;
        int maxChunkX = kingdom.getMaxX() >> 4;
        int minChunkZ = kingdom.getMinZ() >> 4;
        int maxChunkZ = kingdom.getMaxZ() >> 4;

        for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                if (!overworld.hasChunk(cx, cz)) continue;
                var chunk = overworld.getChunk(cx, cz);
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    BlockPos pos = be.getBlockPos();
                    if (!kingdom.contains(pos) || pos.getY() < kingdom.centerY - 2 || pos.getY() > kingdom.centerY + 30) {
                        continue;
                    }
                    if (be instanceof Container container) {
                        for (int i = 0; i < container.getContainerSize(); i++) {
                            ItemStack stack = container.getItem(i);
                            if (stack.isEmpty()) continue;
                            Item item = stack.getItem();
                            String path = BuiltInRegistries.ITEM.getKey(item).getPath();
                            if (matcher.test(item, path)) {
                                total += stack.getCount();
                            }
                        }
                    }
                }
            }
        }
        return total;
    }

    private static int consumeFromKingdomChests(ServerLevel overworld, KingdomData.Kingdom kingdom, int amount,
                                                BiPredicate<Item, String> matcher) {
        int remaining = amount;
        int minChunkX = kingdom.getMinX() >> 4;
        int maxChunkX = kingdom.getMaxX() >> 4;
        int minChunkZ = kingdom.getMinZ() >> 4;
        int maxChunkZ = kingdom.getMaxZ() >> 4;

        for (int cx = minChunkX; cx <= maxChunkX && remaining > 0; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ && remaining > 0; cz++) {
                if (!overworld.hasChunk(cx, cz)) continue;
                var chunk = overworld.getChunk(cx, cz);
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (remaining <= 0) break;
                    BlockPos pos = be.getBlockPos();
                    if (!kingdom.contains(pos) || pos.getY() < kingdom.centerY - 2 || pos.getY() > kingdom.centerY + 30) {
                        continue;
                    }
                    if (be instanceof Container container) {
                        boolean changed = false;
                        for (int i = 0; i < container.getContainerSize() && remaining > 0; i++) {
                            ItemStack stack = container.getItem(i);
                            if (stack.isEmpty()) continue;
                            Item item = stack.getItem();
                            String path = BuiltInRegistries.ITEM.getKey(item).getPath();
                            if (matcher.test(item, path)) {
                                int take = Math.min(remaining, stack.getCount());
                                stack.shrink(take);
                                remaining -= take;
                                changed = true;
                            }
                        }
                        if (changed) {
                            be.setChanged();
                        }
                    }
                }
            }
        }
        return remaining;
    }

    private static boolean isOreOrMetal(Item item, String path) {
        return item == Items.COAL || item == Items.CHARCOAL
                || item == Items.IRON_INGOT || item == Items.GOLD_INGOT || item == Items.COPPER_INGOT
                || item == Items.DIAMOND || item == Items.EMERALD || item == Items.REDSTONE || item == Items.LAPIS_LAZULI
                || path.contains("_ore") || path.startsWith("raw_") || path.endsWith("_ingot");
    }

    private static boolean isWoodItem(Item item, String path) {
        return item == Items.STICK
                || path.endsWith("_log") || path.endsWith("_wood")
                || path.endsWith("_planks") || path.endsWith("_stem");
    }

    private static boolean isStoneItem(Item item, String path) {
        return item == Items.COBBLESTONE || item == Items.STONE
                || item == Items.COBBLED_DEEPSLATE || item == Items.DEEPSLATE;
    }

    // ==================== RECRUTAMENTO E PRODUCAO ====================

    private static void openRecruiterGui(ServerLevel overworld, ServerPlayer player,
                                         KingdomData.Kingdom kingdom, String recruiterRole) {
        int ores = countItem(player, Items.IRON_INGOT);
        int wood = countInInventory(player, KingdomNpcManager::isWoodItem);
        int food = countItem(player, Items.BREAD);

        String keyword = switch (recruiterRole) {
            case "GUARD" -> "quartel";
            case "MINE" -> "mina";
            case "FARM" -> "fazenda";
            case "CARPENTER" -> "carpintaria";
            case "CLERIC" -> "igreja";
            default -> "";
        };

        BlockPos refPos = LAST_INTERACTED_NPC_POS.getOrDefault(player.getUUID(), player.blockPosition());
        KingdomData.OccupiedArea nearestArea = keyword.isEmpty() ? null : findNearestStructureByKeyword(kingdom, keyword, refPos);
        int structLevel = nearestArea != null ? Math.max(1, nearestArea.level)
                : (keyword.isEmpty() ? 1 : kingdom.getStructureLevelByName(keyword));
        BuildableStructure current = keyword.isEmpty() ? null : BuildableStructure.forCategoryAndLevel(recruiterRole, structLevel);
        BuildableStructure next = current != null ? current.getNextLevel() : null;

        boolean canUpgrade = next != null;
        String upgLabel = canUpgrade ? ("Nv." + next.structureLevel) : "";
        int upgWood = 0, upgStone = 0, upgGold = 0;
        if (canUpgrade) {
            double discount = kingdom.getDeity().getStructureCostMultiplier(Math.max(1, kingdom.currentTier), false);
            upgWood = next.getUpgradeWoodCost(current);
            upgStone = next.getUpgradeStoneCost(current);
            upgGold = next.getUpgradeGoldCost(current);
            if (upgWood > 0) upgWood = Math.max(1, (int) Math.round(upgWood * discount));
            if (upgStone > 0) upgStone = Math.max(1, (int) Math.round(upgStone * discount));
            if (upgGold > 0) upgGold = Math.max(1, (int) Math.round(upgGold * discount));
        }

        PacketDistributor.sendToPlayer(player, new OpenRecruiterPayload(
                recruiterRole, ores, wood, food, structLevel, canUpgrade, upgLabel, upgWood, upgStone, upgGold
        ));
    }

    private static int countAliveStructuresByKeyword(KingdomData.Kingdom kingdom, String keyword) {
        if (keyword == null || keyword.isEmpty()) return 0;
        int count = 0;
        for (KingdomData.OccupiedArea area : StructureHealthManager.getAllStructures(kingdom)) {
            if (area.destroyed || !matchesStructureKeyword(area.name, keyword)) continue;
            count++;
        }
        return count;
    }

    private static int countUnitsInStructure(ServerLevel level, KingdomData.Kingdom kingdom,
                                             String role, BlockPos targetCenter, BlockPos defaultCenter) {
        AABB box = getKingdomEntitySearchBox(kingdom);
        int count = 0;
        for (Entity e : level.getEntities((Entity) null, box, ent ->
                ent.isAlive()
                        && kingdom.ownerUuid.equals(ent.getPersistentData().getString(TAG_OWNER).orElse(""))
                        && role.equals(ent.getPersistentData().getString(TAG_ROLE).orElse("")))) {
            BlockPos home = getNpcHomePos(e, defaultCenter);
            if (home.distSqr(targetCenter) <= 36.0) { // mesma estrutura (tolerancia de 6 blocos)
                count++;
            }
        }
        return count;
    }

    private static boolean checkStructureUnitCapacity(ServerLevel level, ServerPlayer player, KingdomData.Kingdom kingdom,
                                                      String structureKeyword, String sectorTag, String role,
                                                      BlockPos targetCenter, BlockPos defaultCenter,
                                                      int globalCount, int perStructureCap) {
        int structureCount = countAliveStructuresByKeyword(kingdom, structureKeyword);
        int maxGlobal = structureCount * perStructureCap;
        if (globalCount >= maxGlobal) {
            player.sendSystemMessage(Component.literal(
                    "§c[" + sectorTag + "] Limite total atingido (" + globalCount + "/" + maxGlobal
                            + " — máx. " + perStructureCap + " por estrutura). Construa mais " + sectorTag + " para contratar mais!"
            ));
            return false;
        }

        if (targetCenter != null && role != null) {
            int inThisStructure = countUnitsInStructure(level, kingdom, role, targetCenter, defaultCenter);
            if (inThisStructure >= perStructureCap) {
                player.sendSystemMessage(Component.literal(
                        "§c[" + sectorTag + "] Esta estrutura já atingiu o limite (" + inThisStructure + "/" + perStructureCap
                                + ")! Contrate no Mestre de outra " + sectorTag + " ou construa uma nova."
                ));
                return false;
            }
        }
        return true;
    }

    private static boolean checkStructureRecruitLimit(ServerPlayer player, KingdomData.Kingdom kingdom,
                                                      String structureKeyword, String sectorTag, int requestedLevel) {
        if (player.isCreative()) return true;
        BlockPos refPos = LAST_INTERACTED_NPC_POS.getOrDefault(player.getUUID(), player.blockPosition());
        KingdomData.OccupiedArea nearestArea = findNearestStructureByKeyword(kingdom, structureKeyword, refPos);
        int structLevel = nearestArea != null ? Math.max(1, nearestArea.level)
                : kingdom.getStructureLevelByName(structureKeyword);
        int maxAllowed = KingdomData.Kingdom.getMaxRecruitLevelForStructure(structLevel);
        if (requestedLevel > maxAllowed) {
            player.sendSystemMessage(Component.literal(
                    "§c[" + sectorTag + "] Estrutura no Nv." + structLevel
                            + " libera unidades ate o §eNv." + maxAllowed
                            + "§c! Evolua a estrutura com o Mestre para liberar o Nv." + requestedLevel + "."
            ));
            return false;
        }
        return true;
    }

    private static boolean payLeveledUnitCost(ServerPlayer player, KingdomData.Kingdom kingdom, String sectorTag, int level) {
        if (player.isCreative()) return true;

        double mult = kingdom.getDeity().getRecruitCostMultiplier(kingdom.currentTier, sectorTag);

        return switch (level) {
            case 1 -> {
                int cost = Math.max(1, (int) Math.round(15 * mult));
                if (countInInventory(player, KingdomNpcManager::isWoodItem) < cost) {
                    player.sendSystemMessage(Component.literal("§c[" + sectorTag + "] Voce precisa de §f" + cost + " Madeiras§c no inventario!"));
                    yield false;
                }
                consumeFromInventory(player, cost, KingdomNpcManager::isWoodItem);
                yield true;
            }
            case 2 -> {
                int cost = Math.max(1, (int) Math.round(30 * mult));
                if (countInInventory(player, KingdomNpcManager::isStoneItem) < cost) {
                    player.sendSystemMessage(Component.literal("§c[" + sectorTag + "] Voce precisa de §f" + cost + " Pedras§c no inventario!"));
                    yield false;
                }
                consumeFromInventory(player, cost, KingdomNpcManager::isStoneItem);
                yield true;
            }
            case 3 -> {
                int cost = Math.max(1, (int) Math.round(45 * mult));
                if (countItem(player, Items.IRON_INGOT) < cost) {
                    player.sendSystemMessage(Component.literal("§c[" + sectorTag + "] Voce precisa de §f" + cost + " Barras de Ferro§c no inventario!"));
                    yield false;
                }
                consumeItem(player, Items.IRON_INGOT, cost);
                yield true;
            }
            case 4 -> {
                int cost = Math.max(1, (int) Math.round(20 * mult));
                if (countItem(player, Items.DIAMOND) < cost) {
                    player.sendSystemMessage(Component.literal("§c[" + sectorTag + "] Voce precisa de §f" + cost + " Diamantes§c no inventario!"));
                    yield false;
                }
                consumeItem(player, Items.DIAMOND, cost);
                yield true;
            }
            default -> {
                int cost = Math.max(1, (int) Math.round(25 * mult));
                if (countItem(player, Items.NETHERITE_INGOT) < cost) {
                    player.sendSystemMessage(Component.literal("§c[" + sectorTag + "] Voce precisa de §f" + cost + " Barras de Netherita§c no inventario!"));
                    yield false;
                }
                consumeItem(player, Items.NETHERITE_INGOT, cost);
                yield true;
            }
        };
    }

    public static void hireUnitWithLevel(ServerLevel overworld, ServerPlayer player, String unitType, int level) {
        int clampedLevel = Math.max(1, Math.min(5, level));
        KingdomManager manager = KingdomManager.get();
        Optional<KingdomData.Kingdom> kingdomOpt = manager.getKingdomByPlayer(player.getUUID());
        if (kingdomOpt.isEmpty()) return;
        KingdomData.Kingdom kingdom = kingdomOpt.get();

        if (!"BUILDER".equals(unitType) && !kingdom.hasCitizenSpace()) {
            player.sendSystemMessage(Component.literal(
                    "§c[Reino] Limite de cidadaos atingido (" + kingdom.getTotalCitizens() + "/" + kingdom.getMaxCitizens()
                            + "). Construa Casas (casa_nv1) ou evolua a Era do Castelo!"
            ));
            return;
        }

        switch (unitType) {
            case "WARRIOR", "ARCHER" -> {
                BlockPos barracksCenter = resolveStructureCenterForPlayer(kingdom, player, "quartel", kingdom.getBarracksPos());
                if (!checkStructureUnitCapacity(overworld, player, kingdom, "quartel", "Quartel", ROLE_GUARD_UNIT, barracksCenter, kingdom.getBarracksPos(), kingdom.guardsCount, 20)) return;
                if (!checkStructureRecruitLimit(player, kingdom, "quartel", "Quartel", clampedLevel)) return;
                if (!payLeveledUnitCost(player, kingdom, "Quartel", clampedLevel)) return;
                kingdom.guardsCount++;
                spawnLeveledGuard(overworld, kingdom, unitType, clampedLevel, kingdom.guardsCount);
                manager.saveToDisk();
                manager.sendHudSnapshot(overworld, player, kingdom, false);
                String nome = "ARCHER".equals(unitType) ? "Arqueiro" : "Guerreiro";
                player.sendSystemMessage(Component.literal(
                        "§9[Quartel] " + nome + " Nv." + clampedLevel + " contratado! Cidadaos: "
                                + kingdom.getTotalCitizens() + "/" + kingdom.getMaxCitizens()
                ));
            }
            case "MINER" -> {
                BlockPos mineCenter = resolveStructureCenterForPlayer(kingdom, player, "mina", kingdom.getMinePos());
                if (!checkStructureUnitCapacity(overworld, player, kingdom, "mina", "Mina", ROLE_MINER_UNIT, mineCenter, kingdom.getMinePos(), kingdom.minersCount, 10)) return;
                if (!checkStructureRecruitLimit(player, kingdom, "mina", "Mina", clampedLevel)) return;
                if (!payLeveledUnitCost(player, kingdom, "Mina", clampedLevel)) return;
                kingdom.minersCount++;
                spawnLeveledWorker(overworld, kingdom, "MINER", clampedLevel, mineCenter);
                manager.saveToDisk();
                manager.sendHudSnapshot(overworld, player, kingdom, false);
                player.sendSystemMessage(Component.literal(
                        "§b[Mina] Mineiro Nv." + clampedLevel + " contratado! Cidadaos: "
                                + kingdom.getTotalCitizens() + "/" + kingdom.getMaxCitizens()
                ));
            }
            case "FARMER" -> {
                BlockPos farmCenter = resolveStructureCenterForPlayer(kingdom, player, "fazenda", kingdom.getFarmPos());
                if (!checkStructureUnitCapacity(overworld, player, kingdom, "fazenda", "Fazenda", ROLE_FARMER_UNIT, farmCenter, kingdom.getFarmPos(), kingdom.farmersCount, 10)) return;
                if (!checkStructureRecruitLimit(player, kingdom, "fazenda", "Plantacao", clampedLevel)) return;
                if (!payLeveledUnitCost(player, kingdom, "Plantacao", clampedLevel)) return;
                kingdom.farmersCount++;
                spawnLeveledWorker(overworld, kingdom, "FARMER", clampedLevel, farmCenter);
                manager.saveToDisk();
                manager.sendHudSnapshot(overworld, player, kingdom, false);
                player.sendSystemMessage(Component.literal(
                        "§a[Plantacao] Fazendeiro Nv." + clampedLevel + " contratado! Cidadaos: "
                                + kingdom.getTotalCitizens() + "/" + kingdom.getMaxCitizens()
                ));
            }
            case "LUMBERJACK" -> {
                BlockPos carpCenter = resolveStructureCenterForPlayer(kingdom, player, "carpintaria", kingdom.getCarpenterPos());
                if (!checkStructureUnitCapacity(overworld, player, kingdom, "carpintaria", "Carpintaria", ROLE_LUMBERJACK_UNIT, carpCenter, kingdom.getCarpenterPos(), kingdom.lumberjacksCount, 10)) return;
                if (!checkStructureRecruitLimit(player, kingdom, "carpintaria", "Carpintaria", clampedLevel)) return;
                if (!payLeveledUnitCost(player, kingdom, "Carpintaria", clampedLevel)) return;
                kingdom.lumberjacksCount++;
                spawnLeveledWorker(overworld, kingdom, "LUMBERJACK", clampedLevel, carpCenter);
                manager.saveToDisk();
                manager.sendHudSnapshot(overworld, player, kingdom, false);
                player.sendSystemMessage(Component.literal(
                        "§6[Carpintaria] Madeireiro Nv." + clampedLevel + " contratado! Cidadaos: "
                                + kingdom.getTotalCitizens() + "/" + kingdom.getMaxCitizens()
                ));
            }
            case "CLERIC" -> {
                if (!kingdom.hasChurch) {
                    player.sendSystemMessage(Component.literal("§c[Igreja] Construa a Igreja primeiro para liberar os Clerigos!"));
                    return;
                }
                BlockPos churchCenter = resolveStructureCenterForPlayer(kingdom, player, "igreja", kingdom.getChurchPos());
                if (!checkStructureUnitCapacity(overworld, player, kingdom, "igreja", "Igreja", ROLE_CLERIC_UNIT, churchCenter, kingdom.getChurchPos(), kingdom.clericsCount, 10)) return;
                if (!checkStructureRecruitLimit(player, kingdom, "igreja", "Igreja", clampedLevel)) return;
                if (!payLeveledUnitCost(player, kingdom, "Igreja", clampedLevel)) return;
                kingdom.clericsCount++;
                spawnLeveledCleric(overworld, kingdom, clampedLevel, churchCenter);
                manager.saveToDisk();
                manager.sendHudSnapshot(overworld, player, kingdom, false);
                player.sendSystemMessage(Component.literal(
                        "§d[Igreja] Clerigo Nv." + clampedLevel + " contratado! Cidadaos: "
                                + kingdom.getTotalCitizens() + "/" + kingdom.getMaxCitizens()
                ));
            }
            case "MAGE_FIRE", "MAGE_ICE", "MAGE_LIGHTNING", "MAGE_EARTH" -> {
                if (!kingdom.hasMageTower) {
                    player.sendSystemMessage(Component.literal("§c[Torre do Mago] Construa a Torre do Mago primeiro!"));
                    return;
                }
                BlockPos towerCenter = resolveStructureCenterForPlayer(kingdom, player, "mago", kingdom.getMageTowerPos());
                if (!checkStructureUnitCapacity(overworld, player, kingdom, "mago", "Torre do Mago", ROLE_MAGE_UNIT, towerCenter, kingdom.getMageTowerPos(), kingdom.magesCount, 10)) return;
                if (!payLeveledUnitCost(player, kingdom, "Torre do Mago", clampedLevel)) return;
                kingdom.magesCount++;
                spawnLeveledMage(overworld, kingdom, unitType, clampedLevel, towerCenter);
                manager.saveToDisk();
                manager.sendHudSnapshot(overworld, player, kingdom, false);
                player.sendSystemMessage(Component.literal(
                        "§b[Torre do Mago] Mago Nv." + clampedLevel + " invocado! Cidadaos: "
                                + kingdom.getTotalCitizens() + "/" + kingdom.getMaxCitizens()
                ));
            }
            case "BUILDER" -> {
                if (!payLeveledUnitCost(player, kingdom, "Carpintaria", clampedLevel)) return;
                Mob builder = getOrSpawnBuilder(overworld, kingdom);
                if (builder != null) {
                    kingdom.buildersCount = 1;
                    builder.setCustomName(Component.literal("§6§lConstrutor Real Nv." + clampedLevel));
                    builder.getPersistentData().putInt(TAG_LEVEL, clampedLevel);
                    equipUnitByLevel(builder, "MINER", clampedLevel);
                }
                manager.saveToDisk();
                manager.sendHudSnapshot(overworld, player, kingdom, false);
                player.sendSystemMessage(Component.literal("§6[Carpintaria] Construtor Real Nv." + clampedLevel + " contratado/evoluido!"));
            }
        }
    }

    private static void spawnLeveledGuard(ServerLevel level, KingdomData.Kingdom kingdom, String unitType, int unitLevel, int index) {
        Mob guard = ModEntities.KINGDOM_GUARD.get().create(level, EntitySpawnReason.COMMAND);
        if (guard == null) return;

        int offsetX = ((index % 4) - 2) * 2 + 1;
        int offsetZ = 4 + (index / 4) * 2;
        int gx = kingdom.centerX + offsetX;
        int gz = kingdom.centerZ + offsetZ;
        BlockPos spawnPos = findSafeCastleGroundPos(level, kingdom, gx, gz, index + 1);
        guard.setPos(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5);
        String label = ("ARCHER".equals(unitType) ? "§9Arqueiro" : "§9Guerreiro") + " Nv." + unitLevel;
        guard.setPersistenceRequired();

        equipUnitByLevel(guard, unitType, unitLevel);

        CompoundTag tag = guard.getPersistentData();
        tag.putString(TAG_ROLE, ROLE_GUARD_UNIT);
        tag.putString(TAG_OWNER, kingdom.ownerUuid);
        tag.putInt(TAG_LEVEL, unitLevel);
        tag.putString(TAG_BASE_NAME, label);
        setGuardStatus(guard, STATUS_IDLE);

        DeityPowerManager.applyUnitDeityBonuses(level, kingdom, guard, ROLE_GUARD_UNIT);

        level.addFreshEntity(guard);
    }

    private static void spawnLeveledWorker(ServerLevel level, KingdomData.Kingdom kingdom, String unitType, int unitLevel) {
        BlockPos defaultCenter = "MINER".equals(unitType) ? kingdom.getMinePos()
                : ("LUMBERJACK".equals(unitType) ? kingdom.getCarpenterPos() : kingdom.getFarmPos());
        spawnLeveledWorker(level, kingdom, unitType, unitLevel, defaultCenter);
    }

    private static void spawnLeveledWorker(ServerLevel level, KingdomData.Kingdom kingdom, String unitType, int unitLevel, BlockPos targetCenter) {
        Mob worker = createMob(level, "villager");
        if (worker == null) return;

        boolean isMiner = "MINER".equals(unitType);
        boolean isLumberjack = "LUMBERJACK".equals(unitType);
        BlockPos home = targetCenter != null ? targetCenter
                : (isMiner ? kingdom.getMinePos() : (isLumberjack ? kingdom.getCarpenterPos() : kingdom.getFarmPos()));

        if (isMiner) {
            BlockPos insidePos = findSafeMineInteriorPos(level, home, kingdom.minersCount);
            worker.setPos(insidePos.getX() + 0.5, insidePos.getY(), insidePos.getZ() + 0.5);
        } else if (isLumberjack) {
            boolean isNative = home.equals(kingdom.getCarpenterPos());
            if (isNative) {
                BlockPos carpFront = getCarpenterMasterPos(level, kingdom);
                int cx = carpFront.getX() - 2;
                int cz = carpFront.getZ();
                int cy = findSafeStandingY(level, cx, home.getY(), cz);
                worker.setPos(cx + 0.5, cy, cz + 0.5);
            } else {
                int cy = findSafeStandingY(level, home.getX() + 2, home.getY(), home.getZ() + 2);
                worker.setPos(home.getX() + 2.5, cy, home.getZ() + 2.5);
            }
        } else {
            boolean isNative = home.equals(kingdom.getFarmPos());
            if (isNative) {
                BlockPos farmFront = getFarmMasterPos(level, kingdom);
                int fx = farmFront.getX() + 2;
                int fz = farmFront.getZ();
                int fy = findSafeStandingY(level, fx, home.getY(), fz);
                worker.setPos(fx + 0.5, fy, fz + 0.5);
            } else {
                int fy = findSafeStandingY(level, home.getX() + 2, home.getY(), home.getZ() + 2);
                worker.setPos(home.getX() + 2.5, fy, home.getZ() + 2.5);
            }
        }

        String label = (isMiner ? "§7Mineiro" : (isLumberjack ? "§6Madeireiro" : "§2Fazendeiro")) + " Nv." + unitLevel;
        worker.setCustomName(Component.literal(label));
        worker.setCustomNameVisible(true);
        worker.setPersistenceRequired();

        equipUnitByLevel(worker, unitType, unitLevel);

        CompoundTag tag = worker.getPersistentData();
        tag.putString(TAG_ROLE, isMiner ? ROLE_MINER_UNIT : (isLumberjack ? ROLE_LUMBERJACK_UNIT : ROLE_FARMER_UNIT));
        tag.putString(TAG_OWNER, kingdom.ownerUuid);
        tag.putBoolean(TAG_PROTECTED, false);
        tag.putInt(TAG_LEVEL, unitLevel);
        setNpcHomePos(worker, home);

        level.addFreshEntity(worker);
    }

    private static void spawnLeveledCleric(ServerLevel level, KingdomData.Kingdom kingdom, int unitLevel) {
        spawnLeveledCleric(level, kingdom, unitLevel, kingdom.getChurchPos());
    }

    private static void spawnLeveledCleric(ServerLevel level, KingdomData.Kingdom kingdom, int unitLevel, BlockPos churchCenter) {
        BlockPos base = churchCenter != null ? churchCenter : kingdom.getChurchPos();
        BlockPos insidePos = findSafeChurchInteriorPos(level, base);
        spawnLeveledClericAt(level, kingdom, unitLevel, insidePos);
    }

    private static void spawnLeveledClericAt(ServerLevel level, KingdomData.Kingdom kingdom, int unitLevel, BlockPos pos) {
        Mob cleric = ModEntities.KINGDOM_CLERIC.get().create(level, EntitySpawnReason.COMMAND);
        if (cleric == null) return;

        int cy = findSafeStandingY(level, pos.getX(), pos.getY() - 1, pos.getZ());
        cleric.setPos(pos.getX() + 0.5, cy, pos.getZ() + 0.5);
        cleric.setCustomName(Component.literal("§dClerigo Nv." + unitLevel));
        cleric.setCustomNameVisible(true);
        cleric.setPersistenceRequired();

        equipUnitByLevel(cleric, "CLERIC", unitLevel);

        double maxHealth = switch (unitLevel) {
            case 1 -> 20.0;
            case 2 -> 26.0;
            case 3 -> 34.0;
            case 4 -> 42.0;
            default -> 52.0;
        };
        var hpAttr = cleric.getAttribute(Attributes.MAX_HEALTH);
        if (hpAttr != null) {
            hpAttr.setBaseValue(maxHealth);
            cleric.setHealth((float) maxHealth);
        }
        var spdAttr = cleric.getAttribute(Attributes.MOVEMENT_SPEED);
        if (spdAttr != null) {
            spdAttr.setBaseValue(0.30 + (unitLevel * 0.01));
        }
        var rangeAttr = cleric.getAttribute(Attributes.FOLLOW_RANGE);
        if (rangeAttr != null) {
            rangeAttr.setBaseValue(48.0);
        }
        if (cleric.getNavigation() instanceof net.minecraft.world.entity.ai.navigation.GroundPathNavigation groundNav) {
            groundNav.setCanOpenDoors(true);
        }

        CompoundTag tag = cleric.getPersistentData();
        tag.putString(TAG_ROLE, ROLE_CLERIC_UNIT);
        tag.putString(TAG_OWNER, kingdom.ownerUuid);
        tag.putBoolean(TAG_PROTECTED, false);
        tag.putInt(TAG_LEVEL, unitLevel);
        tag.putString(TAG_BASE_NAME, "§dClerigo Nv." + unitLevel);
        setGuardStatus(cleric, STATUS_IDLE);
        setNpcHomePos(cleric, pos);

        level.addFreshEntity(cleric);
    }

    private static void spawnLeveledMage(ServerLevel level, KingdomData.Kingdom kingdom, String unitType, int unitLevel) {
        spawnLeveledMage(level, kingdom, unitType, unitLevel, kingdom.getMageTowerPos());
    }

    private static void spawnLeveledMage(ServerLevel level, KingdomData.Kingdom kingdom, String unitType, int unitLevel, BlockPos towerCenter) {
        int lv = Math.max(1, Math.min(5, unitLevel));
        EntityType<?> entityType = switch (unitType) {
            case "MAGE_ICE" -> ModEntities.MAGE_ICE.get();
            case "MAGE_LIGHTNING" -> ModEntities.MAGE_LIGHTNING.get();
            case "MAGE_EARTH" -> ModEntities.MAGE_EARTH.get();
            default -> ModEntities.MAGE_FIRE.get();
        };
        Mob mage = (Mob) entityType.create(level, EntitySpawnReason.COMMAND);
        if (mage == null) return;

        BlockPos base = towerCenter != null ? towerCenter : kingdom.getMageTowerPos();
        int my = findSafeStandingY(level, base.getX() + 2, base.getY(), base.getZ());
        mage.setPos(base.getX() + 2.5, my, base.getZ() + 0.5);
        mage.setPersistenceRequired();

        boolean isEarth = "MAGE_EARTH".equals(unitType);
        double maxHp = (isEarth ? 26.0 : 20.0) + (lv - 1) * (isEarth ? 9.0 : 7.0);
        double dmg = 4.5 + (lv - 1) * 2.0 + ("MAGE_FIRE".equals(unitType) ? 1.0 : 0.0);
        double armor = isEarth ? (4.0 + lv * 2.0) : (1.0 + lv);

        var hpAttr = mage.getAttribute(Attributes.MAX_HEALTH);
        if (hpAttr != null) {
            hpAttr.setBaseValue(maxHp);
            mage.setHealth((float) maxHp);
        }
        var dmgAttr = mage.getAttribute(Attributes.ATTACK_DAMAGE);
        if (dmgAttr != null) dmgAttr.setBaseValue(dmg);
        var armorAttr = mage.getAttribute(Attributes.ARMOR);
        if (armorAttr != null) armorAttr.setBaseValue(armor);

        Item staff = switch (unitType) {
            case "MAGE_ICE" -> Items.PRISMARINE_SHARD;
            case "MAGE_LIGHTNING" -> Items.AMETHYST_SHARD;
            case "MAGE_EARTH" -> Items.POINTED_DRIPSTONE;
            default -> Items.BLAZE_ROD;
        };
        mage.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(staff));

        String baseName = switch (unitType) {
            case "MAGE_ICE" -> "§bMago de Gelo Nv." + lv;
            case "MAGE_LIGHTNING" -> "§eMago Elétrico Nv." + lv;
            case "MAGE_EARTH" -> "§2Mago de Terra Nv." + lv;
            default -> "§6Mago de Fogo Nv." + lv;
        };

        CompoundTag tag = mage.getPersistentData();
        tag.putString(TAG_ROLE, ROLE_MAGE_UNIT);
        tag.putString(TAG_OWNER, kingdom.ownerUuid);
        tag.putInt(TAG_LEVEL, lv);
        tag.putString(TAG_BASE_NAME, baseName);
        setGuardStatus(mage, STATUS_IDLE);
        setNpcHomePos(mage, base);

        level.addFreshEntity(mage);
    }

    private static void equipUnitByLevel(Mob mob, String unitType, int level) {
        int lv = Math.max(1, Math.min(5, level));
        Item mainHand = switch (unitType) {
            case "WARRIOR" -> switch (lv) {
                case 1 -> Items.WOODEN_SWORD;
                case 2 -> Items.STONE_SWORD;
                case 3 -> Items.IRON_SWORD;
                case 4 -> Items.DIAMOND_SWORD;
                default -> Items.NETHERITE_SWORD;
            };
            case "ARCHER" -> Items.BOW;
            case "MINER" -> switch (lv) {
                case 1 -> Items.WOODEN_PICKAXE;
                case 2 -> Items.STONE_PICKAXE;
                case 3 -> Items.IRON_PICKAXE;
                case 4 -> Items.DIAMOND_PICKAXE;
                default -> Items.NETHERITE_PICKAXE;
            };
            case "FARMER" -> switch (lv) {
                case 1 -> Items.WOODEN_HOE;
                case 2 -> Items.STONE_HOE;
                case 3 -> Items.IRON_HOE;
                case 4 -> Items.DIAMOND_HOE;
                default -> Items.NETHERITE_HOE;
            };
            case "LUMBERJACK" -> switch (lv) {
                case 1 -> Items.WOODEN_AXE;
                case 2 -> Items.STONE_AXE;
                case 3 -> Items.IRON_AXE;
                case 4 -> Items.DIAMOND_AXE;
                default -> Items.NETHERITE_AXE;
            };
            case "CLERIC" -> switch (lv) {
                case 1, 2 -> Items.BLAZE_ROD;
                case 3 -> Items.AMETHYST_SHARD;
                case 4 -> Items.GOLDEN_APPLE;
                default -> Items.TOTEM_OF_UNDYING;
            };
            default -> Items.WOODEN_SWORD;
        };
        mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(mainHand));

        if ("WARRIOR".equals(unitType) || "ARCHER".equals(unitType)) {
            switch (lv) {
                case 1 -> equipArmor(mob, Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS);
                case 2 -> equipArmor(mob, Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE, Items.CHAINMAIL_LEGGINGS, Items.CHAINMAIL_BOOTS);
                case 3 -> equipArmor(mob, Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS);
                case 4 -> equipArmor(mob, Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS);
                default -> equipArmor(mob, Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS);
            }

            double maxHealth = switch (lv) {
                case 1 -> 20.0;
                case 2 -> 28.0;
                case 3 -> 38.0;
                case 4 -> 50.0;
                default -> 65.0;
            };
            double attackDamage = switch (lv) {
                case 1 -> 4.0;
                case 2 -> 5.5;
                case 3 -> 7.0;
                case 4 -> 9.0;
                default -> 12.0;
            };
            double moveSpeed = switch (lv) {
                case 1 -> 0.28;
                case 2 -> 0.29;
                case 3 -> 0.30;
                case 4 -> 0.31;
                default -> 0.33;
            };

            var hpAttr = mob.getAttribute(Attributes.MAX_HEALTH);
            if (hpAttr != null) {
                hpAttr.setBaseValue(maxHealth);
                mob.setHealth((float) maxHealth);
            }
            var dmgAttr = mob.getAttribute(Attributes.ATTACK_DAMAGE);
            if (dmgAttr != null) {
                dmgAttr.setBaseValue(attackDamage);
            }
            var spdAttr = mob.getAttribute(Attributes.MOVEMENT_SPEED);
            if (spdAttr != null) {
                spdAttr.setBaseValue(moveSpeed);
            }
        }
    }

    private static void equipArmor(Mob mob, Item head, Item chest, Item legs, Item feet) {
        mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(head));
        mob.setItemSlot(EquipmentSlot.CHEST, new ItemStack(chest));
        mob.setItemSlot(EquipmentSlot.LEGS, new ItemStack(legs));
        mob.setItemSlot(EquipmentSlot.FEET, new ItemStack(feet));
    }

    public static void hireUnit(ServerLevel overworld, ServerPlayer player, KingdomData.Kingdom kingdom, String tipo) {
        KingdomManager manager = KingdomManager.get();
        if (!kingdom.hasCitizenSpace()) {
            player.sendSystemMessage(Component.literal(
                    "§c[Reino] Limite de cidadaos atingido (" + kingdom.getTotalCitizens() + "/" + kingdom.getMaxCitizens()
                            + "). Construa Casas (casa_nv1) ou evolua a Era do Castelo!"
            ));
            return;
        }

        switch (tipo.toLowerCase()) {
            case "guarda" -> {
                if (!checkStructureUnitCapacity(overworld, player, kingdom, "quartel", "Quartel", ROLE_GUARD_UNIT, null, kingdom.getBarracksPos(), kingdom.guardsCount, 20)) return;
                if (!payLeveledUnitCost(player, kingdom, "Quartel", 1)) return;
                kingdom.guardsCount++;
                spawnGuardUnit(overworld, kingdom, kingdom.guardsCount - 1);
                manager.saveToDisk();
                manager.sendHudSnapshot(overworld, player, kingdom, false);
                player.sendSystemMessage(Component.literal(
                        "§9[Quartel] Novo Guarda Real recrutado! Cidadaos: " + kingdom.getTotalCitizens() + "/" + kingdom.getMaxCitizens()
                ));
            }
            case "mineiro" -> {
                BlockPos mineCenter = resolveStructureCenterForPlayer(kingdom, player, "mina", kingdom.getMinePos());
                if (!checkStructureUnitCapacity(overworld, player, kingdom, "mina", "Mina", ROLE_MINER_UNIT, mineCenter, kingdom.getMinePos(), kingdom.minersCount, 10)) return;
                if (!payLeveledUnitCost(player, kingdom, "Mina", 1)) return;
                kingdom.minersCount++;
                spawnLeveledWorker(overworld, kingdom, "MINER", 1, resolveStructureCenterForPlayer(kingdom, player, "mina", kingdom.getMinePos()));
                manager.saveToDisk();
                manager.sendHudSnapshot(overworld, player, kingdom, false);
                player.sendSystemMessage(Component.literal(
                        "§b[Mina] Novo Mineiro contratado! Cidadaos: " + kingdom.getTotalCitizens() + "/" + kingdom.getMaxCitizens()
                ));
            }
            case "fazendeiro" -> {
                BlockPos farmCenter = resolveStructureCenterForPlayer(kingdom, player, "fazenda", kingdom.getFarmPos());
                if (!checkStructureUnitCapacity(overworld, player, kingdom, "fazenda", "Fazenda", ROLE_FARMER_UNIT, farmCenter, kingdom.getFarmPos(), kingdom.farmersCount, 10)) return;
                if (!payLeveledUnitCost(player, kingdom, "Plantacao", 1)) return;
                kingdom.farmersCount++;
                spawnLeveledWorker(overworld, kingdom, "FARMER", 1, resolveStructureCenterForPlayer(kingdom, player, "fazenda", kingdom.getFarmPos()));
                manager.saveToDisk();
                manager.sendHudSnapshot(overworld, player, kingdom, false);
                player.sendSystemMessage(Component.literal(
                        "§a[Plantacao] Novo Fazendeiro contratado! Cidadaos: " + kingdom.getTotalCitizens() + "/" + kingdom.getMaxCitizens()
                ));
            }
            case "madeireiro" -> {
                BlockPos carpCenter = resolveStructureCenterForPlayer(kingdom, player, "carpintaria", kingdom.getCarpenterPos());
                if (!checkStructureUnitCapacity(overworld, player, kingdom, "carpintaria", "Carpintaria", ROLE_LUMBERJACK_UNIT, carpCenter, kingdom.getCarpenterPos(), kingdom.lumberjacksCount, 10)) return;
                if (!payLeveledUnitCost(player, kingdom, "Carpintaria", 1)) return;
                kingdom.lumberjacksCount++;
                spawnLeveledWorker(overworld, kingdom, "LUMBERJACK", 1, resolveStructureCenterForPlayer(kingdom, player, "carpintaria", kingdom.getCarpenterPos()));
                manager.saveToDisk();
                manager.sendHudSnapshot(overworld, player, kingdom, false);
                player.sendSystemMessage(Component.literal(
                        "§6[Carpintaria] Novo Madeireiro contratado! Cidadaos: " + kingdom.getTotalCitizens() + "/" + kingdom.getMaxCitizens()
                ));
            }
            case "clerigo" -> {
                if (!kingdom.hasChurch) {
                    player.sendSystemMessage(Component.literal("§c[Igreja] Construa a Igreja primeiro para liberar os Clerigos!"));
                    return;
                }
                BlockPos churchCenter = resolveStructureCenterForPlayer(kingdom, player, "igreja", kingdom.getChurchPos());
                if (!checkStructureUnitCapacity(overworld, player, kingdom, "igreja", "Igreja", ROLE_CLERIC_UNIT, churchCenter, kingdom.getChurchPos(), kingdom.clericsCount, 10)) return;
                if (!payLeveledUnitCost(player, kingdom, "Igreja", 1)) return;
                kingdom.clericsCount++;
                spawnLeveledCleric(overworld, kingdom, 1);
                manager.saveToDisk();
                manager.sendHudSnapshot(overworld, player, kingdom, false);
                player.sendSystemMessage(Component.literal(
                        "§d[Igreja] Novo Clerigo contratado! Cidadaos: " + kingdom.getTotalCitizens() + "/" + kingdom.getMaxCitizens()
                ));
            }
            case "mago", "mago_fogo", "mago_gelo", "mago_eletrico", "mago_terra" -> {
                if (!kingdom.hasMageTower) {
                    player.sendSystemMessage(Component.literal("§c[Torre do Mago] Construa a Torre do Mago primeiro!"));
                    return;
                }
                BlockPos towerCenter = resolveStructureCenterForPlayer(kingdom, player, "mago", kingdom.getMageTowerPos());
                if (!checkStructureUnitCapacity(overworld, player, kingdom, "mago", "Torre do Mago", ROLE_MAGE_UNIT, towerCenter, kingdom.getMageTowerPos(), kingdom.magesCount, 10)) return;
                if (!payLeveledUnitCost(player, kingdom, "Torre do Mago", 1)) return;
                String unitType = switch (tipo.toLowerCase()) {
                    case "mago_gelo" -> "MAGE_ICE";
                    case "mago_eletrico" -> "MAGE_LIGHTNING";
                    case "mago_terra" -> "MAGE_EARTH";
                    default -> "MAGE_FIRE";
                };
                kingdom.magesCount++;
                spawnLeveledMage(overworld, kingdom, unitType, 1);
                manager.saveToDisk();
                manager.sendHudSnapshot(overworld, player, kingdom, false);
                player.sendSystemMessage(Component.literal(
                        "§b[Torre do Mago] Novo Mago invocado! Cidadaos: " + kingdom.getTotalCitizens() + "/" + kingdom.getMaxCitizens()
                ));
            }
            default -> player.sendSystemMessage(Component.literal(
                    "§cUse: /reino contratar <guarda|mineiro|fazendeiro|madeireiro|clerigo|mago>"
            ));
        }
    }

    private record WorkerProd(int level, BlockPos targetPos, int searchRadius) {}

    public static void produceKingdomResources(ServerLevel overworld, KingdomData.Kingdom kingdom) {
        var rng = overworld.getRandom();
        KingdomDeity deity = kingdom.getDeity();
        boolean silvanusBonus = (deity == KingdomDeity.SILVANUS);
        boolean tempusMineBonus = (deity == KingdomDeity.TEMPUS && kingdom.currentTier >= 2);

        if (kingdom.minersCount > 0) {
            BlockPos nativeMineChest = CastleStructureBuilder.getMineFrontChestPos(kingdom);
            List<WorkerProd> miners = collectWorkerProduction(
                    overworld, kingdom, ROLE_MINER_UNIT, kingdom.minersCount, kingdom.getMinePos(), nativeMineChest);
            for (WorkerProd wp : miners) {
                int lv = wp.level();
                BlockPos target = wp.targetPos();
                int r = wp.searchRadius();

                depositNear(overworld, target, new ItemStack(Items.COBBLESTONE, lv + 1), r, nativeMineChest);
                int coalAmt = lv >= 5 ? 4 : (lv >= 4 ? 3 : (lv >= 2 ? 2 : 1));
                if (tempusMineBonus) coalAmt = (int) Math.ceil(coalAmt * 1.4);
                depositNear(overworld, target, new ItemStack(Items.COAL, coalAmt), r, nativeMineChest);

                if (lv == 2 && rng.nextFloat() < (tempusMineBonus ? 0.70f : 0.50f)) {
                    depositNear(overworld, target, new ItemStack(Items.IRON_INGOT, 1), r, nativeMineChest);
                } else if (lv >= 3) {
                    int ironAmt = lv - 2;
                    if (tempusMineBonus) ironAmt = (int) Math.ceil(ironAmt * 1.4);
                    depositNear(overworld, target, new ItemStack(Items.IRON_INGOT, ironAmt), r, nativeMineChest);
                }

                if (lv == 3 && rng.nextFloat() < 0.35f) {
                    depositNear(overworld, target, new ItemStack(Items.GOLD_INGOT, 1), r, nativeMineChest);
                } else if (lv >= 4) {
                    depositNear(overworld, target, new ItemStack(Items.GOLD_INGOT, lv - 3), r, nativeMineChest);
                }

                if (lv == 4 && rng.nextFloat() < 0.25f) {
                    depositNear(overworld, target, new ItemStack(Items.DIAMOND, 1), r, nativeMineChest);
                } else if (lv >= 5) {
                    if (rng.nextFloat() < 0.50f) {
                        depositNear(overworld, target, new ItemStack(Items.DIAMOND, 1), r, nativeMineChest);
                    }
                    if (rng.nextFloat() < 0.30f) {
                        depositNear(overworld, target, new ItemStack(Items.EMERALD, 1), r, nativeMineChest);
                    }
                }
            }
        }

        if (kingdom.farmersCount > 0) {
            BlockPos nativeFarmChest = CastleStructureBuilder.getFarmFrontChestPos(kingdom);
            List<WorkerProd> farmers = collectWorkerProduction(
                    overworld, kingdom, ROLE_FARMER_UNIT, kingdom.farmersCount, kingdom.getFarmPos(), nativeFarmChest);
            for (WorkerProd wp : farmers) {
                int lv = wp.level();
                BlockPos target = wp.targetPos();
                int r = wp.searchRadius();

                int wheatAmt = silvanusBonus ? (int) Math.ceil((lv + 1) * 1.5) : (lv + 1);
                int breadAmt = lv >= 5 ? 4 : (lv >= 4 ? 3 : (lv >= 2 ? 2 : 1));
                if (silvanusBonus) breadAmt = (int) Math.ceil(breadAmt * 1.5);

                depositNear(overworld, target, new ItemStack(Items.WHEAT, wheatAmt), r, nativeFarmChest);
                depositNear(overworld, target, new ItemStack(Items.BREAD, breadAmt), r, nativeFarmChest);

                if (lv == 2 && rng.nextFloat() < (silvanusBonus ? 0.60f : 0.40f)) {
                    depositNear(overworld, target, new ItemStack(Items.COOKED_BEEF, 1), r, nativeFarmChest);
                } else if (lv >= 3) {
                    int beefAmt = silvanusBonus ? (int) Math.ceil((lv - 2) * 1.5) : (lv - 2);
                    depositNear(overworld, target, new ItemStack(Items.COOKED_BEEF, beefAmt), r, nativeFarmChest);
                }

                if (lv == 3 && rng.nextFloat() < 0.50f) {
                    depositNear(overworld, target, new ItemStack(Items.BAKED_POTATO, 1), r, nativeFarmChest);
                } else if (lv == 4) {
                    depositNear(overworld, target, new ItemStack(Items.APPLE, 1), r, nativeFarmChest);
                } else if (lv >= 5 && rng.nextFloat() < 0.35f) {
                    depositNear(overworld, target, new ItemStack(Items.GOLDEN_APPLE, 1), r, nativeFarmChest);
                }
            }
        }

        if (kingdom.lumberjacksCount > 0) {
            BlockPos nativeCarpChest = CastleStructureBuilder.getCarpenterFrontChestPos(kingdom);
            List<WorkerProd> lumberjacks = collectWorkerProduction(
                    overworld, kingdom, ROLE_LUMBERJACK_UNIT, kingdom.lumberjacksCount, kingdom.getCarpenterPos(), nativeCarpChest);
            for (WorkerProd wp : lumberjacks) {
                int lv = wp.level();
                BlockPos target = wp.targetPos();
                int r = wp.searchRadius();

                int logs = switch (lv) {
                    case 1 -> 2;
                    case 2 -> 3;
                    case 3 -> 4;
                    case 4 -> 6;
                    default -> 8;
                };
                if (silvanusBonus) logs = (int) Math.ceil(logs * 1.5);
                depositNear(overworld, target, new ItemStack(Items.OAK_LOG, logs), r, nativeCarpChest);

                if (lv >= 2) {
                    int planks = switch (lv) {
                        case 2 -> 2;
                        case 3 -> 4;
                        case 4 -> 6;
                        default -> 8;
                    };
                    if (silvanusBonus) planks = (int) Math.ceil(planks * 1.5);
                    depositNear(overworld, target, new ItemStack(Items.OAK_PLANKS, planks), r, nativeCarpChest);
                }
            }
        }
    }

    private static List<WorkerProd> collectWorkerProduction(ServerLevel level, KingdomData.Kingdom kingdom,
                                                            String role, int expectedCount,
                                                            BlockPos nativeCenter, BlockPos nativeChestPos) {
        AABB box = getKingdomEntitySearchBox(kingdom);
        List<WorkerProd> list = new java.util.ArrayList<>();
        for (Entity e : level.getEntities((Entity) null, box, ent ->
                ent.isAlive()
                        && kingdom.ownerUuid.equals(ent.getPersistentData().getString(TAG_OWNER).orElse(""))
                        && role.equals(ent.getPersistentData().getString(TAG_ROLE).orElse("")))) {
            int lv = Math.max(1, Math.min(5, e.getPersistentData().getInt(TAG_LEVEL).orElse(1)));
            BlockPos home = getNpcHomePos(e, nativeCenter);
            if (home.equals(nativeCenter)) {
                list.add(new WorkerProd(lv, nativeChestPos, 8));
            } else {
                list.add(new WorkerProd(lv, home, 16));
            }
        }
        while (list.size() < expectedCount) {
            list.add(new WorkerProd(1, nativeChestPos, 8));
        }
        return list;
    }

    private static void depositNear(ServerLevel level, BlockPos center, ItemStack toInsert, int radius, BlockPos fallbackPos) {
        if (toInsert.isEmpty()) return;

        // 1. Tenta primeiro o bau exato na posicao alvo
        if (tryInsertIntoChest(level, center, toInsert)) {
            return;
        }

        // 2. Procura o bau proprio da estrutura (ignora fornalhas/barris e baus de loot vanilla)
        BlockPos min = center.offset(-radius, -2, -radius);
        BlockPos max = center.offset(radius, 4, radius);

        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            if (tryInsertIntoChest(level, pos, toInsert)) {
                return;
            }
        }

        // 3. Fallback opcional para o bau nativo caso o bau proprio esteja cheio ou nao exista
        if (fallbackPos != null && !fallbackPos.equals(center)) {
            depositNear(level, fallbackPos, toInsert, 8, null);
        }
    }

    private static boolean tryInsertIntoChest(ServerLevel level, BlockPos pos, ItemStack toInsert) {
        if (!level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) return false;
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof ChestBlockEntity container)) return false;
        if (container.getLootTable() != null) return false;

        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack slot = container.getItem(i);
            if (slot.isEmpty()) {
                container.setItem(i, toInsert.copy());
                toInsert.setCount(0);
                be.setChanged();
                return true;
            } else if (ItemStack.isSameItemSameComponents(slot, toInsert) && slot.getCount() < slot.getMaxStackSize()) {
                int canAdd = Math.min(toInsert.getCount(), slot.getMaxStackSize() - slot.getCount());
                slot.grow(canAdd);
                toInsert.shrink(canAdd);
                be.setChanged();
                if (toInsert.isEmpty()) return true;
            }
        }
        return false;
    }

    private static int countItem(ServerPlayer player, Item item) {
        int total = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(item)) total += stack.getCount();
        }
        return total;
    }

    private static void consumeItem(ServerPlayer player, Item item, int amount) {
        int remaining = amount;
        for (int i = 0; i < player.getInventory().getContainerSize() && remaining > 0; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(item)) {
                int take = Math.min(remaining, stack.getCount());
                stack.shrink(take);
                remaining -= take;
            }
        }
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
    }

    // ==================== ORDENS TATICAS DAS TROPAS ====================

    public static void executeTroopCommand(ServerLevel overworld, ServerPlayer general, String order, int groupSize) {
        executeTroopCommand(overworld, general, order, groupSize, "ALL");
    }

    public static void executeTroopCommand(ServerLevel overworld, ServerPlayer general, String order,
                                           int groupSize, String targetType) {
        KingdomManager manager = KingdomManager.get();
        if (manager == null) return;

        Optional<KingdomData.Kingdom> kingdomOpt = manager.getKingdomByPlayer(general.getUUID());
        if (kingdomOpt.isEmpty()) {
            general.sendSystemMessage(Component.literal("§c[OneKingdown] Voce nao possui um reino ativo."));
            return;
        }
        KingdomData.Kingdom kingdom = kingdomOpt.get();

        AABB searchBox = new AABB(
                Math.min(kingdom.getMinX(), general.getBlockX()) - 96, kingdom.centerY - 30, Math.min(kingdom.getMinZ(), general.getBlockZ()) - 96,
                Math.max(kingdom.getMaxX(), general.getBlockX()) + 96, kingdom.centerY + 60, Math.max(kingdom.getMaxZ(), general.getBlockZ()) + 96
        );

        String ownerId = general.getUUID().toString();
        String filter = (targetType == null || targetType.isEmpty()) ? "ALL" : targetType;
        List<Mob> guards = new java.util.ArrayList<>();
        for (Entity e : overworld.getEntities((Entity) null, searchBox, ent -> {
            if (!(ent instanceof Mob) || !ent.isAlive()) return false;
            if (!ownerId.equals(ent.getPersistentData().getString(TAG_OWNER).orElse(""))) return false;
            String r = ent.getPersistentData().getString(TAG_ROLE).orElse("");
            return matchesTargetFilter(r, filter);
        })) {
            guards.add((Mob) e);
        }

        if (guards.isEmpty()) {
            String label = switch (filter) {
                case "GUARD" -> "guarda";
                case "CLERIC" -> "clerigo";
                case "MAGE" -> "mago";
                case "HERO" -> "heroi";
                case "BUILDER" -> "construtor";
                default -> "combatente";
            };
            general.sendSystemMessage(Component.literal("§c[Tropas] Nenhum " + label + " encontrado para receber a ordem."));
            return;
        }

        guards.sort(java.util.Comparator
                .comparingInt(KingdomNpcManager::getGuardStatusPriority)
                .thenComparingDouble(g -> g.distanceToSqr(general)));

        int targetCount = (groupSize <= 0) ? guards.size() : Math.min(groupSize, guards.size());
        List<Mob> selected = guards.subList(0, targetCount);

        int sideLen = Math.max(1, (kingdom.getMaxX() - 5) - (kingdom.getMinX() + 5));
        int perimeter = Math.max(4, sideLen * 4);

        String newStatus = switch (order) {
            case "SURROUND" -> STATUS_PATROLLING;
            case "KING", "GOTO_GENERAL", "FOLLOW_GENERAL" -> STATUS_GUARDING;
            default -> STATUS_IDLE;
        };

        for (int i = 0; i < selected.size(); i++) {
            Mob guard = selected.get(i);
            CompoundTag data = guard.getPersistentData();
            data.putString("onekingdown_order", order);
            setGuardStatus(guard, newStatus);

            switch (order) {
                case "KING" -> {
                    double angle = (2 * Math.PI * i) / Math.max(1, selected.size());
                    int tx = kingdom.centerX + (int) Math.round(Math.cos(angle) * 4.0);
                    int tz = (kingdom.centerZ - 1) + (int) Math.round(Math.sin(angle) * 4.0);
                    BlockPos kingGuardPos = findSafeCastleGroundPos(overworld, kingdom, tx, tz, i);
                    data.putInt("onekingdown_target_x", kingGuardPos.getX());
                    data.putInt("onekingdown_target_y", kingGuardPos.getY());
                    data.putInt("onekingdown_target_z", kingGuardPos.getZ());
                    moveNpcStepToward(overworld, guard, kingGuardPos.getX() + 0.5, kingGuardPos.getY(), kingGuardPos.getZ() + 0.5, 1.15);
                }
                case "GOTO_GENERAL" -> {
                    double angle = (2 * Math.PI * i) / Math.max(1, selected.size());
                    int tx = general.getBlockX() + (int) Math.round(Math.cos(angle) * 3.0);
                    int tz = general.getBlockZ() + (int) Math.round(Math.sin(angle) * 3.0);
                    int ty = findSafeStandingY(overworld, tx, general.getBlockY() - 2, tz);
                    data.putInt("onekingdown_target_x", tx);
                    data.putInt("onekingdown_target_y", ty);
                    data.putInt("onekingdown_target_z", tz);
                    moveNpcStepToward(overworld, guard, tx + 0.5, ty, tz + 0.5, 1.15);
                }
                case "FOLLOW_GENERAL" -> moveNpcStepToward(overworld, guard, general.getX(), general.getY(), general.getZ(), 1.20);
                case "SURROUND" -> {
                    int startPos = (int) Math.round((double) i * perimeter / Math.max(1, selected.size())) % perimeter;
                    data.putInt("onekingdown_patrol_pos", startPos);
                    int[] wp = getPerimeterPoint(kingdom, startPos);
                    int ty = findSafeStandingY(overworld, wp[0], kingdom.centerY, wp[1]);
                    moveNpcStepToward(overworld, guard, wp[0] + 0.5, ty, wp[1] + 0.5, 1.10);
                }
                default -> {
                    return;
                }
            }
        }

        String commandSpeech = switch (order) {
            case "KING" -> "Tropas, recuem e protejam o Rei imediatamente!";
            case "GOTO_GENERAL" -> "Tropas, avancem para a posição do General!";
            case "FOLLOW_GENERAL" -> "Escolta real, sigam o General!";
            case "SURROUND" -> "Sentinelas, cerquem o perímetro e defendam o reino!";
            default -> "Ataquem o inimigo!";
        };

        PacketDistributor.sendToPlayer(general, KingDialoguePayload.of(
                KingDialoguePose.COMMAND,
                "ORDEM REAL! (" + selected.size() + " tropas)",
                commandSpeech,
                80
        ));
    }

    public static void tickTroopOrders(ServerLevel overworld, KingdomData.Kingdom kingdom, ServerPlayer general) {
        AABB searchBox = new AABB(
                Math.min(kingdom.getMinX(), general.getBlockX()) - 96, kingdom.centerY - 30, Math.min(kingdom.getMinZ(), general.getBlockZ()) - 96,
                Math.max(kingdom.getMaxX(), general.getBlockX()) + 96, kingdom.centerY + 60, Math.max(kingdom.getMaxZ(), general.getBlockZ()) + 96
        );

        String ownerId = kingdom.ownerUuid;
        int sideLen = Math.max(1, (kingdom.getMaxX() - 5) - (kingdom.getMinX() + 5));
        int perimeter = Math.max(4, sideLen * 4);

        for (Entity e : overworld.getEntities((Entity) null, searchBox, ent ->
                ent instanceof Mob && ent.isAlive()
                        && ownerId.equals(ent.getPersistentData().getString(TAG_OWNER).orElse("")))) {
            Mob mob = (Mob) e;
            if (mob.isPassenger()) continue;
            String role = mob.getPersistentData().getString(TAG_ROLE).orElse("");

            if (ROLE_MINER_UNIT.equals(role)) {
                BlockPos minePos = getNpcHomePos(mob, kingdom.getMinePos());
                boolean outsideOnSurface = mob.getY() >= minePos.getY();
                boolean tooFar = mob.distanceToSqr(minePos.getX() + 0.5, minePos.getY() - 5.0, minePos.getZ() + 0.5) > 12.0 * 12.0;

                if (outsideOnSurface || tooFar) {
                    BlockPos insidePos = findSafeMineInteriorPos(overworld, minePos, mob.getId());
                    if (outsideOnSurface && mob.getNavigation().isDone()) {
                        mob.teleportTo(insidePos.getX() + 0.5, insidePos.getY(), insidePos.getZ() + 0.5);
                    } else {
                        mob.getNavigation().moveTo(insidePos.getX() + 0.5, insidePos.getY(), insidePos.getZ() + 0.5, 1.05);
                    }
                }
                continue;
            }

            if (ROLE_FARMER_UNIT.equals(role) || ROLE_LUMBERJACK_UNIT.equals(role)) {
                BlockPos defaultHome = ROLE_LUMBERJACK_UNIT.equals(role) ? kingdom.getCarpenterPos() : kingdom.getFarmPos();
                BlockPos home = getNpcHomePos(mob, defaultHome);
                if (mob.distanceToSqr(home.getX() + 0.5, home.getY(), home.getZ() + 0.5) > 14.0 * 14.0) {
                    int hy = findSafeStandingY(overworld, home.getX() + 1, home.getY(), home.getZ() + 1);
                    moveNpcStepToward(overworld, mob, home.getX() + 1.5, hy, home.getZ() + 1.5, 1.05);
                }
                continue;
            }

            if (ROLE_BUILDER_UNIT.equals(role)) {
                String builderOrder = mob.getPersistentData().getString("onekingdown_order").orElse("");
                if (builderOrder.isEmpty()) {
                    BlockPos carp = kingdom.getCarpenterPos();
                    if (mob.getNavigation().isDone()
                            && mob.distanceToSqr(carp.getX() - 0.5, carp.getY(), carp.getZ() + 0.5) > 12.0 * 12.0) {
                        BlockPos carpFront = getCarpenterMasterPos(overworld, kingdom);
                        moveNpcStepToward(overworld, mob, carpFront.getX() - 1.5, carpFront.getY(), carpFront.getZ() + 0.5, 1.05);
                    }
                    continue;
                }
            }

            if (ROLE_CLERIC_UNIT.equals(role)) {
                boolean hasOrder = !mob.getPersistentData().getString("onekingdown_order").orElse("").isEmpty();
                boolean busyHealing = tickClericHealing(overworld, kingdom, general, mob, hasOrder);
                if (busyHealing && !hasOrder) continue;
            }

            if (!isCombatantRole(role) && !ROLE_BUILDER_UNIT.equals(role)) continue;
            Mob guard = mob;
            if (guard.getTarget() != null && guard.getTarget().isAlive()) continue;

            CompoundTag data = guard.getPersistentData();
            String order = data.getString("onekingdown_order").orElse("");
            if (order.isEmpty()) continue;

            switch (order) {
                case "FOLLOW_GENERAL" -> {
                    double distSq = guard.distanceToSqr(general);
                    boolean generalInAirOrMounted = general.isPassenger()
                            || !general.onGround()
                            || general.getAbilities().flying;
                    if (generalInAirOrMounted) {
                        break;
                    }
                    if (ROLE_CLERIC_UNIT.equals(role) && distSq > 28.0 * 28.0) {
                        int ty = findSafeStandingY(overworld, general.getBlockX() + 1, general.getBlockY() - 2, general.getBlockZ() + 1);
                        guard.teleportTo(general.getBlockX() + 1.5, ty, general.getBlockZ() + 1.5);
                    } else if (distSq > 4.0 * 4.0) {
                        moveNpcStepToward(overworld, guard, general.getX(), general.getY(), general.getZ(), 1.10);
                    }
                }
                case "SURROUND" -> {
                    int posOnPerimeter = data.getInt("onekingdown_patrol_pos").orElse(0);
                    int[] wp = getPerimeterPoint(kingdom, posOnPerimeter);
                    int ty = findSafeStandingY(overworld, wp[0], kingdom.centerY, wp[1]);

                    if (guard.distanceToSqr(wp[0] + 0.5, ty, wp[1] + 0.5) <= 5.5 * 5.5
                            || guard.getNavigation().isDone()) {
                        posOnPerimeter = (posOnPerimeter + 12) % perimeter;
                        data.putInt("onekingdown_patrol_pos", posOnPerimeter);
                        wp = getPerimeterPoint(kingdom, posOnPerimeter);
                        ty = findSafeStandingY(overworld, wp[0], kingdom.centerY, wp[1]);
                    }
                    moveNpcStepToward(overworld, guard, wp[0] + 0.5, ty, wp[1] + 0.5, 1.10);
                }
                case "KING", "GOTO_GENERAL" -> {
                    int tx = data.getInt("onekingdown_target_x").orElse(kingdom.centerX);
                    int ty = data.getInt("onekingdown_target_y").orElse(kingdom.centerY);
                    int tz = data.getInt("onekingdown_target_z").orElse(kingdom.centerZ);
                    if (guard.distanceToSqr(tx + 0.5, ty, tz + 0.5) > 3.5 * 3.5) {
                        moveNpcStepToward(overworld, guard, tx + 0.5, ty, tz + 0.5, 1.15);
                    }
                }
            }
        }

        aggroMonstersOntoCitizens(overworld, kingdom);
    }

    private static boolean tickClericHealing(ServerLevel overworld, KingdomData.Kingdom kingdom,
                                             ServerPlayer general, Mob cleric, boolean hasActiveOrder) {
        CompoundTag data = cleric.getPersistentData();
        int lv = Math.max(1, Math.min(5, data.getInt(TAG_LEVEL).orElse(1)));
        int cooldown = data.getInt(TAG_HEAL_COOLDOWN).orElse(0);
        if (cooldown > 0) {
            data.putInt(TAG_HEAL_COOLDOWN, cooldown - 1);
        }

        double searchRange = 14.0 + (lv * 3.0);
        AABB healBox = cleric.getBoundingBox().inflate(searchRange, 10.0, searchRange);

        LivingEntity bestTarget = null;
        float lowestRatio = 1.0f;

        if (general != null && general.isAlive() && !general.isSpectator()
                && general.level() == overworld
                && general.distanceToSqr(cleric) <= searchRange * searchRange
                && general.getHealth() < general.getMaxHealth()) {
            bestTarget = general;
            lowestRatio = general.getHealth() / general.getMaxHealth();
        }

        for (Entity e : overworld.getEntities((Entity) null, healBox, ent ->
                ent instanceof LivingEntity && ent.isAlive()
                        && kingdom.ownerUuid.equals(ent.getPersistentData().getString(TAG_OWNER).orElse("")))) {
            LivingEntity ally = (LivingEntity) e;
            if (ally.getHealth() >= ally.getMaxHealth()) continue;
            float ratio = ally.getHealth() / ally.getMaxHealth();
            if (ratio < lowestRatio) {
                lowestRatio = ratio;
                bestTarget = ally;
            }
        }

        if (bestTarget == null) {
            if (!hasActiveOrder) {
                BlockPos home = getNpcHomePos(cleric, kingdom.getChurchPos());
                if (cleric.distanceToSqr(home.getX() + 0.5, home.getY(), home.getZ() + 0.5) > 12.0 * 12.0) {
                    int hy = findSafeStandingY(overworld, home.getX() + 1, home.getY(), home.getZ());
                    moveNpcStepToward(overworld, cleric, home.getX() + 1.5, hy, home.getZ() + 0.5, 1.05);
                }
            }
            return false;
        }

        double distSq = cleric.distanceToSqr(bestTarget);
        if (!hasActiveOrder && distSq > 6.0 * 6.0) {
            moveNpcStepToward(overworld, cleric, bestTarget.getX(), bestTarget.getY(), bestTarget.getZ(), 1.15);
        }

        double castRange = 10.0 + lv;
        if (distSq <= castRange * castRange && data.getInt(TAG_HEAL_COOLDOWN).orElse(0) <= 0) {
            float healAmount = switch (lv) {
                case 1 -> 3.0f;
                case 2 -> 5.0f;
                case 3 -> 7.0f;
                case 4 -> 10.0f;
                default -> 14.0f;
            };
            int nextCd = switch (lv) {
                case 1 -> 5;
                case 2 -> 4;
                case 3 -> 3;
                default -> 2;
            };

            bestTarget.heal(healAmount);
            if (lv >= 3) {
                int regAmp = (lv >= 5) ? 1 : 0;
                int regTicks = (lv >= 4) ? 100 : 60;
                bestTarget.addEffect(new MobEffectInstance(MobEffects.REGENERATION, regTicks, regAmp, false, true));
            }

            cleric.getLookControl().setLookAt(bestTarget.getX(), bestTarget.getEyeY(), bestTarget.getZ());
            cleric.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);

            overworld.sendParticles(ParticleTypes.HEART,
                    bestTarget.getX(), bestTarget.getY() + bestTarget.getBbHeight() + 0.3, bestTarget.getZ(),
                    5, 0.35, 0.25, 0.35, 0.02);
            overworld.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                    cleric.getX(), cleric.getY() + 1.2, cleric.getZ(),
                    4, 0.3, 0.3, 0.3, 0.05);
            overworld.playSound(null, bestTarget.blockPosition(),
                    SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.NEUTRAL, 0.45f, 1.5f);

            data.putInt(TAG_HEAL_COOLDOWN, nextCd);
        }
        return true;
    }

    private static void aggroMonstersOntoCitizens(ServerLevel overworld, KingdomData.Kingdom kingdom) {
        AABB territory = new AABB(
                kingdom.getMinX() - 24, kingdom.centerY - 20, kingdom.getMinZ() - 24,
                kingdom.getMaxX() + 24, kingdom.centerY + 50, kingdom.getMaxZ() + 24
        );

        List<LivingEntity> vulnerableCitizens = new java.util.ArrayList<>();
        for (Entity e : overworld.getEntities((Entity) null, territory, ent ->
                ent instanceof LivingEntity && ent.isAlive()
                        && kingdom.ownerUuid.equals(ent.getPersistentData().getString(TAG_OWNER).orElse("")))) {
            String role = e.getPersistentData().getString(TAG_ROLE).orElse("");
            if (ROLE_MINER_UNIT.equals(role) || ROLE_FARMER_UNIT.equals(role)
                    || ROLE_LUMBERJACK_UNIT.equals(role) || ROLE_CLERIC_UNIT.equals(role)) {
                vulnerableCitizens.add((LivingEntity) e);
            }
        }
        if (vulnerableCitizens.isEmpty()) return;

        for (Monster monster : overworld.getEntitiesOfClass(Monster.class, territory, Monster::isAlive)) {
            if (monster.getTarget() != null && monster.getTarget().isAlive()) continue;

            LivingEntity closest = null;
            double closestDistSq = 18.0 * 18.0;
            for (LivingEntity citizen : vulnerableCitizens) {
                double dSq = monster.distanceToSqr(citizen);
                if (dSq < closestDistSq) {
                    closestDistSq = dSq;
                    closest = citizen;
                }
            }
            if (closest != null) {
                monster.setTarget(closest);
            }
        }
    }

    private static int[] getPerimeterPoint(KingdomData.Kingdom kingdom, int posOnPerimeter) {
        int minX = kingdom.getMinX() + 5;
        int maxX = kingdom.getMaxX() - 5;
        int minZ = kingdom.getMinZ() + 5;
        int maxZ = kingdom.getMaxZ() - 5;
        int sideLen = Math.max(1, maxX - minX);
        int perimeter = sideLen * 4;
        int p = Math.floorMod(posOnPerimeter, perimeter);

        if (p < sideLen) {
            return new int[]{minX + p, minZ};
        } else if (p < sideLen * 2) {
            return new int[]{maxX, minZ + (p - sideLen)};
        } else if (p < sideLen * 3) {
            return new int[]{maxX - (p - sideLen * 2), maxZ};
        } else {
            return new int[]{minX, maxZ - (p - sideLen * 3)};
        }
    }

    public static void moveNpcStepToward(ServerLevel level, Mob npc, double tx, double ty, double tz, double speed) {
        double dx = tx - npc.getX();
        double dz = tz - npc.getZ();
        double dist = Math.hypot(dx, dz);

        if (dist > 20.0) {
            double ratio = 20.0 / dist;
            int stepX = (int) Math.round(npc.getX() + dx * ratio);
            int stepZ = (int) Math.round(npc.getZ() + dz * ratio);
            int stepY = findSafeStandingY(level, stepX, npc.getBlockY() - 3, stepZ);
            npc.getNavigation().moveTo(stepX + 0.5, stepY, stepZ + 0.5, speed);
        } else {
            npc.getNavigation().moveTo(tx, ty, tz, speed);
        }
    }
}
