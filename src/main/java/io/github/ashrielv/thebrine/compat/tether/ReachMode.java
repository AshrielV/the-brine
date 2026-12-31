package io.github.ashrielv.thebrine.compat.tether;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;
import io.github.ashrielv.thebrine.compat.create.PlaqueIcon;

/** Where a prism that takes hold of something, or brings something somewhere, looks for that. */
public enum ReachMode implements INamedIconOptions, Quarry {
    WORLD("world"), SHIPS("ships"), MOBS("mobs"),
    /** Only for those that break blocks, and only if the link knows which ones. */
    BLOCKS("blocks");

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
        return this == WORLD || this == BLOCKS;
    }

    @Override
    public boolean isBlocks() {
        return this == BLOCKS;
    }

    @Override
    public boolean isPlayers() {
        return this == MOBS;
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
