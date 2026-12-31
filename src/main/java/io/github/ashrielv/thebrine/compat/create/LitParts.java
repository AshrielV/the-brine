package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.api.contraption.BlockMovementChecks;
import com.simibubi.create.api.schematic.requirement.SchematicRequirementRegistries;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.hood.BlazeHood;
import io.github.ashrielv.thebrine.pet.BlazePylon;
import io.github.ashrielv.thebrine.prism.BlazePrism;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/** Pylons with a fire in them have no items, so schematics have to be told what they are made of. */
public final class LitParts {
    private LitParts() {
    }

    public static void register(FMLCommonSetupEvent event) {
        ItemRequirement pylon = new ItemRequirement(ItemRequirement.ItemUseType.CONSUME, Content.BLAZE_PYLON_ITEM.get());
        SchematicRequirementRegistries.BLOCKS.register(Content.LIT_PYLON.get(), (state, entity) -> pylon);
        SchematicRequirementRegistries.BLOCKS.register(Content.SOUL_LIT_PYLON.get(), (state, entity) -> pylon);
        // There is one item for both halves of a prism, which stay together when something moves them.
        ItemRequirement prism = new ItemRequirement(ItemRequirement.ItemUseType.CONSUME, Content.BLAZE_PRISM_ITEM.get());
        SchematicRequirementRegistries.BLOCKS.register(Content.BLAZE_PRISM.get(), (state, entity) -> state.getValue(BlazePrism.PART) == BlazePrism.Part.CHAMBER ? prism : ItemRequirement.NONE);
        BlockMovementChecks.registerMovementAllowedCheck((state, level, pos) -> state.getBlock() instanceof BlazePrism ? BlockMovementChecks.CheckResult.SUCCESS : BlockMovementChecks.CheckResult.PASS);
        // A hood stays on its pylon.
        BlockMovementChecks.registerAttachedCheck((state, level, pos, side) -> state.getBlock() instanceof BlazeHood && side == BlazeHood.top(state).getOpposite() && level.getBlockState(pos.relative(side)).getBlock() instanceof BlazePylon ? BlockMovementChecks.CheckResult.SUCCESS : BlockMovementChecks.CheckResult.PASS);
        BlockMovementChecks.registerAttachedCheck((state, level, pos, side) -> state.getBlock() instanceof BlazePrism && pos.relative(side).equals(BlazePrism.other(pos, state)) ? BlockMovementChecks.CheckResult.SUCCESS : BlockMovementChecks.CheckResult.PASS);
    }
}
