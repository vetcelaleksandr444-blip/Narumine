package ru.narumine.item;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import ru.narumine.eyes.Ability;
import ru.narumine.eyes.EyeLogic;
import ru.narumine.logic.Combat;
import ru.narumine.shinobi.ShinobiCapability;
import ru.narumine.shinobi.ShinobiData;

/** Opens the separate Shin branch. */
public class ShinEyeItem extends Item {
    public ShinEyeItem() { super(new Item.Properties().stacksTo(1)); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer p)) return InteractionResultHolder.consume(stack);
        ShinobiData d = ShinobiCapability.get(p).orElse(null);
        if (d == null || d.shin) return InteractionResultHolder.fail(stack);
        d.shin = true;
        d.eyesOn = true;
        d.skill = Ability.TELEKINESIS.ordinal();
        stack.shrink(1);
        p.sendSystemMessage(Component.translatable("msg.narumine.awaken.shin"));
        Combat.sound(p, SoundEvents.ENDER_EYE_DEATH, 1f, 1.6f);
        EyeLogic.flash(p, 0);
        EyeLogic.sync(p);
        return InteractionResultHolder.consume(stack);
    }
}
