package com.messickmedia.gatebound;

import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Condensed mana: sell it, or crush it to refill your own. */
public class EssenceItem extends Item {
    private final int mana;

    public EssenceItem(int mana, Properties props) {
        super(props);
        this.mana = mana;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer p)) return InteractionResultHolder.consume(stack);
        if (!Skills.restore(p, mana)) return InteractionResultHolder.fail(stack);
        stack.consume(1, player);
        player.getCooldowns().addCooldown(this, 20);
        Progress.sound(p, "heal");
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.literal("Right click: restore " + (mana >= 1000 ? "all" : mana) + " mana").withStyle(s -> s.withColor(0x59E3FF)));
    }
}
