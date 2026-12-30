package ru.narumine.eyes;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import ru.narumine.logic.Combat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Lasting effects, stored as tags on the victim so they survive a chunk reload. */
public final class Effects {
    private static final String BLACK_UNTIL = "nm_black_until";
    public static final String CONTROL_UNTIL = "nm_control_until";
    public static final String CONTROL_OWNER = "nm_control_owner";
    private static final String PARA_UNTIL = "nm_para_until";
    private static final String PARA_Y = "nm_para_y";
    private static final DustParticleOptions FIRE = new DustParticleOptions(new Vector3f(0.18f, 0f, 0.25f), 1.5f);

    private record Spot(ResourceKey<Level> level, Vec3 pos, long until, UUID owner) {}

    private static final List<Spot> SPOTS = new ArrayList<>();

    private static long time(LivingEntity e) { return e.getServer().overworld().getGameTime(); }

    public static void blackFire(ServerPlayer p, LivingEntity e) {
        e.getPersistentData().putLong(BLACK_UNTIL, time(p) + 200);
    }

    /** Black flames on the ground: no blocks are placed or burned. */
    public static void blackSpot(ServerPlayer p, Vec3 pos) {
        SPOTS.add(new Spot(p.level().dimension(), pos, time(p) + 200, p.getUUID()));
    }

    public static void control(ServerPlayer p, Mob mob) {
        mob.getPersistentData().putLong(CONTROL_UNTIL, time(p) + 300);
        mob.getPersistentData().putUUID(CONTROL_OWNER, p.getUUID());
        mob.setTarget(null);
    }

    public static boolean isControlled(LivingEntity e) {
        return e.getServer() != null && e.getPersistentData().getLong(CONTROL_UNTIL) > time(e);
    }

    public static boolean isParalyzed(LivingEntity e) {
        return e.getServer() != null && e.getPersistentData().getLong(PARA_UNTIL) > time(e);
    }

    public static void domain(ServerPlayer p, LivingEntity e, boolean ice) {
        int ticks = 12 * 20;
        e.addEffect(new MobEffectInstance(MobEffects.LEVITATION, ticks, 0), p);
        if (ice) {
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 3), p);
            e.setTicksFrozen(e.getTicksRequiredToFreeze() + ticks);
        } else {
            e.setSecondsOnFire(12);
        }
        e.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, ticks + 100, 0), p);
    }

    public static void paralyze(ServerPlayer p, LivingEntity e) {
        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200, 255), p);
        e.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 200, 255), p);
        e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 200, 0), p);
        if (Combat.isBoss(e)) return;
        e.stopRiding();
        e.getPersistentData().putLong(PARA_UNTIL, time(p) + 200);
        e.getPersistentData().putDouble(PARA_Y, e.getY() + 2);
    }

    /** Called for every living entity every tick. */
    public static void tick(LivingEntity e, ServerLevel level) {
        CompoundTag tag = e.getPersistentData();
        long now = level.getServer().overworld().getGameTime();

        if (tag.contains(BLACK_UNTIL)) {
            if (tag.getLong(BLACK_UNTIL) <= now) {
                tag.remove(BLACK_UNTIL);
                e.clearFire();
            } else {
                e.setRemainingFireTicks(20);
                level.sendParticles(FIRE, e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(), 3,
                        e.getBbWidth() / 2, e.getBbHeight() / 3, e.getBbWidth() / 2, 0);
                if (now % 10 == 0) e.hurt(level.damageSources().magic(), 3f);
            }
        }

        if (tag.contains(PARA_UNTIL)) {
            if (tag.getLong(PARA_UNTIL) <= now) {
                tag.remove(PARA_UNTIL);
                e.fallDistance = 0;
                e.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0));
            } else {
                double up = Math.max(-0.2, Math.min(0.2, (tag.getDouble(PARA_Y) - e.getY()) * 0.3));
                e.setDeltaMovement(0, up, 0);
                e.fallDistance = 0;
                e.hurtMarked = true;
            }
        }

        if (e instanceof Mob mob && tag.contains(CONTROL_UNTIL)) {
            if (tag.getLong(CONTROL_UNTIL) <= now) {
                tag.remove(CONTROL_UNTIL);
                mob.setTarget(null);
                mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
            } else if (mob.tickCount % 10 == 0) {
                LivingEntity next = level.getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(16),
                                m -> m != mob && m instanceof Enemy && m.isAlive() && !isControlled(m))
                        .stream().min(Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
                if (next != null) {
                    mob.setTarget(next);
                    mob.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, next);
                }
            }
        }
    }

    public static void tickSpots(ServerLevel level) {
        long now = level.getServer().overworld().getGameTime();
        SPOTS.removeIf(s -> s.until() <= now);
        for (Spot s : SPOTS) {
            if (s.level() != level.dimension()) continue;
            Vec3 at = s.pos();
            level.sendParticles(FIRE, at.x, at.y + 0.3, at.z, 8, 0.6, 0.3, 0.6, 0);
            level.sendParticles(ParticleTypes.SMOKE, at.x, at.y + 0.4, at.z, 2, 0.5, 0.3, 0.5, 0.01);
            if (now % 10 != 0) continue;
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(s.owner());
            if (owner == null) continue;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(1.2),
                    x -> Combat.canHit(x, owner)))
                e.getPersistentData().putLong(BLACK_UNTIL, now + 200);
        }
    }

    public static void clear() { SPOTS.clear(); }
}
