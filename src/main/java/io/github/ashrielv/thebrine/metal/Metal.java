package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.TheBrine;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.stream.Stream;

/** The molten metals of Embers that a Flicker can take on. Found by their common tags, so the same metal from another mod works too. */
public enum Metal implements StringRepresentable {
    LEAD("lead", 0x8A76A6, 0xDACBF2, 0x453B50, 0xA08FBC),
    PLATINUM("platinum", 0x9BD8E1, 0xF4FFFF, 0x3F6A70, 0xCDEAF6),
    GOLD("gold", 0xFFC22A, 0xFFF9A6, 0x7A4A14, 0xFFED55),
    IRON("iron", 0xD63A1E, 0xFFB67A, 0x4A0C08, 0xE8542E),
    DAWNSTONE("dawnstone", 0xFF9C36, 0xFFEEB0, 0x7E3A10, 0xF8D378),
    SILVER("silver", 0xA6C6DA, 0xF6FCFF, 0x4C6470, 0xD5E1ED),
    COPPER("copper", 0xE9773F, 0xFFD2AE, 0x5A2A12, 0xD57A3F),
    TIN("tin", 0xC2CFCB, 0xF8FFFA, 0x4A4640, 0xD6DFDF),
    ZINC("zinc", 0xA6CB9C, 0xF2FFE8, 0x3F4738, 0xB5D1BA),
    ALUMINUM("aluminum", 0xF0A48C, 0xFFF1E6, 0x46495C, 0xF7D0BB),
    ELECTRUM("electrum", 0xF2E65A, 0xFFFFE0, 0x55533A, 0xFFF999),
    NICKEL("nickel", 0xD8CF9C, 0xFFFCE4, 0x48463A, 0xE6E3C0),
    BRONZE("bronze", 0xD9973A, 0xFFF0B8, 0x4E3218, 0xC78B3C),
    BRASS("brass", 0xEBC64B, 0xFFF8C4, 0x5C4A1C, 0xE3C868),
    CONSTANTAN("constantan", 0xE88A68, 0xFFE6D6, 0x5A2C20, 0xD88E78),
    INVAR("invar", 0x9CC8C2, 0xF2FFFC, 0x34484A, 0xB1D0D1),
    /** Embers calls it dwarven. */
    MITHRIL("mithril", 0xC6EE94, 0xFAFFF0, 0x454D3C, 0xC3D9AB, "dwarven_mithril"),
    URANIUM("uranium", 0x74F03E, 0xEEFFD8, 0x1F321E, 0x6CC94A);

    public static final StringRepresentable.EnumCodec<Metal> CODEC = StringRepresentable.fromEnum(Metal::values);
    /** Lava and every molten metal. Flickers feel at home in all of it. */
    public static final TagKey<Fluid> MOLTEN = TagKey.create(Registries.FLUID, TheBrine.id("molten"));

    private final String name;
    private final List<TagKey<Fluid>> fluids;
    private final List<TagKey<Item>> nuggets, ingots;
    /** The color of its fire, of the hottest part of that, and the two colors of its spawn eggs. */
    public final int flame, core, dark, light;

    /** @param others what else it is called */
    Metal(String name, int flame, int core, int dark, int light, String... others) {
        this.name = name;
        List<String> names = Stream.concat(Stream.of(name), Stream.of(others)).toList();
        this.fluids = names.stream().map(any -> TagKey.create(Registries.FLUID, ResourceLocation.fromNamespaceAndPath("c", "molten_" + any))).toList();
        this.nuggets = names.stream().map(any -> TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "nuggets/" + any))).toList();
        this.ingots = names.stream().map(any -> TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "ingots/" + any))).toList();
        this.flame = flame;
        this.core = core;
        this.dark = dark;
        this.light = light;
    }

    @Override
    public String getSerializedName() {
        return this.name;
    }

    public Component molten() {
        return Component.translatable("the_brine.molten." + this.name);
    }

    public boolean is(FluidState state) {
        for (TagKey<Fluid> fluid : this.fluids) if (state.is(fluid)) return true;
        return false;
    }

    @Nullable
    public static Metal of(FluidState state) {
        if (state.isEmpty()) return null;
        for (Metal metal : values()) if (metal.is(state)) return metal;
        return null;
    }

    /** The metal in this bucket, if it is one. */
    @Nullable
    public static Metal in(ItemStack stack) {
        return stack.getItem() instanceof BucketItem bucket ? of(bucket.content.defaultFluidState()) : null;
    }

    /** How much one piece of this heals somebody of this metal: a nugget 1, an ingot as much as the nine nuggets in it, and a bucket everything. */
    public float healing(ItemStack stack) {
        if (this.nuggets.stream().anyMatch(stack::is)) return 1;
        if (this.ingots.stream().anyMatch(stack::is)) return 9;
        return in(stack) == this ? Float.MAX_VALUE : 0;
    }
}
