package io.github.ashrielv.thebrine.prism;

import io.github.ashrielv.thebrine.metal.PrismPower;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

/** The items in the chamber of a prism. The blaze decides what gets in, and nobody but that blaze gets anything out again, unless the chamber breaks. */
public final class PrismStore implements IItemHandler {
    /** More than anybody has. */
    private static final int PLENTY = 1 << 20;

    /**
     * Room for things of one sort.
     *
     * @param slots how many stacks of them there may be
     * @param each  how large these stacks may be
     */
    public record Shelf(Predicate<ItemStack> what, int slots, int each) {
        public int most() {
            return this.slots * this.each;
        }
    }

    /**
     * How it looks from outside.
     *
     * @param shelf the one that it is a part of, or null if what is in there belongs on none
     * @param limit how many of them get in there at most
     */
    private record Slot(@Nullable Shelf shelf, ItemStack there, int limit) {
        /** How many more of these get in there. */
        int space(ItemStack stack) {
            return Math.max(Math.min(this.limit, stack.getMaxStackSize()) - this.there.getCount(), 0);
        }
    }

    private final PrismEntity entity;
    private final List<ItemStack> stacks = new ArrayList<>();
    /** What the slots have been made for, and the slots, or null if anything has changed since then. */
    private List<Shelf> shelves = List.of();
    @Nullable
    private List<Slot> slots;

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

    @Nullable
    private PrismPower power() {
        Pylon pylon = this.entity.pylon();
        return pylon != null && pylon.power() instanceof PrismPower power ? power : null;
    }

    private int room(ItemStack stack) {
        PrismPower power = this.power();
        return power == null ? 0 : power.room(stack, this);
    }

    void clear() {
        this.stacks.clear();
        this.slots = null;
    }

    private void change() {
        this.stacks.removeIf(ItemStack::isEmpty);
        this.slots = null;
        this.entity.tell();
    }

    ListTag save(HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (ItemStack stack : this.stacks) list.add(stack.save(registries));
        return list;
    }

    void load(ListTag list, HolderLookup.Provider registries) {
        this.clear();
        for (Tag tag : list) ItemStack.parse(registries, tag).filter(stack -> !stack.isEmpty()).ifPresent(this.stacks::add);
    }

    // For everybody else: as many slots as the blaze has use for, no matter what is in there. So nothing takes up the room of something else.

    private List<Slot> slots() {
        PrismPower power = this.power();
        List<Shelf> shelves = power == null ? List.of() : power.shelves();
        if (this.slots != null && this.shelves == shelves) return this.slots;
        this.shelves = shelves;
        List<Slot> slots = new ArrayList<>();
        Shares shares = new Shares(this.stacks.stream().mapToInt(ItemStack::getCount).toArray(), shelves.stream().mapToInt(Shelf::most).toArray(), (stack, shelf) -> shelves.get(shelf).what.test(this.stacks.get(stack)));
        for (int i = 0; i < shelves.size(); i++) {
            Shelf shelf = shelves.get(i);
            List<ItemStack> there = new ArrayList<>();
            for (int j = 0; j < this.stacks.size(); j++) stack(there, this.stacks.get(j).copyWithCount(shares.given(j, i)), shelf.each);
            for (ItemStack one : there) slots.add(new Slot(shelf, one, shelf.each));
            // Many different things may take up all of its slots before it is full. Then there is one more, so that there always is a way in.
            for (int j = there.size(); j < Math.max(shelf.slots, shares.lacks(i) > 0 ? there.size() + 1 : 0); j++) slots.add(new Slot(shelf, ItemStack.EMPTY, shelf.each));
        }
        for (int j = 0; j < this.stacks.size(); j++) if (shares.left(j) > 0) slots.add(new Slot(null, this.stacks.get(j).copyWithCount(shares.left(j)), this.stacks.get(j).getMaxStackSize()));
        return this.slots = slots;
    }

    /** Puts it on top of others of its kind first. */
    private static void stack(List<ItemStack> stacks, ItemStack more, int each) {
        int limit = Math.min(each, more.getMaxStackSize());
        for (ItemStack there : stacks) {
            if (more.isEmpty()) return;
            if (!ItemStack.isSameItemSameComponents(there, more)) continue;
            int some = Math.min(limit - there.getCount(), more.getCount());
            there.grow(some);
            more.shrink(some);
        }
        while (!more.isEmpty()) stacks.add(more.split(limit));
    }

    /** How many of these get into this slot, if everybody fills up the stacks first, and then the slots that are meant for them. All slots together never promise more than there is room for. */
    private int space(int slot, ItemStack stack) {
        List<Slot> slots = this.slots();
        if (stack.isEmpty() || slot < 0 || slot >= slots.size()) return 0;
        int room = this.room(stack.copyWithCount(PLENTY));
        for (int turn = 0; turn < 3 && room > 0; turn++) for (int i = 0; i < slots.size(); i++) {
            Slot one = slots.get(i);
            // Those for something else come last. The things in there may move over to make room.
            if (turn != (one.there.isEmpty() ? one.shelf.what.test(stack) ? 1 : 2 : ItemStack.isSameItemSameComponents(one.there, stack) && one.shelf != null ? 0 : -1)) continue;
            int some = Math.min(one.space(stack), room);
            if (i == slot) return some;
            room -= some;
        }
        return 0;
    }

    @Override
    public int getSlots() {
        return this.slots().size();
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        List<Slot> slots = this.slots();
        return slot >= 0 && slot < slots.size() ? slots.get(slot).there : ItemStack.EMPTY;
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        int some = Math.min(this.space(slot, stack), stack.getCount());
        if (some <= 0) return stack;
        if (!simulate) this.add(stack.copyWithCount(some));
        return stack.copyWithCount(stack.getCount() - some);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        return ItemStack.EMPTY;
    }

    @Override
    public int getSlotLimit(int slot) {
        List<Slot> slots = this.slots();
        return slot >= 0 && slot < slots.size() ? slots.get(slot).limit : 0;
    }

    /** No matter whether there is any room left. */
    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        this.slots();
        return this.shelves.stream().anyMatch(shelf -> shelf.what.test(stack));
    }
}
