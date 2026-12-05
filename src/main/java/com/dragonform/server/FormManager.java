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

/** Применяет форму к игроку: размер, здоровье, полёт, пассивные бонусы стихии. */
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
        level.playSound(null, player.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 0.8f, 1.2f);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, player.getX(), player.getY() + player.getBbHeight() / 2,
                player.getZ(), 30, 0.6, 0.8, 0.6, 0.02);
        player.displayClientMessage(Component.translatable("msg.dragonform.form_changed",
                Component.translatable("form.dragonform." + next.name().toLowerCase(Locale.ROOT))), true);
    }

    /** Отправляет данные игрока ему самому и всем, кто его видит. */
    public static void sync(ServerPlayer player) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new Payloads.Sync(player.getId(), get(player)));
    }

    /** Пересчитывает атрибуты и способность летать под текущую форму. */
    public static void apply(ServerPlayer player) {
        DragonData data = get(player);
        Form form = data.formEnum();

        double scale = switch (form) {
            case HUMAN -> 1.0;
            case HYBRID -> 1.1 * data.size();
            case DRAGON -> 2.0 * data.size();
        };

        modify(player, Attributes.SCALE, SCALE, scale - 1.0);
        modify(player, Attributes.MAX_HEALTH, HEALTH, pick(form, 0, 4, 20));
        modify(player, Attributes.ATTACK_DAMAGE, DAMAGE, pick(form, 0, 2, 5));
        modify(player, Attributes.ARMOR, ARMOR, pick(form, 0, 3, 6));
        modify(player, Attributes.STEP_HEIGHT, STEP, pick(form, 0, 0.4, 1.0));
        modify(player, Attributes.JUMP_STRENGTH, JUMP, pick(form, 0, 0.15, 0.2));
        modify(player, Attributes.SAFE_FALL_DISTANCE, FALL, pick(form, 0, 6, 40));
        modify(player, Attributes.BLOCK_INTERACTION_RANGE, REACH_BLOCK, pick(form, 0, 1, 3));
        modify(player, Attributes.ENTITY_INTERACTION_RANGE, REACH_ENTITY, pick(form, 0, 1, 3));

        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }

        net.minecraft.world.entity.player.Abilities abilities = player.getAbilities();
        if (form == Form.DRAGON) {
            abilities.mayfly = true;
            abilities.setFlyingSpeed(0.1f);
            player.onUpdateAbilities();
        } else {
            abilities.setFlyingSpeed(0.05f);
            if (!player.isCreative() && !player.isSpectator()) {
                abilities.mayfly = false;
                abilities.flying = false;
            }
            player.onUpdateAbilities();
        }
    }

    /** Вызывается каждый тик для не-человеческих форм: полёт мог сброситься при смене режима игры. */
    public static void ensureFlight(ServerPlayer player, Form form) {
        net.minecraft.world.entity.player.Abilities abilities = player.getAbilities();
        if (form == Form.DRAGON && !abilities.mayfly) {
            abilities.mayfly = true;
            abilities.setFlyingSpeed(0.1f);
            player.onUpdateAbilities();
        } else if (form != Form.DRAGON && abilities.mayfly && !player.isCreative() && !player.isSpectator()) {
            abilities.mayfly = false;
            abilities.flying = false;
            player.onUpdateAbilities();
        }
    }

    /** Пассивные бонусы стихии, раз в секунду. */
    public static void passives(ServerPlayer player, DragonData data) {
        switch (data.elementEnum()) {
            case FIRE -> player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 80, 0, true, false, false));
            case POISON -> player.removeEffect(MobEffects.POISON);
            case LIGHTNING -> player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 80, 0, true, false, false));
            case LIGHT -> {
                if (player.level().isDay() && player.level().canSeeSky(player.blockPosition())) {
                    player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 80, 0, true, false, false));
                }
            }
            case DARKNESS -> player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 300, 0, true, false, false));
        }
    }

    private static double pick(Form form, double human, double hybrid, double dragon) {
        return switch (form) {
            case HUMAN -> human;
            case HYBRID -> hybrid;
            case DRAGON -> dragon;
        };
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
