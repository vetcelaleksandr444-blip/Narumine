package ru.narumine.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import ru.narumine.Narumine;

/** Glowing eyes on the player's face, plus the forehead eye at stage 7. */
@OnlyIn(Dist.CLIENT)
public class EyeLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation WHITE = new ResourceLocation(Narumine.ID, "textures/white.png");
    private static final float PX = 1f / 16f;

    public EyeLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                       float limbSwing, float limbAmount, float partial, float age, float yaw, float pitch) {
        if (player.isInvisible()) return;
        ClientEyes.State eyes = ClientEyes.get(player.getId());
        int stage;
        if (eyes != null && eyes.msg().on()) {
            stage = eyes.msg().stage();   // 0 = only the Shin eye
        } else {
            return;
        }
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        pose.pushPose();
        getParentModel().head.translateAndRotate(pose);
        eye(pose, buffer, stage, -2f, -3.5f, 1.05f, age);
        eye(pose, buffer, stage, 2f, -3.5f, 1.05f, age);
        if (stage == 7) eye(pose, buffer, stage, 0f, -6.2f, 1.15f, age);
        pose.popPose();
    }

    /** x, y and size in skin pixels; the face is at z = -4, the hat layer sticks out to -4.5. */
    private static void eye(PoseStack pose, VertexConsumer buffer, int stage, float x, float y, float size, float age) {
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        EyePattern.draw((layer, ax, ay, bx, by, cx, cy, argb) -> {
            float z = (-4.55f - layer * 0.01f) * PX;
            vertex(buffer, m, n, (x + ax * size) * PX, (y + ay * size) * PX, z, argb);
            vertex(buffer, m, n, (x + bx * size) * PX, (y + by * size) * PX, z, argb);
            vertex(buffer, m, n, (x + cx * size) * PX, (y + cy * size) * PX, z, argb);
            vertex(buffer, m, n, (x + cx * size) * PX, (y + cy * size) * PX, z, argb);
        }, stage, age * 0.08f);
    }

    private static void vertex(VertexConsumer b, Matrix4f m, Matrix3f n, float x, float y, float z, int argb) {
        b.vertex(m, x, y, z).color(argb >> 16 & 255, argb >> 8 & 255, argb & 255, argb >>> 24)
                .uv(0.5f, 0.5f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(n, 0, 0, -1).endVertex();
    }
}
