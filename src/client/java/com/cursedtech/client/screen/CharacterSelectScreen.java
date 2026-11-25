package com.cursedtech.client.screen;

import com.cursedtech.ability.Ability;
import com.cursedtech.ability.CharacterDef;
import com.cursedtech.ability.Characters;
import com.cursedtech.client.ClientUtil;
import com.cursedtech.net.SelectCharacterPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

import java.util.List;

public class CharacterSelectScreen extends Screen {
    private static final int CARD_W = 112, CARD_H = 182, GAP = 10;
    private final boolean forced;
    private final long opened = Util.getMeasuringTimeMs();
    private final List<CharacterDef> defs = Characters.ALL;
    private final float[] hover = new float[defs.size()];

    public CharacterSelectScreen(boolean forced) {
        super(Text.translatable("gui.cursedtech.select"));
        this.forced = forced;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return !forced;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fillGradient(0, 0, this.width, this.height, 0xF0050208, 0xF0140410);
        long now = Util.getMeasuringTimeMs();
        for (int i = 0; i < 40; i++) {
            int x = (int) ((i * 97 + now / (20 + i % 7)) % (this.width + 20)) - 10;
            int y = (int) ((i * 53) % this.height);
            int h = 20 + (i * 13) % 60;
            ctx.fillGradient(x, y, x + 1, y + h, 0x00000000, ClientUtil.argb(i % 2 == 0 ? 0x7A2CFF : 0xE0303A, 0.25f));
        }
    }

    private int cardsWidth() {
        return defs.size() * CARD_W + (defs.size() - 1) * GAP;
    }

    private float layoutScale() {
        return Math.min(1f, Math.min((this.width - 12f) / cardsWidth(), this.height / 254f));
    }

    private int cardX(int i) {
        return this.width / 2 - cardsWidth() / 2 + i * (CARD_W + GAP);
    }

    private int cardY() {
        return Math.max(40, this.height / 2 - CARD_H / 2 + 10);
    }

    private int cardAt(double mx, double my) {
        float scale = layoutScale();
        mx = this.width / 2f + (mx - this.width / 2f) / scale;
        my = this.height / 2f + (my - this.height / 2f) / scale;
        for (int i = 0; i < defs.size(); i++) {
            int x = cardX(i), y = cardY();
            if (mx >= x && mx < x + CARD_W && my >= y - 8 && my < y + CARD_H) return i;
        }
        return -1;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        long now = Util.getMeasuringTimeMs();
        long el = now - opened;

        float scale = layoutScale();
        ctx.getMatrices().push();
        ctx.getMatrices().translate(this.width / 2f, this.height / 2f, 0);
        ctx.getMatrices().scale(scale, scale, 1f);
        ctx.getMatrices().translate(-this.width / 2f, -this.height / 2f, 0);

        float ta = Math.min(1f, el / 400f);
        ctx.getMatrices().push();
        ctx.getMatrices().translate(this.width / 2f, cardY() - 30, 0);
        ctx.getMatrices().scale(2f, 2f, 1f);
        ctx.drawCenteredTextWithShadow(this.textRenderer, Text.translatable("gui.cursedtech.select"), 0, 0, ClientUtil.argb(0xFFFFFF, Math.max(0.05f, ta)));
        ctx.getMatrices().pop();
        ctx.drawCenteredTextWithShadow(this.textRenderer, Text.translatable("gui.cursedtech.select_hint"), this.width / 2, cardY() - 12, ClientUtil.argb(0xAAAACC, Math.max(0.05f, ta)));

        int hov = cardAt(mouseX, mouseY);
        for (int i = 0; i < defs.size(); i++) {
            CharacterDef d = defs.get(i);
            float t = Math.max(0f, Math.min(1f, (el - 120 - i * 90) / 380f));
            if (t <= 0) continue;
            float e = 1f - (1f - t) * (1f - t) * (1f - t);
            hover[i] += ((i == hov ? 1f : 0f) - hover[i]) * 0.25f;
            float hv = hover[i];
            int x = cardX(i);
            int y = (int) (cardY() + (1 - e) * 50 - hv * 8);
            int col = d.color();

            int glowA = (int) (hv * 4);
            for (int g = glowA; g > 0; g--) {
                ClientUtil.border(ctx, x - g, y - g, CARD_W + g * 2, CARD_H + g * 2, ClientUtil.argb(col, 0.12f * hv));
            }
            ctx.fillGradient(x, y, x + CARD_W, y + CARD_H, ClientUtil.argb(ClientUtil.mix(col, 0x000000, 0.75f), 0.92f * e), ClientUtil.argb(0x05050A, 0.95f * e));
            ClientUtil.border(ctx, x, y, CARD_W, CARD_H, ClientUtil.argb(col, (0.5f + 0.5f * hv) * e));
            ctx.fill(x + 1, y + 1, x + CARD_W - 1, y + 3, ClientUtil.argb(col, 0.9f * e));

            float bob = (float) Math.sin(now / 400.0 + i) * 2f * hv;
            float es = 60 + hv * 8;
            ClientUtil.tex(ctx, ClientUtil.emblem(d.id()), x + CARD_W / 2f - es / 2, y + 10 + bob - hv * 4, es, 128, e);

            int ty = y + 78;
            ctx.drawCenteredTextWithShadow(this.textRenderer, Text.translatable("character.cursedtech." + d.id()), x + CARD_W / 2, ty, ClientUtil.argb(ClientUtil.mix(col, 0xFFFFFF, 0.4f), e));
            ty += 11;
            List<OrderedText> title = this.textRenderer.wrapLines(Text.translatable("character.cursedtech." + d.id() + ".title"), CARD_W - 10);
            for (OrderedText line : title) {
                ctx.drawCenteredTextWithShadow(this.textRenderer, line, x + CARD_W / 2, ty, ClientUtil.argb(0x9A9AB0, e));
                ty += 9;
            }
            ty += 4;
            ctx.fill(x + 10, ty, x + CARD_W - 10, ty + 1, ClientUtil.argb(col, 0.5f * e));
            ty += 5;
            ctx.getMatrices().push();
            ctx.getMatrices().translate(x + 8, ty, 0);
            ctx.getMatrices().scale(0.8f, 0.8f, 1f);
            int ly = 0;
            for (Ability a : d.abilities()) {
                String label = "• " + Text.translatable("ability.cursedtech." + a.id()).getString();
                int available = (int) ((CARD_W - 16) / 0.8f);
                if (this.textRenderer.getWidth(label) > available) {
                    label = this.textRenderer.trimToWidth(label, available - this.textRenderer.getWidth("…")) + "…";
                }
                ctx.drawText(this.textRenderer, label, 0, ly, ClientUtil.argb(0xDDDDEE, e), false);
                ly += 11;
            }
            ctx.getMatrices().pop();
        }
        ctx.getMatrices().pop();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int i = cardAt(mouseX, mouseY);
        if (button == 0 && i >= 0 && Util.getMeasuringTimeMs() - opened > 300) {
            ClientPlayNetworking.send(new SelectCharacterPayload(defs.get(i).id()));
            close();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
