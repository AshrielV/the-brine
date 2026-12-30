package io.github.ashrielv.thebrine.compat.tether;

import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.api.registry.CreateRegistries;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.source.SingleLineDisplaySource;
import com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats;
import com.simibubi.create.foundation.gui.ModularGuiLineBuilder;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.compat.create.PrismReadings;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

/** What display links can read from a tether: all of it, or a single value that somebody has chosen. */
final class TetherReadings {
    private TetherReadings() {
    }

    static void listen(IEventBus modBus) {
        DeferredRegister<DisplaySource> sources = DeferredRegister.create(CreateRegistries.DISPLAY_SOURCE, TheBrine.MODID);
        List<Supplier<? extends DisplaySource>> all = List.of(sources.register("tether_status", Status::new), sources.register("tether_value", Value::new));
        sources.register(modBus);
        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> all.forEach(source -> DisplaySource.BY_BLOCK_ENTITY.add(TetherParts.TETHER_ENTITY.get(), source.get()))));
    }

    private static final class Status extends DisplaySource {
        @Override
        public List<MutableComponent> provideText(DisplayLinkContext context, DisplayTargetStats stats) {
            if (!(context.getSourceBlockEntity() instanceof TetherEntity tether) || !(context.level() instanceof ServerLevel level)) return EMPTY;
            List<MutableComponent> lines = new ArrayList<>();
            for (Reading reading : Reading.values()) {
                MutableComponent value = reading.of(tether, level);
                // What it is doing needs no name.
                if (value != null) lines.add(reading == Reading.STATE ? value : reading.line(value));
            }
            return PrismReadings.cut(lines, stats);
        }

        @Override
        public int getPassiveRefreshTicks() {
            return PrismReadings.REFRESH;
        }
    }

    private static final class Value extends SingleLineDisplaySource {
        private static final String READING = "Reading";

        @Override
        protected MutableComponent provideLine(DisplayLinkContext context, DisplayTargetStats stats) {
            if (!(context.getSourceBlockEntity() instanceof TetherEntity tether) || !(context.level() instanceof ServerLevel level)) return EMPTY_LINE;
            MutableComponent value = Reading.values()[Math.clamp(context.sourceConfig().getInt(READING), 0, Reading.values().length - 1)].of(tether, level);
            return value == null ? Component.literal("-") : value;
        }

        @Override
        protected boolean allowsLabeling(DisplayLinkContext context) {
            return true;
        }

        @Override
        @OnlyIn(Dist.CLIENT)
        public void initConfigurationWidgets(DisplayLinkContext context, ModularGuiLineBuilder builder, boolean isFirstLine) {
            super.initConfigurationWidgets(context, builder, isFirstLine);
            if (!isFirstLine) builder.addSelectionScrollInput(0, 120, (input, label) -> input.forOptions(Arrays.stream(Reading.values()).map(Reading::title).toList()).titled(Component.translatable("the_brine.reading.tether.title")), READING);
        }

        @Override
        public int getPassiveRefreshTicks() {
            return PrismReadings.REFRESH;
        }
    }
}
