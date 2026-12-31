package io.github.ashrielv.thebrine.compat.tether;

import dev.ryanhcode.sable.sublevel.SubLevel;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.UUID;

/**
 * Which ships are none of its business, as another mod has told a link.
 *
 * @param only the only one that is, or null
 */
record Bans(Set<UUID> spared, @Nullable UUID only) {
    static final Bans NOBODY = new Bans(Set.of(), null);

    /** @param ship null for the world, which is never spared */
    boolean spares(@Nullable SubLevel ship) {
        return ship != null && (this.spared.contains(ship.getUniqueId()) || this.only != null && !this.only.equals(ship.getUniqueId()));
    }
}
