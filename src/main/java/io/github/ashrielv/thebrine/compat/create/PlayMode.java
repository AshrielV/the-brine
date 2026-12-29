package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;

/** What a brass blaze in a pylon does when a disc has come to its end. */
public enum PlayMode implements INamedIconOptions {
    LOOP("loop"), ONCE("once");

    private final String key;
    private final AllIcons icon;

    PlayMode(String name) {
        this.key = "the_brine.pylon.plays." + name;
        this.icon = PlaqueIcon.of("plays_" + name);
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
