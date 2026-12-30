package ru.narumine.item;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import ru.narumine.logic.Combat;
import ru.narumine.shinobi.ShinobiCapability;
import ru.narumine.shinobi.ShinobiData;
import ru.narumine.shinobi.ShinobiSkills;

/** One use: disappears and marks the player as a headband bearer forever. */
public class HeadbandItem extends Item {
    public HeadbandItem() { super(new Item.Properties().stacksTo(1)); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer p)) return InteractionResultHolder.consume(stack);
        ShinobiData d = ShinobiCapability.get(p).orElse(null);
        if (d == null || d.headband) return InteractionResultHolder.fail(stack);
        d.headband = true;
        stack.shrink(1);
        Combat.sound(p, SoundEvents.ARMOR_EQUIP_LEATHER, 1f, 1f);
        ShinobiSkills.sync(p);
        return InteractionResultHolder.consume(stack);
    }
}
