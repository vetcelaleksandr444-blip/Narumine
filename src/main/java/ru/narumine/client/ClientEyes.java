package ru.narumine.client;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.narumine.Narumine;
import ru.narumine.Net;

import java.util.HashMap;
import java.util.Map;

/** Last known eye state of every visible player. */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = Narumine.ID, value = Dist.CLIENT)
public final class ClientEyes {
    public record State(Net.EyeSync msg, long received) {}

    private static final Map<Integer, State> STATES = new HashMap<>();

    public static void receive(Net.EyeSync msg) {
        var level = Minecraft.getInstance().level;
        if (level != null) STATES.put(msg.entity(), new State(msg, level.getGameTime()));
    }

    public static State get(int entityId) { return STATES.get(entityId); }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut e) { STATES.clear(); }
}
