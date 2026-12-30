package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;

/** For whom the aura of a bronze or a brass blaze in a prism is. Never for the enemies of its owner. */
public enum CircleMode implements INamedIconOptions {
    FRIENDS("friends", "helps_everyone"), OWNER("owner", "helps_owner");

    private final String key;
    private final AllIcons icon;

    CircleMode(String name, String icon) {
        this.key = "the_brine.prism.works_for." + name;
        this.icon = PlaqueIcon.of(icon);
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
