package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.content.kinetics.fan.AirCurrent;
import com.simibubi.create.content.kinetics.fan.IAirCurrentSource;
import com.simibubi.create.content.kinetics.fan.processing.AllFanProcessingTypes;
import com.simibubi.create.content.kinetics.fan.processing.FanProcessingType;
import io.github.ashrielv.thebrine.metal.Gale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** The wind of an aluminum blaze in a prism, made of the same air currents as that of an encased fan. */
final class Drafts implements Gale.Wind {
    /** Ticks between two looks at the blocks in the way, and between two looks for entities. */
    private static final int REBUILD = 10, SEARCH = 5;
    private static final int PALE = 0x50F4FAFF;

    private final List<Draft> drafts = new ArrayList<>();
    private int ticks;

    @Override
    public void blow(Level level, List<BlockPos> from, Direction way, float speed, float reach, boolean hot) {
        boolean fresh = this.drafts.size() != from.size();
        if (!fresh) {
            Source first = this.drafts.getFirst().from;
            fresh = first.level != level || !first.pos.equals(from.getFirst()) || first.way != way || first.reach != reach;
        }
        if (fresh) {
            this.drafts.clear();
            for (BlockPos pos : from) this.drafts.add(new Draft(new Source(level, pos, way, reach)));
        }
        boolean rebuild = fresh || this.ticks % REBUILD == 0, search = fresh || this.ticks % SEARCH == 0;
        this.ticks++;
        for (Draft draft : this.drafts) {
            if (draft.hot != hot) {
                draft.hot = hot;
                rebuild = true;
            }
            draft.from.speed = speed;
            if (rebuild) draft.rebuild();
            if (search) draft.findEntities();
            draft.tick();
            if (level.isClientSide && draft.maxDistance > 0.5F) draft.sparkle(level);
        }
    }

    @Override
    public void still() {
        this.drafts.clear();
    }

    @Override
    public float[] lengths() {
        float[] lengths = new float[this.drafts.size()];
        for (int i = 0; i < lengths.length; i++) lengths[i] = this.drafts.get(i).maxDistance;
        return lengths;
    }

    @Override
    public int color(int stream, float distance) {
        return stream < this.drafts.size() ? this.drafts.get(stream).color(distance) : PALE;
    }

    private static final class Source implements IAirCurrentSource {
        private final Level level;
        private final BlockPos pos;
        private final Direction way;
        private final float reach;
        private float speed;

        Source(Level level, BlockPos pos, Direction way, float reach) {
            this.level = level;
            this.pos = pos;
            this.way = way;
            this.reach = reach;
        }

        /** Nobody but the particles of Create asks for that, and those look for a block entity first. */
        @Override
        @Nullable
        public AirCurrent getAirCurrent() {
            return null;
        }

        @Override
        public Level getAirCurrentWorld() {
            return this.level;
        }

        @Override
        public BlockPos getAirCurrentPos() {
            return this.pos;
        }

        @Override
        public float getSpeed() {
            return this.speed;
        }

        @Override
        public Direction getAirflowOriginSide() {
            return this.way;
        }

        @Override
        public Direction getAirFlowDirection() {
            return this.way;
        }

        @Override
        public float getMaxDistance() {
            return this.reach;
        }

        @Override
        public boolean isSourceRemoved() {
            return false;
        }
    }

    private static final class Draft extends AirCurrent {
        private final Source from;
        private boolean hot;

        Draft(Source from) {
            super(from);
            this.from = from;
        }

        /** Blaze powder makes all of it hot, no matter what else is in the way. */
        @Override
        @Nullable
        public FanProcessingType getTypeAt(float offset) {
            return this.hot && offset >= 0 && offset <= this.maxDistance ? AllFanProcessingTypes.BLASTING : super.getTypeAt(offset);
        }

        int color(float distance) {
            FanProcessingType type = this.getTypeAt(distance);
            if (type == null) return PALE;
            Look look = new Look();
            type.morphAirFlow(look, look.random);
            return (int) (look.alpha * 255) << 24 | look.color & 0xFFFFFF;
        }

        /** Bubbles, flames and whatever else belongs to that kind of wind. */
        private void sparkle(Level level) {
            float distance = level.random.nextFloat() * this.maxDistance;
            FanProcessingType type = this.getTypeAt(distance);
            if (type == null) return;
            Vec3 way = Vec3.atLowerCornerOf(this.from.way.getNormal()), side = new Vec3(level.random.nextDouble() - 0.5, level.random.nextDouble() - 0.5, level.random.nextDouble() - 0.5).scale(0.8);
            Vec3 at = Vec3.atCenterOf(this.from.pos).add(way.scale(0.5 + distance)).add(side.subtract(way.scale(side.dot(way))));
            double pace = 0.0625 * (this.maxDistance - distance + 1);
            Look look = new Look() {
                @Override
                public void spawnExtraParticle(ParticleOptions options, float speed) {
                    level.addParticle(options, at.x, at.y, at.z, way.x * pace * speed, way.y * pace * speed, way.z * pace * speed);
                }
            };
            // A single one of its particles would ask this every tick.
            for (int i = 0; i < 6; i++) type.morphAirFlow(look, level.random);
        }
    }

    /** Finds out what color such a wind has. */
    private static class Look implements FanProcessingType.AirFlowParticleAccess {
        private final RandomSource random = RandomSource.create();
        private int color = 0xEEEEEE;
        private float alpha = 0.3F;

        @Override
        public void setColor(int color) {
            this.color = color;
        }

        @Override
        public void setAlpha(float alpha) {
            this.alpha = alpha;
        }

        @Override
        public void spawnExtraParticle(ParticleOptions options, float speed) {
        }
    }
}
