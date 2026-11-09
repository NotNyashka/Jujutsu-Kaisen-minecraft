package com.cursedtech.client;

import com.cursedtech.ability.Ability;
import com.cursedtech.ability.CharacterDef;
import com.cursedtech.client.fx.FxManager;
import com.cursedtech.net.DomainStatePayload;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public final class CursedHud {
    private static final int[] DOMAIN_COLORS = {0x8FD8FF, 0xE0303A, 0x8A6CFF};
    private static final int[] VIGNETTE = {0x3A8CFF, 0x8A0010, 0x1A0B33};
    private static final String[] DOMAIN_KEYS = {"void", "shrine", "garden"};
    private static int chipId = -1;
    private static float chipHp = 1f;

    private CursedHud() {}

    public static void render(DrawContext ctx, RenderTickCounter counter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        int sw = ctx.getScaledWindowWidth();
        int sh = ctx.getScaledWindowHeight();
        if (FxManager.flashAlpha > 0.01f) ctx.fill(0, 0, sw, sh, ClientUtil.argb(FxManager.flashColor, FxManager.flashAlpha));
        DomainStatePayload.Entry trap = ClientDomains.trappedIn();
        if (trap != null) vignette(ctx, sw, sh, VIGNETTE[MathHelper.clamp(trap.type(), 0, 2)], Util.getMeasuringTimeMs());
        if (mc.options.hudHidden) return;
        domainBar(ctx, mc, sw, ClientState.def() != null);
        CharacterDef def = ClientState.def();
        if (def == null) return;
        TextRenderer tr = mc.textRenderer;
        long time = Util.getMeasuringTimeMs();
        ClientState.displayEnergy = MathHelper.lerp(0.15f, ClientState.displayEnergy, ClientState.energy);

        int x = 6, y = 6;
        ctx.fill(x - 2, y - 2, x + 150, y + 32, 0x66000000);
        ClientUtil.border(ctx, x - 2, y - 2, 152, 34, ClientUtil.argb(def.color(), 0.6f));
        float pulse = 0.85f + 0.15f * (float) Math.sin(time / 300.0);
        ClientUtil.tex(ctx, ClientUtil.emblem(def.id()), x, y, 30, 128, pulse);

        int bx = x + 34, by = y + 13, bw = 110, bh = 8;
        ctx.drawText(tr, Text.translatable("character.cursedtech." + def.id()), bx, y + 2, 0xFFFFFFFF, true);
        ctx.fill(bx - 1, by - 1, bx + bw + 1, by + bh + 1, 0xFF000000);
        ctx.fill(bx, by, bx + bw, by + bh, 0xFF1A1A22);
        float frac = MathHelper.clamp(ClientState.displayEnergy / ClientState.maxEnergy, 0f, 1f);
        int fw = (int) (bw * frac);
        int light = ClientUtil.mix(def.color(), 0xFFFFFF, 0.45f);
        ctx.fill(bx, by, bx + fw, by + bh, ClientUtil.argb(def.color(), 1f));
        ctx.fill(bx, by, bx + fw, by + 3, ClientUtil.argb(light, 1f));
        int shine = (int) ((time / 8) % (bw + 40)) - 20;
        if (shine > 0 && shine < fw) ctx.fill(bx + Math.max(0, shine - 6), by, bx + Math.min(fw, shine + 6), by + bh, 0x55FFFFFF);
        String num = (int) ClientState.energy + " / " + ClientState.maxEnergy;
        ctx.drawText(tr, num, bx + bw - tr.getWidth(num), by + bh + 2, 0xFFBBBBCC, true);

        int iy = y + 38;
        int size = 20;
        for (int i = 0; i < def.abilities().size(); i++) {
            Ability a = def.abilities().get(i);
            int ix = x + i * (size + 4);
            int cd = ClientState.cooldown(i);
            boolean ready = cd <= 0 && ClientState.lock <= 0;
            ctx.fill(ix - 1, iy - 1, ix + size + 1, iy + size + 1, ready ? ClientUtil.argb(def.color(), 0.9f) : 0xFF333333);
            ClientUtil.tex(ctx, ClientUtil.abilityIcon(a.id()), ix, iy, size, 32, ready ? 1f : 0.55f);
            if (cd > 0) {
                float f = MathHelper.clamp(cd / (float) a.cooldown(), 0f, 1f);
                ctx.fill(ix, iy, ix + size, iy + (int) (size * f), 0xAA000000);
                String s = cd >= 200 ? String.valueOf(cd / 20) : String.format("%.1f", cd / 20f);
                ctx.getMatrices().push();
                ctx.getMatrices().translate(0, 0, 200);
                ctx.drawCenteredTextWithShadow(tr, s, ix + size / 2, iy + 6, 0xFFFFFFFF);
                ctx.getMatrices().pop();
            }
        }
        if (ClientState.lock > 0) {
            ctx.drawText(tr, Text.translatable("hud.cursedtech.locked"), x, iy + size + 4, 0xFFFF3030, true);
        } else {
            ctx.drawText(tr, Text.translatable("hud.cursedtech.hint", CursedTechClient.RADIAL.getBoundKeyLocalizedText()), x, iy + size + 4, 0x99FFFFFF, true);
        }
    }

    /** Pulsing tinted edges while locked inside a domain. */
    private static void vignette(DrawContext ctx, int sw, int sh, int rgb, long time) {
        float pulse = 0.85f + 0.15f * (float) Math.sin(time / 450.0);
        int steps = 12;
        int depth = Math.max(16, Math.min(sw, sh) / 6);
        int band = Math.max(1, depth / steps);
        for (int i = 0; i < steps; i++) {
            float f = 1f - i / (float) steps;
            int c = ClientUtil.argb(rgb, 0.5f * f * f * pulse);
            int in = i * band;
            ctx.fill(in, in, sw - in, in + band, c);
            ctx.fill(in, sh - in - band, sw - in, sh - in, c);
            ctx.fill(in, in + band, in + band, sh - in - band, c);
            ctx.fill(sw - in - band, in + band, sw - in, sh - in - band, c);
        }
    }

    /** Barrier strength bar for the domain you are in (or the nearest one), with a trailing damage chip. */
    private static void domainBar(DrawContext ctx, MinecraftClient mc, int sw, boolean hasPanel) {
        DomainStatePayload.Entry best = null;
        double bestKey = Double.MAX_VALUE;
        Vec3d pos = mc.player.getPos();
        for (DomainStatePayload.Entry d : ClientDomains.all()) {
            double dist = pos.distanceTo(new Vec3d(d.x(), d.y(), d.z())) - d.radius();
            if (!d.trapped() && dist > 32) continue;
            double key = d.trapped() ? -1.0E9 : dist;
            if (key < bestKey) {
                bestKey = key;
                best = d;
            }
        }
        if (best == null) {
            chipId = -1;
            return;
        }
        int type = MathHelper.clamp(best.type(), 0, 2);
        int color = DOMAIN_COLORS[type];
        float hp = MathHelper.clamp(best.hp(), 0f, 1f);
        if (chipId != best.id()) {
            chipId = best.id();
            chipHp = hp;
        }
        chipHp = Math.max(hp, MathHelper.lerp(0.04f, chipHp, hp));
        int w = 182, h = 5;
        int x = sw / 2 - w / 2;
        int y = hasPanel && x < 160 ? 92 : 20;
        TextRenderer tr = mc.textRenderer;
        ctx.drawCenteredTextWithShadow(tr, Text.translatable("domain.cursedtech." + DOMAIN_KEYS[type]), sw / 2, y - 11,
            ClientUtil.argb(ClientUtil.mix(color, 0xFFFFFF, 0.3f), 1f));
        ctx.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xCC000000);
        ctx.fill(x, y, x + w, y + h, 0xFF1A1A22);
        int cw = (int) (w * chipHp), fw = (int) (w * hp);
        if (cw > fw) ctx.fill(x + fw, y, x + cw, y + h, 0xCCFFFFFF);
        ctx.fill(x, y, x + fw, y + h, ClientUtil.argb(color, 1f));
        ctx.fill(x, y, x + fw, y + 2, ClientUtil.argb(ClientUtil.mix(color, 0xFFFFFF, 0.5f), 1f));
        String pct = Math.round(hp * 100) + "%";
        Text sub = best.trapped() ? Text.translatable("hud.cursedtech.domain_trapped", pct) : Text.translatable("hud.cursedtech.domain_barrier", pct);
        ctx.drawCenteredTextWithShadow(tr, sub, sw / 2, y + h + 3, best.trapped() ? 0xFFFF8080 : 0xFFCCCCDD);
    }
}
