package com.cursedtech.client.fx;

import com.cursedtech.Fx;
import com.cursedtech.client.ClientDomains;
import com.cursedtech.client.ClientUtil;
import com.cursedtech.net.DomainStatePayload;
import com.cursedtech.net.FxPayload;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public final class FxManager {
    private static final class Effect {
        int type, color, duration, id, age;
        float scale;
        Vec3d pos, dir;
        long seed;
        double roll;
        boolean collapsing;
        int collapseAge;
        float hitFlash;
        float waveAge = 5f;
        int waveIndex;
    }

    private static final int DOME = 2;
    private static final int REMOVE = 8;
    private static final int RIPPLE = 11;
    private static final List<Effect> EFFECTS = new ArrayList<>();
    private static final Random RANDOM = new Random();
    private static ClientWorld world;
    private static boolean insideVoid;
    public static float flashAlpha;
    public static int flashColor;

    private FxManager() {}

    public static void clear() {
        EFFECTS.clear();
        world = null;
        insideVoid = false;
        flashAlpha = 0;
        ScreenShake.clear();
    }

    private static void checkWorld() {
        ClientWorld current = MinecraftClient.getInstance().world;
        if (current == world) return;
        clear();
        world = current;
    }

    public static void handle(FxPayload p) {
        checkWorld();
        switch (p.type()) {
            case 7 -> ScreenShake.add(p.scale(), p.duration());
            case 6 -> {
                flashColor = p.color();
                flashAlpha = Math.max(flashAlpha, p.scale());
            }
            case REMOVE -> remove(p.id(), p.scale() > 0.5f);
            case Fx.DOMAIN_PULSE -> {
                for (Effect e : EFFECTS) {
                    if (e.type != DOME || e.id != p.id() || e.collapsing) continue;
                    e.waveAge = 0f;
                    e.waveIndex = (int) p.dx();
                }
            }
            default -> {
                Effect e = new Effect();
                e.type = p.type();
                e.pos = new Vec3d(p.x(), p.y(), p.z());
                e.dir = new Vec3d(p.dx(), p.dy(), p.dz());
                e.color = p.color();
                e.scale = p.scale();
                e.duration = Math.max(1, p.duration());
                e.id = p.id();
                e.seed = RANDOM.nextLong();
                e.roll = RANDOM.nextDouble() * Math.PI * 2;
                if (e.type == DOME && e.id != 0) {
                    e.seed = 0x9E3779B97F4A7C15L * e.id;
                    if (Math.round(p.dx()) == DomainScenes.SHRINE && p.dz() > 0 && p.dy() >= p.dz()) {
                        e.waveAge = Math.min(5f, p.dy() % p.dz());
                        e.waveIndex = (int) (p.dy() / p.dz());
                    }
                    EFFECTS.removeIf(x -> x.type == DOME && x.id == e.id);
                }
                if (e.type == RIPPLE) onRipple(e);
                if (EFFECTS.size() < 400 || e.type == DOME) EFFECTS.add(e);
            }
        }
    }

    /** animate = the barrier shatters (domain ended); otherwise it vanishes silently (e.g. changing worlds). */
    private static void remove(int id, boolean animate) {
        if (id == 0) return;
        Iterator<Effect> it = EFFECTS.iterator();
        while (it.hasNext()) {
            Effect e = it.next();
            if (e.id != id) continue;
            if (animate && e.type == DOME) {
                if (!e.collapsing) {
                    e.collapsing = true;
                    e.collapseAge = 0;
                }
            } else {
                it.remove();
            }
        }
    }

    private static void onRipple(Effect r) {
        if (r.id != 0) {
            for (Effect e : EFFECTS) if (e.type == DOME && e.id == r.id && !e.collapsing) e.hitFlash = 1f;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null && Math.abs(mc.player.getPos().distanceTo(r.pos) - r.scale) < 8) ScreenShake.add(0.20f, 5);
    }

    public static void tick() {
        checkWorld();
        Iterator<Effect> it = EFFECTS.iterator();
        while (it.hasNext()) {
            Effect e = it.next();
            e.age++;
            e.hitFlash *= 0.85f;
            if (e.type == DOME) {
                e.waveAge = Math.min(5f, e.waveAge + 1f);
                if (e.collapsing && ++e.collapseAge > DomainScenes.COLLAPSE_TICKS) it.remove();
            } else if (e.age > e.duration) {
                it.remove();
            }
        }
        flashAlpha *= 0.82f;
    }

    public static void beginFrame(WorldRenderContext ctx) {
        checkWorld();
        Vec3d camera = ctx.camera().getPos();
        insideVoid = false;
        for (Effect e : EFFECTS) {
            if (e.type == DOME && !e.collapsing && Math.round(e.dir.x) == DomainScenes.VOID
                && e.pos.squaredDistanceTo(camera) < e.scale * e.scale) {
                insideVoid = true;
                break;
            }
        }
    }

    public static boolean hidesWorld() {
        return insideVoid;
    }

    public static void render(WorldRenderContext ctx) {
        checkWorld();
        if (EFFECTS.isEmpty()) return;
        Vec3d cam = ctx.camera().getPos();
        MatrixStack ms = ctx.matrixStack() != null ? ctx.matrixStack() : new MatrixStack();
        float td = ctx.tickCounter().getTickDelta(false);
        VertexConsumerProvider.Immediate imm = MinecraftClient.getInstance().getBufferBuilders().getEffectVertexConsumers();
        drawDomains(imm, ms.peek().getPositionMatrix(), td, cam, ctx.frustum());
        ms.push();
        ms.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = ms.peek().getPositionMatrix();
        for (Effect e : EFFECTS) {
            if (e.type == DOME) continue;
            try {
                draw(e, imm, m, td, cam);
            } catch (Exception ignored) {
            }
        }
        ms.pop();
        imm.draw();
    }

    private static VertexConsumer glow(VertexConsumerProvider p) {
        return p.getBuffer(FxLayers.GLOW);
    }

    private static VertexConsumer dark(VertexConsumerProvider p) {
        return p.getBuffer(FxLayers.SHADE);
    }

    private static float domainHp(int id) {
        for (DomainStatePayload.Entry d : ClientDomains.all()) {
            if (d.id() == id) return Math.max(0f, Math.min(1f, d.hp()));
        }
        return 1f;
    }

    private static void drawDomains(VertexConsumerProvider.Immediate buffers, Matrix4f matrices, float tickDelta,
                                    Vec3d camera, Frustum frustum) {
        List<DomainScenes.Frame> scenes = new ArrayList<>();
        boolean drewShell = false;
        for (Effect e : EFFECTS) {
            if (e.type != DOME || e.scale <= 0) continue;
            Vec3d center = e.pos.subtract(camera);
            float collapse = e.collapsing ? e.collapseAge + tickDelta : -1f;
            DomainScenes.Frame scene = new DomainScenes.Frame(center, e.scale, (int) Math.round(e.dir.x), e.color,
                e.age + tickDelta + Math.max(0, (float) e.dir.y), collapse, e.waveAge + tickDelta, e.waveIndex,
                (float) e.dir.z, e.seed, e.hitFlash, domainHp(e.id));
            double diameter = e.scale * 2.0;
            if (!e.collapsing && (frustum == null || frustum.isVisible(Box.of(e.pos, diameter, diameter, diameter)))) {
                DomainScenes.shell(scene, buffers.getBuffer(FxLayers.DOMAIN_SHELL), matrices);
                drewShell = true;
            }
            if (scene.visible(Vec3d.ZERO)) scenes.add(scene);
        }
        if (drewShell) buffers.draw(FxLayers.DOMAIN_SHELL);
        if (scenes.isEmpty()) return;
        VertexConsumer solid = buffers.getBuffer(FxLayers.DOMAIN_SOLID);
        for (DomainScenes.Frame scene : scenes) DomainScenes.solids(scene, solid, matrices);
        buffers.draw(FxLayers.DOMAIN_SOLID);

        VertexConsumer shade = dark(buffers);
        for (DomainScenes.Frame scene : scenes) DomainScenes.shade(scene, shade, matrices);
        buffers.draw(FxLayers.SHADE);

        VertexConsumer glow = glow(buffers);
        for (DomainScenes.Frame scene : scenes) DomainScenes.glow(scene, glow, matrices, Vec3d.ZERO);
        buffers.draw(FxLayers.GLOW);
    }

    private static void draw(Effect e, VertexConsumerProvider p, Matrix4f m, float td, Vec3d cam) {
        float t = e.age + td;
        float prog = Math.min(1f, t / e.duration);
        float fadeIn = Math.min(1f, t / 3f);
        float fadeOut = Math.min(1f, (e.duration - t) / 6f);
        float alpha = Math.max(0f, Math.min(fadeIn, fadeOut));
        int col = e.color;
        int white = ClientUtil.mix(col, 0xFFFFFF, 0.7f);
        switch (e.type) {
            case 0 -> { // SPHERE
                double r = e.scale * (1 + 0.08 * Math.sin(t * 0.7));
                VertexConsumer vc = glow(p);
                FxDraw.sphere(vc, m, e.pos, r * 0.45, ClientUtil.argb(white, 0.9f * alpha), 8, 14, -Math.PI / 2, true);
                FxDraw.sphereFresnel(vc, m, e.pos, r, col, 0.15f * alpha, 0.7f * alpha, 1.6, cam, 10, 18, -Math.PI / 2);
                FxDraw.sphere(vc, m, e.pos, r * 1.5, ClientUtil.argb(col, 0.12f * alpha), 10, 18, -Math.PI / 2, true);
                double rr = r * 1.9;
                double a = t * 0.25;
                Vec3d axis = new Vec3d(Math.cos(a), 0.6, Math.sin(a)).normalize();
                FxDraw.slash(vc, m, e.pos, axis, rr, r * 0.25, t * 0.3, 1.0, ClientUtil.argb(col, 0.0f), ClientUtil.argb(white, 0.5f * alpha));
            }
            case 1 -> { // RING shockwave
                double ease = 1 - Math.pow(1 - prog, 3);
                double r = e.scale * ease;
                double w = 0.25 + 0.9 * (1 - prog);
                VertexConsumer vc = glow(p);
                float remaining = 1 - prog;
                FxDraw.ring(vc, m, e.pos, Math.max(0, r - w), r, ClientUtil.argb(col, 0f), ClientUtil.argb(white, 0.8f * remaining), 48);
                FxDraw.ring(vc, m, e.pos.add(0, 0.05, 0), Math.max(0, r * 0.6 - w), r * 0.6, ClientUtil.argb(col, 0f), ClientUtil.argb(col, 0.5f * remaining), 32);
                if (r > 0.1 && prog < 0.65f) {
                    double height = Math.min(1.2, e.scale * 0.24) * remaining * Math.sin(Math.PI * prog);
                    FxDraw.cylinder(vc, m, e.pos, r, r * 0.96, height, ClientUtil.argb(col, 0.32f * remaining), ClientUtil.argb(col, 0f), 32);
                }
            }
            case 3 -> { // BEAM
                double len = e.scale;
                float a = 1 - prog;
                VertexConsumer vc = glow(p);
                FxDraw.beam(vc, m, e.pos, e.dir, len, 0.05 + 0.4 * a, 0.02, ClientUtil.argb(white, 0.95f * a), ClientUtil.argb(col, 0.2f * a));
                FxDraw.beam(vc, m, e.pos, e.dir, len, 0.4 + 1.2 * a, 0.05, ClientUtil.argb(col, 0.35f * a), ClientUtil.argb(col, 0f));
                if (len > 2 && e.dir.lengthSquared() > 1.0E-6) {
                    Vec3d forward = e.dir.normalize();
                    for (int i = 0; i < 3; i++) {
                        double offset = (0.18 + i * 0.24) * len;
                        double radius = (0.9 - i * 0.2) * (0.65 + 0.55 * prog);
                        FxDraw.slash(vc, m, e.pos.add(forward.multiply(offset)), forward, radius, radius * 0.18,
                            t * 0.42 + i * 2.4, 0.7, ClientUtil.argb(white, 0.32f * a), ClientUtil.argb(col, 0f));
                    }
                }
            }
            case Fx.WIDE_BEAM -> {
                if (e.dir.lengthSquared() < 1.0E-6) return;
                VertexConsumer vc = glow(p);
                Vec3d end = e.pos.add(e.dir);
                float remaining = 1 - prog;
                FxDraw.tube(vc, m, e.pos, end, e.scale, ClientUtil.argb(col, 0.16f * remaining));
                FxDraw.beam(vc, m, e.pos, e.dir, e.dir.length(), e.scale * 0.45, e.scale * 0.28,
                    ClientUtil.argb(col, 0.56f * remaining), ClientUtil.argb(col, 0.34f * remaining));
                FxDraw.beam(vc, m, e.pos, e.dir, e.dir.length(), e.scale * 0.11, e.scale * 0.08,
                    ClientUtil.argb(white, 0.93f * remaining), ClientUtil.argb(white, 0.74f * remaining));
                FxDraw.slash(vc, m, end, e.dir, e.scale, e.scale * 0.22, t * 0.55, Math.min(1, 0.5 + 2 * prog),
                    ClientUtil.argb(white, 0.6f * remaining), ClientUtil.argb(col, 0f));
            }
            case 4 -> { // SLASH
                double sweep = Math.min(1.0, t / (e.duration * 0.35));
                float a = 1 - prog * prog;
                FxDraw.slash(glow(p), m, e.pos, e.dir, e.scale, e.scale * 0.22, e.roll, sweep, ClientUtil.argb(white, 0.95f * a), ClientUtil.argb(col, 0.2f * a));
                FxDraw.slash(dark(p), m, e.pos, e.dir, e.scale * 0.97, e.scale * 0.08, e.roll, sweep, ClientUtil.argb(0x000000, 0.7f * a), ClientUtil.argb(0x000000, 0.0f));
            }
            case 5 -> { // BOLTS (black flash)
                long seed = e.seed + (long) (t / 2);
                float a = 1 - prog;
                FxDraw.bolts(dark(p), m, e.pos, e.scale, seed, 0.09, ClientUtil.argb(0x000000, 0.95f * a), 7);
                FxDraw.bolts(glow(p), m, e.pos, e.scale, seed, 0.28, ClientUtil.argb(col, 0.6f * a), 7);
                FxDraw.sphere(glow(p), m, e.pos, 0.6 + prog * 0.8, ClientUtil.argb(col, 0.5f * a), 6, 10, -Math.PI / 2, true);
            }
            case 9 -> { // PILLAR
                double h = e.scale * 4 * Math.min(1f, t / 5f);
                double r = e.scale * (0.5 + prog * 0.4);
                VertexConsumer vc = glow(p);
                FxDraw.cylinder(vc, m, e.pos, r * 0.5, r * 0.3, h * 1.2, ClientUtil.argb(white, 0.8f * alpha), ClientUtil.argb(col, 0f), 16);
                FxDraw.cylinder(vc, m, e.pos, r, r * 0.6, h, ClientUtil.argb(col, 0.5f * alpha), ClientUtil.argb(col, 0f), 20);
                FxDraw.ring(vc, m, e.pos.add(0, 0.05, 0), r, r * 2.2, ClientUtil.argb(col, 0.6f * alpha), ClientUtil.argb(col, 0f), 24);
            }
            case 10 -> { // SPIRAL into center
                VertexConsumer vc = glow(p);
                for (int arm = 0; arm < 5; arm++) {
                    Vec3d prev = null;
                    for (int s = 0; s <= 14; s++) {
                        double f = s / 14.0;
                        double rr = e.scale * (1 - f);
                        double ang = arm * Math.PI * 2 / 5 + f * 4 - t * 0.35;
                        Vec3d pt = e.pos.add(Math.cos(ang) * rr, Math.sin(ang * 0.7 + arm) * rr * 0.35, Math.sin(ang) * rr);
                        if (prev != null) {
                            Vec3d d = pt.subtract(prev);
                            FxDraw.beam(vc, m, prev, d, d.length(), 0.04 + 0.12 * f, 0.04 + 0.12 * f, ClientUtil.argb(col, 0.55f * alpha * (float) f), ClientUtil.argb(white, 0.7f * alpha * (float) f));
                            if ((s + arm + (int) (t * 0.7)) % 7 == 0) {
                                FxDraw.beam(vc, m, pt, e.pos.subtract(pt), 0.16 + 0.38 * f, 0.04, 0.008,
                                    ClientUtil.argb(white, 0.58f * alpha), ClientUtil.argb(col, 0f));
                            }
                        }
                        prev = pt;
                    }
                }
            }
            case RIPPLE -> { // ring spreading across a barrier from the point of impact
                Vec3d n = e.dir.lengthSquared() < 1.0E-6 ? new Vec3d(0, 1, 0) : e.dir.normalize();
                double ease = 1 - Math.pow(1 - prog, 2);
                double th = 0.04 + 0.55 * ease;
                float a = 1 - prog;
                int rc = ClientUtil.mix(col, 0xFFFFFF, 0.35f);
                VertexConsumer vc = glow(p);
                FxDraw.capRing(vc, m, e.pos, e.scale * 1.012, n, Math.max(0, th - 0.09), th, ClientUtil.argb(rc, 0f), ClientUtil.argb(white, 0.9f * a), 36);
                if (prog < 0.4f) {
                    FxDraw.capRing(vc, m, e.pos, e.scale * 1.014, n, 0, 0.06 + th * 0.3, ClientUtil.argb(0xFFFFFF, 0.7f * (1 - prog / 0.4f)), ClientUtil.argb(white, 0f), 18);
                }
            }
            case 12 -> { // BOLT: jagged lightning arc from pos to pos + dir (Nue strikes)
                long seed = e.seed + (long) (t / 1.5f);
                float a = 1 - prog;
                Vec3d end = e.pos.add(e.dir);
                FxDraw.bolt(glow(p), m, e.pos, end, seed, e.scale * 2.6, ClientUtil.argb(col, 0.45f * a), cam, 0.35);
                FxDraw.bolt(glow(p), m, e.pos, end, seed, e.scale, ClientUtil.argb(white, 0.95f * a), cam, 0.35);
                FxDraw.sphere(glow(p), m, end, 0.25 + 0.5 * prog, ClientUtil.argb(white, 0.6f * a), 6, 10, -Math.PI / 2, true);
            }
            default -> {}
        }
    }
}
