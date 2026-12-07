package com.dragonform.client;

import com.dragonform.DragonFormMod;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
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
}
