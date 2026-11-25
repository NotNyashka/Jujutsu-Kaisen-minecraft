package com.cursedtech;

import com.cursedtech.net.FxPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

/** Server-side helper that sends visual effects to nearby clients. */
public final class Fx {
    public static final int SPHERE = 0;
    public static final int RING = 1;
    public static final int DOME = 2;
    public static final int BEAM = 3;
    public static final int SLASH = 4;
    public static final int BOLTS = 5;
    public static final int FLASH = 6;
    public static final int SHAKE = 7;
    public static final int REMOVE = 8;
    public static final int PILLAR = 9;
    public static final int SPIRAL = 10;
    /** Ring spreading across a barrier from a hit (dir = surface normal, scale = dome radius, id = dome id). */
    public static final int RIPPLE = 11;
    public static final int BOLT = 12;
    /** Advances a persistent territory's scenery at the moment of its server-side strike. */
    public static final int DOMAIN_PULSE = 13;
    /** Beam with an explicit reach vector and gameplay radius. */
    public static final int WIDE_BEAM = 14;

    private static int nextId = 1;

    private Fx() {}

    public static int newId() {
        return nextId++;
    }

    private static FxPayload payload(int type, Vec3d pos, Vec3d dir, int color, float scale, int duration, int id) {
        return new FxPayload(type, pos.x, pos.y, pos.z, (float) dir.x, (float) dir.y, (float) dir.z,
            color, scale, duration, id);
    }

    public static void send(ServerWorld world, int type, Vec3d pos, Vec3d dir, int color, float scale, int duration, int id) {
        FxPayload payload = payload(type, pos, dir, color, scale, duration, id);
        for (ServerPlayerEntity p : world.getPlayers()) {
            if (p.squaredDistanceTo(pos) < 160 * 160) ServerPlayNetworking.send(p, payload);
        }
    }

    public static void send(ServerWorld world, int type, Vec3d pos, int color, float scale, int duration) {
        send(world, type, pos, Vec3d.ZERO, color, scale, duration, 0);
    }

    public static void wideBeam(ServerWorld world, Vec3d from, Vec3d to, int color, float radius, int duration) {
        send(world, WIDE_BEAM, from, to.subtract(from), color, radius, duration, 0);
    }

    /** Sends an effect to every player in the world regardless of distance (used for persistent domains). */
    public static void sendAll(ServerWorld world, int type, Vec3d pos, Vec3d dir, int color, float scale, int duration, int id) {
        FxPayload payload = payload(type, pos, dir, color, scale, duration, id);
        for (ServerPlayerEntity p : world.getPlayers()) ServerPlayNetworking.send(p, payload);
    }

    /** Sends an effect to a single player (late joiners, dimension changes). */
    public static void sendTo(ServerPlayerEntity p, int type, Vec3d pos, Vec3d dir, int color, float scale, int duration, int id) {
        ServerPlayNetworking.send(p, payload(type, pos, dir, color, scale, duration, id));
    }

    /** Ends a persistent effect for everyone; domes play their shatter animation (scale 1 = animate). */
    public static void remove(ServerWorld world, int id) {
        FxPayload payload = new FxPayload(REMOVE, 0, 0, 0, 0, 0, 0, 0, 1f, 0, id);
        for (ServerPlayerEntity p : world.getPlayers()) ServerPlayNetworking.send(p, payload);
    }

    /** Removes a persistent effect for one player only (e.g. when they leave the dimension). */
    public static void removeFor(ServerPlayerEntity p, int id) {
        ServerPlayNetworking.send(p, new FxPayload(REMOVE, 0, 0, 0, 0, 0, 0, 0, 0, 0, id));
    }

    public static void shake(ServerWorld world, Vec3d pos, float intensity, int duration, double radius) {
        for (ServerPlayerEntity p : world.getPlayers()) {
            double d = Math.sqrt(p.squaredDistanceTo(pos));
            if (d < radius) {
                float k = (float) (intensity * (1.0 - d / radius * 0.7));
                ServerPlayNetworking.send(p, new FxPayload(SHAKE, 0, 0, 0, 0, 0, 0, 0, k, duration, 0));
            }
        }
    }

    public static void flash(ServerPlayerEntity p, int color, float alpha) {
        ServerPlayNetworking.send(p, new FxPayload(FLASH, 0, 0, 0, 0, 0, 0, color, Math.min(0.4f, alpha), 10, 0));
    }

    public static void flashArea(ServerWorld world, Vec3d pos, double radius, int color, float alpha) {
        for (ServerPlayerEntity p : world.getPlayers()) {
            if (p.squaredDistanceTo(pos) < radius * radius) flash(p, color, alpha);
        }
    }
}
