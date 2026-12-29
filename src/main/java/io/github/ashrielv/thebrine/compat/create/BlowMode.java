package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;

/** Which way the wind of an aluminum blaze in a pylon goes. */
public enum BlowMode implements INamedIconOptions {
    PUSH("push"), PULL("pull");

    private final String key;
    private final AllIcons icon;

    BlowMode(String name) {
        this.key = "the_brine.pylon.blows." + name;
        this.icon = PlaqueIcon.of("blows_" + name);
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
