package com.cursedtech.client.render;

import com.cursedtech.client.ClientUtil;
import com.cursedtech.client.fx.FxDraw;
import com.cursedtech.entity.TechniqueProjectileEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

public class TechniqueProjectileRenderer extends EntityRenderer<TechniqueProjectileEntity> {
    private static final Identifier TEX = Identifier.of("minecraft", "textures/block/white_concrete.png");

    public TechniqueProjectileRenderer(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public void render(TechniqueProjectileEntity e, float yaw, float tickDelta, MatrixStack ms, VertexConsumerProvider vcp, int light) {
        Matrix4f m = ms.peek().getPositionMatrix();
        float t = e.age + tickDelta;
        float s = e.getFxScale();
        Vec3d c = Vec3d.ZERO;
        Vec3d vel = e.getVelocity();
        if (vel.lengthSquared() < 1.0E-6) vel = new Vec3d(0, 0, 1);
        double pulse = 1 + 0.1 * Math.sin(t * 0.9);
        switch (e.getKind()) {
            case TechniqueProjectileEntity.RED -> {
                orb(vcp, m, c, s * pulse, 0xFF2A3A, 0xFFD0D0);
                FxDraw.beam(vcp.getBuffer(RenderLayer.getLightning()), m, c, vel.multiply(-1), 3.5 * s, 0.5 * s, 0.02, ClientUtil.argb(0xFF2A3A, 0.5f), ClientUtil.argb(0xFF2A3A, 0f));
            }
            case TechniqueProjectileEntity.PURPLE -> {
                FxDraw.sphere(vcp.getBuffer(RenderLayer.getDebugQuads()), m, c, s * 0.55, ClientUtil.argb(0x10001A, 0.9f), 8, 14, -Math.PI / 2, false);
                orb(vcp, m, c, s * pulse, 0xA040FF, 0xF0D8FF);
                var vc = vcp.getBuffer(RenderLayer.getLightning());
                for (int i = 0; i < 3; i++) {
                    Vec3d axis = new Vec3d(Math.cos(t * 0.2 + i * 2.1), Math.sin(t * 0.13 + i), Math.sin(t * 0.2 + i * 2.1)).normalize();
                    FxDraw.slash(vc, m, c, axis, s * 1.6, s * 0.3, t * 0.4 + i, 1.0, ClientUtil.argb(0xA040FF, 0f), ClientUtil.argb(0xE0B0FF, 0.6f));
                }
                FxDraw.beam(vc, m, c, vel.multiply(-1), 6 * s, s, 0.05, ClientUtil.argb(0xA040FF, 0.35f), ClientUtil.argb(0xA040FF, 0f));
            }
            case TechniqueProjectileEntity.SLASH -> slash(vcp, m, vel, s, 0xE0303A, t);
            case TechniqueProjectileEntity.KATANA -> slash(vcp, m, vel, s, 0xCFE8FF, t);
            case TechniqueProjectileEntity.FIRE_ARROW -> {
                var vc = vcp.getBuffer(RenderLayer.getLightning());
                FxDraw.beam(vc, m, c.add(vel.normalize().multiply(1.2 * s)), vel.multiply(-1), 4.5 * s, 0.35 * s, 0.02, ClientUtil.argb(0xFFF0A0, 0.95f), ClientUtil.argb(0xFF5A00, 0.1f));
                FxDraw.beam(vc, m, c.add(vel.normalize().multiply(1.2 * s)), vel.multiply(-1), 5.5 * s, 0.9 * s, 0.1, ClientUtil.argb(0xFF7A1A, 0.5f), ClientUtil.argb(0xFF2A00, 0f));
                orb(vcp, m, c, 0.6 * s * pulse, 0xFF7A1A, 0xFFF0C0);
            }
            case TechniqueProjectileEntity.FIRE -> orb(vcp, m, c, 0.5 * s * pulse, 0xFF7A1A, 0xFFE080);
            default -> orb(vcp, m, c, 0.4, 0xFFFFFF, 0xFFFFFF);
        }
        super.render(e, yaw, tickDelta, ms, vcp, light);
    }

    private static void orb(VertexConsumerProvider vcp, Matrix4f m, Vec3d c, double r, int color, int core) {
        var vc = vcp.getBuffer(RenderLayer.getLightning());
        FxDraw.sphere(vc, m, c, r * 0.45, ClientUtil.argb(core, 0.95f), 8, 12, -Math.PI / 2, true);
        FxDraw.sphere(vc, m, c, r, ClientUtil.argb(color, 0.5f), 10, 16, -Math.PI / 2, true);
        FxDraw.sphere(vc, m, c, r * 1.6, ClientUtil.argb(color, 0.15f), 10, 16, -Math.PI / 2, true);
    }

    private static void slash(VertexConsumerProvider vcp, Matrix4f m, Vec3d vel, float s, int color, float t) {
        int white = ClientUtil.mix(color, 0xFFFFFF, 0.7f);
        FxDraw.slash(vcp.getBuffer(RenderLayer.getLightning()), m, Vec3d.ZERO, vel, s, s * 0.3, Math.PI / 2 + 0.3, 1.0,
            ClientUtil.argb(white, 0.95f), ClientUtil.argb(color, 0.15f));
        FxDraw.slash(vcp.getBuffer(RenderLayer.getLightning()), m, vel.normalize().multiply(-0.4), vel, s * 0.9, s * 0.2, Math.PI / 2 + 0.3, 1.0,
            ClientUtil.argb(color, 0.4f), ClientUtil.argb(color, 0f));
    }

    @Override
    public Identifier getTexture(TechniqueProjectileEntity entity) {
        return TEX;
    }
}
