package com.cursedtech.ability;

import com.cursedtech.Fx;
import com.cursedtech.Scheduler;
import com.cursedtech.Tech;
import com.cursedtech.domain.DomainManager;
import com.cursedtech.entity.TechniqueProjectileEntity;
import com.cursedtech.state.PlayerState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

public final class GojoTechniques {
    public static final int BLUE = 0x3FA9FF;
    public static final int RED = 0xFF2A3A;
    public static final int PURPLE = 0xA040FF;

    private GojoTechniques() {}

    static Vec3d hand(ServerPlayerEntity p) {
        return p.getEyePos().add(Tech.look(p).multiply(0.9)).add(0, -0.25, 0);
    }

    static Vec3d right(Vec3d look) {
        Vec3d r = look.crossProduct(new Vec3d(0, 1, 0));
        return r.lengthSquared() < 1.0E-4 ? new Vec3d(1, 0, 0) : r.normalize();
    }

    /** Lapse: Blue - a singularity that drags everything in. */
    public static boolean blue(ServerPlayerEntity p, PlayerState st) {
        ServerWorld w = p.getServerWorld();
        final Vec3d center = Tech.aimPoint(p, 24).add(0, 0.6, 0);
        int id = Fx.newId();
        Fx.send(w, Fx.SPHERE, center, Vec3d.ZERO, BLUE, 1.3f, 62, id);
        Fx.send(w, Fx.SPIRAL, center, Vec3d.ZERO, BLUE, 7f, 60, 0);
        Fx.send(w, Fx.RING, center, BLUE, 8f, 14);
        Fx.shake(w, center, 1.2f, 12, 24);
        Tech.sound(w, center, SoundEvents.BLOCK_BEACON_ACTIVATE, 2f, 1.7f);
        Tech.sound(w, p.getPos(), SoundEvents.ENTITY_ILLUSIONER_CAST_SPELL, 1f, 1.4f);
        Scheduler.repeat(60, 1, i -> {
            for (LivingEntity e : Tech.around(w, center, 8, p)) {
                Vec3d to = center.subtract(e.getPos().add(0, e.getHeight() * 0.5, 0));
                double d = to.length();
                Vec3d pull = d > 0.4 ? to.multiply(1.0 / d).multiply(Math.min(0.5, 0.12 + 0.7 / d)) : Vec3d.ZERO;
                e.setVelocity(e.getVelocity().multiply(0.55).add(pull));
                e.velocityModified = true;
                e.fallDistance = 0;
                if (d < 2.3 && i % 5 == 0) Tech.hurt(e, p, 3f);
            }
            if (i % 2 == 0) {
                Tech.dust(w, BLUE, 1.8f, center, 5, 0.5);
                Tech.particle(w, ParticleTypes.REVERSE_PORTAL, center, 12, 3.0, 0.05);
                Tech.particle(w, ParticleTypes.ELECTRIC_SPARK, center, 3, 0.6, 0.2);
            }
            if (i % 10 == 0) Tech.cutBlocks(w, center, 1.8, 2.0f, false);
            if (i == 59) {
                Fx.send(w, Fx.RING, center, BLUE, 7f, 16);
                Fx.shake(w, center, 1.8f, 10, 20);
                Tech.sound(w, center, SoundEvents.ENTITY_GENERIC_EXPLODE, 1.2f, 1.6f);
                for (LivingEntity e : Tech.around(w, center, 4, p)) {
                    Tech.hurt(e, p, 6f);
                    Tech.knockFrom(e, center, 0.9, 0.4);
                }
            }
        });
        return true;
    }

    /** Reversal: Red - a repulsive blast. */
    public static boolean red(ServerPlayerEntity p, PlayerState st) {
        ServerWorld w = p.getServerWorld();
        Tech.sound(w, p.getPos(), SoundEvents.BLOCK_BEACON_POWER_SELECT, 1.2f, 1.9f);
        Fx.send(w, Fx.SPHERE, hand(p), Vec3d.ZERO, RED, 0.35f, 12, 0);
        Scheduler.repeat(10, 1, i -> {
            if (!Tech.alive(p)) return;
            Tech.dust(w, RED, 1.2f, hand(p), 4, 0.15);
            Tech.particle(w, ParticleTypes.ELECTRIC_SPARK, hand(p), 2, 0.2, 0.1);
        });
        Scheduler.later(11, () -> {
            if (!Tech.alive(p)) return;
            TechniqueProjectileEntity.shoot(p, TechniqueProjectileEntity.RED, hand(p), Tech.look(p), 2.4, 0.9f, 12f, 40);
            Fx.shake(w, p.getPos(), 1.0f, 8, 8);
            Tech.sound(w, p.getPos(), SoundEvents.ENTITY_WITHER_SHOOT, 1f, 1.6f);
            Tech.knockFrom(p, p.getPos().add(Tech.look(p).multiply(2)), 0.25, 0.05);
        });
        return true;
    }

    /** Hollow Technique: Purple - erases everything on its path. */
    public static boolean purple(ServerPlayerEntity p, PlayerState st) {
        ServerWorld w = p.getServerWorld();
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 32, 3, false, false, false));
        p.sendMessage(Text.translatable("msg.cursedtech.purple_chant").formatted(Formatting.LIGHT_PURPLE, Formatting.ITALIC), true);
        Tech.sound(w, p.getPos(), SoundEvents.ENTITY_ELDER_GUARDIAN_CURSE, 0.8f, 1.5f);
        Scheduler.repeat(6, 5, i -> {
            if (!Tech.alive(p)) return;
            Vec3d look = Tech.look(p);
            Vec3d base = p.getEyePos().add(look.multiply(1.6)).add(0, -0.2, 0);
            double off = 1.6 * (1.0 - i / 6.0);
            Vec3d r = right(look);
            Fx.send(w, Fx.SPHERE, base.add(r.multiply(-off)), Vec3d.ZERO, BLUE, 0.45f, 6, 0);
            Fx.send(w, Fx.SPHERE, base.add(r.multiply(off)), Vec3d.ZERO, RED, 0.45f, 6, 0);
            Tech.sound(w, base, SoundEvents.BLOCK_BEACON_AMBIENT, 1f, 1.0f + i * 0.15f);
        });
        Scheduler.later(31, () -> {
            if (!Tech.alive(p)) return;
            Vec3d look = Tech.look(p);
            Vec3d start = p.getEyePos().add(look.multiply(2.0)).add(0, -0.2, 0);
            TechniqueProjectileEntity.shoot(p, TechniqueProjectileEntity.PURPLE, start, look, 1.5, 2.2f, 40f, 60);
            Fx.send(w, Fx.RING, start, PURPLE, 6f, 14);
            Fx.flashArea(w, start, 24, PURPLE, 0.45f);
            Fx.shake(w, start, 3.0f, 25, 40);
            Tech.sound(w, start, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, 3f, 0.6f);
            Tech.sound(w, start, SoundEvents.ENTITY_GENERIC_EXPLODE, 2f, 0.5f);
        });
        return true;
    }

    /** Short-range teleport. */
    public static boolean blink(ServerPlayerEntity p, PlayerState st) {
        ServerWorld w = p.getServerWorld();
        Vec3d dir = Tech.look(p);
        Vec3d start = p.getPos();
        BlockHitResult hit = Tech.rayBlock(p, 20);
        double dist = hit.getType() == HitResult.Type.MISS ? 20 : hit.getPos().distanceTo(p.getEyePos()) - 0.7;
        Vec3d target = null;
        for (double d = dist; d > 0.8; d -= 0.5) {
            Vec3d cand = start.add(dir.multiply(d));
            if (!DomainManager.canMoveTo(p, cand)) continue;
            Box box = p.getBoundingBox().offset(cand.subtract(start));
            if (w.isSpaceEmpty(p, box)) { target = cand; break; }
            if (w.isSpaceEmpty(p, box.offset(0, 1.1, 0))) { target = cand.add(0, 1.1, 0); break; }
        }
        if (target == null) {
            p.sendMessage(Text.translatable("msg.cursedtech.no_space").formatted(Formatting.GRAY), true);
            return false;
        }
        Fx.send(w, Fx.SPHERE, start.add(0, 1, 0), Vec3d.ZERO, BLUE, 0.8f, 8, 0);
        Fx.send(w, Fx.BEAM, start.add(0, 1, 0), target.subtract(start), BLUE, (float) target.distanceTo(start), 8, 0);
        Tech.particle(w, ParticleTypes.REVERSE_PORTAL, start.add(0, 1, 0), 30, 0.4, 0.1);
        p.requestTeleport(target.x, target.y, target.z);
        p.fallDistance = 0;
        Fx.send(w, Fx.RING, target.add(0, 0.1, 0), BLUE, 3f, 10);
        Tech.particle(w, ParticleTypes.END_ROD, target.add(0, 1, 0), 20, 0.4, 0.05);
        Tech.sound(w, target, SoundEvents.ENTITY_ENDERMAN_TELEPORT, 1f, 1.5f);
        return true;
    }

    public static boolean domain(ServerPlayerEntity p, PlayerState st) {
        return DomainManager.open(p, DomainManager.Type.VOID);
    }
}
