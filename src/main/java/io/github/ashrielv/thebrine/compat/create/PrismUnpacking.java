package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.api.packager.unpacking.UnpackingHandler;
import com.simibubi.create.content.logistics.stockTicker.PackageOrderWithCrafts;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.prism.PrismEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** How packagers empty a package into the chamber of a prism. Create would ask for each item on its own, and forget that they have to fit in there together. */
public final class PrismUnpacking {
    private PrismUnpacking() {
    }

    public static void register(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> UnpackingHandler.REGISTRY.register(Content.BLAZE_PRISM.get(), PrismUnpacking::unpack));
    }

    private static boolean unpack(Level level, BlockPos pos, BlockState state, Direction side, List<ItemStack> items, @Nullable PackageOrderWithCrafts order, boolean simulate) {
        if (!(level.getBlockEntity(pos) instanceof PrismEntity chamber) || !chamber.isPort(side)) return false;
        if (simulate) return chamber.store().fits(items);
        for (ItemStack item : items) {
            ItemStack rest = chamber.store().insert(item, false);
            // It has asked before, so there should not be any.
            if (!rest.isEmpty()) Containers.dropItemStack(level, pos.getX() + side.getStepX(), pos.getY() + side.getStepY(), pos.getZ() + side.getStepZ(), rest);
        }
        return true;
    }
}
