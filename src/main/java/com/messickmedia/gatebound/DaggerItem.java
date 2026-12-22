package com.messickmedia.gatebound;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Left click: Epic Fight's 3-hit dagger combo. Right click: Fang Strike. */
public class DaggerItem extends SwordItem {
    public DaggerItem(Item.Properties props) {
        super(Tiers.IRON, props.attributes(SwordItem.createAttributes(Tiers.IRON, 2, -1.8F)));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND || player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.pass(stack);
        if (player instanceof ServerPlayer sp) Combat.fangStrike(sp);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.literal("Right click: Fang Strike").withStyle(ChatFormatting.AQUA));
        lines.add(Component.literal("R: Shadow Step").withStyle(ChatFormatting.GRAY));
    }
}
