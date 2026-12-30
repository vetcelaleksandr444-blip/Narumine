package ru.narumine.shinobi;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import ru.narumine.logic.Combat;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Cast 1.5 s, then a 3 s dash that follows the crosshair until something is hit. */
public final class Rasengan {
    private static final int CAST = 30, DASH = 60;
    private static final double SPEED = 1.2;
    private static final float DAMAGE = 30f;
    public static final String AMATERASU = "aw_amaterasu";

    private static final DustParticleOptions BLUE = new DustParticleOptions(new Vector3f(0.35f, 0.7f, 1f), 0.8f);
    private static final DustParticleOptions PURPLE = new DustParticleOptions(new Vector3f(0.35f, 0f, 0.5f), 2f);

    private static final class Run {
        int ticks;
        Vec3 last;
    }

    private static final Map<UUID, Run> ACTIVE = new HashMap<>();

    /** 0 nothing, 1 casting, 2 dashing. */
    public static int phase(UUID id) {
        Run r = ACTIVE.get(id);
        return r == null ? 0 : r.ticks < CAST ? 1 : 2;
    }

    public static void start(ServerPlayer p) {
        if (ACTIVE.containsKey(p.getUUID())) return;
        p.stopRiding();
        ACTIVE.put(p.getUUID(), new Run());
        Combat.sound(p, SoundEvents.BEACON_AMBIENT, 1.5f, 2f);
    }

    public static void cancel(UUID id) { ACTIVE.remove(id); }

    public static void clear() { ACTIVE.clear(); }

    public static void tick(ServerPlayer p, ShinobiData d) {
        Run r = ACTIVE.get(p.getUUID());
        if (r == null) return;
        if (!p.isAlive() || p.isSpectator()) {
            finish(p, d);
            return;
        }
        ServerLevel level = p.serverLevel();
        boolean sage = ShinobiSkills.sageOn(p, d);
        double size = sage ? 1.3 : 1;
        int t = r.ticks++;
        Vec3 look = p.getLookAngle();

        if (t < CAST) {
            sphere(level, p.getEyePosition().add(look.scale(0.9)).add(0, -0.35, 0), 0.15 + 0.3 * t / CAST * size, t);
            return;
        }
        if (t == CAST) {
            r.last = p.position();
            Combat.sound(p, SoundEvents.TRIDENT_RIPTIDE_3, 1.5f, 1f);
            ShinobiSkills.sync(p);
        }
        Vec3 velocity = look.scale(SPEED);
        p.setDeltaMovement(velocity);
        p.hurtMarked = true;
        p.getPersistentData().putLong("aw_nofall", level.getGameTime() + 60);

        sphere(level, rightHand(p), 0.45 * size, t);

        // Sweep from last tick's position, so a fast player cannot skip over a target.
        AABB box = p.getBoundingBox();
        AABB swept = box.minmax(box.move(r.last.subtract(p.position())))
                .expandTowards(velocity).inflate(0.6 * size);
        r.last = p.position();
        LivingEntity target = level.getEntitiesOfClass(LivingEntity.class, swept, e -> valid(e, p) && p.hasLineOfSight(e))
                .stream().min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
        if (target != null) {
            impact(p, d, target, size);
            finish(p, d);
        } else if (t >= CAST + DASH) {
            finish(p, d);
        }
    }

    private static void finish(ServerPlayer p, ShinobiData d) {
        ACTIVE.remove(p.getUUID());
        d.rasenganReady = ShinobiSkills.now(p) + ShinobiSkills.RASENGAN_COOLDOWN;
        p.setDeltaMovement(p.getDeltaMovement().scale(0.2));
        p.hurtMarked = true;
        ShinobiSkills.sync(p);
    }

    private static boolean valid(LivingEntity e, ServerPlayer p) {
        return Combat.canHit(e, p)
                && !(e instanceof Player other && (other.isCreative() || !p.canHarmPlayer(other)));
    }

    private static void impact(ServerPlayer p, ShinobiData d, LivingEntity target, double size) {
        ServerLevel level = p.serverLevel();
        float damage = (float) (DAMAGE * ShinobiSkills.power(p, d) * size);
        Vec3 look = p.getLookAngle();
        Vec3 at = target.getBoundingBox().getCenter();
        int tails = ShinobiSkills.cloakOn(p, d) ? d.tails() : 1;

        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        level.sendParticles(BLUE, at.x, at.y, at.z, 80, size, size, size, 0.3);
        level.playSound(null, target.blockPosition(), SoundEvents.GENERIC_EXPLODE, p.getSoundSource(), 2f, 1f);

        for (LivingEntity e : Combat.around(level, at, 2.5 * size, x -> x == target || valid(x, p))) {
            Combat.hurt(p, e, e == target ? damage : damage * 0.4f);
            Combat.push(e, new Vec3(look.x * 2.2, 0.8, look.z * 2.2));
        }
        if (tails >= 9) flameBeam(p, p.getEyePosition(), look, 2.5 * size, damage);
        else if (tails >= 4) skyBeam(p, target.position(), 4 * size, damage * 0.6f);
    }

    /** 4+ tails: a pillar of energy from the sky onto the point of impact. */
    private static void skyBeam(ServerPlayer p, Vec3 ground, double radius, float damage) {
        ServerLevel level = p.serverLevel();
        for (int y = 0; y < 40; y++)
            ring(level, ParticleTypes.END_ROD, ground.add(0, y, 0), new Vec3(0, 1, 0), radius * 0.5, 14);
        level.sendParticles(ParticleTypes.FLASH, ground.x, ground.y + 1, ground.z, 3, 0.5, 0.5, 0.5, 0);
        AABB column = new AABB(ground, ground).inflate(radius, 0, radius).expandTowards(0, 40, 0).expandTowards(0, -2, 0);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, column, x -> valid(x, p))) {
            double dx = e.getX() - ground.x, dz = e.getZ() - ground.z;
            if (Math.sqrt(dx * dx + dz * dz) <= radius + e.getBbWidth() / 2) Combat.hurt(p, e, damage);
        }
        level.playSound(null, ground.x, ground.y, ground.z, SoundEvents.LIGHTNING_BOLT_THUNDER, p.getSoundSource(), 3f, 1.2f);
    }

    /** 9 tails: a 30 block cylinder of black flame and lightning along the look direction. */
    private static void flameBeam(ServerPlayer p, Vec3 start, Vec3 dir, double radius, float damage) {
        ServerLevel level = p.serverLevel();
        for (double s = 1; s <= 30; s += 0.75) {
            Vec3 c = start.add(dir.scale(s));
            ring(level, PURPLE, c, dir, radius, 16);
            level.sendParticles(ParticleTypes.SQUID_INK, c.x, c.y, c.z, 3, radius / 2, radius / 2, radius / 2, 0.02);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 4, radius / 2, radius / 2, radius / 2, 0.4);
        }
        for (int s = 6; s <= 30; s += 8) {
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
            if (bolt == null) continue;
            bolt.moveTo(start.add(dir.scale(s)));
            bolt.setVisualOnly(true);
            level.addFreshEntity(bolt);
        }
        AABB area = new AABB(start, start.add(dir.scale(30))).inflate(radius + 1);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area, x -> valid(x, p))) {
            Vec3 c = e.getBoundingBox().getCenter();
            double along = Math.max(0, Math.min(30, c.subtract(start).dot(dir)));
            if (c.distanceTo(start.add(dir.scale(along))) > radius + e.getBbWidth() / 2) continue;
            Combat.hurt(p, e, damage);
            e.getPersistentData().putUUID(AMATERASU, p.getUUID());
            e.addEffect(new MobEffectInstance(MobEffects.WITHER, 6 * 20, 1), p);
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 3 * 20, 6), p);
            e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 3 * 20, 2), p);
        }
    }

    private static Vec3 rightHand(ServerPlayer p) {
        Vec3 side = Vec3.directionFromRotation(0, p.getYRot() + 90);
        double sign = p.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        return p.getEyePosition().add(p.getLookAngle().scale(0.8)).add(side.scale(0.4 * sign)).add(0, -0.45, 0);
    }

    private static void sphere(ServerLevel level, Vec3 c, double radius, int t) {
        for (int i = 0; i < 3; i++) {
            double a = t * 0.9 + i * Math.PI * 2 / 3;
            Vec3 o = switch (i) {
                case 0 -> new Vec3(Math.cos(a), Math.sin(a), 0);
                case 1 -> new Vec3(0, Math.cos(a), Math.sin(a));
                default -> new Vec3(Math.sin(a), 0, Math.cos(a));
            };
            Vec3 at = c.add(o.scale(radius));
            level.sendParticles(BLUE, at.x, at.y, at.z, 2, 0.03, 0.03, 0.03, 0);
        }
        level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 1, 0.05, 0.05, 0.05, 0.01);
    }

    private static void ring(ServerLevel level, ParticleOptions type, Vec3 c, Vec3 axis, double radius, int points) {
        Vec3 up = Math.abs(axis.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 a = axis.cross(up).normalize();
        Vec3 b = axis.cross(a).normalize();
        for (int i = 0; i < points; i++) {
            double q = Math.PI * 2 * i / points;
            Vec3 at = c.add(a.scale(Math.cos(q) * radius)).add(b.scale(Math.sin(q) * radius));
            level.sendParticles(type, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
    }
}
