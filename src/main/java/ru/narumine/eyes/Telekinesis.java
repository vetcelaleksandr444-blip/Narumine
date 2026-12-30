package ru.narumine.eyes;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.Vec3;
import ru.narumine.logic.Combat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.UUID;

/** Shin branch: dropped items and arrows rise around the player, then fly at the target. Nothing is destroyed. */
public final class Telekinesis {
    private static final class Volley {
        final List<Entity> things;
        Vec3 aim;
        int ticks;

        Volley(List<Entity> things) { this.things = things; }
    }

    private static final Map<UUID, Volley> ACTIVE = new HashMap<>();

    static boolean start(ServerPlayer p) {
        if (ACTIVE.containsKey(p.getUUID())) return false;
        List<Entity> things = new ArrayList<>(p.level().getEntities(p, p.getBoundingBox().inflate(15),
                e -> e.isAlive() && (e instanceof ItemEntity || e instanceof AbstractArrow)));
        if (things.isEmpty()) {
            EyeLogic.say(p, "msg.narumine.no_items");
            return false;
        }
        if (things.size() > 24) things.subList(24, things.size()).clear();
        for (Entity e : things) {
            e.setNoGravity(true);
            e.noPhysics = true;
            if (e instanceof ItemEntity item) item.setPickUpDelay(60);
        }
        ACTIVE.put(p.getUUID(), new Volley(things));
        Combat.sound(p, SoundEvents.ENDER_EYE_DEATH, 1f, 0.8f);
        return true;
    }

    public static void tick(ServerPlayer p) {
        Volley v = ACTIVE.get(p.getUUID());
        if (v == null) return;
        if (!p.isAlive() || v.ticks > 60 || v.things.isEmpty()) {
            stop(p.getUUID());
            return;
        }
        ServerLevel level = p.serverLevel();
        int t = v.ticks++;
        if (t == 20) v.aim = Combat.lookEnd(p, 30);
        if (t == 20) {
            var looked = Combat.looked(p, 30);
            if (looked != null) v.aim = looked.getBoundingBox().getCenter();
        }
        for (int i = v.things.size() - 1; i >= 0; i--) {
            Entity e = v.things.get(i);
            if (!e.isAlive() || e.level() != level) {
                release(v.things.remove(i));
                continue;
            }
            Vec3 want;
            if (t < 20) {
                double a = Math.PI * 2 * i / v.things.size() + t * 0.15;
                want = p.position().add(Math.cos(a) * 2.2, 2.2, Math.sin(a) * 2.2);
            } else {
                want = v.aim;
            }
            Vec3 step = want.subtract(e.position());
            double max = t < 20 ? 0.8 : 2.0;
            if (step.length() > max) step = step.normalize().scale(max);
            e.setPos(e.getX() + step.x, e.getY() + step.y, e.getZ() + step.z);
            e.setDeltaMovement(Vec3.ZERO);
            e.hasImpulse = true;
            level.sendParticles(ParticleTypes.CRIT, e.getX(), e.getY(), e.getZ(), 1, 0, 0, 0, 0);
            if (t >= 20 && e.position().distanceToSqr(v.aim) < 0.5) {
                float damage = damage(e);
                for (var hit : Combat.around(level, v.aim, 1.5, x -> Combat.canHit(x, p))) Combat.hurt(p, hit, damage);
                release(v.things.remove(i));
            }
        }
    }

    private static float damage(Entity e) {
        if (e instanceof ItemEntity item) {
            double bonus = item.getItem().getAttributeModifiers(EquipmentSlot.MAINHAND).get(Attributes.ATTACK_DAMAGE)
                    .stream().mapToDouble(m -> m.getAmount()).sum();
            return (float) (4 + Math.max(0, bonus));
        }
        return 6;
    }

    private static void release(Entity e) {
        e.setNoGravity(false);
        e.noPhysics = false;
    }

    public static void stop(UUID id) {
        Volley v = ACTIVE.remove(id);
        if (v != null) v.things.forEach(Telekinesis::release);
    }

    public static void clear() {
        for (UUID id : ACTIVE.keySet().toArray(new UUID[0])) stop(id);
    }
}
