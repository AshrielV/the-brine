package io.github.ashrielv.thebrine.hood;

import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Something that a tether link can link to a prism: a hood, together with all of its network, or a combinerator. */
public interface Member {
    @Nullable
    UUID network();

    /** What is known about that, or null if there is none. */
    @Nullable
    default HoodNetworks.Network agreement(ServerLevel level) {
        return HoodNetworks.of(level).get(this.network());
    }
}
