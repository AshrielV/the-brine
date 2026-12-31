package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Bond;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import java.util.Optional;
import java.util.UUID;

/**
 * A tin rod on its own. It flies in an arc, and then it tumbles back to where it belongs, end over end, over steps and up walls.
 * It can be struck down on the way. The one of a tame blaze also carries things to its owner, and those of a pylon to a chest, see {@link Scavengers}.
 */
public class TinRod extends PathfinderMob {
    public enum State {
        FLYING, RESTING, ROLLING, LEAPING, LIMP,
        /** Under the spell of a bronze blaze: turns into bronze, hops to its place, sticks in the ground there, and burns. */
        TURNING, HOPPING, STANDING, LIT
    }

    private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(TinRod.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> MASTER = SynchedEntityData.defineId(TinRod.class, EntityDataSerializers.INT);
    /** Its place around its mob, plus 16 if that is a blaze. */
    private static final EntityDataAccessor<Byte> SLOT = SynchedEntityData.defineId(TinRod.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> HASTY = SynchedEntityData.defineId(TinRod.class, EntityDataSerializers.BOOLEAN);
    /** The bronze Flicker that it has been given to, or -1, and its place there. */
    private static final EntityDataAccessor<Integer> BORROWER = SynchedEntityData.defineId(TinRod.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> SEAT = SynchedEntityData.defineId(TinRod.class, EntityDataSerializers.BYTE);
    /** The pylon that has thrown it, if it is not from a mob. */
    private static final EntityDataAccessor<Optional<BlockPos>> PYLON = SynchedEntityData.defineId(TinRod.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final EntityDataAccessor<ItemStack> LOAD = SynchedEntityData.defineId(TinRod.class, EntityDataSerializers.ITEM_STACK);

    /** Ticks until one that does not find back is gone. */
    static final int LIFE = 60 * 20;
    static final double GRAVITY = 0.075;
    /** Blocks per tick, and how high it can jump into its place. */
    private static final double PACE = 0.28, LEAP_FROM = 2.4, LEAP_HEIGHT = 8;
    private static final int FLICKER_HEALTH = 3, BLAZE_HEALTH = 5;
    /** Ticks in which it turns into bronze, for which it flies to its place, until it burns, and until somebody comes out of the ground. */
    public static final int TURN = 46, HOP = 15;
    private static final int LIGHT = 9, RAISE = 7, AGAIN = 150;
    /** How far its middle is above the ground while it sticks in that. */
    public static final double PLANTED = 0.17;
    /** For how long it tries to get hold of a thing. */
    private static final int ERRAND = 400;
    /** Half the length and half the thickness of a rod, in blocks, and how far it gets with a quarter turn. */
    private static final float LONG = 0.25F, THIN = 0.0625F, STRIDE = LONG + THIN;

    @Nullable
    private UUID master;
    private float damage;
    private int rest, age, stage, hasty;
    private boolean orphaned;
    /** The thing it is after. */
    @Nullable
    private ItemEntity prey;
    /** Where it goes if there is no path, and how high up that is that it is after. */
    @Nullable
    private Vec3 straight;
    private double height = Double.NEGATIVE_INFINITY;
    @Nullable
    private UUID borrower;
    // Under a spell
    @Nullable
    private BronzeBlaze caller;
    @Nullable
    private Mob risen;
    private boolean raised;
    private int patience;
    private Vec3 from = Vec3.ZERO, spot = Vec3.ZERO;
    private final Fade bronze = new Fade(1F / TURN, 0);
    private int stateSince;
    // Clients: which way it goes, and how far it has turned. At 0 it lies flat, a quarter turn later it stands.
    private float course, courseO, roll, rollO;
    private final Fade air = new Fade(0.34F, 1);
    private boolean fresh = true;

    public TinRod(EntityType<? extends TinRod> type, Level level) {
        super(type, level);
        this.moveControl = new RollControl(this);
        this.setPathfindingMalus(PathType.WATER, 0);
        this.setPathfindingMalus(PathType.LAVA, 0);
        this.setPathfindingMalus(PathType.DANGER_FIRE, 0);
        this.setPathfindingMalus(PathType.DAMAGE_FIRE, 0);
        this.setPathfindingMalus(PathType.DANGER_OTHER, 0);
    }

    /**
     * @param damage what it does to whoever it hits before it touches the ground
     * @param rest   ticks for which it lies there
     */
    TinRod(Mob master, int slot, Vec3 from, Vec3 movement, float damage, int rest) {
        this(Content.TIN_ROD.get(), master.level());
        boolean big = master instanceof MetalBlaze;
        this.master = master.getUUID();
        this.damage = damage;
        this.rest = rest;
        this.entityData.set(MASTER, master.getId());
        this.entityData.set(SLOT, (byte) (slot | (big ? 16 : 0)));
        if (big) {
            this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(BLAZE_HEALTH);
            this.setHealth(BLAZE_HEALTH);
        }
        Bond bond = Bond.of(master);
        if (bond != null) this.setData(Content.BOND, bond);
        this.moveTo(from.x, from.y - this.getBbHeight() / 2, from.z, 0, 0);
        this.setDeltaMovement(movement);
    }

    /**
     * One that has been given away and is on its way again.
     *
     * @param look its place around the tin one, plus 16 if that is a blaze
     */
    TinRod(ServerLevel level, UUID tin, int look, Vec3 from, Vec3 movement, int rest) {
        this(Content.TIN_ROD.get(), level);
        this.master = tin;
        this.rest = rest;
        this.entityData.set(SLOT, (byte) look);
        if (this.isOfBlaze()) {
            this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(BLAZE_HEALTH);
            this.setHealth(BLAZE_HEALTH);
        }
        this.moveTo(from.x, from.y - this.getBbHeight() / 2, from.z, 0, 0);
        this.setDeltaMovement(movement);
    }

    /** One that works for a pylon. */
    TinRod(ServerLevel level, BlockPos pylon, int slot, Vec3 from, Vec3 movement, int rest) {
        this(level, new UUID(0, 0), slot | 16, from, movement, rest);
        this.master = null;
        this.entityData.set(PYLON, Optional.of(pylon.immutable()));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, FLICKER_HEALTH).add(Attributes.MOVEMENT_SPEED, PACE).add(Attributes.FOLLOW_RANGE, 32).add(Attributes.STEP_HEIGHT, 1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STATE, (byte) 0);
        builder.define(MASTER, -1);
        builder.define(SLOT, (byte) 0);
        builder.define(HASTY, false);
        builder.define(LOAD, ItemStack.EMPTY);
        builder.define(PYLON, Optional.empty());
        builder.define(BORROWER, -1);
        builder.define(SEAT, (byte) 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
        super.onSyncedDataUpdated(data);
        if (STATE.equals(data)) this.stateSince = this.tickCount;
    }

    /** Ticks since it began to do what it does, on clients. */
    public float stateTicks(float partialTick) {
        return this.tickCount - this.stateSince + partialTick;
    }

    public State state() {
        return State.values()[this.entityData.get(STATE)];
    }

    private void setState(State state) {
        // Under the spell it does not lie around.
        if (state == State.RESTING && this.caller != null) state = State.TURNING;
        this.entityData.set(STATE, (byte) state.ordinal());
        this.stage = 0;
        this.getNavigation().stop();
        this.straight = null;
    }

    public int slot() {
        return this.entityData.get(SLOT) & 15;
    }

    public boolean isOfBlaze() {
        return (this.entityData.get(SLOT) & 16) != 0;
    }

    int look() {
        return this.entityData.get(SLOT);
    }

    @Nullable
    UUID masterId() {
        return this.master;
    }

    /** Which of the four kinds of rods it looks like. */
    public int design() {
        return this.slot() & 3;
    }

    /** Whether it moves twice as fast at the moment. */
    public boolean isHasty() {
        return this.entityData.get(HASTY);
    }

    void hasten(int ticks) {
        this.hasty = ticks;
        this.entityData.set(HASTY, true);
    }

    /** What it carries. */
    public ItemStack load() {
        return this.entityData.get(LOAD);
    }

    void show(ItemStack load) {
        this.entityData.set(LOAD, load.copy());
    }

    /** Sends it to get this for its owner. */
    void fetch(@Nullable ItemEntity item) {
        this.prey = item;
    }

    @Nullable
    ItemEntity prey() {
        return this.prey;
    }

    /** The one it belongs to. On clients this only works while that is around. */
    @Nullable
    public Mob master() {
        Entity entity = this.level() instanceof ServerLevel level ? this.master == null ? null : level.getEntity(this.master) : this.level().getEntity(this.entityData.get(MASTER));
        return entity instanceof Mob mob && mob instanceof RodHome ? mob : null;
    }

    // For a pylon

    /** Those it belongs to if a pylon has thrown it. On servers this is null once nobody there waits for it any longer. */
    @Nullable
    public Scavengers crew() {
        BlockPos pos = this.entityData.get(PYLON).orElse(null);
        if (pos == null || !this.level().isLoaded(pos)) return null;
        Pylon pylon = Pylon.at(this.level(), pos);
        return pylon != null && pylon.job() instanceof Scavengers crew && (this.level().isClientSide || crew.expects(this)) ? crew : null;
    }

    public boolean isFromPylon() {
        return this.entityData.get(PYLON).isPresent();
    }

    /** Whether it is about to go home for want of something better to do. */
    boolean isFree() {
        return this.state() == State.ROLLING || this.state() == State.RESTING;
    }

    /** It has done what it was sent for, and there is time for something else. */
    void begin() {
        this.age = 0;
    }

    /** It jumps off from where it is. */
    void hop(Vec3 way) {
        this.rest = 1;
        this.setState(State.FLYING);
        this.setDeltaMovement(way.x, 0.27, way.z);
    }

    /** The pylon knows what there is to do, and has what it carries. */
    private void serve(ServerLevel level) {
        Scavengers crew = this.crew();
        if (this.state() == State.LIMP) return;
        if (crew == null) {
            this.fallLimp();
            return;
        }
        if (this.age > Scavengers.PATIENCE) {
            crew.callBack(level, this);
            return;
        }
        switch (this.state()) {
            case FLYING -> {
                // Well aimed.
                if (this.stage > 4) this.pass(level, crew);
                if (this.state() == State.FLYING && this.stage > 60) this.setState(State.RESTING);
            }
            case RESTING -> {
                if (this.stage >= this.rest) this.setState(State.ROLLING);
            }
            case ROLLING -> this.run(level, crew);
            case LEAPING -> this.dive(level, crew);
            default -> this.setState(State.RESTING);
        }
    }

    /** If it already gets there in the air, it does not have to come down first. */
    private void pass(ServerLevel level, Scavengers crew) {
        Scavengers.Errand errand = crew.errand(this);
        Vec3 way = crew.destination(level, this, errand).subtract(this.position());
        if (errand == Scavengers.Errand.FETCH) this.grab(level, crew, way);
        else if (errand == Scavengers.Errand.BRING && way.length() < 0.9) this.setState(State.LEAPING);
    }

    /** Takes it if it is close enough, and jumps up with it. */
    private boolean grab(ServerLevel level, Scavengers crew, Vec3 way) {
        if (way.horizontalDistance() >= 0.7 || Math.abs(way.y) >= 1.2) return false;
        crew.take(level, this);
        this.hop(Vec3.ZERO);
        return true;
    }

    private void run(ServerLevel level, Scavengers crew) {
        Scavengers.Errand errand = crew.errand(this);
        Vec3 to = crew.destination(level, this, errand), way = to.subtract(this.position());
        double distance = way.horizontalDistance();
        if (errand == Scavengers.Errand.FETCH) {
            if (this.grab(level, crew, way)) return;
        } else if (distance < LEAP_FROM && way.y > -2 && way.y < this.leaps() && (Combat.isClear(this, Combat.center(this), errand == Scavengers.Errand.RETURN ? crew.gate(level) : to.add(0, 0.2, 0)) || way.length() < 1.6)) {
            this.setState(State.LEAPING);
            this.setDeltaMovement(way.x * 0.05, 0.3 + Math.max(0, way.y) * 0.06, way.z * 0.05);
            return;
        }
        this.height = to.y;
        // There is no path to anything that stands on a sub-level, because its blocks are somewhere else.
        boolean direct = SubLevels.isLoaded() && (this.isAboard() || (errand == Scavengers.Errand.FETCH ? this.prey == null || isAboard(this.prey) : SubLevels.isOn(level, crew.goal(errand))));
        if (direct) {
            this.getNavigation().stop();
            this.straight = to;
        } else if (this.straight == null && this.getNavigation().isDone() || (this.tickCount + this.getId()) % 8 == 0) this.seek(level, to);
        if (this.straight != null) this.straight = to;
    }

    /** How high it can jump. Pylons can be on the ceiling. */
    private double leaps() {
        return this.isFromPylon() ? Scavengers.FAR + 1 : LEAP_HEIGHT;
    }

    private boolean isAboard() {
        return isAboard(this);
    }

    /** Whether it stands on something that is not there. */
    private static boolean isAboard(Entity entity) {
        BlockPos below = BlockPos.containing(entity.getX(), entity.getY() - 0.2, entity.getZ());
        return entity.onGround() && entity.level().getBlockState(below).getCollisionShape(entity.level(), below).isEmpty();
    }

    /** Into the chest or back into its place. */
    private void dive(ServerLevel level, Scavengers crew) {
        Scavengers.Errand errand = crew.errand(this);
        if (errand == Scavengers.Errand.FETCH || this.stage > 45) {
            this.setState(State.RESTING);
            return;
        }
        Vec3 way = crew.destination(level, this, errand).subtract(Combat.center(this));
        double distance = way.length();
        // Something may lie on top of it.
        if (distance < 0.55 || this.stage > 14 && distance < 1.7) {
            if (errand == Scavengers.Errand.BRING) crew.bring(level, this);
            else if (crew.rejoin(level, this)) this.discard();
        } else this.pull(way, distance);
    }

    // For somebody else

    /** The bronze Flicker that it belongs to for now. */
    @Nullable
    public BronzeFlicker borrower() {
        Entity entity = this.level() instanceof ServerLevel level ? this.borrower == null ? null : level.getEntity(this.borrower) : this.level().getEntity(this.entityData.get(BORROWER));
        return entity instanceof BronzeFlicker flicker && flicker.isAlive() ? flicker : null;
    }

    boolean isLent() {
        return this.borrower != null;
    }

    /** Its place there. */
    int seat() {
        return this.entityData.get(SEAT);
    }

    /** From now on it goes to this one, or to its own mob if that is null. */
    void lendTo(@Nullable BronzeFlicker flicker, int seat) {
        this.borrower = flicker == null ? null : flicker.getUUID();
        this.entityData.set(BORROWER, flicker == null ? -1 : flicker.getId());
        this.entityData.set(SEAT, (byte) seat);
        if (flicker == null && this.master() instanceof TinMob tin) tin.rods().track(this);
    }

    /** Where it goes when it has nothing else to do. */
    @Nullable
    private Mob home() {
        return this.isLent() ? this.borrower() : this.master();
    }

    // Under the spell of a bronze blaze

    public boolean isEntranced() {
        return this.state().ordinal() >= State.TURNING.ordinal() || this.caller != null;
    }

    /** Whether it sticks in the ground. */
    public boolean isPlanted() {
        return this.state() == State.STANDING || this.state() == State.LIT;
    }

    /** What it has called out of the ground, as long as that is there. */
    @Nullable
    public Mob risen() {
        return this.risen;
    }

    void entrance(BronzeBlaze caller) {
        this.caller = caller;
        this.damage = 0;
        this.prey = null;
        this.putDown();
        // Not all at the same time.
        this.patience = TURN + 6 + this.slot() * 5 + this.random.nextInt(5);
        if (this.state() == State.LEAPING) this.setState(State.FLYING);
        else if (this.state() != State.FLYING) this.setState(State.TURNING);
    }

    /** It is itself again, and what it has raised falls to pieces. */
    void wake() {
        if (this.caller == null) return;
        this.caller = null;
        this.forsake();
        this.age = 0;
        this.rest = 4 + this.random.nextInt(14);
        this.noPhysics = false;
        this.setDeltaMovement(this.random.nextGaussian() * 0.05, 0.24, this.random.nextGaussian() * 0.05);
        this.setState(State.FLYING);
    }

    private void forsake() {
        if (this.risen != null) Raised.crumble(this.risen);
        this.risen = null;
        this.raised = false;
    }

    private void obey(ServerLevel level) {
        switch (this.state()) {
            case TURNING -> {
                if (this.stage < this.patience) return;
                Vec3 spot = this.caller.findSpot(level, this.position(), 0.8, 8.5, 0.25);
                if (spot == null) {
                    this.stage -= 15;
                    return;
                }
                this.from = this.position();
                this.spot = spot;
                this.raised = false;
                this.setState(State.HOPPING);
                this.playSound(Content.TIN_REJOIN.get(), 0.5F, 0.7F + this.random.nextFloat() * 0.2F);
            }
            case HOPPING -> {
                double share = Math.min(1, this.stage / (double) HOP);
                this.setPos(this.from.lerp(this.spot, share).add(0, Math.sin(share * Math.PI) * 1.9, 0));
                if (share < 1) return;
                this.setState(State.STANDING);
                level.sendParticles(ParticleTypes.CRIT, this.spot.x, this.spot.y + 0.1, this.spot.z, 5, 0.08, 0.02, 0.08, 0.15);
                this.playSound(Content.BRONZE_PLANT.get(), 0.7F, 1.1F + this.random.nextFloat() * 0.2F);
            }
            case STANDING -> {
                if (this.stage < LIGHT) return;
                this.setState(State.LIT);
                this.playSound(Content.BRONZE_LIGHT.get(), 0.6F, 1.05F + this.random.nextFloat() * 0.2F);
                level.sendParticles(Glint.flame(Metal.BRONZE, 0.8F), this.getX(), this.getY() + 0.55, this.getZ(), 8, 0.06, 0.06, 0.06, 0.04);
            }
            case LIT -> {
                if (!this.raised) {
                    if (this.stage < RAISE) return;
                    this.raised = true;
                    this.risen = this.caller.raise(level, this.spot, true);
                } else if (this.risen == null || !this.risen.isAlive() || this.risen.level() != level) {
                    // It falls over, and later it tries somewhere else.
                    this.risen = null;
                    this.patience = AGAIN + this.random.nextInt(60);
                    this.setState(State.TURNING);
                }
            }
            default -> {
            }
        }
    }

    // What it does

    @Override
    protected void customServerAiStep() {
        ServerLevel level = (ServerLevel) this.level();
        Mob master = this.master();
        this.stage++;
        if (this.hasty > 0 && --this.hasty == 0) this.entityData.set(HASTY, false);
        if (this.isFromPylon()) this.serve(level);
        if (this.isRemoved()) return;
        if (this.caller != null && (!this.caller.isAlive() || this.caller.isRemoved() || !(master instanceof TinMob tin) || !tin.trance().isOn())) this.wake();
        if (this.isLent() && this.borrower() == null) this.lendTo(null, 0);
        if (this.caller == null) this.age++;
        if (this.age > LIFE || this.state() == State.LIMP && this.stage > this.rest) {
            this.crumble(level);
            return;
        }
        if (this.isFromPylon()) return;
        if (this.state() != State.LIMP && !this.isLent() && (this.orphaned || master != null && !master.isAlive())) this.fallLimp();
        if (master != null && this.entityData.get(MASTER) != master.getId()) this.entityData.set(MASTER, master.getId());
        switch (this.state()) {
            case FLYING -> {
                if (this.damage > 0) this.strike(level, master);
                if (this.stage > 100) this.setState(State.RESTING);
            }
            case RESTING -> {
                if (this.stage >= this.rest && this.home() != null) this.setState(State.ROLLING);
            }
            case ROLLING -> this.roll(level, this.home());
            case LEAPING -> this.leap(this.home());
            default -> {
                if (this.caller != null) this.obey(level);
            }
        }
    }

    private void strike(ServerLevel level, @Nullable Mob master) {
        Vec3 movement = this.getDeltaMovement(), from = this.getBoundingBox().getCenter();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(level, this, from, from.add(movement), this.getBoundingBox().expandTowards(movement).inflate(0.4),
                other -> other instanceof LivingEntity && !(other instanceof TinRod) && other.isPickable() && !Combat.spares(master != null ? master : this, other), 0.15F);
        if (hit == null) return;
        hit.getEntity().hurt(this.damageSources().mobProjectile(this, master), this.damage);
        this.damage = 0;
        this.playSound(Content.TIN_LAND.get(), 1, 1.1F + this.random.nextFloat() * 0.3F);
        this.setDeltaMovement(movement.x * -0.25 + this.random.nextGaussian() * 0.06, 0.22, movement.z * -0.25 + this.random.nextGaussian() * 0.06);
    }

    /** Where it is needed: at the thing it was sent for, with its owner, or where it belongs. */
    @Nullable
    private Entity destination(@Nullable Mob master) {
        if (!this.load().isEmpty()) {
            Player owner = Bond.owner(this);
            if (owner != null && owner.isAlive() && !owner.isSpectator() && this.stage < ERRAND * 2) return owner;
        } else if (this.prey != null) {
            if (this.prey.isAlive() && this.stage < ERRAND && this.distanceToSqr(this.prey) < 32 * 32) return this.prey;
            this.prey = null;
        }
        return master;
    }

    private void roll(ServerLevel level, @Nullable Mob master) {
        Entity to = this.destination(master);
        if (to == null) {
            this.setState(State.RESTING);
            return;
        }
        Vec3 way = to.position().subtract(this.position());
        double distance = way.horizontalDistance();
        if (to == this.prey) {
            if (distance < 0.7 && Math.abs(way.y) < 1.2) {
                this.take(this.prey);
                return;
            }
        } else if (to == master) {
            if (distance < LEAP_FROM && way.y > -2 && way.y < LEAP_HEIGHT && Combat.isClear(this, Combat.center(this), Combat.center(master))) {
                this.setState(State.LEAPING);
                this.setDeltaMovement(way.x * 0.05, 0.3 + Math.max(0, way.y) * 0.06, way.z * 0.05);
                return;
            }
        } else if (distance < 1.1 && way.y > -2.5 && way.y < 2) {
            this.deliver(level, (Player) to);
            return;
        }
        if (this.straight == null && this.getNavigation().isDone() || (this.tickCount + this.getId()) % 8 == 0) this.seek(level, to.position());
        if (this.straight != null) this.straight = to.position();
    }

    /** Along a path if there is one, and otherwise straight on and up whatever is in the way. */
    private void seek(ServerLevel level, Vec3 to) {
        BlockPos ground = BlockPos.containing(to);
        for (int i = 0; i < this.leaps() && level.getBlockState(ground.below()).getCollisionShape(level, ground.below()).isEmpty(); i++) ground = ground.below();
        Path path = this.getNavigation().createPath(ground, 1);
        boolean good = path != null && path.getNodeCount() > 0 && (path.canReach() || path.getDistToTarget() < LEAP_FROM);
        if (good && this.getNavigation().moveTo(path, 1)) this.straight = null;
        else {
            this.getNavigation().stop();
            this.straight = to;
        }
    }

    private void leap(@Nullable Mob master) {
        if (master == null || this.stage > 45) {
            this.setState(State.RESTING);
            return;
        }
        Vec3 way = master.position().add(0, master.getBbHeight() * 0.5, 0).subtract(Combat.center(this));
        double distance = way.length();
        if (distance < 0.8) {
            this.putDown();
            if (master instanceof BronzeFlicker friend) {
                if (friend.spares().take(this)) this.discard();
                else {
                    this.lendTo(null, 0);
                    this.setState(State.RESTING);
                }
            } else if (((RodHome) master).rejoin(this)) this.discard();
            else this.fallLimp();
            return;
        }
        this.pull(way, distance);
    }

    private void pull(Vec3 way, double distance) {
        double pace = Math.min(0.2 + this.stage * 0.04, 0.75);
        this.setDeltaMovement(this.getDeltaMovement().lerp(way.scale(Math.min(pace, distance) / distance), 0.35));
    }

    private void take(ItemEntity item) {
        this.entityData.set(LOAD, item.getItem().copy());
        item.discard();
        this.prey = null;
        this.setState(State.ROLLING);
        this.playSound(Content.TIN_PICK.get(), 0.7F, 1.2F);
    }

    /** Lays it at their feet and lets them pick it up, so that this counts like any other thing they pick up. */
    private void deliver(ServerLevel level, Player owner) {
        ItemEntity item = new ItemEntity(level, owner.getX(), owner.getY() + 0.2, owner.getZ(), this.load(), 0, 0, 0);
        item.setNoPickUpDelay();
        this.entityData.set(LOAD, ItemStack.EMPTY);
        level.addFreshEntity(item);
        item.playerTouch(owner);
        this.setState(State.ROLLING);
    }

    private void putDown() {
        if (this.load().isEmpty()) return;
        // That is up to the pylon.
        if (!this.isFromPylon()) this.spawnAtLocation(this.load(), 0.1F);
        this.entityData.set(LOAD, ItemStack.EMPTY);
    }

    /** There is nothing left to go back to. */
    void fallLimp() {
        this.forsake();
        this.caller = null;
        this.noPhysics = false;
        this.orphaned = true;
        this.damage = 0;
        this.setState(State.LIMP);
        this.rest = 25 + this.random.nextInt(35);
        this.putDown();
    }

    private void crumble(ServerLevel level) {
        this.putDown();
        level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY(0.5), this.getZ(), 4, 0.1, 0.1, 0.1, 0.02);
        this.forget();
        this.discard();
    }

    /** Nobody has to wait for it any longer. */
    private void forget() {
        this.forsake();
        if (this.borrower() != null) this.borrower().spares().lose(this);
        if (this.master() instanceof RodHome home) home.lose(this);
        Scavengers crew = this.crew();
        if (crew != null) crew.lose(this);
    }

    // Getting struck

    /** Those of a pylon with fuel are too hot to break. */
    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return super.isInvulnerableTo(source) || !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && this.crew() instanceof Scavengers crew && crew.pylon().isFueled();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // Those who belong together do not hit it by accident.
        if (source.getEntity() != null && (Bond.befriends(this, source.getEntity()) || this.crew() instanceof Scavengers crew && crew.isMaster(source.getEntity()))) return false;
        boolean hurt = super.hurt(source, amount);
        if (hurt && !this.level().isClientSide && source.getEntity() instanceof LivingEntity attacker && this.master() instanceof Mob master && master.getTarget() == null
                && master.canAttack(attacker) && !Combat.spares(master, attacker)) master.setTarget(attacker);
        return hurt;
    }

    /** It is light, and flies far. */
    @Override
    public void knockback(double strength, double x, double z) {
        // Stuck in the ground.
        if (this.isPlanted() || this.state() == State.HOPPING) return;
        super.knockback(strength * 1.4, x, z);
        if (this.state() == State.LIMP) return;
        this.damage = 0;
        this.rest = 6;
        this.setState(State.FLYING);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (this.level().isClientSide) return;
        this.putDown();
        this.forget();
    }

    @Override
    protected void tickDeath() {
        if (!(this.level() instanceof ServerLevel level) || this.isRemoved()) return;
        level.sendParticles(Glint.flame(Metal.TIN, 0.8F), this.getX(), this.getY(0.5), this.getZ(), 9, 0.12, 0.12, 0.12, 0.08);
        level.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY(0.5), this.getZ(), 7, 0.1, 0.1, 0.1, 0.25);
        this.remove(RemovalReason.KILLED);
    }

    // Moving

    private double pace() {
        // Not all in step.
        return PACE * (0.9 + 0.07 * (this.slot() * 5 % 4)) * (this.isHasty() ? 2 : 1);
    }

    @Override
    public void travel(Vec3 input) {
        if (!this.isControlledByLocalInstance()) return;
        if (this.isPlanted() || this.state() == State.HOPPING) {
            this.setDeltaMovement(Vec3.ZERO);
            return;
        }
        Vec3 movement = this.getDeltaMovement();
        this.move(MoverType.SELF, movement);
        State state = this.state();
        if (state == State.LEAPING) return;
        Vec3 now = this.getDeltaMovement();
        if (state == State.FLYING) {
            if (this.verticalCollisionBelow) {
                this.damage = 0;
                this.playSound(Content.TIN_LAND.get(), 0.6F, 1 + this.random.nextFloat() * 0.4F);
                if (movement.y < -0.3) {
                    this.setDeltaMovement(movement.x * 0.5, movement.y * -0.35, movement.z * 0.5);
                    return;
                }
                this.setState(State.RESTING);
            } else if (this.horizontalCollision) now = new Vec3(now.x == 0 ? movement.x * -0.3 : now.x, now.y, now.z == 0 ? movement.z * -0.3 : now.z);
        }
        boolean wet = this.isInWater() || this.isInLava();
        double grip = state == State.FLYING ? 1 : state == State.ROLLING ? 0.9 : 0.55, sink = wet ? 0.8 : 1;
        this.setDeltaMovement(now.x * grip * sink, (now.y - (wet ? 0.02 : GRAVITY)) * sink, now.z * grip * sink);
    }

    /** Along the path or straight on. The turns and tumbles are only for show. */
    private static final class RollControl extends MoveControl {
        private final TinRod rod;

        RollControl(TinRod rod) {
            super(rod);
            this.rod = rod;
        }

        @Override
        public void tick() {
            boolean led = this.operation == Operation.MOVE_TO;
            this.operation = Operation.WAIT;
            if (this.rod.state() != State.ROLLING) return;
            Vec3 to = led ? new Vec3(this.wantedX, this.wantedY, this.wantedZ) : this.rod.straight;
            if (to == null) return;
            Vec3 way = to.subtract(this.rod.position()).multiply(1, 0, 1), movement = this.rod.getDeltaMovement();
            double distance = way.length(), pace = this.rod.pace();
            // The game looks at this to see whether it is stuck.
            this.rod.setSpeed((float) pace);
            Vec3 wish = distance < 0.02 ? Vec3.ZERO : way.scale(Math.min(pace, distance) / distance);
            boolean climbs = this.rod.horizontalCollision && distance > 0.1;
            // What it is after may float on the water.
            boolean swims = this.rod.isInWater() && this.rod.height > this.rod.getY();
            this.rod.setDeltaMovement(Mth.lerp(0.5, movement.x, wish.x), climbs ? Math.max(movement.y, pace) : swims ? Math.max(movement.y, 0.12) : movement.y, Mth.lerp(0.5, movement.z, wish.z));
        }
    }

    @Override
    public int getMaxFallDistance() {
        return 16;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void pushEntities() {
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    // Tumbling, on clients

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide) return;
        this.courseO = this.course;
        this.rollO = this.roll;
        Vec3 step = this.position().subtract(this.xo, this.yo, this.zo);
        double flat = step.horizontalDistance();
        State state = this.state();
        boolean flies = state == State.FLYING || state == State.LEAPING || state == State.HOPPING;
        this.show(state);
        this.air.tick(flies ? 1 : 0);
        if (flat > 0.02) {
            float course = (float) Mth.atan2(step.x, step.z);
            if (this.fresh) this.course = this.courseO = course;
            // It turns while it stands on its end.
            float turn = course - this.course, upright = Mth.abs(Mth.sin(this.roll));
            turn -= Mth.TWO_PI * Math.round(turn / Mth.TWO_PI);
            this.course += turn * (flies ? 0.3F : 0.15F + 0.85F * upright * upright);
            this.fresh = false;
        }
        if (flies) this.roll += state == State.LEAPING ? 0.6F : 0.95F;
        else if (state == State.ROLLING) {
            float before = this.roll;
            // On the way up a wall it counts how far up it gets.
            this.roll += (float) (Math.max(flat, Math.abs(step.y) * 0.8) / (STRIDE * this.scale())) * Mth.HALF_PI;
            if ((int) (before / Mth.PI) != (int) (this.roll / Mth.PI) && this.random.nextInt(this.isHasty() ? 4 : 2) == 0 && !this.isSilent()) {
                this.level().playLocalSound(this.getX(), this.getY(), this.getZ(), Content.TIN_ROLL.get(), this.getSoundSource(), 0.4F, 1.1F + this.random.nextFloat() * 0.5F, false);
            }
        } else {
            // It falls over.
            float lying = Math.round(this.roll / Mth.PI) * Mth.PI;
            this.roll += Mth.clamp(lying - this.roll, -0.5F, 0.5F);
        }
        if (this.isHasty() ? this.random.nextInt(2) == 0 : this.random.nextInt(9) == 0) {
            this.level().addParticle(Glint.flame(Metal.TIN, this.isHasty() ? 0.6F : 0.4F), this.getRandomX(0.5), this.getRandomY(), this.getRandomZ(0.5), 0, 0.01, 0);
        }
    }

    private void show(State state) {
        boolean entranced = state.ordinal() >= State.TURNING.ordinal();
        this.bronze.tick(entranced ? 1 : 0);
        if (state == State.TURNING && this.bronze.get(1) < 1 && this.random.nextInt(4) == 0) {
            this.level().addParticle(ParticleTypes.WHITE_SMOKE, this.getRandomX(0.7), this.getY() + 0.12, this.getRandomZ(0.7), 0, 0.045 + this.random.nextDouble() * 0.02, 0);
        }
    }

    /** How much it has turned into bronze, from 0 to 1. */
    public float bronze(float partialTick) {
        return this.bronze.get(partialTick);
    }

    public float scale() {
        return this.isOfBlaze() ? 1 : 0.875F;
    }

    /** How far it has turned, the way it is shown: on the ground each quarter turn starts slowly and ends with a smack. */
    private float shownRoll(float partialTick) {
        float roll = Mth.lerp(partialTick, this.rollO, this.roll), quarter = Mth.floor(roll / Mth.HALF_PI), share = roll / Mth.HALF_PI - quarter;
        return Mth.lerp(this.air.get(partialTick), (quarter + (float) Math.pow(share, 1.6)) * Mth.HALF_PI, roll);
    }

    /** Which way it points. Turns the rod as it is in the model into the world. */
    public Quaternionf turn(float partialTick) {
        float turn = this.course - this.courseO;
        turn -= Mth.TWO_PI * Math.round(turn / Mth.TWO_PI);
        return new Quaternionf().rotationY(this.courseO + turn * partialTick).rotateX(this.shownRoll(partialTick) - Mth.HALF_PI);
    }

    /** Where its middle is, seen from its feet. On the ground it turns around the edge it stands on, so that nothing slides or sinks in. */
    public Vec3 middle(float partialTick) {
        float air = this.air.get(partialTick), shown = this.shownRoll(partialTick), real = Mth.lerp(partialTick, this.rollO, this.roll), size = this.scale();
        float height = (LONG * Mth.abs(Mth.sin(shown)) + THIN * Mth.abs(Mth.cos(shown))) * size, quarters = shown / Mth.HALF_PI, quarter = Mth.floor(quarters);
        boolean rises = Mth.positiveModulo((int) quarter, 2) == 0;
        float angle = (quarters - quarter) * Mth.HALF_PI, front = rises ? LONG : THIN, other = rises ? THIN : LONG;
        float ahead = (front - front * Mth.cos(angle) + other * Mth.sin(angle) - (real / Mth.HALF_PI - quarter) * STRIDE) * size * (1 - air);
        return new Vec3(Mth.sin(this.course) * ahead, Mth.lerp(air, height, this.getBbHeight() / 2), Mth.cos(this.course) * ahead);
    }

    /** It goes over into the hands of its mob without a jump. */
    @Override
    public void onClientRemoval() {
        super.onClientRemoval();
        if (this.state() != State.LEAPING || this.isDeadOrDying()) return;
        Vec3 at = this.position().add(this.middle(1));
        if (this.isFromPylon()) {
            Scavengers crew = this.crew();
            if (crew != null && crew.top(this.level()).closerThan(at, 2.5)) crew.arrive(this.slot(), at, this.turn(1));
        } else if (this.entityData.get(BORROWER) >= 0) {
            if (this.borrower() != null) this.borrower().spares().arrive(this.seat(), at, this.turn(1));
        } else if (this.master() instanceof RodHome home) home.arrive(this.slot(), at, this.turn(1));
    }

    // What it is not

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return false;
    }

    @Override
    public boolean isAffectedByPotions() {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }

    /** Some seats do not ask. The rods of a pylon have work to do. */
    @Override
    public boolean startRiding(Entity vehicle, boolean force) {
        return !this.isFromPylon() && super.startRiding(vehicle, force);
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    public boolean shouldDropExperience() {
        return false;
    }

    @Override
    @Nullable
    protected SoundEvent getHurtSound(DamageSource source) {
        return Content.TIN_LAND.get();
    }

    @Override
    @Nullable
    protected SoundEvent getDeathSound() {
        return Content.TIN_BREAK.get();
    }

    // Saving

    /** The pylon saves what it carries, and has a new rod when it is back. */
    @Override
    public boolean shouldBeSaved() {
        return !this.isFromPylon() && super.shouldBeSaved();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.master != null) tag.putUUID("Master", this.master);
        tag.putByte("Slot", this.entityData.get(SLOT));
        tag.putInt("Out", this.age);
        tag.putBoolean("Orphaned", this.orphaned);
        if (this.borrower != null) {
            tag.putUUID("Borrower", this.borrower);
            tag.putByte("Seat", (byte) this.seat());
        }
        if (!this.load().isEmpty()) tag.put("Load", this.load().save(this.registryAccess()));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("Master")) this.master = tag.getUUID("Master");
        this.entityData.set(SLOT, tag.getByte("Slot"));
        this.age = tag.getInt("Out");
        this.orphaned = tag.getBoolean("Orphaned");
        if (tag.hasUUID("Borrower")) {
            this.borrower = tag.getUUID("Borrower");
            this.entityData.set(SEAT, tag.getByte("Seat"));
        }
        if (tag.contains("Load")) this.entityData.set(LOAD, ItemStack.parseOptional(this.registryAccess(), tag.getCompound("Load")));
    }
}
