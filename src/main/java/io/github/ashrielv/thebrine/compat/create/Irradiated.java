package io.github.ashrielv.thebrine.compat.create;

/** Every blaze burner is one of these, thanks to a mixin. */
public interface Irradiated {
    /** The color of its fire, which that of a superheated one is multiplied with. */
    int GREEN = 0xBEFF33;

    /** The beam of a uranium blaze has hit it. It is superheated for that many ticks, and does not burn any of its own fuel until then. */
    void theBrine$irradiate(int ticks);

    /** For how many more ticks that lasts. Clients only know whether it does. */
    int theBrine$irradiation();

    /** Whether that is why it is superheated. */
    boolean theBrine$isIrradiated();
}
