package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Shoots four rods into the blocks around somebody, see {@link Snare}. Lightning runs between them, and then they all tear loose at once and go
 * through whoever is in the middle. When nobody bothers it, it quietly sticks another one somewhere far off. What would kill it only drives it
 * there, for as long as that rod is not broken. While a silver one is tied to it, it keeps its rods and sticks silver spikes in the ground instead.
 */
public class ElectrumBlaze extends MetalBlaze implements ElectrumMob {
    private static final EntityDataAccessor<Boolean> SURGE = SynchedEntityData.defineId(ElectrumBlaze.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> VEILED = SynchedEntityData.defineId(ElectrumBlaze.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> SILVERN = SynchedEntityData.defineId(ElectrumBlaze.class, EntityDataSerializers.BOOLEAN);
    /** Ticks until it is up where it can see everything, ticks for each shot, for the charge, and between the rods as they come back. */
    public static final int RISE = 14, SHOT = 6, CHARGE = 30, YANK = 2;
    /** In which order it uses its rods. The lowest go first. */
    private static final int[] ORDER = {8, 10, 9, 11, 4, 6, 5, 7, 0, 2, 1, 3};
    private static final double RANGE = 16, CLOSEST = 2.5, HIGHEST = 3;
    private static final int REST = 45, REGROW = 30;
    /** How far away somebody has to be for it to hide a rod, where it looks for a place, how far away that has to be from them, and from where it gives the rod up. */
    private static final double AT_EASE = 5, FARTHEST = 24, OUT_OF_THE_WAY = 10, TOO_FAR = 64;
    private static final int HIDE_REST = 80, ESCAPED_REST = 500, PEACE = 300;
    /** Ticks for which it keeps still after it has fled. */
    private static final int LIE_LOW = 60;

    /** The rod that it can flee to, the place in its circles that this one has left, and where it would be itself. */
    private record Refuge(UUID rod, int slot, Vec3 at) {
    }

    private final Surge surge = new Surge(this, SURGE);
    private final Cloak cloak = new Cloak(this, VEILED);
    private final List<ElectrumRod> out = new ArrayList<>();
    private Snare snare = new Snare(List.of(), false);
    private double altitude;
    private int side = 1, hideRest = 40, peace, low, missing;
    @Nullable
    private Refuge refuge;
    private boolean fleeing;
    /** On clients. */
    private final Rods.Arrival[] arrivals = new Rods.Arrival[RODS];

    public ElectrumBlaze(EntityType<? extends ElectrumBlaze> type, Level level) {
        super(type, level, Metal.ELECTRUM);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SURGE, false);
        builder.define(VEILED, false);
        builder.define(SILVERN, false);
    }

    /** Whether what it shoots this time is not its own, but spikes of silver. */
    public boolean isSilvern() {
        return this.entityData.get(SILVERN);
    }

    @Override
    public Surge surge() {
        return this.surge;
    }

    @Override
    public Cloak cloak() {
        return this.cloak;
    }

    @Override
    public void tick() {
        super.tick();
        this.surge.tick();
        this.cloak.tick();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt) this.surge.strikeBack(source);
        return hurt;
    }

    /** The rod that it shoots after so many others, or -1 if it has not that many left. */
    public int next(int skip) {
        for (int rod : ORDER) if (!this.isSpecial(rod) && skip-- == 0) return rod;
        return -1;
    }

    // Fighting

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        if (this.moves.is(Move.SNARE)) {
            this.getNavigation().stop();
            int shot = this.moves.ticks() / SHOT;
            if (this.moves.phase() == 1 && shot < this.snare.corners().size()) {
                Vec3 at = this.snare.corners().get(shot);
                this.getLookControl().setLookAt(at.x, at.y, at.z, 45, 80);
            } else this.watch(target);
            if (this.moves.phase() >= 3) this.hideRod(target);
            return;
        }
        this.watch(target);
        if (this.moves.is(Move.BLINK) || this.low > 0) {
            this.getNavigation().stop();
            return;
        }
        if (this.isReady() && sees && distance < RANGE && distance > CLOSEST && this.tickCount % 5 == 0 && this.out.stream().allMatch(ElectrumRod::isRemoved) && this.plan(target)) {
            this.entityData.set(SILVERN, this.cloak.isTied());
            this.moves.start(Move.SNARE);
            this.side = -this.side;
            return;
        }
        if (distance > AT_EASE) this.hideRod(target);
        Footwork.hold(this, target, distance, sees, 7, 12, 1, this.side * 0.45);
    }

    /** Looks for the height with the best view, and prefers a high one. */
    private boolean plan(LivingEntity target) {
        double best = -1;
        for (int up = 0; up <= HIGHEST; up++) {
            if (!this.level().noCollision(this, this.getBoundingBox().expandTowards(0, up, 0))) break;
            Snare snare = Snare.around(this, this.getEyePosition().add(0, up, 0), target, this.cloak.isTied());
            double worth = snare.corners().size() * 10 + (snare.tall() ? 5 : 0) + up;
            if (snare.corners().size() < Snare.CORNERS - 1 || worth <= best) continue;
            best = worth;
            this.altitude = this.getY() + up;
        }
        return best > 0;
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        LivingEntity target = this.getTarget();
        if (move == Move.BLINK) {
            this.flee(level, ticks);
            return;
        }
        this.hover().setAltitude(this.altitude);
        switch (this.moves.phase()) {
            case 0 -> {
                if (target == null) {
                    this.rest(10);
                    return;
                }
                if (ticks < RISE || ticks < RISE * 2 && Math.abs(this.getY() - this.altitude) > 0.5) return;
                this.snare = Snare.around(this, this.getEyePosition(), target, this.isSilvern());
                this.out.clear();
                if (this.snare.corners().size() < Snare.CORNERS - 1) this.rest(15);
                else this.moves.nextPhase();
            }
            case 1 -> {
                if (ticks % SHOT == SHOT - 1) this.shoot(level, this.snare.corners().get(ticks / SHOT));
                if (ticks >= SHOT * this.snare.corners().size()) this.moves.nextPhase();
            }
            case 2 -> {
                if (ticks < 16 && !this.out.stream().allMatch(ElectrumRod::isLodged)) return;
                this.moves.nextPhase();
                // Creaks higher and higher all along, until something has to give. Not quite the same from each of them, or it would be one loud one.
                float pitch = 0.97F;
                for (ElectrumRod rod : this.out) {
                    if (!rod.isLodged()) continue;
                    rod.shake();
                    level.playSound(null, rod, Content.ELECTRUM_CREAK.get(), this.getSoundSource(), 0.6F, pitch);
                    pitch += 0.02F;
                }
            }
            case 3 -> {
                if (ticks < CHARGE) return;
                this.moves.nextPhase();
                this.playSound(Content.ELECTRUM_YANK.get(), 1.6F, 1);
            }
            default -> {
                // The first tick of a phase that starts in here is number 1.
                int next = (ticks - 1) / YANK;
                if ((ticks - 1) % YANK == 0 && next < this.out.size()) {
                    ElectrumRod rod = this.out.get(next);
                    for (ElectrumRod other : this.out) other.untie(rod);
                    if (target != null) rod.strike(level, Combat.center(target).add(target.getKnownMovement().multiply(2, 0, 2)));
                    else rod.comeHome();
                }
                if (ticks <= YANK * Snare.CORNERS || ticks < 160 && !this.out.stream().allMatch(ElectrumRod::isRemoved)) return;
                this.out.forEach(ElectrumRod::comeHome);
                this.rest(REST + this.random.nextInt(25));
            }
        }
    }

    private void shoot(ServerLevel level, Vec3 to) {
        if (this.isSilvern()) {
            Vec3 way = to.subtract(this.getEyePosition()).normalize();
            ElectrumRod spike = new ElectrumRod(this, 0, this.getEyePosition().add(way.scale(0.7)), to, false);
            spike.turnSilver();
            this.out.add(spike);
            level.addFreshEntity(spike);
            this.playSound(Content.SILVER_SHOOT.get(), 1.1F, 0.85F + this.random.nextFloat() * 0.1F);
            this.setDeltaMovement(this.getDeltaMovement().subtract(way.scale(0.12)));
            return;
        }
        int rod = this.next(0);
        if (rod < 0) return;
        Vec3 way = to.subtract(this.getEyePosition()).normalize();
        ElectrumRod shot = new ElectrumRod(this, rod, this.getEyePosition().add(way.scale(0.7)), to, false);
        this.mark(rod, 0);
        this.out.add(shot);
        level.addFreshEntity(shot);
        this.playSound(Content.ELECTRUM_SHOOT.get(), 1.3F, 0.95F + this.random.nextFloat() * 0.15F);
        this.setDeltaMovement(this.getDeltaMovement().subtract(way.scale(0.12)));
    }

    /** One of them has got stuck where it should. */
    void lodged(ElectrumRod rod) {
        if (rod.isHidden()) return;
        int place = this.out.indexOf(rod);
        for (int i = 0; i < this.out.size(); i++) {
            ElectrumRod other = this.out.get(i);
            if (i != place && other.isLodged() && !other.isRemoved() && this.snare.ties(place, i)) rod.tie(other);
        }
    }

    boolean owns(ElectrumRod rod) {
        return rod.isHidden() ? this.refuge != null && this.refuge.rod.equals(rod.getUUID()) : this.out.contains(rod);
    }

    /** One is back in its place. */
    void rejoin(ElectrumRod rod) {
        this.unmark(rod.slot());
        if (rod.isHidden()) this.refuge = null;
        this.playSound(Content.ELECTRUM_RETURN.get(), this.low > 0 ? 0.1F : 0.6F, 0.9F + this.random.nextFloat() * 0.3F);
    }

    /** One is broken. It grows another one for it. */
    void lose(ElectrumRod rod) {
        if (rod.isSilver()) return;
        this.mark(rod.slot(), REGROW);
        if (!rod.isHidden()) return;
        this.refuge = null;
        this.hideRest = HIDE_REST * 2;
    }

    @Override
    public void standDown() {
        if (!this.moves.is(Move.SNARE)) return;
        this.out.forEach(ElectrumRod::comeHome);
        if (this.moves.phase() < 4) this.rest(20);
    }

    /** What else is out does not need it any more. */
    private void dropRods() {
        for (ElectrumRod rod : this.out) {
            if (rod.isRemoved()) continue;
            this.lose(rod);
            rod.crumble();
        }
        this.out.clear();
    }

    // The way out

    @Nullable
    private ElectrumRod hidden(ServerLevel level) {
        return this.refuge != null && level.getEntity(this.refuge.rod) instanceof ElectrumRod rod && !rod.isRemoved() ? rod : null;
    }

    /** If the moment is right, it sticks a rod somewhere while nobody looks. */
    private void hideRod(LivingEntity foe) {
        if (this.refuge != null || this.hideRest > 0 || !(this.level() instanceof ServerLevel level) || this.random.nextInt(8) != 0) return;
        int slot = this.next(this.moves.is(Move.SNARE) ? 0 : 1);
        this.hideRest = HIDE_REST / 2;
        if (slot < 0) return;
        Vec3 from = this.position().add(0, 0.7, 0), towards = Combat.center(foe).subtract(from).normalize(), best = null, place = null;
        double most = 0;
        for (int i = 0; i < 40; i++) {
            Vec3 way = Vec3.directionFromRotation(this.random.nextFloat() * 110 - 55, this.random.nextFloat() * 360);
            if (way.dot(towards) > 0.35) continue;
            BlockHitResult spot = SubLevels.clip(level, new ClipContext(from, from.add(way.scale(FARTHEST)), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this));
            if (spot.getType() == HitResult.Type.MISS || !level.getFluidState(spot.getBlockPos()).isEmpty()) continue;
            Vec3 at = spot.getLocation();
            double distance = Math.sqrt(foe.distanceToSqr(at));
            if (distance < OUT_OF_THE_WAY || at.distanceToSqr(from) < 5 * 5) continue;
            Vec3 room = this.room(level, spot);
            if (room == null) continue;
            // Best of all where nobody can see it from where they are.
            double worth = distance + (Combat.isClear(foe, foe.getEyePosition(), at.subtract(way.scale(0.2))) ? 0 : 12) + this.random.nextDouble() * 4;
            if (worth <= most) continue;
            most = worth;
            best = at;
            place = room;
        }
        if (best == null) return;
        ElectrumRod rod = new ElectrumRod(this, slot, from.add(best.subtract(from).normalize().scale(0.5)), best, true);
        this.refuge = new Refuge(rod.getUUID(), slot, place);
        this.mark(slot, 0);
        level.addFreshEntity(rod);
        this.playSound(Content.ELECTRUM_HIDE.get(), 0.25F, 1);
    }

    /** Where it would fit in, next to a point on the surface of a block. */
    @Nullable
    private Vec3 room(ServerLevel level, BlockHitResult spot) {
        Vec3 out = Vec3.atLowerCornerOf(spot.getDirection().getNormal()), at = spot.getLocation().add(out.scale(0.45));
        for (double down : out.y > 0 ? new double[]{0.4} : out.y < 0 ? new double[]{this.getBbHeight() - 0.35} : new double[]{0.9, 0.2, 1.7}) {
            Vec3 feet = at.subtract(0, down, 0);
            AABB box = this.getDimensions(this.getPose()).makeBoundingBox(feet);
            if (level.noCollision(this, box) && !level.containsAnyLiquid(box)) return feet;
        }
        return null;
    }

    /** What would kill it does not get to it any more, if it has somewhere to go. It leaves in the next tick, so that nothing of this is heard over there. */
    @Override
    protected void actuallyHurt(DamageSource source, float amount) {
        float before = this.getHealth();
        super.actuallyHurt(source, amount);
        if (this.getHealth() > 0 || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !(this.level() instanceof ServerLevel level)) return;
        ElectrumRod rod = this.hidden(level);
        if (rod == null || !rod.isLodged() || !level.noCollision(this, this.getDimensions(this.getPose()).makeBoundingBox(this.refuge.at))) return;
        this.setHealth(before);
        this.fleeing = true;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return super.isInvulnerableTo(source) || (this.fleeing || this.moves.is(Move.BLINK) && this.moves.phase() == 0) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    /** Lightning runs over there first. Then it is there itself, and nothing else tells. */
    private void flee(ServerLevel level, int ticks) {
        this.setDeltaMovement(Vec3.ZERO);
        if (this.moves.phase() == 0) {
            if (this.refuge == null) {
                this.rest(0);
                return;
            }
            if (ticks < Arc.VANISH) return;
            Vec3 middle = Combat.center(this);
            if (!this.cloak.isVeiled()) {
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, middle.x, middle.y, middle.z, 24, 0.2, 0.4, 0.2, 0.4);
                level.sendParticles(Glint.flame(Metal.ELECTRUM, 1), middle.x, middle.y, middle.z, 16, 0.2, 0.4, 0.2, 0.05);
            }
            Vec3 at = this.refuge.at;
            ElectrumRod rod = this.hidden(level);
            this.cloak.jump(at);
            this.teleportTo(at.x, at.y, at.z);
            this.low = LIE_LOW;
            this.hideRest = ESCAPED_REST;
            if (rod != null) rod.comeHome();
            this.moves.nextPhase();
        } else if (ticks >= Arc.APPEAR) this.rest(LIE_LOW - Arc.APPEAR + 10);
    }

    @Override
    protected void serverTick(ServerLevel level) {
        this.hideRest--;
        this.low--;
        if (this.fleeing) {
            this.fleeing = false;
            if (this.refuge != null) {
                this.dropRods();
                this.moves.start(Move.BLINK);
                this.cloak.beginJump();
                // Nothing tells where it goes if nobody can see it.
                if (!this.cloak.isVeiled()) Arc.strike(level, Combat.center(this), this.refuge.at.add(0, this.getBbHeight() / 2, 0), Arc.VANISH, 2, 9);
                this.playSound(Content.ELECTRUM_BLINK.get(), 1.6F, 1);
            }
        }
        if (!this.moves.is(Move.SNARE)) this.out.removeIf(rod -> {
            if (!rod.isRemoved()) return false;
            // It has got lost on its way.
            if (!rod.isSilver() && this.isSpecial(rod.slot()) && (this.refuge == null || this.refuge.slot != rod.slot())) this.mark(rod.slot(), REGROW);
            return true;
        });
        if (this.refuge == null) return;
        // It takes a while until all the entities of a part of the world are there.
        this.missing = this.hidden(level) != null ? 0 : this.missing + 1;
        boolean gone = this.missing > (level.areEntitiesLoaded(ChunkPos.asLong(BlockPos.containing(this.refuge.at))) ? 40 : 400);
        if (gone || this.refuge.at.distanceToSqr(this.position()) > TOO_FAR * TOO_FAR) {
            this.mark(this.refuge.slot, REGROW);
            this.refuge = null;
            this.missing = 0;
            return;
        }
        // Once it is all over it fetches it.
        this.peace = this.getTarget() != null ? 0 : this.peace + 1;
        if (this.peace == PEACE && this.hidden(level) instanceof ElectrumRod rod) rod.comeHome();
    }

    @Override
    public void knockback(double strength, double x, double z) {
        if (!this.fleeing) super.knockback(strength, x, z);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && this.level() instanceof ServerLevel level) {
            this.dropRods();
            ElectrumRod rod = this.hidden(level);
            if (rod != null) rod.crumble();
        }
        super.remove(reason);
    }

    // Looks and sounds

    void arrive(int rod, Vec3 at, Quaternionf turn) {
        this.arrivals[rod] = new Rods.Arrival(at, turn, this.tickCount);
    }

    /** Where this rod has just come from, if it still is on its last bit of the way. */
    @Nullable
    public Rods.Arrival arrival(int rod) {
        Rods.Arrival arrival = this.arrivals[rod];
        if (arrival != null && this.tickCount - arrival.since() > Rods.ARRIVAL) arrival = this.arrivals[rod] = null;
        return arrival;
    }

    /** It does not slide over there. */
    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        if (Arc.jumps(this, x, y, z)) steps = 1;
        super.lerpTo(x, y, z, yRot, xRot, steps);
    }

    /** It gives itself away soon enough. */
    @Override
    @Nullable
    protected SoundEvent getAmbientSound() {
        return this.low > 0 ? null : super.getAmbientSound();
    }

    @Override
    protected float spinSpeed() {
        return this.moves.is(Move.SNARE) && this.moves.phase() == 3 ? 1 + 1.6F * Mth.clamp(this.moves.ticks() / (float) CHARGE, 0, 1) : 1;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return super.getBoundingBoxForCulling().inflate(0.6);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("HideRest", Math.max(this.hideRest, 0));
        if (this.refuge == null) return;
        CompoundTag entry = new CompoundTag();
        entry.putUUID("Rod", this.refuge.rod);
        entry.putByte("Slot", (byte) this.refuge.slot);
        entry.putDouble("X", this.refuge.at.x);
        entry.putDouble("Y", this.refuge.at.y);
        entry.putDouble("Z", this.refuge.at.z);
        tag.put("Refuge", entry);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.hideRest = tag.getInt("HideRest");
        CompoundTag entry = tag.getCompound("Refuge");
        int slot = entry.getByte("Slot");
        if (!entry.hasUUID("Rod") || slot < 0 || slot >= RODS) return;
        this.refuge = new Refuge(entry.getUUID("Rod"), slot, new Vec3(entry.getDouble("X"), entry.getDouble("Y"), entry.getDouble("Z")));
        this.mark(slot, 0);
    }
}
