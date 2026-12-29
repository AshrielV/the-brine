package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;

/** What a fueled zinc blaze in a pylon does where a whole block has broken. */
public enum FillMode implements INamedIconOptions {
    REPLACE("replace"), LEAVE("leave");

    private final String key;
    private final AllIcons icon;

    FillMode(String name) {
        this.key = "the_brine.pylon.fills." + name;
        this.icon = PlaqueIcon.of("fills_" + name);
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
