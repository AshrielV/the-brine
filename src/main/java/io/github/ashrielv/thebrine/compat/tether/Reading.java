package io.github.ashrielv.thebrine.compat.tether;

import com.simibubi.create.foundation.utility.CreateLang;
import io.github.ashrielv.thebrine.compat.create.PrismNotes;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/** Everything about a tether that a display link can read, in the order in which it shows all of it. */
enum Reading {
    STATE, TARGET, DISTANCE, PRISM, HEADING, ELEVATION, WEIGHT, STRESS, CONTROL, FIRING;

    private static final String KEY = "the_brine.reading.tether.";

    MutableComponent title() {
        return Component.translatable(KEY + "title." + this.name().toLowerCase(Locale.ROOT));
    }

    /** With its name in front. */
    MutableComponent line(MutableComponent value) {
        return Component.translatable(KEY + "line", this.title(), value);
    }

    /** Null if there is none right now, such as the target of one that has not found any. */
    @Nullable
    MutableComponent of(TetherEntity tether, ServerLevel level) {
        return switch (this) {
            case STATE -> Component.translatable(KEY + tether.mood().getSerializedName());
            case TARGET -> tether.target() == null ? null : tether.target().copy();
            case DISTANCE -> tether.range(level) < 0 ? null : unit("blocks", tenth(tether.range(level)));
            case PRISM -> tether.pylon(level) == null ? null : PrismNotes.state(level, tether.pylon(level));
            case HEADING -> {
                Vec3 way = tether.bearing(level);
                // Straight up or down there is none.
                yield way == null || way.horizontalDistance() < 0.02 ? null : heading(way);
            }
            case ELEVATION -> {
                Vec3 way = tether.bearing(level);
                yield way == null ? null : unit("degrees", (int) Math.round(Math.toDegrees(Math.asin(Mth.clamp(way.y, -1, 1)))));
            }
            case WEIGHT -> tether.weight() <= 0 ? null : unit("kpg", tenth(tether.weight()));
            case STRESS -> unit("su", Math.round(tether.calculateStressApplied() * Math.abs(tether.getTheoreticalSpeed())));
            case CONTROL -> Component.translatable(KEY + "control." + tether.control().name().toLowerCase(Locale.ROOT));
            case FIRING -> Component.translatable(KEY + "fire." + tether.fire().name().toLowerCase(Locale.ROOT));
        };
    }

    /** Clockwise from north, as on a compass. */
    private static MutableComponent heading(Vec3 way) {
        int degrees = Math.floorMod((int) Math.round(Math.toDegrees(Mth.atan2(way.x, -way.z))), 360);
        String side = Direction.getNearest(way.x, 0, way.z).getName();
        return Component.translatable(KEY + "heading", degrees, Component.translatable(KEY + side));
    }

    private static double tenth(double number) {
        return Math.round(number * 10) / 10.0;
    }

    private static MutableComponent unit(String unit, double number) {
        return Component.translatable(KEY + unit, CreateLang.number(number).component());
    }
}
