package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.api.registry.CreateRegistries;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.source.PercentOrProgressBarDisplaySource;
import com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats;
import com.simibubi.create.foundation.gui.ModularGuiLineBuilder;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.metal.PrismPower;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.prism.BlazePrism;
import io.github.ashrielv.thebrine.prism.PrismEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

/** What display links can read from a prism, at either of its halves. */
public final class PrismReadings {
    /** Ticks between two looks at it. */
    public static final int REFRESH = 20;
    private static final String KEY = "the_brine.reading.";

    private PrismReadings() {
    }

    public static void listen(IEventBus modBus) {
        DeferredRegister<DisplaySource> sources = DeferredRegister.create(CreateRegistries.DISPLAY_SOURCE, TheBrine.MODID);
        List<Supplier<? extends DisplaySource>> all = List.of(sources.register("prism_status", Status::new), sources.register("prism_recharge", Recharge::new), sources.register("prism_contents", Contents::new));
        sources.register(modBus);
        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> all.forEach(source -> DisplaySource.BY_BLOCK.add(Content.BLAZE_PRISM.get(), source.get()))));
    }

    @Nullable
    private static Pylon pylon(DisplayLinkContext context) {
        BlockPos pos = context.getSourcePos();
        BlockState state = context.level().getBlockState(pos);
        return state.getBlock() instanceof BlazePrism && chamber(context) != null ? Pylon.at(context.level(), BlazePrism.below(pos, state)) : null;
    }

    @Nullable
    private static PrismEntity chamber(DisplayLinkContext context) {
        BlockPos pos = context.getSourcePos();
        BlockState state = context.level().getBlockState(pos);
        if (!(state.getBlock() instanceof BlazePrism)) return null;
        return context.level().getBlockEntity(state.getValue(BlazePrism.PART) == BlazePrism.Part.CHAMBER ? pos : BlazePrism.other(pos, state)) instanceof PrismEntity chamber ? chamber : null;
    }

    static MutableComponent item(ItemStack stack) {
        return Component.translatable(KEY + "item", stack.getCount(), stack.getHoverName());
    }

    private static MutableComponent fluid(FluidStack stack) {
        return Component.translatable(KEY + "fluid", stack.getAmount(), stack.getHoverName());
    }

    /** As many of them as there is room for. */
    public static List<MutableComponent> cut(List<MutableComponent> lines, DisplayTargetStats stats) {
        return lines.subList(0, Math.min(lines.size(), Math.max(stats.maxRows(), 1)));
    }

    /** Who is in there, what they are doing, and what else goggles would say. If there is room for a single line, it is what they are doing. */
    private static final class Status extends DisplaySource {
        @Override
        public List<MutableComponent> provideText(DisplayLinkContext context, DisplayTargetStats stats) {
            Pylon pylon = pylon(context);
            MutableComponent state = PrismNotes.state(context.level(), pylon);
            if (pylon == null || pylon.soul() == null || pylon.power() == null || stats.maxRows() < 2) return List.of(state);
            List<MutableComponent> lines = new ArrayList<>(List.of(pylon.soul().name(context.level().registryAccess()).copy(), state));
            lines.addAll(PrismNotes.details(context.level(), pylon.power()));
            return cut(lines, stats);
        }

        @Override
        public int getPassiveRefreshTicks() {
            return REFRESH;
        }
    }

    /** How far it has recovered since the last time. */
    private static final class Recharge extends PercentOrProgressBarDisplaySource {
        private static final String MODE = "Mode";
        private static final int BAR = 0, TIME = 2;

        @Nullable
        private static PrismPower power(DisplayLinkContext context) {
            Pylon pylon = pylon(context);
            return pylon != null && pylon.power() instanceof PrismPower power ? power : null;
        }

        @Override
        @Nullable
        protected Float getProgress(DisplayLinkContext context) {
            PrismPower power = power(context);
            if (power == null) return null;
            return power.isLoading() ? 1 - Math.clamp(power.left() / (float) Math.max(power.whole(), 1), 0, 1) : 1F;
        }

        @Override
        protected MutableComponent formatNumeric(DisplayLinkContext context, Float progress) {
            PrismPower power = power(context);
            return context.sourceConfig().getInt(MODE) == TIME && power != null ? PrismNotes.time(power.left()) : super.formatNumeric(context, progress);
        }

        @Override
        protected boolean progressBarActive(DisplayLinkContext context) {
            return context.sourceConfig().getInt(MODE) == BAR;
        }

        @Override
        protected boolean allowsLabeling(DisplayLinkContext context) {
            return true;
        }

        @Override
        @OnlyIn(Dist.CLIENT)
        public void initConfigurationWidgets(DisplayLinkContext context, ModularGuiLineBuilder builder, boolean isFirstLine) {
            super.initConfigurationWidgets(context, builder, isFirstLine);
            if (!isFirstLine) builder.addSelectionScrollInput(0, 120, (input, label) -> input.forOptions(Stream.of("bar", "percent", "time").map(mode -> Component.translatable(KEY + "recharge." + mode)).toList()).titled(Component.translatable(KEY + "recharge")), MODE);
        }

        @Override
        public int getPassiveRefreshTicks() {
            return REFRESH;
        }
    }

    /** Everything that is in its chamber, and for laser crafting how much of it that takes. */
    private static final class Contents extends DisplaySource {
        @Override
        public List<MutableComponent> provideText(DisplayLinkContext context, DisplayTargetStats stats) {
            PrismEntity chamber = chamber(context);
            if (chamber == null || !(context.level() instanceof ServerLevel level)) return EMPTY;
            List<MutableComponent> lines = new ArrayList<>();
            Pylon pylon = pylon(context);
            boolean crafts = pylon != null && pylon.power() instanceof InvarEtcher;
            if (crafts) lines.addAll(((InvarEtcher) pylon.power()).stock(level, chamber));
            // It is about to be used for something that nobody has chosen yet.
            if (lines.isEmpty()) {
                for (ItemStack kind : InvarEtcher.kinds(chamber.store().all())) lines.add(item(kind));
                for (FluidStack pool : chamber.pools().all()) lines.add(fluid(pool));
            }
            if (!chamber.tank().isEmpty()) lines.add(fluid(chamber.tank().getFluid()));
            if (lines.isEmpty()) lines.add(Component.translatable(KEY + "nothing"));
            return cut(lines, stats);
        }

        @Override
        public int getPassiveRefreshTicks() {
            return REFRESH;
        }
    }
}
