package com.cursedtech.client;

import com.cursedtech.net.DomainStatePayload;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.util.List;

/** Client copy of active domains in the current world: a lag-free barrier wall (the server stays authoritative). */
public final class ClientDomains {
    private static List<DomainStatePayload.Entry> domains = List.of();

    private ClientDomains() {}

    public static void apply(DomainStatePayload payload) {
        domains = List.copyOf(payload.domains());
    }

    public static void clear() {
        domains = List.of();
    }

    public static List<DomainStatePayload.Entry> all() {
        return domains;
    }

    public static DomainStatePayload.Entry trappedIn() {
        for (DomainStatePayload.Entry d : domains) if (d.trapped()) return d;
        return null;
    }

    /** Removes the radial part of the movement that would cross a barrier. */
    public static Vec3d constrain(ClientPlayerEntity player, Vec3d movement) {
        if (domains.isEmpty() || player.isSpectator() || player.isCreative()) return movement;
        Vec3d pos = player.getPos();
        double half = player.getWidth() * 0.5;
        Vec3d m = movement;
        for (DomainStatePayload.Entry d : domains) {
            Vec3d c = new Vec3d(d.x(), d.y(), d.z());
            Vec3d off = pos.add(m).subtract(c);
            double dist = off.length();
            if (dist < 1.0E-4) continue;
            Vec3d n = off.multiply(1.0 / dist);
            double radial = m.dotProduct(n);
            if (d.trapped()) {
                if (dist > d.radius() - 0.45 - half && radial > 0) m = m.subtract(n.multiply(radial));
            } else if (dist < d.radius() + 0.4 + half && radial < 0) {
                m = m.subtract(n.multiply(radial));
            }
        }
        return m;
    }
}
