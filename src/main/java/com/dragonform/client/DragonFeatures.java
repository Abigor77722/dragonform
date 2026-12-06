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

import java.util.ArrayList;
import java.util.List;

/**
 * Корона рогов, шипы, морда, крылья, хвост и когти.
 * Каждая двухцветная деталь (крылья, хвост, рога) делится на два «дерева» с одинаковой
 * иерархией: основа (основной цвет) и акценты (дополнительный цвет).
 * Анимация применяется к обоим одинаково.
 */
public final class DragonFeatures {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(DragonFormMod.id("features"), "main");
    public static final ResourceLocation TEXTURE = DragonFormMod.id("textures/entity/scales.png");
    public static final ResourceLocation PATCHES = DragonFormMod.id("textures/entity/patches.png");
    public static final ResourceLocation GLOW = DragonFormMod.id("textures/entity/glow.png");

    /** Стиль крыла: {плечо, предплечье, высота перепонки у плеча, три высоты между пальцами}. */
    private static final float[][] WING = {
            {},
            {5f, 10f, 6f, 8f, 7f, 4.5f},
            {9f, 17f, 12f, 16f, 14f, 9f}
    };

    /** Корона: {x, y, z, поворот по Z, наклон по X, длина, толщина, длина кончика, симметрично}. */
    private static final float[][] CROWN = {
            {3.0f, -8f, 0f, 0.35f, -0.15f, 6.0f, 2.8f, 2.6f, 1},
            {1.3f, -8f, -1.2f, 0.12f, -0.25f, 3.6f, 2.0f, 1.6f, 1},
            {0f, -8f, 1.2f, 0f, 0.3f, 2.6f, 2.4f, 1.4f, 0},
            {4.0f, -4.2f, 0.5f, 1.25f, 0f, 3.6f, 2.0f, 1.6f, 1},
            {4.0f, -2.2f, 1.2f, 1.35f, 0.2f, 2.4f, 1.6f, 1.2f, 1}
    };
    private static final String[] CROWN_BASE = crownNames("crb");
    private static final String[] CROWN_TIPS = crownNames("crt");

    private static final String[] LONG_HORNS = {"horn2_l", "horn2_r"};
    private static final String[][] TAIL_BASE = {{}, {"tb1"}, {"tb2a"}};
    private static final String[][] TAIL_ACCENT = {{}, {"ts1"}, {"ts2a"}};

    private final ModelPart root;

    public DragonFeatures(ModelPart root) {
        this.root = root;
    }

    private static String[] crownNames(String prefix) {
        List<String> out = new ArrayList<>();
        for (int k = 0; k < CROWN.length; k++) {
            if (CROWN[k][8] > 0.5f) {
                out.add(prefix + k + "_l");
                out.add(prefix + k + "_r");
            } else {
                out.add(prefix + k + "_c");
            }
        }
        return out.toArray(new String[0]);
    }

    // ------------------------------------------------------------------ модель

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition r = mesh.getRoot();

        // --- корона рогов: основание тёмное, кончик цветной
        for (int k = 0; k < CROWN.length; k++) {
            float[] c = CROWN[k];
            boolean symmetric = c[8] > 0.5f;
            String[] sides = symmetric ? new String[]{"_l", "_r"} : new String[]{"_c"};
            float len = c[5];
            float wd = c[6];
            float tip = c[7];
            for (String sfx : sides) {
                float s = sfx.equals("_r") ? -1f : 1f;
                PartPose pose = PartPose.offsetAndRotation(c[0] * s, c[1], c[2], c[4], 0f, c[3] * s);
                r.addOrReplaceChild("crb" + k + sfx, CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-wd / 2f, -len, -wd / 2f, wd, len, wd), pose);
                PartDefinition tipRoot = r.addOrReplaceChild("crt" + k + sfx, CubeListBuilder.create(), pose);
                tipRoot.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(0, 0)
                                .addBox(-wd / 2f - 0.05f, -tip, -wd / 2f - 0.05f, wd + 0.1f, tip, wd + 0.1f),
                        PartPose.offset(0f, -len, 0f));
            }
        }

        // --- длинные изогнутые рога (стиль 2)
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

        // --- уши-плавники (форма «дракон»)
        r.addOrReplaceChild("fin_l", CubeListBuilder.create().texOffs(0, 0).addBox(0f, -2f, -0.25f, 5f, 4f, 0.5f),
                PartPose.offsetAndRotation(4f, -4f, 1f, 0f, -0.6f, 0f));
        r.addOrReplaceChild("fin_r", CubeListBuilder.create().texOffs(0, 0).addBox(-5f, -2f, -0.25f, 5f, 4f, 0.5f),
                PartPose.offsetAndRotation(-4f, -4f, 1f, 0f, 0.6f, 0f));

        // --- морда (форма «дракон»)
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

        // --- когти на ногах (ось — бедро; низ ноги на y=12)
        r.addOrReplaceChild("claws", CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-1.9f, 10.4f, -3.7f, 1.1f, 1.6f, 1.8f)
                        .addBox(-0.55f, 10.4f, -3.7f, 1.1f, 1.6f, 1.8f)
                        .addBox(0.8f, 10.4f, -3.7f, 1.1f, 1.6f, 1.8f),
                PartPose.ZERO);

        // --- хвост
        buildTail(r, "tb", false);
        buildTail(r, "ts", true);

        // --- крылья
        for (int style = 1; style <= 2; style++) {
            buildWing(r, "w" + style + "b", style, false);
            buildWing(r, "w" + style + "m", style, true);
        }

        return LayerDefinition.create(mesh, 64, 64);
    }

    /**
     * Хвост: стиль 1 — короткий, стиль 2 — длинный из четырёх сегментов, плавно загибающийся вверх.
     * accents=false: сам хвост (основной цвет); true: шипы по хребту (дополнительный цвет).
     */
    private static void buildTail(PartDefinition r, String prefix, boolean accents) {
        // короткий
        CubeListBuilder shortTail = CubeListBuilder.create().texOffs(0, 0);
        if (!accents) {
            shortTail.addBox(-1.6f, -1.6f, 0f, 3.2f, 3.2f, 11f);
        } else {
            shortTail.addBox(-0.6f, -3.3f, 1f, 1.2f, 2.0f, 2.2f);
            shortTail.addBox(-0.6f, -3.3f, 4.6f, 1.2f, 2.0f, 2.2f);
            shortTail.addBox(-0.6f, -3.3f, 8.0f, 1.2f, 2.0f, 2.2f);
        }
        r.addOrReplaceChild(prefix + "1", shortTail, PartPose.offsetAndRotation(0f, 10f, 2f, -0.3f, 0f, 0f));

        // длинный
        float[] width = {4.4f, 3.8f, 3.2f, 2.4f};
        float[] lean = {-0.12f, 0.22f, 0.28f, 0.34f};
        float len = 8f;
        PartDefinition parent = r;
        for (int i = 0; i < 4; i++) {
            CubeListBuilder cubes = CubeListBuilder.create().texOffs(0, 0);
            float w = width[i];
            if (!accents) {
                cubes.addBox(-w / 2f, -w / 2f, 0f, w, w, len);
            } else {
                cubes.addBox(-0.6f, -w / 2f - 1.9f, 0.8f, 1.2f, 2.1f, 2.2f);
                cubes.addBox(-0.6f, -w / 2f - 1.9f, 4.6f, 1.2f, 2.1f, 2.2f);
            }
            PartPose pose = i == 0
                    ? PartPose.offsetAndRotation(0f, 10f, 1.8f, lean[0], 0f, 0f)
                    : PartPose.offsetAndRotation(0f, 0f, len, lean[i], 0f, 0f);
            parent = parent.addOrReplaceChild(prefix + "2" + (char) ('a' + i), cubes, pose);
        }
    }

    /**
     * Одно крыло (обе стороны). membrane=false: кости (основной цвет), true: перепонки (дополнительный).
     * Плечо крепится к спине, предплечье к плечу, на предплечье веером расходятся «пальцы».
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
            armPart.addOrReplaceChild(name + "_fore" + sfx, foreCubes, PartPose.offset(arm * s, 0f, 0f));
        }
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
            float y = Mth.sin(age * 0.12f) * 0.2f;
            root.getChild("tb1").yRot = y;
            root.getChild("ts1").yRot = y;
        } else if (tailStyle == 2) {
            swish("tb2", age);
            swish("ts2", age);
        }
    }

    private void swish(String prefix, float age) {
        ModelPart current = root.getChild(prefix + "a");
        for (int i = 0; i < 4; i++) {
            current.yRot = Mth.sin(age * 0.12f - i * 0.7f) * (0.12f + 0.05f * i);
            if (i < 3) {
                current = current.getChild(prefix + (char) ('b' + i));
            }
        }
    }

    // ------------------------------------------------------------------ рендер

    /** Основания рогов-короны (основной цвет). */
    public void renderCrownBase(PoseStack pose, VertexConsumer buffer, int light, int color) {
        renderAll(CROWN_BASE, pose, buffer, light, color);
    }

    /** Кончики рогов-короны (дополнительный цвет). */
    public void renderCrownTips(PoseStack pose, VertexConsumer buffer, int light, int color) {
        renderAll(CROWN_TIPS, pose, buffer, light, color);
    }

    public void renderLongHorns(PoseStack pose, VertexConsumer buffer, int light, int color) {
        renderAll(LONG_HORNS, pose, buffer, light, color);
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

    public void renderClaws(PoseStack pose, VertexConsumer buffer, int light, int color) {
        renderAll(new String[]{"claws"}, pose, buffer, light, color);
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
        renderAll(TAIL_BASE[style], pose, buffer, light, color);
    }

    public void renderTailAccents(int style, PoseStack pose, VertexConsumer buffer, int light, int color) {
        renderAll(TAIL_ACCENT[style], pose, buffer, light, color);
    }

    private void renderAll(String[] names, PoseStack pose, VertexConsumer buffer, int light, int color) {
        for (String name : names) {
            root.getChild(name).render(pose, buffer, light, OverlayTexture.NO_OVERLAY, color);
        }
    }
}
