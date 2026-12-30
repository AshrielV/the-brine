package io.github.ashrielv.thebrine.compat.viewer;

import io.github.ashrielv.thebrine.metal.Etcher;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

import java.util.List;
import java.util.Map;

/** Pictures of recipes as EMI or JEI shows them. Without either of them there are none, and whoever wants to show a recipe has to do with its name. Only for clients. */
public final class RecipeViews {
    /** One of these pictures. Its corner is the origin, also for the mouse. */
    public interface View {
        int width();

        int height();

        void draw(GuiGraphics graphics, int mouseX, int mouseY, float partialTick);

        /**
         * What it says about the thing below the mouse.
         *
         * @param left where its corner is on the screen
         * @return whether there is anything
         */
        boolean hint(GuiGraphics graphics, int left, int top, int mouseX, int mouseY);

        default void tick() {
        }
    }

    private RecipeViews() {
    }

    /** Those that there are, for all ways to make this. */
    public static Map<ResourceLocation, View> of(ItemStack product, List<Etcher.Option> options) {
        // With both of them, EMI is the one that players see.
        if (ModList.get().isLoaded("emi")) return EmiViews.of(options);
        return ModList.get().isLoaded("jei") ? JeiViews.of(product, options) : Map.of();
    }
}
