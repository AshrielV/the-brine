package io.github.ashrielv.thebrine.compat.tether;

import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.api.contraption.BlockMovementChecks;
import com.simibubi.create.content.contraptions.AssemblyException;
import com.simibubi.create.content.contraptions.glue.SuperGlueEntity;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.api.physics.constraint.ConstraintJointAxis;
import dev.ryanhcode.sable.api.physics.constraint.GenericConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.GenericConstraintHandle;
import dev.ryanhcode.sable.api.physics.mass.MassData;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import io.github.ashrielv.thebrine.hood.BlazeHood;
import io.github.ashrielv.thebrine.hood.CagedPipe;
import io.github.ashrielv.thebrine.pet.BlazePylon;
import io.github.ashrielv.thebrine.prism.BlazePrism;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import io.github.ashrielv.thebrine.hood.BlazeCombinerator;
import io.github.ashrielv.thebrine.Content;

/** What a tether holds: a sub-level that it has made out of the block above it, and the joint between the two. That turns around the middle of that block. */
final class Rig {
    private static final String SHIP = "Ship", FIRST = "First";
    /** How many blocks may be glued together to come along, and for how many ticks it waits for a sub-level that is not loaded yet. */
    private static final int MOST = 1024, PATIENCE = 100;
    /** If the world is loaded as far as this, the sub-level would be as well. */
    private static final int NEAR = 32;

    @Nullable
    private UUID ship;
    /** Where the block is now that has been right above the tether, or next to it if that hangs on a wall. */
    private BlockPos first = BlockPos.ZERO;
    private int missing;
    /** Whether one of them is about to take something right now. */
    private static boolean taking;
    @Nullable
    private GenericConstraintHandle joint;
    @Nullable
    private ServerSubLevel jointHome, jointShip;
    private Quaterniond jointTurn = new Quaterniond();

    boolean holds() {
        return this.ship != null;
    }

    @Nullable
    UUID ship() {
        return this.ship;
    }

    BlockPos first() {
        return this.first;
    }

    /** The one that it holds, or null if there is none, or if that is not loaded. */
    @Nullable
    ServerSubLevel ship(ServerLevel level) {
        ServerSubLevelContainer container = this.ship == null ? null : SubLevelContainer.getContainer(level);
        return container != null && container.getSubLevel(this.ship) instanceof ServerSubLevel ship && !ship.isRemoved() ? ship : null;
    }

    /** The one that the tether itself is on. */
    @Nullable
    static ServerSubLevel home(ServerLevel level, BlockPos tether) {
        return Sable.HELPER.getContaining(level, tether) instanceof ServerSubLevel home && !home.isRemoved() ? home : null;
    }

    static Quaterniond turned(@Nullable ServerSubLevel ship) {
        return ship == null ? new Quaterniond() : new Quaterniond(ship.logicalPose().orientation());
    }

    // Taking it, and letting go of it

    /** Every tick. Returns whether it is still there. */
    boolean check(ServerLevel level, BlockPos tether) {
        ServerSubLevel ship = this.ship(level);
        if (ship == null) {
            if (++this.missing > PATIENCE && !this.isAway(level, tether)) this.forget();
            return false;
        }
        this.missing = 0;
        if (!level.getBlockState(this.first).isAir()) return true;
        this.forget();
        return false;
    }

    /** Whether it may still be somewhere that is not loaded. */
    private boolean isAway(ServerLevel level, BlockPos tether) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (this.ship == null || container == null || container.getHoldingChunkMap().getHoldingSubLevel(this.ship) != null) return true;
        BlockPos there = BlockPos.containing(outside(home(level, tether), Vec3.atCenterOf(tether)));
        for (int x = -NEAR; x <= NEAR; x += NEAR) for (int z = -NEAR; z <= NEAR; z += NEAR) if (!level.isPositionEntityTicking(there.offset(x, 0, z))) return true;
        return false;
    }

    /** Whether there is a block on the tether that it could hold. */
    static boolean hasLoad(Level level, BlockPos tether) {
        BlockPos above = BlazeTether.above(level, tether);
        BlockState state = level.getBlockState(above);
        return !state.isAir() && !state.canBeReplaced() && (state.getFluidState().isEmpty() || !state.getCollisionShape(level, above).isEmpty()) && state.getDestroySpeed(level, above) >= 0;
    }

    /** Makes a sub-level out of what is above the tether. Returns whether there is something. */
    boolean take(ServerLevel level, BlockPos tether) throws AssemblyException {
        if (!hasLoad(level, tether)) return false;
        BlockPos above = BlazeTether.above(level, tether);
        Bearing.Taken taken = null;
        taking = true;
        try {
            if (Bearing.works()) taken = Bearing.take(level, tether, above);
            if (!Bearing.works()) taken = takeAlone(level, tether, above);
        } finally {
            taking = false;
        }
        if (taken == null || taken.ship().isRemoved()) return false;
        this.ship = taken.ship().getUniqueId();
        this.first = above.offset(taken.step());
        this.missing = 0;
        return true;
    }

    @Nullable
    private static Bearing.Taken takeAlone(ServerLevel level, BlockPos tether, BlockPos above) throws AssemblyException {
        Set<BlockPos> blocks = gather(level, above, tether);
        if (blocks.size() > MOST) throw new AssemblyException("structureTooLarge", MOST);
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(level, above, blocks, BoundingBox3i.from(blocks));
        if (ship == null || ship.isRemoved()) return null;
        BlockPos first = ship.getPlot().getCenterBlock();
        moveGlue(level, blocks, above, first);
        AllSoundEvents.CONTRAPTION_ASSEMBLE.playOnServer(level, tether);
        return new Bearing.Taken(ship, first.subtract(above));
    }

    /** Puts it back to where it has been, no matter how it is turned right now. Whatever else is there by now breaks. */
    void giveBack(ServerLevel level, BlockPos tether) throws AssemblyException {
        ServerSubLevel ship = this.ship(level);
        if (ship == null) return;
        BlockPos first = this.first, above = BlazeTether.above(level, tether);
        List<BlockPos> blocks = blocks(level, ship), goals = blocks.stream().map(block -> block.subtract(first).offset(above)).toList();
        for (BlockPos goal : goals) {
            if (level.isOutsideBuildHeight(goal) || goal.equals(tether) || level.getBlockState(goal).getDestroySpeed(level, goal) < 0) throw new AssemblyException(Component.translatable("the_brine.tether.no_room"));
        }
        for (BlockPos goal : goals) if (!level.getBlockState(goal).canBeReplaced()) level.destroyBlock(goal, true);
        this.forget();
        if (blocks.isEmpty()) return;
        if (!Bearing.works() || !Bearing.giveBack(level, ship, first, above)) {
            SubLevelAssemblyHelper.AssemblyTransform back = new SubLevelAssemblyHelper.AssemblyTransform(first, above, 0, Rotation.NONE, level);
            SubLevelAssemblyHelper.moveOtherStuff(level, back, blocks, BoundingBox3i.from(blocks));
            SubLevelAssemblyHelper.moveBlocks(level, back, blocks);
            moveGlue(level, blocks, first, above);
            AllSoundEvents.CONTRAPTION_DISASSEMBLE.playOnServer(level, tether);
        }
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container != null && !ship.isRemoved() && container.getSubLevel(ship.getUniqueId()) == ship) container.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
    }

    /** The block itself, and all that would fall off otherwise or is glued to it, like on a bearing of Create. */
    private static Set<BlockPos> gather(ServerLevel level, BlockPos start, BlockPos tether) {
        Set<BlockPos> found = new LinkedHashSet<>(List.of(start));
        Deque<BlockPos> open = new ArrayDeque<>(found);
        Set<SuperGlueEntity> glued = new HashSet<>();
        while (!open.isEmpty() && found.size() <= MOST) {
            BlockPos pos = open.poll();
            BlockState state = level.getBlockState(pos);
            for (Direction side : Direction.values()) {
                BlockPos near = pos.relative(side);
                BlockState there = level.getBlockState(near);
                if (near.equals(tether) || there.isAir() || there.getDestroySpeed(level, near) < 0 || found.contains(near)) continue;
                boolean sticks = BlockMovementChecks.isBlockAttachedTowards(there, level, near, side.getOpposite());
                sticks |= SuperGlueEntity.isGlued(level, pos, side, glued) || (state.isStickyBlock() || there.isStickyBlock()) && state.canStickTo(there) && there.canStickTo(state) && BlockMovementChecks.isMovementNecessary(there, level, near);
                if (!sticks) continue;
                found.add(near);
                open.add(near);
            }
        }
        return found;
    }

    /** On a tether, a prism goes with its pylon, and the other way around. The same goes for hoods and caged pipes. */
    static boolean isTogether(BlockGetter level, BlockPos pos, BlockState state, BlockPos near) {
        if (!taking) return false;
        BlockState there = level.getBlockState(near);
        return belongs(level, pos, state, near, there) || belongs(level, near, there, pos, state);
    }

    private static boolean belongs(BlockGetter level, BlockPos pos, BlockState state, BlockPos near, BlockState there) {
        if (state.getBlock() instanceof BlazePylon) return near.equals(BlazePrism.on(level, pos, state)) || near.equals(BlazeHood.on(level, pos, state));
        // Pipes come along with all that they lead to up there.
        if (state.getBlock() instanceof CagedPipe) for (Direction side : Direction.values()) if (pos.relative(side).equals(near)) return CagedPipe.leads(state, there, side);
        if (state.getBlock() instanceof BlazeCombinerator) {
            BlockPos end = pos.relative(BlazeCombinerator.top(state));
            return end.equals(near) && CagedPipe.leads(there, state, BlazeCombinerator.top(state).getOpposite());
        }
        // The same goes for whatever it points into.
        if (state.getBlock() instanceof BlazePrism && state.getValue(BlazePrism.PART) == BlazePrism.Part.BURNER && there.getBlock() instanceof BlazeCombinerator && pos.relative(state.getValue(BlazePrism.FACING)).equals(near)) return BlazeCombinerator.isInput(there, state.getValue(BlazePrism.FACING));
        return state.getBlock() instanceof BlazePrism && there.getBlock() instanceof BlazePrism && BlazePrism.other(pos, state).equals(near);
    }

    /** The tether is gone. Whatever it has held falls, or floats, on its own. */
    void setFree(ServerLevel level) {
        ServerSubLevel ship = this.ship(level);
        this.forget();
        ServerSubLevelContainer container = ship == null ? null : SubLevelContainer.getContainer(level);
        if (container != null) container.physicsSystem().getPipeline().wakeUp(ship);
    }

    /**
     * Sable leaves the glue behind that has been between these blocks, and without that they would not stick together the next time.
     *
     * @param blocks where they have been, as they are already gone from there
     */
    private static void moveGlue(ServerLevel level, Collection<BlockPos> blocks, BlockPos from, BlockPos to) {
        BlockPos first = blocks.iterator().next();
        AABB box = new AABB(first);
        for (BlockPos block : blocks) box = box.minmax(new AABB(block));
        Vec3 step = Vec3.atLowerCornerOf(to.subtract(from));
        for (SuperGlueEntity glue : List.copyOf(level.getEntitiesOfClass(SuperGlueEntity.class, box))) {
            if (glue.isRemoved() || blocks.stream().noneMatch(glue::contains)) continue;
            AABB old = glue.getBoundingBox(), fresh = old.intersect(box).move(step);
            // It may hold on to something else as well, like to the tether itself.
            if (BlockPos.betweenClosedStream(old.deflate(0.1)).allMatch(pos -> level.getBlockState(pos).isAir())) glue.discard();
            if (fresh.getSize() > 1.01 && level.getEntitiesOfClass(SuperGlueEntity.class, fresh).stream().noneMatch(one -> one.getBoundingBox().inflate(0.01).contains(fresh.getMinPosition()) && one.getBoundingBox().inflate(0.01).contains(fresh.getMaxPosition()))) level.addFreshEntity(new SuperGlueEntity(level, fresh));
        }
    }

    void forget() {
        this.letGo();
        this.ship = null;
        this.missing = 0;
    }

    /** All of its blocks. */
    static List<BlockPos> blocks(ServerLevel level, ServerSubLevel ship) {
        List<BlockPos> found = new ArrayList<>();
        BoundingBox3ic box = ship.getPlot().getBoundingBox();
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) if (!level.getBlockState(pos).isAir()) found.add(pos.immutable());
        return found;
    }

    /** Those of its blocks that something could run into. Those with others all around them do not matter. */
    static List<BlockPos> hull(ServerLevel level, ServerSubLevel ship) {
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos pos : blocks(level, ship)) {
            if (level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) continue;
            boolean open = false;
            for (Direction side : Direction.values()) open |= !level.getBlockState(pos.relative(side)).isCollisionShapeFullBlock(level, pos.relative(side));
            if (open) found.add(pos);
        }
        return found;
    }

    // Holding it

    private static Vector3d center(BlockPos pos) {
        return new Vector3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
    }

    static Vec3 outside(@Nullable ServerSubLevel ship, Vec3 at) {
        return ship == null ? at : ship.logicalPose().transformPosition(at);
    }

    /**
     * Every tick.
     *
     * @param turn how it should be turned, as the blocks around the tether see it
     */
    void hold(ServerLevel level, BlockPos tether, Quaterniond turn) {
        ServerSubLevel ship = this.ship(level), home = home(level, tether);
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (ship == null || container == null) {
            this.letGo();
            return;
        }
        PhysicsPipeline pipeline = container.physicsSystem().getPipeline();
        Vector3d base = center(BlazeTether.above(level, tether));
        if (this.joint == null || !this.joint.isValid() || this.jointHome != home || this.jointShip != ship) {
            this.letGo();
            this.joint = pipeline.addConstraint(home, ship, new GenericConstraintConfiguration(base, new Vector3d(this.first.getX() + 0.5, this.first.getY() + 0.5, this.first.getZ() + 0.5), new Quaterniond(turn), new Quaterniond(), EnumSet.allOf(ConstraintJointAxis.class)));
            if (this.joint == null) return;
            this.joint.setContactsEnabled(true);
            this.jointHome = home;
            this.jointShip = ship;
        } else if (turn.equals(this.jointTurn, 1.0E-7)) return;
        else this.joint.setFrame1(base, new Quaterniond(turn));
        this.jointTurn = new Quaterniond(turn);
        pipeline.wakeUp(ship);
        if (home != null) pipeline.wakeUp(home);
    }

    /** How far it is away from how it should be turned, in radians. */
    double off(ServerLevel level, BlockPos tether, Quaterniond turn) {
        ServerSubLevel ship = this.ship(level);
        if (ship == null) return 0;
        Quaterniond now = turned(home(level, tether)).conjugate().mul(turned(ship));
        return 2 * Math.acos(Math.clamp(Math.abs(now.dot(turn)), 0, 1));
    }

    void letGo() {
        if (this.joint != null && this.joint.isValid()) this.joint.remove();
        this.joint = null;
        this.jointHome = this.jointShip = null;
    }

    /** What this weighs, in kpg. */
    static double mass(SubLevel one) {
        MassData mass = one instanceof ServerSubLevel ship ? ship.getMassTracker() : null;
        return mass == null || mass.isInvalid() ? 0 : mass.getMass();
    }

    /** Whether this block is on the one that it holds. */
    boolean isOn(ServerLevel level, BlockPos pos) {
        SubLevel there = this.ship == null ? null : Sable.HELPER.getContaining(level, pos);
        return there != null && there.getUniqueId().equals(this.ship);
    }

    void save(CompoundTag tag) {
        if (this.ship == null) return;
        tag.putUUID(SHIP, this.ship);
        tag.put(FIRST, NbtUtils.writeBlockPos(this.first));
    }

    void load(CompoundTag tag) {
        UUID before = this.ship;
        this.ship = tag.hasUUID(SHIP) ? tag.getUUID(SHIP) : null;
        this.first = NbtUtils.readBlockPos(tag, FIRST).orElse(BlockPos.ZERO);
        if (this.ship == null || !this.ship.equals(before)) this.missing = 0;
    }
}
