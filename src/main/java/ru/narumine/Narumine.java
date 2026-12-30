package ru.narumine;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import ru.narumine.entity.RiftPortal;
import ru.narumine.entity.ShadowClone;
import ru.narumine.item.*;

@Mod(Narumine.ID)
public class Narumine {
    public static final String ID = "narumine";

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    public static final RegistryObject<Item> HEADBAND = ITEMS.register("shinobi_headband", HeadbandItem::new);
    public static final RegistryObject<Item> TAIL_GEM = ITEMS.register("tail_gem", TailGemItem::new);
    public static final RegistryObject<Item> SCROLL = ITEMS.register("sealed_scroll", SealedScrollItem::new);
    public static final RegistryObject<Item> FRUIT = ITEMS.register("chakra_fruit", ChakraFruitItem::new);
    public static final RegistryObject<Item> SHIN_EYE = ITEMS.register("shin_eye", ShinEyeItem::new);

    public static final RegistryObject<EntityType<ShadowClone>> CLONE = entity("shadow_clone", ShadowClone::new, 0.6f, 1.8f);
    public static final RegistryObject<EntityType<RiftPortal>> PORTAL = entity("rift_portal", RiftPortal::new, 1.2f, 2.4f);

    static {
        TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.narumine"))
                .icon(() -> new ItemStack(HEADBAND.get()))
                .displayItems((params, out) -> {
                    out.accept(HEADBAND.get());
                    out.accept(TAIL_GEM.get());
                    out.accept(SCROLL.get());
                    out.accept(FRUIT.get());
                    out.accept(SHIN_EYE.get());
                }).build());
    }

    private static <T extends Entity> RegistryObject<EntityType<T>> entity(String name, EntityType.EntityFactory<T> f, float w, float h) {
        return ENTITIES.register(name, () -> EntityType.Builder.of(f, MobCategory.MISC)
                .sized(w, h).clientTrackingRange(10).updateInterval(1).noSave().build(name));
    }

    public Narumine() {
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        ENTITIES.register(bus);
        TABS.register(bus);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(CLONE.get(), ShadowClone.attributes().build()));
        Net.init();
    }
}
