package ru.narumine.shinobi;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.narumine.Narumine;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

public final class ShinobiCapability {
    public static final Capability<ShinobiData> CAP = CapabilityManager.get(new CapabilityToken<>() {});

    public static LazyOptional<ShinobiData> get(Player p) { return p.getCapability(CAP); }

    private static final class Provider implements ICapabilitySerializable<CompoundTag> {
        private final ShinobiData data = new ShinobiData();
        private final LazyOptional<ShinobiData> holder = LazyOptional.of(() -> data);

        @Nonnull
        @Override
        public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
            return CAP.orEmpty(cap, holder);
        }

        @Override public CompoundTag serializeNBT() { return data.save(); }
        @Override public void deserializeNBT(CompoundTag tag) { data.load(tag); }
    }

    @Mod.EventBusSubscriber(modid = Narumine.ID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModBus {
        @SubscribeEvent
        public static void register(RegisterCapabilitiesEvent e) { e.register(ShinobiData.class); }
    }

    @Mod.EventBusSubscriber(modid = Narumine.ID)
    public static final class ForgeBus {
        @SubscribeEvent
        public static void attach(AttachCapabilitiesEvent<Entity> e) {
            if (e.getObject() instanceof Player) {
                Provider provider = new Provider();
                e.addCapability(new ResourceLocation(Narumine.ID, "shinobi"), provider);
                e.addListener(provider.holder::invalidate);
            }
        }

        /** Keeps headband, gems and cooldowns through death; active modes end. */
        @SubscribeEvent
        public static void clone(PlayerEvent.Clone e) {
            e.getOriginal().reviveCaps();
            get(e.getOriginal()).ifPresent(old -> get(e.getEntity()).ifPresent(now -> {
                now.load(old.save());
                if (e.isWasDeath()) {
                    now.cloakEnd = 0;
                    now.sageEnd = 0;
                    now.eyesOn = false;
                    now.susanooEnd = 0;
                }
            }));
            e.getOriginal().invalidateCaps();
        }
    }
}
