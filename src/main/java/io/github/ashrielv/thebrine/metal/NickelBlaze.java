package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;

/**
 * Pulls everything magnetic to itself that lies around, and whole blocks out of the ground if it has to. All of that circles it, until it puts
 * one thing after the other above its head and shoots it at somebody. It keeps on collecting all the while. As long as there is nothing at all,
 * it fights like the Flicker, but with three arms.
 */
public class NickelBlaze extends MetalBlaze implements NickelMob {
    /** The phases of a throw: one thing goes above its head, a ring runs up its body, and it is off. */
    public static final int LIFT = 0, RING = 1, THROWN = 2;
    /** Ticks for that thing to get there, for the ring to get up, and for the rods to settle afterwards. */
    public static final int LIFTED = 10, CHARGE = 18, SETTLE = 9;
    /** How many things it can hold on to, and how many of them can be on their way to it at once. */
    public static final int CARRY = 6;
    private static final int AT_ONCE = 3;
    private static final double RANGE = 18, NEAR = 6.5, FAR = 12.5;
    /** How far it reaches for things and for blocks. */
    private static final double THINGS = 14;
    private static final int BLOCKS = 7, BLOCKS_HIGH = 4;
    /** How far around it they circle, and how far above its head one waits. */
    private static final double ORBIT = 1.9, ABOVE = 0.85;
    /** Ticks between two throws, and ticks with nothing in its grip until it sends out its arms. What it has just thrown needs some time to come back. */
    private static final int REST = 12, EMPTY = 45;
    /** Ticks after a fight until it lets go of everything. */
    private static final int PEACE = 60;
    private static final EntityDataAccessor<Byte> OUT = SynchedEntityData.defineId(NickelBlaze.class, EntityDataSerializers.BYTE);
    private final Arms arms = new Arms(this, OUT, this::rest, this::jolt, 0, 2, 8);
    private final List<Scrap> held = new ArrayList<>();
    private final Gleam gleam = new Gleam(this);
    @Nullable
    private Scrap raised;
    private int side = 1, search, empty, peace;
    private double turned;
    /** On clients: where each thing is that it is pulling at, and since when it has not heard of that. */
    private final Vec3[] reach = new Vec3[CARRY];
    private final int[] reachAt = new int[CARRY];

    public NickelBlaze(EntityType<? extends NickelBlaze> type, Level level) {
        super(type, level, Metal.NICKEL);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(OUT, (byte) 0);
    }

    @Override
    public Arms arms() {
        return this.arms;
    }

    // Fighting

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        this.watch(target);
        this.arms.consider(target, distance, sees);
        if (this.level() instanceof ServerLevel level) this.gather(level);
        this.empty = this.held.isEmpty() ? this.empty + 1 : 0;
        if (this.arms.isResetting()) {
            this.getNavigation().stop();
            return;
        }
        if (this.isReady() && sees) {
            Scrap next = this.held.stream().filter(scrap -> scrap.state() == Scrap.State.ORBITING).max(Comparator.comparingDouble(Scrap::force)).orElse(null);
            if (next != null && distance < RANGE) {
                this.raised = next;
                next.raise();
                this.moves.start(Move.HEAVE);
            } else if (this.empty > EMPTY && distance < Arms.RANGE) this.moves.start(Move.REACH);
            if (!this.moves.idle() && this.random.nextInt(3) == 0) this.side = -this.side;
        }
        boolean reach = this.moves.is(Move.REACH) || this.empty > EMPTY;
        Footwork.hold(this, target, distance, sees, reach ? Arms.NEAR : NEAR, reach ? Arms.FAR : FAR, this.moves.is(Move.HEAVE) ? 0.7 : reach ? 0.9 : 1.05, this.side * 0.6);
    }

    private boolean hasSomething() {
        return this.held.stream().anyMatch(scrap -> scrap.state() == Scrap.State.ORBITING);
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        if (move == Move.REACH) {
            // Something better has turned up.
            if (this.moves.phase() <= Arms.HOLD && this.hasSomething()) this.arms.standDown();
            else this.arms.perform(level, ticks);
            return;
        }
        LivingEntity target = this.getTarget();
        if (this.moves.phase() == THROWN) {
            if (ticks >= SETTLE) this.rest(REST + this.random.nextInt(8));
            return;
        }
        if (target == null || this.raised == null || this.raised.isRemoved()) {
            this.lower();
            return;
        }
        Vec3 at = this.above();
        this.raised.hover(at);
        this.raised.point(Combat.center(target).subtract(at));
        if (this.moves.phase() == LIFT) {
            if (ticks < LIFTED || ticks < LIFTED * 3 && this.raised.center().distanceToSqr(at) > 0.3) return;
            this.moves.nextPhase();
            this.playSound(Content.NICKEL_RING.get(), 1, 1);
            return;
        }
        // Not into a wall, if it can wait a little for a better moment.
        if (ticks < CHARGE || ticks < CHARGE + 25 && !Combat.isClear(this, this.raised.center(), Combat.center(target))) return;
        this.hurl(target);
        this.moves.nextPhase();
    }

    private void hurl(LivingEntity target) {
        Vec3 from = this.raised.center(), to = Combat.center(target);
        double time = from.distanceTo(to) / Scrap.SPEED;
        // A little ahead of those who run, but not so much that they could not get out of the way.
        to = to.add(target.getKnownMovement().multiply(1, 0, 1).scale(time * 0.6)).add(0, 0.5 * Scrap.GRAVITY * time * time, 0);
        this.raised.hurl(to.subtract(from).normalize().scale(Scrap.SPEED));
        this.held.remove(this.raised);
        this.raised = null;
        this.playSound(Content.NICKEL_HURL.get(), 1.4F, 0.95F + this.random.nextFloat() * 0.1F);
        this.jolt();
    }

    /** Changes its mind. */
    private void lower() {
        if (this.raised != null && !this.raised.isRemoved()) {
            this.raised.lower();
        }
        this.raised = null;
        if (this.moves.is(Move.HEAVE)) this.rest(8);
    }

    @Override
    public void standDown() {
        this.lower();
        this.arms.standDown();
    }

    /** Where the thing waits that it throws next. Under a low ceiling there is less room for that. */
    private Vec3 above() {
        Vec3 from = this.position().add(0, this.getBbHeight() - 0.3, 0);
        BlockHitResult ceiling = this.level().clip(new ClipContext(from, from.add(0, ABOVE + 0.8, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        double room = ceiling.getType() == HitResult.Type.MISS ? ABOVE + 0.3 : Math.min(ABOVE + 0.3, ceiling.getLocation().y - from.y - 0.4);
        return from.add(0, room, 0);
    }

    // Collecting

    /** What it could take, and how much it would like to. */
    private record Find(double worth, Supplier<Scrap> take) {
    }

    /** Reaches for the best thing in sight, now and then. */
    private void gather(ServerLevel level) {
        if (--this.search > 0) return;
        this.search = 9 + this.random.nextInt(7);
        long coming = this.held.stream().filter(Scrap::isComing).count();
        if (this.held.size() >= CARRY || coming >= AT_ONCE || !EventHooks.canEntityGrief(level, this)) return;
        List<Find> finds = new ArrayList<>();
        Vec3 middle = Combat.center(this);
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, this.getBoundingBox().inflate(THINGS), item -> item.isAlive() && !item.hasPickUpDelay() && item.getItem().is(Content.MAGNETIC_ITEMS))) {
            finds.add(new Find(this.worth(Scrap.force(item.getItem()) + 2, item.position()), () -> Combat.isClear(this, middle, Combat.center(item)) ? this.pick(item) : null));
        }
        BlockPos here = this.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(here.offset(-BLOCKS, -BLOCKS_HIGH, -BLOCKS), here.offset(BLOCKS, BLOCKS_HIGH, BLOCKS))) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || !Scrap.isLoose(level, pos, state)) continue;
            BlockPos at = pos.immutable();
            finds.add(new Find(this.worth(Scrap.force(state, level, at), Vec3.atCenterOf(at)), () -> this.isInReach(level, middle, at) ? this.rip(level, at, state) : null));
        }
        finds.sort(Comparator.comparingDouble(Find::worth).reversed());
        // Those that turn out to be behind something cost time, so it does not look at all of them.
        for (int i = 0; i < Math.min(finds.size(), 12); i++) {
            Scrap scrap = finds.get(i).take.get();
            if (scrap == null) continue;
            this.held.add(scrap);
            level.addFreshEntity(scrap);
            this.playSound(Content.NICKEL_GRAB.get(), 0.8F, 0.9F + this.random.nextFloat() * 0.25F);
            return;
        }
    }

    /** Not always the same, or it would dig a hole in the shape of a ball. */
    private double worth(double force, Vec3 at) {
        return force - at.distanceTo(this.position()) * 0.25 + this.random.nextDouble() * 4;
    }

    private Scrap pick(ItemEntity item) {
        // Only one of them if it is a whole stack.
        ItemStack left = item.getItem().copy(), one = left.split(1);
        Vec3 at = Combat.center(item);
        if (left.isEmpty()) item.discard();
        else item.setItem(left);
        return Scrap.item(this, this.freeSlot(), one, at);
    }

    @Nullable
    private Scrap rip(ServerLevel level, BlockPos pos, BlockState state) {
        for (Scrap other : level.getEntitiesOfClass(Scrap.class, new AABB(pos))) if (other.state() == Scrap.State.TEARING) return null;
        return Scrap.block(this, this.freeSlot(), pos, state);
    }

    /** Whether it sees one of its sides. The middle of a block in the ground would nearly always be behind the one next to it. */
    private boolean isInReach(ServerLevel level, Vec3 from, BlockPos pos) {
        Vec3 middle = Vec3.atCenterOf(pos), way = from.subtract(middle);
        for (Direction side : Direction.values()) {
            Vec3 out = Vec3.atLowerCornerOf(side.getNormal());
            if (out.dot(way) <= 0.5) continue;
            BlockHitResult hit = level.clip(new ClipContext(from, middle.add(out.scale(0.52)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(pos)) return true;
        }
        return false;
    }

    private int freeSlot() {
        for (int slot = 0; slot < CARRY; slot++) {
            int wanted = slot;
            if (this.held.stream().noneMatch(scrap -> scrap.slot() == wanted)) return slot;
        }
        return 0;
    }

    /** Whether this one is in its grip. After a break it gets hold of those again that it had. */
    boolean takes(Scrap scrap) {
        if (this.held.contains(scrap)) return true;
        if (scrap.state() == Scrap.State.LEAVING || this.held.size() >= CARRY || this.tickCount > 200) return scrap.state() == Scrap.State.LEAVING;
        return this.held.add(scrap);
    }

    @Override
    protected void serverTick(ServerLevel level) {
        this.arms.tick();
        this.held.removeIf(Entity::isRemoved);
        if (!this.getActiveEffects().isEmpty()) {
            // From before it was of nickel.
            this.removeAllEffects();
            this.gleam.show();
        }
        this.peace = this.getTarget() != null ? 0 : this.peace + 1;
        if (this.peace == PEACE) {
            this.lower();
            this.held.forEach(Scrap::leave);
            this.held.clear();
        }
        if (this.held.isEmpty()) return;
        this.turned += 0.11;
        Vec3 middle = this.position().add(0, 1, 0);
        int count = 0, place = 0;
        for (Scrap scrap : this.held) if (scrap != this.raised) count++;
        for (Scrap scrap : this.held) {
            if (scrap == this.raised) continue;
            double around = this.turned + place * Math.PI * 2 / count;
            // A little slanted, so that they do not all go around in a line.
            scrap.hover(middle.add(Math.cos(around) * ORBIT, Math.sin(around + 0.8) * 0.4 + Math.sin(this.turned * 0.7 + place * 2.1) * 0.15, Math.sin(around) * ORBIT));
            scrap.point(new Vec3(-Math.sin(around), 0.15, Math.cos(around)));
            place++;
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && !this.level().isClientSide) {
            this.held.forEach(Scrap::release);
            this.held.clear();
        }
        super.remove(reason);
    }

    // No effect

    @Override
    public Gleam gleam() {
        return this.gleam;
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return false;
    }

    @Override
    public boolean addEffect(MobEffectInstance effect, @Nullable Entity source) {
        this.gleam.show();
        return false;
    }

    @Override
    public void forceAddEffect(MobEffectInstance effect, @Nullable Entity source) {
        this.gleam.show();
    }

    /** See the Flicker. */
    @Override
    public boolean isAffectedByPotions() {
        this.gleam.show();
        return false;
    }

    // Looks

    @Override
    public void handleEntityEvent(byte event) {
        if (event == Gleam.EVENT) this.gleam.begin();
        else super.handleEntityEvent(event);
    }

    void reachFor(Scrap scrap) {
        int slot = Mth.clamp(scrap.slot(), 0, CARRY - 1);
        this.reach[slot] = scrap.center();
        this.reachAt[slot] = this.tickCount;
    }

    /** Where the thing is that it is pulling at with this hand, so to speak, or null if there is none. */
    @Nullable
    public Vec3 reaching(int slot) {
        return this.reach[slot] != null && this.tickCount - this.reachAt[slot] < 3 ? this.reach[slot] : null;
    }

    @Override
    protected float spinSpeed() {
        return this.moves.is(Move.HEAVE) && this.moves.phase() == RING ? 1.9F : this.arms.calm();
    }
}
