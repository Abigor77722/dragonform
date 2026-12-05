package com.dragonform;

import com.dragonform.data.DragonData;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, DragonFormMod.MODID);

    /** Форма, стихия и внешний вид игрока. Сохраняется в мире и переживает смерть. */
    public static final Supplier<AttachmentType<DragonData>> DRAGON = ATTACHMENTS.register("dragon",
            () -> AttachmentType.builder(() -> DragonData.DEFAULT)
                    .serialize(DragonData.CODEC)
                    .copyOnDeath()
                    .build());

    private ModAttachments() {}
}
