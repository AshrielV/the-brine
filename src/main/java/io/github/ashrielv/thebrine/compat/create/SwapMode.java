package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;

/** Whom an electrum blaze in a prism takes to the other end of its lightning. */
public enum SwapMode implements INamedIconOptions {
    ALL("all", "targets_all"), FRIENDS("friends", "helps_everyone");

    private final String key;
    private final AllIcons icon;

    SwapMode(String name, String icon) {
        this.key = "the_brine.prism.takes." + name;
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
