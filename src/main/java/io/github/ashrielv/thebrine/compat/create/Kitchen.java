package io.github.ashrielv.thebrine.compat.create;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import vectorwing.farmersdelight.common.crafting.CuttingBoardRecipe;
import vectorwing.farmersdelight.common.crafting.ingredient.ChanceResult;

import java.util.Set;

/** The cutting board of Farmer's Delight. The knife has to be there too, and wears off. */
final class Kitchen implements Workshop {
    @Override
    @Nullable
    public Craft read(Level level, RecipeHolder<?> holder, Set<Item> items) {
        if (!(holder.value() instanceof CuttingBoardRecipe recipe)) return null;
        Ingredient whole = recipe.getIngredients().getFirst();
        // Gravel stays gravel, and sometimes there is a flint in it. Then the flint is what this is about.
        ItemStack product = recipe.getRollableResults().stream().map(ChanceResult::stack).filter(one -> !whole.test(one)).findFirst().orElse(ItemStack.EMPTY);
        if (product.isEmpty() || !items.contains(product.getItem())) return null;
        Craft craft = new Craft(holder, true, product);
        craft.need(whole, 1, Craft.Use.SPENT);
        craft.hold(recipe.getTool(), 1);
        craft.maker = (server, given, yield) -> {
            craft.spend(given, yield);
            for (ChanceResult result : recipe.getRollableResults()) yield.made().add(result.rollOutput(server.random, 0));
        };
        return craft;
    }
}
