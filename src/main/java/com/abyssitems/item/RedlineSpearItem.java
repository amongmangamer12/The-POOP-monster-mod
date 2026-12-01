package com.abyssitems.item;

import com.abyssitems.AbyssItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Gopg's Redline. Left-click: spear jab + lunge (see ModEvents). Hold right-click and stand still for 4s:
 * fire beam, 30 blocks, 10 hearts ignoring armor and absorption, 20s cooldown.
 */
public class RedlineSpearItem extends SwordItem {
    public static final int CHARGE_TICKS = 80;   // 4 seconds
    public static final int COOLDOWN_TICKS = 400; // 20 seconds
    public static final double RANGE = 30.0;
    public static final float BEAM_DAMAGE = 20f;  // 10 hearts

    private static final Map<UUID, Vec3> START = new HashMap<>();

    public RedlineSpearItem(Properties props) { super(Tiers.NETHERITE, props); }

    public static ItemAttributeModifiers attributes() {
        return ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(
                        ResourceLocation.withDefaultNamespace("base_attack_damage"), 6.0, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(
                        ResourceLocation.withDefaultNamespace("base_attack_speed"), -2.8, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(
                        ResourceLocation.fromNamespaceAndPath(AbyssItems.MODID, "redline_reach"), 1.5, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .build();
    }

    @Override
    public int getUseDuration(ItemStack stack) { return 72000; }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.SPEAR; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
        if (!level.isClientSide) START.put(player.getUUID(), player.position());
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        if (!(level instanceof ServerLevel sl) || !(user instanceof Player p)) return;
        int used = getUseDuration(stack) - remaining;
        Vec3 s = START.computeIfAbsent(p.getUUID(), k -> p.position());
        double dx = p.getX() - s.x, dz = p.getZ() - s.z;
        if (dx * dx + dz * dz > 0.2 || Math.abs(p.getY() - s.y) > 0.3) {
            START.remove(p.getUUID());
            p.stopUsingItem();
            p.displayClientMessage(Component.literal("Charge broken - hold still").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        // ring of fire closing in on the player
        double radius = 2.6 - 1.8 * (used / (double) CHARGE_TICKS);
        if (used % 2 == 0) {
            double spin = used * 0.25;
            for (int k = 0; k < 20; k++) {
                double a = spin + k / 20.0 * Math.PI * 2;
                sl.sendParticles(ParticleTypes.FLAME, p.getX() + Math.cos(a) * radius, p.getY() + 0.15,
                        p.getZ() + Math.sin(a) * radius, 1, 0.02, 0.02, 0.02, 0.0);
            }
        }
        if (used % 10 == 0) {
            p.displayClientMessage(Component.literal("Redline " + (used * 100 / CHARGE_TICKS) + "%")
                    .withStyle(ChatFormatting.RED), true);
        }
        if (used >= CHARGE_TICKS) {
            START.remove(p.getUUID());
            fireBeam(sl, p);
            p.stopUsingItem();
            p.getCooldowns().addCooldown(this, COOLDOWN_TICKS);
        }
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        START.remove(entity.getUUID());
    }

    private void fireBeam(ServerLevel sl, Player p) {
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        Vec3 end = eye.add(look.scale(RANGE));
        BlockHitResult br = sl.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (br.getType() != HitResult.Type.MISS) end = br.getLocation();
        double dist = eye.distanceTo(end);

        for (double d = 1.0; d <= dist; d += 0.4) {
            Vec3 q = eye.add(look.scale(d)).subtract(0, 0.2, 0);
            sl.sendParticles(ParticleTypes.FLAME, q.x, q.y, q.z, 2, 0.05, 0.05, 0.05, 0.0);
            sl.sendParticles(new DustParticleOptions(new Vector3f(1f, 0.25f, 0f), 1.8f), q.x, q.y, q.z, 1, 0.03, 0.03, 0.03, 0.0);
        }
        sl.playSound(null, p.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 2f, 0.5f);
        sl.playSound(null, p.blockPosition(), SoundEvents.DRAGON_FIREBALL_EXPLODE, SoundSource.PLAYERS, 1.5f, 1.2f);

        final Vec3 from = eye, to = end;
        List<LivingEntity> list = sl.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(1.0),
                e -> e != p && e.isAlive());
        for (LivingEntity e : list) {
            if (e.getBoundingBox().inflate(0.35).clip(from, to).isPresent()) {
                trueHit(e, p, BEAM_DAMAGE);
                e.igniteForSeconds(4);
            }
        }
    }

    /** Damage that ignores armor and absorption. */
    public static void trueHit(LivingEntity target, LivingEntity attacker, float amount) {
        float absorption = target.getAbsorptionAmount();
        target.setAbsorptionAmount(0f);
        target.invulnerableTime = 0;
        target.hurt(target.level().damageSources().indirectMagic(attacker, attacker), amount);
        if (target.isAlive()) target.setAbsorptionAmount(absorption);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("Left-click: jab and lunge").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Hold right-click, stand still 4s: fire beam").withStyle(ChatFormatting.RED));
        tip.add(Component.literal("10 hearts, ignores armor and absorption. 30 blocks. 20s cooldown.").withStyle(ChatFormatting.GRAY));
    }
}
