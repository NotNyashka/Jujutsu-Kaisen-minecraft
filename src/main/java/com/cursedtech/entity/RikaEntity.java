package com.cursedtech.entity;

import com.cursedtech.Fx;
import com.cursedtech.Scheduler;
import com.cursedtech.Tech;
import com.cursedtech.ability.YutaTechniques;
import com.cursedtech.domain.DomainManager;
import com.cursedtech.registry.ModParticles;
import com.cursedtech.state.PlayerStates;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class RikaEntity extends MobEntity implements GeoEntity {
    private static final RawAnimation HOVER = RawAnimation.begin().thenLoop("animation.rika.hover");
    private static final RawAnimation FLIGHT = RawAnimation.begin().thenLoop("animation.rika.flight");
    private static final RawAnimation APPEAR = RawAnimation.begin().thenPlay("animation.rika.appear");
    private static final RawAnimation SWIPE = RawAnimation.begin().thenPlay("animation.rika.swipe");
    private static final RawAnimation BEAM = RawAnimation.begin().thenPlay("animation.rika.beam");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("animation.rika.death");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private ServerPlayerEntity owner;
    private int remainingLife;
    private int nextSwipe;
    private int beamTicks;

    public RikaEntity(EntityType<? extends MobEntity> type, World world) {
        super(type, world);
        setNoGravity(true);
        this.experiencePoints = 0;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 48.0)
            .add(EntityAttributes.GENERIC_ARMOR, 4.0)
            .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.7);
    }

    public void bind(ServerPlayerEntity player, int lifetime) {
        owner = player;
        remainingLife = lifetime;
        nextSwipe = 20;
    }

    public boolean isBoundTo(Entity player) {
        return owner == player;
    }

    public void prepareBeam() {
        beamTicks = 19;
        triggerAnim("action", "beam");
    }

    @Override
    public boolean shouldSave() {
        return false;
    }

    @Override
    public boolean canImmediatelyDespawn(double distanceSquared) {
        return false;
    }

    @Override
    public void travel(Vec3d movementInput) {
        if (isLogicalSideForUpdatingMovement()) {
            move(MovementType.SELF, getVelocity());
            updateLimbs(false);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!(getWorld() instanceof ServerWorld world) || isDead()) return;
        if (!Tech.alive(owner) || owner.isSpectator() || owner.getWorld() != world
            || !PlayerStates.is(owner, "yuta") || --remainingLife <= 0) {
            dismiss();
            return;
        }
        if (age == 1) triggerAnim("action", "appear");
        if (age % 5 == 0) {
            Tech.particle(world, ModParticles.SHADOW, getPos().add(0, 1, 0), 2, 0.65, 0.015);
        }

        Vec3d look = Vec3d.fromPolar(0, owner.getYaw());
        Vec3d flank = new Vec3d(-look.z, 0, look.x);
        Vec3d follow = owner.getPos().add(flank.multiply(2.1)).subtract(look.multiply(0.8)).add(0, 0.35, 0);
        if (squaredDistanceTo(owner) > 14 * 14 && DomainManager.canMoveTo(this, follow)
            && world.isSpaceEmpty(this, getBoundingBox().offset(follow.subtract(getPos())))) {
            requestTeleport(follow.x, follow.y, follow.z);
        }

        if (beamTicks > 0) {
            --beamTicks;
            face(Tech.look(owner));
            hoverTo(follow);
            return;
        }
        if (nextSwipe > 0) --nextSwipe;
        LivingEntity target = nearbyHostile(world);
        if (target == null) {
            hoverTo(follow);
            face(look);
            return;
        }
        Vec3d toward = target.getPos().subtract(getPos());
        face(toward);
        boolean amplified = DomainManager.owns(owner, DomainManager.Type.SWORDS);
        double reach = amplified ? 4 : 3.2;
        if (toward.lengthSquared() > reach * reach) {
            hoverTo(target.getPos().add(0, 0.2, 0));
        } else {
            setVelocity(getVelocity().multiply(0.65));
            if (nextSwipe == 0) swipe(world, target, reach, amplified ? 9.5f : 7f);
        }
    }

    private LivingEntity nearbyHostile(ServerWorld world) {
        if (squaredDistanceTo(owner) > 9 * 9) return null;
        if (age % 8 == 1) {
            LivingEntity closest = null;
            double distance = 9 * 9;
            for (HostileEntity candidate : world.getEntitiesByClass(HostileEntity.class, getBoundingBox().expand(9),
                target -> target.isAlive() && !Tech.isAlly(owner, target) && target.squaredDistanceTo(owner) <= 9 * 9)) {
                double current = squaredDistanceTo(candidate);
                if (current < distance && canSee(candidate)) {
                    distance = current;
                    closest = candidate;
                }
            }
            setTarget(closest);
        }
        LivingEntity target = getTarget();
        return Tech.alive(target) && target.squaredDistanceTo(owner) <= 9 * 9 ? target : null;
    }

    private void hoverTo(Vec3d dest) {
        Vec3d delta = dest.subtract(getPos());
        Vec3d motion = getVelocity().lerp(delta.normalize().multiply(Math.min(0.45, delta.length() * 0.26)), 0.30);
        setVelocity(DomainManager.canMoveTo(this, getPos().add(motion)) ? motion : Vec3d.ZERO);
    }

    private void face(Vec3d dir) {
        float yaw = (float) (MathHelper.atan2(-dir.x, dir.z) * MathHelper.DEGREES_PER_RADIAN);
        setYaw(yaw);
        bodyYaw = yaw;
        setHeadYaw(yaw);
    }

    private void swipe(ServerWorld world, LivingEntity target, double reach, float damage) {
        nextSwipe = 26;
        triggerAnim("action", "swipe");
        Scheduler.later(5, () -> {
            if (!isAlive() || YutaTechniques.activeRika(owner) != this || !Tech.alive(target) || target.getWorld() != world
                || squaredDistanceTo(target) > reach * reach || !canSee(target)
                || DomainManager.blockProjectile(world, getEyePos(), target.getEyePos(), this, 0f)) return;
            Vec3d from = getPos().add(0, 1.15, 0);
            Fx.send(world, Fx.SLASH, from, target.getPos().subtract(getPos()).normalize(),
                YutaTechniques.RIKA_COLOR, (float) reach, 10, 0);
            Tech.hurt(target, owner, damage);
            Tech.knockFrom(target, from, 0.45, 0.08);
            Tech.sound(world, from, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.9f, 0.62f);
        });
    }

    public void dismiss() {
        if (isRemoved()) return;
        if (getWorld() instanceof ServerWorld world) {
            Tech.particle(world, ModParticles.SHADOW, getPos().add(0, 1, 0), 28, 0.85, 0.04);
            Fx.send(world, Fx.RING, getPos(), YutaTechniques.RIKA_COLOR, 2.7f, 12);
        }
        discard();
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "motion", 5, state -> {
            if (isDead()) return state.setAndContinue(DEATH);
            return state.setAndContinue(state.isMoving() ? FLIGHT : HOVER);
        }));
        controllers.add(new AnimationController<>(this, "action", 2, state -> PlayState.STOP)
            .triggerableAnim("appear", APPEAR)
            .triggerableAnim("swipe", SWIPE)
            .triggerableAnim("beam", BEAM));
    }
}
