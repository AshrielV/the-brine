package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.SimpleTier;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** The weapons that invar blazes pull out of molten metal for nickel blazes: a sword and an axe of each metal, of one piece. They are as good as those of iron, but last twice as long. */
public final class ForgedArms {
    private static final int USES = 500;
    private static final Map<Metal, List<DeferredItem<? extends Item>>> ALL = new EnumMap<>(Metal.class);

    private ForgedArms() {
    }

    public static void register(DeferredRegister.Items items) {
        for (Metal metal : Metal.values()) {
            TagKey<Item> ingots = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "ingots/" + metal.getSerializedName()));
            Tier tier = new SimpleTier(BlockTags.INCORRECT_FOR_IRON_TOOL, USES, 6, 2, 14, () -> Ingredient.of(ingots));
            String name = "forged_" + metal.getSerializedName();
            ALL.put(metal, List.of(
                    items.register(name + "_sword", () -> new SwordItem(tier, new Item.Properties().attributes(SwordItem.createAttributes(tier, 3, -2.4F)))),
                    items.register(name + "_axe", () -> new AxeItem(tier, new Item.Properties().attributes(AxeItem.createAttributes(tier, 6, -3.1F))))));
        }
    }

    /** The sword and the axe of this metal. */
    public static List<Item> of(Metal metal) {
        return ALL.get(metal).stream().<Item>map(DeferredItem::get).toList();
    }

    /** What it is made of, or null if it is something else. */
    @Nullable
    public static Metal metal(ItemStack stack) {
        for (Metal metal : Metal.values()) if (of(metal).stream().anyMatch(stack::is)) return metal;
        return null;
    }

    static boolean isOne(ItemStack stack) {
        return stack.is(Content.FORGED_ARMS);
    }

    /** One or the other. There is a bit of every metal in lava. */
    static ItemStack random(@Nullable Metal metal, RandomSource random) {
        Metal[] all = Metal.values();
        return of(metal == null ? all[random.nextInt(all.length)] : metal).get(random.nextInt(2)).getDefaultInstance();
    }
}
