package io.github.ashrielv.thebrine.compat.tether;

/** Why a turret stays level: its tether is locked to its own axis, so it only turns around that, and never tips over. */
enum Rail {
    /** The seeker below it brings everything to where it can point. */
    LED,
    /** Nobody does, as that one only turns around the same axis. So there is only whatever is as high as the nozzle. */
    ALONE
}
