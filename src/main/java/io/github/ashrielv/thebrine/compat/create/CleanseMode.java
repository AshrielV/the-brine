package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;

/** Whose bad effects a mithril blaze in a pylon washes away. Never those of the enemies of its owner. */
public enum CleanseMode implements INamedIconOptions {
    EVERYONE("everyone"), OWN("own"), OWNER("owner");

    private final String key;
    private final AllIcons icon;

    CleanseMode(String name) {
        this.key = "the_brine.pylon.cleanses." + name;
        this.icon = PlaqueIcon.of("helps_" + name);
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
