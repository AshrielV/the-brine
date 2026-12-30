package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.prism.PrismEntity;
import io.github.ashrielv.thebrine.prism.PrismPools;
import io.github.ashrielv.thebrine.prism.PrismStore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.fluids.FluidStack;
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
    /** How strong that is, from 0 to 15, and from which sides it comes, with a bit for each of them. */
    private int strength, sides;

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
            case TIN -> new TinCry(pylon);
            case BRONZE -> new SoulAura(pylon);
            case BRASS -> new ChimeAura(pylon);
            case PLATINUM -> new PlatinumDrill(pylon);
            case URANIUM -> new UraniumCannon(pylon);
            case ELECTRUM -> new ElectrumGate(pylon);
            case MITHRIL -> new MithrilDash(pylon);
            case CONSTANTAN -> new Bulwark(pylon);
            case DAWNSTONE -> new EmberBeam(pylon);
            case NICKEL -> new NickelTether(pylon);
            case ZINC -> new ZincBeam(pylon);
            default -> null;
        };
    }

    /**
     * Every tick on servers, before anything else.
     *
     * @param chamber where the lower half of the prism is, or null if it is gone
     */
    public void look(ServerLevel level, @Nullable BlockPos chamber) {
        this.strength = this.sides = 0;
        Direction top = this.mount().top();
        if (chamber != null) for (BlockPos part : new BlockPos[]{chamber, chamber.relative(top)}) for (Direction side : Direction.values()) {
            int power = level.getSignal(part.relative(side), side);
            if (power <= 0) continue;
            this.strength = Math.max(this.strength, power);
            if (side.getAxis() != top.getAxis()) this.sides |= 1 << side.ordinal();
        }
        boolean signal = this.strength > 0;
        this.struck = signal && !this.signaled;
        this.signaled = signal;
    }

    protected boolean isSignaled() {
        return this.signaled;
    }

    /** From 0 to 15. */
    protected int signal() {
        return this.strength;
    }

    /** Whether the signal comes from this side, as the blocks see it. */
    protected boolean isSignaledFrom(Direction side) {
        return (this.sides & 1 << side.ordinal()) != 0;
    }

    /** Whether the signal has come up in this tick. */
    protected boolean isStruck() {
        return this.struck;
    }

    /** The block entity of its prism, or null if it is gone. */
    @Nullable
    protected PrismEntity chamber(Level level) {
        return level.getBlockEntity(this.pos().relative(this.mount().top())) instanceof PrismEntity chamber ? chamber : null;
    }

    /** How many more of these it wants to have in its chamber, on both sides. */
    public int room(ItemStack stack, PrismStore store) {
        return 0;
    }

    /** The same for a fluid, in mB. */
    public int room(FluidStack fluid, PrismPools pools) {
        return 0;
    }

    /** Whether there is a reason to fly up there at all. Until then the pylon does nothing, and burns nothing either. */
    public boolean isReady() {
        return true;
    }

    /** Where this place in front of the nozzle really is. */
    protected Vec3 ahead(ServerLevel level, double blocks) {
        return this.outside(level, this.place(MUZZLE.add(0, blocks, 0)));
    }

    /** Where the nozzle really points. */
    protected Vec3 aim(ServerLevel level) {
        return this.ahead(level, 1).subtract(this.ahead(level, 0)).normalize();
    }

    /** On both sides: where the nozzle really is, and where it points. */
    protected Vec3 nozzle(Level level) {
        return SubLevels.outside(level, this.pos(), this.mouth());
    }

    protected Vec3 bearing(Level level) {
        return SubLevels.outside(level, this.pos(), this.mouth().add(this.way())).subtract(this.nozzle(level)).normalize();
    }

    /** The first thing that is in the way of something without any width that leaves the nozzle. Only the position of that block is the one on its ship. It ends where the world is not loaded. */
    protected static BlockHitResult ray(Level level, Vec3 from, Vec3 aim, double range, ClipContext.Block shape) {
        double far = 0;
        while (far < range && level.hasChunkAt(BlockPos.containing(from.add(aim.scale(Math.min(far + 8, range)))))) far = Math.min(far + 8, range);
        return SubLevels.clip(level, new ClipContext(from, from.add(aim.scale(Math.max(far, 0.1))), shape, ClipContext.Fluid.NONE, CollisionContext.empty()));
    }

    /** Leaves everything as the blocks there see it, unlike {@link #ray}. */
    protected BlockHitResult meet(ServerLevel level, Vec3 mouth, double range) {
        Vec3 aim = this.aim(level);
        BlockHitResult best = BlockHitResult.miss(mouth, Direction.UP, BlockPos.ZERO);
        double least = Double.MAX_VALUE, far = 0;
        while (far < range && level.hasChunkAt(BlockPos.containing(mouth.add(aim.scale(Math.min(far + 8, range)))))) far = Math.min(far + 8, range);
        for (Vec3[] way : SubLevels.ways(level, mouth, mouth.add(aim.scale(far)))) {
            BlockHitResult hit = touch(level, way[0], way[1]);
            if (hit == null || hit.getLocation().distanceTo(way[0]) >= least) continue;
            least = hit.getLocation().distanceTo(way[0]);
            best = hit;
        }
        return best;
    }

    /** The first block on this way, without looking for sub-levels. */
    @Nullable
    protected static BlockHitResult touch(Level level, Vec3 from, Vec3 to) {
        return BlockGetter.traverseBlocks(from, to, level, (one, pos) -> level.isLoaded(pos) ? level.getBlockState(pos).getCollisionShape(level, pos).clip(from, to, pos.immutable()) : null, one -> null);
    }

    /** Where the nozzle points as the blocks see it. */
    protected Vec3 way() {
        return this.mount().way(UP);
    }

    /** The place of the muzzle, as the blocks see it. */
    protected Vec3 mouth() {
        return Vec3.atLowerCornerOf(this.pos()).add(this.place(MUZZLE));
    }

    /** Whether it sends nothing but its rods up there. Its cage stays shut then, and there is no need for the sleeve. */
    public boolean staysHome() {
        return false;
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
