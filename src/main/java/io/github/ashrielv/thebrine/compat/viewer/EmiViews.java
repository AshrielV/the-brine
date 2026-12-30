package io.github.ashrielv.thebrine.compat.viewer;

import com.simibubi.create.content.fluids.transfer.FillingRecipe;
import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.EmiDragDropHandler;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.neoforge.NeoForgeEmiStack;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** The recipes of EMI, and what one can drag out of its list. Only loaded while EMI is there. */
@EmiEntrypoint
public final class EmiViews implements EmiPlugin {
    private static final ResourceLocation FILLING = ResourceLocation.fromNamespaceAndPath("create", "filling");

    @Override
    public void register(EmiRegistry registry) {
        if (CreateMod.isLoaded()) Window.register(registry);
    }

    static Map<ResourceLocation, RecipeViews.View> of(ItemStack product, List<Etcher.Option> options) {
        Map<ResourceLocation, RecipeViews.View> views = new HashMap<>();
        for (Etcher.Option option : options) {
            EmiRecipe recipe = find(option.picture());
            // Those that nobody has written down have another name wherever they are made up. All potions even share one.
            boolean filled = FILLING.equals(BuiltInRegistries.RECIPE_TYPE.getKey(option.recipe().value().getType()));
            if (filled && (recipe == null || !makes(recipe, product))) recipe = filling(product);
            if (recipe != null) views.put(option.picture(), new Sheet(recipe.getDisplayWidth(), recipe.getDisplayHeight(), recipe::addWidgets));
            else if (filled) views.put(option.picture(), Poured.of(option, product));
        }
        return views;
    }

    /** What EMI only knows from JEI, such as nearly everything of Create, has a longer name there. */
    @Nullable
    private static EmiRecipe find(ResourceLocation id) {
        EmiRecipe recipe = EmiApi.getRecipeManager().getRecipe(id);
        return recipe != null ? recipe : EmiApi.getRecipeManager().getRecipe(ResourceLocation.fromNamespaceAndPath("jei", "/" + id.getNamespace() + "/" + id.getPath()));
    }

    private static boolean makes(EmiRecipe recipe, ItemStack product) {
        return recipe.getOutputs().stream().anyMatch(made -> ItemStack.isSameItemSameComponents(made.getItemStack(), product));
    }

    @Nullable
    private static EmiRecipe filling(ItemStack product) {
        for (EmiRecipe recipe : EmiApi.getRecipeManager().getRecipesByOutput(EmiStack.of(product))) if (recipe.getCategory().getId().getPath().contains("filling") && makes(recipe, product)) return recipe;
        return null;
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

    /** Since all potions share a name, EMI only keeps the first one that comes from JEI. The others get a plain picture. Only loaded with Create. */
    private static final class Poured {
        static Sheet of(Etcher.Option option, ItemStack product) {
            FillingRecipe recipe = (FillingRecipe) option.recipe().value();
            return new Sheet(128, 34, sheet -> {
                sheet.addSlot(EmiIngredient.of(recipe.getIngredients().getFirst()), 16, 8);
                sheet.addSlot(NeoForgeEmiStack.of(recipe.getFluidIngredients().getFirst().getFluids()[0]), 36, 8);
                sheet.addTexture(EmiTexture.EMPTY_ARROW, 58, 9);
                sheet.addSlot(EmiStack.of(product), 86, 4).large(true);
            });
        }
    }

    private static final class Sheet implements RecipeViews.View, WidgetHolder {
        private final int width, height;
        private final List<Widget> widgets = new ArrayList<>();

        Sheet(int width, int height, Consumer<WidgetHolder> what) {
            this.width = width;
            this.height = height;
            what.accept(this);
        }

        @Override
        public int getWidth() {
            return this.width;
        }

        @Override
        public int getHeight() {
            return this.height;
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
