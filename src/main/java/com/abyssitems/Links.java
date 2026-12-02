package com.abyssitems;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.*;

/** Damage-mirroring links (Envy's Death Chain and the Heretic Gem's Bloodlinking). */
public final class Links {
    private Links() {}

    private static final class Group {
        final List<LivingEntity> members;
        final long until;
        final boolean soul;

        Group(List<LivingEntity> members, long until, boolean soul) {
            this.members = members;
            this.until = until;
            this.soul = soul;
        }
    }

    private static final Map<LivingEntity, Group> MAP = new HashMap<>();
    private static boolean mirroring = false;

    public static void link(List<LivingEntity> members, long until, boolean soul) {
        Group g = new Group(new ArrayList<>(members), until, soul);
        for (LivingEntity e : members) MAP.put(e, g);
    }

    /** Called from the incoming-damage event: reflect this damage onto everyone else in the group. */
    public static void mirror(LivingEntity victim, float amount, long now) {
        if (mirroring) return;
        Group g = MAP.get(victim);
        if (g == null) return;
        if (g.until <= now) {
            MAP.remove(victim);
            return;
        }
        mirroring = true;
        try {
            for (LivingEntity m : g.members) {
                if (m != victim && m.isAlive()) {
                    m.invulnerableTime = 0;
                    m.hurt(m.level().damageSources().magic(), amount);
                }
            }
        } finally {
            mirroring = false;
        }
    }

    public static void tick(MinecraftServer server) {
        if (MAP.isEmpty() || server.getTickCount() % 4 != 0) return;
        Set<Group> groups = new HashSet<>(MAP.values());
        for (Group g : groups) {
            if (g.members.isEmpty()) continue;
            long now = g.members.get(0).level().getGameTime();
            if (g.until <= now) {
                for (LivingEntity e : g.members) MAP.remove(e);
                continue;
            }
            ParticleOptions p = g.soul ? ParticleTypes.SOUL_FIRE_FLAME
                    : new DustParticleOptions(new Vector3f(0.8f, 0f, 0f), 1.0f);
            for (int i = 0; i < g.members.size(); i++) {
                LivingEntity a = g.members.get(i);
                LivingEntity b = g.members.get((i + 1) % g.members.size());
                if (a == b || !a.isAlive() || !b.isAlive() || !(a.level() instanceof ServerLevel sl)) continue;
                Vec3 from = a.position().add(0, a.getBbHeight() / 2, 0);
                Vec3 to = b.position().add(0, b.getBbHeight() / 2, 0);
                int steps = Math.max(2, (int) (from.distanceTo(to) * 2));
                for (int s = 0; s <= steps; s++) {
                    Vec3 q = from.lerp(to, s / (double) steps);
                    sl.sendParticles(p, q.x, q.y, q.z, 1, 0, 0, 0, 0);
                }
            }
        }
    }
}
