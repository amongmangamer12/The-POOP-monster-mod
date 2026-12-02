package com.abyssitems;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.*;

/** All Heretic Gem logic: passives, Bloodsaws and Bloodlinking. */
public final class Heretic {
    private Heretic() {}

    // ---- tuning ----
    public static final float DAMAGE_CAP = 13f;          // Blood Hardening: 6.5 hearts max per hit
    public static final float BLEED_TAKEN_MULT = 1.5f;   // anything bleeding takes extra damage
    public static final float HEMORRHAGE_MULT = 2.0f;    // the gem user deals double to bleeding targets
    public static final int SAW_CHARGES = 2;
    public static final int SAW_RECHARGE_TICKS = 200;    // 10 seconds when out of saws
    public static final int SAW_PAIR_WINDOW = 25;        // both saws within ~1.25s => spore
    public static final float SAW_DAMAGE = 4f;
    public static final int BLEED_TICKS = 160;
    public static final int BLOODLINK_COOLDOWN = 1000;   // 50 seconds
    public static final int MAX_CRASHES = 3;

    public static boolean holding(LivingEntity e) {
        Item gem = ModItems.HERETIC_GEM.get();
        return e.getMainHandItem().is(gem) || e.getOffhandItem().is(gem);
    }

    // ---- bleed / amplified damage ----
    private static final Map<LivingEntity, Long> BLEEDING = new HashMap<>();

    public static boolean bleeding(LivingEntity e, long now) {
        Long until = BLEEDING.get(e);
        if (until == null) return false;
        if (until <= now || !e.isAlive()) {
            BLEEDING.remove(e);
            return false;
        }
        return true;
    }

    // ---- Bloodsaws ----
    private static final class Volley {
        final long firstTick;
        int fired = 1;
        boolean paired = false;
        boolean spored = false;
        Vec3 impact = null;

        Volley(long firstTick) { this.firstTick = firstTick; }
    }

    private static final class Saw {
        final ServerLevel level;
        final ServerPlayer owner;
        final Volley volley;
        final Set<UUID> hit = new HashSet<>();
        Vec3 pos;
        Vec3 vel;
        int life = 30;
        int bounces = 4;

        Saw(ServerLevel level, ServerPlayer owner, Volley volley, Vec3 pos, Vec3 vel) {
            this.level = level;
            this.owner = owner;
            this.volley = volley;
            this.pos = pos;
            this.vel = vel;
        }
    }

    private static final class Fountain {
        final ServerLevel level;
        final Vec3 pos;
        final long until;

        Fountain(ServerLevel level, Vec3 pos, long until) {
            this.level = level;
            this.pos = pos;
            this.until = until;
        }
    }

    private static final List<Saw> SAWS = new ArrayList<>();
    private static final List<Fountain> FOUNTAINS = new ArrayList<>();
    private static final Map<UUID, Integer> CHARGES = new HashMap<>();
    private static final Map<UUID, Long> RECHARGE_AT = new HashMap<>();
    private static final Map<UUID, Volley> LAST_VOLLEY = new HashMap<>();

    public static void fireSaw(ServerPlayer p) {
        ServerLevel lvl = (ServerLevel) p.level();
        long now = lvl.getGameTime();
        UUID id = p.getUUID();
        int charges = CHARGES.getOrDefault(id, SAW_CHARGES);
        if (charges <= 0) {
            long at = RECHARGE_AT.getOrDefault(id, 0L);
            if (now >= at) {
                charges = SAW_CHARGES;
            } else {
                p.displayClientMessage(Component.literal("Bloodsaws recharging: " + ((at - now + 19) / 20) + "s")
                        .withStyle(ChatFormatting.DARK_RED), true);
                return;
            }
        }
        charges--;
        CHARGES.put(id, charges);
        if (charges == 0) RECHARGE_AT.put(id, now + SAW_RECHARGE_TICKS);

        Volley v = LAST_VOLLEY.get(id);
        int idx;
        if (v != null && v.fired == 1 && !v.paired && now - v.firstTick <= SAW_PAIR_WINDOW) {
            v.fired = 2;
            v.paired = true;
            idx = 1;
            if (v.impact != null && !v.spored) spawnFountain(lvl, v, v.impact);
        } else {
            v = new Volley(now);
            LAST_VOLLEY.put(id, v);
            idx = 0;
        }
        Vec3 dir = p.getLookAngle().yRot((float) Math.toRadians(idx == 0 ? 5 : -5)).normalize();
        Vec3 start = p.getEyePosition().add(dir.scale(0.8)).subtract(0, 0.2, 0);
        SAWS.add(new Saw(lvl, p, v, start, dir.scale(1.0)));
        lvl.playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.2f, 0.6f);
        p.displayClientMessage(Component.literal("Bloodsaws " + charges + "/" + SAW_CHARGES)
                .withStyle(ChatFormatting.DARK_RED), true);
    }

    private static void spawnFountain(ServerLevel lvl, Volley v, Vec3 at) {
        v.spored = true;
        FOUNTAINS.add(new Fountain(lvl, at, lvl.getGameTime() + 120));
        lvl.playSound(null, at.x, at.y, at.z, SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.PLAYERS, 2f, 0.7f);
    }

    private static void impact(Saw s, Vec3 point) {
        if (s.volley.impact == null) s.volley.impact = point;
        if (s.volley.paired && !s.volley.spored) spawnFountain(s.level, s.volley, point);
    }

    private static boolean stepSaw(Saw s) {
        ServerLevel lvl = s.level;
        if (s.owner.isRemoved() || --s.life <= 0) return false;
        for (int sub = 0; sub < 2; sub++) {
            Vec3 next = s.pos.add(s.vel.scale(0.6));
            BlockHitResult r = lvl.clip(new ClipContext(s.pos, next, ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, s.owner));
            if (r.getType() == HitResult.Type.BLOCK) {
                net.minecraft.core.Direction d = r.getDirection();
                if (d.getAxis() == net.minecraft.core.Direction.Axis.X) s.vel = new Vec3(-s.vel.x, s.vel.y, s.vel.z);
                else if (d.getAxis() == net.minecraft.core.Direction.Axis.Y) s.vel = new Vec3(s.vel.x, -s.vel.y, s.vel.z);
                else s.vel = new Vec3(s.vel.x, s.vel.y, -s.vel.z);
                s.pos = r.getLocation().add(d.getStepX() * 0.05, d.getStepY() * 0.05, d.getStepZ() * 0.05);
                impact(s, s.pos);
                if (--s.bounces < 0) return false;
            } else {
                s.pos = next;
            }
            AABB box = new AABB(s.pos, s.pos).inflate(0.9);
            List<LivingEntity> victims = lvl.getEntitiesOfClass(LivingEntity.class, box,
                    x -> x != s.owner && x.isAlive() && !s.hit.contains(x.getUUID()));
            for (LivingEntity e : victims) {
                s.hit.add(e.getUUID());
                e.invulnerableTime = 0;
                e.hurt(lvl.damageSources().indirectMagic(s.owner, s.owner), SAW_DAMAGE);
                impact(s, e.position().add(0, e.getBbHeight() / 2, 0));
            }
            lvl.sendParticles(new DustParticleOptions(new Vector3f(0.75f, 0f, 0.05f), 1.8f),
                    s.pos.x, s.pos.y, s.pos.z, 3, 0.1, 0.1, 0.1, 0.0);
            lvl.sendParticles(ParticleTypes.CRIT, s.pos.x, s.pos.y, s.pos.z, 1, 0.05, 0.05, 0.05, 0.0);
        }
        return true;
    }

    // ---- Bloodlinking (elytra-style flight + crash downs) ----
    private static final class Flight {
        int age = 0;
        int air = 0;
        int crashes = 0;
        final Set<LivingEntity> hit = new LinkedHashSet<>();
    }

    private static final Map<UUID, Flight> FLIGHTS = new HashMap<>();

    public static boolean inFlight(UUID id) {
        return FLIGHTS.containsKey(id);
    }

    public static void startBloodlink(ServerPlayer p, ItemStack gem) {
        if (FLIGHTS.containsKey(p.getUUID())) return;
        p.getCooldowns().addCooldown(gem.getItem(), BLOODLINK_COOLDOWN);
        FLIGHTS.put(p.getUUID(), new Flight());
        launch(p);
    }

    private static void launch(ServerPlayer p) {
        Vec3 look = p.getLookAngle();
        Vec3 h = new Vec3(look.x, 0, look.z);
        h = h.lengthSqr() < 1.0E-4 ? Vec3.ZERO : h.normalize();
        p.setDeltaMovement(h.x * 0.7, 1.55, h.z * 0.7);
        p.hurtMarked = true;
        p.fallDistance = 0;
        p.startFallFlying();
        ServerLevel lvl = (ServerLevel) p.level();
        lvl.playSound(null, p.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 1.2f, 1.4f);
        lvl.sendParticles(new DustParticleOptions(new Vector3f(0.8f, 0f, 0f), 1.6f),
                p.getX(), p.getY() + 0.2, p.getZ(), 30, 0.5, 0.2, 0.5, 0.05);
    }

    private static void crash(ServerPlayer p, Flight f) {
        ServerLevel lvl = (ServerLevel) p.level();
        double r = 5.0;
        List<LivingEntity> targets = lvl.getEntitiesOfClass(LivingEntity.class,
                p.getBoundingBox().inflate(r, 2.0, r), e -> e != p && e.isAlive());
        for (LivingEntity e : targets) {
            float dmg = 2f + lvl.random.nextInt(5); // 1-3 hearts
            e.invulnerableTime = 0;
            e.hurt(lvl.damageSources().indirectMagic(p, p), dmg);
            e.setDeltaMovement(e.getDeltaMovement().add(0, 0.5, 0));
            e.hurtMarked = true;
            f.hit.add(e);
        }
        lvl.sendParticles(ParticleTypes.EXPLOSION, p.getX(), p.getY() + 0.3, p.getZ(), 6, 1.5, 0.1, 1.5, 0.0);
        for (int i = 0; i < 24; i++) {
            double a = i / 24.0 * Math.PI * 2;
            lvl.sendParticles(new DustParticleOptions(new Vector3f(0.8f, 0f, 0f), 1.6f),
                    p.getX() + Math.cos(a) * 4, p.getY() + 0.2, p.getZ() + Math.sin(a) * 4, 1, 0, 0, 0, 0);
        }
        lvl.playSound(null, p.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.5f, 0.9f);
        List<LivingEntity> alive = new ArrayList<>();
        for (LivingEntity e : f.hit) if (e.isAlive()) alive.add(e);
        if (alive.size() >= 2) {
            Links.link(alive, lvl.getGameTime() + 240, false);
            p.displayClientMessage(Component.literal("Bloodlinked!").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), true);
        }
    }

    // ---- server tick ----
    public static void tick(MinecraftServer server) {
        if (!SAWS.isEmpty()) {
            Iterator<Saw> it = SAWS.iterator();
            while (it.hasNext()) {
                if (!stepSaw(it.next())) it.remove();
            }
        }

        if (!FOUNTAINS.isEmpty()) {
            Iterator<Fountain> it = FOUNTAINS.iterator();
            while (it.hasNext()) {
                Fountain f = it.next();
                long now = f.level.getGameTime();
                if (now >= f.until) {
                    it.remove();
                    continue;
                }
                f.level.sendParticles(ParticleTypes.CRIMSON_SPORE, f.pos.x, f.pos.y + 0.2, f.pos.z, 14, 0.9, 0.2, 0.9, 0.02);
                f.level.sendParticles(new DustParticleOptions(new Vector3f(0.7f, 0f, 0.05f), 1.3f),
                        f.pos.x, f.pos.y + 0.3, f.pos.z, 8, 0.4, 1.2, 0.4, 0.05);
                for (LivingEntity e : f.level.getEntitiesOfClass(LivingEntity.class,
                        new AABB(f.pos, f.pos).inflate(3.5), LivingEntity::isAlive)) {
                    BLEEDING.put(e, now + BLEED_TICKS);
                }
            }
        }

        if (!BLEEDING.isEmpty() && server.getTickCount() % 10 == 0) {
            Iterator<Map.Entry<LivingEntity, Long>> it = BLEEDING.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<LivingEntity, Long> en = it.next();
                LivingEntity e = en.getKey();
                if (!e.isAlive() || en.getValue() <= e.level().getGameTime()) {
                    it.remove();
                    continue;
                }
                if (e.level() instanceof ServerLevel sl) {
                    sl.sendParticles(new DustParticleOptions(new Vector3f(0.7f, 0f, 0f), 1.0f),
                            e.getX(), e.getY() + e.getBbHeight() * 0.6, e.getZ(), 3, 0.25, 0.3, 0.25, 0.0);
                }
            }
        }

        if (!FLIGHTS.isEmpty()) {
            Iterator<Map.Entry<UUID, Flight>> it = FLIGHTS.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, Flight> en = it.next();
                Flight f = en.getValue();
                ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
                if (p == null || !p.isAlive() || p.isInWater() || p.isSpectator() || f.age > 400) {
                    it.remove();
                    continue;
                }
                f.age++;
                p.fallDistance = 0;
                p.startFallFlying(); // keep gliding without an elytra equipped
                if (!p.onGround()) {
                    f.air++;
                } else if (f.air >= 8) {
                    crash(p, f);
                    f.air = 0;
                    f.crashes++;
                    if (f.crashes >= MAX_CRASHES) {
                        it.remove();
                    } else {
                        launch(p);
                    }
                }
            }
        }
    }
}
