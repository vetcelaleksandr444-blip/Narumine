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
import ru.narumine.eyes.Ability;
import ru.narumine.eyes.EyeLogic;

import java.util.Locale;

/** G: вкл/выкл глаза, V: выбор скилла, Z: применить выбранный скилл. */
@OnlyIn(Dist.CLIENT)
public final class EyeKeys {
    private static final KeyMapping[] KEYS = {
            key("eyes", GLFW.GLFW_KEY_G),
            key("eye_cycle", GLFW.GLFW_KEY_V),
            key("eye_cast", GLFW.GLFW_KEY_Z)
    };

    /** Отдельные клавиши для каждого из 10 скиллов (без конфликта с E, T, Q и др.). */
    static final KeyMapping[] SKILLS = skills(
            GLFW.GLFW_KEY_H, // HYPNOSIS
            GLFW.GLFW_KEY_J, // CONTROL
            GLFW.GLFW_KEY_K, // AMATERASU
            GLFW.GLFW_KEY_Y, // KAMUI
            GLFW.GLFW_KEY_U, // SUSANOO
            GLFW.GLFW_KEY_I, // AMENOTEJIKARA
            GLFW.GLFW_KEY_O, // RIFT
            GLFW.GLFW_KEY_N, // AMENOMINAKA
            GLFW.GLFW_KEY_M, // TSUKUYOMI
            GLFW.GLFW_KEY_B  // TELEKINESIS
    );

    private static KeyMapping[] skills(int... codes) {
        Ability[] all = Ability.values();
        KeyMapping[] keys = new KeyMapping[all.length];
        for (int i = 0; i < all.length; i++) {
            keys[i] = key("skill_" + all[i].name().toLowerCase(Locale.ROOT), codes[i]);
        }
        return keys;
    }

    private static KeyMapping key(String name, int code) {
        return new KeyMapping(
                "key.narumine." + name,
                KeyConflictContext.UNIVERSAL,
                InputConstants.Type.KEYSYM,
                code,
                "key.categories.narumine"
        );
    }

    @Mod.EventBusSubscriber(modid = Narumine.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Register {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent e) {
            for (KeyMapping k : KEYS) e.register(k);
            for (KeyMapping k : SKILLS) e.register(k);
        }
    }

    @Mod.EventBusSubscriber(modid = Narumine.ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
    public static final class Input {
        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent e) {
            if (e.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.screen != null) return;

            EyeLogic.Key[] actions = EyeLogic.Key.values();
            for (int i = 0; i < KEYS.length; i++) {
                while (KEYS[i].consumeClick()) {
                    Net.CHANNEL.sendToServer(new Net.EyeKey(actions[i]));
                }
            }
            for (int i = 0; i < SKILLS.length; i++) {
                while (SKILLS[i].consumeClick()) {
                    Net.CHANNEL.sendToServer(new Net.EyeCast(i));
                }
            }
        }
    }
}
