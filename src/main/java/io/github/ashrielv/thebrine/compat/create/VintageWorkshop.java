package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import dev.bluephs.vintage.content.kinetics.curving_press.CurvingRecipe;
import dev.bluephs.vintage.content.kinetics.helve_hammer.HammeringRecipe;
import dev.bluephs.vintage.content.kinetics.vacuum_chamber.PressurizingRecipe;
import dev.bluephs.vintage.content.kinetics.vacuum_chamber.VacuumizingRecipe;
import dev.bluephs.vintage.infrastructure.config.VintageConfig;
import dev.bluephs.vintage.registry.VintageItems;
import dev.bluephs.vintage.registry.VintageRecipes;
import io.github.ashrielv.thebrine.mixin.SmithingTransformAccessor;
import io.github.ashrielv.thebrine.mixin.SmithingTrimAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.item.armortrim.TrimMaterials;
import net.minecraft.world.item.armortrim.TrimPatterns;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.minecraft.world.item.crafting.SmithingTrimRecipe;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Set;

/**
 * All machines of Create: Vintage Improvements. There is nowhere to put a fluid, so if one of them also makes that, it is lost.
 * Its hammer does whatever a smithing table does, and its vibrating table shakes things out of leaves. Neither of these has recipes that say what comes out.
 */
final class VintageWorkshop implements Workshop {
    private static final String MOD = "vintage";

    private static boolean isOurs(Recipe<?> recipe) {
        ResourceLocation type = BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType());
        return type != null && type.getNamespace().equals(MOD);
    }

    @Override
    @Nullable
    public Craft read(Level level, RecipeHolder<?> holder, Set<Item> items) {
        if (holder.value() instanceof SmithingTransformRecipe smithing) return items.contains(smithing.getResultItem(level.registryAccess()).getItem()) ? upgrade(level, holder, smithing) : null;
        if (!(holder.value() instanceof ProcessingRecipe<?, ?> recipe) || !isOurs(recipe)) return null;
        List<ProcessingOutput> outputs = recipe.getRollableResults();
        if (outputs.isEmpty() || !items.contains(outputs.getFirst().getStack().getItem())) return null;
        Craft craft = Craft.process(holder, recipe, outputs);
        addMore(craft, recipe, 1);
        return craft;
    }

    @Override
    public boolean add(Craft craft, ProcessingRecipe<?, ?> step, int loops) {
        if (!isOurs(step)) return false;
        // The first one is the thing on the line. Theirs only tell others about the rest in words.
        for (Ingredient one : step.getIngredients().stream().skip(1).toList()) craft.need(one, loops, Craft.Use.SPENT);
        for (SizedFluidIngredient fluid : step.getFluidIngredients()) craft.drink(fluid, loops);
        addMore(craft, step, loops);
        return true;
    }

    /** What is not among the ingredients: the head of a press, what is below the hammer, and what is in the other tank. */
    private static void addMore(Craft craft, ProcessingRecipe<?, ?> recipe, int times) {
        if (recipe instanceof CurvingRecipe curving) craft.hold(Ingredient.of(head(curving)), curving.getHeadDamage() * times);
        if (recipe instanceof HammeringRecipe hammering && hammering.getAnvilBlock() != Items.AIR) craft.hold(Ingredient.of(hammering.getAnvilBlock()), 0);
        if (recipe instanceof PressurizingRecipe pressurizing) for (SizedFluidIngredient fluid : pressurizing.getSecondaryFluidInputIngredients()) craft.drink(fluid, times);
        if (recipe instanceof VacuumizingRecipe vacuumizing) for (SizedFluidIngredient fluid : vacuumizing.getSecondaryFluidInputIngredients()) craft.drink(fluid, times);
    }

    private static Item head(CurvingRecipe recipe) {
        return switch (recipe.getMode()) {
            case 2 -> VintageItems.CONCAVE_CURVING_HEAD.get();
            case 3 -> VintageItems.W_SHAPED_CURVING_HEAD.get();
            case 4 -> VintageItems.V_SHAPED_CURVING_HEAD.get();
            case 5 -> recipe.getItemAsHead();
            default -> VintageItems.CONVEX_CURVING_HEAD.get();
        };
    }

    @Override
    public List<Craft> make(Level level, ItemStack target) {
        List<Craft> crafts = new ArrayList<>(trims(level, target));
        Craft shaken = shake(level, target);
        if (shaken != null) crafts.add(shaken);
        return crafts;
    }

    // Smithing

    private static Craft upgrade(Level level, RecipeHolder<?> holder, SmithingTransformRecipe recipe) {
        SmithingTransformAccessor parts = (SmithingTransformAccessor) recipe;
        return smith(new Craft(holder, true, recipe.getResultItem(level.registryAccess())), recipe, parts.theBrine$template(), parts.theBrine$base(), parts.theBrine$addition());
    }

    private static Craft smith(Craft craft, SmithingRecipe recipe, Ingredient template, Ingredient base, Ingredient addition) {
        List<Ingredient> parts = List.of(template, base, addition);
        for (Ingredient part : parts) if (!part.isEmpty()) craft.need(part, 1, Craft.Use.SPENT);
        int[] places = parts.stream().mapToInt(part -> part.isEmpty() ? -1 : craft.find(part)).toArray();
        craft.maker = (level, given, yield) -> {
            List<ItemStack> items = new ArrayList<>();
            for (int place : places) items.add(place < 0 ? ItemStack.EMPTY : given.get(place).removeFirst());
            SmithingRecipeInput input = new SmithingRecipeInput(items.get(0), items.get(1), items.get(2));
            ItemStack made = recipe.matches(input, level) ? recipe.assemble(input, level.registryAccess()) : ItemStack.EMPTY;
            // It gives back whatever it cannot use after all.
            if (made.isEmpty()) yield.rest().addAll(items);
            else {
                yield.made().add(made);
                for (ItemStack item : items) if (item.hasCraftingRemainingItem()) yield.rest().add(item.getCraftingRemainingItem());
            }
        };
        return craft;
    }

    /** All trims share a few recipes, so there is one for each piece of armor and each material that somebody asks for. */
    private static List<Craft> trims(Level level, ItemStack target) {
        ArmorTrim trim = target.get(DataComponents.TRIM);
        ResourceLocation material = trim == null ? null : trim.material().unwrapKey().map(key -> key.location()).orElse(null);
        if (material == null) return List.of();
        HolderLookup.Provider registries = level.registryAccess();
        List<Craft> crafts = new ArrayList<>();
        ResourceLocation item = BuiltInRegistries.ITEM.getKey(target.getItem());
        ItemStack bare = new ItemStack(target.getItem());
        for (RecipeHolder<SmithingRecipe> holder : level.getRecipeManager().getAllRecipesFor(RecipeType.SMITHING)) {
            if (!(holder.value() instanceof SmithingTrimRecipe recipe) || !recipe.isBaseIngredient(bare)) continue;
            SmithingTrimAccessor parts = (SmithingTrimAccessor) recipe;
            ItemStack[] templates = Arrays.stream(parts.theBrine$template().getItems()).filter(one -> TrimPatterns.getFromTemplate(registries, one).filter(pattern -> isSame(pattern, trim.pattern())).isPresent()).toArray(ItemStack[]::new);
            ItemStack[] additions = Arrays.stream(parts.theBrine$addition().getItems()).filter(one -> TrimMaterials.getFromIngredient(registries, one).filter(other -> isSame(other, trim.material())).isPresent()).toArray(ItemStack[]::new);
            if (templates.length == 0 || additions.length == 0) continue;
            ItemStack made = recipe.assemble(new SmithingRecipeInput(templates[0], bare, additions[0]), registries);
            if (made.isEmpty()) continue;
            ResourceLocation id = holder.id().withSuffix("/%s/%s/%s/%s".formatted(item.getNamespace(), item.getPath(), material.getNamespace(), material.getPath()));
            crafts.add(smith(new Craft(new RecipeHolder<>(id, recipe), true, made, holder.id()), recipe, Ingredient.of(templates), Ingredient.of(target.getItem()), Ingredient.of(additions)));
        }
        return crafts;
    }

    private static <T> boolean isSame(Holder<T> one, Holder<T> other) {
        return one.unwrapKey().equals(other.unwrapKey());
    }

    // Leaves

    /** What falls out of them is up to their loot, which clients do not know. So this goes by names: every tree has its sapling, all of them have sticks, and oaks have apples. */
    @Nullable
    private static Craft shake(Level level, ItemStack target) {
        List<RecipeHolder<?>> recipes = level.getRecipeManager().getRecipes().stream().filter(one -> one.value().getType() == VintageRecipes.LEAVES_VIBRATING.getType()).toList();
        if (recipes.isEmpty() || !VintageConfig.server().recipes.allowVibratingLeaves.get()) return null;
        Ingredient all = Ingredient.of(ItemTags.LEAVES);
        ItemStack[] leaves = Arrays.stream(all.getItems()).filter(leaf -> hides(leaf, target)).toArray(ItemStack[]::new);
        if (leaves.length == 0) return null;
        ResourceLocation item = BuiltInRegistries.ITEM.getKey(target.getItem()), picture = recipes.getFirst().id();
        Craft craft = new Craft(new RecipeHolder<>(picture.withSuffix("/%s/%s".formatted(item.getNamespace(), item.getPath())), recipes.getFirst().value()), true, new ItemStack(target.getItem()), picture);
        craft.need(target.is(Items.STICK) ? all : Ingredient.of(leaves), 1, Craft.Use.SPENT);
        craft.maker = (server, given, yield) -> yield.made().addAll(drops(server, given.getFirst()));
        return craft;
    }

    private static boolean hides(ItemStack leaf, ItemStack target) {
        if (target.is(Items.STICK)) return true;
        if (target.is(Items.APPLE)) return leaf.is(Items.OAK_LEAVES) || leaf.is(Items.DARK_OAK_LEAVES);
        if (target.is(Items.AZALEA)) return leaf.is(Items.AZALEA_LEAVES);
        if (target.is(Items.FLOWERING_AZALEA)) return leaf.is(Items.FLOWERING_AZALEA_LEAVES);
        ResourceLocation name = BuiltInRegistries.ITEM.getKey(leaf.getItem());
        return target.is(ItemTags.SAPLINGS) && name.getPath().endsWith("_leaves") && BuiltInRegistries.ITEM.getKey(target.getItem()).equals(name.withPath(path -> path.substring(0, path.length() - "_leaves".length()) + "_sapling"));
    }

    /** The vibrating table is as good at that as a hoe with the best fortune. */
    private static List<ItemStack> drops(ServerLevel level, Deque<ItemStack> given) {
        ItemStack hoe = new ItemStack(Items.DIAMOND_HOE);
        hoe.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE), 3);
        Block leaves = Block.byItem(given.removeFirst().getItem());
        return Block.getDrops(leaves.defaultBlockState(), level, BlockPos.ZERO, null, null, hoe);
    }
}
