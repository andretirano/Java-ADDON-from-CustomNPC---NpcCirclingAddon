package com.example.npccircling.ai;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.event.server.ServerStoppedEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Keeps the "attack slots" of each target. Server thread only.
 * Requests without a free slot wait in a FIFO queue: whoever waited longest goes first.
 */
public final class AttackSlotManager {

    private static final int WAIT_ENTRY_TIMEOUT = 40;
    private static final int PURGE_INTERVAL = 20;
    private static final int CLEANUP_INTERVAL = 600;

    private static final Map<UUID, TargetSlots> TARGETS = new HashMap<>();
    private static long lastCleanup = 0;

    private AttackSlotManager() {}

    private static final class WaitEntry {
        final long since;
        long lastSeen;
        WaitEntry(long now) { this.since = now; this.lastSeen = now; }
    }

    private static final class TargetSlots {
        final Set<Mob> attackers = new HashSet<>();
        final LinkedHashMap<Mob, WaitEntry> waiting = new LinkedHashMap<>();
        long lastPurge = 0;

        void purge(UUID targetId) {
            attackers.removeIf(m -> !isValid(m, targetId));
            waiting.keySet().removeIf(m -> !isValid(m, targetId));
        }
    }

    private static boolean isValid(Mob mob, UUID targetId) {
        LivingEntity t = mob.getTarget();
        return mob.isAlive() && !mob.isRemoved() && t != null && t.getUUID().equals(targetId);
    }

    /** True if the mob holds (or has just received) an attack slot on this target. */
    public static boolean requestSlot(Mob mob, LivingEntity target, CirclingConfig cfg, long now) {
        UUID id = target.getUUID();
        TargetSlots ts = TARGETS.computeIfAbsent(id, k -> new TargetSlots());

        if (now - ts.lastPurge >= PURGE_INTERVAL) {
            ts.purge(id);
            ts.lastPurge = now;
        }
        cleanup(now);

        if (ts.attackers.contains(mob)) return true;

        WaitEntry self = ts.waiting.get(mob);
        if (self == null) {
            self = new WaitEntry(now);
            ts.waiting.put(mob, self);
        }
        self.lastSeen = now;

        boolean granted = false;
        int free = cfg.maxSlots - ts.attackers.size();

        if (free > 0) {
            int position = 0;
            Iterator<Map.Entry<Mob, WaitEntry>> it = ts.waiting.entrySet().iterator();
            while (it.hasNext() && position < free) {
                Map.Entry<Mob, WaitEntry> e = it.next();
                if (now - e.getValue().lastSeen > WAIT_ENTRY_TIMEOUT) {
                    it.remove();
                    continue;
                }
                if (e.getKey() == mob) { granted = true; break; }
                position++;
            }
        }

        if (!granted && now - self.since > cfg.maxWaitTicks
                && ts.attackers.size() < cfg.maxSlots + cfg.overflowSlots) {
            granted = true;
        }

        if (granted) {
            ts.waiting.remove(mob);
            ts.attackers.add(mob);
        }
        return granted;
    }

    public static boolean hasSlot(Mob mob, LivingEntity target) {
        TargetSlots ts = TARGETS.get(target.getUUID());
        return ts != null && ts.attackers.contains(mob);
    }

    public static void release(Mob mob, LivingEntity target) {
        TargetSlots ts = TARGETS.get(target.getUUID());
        if (ts == null) return;
        ts.attackers.remove(mob);
        ts.waiting.remove(mob);
    }

    private static void cleanup(long now) {
        if (now - lastCleanup < CLEANUP_INTERVAL) return;
        lastCleanup = now;
        Iterator<Map.Entry<UUID, TargetSlots>> it = TARGETS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, TargetSlots> e = it.next();
            e.getValue().purge(e.getKey());
            if (e.getValue().attackers.isEmpty() && e.getValue().waiting.isEmpty()) it.remove();
        }
    }

    public static void clear() {
        TARGETS.clear();
        lastCleanup = 0;
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        clear();
    }
}
