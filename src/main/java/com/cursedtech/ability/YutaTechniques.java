package com.cursedtech.ability;

import com.cursedtech.Fx;
import com.cursedtech.Scheduler;
import com.cursedtech.Tech;
import com.cursedtech.domain.DomainManager;
import com.cursedtech.entity.RikaEntity;
import com.cursedtech.registry.ModEntities;
import com.cursedtech.registry.ModParticles;
import com.cursedtech.state.PlayerState;
import com.cursedtech.state.PlayerStates;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class YutaTechniques {
    public static final int COLOR = 0x6AE8D5;
    public static final int RIKA_COLOR = 0xF485BF;
    public static final int SUMMON_SLOT = 1;
    public static final int SUMMON_LIFE = 500;
    public static final float REVERSE_HEALTH = 8f;
    private static final Map<UUID, RikaEntity> RIKA = new HashMap<>();

    private YutaTechniques() {}

    public static void init() {
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> dismiss(handler.getPlayer()));
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> dismiss(player));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayerEntity player) dismiss(player);
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> RIKA.values().removeIf(rika -> !Tech.alive(rika)));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> RIKA.clear());
    }

    public static RikaEntity activeRika(ServerPlayerEntity player) {
        RikaEntity rika = RIKA.get(player.getUuid());
        return Tech.alive(rika) && rika.isBoundTo(player) && rika.getWorld() == player.getWorld() ? rika : null;
    }

    public static void dismiss(ServerPlayerEntity player) {
        RikaEntity rika = RIKA.remove(player.getUuid());
        if (rika != null) rika.dismiss();
    }

    public static boolean slash(ServerPlayerEntity player, PlayerState state) {
        ServerWorld world = player.getServerWorld();
        Tech.sound(world, player.getPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 0.7f, 1.6f);
        Scheduler.later(5, () -> {
            if (canContinue(player, world)) traceStrike(player, 10, 1.1, 11f, COLOR, 0.45, false);
        });
        return true;
    }

    public static boolean summon(ServerPlayerEntity player, PlayerState state) {
        ServerWorld world = player.getServerWorld();
        RikaEntity rika = ModEntities.RIKA.create(world);
        if (rika == null) return false;
        Vec3d look = Vec3d.fromPolar(0, player.getYaw());
        Vec3d flank = new Vec3d(-look.z, 0, look.x).multiply(2.2);
        Vec3d center = player.getPos();
        Vec3d spawn = center.add(flank).add(0, 0.2, 0);
        if (!spawnAt(rika, player, spawn) && !spawnAt(rika, player, center.subtract(flank).add(0, 0.2, 0))
            && !spawnAt(rika, player, center.add(0, 1, 0))) {
            player.sendMessage(Text.translatable("msg.cursedtech.rika_space").formatted(Formatting.GRAY), true);
            return false;
        }
        rika.bind(player, SUMMON_LIFE);
        if (!world.spawnEntity(rika)) return false;
        RikaEntity previous = RIKA.put(player.getUuid(), rika);
        if (previous != null) previous.dismiss();
        Vec3d at = rika.getPos();
        Fx.send(world, Fx.RING, at, RIKA_COLOR, 3.2f, 18);
        Fx.send(world, Fx.PILLAR, at, Vec3d.ZERO, COLOR, 0.9f, 20, 0);
        Tech.sound(world, at, SoundEvents.ENTITY_EVOKER_CAST_SPELL, 1f, 0.55f);
        return true;
    }

    private static boolean spawnAt(RikaEntity rika, ServerPlayerEntity player, Vec3d pos) {
        if (!DomainManager.canMoveTo(player, pos)) return false;
        rika.refreshPositionAndAngles(pos.x, pos.y, pos.z, player.getYaw(), 0);
        return rika.getWorld().isSpaceEmpty(rika, rika.getBoundingBox());
    }

    public static boolean beam(ServerPlayerEntity player, PlayerState state) {
        RikaEntity rika = activeRika(player);
        if (rika == null || player.squaredDistanceTo(rika) > 10 * 10 || !player.canSee(rika)) {
            player.sendMessage(Text.translatable("msg.cursedtech.rika_required").formatted(Formatting.GRAY), true);
            return false;
        }
        ServerWorld world = player.getServerWorld();
        rika.prepareBeam();
        Vec3d focus = player.getEyePos().add(Tech.look(player).multiply(0.7));
        Fx.send(world, Fx.SPIRAL, focus, Vec3d.ZERO, RIKA_COLOR, 1.35f, 13, 0);
        Tech.sound(world, focus, SoundEvents.BLOCK_BEACON_POWER_SELECT, 1.2f, 0.6f);
        Scheduler.later(13, () -> {
            if (!canContinue(player, world) || activeRika(player) != rika
                || player.squaredDistanceTo(rika) > 10 * 10 || !player.canSee(rika)) return;
            boolean amplified = DomainManager.owns(player, DomainManager.Type.SWORDS);
            Vec3d from = rika.getPos().add(0, rika.getHeight() * 0.75, 0);
            Vec3d aim = player.getEyePos().subtract(from);
            Fx.send(world, Fx.BOLT, from, aim, RIKA_COLOR, 0.24f, 12, 0);
            traceStrike(player, amplified ? 36 : 28, amplified ? 1.6 : 1.25,
                amplified ? 29f : 22f, RIKA_COLOR, 0.8, true);
        });
        return true;
    }

    public static boolean heal(ServerPlayerEntity player, PlayerState state) {
        if (player.getHealth() >= player.getMaxHealth()) return false;
        ServerWorld world = player.getServerWorld();
        Fx.send(world, Fx.SPIRAL, player.getPos().add(0, 0.9, 0), Vec3d.ZERO, COLOR, 1.1f, 12, 0);
        Scheduler.later(10, () -> {
            if (!canContinue(player, world)) return;
            player.heal(REVERSE_HEALTH);
            Fx.send(world, Fx.RING, player.getPos(), COLOR, 2.3f, 16);
            Tech.particle(world, ParticleTypes.HAPPY_VILLAGER, player.getPos().add(0, 1, 0), 16, 0.55, 0.06);
            Tech.sound(world, player.getPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.35f);
        });
        return true;
    }

    public static boolean domain(ServerPlayerEntity player, PlayerState state) {
        return DomainManager.open(player, DomainManager.Type.SWORDS);
    }

    public static void chargedKatana(ServerPlayerEntity player) {
        traceStrike(player, 8, 1.65, 15f, COLOR, 0.95, false);
    }

    private static boolean canContinue(ServerPlayerEntity player, ServerWorld world) {
        return Tech.alive(player) && !player.isSpectator() && player.getWorld() == world && PlayerStates.is(player, "yuta");
    }

    private static void traceStrike(ServerPlayerEntity player, double range, double radius, float damage,
                                    int color, double knockback, boolean beam) {
        ServerWorld world = player.getServerWorld();
        Vec3d start = player.getEyePos();
        Vec3d dir = Tech.look(player);
        double length = start.distanceTo(Tech.rayBlock(player, range).getPos());
        Vec3d end = start;
        for (double distance = Math.min(0.5, length); distance > 0; distance = Math.min(distance + 0.5, length)) {
            Vec3d next = start.add(dir.multiply(distance));
            if (DomainManager.blockProjectile(world, end, next, player, damage)) break;
            end = next;
            if (distance >= length) break;
        }
        float visibleLength = (float) start.distanceTo(end);
        if (visibleLength < 0.05f) return;
        Fx.wideBeam(world, start, end, color, (float) radius, beam ? 15 : 8);
        if (!beam) {
            Fx.send(world, Fx.SLASH, start.add(dir.multiply(Math.min(1.5, visibleLength))), dir,
                color, (float) radius, 10, 0);
        }
        for (int step = 1; step <= visibleLength; step++) {
            Vec3d point = start.add(dir.multiply(step));
            Tech.dust(world, color, beam ? 1.8f : 1.2f, point, beam ? 6 : 3, radius * 0.45);
        }
        Box path = new Box(start, end).expand(radius);
        for (LivingEntity target : world.getEntitiesByClass(LivingEntity.class, path,
            e -> e.isAlive() && !e.isSpectator() && !Tech.isAlly(player, e))) {
            Box hit = target.getBoundingBox().expand(radius);
            if (!hit.contains(start) && hit.raycast(start, end).isEmpty()) continue;
            Vec3d center = target.getBoundingBox().getCenter();
            if (world.raycast(new RaycastContext(start, center, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, player)).getType() != HitResult.Type.MISS
                || DomainManager.blockProjectile(world, start, center, player, 0f)) continue;
            Tech.hurt(target, player, damage);
            Tech.knockFrom(target, start, knockback, 0.15);
            Tech.particle(world, ModParticles.SPARK, center, 12, 0.34, 0.08);
        }
        Tech.sound(world, start, beam ? SoundEvents.ENTITY_WARDEN_SONIC_BOOM : SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,
            1.15f, beam ? 1.45f : 0.85f);
        if (beam) Fx.shake(world, start, 0.6f, 13, 22);
    }
}
