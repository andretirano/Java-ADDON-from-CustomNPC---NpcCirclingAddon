package com.example.npccircling.ai;

import com.example.npccircling.CirclingSettings;
import com.example.npccircling.NpcCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * Melee combat goal with circling and attack slots.
 * CIRCLING: orbit the target and ask for a slot. ATTACKING: holds a slot, chases and hits.
 * After attacking it gives the slot back, waits a cooldown and goes back to circling.
 */
public class CirclingCombatGoal extends Goal {

    private enum State { CIRCLING, ATTACKING }

    private final Mob mob;
    private final CirclingConfig cfg = new CirclingConfig();
    private MovementMode mode = MovementMode.GROUND;

    private State state = State.CIRCLING;
    private LivingEntity target;
    private LivingEntity lastTarget;

    private float radius;
    private int direction = 1;
    private long nextRequestTick;
    private long attackStartTick;
    private int hitsDone;
    private int attackCooldown;
    private int repathTimer;

    public CirclingCombatGoal(Mob mob, CirclingSettings settings) {
        this.mob = mob;
        settings.applyTo(cfg);
        this.radius = (cfg.minRadius + cfg.maxRadius) * 0.5F;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    /** Called when the settings of the NPC change. */
    public void updateSettings(CirclingSettings settings) {
        settings.applyTo(cfg);
        radius = Mth.clamp(radius, cfg.minRadius, cfg.maxRadius);
    }

    @Override
    public boolean canUse() {
        LivingEntity t = mob.getTarget();
        return t != null && t.isAlive() && NpcCompat.shouldCircle(mob);
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        mode = NpcCompat.movementMode(mob);
        radius = cfg.minRadius + mob.getRandom().nextFloat() * (cfg.maxRadius - cfg.minRadius);
        direction = mob.getRandom().nextBoolean() ? 1 : -1;
        state = State.CIRCLING;
        nextRequestTick = 0;
        hitsDone = 0;
        attackCooldown = 0;
        repathTimer = 0;
        lastTarget = null;
    }

    @Override
    public void stop() {
        LivingEntity t = target != null ? target : lastTarget;
        if (t != null) AttackSlotManager.release(mob, t);
        if (mode == MovementMode.GROUND) mob.getNavigation().stop();
        target = null;
        lastTarget = null;
        state = State.CIRCLING;
    }

    @Override
    public void tick() {
        target = mob.getTarget();
        if (target == null) return;

        long now = mob.level().getGameTime();

        if (lastTarget != null && lastTarget != target) {
            AttackSlotManager.release(mob, lastTarget);
            state = State.CIRCLING;
            hitsDone = 0;
        }
        lastTarget = target;

        mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (attackCooldown > 0) attackCooldown--;

        if (state == State.ATTACKING && !AttackSlotManager.hasSlot(mob, target)) {
            state = State.CIRCLING;
        }

        double distSqr = mob.distanceToSqr(target);

        if (state == State.CIRCLING
                && now >= nextRequestTick
                && mob.tickCount % cfg.requestInterval == 0
                && distSqr <= cfg.engageDistance * cfg.engageDistance) {
            if (AttackSlotManager.requestSlot(mob, target, cfg, now)) {
                state = State.ATTACKING;
                attackStartTick = now;
                hitsDone = 0;
                repathTimer = 0;
            }
        }

        if (state == State.ATTACKING) {
            tickAttack(now, distSqr);
        } else {
            tickCircling();
        }
    }

    // ------------------------------------------------------------------ attack

    private void tickAttack(long now, double distSqr) {
        if (now - attackStartTick > cfg.attackTimeoutTicks) {
            finishAttack(now, true);
            return;
        }

        if (--repathTimer <= 0) {
            repathTimer = 4 + mob.getRandom().nextInt(7);
            double ty = mode == MovementMode.GROUND ? target.getY() : target.getY(0.5D);
            moveTo(target.getX(), ty, target.getZ(), cfg.attackSpeed);
        }

        double reachSqr = mob.getBbWidth() * 2.0F * mob.getBbWidth() * 2.0F + target.getBbWidth();
        int npcRange = NpcCompat.meleeRange(mob);          // CustomNPCs attack range, 0 if unknown
        if (npcRange > 0) reachSqr = Math.max(reachSqr, (double) npcRange * npcRange);

        if (distSqr <= reachSqr && attackCooldown <= 0 && mob.getSensing().hasLineOfSight(target)) {
            mob.swing(InteractionHand.MAIN_HAND);
            mob.doHurtTarget(target);       // CustomNPCs overrides this with its own melee stats
            int delay = NpcCompat.meleeDelay(mob);           // CustomNPCs attack delay, 0 if unknown
            attackCooldown = delay > 0 ? delay : cfg.hitCooldown;
            hitsDone++;
            if (hitsDone >= cfg.hitsPerSlot) finishAttack(now, false);
        }
    }

    private void finishAttack(long now, boolean timedOut) {
        AttackSlotManager.release(mob, target);
        state = State.CIRCLING;
        hitsDone = 0;
        repathTimer = 0;

        int range = Math.max(0, cfg.cooldownMax - cfg.cooldownMin);
        int cooldown = timedOut
                ? cfg.cooldownMax
                : cfg.cooldownMin + (range > 0 ? mob.getRandom().nextInt(range + 1) : 0);
        nextRequestTick = now + cooldown;

        if (mode == MovementMode.GROUND) mob.getNavigation().stop();
    }

    // ---------------------------------------------------------------- circling

    private void tickCircling() {
        if (--repathTimer > 0) return;
        repathTimer = cfg.repathInterval + mob.getRandom().nextInt(5);

        Vec3 p = computeOrbitPoint();
        if (p == null) {
            direction = -direction;
            return;
        }
        moveTo(p.x, p.y, p.z, cfg.circleSpeed);
    }

    private Vec3 computeOrbitPoint() {
        double dx = mob.getX() - target.getX();
        double dz = mob.getZ() - target.getZ();
        double angle = Math.atan2(dz, dx) + cfg.angularStep * direction;

        double r = radius;
        if (isCrowded()) r += 1.5D;

        double x = target.getX() + Math.cos(angle) * r;
        double z = target.getZ() + Math.sin(angle) * r;
        double wave = Math.sin((mob.tickCount + mob.getId() * 17) * 0.05D);

        switch (mode) {
            case GROUND: {
                double y = findGroundY(x, target.getY(), z);
                return Double.isNaN(y) ? null : new Vec3(x, y, z);
            }
            case FLYING: {
                double y = target.getY() + cfg.flyHeight + cfg.flyHeightVariation * wave;
                return new Vec3(x, y, z);
            }
            case SWIMMING: {
                double y = target.getY(0.5D) + cfg.flyHeightVariation * 0.5D * wave;
                BlockPos bp = BlockPos.containing(x, y, z);
                if (!mob.level().getFluidState(bp).is(FluidTags.WATER)) return null;
                return new Vec3(x, y, z);
            }
            default:
                return null;
        }
    }

    private boolean isCrowded() {
        return !mob.level().getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(2.5D),
                m -> m != mob && m.isAlive() && m.getTarget() == target).isEmpty();
    }

    private double findGroundY(double x, double refY, double z) {
        Level level = mob.level();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(refY) + 3, Mth.floor(z));
        if (!level.hasChunkAt(pos)) return Double.NaN;

        for (int i = 0; i < 8; i++) {
            BlockPos here = pos.immutable();
            BlockPos below = here.below();
            BlockPos above = here.above();
            boolean solidBelow = !level.getBlockState(below).getCollisionShape(level, below).isEmpty();
            boolean freeHere = level.getBlockState(here).getCollisionShape(level, here).isEmpty();
            boolean freeAbove = level.getBlockState(above).getCollisionShape(level, above).isEmpty();
            if (solidBelow && freeHere && freeAbove) return here.getY();
            pos.move(Direction.DOWN);
        }
        return Double.NaN;
    }

    // --------------------------------------------------------------- movement

    private void moveTo(double x, double y, double z, double speed) {
        if (mode == MovementMode.GROUND) {
            mob.getNavigation().moveTo(x, y, z, speed);
        } else {
            mob.getMoveControl().setWantedPosition(x, y, z, speed);
        }
    }
}
