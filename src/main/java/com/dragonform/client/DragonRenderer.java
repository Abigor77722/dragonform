package com.dragonform.client;

import com.dragonform.data.DragonData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Рисует полноценного четвероногого дракона вместо модели игрока. */
public final class DragonRenderer {
    private static DragonBody model;

    private DragonRenderer() {}

    private static DragonBody model() {
        if (model == null) {
            model = new DragonBody(Minecraft.getInstance().getEntityModels().bakeLayer(DragonBody.LAYER));
        }
        return model;
    }

    /** Вызывается при перезагрузке ресурсов, чтобы модель пересоздалась. */
    public static void reset() {
        model = null;
    }

    public static void render(AbstractClientPlayer player, DragonData data, PoseStack ps,
                              MultiBufferSource buffers, int light, float pt) {
        DragonMesh m = DragonMesh.get();
        if (m == null) return;
        float bodyYaw = Mth.rotLerp(pt, player.yBodyRotO, player.yBodyRot);
        float headYaw = Mth.rotLerp(pt, player.yHeadRotO, player.yHeadRot);
        float netHeadYaw = Mth.clamp(Mth.wrapDegrees(headYaw - bodyYaw), -70f, 70f);
        float headPitch = Mth.lerp(pt, player.xRotO, player.getXRot());
        float age = player.tickCount + pt;
        float limbPos = player.walkAnimation.position(pt);
        float moving = Math.min(1f, player.walkAnimation.speed(pt));
        boolean airborne = !player.onGround() && !player.isInWater() && !player.onClimbable();
        boolean sprint = player.isSprinting();
        Vec3 v = player.getDeltaMovement();
        double hSpeed = Math.sqrt(v.x * v.x + v.z * v.z);

        m.resetPose();
        float bodyPitch = 0f;
        float bodyRoll = 0f;
        float bodyYawSway = 0f;
        float bob = 0f;
        float phase = limbPos * 0.7f;
        float idle = Mth.sin(age * 0.06f);
        if (airborne) {
            float glide = (float) Mth.clamp((hSpeed - 0.25) * 4.0, 0.0, 1.0);
            bodyPitch = (float) Mth.clamp(hSpeed * 1.1 - v.y * 0.7, -0.45, 0.8);
            float freq = v.y > 0.08 ? 0.5f : 0.36f;
            float amp = 1f - 0.7f * glide;
            float flap = Mth.sin(age * freq);
            m.wingFlap = (-0.15f - 0.45f * (1f + flap)) * amp - 0.05f;
            m.wingElbow = -0.5f * Mth.sin(age * freq - 0.9f) * amp;
            m.wingSweep = -0.3f;
            bob = Mth.sin(age * 0.15f) * 0.01f;
            for (int i = 0; i < 4; i++) {
                m.legSwing[i] = 0.7f + Mth.sin(age * 0.12f + i) * 0.06f;
                m.legLift[i] = 0.06f;
            }
            m.neckPitch = -bodyPitch * 0.7f + headPitch * Mth.DEG_TO_RAD * 0.4f;
            bodyRoll = Mth.sin(age * freq) * 0.03f * amp;
        } else {
            float amp = Mth.clamp(moving * (sprint ? 1.6f : 1.2f), 0f, sprint ? 0.85f : 0.55f);
            // ползущий шаг: лапы поднимаются по очереди (передняя, правая, задняя, левая)
            float[] offs = {0f, Mth.PI * 1.5f, Mth.PI * 0.5f, Mth.PI};
            for (int i = 0; i < 4; i++) {
                float ph = phase + offs[i];
                m.legSwing[i] = amp * Mth.sin(ph);
                m.legLift[i] = (sprint ? 0.07f : 0.05f) * moving * Math.max(0f, Mth.cos(ph));
            }
            bob = Mth.sin(phase * 2f) * (sprint ? 0.012f : 0.008f) * moving;
            bodyRoll = Mth.sin(phase) * (sprint ? 0.05f : 0.035f) * moving;
            bodyYawSway = Mth.sin(phase + 1f) * 0.04f * moving;
            if (sprint && moving > 0.5f) {
                bodyPitch = 0.14f;
                m.wingFlap = -0.5f + Mth.sin(phase * 2f) * 0.1f;
                m.wingSweep = 0.35f;
                m.wingElbow = 0.25f;
            } else {
                m.wingFlap = idle * 0.05f - 0.12f * moving + Mth.sin(phase * 2f) * 0.05f * moving;
                m.wingElbow = Mth.sin(age * 0.06f + 1f) * 0.06f;
                m.wingSweep = 0.05f * moving;
            }
            m.neckPitch = headPitch * Mth.DEG_TO_RAD * 0.45f - bodyPitch * 0.5f + idle * 0.03f
                    + Mth.sin(phase * 2f + 0.8f) * 0.07f * moving + (sprint ? 0.1f * moving : 0f);
        }
        m.neckYaw = -netHeadYaw * Mth.DEG_TO_RAD * 0.8f - bodyYawSway * 1.5f;
        m.tailAmp = 0.10f + 0.16f * moving;
        m.tailPhase = age * 0.1f + phase * moving * 2f;
        m.pose();

        ps.pushPose();
        float s = player.getScale() * 2.4f;
        ps.scale(s, s, s);
        ps.mulPose(Axis.YP.rotationDegrees(-bodyYaw));
        ps.translate(0f, bob, 0f);
        ps.translate(0f, 0.3f, 0f);
        ps.mulPose(Axis.XP.rotation(bodyPitch));
        ps.mulPose(Axis.ZP.rotation(bodyRoll));
        ps.mulPose(Axis.YP.rotation(bodyYawSway));
        ps.translate(0f, -0.3f, 0f);

        if (!player.isInvisible()) {
            int primary = 0xFF000000 | data.primary();
            int secondary = 0xFF000000 | data.secondary();
            int eyes = 0xFF000000 | data.eyes();
            VertexConsumer solid = buffers.getBuffer(RenderType.entityCutoutNoCull(DragonBody.EYE));
            m.render(ps, solid, false, light, primary, secondary, secondary, 0xFFEFEBDD, eyes);
            VertexConsumer glow = buffers.getBuffer(RenderType.eyes(DragonBody.EYE));
            m.render(ps, glow, true, light, primary, secondary, secondary, 0xFFEFEBDD, eyes);
        }
        ps.popPose();

        renderName(player, ps, buffers, light);
    }

    private static void renderName(AbstractClientPlayer player, PoseStack ps, MultiBufferSource buffers, int light) {
        Minecraft mc = Minecraft.getInstance();
        if (player == mc.getCameraEntity() || player.isInvisibleTo(mc.player) || player.isCrouching()) return;
        Component name = player.getDisplayName();
        ps.pushPose();
        ps.translate(0f, player.getBbHeight() * 1.0f + 0.9f, 0f);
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
