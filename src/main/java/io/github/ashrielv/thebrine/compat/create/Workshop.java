package io.github.ashrielv.thebrine.compat.create;

import com.mojang.logging.LogUtils;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

/** The machines of other mods that an invar blaze knows how to replace, as long as those mods are there. */
interface Workshop {
    /** This recipe, if it is one of theirs that makes any of these. */
    @Nullable
    Craft read(Level level, RecipeHolder<?> holder, Set<Item> items);

    /** What they can do without a recipe of their own that says so. */
    default List<Craft> make(Level level, ItemStack target) {
        return List.of();
    }

    /** Adds what a step of an assembly line needs, apart from the thing on the line. Returns whether it is one of theirs. */
    default boolean add(Craft craft, ProcessingRecipe<?, ?> step, int loops) {
        return false;
    }

    // All of them

    @Nullable
    static Craft find(Level level, RecipeHolder<?> holder, Set<Item> items) {
        return ask(shop -> shop.read(level, holder, items), null);
    }

    static List<Craft> of(Level level, ItemStack target) {
        List<Craft> all = new ArrayList<>();
        ask(shop -> {
            all.addAll(shop.make(level, target));
            return null;
        }, null);
        return all;
    }

    static boolean step(Craft craft, ProcessingRecipe<?, ?> step, int loops) {
        return ask(shop -> shop.add(craft, step, loops) ? true : null, false);
    }

    /** The first answer that there is. */
    private static <T> T ask(Function<Workshop, T> question, T nothing) {
        for (Workshop shop : List.copyOf(Open.ALL)) {
            try {
                T answer = question.apply(shop);
                if (answer != null) return answer;
            } catch (LinkageError e) {
                // Another version of that mod, which works in a different way.
                Open.LOGGER.warn("An invar blaze does not understand the recipes for {}", shop.getClass().getSimpleName(), e);
                Open.ALL.remove(shop);
            }
        }
        return nothing;
    }

    final class Open {
        private static final Logger LOGGER = LogUtils.getLogger();
        private static final List<Workshop> ALL = new java.util.concurrent.CopyOnWriteArrayList<>();

        static {
            open("vintage", () -> new VintageWorkshop());
            open("immersiveengineering", () -> new Factory());
            open("farmersdelight", () -> new Kitchen());
        }

        private static void open(String mod, Supplier<Workshop> shop) {
            if (!ModList.get().isLoaded(mod)) return;
            try {
                ALL.add(shop.get());
            } catch (LinkageError e) {
                Open.LOGGER.warn("An invar blaze does not understand the recipes of {}", mod, e);
            }
        }
    }
}
