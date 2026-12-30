package ru.narumine.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import ru.narumine.Narumine;
import ru.narumine.Net;
import ru.narumine.eyes.EyeLogic;

/** G: eyes on/off, V: next skill, Z: use it. */
@OnlyIn(Dist.CLIENT)
public final class EyeKeys {
    private static final KeyMapping[] KEYS = {
            key("eyes", GLFW.GLFW_KEY_G), key("eye_cycle", GLFW.GLFW_KEY_V), key("eye_cast", GLFW.GLFW_KEY_Z)};

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.narumine." + name, KeyConflictContext.IN_GAME,
                InputConstants.Type.KEYSYM, code, "key.categories.narumine");
    }

    @Mod.EventBusSubscriber(modid = Narumine.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Register {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent e) {
            for (KeyMapping k : KEYS) e.register(k);
        }
    }

    @Mod.EventBusSubscriber(modid = Narumine.ID, value = Dist.CLIENT)
    public static final class Input {
        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent e) {
            if (e.phase != TickEvent.Phase.END || Minecraft.getInstance().player == null) return;
            EyeLogic.Key[] actions = EyeLogic.Key.values();
            for (int i = 0; i < KEYS.length; i++)
                while (KEYS[i].consumeClick()) Net.CHANNEL.sendToServer(new Net.EyeKey(actions[i]));
        }
    }
}
