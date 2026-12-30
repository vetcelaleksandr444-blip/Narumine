package ru.narumine.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import ru.narumine.entity.RiftPortal;

/** An upright swirling oval. */
@OnlyIn(Dist.CLIENT)
public class PortalRenderer extends EntityRenderer<RiftPortal> {
    public PortalRenderer(EntityRendererProvider.Context ctx) { super(ctx); }

    @Override
    public void render(RiftPortal portal, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float age = portal.tickCount + partial;
        float grow = Math.min(1, age / 10);
        pose.pushPose();
        pose.translate(0, 1.2, 0);
        pose.mulPose(Axis.YP.rotationDegrees(-portal.getYRot()));
        Glow glow = new Glow(buffers.getBuffer(RenderType.lightning()), pose.last().pose(), 0x7A30E0, 0.5f);
        for (int ring = 1; ring <= 4; ring++) {
            double r = ring * 0.25 * grow, spin = age * 0.1 * (ring % 2 == 0 ? 1 : -1.4);
            for (int i = 0; i < 14; i += ring == 4 ? 1 : 2) {
                double a = spin + Math.PI * 2 * i / 14, b = spin + Math.PI * 2 * (i + 1) / 14;
                glow.beam(new Vec3(Math.cos(a) * r, Math.sin(a) * r * 1.3, 0),
                        new Vec3(Math.cos(b) * r, Math.sin(b) * r * 1.3, 0), 0.05, 0.05);
            }
        }
        pose.popPose();
        super.render(portal, yaw, partial, pose, buffers, light);
    }

    @SuppressWarnings("deprecation")
    @Override
    public ResourceLocation getTextureLocation(RiftPortal portal) { return TextureAtlas.LOCATION_BLOCKS; }
}
