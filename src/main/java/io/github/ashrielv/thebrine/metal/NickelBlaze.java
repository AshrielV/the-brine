package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.Gunplay;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Bond;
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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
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
 * it fights like the Flicker, but with three arms. Forgelings are magnetic as well: it lifts them like the one that has made them does.
 * With the hat for it, it holds guns instead, see {@link Gunplay}: one on each of its tethers, spread out behind its head. Their ammunition circles it.
 * A tether that has to sweep up more of that lets go of its gun for as long as it takes, and with nothing left to shoot it goes back to throwing.
 */
public class NickelBlaze extends MetalBlaze implements NickelMob, Lifter, Gunplay.Supply {
    /** The phases of a throw: one thing goes above its head, a ring runs up its body, and it is off. */
    public static final int LIFT = 0, RING = 1, THROWN = 2;
    /** Ticks for that thing to get there, for the ring to get up, and for the rods to settle afterwards. */
    public static final int LIFTED = 10, CHARGE = 18, SETTLE = 9;
    /** How many things it can hold on to, and how many of them can be on their way to it at once. */
    public static final int CARRY = 6;
    /** How many weapons it wants to have around it all the time. There has to be room for other things as well. */
    private static final int ARMS = 4;
    private static final int AT_ONCE = 3;
    private static final double RANGE = 18, NEAR = 6.5, FAR = 12.5;
    /** How far it reaches for things and for blocks. */
    private static final double THINGS = 14;
    private static final int BLOCKS = 7, BLOCKS_HIGH = 4;
    /** How far around it they circle, and how far above its head one waits. */
    private static final double ORBIT = 1.9, ABOVE = 0.85;
    /** How far around it forgelings circle, with and without other things in between. */
    private static final double INNER = 1.75, OUTER = 2.75;
    /** Ticks between two throws, and ticks with nothing in its grip until it sends out its arms. What it has just thrown needs some time to come back. */
    private static final int REST = 12, EMPTY = 45;
    /** Ticks after a fight until it lets go of everything. */
    private static final int PEACE = 60;
    private static final EntityDataAccessor<Byte> OUT = SynchedEntityData.defineId(NickelBlaze.class, EntityDataSerializers.BYTE);
    private final Arms arms = new Arms(this, OUT, this::rest, this::jolt, 0, 2, 8);
    /** How many of its arms may move the walls of a constantan blaze. The last one is always there for something else. */
    private static final int HELPS = 2;
    /** How many guns it has tethers for, how far those are from the middle of the fan, and how far apart they are, in radians. */
    public static final int FAN = 3;
    private static final double FAN_RADIUS = 1.65, FAN_STEP = 0.85, FAN_BACK = 0.65, FAN_HEIGHT = 1.35;
    /** How many stacks of ammunition circle it at most, and ticks from when a gun is let go until its tether is free. */
    public static final int STACKS = 6;
    private static final int LET_GO = 7;
    /** How far they shoot, and ticks from when it sees somebody until the first one does, and from each of them to the next one. */
    private static final double GUN_RANGE = 32;
    private static final int AIM = 14, STAGGER = 3;
    private final List<Scrap> guns = new ArrayList<>(), ammo = new ArrayList<>();
    /** What a tether is sweeping up right now, and the gun that it had to let go of for that. */
    @Nullable
    private Scrap swept, spare;
    private int spareSince;
    private boolean wields;
    private final List<Scrap> held = new ArrayList<>();
    private final Gleam gleam = new Gleam(this);
    @Nullable
    private Scrap raised;
    private int side = 1, search, empty, peace, escort;
    private double turned, ring = INNER;
    /** Which way the fan is turned, in degrees, for how long the guns have had somebody to aim at, and when it has last fought. */
    private float fan;
    private int aimed, fought = -100;
    private boolean seen;
    /** On clients: where each thing is that it is pulling at, and since when it has not heard of that. */
    private final Vec3[] reach = new Vec3[CARRY + InvarBlaze.CIRCLE];
    private final int[] reachAt = new int[CARRY + InvarBlaze.CIRCLE];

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
        this.fought = this.tickCount;
        this.seen = sees && distance < GUN_RANGE;
        this.arms.consider(target, distance, sees);
        if (this.level() instanceof ServerLevel level) {
            if (!this.wields) this.gather(level, false);
            if (!this.wields && this.tickCount % 9 == 0) this.liftForgeling(level);
        }
        this.empty = this.held.isEmpty() && !this.wields ? this.empty + 1 : 0;
        if (this.arms.isResetting()) {
            this.getNavigation().stop();
            return;
        }
        if (this.isReady() && sees && !this.wields) {
            Scrap next = this.held.stream().filter(scrap -> scrap.state() == Scrap.State.ORBITING).max(Comparator.comparingDouble(Scrap::force)).orElse(null);
            if (next != null && distance < RANGE) {
                this.raised = next;
                next.raise();
                this.moves.start(Move.HEAVE);
            } else if (this.empty > EMPTY && distance < Arms.RANGE) this.moves.start(Move.REACH);
            if (!this.moves.idle() && this.random.nextInt(3) == 0) this.side = -this.side;
        }
        boolean reach = this.moves.is(Move.REACH) || this.empty > EMPTY;
        // Forgelings do not shoot that far.
        boolean closer = this.escort > 0;
        Footwork.hold(this, target, distance, sees, closer ? InvarBlaze.CLOSER : reach ? Arms.NEAR : NEAR, closer ? InvarBlaze.CLOSE : reach ? Arms.FAR : FAR, this.moves.is(Move.HEAVE) ? 0.7 : reach ? 0.9 : 1.05, this.side * 0.6);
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
        BlockHitResult ceiling = SubLevels.clip(this.level(), new ClipContext(from, from.add(0, ABOVE + 0.8, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        double room = ceiling.getType() == HitResult.Type.MISS ? ABOVE + 0.3 : Math.min(ABOVE + 0.3, ceiling.getLocation().y - from.y - 0.4);
        return from.add(0, room, 0);
    }

    // Collecting

    /** What it could take, and how much it would like to. */
    private record Find(double worth, Supplier<Scrap> take) {
    }

    /** Reaches for the best thing in sight, now and then. */
    private void gather(ServerLevel level, boolean armsOnly) {
        if (--this.search > 0) return;
        this.search = 9 + this.random.nextInt(7);
        long coming = this.held.stream().filter(Scrap::isComing).count();
        if (this.held.size() >= CARRY || coming >= AT_ONCE || !EventHooks.canEntityGrief(level, this)) return;
        List<Find> finds = new ArrayList<>();
        Vec3 middle = Combat.center(this);
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, this.getBoundingBox().inflate(THINGS), item -> item.isAlive() && !item.hasPickUpDelay() && item.getItem().is(armsOnly ? Content.FORGED_ARMS : Content.MAGNETIC_ITEMS))) {
            finds.add(new Find(this.worth(Scrap.force(item.getItem()) + 2, item.position()), () -> Combat.isClear(this, middle, Combat.center(item)) ? this.pick(item) : null));
        }
        BlockPos here = this.blockPosition();
        if (!armsOnly) for (BlockPos pos : BlockPos.betweenClosed(here.offset(-BLOCKS, -BLOCKS_HIGH, -BLOCKS), here.offset(BLOCKS, BLOCKS_HIGH, BLOCKS))) {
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

    // Guns

    /** Whether it has the right hat on. */
    public boolean isGunslinger() {
        ItemStack hat = this.getItemBySlot(EquipmentSlot.HEAD);
        return Gunplay.LOADED && (hat.is(Content.COWBOY_HATS) || hat.is(Content.TRICORNES));
    }

    /** Whether this is a gun, and one that goes with its hat. */
    public boolean canWield(ItemStack gun) {
        if (!Gunplay.isGun(gun)) return false;
        ItemStack hat = this.getItemBySlot(EquipmentSlot.HEAD);
        return hat.is(Content.COWBOY_HATS) && gun.is(Content.COWBOY_GUNS) || hat.is(Content.TRICORNES) && (gun.is(Content.TRICORNE_GUNS) || !gun.is(Content.COWBOY_GUNS));
    }

    /** Whether nothing that it shoots hits this one. */
    public boolean passesBy(Entity other) {
        return Combat.spares(this, other);
    }

    private void sling(ServerLevel level) {
        this.guns.removeIf(Entity::isRemoved);
        this.ammo.removeIf(Entity::isRemoved);
        if (!this.isGunslinger()) {
            this.disarm();
            return;
        }
        // Somebody has given it the other hat.
        for (Scrap gun : List.copyOf(this.guns)) if (!this.canWield(gun.item())) {
            gun.release();
            this.guns.remove(gun);
        }
        if (this.guns.size() < FAN && this.swept == null && this.tickCount % 8 == 0 && EventHooks.canEntityGrief(level, this)) this.pickGun(level);
        this.sweep(level);
        this.wield(level);
        if (this.guns.isEmpty()) return;
        LivingEntity target = this.tickCount - this.fought < 3 ? this.getTarget() : null;
        this.aimed = target != null && this.seen ? this.aimed + 1 : Math.max(0, this.aimed - 1);
        float wanted = target != null ? (float) Math.toDegrees(Math.atan2(this.getX() - target.getX(), target.getZ() - this.getZ())) : this.yBodyRot;
        this.fan = Mth.rotLerp(0.25F, this.fan, wanted);
        Vec3 ahead = Vec3.directionFromRotation(0, this.fan), right = new Vec3(-ahead.z, 0, ahead.x);
        Vec3 middle = this.position().add(0, FAN_HEIGHT, 0).subtract(ahead.scale(FAN_BACK));
        for (int i = 0; i < this.guns.size(); i++) {
            Scrap gun = this.guns.get(i);
            gun.stow(!this.wields || gun == this.spare);
            if (gun.state() == Scrap.State.STOWED) {
                gun.idle(level, this);
                continue;
            }
            double angle = (i - (this.guns.size() - 1) / 2.0) * FAN_STEP, sway = Math.sin(this.tickCount * 0.08 + i * 1.7) * 0.05;
            Vec3 out = right.scale(Math.sin(angle)).add(0, Math.cos(angle), 0);
            gun.hover(middle.add(out.scale(FAN_RADIUS + sway)));
            // While there is nobody to aim at they are spread out like the tail of a peacock.
            gun.aim(level, this, target != null ? Combat.center(target).subtract(gun.center()).normalize() : out, target != null && this.seen && this.aimed > AIM + i * STAGGER);
        }
    }

    /** All of its tethers are busy as long as there is anything to shoot with. Everything else has to go then. */
    private void wield(ServerLevel level) {
        this.wields = !this.guns.isEmpty() && (this.rounds() > 0 || this.guns.stream().anyMatch(gun -> Gunplay.isLoaded(gun.item())));
        if (!this.wields) return;
        // It has begun to sweep while it had nothing to shoot with, so that tether is still busy.
        if (this.swept != null && this.spare == null && this.guns.size() >= FAN) this.spare = this.guns.stream().filter(gun -> gun.slot() == this.swept.slot()).findAny().orElse(this.guns.get(0));
        this.standDown();
        if (this.held.stream().anyMatch(scrap -> !ForgedArms.isOne(scrap.item())) || this.escort > 0) {
            this.letGo(level);
            this.escort = 0;
        }
    }

    /** Guns and ammunition fall to the ground. */
    private void disarm() {
        this.guns.forEach(Scrap::release);
        this.guns.clear();
        this.ammo.forEach(Scrap::release);
        this.ammo.clear();
        this.swept = this.spare = null;
        this.wields = false;
    }

    // Ammunition

    @Override
    public int rounds() {
        return this.ammo.stream().filter(scrap -> !scrap.isRemoved() && scrap.state() == Scrap.State.ORBITING).mapToInt(scrap -> scrap.item().getCount()).sum();
    }

    @Override
    public void spend(int rounds) {
        for (Scrap scrap : this.ammo) {
            if (rounds <= 0) return;
            if (scrap.isRemoved() || scrap.state() != Scrap.State.ORBITING) continue;
            int count = Math.min(rounds, scrap.item().getCount());
            scrap.use(count);
            rounds -= count;
        }
    }

    /** Somebody hands it a whole stack. Runs on both sides. Returns whether it has any use for that. */
    public boolean load(Player player, ItemStack stack) {
        if (!this.isGunslinger() || !Gunplay.isAmmo(stack)) return false;
        if (!(this.level() instanceof ServerLevel level) || this.ammo.size() >= STACKS) return true;
        this.addAmmo(level, stack.consumeAndReturn(stack.getCount(), player), player.getEyePosition().add(player.getLookAngle().scale(0.6)).subtract(0, 0.3, 0), 0).settle();
        return true;
    }

    private Scrap addAmmo(ServerLevel level, ItemStack stack, Vec3 at, int slot) {
        Scrap scrap = Scrap.item(this, slot, stack, at);
        this.ammo.add(scrap);
        level.addFreshEntity(scrap);
        this.playSound(Content.NICKEL_GRAB.get(), 0.8F, 1.1F + this.random.nextFloat() * 0.2F);
        return scrap;
    }

    private boolean isBusy(int slot) {
        return this.guns.stream().anyMatch(gun -> gun.slot() == slot && gun.state() != Scrap.State.STOWED);
    }

    /** Takes the bullets that lie around, one stack after the other. With a gun on every tether it has to let go of one of those first. */
    private void sweep(ServerLevel level) {
        for (int i = this.ammo.size() - 1; i > 0; i--) {
            Scrap last = this.ammo.get(i);
            for (int j = 0; j < i && !last.isRemoved() && last.state() == Scrap.State.ORBITING; j++) if (this.ammo.get(j).state() == Scrap.State.ORBITING) last.mergeInto(this.ammo.get(j));
        }
        this.ammo.removeIf(Entity::isRemoved);
        if (this.swept != null && (this.swept.isRemoved() || !this.swept.isComing())) this.swept = null;
        if (this.spare != null && !this.guns.contains(this.spare)) this.spare = null;
        if (this.swept != null || this.tickCount % 4 != 0) return;
        Vec3 middle = Combat.center(this);
        ItemEntity next = this.ammo.size() >= STACKS || !EventHooks.canEntityGrief(level, this) ? null
                : level.getEntitiesOfClass(ItemEntity.class, this.getBoundingBox().inflate(THINGS), item -> item.isAlive() && !item.hasPickUpDelay() && Gunplay.isAmmo(item.getItem()) && Combat.isClear(this, middle, Combat.center(item)))
                .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (next == null) {
            this.spare = null;
            return;
        }
        if (this.wields && this.guns.size() >= FAN) {
            if (this.spare == null) {
                // Rather one that cannot shoot anyway.
                this.spare = this.guns.stream().filter(Scrap::isWielded).min(Comparator.comparingInt(gun -> gun.isLoading() ? 0 : Gunplay.isLoaded(gun.item()) ? 2 : 1)).orElse(null);
                this.spareSince = this.tickCount;
                return;
            }
            if (this.tickCount - this.spareSince < LET_GO) return;
        }
        ItemStack stack = next.getItem().copy();
        Vec3 at = Combat.center(next);
        next.discard();
        // On the tether that has nothing else to do.
        int slot = 0;
        while (slot < FAN - 1 && this.isBusy(slot)) slot++;
        this.swept = this.addAmmo(level, stack, at, slot);
    }

    private void pickGun(ServerLevel level) {
        Vec3 middle = Combat.center(this);
        ItemEntity next = level.getEntitiesOfClass(ItemEntity.class, this.getBoundingBox().inflate(THINGS), item -> item.isAlive() && !item.hasPickUpDelay() && this.canWield(item.getItem()) && Combat.isClear(this, middle, Combat.center(item)))
                .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (next == null) return;
        ItemStack left = next.getItem().copy(), gun = left.split(1);
        Vec3 at = Combat.center(next);
        if (left.isEmpty()) next.discard();
        else next.setItem(left);
        Gunplay.name(gun, level);
        int slot = 0;
        for (int i = 0; i < this.guns.size(); i++) if (this.guns.get(i).slot() == slot) {
            slot++;
            i = -1;
        }
        Scrap scrap = Scrap.item(this, slot, gun, at);
        this.guns.add(scrap);
        level.addFreshEntity(scrap);
        this.playSound(Content.NICKEL_GRAB.get(), 0.8F, 0.9F + this.random.nextFloat() * 0.25F);
    }

    // Forgelings

    private List<Forgeling> lifted(ServerLevel level) {
        return level.getEntitiesOfClass(Forgeling.class, this.getBoundingBox().inflate(THINGS + 4), one -> one.lifter() == this);
    }

    /** Whether it may have this one: only those on its side, and only if their maker can do without. */
    private boolean canLift(Forgeling one) {
        if (one.state() != Forgeling.State.ROLLING || !(one.maker() instanceof InvarBlaze maker) || !maker.spares(one)) return false;
        return Bond.of(this) == null ? Bond.of(one) == null && maker.getTarget() != this : Bond.befriends(this, one);
    }

    /** One after the other. */
    private void liftForgeling(ServerLevel level) {
        List<Forgeling> lifted = this.lifted(level);
        this.escort = lifted.size();
        if (this.escort >= InvarBlaze.CIRCLE) return;
        Vec3 middle = Combat.center(this);
        Forgeling next = level.getEntitiesOfClass(Forgeling.class, this.getBoundingBox().inflate(THINGS), one -> this.canLift(one) && Combat.isClear(this, middle, Combat.center(one)))
                .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (next == null) return;
        for (int slot = 0; slot < InvarBlaze.CIRCLE; slot++) {
            int wanted = slot;
            if (lifted.stream().anyMatch(one -> one.slot() == wanted)) continue;
            next.orbit(this, slot);
            break;
        }
        this.playSound(Content.NICKEL_GRAB.get(), 0.8F, 1.15F + this.random.nextFloat() * 0.2F);
    }

    /** Against the direction of everything else that circles it. */
    @Override
    public Vec3 orbit(int slot) {
        double around = slot * Mth.TWO_PI / InvarBlaze.CIRCLE - this.tickCount * 0.065;
        return this.position().add(Math.cos(around) * this.ring, 0.8 + Math.sin(this.tickCount * 0.09 + slot * 2.1) * 0.22, Math.sin(around) * this.ring);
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

    /** Whether an invar blaze could make it happy. */
    boolean wantsArms() {
        return this.getTarget() == null && !this.wields && this.held.size() < CARRY && this.held.stream().filter(scrap -> ForgedArms.isOne(scrap.item())).count() < ARMS;
    }

    /** Takes a weapon that was made for it. */
    boolean arm(ServerLevel level, ItemStack weapon, Vec3 at) {
        if (this.held.size() >= CARRY) return false;
        Scrap scrap = Scrap.item(this, this.freeSlot(), weapon, at);
        this.held.add(scrap);
        level.addFreshEntity(scrap);
        this.playSound(Content.NICKEL_GRAB.get(), 0.8F, 1);
        return true;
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
        if (this.held.contains(scrap) || this.guns.contains(scrap) || this.ammo.contains(scrap)) return true;
        if (scrap.isAmmo()) return this.isGunslinger() && this.ammo.size() < STACKS && this.tickCount <= 200 && this.ammo.add(scrap);
        if (scrap.isGun()) return this.canWield(scrap.item()) && this.guns.size() < FAN && this.tickCount <= 200 && this.guns.add(scrap);
        if (scrap.state() == Scrap.State.LEAVING || this.held.size() >= CARRY || this.tickCount > 200) return scrap.state() == Scrap.State.LEAVING;
        return this.held.add(scrap);
    }

    @Override
    protected void serverTick(ServerLevel level) {
        this.arms.tick();
        this.arms.help(level, this.wields ? 0 : HELPS);
        this.held.removeIf(Entity::isRemoved);
        this.sling(level);
        if (!this.getActiveEffects().isEmpty()) {
            // From before it was of nickel.
            this.removeAllEffects();
            this.gleam.show();
        }
        this.peace = this.getTarget() != null ? 0 : this.peace + 1;
        // Before it calms down it picks up the weapons that were made for it, and it does not let go of those.
        if (this.peace > 0 && this.peace < PEACE && !this.wields) this.gather(level, true);
        if (this.peace == PEACE) this.letGo(level);
        List<Scrap> circling = new ArrayList<>(this.held);
        circling.addAll(this.ammo);
        for (Scrap gun : this.guns) if (gun.state() == Scrap.State.STOWED) circling.add(gun);
        this.ring += Mth.clamp((circling.isEmpty() ? INNER : OUTER) - this.ring, -0.05, 0.05);
        if (circling.isEmpty()) return;
        this.turned += 0.11;
        Vec3 middle = this.position().add(0, 1, 0);
        int count = 0, place = 0;
        for (Scrap scrap : circling) if (scrap != this.raised) count++;
        for (Scrap scrap : circling) {
            if (scrap == this.raised) continue;
            double around = this.turned + place * Math.PI * 2 / count;
            // A little slanted, so that they do not all go around in a line.
            scrap.hover(middle.add(Math.cos(around) * ORBIT, Math.sin(around + 0.8) * 0.4 + Math.sin(this.turned * 0.7 + place * 2.1) * 0.15, Math.sin(around) * ORBIT));
            scrap.point(new Vec3(-Math.sin(around), 0.15, Math.cos(around)));
            place++;
        }
    }

    /** Of everything but the weapons that were made for it. */
    private void letGo(ServerLevel level) {
        this.lower();
        this.held.stream().filter(scrap -> !ForgedArms.isOne(scrap.item())).forEach(Scrap::leave);
        this.held.removeIf(scrap -> !ForgedArms.isOne(scrap.item()));
        this.lifted(level).forEach(Forgeling::letGo);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && !this.level().isClientSide) {
            this.disarm();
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
        this.reachFor(Mth.clamp(scrap.slot(), 0, CARRY - 1), scrap.center());
    }

    void reachFor(Forgeling forgeling) {
        this.reachFor(CARRY + forgeling.slot(), Combat.center(forgeling));
    }

    private void reachFor(int slot, Vec3 at) {
        this.reach[slot] = at;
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
