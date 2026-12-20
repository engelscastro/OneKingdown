package grouponekingdown.onekingdown.npc;

import grouponekingdown.onekingdown.kingdom.KingdomNpcManager;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class KingdomMageEntity extends PathfinderMob implements RangedAttackMob {

    public enum Element {
        FIRE,
        ICE,
        LIGHTNING,
        EARTH
    }

    public KingdomMageEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 22.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.29D)
                .add(Attributes.ATTACK_DAMAGE, 5.0D)
                .add(Attributes.ARMOR, 2.0D)
                .add(Attributes.FOLLOW_RANGE, 24.0D);
    }

    public Element getElement() {
        EntityType<?> type = this.getType();
        if (type == ModEntities.MAGE_ICE.get()) return Element.ICE;
        if (type == ModEntities.MAGE_LIGHTNING.get()) return Element.LIGHTNING;
        if (type == ModEntities.MAGE_EARTH.get()) return Element.EARTH;
        return Element.FIRE;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new RangedAttackGoal(this, 1.05D, 28, 16.0F));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.85D));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Monster.class, true));
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel) || !this.isAlive()) return;

        LivingEntity currentTarget = this.getTarget();
        if (currentTarget != null && isSameKingdomAlly(currentTarget)) {
            this.setTarget(null);
        }
    }

    @Override
    public void performRangedAttack(LivingEntity target, float velocity) {
        if (!(this.level() instanceof ServerLevel level)) return;

        int lv = Math.max(1, Math.min(5, this.getPersistentData().getInt(KingdomNpcManager.TAG_LEVEL).orElse(1)));
        float dmg = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE);
        Element element = getElement();

        ParticleOptions beamParticle = switch (element) {
            case FIRE -> ParticleTypes.FLAME;
            case ICE -> ParticleTypes.SNOWFLAKE;
            case LIGHTNING -> ParticleTypes.ELECTRIC_SPARK;
            case EARTH -> ParticleTypes.CRIT;
        };

        Vec3 from = this.getEyePosition();
        Vec3 to = target.getEyePosition();
        for (int i = 1; i <= 7; i++) {
            double t = i / 7.0;
            level.sendParticles(beamParticle,
                    from.x + (to.x - from.x) * t,
                    from.y + (to.y - from.y) * t,
                    from.z + (to.z - from.z) * t,
                    2, 0.06, 0.06, 0.06, 0.01);
        }

        target.hurtServer(level, level.damageSources().magic(), dmg);

        switch (element) {
            case FIRE -> {
                target.igniteForSeconds(2.0f + lv);
                if (lv >= 3) {
                    AABB area = target.getBoundingBox().inflate(2.5D + (lv * 0.4D));
                    for (Monster m : level.getEntitiesOfClass(Monster.class, area, Monster::isAlive)) {
                        if (m == target) continue;
                        m.hurtServer(level, level.damageSources().magic(), dmg * 0.55f);
                        m.igniteForSeconds(2.0f + (lv * 0.5f));
                    }
                    level.sendParticles(ParticleTypes.FLAME, target.getX(), target.getY() + 0.8, target.getZ(),
                            18, 1.2, 0.5, 1.2, 0.08);
                }
                level.playSound(null, this.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.NEUTRAL, 0.65f, 0.9f);
            }
            case ICE -> {
                int slowAmp = Math.min(2, (lv - 1) / 2);
                int slowTicks = 60 + (lv * 20);
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, slowTicks, slowAmp, false, true));
                if (lv >= 3) {
                    AABB area = target.getBoundingBox().inflate(2.5D + (lv * 0.4D));
                    for (Monster m : level.getEntitiesOfClass(Monster.class, area, Monster::isAlive)) {
                        if (m == target) continue;
                        m.hurtServer(level, level.damageSources().magic(), dmg * 0.45f);
                        m.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, slowTicks, slowAmp, false, true));
                    }
                    level.sendParticles(ParticleTypes.SNOWFLAKE, target.getX(), target.getY() + 0.8, target.getZ(),
                            20, 1.2, 0.6, 1.2, 0.04);
                }
                level.playSound(null, this.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.NEUTRAL, 0.65f, 1.6f);
            }
            case LIGHTNING -> {
                int maxChains = Math.min(3, lv);
                AABB area = target.getBoundingBox().inflate(5.0D);
                List<Monster> nearby = level.getEntitiesOfClass(Monster.class, area, m -> m.isAlive() && m != target);
                int hit = 0;
                for (Monster m : nearby) {
                    if (hit >= maxChains) break;
                    m.hurtServer(level, level.damageSources().magic(), dmg * 0.60f);
                    level.sendParticles(ParticleTypes.ELECTRIC_SPARK, m.getX(), m.getY() + 1.0, m.getZ(),
                            10, 0.3, 0.4, 0.3, 0.08);
                    hit++;
                }
                if (lv >= 4) {
                    LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
                    if (bolt != null) {
                        bolt.setPos(target.getX(), target.getY(), target.getZ());
                        bolt.setVisualOnly(true);
                        level.addFreshEntity(bolt);
                    }
                }
                level.playSound(null, this.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.NEUTRAL, 0.7f, 1.9f);
            }
            case EARTH -> {
                double dx = target.getX() - this.getX();
                double dz = target.getZ() - this.getZ();
                double dist = Math.max(0.5, Math.hypot(dx, dz));
                double pushStrength = 0.55 + (lv * 0.12);
                target.push((dx / dist) * pushStrength, 0.22, (dz / dist) * pushStrength);
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60 + (lv * 15), 0, false, true));

                if (lv >= 3) {
                    AABB area = target.getBoundingBox().inflate(3.0D);
                    for (Monster m : level.getEntitiesOfClass(Monster.class, area, Monster::isAlive)) {
                        if (m == target) continue;
                        m.hurtServer(level, level.damageSources().magic(), dmg * 0.45f);
                        double mdx = m.getX() - target.getX();
                        double mdz = m.getZ() - target.getZ();
                        double mdist = Math.max(0.5, Math.hypot(mdx, mdz));
                        m.push((mdx / mdist) * 0.55, 0.2, (mdz / mdist) * 0.55);
                    }
                    level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + 0.5, target.getZ(),
                            16, 1.2, 0.4, 1.2, 0.12);
                }
                level.playSound(null, this.blockPosition(), SoundEvents.BONE_MEAL_USE, SoundSource.NEUTRAL, 0.75f, 0.7f);
            }
        }

        this.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
    }

    private boolean isSameKingdomAlly(LivingEntity entity) {
        String myOwner = this.getPersistentData().getString(KingdomNpcManager.TAG_OWNER).orElse("");
        if (myOwner.isEmpty()) return false;
        if (entity.getUUID().toString().equals(myOwner)) return true;
        return myOwner.equals(entity.getPersistentData().getString(KingdomNpcManager.TAG_OWNER).orElse(""));
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }
}
