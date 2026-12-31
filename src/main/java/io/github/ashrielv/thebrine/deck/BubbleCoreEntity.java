package io.github.ashrielv.thebrine.deck;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.api.Tunable;
import io.github.ashrielv.thebrine.compat.Aboard;
import io.github.ashrielv.thebrine.compat.Bubbles;
import io.github.ashrielv.thebrine.compat.Dial;
import io.github.ashrielv.thebrine.compat.RedstoneInput;
import io.github.ashrielv.thebrine.compat.Stowage;
import io.github.ashrielv.thebrine.compat.SubLevels;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/** Keeps the water of a bubble core and the bubble that it blows. */
public class BubbleCoreEntity extends CageEntity implements Tunable.Holder {
    public static final int CAPACITY = 60 * FluidType.BUCKET_VOLUME;
    /** Ticks in which the bubble closes around the ship, or opens again. */
    public static final int CLOSING = 24;
    /** What it uses in a tick, and what there has to be before it starts, or it would only stutter. */
    private static final int THIRST = FluidType.BUCKET_VOLUME / 20, ENOUGH = FluidType.BUCKET_VOLUME;
    private static final String WATER = "Water", CLOSED = "Closed", OPENING = "Opening", FLEET = "Fleet";

    private final FluidTank tank = new FluidTank(CAPACITY, fluid -> fluid.is(FluidTags.WATER)) {
        @Override
        protected void onContentsChanged() {
            BubbleCoreEntity.this.setChanged();
        }
    };
    /** What clients know about the water. */
    private int told;
    /** How far it has closed or still has to open, in ticks. At most one of them is not 0. */
    private int closing, opening;
    /** Only for clients: lets one hear that it runs. */
    public static Consumer<BubbleCoreEntity> hum = core -> {
    };
    private static final Set<BubbleCoreEntity> FOLDING = new HashSet<>();
    /** All that goes in there, while it opens or closes. */
    private List<UUID> fleet = List.of();
    @Nullable
    private Bubbles.Bubble bubble;
    private float spin, spinO;

    private final RedstoneInput input = new RedstoneInput(() -> this.level == null ? 0 : this.level.getBestNeighborSignal(this.worldPosition));

    public BubbleCoreEntity(BlockPos pos, BlockState state) {
        super(Content.BUBBLE_CORE_ENTITY.get(), pos, state);
    }

    public FluidTank tank() {
        return this.tank;
    }

    public boolean isRunning() {
        return this.getBlockState().getValue(BubbleCore.RUNNING);
    }

    public boolean isClosing() {
        return this.closing > 0;
    }

    /** On clients: all that close or open. */
    public static List<BubbleCoreEntity> folding(Level level) {
        FOLDING.removeIf(core -> core.isRemoved() || core.closing == 0 && core.opening == 0);
        return FOLDING.stream().filter(core -> core.level == level).toList();
    }

    /** What its bubble has around it, or is going to have. */
    @Nullable
    public AABB room() {
        AABB ship = this.bubble != null || this.level == null ? null : Aboard.bounds(this.level, this.worldPosition);
        return this.bubble != null ? this.bubble.box() : ship == null ? null : Bubbles.around(ship);
    }

    @Override
    public void setLevel(Level level) {
        super.setLevel(level);
        this.enlist();
    }

    private void enlist() {
        if (this.level != null && this.level.isClientSide && (this.closing > 0 || this.opening > 0)) FOLDING.add(this);
    }

    /** It only matters whether there is any signal at all. */
    @Override
    public List<Tunable> tunables() {
        return List.of(Dial.signal("bubble_core_signal", this.input));
    }

    @Nullable
    public Bubbles.Bubble bubble() {
        return this.bubble;
    }

    public List<UUID> fleet() {
        return this.fleet;
    }

    // Every tick

    @Override
    public void tick() {
        if (this.level == null) return;
        if (this.level instanceof ServerLevel server) this.work(server);
        else this.watch(this.level);
        AABB ship = this.isRunning() ? Aboard.bounds(this.level, this.worldPosition) : null;
        this.setBubble(ship == null ? null : Bubbles.around(ship));
    }

    private void setBubble(@Nullable AABB box) {
        if (box == null ? this.bubble == null : this.bubble != null && this.bubble.box().equals(box)) return;
        if (this.bubble != null) this.bubble.end();
        this.bubble = box == null ? null : Bubbles.begin(this.level, this.worldPosition, box);
    }

    private void work(ServerLevel level) {
        if (this.opening > 0) this.opening--;
        boolean ready = !this.captive.isEmpty() && (this.input.get() > 0 || this.closing > 0) && Aboard.bounds(level, this.worldPosition) != null;
        boolean running = ready && this.tank.getFluidAmount() >= (this.isRunning() ? THIRST : ENOUGH);
        if (running != this.isRunning()) {
            level.setBlockAndUpdate(this.worldPosition, this.getBlockState().setValue(BubbleCore.RUNNING, running));
            Vec3 at = SubLevels.outside(level, this.worldPosition, Vec3.atCenterOf(this.worldPosition));
            level.playSound(null, at.x, at.y, at.z, (running ? Content.CORE_START : Content.CORE_STOP).get(), SoundSource.BLOCKS, 2, 1);
            if (!running && this.closing > 0) {
                this.closing = 0;
                this.sync();
            }
        }
        if (running) {
            this.tank.drain(THIRST, IFluidHandler.FluidAction.EXECUTE);
            if (this.bubble != null) Aboard.lift(level, this.worldPosition, this.bubble.box());
        }
        if (Math.abs(this.told - this.tank.getFluidAmount()) >= ENOUGH || (this.told > 0) != (this.tank.getFluidAmount() > 0)) this.sync();
        if (this.closing > 0 && ++this.closing > CLOSING) {
            this.closing = 0;
            Stowage.pack(level, this);
        }
    }

    /** Closes the bubble with all that is in it. Returns whether it can. */
    boolean close(ServerLevel level) {
        if (this.closing > 0 || this.opening > 0 || !this.isRunning()) return false;
        this.fleet = Stowage.fleet(level, this.worldPosition);
        if (this.fleet.isEmpty()) return false;
        this.closing = 1;
        this.sync();
        return true;
    }

    /** From now on it is small, and grows as soon as it is there again. */
    public void fold() {
        this.closing = 0;
        this.opening = CLOSING;
    }

    // Looks

    private void watch(Level level) {
        if (this.closing > 0 && this.closing < CLOSING) this.closing++;
        if (this.opening > 0) this.opening--;
        this.spinO = this.spin;
        this.spin += this.isRunning() ? 1 : 0;
        RandomSource random = level.random;
        BlockPos pos = this.worldPosition;
        if (random.nextInt(this.isRunning() ? 2 : 6) == 0) {
            Direction side = Direction.from2DDataValue(random.nextInt(4));
            boolean below = random.nextBoolean();
            double along = random.nextDouble() - 0.5;
            double x = below ? random.nextDouble() - 0.5 : side.getStepX() * 0.53 + side.getStepZ() * along, z = below ? random.nextDouble() - 0.5 : side.getStepZ() * 0.53 + side.getStepX() * along;
            level.addParticle(ParticleTypes.FALLING_WATER, pos.getX() + 0.5 + x, pos.getY() + (below ? -0.04 : random.nextDouble() * 0.8), pos.getZ() + 0.5 + z, 0, 0, 0);
        }
        if (!this.isRunning()) return;
        if (random.nextInt(3) == 0) level.addParticle(Content.BUBBLE.get(), pos.getX() + random.nextDouble(), pos.getY() + 1.05, pos.getZ() + random.nextDouble(), 0, 0.04, 0);
        hum.accept(this);
    }

    /** From 0 to 1. */
    public float level() {
        return this.tank.getFluidAmount() / (float) CAPACITY;
    }

    public float spin(float partialTick) {
        return Mth.lerp(partialTick, this.spinO, this.spin);
    }

    /** How large the bubble and all in it are, from 0 to 1. */
    public float size(float partialTick) {
        if (this.closing == 0 && this.opening == 0) return 1;
        float open = this.closing > 0 ? 1 - Math.min(this.closing + partialTick, CLOSING) / CLOSING : 1 - Math.max(this.opening - partialTick, 0) / CLOSING;
        return Math.max(open * open * (3 - 2 * open), 0.02F);
    }

    // Saving

    @Override
    public void setRemoved() {
        super.setRemoved();
        this.setBubble(null);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        this.setBubble(null);
    }

    @Override
    protected void sync() {
        this.told = this.tank.getFluidAmount();
        super.sync();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(WATER, this.tank.writeToNBT(registries, new CompoundTag()));
        if (this.closing > 0) tag.putInt(CLOSED, this.closing);
        if (this.opening > 0) tag.putInt(OPENING, this.opening);
        if (this.closing > 0 || this.opening > 0) {
            ListTag all = new ListTag();
            for (UUID one : this.fleet) all.add(NbtUtils.createUUID(one));
            tag.put(FLEET, all);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.tank.readFromNBT(registries, tag.getCompound(WATER));
        this.closing = tag.getInt(CLOSED);
        this.opening = tag.getInt(OPENING);
        List<UUID> all = new ArrayList<>();
        for (Tag one : tag.getList(FLEET, Tag.TAG_INT_ARRAY)) all.add(NbtUtils.loadUUID(one));
        this.fleet = List.copyOf(all);
        this.enlist();
    }
}
