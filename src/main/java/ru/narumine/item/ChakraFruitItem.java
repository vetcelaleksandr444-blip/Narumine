package ru.narumine.item;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;
import ru.narumine.eyes.EyeLogic;
import ru.narumine.shinobi.ShinobiCapability;
import ru.narumine.shinobi.ShinobiData;

/** Stage 6 -> 7, only above Y 250 at night. */
public class ChakraFruitItem extends Item {
    public ChakraFruitItem() { super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer p)) return InteractionResultHolder.consume(stack);
        ShinobiData d = ShinobiCapability.get(p).orElse(null);
        if (d == null || d.eyeStage != 6) {
            EyeLogic.say(p, "msg.narumine.need_stage6");
            return InteractionResultHolder.fail(stack);
        }
        if (p.getY() <= 250 || !level.dimensionType().natural() || !level.isNight()) {
            EyeLogic.say(p, "msg.narumine.fruit_place");
            return InteractionResultHolder.fail(stack);
        }
        stack.shrink(1);
        EyeLogic.awaken(p, d, 7);
        return InteractionResultHolder.consume(stack);
    }
}
