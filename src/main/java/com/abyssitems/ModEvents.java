package com.abyssitems;

import com.abyssitems.item.ReapersScytheItem;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingSwapItemsEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@EventBusSubscriber(modid = AbyssItems.MODID)
public class ModEvents {
    private static final ResourceLocation VOW_HEALTH =
            ResourceLocation.fromNamespaceAndPath(AbyssItems.MODID, "scarlet_vow_health");
    private static final ResourceLocation VOW_KB =
            ResourceLocation.fromNamespaceAndPath(AbyssItems.MODID, "scarlet_vow_kb");

    private static final Set<UUID> DOUBLE_JUMPED = new HashSet<>();
    private static final Map<UUID, Boolean> LAST_SHIFT = new HashMap<>();
    private static final Map<UUID, Long> DASH_READY = new HashMap<>();
    private static final Map<UUID, Long> STRENGTH_END = new HashMap<>();

    // ---------------------------------------------------------------- server tick
    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        Scheduler.tick(event.getServer());
        Links.tick(event.getServer());
        Heretic.tick(event.getServer());
    }

    // ---------------------------------------------------------------- player tick
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        UUID id = p.getUUID();
        long now = p.level().getGameTime();

        // Scarlet Vow: +10 hearts and full knockback resistance while worn
        boolean vow = p.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.SCARLET_VOW.get());
        AttributeInstance hp = p.getAttribute(Attributes.MAX_HEALTH);
        AttributeInstance kb = p.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (hp != null) {
            if (vow && !hp.hasModifier(VOW_HEALTH)) {
                hp.addTransientModifier(new AttributeModifier(VOW_HEALTH, 20.0, AttributeModifier.Operation.ADD_VALUE));
            } else if (!vow && hp.hasModifier(VOW_HEALTH)) {
                hp.removeModifier(VOW_HEALTH);
                if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
            }
        }
        if (kb != null) {
            if (vow && !kb.hasModifier(VOW_KB)) {
                kb.addTransientModifier(new AttributeModifier(VOW_KB, 1.0, AttributeModifier.Operation.ADD_VALUE));
            } else if (!vow && kb.hasModifier(VOW_KB)) {
                kb.removeModifier(VOW_KB);
            }
        }

        // Wings of Daedalus: sneak in midair to double jump
        boolean wings = p.getItemBySlot(EquipmentSlot.CHEST).is(ModItems.WINGS_OF_DAEDALUS.get());
        if (p.onGround() || p.isInWater() || p.getAbilities().flying) DOUBLE_JUMPED.remove(id);
        boolean shift = p.isShiftKeyDown();
        boolean wasShift = LAST_SHIFT.getOrDefault(id, false);
        if (wings && shift && !wasShift && !p.onGround() && !p.isFallFlying() && !p.isInWater()
                && !DOUBLE_JUMPED.contains(id)) {
            Vec3 d = p.getDeltaMovement();
            p.setDeltaMovement(d.x, 0.7, d.z);
            p.hurtMarked = true;
            p.fallDistance = 0;
            DOUBLE_JUMPED.add(id);
            ServerLevel sl = (ServerLevel) p.level();
            sl.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY(), p.getZ(), 12, 0.3, 0.05, 0.3, 0.02);
            sl.playSound(null, p.blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 1f, 1.3f);
        }
        LAST_SHIFT.put(id, shift);

        // Heretic Gem: left-click swing with the gem in the main hand fires a Bloodsaw
        if (p.swinging && p.swingTime == 0 && p.swingingArm == InteractionHand.MAIN_HAND
                && p.getMainHandItem().is(ModItems.HERETIC_GEM.get())) {
            Heretic.fireSaw(p);
        }

        // Heretic Gem - Enduring Strength: 16m Strength I / 8m Strength II
        if (p.tickCount % 10 == 0 && Heretic.holding(p)) {
            MobEffectInstance se = p.getEffect(MobEffects.DAMAGE_BOOST);
            if (se != null) {
                int target = se.getAmplifier() >= 1 ? 9600 : 19200;
                long actualEnd = now + se.getDuration();
                long expectedEnd = STRENGTH_END.getOrDefault(id, -100000L);
                if (Math.abs(actualEnd - expectedEnd) > 30 && se.getDuration() < target) {
                    p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, target, se.getAmplifier(),
                            se.isAmbient(), se.isVisible(), se.showIcon()));
                    STRENGTH_END.put(id, now + target);
                }
            }
        }
    }

    // ---------------------------------------------------------------- hand swap key
    @SubscribeEvent
    public static void onSwapHands(LivingSwapItemsEvent.Hands event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
        long now = p.level().getGameTime();
        if (p.isFallFlying() && chest.is(ModItems.WINGS_OF_DAEDALUS.get())) {
            event.setCanceled(true);
            if (now >= DASH_READY.getOrDefault(p.getUUID(), 0L)) {
                DASH_READY.put(p.getUUID(), now + 60);
                p.setDeltaMovement(p.getLookAngle().scale(2.4));
                p.hurtMarked = true;
                p.fallDistance = 0;
                ServerLevel sl = (ServerLevel) p.level();
                sl.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY(), p.getZ(), 20, 0.4, 0.3, 0.4, 0.05);
                sl.playSound(null, p.blockPosition(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.2f, 1.0f);
            }
            return;
        }
        ItemStack main = p.getMainHandItem();
        if (main.getItem() instanceof ReapersScytheItem r && r.isEnvy()) {
            event.setCanceled(true);
            Chains.begin(p, main);
        }
    }

    // ---------------------------------------------------------------- Heretic: auto crit
    @SubscribeEvent
    public static void onCrit(CriticalHitEvent event) {
        if (Heretic.holding(event.getEntity())) {
            if (!event.isVanillaCritical()) event.setDamageMultiplier(1.5f);
            event.setCriticalHit(true);
        }
    }

    // ---------------------------------------------------------------- damage rules
    @SubscribeEvent
    public static void onIncoming(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide) return;
        DamageSource src = event.getSource();
        long now = victim.level().getGameTime();

        // Bloodlinking flight: no fly-into-wall / fall damage while crashing around
        if (victim instanceof ServerPlayer sp && Heretic.inFlight(sp.getUUID())
                && (src.is(DamageTypes.FLY_INTO_WALL) || src.is(DamageTypes.FALL))) {
            event.setCanceled(true);
            return;
        }

        float amount = event.getAmount();
        Entity attacker = src.getEntity();

        if (attacker instanceof ServerPlayer ap && victim != ap) Chains.onHit(ap, victim, now);

        // anything bleeding (from the spore) takes more damage; the gem user takes it further (Hemorrhage)
        if (Heretic.bleeding(victim, now)) {
            amount *= (attacker instanceof LivingEntity al && Heretic.holding(al))
                    ? Heretic.HEMORRHAGE_MULT : Heretic.BLEED_TAKEN_MULT;
        }

        // Blood Hardening
        if (victim instanceof Player vp && Heretic.holding(vp)) {
            amount = Math.min(amount, Heretic.DAMAGE_CAP);
        }

        event.setAmount(amount);
        Links.mirror(victim, amount, now);
    }
}
