package com.abyssitems.item;

import com.abyssitems.AbyssItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;

import java.util.List;

/** Scarlet Vow: helmet-slot item. +10 hearts and full knockback resistance while worn. */
public class ScarletVowItem extends Item implements Equipable {
    public ScarletVowItem(Properties props) { super(props); }

    public static ItemAttributeModifiers attributes() {
        return ItemAttributeModifiers.builder()
                .add(Attributes.MAX_HEALTH, new AttributeModifier(
                        ResourceLocation.fromNamespaceAndPath(AbyssItems.MODID, "scarlet_vow_health"), 20.0,
                        AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.HEAD)
                .add(Attributes.KNOCKBACK_RESISTANCE, new AttributeModifier(
                        ResourceLocation.fromNamespaceAndPath(AbyssItems.MODID, "scarlet_vow_kb"), 1.0,
                        AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.HEAD)
                .build();
    }

    @Override
    public EquipmentSlot getEquipmentSlot() { return EquipmentSlot.HEAD; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return swapWithEquipmentSlot(this, level, player, hand);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("+10 hearts while worn").withStyle(ChatFormatting.RED));
        tip.add(Component.literal("Complete knockback resistance").withStyle(ChatFormatting.GRAY));
    }
}
