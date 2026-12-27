package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import java.util.UUID;

/**
 * The rods that a bronze Flicker has from tin ones: up to two crosses, one on each side. They stop what comes from there, also while it is
 * busy with something else, fly like its own one, and make its arm longer. Unlike that they break, and then their rods have to roll back to it.
 */
public final class Spares {
    public static final int CROSSES = 2, RODS = CROSSES * 2;
    /** Ticks for which it swings one back before it throws that. */
    public static final int WINDUP = 5;
    /** Told to clients, together with the number of the cross. */
    private static final byte RING = 101, DRAW = 104;
    /** How much damage one stops until it breaks. */
    static final float STRENGTH = 8;
    private static final int PERIOD = 24, BETWEEN = 14;
    private static final double RANGE = 12;
    // Of the synced number, for each cross: which of its two rods are there, whether it is on its way, and what those two look like.
    private static final int BITS = 13, OUT = 4;

    private final BronzeFlicker flicker;
    private final EntityDataAccessor<Integer> data;
    /** For each rod: whose it was, and itself while it is on its way here. */
    private final UUID[] tins = new UUID[RODS], coming = new UUID[RODS];
    private final float[] strength = {STRENGTH, STRENGTH};
    private final int[] rest = new int[CROSSES], draws = new int[CROSSES];
    private final BronzeCross[] thrown = new BronzeCross[CROSSES];
    private int between;
    // Clients
    private final Fade[] rings = {new Fade(0.13F, 0), new Fade(0.13F, 0)};
    private final int[] drawnAt = {-100, -100};
    private final Rods.Arrival[] arrivals = new Rods.Arrival[RODS];

    Spares(BronzeFlicker flicker, EntityDataAccessor<Integer> data) {
        this.flicker = flicker;
        this.data = data;
    }

    // What there is

    private int bits(int cross) {
        return this.flicker.getEntityData().get(this.data) >> cross * BITS & (1 << BITS) - 1;
    }

    private void set(int cross, int bits) {
        int all = this.flicker.getEntityData().get(this.data), mask = (1 << BITS) - 1 << cross * BITS;
        this.flicker.getEntityData().set(this.data, all & ~mask | bits << cross * BITS);
    }

    /** Whether it has got this rod, 0 to 3. Two and two make a cross. */
    public boolean has(int rod) {
        return (this.bits(rod / 2) >> rod % 2 & 1) != 0;
    }

    /** Its place on the tin one, plus 16 if that is a blaze. */
    public int look(int rod) {
        return this.bits(rod / 2) >> 3 + rod % 2 * 5 & 31;
    }

    public boolean isOut(int cross) {
        return (this.bits(cross) & OUT) != 0;
    }

    private void setOut(int cross, boolean out) {
        this.set(cross, out ? this.bits(cross) | OUT : this.bits(cross) & ~OUT);
    }

    /** Whether it holds this one, ready for everything. */
    public boolean holds(int cross) {
        return (this.bits(cross) & 7) == 3;
    }

    public int held() {
        return (this.holds(0) ? 1 : 0) + (this.holds(1) ? 1 : 0);
    }

    // Where they come from

    /** The first one for which it still needs both rods, or -1. */
    int wanted() {
        for (int cross = 0; cross < CROSSES; cross++) {
            if ((this.bits(cross) & 7) == 0 && this.coming[cross * 2] == null && this.coming[cross * 2 + 1] == null) return cross;
        }
        return -1;
    }

    /** One is on its way. */
    void expect(TinRod rod) {
        this.coming[rod.seat()] = rod.getUUID();
    }

    boolean take(TinRod rod) {
        int seat = rod.seat(), cross = seat / 2, half = seat % 2;
        if (!rod.getUUID().equals(this.coming[seat])) return false;
        this.coming[seat] = null;
        this.tins[seat] = rod.masterId();
        int shift = 3 + half * 5;
        this.set(cross, this.bits(cross) & ~(31 << shift) | rod.look() << shift | 1 << half);
        this.flicker.playSound(Content.TIN_REJOIN.get(), 0.8F, 0.75F + half * 0.2F);
        if (this.holds(cross)) {
            this.strength[cross] = STRENGTH;
            this.flicker.level().broadcastEntityEvent(this.flicker, (byte) (RING + cross));
        }
        return true;
    }

    /** Whether the rod that this one has given away is still here, or on its way. */
    boolean keeps(ServerLevel level, Mob tin, int slot) {
        for (int seat = 0; seat < RODS; seat++) {
            if (this.has(seat) && tin.getUUID().equals(this.tins[seat]) && (this.look(seat) & 15) == slot) return true;
            if (this.coming[seat] != null && level.getEntity(this.coming[seat]) instanceof TinRod rod && tin.getUUID().equals(rod.masterId()) && rod.slot() == slot) return true;
        }
        return false;
    }

    void lose(TinRod rod) {
        if (rod.getUUID().equals(this.coming[rod.seat()])) this.coming[rod.seat()] = null;
    }

    /** Lets go of a rod, which goes back to this Flicker, or to whom it was from. */
    private void letGo(ServerLevel level, int seat, Vec3 from, Vec3 movement, boolean stays) {
        if (!this.has(seat)) return;
        UUID tin = this.tins[seat];
        int look = this.look(seat);
        this.set(seat / 2, this.bits(seat / 2) & ~(1 << seat % 2));
        this.tins[seat] = null;
        if (tin == null) return;
        TinRod rod = new TinRod(level, tin, look, from, movement, 12 + this.flicker.getRandom().nextInt(10));
        if (Bond.of(this.flicker) != null) rod.setData(Content.BOND, Bond.of(this.flicker));
        if (stays) {
            rod.lendTo(this.flicker, seat);
            this.expect(rod);
        } else rod.lendTo(null, 0);
        level.addFreshEntity(rod);
    }

    /** They all go back to where they came from. */
    void drop() {
        if (!(this.flicker.level() instanceof ServerLevel level)) return;
        for (int cross = 0; cross < CROSSES; cross++) {
            if (this.thrown[cross] != null) this.thrown[cross].discard();
            this.thrown[cross] = null;
            this.setOut(cross, false);
        }
        for (int seat = 0; seat < RODS; seat++) {
            double around = seat * Math.PI / 2 + 0.6;
            this.letGo(level, seat, Combat.center(this.flicker), new Vec3(Math.cos(around) * 0.2, 0.3, Math.sin(around) * 0.2), false);
            if (this.coming[seat] != null && level.getEntity(this.coming[seat]) instanceof TinRod rod) rod.lendTo(null, 0);
            this.coming[seat] = null;
        }
    }

    // As shields

    private Vec3 aside(int cross) {
        return Vec3.directionFromRotation(0, this.flicker.getYHeadRot() + (cross == 0 ? -90 : 90));
    }

    /** Where it holds one of them. */
    Vec3 grip(int cross) {
        return this.flicker.position().add(0, 0.75, 0).add(this.aside(cross).scale(0.6)).add(Vec3.directionFromRotation(0, this.flicker.getYHeadRot()).scale(0.2));
    }

    /** The cross that is in the way of this, or -1. Each covers its own side and what is ahead, so with both of them only its back is open. */
    int covering(DamageSource source) {
        Vec3 from = source.getSourcePosition();
        if (this.held() == 0 || from == null || source.is(DamageTypeTags.BYPASSES_SHIELD) || this.flicker.isDoused() || !this.flicker.isAlive()) return -1;
        Vec3 way = from.subtract(this.flicker.position()).multiply(1, 0, 1);
        way = way.lengthSqr() < 0.01 ? Vec3.directionFromRotation(0, this.flicker.getYHeadRot()) : way.normalize();
        double ahead = Vec3.directionFromRotation(0, this.flicker.getYHeadRot()).dot(way), most = -0.3;
        int best = -1;
        if (ahead < -0.6) return -1;
        for (int cross = 0; cross < CROSSES; cross++) {
            double side = this.aside(cross).dot(way);
            if (!this.holds(cross) || this.draws[cross] > 0 || side <= most) continue;
            most = side;
            best = cross;
        }
        return best;
    }

    /** Stops a blow with one of them, which that may not survive. */
    void stop(ServerLevel level, int cross, DamageSource source, float amount) {
        Vec3 at = this.grip(cross);
        level.broadcastEntityEvent(this.flicker, (byte) (RING + cross));
        level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 10, 0.12, 0.12, 0.12, 0.35);
        level.sendParticles(Glint.glow(Metal.TIN, 1.2F), at.x, at.y, at.z, 4, 0.1, 0.1, 0.1, 0.08);
        boolean breaks = source.getDirectEntity() instanceof LivingEntity attacker && attacker.canDisableShield();
        this.strength[cross] -= breaks ? STRENGTH : amount;
        if (this.strength[cross] > 0) {
            this.flicker.playSound(Content.BRONZE_CLANG.get(), 1.2F, 1.2F + this.flicker.getRandom().nextFloat() * 0.08F);
            return;
        }
        this.flicker.playSound(Content.TIN_SCATTER.get(), 1.2F, 1.15F);
        Vec3 out = this.aside(cross);
        for (int half = 0; half < 2; half++) {
            Vec3 way = out.yRot((half - 0.5F) * 1.5F).scale(0.3 + this.flicker.getRandom().nextDouble() * 0.15).add(0, 0.36 + half * 0.1, 0);
            this.letGo(level, cross * 2 + half, at, way, true);
        }
    }

    // As weapons

    /** Throws one of them if there still is something in front of it. */
    void fight(LivingEntity target, double distance, boolean sees) {
        if (!sees || distance > RANGE || distance < 1.6 || this.between > 0 || this.flicker.isDoused()) return;
        Move move = this.flicker.moves().current();
        if (move != Move.NONE && move != Move.PARRY && move != Move.TOSS) return;
        if (this.held() < 2 && this.flicker.isCrossOut()) return;
        int first = this.flicker.getRandom().nextInt(CROSSES);
        for (int i = 0; i < CROSSES; i++) {
            int cross = (first + i) % CROSSES;
            if (!this.holds(cross) || this.rest[cross] > 0 || this.draws[cross] > 0) continue;
            this.draws[cross] = WINDUP;
            this.between = BETWEEN;
            this.flicker.level().broadcastEntityEvent(this.flicker, (byte) (DRAW + cross));
            return;
        }
    }

    boolean owns(BronzeCross cross) {
        return cross == this.thrown[cross.number() - 1];
    }

    void caught(BronzeCross cross) {
        int number = cross.number() - 1;
        this.thrown[number] = null;
        this.setOut(number, false);
        this.rest[number] = PERIOD;
        this.flicker.playSound(Content.BRONZE_CATCH.get(), 0.7F, 1.2F + this.flicker.getRandom().nextFloat() * 0.1F);
    }

    /** Has to run in every tick on the server. */
    void tick(ServerLevel level) {
        this.between--;
        for (int cross = 0; cross < CROSSES; cross++) {
            this.rest[cross]--;
            if (this.thrown[cross] != null && this.thrown[cross].isRemoved()) {
                this.thrown[cross] = null;
                this.setOut(cross, false);
            }
            if (this.draws[cross] > 0 && --this.draws[cross] == 0) this.toss(level, cross);
            for (int half = 0; half < 2; half++) {
                int seat = cross * 2 + half, other = seat ^ 1;
                if (this.coming[seat] != null && this.flicker.tickCount % 20 == 0 && !(level.getEntity(this.coming[seat]) instanceof TinRod)) this.coming[seat] = null;
                // One alone is of no use.
                if (this.has(seat) && !this.has(other) && this.coming[other] == null) this.letGo(level, seat, this.grip(cross), new Vec3(0, 0.3, 0), false);
            }
        }
    }

    private void toss(ServerLevel level, int cross) {
        LivingEntity target = this.flicker.getTarget();
        if (target == null || !target.isAlive() || !this.holds(cross)) return;
        this.thrown[cross] = new BronzeCross(this.flicker, this.grip(cross), target, cross + 1, this.look(cross * 2) | this.look(cross * 2 + 1) << 5);
        this.setOut(cross, true);
        level.addFreshEntity(this.thrown[cross]);
        this.flicker.playSound(Content.BRONZE_THROW.get(), 0.9F, 1.2F + this.flicker.getRandom().nextFloat() * 0.12F);
    }

    // Clients

    void clientTick() {
        for (Fade ring : this.rings) ring.tick(0);
    }

    boolean handle(byte event) {
        for (int cross = 0; cross < CROSSES; cross++) {
            if (event == RING + cross) this.rings[cross].set(1);
            else if (event == DRAW + cross) this.drawnAt[cross] = this.flicker.tickCount;
            else continue;
            return true;
        }
        return false;
    }

    /** From 1 just after it has stopped something, down to 0. */
    public float ring(int cross, float partialTick) {
        return this.rings[cross].get(partialTick);
    }

    /** From 0 to 1, how far it has swung one back to throw it. */
    public float draw(int cross, float partialTick) {
        float ticks = this.flicker.tickCount - this.drawnAt[cross] + partialTick;
        return ticks < 0 || ticks > WINDUP + 3 ? 0 : Mth.clamp(ticks / WINDUP, 0, 1);
    }

    void arrive(int rod, Vec3 at, Quaternionf turn) {
        this.arrivals[rod] = new Rods.Arrival(at, turn, this.flicker.tickCount);
    }

    /** Where this rod was a moment ago, if it has just come. */
    @Nullable
    public Rods.Arrival arrival(int rod) {
        Rods.Arrival arrival = this.arrivals[rod];
        if (arrival != null && this.flicker.tickCount - arrival.since() > Rods.ARRIVAL) arrival = this.arrivals[rod] = null;
        return arrival;
    }

    // Saving

    void save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (int seat = 0; seat < RODS; seat++) {
            if (!this.has(seat) || this.tins[seat] == null) continue;
            CompoundTag entry = new CompoundTag();
            entry.putByte("Seat", (byte) seat);
            entry.putByte("Look", (byte) this.look(seat));
            entry.putUUID("Tin", this.tins[seat]);
            list.add(entry);
        }
        if (!list.isEmpty()) tag.put("SpareRods", list);
    }

    void load(CompoundTag tag) {
        for (Tag each : tag.getList("SpareRods", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) each;
            int seat = entry.getByte("Seat"), look = entry.getByte("Look") & 31;
            if (seat < 0 || seat >= RODS || !entry.hasUUID("Tin")) continue;
            this.tins[seat] = entry.getUUID("Tin");
            this.set(seat / 2, this.bits(seat / 2) | look << 3 + seat % 2 * 5 | 1 << seat % 2);
        }
    }
}
