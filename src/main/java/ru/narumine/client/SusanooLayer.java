package ru.narumine.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * The spectral guardian around the player: spine, six ribs, shoulders, horned head and sword.
 * Layer space turns with the body; y points down, feet are at +1.5, the back is +z, the right hand -x.
 */
@OnlyIn(Dist.CLIENT)
public class SusanooLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public SusanooLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                       float limbSwing, float limbAmount, float partial, float age, float yaw, float pitch) {
        ClientEyes.State state = ClientEyes.get(player.getId());
        if (state == null || state.msg().susanoo() == 0) return;
        boolean armored = state.msg().susanoo() == 2;
        int color = state.msg().stage() >= 6 ? 0x7A30E0 : 0x2860FF;
        float pulse = 0.04f * (float) Math.sin(age * 0.15f);
        Glow bone = new Glow(buffers.getBuffer(RenderType.lightning()), pose.last().pose(), color, 0.55f + pulse);
        Glow soft = new Glow(buffers.getBuffer(RenderType.lightning()), pose.last().pose(), color, 0.22f + pulse);

        // Spine
        for (double y = 1.2; y > -0.6; y -= 0.3) bone.beam(0, y, 0.75, 0, y - 0.24, 0.75, 0.13, 0.11);

        // Three pairs of curved ribs
        double[] heights = {-0.3, 0.15, 0.6};
        for (double h : heights) {
            for (int side = -1; side <= 1; side += 2) {
                Vec3 last = new Vec3(0, h, 0.75);
                for (int i = 1; i <= 8; i++) {
                    double a = Math.PI * 0.92 * i / 8;
                    Vec3 next = new Vec3(side * Math.sin(a) * 1.05, h + 0.3 * i / 8, Math.cos(a) * 0.8 - 0.05);
                    bone.beam(last, next, 0.07, 0.06);
                    last = next;
                }
            }
        }

        // Shoulder plates and arms
        for (int side = -1; side <= 1; side += 2) {
            double s = armored ? 0.36 : 0.26;
            soft.beam(side * 0.8, -0.6, 0.4, side * 1.45, -0.4, 0.4, s, s * 0.7);
            bone.beam(side * 0.15, -0.55, 0.7, side * 1.1, -0.55, 0.4, 0.08, 0.08);
            bone.beam(side * 1.25, -0.4, 0.4, side * 1.45, 0.25, 0.2, 0.12, 0.1);
            bone.beam(side * 1.45, 0.25, 0.2, side * 1.3, 0.55, -0.5, 0.1, 0.09);
        }

        // Skull with a jaw, eyes and two horns, above the player's head
        soft.beam(0, -1.55, 0.35, 0, -0.95, 0.35, 0.34, 0.3);
        bone.beam(-0.22, -0.9, 0.1, 0.22, -0.9, 0.1, 0.05, 0.05);
        for (int side = -1; side <= 1; side += 2) {
            bone.beam(side * 0.17, -1.3, 0.0, side * 0.07, -1.25, 0.0, 0.05, 0.04);
            bone.beam(side * 0.28, -1.5, 0.3, side * 0.7, -1.85, 0.25, 0.09, 0.05);
            bone.beam(side * 0.7, -1.85, 0.25, side * 0.6, -2.3, 0.15, 0.05, 0.005);
        }

        // Sword in the right hand
        bone.beam(-1.3, 0.75, -0.5, -1.3, 0.35, -0.5, 0.05, 0.05);
        bone.beam(-1.55, 0.33, -0.5, -1.05, 0.33, -0.5, 0.05, 0.05);
        soft.beam(-1.3, 0.3, -0.5, -1.3, -1.5, -0.75, 0.14, 0.1);
        bone.beam(-1.3, 0.3, -0.5, -1.3, -1.9, -0.8, 0.05, 0.005);

        if (armored) {
            // Chest, back and leg plates
            soft.beam(0, -0.45, -0.85, 0, 0.55, -0.8, 0.55, 0.4);
            soft.beam(0, -0.55, 0.95, 0, 0.9, 0.95, 0.6, 0.45);
            for (int side = -1; side <= 1; side += 2) soft.beam(side * 0.7, 0.8, 0.2, side * 0.85, 1.5, 0.2, 0.22, 0.28);
            bone.beam(0, -1.6, 0.0, 0, -2.0, -0.1, 0.07, 0.01);
        }
    }
}
