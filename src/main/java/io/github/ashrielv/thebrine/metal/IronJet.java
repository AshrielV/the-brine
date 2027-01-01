package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Config;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.api.Tunable;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.compat.Thrust;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.prism.PrismEntity;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A long jet of fire for as long as there is a signal. It hurts like the breath of an iron blaze, and pushes the ship that it is on the other way.
 * The stronger the signal, the further it reaches, and the more it burns and pushes. One that is fueled is twice as strong. While it waits for a signal it builds up pressure, and lets go of all that at once when the signal comes.
 */
public final class IronJet extends PrismPower {
    private static final String CHARGE = "Charge";
    /** How far it reaches, and half the angle of it. */
    public static final double RANGE = 12, BURST_RANGE = 16;
    private static final double SPREAD = 0.15, BURST_SPREAD = 0.24;
    private static final float DAMAGE = 2;
    private static final int BURNS = 3;
    /** Ticks until there is no more room for pressure, how much of it gets lost in a tick without any fuel, and how little is not worth a blow. */
    public static final int FULL = 400;
    private static final int LEAK = 4, LEAST = 20, STEP = 10;
    /** It takes a short breath before it lets go of everything, in ticks. */
    public static final int BREATH = 7;

    /** How much pressure there is. Clients guess in between. */
    private int charge;
    /** How often it has let go of all that, and how much there was the last time. */
    private int bursts;
    private float strength;
    /** The signal that it blows with, from 1 to 15, which clients know as well. */
    private int force = Tunable.STRONGEST;
    /** Ticks until the blow, or 0 if there is none to come. */
    private int breath;
    // Only on clients.
    private int sinceBurst = 100;
    private float glow, glowO;

    public IronJet(Pylon pylon) {
        super(pylon);
    }

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        Vec3 mouth = this.ahead(level, 0), aim = this.aim(level);
        IronBlaze self = this.self(level, IronBlaze.class, mouth);
        if (self == null) return false;
        if (this.breath > 0) {
            // What counts is the strongest signal during that breath.
            this.force = Math.max(this.force, this.signal());
            if (--this.breath > 0) return true;
            this.burst(level, self, mouth, aim);
        } else if (this.isStruck() && this.charge >= LEAST) {
            this.stop();
            this.breath = BREATH;
            this.force = this.signal();
            play(level, mouth, Content.PRISM_BLOW.get(), 0.6F + 2.4F * this.charge / FULL, 1);
            return true;
        }
        if (!this.isSignaled()) {
            this.stop();
            this.build(level, mouth, fueled);
            return true;
        }
        this.charge = 0;
        if (this.force != this.signal()) {
            this.force = this.signal();
            this.spread();
        }
        if (this.ticks < 0) {
            this.spread();
            play(level, mouth, SoundEvents.FIRECHARGE_USE, 0.9F, fueled ? 0.6F : 0.9F);
        }
        this.ticks++;
        // The front of the fire needs a moment to get there.
        double front = Math.min(this.ticks * 1.5 + 1, RANGE * this.reach()) * this.might();
        if (this.ticks % 5 == 0) {
            Combat.cone(self, mouth, aim, front, SPREAD, one -> Combat.scorch(one, self, self, (fueled ? DAMAGE * 2 : DAMAGE) * this.share() * this.might(), BURNS));
            play(level, mouth, Content.IRON_BREATH.get(), 1.3F, (fueled ? 0.65F : 0.85F) + level.random.nextFloat() * 0.15F);
        }
        Thrust.push(level, this.pos(), this.mouth(), this.way().scale(-(fueled ? Config.PRISM_THRUST_FUELED : Config.PRISM_THRUST).get() * this.share() * this.might()));
        return true;
    }

    /** How much of its force the signal lets out. */
    public float share() {
        return this.force / (float) Tunable.STRONGEST;
    }

    /** The same for how far it gets. Even the weakest one leaves the nozzle. */
    private double reach() {
        return 0.2 + 0.8 * this.share();
    }

    private void stop() {
        if (this.ticks < 0) return;
        this.ticks = -1;
        this.spread();
    }

    private void build(ServerLevel level, Vec3 mouth, boolean fueled) {
        int before = this.charge;
        this.charge = this.chamber(level) instanceof PrismEntity prism && prism.isHeldBack() ? 0 : fueled ? Math.min(this.charge + this.pace(), FULL) : Math.max(this.charge - LEAK, 0);
        if (this.charge == before) return;
        if (this.charge / STEP != before / STEP) this.spread();
        // It gets louder in four steps.
        int quarter = this.charge * 4 / FULL;
        // With many of them there is no time for that.
        if (fueled && quarter > before * 4 / FULL && (quarter == 4 || this.pace() < 3)) play(level, mouth, quarter == 4 ? Content.IRON_CHARGE.get() : SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.9F, (0.55F + quarter * 0.12F) * this.tempo());
    }

    private void burst(ServerLevel level, IronBlaze self, Vec3 mouth, Vec3 aim) {
        this.strength = this.charge / (float) FULL;
        this.bursts++;
        this.charge = 0;
        Combat.cone(self, mouth, aim, BURST_RANGE * this.reach() * this.might(), BURST_SPREAD, one -> Combat.scorch(one, self, self, DAMAGE * 2 * this.share() * this.might(), BURNS));
        Thrust.strike(level, this.pos(), this.mouth(), this.way().scale(-Config.PRISM_BURST.get() * this.strength * this.share() * this.might()));
        this.spread();
    }

    /** What it has built up is gone when it goes back into its cage. */
    @Override
    public boolean pause(ServerLevel level, boolean free) {
        if (this.charge > 0) this.spread();
        this.charge = this.breath = 0;
        return super.pause(level, free);
    }

    // Looks

    /** From 0 to 1. */
    public float glow(float partialTick) {
        return Mth.lerp(partialTick, this.glowO, this.glow);
    }

    /** Ticks since it has let go of everything, and how much that was. */
    public float sinceBurst(float partialTick) {
        return this.sinceBurst + partialTick;
    }

    public float strength() {
        return this.strength;
    }

    @Override
    public boolean holdsStill() {
        return this.ticks >= 0;
    }

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        this.writeTicks(buffer);
        buffer.writeVarInt(this.charge);
        buffer.writeVarInt(this.bursts);
        buffer.writeFloat(this.strength);
        buffer.writeByte(this.force);
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        this.readTicks(buffer);
        this.charge = buffer.readVarInt();
        int bursts = buffer.readVarInt();
        this.strength = buffer.readFloat();
        this.force = buffer.readByte();
        // The first thing that clients hear of it is nothing new.
        if (bursts > this.bursts && this.known) this.sinceBurst = -1;
        this.bursts = bursts;
        this.known = true;
    }

    /** On clients, whether they have heard of it before. */
    private boolean known;

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        if (this.sinceBurst < 100) this.sinceBurst++;
        this.glowO = this.glow;
        this.glow = Mth.approach(this.glow, this.charge / (float) FULL, this.charge == 0 ? 0.2F : 0.02F * this.pace());
        Level level = this.pylonLevel();
        if (level == null) return;
        double swell = this.swell(), share = 0.35 + 0.65 * this.share();
        if (this.ticks >= 0) {
            this.ticks++;
            this.blow(level, RANGE * this.reach() * this.might(), SPREAD, (int) ((fueled ? 34 : 24) * swell * share), (float) ((fueled ? 1.25F : 1) * swell * share));
        }
        if (this.sinceBurst < 5) this.blow(level, BURST_RANGE * this.reach() * this.might(), BURST_SPREAD, (int) ((30 + 60 * this.strength) * swell * share), (float) (1.7F * swell * share));
    }

    /** What the fire looks like. It flies through the world, not along with the ship. */
    private void blow(Level level, double range, double spread, int count, float size) {
        RandomSource random = level.random;
        Vec3 corner = Vec3.atLowerCornerOf(this.pos()), from = SubLevels.outside(level, this.pos(), corner.add(this.place(MUZZLE.subtract(0, 0.15, 0))));
        Vec3 aim = SubLevels.outside(level, this.pos(), corner.add(this.place(MUZZLE.add(0, 1, 0)))).subtract(SubLevels.outside(level, this.pos(), corner.add(this.place(MUZZLE)))).normalize();
        for (int i = 0; i < count; i++) {
            Vec3 way = aim.add(random.nextGaussian() * spread * 0.42, random.nextGaussian() * spread * 0.42, random.nextGaussian() * spread * 0.42).normalize();
            double speed = range / 11 * (0.8 + random.nextDouble() * 0.4);
            Vec3 at = from.add(way.scale(random.nextDouble() * speed));
            level.addParticle(new Glint(Content.FIRE_BREATH.get(), Metal.IRON.flame, 0xFFF6DC, size), true, at.x, at.y, at.z, way.x * speed, way.y * speed, way.z * speed);
        }
    }

    @Override
    public AABB extent() {
        return this.mount().box(new AABB(-2, 0, -2, 3, 3 + RANGE * this.might(), 3));
    }

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt(CHARGE, this.charge);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        this.charge = tag.getInt(CHARGE);
    }
}
