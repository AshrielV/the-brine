package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What a blaze does while it is up in a prism, instead of the usual job in its cage. A redstone signal into one of the two blocks of the prism sets it off.
 * All places are those of a pylon that stands on the ground, seen from its corner: the prism takes up the two blocks above that.
 */
public abstract class PrismPower extends CagedBlaze {
    /** Where its head is, and where everything comes out. */
    public static final Vec3 CHAMBER = new Vec3(0.5, 1.5, 0.5), MUZZLE = new Vec3(0.5, 3, 0.5);
    private static final Vec3 UP = new Vec3(0, 1, 0);

    /** Whether there is a signal, and whether that is new. One that was there when the world was loaded is not. */
    private boolean signaled = true, struck;

    protected PrismPower(Pylon pylon) {
        super(pylon);
    }

    /** The one of this kind of blaze, or null if it does nothing up there but look around. */
    @Nullable
    public static PrismPower of(Metal metal, Pylon pylon) {
        return switch (metal) {
            case IRON -> new IronJet(pylon);
            case GOLD -> new GoldAura(pylon);
            case COPPER -> new CopperSiphon(pylon);
            case LEAD -> new LeadForge(pylon);
            case SILVER -> new SilverLauncher(pylon);
            default -> null;
        };
    }

    /**
     * Every tick on servers, before anything else.
     *
     * @param chamber where the lower half of the prism is, or null if it is gone
     */
    public void look(ServerLevel level, @Nullable BlockPos chamber) {
        boolean signal = chamber != null && (level.hasNeighborSignal(chamber) || level.hasNeighborSignal(chamber.relative(this.mount().top())));
        this.struck = signal && !this.signaled;
        this.signaled = signal;
    }

    protected boolean isSignaled() {
        return this.signaled;
    }

    /** Whether the signal has come up in this tick. */
    protected boolean isStruck() {
        return this.struck;
    }

    /** Where this place in front of the nozzle really is. */
    protected Vec3 ahead(ServerLevel level, double blocks) {
        return this.outside(level, this.place(MUZZLE.add(0, blocks, 0)));
    }

    /** Where the nozzle really points. */
    protected Vec3 aim(ServerLevel level) {
        return this.ahead(level, 1).subtract(this.ahead(level, 0)).normalize();
    }

    /** Where the nozzle points as the blocks see it. */
    protected Vec3 way() {
        return this.mount().way(UP);
    }

    /** The place of the muzzle, as the blocks see it. */
    protected Vec3 mouth() {
        return Vec3.atLowerCornerOf(this.pos()).add(this.place(MUZZLE));
    }

    /** On clients: whether its rods stop going round. */
    public boolean holdsStill() {
        return false;
    }

    /** Most of them do nothing that has to come to an end, and forget what they were doing. */
    @Override
    public boolean pause(ServerLevel level, boolean free) {
        if (this.ticks >= 0) {
            this.ticks = -1;
            this.spread();
        }
        return false;
    }

    /** The prism itself, and a bit more. */
    @Override
    public AABB extent() {
        return this.mount().box(new AABB(-1, 0, -1, 2, 5, 2));
    }
}
