package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;

/** Whom a silver blaze in a pylon shoots at. It is good for something else as well. */
public enum SilverMode implements INamedIconOptions {
    HOSTILE("hostile"), ALL("all"), NEVER("never");

    private final String key;
    private final AllIcons icon;

    SilverMode(String name) {
        this.key = "the_brine.pylon.targets." + name;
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
