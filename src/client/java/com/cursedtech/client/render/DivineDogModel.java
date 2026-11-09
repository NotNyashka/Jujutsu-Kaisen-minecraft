package com.cursedtech.client.render;

import com.cursedtech.CursedTech;
import com.cursedtech.entity.DivineDogEntity;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;

/** Lean shikigami wolf: long muzzle, shaggy ruff (mane for Totality), dorsal crest, animated jaw and tail. */
public class DivineDogModel extends EntityModel<DivineDogEntity> {
    public static final EntityModelLayer LAYER = new EntityModelLayer(CursedTech.id("divine_dog"), "main");

    private final ModelPart root;
    private final ModelPart body;
    private final ModelPart ruff;
    private final ModelPart mane;
    private final ModelPart head;
    private final ModelPart jaw;
    private final ModelPart tail;
    private final ModelPart legFL;
    private final ModelPart legFR;
    private final ModelPart legBL;
    private final ModelPart legBR;

    public DivineDogModel(ModelPart root) {
        super(RenderLayer::getEntityCutoutNoCull);
        this.root = root;
        this.body = root.getChild("body");
        this.ruff = root.getChild("ruff");
        this.mane = root.getChild("mane");
        this.head = root.getChild("head");
        this.jaw = head.getChild("jaw");
        this.tail = root.getChild("tail");
        this.legFL = root.getChild("leg_fl");
        this.legFR = root.getChild("leg_fr");
        this.legBL = root.getChild("leg_bl");
        this.legBR = root.getChild("leg_br");
    }

    public static TexturedModelData getTexturedModelData() {
        ModelData data = new ModelData();
        ModelPartData r = data.getRoot();
        r.addChild("body", ModelPartBuilder.create().uv(0, 0).cuboid(-4f, -4f, -8f, 8f, 8f, 16f), ModelTransform.pivot(0f, 12f, 0f));
        r.addChild("ruff", ModelPartBuilder.create().uv(48, 0).cuboid(-5f, -5f, -3f, 10f, 10f, 6f), ModelTransform.pivot(0f, 11f, -6f));
        r.addChild("mane", ModelPartBuilder.create().uv(48, 40).cuboid(-6f, -6f, -4f, 12f, 12f, 8f), ModelTransform.pivot(0f, 10.5f, -5.5f));
        r.addChild("crest", ModelPartBuilder.create().uv(40, 24).cuboid(-1f, -3f, -6f, 2f, 3f, 12f), ModelTransform.pivot(0f, 8f, 0f));
        ModelPartData head = r.addChild("head", ModelPartBuilder.create()
                .uv(80, 0).cuboid(-3.5f, -4f, -6f, 7f, 7f, 6f)
                .uv(106, 0).cuboid(-2f, -0.5f, -10f, 4f, 3f, 4f)
                .uv(80, 13).cuboid(-3.5f, -7f, -3f, 2f, 3f, 1f)
                .uv(86, 13).cuboid(1.5f, -7f, -3f, 2f, 3f, 1f),
            ModelTransform.pivot(0f, 9.5f, -8.5f));
        head.addChild("jaw", ModelPartBuilder.create().uv(106, 7).cuboid(-2f, 0f, -4f, 4f, 1f, 4f), ModelTransform.pivot(0f, 2.5f, -6f));
        r.addChild("tail", ModelPartBuilder.create().uv(12, 24).cuboid(-2f, 0f, -2f, 4f, 10f, 4f), ModelTransform.pivot(0f, 9f, 8f));
        ModelPartBuilder leg = ModelPartBuilder.create().uv(0, 24).cuboid(-1.5f, 0f, -1.5f, 3f, 8f, 3f);
        ModelPartBuilder hind = ModelPartBuilder.create().uv(0, 24).cuboid(-1.5f, 0f, -1.5f, 3f, 8f, 3f)
            .uv(0, 44).cuboid(-2f, -2f, -2f, 4f, 5f, 4f);
        r.addChild("leg_fl", leg, ModelTransform.pivot(-2.5f, 16f, -5.5f));
        r.addChild("leg_fr", leg, ModelTransform.pivot(2.5f, 16f, -5.5f));
        r.addChild("leg_bl", hind, ModelTransform.pivot(-2.5f, 16f, 6f));
        r.addChild("leg_br", hind, ModelTransform.pivot(2.5f, 16f, 6f));
        return TexturedModelData.of(data, 128, 64);
    }

    @Override
    public void setAngles(DivineDogEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
        head.yaw = headYaw * ((float) Math.PI / 180f);
        head.pitch = headPitch * ((float) Math.PI / 180f);
        float swing = MathHelper.cos(limbAngle * 0.6662f) * 1.3f * limbDistance;
        legFL.pitch = swing;
        legBR.pitch = swing;
        legFR.pitch = -swing;
        legBL.pitch = -swing;
        boolean attacking = e.isAttacking();
        jaw.pitch = attacking ? 0.2f + 0.45f * Math.abs(MathHelper.sin(age * 0.45f)) : 0.06f + 0.04f * MathHelper.sin(age * 0.1f);
        tail.pitch = 1.3f + (attacking ? 0.3f : 0f) + 0.06f * MathHelper.sin(age * 0.12f);
        tail.yaw = MathHelper.sin(age * (attacking ? 0.7f : 0.22f)) * (attacking ? 0.3f : 0.14f);
        boolean totality = e.getKind() == DivineDogEntity.TOTALITY;
        ruff.visible = !totality;
        mane.visible = totality;
        float breathe = 1f + 0.025f * MathHelper.sin(age * 0.09f);
        body.yScale = breathe;
        ruff.yScale = breathe;
        mane.yScale = breathe;
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumer vertices, int light, int overlay, int color) {
        root.render(matrices, vertices, light, overlay, color);
    }
}
