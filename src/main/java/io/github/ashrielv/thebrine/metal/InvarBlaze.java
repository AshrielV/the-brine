package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.entity.Flicker;
import io.github.ashrielv.thebrine.entity.ai.flicker.LavaPools;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/** A smith. It makes forgelings in a cage of its own rods, lets those fight for it, and turns them into Flickers wherever it finds something molten. */
public class InvarBlaze extends MetalBlaze implements Lifter {
    /** Making a forgeling: ticks until the cage is closed, until there is one in it, until the cage opens, and until it is up again. */
    public static final int CLOSED = 26, HATCH = 200, OPEN = 224, BROOD_END = 240;
    /** Lifting them up: ticks until it has them, and until its rods are back. */
    public static final int LIFT = 13, MUSTER_END = 30;
    /** Making a Flicker: ticks for each bar, until one is out, until the forgeling has gone down, and until it is done looking at the result. */
    public static final int BAR = 24, PULLED = 17, SUNK = 40, ADMIRE = 70;
    /** Bars that a Flicker has. */
    public static final int BARS = 8;
    /** How far it floats above the pool meanwhile, and how far above that the feet of the Flicker are going to be. */
    public static final double HEIGHT = 1.9, ABOVE = 0.12;
    private static final Predicate<FluidState> MOLTEN = state -> state.is(Metal.MOLTEN), METAL = state -> Metal.of(state) != null;
    /** Making a weapon: ticks until it has got hold of it, how often it has to pull and how long that takes, until it has shown it to everybody, and until it has settled down. */
    public static final int GRIPPED = 34, HEAVES = 5, HEAVE = 26, GIVEN = 50, SMITH_END = 66;
    /** How far in front of it and above its feet it shows the weapon. */
    public static final double AHEAD = 1.05, HELD = 1.15;
    public static final int MOST = 6, CIRCLE = 3;
    /** How many iron ones can fan its fire at once. Each of them halves the time that a forgeling takes, and with this many it does not rest until it has all of them. */
    static final int HANDS = 3, EAGER = 2;
    private static final double ORBIT = 1.55, GATHER = 14, NEAR = 7.5, FAR = 13;
    /** The same with some in the orbit, which do not shoot as far as that. */
    static final double CLOSER = 5.5, CLOSE = 7.8;
    /** So many Flickers around a pool are enough. */
    private static final int CROWD = 4;
    private static final double AROUND = 24;
    private static final EntityDataAccessor<BlockPos> SPOT = SynchedEntityData.defineId(InvarBlaze.class, EntityDataSerializers.BLOCK_POS);
    /** How many are fanning its fire right now. */
    private static final EntityDataAccessor<Integer> FANNED = SynchedEntityData.defineId(InvarBlaze.class, EntityDataSerializers.INT);

    /** The weapon that it is working on. */
    private static final EntityDataAccessor<ItemStack> WORKPIECE = SynchedEntityData.defineId(InvarBlaze.class, EntityDataSerializers.ITEM_STACK);

    /** All that it has made. */
    private final List<UUID> brood = new ArrayList<>();
    /** Those who help it, and whether they have got here yet. */
    private final Map<PathfinderMob, Boolean> helpers = new LinkedHashMap<>();
    @Nullable
    private Forgeling newborn, apprentice;
    /** It hides and makes Flickers in anything molten, but weapons only come out of molten metal. */
    private final Pool pool = new Pool(MOLTEN), crucible = new Pool(METAL);
    private Vec3 anchor = Vec3.ZERO;
    /** For whom the weapon is. */
    @Nullable
    private NickelBlaze customer;
    private int broodRest = 60, forgeRest = 60, smithRest = 100, musterRest, calm, wheezed;

    public InvarBlaze(EntityType<? extends InvarBlaze> type, Level level) {
        super(type, level, Metal.INVAR);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SPOT, BlockPos.ZERO);
        builder.define(FANNED, 0);
        builder.define(WORKPIECE, ItemStack.EMPTY);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(0, new SmithGoal(this));
    }

    // Its forgelings

    /** One that it has made and that is still around, whether it remembers it or not. */
    void adopt(Forgeling forgeling) {
        if (!this.brood.contains(forgeling.getUUID())) this.brood.add(forgeling.getUUID());
    }

    List<Forgeling> forgelings() {
        List<Forgeling> all = new ArrayList<>();
        if (this.level() instanceof ServerLevel level) for (UUID id : this.brood) if (level.getEntity(id) instanceof Forgeling forgeling && forgeling.isAlive()) all.add(forgeling);
        return all;
    }

    /** Those that circle it. */
    private List<Forgeling> lifted() {
        return this.forgelings().stream().filter(forgeling -> forgeling.lifter() == this).toList();
    }

    /** Whether somebody else may lift this one: not as long as it needs it for itself. */
    boolean spares(Forgeling forgeling) {
        return this.getTarget() == null || this.distanceTo(forgeling) > GATHER || this.lifted().size() >= CIRCLE;
    }

    private List<Forgeling> forgelings(Forgeling.State state) {
        return this.forgelings().stream().filter(forgeling -> forgeling.state() == state).toList();
    }

    /** Where the one is that it is just making. */
    Vec3 cage() {
        return this.position().add(0, 0.2, 0);
    }

    @Override
    public Vec3 orbit(int slot) {
        double around = this.tickCount * 0.065 + slot * Mth.TWO_PI / CIRCLE;
        return this.position().add(Math.cos(around) * ORBIT, 0.75 + Math.sin(this.tickCount * 0.09 + slot * 2.1) * 0.2, Math.sin(around) * ORBIT);
    }

    /** Those that have nothing else to do. */
    private List<Forgeling> apprentices() {
        return this.forgelings(Forgeling.State.ROLLING).stream().filter(one -> one.getTarget() == null).toList();
    }

    // Those who help it

    boolean hasRoomFor(PathfinderMob helper) {
        return this.helpers.containsKey(helper) || this.helpers.size() < HANDS;
    }

    void attend(PathfinderMob helper, boolean there) {
        this.helpers.put(helper, there);
    }

    void dismiss(PathfinderMob helper) {
        this.helpers.remove(helper);
    }

    Collection<PathfinderMob> helpers() {
        return this.helpers.keySet();
    }

    /** Whether its fire has to be hotter right now. If it is going to make the next one at once, it never has to cool down. */
    boolean isStoking() {
        return this.moves.is(Move.BROOD) && (this.moves.ticks() < HATCH || this.isEager() && this.forgelings().size() < MOST);
    }

    /** Whether there is, or is going to be, something to do for them. */
    boolean needsFire() {
        return this.isAtLeisure() && this.isSettled() && !this.moves.is(Move.FORGE) && (this.isStoking() || this.forgelings().size() < MOST);
    }

    /** With so much help it makes one after the other. */
    private boolean isEager() {
        return this.helpers.values().stream().filter(there -> there).count() >= EAGER;
    }

    /** How many are fanning its fire. */
    public int fanned() {
        return this.moves.is(Move.BROOD) ? this.entityData.get(FANNED) : 0;
    }

    @Override
    public void tick() {
        super.tick();
        int pace = 1 << this.fanned();
        this.moves.setPace(pace);
        for (int i = 1; i < pace && this.isAlive() && this.moves.is(Move.BROOD); i++) {
            if (this.level() instanceof ServerLevel level) this.perform(level, Move.BROOD, this.moves.ticks());
            this.moves.tick();
        }
    }

    // Places

    /** A place with something in it that is good for some kind of work. It does not look for one all the time. */
    private final class Pool {
        private final Predicate<FluidState> fits;
        @Nullable
        private BlockPos at;
        private int check;

        private Pool(Predicate<FluidState> fits) {
            this.fits = fits;
        }

        @Nullable
        private BlockPos find() {
            InvarBlaze blaze = InvarBlaze.this;
            if (this.at != null && !isPool(blaze.level(), this.at, this.fits)) {
                this.at = null;
                this.check = 0;
            }
            if (this.at == null && blaze.tickCount >= this.check && blaze.level() instanceof ServerLevel level) {
                this.check = blaze.tickCount + 80;
                BlockPos found = LavaPools.nearest(level, blaze.blockPosition(), this.fits);
                if (found != null) this.at = middle(level, found, this.fits);
            }
            if (this.at != null && this.at.distToCenterSqr(blaze.position()) > 20 * 20) this.at = null;
            return this.at;
        }

        /** Whether there is one, and it may go there. */
        private boolean isWithinReach() {
            InvarBlaze blaze = InvarBlaze.this;
            if (this.find() == null) return false;
            Bond bond = Bond.of(blaze);
            double distance = Math.sqrt(this.at.distToCenterSqr(blaze.position()));
            return bond == null ? distance < 18 : bond.order() == Bond.Order.STAY ? distance < 3 : blaze.isWithinRestriction(this.at) && distance < 9;
        }
    }

    /** Something molten around here, if there is any. */
    @Nullable
    BlockPos pool() {
        return this.pool.find();
    }

    private static boolean isPool(Level level, BlockPos pos, Predicate<FluidState> fits) {
        return fits.test(level.getFluidState(pos)) && level.getBlockState(pos.above()).isAir();
    }

    /** Not right at the shore, if there is any choice. */
    private static BlockPos middle(Level level, BlockPos shore, Predicate<FluidState> fits) {
        BlockPos best = shore;
        int most = -1;
        for (BlockPos pos : BlockPos.betweenClosed(shore.offset(-3, 0, -3), shore.offset(3, 0, 3))) {
            if (!isPool(level, pos, fits) || !level.getFluidState(pos).isSource() || !level.getBlockState(pos.above(2)).isAir() || !level.getBlockState(pos.above(3)).isAir()) continue;
            int around = 0;
            for (BlockPos next : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 0, 1))) if (isPool(level, next, fits)) around++;
            if (fits.test(level.getFluidState(pos.below()))) around += 2;
            if (around <= most) continue;
            most = around;
            best = pos.immutable();
        }
        return best;
    }

    private static double surface(Level level, BlockPos pos) {
        return pos.getY() + (double) level.getFluidState(pos).getHeight(level, pos);
    }

    /** Whether there are enough Flickers here already. */
    boolean isCrowded() {
        return this.pool.at != null && this.level().getEntitiesOfClass(Flicker.class, new AABB(this.pool.at).inflate(AROUND)).size() >= CROWD;
    }

    /** Where it makes a Flicker. */
    public BlockPos spot() {
        return this.entityData.get(SPOT);
    }

    // At leisure

    boolean isAtLeisure() {
        LivingEntity target = this.getTarget();
        return (target == null || !target.isAlive()) && !this.isPassenger() && !this.isInWaterRainOrBubble();
    }

    /** Whether it could work here, or has to go somewhere else with its owner. */
    private boolean isSettled() {
        Bond bond = Bond.of(this);
        if (bond == null || bond.order() != Bond.Order.FOLLOW) return true;
        Player owner = Bond.owner(this);
        return owner != null && this.distanceTo(owner) < 9;
    }

    /** What it could do now, or null. */
    @Nullable
    Move work() {
        if (!this.isReady() || !this.isAtLeisure() || !this.isSettled()) return null;
        int count = this.forgelings().size();
        if (count < MOST && this.isEager()) return Move.BROOD;
        if (this.smithRest <= 0 && this.crucible.isWithinReach()) {
            this.customer = this.findCustomer();
            if (this.customer != null) return Move.SMITH;
            this.smithRest = 40;
        }
        boolean smelts = this.pool.isWithinReach() && !this.isCrowded();
        if (smelts && this.forgeRest <= 0) return count == 0 ? Move.BROOD : this.apprentices().isEmpty() ? null : Move.FORGE;
        return !smelts && this.broodRest <= 0 && count < MOST ? Move.BROOD : null;
    }

    void begin(Move work) {
        if (work == Move.BROOD) this.brood(this.position());
        else if (work == Move.SMITH) {
            this.entityData.set(SPOT, this.crucible.at);
            this.setWorkpiece(ItemStack.EMPTY);
            this.moves.start(Move.SMITH);
        } else {
            this.entityData.set(SPOT, this.pool.at);
            this.apprentice = this.apprentices().stream().min(Comparator.comparingDouble(one -> one.distanceToSqr(this.pool.at.getCenter()))).orElse(null);
            if (this.apprentice == null) return;
            this.apprentice.summon(this.pool.at);
            this.moves.start(Move.FORGE);
        }
    }

    private void brood(Vec3 anchor) {
        this.anchor = anchor;
        this.moves.start(Move.BROOD);
    }

    /** Something has come up. */
    void leaveWork() {
        if (this.moves.is(Move.FORGE)) this.interrupt(this.getTarget());
        else if (this.moves.is(Move.SMITH)) this.dropWork();
        else if (this.moves.is(Move.BROOD)) this.moves.end();
    }

    // Making forgelings

    private void brood(ServerLevel level, int ticks) {
        boolean dives = level.getFluidState(BlockPos.containing(this.anchor)).is(Metal.MOLTEN);
        double y = dives ? this.anchor.y : this.hover().ground() + (ticks < OPEN ? 0.04 : 0.6);
        Vec3 way = new Vec3(this.anchor.x, y, this.anchor.z).subtract(this.position());
        this.hover().drive(new Vec3(Mth.clamp(way.x * 0.2, -0.1, 0.1), Mth.clamp(way.y * 0.14, -0.08, 0.08), Mth.clamp(way.z * 0.2, -0.1, 0.1)), 0.4);
        this.getLookControl().setLookAt(this.position().add(Vec3.directionFromRotation(0, this.yBodyRot).scale(2)).add(0, ticks > CLOSED && ticks < OPEN ? -0.4 : 1.4, 0));
        if (ticks == 6) this.playSound(Content.INVAR_CAGE.get(), 1, 1);
        // One with every breath, but if there are many who help, that would be too much.
        if (ticks > CLOSED && ticks < HATCH - 5 && (ticks == CLOSED + 1 || breaths(ticks) != breaths(ticks - 1)) && this.tickCount - this.wheezed > 7) {
            this.wheezed = this.tickCount;
            int lasts = 1;
            while (breaths(ticks + lasts) == breaths(ticks)) lasts++;
            lasts >>= this.fanned();
            this.playSound((lasts > 25 ? Content.INVAR_BELLOWS : lasts > 14 ? Content.INVAR_BELLOWS_MIDDLE : Content.INVAR_BELLOWS_SHORT).get(), 0.8F, 1);
        }
        if (ticks == HATCH) {
            this.newborn = new Forgeling(this, this.cage());
            this.brood.add(this.newborn.getUUID());
            level.addFreshEntity(this.newborn);
            this.playSound(Content.INVAR_HATCH.get(), 1.2F, 1);
            Vec3 at = this.cage().add(0, 0.25, 0);
            level.sendParticles(Glint.glow(Metal.INVAR, 1.4F), at.x, at.y, at.z, 14, 0.15, 0.15, 0.15, 0.08);
            level.sendParticles(Glint.spark(Metal.INVAR, 1), at.x, at.y, at.z, 26, 0.1, 0.1, 0.1, 0.24);
        }
        if (ticks == OPEN) {
            this.playSound(Content.INVAR_OPEN.get(), 1, 1.1F);
            this.letOut();
        }
        if (ticks < BROOD_END) return;
        // Sooner if it needs them.
        this.broodRest = this.getTarget() != null ? 10 : 160 + this.random.nextInt(260);
        this.forgeRest = Math.max(this.forgeRest, 30);
        this.rest(this.isEager() ? 1 : 12);
    }

    /** How far its rods have breathed in and out by then, in radians. It gets faster and faster. */
    public static float breathing(float ticks) {
        float work = Mth.clamp((ticks - CLOSED) / (HATCH - CLOSED), 0, 1);
        return (0.35F * work + 0.65F * work * work) * Mth.TWO_PI * 11;
    }

    private static int breaths(int ticks) {
        return (int) (breathing(ticks) / Mth.TWO_PI);
    }

    private void letOut() {
        if (this.newborn != null) this.newborn.release();
        this.newborn = null;
    }

    // Making Flickers

    private void forge(ServerLevel level, int ticks) {
        int phase = this.moves.phase();
        BlockPos spot = this.spot();
        Forgeling apprentice = this.apprentice;
        if (phase < 3 && (apprentice == null || !apprentice.isAlive() || !isPool(level, spot, MOLTEN))) {
            this.interrupt(null);
            return;
        }
        Vec3 way = this.goAbove(level, spot, ticks), above = this.position().add(way);
        this.getLookControl().setLookAt(above.x, above.y - HEIGHT, above.z, 20, 85);
        switch (phase) {
            case 0 -> {
                if (way.length() < 0.3 && apprentice.isThere()) this.moves.nextPhase();
                else if (ticks > 300) this.interrupt(null);
            }
            case 1 -> {
                int into = ticks % BAR;
                if (into == 8) this.playSound(Content.INVAR_DIP.get(), 0.8F, 0.9F + this.random.nextFloat() * 0.2F);
                if (into == PULLED && ticks / BAR < BARS) {
                    apprentice.addBar();
                    this.playSound(Content.INVAR_DRAW.get(), 0.9F, 0.95F + ticks / BAR * 0.015F);
                    level.sendParticles(ParticleTypes.LAVA, above.x, above.y - HEIGHT, above.z, 2, 0.3, 0, 0.3, 0);
                }
                if (ticks < BAR * BARS + 6) return;
                apprentice.sink();
                this.moves.nextPhase();
            }
            case 2 -> {
                if (ticks == 4) this.playSound(Content.INVAR_SINK.get(), 1, 0.8F);
                if (ticks < SUNK) return;
                this.finish(level, spot, apprentice);
                this.moves.nextPhase();
            }
            default -> {
                if (ticks < ADMIRE) return;
                this.forgeRest = 500 + this.random.nextInt(500);
                this.rest(20);
            }
        }
    }

    private void finish(ServerLevel level, BlockPos spot, Forgeling apprentice) {
        FluidState fluid = level.getFluidState(spot);
        Metal metal = Metal.of(fluid);
        Flicker flicker = (metal == null ? Content.FLICKER.get() : Content.flicker(metal)).create(level);
        this.apprentice = null;
        this.brood.remove(apprentice.getUUID());
        if (flicker == null) return;
        double height = surface(level, spot) + ABOVE;
        flicker.moveTo(spot.getX() + 0.5, height, spot.getZ() + 0.5, Forgeling.facing(spot), 0);
        flicker.yBodyRot = flicker.yBodyRotO = flicker.yHeadRot = flicker.yHeadRotO = Forgeling.facing(spot);
        // It belongs to the same one.
        Bond bond = Bond.of(this);
        if (bond != null) flicker.setData(Content.BOND, new Bond(bond.owner(), bond.order(), bond.order() == Bond.Order.FOLLOW ? spot : bond.post(), 0, Optional.empty()));
        if (this.isPersistenceRequired()) flicker.setPersistenceRequired();
        Forged.begin(level, flicker, height);
        level.addFreshEntity(flicker);
        apprentice.discard();
        this.playSound(Content.INVAR_RISE.get(), 1, 1);
    }

    /** Goes to its place above the pool. @return how far it still has to go */
    private Vec3 goAbove(ServerLevel level, BlockPos spot, int ticks) {
        Vec3 above = Vec3.atBottomCenterOf(spot).add(0, surface(level, spot) - spot.getY() + HEIGHT, 0), way = above.subtract(this.position());
        if (this.moves.phase() > 0 || way.horizontalDistance() < 3.5) this.hover().drive(new Vec3(Mth.clamp(way.x * 0.12, -0.13, 0.13), Mth.clamp(way.y * 0.12, -0.11, 0.11), Mth.clamp(way.z * 0.12, -0.13, 0.13)), 0.35);
        else if (this.getNavigation().isDone() || ticks % 15 == 0) this.getNavigation().moveTo(above.x, above.y - 1, above.z, 1);
        return way;
    }

    // Making weapons

    /** A nickel blaze of its own side that could need another weapon. */
    @Nullable
    private NickelBlaze findCustomer() {
        return this.level().getEntitiesOfClass(NickelBlaze.class, this.getBoundingBox().inflate(AROUND, 10, AROUND), this::serves).stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
    }

    private boolean serves(NickelBlaze blaze) {
        return blaze.isAlive() && blaze.wantsArms() && (Bond.of(this) == null ? Bond.of(blaze) == null : Bond.befriends(this, blaze)) && this.getSensing().hasLineOfSight(blaze);
    }

    /** What it is working on, or nothing if one cannot see that yet. */
    public ItemStack workpiece() {
        return this.entityData.get(WORKPIECE);
    }

    private void setWorkpiece(ItemStack stack) {
        this.entityData.set(WORKPIECE, stack);
    }

    /** How much of a weapon it has pulled out after so many ticks, from 0 to 1. It is stuck, and comes out bit by bit. */
    public static float drawn(float ticks) {
        int heave = Mth.clamp((int) (ticks / HEAVE), 0, HEAVES - 1);
        float in = Mth.clamp(ticks / HEAVE - heave, 0, 1), pull = Mth.clamp((in - 0.3F) / 0.6F, 0, 1);
        return (heave + 0.12F * Math.min(in / 0.3F, 1) + 0.88F * pull * pull * (3 - 2 * pull)) / HEAVES;
    }

    private boolean isOverPool() {
        return this.moves.is(Move.FORGE) && this.moves.phase() > 0 || this.moves.is(Move.SMITH) && this.moves.phase() > 0;
    }

    /** In front of its face. */
    private Vec3 held() {
        return this.position().add(Vec3.directionFromRotation(0, this.getYHeadRot()).scale(AHEAD)).add(0, HELD, 0);
    }

    private void smith(ServerLevel level, int ticks) {
        int phase = this.moves.phase();
        BlockPos spot = this.spot();
        // Only molten metal will do, and it has to stay the same one until the weapon is out.
        Metal metal = Metal.of(level.getFluidState(spot));
        if (phase < 3 && (!isPool(level, spot, METAL) || phase == 2 && metal != ForgedArms.metal(this.workpiece()))) {
            this.dropWork();
            return;
        }
        Vec3 way = this.goAbove(level, spot, ticks), pool = Vec3.atBottomCenterOf(spot).add(0, surface(level, spot) - spot.getY(), 0);
        if (phase < 3) this.getLookControl().setLookAt(pool.x, pool.y, pool.z, 20, 85);
        else if (this.customer != null) this.getLookControl().setLookAt(this.customer.getX(), this.getEyeY(), this.customer.getZ(), 12, 40);
        switch (phase) {
            case 0 -> {
                if (way.length() < 0.3) this.moves.nextPhase();
                else if (ticks > 300) this.dropWork();
            }
            case 1 -> {
                if (ticks == 9) this.playSound(Content.INVAR_DIP.get(), 1, 0.75F);
                if (ticks == 24) this.playSound(Content.INVAR_CAGE.get(), 0.8F, 1.2F);
                if (ticks < GRIPPED) return;
                this.setWorkpiece(ForgedArms.random(metal, this.random));
                this.moves.nextPhase();
            }
            case 2 -> {
                int into = ticks % HEAVE, heave = ticks / HEAVE;
                if (into == 8 && heave < HEAVES) {
                    this.playSound(Content.INVAR_DRAW.get(), 1, 0.62F + heave * 0.07F);
                    this.playSound(SoundEvents.LAVA_POP, 0.9F, 0.7F + heave * 0.08F);
                    level.sendParticles(Glint.spark(metal, 1), pool.x, pool.y + 0.1, pool.z, 7, 0.2, 0.05, 0.2, 0.09);
                }
                if (ticks < HEAVES * HEAVE) return;
                this.playSound(Content.INVAR_WEAPON.get(), 1.2F, 1);
                this.moves.nextPhase();
            }
            default -> {
                if (ticks == GIVEN) this.give(level);
                if (ticks < SMITH_END) return;
                this.smithRest = 300 + this.random.nextInt(300);
                this.forgeRest = Math.max(this.forgeRest, 40);
                this.rest(20);
            }
        }
    }

    /** The nickel blaze has been waiting for that, and pulls it to itself. */
    private void give(ServerLevel level) {
        ItemStack weapon = this.workpiece();
        this.setWorkpiece(ItemStack.EMPTY);
        if (weapon.isEmpty()) return;
        Vec3 at = this.held();
        if (this.customer != null && this.customer.isAlive() && this.customer.level() == level && this.customer.arm(level, weapon, at)) return;
        ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, weapon);
        item.setDeltaMovement(Vec3.directionFromRotation(0, this.getYHeadRot()).scale(0.25).add(0, 0.2, 0));
        level.addFreshEntity(item);
    }

    /** Something has come up. What was not done yet sinks again, and what was done falls down. */
    private void dropWork() {
        if (!this.moves.is(Move.SMITH)) return;
        if (this.moves.phase() == 3 && this.level() instanceof ServerLevel level) {
            this.customer = null;
            this.give(level);
        }
        this.setWorkpiece(ItemStack.EMPTY);
        this.smithRest = 200;
        this.rest(10);
    }

    /** Drops of metal run off the weapon. */
    private void drip() {
        ItemStack weapon = this.workpiece();
        Metal metal = weapon.isEmpty() ? null : ForgedArms.metal(weapon);
        BlockPos spot = this.spot();
        double x = spot.getX() + 0.5, y = surface(this.level(), spot), z = spot.getZ() + 0.5;
        int ticks = this.moves.ticks();
        if (this.moves.phase() == 1 && ticks > 8 || this.moves.phase() == 2) {
            // It boils around it.
            Metal molten = Metal.of(this.level().getFluidState(spot));
            if (molten != null && this.random.nextInt(2) == 0) this.level().addParticle(Glint.spark(molten, 0.9F), x + this.random.nextGaussian() * 0.2, y + 0.05, z + this.random.nextGaussian() * 0.2, this.random.nextGaussian() * 0.04, 0.12 + this.random.nextDouble() * 0.1, this.random.nextGaussian() * 0.04);
        }
        if (metal == null) return;
        if (this.moves.phase() == 2) {
            double up = drawn(ticks) * 1.5;
            for (int i = 0; i < 2; i++) this.level().addParticle(Glint.flame(metal, 0.45F), x + this.random.nextGaussian() * 0.07, y + 0.1 + this.random.nextDouble() * up, z + this.random.nextGaussian() * 0.07, 0, -0.04, 0);
        } else if (this.moves.phase() == 3 && ticks == 24) {
            Vec3 at = this.held().add(0, 0.5, 0);
            for (int i = 0; i < 14; i++) this.level().addParticle(Glint.spark(metal, 0.8F), at.x, at.y, at.z, this.random.nextGaussian() * 0.12, this.random.nextGaussian() * 0.12, this.random.nextGaussian() * 0.12);
        }
    }

    /** Drops everything. The forgeling holds it against whoever that was. */
    void interrupt(@Nullable LivingEntity culprit) {
        if (!this.moves.is(Move.FORGE) || this.moves.phase() > 2) return;
        if (this.apprentice != null) this.apprentice.dropBars(culprit);
        this.apprentice = null;
        this.forgeRest = 240;
        this.rest(10);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && !this.level().isClientSide) this.dropWork();
        if (hurt && !this.level().isClientSide) this.interrupt(source.getEntity() instanceof LivingEntity attacker ? attacker : null);
        return hurt;
    }

    // Fighting

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        this.watch(target);
        this.dropWork();
        if (this.moves.is(Move.BROOD)) return;
        List<Forgeling> all = this.forgelings();
        long orbiting = all.stream().filter(one -> one.lifter() == this).count(), waiting = all.stream().filter(one -> one.state() == Forgeling.State.ROLLING && this.distanceTo(one) < GATHER).count();
        if (this.isReady() && orbiting < CIRCLE && waiting > 0 && this.musterRest <= 0 && distance < 18 && (this.pool.at == null || !this.isInMolten() || all.size() >= CIRCLE)) {
            this.moves.start(Move.MUSTER);
            return;
        }
        boolean busy = !this.moves.idle();
        // One or two are not enough to come out for.
        BlockPos pool = orbiting == 0 && (all.isEmpty() || all.size() < CIRCLE && this.isInMolten()) ? this.pool() : null;
        if (pool != null && !busy) {
            this.hide(pool, all.size());
            return;
        }
        if (all.isEmpty() && this.isReady() && sees && distance - target.getBbWidth() / 2 < Flint.RANGE - 0.8) this.moves.start(Move.SPARK);
        if (this.isInMolten()) this.hover().setAltitude(this.getY() + 1.5);
        Footwork.hold(this, target, distance, sees, orbiting > 0 ? CLOSER : NEAR, orbiting > 0 ? CLOSE : FAR, busy ? 0.4 : 0.95, 0.35 * ((this.tickCount / 130 & 1) * 2 - 1));
    }

    private boolean isInMolten() {
        return this.level().getFluidState(BlockPos.containing(this.position().add(0, 0.3, 0))).is(Metal.MOLTEN);
    }

    /** Under the surface nobody bothers it. */
    private void hide(BlockPos pool, int count) {
        double deep = this.level().getFluidState(pool.below()).is(Metal.MOLTEN) ? 1.95 : 0.85;
        Vec3 goal = Vec3.atBottomCenterOf(pool).add(0, surface(this.level(), pool) - pool.getY() - deep, 0), way = goal.subtract(this.position());
        if (way.horizontalDistance() > 1.5) {
            if (this.getNavigation().isDone() || this.tickCount % 10 == 0) this.getNavigation().moveTo(goal.x, pool.getY() + 1, goal.z, 1.3);
            return;
        }
        this.hover().drive(new Vec3(Mth.clamp(way.x * 0.2, -0.15, 0.15), Mth.clamp(way.y * 0.2, -0.16, 0.16), Mth.clamp(way.z * 0.2, -0.15, 0.15)), 0.4);
        if (way.length() < 0.35 && this.isReady() && this.broodRest <= 0 && count < MOST) this.brood(goal);
    }

    @Override
    public void standDown() {
        if (!this.moves.is(Move.MUSTER)) this.moves.end();
    }

    private void muster(int ticks) {
        if (ticks == 3) this.playSound(Content.INVAR_MUSTER.get(), 1, 1);
        if (ticks == LIFT) {
            boolean[] taken = new boolean[CIRCLE];
            for (Forgeling one : this.lifted()) taken[one.slot() % CIRCLE] = true;
            List<Forgeling> waiting = new ArrayList<>(this.forgelings(Forgeling.State.ROLLING).stream().filter(one -> this.distanceTo(one) < GATHER).sorted(Comparator.comparingDouble(this::distanceTo)).toList());
            for (int slot = 0; slot < CIRCLE && !waiting.isEmpty(); slot++) if (!taken[slot]) waiting.removeFirst().orbit(this, slot);
            this.playSound(Content.INVAR_LIFT.get(), 1, 1);
        }
        if (ticks < MUSTER_END) return;
        this.musterRest = 50;
        this.rest(10);
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        switch (move) {
            case BROOD -> this.brood(level, ticks);
            case MUSTER -> this.muster(ticks);
            case FORGE -> this.forge(level, ticks);
            case SMITH -> this.smith(level, ticks);
            case SPARK -> {
                if (ticks == Flint.STRIKE) Flint.strike(this, 2, 4);
                if (ticks >= Flint.END) this.rest(26);
            }
            default -> {
            }
        }
    }

    // Every tick

    @Override
    protected void serverTick(ServerLevel level) {
        this.broodRest--;
        this.forgeRest--;
        this.smithRest--;
        this.musterRest--;
        // Whatever ended that, nobody stays in there.
        if (this.newborn != null && !this.moves.is(Move.BROOD)) this.letOut();
        if (this.tickCount % 40 == 0) this.brood.removeIf(id -> !(level.getEntity(id) instanceof Forgeling one) || !one.isAlive());
        this.calm = this.getTarget() == null ? this.calm + 1 : 0;
        if (this.calm == 60) this.lifted().forEach(Forgeling::letGo);
        this.helpers.keySet().removeIf(helper -> !helper.isAlive() || helper.level() != level);
        this.entityData.set(FANNED, (int) this.helpers.keySet().stream().filter(helper -> helper instanceof MetalMob mob && mob.moves().is(Move.FAN) && mob.moves().phase() == Fan.BEATING).count());
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (this.level().isClientSide || !this.isDeadOrDying()) return;
        LivingEntity murderer = source.getEntity() instanceof LivingEntity attacker ? attacker : this.getKillCredit();
        this.forgelings().forEach(one -> one.bereave(murderer));
    }

    @Override
    protected void show() {
        Flint.spray(this);
        if (this.moves.is(Move.SMITH)) this.drip();
        if (!this.moves.is(Move.BROOD)) return;
        int ticks = this.moves.ticks();
        if (ticks < CLOSED - 8 || ticks > OPEN) return;
        // More and more fire comes out between its rods.
        float heat = Mth.clamp((ticks - CLOSED + 8) / (float) (HATCH - CLOSED), 0.15F, 1);
        // Once there is somebody in it the fire dies down, so that they can be seen.
        boolean made = ticks >= HATCH;
        if (made) heat = 0.15F;
        // Some of it is not its own.
        int fanned = made ? 0 : this.fanned();
        for (int i = 0; i < (made ? this.random.nextInt(2) : 1 + heat * 2.2F + fanned); i++) {
            double around = this.random.nextDouble() * Mth.TWO_PI, far = 0.2 + this.random.nextDouble() * 0.3;
            this.level().addParticle(Glint.flame(this.random.nextInt(4) < fanned ? Metal.IRON : Metal.INVAR, 0.5F + heat * 0.5F), this.getX() + Math.cos(around) * far, this.getY() + 0.1 + this.random.nextDouble() * 0.9, this.getZ() + Math.sin(around) * far, Math.cos(around) * 0.01, 0.03 + heat * 0.05, Math.sin(around) * 0.01);
        }
        if (!made && this.random.nextInt(4) == 0) this.level().addParticle(ParticleTypes.LARGE_SMOKE, this.getRandomX(0.6), this.getY() + 1.2, this.getRandomZ(0.6), 0, 0.04, 0);
        if (heat > 0.5F && this.random.nextInt(3) == 0) this.level().addParticle(Glint.spark(Metal.INVAR, 0.8F), this.getX(), this.getY() + 0.5, this.getZ(), this.random.nextGaussian() * 0.12, 0.15, this.random.nextGaussian() * 0.12);
    }

    @Override
    protected float spinSpeed() {
        return this.isOverPool() ? 0.4F : 1;
    }

    @Override
    public int getMaxHeadXRot() {
        return 85;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return this.isOverPool() ? super.getBoundingBoxForCulling().inflate(1.5, 3, 1.5) : super.getBoundingBoxForCulling();
    }

    // Saving

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        ListTag brood = new ListTag();
        this.brood.forEach(id -> brood.add(NbtUtils.createUUID(id)));
        tag.put("Brood", brood);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.brood.clear();
        for (Tag id : tag.getList("Brood", Tag.TAG_INT_ARRAY)) this.brood.add(NbtUtils.loadUUID(id));
    }
}
