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
import net.minecraft.util.math.random.Random;

public final class SukunaTechniques {
    public static final int CRIMSON = 0xE0303A;
    public static final int FIRE = 0xFF7A1A;

    private SukunaTechniques() {}

    static Vec3d randomDir(Random r) {
        Vec3d v = new Vec3d(r.nextDouble() - 0.5, r.nextDouble() - 0.5, r.nextDouble() - 0.5);
        return v.lengthSquared() < 1.0E-4 ? new Vec3d(0, 1, 0) : v.normalize();
    }

    /** Dismantle: three flying slashes. */
    public static boolean dismantle(ServerPlayerEntity p, PlayerState st) {
        ServerWorld w = p.getServerWorld();
        Vec3d look = Tech.look(p);
        for (int k = -1; k <= 1; k++) {
            Vec3d d = look.rotateY((float) Math.toRadians(8 * k));
            TechniqueProjectileEntity.shoot(p, TechniqueProjectileEntity.SLASH, GojoTechniques.hand(p), d, 2.2, 1.2f, 9f, 22);
        }
        p.swingHand(net.minecraft.util.Hand.MAIN_HAND, true);
        Tech.sound(w, p.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.2f, 0.7f);
        Tech.sound(w, p.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 1f, 1.4f);
        return true;
    }

    /** Cleave: adapts to the target's toughness. */
    public static boolean cleave(ServerPlayerEntity p, PlayerState st) {
        ServerWorld w = p.getServerWorld();
        LivingEntity t = Tech.meleeTarget(p, 6);
        if (t == null) {
            p.sendMessage(Text.translatable("msg.cursedtech.no_target").formatted(Formatting.GRAY), true);
            return false;
        }
        float total = Math.min(60f, 8f + t.getMaxHealth() * 0.3f);
        p.swingHand(net.minecraft.util.Hand.MAIN_HAND, true);
        Scheduler.repeat(4, 2, i -> {
            if (!Tech.alive(t)) return;
            Vec3d c = t.getPos().add(0, t.getHeight() * 0.5, 0);
            Tech.hurt(t, p, total / 4f);
            Fx.send(w, Fx.SLASH, c, randomDir(p.getRandom()), CRIMSON, 1.4f + t.getWidth(), 8, 0);
            Tech.dust(w, 0x8A0010, 1.4f, c, 10, 0.4);
            Tech.particle(w, ParticleTypes.SWEEP_ATTACK, c, 1, 0.2, 0);
            Tech.sound(w, c, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 1.2f + i * 0.15f);
            if (i == 3) Fx.shake(w, c, 1.2f, 8, 10);
        });
        return true;
    }

    /** Open: Flame Arrow (Fuga). */
    public static boolean fuga(ServerPlayerEntity p, PlayerState st) {
        ServerWorld w = p.getServerWorld();
        p.sendMessage(Text.translatable("msg.cursedtech.fuga_chant").formatted(Formatting.GOLD, Formatting.ITALIC), true);
        Tech.sound(w, p.getPos(), SoundEvents.ITEM_FIRECHARGE_USE, 1.2f, 0.6f);
        Scheduler.repeat(20, 1, i -> {
            if (!Tech.alive(p)) return;
            double a = i * 0.6;
            Vec3d c = p.getPos().add(Math.cos(a) * 1.2, 0.3 + i * 0.08, Math.sin(a) * 1.2);
            Tech.particle(w, ParticleTypes.FLAME, c, 4, 0.05, 0.02);
            Tech.particle(w, ParticleTypes.FLAME, GojoTechniques.hand(p), 2, 0.1, 0.01);
            if (i % 5 == 0) Tech.sound(w, p.getPos(), SoundEvents.BLOCK_FIRE_AMBIENT, 1.5f, 0.8f);
        });
        Scheduler.later(21, () -> {
            if (!Tech.alive(p)) return;
            TechniqueProjectileEntity.shoot(p, TechniqueProjectileEntity.FIRE_ARROW, GojoTechniques.hand(p), Tech.look(p), 2.6, 1.4f, 18f, 40);
            Tech.sound(w, p.getPos(), SoundEvents.ENTITY_BLAZE_SHOOT, 2f, 0.5f);
            Fx.shake(w, p.getPos(), 1.2f, 10, 10);
        });
        return true;
    }

    /** World-cutting slash: an instant cut along the line of sight. */
    public static boolean worldSlash(ServerPlayerEntity p, PlayerState st) {
        ServerWorld w = p.getServerWorld();
        Vec3d a = p.getEyePos();
        Vec3d dir = Tech.look(p);
        Vec3d b = a.add(dir.multiply(40));
        Fx.send(w, Fx.BEAM, a.add(dir.multiply(0.8)), dir, 0xFFFFFF, 40f, 14, 0);
        Fx.send(w, Fx.SLASH, a.add(dir.multiply(3)), dir, CRIMSON, 3f, 10, 0);
        Fx.flashArea(w, a, 30, 0xFFFFFF, 0.5f);
        Fx.shake(w, a, 2.5f, 18, 40);
        Tech.sound(w, a, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, 2f, 1.4f);
        Tech.sound(w, a, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 2f, 0.5f);
        Box box = new Box(a, b).expand(2.0);
        for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, box,
                e -> e != p && e.isAlive() && !Tech.isAlly(p, e))) {
            Vec3d c = e.getPos().add(0, e.getHeight() * 0.5, 0);
            if (Tech.distToSegment(c, a, b) < 1.6 + e.getWidth() * 0.5) {
                Tech.hurt(e, p, 35f);
                Fx.send(w, Fx.SLASH, c, dir.crossProduct(new Vec3d(0, 1, 0)).add(0, 0.3, 0), CRIMSON, 2f + e.getWidth(), 10, 0);
                Tech.dust(w, 0x8A0010, 2f, c, 20, 0.5);
            }
        }
        if (Tech.griefing(w)) {
            for (double t = 1.5; t <= 40; t += 0.7) Tech.cutBlocks(w, a.add(dir.multiply(t)), 1.1, 30f, false);
        }
        for (double t = 1; t <= 40; t += 1) Tech.particle(w, ParticleTypes.SWEEP_ATTACK, a.add(dir.multiply(t)), 1, 0, 0);
        return true;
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
