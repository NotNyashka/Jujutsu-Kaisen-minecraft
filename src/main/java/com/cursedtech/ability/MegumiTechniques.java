package com.cursedtech.ability;

import com.cursedtech.Fx;
import com.cursedtech.Scheduler;
import com.cursedtech.Tech;
import com.cursedtech.domain.DomainManager;
import com.cursedtech.state.PlayerState;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

public final class MegumiTechniques {
    public static final int SHADOW = 0x6B5BD6;

    private MegumiTechniques() {}

    public static void spawnDogs(ServerPlayerEntity p, int count, int lifetime) {
        ServerWorld w = p.getServerWorld();
        Vec3d look = Tech.look(p);
        HostileEntity nearest = null;
        double best = Double.MAX_VALUE;
        for (HostileEntity h : w.getEntitiesByClass(HostileEntity.class, p.getBoundingBox().expand(16), LivingEntity::isAlive)) {
            double d = h.squaredDistanceTo(p);
            if (d < best) { best = d; nearest = h; }
        }
        for (int k = 0; k < count; k++) {
            WolfEntity wolf = EntityType.WOLF.create(w);
            if (wolf == null) continue;
            float ang = (k % 2 == 0 ? 1f : -1f) * (1.0f + 0.3f * (k / 2));
            Vec3d pos = p.getPos().add(new Vec3d(look.x, 0, look.z).normalize().rotateY(ang).multiply(1.8));
            wolf.refreshPositionAndAngles(pos.x, p.getY(), pos.z, p.getYaw(), 0);
            wolf.setTamed(true, true);
            wolf.setOwner(p);
            setAttr(wolf.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH), 40);
            setAttr(wolf.getAttributeInstance(EntityAttributes.GENERIC_ATTACK_DAMAGE), 7);
            setAttr(wolf.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED), 0.42);
            wolf.setHealth(40f);
            wolf.setCustomName(Text.translatable(k % 2 == 0 ? "entity.cursedtech.dog_white" : "entity.cursedtech.dog_black")
                .formatted(k % 2 == 0 ? Formatting.WHITE : Formatting.DARK_GRAY));
            wolf.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, lifetime, 0, false, false, false));
            if (nearest != null) wolf.setTarget(nearest);
            w.spawnEntity(wolf);
            Vec3d c = wolf.getPos();
            Fx.send(w, Fx.RING, c.add(0, 0.05, 0), 0x1A1030, 2.5f, 16);
            Tech.particle(w, ParticleTypes.SQUID_INK, c.add(0, 0.5, 0), 25, 0.4, 0.05);
            Scheduler.later(lifetime, () -> {
                if (wolf.isRemoved()) return;
                Tech.particle(w, ParticleTypes.SQUID_INK, wolf.getPos().add(0, 0.5, 0), 25, 0.4, 0.05);
                wolf.discard();
            });
        }
        Tech.sound(w, p.getPos(), SoundEvents.ENTITY_WOLF_HOWL, 1.2f, 0.8f);
    }

    private static void setAttr(EntityAttributeInstance inst, double v) {
        if (inst != null) inst.setBaseValue(v);
    }

    public static boolean divineDogs(ServerPlayerEntity p, PlayerState st) {
        p.sendMessage(Text.translatable("msg.cursedtech.dogs_chant").formatted(Formatting.DARK_PURPLE, Formatting.ITALIC), true);
        spawnDogs(p, 2, 900);
        return true;
    }

    /** Nue: short flight on a thunder bird. */
    public static boolean nue(ServerPlayerEntity p, PlayerState st) {
        ServerWorld w = p.getServerWorld();
        boolean survival = !p.isCreative() && !p.isSpectator();
        if (survival) {
            p.getAbilities().allowFlying = true;
            p.getAbilities().flying = true;
            p.sendAbilitiesUpdate();
        }
        Tech.push(p, new Vec3d(0, 0.9, 0));
        Fx.send(w, Fx.RING, p.getPos(), SHADOW, 3.5f, 14);
        Tech.sound(w, p.getPos(), SoundEvents.ENTITY_PHANTOM_FLAP, 2f, 0.6f);
        Tech.sound(w, p.getPos(), SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 0.4f, 1.8f);
        Scheduler.repeat(24, 10, i -> {
            if (!Tech.alive(p)) return;
            Tech.particle(w, ParticleTypes.ELECTRIC_SPARK, p.getPos().add(0, 2.2, 0), 10, 0.8, 0.1);
            Tech.particle(w, ParticleTypes.SQUID_INK, p.getPos().add(0, 2.3, 0), 3, 0.9, 0.01);
            if (i % 4 == 0) Tech.sound(w, p.getPos(), SoundEvents.ENTITY_PHANTOM_FLAP, 1f, 0.7f);
        });
        Scheduler.later(240, () -> {
            if (p.isRemoved()) return;
            if (survival && !p.isCreative() && !p.isSpectator()) {
                p.getAbilities().allowFlying = false;
                p.getAbilities().flying = false;
                p.sendAbilitiesUpdate();
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 120, 0, false, false, true));
            }
            p.sendMessage(Text.translatable("msg.cursedtech.nue_end").formatted(Formatting.GRAY), true);
        });
        return true;
    }

    /** Sink into the shadows and burst out. */
    public static boolean shadowDive(ServerPlayerEntity p, PlayerState st) {
        ServerWorld w = p.getServerWorld();
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, 80, 0, false, false, true));
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 80, 2, false, false, true));
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 80, 1, false, false, true));
        Fx.send(w, Fx.RING, p.getPos().add(0, 0.05, 0), 0x120A20, 3f, 18);
        Tech.particle(w, ParticleTypes.SQUID_INK, p.getPos().add(0, 0.3, 0), 40, 0.6, 0.05);
        Tech.sound(w, p.getPos(), SoundEvents.ENTITY_ENDERMAN_TELEPORT, 1f, 0.5f);
        Scheduler.repeat(16, 5, i -> {
            if (!Tech.alive(p)) return;
            Tech.particle(w, ParticleTypes.SQUID_INK, p.getPos().add(0, 0.1, 0), 6, 0.3, 0.01);
        });
        Scheduler.later(80, () -> {
            if (!Tech.alive(p)) return;
            Vec3d c = p.getPos();
            Fx.send(w, Fx.RING, c.add(0, 0.1, 0), SHADOW, 5f, 14);
            Fx.send(w, Fx.PILLAR, c, Vec3d.ZERO, 0x2A1850, 1.0f, 16, 0);
            Tech.particle(w, ParticleTypes.SQUID_INK, c.add(0, 1, 0), 60, 1.2, 0.1);
            Tech.sound(w, c, SoundEvents.ENTITY_EVOKER_CAST_SPELL, 1f, 0.6f);
            for (LivingEntity e : Tech.around(w, c, 5, p)) {
                e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 2));
                Tech.hurt(e, p, 5f);
                Tech.knockFrom(e, c, 0.6, 0.3);
            }
        });
        return true;
    }

    public static boolean domain(ServerPlayerEntity p, PlayerState st) {
        return DomainManager.open(p, DomainManager.Type.GARDEN);
    }

    static boolean unused(Box b) { return b == null; }
}
