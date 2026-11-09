package com.cursedtech.entity;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;
import net.minecraft.entity.Entity;
import com.cursedtech.Fx;
import com.cursedtech.Scheduler;
import com.cursedtech.Tech;
import com.cursedtech.registry.ModEntities;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Jogo - volcano cursed spirit boss. */
public class JogoEntity extends HostileEntity implements GeoEntity {
    // ---- GeckoLib animation
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private boolean introPlayed;
    private static final RawAnimation ANIM_IDLE = RawAnimation.begin().thenLoop("animation.jogo.idle");
    private static final RawAnimation ANIM_WALK = RawAnimation.begin().thenLoop("animation.jogo.walk");
    private static final RawAnimation ANIM_DEATH = RawAnimation.begin().thenPlayAndHold("animation.jogo.death");
    private static final RawAnimation ANIM_ATTACK = RawAnimation.begin().thenPlay("animation.jogo.attack");
    private static final RawAnimation ANIM_VOLLEY = RawAnimation.begin().thenPlay("animation.jogo.volley");
    private static final RawAnimation ANIM_ERUPTION = RawAnimation.begin().thenPlay("animation.jogo.eruption");
    private static final RawAnimation ANIM_SUMMON = RawAnimation.begin().thenPlay("animation.jogo.summon");
    private static final RawAnimation ANIM_SPAWN = RawAnimation.begin().thenPlay("animation.jogo.spawn");

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 5, state -> {
            if (isDead()) return state.setAndContinue(ANIM_DEATH);
            return state.setAndContinue(state.isMoving() ? ANIM_WALK : ANIM_IDLE);
        }));
        controllers.add(new AnimationController<>(this, "action", 2, state -> PlayState.STOP)
            .triggerableAnim("attack", ANIM_ATTACK)
            .triggerableAnim("volley", ANIM_VOLLEY)
            .triggerableAnim("eruption", ANIM_ERUPTION)
            .triggerableAnim("summon", ANIM_SUMMON)
            .triggerableAnim("spawn", ANIM_SPAWN));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    private int introRoar;

    private final ServerBossBar bossBar = new ServerBossBar(Text.translatable("entity.cursedtech.jogo"), BossBar.Color.RED, BossBar.Style.NOTCHED_10);
    private int attackTimer = 60;

    public JogoEntity(EntityType<? extends HostileEntity> type, World world) {
        super(type, world);
        this.experiencePoints = 120;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return HostileEntity.createHostileAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 300.0)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 10.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.3)
            .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 48.0)
            .add(EntityAttributes.GENERIC_ARMOR, 10.0)
            .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.8);
    }

    @Override
    protected void initGoals() {
        this.goalSelector.add(0, new SwimGoal(this));
        this.goalSelector.add(2, new MeleeAttackGoal(this, 1.15, true));
        this.goalSelector.add(6, new WanderAroundFarGoal(this, 0.8));
        this.goalSelector.add(7, new LookAtEntityGoal(this, PlayerEntity.class, 16.0f));
        this.goalSelector.add(8, new LookAroundGoal(this));
        this.targetSelector.add(1, new RevengeGoal(this));
        this.targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, true));
    }

    @Override
    protected void mobTick() {
        super.mobTick();
        bossBar.setPercent(getHealth() / getMaxHealth());
        if (!(getWorld() instanceof ServerWorld sw)) return;
        if (!introPlayed) {
            introPlayed = true;
            intro(sw);
        }
        if (introRoar > 0 && --introRoar == 0) introRoar(sw);
        if (age % 3 == 0) Tech.particle(sw, ParticleTypes.FLAME, getPos().add(0, getHeight() + 0.2, 0), 2, 0.3, 0.02);
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) return;
        if (--attackTimer > 0) return;
        boolean enraged = getHealth() < getMaxHealth() * 0.5f;
        attackTimer = (enraged ? 40 : 70) + random.nextInt(30);
        int roll = random.nextInt(10);
        if (roll < 5) volley(sw, target, enraged ? 5 : 3);
        else if (roll < 8) eruption(sw, target);
        else summon(sw);
    }

    private void volley(ServerWorld sw, LivingEntity target, int count) {
        triggerAnim("action", "volley");
        Vec3d eye = getEyePos();
        Vec3d to = target.getEyePos().subtract(eye).normalize();
        for (int i = 0; i < count; i++) {
            float spread = (i - (count - 1) / 2f) * 0.12f;
            TechniqueProjectileEntity.shoot(this, TechniqueProjectileEntity.FIRE, eye.add(to), to.rotateY(spread), 1.3, 0.7f, 7f, 50);
        }
        Tech.sound(sw, eye, SoundEvents.ENTITY_BLAZE_SHOOT, 1.5f, 0.6f);
    }

    private void eruption(ServerWorld sw, LivingEntity target) {
        triggerAnim("action", "eruption");
        final Vec3d at = target.getPos();
        Fx.send(sw, Fx.RING, at.add(0, 0.1, 0), 0xFF5A00, 3.5f, 30);
        Tech.particle(sw, ParticleTypes.LAVA, at, 15, 1.2, 0);
        Tech.sound(sw, at, SoundEvents.BLOCK_LAVA_AMBIENT, 2f, 0.6f);
        Scheduler.later(30, () -> {
            if (isRemoved()) return;
            Fx.send(sw, Fx.PILLAR, at, Vec3d.ZERO, 0xFF5A00, 1.8f, 30, 0);
            Fx.shake(sw, at, 2f, 15, 20);
            sw.createExplosion(this, at.x, at.y, at.z, 2.0f, true, World.ExplosionSourceType.MOB);
            for (LivingEntity e : Tech.around(sw, at, 3.5, this)) {
                if (e instanceof CursedSpiritEntity) continue;
                e.timeUntilRegen = 0;
                e.damage(getDamageSources().mobAttack(this), 14f);
                e.setOnFireFor(6f);
                Tech.push(e, new Vec3d(0, 1.0, 0));
            }
        });
    }

    /** Boss entrance: Jogo bursts out of the ground in a column of fire. */
    private void intro(ServerWorld sw) {
        triggerAnim("action", "spawn");
        attackTimer = Math.max(attackTimer, 60);
        introRoar = 38;
        Vec3d c = getPos();
        Fx.send(sw, Fx.RING, c.add(0, 0.1, 0), 0xFF5A00, 5f, 36);
        Fx.send(sw, Fx.PILLAR, c, Vec3d.ZERO, 0xFF5A00, 2.2f, 34, 0);
        Fx.shake(sw, c, 1.6f, 30, 28);
        Tech.particle(sw, ParticleTypes.LAVA, c.add(0, 0.5, 0), 40, 1.2, 0.2);
        Tech.particle(sw, ParticleTypes.LARGE_SMOKE, c.add(0, 1, 0), 50, 1.4, 0.05);
        Tech.sound(sw, c, SoundEvents.ENTITY_WARDEN_EMERGE, 1.6f, 1.3f);
        Tech.sound(sw, c, SoundEvents.BLOCK_LAVA_AMBIENT, 2f, 0.6f);
    }

    private void introRoar(ServerWorld sw) {
        Vec3d c = getPos();
        Fx.send(sw, Fx.RING, c.add(0, 0.2, 0), 0xFFAA33, 7f, 24);
        Fx.shake(sw, c, 2f, 12, 28);
        Tech.particle(sw, ParticleTypes.FLAME, c.add(0, 2.5, 0), 60, 1.0, 0.15);
        Tech.sound(sw, c, SoundEvents.ENTITY_BLAZE_SHOOT, 2f, 0.5f);
        Tech.sound(sw, c, SoundEvents.ENTITY_RAVAGER_ROAR, 1.6f, 0.8f);
    }

    private void summon(ServerWorld sw) {
        triggerAnim("action", "summon");
        int existing = sw.getEntitiesByClass(CursedSpiritEntity.class, getBoundingBox().expand(20), LivingEntity::isAlive).size();
        if (existing >= 4) { volley(sw, getTarget(), 3); return; }
        for (int i = 0; i < 2; i++) {
            CursedSpiritEntity s = ModEntities.CURSED_SPIRIT.create(sw);
            if (s == null) continue;
            double a = random.nextDouble() * Math.PI * 2;
            s.refreshPositionAndAngles(getX() + Math.cos(a) * 3, getY(), getZ() + Math.sin(a) * 3, getYaw(), 0);
            s.setTarget(getTarget());
            sw.spawnEntity(s);
            Tech.particle(sw, ParticleTypes.SQUID_INK, s.getPos().add(0, 1, 0), 30, 0.5, 0.05);
        }
        Tech.sound(sw, getPos(), SoundEvents.ENTITY_EVOKER_PREPARE_SUMMON, 1.5f, 0.7f);
    }

    @Override
    public void onStartedTrackingBy(ServerPlayerEntity player) {
        super.onStartedTrackingBy(player);
        bossBar.addPlayer(player);
    }

    @Override
    public void onStoppedTrackingBy(ServerPlayerEntity player) {
        super.onStoppedTrackingBy(player);
        bossBar.removePlayer(player);
    }

    @Override
    public void onDeath(DamageSource source) {
        super.onDeath(source);
        if (!getWorld().isClient) {
            dropStack(new ItemStack(Items.DIAMOND, 3));
            dropStack(new ItemStack(Items.BLAZE_ROD, 4));
        }
    }

    @Override
    public boolean canImmediatelyDespawn(double distanceSquared) {
        return false;
    }

    @Override
    public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource damageSource) {
        return false;
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (hasCustomName()) bossBar.setName(getDisplayName());
        introPlayed = nbt.getBoolean("CtIntro");
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putBoolean("CtIntro", true);
    }

    @Override
    public boolean tryAttack(Entity target) {
        triggerAnim("action", "attack");
        return super.tryAttack(target);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.ENTITY_BLAZE_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ENTITY_BLAZE_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ENTITY_BLAZE_DEATH;
    }
}
