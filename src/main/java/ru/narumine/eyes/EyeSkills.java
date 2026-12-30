package ru.narumine.eyes;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import ru.narumine.Narumine;
import ru.narumine.entity.RiftPortal;
import ru.narumine.logic.Combat;
import ru.narumine.shinobi.ShinobiData;

/** The active skills. Each returns true when it actually happened. */
public final class EyeSkills {
    private static final DustParticleOptions BLACK = new DustParticleOptions(new Vector3f(0.12f, 0f, 0.18f), 1.8f);

    public static void cast(ServerPlayer p, ShinobiData d) {
        Ability a = EyeLogic.selected(d);
        if (!a.unlocked(d.eyeStage, d.shin)) return;
        long now = EyeLogic.now(p);
        // A second press dismisses Susanoo.
        if (a == Ability.SUSANOO && d.susanooEnd > now) {
            d.susanooEnd = 0;
            return;
        }
        boolean mangekyo = d.eyeStage == 4 && (a == Ability.AMATERASU || a == Ability.KAMUI);
        if (mangekyo && d.blindUntil > now) {
            EyeLogic.say(p, "msg.narumine.overheat", (d.blindUntil - now + 19) / 20);
            return;
        }
        long left = d.eyeReady[a.ordinal()] - now;
        if (left > 0 && !p.isCreative()) {
            EyeLogic.say(p, "msg.narumine.cooldown", (left + 19) / 20);
            return;
        }
        boolean done = switch (a) {
            case HYPNOSIS -> hypnosis(p);
            case CONTROL -> control(p);
            case AMATERASU -> amaterasu(p);
            case KAMUI -> kamui(p);
            case SUSANOO -> susanoo(p, d);
            case AMENOTEJIKARA -> swap(p);
            case RIFT -> rift(p, d);
            case AMENOMINAKA -> amenominaka(p, d);
            case TSUKUYOMI -> tsukuyomi(p, d);
            case TELEKINESIS -> Telekinesis.start(p);
        };
        if (!done) return;
        d.eyeReady[a.ordinal()] = now + a.cooldown * 20L / (d.eyeStage >= 5 ? 2 : 1);
        if (mangekyo && ++d.uses >= 5) {
            d.uses = 0;
            d.blindUntil = now + 15 * 20;
            p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 15 * 20));
            EyeLogic.say(p, "msg.narumine.blind");
        }
    }

    private static LivingEntity target(ServerPlayer p, double range) {
        LivingEntity e = Combat.looked(p, range);
        if (e == null) EyeLogic.say(p, "msg.narumine.no_target");
        return e;
    }

    private static boolean hypnosis(ServerPlayer p) {
        LivingEntity e = target(p, 20);
        if (e == null) return false;
        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 2), p);
        e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1), p);
        p.serverLevel().sendParticles(ParticleTypes.WITCH, e.getX(), e.getEyeY(), e.getZ(), 20, 0.3, 0.3, 0.3, 0.05);
        Combat.sound(p, SoundEvents.ENDER_EYE_DEATH, 1f, 1.6f);
        return true;
    }

    private static boolean control(ServerPlayer p) {
        LivingEntity e = target(p, 20);
        if (e == null) return false;
        if (!(e instanceof Mob mob) || !Combat.isFoe(e, p) || Combat.isBoss(e)) {
            EyeLogic.say(p, "msg.narumine.no_target");
            return false;
        }
        Effects.control(p, mob);
        Combat.sound(p, SoundEvents.ENDER_EYE_DEATH, 1f, 1.2f);
        return true;
    }

    private static boolean amaterasu(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        LivingEntity e = Combat.looked(p, 30);
        Vec3 at = e != null ? e.position() : Combat.lookEnd(p, 30);
        if (e != null) Effects.blackFire(p, e);
        Effects.blackSpot(p, at);
        level.sendParticles(BLACK, at.x, at.y + 0.5, at.z, 60, 0.6, 0.6, 0.6, 0.02);
        Combat.sound(p, SoundEvents.FIRECHARGE_USE, 1f, 0.7f);
        Combat.sound(p, SoundEvents.WITHER_SHOOT, 1f, 0.7f);
        return true;
    }

    private static boolean kamui(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        Vec3 look = p.getLookAngle();
        Vec3 eye = p.getEyePosition();
        double reach = Combat.lookEnd(p, 40).distanceTo(eye);
        // Step back from the hit point until the whole body fits.
        for (double s = reach; s > 1; s -= 0.5) {
            Vec3 to = eye.add(look.scale(s)).add(0, -p.getEyeHeight(), 0);
            if (!level.getWorldBorder().isWithinBounds(BlockPos.containing(to))) continue;
            if (!level.noCollision(p, p.getBoundingBox().move(to.subtract(p.position())))) continue;
            vortex(level, p.position());
            p.stopRiding();
            p.teleportTo(to.x, to.y, to.z);
            p.fallDistance = 0;
            vortex(level, to);
            Combat.sound(p, SoundEvents.ENDERMAN_TELEPORT, 1f, 1.2f);
            return true;
        }
        EyeLogic.say(p, "msg.narumine.no_room");
        return false;
    }

    private static void vortex(ServerLevel level, Vec3 at) {
        for (int i = 0; i < 60; i++) {
            double a = i * 0.5, r = 1.4 * (1 - i / 60.0);
            level.sendParticles(ParticleTypes.PORTAL, at.x + Math.cos(a) * r, at.y + 1 + Math.sin(a) * r,
                    at.z + Math.sin(a) * r * 0.3, 2, 0.02, 0.02, 0.02, 0.05);
        }
    }

    private static boolean susanoo(ServerPlayer p, ShinobiData d) {
        d.susanooEnd = EyeLogic.now(p) + 30 * 20;
        d.susanooArmored = false;
        Combat.sound(p, SoundEvents.BEACON_ACTIVATE, 1.5f, 0.6f);
        Combat.sound(p, SoundEvents.WARDEN_ROAR, 1f, 0.6f);
        EyeLogic.flash(p, d.eyeStage);
        return true;
    }

    private static boolean swap(ServerPlayer p) {
        LivingEntity e = target(p, 35);
        if (e == null) return false;
        if (Combat.isBoss(e)) {
            EyeLogic.say(p, "msg.narumine.no_target");
            return false;
        }
        Vec3 mine = p.position(), theirs = e.position();
        p.stopRiding();
        e.stopRiding();
        p.teleportTo(theirs.x, theirs.y, theirs.z);
        e.teleportTo(mine.x, mine.y, mine.z);
        p.fallDistance = 0;
        e.fallDistance = 0;
        Combat.sound(p, SoundEvents.ENDERMAN_TELEPORT, 1f, 1.2f);
        Combat.sound(e, SoundEvents.ENDERMAN_TELEPORT, 1f, 1.2f);
        return true;
    }

    /** Overworld -> Nether (sneaking: the End); from anywhere else back to the Overworld. */
    private static boolean rift(ServerPlayer p, ShinobiData d) {
        ResourceKey<Level> to = p.level().dimension() != Level.OVERWORLD ? Level.OVERWORLD
                : p.isShiftKeyDown() ? Level.END : Level.NETHER;
        Vec3 forward = Vec3.directionFromRotation(0, p.getYRot());
        Vec3 at = p.position().add(forward.scale(2.5));
        RiftPortal portal = new RiftPortal(Narumine.PORTAL.get(), p.level());
        portal.moveTo(at.x, at.y, at.z, p.getYRot(), 0);
        portal.init(p.getUUID(), ResourceKey.create(Registries.DIMENSION, to.location()));
        p.level().addFreshEntity(portal);
        if (d.susanooEnd > EyeLogic.now(p)) d.susanooArmored = true;
        Combat.sound(p, SoundEvents.ENDERMAN_TELEPORT, 1f, 0.6f);
        return true;
    }

    /** 12 s: fire (or, when sneaking, ice) and weightlessness for every foe within 20 blocks. */
    private static boolean amenominaka(ServerPlayer p, ShinobiData d) {
        ServerLevel level = p.serverLevel();
        boolean ice = p.isShiftKeyDown();
        for (LivingEntity e : Combat.around(level, p.position(), 20, x -> Combat.isFoe(x, p)))
            Effects.domain(p, e, ice);
        for (int r = 3; r <= 15; r += 3)
            for (int i = 0; i < r * 8; i++) {
                double a = Math.PI * 2 * i / (r * 8);
                level.sendParticles(ice ? ParticleTypes.SNOWFLAKE : ParticleTypes.LAVA,
                        p.getX() + Math.cos(a) * r, p.getY() + 0.2, p.getZ() + Math.sin(a) * r, 1, 0, 0.1, 0, 0);
            }
        Combat.sound(p, SoundEvents.ENDERMAN_TELEPORT, 2f, 0.5f);
        EyeLogic.flash(p, d.eyeStage);
        return true;
    }

    private static boolean tsukuyomi(ServerPlayer p, ShinobiData d) {
        for (LivingEntity e : Combat.around(p.serverLevel(), p.position(), 40, x -> Combat.canHit(x, p)))
            Effects.paralyze(p, e);
        Combat.sound(p, SoundEvents.BELL_RESONATE, 4f, 0.5f);
        EyeLogic.flash(p, d.eyeStage);
        return true;
    }
}
