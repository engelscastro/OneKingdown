package grouponekingdown.onekingdown.kingdom;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class HealthBarHelper {
    public static final String TAG_ENTITY_BAR = "onekingdown_entity_hp_bar";
    public static final String TAG_ENTITY_BAR_PARENT = "onekingdown_entity_hp_parent";

    private static final Map<UUID, UUID> ENTITY_TO_BAR = new HashMap<>();

    private HealthBarHelper() {}

    public static String buildBar(int hp, int maxHp, int segments) {
        int safeMax = Math.max(1, maxHp);
        int safeHp = Math.max(0, Math.min(hp, safeMax));
        float ratio = (float) safeHp / safeMax;
        int filled = Math.round(ratio * segments);

        String color = ratio > 0.6f ? "§a" : (ratio > 0.3f ? "§e" : "§c");
        StringBuilder sb = new StringBuilder();
        sb.append(color).append("[");
        for (int i = 0; i < segments; i++) {
            sb.append(i < filled ? "█" : "§8░" + color);
        }
        sb.append(color).append("] §f").append(safeHp).append("/").append(safeMax);
        return sb.toString();
    }

    public static void shrinkMarkerStand(Entity stand) {
        if (stand instanceof LivingEntity living) {
            var scale = living.getAttribute(Attributes.SCALE);
            if (scale != null) {
                scale.setBaseValue(0.01);
            }
        }
    }

    public static void updateEntityHealthBar(LivingEntity entity) {
        if (entity == null || !entity.isAlive()) return;
        if (!(entity.level() instanceof ServerLevel level)) return;

        // Remove qualquer barra antiga que ainda esteja montada como passageiro (senao o MC esconde o nome)
        for (Entity passenger : java.util.List.copyOf(entity.getPassengers())) {
            if (passenger.getPersistentData().getBoolean(TAG_ENTITY_BAR).orElse(false)) {
                passenger.discard();
            }
        }

        CompoundTag data = entity.getPersistentData();
        String baseName = data.getString(KingdomNpcManager.TAG_BASE_NAME).orElse("");

        if (baseName.isEmpty()) {
            String raw = entity.hasCustomName()
                    ? entity.getCustomName().getString()
                    : entity.getType().getDescription().getString();
            int barIdx = raw.indexOf(" §a[");
            if (barIdx < 0) barIdx = raw.indexOf(" §e[");
            if (barIdx < 0) barIdx = raw.indexOf(" §c[");
            if (barIdx > 0) raw = raw.substring(0, barIdx).trim();

            int statusIdx = raw.indexOf(" [");
            if (statusIdx > 0) raw = raw.substring(0, statusIdx).trim();

            if (raw.isEmpty()) {
                raw = entity.getType().getDescription().getString();
            }
            baseName = raw;
            data.putString(KingdomNpcManager.TAG_BASE_NAME, baseName);
        }

        // 1. Mantem o nome da entidade visivel e limpo (nome + status)
        String statusSuffix = "";
        String role = data.getString(KingdomNpcManager.TAG_ROLE).orElse("");
        if (KingdomNpcManager.ROLE_GUARD_UNIT.equals(role)
                || KingdomNpcManager.ROLE_MAGE_UNIT.equals(role)
                || KingdomNpcManager.ROLE_HERO_UNIT.equals(role)) {
            String st = data.getString(KingdomNpcManager.TAG_STATUS).orElse("");
            statusSuffix = switch (st) {
                case KingdomNpcManager.STATUS_PATROLLING -> " §b[Patrulhando]";
                case KingdomNpcManager.STATUS_GUARDING -> " §e[Em Guarda]";
                default -> " §7[Ocioso]";
            };
        }

        String cleanName = baseName + statusSuffix;
        if (!entity.hasCustomName() || !cleanName.equals(entity.getCustomName().getString())) {
            entity.setCustomName(Component.literal(cleanName));
        }
        entity.setCustomNameVisible(true);

        // 2. Barra de sangue flutuando acima do nome (sem startRiding)
        int hp = (int) Math.ceil(entity.getHealth());
        int maxHp = (int) Math.ceil(entity.getMaxHealth());
        String barText = buildBar(hp, maxHp, 8);

        double barX = entity.getX();
        double barY = entity.getY() + entity.getBbHeight() + 0.30;
        double barZ = entity.getZ();

        Entity bar = null;
        UUID barUuid = ENTITY_TO_BAR.get(entity.getUUID());
        if (barUuid != null) {
            Entity candidate = level.getEntity(barUuid);
            if (candidate != null && candidate.isAlive()) {
                bar = candidate;
            }
        }

        if (bar == null) {
            EntityType<?> standType = BuiltInRegistries.ENTITY_TYPE.getValue(
                    Identifier.fromNamespaceAndPath("minecraft", "armor_stand"));
            bar = standType.create(level, EntitySpawnReason.COMMAND);
            if (bar != null) {
                bar.setPos(barX, barY, barZ);
                bar.setInvisible(true);
                bar.setNoGravity(true);
                shrinkMarkerStand(bar);
                bar.setCustomName(Component.literal(barText));
                bar.setCustomNameVisible(true);
                bar.getPersistentData().putBoolean(TAG_ENTITY_BAR, true);
                bar.getPersistentData().putString(TAG_ENTITY_BAR_PARENT, entity.getUUID().toString());
                bar.getPersistentData().putBoolean(KingdomNpcManager.TAG_PROTECTED, true);
                level.addFreshEntity(bar);
                ENTITY_TO_BAR.put(entity.getUUID(), bar.getUUID());
            }
        } else {
            shrinkMarkerStand(bar);
            bar.teleportTo(barX, barY, barZ);
            if (!bar.hasCustomName() || !barText.equals(bar.getCustomName().getString())) {
                bar.setCustomName(Component.literal(barText));
            }
            bar.setCustomNameVisible(true);
        }
    }

    public static void tickKingdomHealthBars(ServerLevel level, KingdomData.Kingdom kingdom) {
        AABB box = new AABB(
                kingdom.getMinX() - 64, kingdom.centerY - 30, kingdom.getMinZ() - 64,
                kingdom.getMaxX() + 64, kingdom.centerY + 80, kingdom.getMaxZ() + 64
        );

        // Remove barras orfas (quando o NPC ou invasor morreu ou saiu)
        for (Entity e : level.getEntities((Entity) null, box, ent ->
                ent.isAlive() && ent.getPersistentData().getBoolean(TAG_ENTITY_BAR).orElse(false))) {
            String parentStr = e.getPersistentData().getString(TAG_ENTITY_BAR_PARENT).orElse("");
            if (parentStr.isEmpty()) {
                e.discard();
                continue;
            }
            try {
                UUID parentUuid = UUID.fromString(parentStr);
                Entity parent = level.getEntity(parentUuid);
                if (parent == null || !parent.isAlive()) {
                    e.discard();
                    ENTITY_TO_BAR.remove(parentUuid);
                } else {
                    UUID mapped = ENTITY_TO_BAR.get(parentUuid);
                    if (mapped != null && !mapped.equals(e.getUUID())) {
                        e.discard();
                    } else {
                        ENTITY_TO_BAR.put(parentUuid, e.getUUID());
                    }
                }
            } catch (Exception ex) {
                e.discard();
            }
        }

        for (Entity e : level.getEntities((Entity) null, box, ent ->
                ent instanceof LivingEntity && ent.isAlive()
                        && kingdom.ownerUuid.equals(ent.getPersistentData().getString(KingdomNpcManager.TAG_OWNER).orElse("")))) {
            updateEntityHealthBar((LivingEntity) e);
        }
    }
    public static void tickSmoothBarPositions(ServerLevel level) {
        if (ENTITY_TO_BAR.isEmpty()) return;

        var it = ENTITY_TO_BAR.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            Entity parent = level.getEntity(entry.getKey());
            Entity bar = level.getEntity(entry.getValue());

            if (parent == null || !parent.isAlive()) {
                if (bar != null && bar.isAlive()) {
                    bar.discard();
                }
                it.remove();
                continue;
            }
            if (bar == null || !bar.isAlive()) {
                it.remove();
                continue;
            }

            double barX = parent.getX();
            double barY = parent.getY() + parent.getBbHeight() + 0.30;
            double barZ = parent.getZ();

            // So atualiza se o personagem realmente se mexeu (zero peso para NPCs parados)
            if (bar.distanceToSqr(barX, barY, barZ) > 0.0004) {
                bar.teleportTo(barX, barY, barZ);
            }
        }
    }

}
