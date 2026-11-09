package com.cursedtech.ability;

import com.cursedtech.Fx;
import com.cursedtech.Scheduler;
import com.cursedtech.Tech;
import com.cursedtech.domain.DomainManager;
import com.cursedtech.entity.DivineDogEntity;
import com.cursedtech.registry.ModEntities;
import com.cursedtech.registry.ModParticles;
import com.cursedtech.registry.ModSounds;
import com.cursedtech.state.PlayerState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

public final class MegumiTechniques {
    public static final int SHADOW = 0x6B5BD6;

    private MegumiTechniques() {}

    /** Summons Divine Dogs in white/black pairs. fromDomain dogs belong to Chimera Shadow Garden. */
    public static List<DivineDogEntity> spawnDogs(ServerPlayerEntity p, int count, int lifetime, boolean fromDomain) {
        ServerWorld w = p.getServerWorld();
        Vec3d look = Tech.look(p);
        Vec3d flat = new Vec3d(look.x, 0, look.z);
        flat = flat.lengthSquared() < 1.0E-4 ? new Vec3d(0, 0, 1) : flat.normalize();
        HostileEntity nearest = null;
        double best = Double.MAX_VALUE;
        for (HostileEntity h : w.getEntitiesByClass(HostileEntity.class, p.getBoundingBox().expand(16), LivingEntity::isAlive)) {
            double d = h.squaredDistanceTo(p);
            if (d < best) {
                best = d;
                nearest = h;
            }
        }
        List<DivineDogEntity> dogs = new ArrayList<>();
        DivineDogEntity pending = null;
        for (int k = 0; k < count; k++) {
            DivineDogEntity dog = ModEntities.DIVINE_DOG.create(w);
            if (dog == null) continue;
            boolean white = k % 2 == 0;
            float ang = (white ? 1f : -1f) * (1.0f + 0.3f * (k / 2));
            Vec3d pos = p.getPos().add(flat.rotateY(ang).multiply(1.8));
            dog.refreshPositionAndAngles(pos.x, p.getY(), pos.z, p.getYaw(), 0);
            dog.bind(p);
            dog.setKind(white ? DivineDogEntity.WHITE : DivineDogEntity.BLACK);
            dog.applyStats();
            dog.setLife(lifetime);
            dog.setFromDomain(fromDomain);
            dog.setCustomName(Text.translatable(white ? "entity.cursedtech.dog_white" : "entity.cursedtech.dog_black")
                .formatted(white ? Formatting.WHITE : Formatting.DARK_GRAY));
            dog.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, lifetime, 0, false, false, false));
            if (nearest != null) dog.setTarget(nearest);
            if (!w.spawnEntity(dog)) continue;
            if (white) {
                pending = dog;
            } else if (pending != null) {
                pending.setPartner(dog.getUuid());
                dog.setPartner(pending.getUuid());
                pending = null;
            }
            dogs.add(dog);
            Vec3d c = dog.getPos();
            Fx.send(w, Fx.RING, c.add(0, 0.05, 0), 0x1A1030, 2.5f, 16);
            Fx.send(w, Fx.PILLAR, c, Vec3d.ZERO, white ? 0xC8C8E8 : DivineDogEntity.SHADOW_COLOR, 0.7f, 14, 0);
            Tech.particle(w, ModParticles.SHADOW, c.add(0, 0.4, 0), 30, 0.45, 0.04);
            Tech.particle(w, ParticleTypes.SQUID_INK, c.add(0, 0.3, 0), 10, 0.4, 0.03);
        }
        Tech.sound(w, p.getPos(), SoundEvents.ENTITY_WOLF_HOWL, 1.2f, 0.8f);
        Tech.sound(w, p.getPos(), ModSounds.SHADOW, 1f, 0.9f);
        return dogs;
    }

    public static boolean divineDogs(ServerPlayerEntity p, PlayerState st) {
        ServerWorld w = p.getServerWorld();
        for (DivineDogEntity old : w.getEntitiesByClass(DivineDogEntity.class, p.getBoundingBox().expand(128),
            d -> !d.isFromDomain() && p.getUuid().equals(d.getOwnerUuid()))) {
            old.dismiss();
        }
        p.sendMessage(Text.translatable("msg.cursedtech.dogs_chant").formatted(Formatting.DARK_PURPLE, Formatting.ITALIC), true);
        spawnDogs(p, 2, 900, false);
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
            Tech.particle(w, ModParticles.SHADOW, p.getPos().add(0, 2.3, 0), 3, 0.9, 0.01);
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
        Tech.particle(w, ModParticles.SHADOW, p.getPos().add(0, 0.4, 0), 40, 0.6, 0.04);
        Tech.particle(w, ParticleTypes.SQUID_INK, p.getPos().add(0, 0.3, 0), 20, 0.6, 0.05);
        Tech.sound(w, p.getPos(), SoundEvents.ENTITY_ENDERMAN_TELEPORT, 1f, 0.5f);
        Tech.sound(w, p.getPos(), ModSounds.SHADOW, 1f, 0.8f);
        Scheduler.repeat(16, 5, i -> {
            if (!Tech.alive(p)) return;
            Tech.particle(w, ModParticles.SHADOW, p.getPos().add(0, 0.1, 0), 4, 0.3, 0.01);
        });
        Scheduler.later(80, () -> {
            if (!Tech.alive(p)) return;
            Vec3d c = p.getPos();
            Fx.send(w, Fx.RING, c.add(0, 0.1, 0), SHADOW, 5f, 14);
            Fx.send(w, Fx.PILLAR, c, Vec3d.ZERO, 0x2A1850, 1.0f, 16, 0);
            Tech.particle(w, ModParticles.SHADOW, c.add(0, 1, 0), 60, 1.2, 0.08);
            Tech.particle(w, ParticleTypes.SQUID_INK, c.add(0, 1, 0), 20, 1.2, 0.1);
            Tech.sound(w, c, SoundEvents.ENTITY_EVOKER_CAST_SPELL, 1f, 0.6f);
            Tech.sound(w, c, ModSounds.SHADOW, 1.2f, 0.6f);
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
}
