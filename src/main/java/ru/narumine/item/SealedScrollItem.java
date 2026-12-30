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

/** Mangekyo -> Eternal Mangekyo. */
public class SealedScrollItem extends Item {
    public SealedScrollItem() { super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer p)) return InteractionResultHolder.consume(stack);
        ShinobiData d = ShinobiCapability.get(p).orElse(null);
        if (d == null || d.eyeStage != 4) {
            EyeLogic.say(p, "msg.narumine.need_mangekyo");
            return InteractionResultHolder.fail(stack);
        }
        stack.shrink(1);
        EyeLogic.awaken(p, d, 5);
        return InteractionResultHolder.consume(stack);
    }
}
