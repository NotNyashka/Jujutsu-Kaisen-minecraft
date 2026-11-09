package com.cursedtech.client.fx;

import com.cursedtech.client.ClientUtil;
import com.cursedtech.net.FxPayload;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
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
    }

    private static final List<Effect> EFFECTS = new ArrayList<>();
    private static final Random RANDOM = new Random();
    public static float flashAlpha;
    public static int flashColor;

    private FxManager() {}

    public static void clear() {
        EFFECTS.clear();
        flashAlpha = 0;
    }

    public static void handle(FxPayload p) {
        switch (p.type()) {
            case 7 -> ScreenShake.add(p.scale(), p.duration());
            case 6 -> {
                flashColor = p.color();
                flashAlpha = Math.max(flashAlpha, p.scale());
            }
            case 8 -> EFFECTS.removeIf(e -> e.id == p.id() && e.id != 0);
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
                if (EFFECTS.size() < 400) EFFECTS.add(e);
            }
        }
    }

    public static void tick() {
        Iterator<Effect> it = EFFECTS.iterator();
        while (it.hasNext()) {
            Effect e = it.next();
            if (++e.age > e.duration) it.remove();
        }
        flashAlpha *= 0.82f;
    }

    public static void render(WorldRenderContext ctx) {
        if (EFFECTS.isEmpty()) return;
        Vec3d cam = ctx.camera().getPos();
        MatrixStack ms = ctx.matrixStack() != null ? ctx.matrixStack() : new MatrixStack();
        float td = ctx.tickCounter().getTickDelta(false);
        VertexConsumerProvider.Immediate imm = MinecraftClient.getInstance().getBufferBuilders().getEffectVertexConsumers();
        ms.push();
        ms.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = ms.peek().getPositionMatrix();
        for (Effect e : EFFECTS) {
            try {
                draw(e, imm, m, td);
            } catch (Exception ignored) {
            }
        }
        ms.pop();
        imm.draw();
    }

    private static VertexConsumer glow(VertexConsumerProvider p) {
        return p.getBuffer(RenderLayer.getLightning());
    }

    private static VertexConsumer dark(VertexConsumerProvider p) {
        return p.getBuffer(RenderLayer.getDebugQuads());
    }

    private static void draw(Effect e, VertexConsumerProvider p, Matrix4f m, float td) {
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
                FxDraw.sphere(vc, m, e.pos, r, ClientUtil.argb(col, 0.45f * alpha), 10, 18, -Math.PI / 2, true);
                FxDraw.sphere(vc, m, e.pos, r * 1.5, ClientUtil.argb(col, 0.15f * alpha), 10, 18, -Math.PI / 2, true);
                double rr = r * 1.9;
                double a = t * 0.25;
                Vec3d axis = new Vec3d(Math.cos(a), 0.6, Math.sin(a)).normalize();
                FxDraw.slash(vc, m, e.pos, axis, rr, r * 0.25, t * 0.3, 1.0, ClientUtil.argb(col, 0.0f), ClientUtil.argb(white, 0.5f * alpha));
            }
            case 1 -> { // RING shockwave
                double ease = 1 - Math.pow(1 - prog, 3);
                double r = e.scale * ease;
                double w = 0.25 + 0.9 * (1 - prog);
                FxDraw.ring(glow(p), m, e.pos, Math.max(0, r - w), r, ClientUtil.argb(col, 0f), ClientUtil.argb(white, 0.8f * (1 - prog)), 48);
                FxDraw.ring(glow(p), m, e.pos.add(0, 0.05, 0), Math.max(0, r * 0.6 - w), r * 0.6, ClientUtil.argb(col, 0f), ClientUtil.argb(col, 0.5f * (1 - prog)), 40);
            }
            case 2 -> { // DOME
                int kind = (int) Math.round(e.dir.x);
                float grow = (float) (1 - Math.pow(1 - Math.min(1f, t / 15f), 3));
                double r = e.scale * grow;
                float a = Math.max(0f, Math.min(1f, (e.duration - t) / 15f));
                if (kind == 0) {
                    FxDraw.sphere(glow(p), m, e.pos, r, ClientUtil.argb(col, 0.18f * a), 14, 36, 0, true);
                    FxDraw.sphere(dark(p), m, e.pos, r * 1.01, ClientUtil.argb(0x02040A, 0.55f * a), 14, 36, 0, false);
                } else {
                    FxDraw.sphere(dark(p), m, e.pos, r, ClientUtil.argb(kind == 1 ? 0x1A0004 : 0x08040F, 0.6f * a), 14, 36, 0, false);
                    FxDraw.sphere(glow(p), m, e.pos, r * 0.995, ClientUtil.argb(col, 0.12f * a), 14, 36, 0, true);
                }
                VertexConsumer vc = glow(p);
                for (int i = 0; i < 12; i++) {
                    double ang = i * Math.PI / 6 + t * 0.01;
                    Vec3d nrm = new Vec3d(Math.cos(ang + Math.PI / 2), 0, Math.sin(ang + Math.PI / 2));
                    FxDraw.slash(vc, m, e.pos, nrm, r, 0.25, Math.PI / 2, 1.0, ClientUtil.argb(col, 0.0f), ClientUtil.argb(white, 0.35f * a));
                }
                FxDraw.ring(vc, m, e.pos.add(0, 0.05, 0), r - 0.6, r, ClientUtil.argb(col, 0f), ClientUtil.argb(white, 0.9f * a), 64);
                if (kind == 0) {
                    Random rnd = new Random(e.seed);
                    for (int i = 0; i < 70; i++) {
                        double th = rnd.nextDouble() * Math.PI * 2 + t * 0.002 * (i % 5);
                        double ph = rnd.nextDouble() * Math.PI / 2;
                        double rr = r * (0.2 + 0.75 * rnd.nextDouble());
                        Vec3d s = e.pos.add(Math.cos(th) * Math.cos(ph) * rr, Math.sin(ph) * rr, Math.sin(th) * Math.cos(ph) * rr);
                        float tw = 0.5f + 0.5f * (float) Math.sin(t * 0.3 + i);
                        FxDraw.sphere(vc, m, s, 0.06 + 0.06 * tw, ClientUtil.argb(0xFFFFFF, 0.8f * a * tw), 2, 4, -Math.PI / 2, true);
                    }
                }
            }
            case 3 -> { // BEAM
                double len = e.scale;
                float a = 1 - prog;
                FxDraw.beam(glow(p), m, e.pos, e.dir, len, 0.05 + 0.4 * a, 0.02, ClientUtil.argb(white, 0.95f * a), ClientUtil.argb(col, 0.2f * a));
                FxDraw.beam(glow(p), m, e.pos, e.dir, len, 0.4 + 1.2 * a, 0.05, ClientUtil.argb(col, 0.35f * a), ClientUtil.argb(col, 0f));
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
                        }
                        prev = pt;
                    }
                }
            }
            default -> {}
        }
    }
}
