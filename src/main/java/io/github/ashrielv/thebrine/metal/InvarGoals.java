package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** What an invar Flicker does when nobody bothers it. */
final class InvarGoals {
    /** How far a tamed one strays from its owner for this. */
    private static final double LEASH = 9;

    private InvarGoals() {
    }

    private abstract static class Pastime extends Goal {
        protected final InvarFlicker flicker;

        private Pastime(InvarFlicker flicker) {
            this.flicker = flicker;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        protected boolean isAtLeisure() {
            LivingEntity target = this.flicker.getTarget();
            return (target == null || !target.isAlive()) && !this.flicker.isDoused() && !this.flicker.isPassenger() && !this.flicker.isInWater();
        }

        /** Whether it has been told to stay where it is. */
        protected boolean stays() {
            Bond bond = Bond.of(this.flicker);
            return bond != null && bond.order() == Bond.Order.STAY;
        }

        /** Whether it may go there. */
        protected boolean isAllowed(Vec3 at) {
            if (!this.flicker.isWithinRestriction(BlockPos.containing(at))) return false;
            Bond bond = Bond.of(this.flicker);
            if (bond == null || bond.order() != Bond.Order.FOLLOW) return true;
            Player owner = Bond.owner(this.flicker);
            return owner != null && owner.position().distanceTo(at) < LEASH;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }
    }

    /** Looks up and down at somebody made of another metal. */
    static final class Examine extends Pastime {
        private static final double SIGHT = 10, CLOSE = 1.3;
        private static final int PATIENCE = 200, BETWEEN = 60;

        @Nullable
        private LivingEntity subject;
        private int wait = 30, ticks;
        private boolean done;

        Examine(InvarFlicker flicker) {
            super(flicker);
        }

        @Override
        public boolean canUse() {
            if (--this.wait > 0 || !this.isAtLeisure() || !this.flicker.isReady()) return false;
            this.wait = this.adjustedTickDelay(20);
            boolean stays = this.stays();
            this.subject = this.flicker.level().getEntitiesOfClass(LivingEntity.class, this.flicker.getBoundingBox().inflate(SIGHT, 4, SIGHT), other -> this.flicker.isCurious(other) && !this.isHostile(other)
                    && this.isAllowed(other.position()) && (!stays || this.gap(other) < CLOSE + 1) && this.flicker.hasLineOfSight(other)).stream().min(Comparator.comparingDouble(this.flicker::distanceTo)).orElse(null);
            return this.subject != null;
        }

        private boolean isHostile(LivingEntity other) {
            return other instanceof net.minecraft.world.entity.Mob mob && mob.getTarget() != null && (mob.getTarget() == this.flicker || Bond.befriends(this.flicker, mob.getTarget()));
        }

        private double gap(LivingEntity other) {
            return other.position().subtract(this.flicker.position()).horizontalDistance() - (other.getBbWidth() + this.flicker.getBbWidth()) / 2;
        }

        @Override
        public boolean canContinueToUse() {
            if (this.done || !this.isAtLeisure() || this.subject == null) return false;
            return this.flicker.moves().is(Move.EXAMINE) || this.ticks < PATIENCE && this.flicker.isCurious(this.subject) && !this.isHostile(this.subject) && this.isAllowed(this.subject.position());
        }

        @Override
        public void start() {
            this.ticks = 0;
            this.done = false;
        }

        @Override
        public void tick() {
            LivingEntity subject = this.subject;
            boolean stays = this.stays();
            if (this.flicker.moves().is(Move.EXAMINE)) {
                this.ticks = PATIENCE;
                if (!stays && this.flicker.moves().phase() == 0 && this.gap(subject) > CLOSE + 0.9) this.flicker.getNavigation().moveTo(subject, 0.8);
                else this.flicker.getNavigation().stop();
                return;
            }
            // Until its rod is back in its place.
            if (this.ticks >= PATIENCE) {
                this.done = true;
                return;
            }
            this.ticks++;
            this.flicker.getLookControl().setLookAt(subject, 30, 60);
            if (this.gap(subject) < CLOSE || stays) {
                this.flicker.getNavigation().stop();
                if (this.flicker.isReady() && Math.abs(subject.getY() - this.flicker.getY()) < 3) this.flicker.examine(subject);
            } else if (this.ticks % 8 == 1) this.flicker.getNavigation().moveTo(subject, 0.95);
        }

        @Override
        public void stop() {
            this.subject = null;
            this.wait = this.adjustedTickDelay(BETWEEN);
            this.flicker.getNavigation().stop();
            if (this.flicker.moves().is(Move.EXAMINE)) this.flicker.moves().end();
        }
    }

    /** Carves a sign into the ground, or into a wall. It goes on with that until there is no room left for any. */
    static final class Etch extends Pastime {
        /** How far it looks for a spot, and how high up a wall. Farther and higher only once there is nothing left to do closer by. */
        private static final int REACH = 5, HIGH = 3, FAR = 14, HIGHEST = 11;
        private static final int TRIES = 40, PATHS = 8, PATIENCE = 240;

        private record Spot(BlockPos pos, Direction face, int sign, Vec3 stand, BlockPos ground) {
        }

        @Nullable
        private Spot spot;
        private int wait, ticks;
        private boolean began;

        Etch(InvarFlicker flicker) {
            super(flicker);
            this.wait = 60 + flicker.getRandom().nextInt(120);
        }

        /** Not in time with anything. */
        private void waitAgain() {
            this.wait = this.adjustedTickDelay(140 + this.flicker.getRandom().nextInt(420));
        }

        @Override
        public boolean canUse() {
            if (--this.wait > 0) return false;
            if (!this.isAtLeisure() || !this.flicker.isReady() || !EventHooks.canEntityGrief(this.flicker.level(), this.flicker)) return false;
            this.waitAgain();
            boolean wall = this.flicker.getRandom().nextBoolean();
            this.spot = this.search(wall);
            if (this.spot == null) this.spot = this.search(!wall);
            if (this.spot == null) this.spot = this.searchOn();
            return this.spot != null;
        }

        private static boolean isPassable(Level level, BlockPos pos) {
            return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
        }

        /** Anywhere close by. */
        @Nullable
        private Spot search(boolean wall) {
            RandomSource random = this.flicker.getRandom();
            Level level = this.flicker.level();
            int reach = this.stays() ? 0 : REACH;
            for (int i = 0; i < TRIES; i++) {
                Direction face = wall ? Direction.Plane.HORIZONTAL.getRandomDirection(random) : Direction.UP;
                BlockPos ground = this.flicker.blockPosition().offset(random.nextInt(reach * 2 + 1) - reach, 1, random.nextInt(reach * 2 + 1) - reach);
                for (int down = 0; down < 3 && isPassable(level, ground.below()); down++) ground = ground.below();
                // Up to the next wall that way.
                for (int on = 0; wall && on < reach && isPassable(level, ground.relative(face.getOpposite())); on++) ground = ground.relative(face.getOpposite());
                if (!level.getBlockState(ground.below()).isFaceSturdy(level, ground.below(), Direction.UP) || !level.getFluidState(ground).isEmpty()) continue;
                Spot spot = this.spot(wall ? ground.above(random.nextInt(HIGH + 1)) : ground, face, ground);
                if (this.isFit(spot) && this.canReach(spot)) return spot;
            }
            return null;
        }

        /** The closest one of all that are left, on foot. What is high up on the walls comes last. */
        @Nullable
        private Spot searchOn() {
            BlockPos start = GlideControl.step(this.flicker, this.flicker.blockPosition());
            if (start == null) return null;
            int far = this.stays() ? 0 : FAR;
            Map<BlockPos, Integer> steps = new HashMap<>();
            Deque<BlockPos> next = new ArrayDeque<>();
            Set<BlockPos> vain = new HashSet<>();
            List<Spot> high = new ArrayList<>();
            steps.put(start, 0);
            next.add(start);
            while (!next.isEmpty() && vain.size() < PATHS) {
                BlockPos ground = next.remove();
                for (Spot spot : this.around(ground)) {
                    if (spot.pos.getY() > ground.getY() + HIGH) high.add(spot);
                    else if (this.isFit(spot) && !vain.contains(ground)) {
                        if (this.canReach(spot)) return spot;
                        vain.add(ground);
                    }
                }
                int step = steps.get(ground) + 1;
                if (step > far) continue;
                for (Direction way : Direction.Plane.HORIZONTAL.shuffledCopy(this.flicker.getRandom())) {
                    BlockPos to = GlideControl.step(this.flicker, ground.relative(way));
                    if (to == null || steps.containsKey(to) || !this.flicker.level().noCollision(this.flicker, this.room(to.getBottomCenter()))) continue;
                    steps.put(to, step);
                    next.add(to);
                }
            }
            vain.clear();
            for (Spot spot : high) {
                if (vain.size() >= PATHS) break;
                if (vain.contains(spot.ground) || !this.isFit(spot)) continue;
                if (this.canReach(spot)) return spot;
                vain.add(spot.ground);
            }
            return null;
        }

        /** Every place for a sign on the ground here and on the walls next to it, in any order. */
        private List<Spot> around(BlockPos ground) {
            Level level = this.flicker.level();
            List<Spot> spots = new ArrayList<>();
            for (int up = 0; up <= HIGHEST && isPassable(level, ground.above(up)); up++) {
                for (Direction face : InvarRune.FACING.getPossibleValues()) {
                    if ((up == 0 || face != Direction.UP) && InvarRune.isFree(level, ground.above(up), face)) spots.add(this.spot(ground.above(up), face, ground));
                }
            }
            Collections.shuffle(spots, new Random(this.flicker.getRandom().nextLong()));
            return spots;
        }

        private Spot spot(BlockPos pos, Direction face, BlockPos ground) {
            return new Spot(pos.immutable(), face, this.flicker.getRandom().nextInt(InvarRune.SIGNS), InvarFlicker.stand(pos, face), ground.immutable());
        }

        /** The room it takes up there. */
        private AABB room(Vec3 at) {
            return this.flicker.getDimensions(this.flicker.getPose()).makeBoundingBox(at).inflate(-0.05);
        }

        /** Whether a sign fits there, and it can get up to it from the ground. */
        private boolean isFit(Spot spot) {
            if (!InvarRune.isFree(this.flicker.level(), spot.pos, spot.face)) return false;
            AABB room = this.room(spot.stand);
            if (room.minY < spot.ground.getY()) room = room.move(0, spot.ground.getY() - room.minY, 0);
            return this.flicker.level().noCollision(this.flicker, room.expandTowards(0, spot.ground.getY() + 0.05 - room.minY, 0)) && this.isAllowed(spot.stand);
        }

        private boolean canReach(Spot spot) {
            Path path = this.flicker.getNavigation().createPath(spot.ground, 0);
            return path != null && path.canReach();
        }

        @Override
        public boolean canContinueToUse() {
            return this.spot != null && this.isAtLeisure() && (this.began ? this.flicker.moves().is(Move.ETCH) : this.ticks < PATIENCE);
        }

        @Override
        public void start() {
            this.ticks = 0;
            this.began = false;
        }

        @Override
        public void tick() {
            if (this.began || this.spot == null) return;
            this.ticks++;
            Vec3 off = this.spot.stand.subtract(this.flicker.position()).multiply(1, 0, 1);
            // Paths end somewhere close. The rest of the way it floats.
            if (off.length() < 1.5 && this.flicker.blockPosition().getY() == this.spot.ground.getY()) {
                this.flicker.getNavigation().stop();
                if (!this.flicker.isReady()) return;
                this.began = true;
                this.flicker.etch(this.spot.pos, this.spot.face, this.spot.sign);
            } else if (this.ticks % 12 == 1) this.flicker.getNavigation().moveTo(this.spot.ground.getX() + 0.5, this.spot.ground.getY(), this.spot.ground.getZ() + 0.5, 0.85);
        }

        @Override
        public void stop() {
            this.spot = null;
            this.flicker.getNavigation().stop();
            if (this.flicker.moves().is(Move.ETCH)) this.flicker.moves().end();
        }
    }
}
