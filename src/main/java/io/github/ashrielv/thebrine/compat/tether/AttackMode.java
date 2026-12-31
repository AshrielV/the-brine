package io.github.ashrielv.thebrine.compat.tether;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;
import io.github.ashrielv.thebrine.compat.create.PlaqueIcon;

/** What a prism that hurts somebody is pointed at. Not all of them have all of these, see {@link Purpose}. */
public enum AttackMode implements INamedIconOptions, Quarry {
    HOSTILE("hostile", true, false), ALL("all", true, true), SHIPS("ships", false, true),
    /** Only for silver. */
    BOSSES("bosses", true, false),
    /** Only for those that break blocks, and only if the link knows which ones. */
    BLOCKS("blocks", false, false),
    /** Only for seekers. */
    WORLD("world", false, false);

    private final String key;
    private final AllIcons icon;
    private final boolean mobs, ships;

    AttackMode(String name, boolean mobs, boolean ships) {
        this.key = "the_brine.tether.targets." + name;
        this.icon = PlaqueIcon.of("targets_" + name);
        this.mobs = mobs;
        this.ships = ships;
    }

    @Override
    public boolean isMobs() {
        return this.mobs;
    }

    @Override
    public boolean isShips() {
        return this.ships;
    }

    @Override
    public boolean isWorld() {
        return this == BLOCKS || this == WORLD;
    }

    @Override
    public boolean isBlocks() {
        return this == BLOCKS;
    }

    /** Whoever only wants hostile mobs, or bosses, does not mean any players. */
    @Override
    public boolean isPlayers() {
        return this == ALL;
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
