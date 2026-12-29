package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;

/** What an invar blaze in a pylon does with blocks that are where something else belongs. The same as a schematicannon, and in the same order. */
enum ReplaceMode implements INamedIconOptions {
    DONT_REPLACE("dontReplaceSolid", AllIcons.I_DONT_REPLACE),
    SOLID("replaceWithSolid", AllIcons.I_REPLACE_SOLID),
    ANY("replaceWithAny", AllIcons.I_REPLACE_ANY),
    EMPTY("replaceWithEmpty", AllIcons.I_REPLACE_EMPTY);

    static final ReplaceMode[] ALL = values();
    private final String key;
    private final AllIcons icon;

    ReplaceMode(String name, AllIcons icon) {
        this.key = "create.gui.schematicannon.option." + name;
        this.icon = icon;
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
