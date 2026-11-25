package com.cursedtech.entity;

import com.cursedtech.Fx;
import com.cursedtech.Tech;
import com.cursedtech.item.CursedClothingItem;
import com.cursedtech.domain.DomainManager;
import com.cursedtech.registry.ModEntities;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** One entity for every flying technique; the renderer draws it by kind. */
public class TechniqueProjectileEntity extends ProjectileEntity {
    public static final int RED = 0;
    public static final int PURPLE = 1;
    public static final int SLASH = 2;
    public static final int FIRE_ARROW = 3;
    public static final int FIRE = 4;
    public static final int KATANA = 5;

    private static final TrackedData<Integer> KIND = DataTracker.registerData(TechniqueProjectileEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Float> SCALE = DataTracker.registerData(TechniqueProjectileEntity.class, TrackedDataHandlerRegistry.FLOAT);

    private float power = 5f;
    private int life = 40;
    private final Set<UUID> hit = new HashSet<>();

    public TechniqueProjectileEntity(EntityType<? extends TechniqueProjectileEntity> type, World world) {
        super(type, world);
        setNoGravity(true);
    }

    public static TechniqueProjectileEntity shoot(LivingEntity owner, int kind, Vec3d pos, Vec3d dir, double speed,
                                                  float scale, float power, int life) {
        World w = owner.getWorld();
        TechniqueProjectileEntity e = new TechniqueProjectileEntity(ModEntities.TECHNIQUE, w);
        e.setOwner(owner);
        e.dataTracker.set(KIND, kind);
        e.dataTracker.set(SCALE, scale);
        e.power = power;
        e.life = life;
        e.setPosition(pos.x, pos.y, pos.z);
        e.setVelocity(dir.normalize().multiply(speed));
        w.spawnEntity(e);
        return e;
    }

    public int getKind() {
        return dataTracker.get(KIND);
    }

    public float getFxScale() {
        return dataTracker.get(SCALE);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        builder.add(KIND, 0);
        builder.add(SCALE, 1f);
    }

    @Override
    public boolean shouldRender(double distance) {
        return distance < 256 * 256;
    }

    private boolean isTarget(LivingEntity e) {
        Entity owner = getOwner();
        return e.isAlive() && !e.isSpectator() && e != owner && !Tech.isAlly(owner, e)
            && !(owner instanceof JogoEntity && e instanceof CursedSpiritEntity);
    }

    private DamageSource source() {
        Entity owner = getOwner();
        if (getKind() == FIRE) {
            return getDamageSources().mobProjectile(this, owner instanceof LivingEntity l ? l : null);
        }
        return getDamageSources().indirectMagic(this, owner == null ? this : owner);
    }

    private void damageTarget(LivingEntity e, float amount) {
        e.timeUntilRegen = 0;
        e.damage(source(), CursedClothingItem.reduceTechniqueDamage(e, amount));
    }

    @Override
    public void tick() {
        super.tick();
        Vec3d pos = getPos();
        Vec3d vel = getVelocity();
        Vec3d next = pos.add(vel);
        World w = getWorld();
        if (w instanceof ServerWorld sw) {
            if (age > life) {
                switch (getKind()) {
                    case RED, FIRE_ARROW -> impact(sw, pos, null);
                    case PURPLE -> Fx.send(sw, Fx.RING, pos, 0xA040FF, (float) hitRadius(), 9);
                    case SLASH -> Fx.send(sw, Fx.SLASH, pos, vel, 0xE0303A, getFxScale() * 0.75f, 6, 0);
                }
                discard();
                return;
            }
            if (DomainManager.blockProjectile(sw, pos, next, getOwner(), power)) {
                discard();
                return;
            }
            int kind = getKind();
            double radius = hitRadius();
            Box box = getBoundingBox().stretch(vel).expand(radius);
            for (LivingEntity e : sw.getEntitiesByClass(LivingEntity.class, box, this::isTarget)) {
                Vec3d c = e.getPos().add(0, e.getHeight() * 0.5, 0);
                if (Tech.distToSegment(c, pos, next) > radius + e.getWidth() * 0.5 + e.getHeight() * 0.3) continue;
                if (kind == PURPLE) {
                    if (hit.add(e.getUuid())) {
                        damageTarget(e, power);
                        Tech.push(e, vel.normalize().multiply(1.2).add(0, 0.3, 0));
                        Fx.send(sw, Fx.RING, c, 0xA040FF, (float) radius, 8);
                        Tech.particle(sw, ParticleTypes.ELECTRIC_SPARK, c, 5, 0.3, 0.13);
                    }
                } else if (kind == SLASH || kind == KATANA) {
                    if (hit.add(e.getUuid())) {
                        damageTarget(e, power);
                        Fx.send(sw, Fx.SLASH, c, vel.crossProduct(new Vec3d(0, 1, 0)).add(0, 0.4, 0), kind == SLASH ? 0xE0303A : 0xFFFFFF, 1.2f + e.getWidth(), 7, 0);
                        Tech.dust(sw, 0x8A0010, 1.3f, c, 10, 0.3);
                        Tech.sound(sw, c, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 1.3f);
                        if (hit.size() >= 3) { discard(); return; }
                    }
                } else {
                    impact(sw, c, e);
                    discard();
                    return;
                }
            }
            BlockHitResult bh = w.raycast(new RaycastContext(pos, next, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, this));
            if (kind == PURPLE) {
                Tech.cutBlocks(sw, next, 0.9 * getFxScale(), 49f, false);
            } else if (bh.getType() == HitResult.Type.BLOCK) {
                if (kind == SLASH || kind == KATANA) {
                    BlockState st = w.getBlockState(bh.getBlockPos());
                    float h = st.getHardness(w, bh.getBlockPos());
                    float max = kind == SLASH ? 1.6f : 0.6f;
                    if (h >= 0 && h <= max && Tech.griefing(w)) {
                        w.breakBlock(bh.getBlockPos(), true);
                    } else {
                        Tech.particle(sw, ParticleTypes.CRIT, bh.getPos(), 8, 0.2, 0.2);
                        discard();
                        return;
                    }
                } else {
                    impact(sw, bh.getPos(), null);
                    discard();
                    return;
                }
            }
            trail(sw, pos);
        }
        setPosition(next.x, next.y, next.z);
    }

    private double hitRadius() {
        return 0.45 * getFxScale() + 0.3;
    }

    private void trail(ServerWorld sw, Vec3d pos) {
        float s = getFxScale();
        switch (getKind()) {
            case RED -> {
                Tech.dust(sw, 0xFF2A3A, 1.6f, pos, 2, 0.15 * s);
                Tech.particle(sw, ParticleTypes.ELECTRIC_SPARK, pos, 1, 0.2, 0.05);
            }
            case PURPLE -> {
                Tech.dust(sw, 0xA040FF, 2.5f, pos, 5, 0.4 * s);
                Tech.particle(sw, ParticleTypes.REVERSE_PORTAL, pos, 5, s * 0.6, 0.1);
                if (age % 3 == 0) Tech.particle(sw, ParticleTypes.END_ROD, pos, 2, s * 0.4, 0.05);
                if (age % 8 == 0) Fx.shake(sw, pos, 0.42f, 5, 10);
            }
            case SLASH -> Tech.dust(sw, 0xB0101A, 1.0f, pos, 2, 0.2);
            case FIRE_ARROW -> {
                Tech.particle(sw, ParticleTypes.FLAME, pos, 5, 0.25, 0.03);
                if (age % 2 == 0) Tech.particle(sw, ParticleTypes.LAVA, pos, 1, 0.1, 0);
                Tech.particle(sw, ParticleTypes.LARGE_SMOKE, pos, 1, 0.1, 0.01);
            }
            case FIRE -> Tech.particle(sw, ParticleTypes.FLAME, pos, 4, 0.15, 0.02);
            case KATANA -> Tech.dust(sw, 0xFFFFFF, 0.8f, pos, 2, 0.15);
            default -> {}
        }
    }

    private void impact(ServerWorld sw, Vec3d at, LivingEntity direct) {
        Entity owner = getOwner();
        switch (getKind()) {
            case RED -> {
                float radius = 8f;
                Fx.send(sw, Fx.RING, at, 0xFF2A3A, radius, 14);
                Fx.send(sw, Fx.SPHERE, at, Vec3d.ZERO, 0xFF2A3A, 2.2f, 8, 0);
                Fx.shake(sw, at, 1.3f, 11, 22);
                sw.createExplosion(this, at.x, at.y, at.z, 2.5f, World.ExplosionSourceType.MOB);
                for (LivingEntity e : Tech.around(sw, at, radius, owner)) {
                    damageTarget(e, power);
                    Tech.knockFrom(e, at, 2.25, 0.6);
                }
            }
            case FIRE_ARROW -> {
                float radius = 9.25f;
                Fx.send(sw, Fx.PILLAR, at.subtract(0, 1, 0), Vec3d.ZERO, 0xFF7A1A, 3f, 40, 0);
                Fx.send(sw, Fx.SPHERE, at, Vec3d.ZERO, 0xFF7A1A, 3.5f, 14, 0);
                Fx.send(sw, Fx.RING, at, 0xFF5A00, radius, 20);
                Fx.flashArea(sw, at, 18, 0xFF8800, 0.25f);
                Fx.shake(sw, at, 1.65f, 14, 29);
                sw.createExplosion(this, at.x, at.y, at.z, 4f, Tech.griefing(sw), World.ExplosionSourceType.MOB);
                for (LivingEntity e : Tech.around(sw, at, radius, owner)) {
                    damageTarget(e, power);
                    e.setOnFireFor(8f);
                }
            }
            case FIRE -> {
                if (direct != null) {
                    damageTarget(direct, power);
                    direct.setOnFireFor(4f);
                }
                Tech.particle(sw, ParticleTypes.FLAME, at, 20, 0.4, 0.05);
                Tech.sound(sw, at, SoundEvents.ENTITY_BLAZE_HURT, 0.8f, 0.6f);
            }
            default -> {
                if (direct != null) damageTarget(direct, power);
            }
        }
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        dataTracker.set(KIND, nbt.getInt("Kind"));
        dataTracker.set(SCALE, nbt.getFloat("FxScale"));
        power = nbt.getFloat("Power");
        life = nbt.getInt("Life");
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putInt("Kind", getKind());
        nbt.putFloat("FxScale", getFxScale());
        nbt.putFloat("Power", power);
        nbt.putInt("Life", life);
    }
}
