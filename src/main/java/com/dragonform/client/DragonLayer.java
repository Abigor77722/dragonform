package com.dragonform.client;

import com.dragonform.ModAttachments;
import com.dragonform.data.DragonData;
import com.dragonform.data.Form;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * Дорисовывает на модели игрока драконий облик.
 * Получеловек: полупрозрачная чешуя, рога, плавники, шипы, уменьшенные крылья и хвост.
 * Дракон: сплошная чешуя, морда с зубами, крупные крылья, светящиеся глаза и жилы.
 */
public class DragonLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final int TEETH_COLOR = 0xFFF0E8D8;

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
            // чешуя по всему телу
            int scaleAlpha = dragon ? 255 : 165;
            VertexConsumer skin = buffers.getBuffer(RenderType.entityTranslucent(DragonFeatures.TEXTURE));
            getParentModel().renderToBuffer(pose, skin, light, OverlayTexture.NO_OVERLAY, (scaleAlpha << 24) | data.primary());

            // светящиеся глаза и жилы в дополнительном цвете
            int glowAlpha = dragon ? 255 : 170;
            VertexConsumer glow = buffers.getBuffer(RenderType.eyes(DragonFeatures.GLOW));
            getParentModel().renderToBuffer(pose, glow, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    (glowAlpha << 24) | data.secondary());
        }

        VertexConsumer solid = buffers.getBuffer(RenderType.entityCutoutNoCull(DragonFeatures.TEXTURE));
        boolean airborne = !player.onGround() && !player.isInWater();
        features.animate(ageInTicks, airborne, data.wings(), data.tail());

        // --- голова
        pose.pushPose();
        getParentModel().head.translateAndRotate(pose);
        features.renderHorns(data.horns(), pose, solid, light, secondary);
        features.renderFins(pose, solid, light, secondary);
        if (dragon) {
            features.renderSnout(pose, solid, light, primary);
            features.renderTeeth(pose, solid, light, TEETH_COLOR);
        }
        pose.popPose();

        // --- спина: шипы, хвост, крылья
        float s = dragon ? 1.2f : 0.8f;
        pose.pushPose();
        getParentModel().body.translateAndRotate(pose);
        pose.scale(s, s, s);
        features.renderSpikes(pose, solid, light, secondary);
        features.renderTail(data.tail(), pose, solid, light, primary);
        features.renderWingBones(data.wings(), pose, solid, light, primary);
        VertexConsumer membrane = buffers.getBuffer(RenderType.entityTranslucent(DragonFeatures.TEXTURE));
        features.renderWingMembranes(data.wings(), pose, membrane, light, (225 << 24) | data.secondary());
        pose.popPose();
    }
}
