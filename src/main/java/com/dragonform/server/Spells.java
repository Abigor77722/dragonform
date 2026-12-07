package com.dragonform.server;

import com.dragonform.data.DragonData;
import com.dragonform.data.Form;
import com.dragonform.network.Payloads;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Способности симбиота.
 * Основная (R): щупальца хватают ближайшего моба перед тобой, подтягивают к пасти и пожирают.
 * Особая (V): хлёст всеми щупальцами вокруг себя.
 */
public final class Spells {
    private static final int DEVOUR_MAX_TICKS = 100;
    private static final double DEVOUR_RANGE = 9.0;
    private static final float LASH_RADIUS = 5.5f;

    private static final class Devour {
        int age;
        int idle;
        int targetId = -1;
    }

    private static final Map<UUID, Devour> DEVOUR = new HashMap<>();
    private static final Map<UUID, long[]> COOLDOWNS = new HashMap<>(); // [основная, особая]

    private Spells() {}

    public static void forget(UUID id) {
        DEVOUR.remove(id);
        COOLDOWNS.remove(id);
    }

    public static void cast(ServerPlayer p, boolean special) {
        DragonData d = FormManager.get(p);
        if (d.formEnum() == Form.HUMAN) {
            p.displayClientMessage(Component.translatable("msg.dragonform.need_form"), true);
            return;
        }
        ServerLevel level = p.serverLevel();
        long now = level.getGameTime();
        long[] cd = COOLDOWNS.computeIfAbsent(p.getUUID(), k -> new long[2]);
        if (special) {
            if (now < cd[1]) {
                p.displayClientMessage(Component.translatable("msg.dragonform.cooldown",
                        String.format("%.1f", (cd[1] - now) / 20.0)), true);
                return;
            }
            cd[1] = now + 80;
            lash(p, level, d);
        } else {
            if (DEVOUR.containsKey(p.getUUID())) {
                stopDevour(p, level);
                return;
            }
            if (now < cd[0]) {
                p.displayClientMessage(Component.translatable("msg.dragonform.cooldown",
                        String.format("%.1f", (cd[0] - now) / 20.0)), true);
                return;
            }
            DEVOUR.put(p.getUUID(), new Devour());
            sound(level, p, SoundEvents.SLIME_SQUISH, 0.6f);
        }
    }

    public static void tick(ServerPlayer p) {
        Devour dv = DEVOUR.get(p.getUUID());
        if (dv == null) return;
        ServerLevel level = p.serverLevel();
        if (!p.isAlive() || p.isSpectator() || FormManager.get(p).formEnum() == Form.HUMAN) {
            stopDevour(p, level);
            return;
        }
        dv.age++;
        if (dv.age > DEVOUR_MAX_TICKS) {
            stopDevour(p, level);
            return;
        }

        LivingEntity target = null;
        if (dv.targetId >= 0) {
            Entity e = level.getEntity(dv.targetId);
            if (e instanceof LivingEntity le && le.isAlive() && le.distanceTo(p) < DEVOUR_RANGE + 2) {
                target = le;
            } else {
                dv.targetId = -1;
            }
        }
        if (target == null) {
            target = pickTarget(p, level);
            if (target == null) {
                if (++dv.idle > 10) stopDevour(p, level);
                return;
            }
            dv.idle = 0;
            dv.targetId = target.getId();
            sound(level, p, SoundEvents.SLIME_ATTACK, 0.7f);
        }

        Vec3 look = p.getLookAngle();
        Vec3 mouth = p.getEyePosition().add(look.scale(1.1)).add(0, -0.35, 0);
        Vec3 center = target.position().add(0, target.getBbHeight() * 0.5, 0);
        Vec3 to = mouth.subtract(center);
        double dist = to.length();
        if (dist > 0.01) {
            Vec3 pull = to.normalize().scale(Math.min(0.55, 0.12 + dist * 0.18));
            target.setDeltaMovement(pull);
            target.hurtMarked = true;
            target.fallDistance = 0;
        }
        if (target instanceof Mob mob) {
            mob.setTarget(null);
            mob.getNavigation().stop();
        }

        if (p.tickCount % 2 == 0) {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Payloads.Fx(p.getId(), 1, target.getId()));
        }

        if (dist < 2.6 && dv.age % 5 == 0) {
            float dmg = 3.0f + (float) p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) * 0.35f;
            DamageSource src = p.damageSources().playerAttack(p);
            target.hurt(src, dmg);
            level.sendParticles(ParticleTypes.SQUID_INK, mouth.x, mouth.y, mouth.z, 4, 0.2, 0.2, 0.2, 0.02);
            if (dv.age % 10 == 0) sound(level, p, SoundEvents.SLIME_SQUISH, 0.8f);
            if (!target.isAlive()) {
                devoured(p, level, target);
                dv.targetId = -1;
            }
        }
    }

    private static LivingEntity pickTarget(ServerPlayer p, ServerLevel level) {
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        List<LivingEntity> list = level.getEntitiesOfClass(LivingEntity.class,
                p.getBoundingBox().inflate(DEVOUR_RANGE), e -> edible(p, e));
        LivingEntity best = null;
        double bestScore = -1;
        for (LivingEntity e : list) {
            Vec3 d = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(eye);
            double len = d.length();
            if (len < 0.01 || len > DEVOUR_RANGE) continue;
            double dot = d.scale(1.0 / len).dot(look);
            if (dot < 0.3) continue;
            double score = dot * 2.0 - len / DEVOUR_RANGE;
            if (score > bestScore) {
                bestScore = score;
                best = e;
            }
        }
        return best;
    }

    private static boolean edible(ServerPlayer p, LivingEntity e) {
        if (e == p || e instanceof Player || e instanceof ArmorStand || !e.isAlive() || e.isInvulnerable()) return false;
        if (e instanceof OwnableEntity own && p.getUUID().equals(own.getOwnerUUID())) return false;
        return e.getMaxHealth() <= 120f;
    }

    private static void devoured(ServerPlayer p, ServerLevel level, LivingEntity victim) {
        float gain = 4f + Math.min(8f, victim.getMaxHealth() * 0.25f);
        p.heal(gain);
        p.getFoodData().eat(4, 0.6f);
        p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 400, 1));
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 200, 0));
        Vec3 at = p.getEyePosition().add(p.getLookAngle().scale(1.0));
        level.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y, at.z, 24, 0.4, 0.4, 0.4, 0.08);
        level.sendParticles(new DustParticleOptions(new Vector3f(0.05f, 0.05f, 0.08f), 1.6f),
                at.x, at.y, at.z, 24, 0.5, 0.5, 0.5, 0.05);
        sound(level, p, SoundEvents.PLAYER_BURP, 0.8f);
    }

    private static void stopDevour(ServerPlayer p, ServerLevel level) {
        DEVOUR.remove(p.getUUID());
        long[] cd = COOLDOWNS.computeIfAbsent(p.getUUID(), k -> new long[2]);
        cd[0] = level.getGameTime() + 30;
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Payloads.Fx(p.getId(), 1, -1));
    }

    private static void lash(ServerPlayer p, ServerLevel level, DragonData d) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Payloads.Fx(p.getId(), 2, 0));
        sound(level, p, SoundEvents.SLIME_ATTACK, 0.5f);
        DamageSource src = p.damageSources().playerAttack(p);
        float dmg = 6f + (float) p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) * 0.5f;
        List<LivingEntity> list = level.getEntitiesOfClass(LivingEntity.class,
                p.getBoundingBox().inflate(LASH_RADIUS), e -> e != p && e.isAlive() && !(e instanceof ArmorStand)
                        && !(e instanceof OwnableEntity own && p.getUUID().equals(own.getOwnerUUID())));
        for (LivingEntity e : list) {
            if (e.distanceTo(p) > LASH_RADIUS) continue;
            e.hurt(src, dmg);
            Vec3 away = e.position().subtract(p.position());
            Vec3 flat = new Vec3(away.x, 0, away.z);
            flat = flat.lengthSqr() < 1e-4 ? p.getLookAngle() : flat.normalize();
            e.setDeltaMovement(e.getDeltaMovement().add(flat.x * 1.3, 0.45, flat.z * 1.3));
            e.hurtMarked = true;
        }
        DustParticleOptions dust = dust(d, 1.5f);
        for (int ring = 1; ring <= 3; ring++) {
            double r = ring * 1.7;
            for (int i = 0; i < 28; i++) {
                double a = i / 28.0 * Math.PI * 2;
                level.sendParticles(dust, p.getX() + Math.cos(a) * r, p.getY() + 0.9, p.getZ() + Math.sin(a) * r,
                        1, 0, 0, 0, 0);
            }
        }
        level.sendParticles(ParticleTypes.SQUID_INK, p.getX(), p.getY() + 1.0, p.getZ(), 20, 1.5, 0.5, 1.5, 0.05);
    }

    /** Тёмные капли вокруг тела, раз в три тика. */
    public static void aura(ServerPlayer p, DragonData d) {
        ServerLevel level = p.serverLevel();
        double w = 0.5 * p.getScale();
        double h = p.getBbHeight();
        level.sendParticles(dust(d, 1.0f), p.getX(), p.getY() + h * 0.5, p.getZ(), 2, w, h * 0.4, w, 0.0);
        if (p.tickCount % 12 == 0) {
            level.sendParticles(ParticleTypes.DRIPPING_OBSIDIAN_TEAR, p.getX(), p.getY() + h * 0.8, p.getZ(),
                    1, w, 0.2, w, 0.0);
        }
    }

    public static void transformBurst(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        DragonData d = FormManager.get(p);
        for (int i = 0; i < 36; i++) {
            double a = i / 36.0 * Math.PI * 2;
            level.sendParticles(dust(d, 1.8f), p.getX() + Math.cos(a) * 1.2, p.getY() + 0.1, p.getZ() + Math.sin(a) * 1.2,
                    1, 0, 0.6, 0, 0.02);
        }
        level.sendParticles(ParticleTypes.SQUID_INK, p.getX(), p.getY() + 1.0, p.getZ(), 30, 0.6, 0.9, 0.6, 0.1);
    }

    private static DustParticleOptions dust(DragonData d, float size) {
        int c = d.primary();
        Vector3f col = new Vector3f(((c >> 16) & 0xFF) / 255f + 0.04f, ((c >> 8) & 0xFF) / 255f + 0.04f,
                (c & 0xFF) / 255f + 0.04f);
        return new DustParticleOptions(col, size);
    }

    private static void sound(ServerLevel level, ServerPlayer p, SoundEvent sound, float pitch) {
        level.playSound(null, p.blockPosition(), sound, SoundSource.PLAYERS, 1.0f, pitch);
    }
}
