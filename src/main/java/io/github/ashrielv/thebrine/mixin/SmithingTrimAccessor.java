package io.github.ashrielv.thebrine.mixin;

import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.SmithingTrimRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** What it takes. The recipe itself only says yes or no to a single item. */
@Mixin(SmithingTrimRecipe.class)
public interface SmithingTrimAccessor {
    @Accessor("template")
    Ingredient theBrine$template();

    @Accessor("base")
    Ingredient theBrine$base();

    @Accessor("addition")
    Ingredient theBrine$addition();
}
