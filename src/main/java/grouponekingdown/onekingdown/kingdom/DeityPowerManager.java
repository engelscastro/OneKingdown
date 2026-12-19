package grouponekingdown.onekingdown.kingdom;

import grouponekingdown.onekingdown.network.KingDialoguePayload;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class DeityPowerManager {

    private static final String TAG_TORM_HP_APPLIED = "onekingdown_torm_hp";
    private static final String TAG_MYSTRA_ENCH_APPLIED = "onekingdown_mystra_ench";
    public static final String TAG_SUMMON_UNTIL = "onekingdown_deity_summon_until";
    private static final long ACTIVE_COOLDOWN_TICKS = 60L * 20L; // 60 segundos
    private static final long HERO_RESPAWN_TICKS = 90L * 20L;    // 90 segundos

    private static final Map<UUID, Long> ERA4_COOLDOWNS = new HashMap<>();
    private static final Map<UUID, Long> HERO_RESPAWN_AT = new HashMap<>();
    private static int deitySecondCounter = 0;

    /**
     * Executado a cada 1 segundo (20 ticks) para cada reino ativo no servidor.
     */
    public static void tickKingdomDeity(ServerLevel overworld, KingdomData.Kingdom kingdom, ServerPlayer general) {
        tickHeroRespawn(overworld, kingdom, general);

        deitySecondCounter++;
        KingdomDeity deity = kingdom.getDeity();
        int tier = Math.max(1, kingdom.currentTier);
        long now = overworld.getGameTime();

        AABB territoryBox = new AABB(
                kingdom.getMinX(), kingdom.centerY - 15, kingdom.getMinZ(),
                kingdom.getMaxX() + 1, kingdom.centerY + 50, kingdom.getMaxZ() + 1
        );

        // Limpa lobos guardioes temporarios de Silvanus quando o tempo expira
        for (Entity e : overworld.getEntities((Entity) null, territoryBox.inflate(48), ent ->
                ent.isAlive() && ent.getPersistentData().getLong(TAG_SUMMON_UNTIL).orElse(0L) > 0L)) {
            long expires = e.getPersistentData().getLong(TAG_SUMMON_UNTIL).orElse(0L);
            if (now >= expires) {
                overworld.sendParticles(ParticleTypes.POOF, e.getX(), e.getY() + 0.5, e.getZ(), 8, 0.3, 0.3, 0.3, 0.02);
                e.discard();
            }
        }

        boolean generalInTerritory = general != null && general.isAlive()
                && general.level() == overworld
                && kingdom.contains(general.blockPosition());

        List<Mob> kingdomUnits = collectKingdomCombatUnits(overworld, kingdom, territoryBox.inflate(32));

        switch (deity) {
            case MYSTRA -> {
                // Era 1: Visao Noturna no territorio
                if (generalInTerritory) {
                    general.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 260, 0, true, false));
                }
                // Era 2: Garante encantamentos nos guardas
                if (tier >= 2) {
                    for (Mob unit : kingdomUnits) {
                        String role = unit.getPersistentData().getString(KingdomNpcManager.TAG_ROLE).orElse("");
                        if (KingdomNpcManager.ROLE_GUARD_UNIT.equals(role)) {
                            applyUnitDeityBonuses(overworld, kingdom, unit, role);
                        }
                    }
                }
                // Era 3: Raios arcanos periodicos perto do Castelo + Glowing
                if (tier >= 3 && deitySecondCounter % 5 == 0) {
                    AABB castleRange = new AABB(
                            kingdom.centerX - 28, kingdom.centerY - 10, kingdom.centerZ - 28,
                            kingdom.centerX + 28, kingdom.centerY + 35, kingdom.centerZ + 28
                    );
                    List<Monster> threats = overworld.getEntitiesOfClass(Monster.class, castleRange, Monster::isAlive);
                    if (!threats.isEmpty()) {
                        Monster target = threats.get(overworld.getRandom().nextInt(threats.size()));
                        LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(overworld, EntitySpawnReason.TRIGGERED);
                        if (bolt != null) {
                            bolt.setPos(target.getX(), target.getY(), target.getZ());
                            bolt.setVisualOnly(true);
                            overworld.addFreshEntity(bolt);
                        }
                        target.hurtServer(overworld, overworld.damageSources().magic(), 6.0f);
                        target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120, 0, false, true));
                    }
                }
            }
            case KELEMVOR -> {
                // Era 2: Fraqueza I em invasores dentro do territorio
                if (tier >= 2) {
                    for (Monster m : overworld.getEntitiesOfClass(Monster.class, territoryBox, Monster::isAlive)) {
                        m.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, true, true));
                    }
                }
            }
            case SILVANUS -> {
                // Era 1: Recupera fome lentamente no territorio
                if (generalInTerritory && deitySecondCounter % 4 == 0 && general.getFoodData().needsFood()) {
                    general.getFoodData().eat(1, 0.2f);
                }
                // Era 2: Lentidao I em invasores e Regeneracao I no General dentro do reino
                if (tier >= 2) {
                    if (generalInTerritory) {
                        general.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 0, true, false));
                    }
                    for (Monster m : overworld.getEntitiesOfClass(Monster.class, territoryBox, Monster::isAlive)) {
                        m.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 0, true, true));
                    }
                }
            }
            case TEMPUS -> {
                // Era 2: Forca I permanente nos Guardas
                if (tier >= 2) {
                    for (Mob unit : kingdomUnits) {
                        String role = unit.getPersistentData().getString(KingdomNpcManager.TAG_ROLE).orElse("");
                        if (KingdomNpcManager.ROLE_GUARD_UNIT.equals(role)
                                || KingdomNpcManager.ROLE_HERO_UNIT.equals(role)) {
                            unit.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 60, 0, true, false));
                        }
                    }
                }
                // Era 3: Velocidade I e Resistencia I sempre que houver inimigos proximos
                if (tier >= 3) {
                    AABB threatBox = general != null
                            ? general.getBoundingBox().inflate(24.0)
                            : new AABB(kingdom.centerX - 28, kingdom.centerY - 10, kingdom.centerZ - 28,
                            kingdom.centerX + 28, kingdom.centerY + 30, kingdom.centerZ + 28);
                    boolean hasEnemiesNearby = !overworld.getEntitiesOfClass(Monster.class, threatBox, Monster::isAlive).isEmpty();
                    if (hasEnemiesNearby) {
                        if (general != null && general.isAlive()) {
                            general.addEffect(new MobEffectInstance(MobEffects.SPEED, 60, 0, true, false));
                            general.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 60, 0, true, false));
                        }
                        for (Mob unit : kingdomUnits) {
                            String role = unit.getPersistentData().getString(KingdomNpcManager.TAG_ROLE).orElse("");
                            if (KingdomNpcManager.ROLE_GUARD_UNIT.equals(role)
                                    || KingdomNpcManager.ROLE_HERO_UNIT.equals(role)) {
                                unit.addEffect(new MobEffectInstance(MobEffects.SPEED, 60, 0, true, false));
                                unit.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 60, 0, true, false));
                            }
                        }
                    }
                }
            }
            case TORM -> {
                // Era 1: +40% vida maxima no Rei e Guardas + regeneracao lenta fora de combate
                for (Mob unit : kingdomUnits) {
                    String role = unit.getPersistentData().getString(KingdomNpcManager.TAG_ROLE).orElse("");
                    if (KingdomNpcManager.ROLE_KING.equals(role)
                            || KingdomNpcManager.ROLE_GUARD_UNIT.equals(role)
                            || KingdomNpcManager.ROLE_HERO_UNIT.equals(role)) {
                        applyUnitDeityBonuses(overworld, kingdom, unit, role);
                        if (deitySecondCounter % 3 == 0 && unit.getHealth() < unit.getMaxHealth()
                                && unit.hurtTime == 0 && unit.getTarget() == null) {
                            unit.heal(1.0f);
                        }
                    }
                }
                // Era 2: Resistencia I no General, Guardas e Heroi dentro do territorio
                if (tier >= 2) {
                    if (generalInTerritory) {
                        general.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 60, 0, true, false));
                    }
                    for (Mob unit : kingdomUnits) {
                        String role = unit.getPersistentData().getString(KingdomNpcManager.TAG_ROLE).orElse("");
                        if ((KingdomNpcManager.ROLE_GUARD_UNIT.equals(role)
                                || KingdomNpcManager.ROLE_HERO_UNIT.equals(role))
                                && kingdom.contains(unit.blockPosition())) {
                            unit.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 60, 0, true, false));
                        }
                    }
                }
                // Era 3: Aura Purificadora perto do Castelo/Rei (fogo + recuo)
                if (tier >= 3 && deitySecondCounter % 3 == 0) {
                    AABB auraBox = new AABB(
                            kingdom.centerX - 18, kingdom.centerY - 6, kingdom.centerZ - 18,
                            kingdom.centerX + 18, kingdom.centerY + 24, kingdom.centerZ + 18
                    );
                    for (Monster m : overworld.getEntitiesOfClass(Monster.class, auraBox, Monster::isAlive)) {
                        m.igniteForSeconds(3.0f);
                        double dx = m.getX() - kingdom.centerX;
                        double dz = m.getZ() - kingdom.centerZ;
                        double dist = Math.max(0.5, Math.hypot(dx, dz));
                        m.push((dx / dist) * 0.45, 0.15, (dz / dist) * 0.45);
                        overworld.sendParticles(ParticleTypes.FLAME, m.getX(), m.getY() + 1.0, m.getZ(),
                                4, 0.25, 0.3, 0.25, 0.02);
                    }
                }
            }
        }
    }

    /**
     * Aplica bonus permanentes de divindade ao gerar ou sincronizar Rei e Guardas.
     */
    public static void applyUnitDeityBonuses(ServerLevel level, KingdomData.Kingdom kingdom, Mob mob, String role) {
        if (mob == null || !mob.isAlive()) return;
        KingdomDeity deity = kingdom.getDeity();
        int tier = Math.max(1, kingdom.currentTier);
        var data = mob.getPersistentData();

        // Torm Era 1+: +40% vida maxima para Rei e Guardas (aplicado uma unica vez)
        if (deity == KingdomDeity.TORM
                && (KingdomNpcManager.ROLE_KING.equals(role) || KingdomNpcManager.ROLE_GUARD_UNIT.equals(role))
                && !data.getBoolean(TAG_TORM_HP_APPLIED).orElse(false)) {
            var hpAttr = mob.getAttribute(Attributes.MAX_HEALTH);
            if (hpAttr != null) {
                double boosted = Math.round(hpAttr.getBaseValue() * 1.4);
                hpAttr.setBaseValue(boosted);
                mob.setHealth((float) boosted);
                data.putBoolean(TAG_TORM_HP_APPLIED, true);
            }
        }

        // Mystra Era 2+: Encanta arma e armadura dos Guardas (Nv.1)
        if (deity == KingdomDeity.MYSTRA && tier >= 2
                && KingdomNpcManager.ROLE_GUARD_UNIT.equals(role)
                && !data.getBoolean(TAG_MYSTRA_ENCH_APPLIED).orElse(false)) {
            var enchLookup = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);

            ItemStack mainHand = mob.getItemBySlot(EquipmentSlot.MAINHAND);
            if (!mainHand.isEmpty()) {
                var weaponEnchKey = mainHand.is(Items.BOW) ? Enchantments.POWER : Enchantments.SHARPNESS;
                enchLookup.get(weaponEnchKey).ifPresent(e -> mainHand.enchant(e, 1));
            }

            EquipmentSlot[] armorSlots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            enchLookup.get(Enchantments.PROTECTION).ifPresent(prot -> {
                for (EquipmentSlot slot : armorSlots) {
                    ItemStack armor = mob.getItemBySlot(slot);
                    if (!armor.isEmpty()) {
                        armor.enchant(prot, 1);
                    }
                }
            });

            data.putBoolean(TAG_MYSTRA_ENCH_APPLIED, true);
        }
    }

    /**
     * Bonus passivos de combate (Kelemvor Era 1 e Silvanus Era 3).
     */
    public static void onCombatIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;

        LivingEntity victim = event.getEntity();
        Entity attacker = event.getSource().getEntity();
        if (attacker == null) return;

        // 1. Kelemvor Era 1: +25% dano do General, Guardas ou Heroi contra monstros abaixo de 50% de vida
        if (victim instanceof Monster monster && monster.getHealth() < (monster.getMaxHealth() * 0.5f)) {
            Optional<KingdomData.Kingdom> attackerKingdom = findKingdomOfEntity(attacker);
            if (attackerKingdom.isPresent() && attackerKingdom.get().getDeity() == KingdomDeity.KELEMVOR) {
                event.setAmount(event.getAmount() * 1.25f);
            }
        }

        // 2. Silvanus Era 3: Espinhos da Floresta (reflete dano + Veneno I em monstros atacantes)
        if (attacker instanceof Monster attackerMonster && attackerMonster.isAlive()) {
            String msgId = event.getSource().getMsgId();
            if ("thorns".equals(msgId) || "magic".equals(msgId) || "indirectMagic".equals(msgId)) {
                return;
            }

            Optional<KingdomData.Kingdom> victimKingdom = findKingdomOfEntity(victim);
            if (victimKingdom.isPresent()) {
                KingdomData.Kingdom k = victimKingdom.get();
                if (k.getDeity() == KingdomDeity.SILVANUS && k.currentTier >= 3) {
                    float reflected = Math.max(2.0f, event.getAmount() * 0.25f);
                    attackerMonster.hurtServer(level, level.damageSources().thorns(victim), reflected);
                    attackerMonster.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0, false, true));
                    level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                            attackerMonster.getX(), attackerMonster.getY() + 1.0, attackerMonster.getZ(),
                            5, 0.3, 0.3, 0.3, 0.02);
                }
            }
        }
    }

    /**
     * Bonus ao abater monstros (Kelemvor Era 2 e Era 3).
     */
    public static void onMonsterKilled(ServerLevel overworld, Monster victim, Entity killer) {
        if (killer == null) return;
        Optional<KingdomData.Kingdom> kingdomOpt = findKingdomOfEntity(killer);
        if (kingdomOpt.isEmpty()) return;

        KingdomData.Kingdom kingdom = kingdomOpt.get();
        if (kingdom.getDeity() != KingdomDeity.KELEMVOR) return;

        // Era 2: 25% de chance de dropar ferro ou ouro extra
        if (kingdom.currentTier >= 2 && overworld.getRandom().nextFloat() < 0.25f) {
            ItemStack bonusDrop = overworld.getRandom().nextBoolean()
                    ? new ItemStack(Items.IRON_INGOT, 1)
                    : new ItemStack(Items.GOLD_INGOT, 1);
            ItemEntity dropEntity = new ItemEntity(overworld, victim.getX(), victim.getY() + 0.5, victim.getZ(), bonusDrop);
            overworld.addFreshEntity(dropEntity);
        }

        // Era 3: Colheita de Almas — cura o General, Guardas e Heroi proximos
        if (kingdom.currentTier >= 3) {
            try {
                UUID ownerId = UUID.fromString(kingdom.ownerUuid);
                ServerPlayer general = overworld.getServer().getPlayerList().getPlayer(ownerId);
                if (general != null && general.isAlive() && general.distanceToSqr(victim) <= 24.0 * 24.0) {
                    general.heal(3.0f);
                }
            } catch (IllegalArgumentException ignored) {
            }

            AABB healBox = victim.getBoundingBox().inflate(16.0);
            for (Entity e : overworld.getEntities((Entity) null, healBox, ent ->
                    ent instanceof Mob && ent.isAlive()
                            && kingdom.ownerUuid.equals(ent.getPersistentData().getString(KingdomNpcManager.TAG_OWNER).orElse(""))
                            && (KingdomNpcManager.ROLE_GUARD_UNIT.equals(ent.getPersistentData().getString(KingdomNpcManager.TAG_ROLE).orElse(""))
                            || KingdomNpcManager.ROLE_HERO_UNIT.equals(ent.getPersistentData().getString(KingdomNpcManager.TAG_ROLE).orElse(""))))) {
                ((Mob) e).heal(4.0f);
            }

            overworld.sendParticles(ParticleTypes.SOUL,
                    victim.getX(), victim.getY() + 0.8, victim.getZ(),
                    8, 0.35, 0.35, 0.35, 0.03);
        }
    }

    /**
     * Ativa o poder supremo da Era 4 (/reino poder).
     */
    public static void activateEra4Power(ServerLevel overworld, ServerPlayer player) {
        KingdomManager manager = KingdomManager.get();
        if (manager == null) return;

        Optional<KingdomData.Kingdom> kingdomOpt = manager.getKingdomByPlayer(player.getUUID());
        if (kingdomOpt.isEmpty()) {
            player.sendSystemMessage(Component.literal("§c[Divindade] Precisa de um reino ativo para invocar o poder divino!"));
            return;
        }
        KingdomData.Kingdom kingdom = kingdomOpt.get();
        KingdomDeity deity = kingdom.getDeity();

        if (!player.isCreative() && kingdom.currentTier < 4) {
            player.sendSystemMessage(Component.literal(
                    "§c[Divindade] O poder ativo de " + deity.chatColor + deity.displayName
                            + "§c é desbloqueado na §eEra 4§c (o seu reino está na Era " + kingdom.currentTier + ")."
            ));
            return;
        }

        long now = overworld.getGameTime();
        long readyAt = ERA4_COOLDOWNS.getOrDefault(player.getUUID(), 0L);
        if (!player.isCreative() && now < readyAt) {
            long remainingSec = Math.max(1L, (readyAt - now) / 20L);
            player.sendSystemMessage(Component.literal(
                    "§e[Divindade] Poder de " + deity.chatColor + deity.displayName
                            + "§e em recarga! Aguarde §f" + remainingSec + "s§e."
            ));
            return;
        }

        ERA4_COOLDOWNS.put(player.getUUID(), now + ACTIVE_COOLDOWN_TICKS);

        AABB areaBox = player.getBoundingBox().inflate(18.0);
        AABB kingdomBox = new AABB(
                kingdom.getMinX() - 32, kingdom.centerY - 20, kingdom.getMinZ() - 32,
                kingdom.getMaxX() + 32, kingdom.centerY + 60, kingdom.getMaxZ() + 32
        );
        List<Mob> allies = collectKingdomCombatUnits(overworld, kingdom, kingdomBox);

        String title;
        String speech;

        switch (deity) {
            case MYSTRA -> {
                title = "EXPLOSÃO DA TRAMA!";
                speech = "Mystra libera uma onda arcana devastadora sobre os inimigos!";
                List<Monster> enemies = overworld.getEntitiesOfClass(Monster.class, areaBox, Monster::isAlive);
                for (Monster m : enemies) {
                    m.hurtServer(overworld, overworld.damageSources().magic(), 10.0f);
                    m.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 140, 1, false, true));
                    double dx = m.getX() - player.getX();
                    double dz = m.getZ() - player.getZ();
                    double dist = Math.max(0.5, Math.hypot(dx, dz));
                    m.push((dx / dist) * 1.1, 0.35, (dz / dist) * 1.1);
                }
                overworld.sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY() + 1.0, player.getZ(),
                        45, 4.0, 1.5, 4.0, 0.4);
                overworld.playSound(null, player.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1.2f, 1.3f);
            }
            case KELEMVOR -> {
                title = "JULGAMENTO FINAL!";
                speech = "A balança de Kelemvor sentencia todos os inimigos próximos!";
                List<Monster> enemies = overworld.getEntitiesOfClass(Monster.class, areaBox, Monster::isAlive);
                for (Monster m : enemies) {
                    m.addEffect(new MobEffectInstance(MobEffects.WITHER, 140, 1, false, true));
                    if (m.getMaxHealth() <= 120.0f && m.getHealth() <= (m.getMaxHealth() * 0.25f)) {
                        m.hurtServer(overworld, overworld.damageSources().magic(), 999.0f);
                    }
                }
                overworld.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, player.getX(), player.getY() + 1.0, player.getZ(),
                        40, 4.0, 1.2, 4.0, 0.05);
                overworld.playSound(null, player.blockPosition(), SoundEvents.WITHER_AMBIENT, SoundSource.PLAYERS, 0.9f, 0.8f);
            }
            case SILVANUS -> {
                title = "CHAMADO SELVAGEM!";
                speech = "A floresta de Silvanus envia guardiões e restaura as forças do reino!";
                player.heal(8.0f);
                for (Mob ally : allies) {
                    if (ally.distanceToSqr(player) <= 28.0 * 28.0) {
                        ally.heal(8.0f);
                    }
                }
                List<Monster> nearbyEnemies = overworld.getEntitiesOfClass(Monster.class, areaBox, Monster::isAlive);
                for (int i = 0; i < 3; i++) {
                    Wolf wolf = EntityTypes.WOLF.create(overworld, EntitySpawnReason.COMMAND);
                    if (wolf == null) continue;
                    double angle = (2.0 * Math.PI * i) / 3.0;
                    double wx = player.getX() + Math.cos(angle) * 2.5;
                    double wz = player.getZ() + Math.sin(angle) * 2.5;
                    int wy = KingdomNpcManager.findSafeStandingY(overworld, (int) Math.floor(wx), player.getBlockY() - 2, (int) Math.floor(wz));
                    wolf.setPos(wx, wy, wz);
                    wolf.tame(player);
                    wolf.setCustomName(Component.literal("§2Guardião de Silvanus"));
                    wolf.setCustomNameVisible(true);
                    wolf.getPersistentData().putString(KingdomNpcManager.TAG_OWNER, kingdom.ownerUuid);
                    wolf.getPersistentData().putLong(TAG_SUMMON_UNTIL, now + 600L); // 30s
                    wolf.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 600, 0, false, false));
                    wolf.addEffect(new MobEffectInstance(MobEffects.SPEED, 600, 0, false, false));
                    if (!nearbyEnemies.isEmpty()) {
                        wolf.setTarget(nearbyEnemies.get(i % nearbyEnemies.size()));
                    }
                    overworld.addFreshEntity(wolf);
                }
                overworld.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 1.0, player.getZ(),
                        35, 3.0, 1.0, 3.0, 0.1);
                overworld.playSound(null, player.blockPosition(), SoundEvents.BONE_MEAL_USE, SoundSource.PLAYERS, 1.0f, 1.0f);
            }
            case TEMPUS -> {
                title = "GRITO DE GUERRA!";
                speech = "Tempus inflama o exército com fúria e vigor incomparáveis!";
                player.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 400, 1, false, true));
                player.addEffect(new MobEffectInstance(MobEffects.SPEED, 400, 1, false, true));
                player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 400, 1, false, true));
                for (Mob ally : allies) {
                    String role = ally.getPersistentData().getString(KingdomNpcManager.TAG_ROLE).orElse("");
                    if (KingdomNpcManager.ROLE_GUARD_UNIT.equals(role)
                            || KingdomNpcManager.ROLE_HERO_UNIT.equals(role)) {
                        ally.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 400, 1, false, true));
                        ally.addEffect(new MobEffectInstance(MobEffects.SPEED, 400, 1, false, true));
                        ally.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 400, 1, false, true));
                    }
                }
                overworld.sendParticles(ParticleTypes.CRIT, player.getX(), player.getY() + 1.2, player.getZ(),
                        40, 3.0, 1.0, 3.0, 0.2);
                overworld.playSound(null, player.blockPosition(), SoundEvents.RAID_HORN.value(), SoundSource.PLAYERS, 1.2f, 1.0f);
            }
            default -> { // TORM
                title = "ÉGIDE INABALÁVEL!";
                speech = "A luz de Torm restaura o Rei, o General e toda a Guarda Real!";
                player.setHealth(player.getMaxHealth());
                player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 400, 2, false, true));
                player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 200, 1, false, true));
                for (Mob ally : allies) {
                    String role = ally.getPersistentData().getString(KingdomNpcManager.TAG_ROLE).orElse("");
                    if (KingdomNpcManager.ROLE_KING.equals(role)
                            || KingdomNpcManager.ROLE_GUARD_UNIT.equals(role)
                            || KingdomNpcManager.ROLE_HERO_UNIT.equals(role)) {
                        ally.setHealth(ally.getMaxHealth());
                        ally.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 400, 2, false, true));
                        ally.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 200, 1, false, true));
                    }
                }
                overworld.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1.2, player.getZ(),
                        40, 3.0, 1.5, 3.0, 0.06);
                overworld.playSound(null, player.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.8f, 1.2f);
            }
        }

        PacketDistributor.sendToPlayer(player, KingDialoguePayload.of(
                KingDialoguePose.COMMAND,
                title,
                speech,
                90
        ));
    }

    public static void sendDeityOverview(ServerPlayer player, KingdomData.Kingdom kingdom) {
        KingdomDeity deity = kingdom.getDeity();
        int tier = Math.max(1, kingdom.currentTier);
        StringBuilder sb = new StringBuilder();
        sb.append(deity.chatColor).append("§l=== ").append(deity.displayName)
                .append(" — ").append(deity.domain).append(" (Era ").append(tier).append(") ===");
        for (int era = 1; era <= 4; era++) {
            String status = (tier >= era) ? "§a[ATIVO] " : "§8[Era " + era + "] ";
            sb.append("\n").append(status).append("§f").append(deity.getEraDescription(era));
        }
        sb.append("\n§7Herói: ").append(deity.chatColor).append(getHeroTitle(deity))
                .append(" §7(use §e/reino heroi§7 ou §e/reino heroi chamar§7)");
        sb.append("\n§7Use §e/reino poder§7 na Era 4 para acionar o poder ativo.");
        player.sendSystemMessage(Component.literal(sb.toString()));
    }

    public static String getHeroTitle(KingdomDeity deity) {
        return switch (deity) {
            case MYSTRA -> "Arquimago da Trama";
            case KELEMVOR -> "Juiz dos Mortos";
            case SILVANUS -> "Guardião Ancestral";
            case TEMPUS -> "Campeão da Guerra";
            case TORM -> "Paladino da Luz";
        };
    }

    public static void configureHeroForEra(ServerLevel level, KingdomData.Kingdom kingdom, Mob hero) {
        if (hero == null || !hero.isAlive()) return;
        KingdomDeity deity = kingdom.getDeity();
        int tier = Math.max(1, Math.min(5, kingdom.currentTier));

        double baseHp = switch (tier) {
            case 1 -> 60.0;
            case 2 -> 90.0;
            case 3 -> 130.0;
            case 4 -> 170.0;
            default -> 210.0;
        };
        if (deity == KingdomDeity.TORM) {
            baseHp = Math.round(baseHp * 1.35);
        }

        double baseDmg = switch (tier) {
            case 1 -> 7.0;
            case 2 -> 9.0;
            case 3 -> 12.0;
            case 4 -> 15.0;
            default -> 18.0;
        };
        if (deity == KingdomDeity.TEMPUS || deity == KingdomDeity.KELEMVOR) {
            baseDmg += 2.0;
        }

        double baseArmor = switch (tier) {
            case 1 -> 6.0;
            case 2 -> 10.0;
            case 3 -> 14.0;
            default -> 18.0;
        };
        if (deity == KingdomDeity.TORM) {
            baseArmor += 4.0;
        }

        var hpAttr = hero.getAttribute(Attributes.MAX_HEALTH);
        if (hpAttr != null && hpAttr.getBaseValue() != baseHp) {
            double oldMax = Math.max(1.0, hpAttr.getBaseValue());
            double ratio = hero.getHealth() / oldMax;
            hpAttr.setBaseValue(baseHp);
            hero.setHealth((float) Math.max(1.0, Math.min(baseHp, baseHp * ratio)));
        }

        var dmgAttr = hero.getAttribute(Attributes.ATTACK_DAMAGE);
        if (dmgAttr != null) {
            dmgAttr.setBaseValue(baseDmg);
        }

        var armorAttr = hero.getAttribute(Attributes.ARMOR);
        if (armorAttr != null) {
            armorAttr.setBaseValue(baseArmor);
        }

        // Arma iconica (sem armadura vanilla para nao tapar a skin 64x64 do Heroi)
        ItemStack mainWeapon = switch (deity) {
            case MYSTRA -> new ItemStack(Items.BLAZE_ROD);
            case KELEMVOR -> new ItemStack(tier >= 4 ? Items.NETHERITE_SWORD : (tier >= 3 ? Items.DIAMOND_SWORD : Items.IRON_SWORD));
            case SILVANUS, TEMPUS -> new ItemStack(tier >= 4 ? Items.NETHERITE_AXE : (tier >= 3 ? Items.DIAMOND_AXE : Items.IRON_AXE));
            case TORM -> new ItemStack(tier >= 4 ? Items.NETHERITE_SWORD : (tier >= 3 ? Items.DIAMOND_SWORD : Items.IRON_SWORD));
        };

        var enchLookup = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        if (deity == KingdomDeity.MYSTRA || deity == KingdomDeity.KELEMVOR || tier >= 2) {
            enchLookup.get(Enchantments.SHARPNESS).ifPresent(e -> mainWeapon.enchant(e, Math.min(3, tier)));
        }

        hero.setItemSlot(EquipmentSlot.MAINHAND, mainWeapon);
        if (deity == KingdomDeity.TORM) {
            hero.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        }

        String baseName = deity.chatColor + "§l" + getHeroTitle(deity) + " §7(Era " + tier + ")";
        hero.getPersistentData().putString(KingdomNpcManager.TAG_BASE_NAME, baseName);
        hero.getPersistentData().putInt(KingdomNpcManager.TAG_LEVEL, tier);
        KingdomNpcManager.setGuardStatus(hero, KingdomNpcManager.getGuardStatus(hero));
    }

    public static boolean isHeroRespawning(ServerLevel level, KingdomData.Kingdom kingdom) {
        try {
            UUID ownerId = UUID.fromString(kingdom.ownerUuid);
            long readyAt = HERO_RESPAWN_AT.getOrDefault(ownerId, 0L);
            return readyAt > 0L && level.getGameTime() < readyAt;
        } catch (IllegalArgumentException ignored) {
            return false;
        }
    }

    public static void onHeroDied(ServerLevel overworld, UUID ownerUuid) {
        long respawnAt = overworld.getGameTime() + HERO_RESPAWN_TICKS;
        HERO_RESPAWN_AT.put(ownerUuid, respawnAt);

        ServerPlayer player = overworld.getServer().getPlayerList().getPlayer(ownerUuid);
        KingdomManager manager = KingdomManager.get();
        if (player == null || manager == null) return;

        manager.getKingdomByPlayer(ownerUuid).ifPresent(kingdom -> {
            KingdomDeity deity = kingdom.getDeity();
            String heroName = getHeroTitle(deity);
            player.sendSystemMessage(Component.literal(
                    "§c[Herói] §f" + heroName + "§c caiu em batalha! Renascerá no Castelo em §e90s§c."
            ));
            PacketDistributor.sendToPlayer(player, KingDialoguePayload.of(
                    KingDialoguePose.COMMAND,
                    "HERÓI FERIDO!",
                    heroName + " recuou gravemente ferido e recuperará as forças no Castelo em 90 segundos!",
                    90
            ));
        });
    }

    private static void tickHeroRespawn(ServerLevel overworld, KingdomData.Kingdom kingdom, ServerPlayer general) {
        try {
            UUID ownerId = UUID.fromString(kingdom.ownerUuid);
            long readyAt = HERO_RESPAWN_AT.getOrDefault(ownerId, 0L);
            if (readyAt > 0L && overworld.getGameTime() >= readyAt) {
                HERO_RESPAWN_AT.remove(ownerId);
                Mob hero = KingdomNpcManager.spawnDeityHero(overworld, kingdom);
                if (hero != null && general != null) {
                    KingdomDeity deity = kingdom.getDeity();
                    String heroName = getHeroTitle(deity);
                    general.sendSystemMessage(Component.literal(
                            deity.chatColor + "§l[Herói] §f" + heroName + "§a renasceu no Castelo pronto para o combate!"
                    ));
                    PacketDistributor.sendToPlayer(general, KingDialoguePayload.of(
                            KingDialoguePose.NORMAL,
                            "HERÓI DE VOLTA!",
                            heroName + " recuperou as forças e aguarda as suas ordens no Castelo!",
                            90
                    ));
                }
            }
        } catch (IllegalArgumentException ignored) {
        }
    }

    public static void sendHeroStatus(ServerLevel overworld, ServerPlayer player, KingdomData.Kingdom kingdom, boolean callToPlayer) {
        KingdomDeity deity = kingdom.getDeity();
        String heroName = getHeroTitle(deity);

        if (isHeroRespawning(overworld, kingdom)) {
            long readyAt = HERO_RESPAWN_AT.getOrDefault(player.getUUID(), 0L);
            long sec = Math.max(1L, (readyAt - overworld.getGameTime()) / 20L);
            player.sendSystemMessage(Component.literal(
                    "§e[Herói] " + deity.chatColor + heroName + "§e está a recuperar forças no Castelo (§f" + sec + "s§e restantes)."
            ));
            return;
        }

        Mob hero = KingdomNpcManager.findLiveHero(overworld, kingdom);
        if (hero == null) {
            hero = KingdomNpcManager.spawnDeityHero(overworld, kingdom);
        }
        if (hero == null) return;

        if (callToPlayer) {
            int tx = player.getBlockX();
            int tz = player.getBlockZ();
            int ty = KingdomNpcManager.findSafeStandingY(overworld, tx, player.getBlockY() - 2, tz);
            hero.teleportTo(tx + 0.5, ty, tz + 0.5);
            hero.getPersistentData().putString("onekingdown_order", "FOLLOW_GENERAL");
            KingdomNpcManager.setGuardStatus(hero, KingdomNpcManager.STATUS_GUARDING);
            player.sendSystemMessage(Component.literal(
                    deity.chatColor + "§l[Herói] §f" + heroName + "§a chegou ao seu lado para o escoltar!"
            ));
            return;
        }

        player.sendSystemMessage(Component.literal(
                deity.chatColor + "§l=== " + heroName + " (" + deity.displayName + ") ===\n"
                        + "§7Era: §e" + kingdom.currentTier
                        + " §7| Vida: §c" + Math.round(hero.getHealth()) + "/" + Math.round(hero.getMaxHealth())
                        + " §7| Estado: §f" + KingdomNpcManager.getGuardStatus(hero) + "\n"
                        + "§7Use §e/reino heroi chamar§7 para o invocar imediatamente ao seu lado."
        ));
    }

    private static List<Mob> collectKingdomCombatUnits(ServerLevel level, KingdomData.Kingdom kingdom, AABB box) {
        List<Mob> result = new java.util.ArrayList<>();
        for (Entity e : level.getEntities((Entity) null, box, ent ->
                ent instanceof Mob && ent.isAlive()
                        && kingdom.ownerUuid.equals(ent.getPersistentData().getString(KingdomNpcManager.TAG_OWNER).orElse("")))) {
            result.add((Mob) e);
        }
        return result;
    }

    private static Optional<KingdomData.Kingdom> findKingdomOfEntity(Entity entity) {
        KingdomManager manager = KingdomManager.get();
        if (manager == null) return Optional.empty();
        if (entity instanceof ServerPlayer player) {
            return manager.getKingdomByPlayer(player.getUUID());
        }
        String ownerStr = entity.getPersistentData().getString(KingdomNpcManager.TAG_OWNER).orElse("");
        if (!ownerStr.isEmpty()) {
            try {
                return manager.getKingdomByPlayer(UUID.fromString(ownerStr));
            } catch (IllegalArgumentException ignored) {
            }
        }
        return Optional.empty();
    }
}
