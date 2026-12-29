package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A blaze that puts what it shoots into the air above its cage, one or several of them, and sends them off one after the other. */
public abstract class Volley extends Turret {
    protected static final double RANGE = 48;
    /** Ticks from one charge appearing to the next one, and how long each of them grows. */
    public static final int STAGGER = 4, GROWTH = 11;
    /** When the first one flies, and how long after that the next one. Nobody can be hurt again any sooner than that. */
    protected static final int SHOT = 20, GAP = 11;
    /** When it is done, and how long it takes a break. Free ones shoot once in 60 ticks as well, on average. */
    private static final int END = 34, REST = 25, STRONG_TAIL = 8, WAIT = 40, OPENING = 8;

    private boolean alert;
    /** How many it shoots in one go. */
    private int count = 1;
    /** How many it has shot already since it has begun. */
    private int fired;
    private Vec3 aim = new Vec3(0, 0, -1), aimO = this.aim, told = this.aim;
    private float look, lookO;
    // Only on servers.
    private int rest, waiting;

    protected Volley(Pylon pylon) {
        super(pylon);
    }

    // What they shoot with

    /** How many there are in the next go. */
    protected abstract int load(ServerLevel level, boolean fueled);

    /** Where it looks out from, in a pylon that stands on the ground. */
    protected abstract Vec3 middle();

    /** Where this one floats, seen from the corner of the block. */
    public abstract Vec3 spot(int shot, Vec3 aim);

    /** Another one appears. */
    protected abstract void appear(ServerLevel level, Vec3 at, int shot);

    /** It flies. */
    protected abstract void launch(ServerLevel level, Blaze self, LivingEntity target, Vec3 from, int shot);

    /** On clients: what is to see of it when it appears, flies, and is gone without having flown. */
    protected abstract void sparkle(int shot);

    protected abstract void burst(int shot);

    protected abstract void vanish(int shot);

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        Vec3 from = this.outside(level, this.place(this.middle()));
        Blaze self = this.self(level, Blaze.class, from);
        if (self == null) return false;
        this.look(level, from, RANGE);
        LivingEntity target = this.target();
        this.follow(target);
        if (this.alert != (target != null)) {
            this.alert = target != null;
            // The cage has to be open first.
            if (this.alert) this.rest = Math.max(this.rest, OPENING);
            this.spread();
        }
        if (target != null) this.point(level, Combat.center(target).subtract(from).normalize());
        if (this.rest > 0) this.rest--;
        if (this.ticks < 0) {
            if (target == null || this.rest > 0) return target != null;
            this.ticks = this.fired = this.waiting = 0;
            this.count = this.load(level, fueled);
            this.spread();
        } else if (this.isReady() && target == null) {
            // Somebody else may come.
            if (++this.waiting > WAIT) this.stop();
            return true;
        } else this.ticks++;
        if (this.ticks % STAGGER == 0 && this.ticks / STAGGER < this.count) this.appear(level, from, this.ticks / STAGGER);
        if (this.fired < this.count() && this.ticks == shot(this.fired) && target != null) this.shoot(level, self, target);
        if (this.ticks >= (this.count > 1 ? shot(this.count - 1) + STRONG_TAIL : END)) this.stop();
        return true;
    }

    private void shoot(ServerLevel level, Blaze self, LivingEntity target) {
        Vec3 from = this.outside(level, this.spot(this.fired, this.aim));
        this.launch(level, self, target, from, this.fired);
        this.fired++;
        this.spread();
    }

    private void stop() {
        this.ticks = -1;
        this.rest = this.count > 1 ? 0 : REST;
        this.spread();
    }

    private void point(ServerLevel level, Vec3 way) {
        this.aim = this.turnInside(level, way);
        if ((level.getGameTime() & 1) != 0 || this.aim.distanceToSqr(this.told) < 0.0004) return;
        this.told = this.aim;
        this.spread();
    }

    @Override
    public boolean pause(ServerLevel level, boolean free) {
        this.lookAway();
        if (this.alert || this.ticks >= 0) {
            this.alert = false;
            this.stop();
        }
        return false;
    }

    // When and where

    /** How many charges there are in one go. */
    public int count() {
        return this.count;
    }

    /** At which tick this one flies. */
    public static int shot(int charge) {
        return SHOT + charge * GAP;
    }

    /** Whether the next one only waits for somebody to be shot at. */
    private boolean isReady() {
        return this.fired < this.count() && this.ticks == shot(this.fired) - 1;
    }

    // What clients see

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeBoolean(this.alert);
        buffer.writeByte(this.count);
        this.writeTicks(buffer);
        buffer.writeByte(this.fired);
        buffer.writeVector3f(this.aim.toVector3f());
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        int before = this.ticks, gone = this.fired;
        this.alert = buffer.readBoolean();
        int count = buffer.readByte();
        this.readTicks(buffer);
        int fired = buffer.readByte();
        this.told = new Vec3(buffer.readVector3f());
        if (before >= 0) {
            if (this.ticks < 0) for (int i = gone; i < this.count; i++) this.vanish(i);
            else if (fired == gone + 1) this.burst(gone);
        }
        this.count = count;
        this.fired = fired;
    }

    /** @param back how fast it goes away from where it looks */
    protected void puff(int charge, ParticleOptions particle, int amount, double back) {
        Level level = this.pylonLevel();
        if (level == null || !level.isClientSide) return;
        Vec3 at = Vec3.atLowerCornerOf(this.pos()).add(this.spot(charge, this.aim)), way = this.aim.scale(-back);
        for (int i = 0; i < amount; i++) level.addParticle(particle, at.x, at.y + 0.1, at.z, way.x + level.random.nextGaussian() * 0.025, way.y + level.random.nextGaussian() * 0.025, way.z + level.random.nextGaussian() * 0.025);
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        this.lookO = this.look;
        this.look = Mth.approach(this.look, this.alert || this.ticks >= 0 ? 1 : 0, 0.1F);
        // Servers say when one flies.
        if (this.ticks >= 0 && !this.isReady()) this.ticks++;
        this.aimO = this.aim;
        this.aim = this.aim.lerp(this.told, 0.4);
        if (this.ticks < 0) return;
        for (int i = this.fired; i < this.count(); i++) if (this.ticks == i * STAGGER + 2) this.sparkle(i);
    }

    /** While it waits for somebody to shoot at, it goes no further. */
    @Override
    public float ticks(float partialTick) {
        return this.ticks >= 0 && this.isReady() ? this.ticks : super.ticks(partialTick);
    }

    public int fired() {
        return this.fired;
    }

    /** How much it looks at its target, and not wherever it looks when it is idle, from 0 to 1. */
    public float look(float partialTick) {
        return Mth.lerp(partialTick, this.lookO, this.look);
    }

    public Vec3 aim(float partialTick) {
        return this.aimO.lerp(this.aim, partialTick);
    }

    @Override
    public AABB extent() {
        return this.mount().box(new AABB(-0.5, 0, -0.5, 1.5, 2.3, 1.5));
    }
}
