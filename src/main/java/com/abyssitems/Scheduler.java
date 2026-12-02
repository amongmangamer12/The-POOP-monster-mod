package com.abyssitems;

import net.minecraft.server.MinecraftServer;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Runs small delayed tasks on the server thread. */
public final class Scheduler {
    private Scheduler() {}

    private record Task(long at, Runnable run) {}

    private static final List<Task> TASKS = new ArrayList<>();

    public static void later(MinecraftServer server, int delayTicks, Runnable run) {
        TASKS.add(new Task(server.getTickCount() + delayTicks, run));
    }

    public static void tick(MinecraftServer server) {
        if (TASKS.isEmpty()) return;
        long now = server.getTickCount();
        List<Runnable> due = new ArrayList<>();
        Iterator<Task> it = TASKS.iterator();
        while (it.hasNext()) {
            Task t = it.next();
            if (t.at() <= now) {
                due.add(t.run());
                it.remove();
            }
        }
        due.forEach(Runnable::run);
    }
}
