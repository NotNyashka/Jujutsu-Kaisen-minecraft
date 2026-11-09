package com.cursedtech.domain;

import com.cursedtech.Fx;
import com.cursedtech.Tech;
import com.cursedtech.ability.MegumiTechniques;
import com.cursedtech.ability.SukunaTechniques;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Domain expansions: a dome where the owner's technique always hits. */
public final class DomainManager {
    public enum Type {
        VOID("void", 0x8FD8FF, 14, 200, Formatting.AQUA),
        SHRINE("shrine", 0xC0101E, 16, 200, Formatting.DARK_RED),
        GARDEN("garden", 0x3A2A7A, 14, 220, Formatting.DARK_PURPLE);

        public final String key;
        public final int color;
        public final double radius;
        public final int duration;
        public final Formatting format;

        Type(String key, int color, double radius, int duration, Formatting format) {
            this.key = key;
            this.color = color;
            this.radius = radius;
            this.duration = duration;
            this.format = format;
        }
    }

    private static final class Domain {
        UUID owner;
        ServerWorld world;
        Vec3d center;
        Type type;
        int age;
        int fxId;
    }

    private static final List<Domain> ACTIVE = new ArrayList<>();

    private DomainManager() {}

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(DomainManager::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> ACTIVE.clear());
    }

    public static boolean hasDomain(UUID owner) {
        for (Domain d : ACTIVE) if (d.owner.equals(owner)) return true;
        return false;
    }

    public static boolean open(ServerPlayerEntity p, Type type) {
        if (hasDomain(p.getUuid())) {
            p.sendMessage(Text.translatable("msg.cursedtech.domain_active").formatted(Formatting.GRAY), true);
            return false;
        }
        ServerWorld w = p.getServerWorld();
        Domain d = new Domain();
        d.owner = p.getUuid();
        d.world = w;
        d.center = p.getPos();
        d.type = type;
        d.fxId = Fx.newId();
        ACTIVE.add(d);

        Fx.send(w, Fx.DOME, d.center, new Vec3d(type.ordinal(), 0, 0), type.color, (float) type.radius, type.duration, d.fxId);
        Fx.send(w, Fx.RING, d.center.add(0, 0.1, 0), type.color, (float) type.radius * 1.4f, 24);
        Fx.flashArea(w, d.center, type.radius * 2, type == Type.VOID ? 0xFFFFFF : 0x000000, 0.8f);
        Fx.shake(w, d.center, 2.5f, 30, type.radius * 2.5);
        Tech.sound(w, d.center, SoundEvents.ENTITY_ELDER_GUARDIAN_CURSE, 2f, 0.6f);
        Tech.sound(w, d.center, SoundEvents.BLOCK_BEACON_ACTIVATE, 3f, 0.5f);
        Tech.sound(w, d.center, SoundEvents.BLOCK_END_PORTAL_SPAWN, 1f, 1.2f);

        Text title = Text.translatable("domain.cursedtech." + type.key).formatted(type.format, Formatting.BOLD);
        Text subtitle = Text.translatable("domain.cursedtech.expansion").formatted(Formatting.GRAY, Formatting.ITALIC);
        for (ServerPlayerEntity sp : w.getPlayers()) {
            if (sp.squaredDistanceTo(d.center) < type.radius * type.radius * 4) {
                sp.networkHandler.sendPacket(new TitleFadeS2CPacket(5, 40, 15));
                sp.networkHandler.sendPacket(new SubtitleS2CPacket(subtitle));
                sp.networkHandler.sendPacket(new TitleS2CPacket(title));
            }
        }
        if (type == Type.GARDEN) MegumiTechniques.spawnDogs(p, 4, type.duration + 100);
        return true;
    }

    public static void closeFor(UUID owner) {
        for (Domain d : new ArrayList<>(ACTIVE)) if (d.owner.equals(owner)) close(d);
    }

    private static void close(Domain d) {
        ACTIVE.remove(d);
        Fx.remove(d.world, d.fxId);
        Fx.send(d.world, Fx.RING, d.center.add(0, 0.2, 0), d.type.color, (float) d.type.radius, 18);
        Tech.sound(d.world, d.center, SoundEvents.BLOCK_GLASS_BREAK, 2f, 0.5f);
        Tech.particle(d.world, ParticleTypes.END_ROD, d.center.add(0, 2, 0), 60, d.type.radius * 0.5, 0.05);
    }

    private static void tick(MinecraftServer server) {
        for (Domain d : new ArrayList<>(ACTIVE)) {
            d.age++;
            ServerPlayerEntity owner = server.getPlayerManager().getPlayer(d.owner);
            if (owner == null || !owner.isAlive() || owner.getServerWorld() != d.world || d.age >= d.type.duration) {
                close(d);
                continue;
            }
            tickDomain(d, owner);
        }
    }

    private static void tickDomain(Domain d, ServerPlayerEntity owner) {
        ServerWorld w = d.world;
        Random rnd = w.getRandom();
        double r = d.type.radius;
        if (d.age % 2 == 0) {
            for (int i = 0; i < 6; i++) {
                double th = rnd.nextDouble() * Math.PI * 2;
                double ph = rnd.nextDouble() * Math.PI * 0.5;
                double rr = r * (0.3 + rnd.nextDouble() * 0.7);
                Vec3d pos = d.center.add(Math.cos(th) * Math.cos(ph) * rr, Math.sin(ph) * rr, Math.sin(th) * Math.cos(ph) * rr);
                switch (d.type) {
                    case VOID -> Tech.particle(w, rnd.nextBoolean() ? ParticleTypes.END_ROD : ParticleTypes.ELECTRIC_SPARK, pos, 1, 0.1, 0.01);
                    case SHRINE -> Tech.dust(w, 0x8A0010, 1.5f, pos, 1, 0.1);
                    case GARDEN -> Tech.particle(w, ParticleTypes.SQUID_INK, pos.subtract(0, pos.y - d.center.y - 0.2, 0), 1, 0.2, 0.01);
                }
            }
        }
        List<LivingEntity> targets = Tech.around(w, d.center, r, owner);
        switch (d.type) {
            case VOID -> {
                for (LivingEntity e : targets) {
                    e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 10, 9, false, false, false));
                    e.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 10, 4, false, false, false));
                    e.addStatusEffect(new StatusEffectInstance(StatusEffects.MINING_FATIGUE, 10, 4, false, false, false));
                    if (e instanceof ServerPlayerEntity) {
                        e.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, 60, 0, false, false, false));
                    }
                    if (e instanceof MobEntity m) {
                        m.setTarget(null);
                        m.getNavigation().stop();
                    }
                    e.setVelocity(0, Math.min(0, e.getVelocity().y), 0);
                    e.velocityModified = true;
                    if (d.age % 20 == 0) Tech.hurt(e, owner, 1.5f);
                }
            }
            case SHRINE -> {
                owner.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 20, 1, false, false, false));
                int fx = 0;
                for (LivingEntity e : targets) {
                    if (d.age % 4 == 0) {
                        Tech.hurt(e, owner, 2f);
                        if (fx++ < 4) {
                            Vec3d c = e.getPos().add(0, e.getHeight() * 0.5, 0);
                            Fx.send(w, Fx.SLASH, c, new Vec3d(rnd.nextDouble() - 0.5, rnd.nextDouble() - 0.5, rnd.nextDouble() - 0.5),
                                SukunaTechniques.CRIMSON, 1.2f + e.getWidth(), 6, 0);
                        }
                    }
                }
                if (d.age % 3 == 0) {
                    Vec3d pos = d.center.add((rnd.nextDouble() - 0.5) * r * 1.6, rnd.nextDouble() * 4, (rnd.nextDouble() - 0.5) * r * 1.6);
                    Fx.send(w, Fx.SLASH, pos, new Vec3d(rnd.nextDouble() - 0.5, rnd.nextDouble() - 0.5, rnd.nextDouble() - 0.5),
                        SukunaTechniques.CRIMSON, 1.5f + rnd.nextFloat() * 2, 6, 0);
                    if (d.age % 9 == 0) Tech.cutBlocks(w, pos, 1.0, 1.5f, true);
                    Tech.sound(w, pos, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.6f, 1.2f + rnd.nextFloat() * 0.5f);
                }
            }
            case GARDEN -> {
                owner.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 20, 1, false, false, false));
                owner.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 20, 1, false, false, false));
                for (LivingEntity e : targets) {
                    e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 20, 2, false, false, false));
                    if (e instanceof ServerPlayerEntity) {
                        e.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 40, 0, false, false, false));
                    }
                    if (d.age % 20 == 0) {
                        Tech.hurt(e, owner, 2.5f);
                        Tech.particle(w, ParticleTypes.SQUID_INK, e.getPos().add(0, 0.2, 0), 10, 0.3, 0.02);
                    }
                }
            }
        }
    }
}
