package com.cursedtech.client.fx;

import com.cursedtech.client.ClientUtil;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.util.Random;

/** Client-only scenery in the server's domain sphere. All coordinates are relative to the cast point. */
final class DomainScenes {
    static final int COLLAPSE_TICKS = 32;
    static final int VOID = 0;
    static final int SHRINE = 1;
    private static final int GARDEN = 2;
    private static final int SWORDS = 3;
    private static final double TAU = Math.PI * 2;
    private static final double GOLDEN_ANGLE = 2.399963229728653;

    private DomainScenes() {}

    record Frame(Vec3d center, double radius, int kind, int color, float time, float collapse,
                 float waveAge, int waveIndex, float heading, long seed, float hitFlash, float hp) {
        float open() {
            return ease(time / 24f);
        }

        float decay() {
            return clamp(collapse / COLLAPSE_TICKS);
        }

        float presence() {
            return open() * (1f - ease(decay()));
        }

        boolean visible(Vec3d camera) {
            double range = radius + 76;
            return radius > 0 && center.squaredDistanceTo(camera) < range * range;
        }

        boolean contains(Vec3d camera) {
            return center.squaredDistanceTo(camera) < radius * radius;
        }

        float wave() {
            return collapse >= 0 ? 0f : 1f - clamp(waveAge / 5f);
        }

        int accent() {
            return switch (kind) {
                case VOID -> 0x8BC6FF;
                case SHRINE -> 0xE13B49;
                case GARDEN -> 0xA283F2;
                default -> color;
            };
        }
    }

    static void shell(Frame scene, VertexConsumer vertices, Matrix4f matrix) {
        boolean near = scene.visible(Vec3d.ZERO);
        FxDraw.sphere(vertices, matrix, scene.center, scene.radius, 0xFF000000,
            near ? 24 : 12, near ? 64 : 32, -Math.PI / 2, false);
        if (scene.kind == VOID && scene.contains(Vec3d.ZERO)) {
            VoidVortex.core(scene, vertices, matrix);
        }
    }

    static void solids(Frame scene, VertexConsumer vertices, Matrix4f matrix) {
        float appear = scene.presence();
        if (appear < 0.025f || scene.kind == VOID) return;
        Matrix4f local = new Matrix4f(matrix).translate((float) scene.center.x, (float) scene.center.y, (float) scene.center.z);
        switch (scene.kind) {
            case SHRINE -> shrineModel(new Mesh(vertices, local), scene);
            case GARDEN -> gardenModels(new Mesh(vertices, local), scene);
            case SWORDS -> swordField(new Mesh(vertices, local), scene);
        }
    }

    static void shade(Frame scene, VertexConsumer vertices, Matrix4f matrix) {
        float appear = scene.presence();
        if (appear < 0.015f) return;
        double radius = scene.radius * (0.14 + 0.86 * scene.open()) * (1 - 0.32 * scene.decay());
        switch (scene.kind) {
            case VOID -> {}
            case SHRINE -> {
                floor(vertices, matrix, scene, radius * 0.95, 0x150A1D, 0x62414F, 0.78f, 0.13);
                shrineCuts(vertices, matrix, scene, false);
            }
            case GARDEN -> floor(vertices, matrix, scene, radius * 0.98, 0x100B20, 0x523979, 0.83f, 0.30);
            case SWORDS -> floor(vertices, matrix, scene, radius * 0.94, 0x3B173A, 0x945A82, 0.48f, 0.15);
        }
    }

    static void glow(Frame scene, VertexConsumer vertices, Matrix4f matrix, Vec3d camera) {
        float appear = scene.presence();
        float decay = scene.decay();
        int accent = scene.accent();
        int bright = ClientUtil.mix(accent, 0xFFF2EC, 0.62f);
        double radius = scene.radius * (0.14 + 0.86 * scene.open());
        if ((scene.kind != VOID || !scene.contains(camera)) && (scene.collapse < 0 || appear > 0.015f)) {
            boundary(vertices, matrix, scene, camera, scene.radius, accent, bright);
        }
        if (appear > 0.015f) {
            switch (scene.kind) {
                case VOID -> voidLight(vertices, matrix, scene, camera, radius);
                case SHRINE -> {
                    ripples(vertices, matrix, scene, radius * 0.93, 0xDB6672, 4, 0.063);
                    shrineCuts(vertices, matrix, scene, true);
                }
                case GARDEN -> {
                    ripples(vertices, matrix, scene, radius * 0.92, 0x8E61DF, 7, 0.155);
                    shadowFumes(vertices, matrix, scene, radius);
                }
                case SWORDS -> {
                    ripples(vertices, matrix, scene, radius * 0.91, 0xF0AACC, 3, 0.07);
                    swordThreads(vertices, matrix, scene, radius);
                }
            }
        }
        if (scene.collapse >= 0 && decay < 1) {
            float opacity = 1 - decay;
            FxDraw.shards(vertices, matrix, scene.center, radius, scene.seed, scene.collapse,
                rgb(bright, opacity * 0.65f), rgb(accent, opacity * 0.24f));
            double retreat = radius * (1 - decay * 0.70);
            FxDraw.ring(vertices, matrix, scene.center.add(0, 0.12, 0), Math.max(0, retreat - 0.65), retreat,
                rgb(accent, 0), rgb(bright, opacity * 0.65f), 56);
        }
    }

    private static void boundary(VertexConsumer vc, Matrix4f m, Frame scene, Vec3d camera,
                                 double radius, int accent, int bright) {
        float presence = scene.presence();
        float edgePresence = scene.collapse < 0 ? Math.max(0.22f, presence) : presence;
        boolean inside = scene.contains(camera);
        double detailRadius = radius * (inside ? 0.991 : 1.009);

        // Put the thin accents on the viewer's side of the opaque shell.
        int seams = switch (scene.kind) {
            case VOID -> 5;
            case SHRINE -> 8;
            case GARDEN -> 6;
            default -> 7;
        };
        for (int i = 0; i < seams; i++) {
            double longitude = TAU * i / seams + scene.time * 0.002;
            FxDraw.meridian(vc, m, scene.center, detailRadius, longitude, scene.open(), 0.055,
                rgb(accent, (0.21f + scene.hitFlash * 0.26f) * presence));
        }
        Vec3d equator = scene.center.add(0, 0.065, 0);
        FxDraw.ring(vc, m, equator, Math.max(0, detailRadius - 0.24), detailRadius,
            rgb(accent, 0), rgb(bright, edgePresence * 0.72f), 64);
        FxDraw.runeBand(vc, m, scene.center, detailRadius, 0.09, 0.138, scene.time * 0.004,
            seams * 3, scene.seed, rgb(bright, presence * 0.32f));
        int cracks = (int) ((1f - scene.hp) * 21);
        if (cracks > 0) {
            FxDraw.cracks(vc, m, scene.center, detailRadius, scene.seed, cracks, 0.052,
                rgb(bright, (0.62f + scene.hitFlash * 0.28f) * presence));
        }
        if (scene.time < 24) {
            double advance = scene.radius * (0.1 + 0.90 * ease(scene.time / 20f));
            FxDraw.ring(vc, m, scene.center.add(0, 0.09, 0), Math.max(0, advance - 0.95), advance,
                rgb(accent, 0f), rgb(bright, clamp(scene.time / 3f) * (1 - scene.time / 24f) * 0.66f), 52);
        }
    }

    private static void floor(VertexConsumer vc, Matrix4f m, Frame scene, double radius, int deep, int edge,
                              float alpha, double turbulence) {
        int sectors = 40;
        int bands = 6;
        Vec3d origin = scene.center.add(0, 0.023, 0);
        Vec3d[] inner = new Vec3d[sectors + 1];
        Vec3d[] outer = new Vec3d[sectors + 1];
        int[] innerColors = new int[sectors + 1];
        int[] outerColors = new int[sectors + 1];
        float presence = scene.presence();
        for (int j = 0; j <= sectors; j++) {
            inner[j] = origin;
            innerColors[j] = rgb(deep, alpha * presence);
        }
        for (int band = 1; band <= bands; band++) {
            double f = band / (double) bands;
            for (int j = 0; j <= sectors; j++) {
                double a = TAU * j / sectors;
                double wave = Math.sin(a * 4 + band * 1.12 - scene.time * 0.16)
                    * Math.cos(a * 3 - band * 0.67 + scene.time * 0.09);
                double waveRadius = Math.min(scene.radius, radius * f * (1 + turbulence * 0.17 * wave));
                double y = turbulence * (0.24 + wave * 0.23) * Math.sin(Math.PI * f);
                outer[j] = origin.add(polar(waveRadius, a, y));
                int tint = ClientUtil.mix(deep, edge, (float) ((0.22 + 0.18 * wave) * f));
                float opacity = band == bands ? 0f : (float) (alpha * presence * (1 - f * 0.36 + wave * 0.10));
                outerColors[j] = rgb(tint, opacity);
            }
            for (int j = 0; j < sectors; j++) {
                FxDraw.v(vc, m, inner[j], innerColors[j]);
                FxDraw.v(vc, m, inner[j + 1], innerColors[j + 1]);
                FxDraw.v(vc, m, outer[j + 1], outerColors[j + 1]);
                FxDraw.v(vc, m, outer[j], outerColors[j]);
            }
            Vec3d[] positions = inner;
            inner = outer;
            outer = positions;
            int[] colors = innerColors;
            innerColors = outerColors;
            outerColors = colors;
        }
    }

    private static void ripples(VertexConsumer vc, Matrix4f m, Frame scene, double radius, int accent,
                                int count, double warp) {
        float wave = scene.kind == SHRINE ? scene.wave() : 0;
        float presence = scene.presence();
        for (int i = 0; i < count; i++) {
            double f = (i / (double) count + scene.time * (scene.kind == SHRINE ? 0.027 : 0.013)) % 1;
            double r = radius * (0.12 + 0.83 * f);
            float opacity = (float) Math.sin(Math.PI * f) * presence * (0.29f + wave * 0.36f);
            int outer = rgb(accent, opacity);
            int inner = rgb(accent, 0f);
            for (int j = 0; j < 36; j++) {
                double a = TAU * j / 36;
                double b = TAU * (j + 1) / 36;
                Vec3d p = ripplePoint(scene, r, warp, i, a);
                Vec3d q = ripplePoint(scene, r, warp, i, b);
                Vec3d u = p.subtract(polar(0.20 + 0.21 * wave, a, 0));
                Vec3d v = q.subtract(polar(0.20 + 0.21 * wave, b, 0));
                FxDraw.quad(vc, m, u, v, q, p, inner, outer, true);
            }
        }
    }

    private static Vec3d ripplePoint(Frame scene, double radius, double warp, int layer, double angle) {
        double shift = Math.sin(angle * 5 - scene.time * 0.16 + layer) * warp;
        double lift = 0.14 + 0.09 * Math.cos(angle * 3 + layer + scene.time * 0.12);
        return scene.center.add(polar(Math.min(scene.radius * 0.98, radius * (1 + shift)), angle, lift));
    }

    private static void voidLight(VertexConsumer vc, Matrix4f m, Frame scene, Vec3d camera, double radius) {
        if (!scene.contains(camera)) return;
        float presence = scene.presence();
        Random stars = new Random(scene.seed);
        for (int layer = 0; layer < 3; layer++) {
            int count = 12 + layer * 9;
            double shell = radius * (0.40 + 0.23 * layer);
            for (int i = 0; i < count; i++) {
                double a = stars.nextDouble() * TAU + scene.time * (0.006 - layer * 0.0015);
                double lat = Math.asin(stars.nextDouble() * 2.0 - 1.0);
                double spread = (0.80 + stars.nextDouble() * 0.20) * shell;
                Vec3d point = scene.center.add(polar(spread * Math.cos(lat), a, spread * Math.sin(lat)));
                float near = clamp((float) (point.distanceTo(camera) / 3));
                float twinkle = (float) (0.67 + 0.33 * Math.sin(scene.time * 0.18 + i * 1.43));
                int color = rgb(layer == 1 ? 0x9B9FFF : 0xC9F4FF, near * twinkle * presence * 0.73f);
                double size = 0.054 + layer * 0.014 + stars.nextDouble() * 0.043;
                star(vc, m, camera, point, size * near, color);
            }
        }
        if (scene.collapse < 0) VoidVortex.glow(scene, vc, m);
    }

    private static void star(VertexConsumer vc, Matrix4f m, Vec3d camera, Vec3d point, double size, int color) {
        if (size < 0.01) return;
        Vec3d n = camera.subtract(point).normalize();
        Vec3d right = FxDraw.perp(n).multiply(size);
        Vec3d up = n.crossProduct(right).multiply(1.55);
        FxDraw.quad(vc, m, point.subtract(up), point.add(right), point.add(up), point.subtract(right), color, color, true);
    }

    private static void shrineModel(Mesh ground, Frame scene) {
        float reveal = scene.presence();
        Mesh m = ground.transform(new Matrix4f().translate(0, -3.35f * (1 - reveal), 0)
            .scale(0.87f + 0.13f * reveal, 0.82f + 0.18f * reveal, 0.87f + 0.13f * reveal));
        m.box(0, 0.18, 0, 5.4, 0.26, 3.7, Material.STONE, 0xB78D9D);
        m.box(0, 0.44, 0, 4.65, 0.31, 3.12, Material.STONE, 0xE0B7BA);
        m.box(0, 0.675, 0, 4.33, 0.16, 2.89, Material.WOOD, 0xDCAE9D);
        for (int step = 0; step < 3; step++) {
            m.box(0, 0.14 + step * 0.17, 2.93 + (2 - step) * 0.27, 2.5 - step * 0.13, 0.25, 0.48,
                Material.STONE, 0xD8A7A2);
        }
        for (int side : new int[]{-1, 1}) {
            for (double z : new double[]{-2.18, 1.83}) {
                m.box(side * 2.12, 2.13, z, 0.51, 3.43, 0.53, Material.WOOD, 0xFFCFB3);
                m.box(side * 2.12, 0.94, z, 0.70, 0.29, 0.72, Material.STONE, 0xD5B2A8);
                m.box(side * 2.12, 3.28, z, 0.71, 0.25, 0.70, Material.BONE, 0xCF987C);
                m.box(side * 2.12, 3.70, z, 0.76, 0.26, 0.73, Material.WOOD, 0xF0A38C);
            }
            m.box(side * 2.25, 2.30, 0, 0.24, 2.55, 3.54, Material.WOOD, 0xA16D77);
            for (int i = 0; i < 5; i++) {
                m.box(side * 2.38, 2.33, i * 0.57 - 1.16, 0.11, 1.92, 0.18, Material.WOOD, 0xC48B89);
            }
            m.box(side * 2.49, 2.10, 1.87, 0.37, 0.67, 0.36, Material.INSCRIPTION, 0xFFD3BC);
            m.box(side * 2.49, 2.52, 1.87, 0.50, 0.13, 0.49, Material.TILE, 0xD58890);
        }
        m.box(0, 2.15, -1.75, 3.85, 2.96, 0.72, Material.INK, 0x5B293B);
        m.box(0, 2.28, -1.33, 1.65, 0.35, 0.13, Material.CLOTH, 0xE85361);
        m.box(0, 3.78, 0, 4.96, 0.38, 4.81, Material.WOOD, 0xFFB99E);
        m.box(0, 3.59, 2.39, 3.65, 0.15, 0.21, Material.BONE, 0xCB978A);
        roof(m, 3.86, 3.11, 2.87, 1.17);
        m.box(0, 4.94, 0, 3.56, 0.60, 1.74, Material.WOOD, 0xF29F8D);
        roof(m, 5.19, 2.31, 1.56, 0.83);
        for (int side : new int[]{-1, 1}) {
            Vec3d[] ridgeHorn = {
                pos(side * 2.07, 6.07, 0), pos(side * 2.40, 6.23, 0),
                pos(side * 2.64, 6.73, -0.08), pos(side * 2.50, 7.12, -0.20)
            };
            m.horn(ridgeHorn, 0.24, Material.BONE, 0xF1B795);
            for (int end : new int[]{-1, 1}) {
                Vec3d[] eaveHorn = {
                    pos(side * 2.94, 4.23, end * 2.65), pos(side * 3.26, 4.42, end * 2.83),
                    pos(side * 3.50, 4.86, end * 2.95), pos(side * 3.38, 5.24, end * 3.10)
                };
                m.horn(eaveHorn, 0.19, Material.BONE, 0xE5A38B);
            }
        }
        mouth(m, (float) (0.16 + 0.48 * scene.open() + 0.41 * Math.sin(scene.wave() * Math.PI * 0.5))
            * (1 - scene.decay() * 0.78f));
        for (int i = 0; i < 14; i++) {
            double a = i * GOLDEN_ANGLE;
            double distance = 3.25 + i % 5 * 0.55;
            Vec3d point = polar(distance, a, -0.85 * (1 - reveal));
            Mesh bone = ground.transform(new Matrix4f().translate((float) point.x, (float) point.y, (float) point.z)
                .rotateY((float) (a + scene.time * 0.006)));
            bone.horn(new Vec3d[]{pos(-0.28, 0.09, 0), pos(0, 0.38, 0.03), pos(0.32, 0.56 + i % 3 * 0.12, 0.11),
                pos(0.61, 0.39 + i % 3 * 0.15, 0.17)}, 0.10, Material.BONE, 0xD2AFA1);
            if (i % 3 == 0) {
                bone.box(0, 0.29, -0.05, 0.50, 0.43, 0.41, Material.BONE, 0xDDC1B2);
                bone.box(0, 0.16, 0.18, 0.34, 0.17, 0.19, Material.BONE, 0xB99489);
                for (int side : new int[]{-1, 1}) {
                    bone.box(side * 0.12, 0.28, 0.163, 0.12, 0.10, 0.029, Material.INK, 0x865463);
                }
            }
        }
    }

    private static void roof(Mesh mesh, double y, double halfWidth, double halfDepth, double height) {
        for (int panel = 0; panel < 12; panel++) {
            double a = panel / 6.0 - 1;
            double b = (panel + 1) / 6.0 - 1;
            int tint = panel % 2 == 0 ? 0xF2A4A6 : 0xD88093;
            for (int row = 0; row < 4; row++) {
                double c = row / 2.0 - 1;
                double d = (row + 1) / 2.0 - 1;
                Vec3d aa = roofPoint(y, halfWidth, halfDepth, height, a, c);
                Vec3d ba = roofPoint(y, halfWidth, halfDepth, height, b, c);
                Vec3d bb = roofPoint(y, halfWidth, halfDepth, height, b, d);
                Vec3d ab = roofPoint(y, halfWidth, halfDepth, height, a, d);
                mesh.face(aa, ba, bb, ab, Material.TILE, tint);
                Vec3d trim = pos(0, -0.16, 0);
                if (row == 0) mesh.face(aa, ba, ba.add(trim), aa.add(trim), Material.BONE, 0xC38381);
                if (row == 3) mesh.face(ab, bb, bb.add(trim), ab.add(trim), Material.BONE, 0xE09C8C);
                if (panel == 0) mesh.face(aa, ab, ab.add(trim), aa.add(trim), Material.WOOD, 0xE9A097);
                if (panel == 11) mesh.face(ba, bb, bb.add(trim), ba.add(trim), Material.WOOD, 0xE9A097);
                if (row == 2) mesh.line(aa, ba, 0.06, Material.TILE, 0xFFC2B1);
            }
        }
    }

    private static Vec3d roofPoint(double y, double width, double depth, double height, double x, double z) {
        double edge = x * x;
        double slope = 1 - Math.abs(z);
        double rise = height * slope * slope + 0.42 * edge * edge + 0.12 * edge * Math.abs(z);
        return pos(x * width, y + rise, z * depth * (0.93 + 0.07 * edge));
    }

    private static void mouth(Mesh mesh, float jawAngle) {
        mesh.box(0, 3.04, 2.16, 3.72, 0.56, 0.39, Material.WOOD, 0xFFE3BC);
        mesh.box(0, 3.30, 2.42, 3.23, 0.20, 0.27, Material.BONE, 0xDCA784);
        Mesh jaw = mesh.transform(new Matrix4f().translate(0, 1.33f, 0.60f).rotateX(jawAngle)
            .translate(0, -1.33f, -0.60f));
        jaw.box(0, 1.32, 1.51, 3.49, 0.35, 1.83, Material.WOOD, 0xDFA396);
        jaw.box(0, 1.47, 2.47, 3.40, 0.35, 0.50, Material.BONE, 0xFFCF9D);
        jaw.box(0, 1.60, 1.97, 2.58, 0.14, 0.67, Material.CLOTH, 0xF46668);
        for (int i = 0; i < 11; i++) {
            double x = (i - 5) * 0.291;
            double size = (i == 1 || i == 9 ? 0.91 : i % 2 == 0 ? 0.48 : 0.60);
            double round = 0.16 * Math.abs(x);
            mesh.tooth(x, 2.96 - round, 2.46 - round, 0.11 + size * 0.083, -size, Material.BONE);
            jaw.tooth(x, 1.59, 2.55 - round, 0.098 + size * 0.070, size * 0.83, Material.BONE);
        }
        for (int side : new int[]{-1, 1}) {
            mesh.horn(new Vec3d[]{pos(side * 1.84, 2.34, 2.14), pos(side * 1.99, 2.60, 2.27),
                pos(side * 1.98, 2.93, 2.44), pos(side * 1.72, 3.12, 2.56)}, 0.23, Material.BONE, 0xDFA185);
            mesh.box(side * 1.23, 3.41, 2.46, 0.32, 0.16, 0.11, Material.CLOTH, 0xFF5054);
        }
    }

    private static void shrineCuts(VertexConsumer vc, Matrix4f m, Frame scene, boolean glow) {
        float wave = scene.wave() * scene.presence();
        if (wave <= 0) return;
        double phase = scene.waveAge() / 5.0;
        double radius = scene.radius * (0.23 + phase * 0.45);
        double waveIndex = scene.waveIndex;
        for (int i = 0; i < 4; i++) {
            double a = waveIndex * GOLDEN_ANGLE + i * TAU / 4;
            Vec3d c = scene.center.add(polar(scene.radius * (0.11 + i * 0.037), a, 1.05 + i * 0.91));
            Vec3d plane = polar(1, a, 0.18 + i * 0.37).normalize();
            int edge = rgb(glow ? 0xF65163 : 0x16000E, wave * (glow ? 0.88f : 0.80f));
            int core = rgb(glow ? 0xFFC2B9 : 0x720C29, wave * (glow ? 0.26f : 0.46f));
            FxDraw.slash(vc, m, c, plane, radius, glow ? 0.36 : 0.77, a * 0.66 + 0.4, 0.53 + phase * 0.47, edge, core);
        }
    }

    private static void gardenModels(Mesh ground, Frame scene) {
        for (int i = 0; i < 12; i++) {
            double phase = scene.time * 0.057 + i * 1.87;
            float lift = ease((float) (0.55 + 0.49 * Math.sin(phase))) * scene.presence();
            if (lift < 0.055f) continue;
            double a = i * GOLDEN_ANGLE + 0.35;
            double radius = scene.radius * (0.36 + i % 4 * 0.12) * scene.open();
            Vec3d point = polar(radius, a, -0.11);
            Mesh shape = ground.transform(new Matrix4f().translate((float) point.x, (float) point.y, (float) point.z)
                .rotateY((float) (-a + Math.PI * 0.5)).scale(1, lift, 1));
            if (i % 4 == 0) {
                shadowDog(shape);
            } else if (i % 4 == 1) {
                shadowBird(shape, phase);
            } else {
                for (int j = 0; j < 4; j++) {
                    double angle = TAU * j / 4 + phase * 0.34;
                    double height = 0.73 + j * 0.28;
                    var base = polar(0.28, angle, 0);
                    shape.horn(new Vec3d[]{base, polar(0.48, angle, height * 0.42), polar(0.72, angle, height),
                        polar(0.50, angle, height + 0.48)}, 0.22, Material.INK, 0xB18BF1);
                }
            }
        }
    }

    private static void shadowDog(Mesh m) {
        int violet = 0xC190F8;
        m.box(0, 0.99, -0.17, 0.74, 0.60, 1.58, Material.INK, violet);
        m.box(0, 1.44, 0.62, 0.58, 0.64, 0.70, Material.INK, 0xE7BCFF);
        m.box(0, 1.34, 1.04, 0.44, 0.31, 0.46, Material.INK, violet);
        m.horn(new Vec3d[]{pos(0, 1.05, -0.87), pos(0, 1.17, -1.23), pos(0.14, 1.68, -1.66)}, 0.16,
            Material.INK, violet);
        for (int side : new int[]{-1, 1}) {
            m.horn(new Vec3d[]{pos(side * 0.20, 1.58, 0.64), pos(side * 0.25, 1.89, 0.59),
                pos(side * 0.38, 2.19, 0.48)}, 0.17, Material.INK, 0xFFE5FF);
            m.box(side * 0.20, 1.53, 0.981, 0.10, 0.07, 0.025, Material.METAL, 0xE1B3FF);
            for (double z : new double[]{-0.68, 0.46}) {
                m.line(pos(side * 0.26, 0.94, z), pos(side * 0.29, 0.12, z + 0.20), 0.12, Material.INK, violet);
            }
        }
    }

    private static void shadowBird(Mesh m, double phase) {
        int purple = 0xBA90F2;
        m.line(pos(0, 0, -0.91), pos(0, 1.54, -0.33), 0.28, Material.INK, purple);
        m.box(0, 1.67, 0.02, 0.48, 0.43, 1.05, Material.INK, 0xCA9BF2);
        m.box(0, 1.88, 0.55, 0.37, 0.42, 0.42, Material.INK, 0xE5ABFF);
        m.horn(new Vec3d[]{pos(0, 1.84, 0.68), pos(0, 1.81, 0.99), pos(0, 1.65, 1.14)}, 0.13, Material.INK, 0xECCDFF);
        for (int side : new int[]{-1, 1}) {
            double flap = 0.29 * Math.sin(phase);
            Vec3d a = pos(side * 0.16, 1.77, 0.37);
            Vec3d b = pos(side * 0.91, 2.23 + flap * 0.4, 0.21);
            Vec3d c = pos(side * 2.18, 2.54 + flap, -0.17);
            Vec3d d = pos(side * 1.08, 1.70 + flap * 0.3, -0.74);
            m.face(a, b, c, d, Material.INK, 0xE5B2FF);
            m.line(a, b, 0.08, Material.INK, 0xFFF0FF);
            m.line(b, c, 0.065, Material.INK, 0xF9D4FF);
            for (int feather = 0; feather < 5; feather++) {
                double angle = (feather + 1) / 6.0;
                Vec3d root = c.lerp(d, angle);
                Vec3d tip = root.add(side * 0.21, -0.06 - angle * 0.20, -0.32 - angle * 0.21);
                m.face(root, root.lerp(d, 0.15).add(0, 0.08, 0.04), tip, tip, Material.INK, purple);
            }
        }
    }

    private static void shadowFumes(VertexConsumer vc, Matrix4f m, Frame scene, double radius) {
        for (int i = 0; i < 10; i++) {
            double phase = (scene.time * 0.024 + i * 0.618034) % 1;
            double a = GOLDEN_ANGLE * i - phase * 0.31;
            Vec3d base = scene.center.add(polar(radius * (0.23 + i % 4 * 0.15), a, phase * (1.6 + i % 5 * 0.46)));
            int dark = rgb(0x5A3A9B, (float) Math.sin(phase * Math.PI) * scene.presence() * 0.42f);
            FxDraw.beam(vc, m, base, polar(0.34, a, 1), 0.44 + phase * 1.12, 0.19, 0.018, dark, rgb(0x947BF0, 0));
        }
    }

    private static void swordField(Mesh ground, Frame scene) {
        for (int i = 0; i < 30; i++) {
            double a = GOLDEN_ANGLE * i;
            double spread = scene.radius * (0.27 + (i % 6) * 0.107) * scene.open();
            Vec3d point = polar(spread, a, 0.03);
            float rise = ease((scene.time - (i % 5) * 2f) / 22f) * (1 - ease(scene.decay()));
            if (rise < 0.04f) continue;
            float tilt = (float) (0.12 + 0.33 * Math.sin(i * 1.38));
            float size = (i % 6 == 0 ? 1.28f : 0.70f + (i % 5) * 0.115f);
            Mesh sword = ground.transform(new Matrix4f().translate((float) point.x, (float) point.y - (1 - rise) * 2.2f,
                (float) point.z).rotateY((float) (a * 0.72)).rotateZ(tilt).scale(size));
            katana(sword, i % 4);
        }
    }

    private static void katana(Mesh m, int trim) {
        int metal = trim % 2 == 0 ? 0xE9DCFF : 0xADD7FF;
        Vec3d[] blade = {pos(-0.11, 1.66, 0), pos(0.095, 1.66, 0), pos(0.33, -0.14, 0), pos(0.16, 0.13, 0)};
        Vec3d spine = pos(-0.041, 1.64, 0.055);
        Vec3d tip = pos(0.24, 0.11, 0.039);
        m.face(blade[0], spine, tip, blade[3], Material.METAL, 0xB78EC4);
        m.face(spine, blade[1], blade[2], tip, Material.METAL, metal);
        m.face(blade[3], blade[2], blade[1], blade[0], Material.METAL, metal);
        m.box(0, 1.70, 0, 0.48, 0.09, 0.30, Material.INSCRIPTION, 0xFFD1BE);
        m.box(0, 1.97, 0, 0.19, 0.53, 0.16, Material.CLOTH, trim % 2 == 0 ? 0xFF9DE2 : 0xCCAAFF);
        m.box(0, 2.23, 0, 0.21, 0.075, 0.178, Material.INSCRIPTION, 0xF5B9C1);
        m.horn(new Vec3d[]{pos(0.03, 2.23, 0), pos(0.26, 2.16, 0.07), pos(0.31, 1.90, 0.14),
            pos(0.46, 1.79, 0.12)}, 0.043, Material.CLOTH, 0xFFAFD4);
    }

    private static void swordThreads(VertexConsumer vc, Matrix4f m, Frame scene, double radius) {
        for (int band = 0; band < 3; band++) {
            double r = radius * (0.27 + band * 0.19);
            double baseY = 2.3 + band * 1.4;
            for (int i = 0; i < 16; i++) {
                double a = TAU * i / 16 + (band % 2 == 0 ? 1 : -1) * scene.time * 0.018;
                double b = a + 0.26;
                Vec3d begin = scene.center.add(polar(r, a, baseY + 0.63 * Math.sin(a * 3)));
                Vec3d end = scene.center.add(polar(r, b, baseY + 0.63 * Math.sin(b * 3)));
                int core = rgb(band == 1 ? 0xE7BFFF : 0xEFB4DD, scene.presence() * 0.56f);
                FxDraw.beam(vc, m, begin, end.subtract(begin), end.distanceTo(begin), 0.035, 0.008, core, rgb(0xFAD7EC, 0f));
            }
        }
    }

    private static int rgb(int color, float alpha) {
        return ClientUtil.argb(color, alpha);
    }

    private static float clamp(float value) {
        return Math.max(0, Math.min(1, value));
    }

    private static float ease(float f) {
        float v = clamp(f);
        return v * v * (3 - 2 * v);
    }

    private static Vec3d pos(double x, double y, double z) {
        return new Vec3d(x, y, z);
    }

    private static Vec3d polar(double radius, double angle, double y) {
        return pos(radius * Math.cos(angle), y, radius * Math.sin(angle));
    }

    /** Tile order in textures/effect/domain_materials.png. */
    private enum Material {WOOD, TILE, STONE, BONE, INK, METAL, CLOTH, INSCRIPTION}

    /** Textured solid geometry, with light and shadow baked into the face tint. */
    private record Mesh(VertexConsumer vertices, Matrix4f matrix) {
        Mesh transform(Matrix4f local) {
            return new Mesh(vertices, new Matrix4f(matrix).mul(local));
        }

        void face(Vec3d a, Vec3d b, Vec3d c, Vec3d d, Material material, int tint) {
            int index = material.ordinal();
            float u = (index % 4) * 0.25f;
            float v = (index / 4) * 0.50f;
            float insetU = 0.004f;
            float insetV = 0.008f;
            emit(a, tint, u + insetU, v + 0.50f - insetV);
            emit(b, tint, u + 0.25f - insetU, v + 0.50f - insetV);
            emit(c, tint, u + 0.25f - insetU, v + insetV);
            emit(d, tint, u + insetU, v + insetV);
        }

        private void emit(Vec3d p, int tint, float u, float v) {
            vertices.vertex(matrix, (float) p.x, (float) p.y, (float) p.z)
                .color(0xFF000000 | tint).texture(u, v).light(0xF000F0);
        }

        void box(double x, double y, double z, double w, double h, double d, Material material, int tint) {
            double left = x - w / 2, right = x + w / 2;
            double bottom = y - h / 2, top = y + h / 2;
            double rear = z - d / 2, front = z + d / 2;
            Vec3d a = pos(left, bottom, rear), b = pos(right, bottom, rear), c = pos(right, bottom, front), e = pos(left, bottom, front);
            Vec3d aa = pos(left, top, rear), bb = pos(right, top, rear), cc = pos(right, top, front), ee = pos(left, top, front);
            int side = ClientUtil.mix(tint, 0, 0.25f);
            int under = ClientUtil.mix(tint, 0, 0.46f);
            face(a, b, bb, aa, material, side);
            face(b, c, cc, bb, material, under);
            face(e, a, aa, ee, material, side);
            face(e, c, cc, ee, material, tint);
            face(aa, bb, cc, ee, material, tint);
            face(a, b, c, e, material, under);
        }

        void line(Vec3d a, Vec3d b, double radius, Material material, int tint) {
            Vec3d u = FxDraw.perp(b.subtract(a).normalize()).multiply(radius);
            Vec3d v = b.subtract(a).normalize().crossProduct(u);
            face(a.add(u), a.add(v), b.add(v), b.add(u), material, tint);
            face(a.add(v), a.subtract(u), b.subtract(u), b.add(v), material, ClientUtil.mix(tint, 0, 0.17f));
            face(a.subtract(u), a.subtract(v), b.subtract(v), b.subtract(u), material, ClientUtil.mix(tint, 0, 0.29f));
            face(a.subtract(v), a.add(u), b.add(u), b.subtract(v), material, tint);
        }

        void horn(Vec3d[] path, double radius, Material material, int tint) {
            Vec3d[] last = null;
            for (int i = 0; i < path.length; i++) {
                Vec3d forward = path[Math.min(i + 1, path.length - 1)].subtract(path[Math.max(0, i - 1)]).normalize();
                Vec3d u = FxDraw.perp(forward);
                Vec3d v = forward.crossProduct(u);
                double width = radius * Math.max(0.025, 1 - i / (double) (path.length - 1));
                Vec3d[] ring = new Vec3d[5];
                for (int j = 0; j < ring.length; j++) {
                    double a = TAU * j / ring.length;
                    ring[j] = path[i].add(u.multiply(width * Math.cos(a))).add(v.multiply(width * Math.sin(a)));
                }
                if (last != null) {
                    for (int j = 0; j < ring.length; j++) {
                        int k = (j + 1) % ring.length;
                        int lit = ClientUtil.mix(tint, 0, j * 0.067f);
                        face(last[j], last[k], ring[k], ring[j], material, lit);
                    }
                }
                last = ring;
            }
        }

        void tooth(double x, double y, double z, double w, double h, Material material) {
            Vec3d a = pos(x - w, y, z + 0.13), b = pos(x + w, y, z + 0.13);
            Vec3d c = pos(x + w * 0.73, y, z - 0.16), d = pos(x - w * 0.73, y, z - 0.16);
            Vec3d tip = pos(x - w * 0.21, y + h, z + 0.07);
            face(a, b, tip, tip, material, 0xFFE7C2);
            face(b, c, tip, tip, material, 0xB88976);
            face(c, d, tip, tip, material, 0xA77369);
            face(d, a, tip, tip, material, 0xD8AA90);
        }
    }
}
