package com.dragonform.client;

import com.dragonform.ModAttachments;
import com.dragonform.data.DragonData;
import com.dragonform.data.Form;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * Дорисовывает на модели игрока драконью чешую, рога, крылья и хвост.
 * Получеловек: полупрозрачная чешуя и уменьшенные крылья. Дракон: сплошная чешуя, крылья крупнее.
 */
public class DragonLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private final DragonFeatures features;

    public DragonLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent,
                       EntityModelSet models) {
        super(parent);
        this.features = new DragonFeatures(models.bakeLayer(DragonFeatures.LAYER));
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        DragonData data = player.getData(ModAttachments.DRAGON);
        Form form = data.formEnum();
        if (form == Form.HUMAN || player.isSpectator()) return;

        boolean dragon = form == Form.DRAGON;
        int primary = 0xFF000000 | data.primary();
        int secondary = 0xFF000000 | data.secondary();

        if (!player.isInvisible()) {
            int alpha = dragon ? 255 : 150;
            VertexConsumer skin = buffers.getBuffer(RenderType.entityTranslucent(DragonFeatures.TEXTURE));
            getParentModel().renderToBuffer(pose, skin, light, OverlayTexture.NO_OVERLAY, (alpha << 24) | data.primary());
        }

        VertexConsumer solid = buffers.getBuffer(RenderType.entityCutoutNoCull(DragonFeatures.TEXTURE));
        boolean airborne = !player.onGround() && !player.isInWater();
        features.animate(ageInTicks, airborne, data.wings(), data.tail());

        pose.pushPose();
        getParentModel().head.translateAndRotate(pose);
        features.renderHorns(data.horns(), pose, solid, light, secondary);
        pose.popPose();

        float s = dragon ? 1.15f : 0.8f;
        pose.pushPose();
        getParentModel().body.translateAndRotate(pose);
        pose.scale(s, s, s);
        features.renderWingBones(data.wings(), pose, solid, light, primary);
        features.renderWingMembranes(data.wings(), pose, solid, light, secondary);
        features.renderTail(data.tail(), pose, solid, light, primary);
        pose.popPose();
    }
}
