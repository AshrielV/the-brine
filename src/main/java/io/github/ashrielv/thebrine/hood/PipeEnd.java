package io.github.ashrielv.thebrine.hood;

import net.minecraft.util.StringRepresentable;

/** What one side of a caged pipe looks like. */
public enum PipeEnd implements StringRepresentable {
    NONE("none"),
    /** It goes on in the next one. */
    PIPE("pipe"),
    /** It ends in a wrap of brass, at a hood, a prism, a tether, or at nothing at all. */
    END("end");

    private final String name;

    PipeEnd(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return this.name;
    }
}
