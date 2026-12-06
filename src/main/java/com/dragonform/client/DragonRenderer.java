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
        DragonBody m = model();
        float bodyYaw = Mth.rotLerp(pt, player.yBodyRotO, player.yBodyRot);
        float headYaw = Mth.rotLerp(pt, player.yHeadRotO, player.yHeadRot);
        float netHeadYaw = Mth.wrapDegrees(headYaw - bodyYaw);
        float headPitch = Mth.lerp(pt, player.xRotO, player.getXRot());
        float age = player.tickCount + pt;
        float limbPos = player.walkAnimation.position(pt);
        float limbSpeed = Math.min(1f, player.walkAnimation.speed(pt));
        boolean airborne = !player.onGround() && !player.isInWater() && !player.onClimbable();
        Vec3 v = player.getDeltaMovement();
        double hSpeed = Math.sqrt(v.x * v.x + v.z * v.z);

        m.animate(age, limbPos, limbSpeed, airborne, player.isSprinting(), netHeadYaw, headPitch, hSpeed, v.y);

        ps.pushPose();
        float s = player.getScale() * 0.85f;
        ps.scale(s, s, s);
        ps.mulPose(Axis.YP.rotationDegrees(180f - bodyYaw));
        ps.scale(-1f, -1f, 1f);
        ps.translate(0f, -1.501f, 0f);

        if (!player.isInvisible()) {
            int primary = 0xFF000000 | data.primary();
            int secondary = 0xFF000000 | data.secondary();
            int accent = 0xEB000000 | data.secondary();
            VertexConsumer c = buffers.getBuffer(RenderType.entityTranslucent(DragonBody.SCALES));
            m.render(DragonBody.BASE, ps, c, light, primary);
            VertexConsumer p = buffers.getBuffer(RenderType.entityTranslucent(DragonBody.PATCHES));
            m.render(DragonBody.BASE, ps, p, light, secondary);
            VertexConsumer a = buffers.getBuffer(RenderType.entityTranslucent(DragonBody.SCALES));
            m.render(DragonBody.ACCENT, ps, a, light, accent);
            VertexConsumer w = buffers.getBuffer(RenderType.entityCutoutNoCull(DragonBody.SCALES));
            m.render(DragonBody.WHITE, ps, w, light, 0xFFEFEBDD);
            VertexConsumer g = buffers.getBuffer(RenderType.eyes(DragonBody.EYE));
            m.render(DragonBody.GLOW, ps, g, LightTexture.FULL_BRIGHT, 0xFF000000 | data.eyes());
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
