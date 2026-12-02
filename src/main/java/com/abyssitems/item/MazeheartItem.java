package com.abyssitems.item;

import com.abyssitems.ItemData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** Mazeheart: a mace. Land 3 smash hits to charge a one-shot strike on the next hit. */
public class MazeheartItem extends MaceItem {
    public static final int SMASHES_TO_CHARGE = 3;
    public static final float ULTIMATE_DAMAGE = 1000f;

    public MazeheartItem(Properties props) { super(props); }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        boolean smash = MaceItem.canSmashAttack(attacker); // read before the mace code resets fall distance
        if (attacker.level() instanceof ServerLevel sl) {
            if (ItemData.getInt(stack, "charged") == 1) {
                ItemData.setInt(stack, "charged", 0);
                ItemData.setInt(stack, "smashes", 0);
                DamageSource src = attacker instanceof Player p
                        ? sl.damageSources().playerAttack(p) : sl.damageSources().mobAttack(attacker);
                target.invulnerableTime = 0;
                target.hurt(src, ULTIMATE_DAMAGE);
                for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(4),
                        x -> x != attacker && x != target && x.isAlive())) {
                    e.hurt(src, 20f);
                }
                sl.sendParticles(ParticleTypes.SONIC_BOOM, target.getX(), target.getY() + 1, target.getZ(), 1, 0, 0, 0, 0);
                sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, target.getX(), target.getY() + 1, target.getZ(), 1, 0, 0, 0, 0);
                sl.playSound(null, target.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 3f, 1f);
                sl.playSound(null, target.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 2f, 0.8f);
            } else if (smash) {
                int n = ItemData.getInt(stack, "smashes") + 1;
                if (n >= SMASHES_TO_CHARGE) {
                    n = 0;
                    ItemData.setInt(stack, "charged", 1);
                    sl.playSound(null, attacker.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1f, 1.8f);
                }
                ItemData.setInt(stack, "smashes", n);
            }
            if (attacker instanceof Player p) {
                boolean charged = ItemData.getInt(stack, "charged") == 1;
                p.displayClientMessage(charged
                        ? Component.literal("MAZEHEART CHARGED").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
                        : Component.literal("Smash " + ItemData.getInt(stack, "smashes") + "/" + SMASHES_TO_CHARGE)
                                .withStyle(ChatFormatting.AQUA), true);
            }
        }
        return super.hurtEnemy(stack, target, attacker);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal(SMASHES_TO_CHARGE + " smash hits charge a one-shot strike").withStyle(ChatFormatting.GRAY));
        if (ItemData.getInt(stack, "charged") == 1)
            tip.add(Component.literal("CHARGED").withStyle(ChatFormatting.AQUA));
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }
}
