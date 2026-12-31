package io.github.ashrielv.thebrine.compat.viewer;

import com.simibubi.create.compat.jei.ConversionRecipe;
import com.simibubi.create.compat.jei.category.MysteriousItemConversionCategory;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.compat.CreateMod;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.compat.Tethers;
import io.github.ashrielv.thebrine.pet.Soul;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/** Which mob belongs into which block, among the mysterious conversions that Create shows. Nobody can craft that, but somebody may want to know. */
public final class Conversions {
    private Conversions() {
    }

    /** Create only has that list if there is something that shows it. */
    public static void listen(IEventBus modBus) {
        if (CreateMod.isLoaded() && ModList.get().isLoaded("jei")) modBus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(() -> Inside.add()));
    }

    private static ItemStack with(ItemStack stack, EntityType<?> kind) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(kind).toString());
        Soul.CODEC.parse(NbtOps.INSTANCE, tag).ifSuccess(soul -> stack.set(Content.SOUL.get(), soul));
        return stack;
    }

    /** Only ever loaded together with both mods. */
    private static final class Inside {
        static void add() {
            add(Content.BLAZE_PYLON_ITEM.get(), EntityType.BLAZE);
            add(Content.FOOLGLASS_ITEM.get(), Content.SPARKLING.get());
            add(Content.FLICKERING_HELM_ITEM.get(), Content.FLICKER.get());
            if (Tethers.isLoaded()) for (String name : new String[]{"blaze_tether", "blaze_seeker"}) add(BuiltInRegistries.ITEM.get(TheBrine.id(name)), Content.FLICKER.get());
            if (SubLevels.isLoaded()) add(Content.BUBBLE_CORE_ITEM.get(), Content.BRINE.get());
        }

        private static void add(Item item, EntityType<?> kind) {
            MysteriousItemConversionCategory.RECIPES.add(ConversionRecipe.create(new ItemStack(item), with(new ItemStack(item), kind)));
        }
    }
}
