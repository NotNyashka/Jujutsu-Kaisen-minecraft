package com.cursedtech.client.render;

import com.cursedtech.entity.JogoEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.entity.BipedEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.feature.EyesFeatureRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

public class JogoRenderer extends BipedEntityRenderer<JogoEntity, BipedEntityModel<JogoEntity>> {
    private static final Identifier TEX = Identifier.of("cursedtech", "textures/entity/jogo.png");
    private static final RenderLayer EYES = RenderLayer.getEyes(Identifier.of("cursedtech", "textures/entity/jogo_eyes.png"));

    public JogoRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new BipedEntityModel<>(ctx.getPart(EntityModelLayers.ZOMBIE)), 0.9f);
        this.addFeature(new EyesFeatureRenderer<>(this) {
            @Override
            public RenderLayer getEyesTexture() {
                return EYES;
            }
        });
    }

    @Override
    protected void scale(JogoEntity entity, MatrixStack matrices, float amount) {
        matrices.scale(1.5f, 1.5f, 1.5f);
    }

    @Override
    public Identifier getTexture(JogoEntity entity) {
        return TEX;
    }
}
