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

    private static int nextId = 1;

    private Fx() {}

    public static int newId() {
        return nextId++;
    }

    public static void send(ServerWorld world, int type, Vec3d pos, Vec3d dir, int color, float scale, int duration, int id) {
        FxPayload payload = new FxPayload(type, pos.x, pos.y, pos.z, (float) dir.x, (float) dir.y, (float) dir.z,
            color, scale, duration, id);
        for (ServerPlayerEntity p : world.getPlayers()) {
            if (p.squaredDistanceTo(pos) < 160 * 160) ServerPlayNetworking.send(p, payload);
        }
    }

    public static void send(ServerWorld world, int type, Vec3d pos, int color, float scale, int duration) {
        send(world, type, pos, Vec3d.ZERO, color, scale, duration, 0);
    }

    public static void remove(ServerWorld world, int id) {
        FxPayload payload = new FxPayload(REMOVE, 0, 0, 0, 0, 0, 0, 0, 0, 0, id);
        for (ServerPlayerEntity p : world.getPlayers()) ServerPlayNetworking.send(p, payload);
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
        ServerPlayNetworking.send(p, new FxPayload(FLASH, 0, 0, 0, 0, 0, 0, color, alpha, 10, 0));
    }

    public static void flashArea(ServerWorld world, Vec3d pos, double radius, int color, float alpha) {
        for (ServerPlayerEntity p : world.getPlayers()) {
            if (p.squaredDistanceTo(pos) < radius * radius) flash(p, color, alpha);
        }
    }
}
