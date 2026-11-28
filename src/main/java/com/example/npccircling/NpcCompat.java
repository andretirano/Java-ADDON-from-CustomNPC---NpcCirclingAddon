package com.example.npccircling;

import com.example.npccircling.ai.MovementMode;
import net.minecraft.world.entity.Entity;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Talks to CustomNPCs only through reflection on its own (non-obfuscated) member names.
 * There is no compile-time dependency and no mixin into CustomNPCs, so the addon does not
 * break when CustomNPCs is updated; anything that cannot be found just falls back to a default.
 */
public final class NpcCompat {

    private static final String NPC_CLASS = "noppes.npcs.entity.EntityNPCInterface";

    private static final ClassValue<Boolean> IS_NPC = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            for (Class<?> c = type; c != null; c = c.getSuperclass()) {
                if (c.getName().equals(NPC_CLASS)) return Boolean.TRUE;
            }
            return Boolean.FALSE;
        }
    };

    private static final Map<String, Optional<Field>> FIELDS = new ConcurrentHashMap<>();
    private static final Map<String, Optional<Method>> METHODS = new ConcurrentHashMap<>();

    private NpcCompat() {}

    public static boolean isNpc(Entity e) {
        return e != null && IS_NPC.get(e.getClass());
    }

    // ----------------------------------------------------------- reflection

    public static Object get(Object o, String name) {
        if (o == null) return null;
        Optional<Field> f = FIELDS.computeIfAbsent(o.getClass().getName() + "#" + name, k -> findField(o.getClass(), name));
        try {
            return f.isPresent() ? f.get().get(o) : null;
        } catch (Throwable t) {
            return null;
        }
    }

    public static Object call(Object o, String name) {
        if (o == null) return null;
        Optional<Method> m = METHODS.computeIfAbsent(o.getClass().getName() + "#" + name, k -> findMethod(o.getClass(), name));
        try {
            return m.isPresent() ? m.get().invoke(o) : null;
        } catch (Throwable t) {
            return null;
        }
    }

    public static int getInt(Object o, String name, int fallback) {
        Object v = get(o, name);
        return v instanceof Number n ? n.intValue() : fallback;
    }

    private static Optional<Field> findField(Class<?> type, String name) {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return Optional.of(f);
            } catch (Throwable ignored) {
            }
        }
        return Optional.empty();
    }

    private static Optional<Method> findMethod(Class<?> type, String name) {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            try {
                Method m = c.getDeclaredMethod(name);
                m.setAccessible(true);
                return Optional.of(m);
            } catch (Throwable ignored) {
            }
        }
        return Optional.empty();
    }

    // ------------------------------------------------------- npc properties

    /**
     * Only circle when the NPC would normally fight in melee:
     * "On Found Enemy" must be Retaliate (0) and the NPC must not use a ranged weapon.
     */
    public static boolean shouldCircle(Entity npc) {
        Object ais = get(npc, "ais");
        if (ais != null && getInt(ais, "onAttack", 0) != 0) return false;

        Object inventory = get(npc, "inventory");
        if (inventory != null) {
            Object projectile = call(inventory, "getProjectile");
            if (projectile != null) {
                Object empty = call(projectile, "isEmpty");
                if (empty instanceof Boolean b && !b) return false;   // has a projectile -> ranged NPC
            }
        }
        return true;
    }

    /** CustomNPCs movement type: 1 = flying, 2 = swimming, anything else = ground. */
    public static MovementMode movementMode(Entity npc) {
        int type = getInt(get(npc, "ais"), "movementType", 0);
        if (type == 1) return MovementMode.FLYING;
        if (type == 2) return MovementMode.SWIMMING;
        return MovementMode.GROUND;
    }

    private static Object melee(Entity npc) {
        return get(get(npc, "stats"), "melee");
    }

    /** CustomNPCs melee attack range in blocks, or 0 if unknown. */
    public static int meleeRange(Entity npc) {
        Object r = call(melee(npc), "getRange");
        return r instanceof Number n ? n.intValue() : 0;
    }

    /** CustomNPCs melee attack delay in ticks, or 0 if unknown. */
    public static int meleeDelay(Entity npc) {
        Object d = call(melee(npc), "getDelay");
        return d instanceof Number n ? n.intValue() : 0;
    }
}
