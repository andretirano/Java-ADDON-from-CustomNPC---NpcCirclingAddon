package com.example.npccircling;

import com.example.npccircling.ai.CirclingConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/**
 * Per-NPC settings. Stored in the entity's persistent data (Forge "ForgeData"),
 * so nothing inside CustomNPCs is touched and the data is saved with the NPC.
 */
public class CirclingSettings {
    public static final String KEY = "NpcCirclingAI";

    public boolean enabled = false;
    public int maxSlots = 5;
    public float minRadius = 6.0F;
    public float maxRadius = 8.0F;
    /** 0 = calm, 1 = normal, 2 = aggressive */
    public int aggression = 1;

    public CompoundTag toTag() {
        CompoundTag t = new CompoundTag();
        t.putBoolean("Enabled", enabled);
        t.putInt("Slots", maxSlots);
        t.putFloat("MinRadius", minRadius);
        t.putFloat("MaxRadius", maxRadius);
        t.putInt("Aggression", aggression);
        return t;
    }

    public static CirclingSettings fromTag(CompoundTag t) {
        CirclingSettings s = new CirclingSettings();
        if (t.contains("Enabled")) s.enabled = t.getBoolean("Enabled");
        if (t.contains("Slots")) s.maxSlots = t.getInt("Slots");
        if (t.contains("MinRadius")) s.minRadius = t.getFloat("MinRadius");
        if (t.contains("MaxRadius")) s.maxRadius = t.getFloat("MaxRadius");
        if (t.contains("Aggression")) s.aggression = t.getInt("Aggression");
        return s.clamp();
    }

    public static CirclingSettings read(Entity e) {
        CompoundTag pd = e.getPersistentData();
        return pd.contains(KEY, Tag.TAG_COMPOUND) ? fromTag(pd.getCompound(KEY)) : new CirclingSettings();
    }

    public void write(Entity e) {
        e.getPersistentData().put(KEY, toTag());
    }

    public CirclingSettings clamp() {
        maxSlots = Mth.clamp(maxSlots, 1, 32);
        minRadius = Mth.clamp(minRadius, 2.0F, 32.0F);
        maxRadius = Mth.clamp(maxRadius, minRadius + 0.5F, 40.0F);
        aggression = Mth.clamp(aggression, 0, 2);
        return this;
    }

    public void applyTo(CirclingConfig cfg) {
        cfg.maxSlots = maxSlots;
        cfg.minRadius = minRadius;
        cfg.maxRadius = maxRadius;
        switch (aggression) {
            case 0:  cfg.cooldownMin = 80; cfg.cooldownMax = 180; break;
            case 2:  cfg.cooldownMin = 10; cfg.cooldownMax = 40;  break;
            default: cfg.cooldownMin = 40; cfg.cooldownMax = 100; break;
        }
    }
}
