package io.github.ashrielv.thebrine.compat.tether;

import io.github.ashrielv.thebrine.compat.Pull;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;

/** Something that a turret points at. */
sealed interface Prey {
    /** Where it really is. */
    Vec3 at(ServerLevel level);

    boolean isGone(ServerLevel level);

    /** Whether both are the same one, or the same block. */
    boolean isSame(Prey other);

    /** How far away from the middle of it one still hits it. */
    double size();

    /** Everything around this place that is as good as the middle of it. */
    AABB box(Vec3 at);

    default boolean isBoss() {
        return false;
    }

    Component name();

    record Somebody(LivingEntity one) implements Prey {
        @Override
        public Vec3 at(ServerLevel level) {
            return this.one.getBoundingBox().getCenter();
        }

        @Override
        public boolean isGone(ServerLevel level) {
            return !this.one.isAlive() || this.one.isRemoved() || this.one.level() != level;
        }

        @Override
        public boolean isSame(Prey other) {
            return other instanceof Somebody somebody && somebody.one == this.one;
        }

        @Override
        public double size() {
            return Math.max(Math.min(this.one.getBbWidth(), this.one.getBbHeight()) * 0.5, 0.2);
        }

        @Override
        public AABB box(Vec3 at) {
            double wide = Math.max(this.one.getBbWidth() * 0.5 - 0.1, 0.05), high = Math.max(this.one.getBbHeight() * 0.5 - 0.1, 0.05);
            return new AABB(at.x - wide, at.y - high, at.z - wide, at.x + wide, at.y + high, at.z + wide);
        }

        @Override
        public boolean isBoss() {
            return this.one.getType().is(Tags.EntityTypes.BOSSES);
        }

        @Override
        public Component name() {
            return this.one.getDisplayName();
        }
    }

    /**
     * A block of the world, or of a ship.
     *
     * @param state what it has been when it was found
     * @param exact whether it has to be this very place, and not only somewhere on that block
     */
    record Place(Pull.Spot spot, BlockState state, boolean exact) implements Prey {
        @Override
        public Vec3 at(ServerLevel level) {
            return this.spot.real(level);
        }

        @Override
        public boolean isGone(ServerLevel level) {
            return !level.isLoaded(this.spot.block()) || !level.getBlockState(this.spot.block()).is(this.state.getBlock());
        }

        @Override
        public boolean isSame(Prey other) {
            return other instanceof Place place && place.spot.block().equals(this.spot.block());
        }

        @Override
        public double size() {
            return this.exact ? 0.25 : 0.4;
        }

        @Override
        public AABB box(Vec3 at) {
            return new AABB(at, at).inflate(this.exact ? 0.2 : 0.35);
        }

        @Override
        public Component name() {
            return this.state.getBlock().getName();
        }
    }
}
