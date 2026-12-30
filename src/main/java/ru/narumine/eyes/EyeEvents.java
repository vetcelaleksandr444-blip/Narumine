package ru.narumine.eyes;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.narumine.Narumine;
import ru.narumine.logic.Combat;
import ru.narumine.shinobi.ShinobiCapability;

@Mod.EventBusSubscriber(modid = Narumine.ID)
public final class EyeEvents {

    @SubscribeEvent
    public static void playerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        ShinobiCapability.get(p).ifPresent(d -> EyeLogic.tick(p, d));
        Telekinesis.tick(p);
    }

    @SubscribeEvent
    public static void levelTick(TickEvent.LevelTickEvent e) {
        if (e.phase == TickEvent.Phase.END && e.level instanceof ServerLevel level) Effects.tickSpots(level);
    }

    @SubscribeEvent
    public static void livingTick(LivingEvent.LivingTickEvent e) {
        if (e.getEntity().level() instanceof ServerLevel level) Effects.tick(e.getEntity(), level);
    }

    /** Stages 1-3: 2, 10 and 20 villagers. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void death(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof Villager) || !(e.getSource().getEntity() instanceof ServerPlayer p)) return;
        ShinobiCapability.get(p).ifPresent(d -> {
            d.villagerKills++;
            int stage = d.villagerKills >= 20 ? 3 : d.villagerKills >= 10 ? 2 : d.villagerKills >= 2 ? 1 : 0;
            EyeLogic.awaken(p, d, stage);
        });
    }

    /** Stage 4: left at one heart or less by a hostile mob, and still alive. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void nearDeath(LivingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getSource().getEntity() instanceof Enemy)) return;
        float left = p.getHealth() - e.getAmount();
        if (left > 0 && left <= 2f) nearDeathAwaken(p);
    }

    /** Stage 4, second way: a Totem of Undying saves the player. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void totem(LivingUseTotemEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) nearDeathAwaken(p);
    }

    private static void nearDeathAwaken(ServerPlayer p) {
        ShinobiCapability.get(p).ifPresent(d -> {
            if (d.eyeStage == 3) EyeLogic.awaken(p, d, 4);
        });
    }

    @SubscribeEvent
    public static void drops(LivingDropsEvent e) {
        LivingEntity dead = e.getEntity();
        if (!(dead instanceof WitherBoss || dead instanceof Warden || dead instanceof ElderGuardian)) return;
        if (dead.getRandom().nextFloat() >= 0.25f) return;
        e.getDrops().add(new ItemEntity(dead.level(), dead.getX(), dead.getY(), dead.getZ(),
                new ItemStack(Narumine.SCROLL.get())));
    }

    /** Dodging (stages 2 and 3) and paralysis. */
    @SubscribeEvent
    public static void attacked(LivingAttackEvent e) {
        var source = e.getSource();
        if (source.getEntity() instanceof LivingEntity attacker && Effects.isParalyzed(attacker)) {
            e.setCanceled(true);
            return;
        }
        if (!(e.getEntity() instanceof ServerPlayer p) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        ShinobiCapability.get(p).ifPresent(d -> {
            if (!d.eyesOn) return;
            boolean projectile = source.is(DamageTypeTags.IS_PROJECTILE);
            boolean melee = !projectile && source.getDirectEntity() instanceof LivingEntity
                    && source.getDirectEntity() == source.getEntity();
            if (projectile && d.eyeStage >= 2 && p.getRandom().nextFloat() < 0.4f) {
                Vec3 side = Vec3.directionFromRotation(0, p.getYRot() + 90).scale(p.getRandom().nextBoolean() ? 0.8 : -0.8);
                p.setDeltaMovement(side.x, 0.15, side.z);
                p.hurtMarked = true;
            } else if (!(melee && d.eyeStage >= 3 && p.getRandom().nextFloat() < 0.5f)) {
                return;
            }
            e.setCanceled(true);
            p.serverLevel().sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 1, p.getZ(), 8, 0.3, 0.5, 0.3, 0.02);
        });
    }

    /** Susanoo soaks 80% (armored 90%) and throws back whoever its owner strikes. */
    @SubscribeEvent
    public static void hurt(LivingHurtEvent e) {
        var source = e.getSource();
        if (e.getEntity() instanceof ServerPlayer p && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            ShinobiCapability.get(p).ifPresent(d -> {
                if (d.eyesOn && EyeLogic.susanooOn(p, d))
                    e.setAmount(e.getAmount() * (d.susanooArmored ? 0.1f : 0.2f));
            });
        }
        if (source.getDirectEntity() instanceof ServerPlayer p && source.getEntity() == p) {
            ShinobiCapability.get(p).ifPresent(d -> {
                if (!d.eyesOn || !EyeLogic.susanooOn(p, d)) return;
                Vec3 look = Vec3.directionFromRotation(0, p.getYRot());
                Combat.push(e.getEntity(), new Vec3(look.x * 1.8, 0.6, look.z * 1.8));
            });
        }
    }

    @SubscribeEvent
    public static void controlledTarget(LivingChangeTargetEvent e) {
        var mob = e.getEntity();
        var target = e.getNewTarget();
        if (target != null && Effects.isControlled(mob)
                && target.getUUID().equals(mob.getPersistentData().getUUID(Effects.CONTROL_OWNER)))
            e.setCanceled(true);
    }

    @SubscribeEvent
    public static void paralyzedAttack(AttackEntityEvent e) {
        if (!e.getEntity().level().isClientSide() && Effects.isParalyzed(e.getEntity())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) EyeLogic.sync(p);
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) EyeLogic.sync(p);
    }

    @SubscribeEvent
    public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        Telekinesis.stop(e.getEntity().getUUID());
        if (e.getEntity() instanceof ServerPlayer p) EyeLogic.sync(p);
    }

    @SubscribeEvent
    public static void tracking(PlayerEvent.StartTracking e) {
        if (e.getTarget() instanceof ServerPlayer about && e.getEntity() instanceof ServerPlayer viewer)
            EyeLogic.syncTo(about, viewer);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent e) { Telekinesis.stop(e.getEntity().getUUID()); }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent e) {
        Telekinesis.clear();
        Effects.clear();
    }

    /** For testing, operators only: /narumine eyes <0-7> */
    @SubscribeEvent
    public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("narumine").requires(s -> s.hasPermission(2))
                .then(Commands.literal("eyes").then(Commands.argument("stage", IntegerArgumentType.integer(0, 7))
                        .executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            int stage = IntegerArgumentType.getInteger(c, "stage");
                            ShinobiCapability.get(p).ifPresent(d -> {
                                d.eyeStage = 0;
                                d.eyesOn = false;
                                d.susanooEnd = 0;
                                EyeLogic.awaken(p, d, stage);
                                EyeLogic.sync(p);
                            });
                            return 1;
                        }))));
    }
}
