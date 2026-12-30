package ru.narumine.client;

import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.narumine.Narumine;

@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = Narumine.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(Narumine.CLONE.get(), CloneRenderer::new);
        e.registerEntityRenderer(Narumine.PORTAL.get(), PortalRenderer::new);
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.AddLayers e) {
        for (String skin : e.getSkins()) {
            PlayerRenderer renderer = e.getSkin(skin);
            if (renderer == null) continue;
            renderer.addLayer(new EyeLayer(renderer));
            renderer.addLayer(new SusanooLayer(renderer));
        }
    }
}
