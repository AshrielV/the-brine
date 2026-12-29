package io.github.ashrielv.thebrine.metal;

/** Everything a metal Flicker or blaze can be busy with. How long each part takes is up to the mob. */
public enum Move {
    NONE,
    /** Lead: whirls with rods held out. */
    SPIN,
    /** Lead Flicker: spits a glob. */
    LOB,
    /** Lead blaze: throws a rod. */
    HURL,
    /** Platinum. */
    BEAM,
    /** Gold Flicker: sends a mote to an ally. */
    BLESS,
    /** Iron: breathes fire. */
    BREATH,
    /** Iron Flicker: a bump with the head. */
    BASH,
    /** Iron: fans the fire of an invar blaze. */
    FAN,
    /** Dawnstone Flicker. */
    SHOOT,
    /** Dawnstone blaze: a ray from one of its rods. */
    RAY,
    /** Dawnstone blaze: calls up a huge ball of ember. */
    COMET,
    /** Silver Flicker. */
    SPIKE,
    /** Silver blaze: a fan of spikes. */
    HALO,
    /** Copper: kicks out a rod. */
    KICK,
    /** Copper blaze: dips its rings into a fluid, one after the other, and takes it up. */
    DRINK,
    /** Copper blaze: hoses someone down with what it drank. */
    JET,
    /** Copper: green all over, it sinks to the ground and falls to pieces. */
    COLLAPSE,
    /** Copper: the pieces rise again. */
    AWAKEN,
    /** Tin Flicker: throws a rod over its head. */
    THROW,
    /** Tin blaze: whirls rods around its head and lets go of them. */
    SLING,
    /** Tin blaze: a shriek that weakens those who hear it. */
    SHRIEK,
    /** Tin: knocked to pieces by what would have killed it. */
    SCATTER,
    /** Zinc Flicker: is somewhere else in no time. */
    ZIP,
    /** Zinc Flicker: leaps onto somebody and closes its rods around them. */
    MOUNT,
    /** Zinc Flicker: has had enough of whom it sits on. */
    SNORT,
    /** Zinc blaze: hits somebody with a rod like with a bat. */
    SWAT,
    /** Zinc blaze: takes somebody away in a cage of rods and throws them where it hurts. */
    CAGE,
    /** Aluminum Flicker: up like a helicopter, a pirouette, down like a dart, and a moment to get its breath back. */
    LEAP,
    /** Aluminum and mithril Flicker: a quick stab with one rod. */
    JAB,
    /** Aluminum Flicker: twirls away in two hops. */
    DANCE,
    /** Aluminum Flicker: a cartwheel out of the way of something. */
    WHEEL,
    /** Aluminum blaze: pulls itself together and shoots past somebody, right above the ground. */
    PASS,
    /** Electrum Flicker: lightning from between two of its rods. */
    ZAP,
    /** Electrum: vanishes, and is somewhere else. */
    BLINK,
    /** Electrum blaze: rods all around somebody, tied together with lightning, that all come back at once. */
    SNARE,
    /** Nickel: strikes from far away with rods on magnetic tethers. */
    REACH,
    /** Nickel blaze: puts something above its head and shoots it. */
    HEAVE,
    /** Bronze Flicker: beats a blow aside with its cross. */
    PARRY,
    /** Bronze Flicker: rams somebody with the cross, who flies away. */
    SLAM,
    /** Bronze Flicker: throws the cross, which bounces back. */
    TOSS,
    /** Bronze Flicker: beats its rods together and snorts. */
    CLANGOR,
    /** Bronze Flicker: swings the cross all the way around itself. */
    SWOOP,
    /** Bronze Flicker: leaps on somebody and does not let go of them. */
    POUNCE,
    /** Bronze blaze: claps two rods together, and everybody hears it. */
    CALL,
    /** Bronze blaze: rings like a bell and sends out rods that raise the dead. */
    TOLL,
    /** Bone blaze: one quick charge of blue fire. */
    PUFF,
    /** Brass Flicker: its head goes around between its rods, which sway like chimes. */
    CHIME,
    /** Brass Flicker: the rods around its head pop up and down like the pipes of an organ. */
    FLUTE,
    /** Brass Flicker: its head pops up, and the notes come out of its face. The only one of the three that it can play on the run. */
    WHISTLE,
    /** Brass blaze: the upper rods strike its head from all sides, and everybody comes to help. */
    BELL,
    /** Brass blaze: the rods whirl around its head and touch it, and the notes keep its friends safe. */
    HARP,
    /** Brass blaze: all of its rods hum like a tuning fork, which nobody can stand. */
    THRUM,
    /** Constantan Flicker: rushes ahead in a straight line and takes along whoever is in front of its shield. */
    RAM,
    /** Constantan Flicker: down and out without its shield, until it has squeezed out a new one. */
    DAZE,
    /** Constantan blaze: squeezes itself, and somewhere a wall springs up. */
    WALL,
    /** Constantan blaze: its walls close in on somebody and bash them up and down. */
    CRUSH,
    /** Invar Flicker: joins its lower rods and carves a sign into a block with a thin ray. */
    ETCH,
    /** Invar Flicker: looks somebody up and down, and then one of its rods is made of what theirs are made of. */
    EXAMINE,
    /** Invar Flicker: does what it has seen another one do, only not as well. */
    MIMIC,
    /** Invar: strikes two rods together like flint and steel. */
    SPARK,
    /** Invar blaze: huddles over its own fire until there is a forgeling in it. */
    BROOD,
    /** Invar blaze: lifts some of its forgelings off the ground, which circle around it from then on. */
    MUSTER,
    /** Invar blaze: pulls bars out of something molten, and makes a Flicker of a forgeling and those. */
    FORGE,
    /** Mithril Flicker: has beaten a blow aside, and stabs back before anybody knows it. */
    RIPOSTE,
    /** Mithril Flicker: a quick step to the side, around somebody. */
    SIDESTEP,
    /** Mithril blaze: a wide curve around somebody, so fast that it leaves images of itself behind. */
    SWEEP,
    /** Mithril blaze: waits for somebody to strike it. */
    EN_GARDE,
    /** Mithril blaze: runs somebody through, lifts them up and lets its power loose on them. */
    IMPALE,
    /** Mithril blaze: flicks a spark at its owner. */
    BESTOW,
    /** Uranium Flicker: taps its rods together, again and again, and every time a wave of radiation comes out. */
    TAP,
    /** Uranium blaze: flies at somebody while it gets brighter and brighter inside. */
    LOOM,
    /** Uranium blaze: a white beam, and then a lot of trouble to get all of its rods back. */
    NOVA,
    /** Uranium blaze: the end of it, and of everything around it. */
    MELTDOWN,
    /** All of them, each in its own way: puts some of its power into a sign of an invar Flicker. */
    ATTUNE,
    /** Invar blaze: pulls a weapon for a nickel blaze out of something molten. */
    SMITH,
    /** Those of tin: under the spell of the bell of a bronze blaze. */
    TRANCE,
    /** Copper: plays along with one of brass on its upper rods. */
    TRUMPET,
    /** Aluminum blaze: draws everybody up to itself from below and tosses them into the air, or blows them all away if somebody hits it. */
    UPDRAFT;

    private static final Move[] ALL = values();

    static Move at(int index) {
        return ALL[index];
    }
}
