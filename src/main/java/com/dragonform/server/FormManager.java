package com.dragonform.server;

import com.dragonform.DragonFormMod;
import com.dragonform.ModAttachments;
import com.dragonform.data.DragonData;
import com.dragonform.data.Form;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import com.dragonform.network.Payloads;

import java.util.Locale;

/** Применяет форму к игроку: размер, здоровье, урон и пассивные бонусы симбиота. */
public final class FormManager {
    private static final ResourceLocation SCALE = DragonFormMod.id("form_scale");
    private static final ResourceLocation HEALTH = DragonFormMod.id("form_health");
    private static final ResourceLocation DAMAGE = DragonFormMod.id("form_damage");
    private static final ResourceLocation ARMOR = DragonFormMod.id("form_armor");
    private static final ResourceLocation STEP = DragonFormMod.id("form_step");
    private static final ResourceLocation JUMP = DragonFormMod.id("form_jump");
    private static final ResourceLocation FALL = DragonFormMod.id("form_fall");
    private static final ResourceLocation REACH_BLOCK = DragonFormMod.id("form_reach_block");
    private static final ResourceLocation REACH_ENTITY = DragonFormMod.id("form_reach_entity");
    private static final ResourceLocation SPEED = DragonFormMod.id("form_speed");

    private FormManager() {}

    public static DragonData get(Player player) {
        return player.getData(ModAttachments.DRAGON);
    }

    public static void set(ServerPlayer player, DragonData data) {
        player.setData(ModAttachments.DRAGON, data.sanitized());
        apply(player);
        sync(player);
    }

    public static void cycleForm(ServerPlayer player) {
        DragonData data = get(player);
        Form next = data.formEnum().next();
        set(player, data.withForm(next));

        ServerLevel level = player.serverLevel();
        level.playSound(null, player.blockPosition(), SoundEvents.SLIME_ATTACK, SoundSource.PLAYERS, 1.0f, 0.6f);
        Spells.transformBurst(player);
        player.displayClientMessage(Component.translatable("msg.dragonform.form_changed",
                Component.translatable("form.dragonform." + next.name().toLowerCase(Locale.ROOT))), true);
    }

    /** Отправляет данные игрока ему самому и всем, кто его видит. */
    public static void sync(ServerPlayer player) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new Payloads.Sync(player.getId(), get(player)));
    }

    /** Пересчитывает атрибуты под текущую форму. */
    public static void apply(ServerPlayer player) {
        DragonData data = get(player);
        boolean sym = data.formEnum() == Form.SYMBIOTE;

        modify(player, Attributes.SCALE, SCALE, sym ? 1.25 * data.size() - 1.0 : 0);
        modify(player, Attributes.MAX_HEALTH, HEALTH, sym ? 10 : 0);
        modify(player, Attributes.ATTACK_DAMAGE, DAMAGE, sym ? 3 : 0);
        modify(player, Attributes.ARMOR, ARMOR, sym ? 4 : 0);
        modify(player, Attributes.STEP_HEIGHT, STEP, sym ? 0.6 : 0);
        modify(player, Attributes.JUMP_STRENGTH, JUMP, sym ? 0.1 : 0);
        modify(player, Attributes.SAFE_FALL_DISTANCE, FALL, sym ? 5 : 0);
        modify(player, Attributes.BLOCK_INTERACTION_RANGE, REACH_BLOCK, sym ? 1.5 : 0);
        modify(player, Attributes.ENTITY_INTERACTION_RANGE, REACH_ENTITY, sym ? 1.5 : 0);
        modify(player, Attributes.MOVEMENT_SPEED, SPEED, sym ? 0.012 : 0);

        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }

        // Старые версии мода давали полёт: снимаем его, если он остался.
        net.minecraft.world.entity.player.Abilities abilities = player.getAbilities();
        if (abilities.mayfly && !player.isCreative() && !player.isSpectator()) {
            abilities.mayfly = false;
            abilities.flying = false;
            abilities.setFlyingSpeed(0.05f);
            player.onUpdateAbilities();
        }
    }

    /** Пассивные бонусы симбиота, раз в секунду. */
    public static void passives(ServerPlayer player, DragonData data) {
        if (player.level().getMaxLocalRawBrightness(player.blockPosition()) < 8) {
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 300, 0, true, false, false));
        }
        if (player.getHealth() < player.getMaxHealth() * 0.4f) {
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 40, 0, true, false, false));
        }
    }

    private static void modify(ServerPlayer player, Holder<Attribute> attribute, ResourceLocation id, double amount) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) return;
        if (amount == 0) {
            instance.removeModifier(id);
        } else {
            instance.addOrReplacePermanentModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE));
        }
    }
}
