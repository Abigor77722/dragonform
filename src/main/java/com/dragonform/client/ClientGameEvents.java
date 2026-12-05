package com.dragonform.client;

import com.dragonform.DragonFormMod;
import com.dragonform.network.Payloads;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = DragonFormMod.MODID, value = Dist.CLIENT)
public final class ClientGameEvents {
    private ClientGameEvents() {}

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        while (ClientModEvents.FORM_KEY.consumeClick()) {
            PacketDistributor.sendToServer(new Payloads.Action(0));
        }
        while (ClientModEvents.PRIMARY_KEY.consumeClick()) {
            PacketDistributor.sendToServer(new Payloads.Action(1));
        }
        while (ClientModEvents.SPECIAL_KEY.consumeClick()) {
            PacketDistributor.sendToServer(new Payloads.Action(2));
        }
        while (ClientModEvents.CUSTOMIZE_KEY.consumeClick()) {
            if (mc.screen == null) {
                mc.setScreen(new CustomizeScreen());
            }
        }
    }
}
