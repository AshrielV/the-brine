package io.github.ashrielv.thebrine.compat;

import io.github.ashrielv.thebrine.TheBrine;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;

import java.util.function.BiPredicate;

/** The hats of Curios. Do not call anything in here unless {@link #LOADED}. */
public final class Curio {
    public static final boolean LOADED = ModList.get().isLoaded("curios");
    private static final String SLOT = "head";

    private Curio() {
    }

    /** As if it was in the hat slot of this one. */
    public static SlotContext worn(LivingEntity wearer) {
        return new SlotContext(SLOT, wearer, 0, false, true);
    }

    static boolean anyAttribute(ItemStack stack, LivingEntity wearer, BiPredicate<Holder<Attribute>, AttributeModifier> test) {
        return CuriosApi.getAttributeModifiers(worn(wearer), TheBrine.id("hat"), stack).entries().stream().anyMatch(entry -> test.test(entry.getKey(), entry.getValue()));
    }
}
