package io.github.ashrielv.thebrine.compat.tether;

import com.simibubi.create.content.fluids.transfer.GenericItemEmptying;
import io.github.ashrielv.thebrine.compat.tether.Purpose.Filter;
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
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** What the thing in the lower slot of a link stands for: a kind of mob, of block or of fluid. At most one of these is not null. */
record Sieve(@Nullable EntityType<?> mob, @Nullable Block block, @Nullable Fluid fluid) {
    static final Sieve NOTHING = new Sieve(null, null, null);
    /** A page of the Field Guide, and what is in it that says what it is about. */
    private static final ResourceLocation PAGE = ResourceLocation.fromNamespaceAndPath("fieldguide", "page"), ENTRY = ResourceLocation.fromNamespaceAndPath("fieldguide", "entry_id");

    static Sieve of(Level level, ItemStack stack) {
        if (stack.isEmpty()) return NOTHING;
        EntityType<?> mob = stack.getItem() instanceof SpawnEggItem egg ? egg.getType(stack) : page(stack);
        if (mob != null) return new Sieve(mob, null, null);
        // Buckets of powder snow are blocks, and those of water are none.
        if (GenericItemEmptying.canItemBeEmptied(level, stack)) return new Sieve(null, null, GenericItemEmptying.emptyItem(level, stack.copyWithCount(1), true).getFirst().getFluid());
        return stack.getItem() instanceof BlockItem item ? new Sieve(null, item.getBlock(), null) : NOTHING;
    }

    /** Whom this page is about, or null if it is about something else, or is no page. Its entries have the names of what they are about. */
    @Nullable
    private static EntityType<?> page(ItemStack stack) {
        Item item = stack.getItem();
        if (!BuiltInRegistries.ITEM.getKey(item).equals(PAGE)) return null;
        DataComponentType<?> type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(ENTRY);
        return type != null && stack.get(type) instanceof ResourceLocation entry ? BuiltInRegistries.ENTITY_TYPE.getOptional(entry).orElse(null) : null;
    }

    boolean fits(List<Filter> filters) {
        return this.mob != null && filters.contains(Filter.MOB) || this.block != null && filters.contains(Filter.BLOCK) || this.fluid != null && filters.contains(Filter.FLUID);
    }
}
