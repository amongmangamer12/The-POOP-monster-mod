package com.abyssitems.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * Scarlet Vow: a real helmet (so the horned helm renders on the wearer).
 * The +10 hearts and full knockback resistance are applied in ModEvents while it is worn.
 */
public class ScarletVowItem extends ArmorItem {
    public ScarletVowItem(Holder<ArmorMaterial> material, Properties props) {
        super(material, ArmorItem.Type.HELMET, props);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("+10 hearts while worn").withStyle(ChatFormatting.RED));
        tip.add(Component.literal("Complete knockback resistance").withStyle(ChatFormatting.GRAY));
    }
}
