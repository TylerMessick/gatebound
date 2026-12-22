package com.messickmedia.gatebound;

import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public class ArtifactItem extends Item {
    private final String effect;

    public ArtifactItem(String effect, Properties props) {
        super(props);
        this.effect = effect;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.literal(effect).withStyle(s -> s.withColor(0x59E3FF)));
        lines.add(Component.literal("Works while carried").withStyle(s -> s.withColor(0x7D889C)));
    }
}
