package com.cursedtech.client.fx;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;

/**
 * Render layers for procedural effects, built from vanilla shader programs only (no custom shaders).
 * Neither layer writes depth, so overlapping translucent shells never cut holes into each other.
 */
public final class FxLayers extends RenderLayer {
    /** Additive glow (lightning program). */
    public static final RenderLayer GLOW = RenderLayer.of("cursedtech_glow", VertexFormats.POSITION_COLOR,
        VertexFormat.DrawMode.QUADS, 1536, false, true,
        RenderLayer.MultiPhaseParameters.builder()
            .program(LIGHTNING_PROGRAM)
            .writeMaskState(COLOR_MASK)
            .transparency(LIGHTNING_TRANSPARENCY)
            .target(WEATHER_TARGET)
            .build(false));

    /** Alpha-blended darkness for domain interiors, ink and black flash. */
    public static final RenderLayer SHADE = RenderLayer.of("cursedtech_shade", VertexFormats.POSITION_COLOR,
        VertexFormat.DrawMode.QUADS, 1536, false, true,
        RenderLayer.MultiPhaseParameters.builder()
            .program(COLOR_PROGRAM)
            .writeMaskState(COLOR_MASK)
            .transparency(TRANSLUCENT_TRANSPARENCY)
            .cull(DISABLE_CULLING)
            .build(false));

    private FxLayers(String name, VertexFormat format, VertexFormat.DrawMode mode, int size, boolean crumbling, boolean translucent,
                     Runnable begin, Runnable end) {
        super(name, format, mode, size, crumbling, translucent, begin, end);
    }
}
