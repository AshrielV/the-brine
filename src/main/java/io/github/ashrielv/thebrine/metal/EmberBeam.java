package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.EmberGrid;
import io.github.ashrielv.thebrine.compat.EmberLinks;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import io.github.ashrielv.thebrine.compat.Road;

/**
 * A standing beam like the shot of a beam cannon, which burns everybody who touches it and carries the ember of the machines next to the chamber to a receiver.
 * One that is fueled is three blocks wide and eats through everything but receivers and blocks of dawnstone. Only those in its middle stop it, but all of them get their share.
 * What the machines have to give also fills up the pylon, at any time, so that there is some of it left when they have none.
 */
public final class EmberBeam extends PrismPower {
    public static final int RANGE = 32, FUELED_RANGE = 64, WIDTH = 3;
    /** How much ember it carries in a tick. */
    public static final double RATE = 100, FUELED_RATE = 200;
    /** What a beam cannon does. */
    private static final float DAMAGE = 25;
    /** Each part of it looks where it ends once in so many ticks. */
    private static final int PACE = 5;
    /** How many ticks it takes for each point of the hardness of a block. Stone has 1.5 of them. */
    private static final float WORK = 4;
    private static final TagKey<Block> DAWNSTONE = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "storage_blocks/dawnstone"));

    /** A receiver, and how far away from the nozzle its block begins. */
    private record Goal(BlockPos pos, double distance) {
    }

    /**
     * A part of the beam, one block wide.
     *
     * @param block what is in its way, or null
     * @param holds whether that is something that this beam does not break
     */
    private record Lane(double length, @Nullable BlockPos block, boolean holds, List<Goal> goals) {
    }

    private Lane[] lanes = {};
    private final Digs digs = new Digs();
    /** Whether there is some ember in it. */
    private boolean flows;
    // Only on clients.
    private float[] lengths = {};
    private final Fade shown = new Fade(0.14F, 0), flow = new Fade(0.08F, 0);

    public EmberBeam(Pylon pylon) {
        super(pylon);
    }

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        if (!EmberLinks.LOADED) return false;
        Vec3 mouth = this.ahead(level, 0);
        DawnstoneBlaze self = this.self(level, DawnstoneBlaze.class, mouth);
        if (self == null || !this.isSignaled()) return this.pause(level, true);
        if (this.ticks < 0) {
            this.ticks = 0;
            this.spread();
            EmberGrid.playBeam(level, mouth, 1);
        }
        this.look(level, fueled);
        double limit = this.limit();
        this.burn(level, mouth, limit);
        if (fueled) this.dig(level, self, limit);
        else this.digs.clear(level);
        this.carry(level, limit, (fueled ? FUELED_RATE : RATE) * this.might());
        this.ticks++;
        return true;
    }

    private double range(boolean fueled) {
        return (fueled ? FUELED_RANGE : RANGE) * (double) this.might();
    }

    /** The pylon is full after 12 seconds. */
    @Override
    public void look(ServerLevel level, @Nullable BlockPos chamber) {
        super.look(level, chamber);
        if (chamber != null) for (EmberCaster caster : this.casters()) caster.add(this.pump(level, caster.add(RATE, false)), true);
    }

    // Where it goes

    /** On both sides. */
    private void look(Level level, boolean fueled) {
        int width = fueled ? odd(WIDTH * this.swell()) : 1;
        boolean fresh = this.lanes.length != width * width;
        if (fresh) this.lanes = new Lane[width * width];
        for (int i = 0; i < this.lanes.length; i++) {
            Lane lane = this.lanes[i];
            if (fresh || (this.ticks + i) % PACE == 0 || lane.block != null && level.getBlockState(lane.block).isAir()) this.lanes[i] = this.trace(level, i, width, this.range(fueled));
        }
    }

    /** What stops the one in the middle stops all of them, but those next to it still get as far as the other end of that block. */
    private double limit() {
        Lane middle = this.lanes[this.lanes.length / 2];
        return middle.holds ? middle.length + 1 : Double.MAX_VALUE;
    }

    /** How far this part of it gets. */
    private double length(int lane, double limit) {
        return lane == this.lanes.length / 2 ? this.lanes[lane].length : Math.min(this.lanes[lane].length, limit);
    }

    private Lane trace(Level level, int part, int width, double range) {
        int half = width / 2;
        boolean middle = part == width * width / 2;
        Vec3 from = SubLevels.outside(level, this.pos(), Vec3.atLowerCornerOf(this.pos()).add(this.place(MUZZLE.add(part % width - half, 0.01, part / width - half)))), aim = this.bearing(level);
        double far = 0;
        while (far < range && Road.isThere(level, from.add(aim.scale(Math.min(far + 8, range))))) far = Math.min(far + 8, range);
        List<Goal> goals = new ArrayList<>();
        Lane first = new Lane(far, null, false, goals);
        if (far <= 0) return first;
        for (Vec3[] way : SubLevels.ways(level, from, from.add(aim.scale(far)))) {
            Lane found = BlockGetter.traverseBlocks(way[0], way[1], level, (at, pos) -> this.meet(level, pos.immutable(), way[0], way[1], middle, width > 1, goals), at -> null);
            if (found != null && found.length < first.length) first = found;
        }
        double end = first.length + 0.01;
        return new Lane(first.length, first.block, first.holds, goals.stream().filter(goal -> goal.distance <= end).toList());
    }

    /** Returns null if it gets past this block. */
    @Nullable
    private Lane meet(Level level, BlockPos pos, Vec3 from, Vec3 to, boolean middle, boolean wide, List<Goal> goals) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) return null;
        // As with a beam cannon, all of the block of a receiver counts, even if that is only a small thing on one of its sides.
        boolean goal = EmberLinks.isReceiver(level, pos);
        if (goal || state.is(DAWNSTONE)) {
            double distance = new AABB(pos).clip(from, to).map(at -> at.distanceTo(from)).orElse(0.0);
            if (goal) goals.add(new Goal(pos, distance));
            return middle || !wide ? new Lane(distance, pos, true, List.of()) : null;
        }
        BlockHitResult hit = (wide ? state.getShape(level, pos) : state.getCollisionShape(level, pos)).clip(from, to, pos);
        return hit == null ? null : new Lane(hit.getLocation().distanceTo(from), pos, false, List.of());
    }

    // What it does there

    /** Everybody, all the time. Only the moment after each blow in which nothing hurts keeps them alive. */
    private void burn(ServerLevel level, Vec3 mouth, double limit) {
        DamageSource source = EmberGrid.scorch(level, mouth);
        Vec3 aim = this.bearing(level);
        int width = (int) Math.round(Math.sqrt(this.lanes.length));
        AABB all = null;
        Vec3[] feet = new Vec3[this.lanes.length];
        for (int i = 0; i < this.lanes.length; i++) {
            feet[i] = SubLevels.outside(level, this.pos(), Vec3.atLowerCornerOf(this.pos()).add(this.place(MUZZLE.add(i % width - width / 2, 0, i / width - width / 2))));
            AABB lane = new AABB(feet[i], feet[i].add(aim.scale(this.length(i, limit))));
            all = all == null ? lane : all.minmax(lane);
        }
        double near = width > 1 ? 0.5 : 0.35 * this.swell();
        for (LivingEntity one : level.getEntitiesOfClass(LivingEntity.class, all.inflate(1), one -> one.isAlive() && !one.isSpectator())) {
            AABB box = one.getBoundingBox().inflate(near);
            for (int i = 0; i < feet.length; i++) {
                Vec3 end = feet[i].add(aim.scale(this.length(i, limit)));
                if (!box.contains(feet[i]) && box.clip(feet[i], end).isEmpty()) continue;
                one.hurt(source, DAMAGE * this.might());
                break;
            }
        }
    }

    private void dig(ServerLevel level, DawnstoneBlaze self, double limit) {
        Set<BlockPos> now = new HashSet<>();
        for (Lane lane : this.lanes) if (lane.block != null && !lane.holds && lane.length < limit) now.add(lane.block);
        this.digs.keep(level, now);
        for (BlockPos pos : now) {
            float hardness = level.getBlockState(pos).getDestroySpeed(level, pos);
            if (hardness < 0 || !this.digs.dig(level, pos, Math.min(this.might() / Math.max(hardness * WORK, 1), 1)) || Breakage.prevent(level, pos)) continue;
            level.destroyBlock(pos, true, self);
        }
    }

    /** Everybody gets the same. If somebody has no room for that, there is more for the others. */
    private void carry(ServerLevel level, double limit, double rate) {
        Set<BlockPos> goals = new LinkedHashSet<>();
        for (Lane lane : this.lanes) for (Goal goal : lane.goals) if (goal.distance < limit) goals.add(goal.pos);
        record Wish(BlockPos pos, double room) {
        }
        List<Wish> wishes = new ArrayList<>();
        for (BlockPos goal : goals) wishes.add(new Wish(goal, EmberGrid.give(level, goal, rate, false)));
        wishes.sort(Comparator.comparingDouble(Wish::room));
        double left = rate;
        double[] shares = new double[wishes.size()];
        for (int i = 0; i < shares.length; i++) left -= shares[i] = Math.min(wishes.get(i).room, left / (shares.length - i));
        double wanted = rate - left, got = wanted <= 0 ? 0 : this.draw(level, wanted), spare = got;
        for (int i = 0; i < shares.length && got > 0; i++) spare -= EmberGrid.give(level, wishes.get(i).pos, shares[i] * got / wanted, true);
        // Two relays may lead to the same cell.
        for (EmberCaster caster : this.casters()) if (spare > 0.001) spare -= caster.add(spare, true);
        if (this.flows == got > 0) return;
        this.flows = got > 0;
        this.spread();
    }

    /** From the machines at its ports first, and then from what is in the pylon. */
    private double draw(ServerLevel level, double amount) {
        double got = this.pump(level, amount);
        for (EmberCaster caster : this.casters()) if (got < amount) got += caster.take(amount - got);
        return got;
    }

    /** Whoever keeps some ember for it. */
    private List<EmberCaster> casters() {
        List<EmberCaster> all = new ArrayList<>();
        for (Pylon pylon : this.pylon().suppliers()) if (pylon.job() instanceof EmberCaster caster) all.add(caster);
        return all;
    }

    /** Only from the machines. */
    private double pump(ServerLevel level, double amount) {
        List<Direction> ports = new ArrayList<>();
        for (int side = -1; side <= 1; side += 2) {
            Vec3 way = this.mount().way(new Vec3(side, 0, 0));
            ports.add(Direction.getNearest(way.x, way.y, way.z));
        }
        return EmberGrid.draw(level, this.pos().relative(this.mount().top()), ports, amount);
    }

    /** Only a wide one. */
    @Override
    public boolean digs(ServerLevel level) {
        return this.pylon().isFueled();
    }

    /** What holds it does so forever. */
    @Override
    public boolean breaks(Level level, BlockPos pos, BlockState state) {
        return super.breaks(level, pos, state) && !state.is(DAWNSTONE) && !EmberLinks.isReceiver(level, pos);
    }

    @Override
    public boolean pause(ServerLevel level, boolean free) {
        this.digs.clear(level);
        this.lanes = new Lane[0];
        this.flows = false;
        return super.pause(level, free);
    }

    @Override
    public void end(ServerLevel level) {
        this.pause(level, false);
    }

    // Looks

    /** From 0 to 1. */
    public float shown(float partialTick) {
        return this.shown.get(partialTick);
    }

    /** How much of it is ember that goes somewhere, from 0 to 1. */
    public float flow(float partialTick) {
        return this.flow.get(partialTick);
    }

    /** How far each part of it gets, row by row. */
    @Override
    protected Hum hum(Level level, boolean fueled) {
        if (this.ticks < 0 || this.lengths.length == 0) return null;
        Vec3 nozzle = this.nozzle(level);
        return new Hum(Content.PRISM_FIRE.get(), fueled ? 2 : 1.3F, nozzle, nozzle.add(this.bearing(level).scale(this.lengths[this.lengths.length / 2])));
    }

    public float[] lengths() {
        return this.lengths;
    }

    /** Whether something in its middle holds all of it. */
    public boolean isHeld() {
        return this.lanes.length > 0 && this.lanes[this.lanes.length / 2].holds;
    }

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        this.writeTicks(buffer);
        buffer.writeBoolean(this.flows);
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        this.readTicks(buffer);
        this.flows = buffer.readBoolean();
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        this.shown.tick(this.ticks >= 0 ? 1 : 0);
        this.flow.tick(this.ticks >= 0 && this.flows ? 1 : 0);
        Level level = this.pylonLevel();
        if (this.ticks < 0 || level == null) return;
        this.look(level, fueled);
        double limit = this.limit();
        this.lengths = new float[this.lanes.length];
        for (int i = 0; i < this.lengths.length; i++) this.lengths[i] = (float) this.length(i, limit);
        this.ticks++;
        Vec3 aim = this.bearing(level), mouth = this.nozzle(level);
        float length = this.lengths[this.lengths.length / 2];
        for (float at = level.random.nextFloat(); at < length * this.shown.get(1); at += fueled ? 1 : 0.6F) EmberGrid.sparkle(level, mouth.add(aim.scale(at)), fueled ? 7 : 4);
        // Sparks where it ends.
        Vec3 end = mouth.add(aim.scale(length));
        for (int i = 0; i < (fueled ? 3 : 1); i++) {
            Vec3 off = new Vec3(level.random.nextGaussian(), level.random.nextGaussian(), level.random.nextGaussian()).scale(fueled ? 0.12 : 0.06).subtract(aim.scale(0.08));
            level.addParticle(Glint.spark(Metal.DAWNSTONE, 0.7F), end.x, end.y, end.z, off.x, off.y, off.z);
        }
    }

    @Override
    public AABB extent() {
        return this.ticks < 0 && this.shown.get(1) <= 0 ? super.extent() : this.mount().box(new AABB(-1.5, 0, -1.5, 2.5, 4 + this.range(true), 2.5).inflate(WIDTH * (this.swell() - 1), 0, WIDTH * (this.swell() - 1)));
    }
}
