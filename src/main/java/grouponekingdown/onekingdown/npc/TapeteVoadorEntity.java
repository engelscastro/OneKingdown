package grouponekingdown.onekingdown.npc;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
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
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public class TapeteVoadorEntity extends Mob implements PlayerRideable {

    private static final double AIR_DRAG = 0.85;
    private static final double IDLE_DRAG = 0.78;
    private static final double MAX_SPEED = 0.90;
    private static final double LANDING_ACCEL = 0.04;
    private static final double LANDING_MAX_SPEED = 0.28;

    public TapeteVoadorEntity(EntityType<? extends Mob> entityType, Level level) {
        super(entityType, level);
        this.setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.FLYING_SPEED, 0.11)
                .add(Attributes.MOVEMENT_SPEED, 0.25);
    }

    @Override
    protected void registerGoals() {
        // Sem IA autonoma: o tapete permanece onde pousou
    }

    @Override
    public void tick() {
        this.setNoGravity(true);
        super.tick();

        LivingEntity controller = this.getControllingPassenger();
        if (controller != null) {
            controller.resetFallDistance();
            if (this.level().isClientSide() && this.getDeltaMovement().lengthSqr() > 0.01 && this.tickCount % 3 == 0) {
                this.level().addParticle(
                        ParticleTypes.END_ROD,
                        this.getX() + (this.random.nextDouble() - 0.5) * 0.6,
                        this.getY() + 0.1,
                        this.getZ() + (this.random.nextDouble() - 0.5) * 0.6,
                        0.0, -0.02, 0.0
                );
            }
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!this.isVehicle()) {
            if (!this.level().isClientSide()) {
                player.setYRot(this.getYRot());
                player.setXRot(this.getXRot());
                player.startRiding(this);
            }
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        passenger.resetFallDistance();
    }

    @Nullable
    @Override
    public LivingEntity getControllingPassenger() {
        Entity first = this.getFirstPassenger();
        return first instanceof Player player ? player : null;
    }

    @Override
    protected void tickRidden(Player controller, Vec3 travelVector) {
        super.tickRidden(controller, travelVector);
        float targetYaw = controller.getYRot();
        float targetPitch = Mth.clamp(controller.getXRot() * 0.4F, -25.0F, 25.0F);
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

        // Nivela a inclinacao do tapete ao pousar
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
        return new Vec3(0.0, 0.45 * scale, 0.0);
    }

    @Override
    public boolean causeFallDamage(double fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
        // Tapete voador nao sofre dano de queda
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
