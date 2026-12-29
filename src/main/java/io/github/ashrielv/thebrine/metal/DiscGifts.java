package io.github.ashrielv.thebrine.metal;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Which effect belongs to which music disc: the first disc of the game has the first effect that is good for somebody, the second the second, and so on.
 * Those that are left over are for the discs of other mods, and once there are none left, it goes on with the first one.
 */
public final class DiscGifts {
    @Nullable
    private static Map<Item, Holder<MobEffect>> gifts;

    private DiscGifts() {
    }

    /** Null if this is not a disc of its own, but something that has been made to play a song. */
    @Nullable
    public static Holder<MobEffect> of(ItemStack disc) {
        if (gifts == null) gifts = deal();
        return gifts.get(disc.getItem());
    }

    private static Map<Item, Holder<MobEffect>> deal() {
        List<Holder<MobEffect>> effects = new ArrayList<>();
        BuiltInRegistries.MOB_EFFECT.holders().filter(effect -> effect.value().getCategory() == MobEffectCategory.BENEFICIAL).forEach(effects::add);
        List<Item> discs = new ArrayList<>(), others = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) if (item.components().has(DataComponents.JUKEBOX_PLAYABLE)) (BuiltInRegistries.ITEM.getKey(item).getNamespace().equals("minecraft") ? discs : others).add(item);
        discs.addAll(others);
        Map<Item, Holder<MobEffect>> gifts = new IdentityHashMap<>();
        for (int i = 0; i < discs.size() && !effects.isEmpty(); i++) gifts.put(discs.get(i), effects.get(i % effects.size()));
        return gifts;
    }
}
