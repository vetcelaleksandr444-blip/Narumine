package ru.narumine.shinobi;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.network.PacketDistributor;
import org.joml.Vector3f;
import ru.narumine.Narumine;
import ru.narumine.Net;
import ru.narumine.entity.ShadowClone;
import ru.narumine.logic.Combat;

import java.util.UUID;

/** Server side of the four skills: cloak (X), clones (C), rasengan (F), sage mode (R). */
public final class ShinobiSkills {
    public enum Skill { CLOAK, CLONES, RASENGAN, SAGE }

    // Balance. Ticks: 20 = 1 second.
    private static final int CLOAK_TIME = 60 * 20, CLOAK_COOLDOWN = 150 * 20;
    private static final int SAGE_TIME = 45 * 20, SAGE_COOLDOWN = 120 * 20;
    private static final int CLONE_COOLDOWN = 40 * 20;
    public static final int RASENGAN_COOLDOWN = 12 * 20;
    private static final double TAIL_STEP = 1.2;
    private static final double CLOAK_DAMAGE = 0.30, CLOAK_SPEED = 0.20;

    private static final UUID CLOAK_DAMAGE_ID = UUID.fromString("7f1c2a40-9d0e-4b7a-9c1f-3a5d6e8f0a11");
    private static final UUID CLOAK_SPEED_ID = UUID.fromString("7f1c2a40-9d0e-4b7a-9c1f-3a5d6e8f0a12");
    private static final UUID SAGE_REACH_ID = UUID.fromString("7f1c2a40-9d0e-4b7a-9c1f-3a5d6e8f0a13");

    private static final DustParticleOptions CHAKRA = new DustParticleOptions(new Vector3f(1f, 0.3f, 0f), 1.3f);

    public static long now(ServerPlayer p) { return p.server.overworld().getGameTime(); }

    public static boolean cloakOn(ServerPlayer p, ShinobiData d) { return d.cloakEnd > now(p); }

    public static boolean sageOn(ServerPlayer p, ShinobiData d) { return d.sageEnd > now(p); }

    /** 1.2x per open tail, but only while the cloak is active. */
    public static double power(ServerPlayer p, ShinobiData d) {
        return cloakOn(p, d) ? Math.pow(TAIL_STEP, d.tails()) : 1;
    }

    public static void use(ServerPlayer p, Skill skill) {
        ShinobiCapability.get(p).ifPresent(d -> {
            if (!d.headband) {
                message(p, "msg.narumine.no_headband");
                return;
            }
            switch (skill) {
                case CLOAK -> cloak(p, d);
                case CLONES -> clones(p, d);
                case RASENGAN -> {
                    if (d.tails() < 2) message(p, "msg.narumine.need_tails", 2);
                    else if (ready(p, d.rasenganReady)) Rasengan.start(p);
                }
                case SAGE -> sage(p, d);
            }
            sync(p);
        });
    }

    private static void cloak(ServerPlayer p, ShinobiData d) {
        if (cloakOn(p, d) || !ready(p, d.cloakReady)) return;
        d.cloakEnd = now(p) + CLOAK_TIME;
        d.cloakReady = now(p) + CLOAK_COOLDOWN;
        d.cloakWasOn = true;
        Combat.sound(p, SoundEvents.ENDER_DRAGON_GROWL, 0.8f, 1.4f);
    }

    private static void sage(ServerPlayer p, ShinobiData d) {
        if (d.tails() < 3) {
            message(p, "msg.narumine.need_tails", 3);
            return;
        }
        if (sageOn(p, d) || !ready(p, d.sageReady)) return;
        d.sageEnd = now(p) + SAGE_TIME;
        d.sageReady = now(p) + SAGE_COOLDOWN;
        d.sageWasOn = true;
        Combat.sound(p, SoundEvents.BEACON_ACTIVATE, 1f, 1.3f);
    }

    private static void clones(ServerPlayer p, ShinobiData d) {
        if (!ready(p, d.cloneReady)) return;
        d.cloneReady = now(p) + CLONE_COOLDOWN;
        ServerLevel level = p.serverLevel();
        int count = cloakOn(p, d) ? 1 + d.tails() : 1;
        double strength = 0.7 * power(p, d);
        // The cloak bonus is removed first, so it is not counted on top of the tail multiplier.
        double damage = p.getAttributeValue(Attributes.ATTACK_DAMAGE) / (cloakOn(p, d) ? 1 + CLOAK_DAMAGE : 1);
        for (int i = 0; i < count; i++) {
            ShadowClone clone = new ShadowClone(Narumine.CLONE.get(), level);
            double angle = Math.PI * 2 * i / count;
            Vec3 at = p.position().add(Math.cos(angle) * 1.8, 0, Math.sin(angle) * 1.8);
            clone.moveTo(at.x, at.y, at.z, p.getYRot(), 0);
            if (!level.noCollision(clone)) clone.moveTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0);
            clone.init(p, p.getMaxHealth() * strength, damage * strength);
            level.addFreshEntity(clone);
            level.sendParticles(ParticleTypes.POOF, clone.getX(), clone.getY() + 1, clone.getZ(), 20, 0.3, 0.6, 0.3, 0.02);
        }
        Combat.sound(p, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1f, 1f);
    }

    public static void tick(ServerPlayer p, ShinobiData d) {
        boolean cloak = d.headband && cloakOn(p, d);
        boolean sage = d.headband && sageOn(p, d);
        modifier(p, Attributes.ATTACK_DAMAGE, CLOAK_DAMAGE_ID, cloak, CLOAK_DAMAGE, AttributeModifier.Operation.MULTIPLY_TOTAL);
        modifier(p, Attributes.MOVEMENT_SPEED, CLOAK_SPEED_ID, cloak, CLOAK_SPEED, AttributeModifier.Operation.MULTIPLY_TOTAL);
        modifier(p, ForgeMod.ENTITY_REACH.get(), SAGE_REACH_ID, sage, 2.5, AttributeModifier.Operation.ADDITION);

        ServerLevel level = p.serverLevel();
        if (cloak && p.tickCount % 3 == 0) {
            level.sendParticles(CHAKRA, p.getX(), p.getY() + 0.9, p.getZ(), 6, 0.35, 0.6, 0.35, 0.02);
            level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 0.3, p.getZ(), 2, 0.3, 0.2, 0.3, 0.02);
        }
        if (sage && p.tickCount % 20 == 0) {
            p.addEffect(new MobEffectInstance(MobEffects.JUMP, 40, 2, true, false));
            for (var e : Combat.around(level, p.position(), 40, x -> x != p && x.isAlive() && !x.isSpectator()))
                e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, true, false), p);
        }
        if (d.cloakWasOn != cloak || d.sageWasOn != sage) {
            d.cloakWasOn = cloak;
            d.sageWasOn = sage;
            sync(p);
        }
    }

    private static void modifier(ServerPlayer p, Attribute attribute, UUID id, boolean on, double amount,
                                 AttributeModifier.Operation op) {
        AttributeInstance inst = p.getAttribute(attribute);
        if (inst == null) return;
        boolean has = inst.getModifier(id) != null;
        if (on && !has) inst.addTransientModifier(new AttributeModifier(id, "narumine.shinobi", amount, op));
        else if (!on && has) inst.removeModifier(id);
    }

    private static boolean ready(ServerPlayer p, long readyAt) {
        long left = readyAt - now(p);
        if (left <= 0 || p.isCreative()) return true;
        message(p, "msg.narumine.cooldown", (left + 19) / 20);
        return false;
    }

    public static void message(ServerPlayer p, String key, Object... args) {
        p.displayClientMessage(Component.translatable(key, args).withStyle(ChatFormatting.RED), true);
    }

    private static Net.ShinobiSync packet(ServerPlayer p, ShinobiData d) {
        long now = now(p);
        return new Net.ShinobiSync(p.getId(), d.headband, d.tails(),
                left(d.cloakEnd, now), left(d.sageEnd, now), Rasengan.phase(p.getUUID()),
                left(d.cloakReady, now), left(d.cloneReady, now), left(d.rasenganReady, now), left(d.sageReady, now));
    }

    private static int left(long until, long now) { return (int) Math.max(0, until - now); }

    /** To the player and everyone who can see them. */
    public static void sync(ServerPlayer p) {
        ShinobiCapability.get(p).ifPresent(d ->
                Net.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p), packet(p, d)));
    }

    public static void syncTo(ServerPlayer about, ServerPlayer viewer) {
        ShinobiCapability.get(about).ifPresent(d ->
                Net.CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer), packet(about, d)));
    }
}
