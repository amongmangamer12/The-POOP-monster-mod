package com.abyssitems.item;

import com.abyssitems.ItemData;
import com.abyssitems.Scheduler;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;

import java.util.List;

/** Reaper's Scythe (envy=false) and Envy (envy=true). Both carry Reaping Stun; Envy adds Death Chain. */
public class ReapersScytheItem extends SwordItem {
    public static final int STUN_HITS = 15;
    public static final int STUN_TICKS = 100; // 5 seconds

    private final boolean envy;

    public ReapersScytheItem(boolean envy, Properties props) {
        super(Tiers.NETHERITE, props);
        this.envy = envy;
    }

    public boolean isEnvy() { return envy; }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (attacker.level() instanceof ServerLevel sl) {
            String id = target.getUUID().toString();
            int hits = id.equals(ItemData.getStr(stack, "target")) ? ItemData.getInt(stack, "hits") : 0;
            hits++;
            if (hits >= STUN_HITS) {
                hits = 0;
                stun(sl, target);
            }
            ItemData.setStr(stack, "target", id);
            ItemData.setInt(stack, "hits", hits);
            if (attacker instanceof Player p) {
                p.displayClientMessage(Component.literal("Reaping Stun " + hits + "/" + STUN_HITS)
                        .withStyle(envy ? ChatFormatting.GREEN : ChatFormatting.DARK_PURPLE), true);
            }
        }
        return super.hurtEnemy(stack, target, attacker);
    }

    private void stun(ServerLevel sl, LivingEntity target) {
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, STUN_TICKS, 10, false, false));
        target.addEffect(new MobEffectInstance(MobEffects.GLOWING, STUN_TICKS, 0, false, false));
        if (target instanceof Mob mob && !mob.isNoAi()) {
            mob.setNoAi(true);
            Scheduler.later(sl.getServer(), STUN_TICKS, () -> mob.setNoAi(false));
        }
        double w = target.getBbWidth() / 2 + 0.6;
        for (int i = 0; i < 40; i++) {
            double t = i / 40.0 * 4;
            int side = (int) t;
            double f = t - side;
            double dx, dz;
            switch (side) {
                case 0 -> { dx = -w + 2 * w * f; dz = -w; }
                case 1 -> { dx = w; dz = -w + 2 * w * f; }
                case 2 -> { dx = w - 2 * w * f; dz = w; }
                default -> { dx = -w; dz = w - 2 * w * f; }
            }
            for (double h = 0.2; h < target.getBbHeight(); h += 0.6) {
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, target.getX() + dx, target.getY() + h,
                        target.getZ() + dz, 1, 0, 0, 0, 0);
            }
        }
        sl.playSound(null, target.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 2f, 0.6f);
        sl.playSound(null, target.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.4f, 1.5f);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.empty());
        tip.add(Component.literal("REAPING STUN").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        tip.add(Component.literal("[Passive]").withStyle(ChatFormatting.RED));
        tip.add(Component.empty());
        tip.add(Component.literal("Land hits in combat - strike the same foe 15 times").withStyle(ChatFormatting.WHITE));
        tip.add(Component.literal("to lock them in place, stunned and unable to move for 5s.").withStyle(ChatFormatting.WHITE));
        if (envy) {
            tip.add(Component.empty());
            tip.add(Component.literal("DEATH CHAIN").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
            tip.add(Component.literal("[Offhand]").withStyle(ChatFormatting.RED));
            tip.add(Component.empty());
            tip.add(Component.literal("Press your offhand swap key to begin a chain, then strike").withStyle(ChatFormatting.WHITE));
            tip.add(Component.literal("two foes within 20s to link them so all damage is mirrored").withStyle(ChatFormatting.WHITE));
            tip.add(Component.literal("between them. 60s cooldown.").withStyle(ChatFormatting.WHITE));
        }
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }
}
