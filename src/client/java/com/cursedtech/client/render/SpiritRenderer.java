package com.cursedtech.client.render;

import com.cursedtech.CursedTech;
import com.cursedtech.entity.CursedSpiritEntity;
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

/** Hunched many-eyed cursed spirit with long arms and a hinged jaw. */
public class SpiritRenderer extends MobEntityRenderer<CursedSpiritEntity, SpiritModel> {
    private static final Identifier TEXTURE = CursedTech.id("textures/entity/cursed_spirit.png");
    private static final Identifier GLOW = CursedTech.id("textures/entity/cursed_spirit_glow.png");
    private static final float SCALE = 1.34f;

    public SpiritRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new SpiritModel(ctx.getPart(SpiritModel.LAYER)), 0.55f);
        addFeature(new Glow(this));
    }

    @Override
    protected void scale(CursedSpiritEntity e, MatrixStack matrices, float amount) {
        matrices.scale(SCALE, SCALE, SCALE);
    }

    @Override
    public Identifier getTexture(CursedSpiritEntity e) {
        return TEXTURE;
    }

    private static final class Glow extends FeatureRenderer<CursedSpiritEntity, SpiritModel> {
        Glow(FeatureRendererContext<CursedSpiritEntity, SpiritModel> ctx) {
            super(ctx);
        }

        @Override
        public void render(MatrixStack matrices, VertexConsumerProvider vcp, int light, CursedSpiritEntity e, float limbAngle,
                           float limbDistance, float tickDelta, float animationProgress, float headYaw, float headPitch) {
            if (e.isInvisible()) return;
            float pulse = 0.6f + 0.4f * (0.5f + 0.5f * MathHelper.sin(animationProgress * 0.3f));
            int k = Math.min(255, (int) (255 * pulse));
            int argb = 0xFF000000 | (k << 16) | (k << 8) | k;
            VertexConsumer vc = vcp.getBuffer(RenderLayer.getEyes(GLOW));
            getContextModel().render(matrices, vc, LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV, argb);
        }
    }
}
