package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.AllItems;
import com.simibubi.create.content.logistics.filter.FilterItem;
import com.simibubi.create.content.logistics.filter.ListFilterItem;
import com.simibubi.create.foundation.blockEntity.IMultiBlockEntityContainer;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.metal.Etcher;
import io.github.ashrielv.thebrine.metal.InvarBlaze;
import io.github.ashrielv.thebrine.metal.InvarRune;
import io.github.ashrielv.thebrine.pet.BlazePylon;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.prism.PrismEntity;
import io.github.ashrielv.thebrine.prism.PrismPools;
import io.github.ashrielv.thebrine.prism.PrismStore;
import io.github.ashrielv.thebrine.prism.Shares;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What an invar blaze makes in a prism, and out of what. Everything stays in the chamber until the very moment in which it is done, and then all of it changes at once, so that there is never anything twice, or lost.
 */
final class InvarEtcher extends Etcher {
    private static final String KEY = "the_brine.prism.notes.invar", FRESH = "Fresh";
    /** Ticks between two looks at whether it can do something, and after which clients look for recipes again. */
    private static final int LOOK = 10, FORGET = 200;
    /** How far away from the prism the tanks may be that it drinks from. */
    private static final int NEAR = 3;
    /** How many lines there are about what is missing. */
    private static final int LINES = 9;

    /** Something that it shall make, and all ways to do that. */
    private record Target(ItemStack item, List<Craft> crafts) {
    }

    /** The first thing in front of the nozzle that is in its way. Without any items it is only that. */
    private record Goal(BlockPos block, Vec3 at, Direction face, BlockState state, @Nullable IItemHandler items) {
    }

    private record Well(BlockPos pos, IFluidHandler fluids) {
    }

    @Nullable
    private List<Target> targets;
    /** Where all that they need goes, or null if that may have changed. */
    @Nullable
    private List<PrismStore.Shelf> shelves;
    /** For how many blazes those are. */
    private int shared;
    @Nullable
    private RecipeManager recipes;
    private long found;
    private boolean ready, stale = true;
    private int age;
    /** What it is making, and how many of it. */
    @Nullable
    private ResourceLocation current;
    private int times;
    /** Which of them is next, if there are several. */
    private int turn;
    /** How often it shall still make each of them although there is no signal any more. */
    private final Map<ResourceLocation, Integer> due = new HashMap<>();
    /** What it has made, but could not put into the inventory yet. */
    private final List<ItemStack> fresh = new ArrayList<>();

    InvarEtcher(Pylon pylon) {
        super(pylon);
    }

    // What it shall make

    @Override
    protected void rethink() {
        this.targets = null;
        this.shelves = null;
        this.stale = true;
    }

    @Override
    protected void reconsider() {
        this.shelves = null;
        this.stale = true;
    }

    private List<Target> known() {
        Level level = this.pylonLevel();
        if (level == null) return List.of();
        // Somebody may have reloaded all of them.
        if (this.targets != null && this.recipes == level.getRecipeManager() && (!level.isClientSide || level.getGameTime() - this.found < FORGET)) return this.targets;
        this.recipes = level.getRecipeManager();
        this.shelves = null;
        this.found = level.getGameTime();
        List<ItemStack> wanted = new ArrayList<>();
        read(this.filter(), wanted);
        List<Craft> crafts = Craft.all(level, wanted);
        this.targets = wanted.stream().map(item -> new Target(item, Craft.of(crafts, item))).toList();
        return this.targets;
    }

    /** A list that is empty is something to make like everything else, and so are the other filters. */
    private static void read(ItemStack stack, List<ItemStack> wanted) {
        if (stack.isEmpty()) return;
        List<ItemStack> listed = new ArrayList<>();
        if (AllItems.FILTER.isIn(stack) && stack.getItem() instanceof ListFilterItem list) {
            var items = list.getFilterItemHandler(stack);
            for (int i = 0; i < items.getSlots(); i++) if (!items.getStackInSlot(i).isEmpty()) listed.add(items.getStackInSlot(i));
        }
        if (!listed.isEmpty()) for (ItemStack one : listed) read(one, wanted);
        else if (wanted.stream().noneMatch(one -> ItemStack.isSameItemSameComponents(one, stack))) wanted.add(stack.copyWithCount(1));
    }

    @Override
    public List<ItemStack> targets() {
        return this.known().stream().map(Target::item).toList();
    }

    @Override
    public List<Option> options(ItemStack target) {
        for (Target one : this.known()) if (ItemStack.isSameItemSameComponents(one.item, target)) return one.crafts.stream().map(craft -> new Option(craft.recipe, craft.fueled, craft.picture)).toList();
        return List.of();
    }

    @Nullable
    private Craft chosen(Target target) {
        Option choice = this.choice(target.item);
        return choice == null ? null : target.crafts.stream().filter(craft -> craft.id().equals(choice.id())).findFirst().orElse(null);
    }

    /** Those that somebody has chosen, or that are the only way to make something. */
    private List<Craft> crafts() {
        List<Craft> crafts = new ArrayList<>();
        for (Target target : this.known()) {
            Craft craft = this.chosen(target);
            if (craft != null) crafts.add(craft);
        }
        return crafts;
    }

    // What gets in

    /** The same things together, no matter how large a stack of them would be. */
    static List<ItemStack> kinds(Collection<ItemStack> stacks) {
        List<ItemStack> kinds = new ArrayList<>();
        for (ItemStack stack : stacks) add(kinds, stack);
        return kinds;
    }

    private static void add(List<ItemStack> kinds, ItemStack stack) {
        if (stack.isEmpty()) return;
        for (ItemStack kind : kinds) {
            if (!ItemStack.isSameItemSameComponents(kind, stack)) continue;
            kind.grow(stack.getCount());
            return;
        }
        kinds.add(stack.copy());
    }

    /** How many it makes at once, and how many of these there is room for. */
    private int batch() {
        return BATCH * this.might();
    }

    private static Shares share(List<ItemStack> kinds, List<Craft.Need> needs, int[] counts) {
        return new Shares(kinds.stream().mapToInt(ItemStack::getCount).toArray(), counts, (kind, need) -> needs.get(need).what().test(kinds.get(kind)));
    }

    private static Shares pour(List<FluidStack> kinds, List<Craft.Drink> drinks, int times) {
        return new Shares(kinds.stream().mapToInt(FluidStack::getAmount).toArray(), drinks.stream().mapToInt(drink -> drink.amount() * times).toArray(), (kind, drink) -> drinks.get(drink).what().test(kinds.get(kind)));
    }

    @Override
    public List<PrismStore.Shelf> shelves() {
        List<Craft> crafts = this.crafts();
        if (this.shelves == null || this.shared != this.might()) {
            this.shared = this.might();
            this.shelves = crafts.stream().flatMap(craft -> craft.needs.stream()).map(need -> need.shelf(this.shared)).toList();
        }
        return this.shelves;
    }

    @Override
    public int room(ItemStack stack, PrismStore store) {
        List<Craft.Need> needs = this.crafts().stream().flatMap(craft -> craft.needs.stream()).toList();
        if (needs.stream().noneMatch(need -> need.what().test(stack)) || !strange(needs, store).isEmpty()) return 0;
        int[] most = this.shelves().stream().mapToInt(PrismStore.Shelf::most).toArray();
        List<ItemStack> kinds = kinds(store.all());
        int before = share(kinds, needs, most).total();
        add(kinds, stack);
        return share(kinds, needs, most).total() - before;
    }

    @Override
    public int room(FluidStack fluid, PrismPools pools) {
        List<Craft.Drink> drinks = this.crafts().stream().flatMap(craft -> craft.drinks.stream()).toList();
        if (drinks.stream().noneMatch(drink -> drink.what().test(fluid))) return 0;
        List<FluidStack> kinds = new ArrayList<>(pools.all());
        int before = pour(kinds, drinks, this.batch()).total();
        kinds.add(fluid);
        return pour(kinds, drinks, this.batch()).total() - before;
    }

    /** What is in there although nobody needs it, as somebody has changed their mind. */
    private static List<ItemStack> strange(List<Craft.Need> needs, PrismStore store) {
        return kinds(store.all().stream().filter(stack -> needs.stream().noneMatch(need -> need.what().test(stack))).toList());
    }

    // Where it goes

    /** The first inventory, or whatever hides that. */
    @Nullable
    private Goal goal(ServerLevel level) {
        Vec3 from = this.ahead(level, 0.01), to = this.ahead(level, RANGE * this.might() - 0.01);
        Goal best = null;
        double least = Double.MAX_VALUE;
        for (Vec3[] way : SubLevels.ways(level, from, to)) {
            Goal goal = BlockGetter.traverseBlocks(way[0], way[1], level, (one, pos) -> look(level, pos.immutable(), way[0], way[1]), one -> null);
            if (goal == null || goal.at.distanceTo(way[0]) >= least) continue;
            least = goal.at.distanceTo(way[0]);
            best = goal;
        }
        return best;
    }

    @Nullable
    private static Goal look(ServerLevel level, BlockPos pos, Vec3 from, Vec3 to) {
        if (!level.isLoaded(pos)) return null;
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) return null;
        BlockHitResult hit = state.getCollisionShape(level, pos).clip(from, to, pos), seen = hit != null ? hit : state.getShape(level, pos).clip(from, to, pos);
        Direction face = Direction.getNearest(from.subtract(to));
        IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, face);
        if (items == null) items = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
        if (items == null && hit == null) return null;
        Vec3 at = seen != null ? seen.getLocation() : new AABB(pos).clip(from, to).orElse(Vec3.atCenterOf(pos));
        return new Goal(pos, at, seen != null && !seen.isInside() ? seen.getDirection() : face, state, items);
    }

    /** How many of these get in there, but no more than somebody wants to know. */
    private static int space(IItemHandler items, ItemStack stack, int most) {
        int space = 0;
        ItemStack full = stack.copyWithCount(stack.getMaxStackSize());
        for (int slot = 0; slot < items.getSlots() && space < most; slot++) space += full.getCount() - items.insertItem(slot, full.copy(), true).getCount();
        return Math.min(space, most);
    }

    /** All tanks around it that somebody can take something from. Large ones only count once. */
    private List<Well> wells(ServerLevel level) {
        BlockPos chamber = this.pos().relative(this.mount().top()), burner = chamber.relative(this.mount().top());
        List<Well> wells = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        for (BlockPos near : BlockPos.withinManhattan(chamber, NEAR + 1, NEAR + 1, NEAR + 1)) {
            if (Math.min(far(near, chamber), far(near, burner)) > NEAR || !level.isLoaded(near)) continue;
            BlockEntity entity = level.getBlockEntity(near);
            if (entity == null || entity instanceof PrismEntity || entity.getBlockState().getBlock() instanceof BlazePylon) continue;
            BlockPos pos = near.immutable(), main = entity instanceof IMultiBlockEntityContainer part && part.getController() != null ? part.getController() : pos;
            if (seen.contains(main)) continue;
            IFluidHandler fluids = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
            for (Direction side : Direction.values()) if (fluids == null) fluids = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side);
            if (fluids == null) continue;
            seen.add(main);
            wells.add(new Well(pos, fluids));
        }
        return wells;
    }

    /** In blocks, also around corners. */
    private static int far(BlockPos one, BlockPos other) {
        return Math.max(Math.abs(one.getX() - other.getX()), Math.max(Math.abs(one.getY() - other.getY()), Math.abs(one.getZ() - other.getZ())));
    }

    /** What one of them gives of this, up to so much. */
    private static FluidStack draw(Well well, Craft.Drink drink, int amount, IFluidHandler.FluidAction action) {
        for (int tank = 0; tank < well.fluids.getTanks() && amount > 0; tank++) {
            FluidStack there = well.fluids.getFluidInTank(tank);
            if (there.isEmpty() || !drink.what().test(there)) continue;
            FluidStack drawn = well.fluids.drain(there.copyWithAmount(amount), action);
            if (!drawn.isEmpty()) return drawn;
        }
        return FluidStack.EMPTY;
    }

    /** Everything that it could drink: from the chamber, and from those tanks. */
    private List<FluidStack> drinks(Craft craft, PrismPools pools, List<Well> wells) {
        List<FluidStack> all = new ArrayList<>(pools.all());
        for (Craft.Drink drink : craft.drinks) for (Well well : wells) {
            FluidStack some = draw(well, drink, drink.amount() * this.batch(), IFluidHandler.FluidAction.SIMULATE);
            if (!some.isEmpty()) all.add(some);
        }
        return all;
    }

    // How many

    private static int[] counts(Craft craft, int times) {
        return craft.needs.stream().mapToInt(need -> need.use() == Craft.Use.SPENT ? need.count() * times : 1).toArray();
    }

    /** How many of them it can make out of this. */
    private static int most(Craft craft, List<ItemStack> kinds, List<FluidStack> fluids, int limit) {
        int most = limit;
        for (Craft.Need need : craft.needs) {
            int there = 0, lasts = 0;
            for (ItemStack kind : kinds) {
                if (!need.what().test(kind)) continue;
                there += kind.getCount();
                if (need.use() == Craft.Use.WORN) lasts = Math.max(lasts, (kind.getMaxDamage() - kind.getDamageValue()) / need.count());
            }
            most = Math.min(most, there / need.least() * (need.use() == Craft.Use.SPENT ? 1 : limit));
            // One that is almost worn off still does for a last one.
            if (need.use() == Craft.Use.WORN) most = Math.min(most, Math.max(lasts, 1));
        }
        for (Craft.Drink drink : craft.drinks) most = Math.min(most, fluids.stream().filter(drink.what()).mapToInt(FluidStack::getAmount).sum() / drink.amount());
        // Two of them may want the same thing.
        while (most > 0 && !(share(kinds, craft.needs, counts(craft, most)).isEnough() && pour(fluids, craft.drinks, most).isEnough())) most--;
        return most;
    }

    /** How many it could make at once with what there is, no matter whether there is a place for them. */
    private int possible(ServerLevel level, Craft craft, PrismEntity chamber) {
        return most(craft, kinds(chamber.store().all()), drinks(craft, chamber.pools(), craft.drinks.isEmpty() ? List.of() : this.wells(level)), this.batch());
    }

    // What there is to say

    @Override
    public boolean isReady() {
        return this.ready;
    }

    @Override
    public void look(ServerLevel level, @Nullable BlockPos chamber) {
        super.look(level, chamber);
        if (chamber == null) {
            this.spill(level);
            this.stale = true;
            return;
        }
        if (++this.age % LOOK != 0 && !this.stale) return;
        this.stale = false;
        PrismEntity entity = this.chamber(level);
        if (entity != null) this.review(level, entity);
    }

    private static MutableComponent line(String key, Object... arguments) {
        return Component.translatable(KEY + "." + key, arguments);
    }

    /** Finds out whether there is anything to do, and says why not. */
    private void review(ServerLevel level, PrismEntity chamber) {
        List<Component> lines = new ArrayList<>(List.of(Component.translatable(KEY).withStyle(ChatFormatting.WHITE)));
        this.ready = this.explain(level, chamber, lines);
        this.setNotes(lines);
    }

    private boolean explain(ServerLevel level, PrismEntity chamber, List<Component> lines) {
        List<Target> targets = this.known();
        if (targets.isEmpty()) return trouble(lines, line("no_filter"));
        List<Craft> crafts = this.crafts();
        List<ItemStack> strange = strange(crafts.stream().flatMap(craft -> craft.needs.stream()).toList(), chamber.store());
        if (!strange.isEmpty()) {
            trouble(lines, line("strange"));
            for (ItemStack one : strange.subList(0, Math.min(strange.size(), LINES))) lines.add(line("item", one.getCount(), one.getHoverName()).withStyle(ChatFormatting.GRAY));
            return trouble(lines, line("break"));
        }
        for (Target target : targets) {
            if (target.crafts.isEmpty()) trouble(lines, line("no_recipe", target.item.getHoverName()));
            else if (this.chosen(target) == null) trouble(lines, line("choose", target.item.getHoverName()));
        }
        boolean fuel = this.pylon().hasFuel();
        for (Craft craft : crafts) if (craft.fueled && !fuel) trouble(lines, line("fuel", craft.product.getHoverName()));
        crafts.removeIf(craft -> craft.fueled && !fuel);
        if (crafts.isEmpty()) return false;
        Goal goal = this.goal(level);
        if (goal == null) trouble(lines, line("no_inventory", RANGE * this.might()));
        else if (goal.items == null) trouble(lines, line("blocked", goal.state.getBlock().getName()));
        else if (!this.fresh.isEmpty()) trouble(lines, line("full", goal.state.getBlock().getName()));
        for (Craft craft : crafts) this.count(level, chamber, craft, goal, lines);
        return true;
    }

    private void count(ServerLevel level, PrismEntity chamber, Craft craft, @Nullable Goal goal, List<Component> lines) {
        List<Well> wells = craft.drinks.isEmpty() ? List.of() : this.wells(level);
        List<ItemStack> kinds = kinds(chamber.store().all());
        List<FluidStack> fluids = drinks(craft, chamber.pools(), wells);
        int most = most(craft, kinds, fluids, this.batch());
        if (most > 0) {
            if (goal != null && goal.items != null && this.fresh.isEmpty() && space(goal.items, craft.product, craft.product.getCount()) < craft.product.getCount()) trouble(lines, line("full", goal.state.getBlock().getName()));
            lines.add(line("ready", most * craft.product.getCount(), craft.product.getHoverName()).withStyle(ChatFormatting.GREEN));
            return;
        }
        lines.add(line("waiting", craft.product.getHoverName()).withStyle(ChatFormatting.GRAY));
        Shares items = share(kinds, craft.needs, counts(craft, 1)), poured = pour(fluids, craft.drinks, 1);
        for (int i = 0; i < craft.needs.size() && lines.size() < LINES * 2; i++) if (items.lacks(i) > 0) lines.add(line("item", items.lacks(i), name(craft.needs.get(i))).withStyle(ChatFormatting.GOLD));
        for (int i = 0; i < craft.drinks.size(); i++) if (poured.lacks(i) > 0) lines.add(line("fluid", poured.lacks(i), craft.drinks.get(i).what().getStacks()[0].getHoverName()).withStyle(ChatFormatting.GOLD));
    }

    private static Component name(Craft.Need need) {
        ItemStack[] items = need.what().getItems();
        return items.length == 1 ? items[0].getHoverName() : line("any", items[0].getHoverName());
    }

    /** Always returns false. */
    private static boolean trouble(List<Component> lines, MutableComponent line) {
        lines.add(line.withStyle(ChatFormatting.GOLD));
        return false;
    }

    /** For display links: how much there is of everything that it needs, and how much of it a single one takes, and then whatever else is in there. */
    List<MutableComponent> stock(ServerLevel level, PrismEntity chamber) {
        List<MutableComponent> lines = new ArrayList<>();
        List<Craft> crafts = this.crafts();
        List<ItemStack> kinds = kinds(chamber.store().all());
        for (Craft craft : crafts) {
            // With only one of them it is clear what all of this is for.
            if (crafts.size() > 1) lines.add(line("stock", craft.product.getHoverName()));
            for (Craft.Need need : craft.needs) lines.add(line("stock.item", kinds.stream().filter(need.what()).mapToInt(ItemStack::getCount).sum(), need.least(), name(need)));
            List<FluidStack> fluids = drinks(craft, chamber.pools(), craft.drinks.isEmpty() ? List.of() : this.wells(level));
            for (Craft.Drink drink : craft.drinks) lines.add(line("stock.fluid", fluids.stream().filter(drink.what()).mapToInt(FluidStack::getAmount).sum(), drink.amount(), drink.what().getStacks()[0].getHoverName()));
        }
        for (ItemStack one : strange(crafts.stream().flatMap(craft -> craft.needs.stream()).toList(), chamber.store())) lines.add(PrismReadings.item(one));
        return lines;
    }

    // Making it

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        Vec3 mouth = this.ahead(level, 0);
        PrismEntity chamber = this.chamber(level);
        if (chamber == null || this.self(level, InvarBlaze.class, mouth) == null) return false;
        if (this.isStruck()) for (Craft craft : this.crafts()) if (fueled || !craft.fueled) this.due.put(craft.id(), this.possible(level, craft, chamber));
        this.due.values().removeIf(left -> left <= 0);
        if (this.ticks >= 0) {
            // Several blazes in a network work that many times as fast.
            for (int i = 0; i < this.pace() && this.ticks >= 0; i++) this.etch(level, chamber, fueled);
            return true;
        }
        if (!this.fresh.isEmpty()) {
            if (level.getGameTime() % 4 == 0) this.deliver(this.goal(level));
        } else if (this.isStruck() || (this.isSignaled() || !this.due.isEmpty()) && level.getGameTime() % (LOOK / 2) == 0) this.begin(level, chamber, fueled);
        return true;
    }

    private void begin(ServerLevel level, PrismEntity chamber, boolean fueled) {
        List<Craft> crafts = this.crafts();
        Goal goal = this.goal(level);
        if (goal == null || goal.items == null) {
            this.due.clear();
            return;
        }
        for (int i = 0; i < crafts.size(); i++) {
            int which = Math.floorMod(this.turn + i, crafts.size());
            Craft craft = crafts.get(which);
            if (craft.fueled && !fueled) continue;
            int limit = this.isSignaled() ? this.batch() : this.due.getOrDefault(craft.id(), 0);
            limit = Math.min(limit, space(goal.items, craft.product, craft.product.getCount() * limit) / craft.product.getCount());
            if (limit <= 0) continue;
            int times = Math.min(limit, this.possible(level, craft, chamber));
            if (times <= 0) {
                // What it was meant for is gone.
                this.due.remove(craft.id());
                continue;
            }
            this.turn = which + 1;
            this.current = craft.id();
            this.times = times;
            this.ticks = 0;
            this.product = craft.product.copy();
            this.aim(goal);
            this.wells = this.source(level, craft, chamber, times);
            this.sign = level.random.nextInt(InvarRune.SIGNS);
            this.spread();
            play(level, this.ahead(level, 0), Content.INVAR_JOIN.get(), 1, 0.9F);
            return;
        }
    }

    private void aim(Goal goal) {
        this.block = goal.block;
        this.spot = goal.at;
        this.face = goal.face;
    }

    /** The tanks that it needs for that, as far as there is not enough in the chamber. */
    private List<BlockPos> source(ServerLevel level, Craft craft, PrismEntity chamber, int times) {
        List<BlockPos> source = new ArrayList<>();
        for (Craft.Drink drink : craft.drinks) {
            int lacks = drink.amount() * times - chamber.pools().count(drink.what());
            for (Well well : this.wells(level)) {
                int some = lacks <= 0 ? 0 : draw(well, drink, lacks, IFluidHandler.FluidAction.SIMULATE).getAmount();
                if (some <= 0) continue;
                lacks -= some;
                source.add(well.pos);
            }
        }
        return source;
    }

    private void etch(ServerLevel level, PrismEntity chamber, boolean fueled) {
        this.ticks++;
        Vec3 at = SubLevels.outside(level, this.block, this.spot);
        if (this.ticks == THERE) play(level, at, Content.INVAR_CARVE.get(), 1.1F, 1);
        if (this.ticks > THERE && this.ticks < DONE) {
            Goal goal = this.goal(level);
            // Either of them may move along, and then it goes on with the next inventory. Nothing is used up before it is done.
            if (goal == null || goal.items == null) {
                this.fizzle(level, at);
                return;
            }
            if (!goal.block.equals(this.block) || this.ticks % 3 == 0 && goal.at.distanceTo(this.spot) > 0.02) {
                this.aim(goal);
                this.spread();
            }
        }
        if (this.ticks == DONE) this.finish(level, chamber, fueled, at);
        if (this.ticks < END) return;
        this.ticks = -1;
        this.spread();
    }

    private void fizzle(ServerLevel level, Vec3 at) {
        this.ticks = -1;
        this.current = null;
        this.spread();
        play(level, at, SoundEvents.FIRE_EXTINGUISH, 0.6F, 1.4F);
    }

    /** All of it in a single tick. */
    private void finish(ServerLevel level, PrismEntity chamber, boolean fueled, Vec3 at) {
        Craft craft = this.crafts().stream().filter(one -> one.id().equals(this.current)).findFirst().orElse(null);
        Goal goal = this.goal(level);
        PrismStore store = chamber.store();
        PrismPools pools = chamber.pools();
        if (craft == null || craft.fueled && !fueled || goal == null || goal.items == null) {
            this.fizzle(level, at);
            return;
        }
        // Whatever comes out of a tank is in the chamber from then on, even if there is not enough of something else.
        for (Craft.Drink drink : craft.drinks) for (Well well : this.wells(level)) pools.add(draw(well, drink, drink.amount() * this.times - pools.count(drink.what()), IFluidHandler.FluidAction.EXECUTE));
        int times = most(craft, kinds(store.all()), pools.all(), this.times);
        if (times <= 0) {
            this.fizzle(level, at);
            return;
        }
        this.make(level, craft, store, pools, times);
        this.due.computeIfPresent(craft.id(), (id, left) -> left - times);
        this.current = null;
        this.stale = true;
        this.pylon().setChanged();
        this.deliver(goal);
        play(level, at, Content.INVAR_ETCHED.get(), 1.2F, 1);
        play(level, at, SoundEvents.ITEM_PICKUP, 0.5F, 0.8F);
    }

    private void make(ServerLevel level, Craft craft, PrismStore store, PrismPools pools, int times) {
        List<ItemStack> kinds = kinds(store.all());
        Shares shares = share(kinds, craft.needs, counts(craft, times));
        List<Deque<ItemStack>> given = new ArrayList<>();
        for (int need = 0; need < craft.needs.size(); need++) {
            Craft.Need one = craft.needs.get(need);
            Deque<ItemStack> taken = new ArrayDeque<>();
            given.add(taken);
            for (int kind = 0; kind < kinds.size() && one.use() != Craft.Use.KEPT; kind++) {
                ItemStack like = kinds.get(kind);
                if (shares.given(kind, need) <= 0) continue;
                for (ItemStack stack : store.take(there -> ItemStack.isSameItemSameComponents(there, like), shares.given(kind, need))) {
                    if (one.use() == Craft.Use.WORN) {
                        stack.hurtAndBreak(one.count() * times, level, null, item -> {
                        });
                        if (!stack.isEmpty()) store.add(stack);
                    } else while (!stack.isEmpty()) taken.add(stack.split(1));
                }
            }
        }
        List<FluidStack> fluids = new ArrayList<>(pools.all().stream().map(FluidStack::copy).toList());
        Shares poured = pour(fluids, craft.drinks, times);
        for (int kind = 0; kind < fluids.size(); kind++) {
            FluidStack like = fluids.get(kind);
            int sum = 0;
            for (int drink = 0; drink < craft.drinks.size(); drink++) sum += poured.given(kind, drink);
            if (sum > 0) pools.take(there -> FluidStack.isSameFluidSameComponents(there, like), sum);
        }
        Craft.Yield yield = new Craft.Yield(new ArrayList<>(), new ArrayList<>());
        for (int i = 0; i < times; i++) craft.make(level, given, yield);
        for (ItemStack made : yield.made()) add(this.fresh, made);
        // Something like a tool that is needed again stays here.
        for (ItemStack rest : yield.rest()) {
            if (rest.isEmpty()) continue;
            if (craft.needs.stream().anyMatch(need -> need.what().test(rest))) store.add(rest);
            else add(this.fresh, rest);
        }
    }

    /** Puts it in there, as far as there is room. */
    private void deliver(@Nullable Goal goal) {
        if (goal == null || goal.items == null || this.fresh.isEmpty()) return;
        List<ItemStack> left = new ArrayList<>();
        for (ItemStack stack : this.fresh) {
            // Some only take a single stack at a time.
            while (!stack.isEmpty()) {
                ItemStack some = stack.split(stack.getMaxStackSize());
                int count = some.getCount();
                ItemStack rest = ItemHandlerHelper.insertItemStacked(goal.items, some, false);
                if (rest.isEmpty()) continue;
                stack.grow(rest.getCount());
                if (rest.getCount() == count) {
                    left.add(stack.isEmpty() ? rest : stack);
                    break;
                }
            }
        }
        this.fresh.clear();
        this.fresh.addAll(left);
        this.pylon().setChanged();
        this.stale = true;
    }

    @Override
    public boolean pause(ServerLevel level, boolean free) {
        this.due.clear();
        this.current = null;
        return super.pause(level, free);
    }

    // What it carries

    private void spill(ServerLevel level) {
        BlockPos pos = this.pos();
        for (ItemStack stack : this.fresh) while (!stack.isEmpty()) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack.split(stack.getMaxStackSize()));
        this.fresh.clear();
    }

    @Override
    public void end(ServerLevel level) {
        super.end(level);
        this.spill(level);
    }

    @Override
    public void forgetLoads() {
        super.forgetLoads();
        this.fresh.clear();
    }

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        super.save(tag, registries);
        ListTag fresh = new ListTag();
        // There may be more of one kind than fits into a stack.
        for (ItemStack stack : this.fresh) for (int left = stack.getCount(); left > 0; left -= stack.getMaxStackSize()) fresh.add(stack.copyWithCount(Math.min(left, stack.getMaxStackSize())).save(registries));
        tag.put(FRESH, fresh);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        super.load(tag, registries);
        this.fresh.clear();
        for (Tag stack : tag.getList(FRESH, Tag.TAG_COMPOUND)) ItemStack.parse(registries, stack).ifPresent(one -> add(this.fresh, one));
    }
}
