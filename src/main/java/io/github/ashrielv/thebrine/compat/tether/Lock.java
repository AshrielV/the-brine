package io.github.ashrielv.thebrine.compat.tether;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;
import io.github.ashrielv.thebrine.compat.create.PlaqueIcon;

/**
 * Which of the two may only turn around its own axis, which is the one that comes straight out of the middle of its top: a seeker, and whatever it is linked to.
 * The others also tip over. A seeker does that with everything that is on it, but only if it has to.
 */
public enum Lock implements INamedIconOptions {
    NONE("none", false, false), SEEKER("seeker", true, false), TETHER("tether", false, true), BOTH("both", true, true);

    private final String key;
    private final AllIcons icon;
    private final boolean seeker, tether;

    Lock(String name, boolean seeker, boolean tether) {
        this.key = "the_brine.seeker.lock." + name;
        this.icon = PlaqueIcon.of("lock_" + name);
        this.seeker = seeker;
        this.tether = tether;
    }

    /** Whether the seeker itself never leans over. */
    boolean holdsSeeker() {
        return this.seeker;
    }

    /** The same for what is on top of it. */
    boolean holdsTether() {
        return this.tether;
    }

    @Override
    public AllIcons getIcon() {
        return this.icon;
    }

    @Override
    public String getTranslationKey() {
        return this.key;
    }
}
