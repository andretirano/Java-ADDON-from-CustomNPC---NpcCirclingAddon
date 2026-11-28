package com.example.npccircling;

import com.example.npccircling.ai.CirclingCombatGoal;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Adds/removes the circling goal on CustomNPCs NPCs according to their saved settings.
 * CustomNPCs rebuilds its goal list whenever its AI settings change, which also removes our goal,
 * so this check runs about once per second and puts it back when needed.
 */
public class NpcGoalInjector {

    /** Lower number = higher priority. Only active while the NPC has an attack target. */
    private static final int GOAL_PRIORITY = 1;

    @SubscribeEvent
    public void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity living = event.getEntity();
        if (!(living instanceof Mob mob) || mob.level().isClientSide) return;
        if ((mob.tickCount + mob.getId()) % 20 != 0) return;
        if (!NpcCompat.isNpc(mob)) return;

        CirclingSettings settings = CirclingSettings.read(mob);
        CirclingCombatGoal existing = findGoal(mob);

        if (settings.enabled) {
            if (existing == null) {
                mob.goalSelector.addGoal(GOAL_PRIORITY, new CirclingCombatGoal(mob, settings));
            } else {
                existing.updateSettings(settings);
            }
        } else if (existing != null) {
            mob.goalSelector.removeGoal(existing);
        }
    }

    private static CirclingCombatGoal findGoal(Mob mob) {
        for (WrappedGoal wrapped : mob.goalSelector.getAvailableGoals()) {
            if (wrapped.getGoal() instanceof CirclingCombatGoal g) return g;
        }
        return null;
    }
}
