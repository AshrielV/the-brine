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
import io.github.ashrielv.thebrine.api.Tunable;
import io.github.ashrielv.thebrine.compat.Dial;
import io.github.ashrielv.thebrine.compat.RedstoneInput;
import io.github.ashrielv.thebrine.deck.CageBlock;
import io.github.ashrielv.thebrine.deck.Captive;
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
import org.joml.Matrix3f;
import org.joml.Quaternionf;

import java.util.List;

/** A foolglass that a tether can aim with. The panel around its foot says how far above its target that should point, for weapons whose shots drop. The signal from below turns that down. */
public class GlassEntity extends SmartBlockEntity implements Captive.Holder, Tunable.Holder, ArcGlass {
    /** In degrees. */
    static final int STEEPEST = 80;
    private static final int MARKS = 10;

    private final Captive captive = new Captive(this);
    private final RedstoneInput input = new RedstoneInput(this::signal);
    private ScrollValueBehaviour arc;
    /** What another mod wants it to be, or less than 0. */
    private double set = -1;

    public GlassEntity(BlockPos pos, BlockState state) {
        super(Content.FOOLGLASS_ENTITY.get(), pos, state);
    }

    @Override
    public Captive captive() {
        return this.captive;
    }

    /** How far above its target it points right now, in degrees: what somebody has chosen, or the part of that which the signal into its foot leaves of it. */
    @Override
    public double arc() {
        return this.set >= 0 ? this.set : this.arc.getValue() * this.input.get() / (double) Tunable.STRONGEST;
    }

    @Override
    public void setArc(double degrees) {
        this.set = Math.clamp(degrees, 0, STEEPEST);
    }

    @Override
    public void releaseArc() {
        this.set = -1;
    }

    /** What somebody has chosen, in degrees. */
    public int chosen() {
        return this.arc.getValue();
    }

    /** From below. If there is a tether right below it, that hands it on from its own foot, and so does a seeker below that. */
    private int signal() {
        if (this.level == null) return 0;
        Direction base = CageBlock.mount(this.getBlockState()).base();
        int signal = this.level.getSignal(this.worldPosition.relative(base), base);
        if (!(this.level instanceof ServerLevel server)) return signal;
        BlockPos pos = this.worldPosition;
        for (int i = 0; i < 4 && HolderEntity.under(server, pos) instanceof HolderEntity tether && tether.mount().base() == base; i++) {
            pos = tether.getBlockPos();
            signal = Math.max(signal, this.level.getSignal(pos.relative(base), base));
        }
        return signal;
    }

    @Override
    public List<Tunable> tunables() {
        return List.of(new Dial(TheBrine.id("foolglass_arc"), 0, STEEPEST, this::chosen, this::choose, this.input, this::arc, "\u00B0"));
    }

    /** As if somebody had chosen that. */
    public void choose(int degrees) {
        this.arc.setValue(degrees);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        this.arc = new ScrollValueBehaviour(Component.translatable("the_brine.foolglass.arc"), this, new Foot()) {
            @Override
            public ValueSettingsBoard createBoard(Player player, BlockHitResult hit) {
                return new ValueSettingsBoard(this.label, STEEPEST, MARKS, ImmutableList.of(Component.translatable("the_brine.foolglass.above")), new ValueSettingsFormatter(settings -> Component.literal(settings.value() + "\u00B0")));
            }

            @Override
            public String getClipboardKey() {
                return "the_brine.arc";
            }
        };
        this.arc.between(0, STEEPEST);
        this.arc.withFormatter(value -> value + "\u00B0");
        behaviours.add(this.arc);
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
