package com.cursedtech.client.render;

import com.cursedtech.CursedTech;
import com.cursedtech.entity.JogoEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** GeckoLib renderer: animated model + pulsing emissive layer. */
public class JogoRenderer extends GeoEntityRenderer<JogoEntity> {
    public JogoRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new DefaultedEntityGeoModel<>(CursedTech.id("jogo"), true));
        withScale(1.55f);
        addRenderLayer(new PulsingGlowLayer<>(this, 0.2f, 0.7f));
        this.shadowRadius = 0.9f;
    }

    @Override
    protected float getDeathMaxRotation(JogoEntity entity) {
        return 0f;
    }
}
