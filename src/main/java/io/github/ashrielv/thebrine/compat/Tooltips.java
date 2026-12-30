package io.github.ashrielv.thebrine.compat;

import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.metal.Mason;
import io.github.ashrielv.thebrine.pet.BlazePylon;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

/** Jade looks for this on its own. It says who is in a pylon. The fluid is something that it finds without help, as there is a tank. */
@WailaPlugin
public final class Tooltips implements IWailaPlugin {
    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Resident.INSTANCE, BlazePylon.class);
    }

    private enum Resident implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            Pylon pylon = Pylon.at(accessor.getLevel(), accessor.getPosition());
            if (pylon == null) return;
            if (pylon.soul() == null) tooltip.add(Component.translatable("the_brine.pylon.empty").withStyle(ChatFormatting.GRAY));
            else {
                tooltip.add(pylon.soul().name(accessor.getLevel().registryAccess()).copy().withColor(FastColor.ARGB32.opaque(pylon.soul().flame()) & 0xFFFFFF));
                // Its usual job has to wait as long as there is a prism on top.
                if (pylon.power() != null) return;
                if (pylon.job() instanceof Mason mason) tooltip.add(mason.message().copy().withStyle(mason.needsHelp() ? ChatFormatting.GOLD : ChatFormatting.GRAY));
                else if (pylon.job() != null && pylon.job().caption() != null) tooltip.add(pylon.job().caption().copy().withStyle(ChatFormatting.GRAY));
            }
        }

        @Override
        public ResourceLocation getUid() {
            return TheBrine.id("pylon");
        }
    }
}
