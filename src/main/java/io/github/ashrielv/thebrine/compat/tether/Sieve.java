package io.github.ashrielv.thebrine.compat.tether;

import com.simibubi.create.content.fluids.transfer.GenericItemEmptying;
import com.simibubi.create.content.logistics.filter.FilterItemStack;
import com.simibubi.create.content.logistics.filter.ListFilterItem;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * What the thing in the lower slot of a link stands for: kinds of mobs, players, kinds of blocks and of fluids. A list filter of Create can have many of all of these.
 *
 * @param heads  those of players, which are also blocks
 * @param isList whether it is such a list. A single egg means that mob in any case, but out of a list only that counts what the upper slot is about.
 * @param isDeny whether it is about everything but those
 */
record Sieve(Set<EntityType<?>> mobs, Set<Head> heads, Set<Block> blocks, Set<Fluid> fluids, boolean isList, boolean isDeny) {
    static final Sieve NOTHING = new Sieve(Set.of(), Set.of(), Set.of(), Set.of(), false, false);
    /** A page of the Field Guide, and what is in it that says what it is about. */
    private static final ResourceLocation PAGE = ResourceLocation.fromNamespaceAndPath("fieldguide", "page"), ENTRY = ResourceLocation.fromNamespaceAndPath("fieldguide", "entry_id");

    /** Whose head that is. One without a name, like those that everybody can get, stands for all players. */
    record Head(Optional<UUID> id, Optional<String> name) {
        private static Head of(ItemStack stack) {
            ResolvableProfile profile = stack.get(DataComponents.PROFILE);
            return profile == null ? new Head(Optional.empty(), Optional.empty()) : new Head(profile.id(), profile.name());
        }

        boolean isAnybody() {
            return this.id.isEmpty() && this.name.isEmpty();
        }

        boolean fits(Player player) {
            return this.isAnybody() || (this.id.isPresent() ? this.id.get().equals(player.getUUID()) : this.name.get().equalsIgnoreCase(player.getGameProfile().getName()));
        }
    }

    static boolean isList(ItemStack stack) {
        return stack.getItem() instanceof ListFilterItem;
    }

    static Sieve of(Level level, ItemStack stack) {
        Set<EntityType<?>> mobs = new HashSet<>();
        Set<Head> heads = new HashSet<>();
        Set<Block> blocks = new HashSet<>();
        Set<Fluid> fluids = new HashSet<>();
        boolean list = isList(stack);
        if (!list) add(level, stack, mobs, heads, blocks, fluids);
        // One that nobody has written anything on is no list yet.
        else if (FilterItemStack.of(stack.copy()) instanceof FilterItemStack.ListFilterItemStack all) {
            for (FilterItemStack one : all.containedItems) add(level, one.item(), mobs, heads, blocks, fluids);
            return new Sieve(mobs, heads, blocks, fluids, true, all.isBlacklist);
        }
        return new Sieve(mobs, heads, blocks, fluids, list, false);
    }

    private static void add(Level level, ItemStack stack, Set<EntityType<?>> mobs, Set<Head> heads, Set<Block> blocks, Set<Fluid> fluids) {
        if (stack.isEmpty()) return;
        if (stack.is(Items.PLAYER_HEAD)) heads.add(Head.of(stack));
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
        return !(this.mobs.isEmpty() && this.heads.isEmpty()) && filters.contains(Purpose.Filter.MOB) || !this.blocks.isEmpty() && filters.contains(Purpose.Filter.BLOCK) || !this.fluids.isEmpty() && filters.contains(Purpose.Filter.FLUID);
    }

    /** Without all that does not matter there. */
    Sieve only(List<Purpose.Filter> filters) {
        if (!this.fits(filters)) return NOTHING;
        return new Sieve(filters.contains(Purpose.Filter.MOB) ? this.mobs : Set.of(), filters.contains(Purpose.Filter.MOB) ? this.heads : Set.of(), filters.contains(Purpose.Filter.BLOCK) ? this.blocks : Set.of(), filters.contains(Purpose.Filter.FLUID) ? this.fluids : Set.of(), this.isList, this.isDeny);
    }

    /** The head of a player is that player, or only a block, but never both. */
    Sieve about(Quarry quarry) {
        if (this.heads.isEmpty()) return this;
        if (!quarry.isPlayers()) return new Sieve(this.mobs, Set.of(), this.blocks, this.fluids, this.isList, this.isDeny);
        Set<Block> others = new HashSet<>(this.blocks);
        others.remove(Blocks.PLAYER_HEAD);
        return new Sieve(this.mobs, this.heads, others, this.fluids, this.isList, this.isDeny);
    }

    /** Whether it is about this one kind of mob, or this one player, no matter what the upper slot says. */
    boolean isEgg() {
        return !this.isList && this.hasMobs();
    }

    boolean hasMobs() {
        return !this.mobs.isEmpty() || !this.heads.isEmpty();
    }

    /** Whether somebody like that is in there. */
    boolean names(LivingEntity one) {
        return this.mobs.contains(one.getType()) || one instanceof Player player && this.heads.stream().anyMatch(head -> head.fits(player));
    }

    /** All players that it is about by name, even if they are friends. */
    Set<UUID> marked(Level level) {
        if (this.isDeny || this.heads.isEmpty()) return Set.of();
        Set<UUID> found = new HashSet<>();
        for (Player player : level.players()) if (this.heads.stream().anyMatch(head -> !head.isAnybody() && head.fits(player))) found.add(player.getUUID());
        return found;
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
