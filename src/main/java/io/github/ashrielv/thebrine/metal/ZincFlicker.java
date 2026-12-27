package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.data.Game;
import java.util.function.Function;
import net.minecraft.world.level.portal.PortalInfo;
import net.minecraftforge.common.util.ITeleporter;
import io.github.ashrielv.thebrine.data.Blows;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.entity.ai.flicker.FleeToLavaGoal;
import io.github.ashrielv.thebrine.pet.Bond;
import io.github.ashrielv.thebrine.pet.FollowOwnerGoal;
import io.github.ashrielv.thebrine.pet.StayGoal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fluids.FluidType;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Fights nobody. It darts about, runs from players, and looks for another monster to sit on: its head floats above them, its rods circle them
 * and take most of what is meant for them. A tame one does the same for its owner. It feels a little of every blow they take, and when that is
 * too much, or when they die, it snorts and leaves.
 */
public class ZincFlicker extends MetalFlicker {
    /** What each of them that sits on somebody is worth. */
    public static final int ARMOR = 20;
    /** Ticks it crouches before it darts off, and until it stands still again after that. */
    public static final int CROUCH = 3, SKID = 7;
    /** Ticks it gathers itself for a leap, of the leap, and until its rods have closed. */
    public static final int GATHER = 5, LEAP = 7, WRAP = 11;
    /** Ticks until the snort comes, and until it is gone. */
    public static final int PUFF = 6, SNORT = 17;
    private static final double PACE = 0.85, REACH = 7;
    /** The share of a blow that it feels, and the shares of its health at which it leaves and at which it is ready to sit on somebody again. */
    private static final float SHARE = 0.1F, TIRED_AT = 0.2F, RESTED_AT = 0.6F;
    /** Ticks to regain one health. In lava the other one that every Flicker gets there comes on top. */
    private static final int HEAL_INTERVAL = 80;
    /** Ticks until it trusts somebody again. */
    private static final int SULK = 100;
    private static final int WATCHFUL = 11;
    /** Only its head can be hit while it sits on somebody. */
    private static final EntityDimensions HEAD = EntityDimensions.scalable(0.5F, 0.5F);
    /** How far its head floats above whoever is below it. */
    private static final double GAP = 0.2, GAP_IN_STACK = 0.08;

    private Vec3 goal = Vec3.ZERO;
    @Nullable
    private LivingEntity chosen;
    @Nullable
    private Player threat;
    private int sulk;
    private boolean hiding;
    /** Where it was when it got on somebody, and for how many ticks it has sat there. */
    private Vec3 boardedFrom = Vec3.ZERO;
    private int rideTicks;
    /** The player it has just been taken off, and when that was. */
    @Nullable
    private UUID carrier;
    private long carriedUntil;

    public ZincFlicker(EntityType<? extends ZincFlicker> type, Level level) {
        super(type, level, Metal.ZINC);
    }

    public static void listen(IEventBus bus) {
        Blows.after(blow -> {
            LivingEntity ward = blow.victim();
            if (ward instanceof ZincFlicker || blow.source().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
            // Whatever goes beyond the end of somebody is not damage that they took.
            float amount = Math.min(blow.amount(), ward.getMaxHealth()) + blow.absorbed();
            for (Entity rider = ward.getFirstPassenger(); rider instanceof ZincFlicker guard; rider = guard.getFirstPassenger()) guard.share(blow.source(), amount * SHARE);
        });
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player && player.getServer() != null) comeAlong(player, player.getServer().getLevel(event.getFrom()));
        });
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FleeToLavaGoal(this));
        this.goalSelector.addGoal(1, new StayGoal(this));
        this.goalSelector.addGoal(2, new ZincGoals.Board(this));
        this.goalSelector.addGoal(3, new ZincGoals.Evade(this));
        this.goalSelector.addGoal(4, new FollowOwnerGoal(this, 3.5, 2));
        this.goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 1.2));
        this.goalSelector.addGoal(6, new ZincGoals.Dart(this));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8) {
            @Override
            public boolean canUse() {
                return !(ZincFlicker.this.ward() instanceof Player) && super.canUse();
            }
        });
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    // Peaceful

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return false;
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        super.setTarget(null);
    }

    // Whom it sits on

    /** The one that it protects, maybe from on top of others that do the same, or null. */
    @Nullable
    public LivingEntity ward() {
        Entity mount = this.getVehicle();
        while (mount instanceof ZincFlicker other) mount = other.getVehicle();
        return mount instanceof LivingEntity living ? living : null;
    }

    /** How many others there are between it and whom it protects. */
    public int storey() {
        int storey = 0;
        for (Entity mount = this.getVehicle(); mount instanceof ZincFlicker other; mount = other.getVehicle()) storey++;
        return storey;
    }

    /** The armor that somebody has from those that sit on them. */
    public static int armorOf(LivingEntity ward) {
        int armor = 0;
        if (ward instanceof ZincFlicker) return 0;
        for (Entity rider = ward.getFirstPassenger(); rider instanceof ZincFlicker guard; rider = guard.getFirstPassenger()) if (guard.isAlive()) armor += ARMOR;
        return armor;
    }

    /** The place on top of somebody, which is that of the topmost one if others are there already, or null if it is taken. */
    @Nullable
    private static Entity seat(LivingEntity mob) {
        Entity seat = mob;
        while (seat.getFirstPassenger() instanceof ZincFlicker other) seat = other;
        return seat.isVehicle() ? null : seat;
    }

    /** Whether it wants to sit on someone at all. */
    boolean isWilling() {
        if (this.isPassenger() || this.isDoused() || this.sulk > 0 || this.getHealth() < this.getMaxHealth() * RESTED_AT) return false;
        Bond bond = Bond.of(this);
        return bond == null || bond.order() == Bond.Order.FOLLOW;
    }

    /** Whether it would sit on this one: its owner, or for a wild one any monster that is not too big for it. */
    boolean accepts(LivingEntity other) {
        if (!other.isAlive() || other.isSpectator() || other.isInWaterOrBubble()) return false;
        if (Bond.of(this) != null) return other == Bond.owner(this) && seat(other) != null;
        return other instanceof Mob && other instanceof Enemy && !(other instanceof ZincFlicker) && Bond.of(other) == null && !other.getType().is(Content.TOO_BIG_TO_GUARD) && seat(other) != null;
    }

    /** Leaps onto somebody close. Returns whether it could. */
    boolean board(LivingEntity mob) {
        if (!this.isReady()) return false;
        this.chosen = mob;
        this.moves.start(Move.MOUNT);
        this.getNavigation().stop();
        return true;
    }

    private void leap(int ticks) {
        if (this.isPassenger()) {
            if (ticks >= WRAP) this.moves.end();
            return;
        }
        Entity seat = this.chosen == null || !this.accepts(this.chosen) ? null : seat(this.chosen);
        if (seat == null || this.distanceTo(seat) > REACH) {
            this.rest(15);
            return;
        }
        this.getLookControl().setLookAt(seat, 40, 60);
        if (this.moves.phase() == 0) {
            if (ticks < GATHER) return;
            this.moves.nextPhase();
            this.playSound(Content.ZINC_ZIP.get(), 0.7F, 1.3F);
            return;
        }
        Vec3 way = new Vec3(seat.getX(), seat.getY() + seat.getBbHeight() + GAP, seat.getZ()).subtract(this.position());
        int left = LEAP - ticks;
        if (left <= 0 || way.length() < 0.6) {
            if (way.length() > 2 || !this.startRiding(seat, true)) {
                this.rest(20);
                return;
            }
            this.moves.nextPhase();
            this.playSound(Content.ZINC_MOUNT.get(), 1, 1);
            return;
        }
        this.setDeltaMovement(way.scale(1.0 / left).add(0, 0.17 * (left - 1) / LEAP, 0));
        this.hasImpulse = true;
    }

    private void leave(boolean angry) {
        Entity mount = this.getVehicle();
        Entity rider = this.getFirstPassenger();
        this.stopRiding();
        // Whoever sat on top takes over.
        if (rider instanceof ZincFlicker next && mount != null && mount.isAlive()) next.startRiding(mount, true);
        this.sulk = angry ? SULK : 0;
        if (!this.isAlive()) return;
        Vec3 way = Vec3.directionFromRotation(0, this.getYRot());
        if (angry) {
            Player close = this.level().getNearestPlayer(this, WATCHFUL);
            way = close != null && Bond.of(this) == null ? this.position().subtract(close.position()).multiply(1, 0, 1).normalize() : way.yRot((this.random.nextFloat() - 0.5F) * 4);
        }
        this.setDeltaMovement(way.x * 0.45, angry ? 0.4 : 0.22, way.z * 0.45);
        this.hasImpulse = true;
        this.rest(8);
    }

    /** What happened to its ward happens to it as well, a tenth of it. */
    private void share(DamageSource source, float amount) {
        // It outlives its ward, and lets everybody know what it thinks of that.
        if ((Object) this.ward() instanceof LivingEntity ward && ward.isDeadOrDying()) amount = Math.min(amount, this.getHealth() - 1);
        if (amount <= 0 || !this.isAlive()) return;
        // This must not protect it from a blow of its own.
        int time = this.invulnerableTime;
        float last = this.lastHurt;
        this.hurt(Game.source(this.level(), Content.STRAIN, source.getDirectEntity(), source.getEntity()), amount);
        this.invulnerableTime = time;
        this.lastHurt = last;
        this.jolt();
        this.playSound(Content.ZINC_GUARD.get(), 0.8F, 0.9F + this.random.nextFloat() * 0.25F);
    }

    /** Those that sat on a player who went through a portal go there as well. */
    private static void comeAlong(ServerPlayer player, @Nullable ServerLevel from) {
        if (from == null) return;
        for (ZincFlicker flicker : from.getEntities(Content.flicker(Metal.ZINC), other -> other instanceof ZincFlicker zinc && zinc.wasOn(player)).stream().map(ZincFlicker.class::cast).toList()) {
            flicker.changeDimension(player.serverLevel(), new ITeleporter() {
                @Override
                public PortalInfo getPortalInfo(Entity entity, ServerLevel to, Function<ServerLevel, PortalInfo> usual) {
                    return new PortalInfo(player.position(), Vec3.ZERO, player.getYRot(), 0);
                }

                @Override
                public Entity placeEntity(Entity entity, ServerLevel left, ServerLevel to, float yaw, Function<Boolean, Entity> place) {
                    return place.apply(false);
                }
            });
        }
    }

    private boolean wasOn(Player player) {
        return player.getUUID().equals(this.carrier) && this.level().getGameTime() - this.carriedUntil <= 1;
    }

    @Override
    public boolean startRiding(Entity mount, boolean force) {
        Vec3 from = this.position();
        if (!super.startRiding(mount, force)) return false;
        this.boardedFrom = from;
        this.rideTicks = 0;
        this.refreshDimensions();
        mount.positionRider(this);
        tell(mount);
        return true;
    }

    @Override
    public void removeVehicle() {
        Entity mount = this.getVehicle();
        super.removeVehicle();
        if (mount == null || this.getVehicle() != null) return;
        if (mount instanceof Player) {
            this.carrier = mount.getUUID();
            this.carriedUntil = this.level().getGameTime();
        }
        this.refreshDimensions();
        tell(mount);
    }

    /** The game never tells players that somebody sits on them. */
    private static void tell(Entity mount) {
        if (mount instanceof ServerPlayer player && player.connection != null) player.connection.send(new ClientboundSetPassengersPacket(player));
    }

    /** Where it came from when it got on somebody, seen from where it is now, until it has caught up with itself. */
    public Vec3 catchUp(float partialTick) {
        float left = 1 - Math.min((this.rideTicks + partialTick) / 6, 1);
        return left <= 0 || !this.isPassenger() ? Vec3.ZERO : this.boardedFrom.subtract(this.getPosition(partialTick)).scale(left * left * (3 - 2 * left));
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return this.getVehicle() instanceof LivingEntity ? HEAD : super.getDimensions(pose);
    }

    @Override
    public double getMyRidingOffset() {
        // Counted from the top of the head, not from where others would sit.
        return this.getVehicle() instanceof LivingEntity mount ? mount.getBbHeight() - mount.getPassengersRidingOffset() + (mount instanceof ZincFlicker ? GAP_IN_STACK : GAP) : super.getMyRidingOffset();
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions size) {
        return this.getVehicle() instanceof LivingEntity ? 0.25F : super.getStandingEyeHeight(pose, size);
    }

    /** Neither a low ceiling nor the baths its owner takes do it any harm up there. */
    @Override
    public boolean isInWall() {
        return !(this.getVehicle() instanceof LivingEntity) && super.isInWall();
    }

    @Override
    public boolean isSensitiveToWater() {
        return !(this.ward() instanceof Player) && super.isSensitiveToWater();
    }

    @Override
    public boolean canDrownInFluidType(FluidType type) {
        return !(this.ward() instanceof Player) && super.canDrownInFluidType(type);
    }

    /** Players are not saved together with what sits on them, so it has to be saved by itself. */
    @Override
    public boolean shouldBeSaved() {
        return this.getVehicle() instanceof Player ? this.getRemovalReason() == null || this.getRemovalReason().shouldSave() : super.shouldBeSaved();
    }

    @Override
    public boolean save(CompoundTag tag) {
        return this.getVehicle() instanceof Player ? this.saveAsPassenger(tag) : super.save(tag);
    }

    // Darting

    /** Starts to dart there, if the way is clear. */
    boolean dart(Vec3 to) {
        if (!this.isReady() || this.isPassenger() || !this.onGround() && !this.isBathing()) return false;
        Vec3 way = to.subtract(this.position()).multiply(1, 0, 1);
        double length = way.length();
        if (length < 1.2 || !this.isClear(way.scale(1 / length), length)) return false;
        this.goal = to;
        this.getNavigation().stop();
        this.moves.start(Move.ZIP);
        return true;
    }

    private boolean isClear(Vec3 way, double length) {
        BlockPos at = BlockPos.containing(this.position().add(0, 0.1, 0));
        for (double d = 0.7; d < length + 0.7; d += 0.7) {
            Vec3 next = this.position().add(way.scale(Math.min(d, length)));
            at = GlideControl.step(this, BlockPos.containing(next.x, at.getY(), next.z));
            if (at == null) return false;
        }
        return true;
    }

    private void dash(int ticks) {
        Vec3 way = this.goal.subtract(this.position()).multiply(1, 0, 1);
        double left = way.length();
        Vec3 movement = this.getDeltaMovement();
        switch (this.moves.phase()) {
            case 0 -> {
                this.face(way);
                this.setDeltaMovement(movement.multiply(0.5, 1, 0.5));
                if (ticks < CROUCH) return;
                this.moves.nextPhase();
                this.playSound(Content.ZINC_ZIP.get(), 0.6F, 0.9F + this.random.nextFloat() * 0.3F);
            }
            case 1 -> {
                if (left < 0.4 || ticks > 2 && this.horizontalCollision || ticks > 14) {
                    this.moves.nextPhase();
                    this.setDeltaMovement(movement.multiply(0.2, 1, 0.2));
                    return;
                }
                this.face(way);
                Vec3 step = way.scale(Math.min(PACE, left) / left);
                this.setDeltaMovement(step.x, movement.y, step.z);
                this.hasImpulse = true;
            }
            default -> {
                if (ticks >= SKID) this.rest(0);
            }
        }
    }

    private void face(Vec3 way) {
        this.setYRot((float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90);
        this.yBodyRot = this.yHeadRot = this.getYRot();
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        switch (move) {
            case ZIP -> this.dash(ticks);
            case MOUNT -> this.leap(ticks);
            case SNORT -> {
                if (ticks == PUFF) {
                    this.playSound(Content.ZINC_SNORT.get(), 1.4F, 1);
                    Vec3 look = this.getLookAngle();
                    for (int side : new int[]{-1, 1}) {
                        level.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX() - look.z * side * 0.3, this.getEyeY(), this.getZ() + look.x * side * 0.3, 5, 0.05, 0.05, 0.05, 0.03);
                        level.sendParticles(Glint.flame(Metal.ZINC, 0.8F), this.getX() - look.z * side * 0.3, this.getEyeY(), this.getZ() + look.x * side * 0.3, 5, 0.05, 0.05, 0.05, 0.06);
                    }
                }
                if (ticks < SNORT) return;
                this.moves.end();
                this.leave(true);
            }
            default -> {
            }
        }
    }

    // Every tick

    /** The player it runs from, or null. */
    @Nullable
    Player threat() {
        return this.threat;
    }

    @Override
    protected void serverTick(ServerLevel level) {
        super.serverTick(level);
        if (this.isRemoved()) return;
        this.sulk--;
        if (this.tickCount % HEAL_INTERVAL == 0 && !this.isDoused()) this.heal(1);
        if (this.tickCount % 5 == 0) this.threat = this.isWild() && !this.isPassenger() ? this.findThreat(level) : null;
        if ((this.threat != null || this.isFrightened()) && !this.isBathing() && this.tickCount % 60 == 0) this.lookForLava();
        this.hiding = this.isWild() && this.isBathing() && (this.threat != null || this.isFrightened());
        if (this.getVehicle() instanceof LivingEntity) this.guard();
    }

    /** Whether it is under the lava and has a reason to stay there. */
    boolean isUnderCover() {
        return this.hiding;
    }

    @Nullable
    private Player findThreat(ServerLevel level) {
        Player player = level.getNearestPlayer(this.getX(), this.getY(), this.getZ(), WATCHFUL, EntitySelector.NO_CREATIVE_OR_SPECTATOR);
        return player != null && (this.distanceTo(player) < 4 || this.hasLineOfSight(player)) ? player : null;
    }

    private void guard() {
        LivingEntity ward = this.ward();
        Bond bond = Bond.of(this);
        if (ward == null || this.isDoused() || bond != null && (bond.order() != Bond.Order.FOLLOW || !ward.getUUID().equals(bond.owner()))) {
            this.moves.end();
            this.leave(false);
            return;
        }
        this.setYRot(ward.getYRot());
        this.yBodyRot = ward.yBodyRot;
        if (ward instanceof Player) this.getLookControl().setLookAt(this.getEyePosition().add(ward.getLookAngle().scale(8)));
        if (!this.moves.is(Move.SNORT) && (!ward.isAlive() || this.getHealth() <= this.getMaxHealth() * TIRED_AT)) this.moves.start(Move.SNORT);
    }

    @Override
    public void tick() {
        super.tick();
        this.rideTicks++;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!this.level().isClientSide && this.isWild() && !this.isBathing() && this.getHealth() - amount <= this.getMaxHealth() * this.frightenedAt()) this.lookForLava();
        return super.hurt(source, amount);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!this.level().isClientSide && this.dead && this.isPassenger()) this.leave(false);
    }

    // Its lava

    @Override
    protected float frightenedAt() {
        return 0.5F;
    }

    @Override
    public boolean wantsToFlee() {
        return !this.isPassenger() && super.wantsToFlee();
    }

    /** When it hides, not even its head looks out. */
    @Override
    protected double soakDepth() {
        return this.hiding ? 1.6 : super.soakDepth();
    }

    // Looks

    /** Its rods are farther away than its head. */
    @Override
    public AABB getBoundingBoxForCulling() {
        LivingEntity ward = this.ward();
        return ward == null ? super.getBoundingBoxForCulling() : super.getBoundingBoxForCulling().minmax(ward.getBoundingBox().inflate(0.7, 0, 0.7));
    }

    /** Whoever it sits on wants to see where they are going. */
    @Override
    protected void smoke() {
        if (!(this.ward() instanceof Player player) || !player.isLocalPlayer()) super.smoke();
    }

    /** It is close to somebody's ears. */
    @Override
    public int getAmbientSoundInterval() {
        return this.ward() instanceof Player ? 600 : super.getAmbientSoundInterval();
    }

    @Override
    protected float spinSpeed() {
        return super.spinSpeed() * (this.isPassenger() ? 1.2F : 1.6F);
    }
}
