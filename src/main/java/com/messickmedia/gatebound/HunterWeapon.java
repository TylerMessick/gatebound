package com.messickmedia.gatebound;

import java.util.List;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/** One weapon per class. Magic weapons and the bow fire a free shot on right click. A Mana Whetstone raises it to +5. */
public class HunterWeapon extends SwordItem {
    public static final int MAX_PLUS = 5;
    public final HunterClass type;

    public HunterWeapon(HunterClass type, Properties props) {
        super(Tiers.IRON, props.attributes(SwordItem.createAttributes(Tiers.IRON,
                type == HunterClass.TANK ? 6 : type == HunterClass.FIGHTER ? 4 : type == HunterClass.ASSASSIN ? 2 : 1,
                type == HunterClass.TANK ? -3.1F : type == HunterClass.FIGHTER ? -2.4F : type == HunterClass.ASSASSIN ? -1.8F : -2.6F)));
        this.type = type;
    }

    public static int plus(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? 0 : data.copyTag().getInt("gatebound_plus");
    }

    public static void setPlus(ItemStack stack, int plus) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, t -> t.putInt("gatebound_plus", plus));
    }

    @Override
    public Component getName(ItemStack stack) {
        int plus = plus(stack);
        return plus == 0 ? super.getName(stack) : super.getName(stack).copy().append(" +" + plus);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (type.melee() || hand != InteractionHand.MAIN_HAND || player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.pass(stack);
        player.getCooldowns().addCooldown(this, 14);
        if (player instanceof ServerPlayer sp) Skills.basicShot(sp, type);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.literal(type.title + " weapon").withStyle(s -> s.withColor(type.color)));
        if (!type.melee()) lines.add(Component.literal("Right click: " + (type == HunterClass.RANGER ? "mana arrow" : "mana bolt")).withStyle(s -> s.withColor(0x9AA6BC)));
        if (plus(stack) > 0) lines.add(Component.literal("+" + plus(stack) * 10 + "% damage").withStyle(s -> s.withColor(0x59E3FF)));
    }
}
