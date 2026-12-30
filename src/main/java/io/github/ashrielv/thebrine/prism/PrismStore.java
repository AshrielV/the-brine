package io.github.ashrielv.thebrine.prism;

import io.github.ashrielv.thebrine.metal.PrismPower;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

/** The items in the chamber of a prism. The blaze decides what gets in, and nobody but that blaze gets anything out again, unless the chamber breaks. */
public final class PrismStore implements IItemHandler {
    private final PrismEntity entity;
    private final List<ItemStack> stacks = new ArrayList<>();

    PrismStore(PrismEntity entity) {
        this.entity = entity;
    }

    /** All there is. Nobody may change these. */
    public List<ItemStack> all() {
        return Collections.unmodifiableList(this.stacks);
    }

    public boolean isEmpty() {
        return this.stacks.isEmpty();
    }

    public int count(Predicate<ItemStack> which) {
        return this.stacks.stream().filter(which).mapToInt(ItemStack::getCount).sum();
    }

    /** Takes out this many of them, or as many as there are. */
    public List<ItemStack> take(Predicate<ItemStack> which, int count) {
        List<ItemStack> taken = new ArrayList<>();
        for (int i = 0; i < this.stacks.size() && count > 0; i++) {
            if (!which.test(this.stacks.get(i))) continue;
            ItemStack some = this.stacks.get(i).split(count);
            count -= some.getCount();
            taken.add(some);
        }
        if (!taken.isEmpty()) this.change();
        return taken;
    }

    /** Puts it in there, no matter what the blaze thinks of it. */
    public void add(ItemStack stack) {
        ItemStack rest = stack.copy();
        for (ItemStack there : this.stacks) {
            if (rest.isEmpty() || !ItemStack.isSameItemSameComponents(there, rest)) continue;
            int more = Math.min(rest.getCount(), there.getMaxStackSize() - there.getCount());
            if (more <= 0) continue;
            there.grow(more);
            rest.shrink(more);
        }
        while (!rest.isEmpty()) this.stacks.add(rest.split(rest.getMaxStackSize()));
        this.change();
    }

    /** Returns what does not fit in. */
    public ItemStack insert(ItemStack stack, boolean simulate) {
        int room = stack.isEmpty() ? 0 : Math.min(this.room(stack), stack.getCount());
        if (room <= 0) return stack;
        if (!simulate) this.add(stack.copyWithCount(room));
        return stack.copyWithCount(stack.getCount() - room);
    }

    /** Whether all of these get in there together. */
    public boolean fits(List<ItemStack> items) {
        List<ItemStack> before = this.stacks.stream().map(ItemStack::copy).toList();
        boolean fits = true;
        for (ItemStack item : items) {
            int room = item.isEmpty() ? 0 : this.room(item);
            if (fits &= room >= item.getCount()) this.stacks.add(item.copy());
        }
        // It was only an idea.
        this.stacks.clear();
        this.stacks.addAll(before);
        return fits;
    }

    private int room(ItemStack stack) {
        Pylon pylon = this.entity.pylon();
        return pylon != null && pylon.power() instanceof PrismPower power ? power.room(stack, this) : 0;
    }

    void clear() {
        this.stacks.clear();
    }

    private void change() {
        this.stacks.removeIf(ItemStack::isEmpty);
        this.entity.tell();
    }

    ListTag save(HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (ItemStack stack : this.stacks) list.add(stack.save(registries));
        return list;
    }

    void load(ListTag list, HolderLookup.Provider registries) {
        this.stacks.clear();
        for (Tag tag : list) ItemStack.parse(registries, tag).filter(stack -> !stack.isEmpty()).ifPresent(this.stacks::add);
    }

    // For everybody else. The last slot is always an empty one.

    @Override
    public int getSlots() {
        return this.stacks.size() + 1;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return slot >= 0 && slot < this.stacks.size() ? this.stacks.get(slot) : ItemStack.EMPTY;
    }

    /** It does not matter which slot somebody has in mind. */
    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        return this.insert(stack, simulate);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        return ItemStack.EMPTY;
    }

    @Override
    public int getSlotLimit(int slot) {
        return ItemStack.EMPTY.getMaxStackSize();
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return this.room(stack) > 0;
    }
}
