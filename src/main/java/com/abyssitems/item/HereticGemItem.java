package com.abyssitems.item;

import com.abyssitems.Heretic;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Heretic Gem. Works only in main hand or offhand. Left-click = Bloodsaws, sneak + right-click = Bloodlinking. */
public class HereticGemItem extends Item {
    public HereticGemItem(Properties props) { super(props); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown()) return InteractionResultHolder.pass(stack);
        if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
        if (player instanceof ServerPlayer sp) Heretic.startBloodlink(sp, stack);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("FEAR IS THE ONLY SALVATION").withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD));
        tip.add(Component.literal("(Mythic)").withStyle(ChatFormatting.LIGHT_PURPLE));
        tip.add(Component.empty());
        tip.add(Component.literal("PASSIVES").withStyle(ChatFormatting.YELLOW));
        tip.add(Component.literal("- Hemorrhage").withStyle(ChatFormatting.WHITE));
        tip.add(Component.literal("- Enduring Strength").withStyle(ChatFormatting.WHITE));
        tip.add(Component.literal("- Auto Crit").withStyle(ChatFormatting.WHITE));
        tip.add(Component.literal("- Blood Hardening").withStyle(ChatFormatting.WHITE));
        tip.add(Component.empty());
        tip.add(Component.literal("POWERS").withStyle(ChatFormatting.AQUA));
        tip.add(Component.literal("- BLOODSAWS  [Left-click]").withStyle(ChatFormatting.DARK_RED));
        tip.add(Component.literal("- BLOODLINKING  [Sneak + Right-click]").withStyle(ChatFormatting.DARK_RED));
    }
}
