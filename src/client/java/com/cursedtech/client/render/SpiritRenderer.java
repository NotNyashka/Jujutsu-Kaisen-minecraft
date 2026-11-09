package com.cursedtech.client.render;

import com.cursedtech.entity.CursedSpiritEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.entity.BipedEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.feature.EyesFeatureRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.util.Identifier;

public class SpiritRenderer extends BipedEntityRenderer<CursedSpiritEntity, BipedEntityModel<CursedSpiritEntity>> {
    private static final Identifier TEX = Identifier.of("cursedtech", "textures/entity/cursed_spirit.png");
    private static final RenderLayer EYES = RenderLayer.getEyes(Identifier.of("cursedtech", "textures/entity/cursed_spirit_eyes.png"));

    public SpiritRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new BipedEntityModel<>(ctx.getPart(EntityModelLayers.ZOMBIE)), 0.5f);
        this.addFeature(new EyesFeatureRenderer<>(this) {
            @Override
            public RenderLayer getEyesTexture() {
                return EYES;
            }
        });
    }

    @Override
    public Identifier getTexture(CursedSpiritEntity entity) {
        return TEX;
    }
}
