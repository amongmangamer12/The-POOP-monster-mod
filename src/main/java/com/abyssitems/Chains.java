package com.abyssitems;

import com.abyssitems.item.ReapersScytheItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Envy's Death Chain: swap-hands starts a chain, hit two foes within 20s to link them. */
public final class Chains {
    private Chains() {}

    public static final int WINDOW_TICKS = 400;      // 20 seconds to strike two foes
    public static final int COOLDOWN_TICKS = 1200;   // 60 second cooldown
    public static final int LINK_TICKS = 300;        // how long the link lasts

    private static final class State {
        final long expires;
        LivingEntity first;

        State(long expires) { this.expires = expires; }
    }

    private static final Map<UUID, State> ACTIVE = new HashMap<>();

    public static void begin(ServerPlayer p, ItemStack envy) {
        if (p.getCooldowns().isOnCooldown(envy.getItem())) {
            p.displayClientMessage(Component.literal("Death Chain is on cooldown").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        long now = p.level().getGameTime();
        ACTIVE.put(p.getUUID(), new State(now + WINDOW_TICKS));
        p.getCooldowns().addCooldown(envy.getItem(), COOLDOWN_TICKS);
        p.displayClientMessage(Component.literal("Death Chain begun - strike two foes within 20s")
                .withStyle(ChatFormatting.GREEN), true);
    }

    public static void onHit(ServerPlayer p, LivingEntity victim, long now) {
        State s = ACTIVE.get(p.getUUID());
        if (s == null) return;
        if (s.expires <= now) {
            ACTIVE.remove(p.getUUID());
            return;
        }
        if (!(p.getMainHandItem().getItem() instanceof ReapersScytheItem r) || !r.isEnvy()) return;
        if (s.first == null || !s.first.isAlive()) {
            s.first = victim;
            p.displayClientMessage(Component.literal("Death Chain: first foe marked").withStyle(ChatFormatting.GREEN), true);
        } else if (victim != s.first) {
            Links.link(List.of(s.first, victim), now + LINK_TICKS, true);
            ACTIVE.remove(p.getUUID());
            p.displayClientMessage(Component.literal("Death Chain formed!").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD), true);
        }
    }
}
