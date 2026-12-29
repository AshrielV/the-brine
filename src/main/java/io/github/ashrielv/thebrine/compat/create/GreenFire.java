package io.github.ashrielv.thebrine.compat.create;

import io.github.ashrielv.thebrine.TheBrine;
import net.createmod.catnip.render.SpriteShiftEntry;
import net.createmod.catnip.render.SpriteShifter;
import net.minecraft.resources.ResourceLocation;

/** The flame around an irradiated blaze burner that has something on top of it. Only clients need it. */
public final class GreenFire {
    /** From the picture in the model of that flame to ours. */
    public static final SpriteShiftEntry FLAME = SpriteShifter.get(ResourceLocation.fromNamespaceAndPath("create", "block/blaze_burner_flame"), TheBrine.id("block/irradiated_flame"));

    private GreenFire() {
    }

    /** Has to happen before the pictures of the blocks are put together, or it stays without one. */
    static void load() {
    }
}
