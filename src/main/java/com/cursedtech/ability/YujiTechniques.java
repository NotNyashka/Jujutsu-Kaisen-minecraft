package com.cursedtech.ability;

import com.cursedtech.Fx;
import com.cursedtech.Scheduler;
import com.cursedtech.Tech;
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
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class YujiTechniques {
    public static final int CURSED = 0xFF4D6D;
    public static final int DIVERGENT = 0x5AA9FF;

    private YujiTechniques() {}

    private static Text noTarget() {
        return Text.translatable("msg.cursedtech.no_target").formatted(Formatting.GRAY);
    }

    public static boolean blackFlash(ServerPlayerEntity p, PlayerState st) {
        ServerWorld w = p.getServerWorld();
        LivingEntity t = Tech.meleeTarget(p, 4.5);
        if (t == null) { p.sendMessage(noTarget(), true); return false; }
        p.swingHand(Hand.MAIN_HAND, true);
        Vec3d c = t.getPos().add(0, t.getHeight() * 0.5, 0);
        if (p.getRandom().nextFloat() < 0.4f) {
            Tech.punch(t, p, 25f);
            Tech.knockFrom(t, p.getPos(), 1.6, 0.45);
            Fx.send(w, Fx.BOLTS, c, Tech.look(p), 0xFF1030, 3.2f, 16, 0);
            Fx.send(w, Fx.RING, c, 0xFF1030, 5f, 12);
            Fx.shake(w, c, 2.8f, 14, 16);
            Fx.flash(p, 0x200000, 0.45f);
            Tech.particle(w, ParticleTypes.SQUID_INK, c, 30, 0.5, 0.3);
            Tech.dust(w, 0xFF0020, 2f, c, 30, 0.6);
            Tech.sound(w, c, SoundEvents.ENTITY_GENERIC_EXPLODE, 1f, 1.8f);
            Tech.sound(w, c, SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT, 1.5f, 1.2f);
            p.sendMessage(Text.literal("黒閃!  BLACK FLASH").formatted(Formatting.DARK_RED, Formatting.BOLD), true);
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 120, 0, false, false, true));
            st.energy += 10;
        } else {
            Tech.punch(t, p, 10f);
            Tech.knockFrom(t, p.getPos(), 0.8, 0.25);
            Fx.send(w, Fx.RING, c, CURSED, 2f, 8);
            Tech.particle(w, ParticleTypes.CRIT, c, 15, 0.3, 0.3);
            Tech.sound(w, c, SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 1.2f, 0.8f);
        }
        return true;
    }

    public static boolean divergentFist(ServerPlayerEntity p, PlayerState st) {
        ServerWorld w = p.getServerWorld();
        LivingEntity t = Tech.meleeTarget(p, 4.0);
        if (t == null) { p.sendMessage(noTarget(), true); return false; }
        p.swingHand(Hand.MAIN_HAND, true);
        Tech.punch(t, p, 7f);
        Tech.knockFrom(t, p.getPos(), 0.3, 0.1);
        Vec3d c0 = t.getPos().add(0, t.getHeight() * 0.5, 0);
        Tech.particle(w, ParticleTypes.CRIT, c0, 10, 0.3, 0.2);
        Tech.sound(w, c0, SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1f, 1f);
        Scheduler.later(8, () -> {
            if (!Tech.alive(t)) return;
            Vec3d c = t.getPos().add(0, t.getHeight() * 0.5, 0);
            Tech.hurt(t, p, 9f);
            Tech.knockFrom(t, p.getPos(), 1.1, 0.35);
            Fx.send(w, Fx.RING, c, DIVERGENT, 4f, 12);
            Fx.send(w, Fx.SPHERE, c, Vec3d.ZERO, DIVERGENT, 0.9f, 6, 0);
            Fx.shake(w, c, 1.3f, 8, 12);
            Tech.dust(w, DIVERGENT, 1.6f, c, 25, 0.5);
            Tech.sound(w, c, SoundEvents.ENTITY_GENERIC_EXPLODE, 0.7f, 1.6f);
            for (LivingEntity e : Tech.around(w, c, 3, p)) {
                if (e == t) continue;
                Tech.hurt(e, p, 4f);
                Tech.knockFrom(e, c, 0.7, 0.3);
            }
        });
        return true;
    }

    public static boolean dash(ServerPlayerEntity p, PlayerState st) {
        ServerWorld w = p.getServerWorld();
        Vec3d d = Tech.look(p);
        Vec3d flat = new Vec3d(d.x, Math.max(-0.2, Math.min(d.y, 0.35)), d.z).normalize();
        p.setVelocity(flat.multiply(2.3));
        p.velocityModified = true;
        p.fallDistance = 0;
        Tech.sound(w, p.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 1.6f);
        Fx.send(w, Fx.RING, p.getPos().add(0, 0.1, 0), CURSED, 2.5f, 10);
        Set<UUID> hit = new HashSet<>();
        Scheduler.repeat(9, 1, i -> {
            if (!Tech.alive(p)) return;
            Vec3d c = p.getPos().add(0, 1, 0);
            Tech.dust(w, CURSED, 1.3f, c, 6, 0.3);
            Tech.particle(w, ParticleTypes.CLOUD, p.getPos(), 2, 0.2, 0.01);
            for (LivingEntity e : Tech.around(w, c, 2.0, p)) {
                if (!hit.add(e.getUuid())) continue;
                Tech.punch(e, p, 8f);
                Tech.knockFrom(e, p.getPos(), 1.0, 0.35);
                Fx.send(w, Fx.RING, e.getPos().add(0, e.getHeight() * 0.5, 0), CURSED, 2f, 8);
                Tech.sound(w, c, SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 1f, 1f);
            }
            if (i == 8) p.fallDistance = 0;
        });
        return true;
    }

    public static boolean combo(ServerPlayerEntity p, PlayerState st) {
        ServerWorld w = p.getServerWorld();
        LivingEntity t = Tech.meleeTarget(p, 4.0);
        if (t == null) { p.sendMessage(noTarget(), true); return false; }
        Scheduler.repeat(6, 3, i -> {
            if (!Tech.alive(p) || !Tech.alive(t) || t.squaredDistanceTo(p) > 49) return;
            p.swingHand(i % 2 == 0 ? Hand.MAIN_HAND : Hand.OFF_HAND, true);
            Vec3d c = t.getPos().add(0, t.getHeight() * 0.5, 0);
            Tech.punch(t, p, 3f);
            t.setVelocity(t.getVelocity().multiply(0.2));
            t.velocityModified = true;
            Tech.particle(w, ParticleTypes.CRIT, c, 8, 0.3, 0.3);
            Fx.send(w, Fx.RING, c, CURSED, 1.2f + i * 0.15f, 6);
            Tech.sound(w, c, SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 0.9f, 0.9f + i * 0.1f);
        });
        Scheduler.later(20, () -> {
            if (!Tech.alive(p) || !Tech.alive(t) || t.squaredDistanceTo(p) > 49) return;
            p.swingHand(Hand.MAIN_HAND, true);
            Vec3d c = t.getPos().add(0, t.getHeight() * 0.5, 0);
            Tech.punch(t, p, 8f);
            Tech.push(t, new Vec3d(0, 1.15, 0));
            Fx.send(w, Fx.RING, c, CURSED, 3.5f, 12);
            Fx.send(w, Fx.PILLAR, t.getPos(), Vec3d.ZERO, CURSED, 0.6f, 12, 0);
            Fx.shake(w, c, 1.4f, 8, 10);
            Tech.sound(w, c, SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 1.3f, 0.6f);
        });
        return true;
    }

    /** Superhuman physique. */
    public static void passive(ServerPlayerEntity p, PlayerState st) {
        if (++st.passiveTimer < 40) return;
        st.passiveTimer = 0;
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 60, 0, true, false, false));
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.JUMP_BOOST, 60, 0, true, false, false));
    }
}
