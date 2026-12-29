package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.List;
import java.util.function.UnaryOperator;

/**
 * A uranium blaze in a pylon drops its rods into the brazier, one pair after the other, and whatever the pylon is attached to gets hot from that.
 * It is not good for anybody who is close to it. If it is fueled, it also shoots its beam at one blaze burner after the other.
 */
public abstract class Reactor extends CagedBlaze {
    private static final String BURNERS = "Burners", NEXT = "Next", HOT = "Hot";
    /** How far away the burners can be, and how many of them anybody can choose. */
    public static final int REACH = 15, MOST = 128;
    /** Ticks from one beam to the next, when it comes out, and how long it can be seen. */
    public static final int CYCLE = 60, FIRE = 26, BEAM = 8;
    /** For how many ticks a burner is superheated by it, and how many of them it can keep that way for sure. */
    public static final int SUPERHEAT = 1200, RELIABLE = 18;
    /** It leaves a burner alone that is superheated by it for at least that many more ticks. */
    public static final int SOON = 200;
    /** How far its radiation gets, without fuel and with it, and how often that does something, in ticks. */
    public static final double NEAR = 5, FAR = 12;
    private static final int PULSE = 40;
    /** How hot it is for players with Legendary Survival Overhaul. Lava is at 12.5. */
    public static final float TEMPERATURE = 15;
    /** How often it looks for burners if there are none, and for something new to heat, in ticks. */
    private static final int LOOK = 10, STOKE = 20;
    /** Ticks in which it starts and stops to glow. */
    private static final int WARM = 20;
    /** Where the light comes from, if the pylon stands on the ground. */
    public static final Vec3 CORE = new Vec3(0.5, 0.66, 0.5);

    /** Seen from the pylon, in the order in which somebody has chosen them. */
    private List<BlockPos> burners = List.of();
    /** Whose turn it is. */
    private int next;
    private boolean hot;
    private int clock;
    /** Where the beam ends, seen from the corner of the block. */
    private Vec3 end = Vec3.ZERO;
    // Only on clients.
    private int warm, warmO;

    protected Reactor(Pylon pylon) {
        super(pylon);
    }

    // What the burners are, which this does not know

    /** For how many more ticks the burner at this place is superheated by such a beam, or -1 if there is none. */
    protected abstract int heatLeft(ServerLevel level, BlockPos pos);

    protected abstract void superheat(ServerLevel level, BlockPos pos, int ticks);

    /** Whatever the pylon is attached to is hot now, or not any more. This comes again and again while it is. */
    protected abstract void stoke(ServerLevel level, boolean hot);

    // Working

    /** @param burners seen from the pylon */
    public void setBurners(List<BlockPos> burners) {
        this.burners = burners.stream().filter(Reactor::isWithinReach).map(BlockPos::immutable).distinct().limit(MOST).toList();
        this.next = 0;
    }

    /** Seen from the pylon. */
    public List<BlockPos> burners() {
        return this.burners;
    }

    /** @param place seen from the pylon */
    public static boolean isWithinReach(BlockPos place) {
        return place.closerThan(BlockPos.ZERO, REACH + 0.5);
    }

    /** Whether there is one at this place that is at work. */
    public static boolean isHot(Level level, BlockPos pos) {
        Pylon pylon = Pylon.at(level, pos);
        return pylon != null && pylon.job() instanceof Reactor reactor && reactor.isHot();
    }

    /** Whether it is at work, so that everything close to it gets hot. */
    public boolean isHot() {
        return this.hot;
    }

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        if (!this.hot) {
            this.hot = true;
            this.clock = 0;
            this.spread();
        }
        if (this.clock % STOKE == 0) this.stoke(level, true);
        if (this.clock++ % PULSE == PULSE / 2) this.radiate(level, fueled);
        if (fueled) this.shoot(level);
        else if (this.ticks >= 0) this.rest();
        return true;
    }

    @Override
    public boolean pause(ServerLevel level, boolean free) {
        this.cool(level);
        return false;
    }

    @Override
    public void end(ServerLevel level) {
        this.cool(level);
    }

    private void cool(ServerLevel level) {
        if (!this.hot) return;
        this.hot = false;
        this.stoke(level, false);
        this.rest();
    }

    private void rest() {
        this.ticks = -1;
        this.spread();
    }

    private void shoot(ServerLevel level) {
        if (this.ticks < 0 && (this.clock % LOOK != 0 || !this.aim(level))) return;
        this.ticks = (this.ticks + 1) % CYCLE;
        if (this.ticks == 0) {
            if (this.aim(level)) play(level, this.outside(level, this.core()), Content.URANIUM_CHARGE.get(), 0.35F, 1.7F);
            else this.rest();
        }
        if (this.ticks != FIRE) return;
        // It may be gone by now, or somebody else has hit it, but then it is the turn of another one.
        if (!this.aim(level)) {
            this.rest();
            return;
        }
        BlockPos burner = this.burners.get(this.next);
        this.superheat(level, this.pos().offset(burner), SUPERHEAT);
        this.next = (this.next + 1) % this.burners.size();
        play(level, this.outside(level, this.core()), Content.URANIUM_BEAM.get(), 0.9F, 1.2F + level.random.nextFloat() * 0.08F);
    }

    /** Looks for the one that cools down first, or the next one if several are cold. Returns false if all of them are hot for a while longer. */
    private boolean aim(ServerLevel level) {
        int first = -1, soonest = SOON;
        for (int i = 0; i < this.burners.size(); i++) {
            int turn = (this.next + i) % this.burners.size(), left = this.heatLeft(level, this.pos().offset(this.burners.get(turn)));
            if (left < 0 || left >= soonest) continue;
            first = turn;
            soonest = left;
        }
        if (first < 0) return false;
        this.next = first;
        Vec3 end = Vec3.atLowerCornerOf(this.burners.get(first)).add(0.5, 0.45, 0.5);
        if (this.ticks == 0 || !end.equals(this.end)) this.spread();
        this.end = end;
        return true;
    }

    /** It goes through walls, and does not care whose friend anybody is. */
    private void radiate(ServerLevel level, boolean fueled) {
        double reach = fueled ? FAR : NEAR;
        Vec3 core = this.outside(level, this.core());
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(core, core).inflate(reach))) {
            if (victim.getBoundingBox().distanceToSqr(core) > reach * reach) continue;
            if (fueled) Radiation.contaminate(level, victim, 2, 1200, 1, 1);
            else Radiation.contaminate(level, victim, 1, 200, 1, 0);
        }
    }

    // Moving and saving

    @Override
    public void turn(UnaryOperator<BlockPos> turned) {
        this.burners = this.burners.stream().map(turned).map(BlockPos::immutable).toList();
    }

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        if (!this.burners.isEmpty()) tag.put(BURNERS, new LongArrayTag(this.burners.stream().mapToLong(BlockPos::asLong).toArray()));
        if (this.next > 0) tag.putInt(NEXT, this.next);
        if (this.hot) tag.putBoolean(HOT, true);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        this.setBurners(tag.contains(BURNERS, Tag.TAG_LONG_ARRAY) ? Arrays.stream(tag.getLongArray(BURNERS)).mapToObj(BlockPos::of).toList() : List.of());
        this.next = this.burners.isEmpty() ? 0 : Math.floorMod(tag.getInt(NEXT), this.burners.size());
        this.hot = tag.getBoolean(HOT);
    }

    // What clients see

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeBoolean(this.hot);
        this.writeTicks(buffer);
        buffer.writeVector3f(this.end.toVector3f());
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        this.hot = buffer.readBoolean();
        this.readTicks(buffer);
        this.end = new Vec3(buffer.readVector3f());
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        this.warmO = this.warm;
        this.warm = Mth.clamp(this.warm + (this.hot ? 1 : -1), 0, WARM);
        if (this.ticks >= 0 && this.ticks < CYCLE - 1) this.ticks++;
        Level level = this.pylonLevel();
        if (level == null || !this.hot) return;
        Vec3 corner = Vec3.atLowerCornerOf(this.pos());
        // What is hot shows it, all around the base.
        if (level.random.nextInt(4) == 0) {
            float side = level.random.nextFloat() * 1.3F - 0.65F;
            boolean across = level.random.nextBoolean(), far = level.random.nextBoolean();
            Vec3 at = corner.add(this.place(new Vec3(across ? 0.5 + side : far ? 1.15 : -0.15, 0.03, across ? far ? 1.15 : -0.15 : 0.5 + side)));
            level.addParticle(Glint.flame(Metal.URANIUM, 0.45F), at.x, at.y, at.z, 0, 0.012, 0);
        }
        // And this is how far it is not safe.
        double reach = fueled ? FAR : NEAR;
        Vec3 core = corner.add(this.core());
        for (int i = fueled ? 5 : 1; i > 0; i--) {
            Vec3 way = new Vec3(level.random.nextGaussian(), level.random.nextGaussian(), level.random.nextGaussian()).normalize().scale(reach * Math.cbrt(level.random.nextDouble()));
            Vec3 at = core.add(way);
            if (level.isEmptyBlock(BlockPos.containing(at))) level.addParticle(Glint.glow(Metal.URANIUM, fueled ? 0.45F : 0.35F), at.x, at.y, at.z, 0, 0.015, 0);
        }
        if (this.ticks != FIRE) return;
        Vec3 hit = corner.add(this.end);
        for (int i = 0; i < 24; i++) {
            Vec3 way = new Vec3(level.random.nextGaussian(), level.random.nextGaussian() * 0.4, level.random.nextGaussian()).normalize();
            Vec3 at = hit.add(way.scale(0.55));
            level.addParticle(Glint.flame(Metal.URANIUM, 0.9F), at.x, at.y + 0.1, at.z, way.x * 0.05, 0.04 + way.y * 0.03, way.z * 0.05);
            if (i % 2 == 0) level.addParticle(Glint.spark(Metal.URANIUM, 0.8F), at.x, at.y + 0.2, at.z, way.x * 0.16, 0.16, way.z * 0.16);
        }
    }

    /** Where the light comes from, seen from the corner of the block. */
    public Vec3 core() {
        return this.place(CORE);
    }

    /** Where the beam ends, seen from the corner of the block. */
    public Vec3 end() {
        return this.end;
    }

    /** How much it is at work, from 0 to 1. */
    public float warmth(float partialTick) {
        return Mth.lerp(partialTick, this.warmO, this.warm) / WARM;
    }

    @Override
    public AABB extent() {
        AABB box = this.mount().box(new AABB(-1, 0, -1, 2, 3, 2));
        return this.ticks < 0 ? box : box.minmax(new AABB(this.end, this.end).inflate(1));
    }
}
