package com.dragonform;

import com.dragonform.network.Net;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(DragonFormMod.MODID)
public class DragonFormMod {
    public static final String MODID = "dragonform";

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }

    public DragonFormMod(IEventBus modBus) {
        ModAttachments.ATTACHMENTS.register(modBus);
        modBus.addListener(Net::register);
    }
}
