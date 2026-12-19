package grouponekingdown.onekingdown.npc;

import grouponekingdown.onekingdown.kingdom.DeityPowerManager;
import grouponekingdown.onekingdown.kingdom.KingdomDeity;
import grouponekingdown.onekingdown.kingdom.KingdomNpcManager;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

public class DeityHeroEntity extends PathfinderMob implements RangedAttackMob {

    private int abilityCooldownTicks = 60;

    public DeityHeroEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 60.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.32D)
                .add(Attributes.ATTACK_DAMAGE, 7.0D)
                .add(Attributes.ARMOR, 6.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.35D)
                .add(Attributes.FOLLOW_RANGE, 28.0D);
    }

    public KingdomDeity getDeity() {
        EntityType<?> type = this.getType();
        if (type == ModEntities.HERO_KELEMVOR.get()) return KingdomDeity.KELEMVOR;
        if (type == ModEntities.HERO_SILVANUS.get()) return KingdomDeity.SILVANUS;
        if (type == ModEntities.HERO_TEMPUS.get()) return KingdomDeity.TEMPUS;
        if (type == ModEntities.HERO_TORM.get()) return KingdomDeity.TORM;
        return KingdomDeity.MYSTRA;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new RangedAttackGoal(this, 1.05D, 24, 18.0F) {
            @Override
            public boolean canUse() {
                return getDeity() == KingdomDeity.MYSTRA && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return getDeity() == KingdomDeity.MYSTRA && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.20D, true) {
            @Override
            public boolean canUse() {
                return getDeity() != KingdomDeity.MYSTRA && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return getDeity() != KingdomDeity.MYSTRA && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.85D));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Monster.class, true));
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel serverLevel) || !this.isAlive()) return;

        // Impede fogo amigo caso algum alvo aliado seja marcado por acidente
        LivingEntity currentTarget = this.getTarget();
        if (currentTarget != null && isSameKingdomAlly(currentTarget)) {
            this.setTarget(null);
            currentTarget = null;
        }

        if (abilityCooldownTicks > 0) {
            abilityCooldownTicks--;
        }

        if (currentTarget != null && currentTarget.isAlive() && abilityCooldownTicks <= 0) {
            double maxRange = (getDeity() == KingdomDeity.MYSTRA) ? 18.0D : 9.0D;
            if (this.distanceToSqr(currentTarget) <= maxRange * maxRange) {
                triggerSignatureAbility(serverLevel, currentTarget);
            }
        }
    }

    @Override
    public void performRangedAttack(LivingEntity target, float velocity) {
        if (!(this.level() instanceof ServerLevel serverLevel)) return;

        Vec3 from = this.getEyePosition();
        Vec3 to = target.getEyePosition();
        for (int i = 1; i <= 6; i++) {
            double t = i / 6.0;
            double px = from.x + (to.x - from.x) * t;
            double py = from.y + (to.y - from.y) * t;
            double pz = from.z + (to.z - from.z) * t;
            serverLevel.sendParticles(ParticleTypes.END_ROD, px, py, pz, 1, 0.05, 0.05, 0.05, 0.01);
        }

        float dmg = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE);
        target.hurtServer(serverLevel, serverLevel.damageSources().magic(), dmg);
        target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 80, 0, false, true));
        target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 0, false, true));

        this.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
        serverLevel.playSound(null, this.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.NEUTRAL, 0.7f, 1.4f);
    }

    private void triggerSignatureAbility(ServerLevel level, LivingEntity target) {
        KingdomDeity deity = getDeity();
        float baseDmg = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE);
        String ownerId = this.getPersistentData().getString(KingdomNpcManager.TAG_OWNER).orElse("");

        this.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);

        switch (deity) {
            case MYSTRA -> {
                // Nova Arcana (8s): explosao magica em area no alvo com Brilho e Lentidao II
                AABB area = target.getBoundingBox().inflate(4.5D);
                for (Monster m : level.getEntitiesOfClass(Monster.class, area, Monster::isAlive)) {
                    m.hurtServer(level, level.damageSources().magic(), baseDmg * 0.9f);
                    m.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 1, false, true));
                    m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120, 0, false, true));
                }
                level.sendParticles(ParticleTypes.ENCHANT, target.getX(), target.getY() + 1.0, target.getZ(),
                        24, 1.8, 0.8, 1.8, 0.25);
                level.playSound(null, target.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.NEUTRAL, 0.9f, 1.2f);
                abilityCooldownTicks = 160;
            }
            case KELEMVOR -> {
                // Marca do Julgamento (10s): Wither II em area + dano extra de execucao + cura
                AABB area = this.getBoundingBox().inflate(6.0D);
                for (Monster m : level.getEntitiesOfClass(Monster.class, area, Monster::isAlive)) {
                    m.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 1, false, true));
                    if (m.getHealth() <= m.getMaxHealth() * 0.5f) {
                        m.hurtServer(level, level.damageSources().magic(), baseDmg * 0.65f);
                    }
                }
                this.heal(4.0f);
                level.sendParticles(ParticleTypes.SOUL, this.getX(), this.getY() + 1.0, this.getZ(),
                        18, 1.8, 0.8, 1.8, 0.04);
                level.playSound(null, this.blockPosition(), SoundEvents.WITHER_AMBIENT, SoundSource.NEUTRAL, 0.6f, 0.9f);
                abilityCooldownTicks = 200;
            }
            case SILVANUS -> {
                // Raizes da Floresta (12s): Lentidao III + Veneno I, cura aliados e invoca ate 2 lobos temporarios
                AABB area = this.getBoundingBox().inflate(7.0D);
                for (Monster m : level.getEntitiesOfClass(Monster.class, area, Monster::isAlive)) {
                    m.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 2, false, true));
                    m.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 0, false, true));
                }

                this.heal(5.0f);
                ServerPlayer ownerPlayer = resolveOwnerPlayer(level, ownerId);
                if (ownerPlayer != null && ownerPlayer.isAlive() && ownerPlayer.distanceToSqr(this) <= 10.0 * 10.0) {
                    ownerPlayer.heal(5.0f);
                }
                for (Entity e : level.getEntities((Entity) null, area, ent ->
                        ent instanceof LivingEntity && ent.isAlive()
                                && !ownerId.isEmpty()
                                && ownerId.equals(ent.getPersistentData().getString(KingdomNpcManager.TAG_OWNER).orElse("")))) {
                    ((LivingEntity) e).heal(5.0f);
                }

                // Invoca ate 2 lobos guardioes temporarios (20s)
                long activeWolves = level.getEntities((Entity) null, this.getBoundingBox().inflate(24.0D), ent ->
                                ent instanceof Wolf && ent.isAlive()
                                        && ent.getPersistentData().getLong(DeityPowerManager.TAG_SUMMON_UNTIL).orElse(0L) > 0L
                                        && ownerId.equals(ent.getPersistentData().getString(KingdomNpcManager.TAG_OWNER).orElse("")))
                        .size();

                if (activeWolves < 2) {
                    int toSpawn = (int) (2 - activeWolves);
                    long expiresAt = level.getGameTime() + 400L;
                    for (int i = 0; i < toSpawn; i++) {
                        Wolf wolf = EntityTypes.WOLF.create(level, EntitySpawnReason.COMMAND);
                        if (wolf == null) continue;
                        double wx = this.getX() + (i == 0 ? 1.5 : -1.5);
                        double wz = this.getZ() + 1.0;
                        int wy = KingdomNpcManager.findSafeStandingY(level, (int) Math.floor(wx), this.getBlockY() - 2, (int) Math.floor(wz));
                        wolf.setPos(wx, wy, wz);
                        if (ownerPlayer != null) {
                            wolf.tame(ownerPlayer);
                        }
                        wolf.setCustomName(Component.literal("§2Lobo do Guardião"));
                        wolf.setCustomNameVisible(true);
                        wolf.getPersistentData().putString(KingdomNpcManager.TAG_OWNER, ownerId);
                        wolf.getPersistentData().putLong(DeityPowerManager.TAG_SUMMON_UNTIL, expiresAt);
                        wolf.setTarget(target);
                        level.addFreshEntity(wolf);
                    }
                }

                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.0, this.getZ(),
                        20, 2.0, 0.8, 2.0, 0.08);
                level.playSound(null, this.blockPosition(), SoundEvents.BONE_MEAL_USE, SoundSource.NEUTRAL, 0.9f, 1.0f);
                abilityCooldownTicks = 240;
            }
            case TEMPUS -> {
                // Furia de Tempus (10s): varredura em area + Forca II em si + Forca I nos Guardas/General
                AABB area = this.getBoundingBox().inflate(5.0D);
                for (Monster m : level.getEntitiesOfClass(Monster.class, area, Monster::isAlive)) {
                    m.hurtServer(level, level.damageSources().mobAttack(this), baseDmg);
                    double dx = m.getX() - this.getX();
                    double dz = m.getZ() - this.getZ();
                    double dist = Math.max(0.5, Math.hypot(dx, dz));
                    m.push((dx / dist) * 0.75, 0.25, (dz / dist) * 0.75);
                }

                this.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 160, 1, false, true));
                ServerPlayer ownerPlayer = resolveOwnerPlayer(level, ownerId);
                if (ownerPlayer != null && ownerPlayer.isAlive() && ownerPlayer.distanceToSqr(this) <= 12.0 * 12.0) {
                    ownerPlayer.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 160, 0, false, true));
                }
                for (Entity e : level.getEntities((Entity) null, this.getBoundingBox().inflate(12.0D), ent ->
                        ent instanceof Mob && ent.isAlive()
                                && !ownerId.isEmpty()
                                && ownerId.equals(ent.getPersistentData().getString(KingdomNpcManager.TAG_OWNER).orElse(""))
                                && KingdomNpcManager.ROLE_GUARD_UNIT.equals(ent.getPersistentData().getString(KingdomNpcManager.TAG_ROLE).orElse("")))) {
                    ((Mob) e).addEffect(new MobEffectInstance(MobEffects.STRENGTH, 160, 0, false, true));
                }

                level.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY() + 1.2, this.getZ(),
                        24, 2.0, 0.8, 2.0, 0.15);
                level.playSound(null, this.blockPosition(), SoundEvents.RAID_HORN.value(), SoundSource.NEUTRAL, 0.8f, 1.1f);
                abilityCooldownTicks = 200;
            }
            case TORM -> {
                // Chama da Lealdade (12s): provoca monstros, incendeia/empurra e concede Absorcao aos aliados e Rei
                AABB area = this.getBoundingBox().inflate(8.0D);
                List<Monster> monsters = level.getEntitiesOfClass(Monster.class, area, Monster::isAlive);
                for (Monster m : monsters) {
                    m.setTarget(this);
                    m.igniteForSeconds(3.0f);
                    double dx = m.getX() - this.getX();
                    double dz = m.getZ() - this.getZ();
                    double dist = Math.max(0.5, Math.hypot(dx, dz));
                    m.push((dx / dist) * 0.55, 0.2, (dz / dist) * 0.55);
                }

                this.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 160, 1, false, true));
                ServerPlayer ownerPlayer = resolveOwnerPlayer(level, ownerId);
                if (ownerPlayer != null && ownerPlayer.isAlive() && ownerPlayer.distanceToSqr(this) <= 12.0 * 12.0) {
                    ownerPlayer.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 160, 0, false, true));
                }
                for (Entity e : level.getEntities((Entity) null, this.getBoundingBox().inflate(12.0D), ent ->
                        ent instanceof LivingEntity && ent.isAlive()
                                && !ownerId.isEmpty()
                                && ownerId.equals(ent.getPersistentData().getString(KingdomNpcManager.TAG_OWNER).orElse("")))) {
                    ((LivingEntity) e).addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 160, 0, false, true));
                }

                level.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + 1.2, this.getZ(),
                        22, 2.0, 1.0, 2.0, 0.05);
                level.playSound(null, this.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.NEUTRAL, 0.5f, 1.3f);
                abilityCooldownTicks = 240;
            }
        }
    }

    private boolean isSameKingdomAlly(LivingEntity entity) {
        String myOwner = this.getPersistentData().getString(KingdomNpcManager.TAG_OWNER).orElse("");
        if (myOwner.isEmpty()) return false;
        if (entity.getUUID().toString().equals(myOwner)) return true;
        return myOwner.equals(entity.getPersistentData().getString(KingdomNpcManager.TAG_OWNER).orElse(""));
    }

    private static ServerPlayer resolveOwnerPlayer(ServerLevel level, String ownerId) {
        if (ownerId.isEmpty()) return null;
        try {
            return level.getServer().getPlayerList().getPlayer(UUID.fromString(ownerId));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }
}
