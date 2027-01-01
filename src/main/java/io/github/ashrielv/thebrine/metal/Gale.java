package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Config;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.Air;
import io.github.ashrielv.thebrine.compat.Thrust;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.prism.PrismEntity;
import io.github.ashrielv.thebrine.prism.PrismStore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Its rods are a fan in front of the nozzle, and the wind of that is the one of an encased fan at 256 RPM: it pushes people, washes and blasts what it blows through, and pushes the ship.
 * One that is fueled makes nine of them side by side. With blaze powder in its chamber all of those are hot, and twice as strong.
 */
public final class Gale extends PrismPower {
    /** What the wind does to everybody and everything. Only Create knows that. */
    public interface Wind {
        /**
         * Every tick, on both sides.
         *
         * @param from  the blocks that they come out of, row by row as if the pylon stood on the ground
         * @param speed how fast a fan would turn for that
         */
        void blow(Level level, List<BlockPos> from, Direction way, float speed, float reach, boolean hot);

        void still();

        /** How far each of them gets, in the same order. */
        float[] lengths();

        /** On clients: the color of one of them at this distance. */
        int color(int stream, float distance);
    }

    private static final String HEAT = "Heat";
    /** In blocks, and how many of them there are next to each other if it is fueled. */
    public static final int RANGE = 32;
    public static final int WIDE = 3;
    /** How much blaze powder fits in. */
    public static final int POWDER = 16;
    private static final List<PrismStore.Shelf> SHELVES = List.of(new PrismStore.Shelf(stack -> stack.is(Items.BLAZE_POWDER), 1, POWDER));
    /** How fast that fan turns if the signal is as strong as it gets. */
    public static final int RPM = 256;
    private static final float MOST = 15, SPEED = RPM;
    /** What an encased fan does to a ship at that speed according to Sable: in pN, and how fast its air is in blocks per second. */
    private static final double THRUST = 69.12, FLOW = 23.04;
    /** How many of those fans a single stream is worth. */
    private static final int ALONE = 2;

    /** More streams next to each other than that would be too much for most computers. */
    private static final int WIDEST = 7;

    private final Wind wind;
    /** What the panel says, and how much of that the signal into the pylon allows. */
    private int blocks = RANGE, power = (int) MOST;
    /** How far it blows, and how hard that is with the air that there is. */
    private float reach, speed;
    private boolean strong, hot;
    private int heat, width = 1;
    // Only on clients.
    private final Spinner fan = new Spinner(0.04F, 1.2F);
    private final Fade shown = new Fade(0.08F, 0), warmth = new Fade(0.1F, 0);

    public Gale(Pylon pylon, Supplier<Wind> wind) {
        super(pylon);
        this.wind = wind.get();
    }

    /**
     * @param blocks how far it blows
     * @param power  the signal into the pylon, from 0 to 15
     */
    public void set(int blocks, int power) {
        this.blocks = blocks;
        this.power = power;
    }

    @Override
    public List<PrismStore.Shelf> shelves() {
        return SHELVES;
    }

    @Override
    public int room(ItemStack stack, PrismStore store) {
        return stack.is(Items.BLAZE_POWDER) ? POWDER - store.count(one -> true) : 0;
    }

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        float share = this.isSignaled() ? this.blocks / (float) RANGE * this.power / MOST : 0;
        if (share <= 0) return this.pause(level, true);
        float speed = SPEED * share * Air.pressure(level, this.ahead(level, 0));
        float reach = (float) (RANGE * share * this.swell());
        int width = Math.min(odd((fueled ? WIDE : 1) * this.swell()), WIDEST);
        boolean hot = fueled && speed > 0 && this.burns(level);
        if (this.ticks < 0 || this.strong != fueled || this.hot != hot || this.reach != reach || this.width != width || Math.abs(this.speed - speed) > 2 || speed <= 0 != this.speed <= 0) {
            this.ticks = Math.max(this.ticks, 0);
            this.strong = fueled;
            this.hot = hot;
            this.reach = reach;
            this.width = width;
            this.speed = speed;
            this.spread();
        }
        this.blow(level);
        this.push(level);
        return true;
    }

    /** Whether there is some blaze powder that burns. */
    private boolean burns(ServerLevel level) {
        if (this.heat > 0) {
            this.heat--;
            return true;
        }
        PrismEntity chamber = this.chamber(level);
        if (chamber == null || chamber.store().take(stack -> stack.is(Items.BLAZE_POWDER), 1).isEmpty()) return false;
        this.heat = Config.PRISM_POWDER.get() - 1;
        return true;
    }

    private void blow(Level level) {
        if (this.speed <= 0) this.wind.still();
        else this.wind.blow(level, this.streams(), this.mount().top(), this.speed, this.reach, this.hot);
    }

    /** The blocks level with the burner that the wind comes out of: that one itself, and the ones around it. */
    private List<BlockPos> streams() {
        int half = this.width / 2;
        List<BlockPos> streams = new ArrayList<>();
        for (int row = -half; row <= half; row++) for (int column = -half; column <= half; column++) streams.add(BlockPos.containing(Vec3.atLowerCornerOf(this.pos()).add(this.place(new Vec3(0.5 + column, 2.5, 0.5 + row)))));
        return streams;
    }

    /** As with a fan, a stream does not push the ship if there is something right in front of it. */
    private void push(ServerLevel level) {
        if (this.speed <= 0) return;
        Vec3 way = this.way(), sum = Vec3.ZERO;
        int free = 0;
        for (BlockPos stream : this.streams()) {
            BlockPos front = stream.relative(this.mount().top());
            if (!level.getBlockState(front).isAir()) continue;
            free++;
            sum = sum.add(Vec3.atCenterOf(front));
        }
        if (free == 0) return;
        // No matter how many streams there are, all of them together are worth as much as the blazes.
        double usual = (this.strong ? WIDE * WIDE : 1) * this.might() / (double) (this.width * this.width);
        double force = THRUST * this.speed / SPEED * free * usual * (this.strong ? this.hot ? 2 : 1 : ALONE);
        Thrust.blow(level, this.pos(), sum.scale(1.0 / free), way.scale(-force), FLOW * this.speed / SPEED);
    }

    @Override
    public boolean pause(ServerLevel level, boolean free) {
        if (this.ticks >= 0) this.wind.still();
        return super.pause(level, free);
    }

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        super.save(tag, registries);
        tag.putInt(HEAT, this.heat);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        super.load(tag, registries);
        this.heat = tag.getInt(HEAT);
    }

    // Looks

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        this.writeTicks(buffer);
        buffer.writeBoolean(this.strong);
        buffer.writeBoolean(this.hot);
        buffer.writeFloat(this.reach);
        buffer.writeVarInt(this.width);
        buffer.writeFloat(this.speed);
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        this.readTicks(buffer);
        this.strong = buffer.readBoolean();
        this.hot = buffer.readBoolean();
        this.reach = buffer.readFloat();
        this.width = buffer.readVarInt();
        this.speed = buffer.readFloat();
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        boolean blows = this.ticks >= 0;
        this.fan.tick(blows);
        this.shown.tick(blows ? 1 : 0);
        this.warmth.tick(blows && this.hot ? 1 : 0);
        Level level = this.pylonLevel();
        if (level == null) return;
        if (!blows) {
            this.wind.still();
            return;
        }
        this.blow(level);
        Vec3 mouth = this.mouth();
        float share = this.speed / SPEED;
        if ((level.getGameTime() + this.pos().hashCode()) % 7 == 0) level.playLocalSound(mouth.x, mouth.y, mouth.z, Content.ALUMINUM_ROTOR.get(), SoundSource.BLOCKS, (this.strong ? 1 : 0.6F) * (0.3F + 0.7F * share), (this.strong ? 0.8F : 1) * (this.hot ? 1.15F : 1), false);
    }

    /** How large the fan is and how hard it blows, both from 0 to 1. */
    public float shown(float partialTick) {
        return this.shown.get(partialTick);
    }

    public float warmth(float partialTick) {
        return this.warmth.get(partialTick);
    }

    public float force() {
        return this.speed / SPEED;
    }

    public boolean isStrong() {
        return this.strong;
    }

    public Spinner fan() {
        return this.fan;
    }

    public Wind wind() {
        return this.wind;
    }

    @Override
    public AABB extent() {
        double wide = this.width / 2;
        return super.extent().minmax(this.mount().box(new AABB(-wide, 0, -wide, 1 + wide, 3 + this.reach, 1 + wide)));
    }
}
