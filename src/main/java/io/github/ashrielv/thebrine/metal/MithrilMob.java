package io.github.ashrielv.thebrine.metal;

/** The mithril ones, at which nobody gets as long as their guard is up. */
public interface MithrilMob extends MetalMob, Shining {
    MithrilGuard guard();

    /** Whether it would beat a blow aside now. */
    boolean isGuarding();

    @Override
    default float shine(float partialTick) {
        return this.guard().shine(partialTick);
    }
}
