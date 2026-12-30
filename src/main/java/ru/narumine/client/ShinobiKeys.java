package ru.narumine.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import ru.narumine.Narumine;
import ru.narumine.Net;
import ru.narumine.shinobi.ShinobiSkills;

/** X, C, F, R -> packets. */
public final class ShinobiKeys {
    private static final KeyMapping[] KEYS = {
            key("cloak", GLFW.GLFW_KEY_X), key("clones", GLFW.GLFW_KEY_C),
            key("rasengan", GLFW.GLFW_KEY_F), key("sage", GLFW.GLFW_KEY_R)};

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
            ShinobiSkills.Skill[] skills = ShinobiSkills.Skill.values();
            for (int i = 0; i < KEYS.length; i++)
                while (KEYS[i].consumeClick()) Net.CHANNEL.sendToServer(new Net.SkillPress(skills[i]));
        }
    }
}
