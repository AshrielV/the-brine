package io.github.ashrielv.thebrine.compat.viewer;

import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.EmiDragDropHandler;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.widget.Bounds;
import dev.emi.emi.api.widget.SlotWidget;
import dev.emi.emi.api.widget.Widget;
import dev.emi.emi.api.widget.WidgetHolder;
import io.github.ashrielv.thebrine.compat.CreateMod;
import io.github.ashrielv.thebrine.compat.create.EtcherScreen;
import io.github.ashrielv.thebrine.metal.Etcher;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The recipes of EMI, and what one can drag out of its list. Only loaded while EMI is there. */
@EmiEntrypoint
public final class EmiViews implements EmiPlugin {
    @Override
    public void register(EmiRegistry registry) {
        if (CreateMod.isLoaded()) Window.register(registry);
    }

    static Map<ResourceLocation, RecipeViews.View> of(List<Etcher.Option> options) {
        Map<ResourceLocation, RecipeViews.View> views = new HashMap<>();
        for (Etcher.Option option : options) {
            EmiRecipe recipe = EmiApi.getRecipeManager().getRecipe(option.id());
            if (recipe != null) views.put(option.id(), new Sheet(recipe));
        }
        return views;
    }

    /** Only loaded with Create. */
    private static final class Window {
        static void register(EmiRegistry registry) {
            registry.addDragDropHandler(EtcherScreen.class, new EmiDragDropHandler.BoundsBased<>((EtcherScreen screen) -> {
                Rect2i slot = screen.slot();
                return Map.of(new Bounds(slot.getX(), slot.getY(), slot.getWidth(), slot.getHeight()), stack -> {
                    if (!stack.getEmiStacks().isEmpty()) screen.show(stack.getEmiStacks().getFirst().getItemStack());
                });
            }));
        }
    }

    private static final class Sheet implements RecipeViews.View, WidgetHolder {
        private final EmiRecipe recipe;
        private final List<Widget> widgets = new ArrayList<>();

        Sheet(EmiRecipe recipe) {
            this.recipe = recipe;
            recipe.addWidgets(this);
        }

        @Override
        public int getWidth() {
            return this.recipe.getDisplayWidth();
        }

        @Override
        public int getHeight() {
            return this.recipe.getDisplayHeight();
        }

        @Override
        public <T extends Widget> T add(T widget) {
            this.widgets.add(widget);
            return widget;
        }

        @Override
        public int width() {
            return this.getWidth();
        }

        @Override
        public int height() {
            return this.getHeight();
        }

        @Override
        public void draw(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            for (Widget widget : this.widgets) widget.render(graphics, mouseX, mouseY, partialTick);
        }

        @Override
        public boolean hint(GuiGraphics graphics, int left, int top, int mouseX, int mouseY) {
            for (Widget widget : this.widgets) {
                if (!(widget instanceof SlotWidget slot) || slot.getStack().isEmpty() || !slot.getBounds().contains(mouseX, mouseY)) continue;
                graphics.renderComponentTooltip(Minecraft.getInstance().font, slot.getStack().getEmiStacks().getFirst().getTooltipText(), left + mouseX, top + mouseY);
                return true;
            }
            return false;
        }
    }
}
