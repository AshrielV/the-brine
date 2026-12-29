package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;

/** What cannot get through the walls of a constantan blaze in a pylon, in the same order as {@link io.github.ashrielv.thebrine.metal.Bastion.Mode}. Without Sable the last one makes no sense. */
public enum ShieldMode implements INamedIconOptions {
    PROJECTILES("projectiles"), ENTITIES("entities"), SUB_LEVELS("sub_levels");

    private final String key;
    private final AllIcons icon;

    ShieldMode(String name) {
        this.key = "the_brine.pylon.blocks." + name;
        this.icon = PlaqueIcon.of("blocks_" + name);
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
