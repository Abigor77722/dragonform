package com.dragonform.network;

import com.dragonform.client.ClientHooks;
import com.dragonform.server.FormManager;
import com.dragonform.server.Spells;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class Net {
    private Net() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(Payloads.Action.TYPE, Payloads.Action.CODEC, Net::onAction);
        registrar.playToServer(Payloads.Customize.TYPE, Payloads.Customize.CODEC, Net::onCustomize);
        registrar.playToClient(Payloads.Sync.TYPE, Payloads.Sync.CODEC, (payload, ctx) -> ClientHooks.onSync(payload));
        registrar.playToClient(Payloads.Fx.TYPE, Payloads.Fx.CODEC, (payload, ctx) -> ClientHooks.onFx(payload));
    }

    private static void onAction(Payloads.Action payload, IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer player)) return;
        switch (payload.id()) {
            case 0 -> FormManager.cycleForm(player);
            case 1 -> Spells.cast(player, false);
            case 2 -> Spells.cast(player, true);
            default -> { }
        }
    }

    private static void onCustomize(Payloads.Customize payload, IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer player)) return;
        FormManager.set(player, payload.data().sanitized());
    }
}
