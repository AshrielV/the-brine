package io.github.ashrielv.thebrine.compat;

import net.minecraft.client.renderer.LightTexture;

import java.util.ArrayList;
import java.util.List;

/**
 * Which blood of Cruor glows in the dark: every one with "emissive": true in its file, see assets/the_brine/blood_types.
 * Cruor hands on nothing but the two colors of a kind of blood, and even saves only those, so they are what it is recognized by.
 */
public final class GlowingBlood {
    public static final int LIGHT = LightTexture.FULL_BRIGHT;
    /** Every step that makes a color brighter or darker rounds its parts down, and there are a few of them. */
    private static final int LOST = 4;
    private static final float DARKEST = 0.7F, BRIGHTEST = 1.3F;
    private static final List<Kind> KINDS = new ArrayList<>();

    private GlowingBlood() {
    }

    private record Kind(int fresh, int dried) {
    }

    /** A bit of blood that knows its color. */
    public interface Bit {
        /** Lights it up if its color glows. */
        void theBrine$shine();
    }

    /** The blood on a weapon. */
    public interface Coat {
        boolean theBrine$glows();
    }

    public static void forget() {
        KINDS.clear();
    }

    public static void add(int fresh, int dried) {
        KINDS.add(new Kind(fresh, dried));
    }

    /**
     * The dried color tells. What is called fresh may be half dry already, for example what drips from the ceiling, and the brightest
     * colors do not keep their hue when they get even brighter. So that one only has to be somewhere between the two. It cannot be darker
     * than the dried one though, as that of iron golems is.
     */
    public static boolean glows(int fresh, int dried) {
        if (brightness(fresh) < brightness(dried) * 0.9F) return false;
        for (Kind kind : KINDS) if (isShade(dried, kind.dried) && isBetween(fresh, kind.dried, kind.fresh)) return true;
        return false;
    }

    /** For what only knows the color it has right now. */
    public static boolean glows(int fresh) {
        for (Kind kind : KINDS) if (isShade(fresh, kind.fresh)) return true;
        return false;
    }

    private static int brightness(int color) {
        return (color >> 16 & 255) + (color >> 8 & 255) + (color & 255);
    }

    private static boolean isBetween(int color, int dark, int light) {
        for (int shift = 0; shift <= 16; shift += 8) {
            int part = color >> shift & 255;
            if (part < (dark >> shift & 255) * DARKEST - LOST || part > (light >> shift & 255) * BRIGHTEST) return false;
        }
        return true;
    }

    /** Whether this is the other color, only brighter or darker. */
    private static boolean isShade(int color, int other) {
        float low = DARKEST, high = BRIGHTEST;
        for (int shift = 0; shift <= 16; shift += 8) {
            int part = color >> shift & 255, whole = Math.max(other >> shift & 255, 1);
            low = Math.max(low, (float) part / whole);
            // What got too bright was cut off, so it may have been anything above.
            if (part < 255) high = Math.min(high, (float) (part + LOST) / whole);
        }
        return low <= high;
    }
}
