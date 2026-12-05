package com.dragonform.client;

import com.dragonform.DragonFormMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Рога, крылья и хвост дракона. Все части — прямоугольники, окрашиваемые в цвета игрока.
 * Координаты заданы относительно головы (рога) или туловища (крылья, хвост).
 */
public final class DragonFeatures {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(DragonFormMod.id("features"), "main");
    public static final ResourceLocation TEXTURE = DragonFormMod.id("textures/entity/scales.png");

    // Индекс = стиль (0 = нет).
    private static final String[][] HORNS = {{}, {"horn1_l", "horn1_r"}, {"horn2_l", "horn2_r"}};
    private static final String[][] WING_BONES = {{}, {"w1_bl", "w1_br"}, {"w2_bl", "w2_br"}};
    private static final String[][] WING_MEMBRANES = {{}, {"w1_ml", "w1_mr"}, {"w2_ml", "w2_mr"}};
    private static final String[][] TAIL = {{}, {"tail1"}, {"tail2a"}};

    private final ModelPart root;

    public DragonFeatures(ModelPart root) {
        this.root = root;
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition r = mesh.getRoot();

        // ---- рога (ось — верхушка головы)
        r.addOrReplaceChild("horn1_l", CubeListBuilder.create().texOffs(0, 0).addBox(-1f, -4f, -1f, 2f, 4f, 2f),
                PartPose.offsetAndRotation(2.5f, -8f, -1f, -0.35f, 0f, 0.2f));
        r.addOrReplaceChild("horn1_r", CubeListBuilder.create().texOffs(0, 0).addBox(-1f, -4f, -1f, 2f, 4f, 2f),
                PartPose.offsetAndRotation(-2.5f, -8f, -1f, -0.35f, 0f, -0.2f));

        for (int side : new int[]{1, -1}) {
            PartDefinition horn = r.addOrReplaceChild(side > 0 ? "horn2_l" : "horn2_r",
                    CubeListBuilder.create().texOffs(0, 0).addBox(-1.2f, -8f, -1.2f, 2.4f, 8f, 2.4f),
                    PartPose.offsetAndRotation(2.8f * side, -7.5f, -0.5f, -1.0f, 0f, 0.25f * side));
            horn.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(0, 0).addBox(-0.8f, -5f, -0.8f, 1.6f, 5f, 1.6f),
                    PartPose.offsetAndRotation(0f, -8f, 0f, -0.5f, 0f, 0f));
        }

        // ---- крылья (ось — верх спины)
        wing(r, "w1_b", "w1_m", 10f, 2f, 9f, 7f);
        wing(r, "w2_b", "w2_m", 22f, 2.4f, 21f, 16f);

        // ---- хвост (ось — низ спины)
        r.addOrReplaceChild("tail1", CubeListBuilder.create().texOffs(0, 0).addBox(-1.5f, -1.5f, 0f, 3f, 3f, 10f),
                PartPose.offsetAndRotation(0f, 10f, 2f, -0.35f, 0f, 0f));

        PartDefinition a = r.addOrReplaceChild("tail2a", CubeListBuilder.create().texOffs(0, 0).addBox(-2f, -2f, 0f, 4f, 4f, 8f),
                PartPose.offsetAndRotation(0f, 10f, 1.5f, -0.25f, 0f, 0f));
        PartDefinition b = a.addOrReplaceChild("tail2b", CubeListBuilder.create().texOffs(0, 0).addBox(-1.5f, -1.5f, 0f, 3f, 3f, 8f),
                PartPose.offsetAndRotation(0f, 0f, 8f, 0.1f, 0f, 0f));
        PartDefinition c = b.addOrReplaceChild("tail2c", CubeListBuilder.create().texOffs(0, 0).addBox(-1f, -1f, 0f, 2f, 2f, 8f),
                PartPose.offset(0f, 0f, 8f));
        c.addOrReplaceChild("tail2tip", CubeListBuilder.create().texOffs(0, 0).addBox(-2.5f, -0.5f, 0f, 5f, 1f, 4f),
                PartPose.offset(0f, 0f, 8f));

        return LayerDefinition.create(mesh, 64, 64);
    }

    /** Пара крыльев: кость (с цветом основного) и перепонка (с дополнительным). */
    private static void wing(PartDefinition r, String bone, String membrane, float length, float thickness,
                             float membraneLength, float membraneHeight) {
        float h = thickness / 2f;
        r.addOrReplaceChild(bone + "l", CubeListBuilder.create().texOffs(0, 0).addBox(0f, -h, -h, length, thickness, thickness),
                PartPose.offset(3f, 2f, 2f));
        r.addOrReplaceChild(bone + "r", CubeListBuilder.create().texOffs(0, 0).addBox(-length, -h, -h, length, thickness, thickness),
                PartPose.offset(-3f, 2f, 2f));
        r.addOrReplaceChild(membrane + "l", CubeListBuilder.create().texOffs(0, 0).addBox(0.5f, h, -0.25f, membraneLength, membraneHeight, 0.5f),
                PartPose.offset(3f, 2f, 2f));
        r.addOrReplaceChild(membrane + "r", CubeListBuilder.create().texOffs(0, 0).addBox(-membraneLength - 0.5f, h, -0.25f, membraneLength, membraneHeight, 0.5f),
                PartPose.offset(-3f, 2f, 2f));
    }

    /** Взмахи крыльев и покачивание хвоста. */
    public void animate(float age, boolean airborne, int wingStyle, int tailStyle) {
        if (wingStyle > 0) {
            float rest = airborne ? -0.2f : 0.8f;
            float flap = airborne ? Mth.sin(age * 0.6f) * 0.7f : Mth.sin(age * 0.1f) * 0.06f;
            float z = rest + flap;
            for (String[] names : new String[][]{WING_BONES[wingStyle], WING_MEMBRANES[wingStyle]}) {
                ModelPart left = root.getChild(names[0]);
                ModelPart right = root.getChild(names[1]);
                left.zRot = z;
                right.zRot = -z;
                left.yRot = -0.4f;
                right.yRot = 0.4f;
            }
        }
        if (tailStyle == 1) {
            root.getChild("tail1").yRot = Mth.sin(age * 0.12f) * 0.2f;
        } else if (tailStyle == 2) {
            ModelPart a = root.getChild("tail2a");
            ModelPart b = a.getChild("tail2b");
            ModelPart c = b.getChild("tail2c");
            a.yRot = Mth.sin(age * 0.12f) * 0.15f;
            b.yRot = Mth.sin(age * 0.12f - 0.8f) * 0.25f;
            c.yRot = Mth.sin(age * 0.12f - 1.6f) * 0.3f;
        }
    }

    public void renderHorns(int style, PoseStack pose, VertexConsumer buffer, int light, int color) {
        renderAll(HORNS[style], pose, buffer, light, color);
    }

    public void renderWingBones(int style, PoseStack pose, VertexConsumer buffer, int light, int color) {
        renderAll(WING_BONES[style], pose, buffer, light, color);
    }

    public void renderWingMembranes(int style, PoseStack pose, VertexConsumer buffer, int light, int color) {
        renderAll(WING_MEMBRANES[style], pose, buffer, light, color);
    }

    public void renderTail(int style, PoseStack pose, VertexConsumer buffer, int light, int color) {
        renderAll(TAIL[style], pose, buffer, light, color);
    }

    private void renderAll(String[] names, PoseStack pose, VertexConsumer buffer, int light, int color) {
        for (String name : names) {
            root.getChild(name).render(pose, buffer, light, OverlayTexture.NO_OVERLAY, color);
        }
    }
}
