package io.github.ashrielv.thebrine.compat.viewer;

import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.compat.CreateMod;
import io.github.ashrielv.thebrine.compat.create.EtcherScreen;
import io.github.ashrielv.thebrine.metal.Etcher;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.IFocusFactory;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The recipes of JEI, and what one can drag out of its list. Only loaded while JEI is there. */
@JeiPlugin
public final class JeiViews implements IModPlugin {
    @Nullable
    private static IJeiRuntime runtime;

    @Override
    public ResourceLocation getPluginUid() {
        return TheBrine.id("jei");
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime now) {
        runtime = now;
    }

    @Override
    public void onRuntimeUnavailable() {
        runtime = null;
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        if (CreateMod.isLoaded()) Window.register(registration);
    }

    static Map<ResourceLocation, RecipeViews.View> of(ItemStack product, List<Etcher.Option> options) {
        Map<ResourceLocation, RecipeViews.View> views = new HashMap<>();
        if (runtime == null || options.isEmpty()) return views;
        Map<ResourceLocation, ResourceLocation> kinds = new HashMap<>();
        for (Etcher.Option option : options) kinds.put(option.picture(), BuiltInRegistries.RECIPE_TYPE.getKey(option.recipe().value().getType()));
        IFocusFactory focuses = runtime.getJeiHelpers().getFocusFactory();
        IFocus<ItemStack> focus = focuses.createFocus(RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK, product);
        // The same recipe may be in several categories, as mixers and crafters know how to do what a table does. The one that is named like its type is the real one.
        Set<ResourceLocation> right = new HashSet<>();
        runtime.getRecipeManager().createRecipeCategoryLookup().limitFocus(List.of(focus)).get().forEach(category -> find(runtime.getRecipeManager(), category, focus, focuses, kinds, views, right));
        return views;
    }

    private static <T> void find(IRecipeManager recipes, IRecipeCategory<T> category, IFocus<ItemStack> focus, IFocusFactory focuses, Map<ResourceLocation, ResourceLocation> kinds, Map<ResourceLocation, RecipeViews.View> views, Set<ResourceLocation> right) {
        recipes.createRecipeLookup(category.getRecipeType()).limitFocus(List.of(focus)).get().forEach(recipe -> {
            ResourceLocation id = category.getRegistryName(recipe);
            if (id == null || !kinds.containsKey(id) || right.contains(id)) return;
            boolean same = category.getRecipeType().getUid().equals(kinds.get(id));
            if (!same && views.containsKey(id)) return;
            recipes.createRecipeLayoutDrawable(category, recipe, focuses.getEmptyFocusGroup()).ifPresent(layout -> {
                views.put(id, new Sheet(layout));
                if (same) right.add(id);
            });
        });
    }

    /** Only loaded with Create. */
    private static final class Window {
        static void register(IGuiHandlerRegistration registration) {
            registration.addGhostIngredientHandler(EtcherScreen.class, new IGhostIngredientHandler<>() {
                @Override
                public <I> List<Target<I>> getTargetsTyped(EtcherScreen screen, ITypedIngredient<I> ingredient, boolean doStart) {
                    return ingredient.getItemStack().isEmpty() ? List.of() : List.of(new Target<>() {
                        @Override
                        public Rect2i getArea() {
                            return screen.slot();
                        }

                        @Override
                        public void accept(I dropped) {
                            if (dropped instanceof ItemStack stack) screen.show(stack);
                        }
                    });
                }

                @Override
                public void onComplete() {
                }
            });
        }
    }

    private record Sheet(IRecipeLayoutDrawable<?> layout) implements RecipeViews.View {
        /** It has an edge around it. */
        private int edge() {
            return this.layout.getRect().getX() - this.layout.getRectWithBorder().getX();
        }

        @Override
        public int width() {
            return this.layout.getRectWithBorder().getWidth();
        }

        @Override
        public int height() {
            return this.layout.getRectWithBorder().getHeight();
        }

        @Override
        public void draw(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int edge = this.edge();
            this.layout.setPosition(edge, edge);
            this.layout.drawRecipe(graphics, mouseX, mouseY);
        }

        @Override
        public boolean hint(GuiGraphics graphics, int left, int top, int mouseX, int mouseY) {
            int edge = this.edge();
            this.layout.setPosition(left + edge, top + edge);
            if (this.layout.getSlotUnderMouse(left + mouseX, top + mouseY).isEmpty()) return false;
            this.layout.drawOverlays(graphics, left + mouseX, top + mouseY);
            return true;
        }

        @Override
        public void tick() {
            this.layout.tick();
        }
    }
}
