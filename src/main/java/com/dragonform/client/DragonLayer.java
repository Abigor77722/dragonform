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
 * Дорисовывает на модели игрока драконий облик: тёмную чешую, цветные пятна, светящиеся глаза,
 * корону рогов, шипы, крылья, хвост и когти. Форма «дракон» дополнительно получает морду и плавники
 * и крупнее крылья.
 */
public class DragonLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final int CLAW_COLOR = 0xFFEDE6DC;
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
        if (form != Form.HYBRID || player.isSpectator()) return;

        boolean dragon = form == Form.DRAGON;
        int primary = 0xFF000000 | data.primary();
        int secondary = 0xFF000000 | data.secondary();

        if (!player.isInvisible()) {
            // 1. тёмная чешуя по всему телу
            VertexConsumer skin = buffers.getBuffer(RenderType.entityTranslucent(DragonFeatures.TEXTURE));
            getParentModel().renderToBuffer(pose, skin, light, OverlayTexture.NO_OVERLAY, primary);
            // 2. цветные пятна поверх
            VertexConsumer patches = buffers.getBuffer(RenderType.entityTranslucent(DragonFeatures.PATCHES));
            getParentModel().renderToBuffer(pose, patches, light, OverlayTexture.NO_OVERLAY, secondary);
            // 3. светящиеся глаза
            VertexConsumer glow = buffers.getBuffer(RenderType.eyes(DragonFeatures.GLOW));
            getParentModel().renderToBuffer(pose, glow, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    0xFF000000 | data.eyes());
        }

        VertexConsumer solid = buffers.getBuffer(RenderType.entityCutoutNoCull(DragonFeatures.TEXTURE));
        boolean airborne = !player.onGround() && !player.isInWater();
        features.animate(ageInTicks, airborne, data.wings(), data.tail());

        // --- голова
        pose.pushPose();
        getParentModel().head.translateAndRotate(pose);
        if (data.horns() == 1) {
            features.renderCrownBase(pose, solid, light, primary);
            features.renderCrownTips(pose, solid, light, secondary);
        } else if (data.horns() == 2) {
            features.renderLongHorns(pose, solid, light, secondary);
        }
        if (dragon) {
            features.renderFins(pose, solid, light, secondary);
            features.renderSnout(pose, solid, light, primary);
            features.renderTeeth(pose, solid, light, TEETH_COLOR);
        }
        pose.popPose();

        // --- когти
        pose.pushPose();
        getParentModel().rightLeg.translateAndRotate(pose);
        features.renderClaws(pose, solid, light, CLAW_COLOR);
        pose.popPose();
        pose.pushPose();
        getParentModel().leftLeg.translateAndRotate(pose);
        features.renderClaws(pose, solid, light, CLAW_COLOR);
        pose.popPose();

        // --- спина: шипы, хвост, крылья
        float s = dragon ? 1.2f : 1.0f;
        pose.pushPose();
        getParentModel().body.translateAndRotate(pose);
        pose.scale(s, s, s);
        features.renderSpikes(pose, solid, light, secondary);
        features.renderTail(data.tail(), pose, solid, light, primary);
        features.renderTailAccents(data.tail(), pose, solid, light, secondary);
        features.renderWingBones(data.wings(), pose, solid, light, primary);
        VertexConsumer membrane = buffers.getBuffer(RenderType.entityTranslucent(DragonFeatures.TEXTURE));
        features.renderWingMembranes(data.wings(), pose, membrane, light, (235 << 24) | data.secondary());
        pose.popPose();
    }
}
