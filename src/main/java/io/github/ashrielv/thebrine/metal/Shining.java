package io.github.ashrielv.thebrine.metal;

/** Metal over which a band of light slides now and then. */
public interface Shining {
    /** How far the light has got, from 0 to 1, or -1 if there is none. Only clients know. */
    float shine(float partialTick);
}
