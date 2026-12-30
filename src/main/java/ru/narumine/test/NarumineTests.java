package ru.narumine.test;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import ru.narumine.Narumine;
import ru.narumine.entity.RiftPortal;
import ru.narumine.entity.ShadowClone;
import ru.narumine.eyes.Ability;
import ru.narumine.eyes.Effects;
import ru.narumine.eyes.EyeLogic;
import ru.narumine.shinobi.ShinobiCapability;
import ru.narumine.shinobi.ShinobiData;
import ru.narumine.shinobi.ShinobiSkills;

import java.util.UUID;

/** Run by CI on a real server: ./gradlew runGameTestServer. Keys and rendering are not covered. */
@GameTestHolder(Narumine.ID)
@PrefixGameTestTemplate(false)
public class NarumineTests {

    private static ServerPlayer player(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "tester"));
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        p.connection = new ServerGamePacketListenerImpl(level.getServer(), connection, p);
        Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(8, 1, 3)));
        p.moveTo(at.x, at.y, at.z, 0, 0);
        level.addNewPlayer(p);
        return p;
    }

    private static ShinobiData data(ServerPlayer p) {
        return ShinobiCapability.get(p).orElseThrow(() -> new GameTestAssertException("player has no capability"));
    }

    private static <T extends Mob> T mob(GameTestHelper h, EntityType<T> type) {
        T mob = h.spawn(type, new BlockPos(8, 1, 8));
        mob.setNoAi(true);
        return mob;
    }

    private static void aim(ServerPlayer p, LivingEntity at) {
        p.lookAt(EntityAnchorArgument.Anchor.EYES, at.getBoundingBox().getCenter());
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new GameTestAssertException(what);
    }

    private static void done(GameTestHelper h, ServerPlayer p) {
        p.discard();
        h.killAllEntities();
        h.succeed();
    }

    private static ShinobiData awakened(ServerPlayer p) {
        ShinobiData d = data(p);
        d.eyeStage = 7;
        d.shin = true;
        d.eyesOn = true;
        return d;
    }

    private static void cast(ServerPlayer p, Ability a) {
        EyeLogic.cast(p, a.ordinal());
        check(data(p).eyeReady[a.ordinal()] > EyeLogic.now(p), a + " did not fire");
    }

    @GameTest(template = "empty", batch = "gaze")
    public static void gazeSkills(GameTestHelper h) {
        ServerPlayer p = player(h);
        awakened(p);
        Mob zombie = mob(h, EntityType.ZOMBIE);
        aim(p, zombie);
        cast(p, Ability.HYPNOSIS);
        check(zombie.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "hypnosis: no slowness");
        cast(p, Ability.CONTROL);
        check(Effects.isControlled(zombie), "control: not controlled");
        cast(p, Ability.AMATERASU);
        float health = zombie.getHealth();
        h.runAfterDelay(25, () -> {
            check(zombie.getHealth() < health, "amaterasu: no damage");
            done(h, p);
        });
    }

    @GameTest(template = "empty", batch = "space")
    public static void spaceSkills(GameTestHelper h) {
        ServerPlayer p = player(h);
        awakened(p);
        Vec3 before = p.position();
        p.setYRot(0);
        p.setXRot(10);
        cast(p, Ability.KAMUI);
        check(p.position().distanceTo(before) > 1, "kamui: did not move");

        p.teleportTo(before.x, before.y, before.z);
        Mob zombie = mob(h, EntityType.ZOMBIE);
        Vec3 there = zombie.position();
        aim(p, zombie);
        cast(p, Ability.AMENOTEJIKARA);
        check(p.position().distanceTo(there) < 0.5 && zombie.position().distanceTo(before) < 0.5, "swap: positions");

        cast(p, Ability.RIFT);
        check(!h.getLevel().getEntitiesOfClass(RiftPortal.class, new AABB(p.blockPosition()).inflate(8)).isEmpty(), "rift: no portal");
        done(h, p);
    }

    @GameTest(template = "empty", batch = "great")
    public static void greatSkills(GameTestHelper h) {
        ServerPlayer p = player(h);
        ShinobiData d = awakened(p);
        cast(p, Ability.SUSANOO);
        check(EyeLogic.susanooOn(p, d), "susanoo: not active");
        Mob zombie = mob(h, EntityType.ZOMBIE);
        cast(p, Ability.AMENOMINAKA);
        check(zombie.hasEffect(MobEffects.LEVITATION), "amenominaka: no effect");
        cast(p, Ability.TSUKUYOMI);
        check(Effects.isParalyzed(zombie), "tsukuyomi: not paralyzed");

        ItemEntity sword = h.spawnItem(Items.DIAMOND_SWORD, 6, 2, 5);
        cast(p, Ability.TELEKINESIS);
        check(sword.isNoGravity(), "telekinesis: item not lifted");
        done(h, p);
    }

    @GameTest(template = "empty", batch = "off")
    public static void eyesOffBlocksSkills(GameTestHelper h) {
        ServerPlayer p = player(h);
        ShinobiData d = awakened(p);
        EyeLogic.key(p, EyeLogic.Key.TOGGLE);
        check(!d.eyesOn, "G did not switch the eyes off");
        EyeLogic.cast(p, Ability.SUSANOO.ordinal());
        check(!EyeLogic.susanooOn(p, d), "a skill worked with the eyes off");
        EyeLogic.key(p, EyeLogic.Key.TOGGLE);
        check(d.eyesOn, "G did not switch the eyes on");
        done(h, p);
    }

    @GameTest(template = "empty", batch = "progress")
    public static void everyStageCanBeReached(GameTestHelper h) {
        ServerPlayer p = player(h);
        ShinobiData d = data(p);
        for (int i = 1; i <= 20; i++) {
            Mob villager = mob(h, EntityType.VILLAGER);
            villager.hurt(p.damageSources().playerAttack(p), 1000);
            if (i == 2) check(d.eyeStage == 1, "stage 1 after 2 villagers, got " + d.eyeStage);
            if (i == 10) check(d.eyeStage == 2, "stage 2 after 10 villagers, got " + d.eyeStage);
        }
        check(d.eyeStage == 3, "stage 3 after 20 villagers, got " + d.eyeStage);

        p.getInventory().clearContent();
        EyeLogic.awaken(p, d, 4);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Narumine.SCROLL.get()));
        p.getMainHandItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        check(d.eyeStage == 5, "scroll did not give stage 5");

        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Narumine.TAIL_GEM.get()));
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.NETHER_STAR));
        p.getMainHandItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        check(d.eyeStage == 6, "gem and nether star did not give stage 6");

        h.getLevel().setDayTime(18000);
        h.runAfterDelay(2, () -> {
            p.setPos(p.getX(), 260, p.getZ());
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Narumine.FRUIT.get()));
            p.getMainHandItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
            check(d.eyeStage == 7, "fruit did not give stage 7");
            done(h, p);
        });
    }

    @GameTest(template = "empty", batch = "shinobi", timeoutTicks = 200)
    public static void shinobiSkills(GameTestHelper h) {
        ServerPlayer p = player(h);
        ShinobiData d = data(p);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Narumine.HEADBAND.get()));
        p.getMainHandItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        check(d.headband, "headband not activated");
        d.gems = ShinobiData.MAX_GEMS;

        ShinobiSkills.use(p, ShinobiSkills.Skill.CLOAK);
        check(ShinobiSkills.cloakOn(p, d), "cloak not active");
        ShinobiSkills.use(p, ShinobiSkills.Skill.SAGE);
        check(ShinobiSkills.sageOn(p, d), "sage mode not active");
        ShinobiSkills.use(p, ShinobiSkills.Skill.CLONES);
        int clones = h.getLevel().getEntitiesOfClass(ShadowClone.class, new AABB(p.blockPosition()).inflate(8),
                c -> p.getUUID().equals(c.ownerId())).size();
        check(clones == 10, "expected 10 clones, got " + clones);
        h.getLevel().getEntitiesOfClass(ShadowClone.class, new AABB(p.blockPosition()).inflate(8)).forEach(ShadowClone::discard);

        Mob zombie = mob(h, EntityType.ZOMBIE);
        aim(p, zombie);
        ShinobiSkills.use(p, ShinobiSkills.Skill.RASENGAN);
        h.onEachTick(() -> {
            if (p.isRemoved()) return;
            p.doTick();
            // A real client moves itself from the velocity the server sends.
            p.move(net.minecraft.world.entity.MoverType.SELF, p.getDeltaMovement());
        });
        h.runAfterDelay(100, () -> {
            check(zombie.isDeadOrDying(), "rasengan did not hit");
            done(h, p);
        });
    }
}
