package io.github.ashrielv.thebrine.compat.tether;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;
import io.github.ashrielv.thebrine.compat.create.PlaqueIcon;

/** Which of the two may turn to the side: a seeker, and whatever it is linked to. */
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

    /** Whether the seeker itself stays where it is. */
    boolean holdsSeeker() {
        return this.seeker;
    }

    /** Whether what is on top of it only goes up and down. */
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
