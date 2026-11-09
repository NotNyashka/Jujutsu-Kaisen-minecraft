package com.cursedtech.client.fx;

import com.cursedtech.client.ClientUtil;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.util.Random;

/** Procedural geometry for techniques (POSITION_COLOR quads). */
public final class FxDraw {
    private FxDraw() {}

    public static void v(VertexConsumer vc, Matrix4f m, Vec3d p, int argb) {
        vc.vertex(m, (float) p.x, (float) p.y, (float) p.z);
        ClientUtil.color(vc, argb);
    }

    public static void quad(VertexConsumer vc, Matrix4f m, Vec3d a, Vec3d b, Vec3d c, Vec3d d, int ca, int cb, boolean both) {
        v(vc, m, a, ca); v(vc, m, b, ca); v(vc, m, c, cb); v(vc, m, d, cb);
        if (both) { v(vc, m, a, ca); v(vc, m, d, cb); v(vc, m, c, cb); v(vc, m, b, ca); }
    }

    public static Vec3d perp(Vec3d n) {
        Vec3d a = Math.abs(n.y) < 0.95 ? n.crossProduct(new Vec3d(0, 1, 0)) : n.crossProduct(new Vec3d(1, 0, 0));
        return a.normalize();
    }

    /** latMax = PI/2 for a full sphere, 0 for a hemisphere top-half start at 0. */
    public static void sphere(VertexConsumer vc, Matrix4f m, Vec3d c, double r, int argb, int lat, int lon, double latMin, boolean both) {
        double latMax = Math.PI / 2;
        for (int i = 0; i < lat; i++) {
            double t0 = latMin + (latMax - latMin) * i / lat;
            double t1 = latMin + (latMax - latMin) * (i + 1) / lat;
            for (int j = 0; j < lon; j++) {
                double p0 = Math.PI * 2 * j / lon;
                double p1 = Math.PI * 2 * (j + 1) / lon;
                Vec3d a = pt(c, r, t0, p0), b = pt(c, r, t0, p1), cc = pt(c, r, t1, p1), d = pt(c, r, t1, p0);
                quad(vc, m, a, b, cc, d, argb, argb, both);
            }
        }
    }

    private static Vec3d pt(Vec3d c, double r, double lat, double lon) {
        return new Vec3d(c.x + Math.cos(lat) * Math.cos(lon) * r, c.y + Math.sin(lat) * r, c.z + Math.cos(lat) * Math.sin(lon) * r);
    }

    public static void ring(VertexConsumer vc, Matrix4f m, Vec3d c, double r0, double r1, int inner, int outer, int seg) {
        for (int i = 0; i < seg; i++) {
            double a0 = Math.PI * 2 * i / seg, a1 = Math.PI * 2 * (i + 1) / seg;
            Vec3d i0 = c.add(Math.cos(a0) * r0, 0, Math.sin(a0) * r0);
            Vec3d i1 = c.add(Math.cos(a1) * r0, 0, Math.sin(a1) * r0);
            Vec3d o1 = c.add(Math.cos(a1) * r1, 0, Math.sin(a1) * r1);
            Vec3d o0 = c.add(Math.cos(a0) * r1, 0, Math.sin(a0) * r1);
            quad(vc, m, i0, i1, o1, o0, inner, outer, true);
        }
    }

    public static void cylinder(VertexConsumer vc, Matrix4f m, Vec3d base, double r0, double r1, double h, int bottom, int top, int seg) {
        for (int i = 0; i < seg; i++) {
            double a0 = Math.PI * 2 * i / seg, a1 = Math.PI * 2 * (i + 1) / seg;
            Vec3d b0 = base.add(Math.cos(a0) * r0, 0, Math.sin(a0) * r0);
            Vec3d b1 = base.add(Math.cos(a1) * r0, 0, Math.sin(a1) * r0);
            Vec3d t1 = base.add(Math.cos(a1) * r1, h, Math.sin(a1) * r1);
            Vec3d t0 = base.add(Math.cos(a0) * r1, h, Math.sin(a0) * r1);
            quad(vc, m, b0, b1, t1, t0, bottom, top, true);
        }
    }

    /** Two crossed tapered quads along dir. */
    public static void beam(VertexConsumer vc, Matrix4f m, Vec3d from, Vec3d dir, double len, double w0, double w1, int c0, int c1) {
        Vec3d n = dir.normalize();
        Vec3d u = perp(n);
        Vec3d v = n.crossProduct(u).normalize();
        Vec3d to = from.add(n.multiply(len));
        for (Vec3d k : new Vec3d[]{u, v}) {
            quad(vc, m, from.add(k.multiply(w0)), from.subtract(k.multiply(w0)), to.subtract(k.multiply(w1)), to.add(k.multiply(w1)), c0, c1, true);
        }
    }

    /** Crescent slash perpendicular to normal. progress 0..1 controls how much of the arc is drawn. */
    public static void slash(VertexConsumer vc, Matrix4f m, Vec3d c, Vec3d normal, double radius, double thick, double roll,
                             double progress, int edge, int core) {
        Vec3d n = normal.lengthSquared() < 1.0E-6 ? new Vec3d(0, 0, 1) : normal.normalize();
        Vec3d a = perp(n);
        Vec3d b = n.crossProduct(a).normalize();
        Vec3d e1 = a.multiply(Math.cos(roll)).add(b.multiply(Math.sin(roll)));
        Vec3d e2 = a.multiply(-Math.sin(roll)).add(b.multiply(Math.cos(roll)));
        int seg = 24;
        double span = Math.toRadians(150);
        double start = -span / 2;
        int drawn = Math.max(1, (int) (seg * Math.min(1.0, progress)));
        for (int i = 0; i < drawn; i++) {
            double f0 = i / (double) seg, f1 = (i + 1) / (double) seg;
            double t0 = start + span * f0, t1 = start + span * f1;
            double w0 = thick * Math.sin(Math.PI * f0), w1 = thick * Math.sin(Math.PI * f1);
            Vec3d d0 = e1.multiply(Math.cos(t0)).add(e2.multiply(Math.sin(t0)));
            Vec3d d1 = e1.multiply(Math.cos(t1)).add(e2.multiply(Math.sin(t1)));
            Vec3d o0 = c.add(d0.multiply(radius)), o1 = c.add(d1.multiply(radius));
            Vec3d i0 = c.add(d0.multiply(radius - w0)), i1 = c.add(d1.multiply(radius - w1));
            quad(vc, m, i0, i1, o1, o0, core, edge, true);
        }
    }

    /** Jagged lightning polylines from center. */
    public static void bolts(VertexConsumer vc, Matrix4f m, Vec3d c, double radius, long seed, double width, int color, int count) {
        Random r = new Random(seed);
        for (int k = 0; k < count; k++) {
            Vec3d dir = new Vec3d(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).normalize();
            Vec3d p = c;
            int steps = 5;
            for (int s = 0; s < steps; s++) {
                Vec3d jitter = new Vec3d(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).multiply(0.35);
                Vec3d next = p.add(dir.add(jitter).normalize().multiply(radius / steps));
                Vec3d d = next.subtract(p);
                double w = width * (1.0 - s / (double) steps);
                beam(vc, m, p, d, d.length(), w, w * 0.7, color, color);
                p = next;
            }
        }
    }
}
