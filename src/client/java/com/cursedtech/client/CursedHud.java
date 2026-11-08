package com.cursedtech.client;

import com.cursedtech.ability.Ability;
import com.cursedtech.ability.CharacterDef;
import com.cursedtech.client.fx.FxManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;

public final class CursedHud {
    private CursedHud() {}

    public static void render(DrawContext ctx, RenderTickCounter counter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        int sw = ctx.getScaledWindowWidth();
        int sh = ctx.getScaledWindowHeight();
        if (FxManager.flashAlpha > 0.01f) ctx.fill(0, 0, sw, sh, ClientUtil.argb(FxManager.flashColor, FxManager.flashAlpha));
        if (mc.options.hudHidden) return;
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
}
