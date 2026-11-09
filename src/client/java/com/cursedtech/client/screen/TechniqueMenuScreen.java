package com.cursedtech.client.screen;

import com.cursedtech.ability.Ability;
import com.cursedtech.ability.CharacterDef;
import com.cursedtech.client.ClientState;
import com.cursedtech.client.ClientUtil;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

import java.util.List;

public class TechniqueMenuScreen extends Screen {
    private static final int W = 320, ROW = 38;
    private final long opened = Util.getMeasuringTimeMs();

    public TechniqueMenuScreen() {
        super(Text.translatable("gui.cursedtech.menu"));
    }

    private int panelH() {
        CharacterDef d = ClientState.def();
        int n = d == null ? 0 : d.abilities().size();
        return 50 + n * ROW + 30;
    }

    private int px() { return this.width / 2 - W / 2; }

    private int py() { return Math.max(6, this.height / 2 - panelH() / 2); }

    @Override
    protected void init() {
        this.addDrawableChild(ButtonWidget.builder(Text.translatable("gui.cursedtech.change"),
                b -> this.client.setScreen(new CharacterSelectScreen(false)))
            .dimensions(this.width / 2 - 80, py() + panelH() - 26, 160, 20).build());
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fillGradient(0, 0, this.width, this.height, 0xB0000000, 0xD0050010);
        CharacterDef d = ClientState.def();
        int col = d == null ? 0x8888AA : d.color();
        int x = px(), y = py(), h = panelH();
        ctx.fillGradient(x, y, x + W, y + h, ClientUtil.argb(ClientUtil.mix(col, 0x000000, 0.8f), 0.95f), 0xF205050A);
        ClientUtil.border(ctx, x, y, W, h, ClientUtil.argb(col, 0.8f));
        ctx.fill(x + 1, y + 1, x + W - 1, y + 3, ClientUtil.argb(col, 1f));
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        CharacterDef d = ClientState.def();
        if (d == null) {
            close();
            return;
        }
        long el = Util.getMeasuringTimeMs() - opened;
        int x = px(), y = py();
        ClientUtil.tex(ctx, ClientUtil.emblem(d.id()), x + 10, y + 8, 34, 128, 1f);
        ctx.drawText(this.textRenderer, Text.translatable("character.cursedtech." + d.id()), x + 52, y + 12, 0xFF000000 | ClientUtil.mix(d.color(), 0xFFFFFF, 0.4f), true);
        ctx.drawText(this.textRenderer, Text.translatable("character.cursedtech." + d.id() + ".title"), x + 52, y + 26, 0xFF9A9AB0, true);

        List<Ability> list = d.abilities();
        for (int i = 0; i < list.size(); i++) {
            Ability a = list.get(i);
            float t = Math.max(0f, Math.min(1f, (el - i * 60) / 250f));
            int rx = x + 10 + (int) ((1 - t) * 30);
            int ry = y + 50 + i * ROW;
            boolean h = mouseX >= x && mouseX < x + W && mouseY >= ry && mouseY < ry + ROW - 2;
            ctx.fill(rx, ry, x + W - 10, ry + ROW - 4, ClientUtil.argb(h ? d.color() : 0x15151F, (h ? 0.35f : 0.7f) * t));
            ClientUtil.tex(ctx, ClientUtil.abilityIcon(a.id()), rx + 3, ry + 1, 32, 32, t);
            ctx.drawText(this.textRenderer, Text.translatable("ability.cursedtech." + a.id()), rx + 40, ry + 3, ClientUtil.argb(0xFFFFFF, t), true);
            String info = Text.translatable("gui.cursedtech.cost", a.cost()).getString() + "   " + Text.translatable("gui.cursedtech.cooldown", String.format("%.1f", a.cooldown() / 20f)).getString();
            int cd = ClientState.cooldown(i);
            ctx.drawText(this.textRenderer, info, x + W - 14 - this.textRenderer.getWidth(info), ry + 3, ClientUtil.argb(cd > 0 ? 0xFF6060 : 0x9FD8FF, t), true);
            List<OrderedText> desc = this.textRenderer.wrapLines(Text.translatable("ability.cursedtech." + a.id() + ".desc"), (int) ((W - 64) / 0.8f));
            ctx.getMatrices().push();
            ctx.getMatrices().translate(rx + 40, ry + 15, 0);
            ctx.getMatrices().scale(0.8f, 0.8f, 1f);
            for (int l = 0; l < Math.min(2, desc.size()); l++) {
                ctx.drawText(this.textRenderer, desc.get(l), 0, l * 10, ClientUtil.argb(0xB8B8CC, t), false);
            }
            ctx.getMatrices().pop();
        }
    }
}
