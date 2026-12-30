package ru.narumine.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import ru.narumine.Narumine;
import ru.narumine.eyes.Ability;

/** Skill list with keys and cooldowns, and the 1.2 s awakening animation. */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = Narumine.ID, value = Dist.CLIENT)
public final class EyeHud {
    private static final long LENGTH = 1200;
    private static long started = -LENGTH;
    private static int stage;

    public static void flash(int eyeStage) {
        stage = eyeStage;
        started = Util.getMillis();
    }

    @SubscribeEvent
    public static void overlay(RenderGuiOverlayEvent.Post e) {
        if (e.getOverlay() != VanillaGuiOverlay.HOTBAR.type()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        GuiGraphics g = e.getGuiGraphics();
        int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
        skill(mc, g, h);

        float t = (Util.getMillis() - started) / (float) LENGTH;
        if (t < 0 || t >= 1) return;
        int rgb = EyePattern.color(stage);
        int alpha = (int) (0.45f * (1 - t) * 255);
        g.fill(0, 0, w, h, alpha / 2 << 24 | rgb);
        g.fillGradient(0, 0, w, h / 3, alpha << 24 | rgb, rgb);
        g.fillGradient(0, h * 2 / 3, w, h, rgb, alpha << 24 | rgb);

        float scale = (0.2f + 1.3f * t) * h * 0.27f;
        float spin = t * t * 14f;
        int fade = (int) ((1 - t) * 255);
        VertexConsumer buffer = g.bufferSource().getBuffer(RenderType.gui());
        Matrix4f m = g.pose().last().pose();
        EyePattern.draw((layer, ax, ay, x1, y1, x2, y2, argb) -> {
            float bx = x1, by = y1, cx = x2, cy = y2;
            // The GUI culls one winding, so every triangle is turned the same way.
            if ((bx - ax) * (cy - ay) - (by - ay) * (cx - ax) > 0) {
                float sx = bx, sy = by;
                bx = cx; by = cy; cx = sx; cy = sy;
            }
            int color = (argb & 0xFFFFFF) | fade << 24;
            float z = layer * 0.01f;
            vertex(buffer, m, w / 2f + ax * scale, h / 2f + ay * scale, z, color);
            vertex(buffer, m, w / 2f + bx * scale, h / 2f + by * scale, z, color);
            vertex(buffer, m, w / 2f + cx * scale, h / 2f + cy * scale, z, color);
            vertex(buffer, m, w / 2f + cx * scale, h / 2f + cy * scale, z, color);
        }, stage, spin);
        g.flush();
    }

    private static void vertex(VertexConsumer b, Matrix4f m, float x, float y, float z, int argb) {
        b.vertex(m, x, y, z).color(argb >> 16 & 255, argb >> 8 & 255, argb & 255, argb >>> 24).endVertex();
    }

    /** Unlocked skills with their keys and cooldowns, only while the eyes are on. */
    private static void skill(Minecraft mc, GuiGraphics g, int h) {
        ClientEyes.State state = ClientEyes.get(mc.player.getId());
        if (state == null || !state.msg().on() || mc.options.hideGui) return;
        long passed = mc.level.getGameTime() - state.received();
        int y = h - 16;
        if (state.msg().stage() == 4) {
            g.drawString(mc.font, Component.translatable("hud.narumine.uses", state.msg().uses()), 6, y, 0xCCCCCC);
            y -= 11;
        }
        Ability[] all = Ability.values();
        for (int i = all.length - 1; i >= 0; i--) {
            if (!all[i].unlocked(state.msg().stage(), state.msg().shin())) continue;
            long left = state.msg().cooldowns()[i] - passed;
            Component line = Component.literal("[").append(EyeKeys.SKILLS[i].getTranslatedKeyMessage()).append("] ")
                    .append(Component.translatable(all[i].key()))
                    .append(left > 0 ? " " + (left + 19) / 20 : "");
            boolean picked = i == state.msg().skill();
            g.drawString(mc.font, line, 6, y, left > 0 ? 0x999999 : picked ? 0xFF5566 : 0xFFFFFF);
            y -= 11;
        }
    }
}
