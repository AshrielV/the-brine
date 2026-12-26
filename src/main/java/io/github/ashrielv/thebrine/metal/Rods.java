package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import java.util.UUID;
import java.util.function.Consumer;

/**
 * The rods of a tin Flicker or blaze. Each has its own place around the mob. It is either there, or out and about as a {@link TinRod},
 * or lost, until the mob heals and grows a new one.
 */
public final class Rods {
    /** Ticks after which it no longer waits for a rod. The rod itself is gone by then. */
    private static final int LOST = TinRod.LIFE + 40;
    /** How long the last bit of the way into its place takes a rod. */
    public static final int ARRIVAL = 9;
    /** How fast its head flies when it is knocked off. */
    private static final double FLING = 0.85;
    /** Of the synced number: which rods are there, and after those which one it is using. */
    private static final int ACTIVE = 12;

    /** Where a rod was when it stopped being an entity, on clients. */
    public record Arrival(Vec3 at, Quaternionf turn, int since) {
    }

    private final Mob mob;
    private final Moves moves;
    private final SynchedEntityData data;
    private final EntityDataAccessor<Integer> key;
    private final int count;
    private final UUID[] out;
    private final int[] outSince;
    private float mending;
    private int haste;
    private boolean frantic;
    // Clients
    private final Arrival[] arrivals;
    private final int[] grownAt;
    private int seen = -1;

    <T extends Mob & TinMob> Rods(T mob, EntityDataAccessor<Integer> key, int count) {
        this.mob = mob;
        this.moves = mob.moves();
        this.data = mob.getEntityData();
        this.key = key;
        this.count = count;
        this.out = new UUID[count];
        this.outSince = new int[count];
        this.arrivals = new Arrival[count];
        this.grownAt = new int[count];
    }

    // What there is

    public int count() {
        return this.count;
    }

    private int mask() {
        return this.data.get(this.key) & (1 << this.count) - 1;
    }

    public boolean has(int rod) {
        return (this.mask() >> rod & 1) != 0;
    }

    /** How many it has left. */
    public int left() {
        return Integer.bitCount(this.mask());
    }

    /** How badly off it is: 0 with all its rods, and 1 when it is down to the last one. */
    public float loss() {
        return Mth.clamp((this.count - this.left()) / (this.count - 1F), 0, 1);
    }

    /** The last one that it would throw, and never does. */
    public int keeper() {
        return 31 - Integer.numberOfLeadingZeros(Math.max(1, this.mask()));
    }

    /** The one that it is about to throw. */
    public int active() {
        return this.data.get(this.key) >> ACTIVE & 15;
    }

    void setActive(int rod) {
        this.data.set(this.key, this.mask() | rod << ACTIVE);
    }

    private void setPresent(int rod, boolean present) {
        int bits = this.data.get(this.key);
        this.data.set(this.key, present ? bits | 1 << rod : bits & ~(1 << rod));
    }

    /** The rod to throw next, or -1 if there is only the last one. The lowest ones go first. */
    int next(int after) {
        int keeper = this.keeper();
        for (int rod = after + 1; rod < keeper; rod++) if (this.has(rod)) return rod;
        return -1;
    }

    int outside() {
        int outside = 0;
        for (UUID id : this.out) if (id != null) outside++;
        return outside;
    }

    /** Down to its last rod. It takes a few more until it dares to fight again, if there are any on their way. */
    boolean isFrantic() {
        return this.frantic;
    }

    // Out and back

    /** Lets go of a rod. */
    TinRod launch(ServerLevel level, int rod, Vec3 from, Vec3 movement, float damage, int rest) {
        TinRod loose = new TinRod(this.mob, rod, from, movement, damage, rest);
        if (this.haste > 0) loose.hasten(this.haste);
        this.setPresent(rod, false);
        this.out[rod] = loose.getUUID();
        this.outSince[rod] = 0;
        level.addFreshEntity(loose);
        return loose;
    }

    /** One is back. Returns false if there is no place for it. */
    boolean rejoin(TinRod loose) {
        int rod = loose.slot();
        if (rod >= this.count || !loose.getUUID().equals(this.out[rod])) return false;
        this.out[rod] = null;
        this.setPresent(rod, true);
        // Only while it is in pieces does that bring it back to life.
        if (this.moves.is(Move.SCATTER)) this.mob.setHealth(Math.max(this.mob.getHealth(), Math.min(this.mob.getHealth() + this.share(), this.mob.getMaxHealth() / 2)));
        this.mob.playSound(Content.TIN_REJOIN.get(), 0.6F, 0.9F + 0.6F * this.left() / this.count);
        return true;
    }

    /** What one rod is worth: all of them together are half its health. */
    private float share() {
        return (this.mob.getMaxHealth() / 2 - 1) / (this.count - 1);
    }

    /** This one will not come back. */
    void lose(TinRod loose) {
        int rod = loose.slot();
        if (rod < this.count && loose.getUUID().equals(this.out[rod])) this.out[rod] = null;
    }

    void forEach(ServerLevel level, Consumer<TinRod> action) {
        for (UUID id : this.out) if (id != null && level.getEntity(id) instanceof TinRod loose && loose.isAlive()) action.accept(loose);
    }

    void hasten(ServerLevel level, int ticks) {
        this.haste = ticks;
        this.forEach(level, loose -> loose.hasten(ticks));
    }

    /** It has healed by this much, whether it needed it or not, and grows new rods from that. */
    void mend(float health) {
        if (this.mob.level().isClientSide || health <= 0 || !this.mob.isAlive()) return;
        this.mending += health;
        float price = this.mob.getMaxHealth() / (this.count - 1);
        while (this.mending >= price && this.grow()) this.mending -= price;
        if (this.lost() == 0) this.mending = 0;
    }

    private int lost() {
        return this.count - this.left() - this.outside();
    }

    /** Grows one of those that are gone for good. */
    boolean grow() {
        for (int rod = this.count - 1; rod >= 0; rod--) {
            if (this.has(rod) || this.out[rod] != null) continue;
            this.setPresent(rod, true);
            this.mob.playSound(Content.TIN_GROW.get(), 0.7F, 0.8F + 0.5F * this.left() / this.count);
            return true;
        }
        return false;
    }

    void tick(ServerLevel level) {
        this.haste--;
        for (int rod = 0; rod < this.count; rod++) if (this.out[rod] != null && ++this.outSince[rod] > LOST) this.out[rod] = null;
        int left = this.left();
        if (left <= 1) this.frantic = true;
        else if (left >= Math.min(1 + this.count / 4, left + this.outside())) this.frantic = false;
    }

    // To pieces

    /** Whether this was a blow that would have killed it, and has knocked it to pieces instead. It has to have rods to lose for that. */
    boolean shatter(DamageSource source) {
        if (!(this.mob.level() instanceof ServerLevel level) || this.mob.getHealth() > 0 || this.left() <= 1 || !isBlow(source)) return false;
        this.mob.setHealth(1);
        this.mob.getNavigation().stop();
        this.moves.start(Move.SCATTER);
        RandomSource random = this.mob.getRandom();
        Vec3 from = source.getSourcePosition(), away = from == null ? Vec3.ZERO : this.mob.position().subtract(from).multiply(1, 0, 1);
        away = away.lengthSqr() < 1.0E-4 ? this.mob.getLookAngle().multiply(-1, 0, -1).normalize() : away.normalize();
        int keeper = this.keeper(), others = this.left() - 1;
        double turn = random.nextDouble() * Mth.TWO_PI, middle = this.mob.getY(0.45);
        for (int rod = 0, i = 0; rod < keeper; rod++) {
            if (!this.has(rod)) continue;
            double around = turn + Mth.TWO_PI * (i++ + random.nextDouble() * 0.6) / others, force = 0.2 + random.nextDouble() * 0.2;
            Vec3 way = new Vec3(Math.cos(around), 0, Math.sin(around));
            this.launch(level, rod, new Vec3(this.mob.getX(), middle, this.mob.getZ()).add(way.scale(0.3)), way.scale(force).add(0, 0.28 + random.nextDouble() * 0.22, 0), 0, 3 + random.nextInt(8));
        }
        this.mob.setDeltaMovement(away.x * FLING, 0.42, away.z * FLING);
        this.mob.hasImpulse = true;
        this.mob.hurtMarked = true;
        level.sendParticles(Glint.flame(Metal.TIN, 1.1F), this.mob.getX(), this.mob.getY(0.6), this.mob.getZ(), 26, 0.25, 0.35, 0.25, 0.12);
        level.sendParticles(ParticleTypes.CRIT, this.mob.getX(), this.mob.getY(0.6), this.mob.getZ(), 14, 0.2, 0.3, 0.2, 0.35);
        this.mob.playSound(Content.TIN_SCATTER.get(), 1.3F, 1);
        return true;
    }

    private static boolean isBlow(DamageSource source) {
        return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && (source.getEntity() != null || source.getDirectEntity() != null || source.is(DamageTypeTags.IS_EXPLOSION));
    }

    /** It flies, lies there until everything is back that can come back, and gets up. Returns whether it is done. */
    boolean gather(ServerLevel level) {
        int ticks = this.moves.ticks();
        switch (this.moves.phase()) {
            case 0 -> {
                if (ticks >= 9 && (this.mob.onGround() || ticks > 30)) {
                    this.moves.nextPhase();
                    this.mob.playSound(Content.TIN_LAND.get(), 1, 0.7F);
                }
            }
            case 1 -> {
                if (this.outside() > 0 && ticks < LOST) return false;
                if (this.left() == 1) return true;
                this.moves.nextPhase();
                this.mob.playSound(Content.TIN_REFORM.get(), 1, 1);
                level.sendParticles(Glint.flame(Metal.TIN, 0.9F), this.mob.getX(), this.mob.getY(0.4), this.mob.getZ(), 18, 0.3, 0.2, 0.3, 0.05);
            }
            default -> {
                return ticks >= TinMob.RISE;
            }
        }
        return false;
    }

    /** How the ones that were thrown fly: in an arc, to where the target will be. */
    static Vec3 lob(Vec3 from, LivingEntity target, double spread, RandomSource random) {
        Vec3 to = target.getBoundingBox().getCenter().add(random.nextGaussian() * spread, random.nextGaussian() * spread * 0.5, random.nextGaussian() * spread);
        double ticks = Mth.clamp(to.subtract(from).horizontalDistance() / 0.62, 8, 28);
        Vec3 walked = target.position().subtract(target.xo, target.yo, target.zo).multiply(1, 0, 1), way = to.add(walked.scale(ticks * 0.6)).subtract(from);
        return new Vec3(way.x / ticks, way.y / ticks + TinRod.GRAVITY * (ticks - 1) / 2, way.z / ticks);
    }

    /** The mob is gone, or something else now. */
    void dismiss() {
        if (this.mob.level() instanceof ServerLevel level) this.forEach(level, TinRod::fallLimp);
    }

    // Clients

    /** Call this when the synced number has changed. */
    void check() {
        if (!this.mob.level().isClientSide) return;
        int mask = this.mask();
        for (int rod = 0; rod < this.count && this.seen >= 0; rod++) if ((mask & ~this.seen & 1 << rod) != 0) this.grownAt[rod] = this.mob.tickCount;
        this.seen = mask;
    }

    void arrive(int rod, Vec3 at, Quaternionf turn) {
        if (rod < this.count) this.arrivals[rod] = new Arrival(at, turn, this.mob.tickCount);
    }

    /** Where this rod has just come from, if it still is on its last bit of the way. */
    @Nullable
    public Arrival arrival(int rod) {
        Arrival arrival = this.arrivals[rod];
        if (arrival != null && this.mob.tickCount - arrival.since > ARRIVAL) arrival = this.arrivals[rod] = null;
        return arrival;
    }

    /** Ticks since it grew this rod. */
    public float grown(int rod, float partialTick) {
        return this.grownAt[rod] == 0 ? 100 : this.mob.tickCount - this.grownAt[rod] + partialTick;
    }

    // Saving

    void save(CompoundTag tag) {
        tag.putInt("Rods", this.mask());
        ListTag list = new ListTag();
        for (int rod = 0; rod < this.count; rod++) {
            if (this.out[rod] == null) continue;
            CompoundTag entry = new CompoundTag();
            entry.putByte("Slot", (byte) rod);
            entry.putUUID("Rod", this.out[rod]);
            entry.putInt("Since", this.outSince[rod]);
            list.add(entry);
        }
        tag.put("LooseRods", list);
    }

    void load(CompoundTag tag) {
        if (!tag.contains("Rods")) return;
        // It cannot hover on nothing.
        this.data.set(this.key, Math.max(1, tag.getInt("Rods") & (1 << this.count) - 1));
        for (Tag each : tag.getList("LooseRods", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) each;
            int rod = entry.getByte("Slot");
            if (rod < 0 || rod >= this.count || !entry.hasUUID("Rod")) continue;
            this.out[rod] = entry.getUUID("Rod");
            this.outSince[rod] = entry.getInt("Since");
        }
    }

    float damage() {
        return (float) this.mob.getAttributeValue(Attributes.ATTACK_DAMAGE);
    }
}
