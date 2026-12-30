package io.github.ashrielv.thebrine.compat.tether;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;
import io.github.ashrielv.thebrine.compat.create.PlaqueIcon;

/** Where a prism that takes hold of something, or brings something somewhere, looks for that. */
public enum ReachMode implements INamedIconOptions, Quarry {
    WORLD("world"), SHIPS("ships"), MOBS("mobs");

    private final String key;
    private final AllIcons icon;

    ReachMode(String name) {
        this.key = "the_brine.tether.reaches." + name;
        this.icon = PlaqueIcon.of("targets_" + name);
    }

    @Override
    public boolean isMobs() {
        return this == MOBS;
    }

    @Override
    public boolean isShips() {
        return this == SHIPS;
    }

    @Override
    public boolean isWorld() {
        return this == WORLD;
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
