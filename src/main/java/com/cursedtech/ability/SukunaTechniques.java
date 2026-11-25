package com.cursedtech.ability;

import com.cursedtech.Fx;
import com.cursedtech.Scheduler;
import com.cursedtech.Tech;
import com.cursedtech.domain.DomainManager;
import com.cursedtech.entity.TechniqueProjectileEntity;
import com.cursedtech.state.PlayerState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

public final class SukunaTechniques {
    public static final int CRIMSON = 0xE0303A;
    public static final int FIRE = 0xFF7A1A;

    private SukunaTechniques() {}

    /** Dismantle: three flying slashes. */
    public static boolean dismantle(ServerPlayerEntity p, PlayerState st) {
        ServerWorld w = p.getServerWorld();
        p.swingHand(net.minecraft.util.Hand.MAIN_HAND, true);
        Fx.send(w, Fx.SLASH, GojoTechniques.hand(p), Tech.look(p), CRIMSON, 0.75f, 4, 0);
        Scheduler.later(3, () -> {
            if (!Tech.alive(p) || p.getWorld() != w) return;
            Vec3d look = Tech.look(p);
            Vec3d hand = GojoTechniques.hand(p);
            for (int k = -1; k <= 1; k++) {
                Vec3d d = look.rotateY((float) Math.toRadians(8 * k));
                TechniqueProjectileEntity.shoot(p, TechniqueProjectileEntity.SLASH, hand, d, 2.2, 1.65f, 12f, 28);
            }
            Tech.sound(w, p.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.2f, 0.7f);
            Tech.sound(w, p.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 1f, 1.4f);
        });
        return true;
    }

    /** Cleave: adapts to the target's toughness. */
    public static boolean cleave(ServerPlayerEntity p, PlayerState st) {
        ServerWorld w = p.getServerWorld();
        LivingEntity t = Tech.meleeTarget(p, 7.5);
        if (t == null) {
            p.sendMessage(Text.translatable("msg.cursedtech.no_target").formatted(Formatting.GRAY), true);
            return false;
        }
        float total = Math.min(78f, 10.5f + t.getMaxHealth() * 0.39f);
        p.swingHand(net.minecraft.util.Hand.MAIN_HAND, true);
        Fx.send(w, Fx.SLASH, GojoTechniques.hand(p), Tech.look(p), CRIMSON, 0.85f, 5, 0);
        Scheduler.repeat(4, 2, i -> {
            if (!Tech.alive(p) || !Tech.alive(t) || p.getWorld() != w || t.getWorld() != w) return;
            Vec3d c = t.getPos().add(0, t.getHeight() * 0.5, 0);
            Tech.hurt(t, p, total / 4f);
            Vec3d cut = c.subtract(p.getEyePos()).normalize().rotateY((i % 2 == 0 ? -1 : 1) * 0.35f);
            Fx.send(w, Fx.SLASH, c, cut, CRIMSON, 1.4f + t.getWidth(), 8, 0);
            Tech.dust(w, 0x8A0010, 1.4f, c, 6, 0.4);
            Tech.particle(w, ParticleTypes.SWEEP_ATTACK, c, 1, 0.2, 0);
            Tech.sound(w, c, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 1.2f + i * 0.15f);
            if (i == 3) {
                Fx.send(w, Fx.RING, c, CRIMSON, 1.9f, 8);
                Fx.shake(w, c, 0.8f, 8, 10);
            }
        });
        return true;
    }

    /** Open: Flame Arrow (Fuga). */
    public static boolean fuga(ServerPlayerEntity p, PlayerState st) {
        ServerWorld w = p.getServerWorld();
        p.sendMessage(Text.translatable("msg.cursedtech.fuga_chant").formatted(Formatting.GOLD, Formatting.ITALIC), true);
        Tech.sound(w, p.getPos(), SoundEvents.ITEM_FIRECHARGE_USE, 1.2f, 0.6f);
        Fx.send(w, Fx.SPHERE, GojoTechniques.hand(p), Vec3d.ZERO, FIRE, 0.35f, 7, 0);
        Scheduler.repeat(20, 1, i -> {
            if (!Tech.alive(p) || p.getWorld() != w) return;
            double a = i * 0.6;
            Vec3d c = p.getPos().add(Math.cos(a) * 1.2, 0.3 + i * 0.08, Math.sin(a) * 1.2);
            Tech.particle(w, ParticleTypes.FLAME, c, 3, 0.05, 0.02);
            Tech.particle(w, ParticleTypes.FLAME, GojoTechniques.hand(p), 2, 0.1, 0.01);
            if (i % 5 == 0) {
                Fx.send(w, Fx.SPHERE, GojoTechniques.hand(p), Vec3d.ZERO, FIRE, 0.35f + i * 0.03f, 7, 0);
                Tech.sound(w, p.getPos(), SoundEvents.BLOCK_FIRE_AMBIENT, 1.5f, 0.8f);
            }
        });
        Scheduler.later(21, () -> {
            if (!Tech.alive(p) || p.getWorld() != w) return;
            Vec3d hand = GojoTechniques.hand(p);
            Vec3d look = Tech.look(p);
            TechniqueProjectileEntity.shoot(p, TechniqueProjectileEntity.FIRE_ARROW, hand, look, 2.6, 1.95f, 24f, 50);
            Fx.send(w, Fx.BEAM, hand, look, FIRE, 3.5f, 6, 0);
            Tech.sound(w, p.getPos(), SoundEvents.ENTITY_BLAZE_SHOOT, 2f, 0.5f);
            Fx.shake(w, p.getPos(), 0.9f, 8, 10);
        });
        return true;
    }

    /** World-cutting slash: a focused cut along the line of sight. */
    public static boolean worldSlash(ServerPlayerEntity p, PlayerState st) {
        ServerWorld w = p.getServerWorld();
        Vec3d windup = GojoTechniques.hand(p);
        Fx.send(w, Fx.SLASH, windup, Tech.look(p).rotateY(0.45f), CRIMSON, 1.7f, 9, 0);
        Fx.send(w, Fx.SPHERE, windup, Vec3d.ZERO, CRIMSON, 0.32f, 8, 0);
        Tech.sound(w, windup, SoundEvents.BLOCK_BEACON_POWER_SELECT, 0.6f, 0.5f);
        Scheduler.later(7, () -> releaseWorldSlash(p, w));
        return true;
    }

    private static void releaseWorldSlash(ServerPlayerEntity p, ServerWorld w) {
        if (!Tech.alive(p) || p.getWorld() != w) return;
        Vec3d a = p.getEyePos();
        Vec3d dir = Tech.look(p);
        float range = 51f;
        double radius = 2.05;
        Vec3d b = a.add(dir.multiply(range));
        Fx.wideBeam(w, a, b, CRIMSON, (float) radius, 14);
        Fx.send(w, Fx.SLASH, a.add(dir.multiply(3)), dir, CRIMSON, 3f, 10, 0);
        Fx.flashArea(w, a, 18, 0xFFFFFF, 0.23f);
        Fx.shake(w, a, 1.4f, 12, 30);
        Tech.sound(w, a, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, 2f, 1.4f);
        Tech.sound(w, a, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 2f, 0.5f);
        Box box = new Box(a, b).expand(radius);
        for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, box,
                e -> e != p && e.isAlive() && !Tech.isAlly(p, e))) {
            Vec3d c = e.getPos().add(0, e.getHeight() * 0.5, 0);
            if (Tech.distToSegment(c, a, b) < radius + e.getWidth() * 0.5) {
                Tech.hurt(e, p, 46f);
                Fx.send(w, Fx.SLASH, c, dir.crossProduct(new Vec3d(0, 1, 0)).add(0, 0.3, 0), CRIMSON, 2f + e.getWidth(), 10, 0);
                Tech.dust(w, 0x8A0010, 2f, c, 9, 0.5);
            }
        }
        if (Tech.griefing(w)) {
            for (double t = 1.5; t <= range; t += 0.7) Tech.cutBlocks(w, a.add(dir.multiply(t)), 1.1, 30f, false);
        }
        for (double t = 1; t <= range; t += 2.5) Tech.particle(w, ParticleTypes.SWEEP_ATTACK, a.add(dir.multiply(t)), 1, 0, 0);
        Fx.send(w, Fx.SLASH, b, dir, CRIMSON, (float) radius, 8, 0);
    }

    public static boolean domain(ServerPlayerEntity p, PlayerState st) {
        return DomainManager.open(p, DomainManager.Type.SHRINE);
    }

    /** Regeneration with reverse cursed technique. */
    public static void passive(ServerPlayerEntity p, PlayerState st) {
        if (++st.passiveTimer < 40) return;
        st.passiveTimer = 0;
        if (st.energy > 20 && p.getHealth() < p.getMaxHealth()) {
            p.heal(1f);
            if (!p.isCreative()) st.energy -= 1;
        }
    }
}
