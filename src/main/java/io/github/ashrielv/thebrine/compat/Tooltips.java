package io.github.ashrielv.thebrine.compat;

import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.hood.BlazeHood;
import io.github.ashrielv.thebrine.metal.EmberCaster;
import io.github.ashrielv.thebrine.metal.Mason;
import io.github.ashrielv.thebrine.pet.BlazePylon;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.prism.BlazePrism;
import io.github.ashrielv.thebrine.prism.PrismEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

/** Jade looks for this on its own. It says who is in a pylon, and how much ember there is, also for whoever looks at the prism on top of that. The fluid is something that it finds without help, as there is a tank. */
@WailaPlugin
public final class Tooltips implements IWailaPlugin {
    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Resident.INSTANCE, BlazePylon.class);
        registration.registerBlockComponent(Buffer.INSTANCE, BlazePylon.class);
        registration.registerBlockComponent(Buffer.INSTANCE, BlazePrism.class);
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
                // Its usual job has to wait as long as there is a prism or a hood on top.
                if (BlazePrism.on(accessor.getLevel(), accessor.getPosition(), accessor.getBlockState()) != null || BlazeHood.on(accessor.getLevel(), accessor.getPosition(), accessor.getBlockState()) != null) return;
                if (pylon.job() instanceof Mason mason) tooltip.add(mason.message().copy().withStyle(mason.needsHelp() ? ChatFormatting.GOLD : ChatFormatting.GRAY));
                else if (pylon.job() != null && pylon.job().caption() != null) tooltip.add(pylon.job().caption().copy().withStyle(ChatFormatting.GRAY));
            }
        }

        @Override
        public ResourceLocation getUid() {
            return TheBrine.id("pylon");
        }
    }

    /** Ember is there no matter where the blaze is. */
    private enum Buffer implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            Pylon pylon = pylon(accessor);
            if (pylon != null && pylon.job() instanceof EmberCaster caster && caster.stock() != null) tooltip.add(caster.stock().copy().withStyle(ChatFormatting.GRAY));
        }

        @Nullable
        private static Pylon pylon(BlockAccessor accessor) {
            BlockPos pos = accessor.getPosition();
            BlockState state = accessor.getBlockState();
            if (!(state.getBlock() instanceof BlazePrism)) return Pylon.at(accessor.getLevel(), pos);
            PrismEntity prism = PrismEntity.at(accessor.getLevel(), pos);
            return prism == null ? null : prism.pylon();
        }

        @Override
        public ResourceLocation getUid() {
            return TheBrine.id("ember");
        }
    }
}
