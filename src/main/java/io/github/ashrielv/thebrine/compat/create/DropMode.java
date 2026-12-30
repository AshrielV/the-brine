package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;

/** What becomes of the blocks that a platinum blaze in a prism breaks. */
public enum DropMode implements INamedIconOptions {
    DROPS("drops", "drops_keep"), NOTHING("nothing", "drops_none");

    private final String key;
    private final AllIcons icon;

    DropMode(String name, String icon) {
        this.key = "the_brine.prism.drops." + name;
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
