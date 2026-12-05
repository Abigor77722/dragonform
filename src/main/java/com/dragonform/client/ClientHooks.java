package com.dragonform.client;

import com.dragonform.ModAttachments;
import com.dragonform.network.Payloads;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

public final class ClientHooks {
    private ClientHooks() {}

    public static void onSync(Payloads.Sync payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity entity = mc.level.getEntity(payload.entityId());
        if (entity instanceof Player player) {
            player.setData(ModAttachments.DRAGON, payload.data());
        }
    }
}
