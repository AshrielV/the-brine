package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import java.util.EnumSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.phys.Vec3;

/** The clang of a tame bronze blaze is too much for a monster: it forgets whom it was after and runs, for a moment. */
final class Fear extends Goal {
    /** How likely it is that somebody does not care. */
    private static final float RESISTANCE = 0.15F;
    private static final int SHORTEST = 80, LONGEST = 120;
    private final Mob mob;
    private Vec3 from = Vec3.ZERO;

    private Fear(Mob mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    static boolean isAfraid(Entity entity) {
        Long until = entity.getExistingDataOrNull(Content.AFRAID);
        return until != null && entity.level().getGameTime() < until;
    }

    /** @return whether that did anything */
    static boolean strike(ServerLevel level, Mob mob, Vec3 from) {
        // There is copper in bronze, and nobody is afraid of themselves.
        if (mob.getType().is(Content.CANNOT_BE_COMMANDED) || mob instanceof CopperMob || mob.getRandom().nextFloat() < RESISTANCE) {
            level.sendParticles(ParticleTypes.SMOKE, mob.getX(), mob.getY() + mob.getBbHeight() + 0.2, mob.getZ(), 6, 0.15, 0.05, 0.15, 0.01);
            return false;
        }
        scare(level, mob, from, SHORTEST + mob.getRandom().nextInt(LONGEST - SHORTEST));
        return true;
    }

    /** Keeps somebody afraid for so many ticks. Nobody gets used to a pylon. */
    static void shun(ServerLevel level, Mob mob, Vec3 from, int ticks) {
        if (!mob.getType().is(Content.CANNOT_BE_COMMANDED) && !(mob instanceof CopperMob)) scare(level, mob, from, ticks);
    }

    private static void scare(ServerLevel level, Mob mob, Vec3 from, int ticks) {
        boolean before = isAfraid(mob);
        mob.setData(Content.AFRAID, Math.max(level.getGameTime() + ticks, before ? mob.getData(Content.AFRAID) : 0));
        Fear fear = mob.goalSelector.getAvailableGoals().stream().map(WrappedGoal::getGoal).filter(Fear.class::isInstance).map(Fear.class::cast).findAny().orElse(null);
        // It comes before everything else that this mob may want to do.
        if (fear == null) mob.goalSelector.addGoal(-1, fear = new Fear(mob));
        fear.from = from;
        if (before) return;
        mob.setTarget(null);
        mob.getNavigation().stop();
        if (mob.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED)) mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
        level.sendParticles(Glint.glow(Metal.BRONZE, 1), mob.getX(), mob.getY() + mob.getBbHeight() + 0.2, mob.getZ(), 8, 0.2, 0.1, 0.2, 0.1);
    }

    @Override
    public boolean canUse() {
        return isAfraid(this.mob);
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (this.mob.getTarget() != null) this.mob.setTarget(null);
        // Its own goal would do that, but does not get to it any more.
        if (this.mob instanceof Creeper creeper) creeper.setSwellDir(-1);
        // Villagers and piglins would go on with whatever they had in mind.
        if (this.mob.getBrain().checkMemory(MemoryModuleType.WALK_TARGET, MemoryStatus.VALUE_PRESENT)) this.mob.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        if (this.mob instanceof PathfinderMob runner) Footwork.flee(runner, this.from, 1.35);
    }

    @Override
    public void stop() {
        this.mob.getNavigation().stop();
    }
}
