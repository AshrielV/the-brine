package io.github.ashrielv.thebrine.compat.tether;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;
import io.github.ashrielv.thebrine.compat.create.PlaqueIcon;

/** Who decides where a tether points. */
public enum ControlMode implements INamedIconOptions {
    AUTO("auto"), MANUAL("manual");

    private final String key;
    private final AllIcons icon;

    ControlMode(String name) {
        this.key = "the_brine.tether.control." + name;
        this.icon = PlaqueIcon.of("control_" + name);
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
