package com.example.npccircling.ai;

/** Tuning values. Times are in ticks (20 ticks = 1 second). Filled from CirclingSettings. */
public class CirclingConfig {
    // Slots
    public int maxSlots = 5;
    public int overflowSlots = 1;
    public int maxWaitTicks = 300;

    // Orbit
    public float minRadius = 6.0F;
    public float maxRadius = 8.0F;
    public float angularStep = 0.5F;
    public double engageDistance = 14.0D;
    public double circleSpeed = 1.0D;
    public double flyHeight = 2.0D;
    public double flyHeightVariation = 1.0D;

    // Attack
    public double attackSpeed = 1.0D;
    public int hitsPerSlot = 1;
    public int hitCooldown = 20;          // fallback when CustomNPCs attack delay is unknown
    public int attackTimeoutTicks = 100;

    // Aggression: pause between giving the slot back and asking for another one
    public int cooldownMin = 40;
    public int cooldownMax = 100;

    // Performance
    public int requestInterval = 4;
    public int repathInterval = 10;
}
