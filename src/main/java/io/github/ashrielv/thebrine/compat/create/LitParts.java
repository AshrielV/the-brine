package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.api.schematic.requirement.SchematicRequirementRegistries;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import io.github.ashrielv.thebrine.Content;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/** Pylons with a fire in them have no items, so schematics have to be told what they are made of. */
public final class LitParts {
    private LitParts() {
    }

    public static void register(FMLCommonSetupEvent event) {
        ItemRequirement pylon = new ItemRequirement(ItemRequirement.ItemUseType.CONSUME, Content.BLAZE_PYLON_ITEM.get());
        SchematicRequirementRegistries.BLOCKS.register(Content.LIT_PYLON.get(), (state, entity) -> pylon);
        SchematicRequirementRegistries.BLOCKS.register(Content.SOUL_LIT_PYLON.get(), (state, entity) -> pylon);
    }
}
