package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;

/** Who is afraid of a bronze blaze in a pylon. */
public enum FearMode implements INamedIconOptions {
    HOSTILE("hostile"), ALL("all");

    private final String key;
    private final AllIcons icon;

    FearMode(String name) {
        this.key = "the_brine.pylon.scares." + name;
        this.icon = PlaqueIcon.of("targets_" + name);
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
