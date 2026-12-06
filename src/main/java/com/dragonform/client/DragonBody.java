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
    private final Joint[] tail = new Joint[6];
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

        for (int i = 0; i < 6; i++) {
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

    public static LayerDefinition createLayer() {
        uvCounter = 0;
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition rootDef = mesh.getRoot();
        PartDefinition[] roots = new PartDefinition[TREES];
        for (int i = 0; i < TREES; i++) {
            roots[i] = rootDef.addOrReplaceChild(TREE_NAMES[i], CubeListBuilder.create(), PartPose.ZERO);
        }
        Node top = new Node(roots);

        // ---- туловище (ось в центре, на высоте y = 9) и шипы вдоль спины
        CubeListBuilder spikes = cb();
        for (int i = 0; i < 6; i++) {
            float z = -9f + i * 3.7f;
            float h = 5.4f - Math.abs(i - 2) * 0.5f;
            spikes.addBox(-0.9f, -6.8f - h, z, 1.8f, h + 0.4f, 2.4f);
        }
        Node body = top.child("body", PartPose.offset(0f, 9f, 0f),
                cb().addBox(-6f, -6f, -10f, 12f, 12f, 22f).addBox(-6.8f, -6.8f, -10.5f, 13.6f, 13.6f, 9f),
                spikes);

        // ---- шея (4 сегмента) и голова
        float[] neckWidth = {7.4f, 6.6f, 6.0f, 5.4f};
        float[] neckRot = {-0.45f, -0.30f, -0.05f, 0.15f};
        Node prev = body;
        for (int i = 0; i < 4; i++) {
            float w = neckWidth[i];
            PartPose pose = i == 0
                    ? PartPose.offsetAndRotation(0f, -2.5f, -9.5f, neckRot[0], 0f, 0f)
                    : PartPose.offsetAndRotation(0f, 0f, -6f, neckRot[i], 0f, 0f);
            prev = prev.child("n" + i, pose,
                    box(-w / 2f, -w / 2f, -6.4f, w, w, 6.4f),
                    box(-1.1f, -w / 2f - 4.2f, -5.5f, 2.2f, 4.6f, 3.2f));
        }

        CubeListBuilder teeth = cb()
                .addBox(-2.6f, 2.9f, -14.8f, 0.8f, 1.5f, 0.8f)
                .addBox(1.8f, 2.9f, -14.8f, 0.8f, 1.5f, 0.8f)
                .addBox(-2.0f, 2.9f, -14.8f, 0.7f, 1.2f, 0.7f)
                .addBox(1.3f, 2.9f, -14.8f, 0.7f, 1.2f, 0.7f)
                .addBox(-3.3f, 2.9f, -11.5f, 0.8f, 1.4f, 0.8f)
                .addBox(2.5f, 2.9f, -11.5f, 0.8f, 1.4f, 0.8f);
        CubeListBuilder eyes = cb()
                .addBox(4.45f, -2.2f, -6.4f, 0.7f, 1.5f, 2.8f)
                .addBox(-5.15f, -2.2f, -6.4f, 0.7f, 1.5f, 2.8f);
        Node head = prev.child("head", PartPose.offsetAndRotation(0f, 0f, -6f, 0.35f, 0f, 0f),
                cb().addBox(-4.5f, -3.5f, -8f, 9f, 7f, 8f)
                        .addBox(-3.0f, -1.5f, -15f, 6f, 4.5f, 7f)
                        .addBox(-4.8f, -4.3f, -6f, 9.6f, 1.2f, 4f),
                null, teeth, eyes);
        head.child("jaw", PartPose.offset(0f, 3f, -3f),
                box(-2.8f, -0.2f, -10f, 5.6f, 1.8f, 10f));

        // корона рогов: основание тёмное, кончик цветной
        for (int k = 0; k < HEAD_CROWN.length; k++) {
            float[] c = HEAD_CROWN[k];
            String[] sides = c[8] > 0.5f ? new String[]{"_l", "_r"} : new String[]{"_c"};
            for (String sfx : sides) {
                float s = sfx.equals("_r") ? -1f : 1f;
                float len = c[5];
                float wd = c[6];
                float tip = c[7];
                Node horn = head.child("hc" + k + sfx,
                        PartPose.offsetAndRotation(c[0] * s, c[1], c[2], c[4], 0f, c[3] * s),
                        box(-wd / 2f, -len, -wd / 2f, wd, len, wd));
                horn.child("tip", PartPose.offset(0f, -len, 0f), null,
                        box(-wd / 2f - 0.05f, -tip, -wd / 2f - 0.05f, wd + 0.1f, tip, wd + 0.1f));
            }
        }

        // ---- хвост (6 сегментов, шипы сверху)
        float[] tailWidth = {8f, 7f, 6f, 5f, 4f, 3f};
        float segLen = 7f;
        prev = body;
        for (int i = 0; i < 6; i++) {
            float w = tailWidth[i];
            PartPose pose = i == 0
                    ? PartPose.offsetAndRotation(0f, -1f, 10.5f, 0.12f, 0f, 0f)
                    : PartPose.offsetAndRotation(0f, 0f, segLen, 0.14f, 0f, 0f);
            prev = prev.child("t" + i, pose,
                    box(-w / 2f, -w / 2f, 0f, w, w, segLen + 0.4f),
                    cb().addBox(-1.0f, -w / 2f - 4.2f, 0.4f, 2.0f, 4.6f, 2.6f)
                            .addBox(-1.0f, -w / 2f - 3.6f, 3.9f, 2.0f, 4.0f, 2.4f));
        }

        // ---- ноги: бедро, голень, стопа с когтями
        float[] legX = {1f, -1f, 1f, -1f};
        float[] legZ = {-6.5f, -6.5f, 7f, 7f};
        for (int i = 0; i < 4; i++) {
            String n = LEG_NAMES[i];
            Node upper = body.child(n + "u", PartPose.offset(legX[i] * 6.6f, 1f, legZ[i]),
                    box(-(i >= 2 ? 3.6f : 3.0f), -1f, -(i >= 2 ? 3.6f : 3.0f), (i >= 2 ? 7.2f : 6.0f), 7.4f, (i >= 2 ? 7.2f : 6.0f)));
            Node lower = upper.child(n + "l", PartPose.offset(0f, 6f, 0f),
                    box(-2.1f, -0.6f, -2.1f, 4.2f, 6.6f, 4.2f));
            CubeListBuilder claws = cb();
            for (int c = 0; c < 4; c++) {
                claws.addBox(-2.4f + c * 1.3f, 0.2f, -7.4f, 1.0f, 1.7f, 2.4f);
            }
            lower.child(n + "f", PartPose.offset(0f, 6f, 0f),
                    box(-2.6f, 0f, -5.2f, 5.2f, 2f, 7.2f), null, claws);
        }

        // ---- крылья на плечах
        buildWing(body, "wl", 1f);
        buildWing(body, "wr", -1f);

        return LayerDefinition.create(mesh, 128, 128);
    }

    private static void buildWing(Node body, String name, float s) {
        Node arm = body.child(name, PartPose.offset(5.5f * s, -5.5f, -3.5f),
                wingCube(s, true, true), wingCube(s, true, false));
        arm.child(name + "f", PartPose.offset(ARM * s, 0f, 0f),
                wingCube(s, false, true), wingCube(s, false, false));
    }

    /**
     * Кости (bones=true) или перепонки (bones=false). arm=true — плечо, false — предплечье с «пальцами».
     * Левое крыло тянется в +X, правое зеркально.
     */
    private static CubeListBuilder wingCube(float s, boolean arm, boolean bones) {
        CubeListBuilder b = cb();
        if (arm) {
            if (bones) {
                addX(b, s, 0f, ARM, -1.3f, 2.6f, -1.3f, 2.6f);
            } else {
                addX(b, s, 0.4f, ARM, 1.3f, WING_H[0], -0.25f, 0.5f);
            }
            return b;
        }
        float third = FORE / 3f;
        if (bones) {
            addX(b, s, 0f, FORE, -1.1f, 2.2f, -1.1f, 2.2f);
            for (int i = 0; i < 3; i++) {
                float x = third * (i + 1) - 0.9f;
                float len = WING_H[1 + i] + 1.4f;
                int steps = 6;
                float seg = len / steps;
                for (int j = 0; j < steps; j++) {
                    float shift = j * 0.5f;
                    addX(b, s, x + shift, x + shift + 1.0f, 1.0f + j * seg, seg + 0.15f, -0.6f, 1.2f);
                }
            }
        } else {
            for (int i = 0; i < 3; i++) {
                addX(b, s, third * i, third * (i + 1), 1.2f, WING_H[1 + i], -0.25f, 0.5f);
            }
        }
        return b;
    }

    private static void addX(CubeListBuilder b, float s, float x0, float x1, float y, float h, float z, float d) {
        if (s > 0) {
            b.addBox(x0, y, z, x1 - x0, h, d);
        } else {
            b.addBox(-x1, y, z, x1 - x0, h, d);
        }
    }

    // ============================================================== анимация

    /**
     * @param limbPos     «фаза» ходьбы (растёт при движении)
     * @param limbSpeed   скорость ходьбы 0..1
     * @param airborne    в воздухе (полёт, прыжок)
     * @param sprinting   бег
     * @param netHeadYaw  поворот головы относительно тела, градусы
     * @param headPitch   наклон головы, градусы (вниз положительный)
     * @param hSpeed      горизонтальная скорость, блоков/тик
     * @param vy          вертикальная скорость, блоков/тик
     */
    public void animate(float age, float limbPos, float limbSpeed, boolean airborne, boolean sprinting,
                        float netHeadYaw, float headPitch, double hSpeed, double vy) {
        float moving = Mth.clamp(limbSpeed, 0f, 1f);
        float phase = limbPos * 0.9f;
        float bodyPitch;
        float armZ;
        float foreZ;
        float roll;
        float sweep;

        if (airborne) {
            float glide = (float) Mth.clamp((hSpeed - 0.25) * 4.0, 0.0, 1.0);
            bodyPitch = (float) Mth.clamp(hSpeed * 1.1 - vy * 0.7, -0.45, 0.8);
            body.offsetY(Mth.sin(age * 0.15f) * 0.8f);
            body.rot(bodyPitch, 0f, 0f);
            // ноги подобраны под брюхо
            for (int i = 0; i < 4; i++) {
                float sway = Mth.sin(age * 0.12f + i) * 0.06f;
                legs[i][0].rot(0.55f + sway, 0f, 0f);
                legs[i][1].rot(0.95f, 0f, 0f);
                legs[i][2].rot(-0.6f, 0f, 0f);
            }
            float freq = vy > 0.08 ? 0.5f : 0.38f;
            float amplitude = 0.75f * (1f - 0.65f * glide);
            roll = 0.25f;
            armZ = -0.1f + Mth.sin(age * freq) * amplitude;
            foreZ = 0.15f + Mth.sin(age * freq - 1.0f) * 0.5f * (1f - 0.5f * glide);
            sweep = -0.2f;
        } else {
            bodyPitch = sprinting ? 0.08f * moving : 0f;
            body.offsetY(Mth.sin(phase * 2f) * 0.5f * moving);
            body.rot(bodyPitch, Mth.sin(phase) * 0.04f * moving, 0f);
            float amp = Mth.clamp(moving * 1.3f, 0f, sprinting ? 0.95f : 0.8f);
            for (int i = 0; i < 4; i++) {
                // диагональный шаг: передняя левая вместе с задней правой
                float ph = phase + (i == 0 || i == 3 ? 0f : Mth.PI);
                float upper = amp * Mth.sin(ph);
                float lower = amp * 1.1f * Math.max(0f, -Mth.cos(ph));
                float foot = -(upper + lower) * 0.85f;
                legs[i][0].rot(upper, 0f, 0f);
                legs[i][1].rot(lower, 0f, 0f);
                legs[i][2].rot(foot, 0f, 0f);
            }
            if (sprinting && moving > 0.5f) {
                roll = 0.9f;
                armZ = -0.7f;
                sweep = -0.6f;
                foreZ = -0.1f;
            } else {
                roll = 1.25f;
                armZ = -0.95f + Mth.sin(age * 0.07f) * 0.04f;
                sweep = -0.35f;
                foreZ = -0.3f;
            }
        }

        wingL.rot(roll, sweep, armZ);
        wingR.rot(roll, -sweep, -armZ);
        wingLFore.rot(0f, 0f, foreZ);
        wingRFore.rot(0f, 0f, -foreZ);

        // шея и голова: смотрят туда же, куда игрок, и держатся ровно, даже когда тело наклонено
        float yaw = Mth.clamp(netHeadYaw, -75f, 75f) * Mth.DEG_TO_RAD;
        float pitch = headPitch * Mth.DEG_TO_RAD;
        float breathe = Mth.sin(age * 0.06f) * 0.03f;
        neck[0].rot(-0.85f - bodyPitch * 0.6f + breathe, yaw * 0.2f, 0f);
        neck[1].rot(-0.40f - bodyPitch * 0.3f + pitch * 0.15f, yaw * 0.2f, 0f);
        neck[2].rot(-0.05f + pitch * 0.2f, yaw * 0.2f, 0f);
        neck[3].rot(0.20f + pitch * 0.25f, yaw * 0.2f, 0f);
        head.rot(0.9f + pitch * 0.4f - bodyPitch * 0.1f, yaw * 0.2f, 0f);
        jaw.rot(0.05f + Mth.sin(age * 0.05f) * 0.02f, 0f, 0f);

        // хвост: волной, сильнее при движении
        float[] tailLift = {0.05f, 0.08f, 0.12f, 0.25f, 0.4f, 0.5f};
        for (int i = 0; i < 6; i++) {
            float wave = Mth.sin(age * 0.09f - i * 0.6f) * (0.10f + 0.12f * moving);
            float gait = -Mth.sin(phase) * 0.12f * moving * (i < 3 ? 1f : 0.5f);
            float lift = tailLift[i] + (airborne ? -bodyPitch * 0.12f : 0f);
            tail[i].rot(lift, wave + gait, 0f);
        }
    }

    // ================================================================ рендер

    /** Рисует одно из четырёх деревьев (BASE, ACCENT, WHITE, GLOW). */
    public void render(int tree, PoseStack pose, VertexConsumer buffer, int light, int color) {
        root.getChild(TREE_NAMES[tree]).render(pose, buffer, light, OverlayTexture.NO_OVERLAY, color);
    }
}
