package com.cursedtech.client.render;

import com.cursedtech.CursedTech;
import com.cursedtech.entity.DivineDogEntity;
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

/** Divine Dogs with per-kind skins and glowing shikigami markings. */
public class DivineDogRenderer extends MobEntityRenderer<DivineDogEntity, DivineDogModel> {
    private static final String[] KINDS = {"white", "black", "totality"};
    private static final Identifier[] TEXTURES = new Identifier[3];
    private static final Identifier[] GLOW = new Identifier[3];

    static {
        for (int i = 0; i < 3; i++) {
            TEXTURES[i] = CursedTech.id("textures/entity/divine_dog_" + KINDS[i] + ".png");
            GLOW[i] = CursedTech.id("textures/entity/divine_dog_" + KINDS[i] + "_glow.png");
        }
    }

    public DivineDogRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new DivineDogModel(ctx.getPart(DivineDogModel.LAYER)), 0.7f);
        addFeature(new GlowFeature(this));
    }

    private static int kind(DivineDogEntity e) {
        return MathHelper.clamp(e.getKind(), 0, 2);
    }

    @Override
    public Identifier getTexture(DivineDogEntity e) {
        return TEXTURES[kind(e)];
    }

    private static final class GlowFeature extends FeatureRenderer<DivineDogEntity, DivineDogModel> {
        GlowFeature(FeatureRendererContext<DivineDogEntity, DivineDogModel> ctx) {
            super(ctx);
        }

        @Override
        public void render(MatrixStack matrices, VertexConsumerProvider vcp, int light, DivineDogEntity e, float limbAngle,
                           float limbDistance, float tickDelta, float animationProgress, float headYaw, float headPitch) {
            if (e.isInvisible()) return;
            VertexConsumer vc = vcp.getBuffer(RenderLayer.getEyes(GLOW[kind(e)]));
            getContextModel().render(matrices, vc, LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV);
        }
    }
}
