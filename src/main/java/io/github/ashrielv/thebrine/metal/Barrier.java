package io.github.ashrielv.thebrine.metal;

import net.minecraft.world.entity.Entity;

/** Something made of force that is only in the way of some. */
public interface Barrier {
    /** Whether this one cannot get through. Both sides have to agree about players, as those move on their own computers. */
    boolean stops(Entity entity);
}
