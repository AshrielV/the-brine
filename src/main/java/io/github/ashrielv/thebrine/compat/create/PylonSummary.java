package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.foundation.item.ItemDescription;
import com.simibubi.create.foundation.item.TooltipModifier;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.compat.Tethers;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.pet.Soul;
import net.createmod.catnip.lang.FontHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.function.Function;
import io.github.ashrielv.thebrine.kindle.Sparkling;

/** What a pylon does, behind the shift key like everything of Create. It depends on who is in there. Only on clients. */
public final class PylonSummary {
    public static final String PRISM = "the_brine.prism.summary";

    private PylonSummary() {
    }

    public static void register() {
        TooltipModifier.REGISTRY.register(Content.BLAZE_PYLON_ITEM.get(), event -> {
            ItemDescription summary = of(event.getItemStack());
            if (summary == null) return;
            // Below the name of the blaze and how to let it out, if there is one.
            int line = event.getItemStack().has(Content.SOUL.get()) ? 3 : 1;
            event.getToolTip().addAll(Math.min(line, event.getToolTip().size()), summary.getCurrentLines());
        });
        describe(Content.BLAZE_PRISM_ITEM.get(), PRISM);
        describe(Content.BLAZE_HOOD_ITEM.get(), Tethers.isLoaded() ? "the_brine.hood.summary" : "the_brine.hood.bare");
        describe(Content.COMBINERATOR_ITEM.get(), Tethers.isLoaded() ? "the_brine.combinerator.summary" : "the_brine.combinerator.bare");
        describe(Content.CAGED_PIPE_ITEM.get(), "the_brine.pipe.summary");
        describe(Content.COILED_PIPE_ITEM.get(), "the_brine.coil.summary");
        describe(Content.FOOLGLASS_ITEM.get(), stack -> !Tethers.isLoaded() ? "the_brine.foolglass.lamp" : Sparkling.isBlue(stack.get(Content.SOUL.get())) ? "the_brine.foolglass.soul" : "the_brine.foolglass.summary");
        describe(Content.FLICKERING_HELM_ITEM.get(), Tethers.isLoaded() ? "the_brine.helm.summary" : "the_brine.helm.lamp");
        describe(Content.BUBBLE_PYLON_ITEM.get(), "the_brine.bubble_pylon.summary");
        if (!SubLevels.isLoaded()) return;
        describe(Content.BUBBLE_CORE_ITEM.get(), "the_brine.bubble_core.summary");
        describe(Content.SEAFARERS_WAND.get(), "the_brine.wand.summary");
    }

    /** One that is always the same, right below the name. */
    public static void describe(Item item, String key) {
        describe(item, stack -> key);
    }

    private static void describe(Item item, Function<ItemStack, String> key) {
        TooltipModifier.REGISTRY.register(item, event -> {
            ItemDescription summary = ItemDescription.create(key.apply(event.getItemStack()), FontHelper.Palette.STANDARD_CREATE);
            if (summary != null) event.getToolTip().addAll(Math.min(1, event.getToolTip().size()), summary.getCurrentLines());
        });
    }

    /** It is made anew each time, as the language may be another one by now. */
    @Nullable
    public static ItemDescription of(ItemStack stack) {
        return ItemDescription.create(key(stack), FontHelper.Palette.STANDARD_CREATE);
    }

    public static String key(ItemStack stack) {
        Soul soul = stack.get(Content.SOUL.get());
        Metal metal = soul == null ? null : soul.metal();
        return "the_brine.pylon.summary." + (soul == null ? "empty" : metal == null ? "ordinary" : metal.getSerializedName());
    }
}
