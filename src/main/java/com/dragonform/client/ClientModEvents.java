package com.dragonform.client;

import com.dragonform.DragonFormMod;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = DragonFormMod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientModEvents {
    public static final String CATEGORY = "key.categories.dragonform";

    public static final KeyMapping FORM_KEY = new KeyMapping("key.dragonform.form", GLFW.GLFW_KEY_G, CATEGORY);
    public static final KeyMapping PRIMARY_KEY = new KeyMapping("key.dragonform.primary", GLFW.GLFW_KEY_R, CATEGORY);
    public static final KeyMapping SPECIAL_KEY = new KeyMapping("key.dragonform.special", GLFW.GLFW_KEY_V, CATEGORY);
    public static final KeyMapping CUSTOMIZE_KEY = new KeyMapping("key.dragonform.customize", GLFW.GLFW_KEY_K, CATEGORY);

    private ClientModEvents() {}

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(FORM_KEY);
        event.register(PRIMARY_KEY);
        event.register(SPECIAL_KEY);
        event.register(CUSTOMIZE_KEY);
    }

    @SubscribeEvent
    public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(DragonFeatures.LAYER, DragonFeatures::createLayer);
        event.registerLayerDefinition(DragonBody.LAYER, DragonBody::createLayer);
    }

    @SubscribeEvent
    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins()) {
            EntityRenderer<? extends Player> renderer = event.getSkin(skin);
            if (renderer instanceof PlayerRenderer playerRenderer) {
                playerRenderer.addLayer(new DragonLayer(playerRenderer, event.getEntityModels()));
            }
        }
    }
}
