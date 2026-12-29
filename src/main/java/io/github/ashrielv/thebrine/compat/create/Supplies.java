package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.AllBlocks;
import io.github.ashrielv.thebrine.compat.SubLevels;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.ItemUseType;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.StackRequirement;
import io.github.ashrielv.thebrine.pet.BlazePylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** The containers right next to a pylon with an invar blaze, which are all that it builds with. */
final class Supplies {
    private record Chest(BlockPos pos, IItemHandler items) {
    }

    private record Tank(BlockPos pos, IFluidHandler fluids) {
    }

    /** So many of what is in this slot. */
    private record Pick(Chest chest, int slot, int count, boolean wears) {
    }

    /** All that is needed for a block, and where the first of it is. Nothing is gone until somebody fetches it, which has to be in the same tick. */
    record Order(BlockPos from, List<Pick> picks) {
        void fetch() {
            for (Pick pick : this.picks) {
                IItemHandler items = pick.chest.items;
                ItemStack stack = items.extractItem(pick.slot, pick.count, false);
                if (!pick.wears) continue;
                stack.setDamageValue(stack.getDamageValue() + 1);
                if (stack.getDamageValue() >= stack.getMaxDamage()) continue;
                stack = items.insertItem(pick.slot, stack, false);
                if (!stack.isEmpty()) ItemHandlerHelper.insertItemStacked(items, stack, false);
            }
        }
    }

    private final List<Chest> chests = new ArrayList<>();
    private final List<Tank> tanks = new ArrayList<>();
    /** What lies around on the ground. */
    private final List<Chest> loose = new ArrayList<>();
    private BlockPos home = BlockPos.ZERO;
    /** A crate that has everything. */
    @Nullable
    private BlockPos crate;

    /** Has to be asked in every tick in which there is something to do, as somebody may have taken them away. */
    void look(ServerLevel level, BlockPos home) {
        this.home = home;
        this.chests.clear();
        this.tanks.clear();
        this.loose.clear();
        this.crate = null;
        for (Direction side : Direction.values()) {
            BlockPos pos = home.relative(side);
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || state.getBlock() instanceof BlazePylon) continue;
            if (AllBlocks.CREATIVE_CRATE.has(state)) this.crate = pos;
            IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, side.getOpposite());
            if (items != null) this.chests.add(new Chest(pos, items));
            IFluidHandler fluids = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side.getOpposite());
            if (fluids != null) this.tanks.add(new Tank(pos, fluids));
        }
    }

    /** Until the next look it also takes what has dropped in here. Whatever somebody has thrown away on purpose is theirs. */
    void gather(ServerLevel level, BlockPos home, AABB place) {
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, place, one -> one.isAlive() && one.getOwner() == null && !one.getItem().isEmpty())) {
            this.loose.add(new Chest(BlockPos.containing(SubLevels.inside(level, home, item.position())), new Lying(item)));
        }
    }

    /** Whether this is one of them. Nobody may build over those. */
    boolean contains(BlockPos pos) {
        return this.chests.stream().anyMatch(chest -> chest.pos.equals(pos)) || this.tanks.stream().anyMatch(tank -> tank.pos.equals(pos));
    }

    boolean hasChest() {
        return !this.chests.isEmpty();
    }

    // Items

    /** Where to get all of these, or null if something is missing. */
    @Nullable
    Order find(List<StackRequirement> needed) {
        if (this.crate != null) return new Order(this.crate, List.of());
        List<Pick> picks = new ArrayList<>();
        for (StackRequirement one : needed) if (!this.find(one, picks)) return null;
        return new Order(picks.isEmpty() ? this.home : picks.getFirst().chest.pos, picks);
    }

    private boolean find(StackRequirement needed, List<Pick> picks) {
        boolean wears = needed.usage == ItemUseType.DAMAGE;
        int left = needed.stack.getCount();
        if (left <= 0 || needed.stack.isEmpty()) return true;
        List<Chest> all = new ArrayList<>(wears ? List.of() : this.loose);
        all.addAll(this.chests);
        for (Chest chest : all) {
            for (int slot = 0; slot < chest.items.getSlots(); slot++) {
                ItemStack there = chest.items.getStackInSlot(slot);
                if (there.isEmpty() || !needed.matches(there) || wears && !there.isDamageableItem()) continue;
                int at = slot, taken = picks.stream().filter(pick -> pick.chest == chest && pick.slot == at).mapToInt(Pick::count).sum();
                int count = Math.min(chest.items.extractItem(slot, taken + left, true).getCount() - taken, left);
                if (count <= 0) continue;
                picks.add(new Pick(chest, slot, count, wears));
                left -= count;
                if (left == 0) return true;
            }
        }
        return false;
    }

    /** Something on the ground as a container that one can only take from. */
    private record Lying(ItemEntity item) implements IItemHandler {
        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return this.item.isAlive() ? this.item.getItem() : ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            ItemStack left = this.getStackInSlot(slot).copy(), taken = left.split(amount);
            if (simulate || taken.isEmpty()) return taken;
            // The game only notices another stack, and not one that has changed.
            this.item.setItem(left);
            if (left.isEmpty()) this.item.discard();
            return taken;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 64;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return false;
        }
    }

    /** Returns what does not fit in there. */
    ItemStack put(ItemStack stack) {
        for (Chest chest : this.chests) {
            if (stack.isEmpty()) return stack;
            stack = ItemHandlerHelper.insertItemStacked(chest.items, stack, false);
        }
        return stack;
    }

    // Fluids

    /** The first one that has some of this, or null. */
    @Nullable
    BlockPos well(FluidStack fluid) {
        for (Tank tank : this.tanks) if (!tank.fluids.drain(fluid.copyWithAmount(1), FluidAction.SIMULATE).isEmpty()) return tank.pos;
        return null;
    }

    /** How much of this there is, but no more than so much. */
    int amount(FluidStack fluid, int most) {
        int amount = 0;
        for (Tank tank : this.tanks) if (amount < most) amount += tank.fluids.drain(fluid.copyWithAmount(most - amount), FluidAction.SIMULATE).getAmount();
        return amount;
    }

    /** Takes exactly this, or nothing at all. */
    boolean drain(FluidStack fluid) {
        int left = fluid.getAmount();
        if (this.amount(fluid, left) < left) return false;
        for (Tank tank : this.tanks) if (left > 0) left -= tank.fluids.drain(fluid.copyWithAmount(left), FluidAction.EXECUTE).getAmount();
        return true;
    }
}
