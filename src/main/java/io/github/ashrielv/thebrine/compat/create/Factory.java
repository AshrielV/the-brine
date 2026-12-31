package io.github.ashrielv.thebrine.compat.create;

import blusunrize.immersiveengineering.api.crafting.AlloyRecipe;
import blusunrize.immersiveengineering.api.crafting.ArcFurnaceRecipe;
import blusunrize.immersiveengineering.api.crafting.BlueprintCraftingRecipe;
import blusunrize.immersiveengineering.api.crafting.BottlingMachineRecipe;
import blusunrize.immersiveengineering.api.crafting.IngredientWithSize;
import blusunrize.immersiveengineering.api.crafting.MetalPressRecipe;
import blusunrize.immersiveengineering.api.crafting.StackWithChance;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;

/**
 * The machines of Immersive Engineering that put things together: the alloy kiln, the arc furnace, the metal press, the bottling machine, and the workbench with its blueprints.
 * As with those of Create, whatever only turns one thing into another, such as the crusher, is not a part of this. What it makes in a crafting table does not need any of this.
 */
final class Factory implements Workshop {
    @Override
    @Nullable
    public Craft read(Level level, RecipeHolder<?> holder, Set<Item> items) {
        return switch (holder.value()) {
            case AlloyRecipe alloy -> make(holder, items, List.of(alloy.output.get()), List.of(), List.of(alloy.input0, alloy.input1));
            case ArcFurnaceRecipe arc -> {
                List<ItemStack> made = new java.util.ArrayList<>(arc.output.get());
                if (!arc.slag.get().isEmpty()) made.add(arc.slag.get());
                List<IngredientWithSize> needs = new java.util.ArrayList<>(List.of(arc.input));
                needs.addAll(arc.additives);
                yield make(holder, items, made, arc.secondaryOutputs, needs);
            }
            case MetalPressRecipe press -> {
                Craft craft = make(holder, items, List.of(press.output.get()), List.of(), List.of(press.input));
                if (craft != null) craft.hold(Ingredient.of(press.mold), 0);
                yield craft;
            }
            case BottlingMachineRecipe bottling -> {
                Craft craft = make(holder, items, bottling.output.get(), List.of(), bottling.inputs);
                if (craft != null) craft.drink(bottling.fluidInput, 1);
                yield craft;
            }
            case BlueprintCraftingRecipe blueprint -> {
                Craft craft = make(holder, items, List.of(blueprint.output.get()), List.of(), blueprint.inputs);
                if (craft != null) craft.hold(DataComponentIngredient.of(false, BlueprintCraftingRecipe.getTypedBlueprint(blueprint.blueprintCategory)), 0);
                yield craft;
            }
            default -> null;
        };
    }

    @Nullable
    private static Craft make(RecipeHolder<?> holder, Set<Item> items, List<ItemStack> made, List<StackWithChance> maybe, List<IngredientWithSize> needs) {
        // Those that come with the machine only stand for others.
        if (made.isEmpty() || made.getFirst().isEmpty() || !items.contains(made.getFirst().getItem()) || needs.stream().anyMatch(need -> need.getBaseIngredient().isEmpty())) return null;
        Craft craft = new Craft(holder, true, made.getFirst());
        for (IngredientWithSize need : needs) craft.need(need.getBaseIngredient(), need.getCount(), Craft.Use.SPENT);
        craft.maker = (level, given, yield) -> {
            craft.spend(given, yield);
            for (ItemStack one : made) yield.made().add(one.copy());
            for (StackWithChance one : maybe) if (level.random.nextFloat() < one.chance()) yield.made().add(one.stack().get().copy());
        };
        return craft;
    }
}
