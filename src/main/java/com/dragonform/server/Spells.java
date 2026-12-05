package com.dragonform.server;

import com.dragonform.data.DragonData;
import com.dragonform.data.Element;
import com.dragonform.data.Form;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Магия пяти стихий. У каждой две способности:
 * основная (R) — поток дыхания или луч, который длится около двух секунд;
 * особая (V) — мощный приём с отдельным эффектом.
 * Цвета частиц берутся из кастомизации игрока.
 * В форме получеловека-полудракона сила 60%, перезарядка дольше.
 */
public final class Spells {
    private static final Map<UUID, long[]> COOLDOWNS = new HashMap<>();
    private static final Map<UUID, Channel> CHANNELS = new HashMap<>();

    private static final class Channel {
        final Element element;
        final float power;
        final int total;
        int left;

        Channel(Element element, float power, int total) {
            this.element = element;
            this.power = power;
            this.total = total;
            this.left = total;
        }
    }

    private Spells() {}

    public static void forget(UUID id) {
        COOLDOWNS.remove(id);
        CHANNELS.remove(id);
    }

    // ============================================================== запуск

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
        if (!special && CHANNELS.containsKey(p.getUUID())) return;

        float power = form == Form.DRAGON ? 1.0f : 0.6f;
        int cooldown;
        if (special) {
            switch (data.elementEnum()) {
                case FIRE -> meteor(p, level, data, power);
                case POISON -> poisonCloud(p, level, data, power);
                case LIGHTNING -> thunderDash(p, level, data, power);
                case LIGHT -> holyNova(p, level, data, power);
                case DARKNESS -> shadowStep(p, level, data, power);
            }
            cooldown = 200;
        } else {
            int duration = form == Form.DRAGON ? 36 : 22;
            CHANNELS.put(p.getUUID(), new Channel(data.elementEnum(), power, duration));
            cooldown = duration + 50;
        }
        if (form != Form.DRAGON) cooldown = cooldown * 3 / 2;
        cd[slot] = now + cooldown;
    }

    /** Каждый тик игрока: продолжает потоковое дыхание или луч. */
    public static void tick(ServerPlayer p) {
        Channel c = CHANNELS.get(p.getUUID());
        if (c == null) return;
        DragonData data = FormManager.get(p);
        if (!p.isAlive() || p.isSpectator() || data.formEnum() == Form.HUMAN) {
            CHANNELS.remove(p.getUUID());
            return;
        }
        ServerLevel level = p.serverLevel();
        int age = c.total - c.left;
        switch (c.element) {
            case FIRE -> fireBreath(p, level, data, c, age);
            case POISON -> poisonBreath(p, level, data, c, age);
            case LIGHTNING -> thunderstorm(p, level, data, c, age);
            case LIGHT -> radiantBeam(p, level, data, c, age);
            case DARKNESS -> shadowBreath(p, level, data, c, age);
        }
        if (--c.left <= 0) {
            CHANNELS.remove(p.getUUID());
        }
    }

    // ================================================== основные (потоковые)

    private static void fireBreath(ServerPlayer p, ServerLevel level, DragonData d, Channel c, int age) {
        Vec3 origin = mouth(p);
        Vec3 look = p.getLookAngle();
        double range = 10 * c.power + 2;
        jet(level, origin, look, ParticleTypes.FLAME, 7, 0.45, 0.10);
        jet(level, origin, look, ParticleTypes.SMALL_FLAME, 4, 0.35, 0.14);
        jet(level, origin, look, dust(d, 1.6f), 4, 0.40, 0.12);
        jet(level, origin, look, ParticleTypes.SMOKE, 1, 0.20, 0.20);
        if (age % 6 == 0) {
            sound(level, p, SoundEvents.BLAZE_SHOOT, 0.7f + level.random.nextFloat() * 0.3f);
        }
        if (age % 4 == 0) {
            for (LivingEntity e : inCone(p, range, 0.82)) {
                e.hurt(magic(p), 2.5f * c.power + 1f);
                e.setRemainingFireTicks(120);
            }
        }
        if (c.power >= 1.0f && age % 8 == 4) {
            igniteGround(p, level, range);
        }
    }

    private static void igniteGround(ServerPlayer p, ServerLevel level, double range) {
        if (level.random.nextFloat() > 0.4f) return;
        Vec3 t = rayTarget(p, range);
        BlockPos pos = BlockPos.containing(t.subtract(p.getLookAngle().scale(0.2)));
        if (level.isEmptyBlock(pos) && BaseFireBlock.canBePlacedAt(level, pos, Direction.UP)) {
            level.setBlockAndUpdate(pos, BaseFireBlock.getState(level, pos));
        }
    }

    private static void poisonBreath(ServerPlayer p, ServerLevel level, DragonData d, Channel c, int age) {
        Vec3 origin = mouth(p);
        Vec3 look = p.getLookAngle();
        double range = 9 * c.power + 2;
        jet(level, origin, look, ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, 0xFF000000 | d.primary()),
                6, 0.35, 0.13);
        jet(level, origin, look, ParticleTypes.ITEM_SLIME, 3, 0.30, 0.15);
        jet(level, origin, look, ParticleTypes.SNEEZE, 2, 0.25, 0.12);
        jet(level, origin, look, dust(d, 1.5f), 4, 0.32, 0.13);
        if (age % 7 == 0) {
            sound(level, p, SoundEvents.ENDER_DRAGON_SHOOT, 1.5f);
        }
        if (age % 5 == 0) {
            for (LivingEntity e : inCone(p, range, 0.82)) {
                e.hurt(magic(p), 1.5f * c.power + 0.5f);
                e.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1));
            }
        }
    }

    private static void shadowBreath(ServerPlayer p, ServerLevel level, DragonData d, Channel c, int age) {
        Vec3 origin = mouth(p);
        Vec3 look = p.getLookAngle();
        double range = 9 * c.power + 2;
        jet(level, origin, look, ParticleTypes.DRAGON_BREATH, 6, 0.30, 0.14);
        jet(level, origin, look, ParticleTypes.SQUID_INK, 3, 0.25, 0.14);
        jet(level, origin, look, dust(d, 1.7f), 4, 0.32, 0.13);
        if (age % 7 == 0) {
            sound(level, p, SoundEvents.ENDER_DRAGON_GROWL, 1.3f);
        }
        if (age % 5 == 0) {
            for (LivingEntity e : inCone(p, range, 0.82)) {
                e.hurt(magic(p), 2f * c.power + 0.5f);
                e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0));
                e.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0));
            }
        }
    }

    /** Гроза: поток искр и серия ударов молнии в точку прицела. */
    private static void thunderstorm(ServerPlayer p, ServerLevel level, DragonData d, Channel c, int age) {
        Vec3 origin = mouth(p);
        Vec3 look = p.getLookAngle();
        jet(level, origin, look, ParticleTypes.ELECTRIC_SPARK, 8, 0.60, 0.16);
        jet(level, origin, look, dust(d, 1.4f), 4, 0.45, 0.14);
        if (age % 7 == 3) {
            Vec3 t = rayTarget(p, 40 * c.power + 8);
            double spread = c.power >= 1.0f ? 2.5 : 1.2;
            RandomSource r = level.random;
            Vec3 offset = new Vec3((r.nextDouble() - 0.5) * 2 * spread, 0, (r.nextDouble() - 0.5) * 2 * spread);
            strike(level, p, t.add(offset));
        }
    }

    private static void radiantBeam(ServerPlayer p, ServerLevel level, DragonData d, Channel c, int age) {
        Vec3 start = mouth(p);
        Vec3 end = rayTarget(p, 26 * c.power + 8);
        Vec3 dir = end.subtract(start);
        double len = dir.length();
        if (len < 0.1) return;
        Vec3 step = dir.scale(1.0 / len);
        int i = 0;
        for (double dd = 0; dd < len; dd += 0.6, i++) {
            Vec3 q = start.add(step.scale(dd));
            level.sendParticles(ParticleTypes.END_ROD, q.x, q.y, q.z, 1, 0.04, 0.04, 0.04, 0.0);
            if (i % 3 == 0) {
                level.sendParticles(dust(d, 1.8f), q.x, q.y, q.z, 1, 0.08, 0.08, 0.08, 0.0);
            }
        }
        level.sendParticles(ParticleTypes.GLOW, end.x, end.y, end.z, 6, 0.4, 0.4, 0.4, 0.05);
        level.sendParticles(ParticleTypes.FLASH, end.x, end.y, end.z, 1, 0, 0, 0, 0);
        if (age % 8 == 0) {
            sound(level, p, SoundEvents.BEACON_ACTIVATE, 1.6f);
        }
        if (age % 4 == 0) {
            AABB box = new AABB(start, end).inflate(1.5);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e != p && e.isAlive() && e.getBoundingBox().inflate(0.4).clip(start, end).isPresent())) {
                float dmg = e.getType().is(EntityTypeTags.UNDEAD) ? 9f : 3.5f;
                e.hurt(magic(p), dmg * c.power);
                e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0));
            }
        }
    }

    // ========================================================== особые (V)

    /** Огонь: метеор падает с неба по наклонной и взрывается в точке прицела. */
    private static void meteor(ServerPlayer p, ServerLevel level, DragonData d, float power) {
        Vec3 t = rayTarget(p, 45 * power + 10);
        MinecraftServer server = level.getServer();
        final int fall = 24;
        sound(level, p, SoundEvents.ENDER_DRAGON_GROWL, 1.6f);
        for (int i = 0; i <= fall; i++) {
            final int k = i;
            Scheduler.later(server, i, () -> meteorStep(level, p, d, t, k, fall, power));
        }
    }

    private static void meteorStep(ServerLevel level, ServerPlayer p, DragonData d, Vec3 t, int k, int fall, float power) {
        if (k < fall) {
            double frac = (double) k / fall;
            for (int j = 0; j < 14; j++) {
                double a = j * Math.PI * 2 / 14 + k * 0.25;
                level.sendParticles(ParticleTypes.FLAME, t.x + Math.cos(a) * 3.5, t.y + 0.15, t.z + Math.sin(a) * 3.5,
                        1, 0, 0.02, 0, 0.0);
            }
            Vec3 pos = t.add(7 * (1 - frac), 30 * (1 - frac), 3 * (1 - frac));
            level.sendParticles(ParticleTypes.LAVA, pos.x, pos.y, pos.z, 3, 0.5, 0.5, 0.5, 0);
            level.sendParticles(ParticleTypes.FLAME, pos.x, pos.y, pos.z, 12, 0.7, 0.7, 0.7, 0.05);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.x, pos.y, pos.z, 4, 0.6, 0.6, 0.6, 0.02);
            level.sendParticles(dust(d, 3.0f), pos.x, pos.y, pos.z, 8, 0.8, 0.8, 0.8, 0);
            return;
        }
        level.explode(p.isRemoved() ? null : p, t.x, t.y + 0.5, t.z, 3.0f * power + 1f,
                Level.ExplosionInteraction.NONE);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, t.x, t.y + 0.5, t.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.FLAME, t.x, t.y + 0.5, t.z, 60, 1.5, 0.6, 1.5, 0.25);
        level.sendParticles(ParticleTypes.LAVA, t.x, t.y + 0.5, t.z, 30, 1.5, 0.6, 1.5, 0);
        level.sendParticles(dust(d, 3.5f), t.x, t.y + 0.5, t.z, 40, 2, 0.8, 2, 0.1);
        AABB area = new AABB(BlockPos.containing(t)).inflate(4);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area, e -> e != p && e.isAlive())) {
            e.setRemainingFireTicks(160);
        }
    }

    /** Яд: облако токсичных паров, окрашенное в цвета дракона. */
    private static void poisonCloud(ServerPlayer p, ServerLevel level, DragonData d, float power) {
        Vec3 t = rayTarget(p, 24 * power + 6);
        AreaEffectCloud cloud = new AreaEffectCloud(level, t.x, t.y, t.z);
        cloud.setOwner(p);
        cloud.setRadius(3.5f * power + 0.5f);
        cloud.setDuration(200);
        cloud.setRadiusPerTick(-0.008f);
        cloud.setParticle(dust(d, 1.6f));
        cloud.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1));
        level.addFreshEntity(cloud);
        level.sendParticles(ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, 0xFF000000 | d.primary()),
                t.x, t.y + 0.5, t.z, 40, 1.5, 0.6, 1.5, 0.05);
        sound(level, p, SoundEvents.ENDER_DRAGON_SHOOT, 0.7f);
    }

    /** Молния: рывок вперёд по линии, бьёт всех на пути, на старте и финише вспышки молний. */
    private static void thunderDash(ServerPlayer p, ServerLevel level, DragonData d, float power) {
        Vec3 look = p.getLookAngle();
        Vec3 start = p.position();
        visualBolt(level, start);
        Set<LivingEntity> hit = new HashSet<>();
        for (int i = 0; i <= 8; i++) {
            Vec3 c = start.add(look.scale(i));
            AABB box = new AABB(c, c).inflate(1.8);
            hit.addAll(level.getEntitiesOfClass(LivingEntity.class, box, e -> e != p && e.isAlive()));
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y + 1, c.z, 14, 0.4, 0.6, 0.4, 0.35);
            level.sendParticles(dust(d, 2.0f), c.x, c.y + 1, c.z, 6, 0.4, 0.6, 0.4, 0);
        }
        for (LivingEntity e : hit) {
            e.hurt(magic(p), 7f * power);
        }
        p.setDeltaMovement(look.scale(2.4 * (0.5 + 0.5 * power)));
        p.hurtMarked = true;
        p.fallDistance = 0;
        sound(level, p, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.6f);
        Scheduler.later(level.getServer(), 4, () -> {
            if (!p.isRemoved()) visualBolt(level, p.position());
        });
    }

    /** Свет: столб света и расходящиеся кольца. Лечит союзников, жжёт нежить. */
    private static void holyNova(ServerPlayer p, ServerLevel level, DragonData d, float power) {
        double r = 8 * power + 2;
        Vec3 center = p.position();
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
        for (int h = 0; h < 30; h++) {
            level.sendParticles(ParticleTypes.END_ROD, center.x, center.y + h * 0.4, center.z, 3, 0.25, 0.1, 0.25, 0.02);
        }
        final int rings = 10;
        for (int i = 1; i <= rings; i++) {
            final double radius = r * i / rings;
            Scheduler.later(level.getServer(), i, () -> {
                for (int j = 0; j < 40; j++) {
                    double a = j * Math.PI * 2 / 40;
                    double x = center.x + Math.cos(a) * radius;
                    double z = center.z + Math.sin(a) * radius;
                    level.sendParticles(ParticleTypes.END_ROD, x, center.y + 0.3, z, 1, 0, 0.15, 0, 0.02);
                    if (j % 2 == 0) {
                        level.sendParticles(dust(d, 1.6f), x, center.y + 0.4, z, 1, 0, 0.1, 0, 0);
                    }
                }
            });
        }
        sound(level, p, SoundEvents.BEACON_ACTIVATE, 1.0f);
    }

    /** Тьма: шаг сквозь тень. Исчезаешь в облаке тьмы и появляешься впереди. */
    private static void shadowStep(ServerPlayer p, ServerLevel level, DragonData d, float power) {
        double range = 20 * power + 4;
        Vec3 start = p.position();
        Vec3 look = p.getLookAngle();
        Vec3 best = start;
        for (double dist = 1; dist <= range; dist += 0.5) {
            Vec3 candidate = start.add(look.scale(dist));
            AABB moved = p.getBoundingBox().move(candidate.subtract(start));
            if (level.noCollision(p, moved)) {
                best = candidate;
            } else {
                break;
            }
        }
        shadowBurst(level, start, d);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(4),
                e -> e != p && e.isAlive())) {
            e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0));
        }
        p.connection.teleport(best.x, best.y, best.z, p.getYRot(), p.getXRot());
        p.fallDistance = 0;
        p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 60, 0, false, false));
        shadowBurst(level, best, d);
        sound(level, p, SoundEvents.ENDERMAN_TELEPORT, 0.8f);
    }

    private static void shadowBurst(ServerLevel level, Vec3 at, DragonData d) {
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 1, at.z, 50, 0.5, 1, 0.5, 0.3);
        level.sendParticles(ParticleTypes.DRAGON_BREATH, at.x, at.y + 1, at.z, 40, 0.6, 1, 0.6, 0.05);
        level.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y + 1, at.z, 25, 0.5, 1, 0.5, 0.1);
        level.sendParticles(dust(d, 2.2f), at.x, at.y + 1, at.z, 30, 0.6, 1, 0.6, 0.1);
    }

    // ===================================================== аура и превращение

    /** Лёгкая аура стихии вокруг дракона. Вызывается раз в несколько тиков. */
    public static void aura(ServerPlayer p, DragonData d) {
        ServerLevel level = p.serverLevel();
        RandomSource r = level.random;
        double w = p.getBbWidth();
        double h = p.getBbHeight();
        double x = p.getX() + (r.nextDouble() - 0.5) * w * 1.4;
        double y = p.getY() + r.nextDouble() * h;
        double z = p.getZ() + (r.nextDouble() - 0.5) * w * 1.4;
        level.sendParticles(dust(d, 1.0f), x, y, z, 1, 0, 0, 0, 0);
        if (r.nextInt(2) == 0) {
            switch (d.elementEnum()) {
                case FIRE -> level.sendParticles(ParticleTypes.SMALL_FLAME, x, y, z, 1, 0, 0.02, 0, 0.01);
                case POISON -> level.sendParticles(ParticleTypes.ITEM_SLIME, x, y, z, 1, 0, 0.02, 0, 0.01);
                case LIGHTNING -> level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, 1, 0.1, 0.1, 0.1, 0.1);
                case LIGHT -> level.sendParticles(ParticleTypes.END_ROD, x, y, z, 1, 0, 0.03, 0, 0.01);
                case DARKNESS -> level.sendParticles(ParticleTypes.SQUID_INK, x, y, z, 1, 0, 0.02, 0, 0.01);
            }
        }
    }

    /** Эффект превращения: взрыв частиц в цветах дракона и кольцо у земли. */
    public static void transformBurst(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        DragonData d = FormManager.get(p);
        double h = p.getBbHeight();
        double w = p.getBbWidth();
        level.sendParticles(dust(d, 2.0f), p.getX(), p.getY() + h / 2, p.getZ(), 70, w, h / 2, w, 0.1);
        level.sendParticles(elementParticle(d.elementEnum()), p.getX(), p.getY() + h / 2, p.getZ(), 40, w, h / 2, w, 0.08);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY() + h / 2, p.getZ(), 25, w, h / 2, w, 0.03);
        double ring = w * 1.5 + 1;
        for (int j = 0; j < 28; j++) {
            double a = j * Math.PI * 2 / 28;
            level.sendParticles(dust(d, 1.8f), p.getX() + Math.cos(a) * ring, p.getY() + 0.2,
                    p.getZ() + Math.sin(a) * ring, 1, 0, 0.1, 0, 0.0);
        }
    }

    // ========================================================== помощники

    private static ParticleOptions elementParticle(Element e) {
        return switch (e) {
            case FIRE -> ParticleTypes.FLAME;
            case POISON -> ParticleTypes.ITEM_SLIME;
            case LIGHTNING -> ParticleTypes.ELECTRIC_SPARK;
            case LIGHT -> ParticleTypes.END_ROD;
            case DARKNESS -> ParticleTypes.DRAGON_BREATH;
        };
    }

    private static Vector3f rgb(int c) {
        return new Vector3f(((c >> 16) & 255) / 255f, ((c >> 8) & 255) / 255f, (c & 255) / 255f);
    }

    /** Пыль, плавно меняющая цвет с основного на дополнительный. */
    private static ParticleOptions dust(DragonData d, float size) {
        return new DustColorTransitionOptions(rgb(d.primary()), rgb(d.secondary()), size);
    }

    private static DamageSource magic(ServerPlayer p) {
        return p.damageSources().indirectMagic(p, p);
    }

    private static void sound(ServerLevel level, ServerPlayer p, SoundEvent sound, float pitch) {
        level.playSound(null, p.blockPosition(), sound, SoundSource.PLAYERS, 1.0f, pitch);
    }

    /** Точка у пасти, откуда идёт дыхание. */
    private static Vec3 mouth(ServerPlayer p) {
        float s = p.getScale();
        return p.getEyePosition().add(p.getLookAngle().scale(0.8 * s)).add(0, -0.12 * s, 0);
    }

    /**
     * Струя частиц: count=0 заставляет клиента считать смещение скоростью,
     * так частицы летят вперёд, а не висят облаком.
     */
    private static void jet(ServerLevel level, Vec3 origin, Vec3 dir, ParticleOptions particle,
                            int count, double speed, double spread) {
        RandomSource r = level.random;
        for (int i = 0; i < count; i++) {
            Vec3 d = dir.add((r.nextDouble() - 0.5) * 2 * spread,
                    (r.nextDouble() - 0.5) * 2 * spread,
                    (r.nextDouble() - 0.5) * 2 * spread);
            level.sendParticles(particle, origin.x, origin.y, origin.z, 0, d.x, d.y, d.z,
                    speed * (0.7 + r.nextDouble() * 0.6));
        }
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

    private static void strike(ServerLevel level, ServerPlayer owner, Vec3 pos) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt == null) return;
        bolt.moveTo(pos);
        bolt.setCause(owner);
        level.addFreshEntity(bolt);
    }

    private static void visualBolt(ServerLevel level, Vec3 pos) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt == null) return;
        bolt.moveTo(pos);
        bolt.setVisualOnly(true);
        level.addFreshEntity(bolt);
    }
}
