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

/** Right click to enhance the hunter weapon in your other hand, or the first one you carry. */
public class WhetstoneItem extends Item {
    public WhetstoneItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stone = player.getItemInHand(hand);
        ItemStack weapon = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (!(weapon.getItem() instanceof HunterWeapon)) {
            weapon = player.getInventory().items.stream().filter(s -> s.getItem() instanceof HunterWeapon && HunterWeapon.plus(s) < HunterWeapon.MAX_PLUS)
                    .findFirst().orElse(ItemStack.EMPTY);
        }
        if (weapon.isEmpty() || HunterWeapon.plus(weapon) >= HunterWeapon.MAX_PLUS) return InteractionResultHolder.fail(stone);
        if (player instanceof ServerPlayer p) {
            HunterWeapon.setPlus(weapon, HunterWeapon.plus(weapon) + 1);
            weapon.setDamageValue(0);
            stone.consume(1, player);
            Progress.sound(p, "frost");
            Net.notice(p, Net.INFO, "ENHANCED", weapon.getHoverName().getString());
        }
        return InteractionResultHolder.sidedSuccess(stone, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.literal("+10% weapon and skill damage, up to +5").withStyle(s -> s.withColor(0x59E3FF)));
    }
}
