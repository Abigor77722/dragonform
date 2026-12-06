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
 * Модель четвероногого дракона для формы «дракон»: тело, шея из четырёх сегментов, голова с короной рогов,
 * четыре лапы (бедро, голень, стопа с когтями), крылья и хвост из шести сегментов.
 *
 * Модель состоит из четырёх деревьев с одинаковой иерархией, чтобы красить части в разные цвета:
 * base — тело (основной цвет), accent — шипы, перепонки, кончики рогов (цвет пятен),
 * white — когти и зубы, glow — светящиеся глаза. Все повороты применяются ко всем деревьям сразу.
 *
 * Система координат как у обычных моделей: ось Y смотрит вниз, земля на y = 24, перед — это -Z.
 */
public final class DragonBody {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(DragonFormMod.id("dragon_body"), "main");
    public static final ResourceLocation SCALES = DragonFormMod.id("textures/entity/dragon_scales.png");
    public static final ResourceLocation PATCHES = DragonFormMod.id("textures/entity/dragon_patches.png");
    public static final ResourceLocation EYE = DragonFormMod.id("textures/entity/dragon_eye.png");

    public static final int BASE = 0;
    public static final int ACCENT = 1;
    public static final int WHITE = 2;
    public static final int GLOW = 3;
    private static final int TREES = 4;
    private static final String[] TREE_NAMES = {"base", "accent", "white", "glow"};

    private static final String[] LEG_NAMES = {"fl", "fr", "rl", "rr"};

    /** Корона на голове: {x, y, z, поворот по Z, наклон по X, длина, толщина, длина кончика, симметрично}. */
    private static final float[][] HEAD_CROWN = {
            {3.0f, -3.5f, -1.5f, 0.30f, -0.75f, 7.0f, 2.8f, 3.0f, 1},
            {1.5f, -3.6f, -4.5f, 0.10f, -0.45f, 4.5f, 2.2f, 2.0f, 1},
            {0f, -3.6f, -6.0f, 0f, -0.25f, 3.2f, 2.2f, 1.6f, 0},
            {4.4f, -0.5f, -1.5f, 1.15f, -0.45f, 4.2f, 2.2f, 2.0f, 1},
            {4.4f, 2.0f, -1.2f, 1.25f, -0.30f, 3.2f, 1.8f, 1.6f, 1}
    };

    // крыло: длина плеча и предплечья и высоты перепонки (у плеча и три между пальцами)
    private static final float ARM = 11f;
    private static final float FORE = 22f;
    private static final float[] WING_H = {15f, 21f, 18f, 12f};

    private static int uvCounter;

    private final ModelPart root;
    private final Joint body;
    private final Joint[] neck = new Joint[4];
    private final Joint head;
    private final Joint jaw;
    private final Joint[] tail = new Joint[7];
    private final Joint[][] legs = new Joint[4][3];
    private final Joint wingL;
    private final Joint wingLFore;
    private final Joint wingR;
    private final Joint wingRFore;

    public DragonBody(ModelPart root) {
        this.root = root;
        this.body = joint("body");

        for (int i = 0; i < 4; i++) {
            String[] p = new String[i + 2];
            p[0] = "body";
            for (int k = 0; k <= i; k++) p[k + 1] = "n" + k;
            neck[i] = joint(p);
        }
        head = joint("body", "n0", "n1", "n2", "n3", "head");
        jaw = joint("body", "n0", "n1", "n2", "n3", "head", "jaw");

        for (int i = 0; i < 7; i++) {
            String[] p = new String[i + 2];
            p[0] = "body";
            for (int k = 0; k <= i; k++) p[k + 1] = "t" + k;
            tail[i] = joint(p);
        }
        for (int i = 0; i < 4; i++) {
            String n = LEG_NAMES[i];
            legs[i][0] = joint("body", n + "u");
            legs[i][1] = joint("body", n + "u", n + "l");
            legs[i][2] = joint("body", n + "u", n + "l", n + "f");
        }
        wingL = joint("body", "wl");
        wingLFore = joint("body", "wl", "wlf");
        wingR = joint("body", "wr");
        wingRFore = joint("body", "wr", "wrf");
    }

    private Joint joint(String... path) {
        ModelPart[] parts = new ModelPart[TREES];
        for (int t = 0; t < TREES; t++) {
            ModelPart p = root.getChild(TREE_NAMES[t]);
            for (String name : path) {
                if (name != null) p = p.getChild(name);
            }
            parts[t] = p;
        }
        return new Joint(parts);
    }

    /** Одна и та же часть во всех четырёх деревьях. */
    private static final class Joint {
        final ModelPart[] parts;
        final float y0;

        Joint(ModelPart[] parts) {
            this.parts = parts;
            this.y0 = parts[0].y;
        }

        void rot(float x, float y, float z) {
            for (ModelPart p : parts) {
                p.xRot = x;
                p.yRot = y;
                p.zRot = z;
            }
        }

        void offsetY(float dy) {
            for (ModelPart p : parts) {
                p.y = y0 + dy;
            }
        }
    }

    // ================================================================= модель

    private static final class Node {
        final PartDefinition[] defs;

        Node(PartDefinition[] defs) {
            this.defs = defs;
        }

        /** Создаёт часть во всех деревьях. cubes[i] для дерева i, пропущенные или null дают пустую часть. */
        Node child(String name, PartPose pose, CubeListBuilder... cubes) {
            PartDefinition[] out = new PartDefinition[TREES];
            for (int i = 0; i < TREES; i++) {
                CubeListBuilder b = i < cubes.length && cubes[i] != null ? cubes[i] : CubeListBuilder.create();
                out[i] = defs[i].addOrReplaceChild(name, b, pose);
            }
            return new Node(out);
        }
    }

    private static CubeListBuilder cb() {
        int k = uvCounter++;
        return CubeListBuilder.create().texOffs((k * 37) % 60, (k * 53) % 90);
    }

    private static CubeListBuilder box(float x, float y, float z, float w, float h, float d) {
        return cb().addBox(x, y, z, w, h, d);
    }

    private static CubeListBuilder cubes(float[]... list) {
        CubeListBuilder b = cb();
        for (float[] c : list) b.addBox(c[0], c[1], c[2], c[3], c[4], c[5]);
        return b;
    }

    public static LayerDefinition createLayer() {
        uvCounter = 0;
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition rootDef = mesh.getRoot();
        PartDefinition[] roots = new PartDefinition[TREES];
        for (int i = 0; i < TREES; i++) {
            roots[i] = rootDef.addOrReplaceChild(TREE_NAMES[i], CubeListBuilder.create(), PartPose.ZERO);
        }
        Node top = new Node(roots);

        Node v_body = top.child("body", PartPose.offsetAndRotation(0f, 8f, 0f, 0f, 0f, 0f),
                cubes(new float[]{-8.5f, -8f, -12f, 17f, 16f, 26f}, new float[]{-9.5f, -9f, -15f, 19f, 18f, 11f}),
                cubes(new float[]{-1.3f, -13.575f, -12f, 2.6f, 6.175f, 3.1f}, new float[]{-1.3f, -14.125f, -8.2f, 2.6f, 6.725f, 3.1f}, new float[]{-1.3f, -14.125f, -4.4f, 2.6f, 6.725f, 3.1f}, new float[]{-1.3f, -13.575f, -0.6f, 2.6f, 6.175f, 3.1f}, new float[]{-1.3f, -13.025f, 3.2f, 2.6f, 5.625f, 3.1f}, new float[]{-1.3f, -12.475f, 7f, 2.6f, 5.075f, 3.1f}, new float[]{-1.3f, -11.925f, 10.8f, 2.6f, 4.525f, 3.1f}));
        Node v_n0 = v_body.child("n0", PartPose.offsetAndRotation(0f, -5f, -14f, -1f, 0f, 0f),
                cubes(new float[]{-5.5f, -5.5f, -7.4f, 11f, 11f, 7.4f}),
                cubes(new float[]{-1.3f, -9.9f, -6.5f, 2.6f, 4.8f, 3.4f}));
        Node v_n1 = v_n0.child("n1", PartPose.offsetAndRotation(0f, 0f, -7f, 0.05f, 0f, 0f),
                cubes(new float[]{-4.8f, -4.8f, -7.4f, 9.6f, 9.6f, 7.4f}),
                cubes(new float[]{-1.3f, -9.2f, -6.5f, 2.6f, 4.8f, 3.4f}));
        Node v_n2 = v_n1.child("n2", PartPose.offsetAndRotation(0f, 0f, -7f, 0.35f, 0f, 0f),
                cubes(new float[]{-4.2f, -4.2f, -7.4f, 8.4f, 8.4f, 7.4f}),
                cubes(new float[]{-1.3f, -8.6f, -6.5f, 2.6f, 4.8f, 3.4f}));
        Node v_n3 = v_n2.child("n3", PartPose.offsetAndRotation(0f, 0f, -7f, 0.4f, 0f, 0f),
                cubes(new float[]{-3.7f, -3.7f, -7.4f, 7.4f, 7.4f, 7.4f}),
                cubes(new float[]{-1.3f, -8.1f, -6.5f, 2.6f, 4.8f, 3.4f}));
        Node v_head = v_n3.child("head", PartPose.offsetAndRotation(0f, 0f, -7f, 0.35f, 0f, 0f),
                cubes(new float[]{-6f, -4.5f, -10f, 12f, 9f, 10f}, new float[]{-4f, -2f, -19.5f, 8f, 6.4f, 9.5f}, new float[]{-6.4f, -5.8f, -8f, 12.8f, 1.6f, 6f}),
                null,
                cubes(new float[]{-4.4f, 3.9f, -17.6f, 0.9f, 1.8f, 0.9f}, new float[]{3.5f, 3.9f, -17.6f, 0.9f, 1.8f, 0.9f}, new float[]{-4.4f, 3.9f, -15.3f, 0.9f, 1.8f, 0.9f}, new float[]{3.5f, 3.9f, -15.3f, 0.9f, 1.8f, 0.9f}, new float[]{-4.4f, 3.9f, -13f, 0.9f, 1.8f, 0.9f}, new float[]{3.5f, 3.9f, -13f, 0.9f, 1.8f, 0.9f}, new float[]{-4.4f, 3.9f, -10.7f, 0.9f, 1.8f, 0.9f}, new float[]{3.5f, 3.9f, -10.7f, 0.9f, 1.8f, 0.9f}),
                cubes(new float[]{5.9f, -2.8f, -8.6f, 0.8f, 2.2f, 3.8f}, new float[]{-6.7f, -2.8f, -8.6f, 0.8f, 2.2f, 3.8f}));
        Node v_jaw = v_head.child("jaw", PartPose.offsetAndRotation(0f, 4.4f, -3f, 0.05f, 0f, 0f),
                cubes(new float[]{-3.6f, -0.5f, -14f, 7.2f, 2.2f, 14f}));
        Node v_hc0_l = v_head.child("hc0_l", PartPose.offsetAndRotation(3.68f, -4.18f, -2.2f, -0.9f, 0f, 0.35f),
                cubes(new float[]{-1.5f, -8.5f, -1.5f, 3f, 8.5f, 3f}));
        Node v_hc0_lt = v_hc0_l.child("hc0_lt", PartPose.offsetAndRotation(0f, -8.5f, 0f, 0f, 0f, 0f),
                null,
                cubes(new float[]{-1.55f, -3.5f, -1.55f, 3.1f, 3.5f, 3.1f}));
        Node v_hc0_r = v_head.child("hc0_r", PartPose.offsetAndRotation(-3.68f, -4.18f, -2.2f, -0.9f, 0f, -0.35f),
                cubes(new float[]{-1.5f, -8.5f, -1.5f, 3f, 8.5f, 3f}));
        Node v_hc0_rt = v_hc0_r.child("hc0_rt", PartPose.offsetAndRotation(0f, -8.5f, 0f, 0f, 0f, 0f),
                null,
                cubes(new float[]{-1.55f, -3.5f, -1.55f, 3.1f, 3.5f, 3.1f}));
        Node v_hc1_l = v_head.child("hc1_l", PartPose.offsetAndRotation(2.07f, -4.4f, -5.5f, -0.5f, 0f, 0.12f),
                cubes(new float[]{-1.2f, -5f, -1.2f, 2.4f, 5f, 2.4f}));
        Node v_hc1_lt = v_hc1_l.child("hc1_lt", PartPose.offsetAndRotation(0f, -5f, 0f, 0f, 0f, 0f),
                null,
                cubes(new float[]{-1.25f, -2.2f, -1.25f, 2.5f, 2.2f, 2.5f}));
        Node v_hc1_r = v_head.child("hc1_r", PartPose.offsetAndRotation(-2.07f, -4.4f, -5.5f, -0.5f, 0f, -0.12f),
                cubes(new float[]{-1.2f, -5f, -1.2f, 2.4f, 5f, 2.4f}));
        Node v_hc1_rt = v_hc1_r.child("hc1_rt", PartPose.offsetAndRotation(0f, -5f, 0f, 0f, 0f, 0f),
                null,
                cubes(new float[]{-1.25f, -2.2f, -1.25f, 2.5f, 2.2f, 2.5f}));
        Node v_hc2_c = v_head.child("hc2_c", PartPose.offsetAndRotation(0f, -4.62f, -7.7f, -0.3f, 0f, 0f),
                cubes(new float[]{-1.2f, -3.6f, -1.2f, 2.4f, 3.6f, 2.4f}));
        Node v_hc2_ct = v_hc2_c.child("hc2_ct", PartPose.offsetAndRotation(0f, -3.6f, 0f, 0f, 0f, 0f),
                null,
                cubes(new float[]{-1.25f, -1.8f, -1.25f, 2.5f, 1.8f, 2.5f}));
        Node v_hc3_l = v_head.child("hc3_l", PartPose.offsetAndRotation(5.98f, -0.55f, -2.2f, -0.5f, 0f, 1.2f),
                cubes(new float[]{-1.2f, -5f, -1.2f, 2.4f, 5f, 2.4f}));
        Node v_hc3_lt = v_hc3_l.child("hc3_lt", PartPose.offsetAndRotation(0f, -5f, 0f, 0f, 0f, 0f),
                null,
                cubes(new float[]{-1.25f, -2.2f, -1.25f, 2.5f, 2.2f, 2.5f}));
        Node v_hc3_r = v_head.child("hc3_r", PartPose.offsetAndRotation(-5.98f, -0.55f, -2.2f, -0.5f, 0f, -1.2f),
                cubes(new float[]{-1.2f, -5f, -1.2f, 2.4f, 5f, 2.4f}));
        Node v_hc3_rt = v_hc3_r.child("hc3_rt", PartPose.offsetAndRotation(0f, -5f, 0f, 0f, 0f, 0f),
                null,
                cubes(new float[]{-1.25f, -2.2f, -1.25f, 2.5f, 2.2f, 2.5f}));
        Node v_hc4_l = v_head.child("hc4_l", PartPose.offsetAndRotation(5.98f, 2.42f, -1.65f, -0.35f, 0f, 1.3f),
                cubes(new float[]{-1f, -3.6f, -1f, 2f, 3.6f, 2f}));
        Node v_hc4_lt = v_hc4_l.child("hc4_lt", PartPose.offsetAndRotation(0f, -3.6f, 0f, 0f, 0f, 0f),
                null,
                cubes(new float[]{-1.05f, -1.8f, -1.05f, 2.1f, 1.8f, 2.1f}));
        Node v_hc4_r = v_head.child("hc4_r", PartPose.offsetAndRotation(-5.98f, 2.42f, -1.65f, -0.35f, 0f, -1.3f),
                cubes(new float[]{-1f, -3.6f, -1f, 2f, 3.6f, 2f}));
        Node v_hc4_rt = v_hc4_r.child("hc4_rt", PartPose.offsetAndRotation(0f, -3.6f, 0f, 0f, 0f, 0f),
                null,
                cubes(new float[]{-1.05f, -1.8f, -1.05f, 2.1f, 1.8f, 2.1f}));
        Node v_t0 = v_body.child("t0", PartPose.offsetAndRotation(0f, -1f, 13f, -0.05f, 0f, 0f),
                cubes(new float[]{-5.5f, -5.5f, 0f, 11f, 11f, 7.9f}),
                cubes(new float[]{-1f, -9.9f, 0.3f, 2f, 4.8f, 2.8f}, new float[]{-1f, -9.3f, 3.9f, 2f, 4.2f, 2.6f}));
        Node v_t1 = v_t0.child("t1", PartPose.offsetAndRotation(0f, 0f, 7.5f, 0f, 0f, 0f),
                cubes(new float[]{-5f, -5f, 0f, 10f, 10f, 7.9f}),
                cubes(new float[]{-1f, -9.4f, 0.3f, 2f, 4.8f, 2.8f}, new float[]{-1f, -8.8f, 3.9f, 2f, 4.2f, 2.6f}));
        Node v_t2 = v_t1.child("t2", PartPose.offsetAndRotation(0f, 0f, 7.5f, 0.06f, 0f, 0f),
                cubes(new float[]{-4.3f, -4.3f, 0f, 8.6f, 8.6f, 7.9f}),
                cubes(new float[]{-1f, -8.7f, 0.3f, 2f, 4.8f, 2.8f}, new float[]{-1f, -8.1f, 3.9f, 2f, 4.2f, 2.6f}));
        Node v_t3 = v_t2.child("t3", PartPose.offsetAndRotation(0f, 0f, 7.5f, 0.14f, 0f, 0f),
                cubes(new float[]{-3.6f, -3.6f, 0f, 7.2f, 7.2f, 7.9f}),
                cubes(new float[]{-1f, -8f, 0.3f, 2f, 4.8f, 2.8f}, new float[]{-1f, -7.4f, 3.9f, 2f, 4.2f, 2.6f}));
        Node v_t4 = v_t3.child("t4", PartPose.offsetAndRotation(0f, 0f, 7.5f, 0.26f, 0f, 0f),
                cubes(new float[]{-3f, -3f, 0f, 6f, 6f, 7.9f}),
                cubes(new float[]{-1f, -7.4f, 0.3f, 2f, 4.8f, 2.8f}, new float[]{-1f, -6.8f, 3.9f, 2f, 4.2f, 2.6f}));
        Node v_t5 = v_t4.child("t5", PartPose.offsetAndRotation(0f, 0f, 7.5f, 0.4f, 0f, 0f),
                cubes(new float[]{-2.4f, -2.4f, 0f, 4.8f, 4.8f, 7.9f}),
                cubes(new float[]{-1f, -6.8f, 0.3f, 2f, 4.8f, 2.8f}, new float[]{-1f, -6.2f, 3.9f, 2f, 4.2f, 2.6f}));
        Node v_t6 = v_t5.child("t6", PartPose.offsetAndRotation(0f, 0f, 7.5f, 0.5f, 0f, 0f),
                cubes(new float[]{-1.8f, -1.8f, 0f, 3.6f, 3.6f, 7.9f}),
                cubes(new float[]{-1f, -6.2f, 0.3f, 2f, 4.8f, 2.8f}, new float[]{-1f, -5.6f, 3.9f, 2f, 4.2f, 2.6f}));
        Node v_flu = v_body.child("flu", PartPose.offsetAndRotation(7.2f, 2f, -8.5f, 0f, 0f, 0f),
                cubes(new float[]{-4f, -3f, -4f, 8f, 10f, 8f}));
        Node v_fll = v_flu.child("fll", PartPose.offsetAndRotation(0f, 6f, 0f, 0f, 0f, 0f),
                cubes(new float[]{-3.2f, -0.8f, -3.2f, 6.4f, 7.6f, 6.4f}));
        Node v_flf = v_fll.child("flf", PartPose.offsetAndRotation(0f, 6f, 0f, 0f, 0f, 0f),
                cubes(new float[]{-4f, 0f, -7.2f, 8f, 2f, 9.6f}),
                null,
                cubes(new float[]{-3.6f, 0.1f, -10.4f, 1.6f, 1.9f, 3.2f}, new float[]{-1.7f, 0.1f, -10.4f, 1.6f, 1.9f, 3.2f}, new float[]{0.2f, 0.1f, -10.4f, 1.6f, 1.9f, 3.2f}, new float[]{2.1f, 0.1f, -10.4f, 1.6f, 1.9f, 3.2f}));
        Node v_fru = v_body.child("fru", PartPose.offsetAndRotation(-7.2f, 2f, -8.5f, 0f, 0f, 0f),
                cubes(new float[]{-4f, -3f, -4f, 8f, 10f, 8f}));
        Node v_frl = v_fru.child("frl", PartPose.offsetAndRotation(0f, 6f, 0f, 0f, 0f, 0f),
                cubes(new float[]{-3.2f, -0.8f, -3.2f, 6.4f, 7.6f, 6.4f}));
        Node v_frf = v_frl.child("frf", PartPose.offsetAndRotation(0f, 6f, 0f, 0f, 0f, 0f),
                cubes(new float[]{-4f, 0f, -7.2f, 8f, 2f, 9.6f}),
                null,
                cubes(new float[]{-3.6f, 0.1f, -10.4f, 1.6f, 1.9f, 3.2f}, new float[]{-1.7f, 0.1f, -10.4f, 1.6f, 1.9f, 3.2f}, new float[]{0.2f, 0.1f, -10.4f, 1.6f, 1.9f, 3.2f}, new float[]{2.1f, 0.1f, -10.4f, 1.6f, 1.9f, 3.2f}));
        Node v_rlu = v_body.child("rlu", PartPose.offsetAndRotation(7.2f, 2f, 8.5f, 0.25f, 0f, 0f),
                cubes(new float[]{-5f, -3f, -5f, 10f, 10f, 10f}));
        Node v_rll = v_rlu.child("rll", PartPose.offsetAndRotation(0f, 6f, 0f, -0.4f, 0f, 0f),
                cubes(new float[]{-3.8f, -0.8f, -3.8f, 7.6f, 7.6f, 7.6f}));
        Node v_rlf = v_rll.child("rlf", PartPose.offsetAndRotation(0f, 6f, 0f, 0.15f, 0f, 0f),
                cubes(new float[]{-4f, 0f, -7.2f, 8f, 2f, 9.6f}),
                null,
                cubes(new float[]{-3.6f, 0.1f, -10.4f, 1.6f, 1.9f, 3.2f}, new float[]{-1.7f, 0.1f, -10.4f, 1.6f, 1.9f, 3.2f}, new float[]{0.2f, 0.1f, -10.4f, 1.6f, 1.9f, 3.2f}, new float[]{2.1f, 0.1f, -10.4f, 1.6f, 1.9f, 3.2f}));
        Node v_rru = v_body.child("rru", PartPose.offsetAndRotation(-7.2f, 2f, 8.5f, 0.25f, 0f, 0f),
                cubes(new float[]{-5f, -3f, -5f, 10f, 10f, 10f}));
        Node v_rrl = v_rru.child("rrl", PartPose.offsetAndRotation(0f, 6f, 0f, -0.4f, 0f, 0f),
                cubes(new float[]{-3.8f, -0.8f, -3.8f, 7.6f, 7.6f, 7.6f}));
        Node v_rrf = v_rrl.child("rrf", PartPose.offsetAndRotation(0f, 6f, 0f, 0.15f, 0f, 0f),
                cubes(new float[]{-4f, 0f, -7.2f, 8f, 2f, 9.6f}),
                null,
                cubes(new float[]{-3.6f, 0.1f, -10.4f, 1.6f, 1.9f, 3.2f}, new float[]{-1.7f, 0.1f, -10.4f, 1.6f, 1.9f, 3.2f}, new float[]{0.2f, 0.1f, -10.4f, 1.6f, 1.9f, 3.2f}, new float[]{2.1f, 0.1f, -10.4f, 1.6f, 1.9f, 3.2f}));
        Node v_wl = v_body.child("wl", PartPose.offsetAndRotation(8f, -8.5f, -5f, 0.9f, -0.4f, -0.9f),
                cubes(new float[]{0f, -1.5f, -1.5f, 12f, 3f, 3f}),
                cubes(new float[]{0.4f, 1.5f, -0.25f, 11.6f, 13f, 0.5f}));
        Node v_wlf = v_wl.child("wlf", PartPose.offsetAndRotation(12f, 0f, 0f, 0f, 0f, -0.25f),
                cubes(new float[]{0f, -1.3f, -1.3f, 22f, 2.6f, 2.6f}, new float[]{6.333f, 1.2f, -0.7f, 1.2f, 3.583f, 1.4f}, new float[]{6.833f, 4.633f, -0.7f, 1.2f, 3.583f, 1.4f}, new float[]{7.333f, 8.067f, -0.7f, 1.2f, 3.583f, 1.4f}, new float[]{7.833f, 11.5f, -0.7f, 1.2f, 3.583f, 1.4f}, new float[]{8.333f, 14.933f, -0.7f, 1.2f, 3.583f, 1.4f}, new float[]{8.833f, 18.367f, -0.7f, 1.2f, 3.583f, 1.4f}, new float[]{13.667f, 1.2f, -0.7f, 1.2f, 3.083f, 1.4f}, new float[]{14.167f, 4.133f, -0.7f, 1.2f, 3.083f, 1.4f}, new float[]{14.667f, 7.067f, -0.7f, 1.2f, 3.083f, 1.4f}, new float[]{15.167f, 10f, -0.7f, 1.2f, 3.083f, 1.4f}, new float[]{15.667f, 12.933f, -0.7f, 1.2f, 3.083f, 1.4f}, new float[]{16.167f, 15.867f, -0.7f, 1.2f, 3.083f, 1.4f}, new float[]{21f, 1.2f, -0.7f, 1.2f, 2.25f, 1.4f}, new float[]{21.5f, 3.3f, -0.7f, 1.2f, 2.25f, 1.4f}, new float[]{22f, 5.4f, -0.7f, 1.2f, 2.25f, 1.4f}, new float[]{22.5f, 7.5f, -0.7f, 1.2f, 2.25f, 1.4f}, new float[]{23f, 9.6f, -0.7f, 1.2f, 2.25f, 1.4f}, new float[]{23.5f, 11.7f, -0.7f, 1.2f, 2.25f, 1.4f}),
                cubes(new float[]{0f, 1.4f, -0.25f, 7.333f, 19f, 0.5f}, new float[]{7.333f, 1.4f, -0.25f, 7.333f, 16f, 0.5f}, new float[]{14.667f, 1.4f, -0.25f, 7.333f, 11f, 0.5f}));
        Node v_wr = v_body.child("wr", PartPose.offsetAndRotation(-8f, -8.5f, -5f, 0.9f, 0.4f, 0.9f),
                cubes(new float[]{-12f, -1.5f, -1.5f, 12f, 3f, 3f}),
                cubes(new float[]{-12f, 1.5f, -0.25f, 11.6f, 13f, 0.5f}));
        Node v_wrf = v_wr.child("wrf", PartPose.offsetAndRotation(-12f, 0f, 0f, 0f, 0f, 0.25f),
                cubes(new float[]{-22f, -1.3f, -1.3f, 22f, 2.6f, 2.6f}, new float[]{-7.533f, 1.2f, -0.7f, 1.2f, 3.583f, 1.4f}, new float[]{-8.033f, 4.633f, -0.7f, 1.2f, 3.583f, 1.4f}, new float[]{-8.533f, 8.067f, -0.7f, 1.2f, 3.583f, 1.4f}, new float[]{-9.033f, 11.5f, -0.7f, 1.2f, 3.583f, 1.4f}, new float[]{-9.533f, 14.933f, -0.7f, 1.2f, 3.583f, 1.4f}, new float[]{-10.033f, 18.367f, -0.7f, 1.2f, 3.583f, 1.4f}, new float[]{-14.867f, 1.2f, -0.7f, 1.2f, 3.083f, 1.4f}, new float[]{-15.367f, 4.133f, -0.7f, 1.2f, 3.083f, 1.4f}, new float[]{-15.867f, 7.067f, -0.7f, 1.2f, 3.083f, 1.4f}, new float[]{-16.367f, 10f, -0.7f, 1.2f, 3.083f, 1.4f}, new float[]{-16.867f, 12.933f, -0.7f, 1.2f, 3.083f, 1.4f}, new float[]{-17.367f, 15.867f, -0.7f, 1.2f, 3.083f, 1.4f}, new float[]{-22.2f, 1.2f, -0.7f, 1.2f, 2.25f, 1.4f}, new float[]{-22.7f, 3.3f, -0.7f, 1.2f, 2.25f, 1.4f}, new float[]{-23.2f, 5.4f, -0.7f, 1.2f, 2.25f, 1.4f}, new float[]{-23.7f, 7.5f, -0.7f, 1.2f, 2.25f, 1.4f}, new float[]{-24.2f, 9.6f, -0.7f, 1.2f, 2.25f, 1.4f}, new float[]{-24.7f, 11.7f, -0.7f, 1.2f, 2.25f, 1.4f}),
                cubes(new float[]{-7.333f, 1.4f, -0.25f, 7.333f, 19f, 0.5f}, new float[]{-14.667f, 1.4f, -0.25f, 7.333f, 16f, 0.5f}, new float[]{-22f, 1.4f, -0.25f, 7.333f, 11f, 0.5f}));

        return LayerDefinition.create(mesh, 128, 128);
    }

    // ============================================================== анимация

    private static final float[] NECK_REST = {-1.0f, 0.05f, 0.35f, 0.4f};
    private static final float[] TAIL_REST = {-0.05f, 0f, 0.06f, 0.14f, 0.26f, 0.4f, 0.5f};

    public void animate(float age, float limbPos, float limbSpeed, boolean airborne, boolean sprinting,
                        float netHeadYaw, float headPitch, double hSpeed, double vy) {
        float moving = Mth.clamp(limbSpeed, 0f, 1f);
        float phase = limbPos * 0.9f;
        float bodyPitch;
        float roll;
        float armZ;
        float foreZ;
        float sweep;

        if (airborne) {
            float glide = (float) Mth.clamp((hSpeed - 0.25) * 4.0, 0.0, 1.0);
            bodyPitch = (float) Mth.clamp(hSpeed * 1.1 - vy * 0.7, -0.45, 0.8);
            body.offsetY(Mth.sin(age * 0.15f) * 0.8f);
            body.rot(bodyPitch, 0f, 0f);
            for (int i = 0; i < 4; i++) {
                float sway = Mth.sin(age * 0.12f + i) * 0.06f;
                legs[i][0].rot(0.55f + sway, 0f, 0f);
                legs[i][1].rot(0.95f, 0f, 0f);
                legs[i][2].rot(-0.6f, 0f, 0f);
            }
            float freq = vy > 0.08 ? 0.5f : 0.38f;
            float amplitude = 0.8f * (1f - 0.65f * glide);
            roll = 0.2f;
            armZ = -0.1f + Mth.sin(age * freq) * amplitude;
            foreZ = 0.1f + Mth.sin(age * freq - 1.0f) * 0.5f * (1f - 0.5f * glide);
            sweep = -0.25f;
        } else {
            bodyPitch = sprinting ? 0.08f * moving : 0f;
            body.offsetY(Mth.sin(phase * 2f) * 0.5f * moving);
            body.rot(bodyPitch, Mth.sin(phase) * 0.04f * moving, 0f);
            float amp = Mth.clamp(moving * 1.3f, 0f, sprinting ? 0.95f : 0.8f);
            for (int i = 0; i < 4; i++) {
                boolean rear = i >= 2;
                float ph = phase + (i == 0 || i == 3 ? 0f : Mth.PI);
                float upper = amp * Mth.sin(ph);
                float lower = amp * 1.1f * Math.max(0f, -Mth.cos(ph));
                float foot = -(upper + lower) * 0.85f;
                legs[i][0].rot((rear ? 0.25f : 0f) + upper, 0f, 0f);
                legs[i][1].rot((rear ? -0.4f : 0f) + lower, 0f, 0f);
                legs[i][2].rot((rear ? 0.15f : 0f) + foot, 0f, 0f);
            }
            if (sprinting && moving > 0.5f) {
                roll = 0.75f;
                armZ = -0.6f;
                sweep = -0.55f;
                foreZ = -0.05f;
            } else {
                roll = 0.9f;
                armZ = -0.9f + Mth.sin(age * 0.07f) * 0.04f;
                sweep = -0.4f;
                foreZ = -0.25f;
            }
        }

        wingL.rot(roll, sweep, armZ);
        wingR.rot(roll, -sweep, -armZ);
        wingLFore.rot(0f, 0f, foreZ);
        wingRFore.rot(0f, 0f, -foreZ);

        float yaw = Mth.clamp(netHeadYaw, -75f, 75f) * Mth.DEG_TO_RAD;
        float pitch = headPitch * Mth.DEG_TO_RAD;
        float breathe = Mth.sin(age * 0.06f) * 0.03f;
        neck[0].rot(NECK_REST[0] - bodyPitch * 0.6f + breathe, yaw * 0.2f, 0f);
        neck[1].rot(NECK_REST[1] - bodyPitch * 0.3f + pitch * 0.15f, yaw * 0.2f, 0f);
        neck[2].rot(NECK_REST[2] + pitch * 0.2f, yaw * 0.2f, 0f);
        neck[3].rot(NECK_REST[3] + pitch * 0.25f, yaw * 0.2f, 0f);
        head.rot(0.35f + pitch * 0.4f - bodyPitch * 0.1f, yaw * 0.2f, 0f);
        jaw.rot(0.05f + Mth.sin(age * 0.05f) * 0.02f, 0f, 0f);

        for (int i = 0; i < 7; i++) {
            float wave = Mth.sin(age * 0.09f - i * 0.6f) * (0.08f + 0.12f * moving);
            float gait = -Mth.sin(phase) * 0.12f * moving * (i < 3 ? 1f : 0.5f);
            float lift = TAIL_REST[i] + (airborne ? -bodyPitch * 0.1f : 0f);
            tail[i].rot(lift, wave + gait, 0f);
        }
    }

    // ================================================================ рендер

    /** Рисует одно из четырёх деревьев (BASE, ACCENT, WHITE, GLOW). */
    public void render(int tree, PoseStack pose, VertexConsumer buffer, int light, int color) {
        root.getChild(TREE_NAMES[tree]).render(pose, buffer, light, OverlayTexture.NO_OVERLAY, color);
    }
}
