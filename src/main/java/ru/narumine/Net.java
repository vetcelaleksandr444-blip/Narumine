package ru.narumine;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import ru.narumine.eyes.EyeLogic;
import ru.narumine.shinobi.ShinobiSkills;

import java.util.Optional;
import java.util.function.Supplier;

public final class Net {
    private static final String VERSION = "2";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(Narumine.ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    /** Client -> server: a shinobi skill key was pressed. */
    public record SkillPress(ShinobiSkills.Skill skill) {
        static void encode(SkillPress p, FriendlyByteBuf b) { b.writeEnum(p.skill); }
        static SkillPress decode(FriendlyByteBuf b) { return new SkillPress(b.readEnum(ShinobiSkills.Skill.class)); }
        static void handle(SkillPress p, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer player = ctx.get().getSender();
                if (player == null || player.isSpectator() || !player.isAlive()) return;
                ShinobiSkills.use(player, p.skill);
            });
            ctx.get().setPacketHandled(true);
        }
    }

    /** Server -> client: shinobi state of one player, times are ticks left. */
    public record ShinobiSync(int entity, boolean headband, int tails, int cloak, int sage, int rasengan,
                              int cloakCooldown, int cloneCooldown, int rasenganCooldown, int sageCooldown) {
        static void encode(ShinobiSync m, FriendlyByteBuf b) {
            b.writeInt(m.entity); b.writeBoolean(m.headband); b.writeVarInt(m.tails);
            b.writeVarInt(m.cloak); b.writeVarInt(m.sage); b.writeVarInt(m.rasengan);
            b.writeVarInt(m.cloakCooldown); b.writeVarInt(m.cloneCooldown);
            b.writeVarInt(m.rasenganCooldown); b.writeVarInt(m.sageCooldown);
        }
        static ShinobiSync decode(FriendlyByteBuf b) {
            return new ShinobiSync(b.readInt(), b.readBoolean(), b.readVarInt(), b.readVarInt(), b.readVarInt(),
                    b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt());
        }
        static void handle(ShinobiSync m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> ru.narumine.client.ClientShinobi.receive(m)));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Client -> server: G, V or Z. */
    public record EyeKey(EyeLogic.Key key) {
        static void encode(EyeKey m, FriendlyByteBuf b) { b.writeEnum(m.key); }
        static EyeKey decode(FriendlyByteBuf b) { return new EyeKey(b.readEnum(EyeLogic.Key.class)); }
        static void handle(EyeKey m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer player = ctx.get().getSender();
                if (player != null && !player.isSpectator() && player.isAlive()) EyeLogic.key(player, m.key);
            });
            ctx.get().setPacketHandled(true);
        }
    }

    /** Client -> server: the own key of one skill. */
    public record EyeCast(int ability) {
        static void encode(EyeCast m, FriendlyByteBuf b) { b.writeVarInt(m.ability); }
        static EyeCast decode(FriendlyByteBuf b) { return new EyeCast(b.readVarInt()); }
        static void handle(EyeCast m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer player = ctx.get().getSender();
                if (player != null && !player.isSpectator() && player.isAlive()) EyeLogic.cast(player, m.ability);
            });
            ctx.get().setPacketHandled(true);
        }
    }

    /** Server -> client: eye state of one player. susanoo: 0 none, 1 ribs, 2 armored. */
    public record EyeSync(int entity, int stage, boolean shin, boolean on, int skill, int susanoo, int[] cooldowns, int uses) {
        static void encode(EyeSync m, FriendlyByteBuf b) {
            b.writeInt(m.entity); b.writeVarInt(m.stage); b.writeBoolean(m.shin); b.writeBoolean(m.on);
            b.writeVarInt(m.skill); b.writeVarInt(m.susanoo); b.writeVarIntArray(m.cooldowns); b.writeVarInt(m.uses);
        }
        static EyeSync decode(FriendlyByteBuf b) {
            return new EyeSync(b.readInt(), b.readVarInt(), b.readBoolean(), b.readBoolean(),
                    b.readVarInt(), b.readVarInt(), b.readVarIntArray(), b.readVarInt());
        }
        static void handle(EyeSync m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> ru.narumine.client.ClientEyes.receive(m)));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Server -> client: play the screen animation. Stage 0 means the Shin eye. */
    public record EyeFlash(int stage) {
        static void encode(EyeFlash m, FriendlyByteBuf b) { b.writeVarInt(m.stage); }
        static EyeFlash decode(FriendlyByteBuf b) { return new EyeFlash(b.readVarInt()); }
        static void handle(EyeFlash m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> ru.narumine.client.EyeHud.flash(m.stage)));
            ctx.get().setPacketHandled(true);
        }
    }

    static void init() {
        CHANNEL.registerMessage(5, EyeCast.class, EyeCast::encode, EyeCast::decode, EyeCast::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(0, SkillPress.class, SkillPress::encode, SkillPress::decode, SkillPress::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1, ShinobiSync.class, ShinobiSync::encode, ShinobiSync::decode, ShinobiSync::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(2, EyeKey.class, EyeKey::encode, EyeKey::decode, EyeKey::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(3, EyeSync.class, EyeSync::encode, EyeSync::decode, EyeSync::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(4, EyeFlash.class, EyeFlash::encode, EyeFlash::decode, EyeFlash::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
}
