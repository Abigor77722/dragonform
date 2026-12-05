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
 * Рога, уши-плавники, морда, шипы, крылья и хвост дракона.
 * Части головы заданы относительно головы, остальные относительно туловища.
 * Крылья делятся на два «дерева» с одинаковой иерархией: кости (основной цвет)
 * и перепонки (дополнительный цвет). Анимация применяется к обоим одинаково.
 */
public final class DragonFeatures {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(DragonFormMod.id("features"), "main");
    public static final ResourceLocation TEXTURE = DragonFormMod.id("textures/entity/scales.png");
    public static final ResourceLocation GLOW = DragonFormMod.id("textures/entity/glow.png");

    /** Стиль крыла: {плечо, предплечье, высота перепонки у плеча, три высоты между пальцами}. */
    private static final float[][] WING = {
            {},
            {5f, 10f, 6f, 8f, 7f, 4.5f},
            {9f, 17f, 12f, 16f, 14f, 9f}
    };
    private static final String[][] HORNS = {{}, {"horn1_l", "horn1_r"}, {"horn2_l", "horn2_r"}};
    private static final String[][] TAIL = {{}, {"tail1"}, {"tail2a"}};

    private final ModelPart root;

    public DragonFeatures(ModelPart root) {
        this.root = root;
    }

    // ------------------------------------------------------------------ модель

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition r = mesh.getRoot();

        // --- рога (ось — верхушка головы). Тянутся вверх и назад.
        r.addOrReplaceChild("horn1_l", CubeListBuilder.create().texOffs(0, 0).addBox(-1.3f, -5f, -1.3f, 2.6f, 5f, 2.6f),
                PartPose.offsetAndRotation(2.6f, -7.6f, -0.5f, -0.5f, 0f, 0.25f));
        r.addOrReplaceChild("horn1_r", CubeListBuilder.create().texOffs(0, 0).addBox(-1.3f, -5f, -1.3f, 2.6f, 5f, 2.6f),
                PartPose.offsetAndRotation(-2.6f, -7.6f, -0.5f, -0.5f, 0f, -0.25f));

        for (int side : new int[]{1, -1}) {
            PartDefinition horn = r.addOrReplaceChild(side > 0 ? "horn2_l" : "horn2_r",
                    CubeListBuilder.create().texOffs(0, 0).addBox(-1.6f, -7f, -1.6f, 3.2f, 7f, 3.2f),
                    PartPose.offsetAndRotation(2.8f * side, -7.5f, 0f, -0.9f, 0f, 0.35f * side));
            PartDefinition mid = horn.addOrReplaceChild("mid",
                    CubeListBuilder.create().texOffs(0, 0).addBox(-1.1f, -6f, -1.1f, 2.2f, 6f, 2.2f),
                    PartPose.offsetAndRotation(0f, -7f, 0f, -0.45f, 0f, 0f));
            mid.addOrReplaceChild("tip",
                    CubeListBuilder.create().texOffs(0, 0).addBox(-0.6f, -4.5f, -0.6f, 1.2f, 4.5f, 1.2f),
                    PartPose.offsetAndRotation(0f, -6f, 0f, -0.5f, 0f, 0f));
        }

        // --- уши-плавники
        r.addOrReplaceChild("fin_l", CubeListBuilder.create().texOffs(0, 0).addBox(0f, -2f, -0.25f, 5f, 4f, 0.5f),
                PartPose.offsetAndRotation(4f, -4f, 1f, 0f, -0.6f, 0f));
        r.addOrReplaceChild("fin_r", CubeListBuilder.create().texOffs(0, 0).addBox(-5f, -2f, -0.25f, 5f, 4f, 0.5f),
                PartPose.offsetAndRotation(-4f, -4f, 1f, 0f, 0.6f, 0f));

        // --- морда (только форма «дракон»)
        r.addOrReplaceChild("snout", CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-2.4f, -4.3f, -8.4f, 4.8f, 2.6f, 4.4f)
                        .addBox(-1.7f, -4.9f, -8.0f, 0.9f, 0.7f, 0.9f)
                        .addBox(0.8f, -4.9f, -8.0f, 0.9f, 0.7f, 0.9f),
                PartPose.ZERO);
        r.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-1.9f, -1.7f, -7.4f, 3.8f, 1.0f, 3.4f),
                PartPose.ZERO);
        r.addOrReplaceChild("teeth", CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-2.0f, -1.8f, -8.0f, 0.6f, 1.1f, 0.6f)
                        .addBox(1.4f, -1.8f, -8.0f, 0.6f, 1.1f, 0.6f)
                        .addBox(-2.5f, -1.8f, -6.4f, 0.5f, 1.0f, 0.5f)
                        .addBox(2.0f, -1.8f, -6.4f, 0.5f, 1.0f, 0.5f),
                PartPose.ZERO);

        // --- шипы вдоль спины
        CubeListBuilder spikes = CubeListBuilder.create().texOffs(0, 0);
        for (int i = 0; i < 5; i++) {
            spikes.addBox(-0.6f, 0.6f + i * 2.4f, 2f, 1.2f, 1.8f, 2.6f - i * 0.35f);
        }
        r.addOrReplaceChild("spikes", spikes, PartPose.ZERO);

        // --- хвост (ось — низ спины)
        r.addOrReplaceChild("tail1", CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-1.6f, -1.6f, 0f, 3.2f, 3.2f, 11f),
                PartPose.offsetAndRotation(0f, 10f, 2f, -0.35f, 0f, 0f));

        PartDefinition a = r.addOrReplaceChild("tail2a", CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-2.2f, -2.2f, 0f, 4.4f, 4.4f, 8f)
                        .addBox(-0.6f, -3.6f, 1f, 1.2f, 1.5f, 3.5f),
                PartPose.offsetAndRotation(0f, 10f, 1.5f, -0.25f, 0f, 0f));
        PartDefinition b = a.addOrReplaceChild("tail2b", CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-1.7f, -1.7f, 0f, 3.4f, 3.4f, 8f)
                        .addBox(-0.5f, -3.0f, 1f, 1.0f, 1.3f, 3.0f),
                PartPose.offsetAndRotation(0f, 0f, 8f, 0.1f, 0f, 0f));
        PartDefinition c = b.addOrReplaceChild("tail2c", CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-1.2f, -1.2f, 0f, 2.4f, 2.4f, 8f),
                PartPose.offset(0f, 0f, 8f));
        c.addOrReplaceChild("tail2tip", CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-3f, -0.5f, 0f, 6f, 1f, 5f),
                PartPose.offset(0f, 0f, 8f));

        // --- крылья
        for (int style = 1; style <= 2; style++) {
            buildWing(r, "w" + style + "b", style, false);
            buildWing(r, "w" + style + "m", style, true);
        }

        return LayerDefinition.create(mesh, 64, 64);
    }

    /**
     * Одно крыло (обе стороны). membrane=false: кости, true: перепонки.
     * Плечо крепится к спине, предплечье к плечу. На предплечье веером расходятся «пальцы».
     */
    private static void buildWing(PartDefinition root, String name, int style, boolean membrane) {
        float[] w = WING[style];
        float arm = w[0];
        float fore = w[1];

        for (int side = 0; side < 2; side++) {
            float s = side == 0 ? 1f : -1f;
            String sfx = side == 0 ? "_l" : "_r";

            CubeListBuilder armCubes = CubeListBuilder.create().texOffs(0, 0);
            if (!membrane) {
                addX(armCubes, s, 0f, arm, -1.1f, 2.2f, -1.1f, 2.2f);
            } else {
                addX(armCubes, s, 0.4f, arm, 1.1f, w[2], -0.25f, 0.5f);
            }
            PartDefinition armPart = root.addOrReplaceChild(name + "_arm" + sfx, armCubes,
                    PartPose.offset(3f * s, 2f, 2f));

            CubeListBuilder foreCubes = CubeListBuilder.create().texOffs(0, 0);
            float third = fore / 3f;
            if (!membrane) {
                addX(foreCubes, s, 0f, fore, -0.9f, 1.8f, -0.9f, 1.8f);
                // три «пальца» — косые косточки, уходящие вниз и к краю
                for (int i = 0; i < 3; i++) {
                    float x = third * (i + 1) - 0.8f;
                    float len = w[3 + i] + 1.2f;
                    int steps = 5;
                    float seg = len / steps;
                    for (int j = 0; j < steps; j++) {
                        float shift = j * 0.45f;
                        addX(foreCubes, s, x + shift, x + shift + 0.9f, 0.8f + j * seg, seg + 0.15f, -0.5f, 1f);
                    }
                }
            } else {
                for (int i = 0; i < 3; i++) {
                    addX(foreCubes, s, third * i, third * (i + 1), 1.0f, w[3 + i], -0.25f, 0.5f);
                }
            }
            partChild(armPart, name + "_fore" + sfx, foreCubes, arm * s);
        }
    }

    private static void partChild(PartDefinition parent, String name, CubeListBuilder cubes, float x) {
        parent.addOrReplaceChild(name, cubes, PartPose.offset(x, 0f, 0f));
    }

    /** Добавляет куб вдоль оси X: слева (s>0) от x0 до x1, справа зеркально. */
    private static void addX(CubeListBuilder b, float s, float x0, float x1, float y, float h, float z, float d) {
        if (s > 0) {
            b.addBox(x0, y, z, x1 - x0, h, d);
        } else {
            b.addBox(-x1, y, z, x1 - x0, h, d);
        }
    }

    // ---------------------------------------------------------------- анимация

    /** Взмахи крыльев и покачивание хвоста. */
    public void animate(float age, boolean airborne, int wingStyle, int tailStyle) {
        if (wingStyle > 0) {
            float flap = Mth.sin(age * 0.5f);
            // В полёте крылья широко раскинуты и машут, на земле приподняты и чуть дышат.
            float armZ = airborne ? -0.12f + flap * 0.6f : -0.5f + Mth.sin(age * 0.07f) * 0.05f;
            float foreZ = airborne ? 0.12f + Mth.sin(age * 0.5f - 1.0f) * 0.4f : 0.3f;
            float sweep = airborne ? -0.25f : -0.45f;
            for (String prefix : new String[]{"w" + wingStyle + "b", "w" + wingStyle + "m"}) {
                for (int side = 0; side < 2; side++) {
                    float s = side == 0 ? 1f : -1f;
                    String sfx = side == 0 ? "_l" : "_r";
                    ModelPart arm = root.getChild(prefix + "_arm" + sfx);
                    ModelPart fore = arm.getChild(prefix + "_fore" + sfx);
                    arm.zRot = armZ * s;
                    arm.yRot = sweep * s;
                    fore.zRot = foreZ * s;
                }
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

    // ------------------------------------------------------------------ рендер

    public void renderHorns(int style, PoseStack pose, VertexConsumer buffer, int light, int color) {
        renderAll(HORNS[style], pose, buffer, light, color);
    }

    public void renderFins(PoseStack pose, VertexConsumer buffer, int light, int color) {
        renderAll(new String[]{"fin_l", "fin_r"}, pose, buffer, light, color);
    }

    public void renderSnout(PoseStack pose, VertexConsumer buffer, int light, int color) {
        renderAll(new String[]{"snout", "jaw"}, pose, buffer, light, color);
    }

    public void renderTeeth(PoseStack pose, VertexConsumer buffer, int light, int color) {
        renderAll(new String[]{"teeth"}, pose, buffer, light, color);
    }

    public void renderSpikes(PoseStack pose, VertexConsumer buffer, int light, int color) {
        renderAll(new String[]{"spikes"}, pose, buffer, light, color);
    }

    public void renderWingBones(int style, PoseStack pose, VertexConsumer buffer, int light, int color) {
        if (style > 0) {
            renderAll(new String[]{"w" + style + "b_arm_l", "w" + style + "b_arm_r"}, pose, buffer, light, color);
        }
    }

    public void renderWingMembranes(int style, PoseStack pose, VertexConsumer buffer, int light, int color) {
        if (style > 0) {
            renderAll(new String[]{"w" + style + "m_arm_l", "w" + style + "m_arm_r"}, pose, buffer, light, color);
        }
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
