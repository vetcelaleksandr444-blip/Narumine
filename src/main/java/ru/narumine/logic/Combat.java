package ru.narumine.logic;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import ru.narumine.entity.ShadowClone;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

public final class Combat {

    /** Anything an ability may damage: not yourself, your pets, your clones or protected players. */
    public static boolean canHit(LivingEntity e, ServerPlayer p) {
        return e != p && e.isAlive() && !(e instanceof ArmorStand) && !e.isSpectator()
                && !(e instanceof TamableAnimal t && t.isOwnedBy(p))
                && !(e instanceof ShadowClone c && p.getUUID().equals(c.ownerId()))
                && !(e instanceof Player o && (o.isCreative() || !p.canHarmPlayer(o)));
    }

    /** Monsters, rival players and whatever is attacking you. */
    public static boolean isFoe(LivingEntity e, ServerPlayer p) {
        return canHit(e, p) && (e instanceof Enemy || e instanceof Player || e instanceof Mob m && m.getTarget() == p);
    }

    public static boolean isBoss(Entity e) {
        return e instanceof EnderDragon || e instanceof WitherBoss || e instanceof Warden;
    }

    public static boolean hurt(ServerPlayer p, LivingEntity target, float amount) {
        target.invulnerableTime = 0;
        return target.hurt(p.damageSources().indirectMagic(p, p), amount);
    }

    public static List<LivingEntity> around(ServerLevel level, Vec3 c, double radius, Predicate<LivingEntity> filter) {
        return new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(radius),
                e -> filter.test(e) && e.getBoundingBox().getCenter().distanceTo(c) <= radius + e.getBbWidth() / 2));
    }

    /** Point the player looks at, stopping at blocks. */
    public static Vec3 lookEnd(ServerPlayer p, double range) {
        Vec3 start = p.getEyePosition();
        Vec3 end = start.add(p.getLookAngle().scale(range));
        var hit = p.level().clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
    }

    /** First living thing on the line of sight, or null. */
    public static LivingEntity looked(ServerPlayer p, double range) {
        Vec3 start = p.getEyePosition();
        Vec3 end = lookEnd(p, range);
        AABB area = p.getBoundingBox().expandTowards(end.subtract(start)).inflate(2);
        return p.level().getEntitiesOfClass(LivingEntity.class, area,
                        e -> canHit(e, p) && e.getBoundingBox().inflate(0.4).clip(start, end).isPresent())
                .stream().min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
    }

    public static void push(LivingEntity e, Vec3 velocity) {
        if (isBoss(e)) return;
        e.setDeltaMovement(velocity);
        e.hurtMarked = true;
    }

    public static void sound(Entity at, SoundEvent s, float volume, float pitch) {
        at.level().playSound(null, at.getX(), at.getY(), at.getZ(), s, SoundSource.PLAYERS, volume, pitch);
    }
}
