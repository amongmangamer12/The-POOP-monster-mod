package com.abyssitems.item;

import com.abyssitems.AbyssItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;

import java.util.List;

/** Wings of Daedalus: elytra with Speed III while worn, double jump and a glide dash (see ModEvents). */
public class WingsOfDaedalusItem extends Item implements Equipable {
    public WingsOfDaedalusItem(Properties props) { super(props); }

    public static ItemAttributeModifiers attributes() {
        // Speed III = +60% movement speed
        return ItemAttributeModifiers.builder()
                .add(Attributes.MOVEMENT_SPEED, new AttributeModifier(
                        ResourceLocation.fromNamespaceAndPath(AbyssItems.MODID, "daedalus_speed"), 0.6,
                        AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL), EquipmentSlotGroup.CHEST)
                .build();
    }

    @Override
    public EquipmentSlot getEquipmentSlot() { return EquipmentSlot.CHEST; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return swapWithEquipmentSlot(this, level, player, hand);
    }

    @Override
    public boolean canElytraFly(ItemStack stack, LivingEntity entity) { return true; }

    @Override
    public boolean elytraFlightTick(ItemStack stack, LivingEntity entity, int flightTicks) { return true; }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("Speed III while worn.").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        tip.add(Component.literal("Sneak in midair to double jump.").withStyle(ChatFormatting.YELLOW, ChatFormatting.ITALIC));
        tip.add(Component.literal("Swap hands while gliding to dash.").withStyle(ChatFormatting.YELLOW, ChatFormatting.ITALIC));
    }
}
