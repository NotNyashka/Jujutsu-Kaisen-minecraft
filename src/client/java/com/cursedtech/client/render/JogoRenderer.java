package com.cursedtech.client.render;

import com.cursedtech.CursedTech;
import com.cursedtech.entity.JogoEntity;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

/** Jogo - volcano-headed disaster spirit with a lava crater, single eye and white robe. */
public class JogoRenderer extends MobEntityRenderer<JogoEntity, JogoModel> {
    private static final Identifier TEXTURE = CursedTech.id("textures/entity/jogo.png");
    private static final Identifier GLOW = CursedTech.id("textures/entity/jogo_glow.png");
    private static final float SCALE = 1.55f;

    public JogoRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new JogoModel(ctx.getPart(JogoModel.LAYER)), 0.9f);
        addFeature(new Glow(this));
    }

    @Override
    protected void scale(JogoEntity e, MatrixStack matrices, float amount) {
        matrices.scale(SCALE, SCALE, SCALE);
    }

    @Override
    public Identifier getTexture(JogoEntity e) {
        return TEXTURE;
    }

    private static final class Glow extends FeatureRenderer<JogoEntity, JogoModel> {
        Glow(FeatureRendererContext<JogoEntity, JogoModel> ctx) {
            super(ctx);
        }

        @Override
        public void render(MatrixStack matrices, VertexConsumerProvider vcp, int light, JogoEntity e, float limbAngle,
                           float limbDistance, float tickDelta, float animationProgress, float headYaw, float headPitch) {
            if (e.isInvisible()) return;
            float pulse = 0.7f + 0.3f * (0.5f + 0.5f * MathHelper.sin(animationProgress * 0.2f));
            int k = Math.min(255, (int) (255 * pulse));
            int argb = 0xFF000000 | (k << 16) | (k << 8) | k;
            VertexConsumer vc = vcp.getBuffer(RenderLayer.getEyes(GLOW));
            getContextModel().render(matrices, vc, LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV, argb);
        }
    }
}
