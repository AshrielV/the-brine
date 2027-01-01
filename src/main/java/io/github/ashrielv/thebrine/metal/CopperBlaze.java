package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Bond;
import io.github.ashrielv.thebrine.pet.FollowOwnerGoal;
import io.github.ashrielv.thebrine.pet.GuardOwnerGoal;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.Locale;
import java.util.Optional;

/**
 * Kicks out one rod after the other. It drinks up any fluid it comes across, and whoever hurts it or its owner gets hosed down with that:
 * see {@link Drench} for what the fluid does to them.
 */
public class CopperBlaze extends MetalBlaze implements CopperMob, Beamer {
    private static final EntityDataAccessor<Integer> CONDUCTOR = SynchedEntityData.defineId(CopperBlaze.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LENT = SynchedEntityData.defineId(CopperBlaze.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> OXIDATION = SynchedEntityData.defineId(CopperBlaze.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> KICKED = SynchedEntityData.defineId(CopperBlaze.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> FLUID = SynchedEntityData.defineId(CopperBlaze.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> AMOUNT = SynchedEntityData.defineId(CopperBlaze.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Vector3f> JET_END = SynchedEntityData.defineId(CopperBlaze.class, EntityDataSerializers.VECTOR3);

    /** Ticks until a rod hits, and until the next one may follow. */
    public static final int HIT = 5, END = 11;
    public static final double REACH = 6;
    private static final double STRENGTH = 1;
    private static final int REST = 5;

    /** How long each ring takes to go down and to come up again. While one comes up, the next goes down. */
    public static final int DIP = 12;
    /** Ticks until the fluid lets go of the ground, and until it is where it belongs. */
    public static final int LIFT = 3 * DIP, DRUNK = LIFT + 14;
    /** How far above the fluid it floats while it drinks. */
    public static final double ABOVE = 0.2;

    /** Ticks until the rings are out of the way, and until they are back. */
    public static final int OPEN = 9, CLOSE = 12;
    /** How far up its heart is, where the fluid spins and the stream begins. */
    public static final double HEART = 0.8;
    /** How far the stream goes, how far away is far enough, and how many blocks the stream gets ahead in a tick. */
    private static final double RANGE = 16.5, FAR_ENOUGH = 15, FLOW = 1.7;
    /** How fast the stream pushes someone, at most, and how much faster they get with every tick. */
    private static final double PUSH = 0.62, SHOVE = 0.2;
    /** How far the stream can turn in a tick, in radians. */
    private static final double TURN = 0.2;
    /** Ticks for which it stays angry, and after which it stops hosing down a wall. */
    private static final int GRUDGE = 80, OUT_OF_SIGHT = 20;

    private final Patina patina = new Patina(this, this.moves, OXIDATION);
    private final Horn horn = new Horn(this, CONDUCTOR);
    private final Duty duty = new Duty(this, REACH - 1.2);
    /** Without most of its rods it cannot take up any fluid. */
    private final Loans loans = new Loans(this, LENT, () -> this.isAlive() && !this.isStiff(), 4, 6, 5, 7, 8, 10, 9, 11);
    private final Tank tank = new Tank(this, FLUID, AMOUNT);
    private final Beam jet = new Beam(this, JET_END);
    @Nullable
    private BlockPos source;
    /** Who gets hosed down, or will be as soon as possible. */
    @Nullable
    private LivingEntity victim;
    private int grudge, unseen, kicks;
    private double front;
    private Vec3 direction = Vec3.ZERO;

    public CopperBlaze(EntityType<? extends CopperBlaze> type, Level level) {
        super(type, level, Metal.COPPER);
        this.setPathfindingMalus(PathType.WATER, 0);
        this.setPathfindingMalus(PathType.WATER_BORDER, 0);
        if (!level.isClientSide) this.goalSelector.addGoal(3, this.duty.goal());
    }

    public static void listen(IEventBus bus) {
        bus.addListener((LivingDamageEvent.Post event) -> {
            LivingEntity hurt = event.getEntity();
            if (hurt.level().isClientSide || !(event.getSource().getEntity() instanceof LivingEntity attacker) || attacker == hurt) return;
            if (hurt instanceof CopperBlaze blaze) blaze.resent(attacker);
            if (!(hurt instanceof Player owner)) return;
            for (CopperBlaze blaze : hurt.level().getEntitiesOfClass(CopperBlaze.class, hurt.getBoundingBox().inflate(RANGE))) {
                Bond bond = Bond.of(blaze);
                if (bond != null && bond.owner().equals(owner.getUUID())) blaze.resent(attacker);
            }
        });
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(LENT, 0);
        builder.define(CONDUCTOR, -1);
        builder.define(OXIDATION, 0);
        builder.define(KICKED, (float) REACH);
        builder.define(FLUID, 0);
        builder.define(AMOUNT, 0);
        builder.define(JET_END, new Vector3f());
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(3, new DrinkGoal(this));
    }

    @Override
    protected Goal createFollowGoal() {
        return new FollowOwnerGoal(this, 4, 2.5);
    }

    @Override
    protected Goal createDefendGoal() {
        return new GuardOwnerGoal(this);
    }

    @Override
    protected Goal createRevengeGoal() {
        return GuardOwnerGoal.revenge(this);
    }

    // The kicks

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        if (this.moves.is(Move.JET) || this.horn.isPlaying()) {
            this.getNavigation().stop();
            return;
        }
        this.watch(target);
        this.hover().setAltitude(target.getY() + 0.3);
        double gap = Kick.gap(this, target);
        if (sees && gap < REACH - 0.5 && this.isReady()) this.kick();
        if (!this.duty.steer(target)) Footwork.hold(this, target, gap, sees, 2, REACH - 1.5, this.moves.idle() ? 1.1 : 0.6, 0);
    }

    /** From the top, the middle and the bottom ring in turn, on alternate sides. */
    private void kick() {
        int kick = this.kicks++, rod = kick % 3 * 4 + kick / 3 % 4;
        // It always keeps those at the top.
        this.setActiveRod(this.loans.isOut(rod) ? kick % 4 : rod, (kick & 1) == 0 ? 1 : -1);
        this.entityData.set(KICKED, Kick.guess(this, this.getTarget(), REACH));
        this.moves.start(Move.KICK);
    }

    private void performKick(ServerLevel level, int ticks) {
        LivingEntity target = this.getTarget();
        if (ticks == HIT) {
            Vec3 aim = target != null ? Combat.center(target).subtract(Combat.center(this)).normalize() : this.getLookAngle();
            this.playSound(Content.COPPER_KICK.get(), 0.7F, 1.1F + this.activeRod() / 4 * 0.12F);
            this.entityData.set(KICKED, (float) Kick.strike(level, this, aim, REACH, STRENGTH, 1));
            this.setDeltaMovement(this.getDeltaMovement().subtract(aim.x * 0.1, 0, aim.z * 0.1));
        }
        if (ticks < END) return;
        if (target != null && target.isAlive() && Kick.gap(this, target) < REACH - 0.2 && this.hasLineOfSight(target)) this.kick();
        else this.rest(REST);
    }

    @Override
    public void standDown() {
        if (this.moves.is(Move.KICK) && this.moves.ticks() < HIT) this.moves.end();
    }

    @Override
    public float kickReach() {
        return this.entityData.get(KICKED);
    }

    @Override
    public Duty duty() {
        return this.duty;
    }

    @Override
    public Horn horn() {
        return this.horn;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && !this.level().isClientSide && source.getEntity() != null) this.horn.onHit();
        return hurt;
    }

    @Override
    public void handleEntityEvent(byte event) {
        if (event == Horn.NOTE) this.horn.pop();
        else super.handleEntityEvent(event);
    }

    @Override
    public Loans loans() {
        return this.loans;
    }

    // The drink

    Tank tank() {
        return this.tank;
    }

    /** What it carries, which is nothing while it is empty. */
    public Fluid fluid() {
        return this.tank.fluid();
    }

    /** From 0 to 1. */
    public float fullness() {
        return (float) this.tank.amount() / Tank.FULL;
    }

    /**
     * Lets a player pour a bucket into it, or fill an empty one from it. Runs on both sides.
     * Returns whether that is what the click was about, even if there was no room for it, or else they would pour it onto the ground.
     */
    public boolean pour(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        Optional<FluidStack> brought = FluidUtil.getFluidContained(held);
        if (brought.isEmpty() && !FluidUtil.tryFillContainer(held, this.tank, Integer.MAX_VALUE, null, false).isSuccess()) return false;
        if (this.level().isClientSide) return true;
        Component name = this.getDisplayName(), message;
        FluidStack old = this.tank.getFluidInTank(0);
        if (FluidUtil.interactWithFluidHandler(player, hand, this.tank)) {
            FluidStack now = this.tank.getFluidInTank(0);
            message = now.isEmpty() ? Component.translatable("the_brine.tank.empty", name)
                    : Component.translatable("the_brine.tank", name, String.format(Locale.ROOT, now.getAmount() % 1000 == 0 ? "%.0f" : "%.1f", now.getAmount() / 1000F), Tank.FULL / Tank.BUCKET, now.getHoverName());
        } else {
            FluidStack refused = brought.orElse(old);
            boolean other = !old.isEmpty() && !refused.is(old.getFluid());
            message = Component.translatable(other ? "the_brine.tank.other" : "the_brine.tank.full", name, (other ? old : refused).getHoverName());
        }
        player.displayClientMessage(message, true);
        return true;
    }

    /** Where it floats while it drinks this block. */
    static Vec3 above(BlockPos source) {
        return source.getBottomCenter().add(0, 0.9 + ABOVE, 0);
    }

    void settleAbove(BlockPos source) {
        Vec3 way = above(source).subtract(this.position());
        this.getNavigation().stop();
        this.setDeltaMovement(this.getDeltaMovement().lerp(way.scale(0.35), 0.5));
        this.hover().setAltitude(above(source).y);
    }

    void drink(BlockPos source) {
        this.source = source;
        this.moves.start(Move.DRINK);
    }

    private void performDrink(ServerLevel level, int ticks) {
        if (this.source == null) {
            this.moves.end();
            return;
        }
        this.settleAbove(this.source);
        BlockState state = level.getBlockState(this.source);
        Fluid fluid = state.getFluidState().getType();
        if (ticks < LIFT) {
            if (ticks % DIP == DIP - 4) {
                this.playSound(Content.COPPER_DIP.get(), 0.6F, 0.9F + ticks * 0.01F);
                Vec3 at = above(this.source).subtract(0, ABOVE, 0);
                level.sendParticles(new Droplet(fluid), at.x, at.y + 0.05, at.z, 10, 0.3, 0.02, 0.3, 0.05);
            }
        } else if (ticks == LIFT) {
            // Somebody else may have been faster.
            if (!state.getFluidState().isSource() || !this.tank.takes(fluid)) {
                this.source = null;
                this.rest(10);
                return;
            }
            SoundEvent sound = fluid.getFluidType().getSound(this, SoundActions.BUCKET_FILL);
            this.playSound(sound != null ? sound : SoundEvents.BUCKET_FILL, 1, 0.9F);
            this.tank.fill(fluid);
            if (EventHooks.canEntityGrief(level, this)) level.setBlock(this.source, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        } else if (ticks >= DRUNK) {
            this.source = null;
            this.rest(4);
        }
    }

    // The stream

    /** Somebody has hurt it or its owner. */
    private void resent(LivingEntity attacker) {
        if (this.moves.is(Move.JET) || Bond.protects(this, attacker) || !this.canAttack(attacker)) return;
        this.victim = attacker;
        this.grudge = GRUDGE;
    }

    private boolean isInRange(LivingEntity victim) {
        return victim.isAlive() && victim.level() == this.level() && this.distanceTo(victim) < FAR_ENOUGH;
    }

    private void performJet(ServerLevel level, int ticks) {
        LivingEntity victim = this.victim;
        this.getNavigation().stop();
        if (this.moves.phase() == 2) {
            if (ticks < CLOSE) return;
            this.victim = null;
            this.rest(REST);
            return;
        }
        boolean over = victim == null || !this.isInRange(victim) || this.tank.amount() == 0 || this.isStiff();
        if (!over) {
            this.unseen = this.hasLineOfSight(victim) ? 0 : this.unseen + 1;
            over = this.unseen > OUT_OF_SIGHT;
        }
        if (over) {
            while (this.moves.phase() < 2) this.moves.nextPhase();
            return;
        }
        Vec3 wanted = Combat.center(victim).subtract(this.heart()).normalize();
        this.direction = this.moves.phase() == 0 ? wanted : Combat.turn(this.direction, wanted, TURN);
        this.face(this.direction);
        if (this.moves.phase() == 0) {
            if (ticks == 1) this.playSound(Content.COPPER_OPEN.get(), 1, 1);
            this.front = 0;
            this.entityData.set(JET_END, new Vector3f(0, (float) HEART, 0));
            if (ticks >= OPEN) this.moves.nextPhase();
            return;
        }
        Fluid fluid = this.tank.fluid();
        this.front = Math.min(this.front + FLOW, RANGE);
        HitResult hit = Combat.ray(this, this.heart(), this.direction, this.front);
        Vec3 end = Combat.end(hit, this.heart(), this.direction);
        if (hit instanceof EntityHitResult entity && entity.getEntity() instanceof LivingEntity wet) this.hose(wet, fluid);
        // What is in the way holds it up, and it has to get going again from there.
        this.front = Math.max(end.distanceTo(this.heart()), 0.5);
        this.entityData.set(JET_END, end.subtract(this.position()).toVector3f());
        if (ticks % 4 == 0) this.playSound(Content.COPPER_JET.get(), 0.8F, 0.9F + this.random.nextFloat() * 0.2F);
        this.tank.drain();
    }

    private Vec3 heart() {
        return this.position().add(0, HEART, 0);
    }

    private void face(Vec3 direction) {
        float yaw = (float) (Mth.atan2(direction.z, direction.x) * Mth.RAD_TO_DEG) - 90;
        this.getLookControl().setLookAt(this.getEyePosition().add(direction.scale(10)));
        this.setYRot(yaw);
        this.setYHeadRot(yaw);
        this.yBodyRot = yaw;
    }

    private void hose(LivingEntity victim, Fluid fluid) {
        // Nobody knows what it is like to stand in one that only exists in buckets.
        if (Tank.isInWorld(fluid)) Drench.soak(victim, fluid);
        // So that they know whom to thank for it, and so does the game if the fluid is the end of them.
        if (this.tickCount % 10 == 0) victim.setLastHurtByMob(this);
        double resistance = 1 - Mth.clamp(victim.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0, 1);
        double missing = PUSH - victim.getDeltaMovement().dot(this.direction);
        if (missing <= 0 || resistance <= 0) return;
        victim.setDeltaMovement(victim.getDeltaMovement().add(this.direction.scale(Math.min(missing, SHOVE) * resistance)));
        victim.hasImpulse = true;
        victim.hurtMarked = true;
    }

    /** Whether there is a stream, and how strong it is. */
    @Override
    public float beamPower(float partialTick) {
        if (!this.moves.is(Move.JET) || this.moves.phase() == 0) return 0;
        float ticks = this.moves.ticks(partialTick);
        return this.moves.phase() == 1 ? Math.min((ticks + 1) / 3, 1) : Math.max(0, 1 - ticks / 4);
    }

    @Override
    public Vec3 beamEnd(float partialTick) {
        return this.jet.end(partialTick);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        AABB box = super.getBoundingBoxForCulling().inflate(1);
        return this.beamPower(0) > 0 ? box.expandTowards(this.beamEnd(1)) : box;
    }

    // Every tick

    @Override
    protected void serverTick(ServerLevel level) {
        this.patina.tick(level, Metal.COPPER.is(level.getFluidState(this.blockPosition())) || this.isInLava(), true);
        if (this.isRemoved()) return;
        this.loans.tick(level);
        this.duty.tick(level);
        if (this.moves.is(Move.JET)) return;
        if (this.grudge > 0) this.grudge--;
        else this.victim = null;
        if (this.victim == null || this.isStiff() || this.tank.amount() == 0 || !this.isInRange(this.victim) || !this.hasLineOfSight(this.victim)) return;
        this.unseen = 0;
        this.moves.start(Move.JET);
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        switch (move) {
            case KICK -> this.performKick(level, ticks);
            case DRINK -> this.performDrink(level, ticks);
            case JET -> this.performJet(level, ticks);
            case TRUMPET, THRUM -> this.horn.perform(level, ticks);
            default -> {
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.isStiff()) this.yBodyRot = this.yHeadRot = this.getYRot();
        this.jet.tick(this.beamPower(0) > 0);
    }

    @Override
    protected void show() {
        Fluid fluid = this.fluid();
        if (fluid == Fluids.EMPTY || !this.moves.is(Move.JET) || this.moves.phase() != 1) return;
        Vec3 from = new Vec3(0, HEART, 0), end = this.beamEnd(1), way = end.subtract(from);
        if (way.lengthSqr() < 1) return;
        Vec3 ahead = way.normalize(), at = this.position().add(end).subtract(ahead.scale(0.15));
        // It splatters off whatever it hits, to all sides and a little back, and sheds drops on the way.
        for (int i = 0; i < 20; i++) this.spray(fluid, at, ahead.scale(-0.1).add(0, 0.12, 0), 0.13);
        for (int i = 0; i < 2; i++) this.spray(fluid, this.position().add(from.add(way.scale(this.random.nextFloat()))), ahead.scale(0.25), 0.05);
    }

    private void spray(Fluid fluid, Vec3 at, Vec3 way, double spread) {
        this.level().addParticle(new Droplet(fluid), at.x + this.random.nextGaussian() * spread * 0.7, at.y + this.random.nextGaussian() * spread * 0.7, at.z + this.random.nextGaussian() * spread * 0.7,
                way.x + this.random.nextGaussian() * spread, way.y + this.random.nextGaussian() * spread, way.z + this.random.nextGaussian() * spread);
    }

    // Under water

    @Override
    public float oxidation() {
        return this.patina.share();
    }

    @Override
    public boolean isWaxed() {
        return this.patina.isWaxed();
    }

    @Override
    public void wax(boolean waxed) {
        this.patina.wax(waxed);
    }

    @Override
    public void scrape() {
        this.patina.scrape();
    }

    @Override
    public boolean isTooBusyToFight() {
        return this.isStiff();
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || this.isStiff();
    }

    @Override
    protected boolean dives() {
        return true;
    }

    @Override
    public void travel(Vec3 input) {
        if (this.isStiff() && this.isControlledByLocalInstance()) {
            this.patina.drift();
            this.move(MoverType.SELF, this.getDeltaMovement());
            this.calculateEntityAnimation(true);
        } else super.travel(input);
    }

    @Override
    public boolean isSensitiveToWater() {
        return false;
    }

    @Override
    protected float spinSpeed() {
        if (this.horn.isPlaying()) return this.moves.is(Move.THRUM) ? 0 : 0.25F;
        return 1 - 0.75F * this.oxidation();
    }

    /** The greener it is, the less there is left to burn. */
    @Override
    public boolean smolders() {
        return super.smolders() && (this.isInWater() || this.random.nextFloat() >= this.oxidation());
    }

    // One that has a pile already must not come back with it.

    @Override
    public boolean shouldBeSaved() {
        return super.shouldBeSaved() && !this.isGone();
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return super.isInvulnerableTo(source) || this.isGone();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Oxidation", this.patina.ticks());
        tag.putBoolean("Waxed", this.patina.isWaxed());
        this.tank.save(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.patina.set(tag.getInt("Oxidation"));
        this.patina.wax(tag.getBoolean("Waxed"));
        this.tank.load(tag);
    }
}
