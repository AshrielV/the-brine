package io.github.ashrielv.thebrine.compat.tether;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;
import io.github.ashrielv.thebrine.compat.create.PlaqueIcon;

/** Whether a tether also sets off its prism, or only points it at something. */
public enum FireMode implements INamedIconOptions {
    AUTO("auto"), NONE("none");

    private final String key;
    private final AllIcons icon;

    FireMode(String name) {
        this.key = "the_brine.tether.fire." + name;
        this.icon = PlaqueIcon.of("fire_" + name);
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
