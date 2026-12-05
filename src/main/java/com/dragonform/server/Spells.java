package com.dragonform.server;

import com.dragonform.data.DragonData;
import com.dragonform.data.Element;
import com.dragonform.data.Form;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Магия пяти стихий. У каждой по две способности:
 * основная (клавиша R) и особая (клавиша V).
 * В форме получеловека-полудракона сила слабее (60%), а перезарядка дольше.
 */
public final class Spells {
    private static final Map<UUID, long[]> COOLDOWNS = new HashMap<>();

    private Spells() {}

    public static void forget(UUID id) {
        COOLDOWNS.remove(id);
    }

    public static void cast(ServerPlayer p, boolean special) {
        DragonData data = FormManager.get(p);
        Form form = data.formEnum();
        if (form == Form.HUMAN) {
            p.displayClientMessage(Component.translatable("msg.dragonform.need_form"), true);
            return;
        }

        ServerLevel level = p.serverLevel();
        long now = level.getGameTime();
        long[] cd = COOLDOWNS.computeIfAbsent(p.getUUID(), k -> new long[2]);
        int slot = special ? 1 : 0;
        if (now < cd[slot]) {
            long seconds = (cd[slot] - now + 19) / 20;
            p.displayClientMessage(Component.translatable("msg.dragonform.cooldown", seconds), true);
            return;
        }

        float power = form == Form.DRAGON ? 1.0f : 0.6f;
        Element element = data.elementEnum();
        switch (element) {
            case FIRE -> { if (special) meteor(p, level, power); else flameBreath(p, level, power); }
            case POISON -> { if (special) poisonCloud(p, level, power); else toxicBreath(p, level, power); }
            case LIGHTNING -> { if (special) thunderDash(p, level, power); else lightningStrike(p, level, power); }
            case LIGHT -> { if (special) holyNova(p, level, power); else radiantBeam(p, level, power); }
            case DARKNESS -> { if (special) shadowStep(p, level, power); else shadowBreath(p, level, power); }
        }

        double base = special ? 200 : 50;
        if (form != Form.DRAGON) base *= 1.5;
        cd[slot] = now + (long) base;
    }

    // ---------------------------------------------------------------- огонь

    private static void flameBreath(ServerPlayer p, ServerLevel level, float power) {
        double range = 9 * power + 1;
        coneParticles(level, p, ParticleTypes.FLAME, range, 3);
        coneParticles(level, p, ParticleTypes.SMOKE, range, 1);
        for (LivingEntity e : inCone(p, range, 0.8)) {
            e.hurt(magic(p), 5f * power + 1f);
            e.setRemainingFireTicks(140);
        }
        sound(level, p, SoundEvents.BLAZE_SHOOT, 0.8f);
    }

    private static void meteor(ServerPlayer p, ServerLevel level, float power) {
        Vec3 t = rayTarget(p, 40 * power + 10);
        level.sendParticles(ParticleTypes.LAVA, t.x, t.y + 1, t.z, 40, 2, 1, 2, 0.1);
        level.explode(p, t.x, t.y, t.z, 3.0f * power + 1f, Level.ExplosionInteraction.NONE);
        AABB area = new AABB(BlockPos.containing(t)).inflate(4);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area, e -> e != p && e.isAlive())) {
            e.setRemainingFireTicks(160);
        }
        sound(level, p, SoundEvents.BLAZE_SHOOT, 0.5f);
    }

    // ------------------------------------------------------------------ яд

    private static void toxicBreath(ServerPlayer p, ServerLevel level, float power) {
        double range = 8 * power + 1;
        coneParticles(level, p, ParticleTypes.SNEEZE, range, 3);
        coneParticles(level, p, ParticleTypes.ITEM_SLIME, range, 2);
        for (LivingEntity e : inCone(p, range, 0.8)) {
            e.hurt(magic(p), 2f * power + 1f);
            e.addEffect(new MobEffectInstance(MobEffects.POISON, (int) (200 * power) + 40, 1));
        }
        sound(level, p, SoundEvents.ENDER_DRAGON_SHOOT, 1.4f);
    }

    private static void poisonCloud(ServerPlayer p, ServerLevel level, float power) {
        Vec3 t = rayTarget(p, 24 * power + 6);
        AreaEffectCloud cloud = new AreaEffectCloud(level, t.x, t.y, t.z);
        cloud.setOwner(p);
        cloud.setRadius(3.5f * power + 0.5f);
        cloud.setDuration(160);
        cloud.setRadiusPerTick(-0.01f);
        cloud.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1));
        cloud.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0));
        level.addFreshEntity(cloud);
        sound(level, p, SoundEvents.ENDER_DRAGON_SHOOT, 0.7f);
    }

    // -------------------------------------------------------------- молния

    private static void lightningStrike(ServerPlayer p, ServerLevel level, float power) {
        Vec3 t = rayTarget(p, 40 * power + 8);
        strike(level, p, t);
        if (power >= 1.0f) {
            AABB area = new AABB(BlockPos.containing(t)).inflate(5);
            int chained = 0;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area, e -> e != p && e.isAlive())) {
                strike(level, p, e.position());
                if (++chained >= 3) break;
            }
        }
    }

    private static void thunderDash(ServerPlayer p, ServerLevel level, float power) {
        Vec3 look = p.getLookAngle();
        Vec3 start = p.position();
        Set<LivingEntity> hit = new HashSet<>();
        for (int i = 0; i <= 7; i++) {
            Vec3 c = start.add(look.scale(i));
            AABB box = new AABB(c, c).inflate(1.8);
            hit.addAll(level.getEntitiesOfClass(LivingEntity.class, box, e -> e != p && e.isAlive()));
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y + 1, c.z, 12, 0.4, 0.6, 0.4, 0.3);
        }
        for (LivingEntity e : hit) {
            e.hurt(magic(p), 7f * power);
        }
        p.setDeltaMovement(look.scale(2.4 * (0.5 + 0.5 * power)));
        p.hurtMarked = true;
        p.fallDistance = 0;
        sound(level, p, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.6f);
    }

    private static void strike(ServerLevel level, ServerPlayer owner, Vec3 pos) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt == null) return;
        bolt.moveTo(pos);
        bolt.setCause(owner);
        level.addFreshEntity(bolt);
    }

    // ---------------------------------------------------------------- свет

    private static void radiantBeam(ServerPlayer p, ServerLevel level, float power) {
        Vec3 eye = p.getEyePosition();
        Vec3 end = rayTarget(p, 24 * power + 6);
        Vec3 dir = end.subtract(eye);
        double len = dir.length();
        if (len > 0.01) {
            Vec3 step = dir.scale(1.0 / len);
            for (double d = 1; d < len; d += 0.5) {
                Vec3 c = eye.add(step.scale(d));
                level.sendParticles(ParticleTypes.END_ROD, c.x, c.y - 0.2, c.z, 1, 0.05, 0.05, 0.05, 0.0);
            }
        }
        AABB box = new AABB(eye, end).inflate(2);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != p && e.isAlive() && e.getBoundingBox().inflate(0.4).clip(eye, end).isPresent())) {
            float dmg = e.getType().is(EntityTypeTags.UNDEAD) ? 14f : 6f;
            e.hurt(magic(p), dmg * power);
            e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0));
        }
        sound(level, p, SoundEvents.BEACON_ACTIVATE, 1.5f);
    }

    private static void holyNova(ServerPlayer p, ServerLevel level, float power) {
        double r = 8 * power + 2;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r),
                e -> e.isAlive() && e.distanceTo(p) <= r)) {
            boolean friend = e == p || e instanceof Player
                    || (e instanceof OwnableEntity o && p.getUUID().equals(o.getOwnerUUID()));
            if (friend) {
                e.heal(6f * power);
                e.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
            } else if (e.getType().is(EntityTypeTags.UNDEAD)) {
                e.hurt(magic(p), 10f * power);
                e.setRemainingFireTicks(100);
            } else if (e instanceof Enemy) {
                e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0));
            }
        }
        for (int i = 0; i < 48; i++) {
            double a = i * Math.PI * 2 / 48;
            level.sendParticles(ParticleTypes.END_ROD, p.getX() + Math.cos(a) * r, p.getY() + 0.3,
                    p.getZ() + Math.sin(a) * r, 1, 0, 0.2, 0, 0.02);
        }
        sound(level, p, SoundEvents.BEACON_ACTIVATE, 1.0f);
    }

    // --------------------------------------------------------------- тьма

    private static void shadowBreath(ServerPlayer p, ServerLevel level, float power) {
        double range = 8 * power + 1;
        coneParticles(level, p, ParticleTypes.SQUID_INK, range, 3);
        coneParticles(level, p, ParticleTypes.LARGE_SMOKE, range, 1);
        for (LivingEntity e : inCone(p, range, 0.8)) {
            e.hurt(magic(p), 3f * power + 1f);
            e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 120, 0));
            e.addEffect(new MobEffectInstance(MobEffects.WITHER, (int) (100 * power) + 20, 0));
        }
        sound(level, p, SoundEvents.ENDER_DRAGON_GROWL, 1.5f);
    }

    private static void shadowStep(ServerPlayer p, ServerLevel level, float power) {
        double range = 20 * power + 4;
        Vec3 start = p.position();
        Vec3 look = p.getLookAngle();
        Vec3 best = start;
        for (double d = 1; d <= range; d += 0.5) {
            Vec3 candidate = start.add(look.scale(d));
            AABB moved = p.getBoundingBox().move(candidate.subtract(start));
            if (level.noCollision(p, moved)) {
                best = candidate;
            } else {
                break;
            }
        }
        level.sendParticles(ParticleTypes.PORTAL, start.x, start.y + 1, start.z, 40, 0.5, 1, 0.5, 0.3);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(4),
                e -> e != p && e.isAlive())) {
            e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0));
        }
        p.connection.teleport(best.x, best.y, best.z, p.getYRot(), p.getXRot());
        p.fallDistance = 0;
        p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 60, 0, false, false));
        level.sendParticles(ParticleTypes.PORTAL, best.x, best.y + 1, best.z, 40, 0.5, 1, 0.5, 0.3);
        sound(level, p, SoundEvents.ENDERMAN_TELEPORT, 0.8f);
    }

    // ------------------------------------------------------------ помощники

    private static DamageSource magic(ServerPlayer p) {
        return p.damageSources().indirectMagic(p, p);
    }

    private static void sound(ServerLevel level, ServerPlayer p, SoundEvent sound, float pitch) {
        level.playSound(null, p.blockPosition(), sound, SoundSource.PLAYERS, 1.0f, pitch);
    }

    /** Точка, куда смотрит игрок (до блока или до предела дальности). */
    private static Vec3 rayTarget(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition();
        Vec3 end = eye.add(p.getLookAngle().scale(range));
        return p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, p)).getLocation();
    }

    private static List<LivingEntity> inCone(ServerPlayer p, double range, double minDot) {
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        return p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(range), e -> {
            if (e == p || !e.isAlive()) return false;
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double dist = to.length();
            return dist > 0 && dist <= range && to.scale(1.0 / dist).dot(look) >= minDot;
        });
    }

    private static void coneParticles(ServerLevel level, ServerPlayer p, ParticleOptions particle,
                                      double range, int perStep) {
        Vec3 origin = p.getEyePosition().add(0, -0.25, 0);
        Vec3 look = p.getLookAngle();
        for (double t = 1; t <= range; t += 0.7) {
            Vec3 c = origin.add(look.scale(t));
            double spread = t * 0.12;
            level.sendParticles(particle, c.x, c.y, c.z, perStep, spread, spread, spread, 0.01);
        }
    }
}
