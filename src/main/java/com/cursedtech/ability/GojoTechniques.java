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
        Vec3d center = Tech.aimPoint(p, 30).add(0, 0.6, 0);
        double pullRadius = 10.25;
        float burstRadius = 5.2f;
        int id = Fx.newId();
        Fx.send(w, Fx.SPHERE, hand(p), Vec3d.ZERO, BLUE, 0.35f, 7, 0);
        Fx.send(w, Fx.SPHERE, center, Vec3d.ZERO, BLUE, 1.45f, 62, id);
        Fx.send(w, Fx.SPIRAL, center, Vec3d.ZERO, BLUE, (float) pullRadius, 60, 0);
        Fx.send(w, Fx.RING, center, BLUE, (float) pullRadius, 14);
        Fx.shake(w, center, 0.75f, 9, 22);
        Tech.sound(w, center, SoundEvents.BLOCK_BEACON_ACTIVATE, 2f, 1.7f);
        Tech.sound(w, p.getPos(), SoundEvents.ENTITY_ILLUSIONER_CAST_SPELL, 1f, 1.4f);
        Scheduler.repeat(60, 1, i -> {
            if (!Tech.alive(p) || p.getWorld() != w) return;
            double buildup = 0.55 + 0.45 * Math.min(1, i / 8.0);
            for (LivingEntity e : Tech.around(w, center, pullRadius, p)) {
                Vec3d to = center.subtract(e.getPos().add(0, e.getHeight() * 0.5, 0));
                double d = to.length();
                Vec3d pull = d > 0.4 ? to.multiply(buildup * Math.min(0.63, 0.15 + 0.88 / d) / d) : Vec3d.ZERO;
                e.setVelocity(e.getVelocity().multiply(0.55).add(pull));
                e.velocityModified = true;
                e.fallDistance = 0;
                if (d < 2.9 && i % 5 == 0) Tech.hurt(e, p, 4f);
            }
            if (i % 2 == 0) {
                Tech.dust(w, BLUE, 1.8f, center, 3, 0.5);
                Tech.particle(w, ParticleTypes.REVERSE_PORTAL, center, 6, 3.0, 0.05);
                Tech.particle(w, ParticleTypes.ELECTRIC_SPARK, center, 2, 0.6, 0.2);
            }
            if (i % 10 == 0) Tech.cutBlocks(w, center, 1.8, 2.0f, false);
            if (i == 59) {
                Fx.send(w, Fx.RING, center, BLUE, burstRadius, 16);
                Fx.send(w, Fx.SPHERE, center, Vec3d.ZERO, BLUE, 1.6f, 8, 0);
                Fx.shake(w, center, 1.2f, 8, 20);
                Tech.sound(w, center, SoundEvents.ENTITY_GENERIC_EXPLODE, 1.2f, 1.6f);
                for (LivingEntity e : Tech.around(w, center, burstRadius, p)) {
                    Tech.hurt(e, p, 8f);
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
        Fx.send(w, Fx.SPHERE, hand(p), Vec3d.ZERO, RED, 0.3f, 6, 0);
        Scheduler.repeat(10, 1, i -> {
            if (!Tech.alive(p) || p.getWorld() != w) return;
            if (i % 3 == 0) Fx.send(w, Fx.SPHERE, hand(p), Vec3d.ZERO, RED, 0.3f + i * 0.04f, 6, 0);
            Tech.dust(w, RED, 1.2f, hand(p), 2, 0.15);
            Tech.particle(w, ParticleTypes.ELECTRIC_SPARK, hand(p), 1, 0.2, 0.1);
        });
        Scheduler.later(11, () -> {
            if (!Tech.alive(p) || p.getWorld() != w) return;
            Vec3d start = hand(p);
            Vec3d look = Tech.look(p);
            TechniqueProjectileEntity.shoot(p, TechniqueProjectileEntity.RED, start, look, 2.4, 1.16f, 16f, 50);
            Fx.send(w, Fx.BEAM, start, look, RED, 2.4f, 5, 0);
            Fx.shake(w, p.getPos(), 0.75f, 7, 8);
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
            if (!Tech.alive(p) || p.getWorld() != w) return;
            Vec3d look = Tech.look(p);
            Vec3d base = p.getEyePos().add(look.multiply(1.6)).add(0, -0.2, 0);
            double off = 1.6 * (1.0 - i / 6.0);
            Vec3d r = right(look);
            Fx.send(w, Fx.SPHERE, base.add(r.multiply(-off)), Vec3d.ZERO, BLUE, 0.45f, 6, 0);
            Fx.send(w, Fx.SPHERE, base.add(r.multiply(off)), Vec3d.ZERO, RED, 0.45f, 6, 0);
            Tech.sound(w, base, SoundEvents.BLOCK_BEACON_AMBIENT, 1f, 1.0f + i * 0.15f);
        });
        Scheduler.later(31, () -> {
            if (!Tech.alive(p) || p.getWorld() != w) return;
            Vec3d look = Tech.look(p);
            Vec3d start = p.getEyePos().add(look.multiply(2.0)).add(0, -0.2, 0);
            TechniqueProjectileEntity.shoot(p, TechniqueProjectileEntity.PURPLE, start, look, 1.5, 2.9f, 52f, 75);
            Fx.send(w, Fx.RING, start, PURPLE, 6f, 14);
            Fx.flashArea(w, start, 14, PURPLE, 0.23f);
            Fx.shake(w, start, 1.5f, 14, 26);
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
        double range = 26;
        BlockHitResult hit = Tech.rayBlock(p, range);
        double dist = hit.getType() == HitResult.Type.MISS ? range : hit.getPos().distanceTo(p.getEyePos()) - 0.7;
        Vec3d target = null;
        for (double d = dist; d > 0.8; d -= 0.5) {
            Vec3d cand = start.add(dir.multiply(d));
            if (!DomainManager.canMoveTo(p, cand)) continue;
            Box box = p.getBoundingBox().offset(cand.subtract(start));
            if (w.isSpaceEmpty(p, box)) { target = cand; break; }
            Vec3d raised = cand.add(0, 1.1, 0);
            if (DomainManager.canMoveTo(p, raised) && w.isSpaceEmpty(p, box.offset(0, 1.1, 0))) {
                target = raised;
                break;
            }
        }
        if (target == null) {
            p.sendMessage(Text.translatable("msg.cursedtech.no_space").formatted(Formatting.GRAY), true);
            return false;
        }
        Fx.send(w, Fx.SPHERE, start.add(0, 1, 0), Vec3d.ZERO, BLUE, 0.8f, 8, 0);
        Fx.send(w, Fx.BEAM, start.add(0, 1, 0), target.subtract(start), BLUE, (float) target.distanceTo(start), 8, 0);
        Tech.particle(w, ParticleTypes.REVERSE_PORTAL, start.add(0, 1, 0), 18, 0.4, 0.1);
        p.requestTeleport(target.x, target.y, target.z);
        p.fallDistance = 0;
        Fx.send(w, Fx.RING, target.add(0, 0.1, 0), BLUE, 3f, 10);
        Fx.send(w, Fx.SPHERE, target.add(0, 1, 0), Vec3d.ZERO, BLUE, 0.55f, 6, 0);
        Tech.particle(w, ParticleTypes.END_ROD, target.add(0, 1, 0), 12, 0.4, 0.05);
        Tech.sound(w, target, SoundEvents.ENTITY_ENDERMAN_TELEPORT, 1f, 1.5f);
        return true;
    }

    public static boolean domain(ServerPlayerEntity p, PlayerState st) {
        return DomainManager.open(p, DomainManager.Type.VOID);
    }
}
