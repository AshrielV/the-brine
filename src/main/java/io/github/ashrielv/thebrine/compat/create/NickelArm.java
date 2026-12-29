package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.AllBlockEntityTypes;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity.SelectionMode;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import io.github.ashrielv.thebrine.metal.Couriers;
import io.github.ashrielv.thebrine.mixin.compat.ArmPointInvoker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** A nickel blaze that does the work of a mechanical arm with three of its rods. It has the same inputs and outputs, and chooses between them in the same way. */
public final class NickelArm extends Couriers {
    /** How far it reaches if it is fueled. Otherwise it is as far as a mechanical arm can. */
    public static final int FAR = 15;
    private static final String POINTS = "InteractionPoints", LOADS = "Loads";
    /** Ticks between two looks around if there was nothing to do, and until a rod without work goes home. */
    private static final int PAUSE = 4, BORED = 8;

    /** What one of the rods is up to. */
    private static final class Errand {
        /** Where it goes, or null if it does not know that yet. */
        @Nullable
        ArmInteractionPoint point;
        boolean fetching;
        int slot, bored;
        /** What it is going to get, and where that is supposed to end up. */
        ItemStack plan = ItemStack.EMPTY;
        @Nullable
        ArmInteractionPoint goal;

        void forget() {
            this.point = this.goal = null;
            this.fetching = false;
            this.plan = ItemStack.EMPTY;
        }
    }

    private final WorkingPylon pylon;
    private final Errand[] errands = new Errand[RODS];
    private ListTag points = new ListTag();
    /** All of them, or null if nobody has looked them up yet, and those within reach. */
    @Nullable
    private List<ArmInteractionPoint> inputs, outputs;
    private List<ArmInteractionPoint> nearInputs = List.of(), nearOutputs = List.of();
    private int reach, lastInput = -1, lastOutput = -1, pause;
    /** Whom the points of Create think they deal with. It is not in the world. */
    @Nullable
    private ArmBlockEntity arm;

    NickelArm(WorkingPylon pylon) {
        this.pylon = pylon;
        for (int i = 0; i < RODS; i++) this.errands[i] = new Errand();
    }

    /** How far the arms of Create reach. */
    public static int near() {
        return ArmBlockEntity.getRange();
    }

    void setPoints(ListTag points) {
        this.points = points;
        this.inputs = this.outputs = null;
        this.lastInput = this.lastOutput = -1;
        for (Errand errand : this.errands) errand.forget();
        this.pylon.setChanged();
    }

    void transform(StructureTransform transform) {
        for (Tag tag : this.points) if (tag instanceof CompoundTag point) ArmInteractionPoint.transformPos(point, transform);
        this.inputs = this.outputs = null;
        this.pylon.notifyUpdate();
    }

    /** All that it has been told about, also on clients. */
    List<ArmInteractionPoint> points(Level level) {
        List<ArmInteractionPoint> all = new ArrayList<>();
        for (Tag tag : this.points) {
            ArmInteractionPoint point = tag instanceof CompoundTag compound ? ArmInteractionPoint.deserialize(compound, level, this.pylon.getBlockPos()) : null;
            if (point != null) all.add(point);
        }
        return all;
    }

    private boolean lookUp(ServerLevel level, boolean fueled) {
        BlockPos pos = this.pylon.getBlockPos();
        if (this.inputs == null || this.outputs == null) {
            if (!level.isAreaLoaded(pos, FAR + 1)) return false;
            this.inputs = new ArrayList<>();
            this.outputs = new ArrayList<>();
            for (ArmInteractionPoint point : this.points(level)) (point.getMode() == ArmInteractionPoint.Mode.TAKE ? this.inputs : this.outputs).add(point);
            this.reach = -1;
        }
        int reach = fueled ? Math.max(FAR, near()) : near();
        if (reach != this.reach) {
            this.reach = reach;
            this.nearInputs = this.inputs.stream().filter(point -> point.getPos().closerThan(pos, reach)).toList();
            this.nearOutputs = this.outputs.stream().filter(point -> point.getPos().closerThan(pos, reach)).toList();
            this.lastInput = this.lastOutput = -1;
        }
        if (this.arm == null || this.arm.getLevel() != level) this.arm = standIn(level, pos);
        return true;
    }

    /** Somebody for the points of Create to deal with, who is not in the world. */
    static ArmBlockEntity standIn(ServerLevel level, BlockPos pos) {
        ArmBlockEntity arm = new ArmBlockEntity(AllBlockEntityTypes.MECHANICAL_ARM.get(), pos, AllBlocks.MECHANICAL_ARM.getDefaultState());
        arm.setLevel(level);
        return arm;
    }

    // Working

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        if (!this.lookUp(level, fueled)) return false;
        if (this.pause > 0) this.pause--;
        boolean busy = false;
        for (int i = 0; i < RODS; i++) {
            Rod rod = this.rod(i);
            Errand errand = this.errands[i];
            rod.tick();
            if (errand.point != null) {
                if (errand.fetching) errand.point.keepAlive();
                if (rod.hasArrived()) {
                    if (errand.fetching) this.collect(level, rod, errand);
                    else this.deposit(rod, errand);
                }
            }
            if (errand.point == null && this.pause == 0 && !(rod.load().isEmpty() ? this.fetch(rod, errand) : this.deliver(rod, errand)) && this.isLast(i)) this.pause = PAUSE;
            if (errand.point != null) errand.bored = 0;
            else if (++errand.bored >= BORED && !rod.isGoingHome()) this.send(rod, HOME);
            busy |= !rod.isHome() || errand.point != null;
        }
        return busy;
    }

    /** Whether none of those after it has anything to look for. */
    private boolean isLast(int rod) {
        for (int i = rod + 1; i < RODS; i++) if (this.errands[i].point == null) return false;
        return true;
    }

    private void send(Rod rod, Vec3 to) {
        rod.send(to);
        this.spread();
    }

    private void send(Rod rod, ArmInteractionPoint point) {
        this.send(rod, ((ArmPointInvoker) point).theBrine$position().subtract(Vec3.atLowerCornerOf(((ArmPointInvoker) point).theBrine$side().getNormal()).scale(0.5)).subtract(Vec3.atLowerCornerOf(this.pylon.getBlockPos())));
    }

    /** Goes through the inputs like the arm of Create, but leaves out what another rod is about to get. */
    private boolean fetch(Rod rod, Errand errand) {
        List<ArmInteractionPoint> inputs = this.nearInputs;
        SelectionMode mode = this.pylon.setting(SelectionMode.class);
        int start = mode == SelectionMode.PREFER_FIRST ? 0 : this.lastInput + 1, end = mode == SelectionMode.FORCED_ROUND_ROBIN ? Math.min(this.lastInput + 2, inputs.size()) : inputs.size();
        boolean found = false;
        for (int i = start; i < end && !found; i++) {
            ArmInteractionPoint input = inputs.get(i);
            if (!input.isValid()) continue;
            int slots = input.getSlotCount(this.arm);
            for (int slot = 0; slot < slots && !found; slot++) {
                if (this.isTaken(input, slot)) continue;
                ItemStack stack = input.extract(this.arm, slot, true);
                int amount = this.wanted(stack, errand);
                if (amount == 0) continue;
                errand.point = input;
                errand.fetching = true;
                errand.slot = slot;
                errand.plan = stack.copyWithCount(amount);
                this.lastInput = i;
                this.send(rod, input);
                found = true;
            }
        }
        if (!found && mode == SelectionMode.ROUND_ROBIN) this.lastInput = -1;
        if (this.lastInput == inputs.size() - 1) this.lastInput = -1;
        return found;
    }

    private boolean isTaken(ArmInteractionPoint input, int slot) {
        for (Errand other : this.errands) if (other.fetching && other.point == input && other.slot == slot) return true;
        return false;
    }

    /** How many of these the outputs have room for, apart from what is already on its way there. Remembers the first one that takes any. */
    private int wanted(ItemStack stack, Errand errand) {
        errand.goal = null;
        int left = stack.getCount();
        for (ArmInteractionPoint output : this.nearOutputs) {
            if (left <= 0) break;
            if (!output.isValid()) continue;
            int room = this.room(output, stack.copyWithCount(left), errand);
            if (room > 0 && errand.goal == null) errand.goal = output;
            left -= room;
        }
        return stack.getCount() - left;
    }

    private int room(ArmInteractionPoint output, ItemStack stack, Errand asking) {
        int coming = 0;
        for (int i = 0; i < RODS; i++) {
            Errand other = this.errands[i];
            if (other == asking) continue;
            ItemStack theirs = other.fetching ? other.plan : this.rod(i).load();
            if ((other.fetching || other.point == null ? other.goal : other.point) == output && ItemStack.isSameItemSameComponents(theirs, stack)) coming += theirs.getCount();
        }
        ItemStack all = stack.copyWithCount(stack.getCount() + coming), remainder = output.insert(this.arm, all, true);
        int taken = ItemStack.isSameItem(remainder, stack) ? stack.getCount() + coming - remainder.getCount() : stack.getCount() + coming;
        return Math.max(0, taken - coming);
    }

    private void collect(ServerLevel level, Rod rod, Errand errand) {
        ArmInteractionPoint input = errand.point;
        int first = errand.slot;
        errand.point = null;
        errand.fetching = false;
        errand.plan = ItemStack.EMPTY;
        if (!input.isValid()) return;
        int slots = input.getSlotCount(this.arm);
        for (int i = -1; i < slots; i++) {
            int slot = i < 0 ? first : i;
            if (i == first || slot >= slots || i >= 0 && this.isTaken(input, slot)) continue;
            int amount = this.wanted(input.extract(this.arm, slot, true), errand);
            if (amount == 0) continue;
            rod.setLoad(input.extract(this.arm, slot, amount, false));
            if (rod.load().isEmpty()) continue;
            Vec3 at = Vec3.atCenterOf(input.getPos());
            level.playSound(null, at.x, at.y, at.z, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.125F, 0.5F + level.random.nextFloat() * 0.25F);
            this.pylon.setChanged();
            this.spread();
            return;
        }
        errand.goal = null;
    }

    /** The same for the outputs. */
    private boolean deliver(Rod rod, Errand errand) {
        List<ArmInteractionPoint> outputs = this.nearOutputs;
        SelectionMode mode = this.pylon.setting(SelectionMode.class);
        int start = mode == SelectionMode.PREFER_FIRST ? 0 : this.lastOutput + 1, end = mode == SelectionMode.FORCED_ROUND_ROBIN ? Math.min(this.lastOutput + 2, outputs.size()) : outputs.size();
        boolean found = false;
        for (int i = start; i < end && !found; i++) {
            ArmInteractionPoint output = outputs.get(i);
            if (!output.isValid() || this.room(output, rod.load(), errand) == 0) continue;
            errand.point = output;
            errand.goal = null;
            this.lastOutput = i;
            this.send(rod, output);
            found = true;
        }
        if (!found && mode == SelectionMode.ROUND_ROBIN) this.lastOutput = -1;
        if (this.lastOutput == outputs.size() - 1) this.lastOutput = -1;
        return found;
    }

    private void deposit(Rod rod, Errand errand) {
        ArmInteractionPoint output = errand.point;
        errand.point = null;
        if (!output.isValid()) return;
        rod.setLoad(output.insert(this.arm, rod.load().copy(), false));
        this.pylon.setChanged();
        this.spread();
    }

    /** They come home and put down what they have on top of the pylon, unless there is something in the way. */
    @Override
    public boolean pause(ServerLevel level, boolean free) {
        boolean busy = false;
        for (int i = 0; i < RODS; i++) {
            Rod rod = this.rod(i);
            this.errands[i].forget();
            rod.tick();
            if (!rod.isGoingHome()) this.send(rod, HOME);
            if (free && rod.isHome() && !rod.load().isEmpty()) this.putDown(level, rod);
            busy |= !rod.isHome();
        }
        return busy;
    }

    @Override
    public Vec3 home() {
        return this.pylon.pylon().mount().place(HOME);
    }

    private void putDown(ServerLevel level, Rod rod) {
        Vec3 at = Vec3.atLowerCornerOf(this.pylon.getBlockPos()).add(this.pylon.pylon().mount().place(ON_TOP)).subtract(0, 0.125, 0);
        ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, rod.load(), 0, 0, 0);
        item.setDefaultPickUpDelay();
        level.addFreshEntity(item);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.125F, 0.4F + level.random.nextFloat() * 0.2F);
        rod.setLoad(ItemStack.EMPTY);
        this.pylon.setChanged();
        this.spread();
    }

    @Override
    public void forgetLoads() {
        for (int i = 0; i < RODS; i++) this.rod(i).setLoad(ItemStack.EMPTY);
    }

    @Override
    public void end(ServerLevel level) {
        for (int i = 0; i < RODS; i++) if (!this.rod(i).load().isEmpty()) Block.popResource(level, this.pylon.getBlockPos(), this.rod(i).load());
        this.forgetLoads();
        // So that the points forget about it.
        if (this.arm != null) this.arm.setRemoved();
        this.arm = null;
    }

    // Saving

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put(POINTS, this.points);
        ListTag loads = new ListTag();
        for (int i = 0; i < RODS; i++) if (!this.rod(i).load().isEmpty()) loads.add(this.rod(i).load().save(registries));
        tag.put(LOADS, loads);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag points = tag.getList(POINTS, Tag.TAG_COMPOUND);
        if (!points.equals(this.points)) {
            this.points = points;
            this.inputs = this.outputs = null;
        }
        Level level = this.pylon.getLevel();
        // Clients see what the rods hold in another way.
        if (level != null && level.isClientSide) return;
        ListTag loads = tag.getList(LOADS, Tag.TAG_COMPOUND);
        for (int i = 0; i < RODS; i++) this.rod(i).setLoad(i < loads.size() ? ItemStack.parseOptional(registries, loads.getCompound(i)) : ItemStack.EMPTY);
    }
}
