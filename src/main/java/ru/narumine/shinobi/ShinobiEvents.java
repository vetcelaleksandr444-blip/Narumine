package ru.narumine.shinobi;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.narumine.Narumine;
import ru.narumine.entity.ShadowClone;

import java.util.UUID;

@Mod.EventBusSubscriber(modid = Narumine.ID)
public final class ShinobiEvents {

    @SubscribeEvent
    public static void playerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        ShinobiCapability.get(p).ifPresent(d -> {
            ShinobiSkills.tick(p, d);
            Rasengan.tick(p, d);
        });
    }

    /** A player and their clones do not hurt each other. */
    @SubscribeEvent
    public static void friendlyFire(LivingAttackEvent e) {
        var attacker = e.getSource().getEntity();
        var victim = e.getEntity();
        if (attacker == null) return;
        UUID a = attacker instanceof ShadowClone c ? c.ownerId() : attacker.getUUID();
        UUID v = victim instanceof ShadowClone c ? c.ownerId() : victim.getUUID();
        boolean clones = attacker instanceof ShadowClone || victim instanceof ShadowClone;
        if (clones && a != null && a.equals(v)) e.setCanceled(true);
    }

    /** Sage mode: 35% less incoming damage. Void and /kill are not reduced. */
    @SubscribeEvent
    public static void hurt(LivingHurtEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        ShinobiCapability.get(p).ifPresent(d -> {
            if (ShinobiSkills.sageOn(p, d)) e.setAmount(e.getAmount() * 0.65f);
        });
    }

    /** Sage mode high jumps must not end in fall damage. */
    @SubscribeEvent
    public static void fall(LivingFallEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ShinobiCapability.get(p).ifPresent(d -> {
            if (ShinobiSkills.sageOn(p, d)) e.setDistance(Math.max(0, e.getDistance() - 4));
        });
    }

    /** Black flame: burns until the victim dies, water does not help. */
    @SubscribeEvent
    public static void amaterasu(LivingEvent.LivingTickEvent e) {
        LivingEntity living = e.getEntity();
        if (!(living.level() instanceof ServerLevel level) || !living.getPersistentData().hasUUID(Rasengan.AMATERASU)) return;
        living.setRemainingFireTicks(40);
        if (living.tickCount % 4 == 0)
            level.sendParticles(ParticleTypes.SQUID_INK, living.getX(), living.getY() + living.getBbHeight() / 2, living.getZ(),
                    2, living.getBbWidth() / 2, living.getBbHeight() / 3, living.getBbWidth() / 2, 0.01);
        if (living.tickCount % 20 == 0) living.hurt(level.damageSources().magic(), 2f);
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) ShinobiSkills.sync(p);
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) ShinobiSkills.sync(p);
    }

    @SubscribeEvent
    public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        Rasengan.cancel(e.getEntity().getUUID());
        if (e.getEntity() instanceof ServerPlayer p) ShinobiSkills.sync(p);
    }

    @SubscribeEvent
    public static void tracking(PlayerEvent.StartTracking e) {
        if (e.getTarget() instanceof ServerPlayer about && e.getEntity() instanceof ServerPlayer viewer)
            ShinobiSkills.syncTo(about, viewer);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent e) { Rasengan.cancel(e.getEntity().getUUID()); }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent e) { Rasengan.clear(); }
}
