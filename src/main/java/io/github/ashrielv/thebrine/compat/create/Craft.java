package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.Create;
import com.simibubi.create.content.fluids.potion.PotionFluidHandler;
import com.simibubi.create.content.fluids.transfer.FillingRecipe;
import com.simibubi.create.content.fluids.transfer.GenericItemFilling;
import com.simibubi.create.content.kinetics.deployer.ItemApplicationRecipe;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import com.simibubi.create.content.processing.recipe.StandardProcessingRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedRecipe;
import io.github.ashrielv.thebrine.prism.PrismStore;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.fluids.crafting.DataComponentFluidIngredient;
import net.neoforged.neoforge.fluids.crafting.FluidIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** One recipe as an invar blaze sees it: all that goes into it at once, no matter how many machines, steps and loops that would take elsewhere, and what comes out. */
final class Craft {
    /** What happens to it: it becomes a part of the result, it only wears off a little, or nothing. */
    enum Use {
        SPENT, WORN, KEPT
    }

    /** @param count how many of them, or how often it wears off */
    record Need(Ingredient what, int count, Use use) {
        /** How many there have to be for a single one. */
        int least() {
            return this.use == Use.SPENT ? this.count : 1;
        }

        /** @param might how many times as much as usual fits in there. The room for them: a slot for each place in the grid and for each round of an assembly line, and in each of these a whole stack. */
        PrismStore.Shelf shelf(int might) {
            return new PrismStore.Shelf(this.what, this.use == Use.SPENT ? this.least() * might : this.least(), this.use == Use.SPENT ? Arrays.stream(this.what.getItems()).mapToInt(ItemStack::getMaxStackSize).reduce(1, Math::max) : 1);
        }
    }

    record Drink(FluidIngredient what, int amount) {
    }

    /** What comes out, and what is left of what went in, such as an empty bucket. */
    record Yield(List<ItemStack> made, List<ItemStack> rest) {
    }

    interface Maker {
        /** @param given for each of the needs, everything that is there of it, one by one. It takes out what it needs for a single one. */
        void make(ServerLevel level, List<Deque<ItemStack>> given, Yield yield);
    }

    /** All kinds of recipes of Create that only ask for ingredients. */
    private static final Set<AllRecipeTypes> BASIC = Set.of(AllRecipeTypes.MIXING, AllRecipeTypes.COMPACTING, AllRecipeTypes.PRESSING, AllRecipeTypes.DEPLOYING, AllRecipeTypes.ITEM_APPLICATION, AllRecipeTypes.FILLING);

    final RecipeHolder<?> recipe;
    /** Whether that takes more than a crafting table. */
    final boolean fueled;
    final List<Need> needs = new ArrayList<>();
    final List<Drink> drinks = new ArrayList<>();
    final ItemStack product;
    /** What EMI and JEI call it. */
    final ResourceLocation picture;
    Maker maker;

    Craft(RecipeHolder<?> recipe, boolean fueled, ItemStack product) {
        this(recipe, fueled, product, recipe.id());
    }

    Craft(RecipeHolder<?> recipe, boolean fueled, ItemStack product, ResourceLocation picture) {
        this.picture = picture;
        this.recipe = recipe;
        this.fueled = fueled;
        this.product = product.copy();
    }

    ResourceLocation id() {
        return this.recipe.id();
    }

    void make(ServerLevel level, List<Deque<ItemStack>> given, Yield yield) {
        this.maker.make(level, given, yield);
    }

    // Finding them

    /** All that make any of these, those for a crafting table first. On clients and on servers they are in the same order. */
    static List<Craft> all(Level level, List<ItemStack> targets) {
        List<Craft> crafts = new ArrayList<>();
        if (targets.isEmpty()) return crafts;
        Set<Item> items = targets.stream().map(ItemStack::getItem).collect(Collectors.toSet());
        for (RecipeHolder<?> holder : level.getRecipeManager().getRecipes()) {
            Craft craft = read(level, holder, items);
            if (craft != null && craft.needs.stream().noneMatch(need -> need.what.hasNoItems()) && !craft.isIdle()) crafts.add(craft);
        }
        for (ItemStack target : targets) {
            List<Craft> more = new ArrayList<>(Workshop.of(level, target));
            Craft filled = fill(level, target);
            if (filled != null) more.add(filled);
            for (Craft craft : more) if (crafts.stream().noneMatch(other -> other.id().equals(craft.id()))) crafts.add(craft);
        }
        crafts.sort(Comparator.comparing((Craft craft) -> craft.fueled).thenComparing(Craft::id));
        return crafts;
    }

    /** Those of them that make this. */
    static List<Craft> of(List<Craft> crafts, ItemStack target) {
        List<Craft> right = crafts.stream().filter(craft -> craft.product.is(target.getItem())).toList(), same = right.stream().filter(craft -> ItemStack.isSameItemSameComponents(craft.product, target)).toList();
        // Somebody who wants the one with a certain color does not want the others.
        return same.isEmpty() ? right : same;
    }

    @Nullable
    private static Craft read(Level level, RecipeHolder<?> holder, Set<Item> items) {
        Recipe<?> recipe = holder.value();
        RecipeType<?> type = recipe.getType();
        HolderLookup.Provider registries = level.registryAccess();
        if (recipe instanceof CraftingRecipe crafting) {
            boolean mechanical = type == AllRecipeTypes.MECHANICAL_CRAFTING.getType();
            // Special ones, such as those for fireworks, do not say what they need.
            if (!mechanical && (type != RecipeType.CRAFTING || crafting.isSpecial())) return null;
            ItemStack product = crafting.getResultItem(registries);
            return items.contains(product.getItem()) ? table(level, holder, crafting, mechanical, product) : null;
        }
        if (recipe instanceof SequencedAssemblyRecipe sequence) return !sequence.resultPool.isEmpty() && items.contains(sequence.getResultItem(registries).getItem()) ? sequence(holder, sequence) : null;
        if (!(recipe instanceof ProcessingRecipe<?, ?> process) || BASIC.stream().noneMatch(basic -> type == basic.getType())) return Workshop.find(level, holder, items);
        List<ProcessingOutput> outputs = process.getRollableResults();
        // There is nowhere to put a fluid.
        if (outputs.isEmpty() || !items.contains(outputs.getFirst().getStack().getItem()) || !process.getFluidResults().isEmpty()) return null;
        return process(holder, process, outputs);
    }

    /** Some only clean something, so that in the end there is what was there before. */
    private boolean isIdle() {
        List<Need> spent = this.needs.stream().filter(need -> need.use == Use.SPENT).toList();
        return spent.size() == 1 && spent.getFirst().what.test(this.product);
    }

    void need(Ingredient what, int count, Use use) {
        for (int i = 0; i < this.needs.size(); i++) {
            Need need = this.needs.get(i);
            if (need.use != use || !isSame(need.what, what)) continue;
            this.needs.set(i, new Need(need.what, need.count + count, use));
            return;
        }
        this.needs.add(new Need(what, count, use));
    }

    /** Which of the needs this is. */
    int find(Ingredient what) {
        for (int i = 0; i < this.needs.size(); i++) if (isSame(this.needs.get(i).what, what)) return i;
        return -1;
    }

    private static boolean isSame(Ingredient one, Ingredient other) {
        if (one.equals(other)) return true;
        ItemStack[] these = one.getItems(), those = other.getItems();
        if (these.length != those.length) return false;
        for (int i = 0; i < these.length; i++) if (!ItemStack.isSameItemSameComponents(these[i], those[i])) return false;
        return true;
    }

    void drink(SizedFluidIngredient fluid, int times) {
        for (int i = 0; i < this.drinks.size(); i++) {
            Drink drink = this.drinks.get(i);
            if (!drink.what.equals(fluid.ingredient())) continue;
            this.drinks.set(i, new Drink(drink.what, drink.amount + fluid.amount() * times));
            return;
        }
        this.drinks.add(new Drink(fluid.ingredient(), fluid.amount() * times));
    }

    /** Something that a machine or a hand holds while it works: a tool wears off, and everything else stays as it is. */
    void hold(Ingredient what, int wear) {
        boolean wears = wear > 0 && Arrays.stream(what.getItems()).anyMatch(ItemStack::isDamageableItem);
        this.need(what, wears ? wear : 1, wears ? Use.WORN : Use.KEPT);
    }

    /** What a deployer would hold in its hand. */
    private void hold(ItemApplicationRecipe application, int times) {
        Ingredient held = application.getRequiredHeldItem();
        this.need(held, times, application.shouldKeepHeldItem() ? Use.KEPT : Arrays.stream(held.getItems()).allMatch(ItemStack::isDamageableItem) ? Use.WORN : Use.SPENT);
    }

    // Kinds of them

    @Nullable
    private static Craft table(Level level, RecipeHolder<?> holder, CraftingRecipe recipe, boolean mechanical, ItemStack product) {
        List<Ingredient> grid = recipe.getIngredients();
        if (grid.stream().allMatch(Ingredient::isEmpty)) return null;
        int width = recipe instanceof ShapedRecipe shaped ? shaped.getWidth() : Math.min(3, grid.size()), height = (grid.size() + width - 1) / width;
        Craft craft = new Craft(holder, mechanical, product);
        for (Ingredient one : grid) if (!one.isEmpty()) craft.need(one, 1, Use.SPENT);
        int[] places = new int[width * height];
        List<ItemStack> sample = new ArrayList<>();
        for (int i = 0; i < places.length; i++) {
            places[i] = i < grid.size() && !grid.get(i).isEmpty() ? craft.find(grid.get(i)) : -1;
            if (places[i] >= 0 && grid.get(i).hasNoItems()) return null;
            sample.add(places[i] < 0 ? ItemStack.EMPTY : grid.get(i).getItems()[0].copyWithCount(1));
        }
        // Some want more than their ingredients.
        if (!mechanical && !recipe.matches(CraftingInput.of(width, height, sample), level)) return null;
        craft.maker = (server, given, yield) -> {
            List<ItemStack> items = new ArrayList<>();
            for (int place : places) items.add(place < 0 ? ItemStack.EMPTY : given.get(place).removeFirst());
            CraftingInput input = CraftingInput.of(width, height, items);
            ItemStack made = mechanical || recipe.matches(input, server) ? recipe.assemble(input, server.registryAccess()) : ItemStack.EMPTY;
            // It gives back whatever it cannot use after all.
            if (made.isEmpty()) yield.rest.addAll(items);
            else {
                yield.made.add(made);
                yield.rest.addAll(recipe.getRemainingItems(input));
            }
        };
        return craft;
    }

    /** Spouts also fill buckets, bottles and whatever else holds a fluid, and there are no recipes for those. Create only makes them up for EMI and JEI, and this does the same. */
    @Nullable
    private static Craft fill(Level level, ItemStack target) {
        ItemStack full = target.copyWithCount(1), empty = new ItemStack(Items.GLASS_BOTTLE);
        FluidStack fluid;
        ResourceLocation id, picture = Create.asResource("potions");
        if (PotionFluidHandler.isPotionItem(full)) {
            fluid = PotionFluidHandler.getFluidFromPotionItem(full);
            ResourceLocation item = BuiltInRegistries.ITEM.getKey(full.getItem());
            String potion = full.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).potion().flatMap(Holder::unwrapKey).map(key -> key.location().toString().replace(':', '/')).orElse("custom");
            id = picture.withPath("potions/%s/%s/%s".formatted(item.getNamespace(), item.getPath(), potion));
        } else {
            IFluidHandlerItem tank = full.getCapability(Capabilities.FluidHandler.ITEM);
            if (tank == null || tank.getTanks() != 1 || tank.getFluidInTank(0).getAmount() < Math.max(tank.getTankCapacity(0), 1)) return null;
            fluid = tank.drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE);
            empty = tank.getContainer().copy();
            if (fluid.isEmpty() || empty.isEmpty()) return null;
            ResourceLocation item = BuiltInRegistries.ITEM.getKey(empty.getItem()), what = BuiltInRegistries.FLUID.getKey(fluid.getFluid());
            id = picture = picture.withPath("fill_%s_%s_with_%s_%s".formatted(item.getNamespace(), item.getPath(), what.getNamespace(), what.getPath()));
        }
        // A spout has to be able to do that, out of something that is the same for everybody.
        if (!ItemStack.isSameItemSameComponents(empty, new ItemStack(empty.getItem())) || !GenericItemFilling.canItemBeFilled(level, empty) || GenericItemFilling.getRequiredAmountForItem(level, empty, fluid.copy()) != fluid.getAmount()
                || !ItemStack.isSameItemSameComponents(GenericItemFilling.fillItem(level, fluid.getAmount(), empty.copy(), fluid.copy()), target)) return null;
        FillingRecipe recipe = new StandardProcessingRecipe.Builder<>(FillingRecipe::new, id).withItemIngredients(Ingredient.of(empty.getItem()))
                .withFluidIngredients(new SizedFluidIngredient(DataComponentFluidIngredient.of(false, fluid), fluid.getAmount())).withSingleItemOutput(target.copyWithCount(1)).build();
        return process(new RecipeHolder<>(id, recipe), recipe, recipe.getRollableResults(), picture);
    }

    static Craft process(RecipeHolder<?> holder, ProcessingRecipe<?, ?> recipe, List<ProcessingOutput> outputs) {
        return process(holder, recipe, outputs, holder.id());
    }

    private static Craft process(RecipeHolder<?> holder, ProcessingRecipe<?, ?> recipe, List<ProcessingOutput> outputs, ResourceLocation picture) {
        Craft craft = new Craft(holder, true, outputs.getFirst().getStack(), picture);
        if (recipe instanceof ItemApplicationRecipe application) {
            craft.need(application.getProcessedItem(), 1, Use.SPENT);
            craft.hold(application, 1);
        } else for (Ingredient one : recipe.getIngredients()) craft.need(one, 1, Use.SPENT);
        for (SizedFluidIngredient fluid : recipe.getFluidIngredients()) craft.drink(fluid, 1);
        craft.maker = (level, given, yield) -> {
            craft.spend(given, yield);
            for (ProcessingOutput output : outputs) yield.made.add(output.rollOutput(level.random));
        };
        return craft;
    }

    /** All that the steps ask for, as many times as they are repeated. */
    private static Craft sequence(RecipeHolder<?> holder, SequencedAssemblyRecipe recipe) {
        Craft craft = new Craft(holder, true, recipe.resultPool.getFirst().getStack());
        craft.need(recipe.getIngredient(), 1, Use.SPENT);
        for (SequencedRecipe<?> step : recipe.getSequence()) {
            if (step.getRecipe() instanceof ItemApplicationRecipe application) {
                craft.hold(application, recipe.getLoops());
                continue;
            }
            if (Workshop.step(craft, step.getRecipe(), recipe.getLoops())) continue;
            List<Ingredient> items = new ArrayList<>();
            List<SizedFluidIngredient> fluids = new ArrayList<>();
            step.getAsAssemblyRecipe().addAssemblyIngredients(items);
            step.getAsAssemblyRecipe().addAssemblyFluidIngredients(fluids);
            for (Ingredient item : items) craft.need(item, recipe.getLoops(), Use.SPENT);
            for (SizedFluidIngredient fluid : fluids) craft.drink(fluid, recipe.getLoops());
        }
        craft.maker = (level, given, yield) -> {
            craft.spend(given, yield);
            yield.made.add(roll(recipe.resultPool, level.random));
        };
        return craft;
    }

    /** It fails as often as it would on a belt. */
    private static ItemStack roll(List<ProcessingOutput> pool, RandomSource random) {
        float number = random.nextFloat() * (float) pool.stream().mapToDouble(ProcessingOutput::getChance).sum();
        for (ProcessingOutput output : pool) {
            number -= output.getChance();
            if (number < 0) return output.getStack().copy();
        }
        return ItemStack.EMPTY;
    }

    void spend(List<Deque<ItemStack>> given, Yield yield) {
        for (int i = 0; i < this.needs.size(); i++) {
            if (this.needs.get(i).use != Use.SPENT) continue;
            for (int j = 0; j < this.needs.get(i).count; j++) {
                ItemStack spent = given.get(i).removeFirst();
                if (spent.hasCraftingRemainingItem()) yield.rest.add(spent.getCraftingRemainingItem());
            }
        }
    }
}
