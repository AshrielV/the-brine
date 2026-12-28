package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;

/** Whom a golden blaze in a pylon helps. Never the enemies of its owner. */
public enum AidMode implements INamedIconOptions {
    EVERYONE("everyone"), OWN("own");

    private final String key;
    private final AllIcons icon;

    AidMode(String name) {
        this.key = "the_brine.pylon.helps." + name;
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
