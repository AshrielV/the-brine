package io.github.ashrielv.thebrine.compat.tether;

import com.simibubi.create.content.fluids.transfer.GenericItemEmptying;
import com.simibubi.create.content.logistics.filter.FilterItemStack;
import com.simibubi.create.content.logistics.filter.ListFilterItem;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * What the thing in the lower slot of a link stands for: kinds of mobs, of blocks and of fluids. A list filter of Create can have many of all of these.
 *
 * @param isList whether it is such a list. A single egg means that mob in any case, but out of a list only that counts what the upper slot is about.
 * @param isDeny whether it is about everything but those
 */
record Sieve(Set<EntityType<?>> mobs, Set<Block> blocks, Set<Fluid> fluids, boolean isList, boolean isDeny) {
    static final Sieve NOTHING = new Sieve(Set.of(), Set.of(), Set.of(), false, false);
    /** A page of the Field Guide, and what is in it that says what it is about. */
    private static final ResourceLocation PAGE = ResourceLocation.fromNamespaceAndPath("fieldguide", "page"), ENTRY = ResourceLocation.fromNamespaceAndPath("fieldguide", "entry_id");

    static boolean isList(ItemStack stack) {
        return stack.getItem() instanceof ListFilterItem;
    }

    static Sieve of(Level level, ItemStack stack) {
        Set<EntityType<?>> mobs = new HashSet<>();
        Set<Block> blocks = new HashSet<>();
        Set<Fluid> fluids = new HashSet<>();
        boolean list = isList(stack);
        if (!list) add(level, stack, mobs, blocks, fluids);
        // One that nobody has written anything on is no list yet.
        else if (FilterItemStack.of(stack.copy()) instanceof FilterItemStack.ListFilterItemStack all) {
            for (FilterItemStack one : all.containedItems) add(level, one.item(), mobs, blocks, fluids);
            return new Sieve(mobs, blocks, fluids, true, all.isBlacklist);
        }
        return new Sieve(mobs, blocks, fluids, list, false);
    }

    private static void add(Level level, ItemStack stack, Set<EntityType<?>> mobs, Set<Block> blocks, Set<Fluid> fluids) {
        if (stack.isEmpty()) return;
        EntityType<?> mob = stack.getItem() instanceof SpawnEggItem egg ? egg.getType(stack) : page(stack);
        if (mob != null) mobs.add(mob);
        // Buckets of powder snow are blocks, and those of water are none.
        else if (GenericItemEmptying.canItemBeEmptied(level, stack)) fluids.add(GenericItemEmptying.emptyItem(level, stack.copyWithCount(1), true).getFirst().getFluid());
        else if (stack.getItem() instanceof BlockItem item) blocks.add(item.getBlock());
    }

    /** Whom this page is about, or null if it is about something else, or is no page. Its entries have the names of what they are about. */
    @Nullable
    private static EntityType<?> page(ItemStack stack) {
        Item item = stack.getItem();
        if (!BuiltInRegistries.ITEM.getKey(item).equals(PAGE)) return null;
        DataComponentType<?> type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(ENTRY);
        return type != null && stack.get(type) instanceof ResourceLocation entry ? BuiltInRegistries.ENTITY_TYPE.getOptional(entry).orElse(null) : null;
    }

    boolean fits(List<Purpose.Filter> filters) {
        return !this.mobs.isEmpty() && filters.contains(Purpose.Filter.MOB) || !this.blocks.isEmpty() && filters.contains(Purpose.Filter.BLOCK) || !this.fluids.isEmpty() && filters.contains(Purpose.Filter.FLUID);
    }

    /** Without all that does not matter there. */
    Sieve only(List<Purpose.Filter> filters) {
        if (!this.fits(filters)) return NOTHING;
        return new Sieve(filters.contains(Purpose.Filter.MOB) ? this.mobs : Set.of(), filters.contains(Purpose.Filter.BLOCK) ? this.blocks : Set.of(), filters.contains(Purpose.Filter.FLUID) ? this.fluids : Set.of(), this.isList, this.isDeny);
    }

    /** Whether it is about this one kind of mob, no matter what the upper slot says. */
    boolean isEgg() {
        return !this.isList && !this.mobs.isEmpty();
    }

    /** Whether it says which blocks to look for, and not only which ones not to. */
    boolean namesBlocks() {
        return !this.isDeny && !this.blocks.isEmpty();
    }

    boolean lets(BlockState state) {
        return this.blocks.isEmpty() || this.blocks.contains(state.getBlock()) != this.isDeny;
    }

    boolean lets(Fluid fluid) {
        return this.fluids.isEmpty() || this.fluids.stream().anyMatch(fluid::isSame) != this.isDeny;
    }
}
