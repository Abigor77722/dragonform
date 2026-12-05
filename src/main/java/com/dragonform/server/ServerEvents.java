package com.dragonform.server;

import com.dragonform.DragonFormMod;
import com.dragonform.data.DragonData;
import com.dragonform.data.Element;
import com.dragonform.data.Form;
import com.dragonform.network.Payloads;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = DragonFormMod.MODID)
public final class ServerEvents {
    private ServerEvents() {}

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            FormManager.apply(player);
            FormManager.sync(player);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            FormManager.apply(player);
            FormManager.sync(player);
        }
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            FormManager.apply(player);
            FormManager.sync(player);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        Spells.forget(event.getEntity().getUUID());
    }

    /** Когда игрок X попадает в поле зрения игрока Y, Y должен узнать внешность X. */
    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer target && event.getEntity() instanceof ServerPlayer viewer) {
            PacketDistributor.sendToPlayer(viewer, new Payloads.Sync(target.getId(), FormManager.get(target)));
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Spells.tick(player);
        DragonData data = FormManager.get(player);
        Form form = data.formEnum();
        if (form == Form.HUMAN) return;

        FormManager.ensureFlight(player, form);
        if (player.tickCount % 20 == 0) {
            FormManager.passives(player, data);
        }
        if (player.tickCount % 3 == 0) {
            Spells.aura(player, data);
        }
    }

    /** Дракон молнии не страдает от молний. */
    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        DragonData data = FormManager.get(player);
        if (data.formEnum() != Form.HUMAN
                && data.elementEnum() == Element.LIGHTNING
                && event.getSource().is(DamageTypes.LIGHTNING_BOLT)) {
            event.setCanceled(true);
        }
    }
}
