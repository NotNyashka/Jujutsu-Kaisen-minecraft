package com.cursedtech.client.screen;

import com.cursedtech.ability.Ability;
import com.cursedtech.ability.CharacterDef;
import com.cursedtech.client.ClientState;
import com.cursedtech.client.ClientUtil;
import com.cursedtech.client.CursedTechClient;
import com.cursedtech.net.CastPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;

import java.util.List;

public class RadialMenuScreen extends Screen {
    private final long opened = Util.getMeasuringTimeMs();
    private int hovered = -1;

    public RadialMenuScreen() {
        super(Text.translatable("gui.cursedtech.radial"));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        float a = Math.min(1f, (Util.getMeasuringTimeMs() - opened) / 200f);
        ctx.fillGradient(0, 0, this.width, this.height, ClientUtil.argb(0x000000, 0.35f * a), ClientUtil.argb(0x05000A, 0.65f * a));
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        CharacterDef def = ClientState.def();
        if (def == null) {
            close();
            return;
        }
        List<Ability> list = def.abilities();
        int n = list.size();
        float cx = this.width / 2f, cy = this.height / 2f;
        long now = Util.getMeasuringTimeMs();
        float raw = Math.min(1f, (now - opened) / 220f);
        float anim = 1f - (1f - raw) * (1f - raw) * (1f - raw);
        float r0 = 44f * anim, r1 = 108f * anim;
        double step = Math.PI * 2 / n;
        double spin = (1 - anim) * -1.2;

        double dx = mouseX - cx, dy = mouseY - cy;
        hovered = -1;
        if (dx * dx + dy * dy > 30 * 30) {
            double ang = Math.atan2(dy, dx) + Math.PI / 2 + step / 2;
            ang = ((ang % (Math.PI * 2)) + Math.PI * 2) % (Math.PI * 2);
            hovered = MathHelper.clamp((int) (ang / step), 0, n - 1);
        }

        float pulse = 0.5f + 0.5f * (float) Math.sin(now / 180.0);
        for (int i = 0; i < n; i++) {
            double mid = -Math.PI / 2 + i * step + spin;
            double a0 = mid - step / 2 + 0.035, a1 = mid + step / 2 - 0.035;
            boolean h = i == hovered;
            boolean cd = ClientState.cooldown(i) > 0 || ClientState.lock > 0;
            float outer = h ? r1 + 10 : r1;
            int inner = h ? ClientUtil.argb(def.color(), 0.55f) : ClientUtil.argb(0x0C0C14, 0.75f);
            int out = h ? ClientUtil.argb(ClientUtil.mix(def.color(), 0xFFFFFF, 0.3f), 0.85f)
                : (cd ? ClientUtil.argb(0x3A0A10, 0.8f) : ClientUtil.argb(0x1C1C2A, 0.85f));
            ClientUtil.arc(ctx, cx, cy, r0, outer, a0, a1, inner, out);
            ClientUtil.arc(ctx, cx, cy, outer, outer + (h ? 3 : 1.5f), a0, a1,
                ClientUtil.argb(def.color(), h ? 0.6f + 0.4f * pulse : 0.5f), ClientUtil.argb(def.color(), h ? 1f : 0.5f));
        }
        ClientUtil.arc(ctx, cx, cy, r0 - 3, r0 - 1, 0, Math.PI * 2, ClientUtil.argb(def.color(), 0.4f + 0.4f * pulse), ClientUtil.argb(def.color(), 0.8f));
        ClientUtil.arc(ctx, cx, cy, 0, r0 - 3, 0, Math.PI * 2, ClientUtil.argb(0x05050A, 0.85f), ClientUtil.argb(0x101020, 0.85f));
        ctx.draw();

        for (int i = 0; i < n; i++) {
            Ability ab = list.get(i);
            double mid = -Math.PI / 2 + i * step + spin;
            boolean h = i == hovered;
            float rr = (r0 + (h ? r1 + 10 : r1)) / 2f;
            float size = (h ? 30 : 24) * anim;
            float ix = cx + (float) Math.cos(mid) * rr - size / 2;
            float iy = cy + (float) Math.sin(mid) * rr - size / 2;
            int cdt = ClientState.cooldown(i);
            ClientUtil.tex(ctx, ClientUtil.abilityIcon(ab.id()), ix, iy, size, 32, cdt > 0 ? 0.45f : anim);
            if (cdt > 0) {
                String s = String.format("%.1f", cdt / 20f);
                ctx.getMatrices().push();
                ctx.getMatrices().translate(0, 0, 300);
                ctx.drawCenteredTextWithShadow(this.textRenderer, s, (int) (ix + size / 2), (int) (iy + size / 2 - 4), 0xFFFF6060);
                ctx.getMatrices().pop();
            }
        }

        ctx.getMatrices().push();
        ctx.getMatrices().translate(0, 0, 300);
        if (hovered >= 0) {
            Ability ab = list.get(hovered);
            ctx.drawCenteredTextWithShadow(this.textRenderer, Text.translatable("ability.cursedtech." + ab.id()), (int) cx, (int) cy - 22, 0xFF000000 | def.color());
            boolean enough = ClientState.energy >= ab.cost();
            ctx.drawCenteredTextWithShadow(this.textRenderer, Text.translatable("gui.cursedtech.cost", ab.cost()), (int) cx, (int) cy - 10, enough ? 0xFF9FD8FF : 0xFFFF5050);
            List<OrderedText> lines = this.textRenderer.wrapLines(Text.translatable("ability.cursedtech." + ab.id() + ".desc"), 200);
            int ly = (int) (cy + r1 + 18);
            for (OrderedText line : lines) {
                ctx.drawCenteredTextWithShadow(this.textRenderer, line, (int) cx, ly, 0xFFDDDDEE);
                ly += 10;
            }
        } else {
            ctx.drawCenteredTextWithShadow(this.textRenderer, Text.translatable("character.cursedtech." + def.id()), (int) cx, (int) cy - 8, 0xFF000000 | def.color());
            ctx.drawCenteredTextWithShadow(this.textRenderer, (int) ClientState.energy + "/" + ClientState.maxEnergy, (int) cx, (int) cy + 4, 0xFFAAAACC);
        }
        ctx.getMatrices().pop();
    }

    private void cast(int i) {
        ClientPlayNetworking.send(new CastPayload(i));
        close();
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        if (CursedTechClient.RADIAL.matchesKey(keyCode, scanCode)) {
            if (hovered >= 0) cast(hovered);
            else if (Util.getMeasuringTimeMs() - opened > 250) close();
            return true;
        }
        return super.keyReleased(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && hovered >= 0) {
            cast(hovered);
            return true;
        }
        if (button == 1) {
            close();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
