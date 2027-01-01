package io.github.ashrielv.thebrine.compat.create;

import io.github.ashrielv.thebrine.compat.RedstoneInput;
import io.github.ashrielv.thebrine.metal.Bastion;
import io.github.ashrielv.thebrine.metal.Bulwark;
import io.github.ashrielv.thebrine.metal.ChargeThrower;
import io.github.ashrielv.thebrine.metal.ChimeAura;
import io.github.ashrielv.thebrine.metal.ElectrumGate;
import io.github.ashrielv.thebrine.metal.Gale;
import io.github.ashrielv.thebrine.metal.GoldAura;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.MithrilDash;
import io.github.ashrielv.thebrine.metal.NickelTether;
import io.github.ashrielv.thebrine.metal.PlatinumDrill;
import io.github.ashrielv.thebrine.metal.PrismPower;
import io.github.ashrielv.thebrine.metal.SoulAura;
import io.github.ashrielv.thebrine.metal.TinCry;
import io.github.ashrielv.thebrine.metal.ZincBeam;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.pet.PylonJob;
import org.jetbrains.annotations.Nullable;

/** What a blaze does in a prism, and what the panel for that tells it. That is the same whether its pylon is right below the prism, or somewhere at the other end of a pipe. */
public final class PrismOrders {
    private PrismOrders() {
    }

    @Nullable
    public static PylonJob power(Pylon pylon) {
        if (pylon.soul() == null) return null;
        Metal metal = pylon.soul().metal();
        if (metal == null) return new ChargeThrower(pylon);
        return metal == Metal.ALUMINUM ? new Gale(pylon, Drafts::new) : metal == Metal.INVAR ? new InvarEtcher(pylon) : PrismPower.of(metal, pylon);
    }

    private static <E extends Enum<E>> E of(Class<E> options, int value) {
        E[] all = options.getEnumConstants();
        return all[Math.clamp(value, 0, all.length - 1)];
    }

    /** @param signal into the pylon, from 0 to 15 */
    public static void instruct(@Nullable PylonJob power, int value, int signal, boolean fueled) {
        switch (power) {
            case GoldAura aura -> aura.setEveryone(of(AidMode.class, value) == AidMode.EVERYONE);
            case SoulAura aura -> aura.setOwner(of(CircleMode.class, value) == CircleMode.OWNER);
            case ChimeAura aura -> aura.setOwner(of(CircleMode.class, value) == CircleMode.OWNER);
            case TinCry cry -> cry.setEveryone(of(TargetMode.class, value) != TargetMode.HOSTILE);
            case PlatinumDrill drill -> drill.setDrops(of(DropMode.class, value) == DropMode.DROPS);
            case ElectrumGate gate -> gate.setEveryone(of(SwapMode.class, value) == SwapMode.ALL);
            case Bulwark bulwark -> bulwark.setMode(Bastion.Mode.values()[of(ShieldMode.class, value).ordinal()]);
            case Gale gale -> gale.set(Math.min(value, Gale.RANGE), signal);
            case MithrilDash dash -> dash.setDistance(distance(value, most(dash, fueled), signal) * dash.might());
            case ZincBeam beam -> beam.setDistance(distance(value, most(beam, fueled), signal));
            case NickelTether tether -> tether.setDistance(distance(value, most(tether, fueled), signal));
            case null, default -> {
            }
        }
    }

    /** How many blocks each of those that somebody has chosen stands for. Whatever goes as far as it can goes further through a combinerator, and whatever holds something keeps it where it is. */
    static int worth(@Nullable PylonJob power) {
        return power instanceof Gale || power instanceof MithrilDash ? ((PrismPower) power).might() : 1;
    }

    /** The largest distance that this one knows, or 0 if there is none to choose. */
    static int most(@Nullable PylonJob power, boolean fueled) {
        return switch (power) {
            case MithrilDash dash -> fueled ? MithrilDash.FUELED_RANGE : MithrilDash.RANGE;
            case ZincBeam beam -> ZincBeam.FUELED_RANGE * beam.might();
            case NickelTether tether -> (fueled ? NickelTether.FUELED_RANGE : NickelTether.RANGE) * tether.might();
            case null, default -> 0;
        };
    }

    /** The number of blocks on the slider, and of that what the signal makes of it: 15 is all of it. */
    static int distance(int value, int most, int signal) {
        return RedstoneInput.share(Math.min(value, most), signal);
    }
}
