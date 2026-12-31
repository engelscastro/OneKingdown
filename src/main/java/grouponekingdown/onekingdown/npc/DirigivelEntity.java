package grouponekingdown.onekingdown.npc;

import grouponekingdown.onekingdown.kingdom.KingdomNpcManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PlayerRideable;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class DirigivelEntity extends Mob implements PlayerRideable {

    public static final int MAX_TROOPS = 20;
    public static final int MAX_PASSENGERS = 1 + MAX_TROOPS; // 1 General + ate 20 tropas

    private static final double AIR_DRAG = 0.86;
    private static final double IDLE_DRAG = 0.78;
    private static final double MAX_SPEED = 0.85;
    private static final double LANDING_ACCEL = 0.03;
    private static final double LANDING_MAX_SPEED = 0.22;

    public DirigivelEntity(EntityType<? extends Mob> entityType, Level level) {
        super(entityType, level);
        this.setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 200.0)
                .add(Attributes.FLYING_SPEED, 0.10)
                .add(Attributes.MOVEMENT_SPEED, 0.25);
    }

    @Override
    protected void registerGoals() {
        // Sem IA autonoma: o dirigivel permanece onde pousou
    }

    @Override
    public void tick() {
        this.setNoGravity(true);
        super.tick();

        for (Entity passenger : this.getPassengers()) {
            passenger.resetFallDistance();
        }

        LivingEntity controller = this.getControllingPassenger();
        if (controller != null && this.level().isClientSide() && this.tickCount % 4 == 0) {
            this.level().addParticle(
                    ParticleTypes.CAMPFIRE_COSY_SMOKE,
                    this.getX() + (this.random.nextDouble() - 0.5) * 1.5,
                    this.getY() + 6.5,
                    this.getZ() + (this.random.nextDouble() - 0.5) * 1.5,
                    0.0, 0.04, 0.0
            );
        }
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return this.getPassengers().size() < MAX_PASSENGERS;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }

        // Shift + Botao Direito: embarca ou desembarca ate 20 tropas do General em massa
        if (player.isShiftKeyDown()) {
            if (!this.level().isClientSide()) {
                int npcCount = countNpcPassengers();
                if (npcCount > 0) {
                    int disembarked = disembarkAllTroops();
                    player.sendSystemMessage(Component.literal(
                            "§e[Dirigivel] " + disembarked + " tropa(s) desembarcaram com queda suave!"
                    ));
                } else {
                    int boarded = boardNearbyTroops(player);
                    if (boarded > 0) {
                        player.sendSystemMessage(Component.literal(
                                "§a[Dirigivel] " + boarded + " tropa(s) embarcaram! (" + countNpcPassengers() + "/" + MAX_TROOPS + ")"
                        ));
                    } else {
                        player.sendSystemMessage(Component.literal(
                                "§c[Dirigivel] Nenhuma tropa do seu reino encontrada por perto (raio 20 blocos)."
                        ));
                    }
                }
            }
            return InteractionResult.SUCCESS;
        }

        // Botao Direito normal: General assume o comando do dirigivel
        if (this.getControllingPassenger() == null) {
            if (!this.level().isClientSide()) {
                player.setYRot(this.getYRot());
                player.setXRot(this.getXRot());
                player.startRiding(this);
            }
            return InteractionResult.SUCCESS;
        }

        return super.mobInteract(player, hand);
    }

    private int countNpcPassengers() {
        int count = 0;
        for (Entity p : this.getPassengers()) {
            if (!(p instanceof Player)) count++;
        }
        return count;
    }

    private int boardNearbyTroops(Player general) {
        String ownerId = general.getUUID().toString();
        AABB box = this.getBoundingBox().inflate(20.0, 10.0, 20.0);
        List<Mob> candidates = new ArrayList<>();

        for (Entity e : this.level().getEntities(this, box, ent -> {
            if (!(ent instanceof Mob) || !ent.isAlive() || ent.isPassenger()) return false;
            if (!ownerId.equals(ent.getPersistentData().getString(KingdomNpcManager.TAG_OWNER).orElse(""))) return false;
            String role = ent.getPersistentData().getString(KingdomNpcManager.TAG_ROLE).orElse("");
            return KingdomNpcManager.ROLE_GUARD_UNIT.equals(role)
                    || KingdomNpcManager.ROLE_CLERIC_UNIT.equals(role)
                    || KingdomNpcManager.ROLE_MAGE_UNIT.equals(role)
                    || KingdomNpcManager.ROLE_HERO_UNIT.equals(role);
        })) {
            candidates.add((Mob) e);
        }

        int boarded = 0;
        for (Mob troop : candidates) {
            if (countNpcPassengers() >= MAX_TROOPS || this.getPassengers().size() >= MAX_PASSENGERS) {
                break;
            }
            if (troop.startRiding(this, true, true)) {
                troop.getNavigation().stop();
                boarded++;
            }
        }
        return boarded;
    }

    private int disembarkAllTroops() {
        List<Entity> toRemove = new ArrayList<>();
        for (Entity p : this.getPassengers()) {
            if (!(p instanceof Player)) {
                toRemove.add(p);
            }
        }
        for (Entity npc : toRemove) {
            npc.stopRiding();
            npc.resetFallDistance();
            if (npc instanceof LivingEntity living) {
                living.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 80, 0, false, false));
            }
        }
        return toRemove.size();
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        passenger.resetFallDistance();
        if (passenger instanceof LivingEntity living && !this.onGround()) {
            living.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, false, false));
        }
    }

    @Nullable
    @Override
    public LivingEntity getControllingPassenger() {
        for (Entity passenger : this.getPassengers()) {
            if (passenger instanceof Player player) {
                return player;
            }
        }
        return null;
    }

    @Override
    protected void tickRidden(Player controller, Vec3 travelVector) {
        super.tickRidden(controller, travelVector);
        float targetYaw = controller.getYRot();
        float targetPitch = Mth.clamp(controller.getXRot() * 0.35F, -20.0F, 20.0F);
        this.setRot(targetYaw, targetPitch);
        this.yRotO = targetYaw;
        this.yBodyRot = targetYaw;
        this.yHeadRot = targetYaw;
        controller.resetFallDistance();
    }

    @Override
    protected Vec3 getRiddenInput(Player controller, Vec3 selfInput) {
        float strafe = controller.xxa * 0.65F;
        float forward = controller.zza;

        if (forward == 0.0F && strafe == 0.0F) {
            return Vec3.ZERO;
        }

        // Converte o angulo vertical da camera (pitch) em subida/descida 3D ao apertar W ou S
        float pitchRad = controller.getXRot() * ((float) Math.PI / 180.0F);
        double horizForward = Mth.cos(pitchRad) * forward;
        double vertical = -Mth.sin(pitchRad) * forward;

        return new Vec3(strafe, vertical, horizForward);
    }

    @Override
    protected float getRiddenSpeed(Player controller) {
        return (float) this.getAttributeValue(Attributes.FLYING_SPEED);
    }

    @Override
    public void travel(Vec3 travelVector) {
        if (this.isVehicle() && this.getControllingPassenger() instanceof Player controller) {
            float accel = this.getRiddenSpeed(controller);

            this.moveRelative(accel, new Vec3(travelVector.x, 0.0, travelVector.z));
            Vec3 vel = this.getDeltaMovement().add(0.0, travelVector.y * accel * 1.15, 0.0);

            double speedSq = vel.lengthSqr();
            if (speedSq > MAX_SPEED * MAX_SPEED) {
                vel = vel.scale(MAX_SPEED / Math.sqrt(speedSq));
            }

            this.setDeltaMovement(vel);
            this.move(MoverType.SELF, this.getDeltaMovement());
            this.setDeltaMovement(this.getDeltaMovement().scale(AIR_DRAG));
            return;
        }

        // Sem piloto: desacelera na horizontal e desce suavemente ate pousar no chao (ou flutuar sobre agua)
        Vec3 current = this.getDeltaMovement();
        double vx = current.x * IDLE_DRAG;
        double vz = current.z * IDLE_DRAG;
        if (Math.abs(vx) < 0.01) vx = 0.0;
        if (Math.abs(vz) < 0.01) vz = 0.0;

        boolean solidBelow = !this.level().noCollision(this, this.getBoundingBox().move(0.0, -0.02, 0.0));
        boolean waterBelow = !this.level().getFluidState(this.blockPosition().below()).isEmpty()
                && (this.getY() - Math.floor(this.getY())) <= 0.25;

        double vy;
        if (this.isInWater()) {
            vy = 0.05;
        } else if (solidBelow || waterBelow) {
            vy = 0.0;
        } else {
            vy = Math.max(-LANDING_MAX_SPEED, current.y - LANDING_ACCEL);
        }

        if (Math.abs(this.getXRot()) > 0.1F) {
            this.setXRot(this.getXRot() * 0.8F);
        } else {
            this.setXRot(0.0F);
        }

        Vec3 landingVel = new Vec3(vx, vy, vz);
        this.setDeltaMovement(landingVel);
        if (landingVel.lengthSqr() > 0.0) {
            this.move(MoverType.SELF, landingVel);
        }
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        float yawRad = -this.getYRot() * ((float) Math.PI / 180.0F);

        if (passenger instanceof Player) {
            // Depois da pilastra (Z = 9.5), apoiado na beira da proa (topo em Y = 4.0)
            return new Vec3(0.0, 4.0 * scale, 10.8 * scale).yRot(yawRad);
        }

        // Distribui ate 20 tropas em uma grade 4x5 no conves
        int npcIndex = 0;
        for (Entity p : this.getPassengers()) {
            if (p == passenger) break;
            if (!(p instanceof Player)) npcIndex++;
        }
        int col = npcIndex % 4;
        int row = npcIndex / 4;
        double ox = (col - 1.5) * 1.15 * scale;
        double oz = (3.5 - row * 1.4) * scale;
        return new Vec3(ox, 3.1 * scale, oz).yRot(yawRad);
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity entity) {
        return entity == null || !this.isPassengerOfSameVehicle(entity);
    }

    @Override
    public boolean canCollideWith(Entity other) {
        return (other.canBeCollidedWith(this) || other.isPushable()) && !this.isPassengerOfSameVehicle(other);
    }

    @Override
    public boolean causeFallDamage(double fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
        // Dirigivel nao sofre dano de queda
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }
}
