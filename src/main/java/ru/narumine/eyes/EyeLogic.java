package ru.narumine.eyes;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.network.PacketDistributor;
import ru.narumine.Net;
import ru.narumine.logic.Combat;
import ru.narumine.shinobi.ShinobiCapability;
import ru.narumine.shinobi.ShinobiData;

import java.util.UUID;

/** State changes: awakening, the G and V keys, passives and sync. */
public final class EyeLogic {
    public enum Key { TOGGLE, CYCLE, CAST }

    private static final UUID SPEED_ID = UUID.fromString("5a0e9b12-44c1-4f0a-8a7e-0d2b3c4e5f01");
    private static final UUID SUSANOO_ID = UUID.fromString("5a0e9b12-44c1-4f0a-8a7e-0d2b3c4e5f02");

    public static long now(ServerPlayer p) { return p.server.overworld().getGameTime(); }

    public static boolean susanooOn(ServerPlayer p, ShinobiData d) { return d.susanooEnd > now(p); }

    public static void key(ServerPlayer p, Key key) {
        ShinobiCapability.get(p).ifPresent(d -> {
            if (d.eyeStage == 0 && !d.shin) {
                say(p, "msg.narumine.no_eyes");
                return;
            }
            switch (key) {
                case TOGGLE -> toggle(p, d);
                case CYCLE -> cycle(p, d);
                case CAST -> {
                    if (!d.eyesOn) say(p, "msg.narumine.eyes_off");
                    else EyeSkills.cast(p, d);
                }
            }
            sync(p);
        });
    }

    /** A skill's own key. The eyes must be on (G). */
    public static void cast(ServerPlayer p, int index) {
        if (index < 0 || index >= Ability.values().length) return;
        Ability ability = Ability.values()[index];
        ShinobiCapability.get(p).ifPresent(d -> {
            if (d.eyeStage == 0 && !d.shin) say(p, "msg.narumine.no_eyes");
            else if (!d.eyesOn) say(p, "msg.narumine.eyes_off");
            else if (!ability.unlocked(d.eyeStage, d.shin)) {
                if (ability == Ability.TELEKINESIS) say(p, "msg.narumine.locked_shin");
                else say(p, "msg.narumine.locked", ability.stage);
            } else {
                d.skill = index;
                EyeSkills.cast(p, d);
                sync(p);
            }
        });
    }

    private static void toggle(ServerPlayer p, ShinobiData d) {
        d.eyesOn = !d.eyesOn;
        if (!d.eyesOn) {
            d.susanooEnd = 0;
            return;
        }
        if (!selected(d).unlocked(d.eyeStage, d.shin)) cycle(p, d);
        Combat.sound(p, SoundEvents.ENDER_EYE_DEATH, 1f, 1.6f);
        if (d.eyeStage >= 4) flash(p, d.eyeStage);
    }

    public static Ability selected(ShinobiData d) {
        return Ability.values()[Math.floorMod(d.skill, Ability.values().length)];
    }

    private static void cycle(ServerPlayer p, ShinobiData d) {
        Ability[] all = Ability.values();
        for (int i = 1; i <= all.length; i++) {
            Ability next = all[Math.floorMod(d.skill + i, all.length)];
            if (next.unlocked(d.eyeStage, d.shin)) {
                d.skill = next.ordinal();
                p.displayClientMessage(Component.translatable(next.key()), true);
                Combat.sound(p, SoundEvents.ENDER_EYE_DEATH, 0.5f, 1.6f);
                return;
            }
        }
        say(p, "msg.narumine.no_skills");
    }

    public static void awaken(ServerPlayer p, ShinobiData d, int stage) {
        if (stage <= d.eyeStage) return;
        d.eyeStage = stage;
        d.eyesOn = true;
        d.uses = 0;
        if (stage >= 5) clearBlindness(p, d);
        for (Ability a : Ability.values())
            if (a.stage == stage) { d.skill = a.ordinal(); break; }
        p.sendSystemMessage(Component.translatable("msg.narumine.awaken." + stage)
                .withStyle(stage >= 6 ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.RED, ChatFormatting.BOLD));
        Combat.sound(p, SoundEvents.ENDER_EYE_DEATH, 1.5f, 1.6f);
        flash(p, stage);
        sync(p);
    }

    private static void clearBlindness(ServerPlayer p, ShinobiData d) {
        if (d.blindUntil > now(p)) p.removeEffect(MobEffects.BLINDNESS);
        d.blindUntil = 0;
    }

    public static void tick(ServerPlayer p, ShinobiData d) {
        boolean on = d.eyesOn && d.eyeStage >= 1;
        boolean susanoo = d.eyesOn && susanooOn(p, d);
        modifier(p, Attributes.MOVEMENT_SPEED, SPEED_ID, on, 0.15, AttributeModifier.Operation.MULTIPLY_TOTAL);
        modifier(p, Attributes.ATTACK_DAMAGE, SUSANOO_ID, susanoo, 10, AttributeModifier.Operation.ADDITION);
        if (on && p.tickCount % 20 == 0) {
            for (var e : Combat.around(p.serverLevel(), p.position(), 25, x -> x != p && x.isAlive() && !x.isSpectator()))
                e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, true, false), p);
        }
        if (d.susanooWasOn != susanoo) {
            d.susanooWasOn = susanoo;
            if (!susanoo) d.susanooArmored = false;
            sync(p);
        }
    }

    private static void modifier(ServerPlayer p, Attribute attribute, UUID id, boolean on, double amount,
                                 AttributeModifier.Operation op) {
        AttributeInstance inst = p.getAttribute(attribute);
        if (inst == null) return;
        boolean has = inst.getModifier(id) != null;
        if (on && !has) inst.addTransientModifier(new AttributeModifier(id, "narumine.eyes", amount, op));
        else if (!on && has) inst.removeModifier(id);
    }

    public static void say(ServerPlayer p, String key, Object... args) {
        p.displayClientMessage(Component.translatable(key, args).withStyle(ChatFormatting.RED), true);
    }

    /** The 1.2 s screen animation. */
    public static void flash(ServerPlayer p, int stage) {
        Net.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Net.EyeFlash(stage));
    }

    private static Net.EyeSync packet(ServerPlayer p, ShinobiData d) {
        long now = now(p);
        int[] cooldowns = new int[Ability.values().length];
        for (int i = 0; i < cooldowns.length; i++) cooldowns[i] = (int) Math.max(0, d.eyeReady[i] - now);
        return new Net.EyeSync(p.getId(), d.eyeStage, d.shin, d.eyesOn, selected(d).ordinal(),
                !d.eyesOn || d.susanooEnd <= now ? 0 : d.susanooArmored ? 2 : 1,
                cooldowns, d.uses);
    }

    public static void sync(ServerPlayer p) {
        ShinobiCapability.get(p).ifPresent(d ->
                Net.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p), packet(p, d)));
    }

    public static void syncTo(ServerPlayer about, ServerPlayer viewer) {
        ShinobiCapability.get(about).ifPresent(d ->
                Net.CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer), packet(about, d)));
    }
}
