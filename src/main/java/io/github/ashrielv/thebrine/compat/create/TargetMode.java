package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;

/** Whom a blaze in a pylon goes for. Only that of lead has the last one: it hits everybody as well, but does not wait for them. */
public enum TargetMode implements INamedIconOptions {
    HOSTILE("hostile"), ALL("all"), ALWAYS("always");

    private final String key;
    private final AllIcons icon;

    TargetMode(String name) {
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
