package com.dragonform.client;

import com.dragonform.ModAttachments;
import com.dragonform.network.Payloads;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;

public final class ClientHooks {
    private static final Map<Integer, long[]> GRAB = new HashMap<>();
    private static final Map<Integer, Long> LASH = new HashMap<>();

    private ClientHooks() {}

    public static void onSync(Payloads.Sync payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity entity = mc.level.getEntity(payload.entityId());
        if (entity instanceof Player player) {
            player.setData(ModAttachments.DRAGON, payload.data());
        }
    }

    public static void onFx(Payloads.Fx fx) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        long now = mc.level.getGameTime();
        if (fx.kind() == 1) {
            if (fx.arg() < 0) {
                GRAB.remove(fx.playerId());
            } else {
                GRAB.put(fx.playerId(), new long[]{fx.arg(), now + 6});
            }
        } else if (fx.kind() == 2) {
            LASH.put(fx.playerId(), now);
        }
    }

    /** id схваченной цели или -1. */
    public static int grabTarget(int playerId, long now) {
        long[] g = GRAB.get(playerId);
        if (g == null) return -1;
        if (now > g[1]) {
            GRAB.remove(playerId);
            return -1;
        }
        return (int) g[0];
    }

    /** Ход хлёста 0..1 или -1, если хлёста нет. */
    public static float lashProgress(int playerId, long now, float partial) {
        Long start = LASH.get(playerId);
        if (start == null) return -1f;
        float u = (now - start + partial) / 16f;
        if (u >= 1f) {
            LASH.remove(playerId);
            return -1f;
        }
        return Mth.clamp(u, 0f, 1f);
    }
}
