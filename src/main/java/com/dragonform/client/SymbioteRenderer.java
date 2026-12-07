package com.dragonform.client;

import com.dragonform.DragonFormMod;
import com.dragonform.data.DragonData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Рисует симбиота вместо игрока: сутулое чёрное тело, большая пасть с зубами, светящиеся глаза
 * и щупальца, которые покачиваются, хватают цель и хлещут вокруг.
 * Всё собрано из кубиков прямо в коде, текстура нужна только белая.
 */
public final class SymbioteRenderer {
    public static final ResourceLocation WHITE = DragonFormMod.id("textures/entity/white.png");
    private static final int FULL = 0xF000F0;
    private static final int K = 9;
    private static final float SEG = 0.27f;
    private static final int TOOTH = 0xFFEDEDE6;

    private SymbioteRenderer() {}

    private static final class Draw {
        final PoseStack ps;
        final VertexConsumer vc;
        final int light;

        Draw(PoseStack ps, VertexConsumer vc, int light) {
            this.ps = ps;
            this.vc = vc;
            this.light = light;
        }

        void box(int rgb, float x0, float y0, float z0, float x1, float y1, float z1) {
            box(rgb, light, x0, y0, z0, x1, y1, z1);
        }

        void box(int rgb, int lt, float x0, float y0, float z0, float x1, float y1, float z1) {
            PoseStack.Pose p = ps.last();
            int r = (rgb >> 16) & 0xFF;
            int g = (rgb >> 8) & 0xFF;
            int b = rgb & 0xFF;
            quad(p, r, g, b, lt, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0, 0, 1);
            quad(p, r, g, b, lt, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0, 0, -1);
            quad(p, r, g, b, lt, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1, 0, 0);
            quad(p, r, g, b, lt, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1, 0, 0);
            quad(p, r, g, b, lt, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0, 1, 0);
            quad(p, r, g, b, lt, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0, -1, 0);
        }

        private void quad(PoseStack.Pose p, int r, int g, int b, int lt,
                          float ax, float ay, float az, float bx, float by, float bz,
                          float cx, float cy, float cz, float dx, float dy, float dz,
                          float nx, float ny, float nz) {
            vertex(p, r, g, b, lt, ax, ay, az, nx, ny, nz);
            vertex(p, r, g, b, lt, bx, by, bz, nx, ny, nz);
            vertex(p, r, g, b, lt, cx, cy, cz, nx, ny, nz);
            vertex(p, r, g, b, lt, dx, dy, dz, nx, ny, nz);
        }

        private void vertex(PoseStack.Pose p, int r, int g, int b, int lt,
                            float x, float y, float z, float nx, float ny, float nz) {
            vc.addVertex(p, x, y, z).setColor(r, g, b, 255).setUv(0.5f, 0.5f)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(lt).setNormal(p, nx, ny, nz);
        }

        /** Цилиндр-кубик от точки a к точке b. */
        void seg(int rgb, Vector3f a, Vector3f b, float r) {
            float dx = b.x - a.x;
            float dy = b.y - a.y;
            float dz = b.z - a.z;
            float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
            if (len < 1e-4f) return;
            ps.pushPose();
            ps.translate(a.x, a.y, a.z);
            ps.mulPose(new Quaternionf().rotationTo(0f, 1f, 0f, dx / len, dy / len, dz / len));
            box(rgb, -r, 0f, -r, r, len + 0.02f, r);
            ps.popPose();
        }
    }

    public static void render(AbstractClientPlayer player, DragonData data, PoseStack ps,
                              MultiBufferSource buffers, int light, float pt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float bodyYaw = Mth.rotLerp(pt, player.yBodyRotO, player.yBodyRot);
        float headYaw = Mth.rotLerp(pt, player.yHeadRotO, player.yHeadRot);
        float netHeadYaw = Mth.clamp(Mth.wrapDegrees(headYaw - bodyYaw), -70f, 70f);
        float headPitch = Mth.lerp(pt, player.xRotO, player.getXRot());
        float age = player.tickCount + pt;
        float limbPos = player.walkAnimation.position(pt);
        float moving = Math.min(1f, player.walkAnimation.speed(pt));
        boolean sprint = player.isSprinting();
        boolean air = !player.onGround() && !player.isInWater();
        long now = mc.level.getGameTime();
        int grabId = ClientHooks.grabTarget(player.getId(), now);
        Entity target = grabId >= 0 ? mc.level.getEntity(grabId) : null;
        float lash = ClientHooks.lashProgress(player.getId(), now, pt);
        boolean feeding = target != null;

        int body = data.primary() & 0xFFFFFF;
        int accent = data.secondary() & 0xFFFFFF;
        int eyes = data.eyes() & 0xFFFFFF;
        int n = data.tentacleCount();

        float lean = 0.28f + (sprint ? 0.25f * moving : 0f) + (air ? 0.1f : 0f) + (feeding ? 0.12f : 0f);
        float gait = limbPos * 0.6662f;
        float stride = (sprint ? 1.25f : 0.9f) * moving;
        float bob = -Math.abs(Mth.sin(gait)) * (sprint ? 0.07f : 0.045f) * moving;
        float twist = Mth.cos(gait) * (sprint ? 0.2f : 0.12f) * moving;
        float roll = Mth.sin(gait) * (sprint ? 0.07f : 0.045f) * moving;

        ps.pushPose();
        float s = player.getScale();
        ps.scale(s, s, s);
        ps.mulPose(Axis.YP.rotationDegrees(-bodyYaw));

        if (!player.isInvisible()) {
            VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
            Draw d = new Draw(ps, vc, light);

            // ----- ноги
            for (int side = -1; side <= 1; side += 2) {
                float phi = gait + (side > 0 ? 0f : Mth.PI);
                float sw = Mth.cos(phi) * stride;
                float lift = Math.max(0f, Mth.sin(phi)) * moving;
                ps.pushPose();
                ps.translate(side * 0.2f + Mth.sin(phi) * 0.03f * moving, 0.95f + bob, 0f);
                float upper = -0.4f + sw * 0.85f;
                ps.mulPose(Axis.XP.rotation(upper));
                d.box(body, -0.14f, -0.5f, -0.14f, 0.14f, 0.03f, 0.14f);
                ps.translate(0f, -0.5f, 0f);
                float knee = 0.8f + lift * (sprint ? 1.1f : 0.8f) + Math.max(0f, -sw) * 0.25f;
                ps.mulPose(Axis.XP.rotation(knee));
                d.box(body, -0.1f, -0.5f, -0.1f, 0.1f, 0.03f, 0.1f);
                ps.translate(0f, -0.5f, 0f);
                ps.mulPose(Axis.XP.rotation(-(upper + knee) + lift * 0.45f));
                d.box(body, -0.12f, -0.06f, -0.08f, 0.12f, 0.04f, 0.4f);
                for (int c = -1; c <= 1; c++) {
                    d.box(TOOTH, c * 0.075f - 0.025f, -0.04f, 0.36f, c * 0.075f + 0.025f, 0.02f, 0.56f);
                }
                ps.popPose();
            }

            // ----- торс
            ps.pushPose();
            ps.translate(0f, 0.95f + bob, 0f);
            ps.mulPose(Axis.XP.rotation(lean));
            ps.mulPose(Axis.YP.rotation(twist));
            ps.mulPose(Axis.ZP.rotation(roll));
            float breath = Mth.sin(age * 0.08f) * 0.01f;
            d.box(body, -0.27f, 0f, -0.2f, 0.27f, 0.35f, 0.2f);
            d.box(body, -0.46f - breath, 0.3f, -0.27f, 0.46f + breath, 0.82f, 0.3f + breath);
            d.box(body, -0.6f, 0.58f, -0.2f, 0.6f, 0.9f, 0.26f);
            d.box(accent, -0.04f, 0.36f, 0.3f, 0.04f, 0.78f, 0.315f);
            d.box(accent, -0.36f, 0.5f, 0.3f, -0.2f, 0.54f, 0.315f);
            d.box(accent, 0.2f, 0.5f, 0.3f, 0.36f, 0.54f, 0.315f);
            for (int i = 0; i < 5; i++) {
                float y = 0.28f + i * 0.13f;
                d.box(accent, -0.03f, y, -0.33f, 0.03f, y + 0.09f, -0.26f);
            }

            // ----- руки
            for (int side = -1; side <= 1; side += 2) {
                ps.pushPose();
                ps.translate(side * 0.6f, 0.72f, 0.02f);
                float armSw = Mth.cos(gait + (side > 0 ? Mth.PI : 0f)) * stride;
                float armX = feeding ? -1.1f + Mth.sin(age * 0.5f + side) * 0.1f
                        : -0.3f + armSw * 0.9f + Mth.sin(age * 0.05f + side) * 0.03f;
                float armZ = side * (0.18f + (lash >= 0f ? 0.9f : 0f));
                ps.mulPose(Axis.XP.rotation(armX));
                ps.mulPose(Axis.ZP.rotation(armZ));
                d.box(body, -0.12f, -0.5f, -0.12f, 0.12f, 0.1f, 0.12f);
                ps.translate(0f, -0.5f, 0f);
                ps.mulPose(Axis.XP.rotation(-0.55f - (feeding ? 0.3f : 0f) - Math.max(0f, armSw) * 0.7f));
                d.box(body, -0.1f, -0.5f, -0.1f, 0.1f, 0.03f, 0.1f);
                d.box(body, -0.14f, -0.66f, -0.13f, 0.14f, -0.48f, 0.13f);
                for (int c = -1; c <= 1; c++) {
                    d.box(TOOTH, c * 0.08f - 0.02f, -0.88f, 0.0f, c * 0.08f + 0.02f, -0.64f, 0.05f);
                }
                ps.popPose();
            }

            // ----- голова
            ps.pushPose();
            ps.translate(0f, 0.82f, 0.1f);
            ps.mulPose(Axis.XP.rotation(-lean * 0.7f + headPitch * Mth.DEG_TO_RAD * 0.6f + (feeding ? 0.2f : 0f)));
            ps.mulPose(Axis.YP.rotation(-netHeadYaw * Mth.DEG_TO_RAD - twist * 0.8f));
            d.box(body, -0.16f, -0.1f, -0.12f, 0.16f, 0.14f, 0.14f);
            d.box(body, -0.27f, 0.12f, -0.26f, 0.27f, 0.58f, 0.3f);
            d.box(body, -0.28f, 0.46f, 0.16f, 0.28f, 0.6f, 0.34f);
            d.box(body, -0.26f, 0.14f, 0.0f, 0.26f, 0.26f, 0.5f);
            for (int side = -1; side <= 1; side += 2) {
                ps.pushPose();
                ps.translate(side * 0.14f, 0.38f, 0.305f);
                ps.mulPose(Axis.ZP.rotation(side * 0.45f));
                d.box(0xFF000000 | eyes, FULL, -0.11f, -0.04f, -0.015f, 0.11f, 0.04f, 0.02f);
                ps.popPose();
            }
            // верхние зубы
            for (int i = 0; i < 7; i++) {
                float x = -0.21f + i * 0.07f;
                d.box(TOOTH, x - 0.02f, 0.05f, 0.455f, x + 0.02f, 0.14f, 0.49f);
            }
            for (int side = -1; side <= 1; side += 2) {
                for (int i = 0; i < 4; i++) {
                    float z = 0.08f + i * 0.11f;
                    d.box(TOOTH, side * 0.25f - 0.02f, 0.07f, z, side * 0.25f + 0.02f, 0.14f, z + 0.04f);
                }
                d.box(TOOTH, side * 0.15f - 0.025f, -0.05f, 0.45f, side * 0.15f + 0.025f, 0.14f, 0.5f);
            }
            // нижняя челюсть
            float open = feeding ? 0.65f + Mth.sin(age * 1.4f) * 0.18f
                    : (lash >= 0f ? 0.75f : 0.1f + Mth.sin(age * 0.07f) * 0.04f);
            ps.pushPose();
            ps.translate(0f, 0.14f, 0f);
            ps.mulPose(Axis.XP.rotation(open));
            d.box(body, -0.24f, -0.12f, 0f, 0.24f, 0f, 0.48f);
            for (int i = 0; i < 7; i++) {
                float x = -0.2f + i * 0.067f;
                d.box(TOOTH, x - 0.02f, 0f, 0.43f, x + 0.02f, 0.09f, 0.47f);
            }
            for (int side = -1; side <= 1; side += 2) {
                for (int i = 0; i < 4; i++) {
                    float z = 0.06f + i * 0.11f;
                    d.box(TOOTH, side * 0.22f - 0.02f, 0f, z, side * 0.22f + 0.02f, 0.07f, z + 0.04f);
                }
            }
            float tongue = 0.32f + (feeding ? 0.3f + Mth.sin(age * 0.9f) * 0.1f : 0f) + (lash >= 0f ? 0.25f : 0f);
            d.box(accent, -0.05f, 0.0f, 0.05f, 0.05f, 0.035f, 0.05f + tongue);
            ps.popPose();
            ps.popPose();

            // ----- щупальца
            Vector3f[] pts = new Vector3f[K];
            for (int i = 0; i < K; i++) pts[i] = new Vector3f();
            Vector3f targetLocal = null;
            if (target != null) {
                Vec3 tp = target.getPosition(pt).add(0, target.getBbHeight() * 0.5, 0);
                Vec3 pp = player.getPosition(pt);
                Vector3f v = new Vector3f((float) (tp.x - pp.x), (float) (tp.y - pp.y), (float) (tp.z - pp.z));
                v.mul(1f / s);
                v.rotateY((float) Math.toRadians(bodyYaw));
                v.sub(0f, 0.95f + bob, 0f);
                v.rotateX(-lean);
                float len = v.length();
                if (len > 2.2f) v.mul(2.2f / len);
                targetLocal = v;
            }
            int grabbers = Math.min(n, 4);
            for (int i = 0; i < n; i++) {
                int row = i / 2;
                int side = (i % 2 == 0) ? 1 : -1;
                Vector3f base = new Vector3f(side * (0.12f + 0.13f * row), 0.45f + 0.1f * row, -0.28f);
                float phase = i * 1.9f;
                if (lash >= 0f) {
                    float a0 = i * 0.8f + lash * 7.5f;
                    pts[0].set(base);
                    for (int j = 1; j < K; j++) {
                        float a = a0 - j * 0.2f;
                        float r = j * SEG * 1.15f;
                        pts[j].set(base.x + Mth.cos(a) * r, base.y + 0.05f * j - 0.01f * j * j * 0.3f,
                                base.z + Mth.sin(a) * r);
                    }
                } else if (targetLocal != null && i < grabbers) {
                    Vector3f p1 = new Vector3f(base).add(side * 0.6f, 0.9f, -0.1f);
                    Vector3f p2 = new Vector3f(targetLocal).add(side * 0.15f, 0.7f, -0.2f);
                    for (int j = 0; j < K; j++) {
                        float t = j / (float) (K - 1);
                        float u = 1f - t;
                        float b0 = u * u * u;
                        float b1 = 3f * u * u * t;
                        float b2 = 3f * u * t * t;
                        float b3 = t * t * t;
                        float wob = Mth.sin(age * 0.8f + j * 0.9f + phase) * 0.03f * Mth.sin(t * Mth.PI);
                        pts[j].set(b0 * base.x + b1 * p1.x + b2 * p2.x + b3 * targetLocal.x + wob,
                                b0 * base.y + b1 * p1.y + b2 * p2.y + b3 * targetLocal.y + wob,
                                b0 * base.z + b1 * p1.z + b2 * p2.z + b3 * targetLocal.z);
                    }
                } else {
                    float amp = (target != null ? 1.4f : 1f) + 0.5f * moving;
                    float time = age * 0.07f * (target != null ? 1.8f : 1f + 0.6f * moving);
                    float yaw = side * (0.35f + 0.25f * row);
                    float pitch = 0.75f - 0.12f * row;
                    pts[0].set(base);
                    for (int j = 1; j < K; j++) {
                        yaw += Mth.sin(time + phase - j * 0.5f) * 0.085f * amp;
                        pitch += Mth.cos(time * 0.8f + phase * 1.3f - j * 0.4f) * 0.06f * amp - 0.09f;
                        pitch = Mth.clamp(pitch, -1.2f, 1.4f);
                        float cp = Mth.cos(pitch);
                        pts[j].set(pts[j - 1]).add(Mth.sin(yaw) * cp * SEG, Mth.sin(pitch) * SEG, -Mth.cos(yaw) * cp * SEG);
                    }
                }
                for (int j = 0; j < K - 1; j++) {
                    float r = 0.06f * (1f - j / (float) (K - 1) * 0.65f) + 0.012f;
                    d.seg(j >= K - 4 ? accent : body, pts[j], pts[j + 1], r);
                }
            }
            ps.popPose();
        }
        ps.popPose();

        renderName(player, ps, buffers, light);
    }

    private static void renderName(AbstractClientPlayer player, PoseStack ps, MultiBufferSource buffers, int light) {
        Minecraft mc = Minecraft.getInstance();
        if (player == mc.getCameraEntity() || player.isInvisibleTo(mc.player) || player.isCrouching()) return;
        Component name = player.getDisplayName();
        ps.pushPose();
        ps.translate(0f, player.getBbHeight() + 0.5f, 0f);
        ps.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        ps.scale(-0.025f, -0.025f, 0.025f);
        Matrix4f mat = ps.last().pose();
        Font font = mc.font;
        float x = -font.width(name) / 2f;
        int bg = (int) (mc.options.getBackgroundOpacity(0.25f) * 255f) << 24;
        font.drawInBatch(name, x, 0, 0x20FFFFFF, false, mat, buffers, Font.DisplayMode.SEE_THROUGH, bg, light);
        font.drawInBatch(name, x, 0, 0xFFFFFFFF, false, mat, buffers, Font.DisplayMode.NORMAL, 0, light);
        ps.popPose();
    }
}
