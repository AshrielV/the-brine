package io.github.ashrielv.thebrine.compat.tether;

import com.google.common.collect.ImmutableList;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.CenteredSideValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.api.ArcGlass;
import io.github.ashrielv.thebrine.api.SpeedGlass;
import io.github.ashrielv.thebrine.api.Tunable;
import io.github.ashrielv.thebrine.compat.Dial;
import io.github.ashrielv.thebrine.compat.RedstoneInput;
import io.github.ashrielv.thebrine.deck.CageBlock;
import io.github.ashrielv.thebrine.deck.Captive;
import io.github.ashrielv.thebrine.deck.Foolglass;
import io.github.ashrielv.thebrine.pet.Mount;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

import java.util.List;

/** A foolglass that a tether can aim with. The panel around its foot is for the weapon next to it, and what it is about depends on who is in the glass. The signal from below turns that down. */
public abstract class GlassEntity extends SmartBlockEntity implements Captive.Holder, Tunable.Holder {
    private static final int MARKS = 10;

    private final Captive captive = new Captive(this);
    private final RedstoneInput input = new RedstoneInput(this::signal);
    private ScrollValueBehaviour panel;
    /** What another mod wants it to be, or less than 0. */
    private double set = -1;

    private GlassEntity(BlockPos pos, BlockState state) {
        super(Content.FOOLGLASS_ENTITY.get(), pos, state);
    }

    public static GlassEntity of(BlockPos pos, BlockState state) {
        return state.getValue(Foolglass.SOUL) ? new Speed(pos, state) : new Arc(pos, state);
    }

    @Override
    public Captive captive() {
        return this.captive;
    }

    protected abstract int most();

    protected abstract Panel panel();

    protected abstract Tunable dial();

    /** What somebody has chosen, or the part of that which the signal into its foot leaves of it. */
    final double value() {
        return this.set >= 0 ? this.set : this.panel.getValue() * this.input.get() / (double) Tunable.STRONGEST;
    }

    final void fix(double value) {
        this.set = Math.clamp(value, 0, this.most());
    }

    final void release() {
        this.set = -1;
    }

    /** What somebody has chosen. */
    public int chosen() {
        return this.panel.getValue();
    }

    /** As if somebody had chosen that. */
    public void choose(int value) {
        this.panel.setValue(value);
    }

    /** One of the other kind that touches it, no matter on which side. A link on one of them listens to both. */
    @Nullable
    GlassEntity twin() {
        if (this.level == null) return null;
        for (Direction side : Direction.values()) {
            BlockPos pos = this.worldPosition.relative(side);
            if (this.level.isLoaded(pos) && this.level.getBlockEntity(pos) instanceof GlassEntity other && other.getClass() != this.getClass() && !other.captive.isEmpty()) return other;
        }
        return null;
    }

    /** How far above its target this one or its twin wants to point, in degrees, or less than 0 if neither of them is for that. */
    final double arcOfBoth() {
        return this instanceof Arc ? this.value() : this.twin() instanceof Arc arc ? arc.value() : -1;
    }

    /** The same for how fast the shots are, in blocks per second. */
    final double speedOfBoth() {
        return this instanceof Speed ? this.value() : this.twin() instanceof Speed speed ? speed.value() : -1;
    }

    /** From below. If there is another glass, a tether or a seeker right below it, that hands it on from its own foot. */
    private int signal() {
        if (this.level == null) return 0;
        Direction base = CageBlock.mount(this.getBlockState()).base();
        int signal = this.level.getSignal(this.worldPosition.relative(base), base);
        if (!(this.level instanceof ServerLevel server)) return signal;
        BlockPos pos = this.worldPosition;
        for (int i = 0; i < 6; i++) {
            BlockPos below = pos.relative(base);
            if (this.level.isLoaded(below) && this.level.getBlockState(below).getBlock() instanceof Foolglass && CageBlock.mount(this.level.getBlockState(below)).base() == base) pos = below;
            else if (HolderEntity.under(server, pos) instanceof HolderEntity tether && tether.mount().base() == base) pos = tether.getBlockPos();
            else break;
            signal = Math.max(signal, this.level.getSignal(pos.relative(base), base));
        }
        return signal;
    }

    @Override
    public List<Tunable> tunables() {
        return List.of(this.dial());
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        this.panel = this.panel();
        this.panel.between(0, this.most());
        behaviours.add(this.panel);
    }

    /** What is on its foot. */
    private static class Panel extends ScrollValueBehaviour {
        private final String key;

        private Panel(GlassEntity glass, String key) {
            super(Component.translatable("the_brine.foolglass." + key), glass, new Foot());
            this.key = key;
        }

        @Override
        public String getClipboardKey() {
            return "the_brine." + this.key;
        }
    }

    /** One with a sparkling: how far above its target it should point, for weapons whose shots drop. */
    public static final class Arc extends GlassEntity implements ArcGlass {
        /** In degrees. */
        private static final int STEEPEST = 80;

        private Arc(BlockPos pos, BlockState state) {
            super(pos, state);
        }

        @Override
        protected int most() {
            return STEEPEST;
        }

        @Override
        protected Panel panel() {
            Panel panel = new Panel(this, "arc") {
                @Override
                public ValueSettingsBoard createBoard(Player player, BlockHitResult hit) {
                    return new ValueSettingsBoard(this.label, STEEPEST, MARKS, ImmutableList.of(Component.translatable("the_brine.foolglass.above")), new ValueSettingsFormatter(settings -> Component.literal(settings.value() + "\u00B0")));
                }
            };
            panel.withFormatter(value -> value + "\u00B0");
            return panel;
        }

        @Override
        protected Tunable dial() {
            return new Dial(TheBrine.id("foolglass_arc"), 0, STEEPEST, this::chosen, this::choose, ((GlassEntity) this).input, this::value, "\u00B0");
        }

        @Override
        public double arc() {
            return this.value();
        }

        @Override
        public void setArc(double degrees) {
            this.fix(degrees);
        }

        @Override
        public void releaseArc() {
            this.release();
        }
    }

    /** One with a soul sparkling: how fast the shots are, so that it points ahead of whoever moves. */
    public static final class Speed extends GlassEntity implements SpeedGlass {
        /** In blocks per second. Its panel has a row for each hundred of them. */
        private static final int FASTEST = 400, ROW = 100;
        private static final String SAVED = "Velocity";

        private Speed(BlockPos pos, BlockState state) {
            super(pos, state);
        }

        @Override
        protected int most() {
            return FASTEST;
        }

        @Override
        protected Panel panel() {
            return new Panel(this, "velocity") {
                @Override
                public ValueSettingsBoard createBoard(Player player, BlockHitResult hit) {
                    ImmutableList.Builder<Component> rows = ImmutableList.builder();
                    for (int from = 0; from < FASTEST; from += ROW) rows.add(Component.literal(from + "+"));
                    // There is no room for more than the number at the cursor.
                    return new ValueSettingsBoard(Component.translatable("the_brine.foolglass.speed"), ROW, MARKS, rows.build(), new ValueSettingsFormatter(settings -> Component.literal(String.valueOf(settings.row() * ROW + settings.value()))));
                }

                @Override
                public ValueSettings getValueSettings() {
                    int row = Math.min(this.value / ROW, FASTEST / ROW - 1);
                    return new ValueSettings(row, this.value - row * ROW);
                }

                @Override
                public void setValueSettings(Player player, ValueSettings settings, boolean ctrl) {
                    if (settings.equals(this.getValueSettings())) return;
                    this.setValue(settings.row() * ROW + settings.value());
                    this.playFeedbackSound(this);
                }

                // It used to have an arc like all others, and that is not a speed.
                @Override
                public void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
                    super.write(tag, registries, clientPacket);
                    tag.remove("ScrollValue");
                    tag.putInt(SAVED, this.value);
                }

                @Override
                public void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
                    super.read(tag, registries, clientPacket);
                    this.value = Math.clamp(tag.getInt(SAVED), 0, FASTEST);
                }
            };
        }

        @Override
        protected Tunable dial() {
            return new Dial(TheBrine.id("foolglass_velocity"), 0, FASTEST, this::chosen, this::choose, ((GlassEntity) this).input, this::value, "blocks/s");
        }

        @Override
        public double velocity() {
            return this.value();
        }

        @Override
        public void setVelocity(double blocksPerSecond) {
            this.fix(blocksPerSecond);
        }

        @Override
        public void releaseVelocity() {
            this.release();
        }
    }

    // Saving

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        this.captive.save(tag);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        this.captive.load(tag);
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        this.captive.take(input.get(Content.SOUL.get()));
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder builder) {
        super.collectImplicitComponents(builder);
        this.captive.give(builder);
    }

    @Override
    @Deprecated
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        Captive.forget(tag);
    }

    /** On all four sides of its foot, and below that, wherever one gets to. */
    private static final class Foot extends CenteredSideValueBoxTransform {
        private static final double HIGH = 2, OUT = 2.45;

        private Foot() {
            super((state, side) -> side != state.getValue(CageBlock.FACING));
        }

        @Override
        public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
            Mount mount = CageBlock.mount(state);
            Direction side = mount.wayBack(this.getSide());
            if (side.getAxis().isVertical()) return mount.place(new Vec3(0.5, -0.03, 0.5));
            Vec3 out = Vec3.atLowerCornerOf(side.getNormal()).scale(0.5 - OUT / 16);
            return mount.place(new Vec3(0.5 + out.x, HIGH / 16, 0.5 + out.z));
        }

        /** What is on it is upright, or if it lies flat, for somebody who looks at the wall. */
        @Override
        public void rotate(LevelAccessor level, BlockPos pos, BlockState state, PoseStack poseStack) {
            Mount mount = CageBlock.mount(state);
            Direction side = this.getSide(), up = !side.getAxis().isVertical() ? Direction.UP : mount.top().getAxis().isVertical() ? Direction.NORTH : side == Direction.UP ? mount.base() : mount.top();
            Vec3 above = Vec3.atLowerCornerOf(up.getNormal()), behind = Vec3.atLowerCornerOf(side.getOpposite().getNormal());
            poseStack.mulPose(new Quaternionf().setFromNormalized(new Matrix3f(above.cross(behind).toVector3f(), above.toVector3f(), behind.toVector3f())));
        }

        @Override
        public float getScale() {
            return 0.42F;
        }
    }
}
