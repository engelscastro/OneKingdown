package grouponekingdown.onekingdown.structure;

import grouponekingdown.onekingdown.kingdom.KingDialoguePose;
import grouponekingdown.onekingdown.kingdom.KingdomData;
import grouponekingdown.onekingdown.kingdom.KingdomManager;
import grouponekingdown.onekingdown.kingdom.HealthBarHelper;
import grouponekingdown.onekingdown.kingdom.KingdomNpcManager;
import grouponekingdown.onekingdown.network.KingDialoguePayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class StructureHealthManager {
    private static final int FAST_BLOCK_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final int MAX_CLEAR_HEIGHT = 45;
    private static final int CLEAR_MARGIN = 2;
    private static final int REPAIR_PER_SECOND = 15;
    private static final Set<String> activeRepairKingdoms = new HashSet<>();
    private static final String TAG_STRUCT_BAR_OWNER = "onekingdown_struct_bar_owner";
    private static final String TAG_STRUCT_BAR_KEY = "onekingdown_struct_bar_key";

    private StructureHealthManager() {}

    public static boolean isCoreStructureDestroyed(KingdomData.Kingdom kingdom, String name) {
        if (kingdom == null || kingdom.coreStructures == null) return false;
        for (KingdomData.OccupiedArea area : kingdom.coreStructures) {
            if (name.equalsIgnoreCase(area.name)) {
                return area.destroyed;
            }
        }
        return false;
    }

    public static void ensureCoreStructures(KingdomData.Kingdom kingdom) {
        if (kingdom.coreStructures == null) {
            kingdom.coreStructures = new ArrayList<>();
        }
        if (!kingdom.coreStructures.isEmpty()) {
            for (KingdomData.OccupiedArea area : kingdom.coreStructures) {
                if (area.baseY <= 0) {
                    area.baseY = kingdom.centerY;
                }
                if ("Castelo".equals(area.name)) {
                    expandBounds(area, kingdom.getCenterPos(), 16);
                    if (!area.destroyed) {
                        int expected = KingdomData.Kingdom.computeDefaultStructureHp("Castelo", kingdom.currentTier);
                        if (area.maxHp < expected) {
                            int diff = expected - area.maxHp;
                            area.maxHp = expected;
                            area.hp = Math.min(area.maxHp, area.hp + diff);
                        }
                    }
                } else if ("Quartel".equals(area.name)) {
                    expandBounds(area, kingdom.getBarracksPos(), 13);
                } else if ("Mina".equals(area.name)) {
                    expandBounds(area, kingdom.getMinePos(), 13);
                } else if ("Fazenda".equals(area.name)) {
                    expandBounds(area, kingdom.getFarmPos(), 14);
                } else if ("Carpintaria".equals(area.name)) {
                    expandBounds(area, kingdom.getCarpenterPos(), 13);
                }
            }
            return;
        }

        addCore(kingdom, "Castelo", kingdom.getCenterPos(), 16,
                KingdomData.Kingdom.computeDefaultStructureHp("Castelo", kingdom.currentTier));
        addCore(kingdom, "Quartel", kingdom.getBarracksPos(), 13, 300);
        addCore(kingdom, "Mina", kingdom.getMinePos(), 13, 220);
        addCore(kingdom, "Fazenda", kingdom.getFarmPos(), 14, 220);
        addCore(kingdom, "Carpintaria", kingdom.getCarpenterPos(), 13, 220);
    }

    private static void expandBounds(KingdomData.OccupiedArea area, BlockPos center, int radius) {
        area.minX = Math.min(area.minX, center.getX() - radius);
        area.maxX = Math.max(area.maxX, center.getX() + radius);
        area.minZ = Math.min(area.minZ, center.getZ() - radius);
        area.maxZ = Math.max(area.maxZ, center.getZ() + radius);
    }

    private static void addCore(KingdomData.Kingdom kingdom, String name, BlockPos center, int radius, int maxHp) {
        kingdom.coreStructures.add(new KingdomData.OccupiedArea(
                name,
                center.getX() - radius, center.getX() + radius,
                center.getZ() - radius, center.getZ() + radius,
                kingdom.centerY, maxHp, true
        ));
    }

    public static List<KingdomData.OccupiedArea> getAllStructures(KingdomData.Kingdom kingdom) {
        ensureCoreStructures(kingdom);
        List<KingdomData.OccupiedArea> all = new ArrayList<>(kingdom.coreStructures);
        if (kingdom.builtStructures != null) {
            for (KingdomData.OccupiedArea area : kingdom.builtStructures) {
                if (area.maxHp <= 0) {
                    area.maxHp = KingdomData.Kingdom.computeDefaultStructureHp(area.name, kingdom.currentTier);
                    if (!area.destroyed && area.hp <= 0) {
                        area.hp = area.maxHp;
                    }
                }
                if (area.baseY <= 0) {
                    area.baseY = kingdom.centerY;
                }
                all.add(area);
            }
        }
        return all;
    }

    public static KingdomData.OccupiedArea findNearestAliveStructure(KingdomData.Kingdom kingdom, BlockPos fromPos) {
        KingdomData.OccupiedArea best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (KingdomData.OccupiedArea area : getAllStructures(kingdom)) {
            if (area.destroyed || area.hp <= 0) continue;
            double dSq = distanceSqToArea(area, fromPos.getX(), fromPos.getZ());
            if (dSq < bestDistSq) {
                bestDistSq = dSq;
                best = area;
            }
        }
        return best;
    }

    public static double distanceSqToArea(KingdomData.OccupiedArea area, double x, double z) {
        double clampedX = Math.max(area.minX, Math.min(x, area.maxX + 1.0));
        double clampedZ = Math.max(area.minZ, Math.min(z, area.maxZ + 1.0));
        double dx = x - clampedX;
        double dz = z - clampedZ;
        return dx * dx + dz * dz;
    }

    public static BlockPos getClosestEdgePoint(KingdomData.OccupiedArea area, double x, double z) {
        int cx = (int) Math.round(Math.max(area.minX, Math.min(x, area.maxX)));
        int cz = (int) Math.round(Math.max(area.minZ, Math.min(z, area.maxZ)));
        return new BlockPos(cx, area.baseY + 1, cz);
    }

    public static BlockPos getClosestSolidBlock(ServerLevel level, KingdomData.OccupiedArea area, double x, double z) {
        int baseY = area.baseY;
        BlockPos.MutableBlockPos mPos = new BlockPos.MutableBlockPos();
        BlockPos bestPos = null;
        double bestDistSq = Double.MAX_VALUE;

        for (int bx = area.minX; bx <= area.maxX; bx++) {
            for (int bz = area.minZ; bz <= area.maxZ; bz++) {
                if (!level.hasChunk(bx >> 4, bz >> 4)) continue;

                double dx = (bx + 0.5) - x;
                double dz = (bz + 0.5) - z;
                double dSq = dx * dx + dz * dz;
                if (dSq >= bestDistSq) continue;

                for (int dy = 1; dy <= 3; dy++) {
                    mPos.set(bx, baseY + dy, bz);
                    BlockState st = level.getBlockState(mPos);
                    if (!st.isAir() && st.getFluidState().isEmpty() && !st.canBeReplaced()
                            && !st.getCollisionShape(level, mPos).isEmpty()) {
                        bestDistSq = dSq;
                        bestPos = mPos.immutable();
                        break;
                    }
                }
            }
        }

        return bestPos != null ? bestPos : getClosestEdgePoint(area, x, z);
    }

    public static void damageStructure(ServerLevel level, KingdomData.Kingdom kingdom,
                                       KingdomData.OccupiedArea area, int damage, Mob attacker) {
        if (area == null || area.destroyed || area.hp <= 0 || damage <= 0) return;

        int prevHp = area.hp;
        area.hp = Math.max(0, area.hp - damage);

        BlockPos hitPos = attacker != null
                ? getClosestSolidBlock(level, area, attacker.getX(), attacker.getZ())
                : new BlockPos(area.getCenterX(), area.baseY + 2, area.getCenterZ());

        level.playSound(null, hitPos, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.BLOCKS, 0.85f, 0.85f);
        level.sendParticles(ParticleTypes.CRIT, hitPos.getX() + 0.5, hitPos.getY() + 1.0, hitPos.getZ() + 0.5,
                6, 0.4, 0.5, 0.4, 0.08);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, hitPos.getX() + 0.5, hitPos.getY() + 1.2, hitPos.getZ() + 0.5,
                3, 0.3, 0.3, 0.3, 0.02);

        ServerPlayer owner = resolveOwner(level, kingdom);
        if (owner != null) {
            int half = area.maxHp / 2;
            if (prevHp > half && area.hp <= half && area.hp > 0) {
                owner.sendSystemMessage(Component.literal(
                        "§e[ESTRUTURA] §c" + area.name + " §eestá sob ataque! Sangue: §f" + area.hp + "/" + area.maxHp
                ));
            }
        }

        if (area.hp <= 0) {
            collapseToFloorOnly(level, kingdom, area);
        }

        KingdomManager km = KingdomManager.get();
        if (km != null) {
            km.saveToDisk();
        }
    }

    private static void collapseToFloorOnly(ServerLevel level, KingdomData.Kingdom kingdom, KingdomData.OccupiedArea area) {
        area.destroyed = true;
        area.hp = 0;

        int baseY = area.baseY > 0 ? area.baseY : kingdom.centerY;
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState ruinFloor = Blocks.COBBLESTONE.defaultBlockState();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        int clearMinX = area.minX - CLEAR_MARGIN;
        int clearMaxX = area.maxX + CLEAR_MARGIN;
        int clearMinZ = area.minZ - CLEAR_MARGIN;
        int clearMaxZ = area.maxZ + CLEAR_MARGIN;

        for (int x = clearMinX; x <= clearMaxX; x++) {
            for (int z = clearMinZ; z <= clearMaxZ; z++) {
                level.getChunk(x >> 4, z >> 4);

                for (int y = baseY + MAX_CLEAR_HEIGHT; y >= baseY + 1; y--) {
                    pos.set(x, y, z);
                    if (!level.getBlockState(pos).isAir()) {
                        level.removeBlockEntity(pos);
                        level.setBlock(pos, air, FAST_BLOCK_FLAGS);
                    }
                }

                if (x >= area.minX && x <= area.maxX && z >= area.minZ && z <= area.maxZ) {
                    pos.set(x, baseY, z);
                    if (level.getBlockState(pos).isAir()) {
                        level.setBlock(pos, ruinFloor, FAST_BLOCK_FLAGS);
                    }
                }
            }
        }

        BlockPos center = new BlockPos(area.getCenterX(), baseY + 2, area.getCenterZ());
        level.playSound(null, center, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 1.0f, 0.8f);
        level.sendParticles(ParticleTypes.EXPLOSION, center.getX() + 0.5, center.getY(), center.getZ() + 0.5,
                8, 2.5, 1.5, 2.5, 0.05);

        String lower = area.name != null ? area.name.toLowerCase() : "";
        if (lower.contains("casa") || lower.contains("house")) {
            kingdom.bonusCitizens = Math.max(0, kingdom.bonusCitizens - 5);
        } else if (lower.contains("igreja")) {
            kingdom.hasChurch = false;
        } else if (lower.contains("mago")) {
            kingdom.hasMageTower = false;
        }

        ServerPlayer owner = resolveOwner(level, kingdom);
        if (owner != null) {
            owner.sendSystemMessage(Component.literal(
                    "§4§l[DESTRUÍDA] §cA estrutura §e" + area.name + " §cfoi reduzida ao chão! (Não pode mais ser reparada pelo Construtor)"
            ));
            PacketDistributor.sendToPlayer(owner, KingDialoguePayload.of(
                    KingDialoguePose.EMERGENCY,
                    "Estrutura Destruída!",
                    area.name + " caiu em combate! Apenas o piso restou.",
                    100
            ));
            KingdomManager km = KingdomManager.get();
            if (km != null) {
                km.sendHudSnapshot(level, owner, kingdom, false);
            }
        }
    }

    public static void requestRepair(ServerLevel level, ServerPlayer player, KingdomData.Kingdom kingdom) {
        boolean hasDamaged = false;
        for (KingdomData.OccupiedArea area : getAllStructures(kingdom)) {
            if (!area.destroyed && area.hp > 0 && area.hp < area.maxHp) {
                hasDamaged = true;
                break;
            }
        }
        if (!hasDamaged) {
            player.sendSystemMessage(Component.literal(
                    "§6[Construtor] §fNenhuma estrutura danificada disponível para reparo (estruturas com 0 de sangue não podem ser reparadas)."
            ));
            return;
        }
        activeRepairKingdoms.add(kingdom.ownerUuid);
        player.sendSystemMessage(Component.literal(
                "§6[Construtor] §aOrdem recebida! Indo reparar as estruturas danificadas do reino."
        ));
    }

    public static void tickBuilderRepair(ServerLevel level, KingdomData.Kingdom kingdom) {
        if (!activeRepairKingdoms.contains(kingdom.ownerUuid)) return;

        KingdomData.OccupiedArea damaged = null;
        for (KingdomData.OccupiedArea area : getAllStructures(kingdom)) {
            if (!area.destroyed && area.hp > 0 && area.hp < area.maxHp) {
                damaged = area;
                break;
            }
        }
        if (damaged == null) {
            activeRepairKingdoms.remove(kingdom.ownerUuid);
            return;
        }

        Mob builder = KingdomNpcManager.getOrSpawnBuilder(level, kingdom);
        if (builder == null || !builder.isAlive()) return;

        double distSq = distanceSqToArea(damaged, builder.getX(), builder.getZ());
        BlockPos edge = getClosestEdgePoint(damaged, builder.getX(), builder.getZ());

        if (distSq > 6.0 * 6.0) {
            int safeY = KingdomNpcManager.findSafeStandingY(level, edge.getX(), damaged.baseY - 1, edge.getZ());
            KingdomNpcManager.moveNpcStepToward(level, builder, edge.getX() + 0.5, safeY, edge.getZ() + 0.5, 1.15);
            return;
        }

        damaged.hp = Math.min(damaged.maxHp, damaged.hp + REPAIR_PER_SECOND);
        builder.getLookControl().setLookAt(edge.getX() + 0.5, edge.getY() + 1.0, edge.getZ() + 0.5);
        builder.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
        level.playSound(null, edge, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.6f, 1.1f);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, edge.getX() + 0.5, edge.getY() + 1.5, edge.getZ() + 0.5,
                4, 0.5, 0.5, 0.5, 0.02);

        if (damaged.hp >= damaged.maxHp) {
            ServerPlayer owner = resolveOwner(level, kingdom);
            if (owner != null) {
                owner.sendSystemMessage(Component.literal(
                        "§a[Construtor] Reparo de §e" + damaged.name + " §aconcluído (" + damaged.hp + "/" + damaged.maxHp + ")!"
                ));
            }
            KingdomManager km = KingdomManager.get();
            if (km != null) km.saveToDisk();
        }
    }

    private static String getStructureBarKey(KingdomData.OccupiedArea area) {
        return (area.name != null ? area.name : "Estrutura") + "_" + area.minX + "_" + area.minZ;
    }

    private static double getStructureBarY(ServerLevel level, KingdomData.OccupiedArea area, int defaultBaseY) {
        int baseY = area.baseY > 0 ? area.baseY : defaultBaseY;
        int maxTopY = baseY + 6;
        int capY = baseY + 42;

        // Mede a altura real do telhado dentro da area da estrutura (passo de 2 blocos para performance)
        for (int x = area.minX; x <= area.maxX; x += 2) {
            for (int z = area.minZ; z <= area.maxZ; z += 2) {
                if (!level.hasChunk(x >> 4, z >> 4)) continue;
                int topY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (topY > maxTopY && topY <= capY) {
                    maxTopY = topY;
                }
            }
        }
        return maxTopY + 1.5;
    }

    public static void syncStructureHealthBars(ServerLevel level, KingdomData.Kingdom kingdom) {
        AABB box = new AABB(
                kingdom.getMinX() - 16, kingdom.centerY - 64, kingdom.getMinZ() - 16,
                kingdom.getMaxX() + 16, kingdom.centerY + 80, kingdom.getMaxZ() + 16
        );

        java.util.Map<String, Entity> existingBars = new java.util.HashMap<>();
        for (Entity e : level.getEntities((Entity) null, box, ent ->
                ent.isAlive() && kingdom.ownerUuid.equals(ent.getPersistentData().getString(TAG_STRUCT_BAR_OWNER).orElse("")))) {
            String key = e.getPersistentData().getString(TAG_STRUCT_BAR_KEY).orElse("");
            if (key.isEmpty() || existingBars.containsKey(key)) {
                e.discard();
            } else {
                existingBars.put(key, e);
            }
        }

        Set<String> activeKeys = new HashSet<>();
        for (KingdomData.OccupiedArea area : getAllStructures(kingdom)) {
            if (area.destroyed || area.hp <= 0) continue;

            String baseKey = getStructureBarKey(area);
            String nameKey = baseKey + "_name";
            String hpKey = baseKey + "_hp";
            activeKeys.add(nameKey);
            activeKeys.add(hpKey);

            double x = area.getCenterX() + 0.5;
            double y = getStructureBarY(level, area, kingdom.centerY);
            double z = area.getCenterZ() + 0.5;

            if ("Castelo".equalsIgnoreCase(area.name)) {
                int baseY = area.baseY > 0 ? area.baseY : kingdom.centerY;
                int frontOffset = switch (area.level) {
                    case 1 -> 8;
                    case 2 -> 10;
                    case 3 -> 12;
                    case 4 -> 15;
                    default -> 18;
                };
                z = area.getCenterZ() - frontOffset + 0.5;
                y = baseY + 9.0;
            }

            String nameLabel = "§6§l" + area.name;
            String hpLabel = HealthBarHelper.buildBar(area.hp, area.maxHp, 10);

            upsertStructureMarker(level, kingdom, existingBars, nameKey, x, y, z, nameLabel);
            upsertStructureMarker(level, kingdom, existingBars, hpKey, x, y + 0.35, z, hpLabel);
        }

        for (java.util.Map.Entry<String, Entity> entry : existingBars.entrySet()) {
            if (!activeKeys.contains(entry.getKey())) {
                entry.getValue().discard();
            }
        }
    }

    private static void upsertStructureMarker(ServerLevel level, KingdomData.Kingdom kingdom,
                                              java.util.Map<String, Entity> existingBars,
                                              String key, double x, double y, double z, String label) {
        Entity bar = existingBars.get(key);
        if (bar == null) {
            EntityType<?> standType = BuiltInRegistries.ENTITY_TYPE.getValue(
                    Identifier.fromNamespaceAndPath("minecraft", "armor_stand"));
            bar = standType.create(level, EntitySpawnReason.COMMAND);
            if (bar != null) {
                bar.setPos(x, y, z);
                bar.setInvisible(true);
                bar.setNoGravity(true);
                HealthBarHelper.shrinkMarkerStand(bar);
                bar.setCustomName(Component.literal(label));
                bar.setCustomNameVisible(true);
                bar.getPersistentData().putString(TAG_STRUCT_BAR_OWNER, kingdom.ownerUuid);
                bar.getPersistentData().putString(TAG_STRUCT_BAR_KEY, key);
                bar.getPersistentData().putBoolean(KingdomNpcManager.TAG_PROTECTED, true);
                level.addFreshEntity(bar);
            }
        } else {
            bar.setNoGravity(true);
            bar.setInvisible(true);
            if (bar.distanceToSqr(x, y, z) > 0.25) {
                bar.teleportTo(x, y, z);
            }
            HealthBarHelper.shrinkMarkerStand(bar);
            if (!bar.hasCustomName() || !label.equals(bar.getCustomName().getString())) {
                bar.setCustomName(Component.literal(label));
            }
            bar.setCustomNameVisible(true);
        }
    }

    private static ServerPlayer resolveOwner(ServerLevel level, KingdomData.Kingdom kingdom) {
        try {
            return level.getServer().getPlayerList().getPlayer(UUID.fromString(kingdom.ownerUuid));
        } catch (Exception e) {
            return null;
        }
    }
}





