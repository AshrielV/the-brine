package io.github.ashrielv.thebrine.metal;

/** The nickel ones, on which no potion and no other effect works, and whose rods reach far. */
public interface NickelMob extends MetalMob, Shining {
    Gleam gleam();

    @Override
    default float shine(float partialTick) {
        return this.gleam().progress(partialTick);
    }

    Arms arms();
}
