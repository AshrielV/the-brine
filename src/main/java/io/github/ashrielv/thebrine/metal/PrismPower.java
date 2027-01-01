package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.compat.RedstoneInput;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.prism.PrismEntity;
import io.github.ashrielv.thebrine.prism.PrismPools;
import io.github.ashrielv.thebrine.prism.PrismStore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.BiConsumer;
import io.github.ashrielv.thebrine.compat.Road;

/**
 * What a blaze does while it is up in a prism, instead of the usual job in its cage. A redstone signal into one of the two blocks of the prism sets it off.
 * All places are those of a pylon that stands on the ground, seen from its corner: the prism takes up the two blocks above that.
 */
public abstract class PrismPower extends CagedBlaze {
    /** Where its head is, and where everything comes out. */
    public static final Vec3 CHAMBER = new Vec3(0.5, 1.5, 0.5), MUZZLE = new Vec3(0.5, 3, 0.5);
    private static final Vec3 UP = new Vec3(0, 1, 0);

    /**
     * Something that can be heard for as long as it goes on.
     *
     * @param since how many ticks ago it has begun if it is heard only once, or -1 if it comes round and round
     * @param pitch how fast it goes, as several blazes do not need as long for the same thing
     * @param from  where it really comes from, that is from all of the way between these two
     */
    public record Hum(SoundEvent sound, float volume, int since, float pitch, Vec3 from, Vec3 to) {
        Hum(SoundEvent sound, float volume, Vec3 from, Vec3 to) {
            this(sound, volume, -1, 1, from, to);
        }
    }

    /** Whoever makes that heard, every tick for each of them. There is somebody only on clients. */
    @Nullable
    public static BiConsumer<PrismPower, List<Hum>> listener;

    /** Whether there is a signal, and whether that is new. One that was there when the world was loaded is not. */
    private boolean signaled = true, struck;
    /** How strong that is, from 0 to 15, and from which sides it comes, with a bit for each of them. */
    private int strength, sides, real;
    /** The sides that another mod has chosen, in the same way, or -1. */
    private int chosen = -1;
    // Only on clients.
    private float swollen, swollenO;
    private final RedstoneInput input = new RedstoneInput(() -> this.real);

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
        this.real = this.sides = 0;
        Direction top = this.mount().top();
        if (chamber != null) for (BlockPos part : new BlockPos[]{chamber, chamber.relative(top)}) for (Direction side : Direction.values()) {
            int power = level.getSignal(part.relative(side), side);
            if (power <= 0) continue;
            this.real = Math.max(this.real, power);
            if (side.getAxis() != top.getAxis()) this.sides |= 1 << side.ordinal();
        }
        if (this.input.isForced() && this.chosen >= 0) this.sides = this.chosen;
        this.strength = this.input.get();
        boolean signal = this.strength > 0;
        this.struck = signal && !this.signaled;
        this.signaled = signal;
    }

    public boolean isSignaled() {
        return this.signaled;
    }

    /** How many times as fast as usual it gets ready, as several blazes may work for the same prism. */
    protected int pace() {
        return this.pylon().helpers();
    }

    /** How fast something has to play that can be heard while it gets ready. No sound goes faster than that, so some of them have to end early. */
    protected float tempo() {
        return Math.clamp(this.pace(), 1, 2);
    }

    /** On clients: where it all begins, for what can be heard of that. */
    protected Vec3 core(Level level, Vec3 place) {
        return SubLevels.outside(level, this.pos(), Vec3.atLowerCornerOf(this.pos()).add(this.place(place)));
    }

    /** How long this really takes. */
    protected int soon(int ticks) {
        return Mth.positiveCeilDiv(ticks, this.pace());
    }

    /** How many blazes a combinerator has made into this one. Forces, damage and every distance grow with that. */
    public int might() {
        return this.pylon().magnitude();
    }

    /** How much larger that makes something that fills an area. */
    public double swell() {
        return Math.sqrt(this.might());
    }

    /** The same for something that it shoots, which should look like it. */
    public static double bulk(int might) {
        return Math.cbrt(might * might);
    }

    /** The odd number of blocks that comes closest to this width. */
    protected static int odd(double wide) {
        return (int) Math.round((wide - 1) / 2) * 2 + 1;
    }

    /** On clients: {@link #swell}, but it takes a moment to get there. */
    public float swell(float partialTick) {
        return Mth.lerp(partialTick, this.swollenO, this.swollen);
    }

    /** The signal into either half of its prism. */
    public RedstoneInput input() {
        return this.input;
    }

    /** Another mod gives the signal from now on. */
    public void fire(int strength, Direction... sides) {
        this.chosen = 0;
        for (Direction side : sides) if (side.getAxis() != this.mount().top().getAxis()) this.chosen |= 1 << side.ordinal();
        this.input.force(strength);
    }

    /** Redstone does that again. */
    public void release() {
        this.chosen = -1;
        this.input.release();
    }

    /** From 0 to 15. */
    public int signal() {
        return this.strength;
    }

    /** Whether the signal comes from this side, as the blocks see it. */
    public boolean isSignaledFrom(Direction side) {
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

    /** What comparators next to its prism say, from 0 to 15. */
    public int reading() {
        return 0;
    }

    /** What there is a place for in its chamber. As long as nothing changes, it is always the same list. */
    public List<PrismStore.Shelf> shelves() {
        return List.of();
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
        while (far < range && Road.isThere(level, from.add(aim.scale(Math.min(far + 8, range))))) far = Math.min(far + 8, range);
        return SubLevels.clip(level, new ClipContext(from, from.add(aim.scale(Math.max(far, 0.1))), shape, ClipContext.Fluid.NONE, CollisionContext.empty()));
    }

    /** Leaves everything as the blocks there see it, unlike {@link #ray}. */
    protected BlockHitResult meet(ServerLevel level, Vec3 mouth, double range) {
        Vec3 aim = this.aim(level);
        BlockHitResult best = BlockHitResult.miss(mouth, Direction.UP, BlockPos.ZERO);
        double least = Double.MAX_VALUE, far = 0;
        while (far < range && Road.isThere(level, mouth.add(aim.scale(Math.min(far + 8, range))))) far = Math.min(far + 8, range);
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

    // For somebody who points it at things, such as a tether

    /**
     * Whether it is worth it by now to give it a signal. Most of them do not have to wait for anything.
     *
     * @param boss whether it is about one of those
     */
    public boolean isCharged(boolean boss) {
        return true;
    }

    /** Whether a signal would do anything right now. */
    public boolean canFire() {
        return !this.isLoading();
    }

    /** Only on servers: how many ticks it still needs until it can do that again, or 0 if it does not have to wait. */
    public int left() {
        return 0;
    }

    /** How many ticks that takes all in all, or 0 if it is always ready. */
    public int whole() {
        return 0;
    }

    /** Whether it still has to get ready, so that a signal does nothing yet. */
    public final boolean isLoading() {
        return this.left() > 0;
    }

    /** Whether it does anything to this one right now. */
    public boolean isAfter(ServerLevel level, LivingEntity one) {
        return true;
    }

    /** Whether it makes its way through blocks right now, so that a wall does not keep anybody safe from it for long. */
    public boolean digs(ServerLevel level) {
        return false;
    }

    /** If it does: whether it gets through this one some day. */
    public boolean breaks(Level level, BlockPos pos, BlockState state) {
        return state.getDestroySpeed(level, pos) >= 0;
    }

    /** The same for an explosion as strong as this, right next to that block. */
    protected static boolean bursts(BlockState state, float power) {
        return state.getFluidState().isEmpty() && (state.getBlock().getExplosionResistance() + 0.3F) * 0.3F < power * 1.3F - 0.225F;
    }

    /** Whether it is in the middle of something that would come to an end without the signal, such as holding a ship. */
    public boolean isBusy() {
        return false;
    }

    /** Where that really is if the nozzle should follow it, or null if it should stay where it is. */
    @Nullable
    public Vec3 grip(ServerLevel level) {
        return null;
    }

    /** Ticks that whatever it shoots needs for so many blocks, or 0 if it is there at once. */
    public double flight(double distance) {
        return 0;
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

    /** On clients: what can be heard of it right now, or null if there is nothing. */
    @Nullable
    protected Hum hum(Level level, boolean fueled) {
        return null;
    }

    /** The same if there may be several things at once, each with a sound of its own. */
    protected List<Hum> hums(Level level, boolean fueled) {
        Hum hum = this.hum(level, fueled);
        return hum == null ? List.of() : List.of(hum);
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        this.swollenO = this.swollen;
        this.swollen = this.swollen == 0 ? (float) this.swell() : Mth.approach(this.swollen, (float) this.swell(), 0.08F);
        if (this.swollenO == 0) this.swollenO = this.swollen;
        Level level = this.pylonLevel();
        if (listener != null && level != null) listener.accept(this, this.hums(level, fueled));
    }

    /** The place on this way that is closest to another one. */
    public static Vec3 nearest(Vec3 from, Vec3 to, Vec3 place) {
        Vec3 way = to.subtract(from);
        double length = way.lengthSqr();
        return length < 1.0E-4 ? from : from.add(way.scale(Math.clamp(place.subtract(from).dot(way) / length, 0, 1)));
    }

    /** Everybody around hears it from wherever on this way is closest to them. */
    protected static void playAlong(ServerLevel level, Vec3 from, Vec3 to, SoundEvent sound, float volume) {
        long seed = level.random.nextLong();
        for (ServerPlayer player : level.players()) {
            Vec3 ear = player.getEyePosition(), at = nearest(from, to, ear);
            if (at.distanceTo(ear) < Math.max(volume, 1) * 16) player.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), SoundSource.BLOCKS, at.x, at.y, at.z, volume, 1, seed));
        }
    }

    /** The prism itself, and a bit more. */
    @Override
    public AABB extent() {
        return this.mount().box(new AABB(-1, 0, -1, 2, 5, 2));
    }
}
