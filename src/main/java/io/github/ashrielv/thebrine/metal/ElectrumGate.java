package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Config;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.Leap;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Bond;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import io.github.ashrielv.thebrine.compat.Road;

/**
 * Shoots lightning that takes everybody along who stands in front of the nozzle. If it is fueled and on a sub-level, all of that goes with the lightning.
 * One that is fueled and stands in the world takes along every sub-level that is at least partly in front of the nozzle, and everybody there as well. It needs the longer to recover the more all of that weighs.
 */
public final class ElectrumGate extends PrismPower {
    public static final double RANGE = 128;
    /** Where one has to stand. */
    public static final AABB GATE = Aura.LARGE;
    /** Ticks until it does that again by itself, and until it can. */
    public static final int PERIOD = 200, LEAST = 20;
    /** Ticks between two looks at how much the ship weighs. */
    private static final int WEIGH = 40;
    /** For how many ticks one can hear it coming: a swish before the bolt, and something that tears the sky before a whole ship goes. */
    public static final int SWISH = 4, TEAR = 19;

    private final Friends friends = new Friends();
    private boolean everyone = true;
    private final Recharge rest = new Recharge();
    private int shots;
    /** Ticks until it goes off, or 0 if it is not about to, and whether that is for whole ships. */
    private int coming;
    private boolean leaps;
    private Road road = new Road();
    // Only on clients.
    private int sinceShot = 100;
    private boolean known;
    private final Fade shown = new Fade(0.08F, 0);

    public ElectrumGate(Pylon pylon) {
        super(pylon);
    }

    /** Where one really has to stand. */
    private AABB gate() {
        return Aura.box(GATE, this.swell());
    }

    private double range() {
        return RANGE * this.might();
    }

    /** @param everyone whether it also takes those along who are no friends of its owner, and things */
    public void setEveryone(boolean everyone) {
        this.everyone = everyone;
    }

    /** Also while it is down in its cage: goggles say how long the next one would take. */
    @Override
    public void look(ServerLevel level, @Nullable BlockPos chamber) {
        super.look(level, chamber);
        if ((level.getGameTime() + this.pos().hashCode()) % WEIGH != 0) return;
        double mass = this.pylon().hasFuel() ? Leap.mass(level, this.ships(level)) : 0;
        if (this.rest.expect(mass > 0 ? rest(mass) : PERIOD, mass)) this.spread();
    }

    /** Ticks that it needs after it has moved that much. This is never quite the same as the usual time, as nothing shortens it. */
    private static int rest(double mass) {
        int ticks = Math.max((int) (mass * Config.PRISM_TELEPORT_COOLDOWN.get() * 20), LEAST * 2);
        return ticks == PERIOD ? PERIOD + 1 : ticks;
    }

    /** A block of each sub-level that it takes along with fuel: the one that it is on itself, or else all that are in front of it. */
    private List<BlockPos> ships(ServerLevel level) {
        return SubLevels.isOn(level, this.pos()) ? List.of(this.pos()) : Leap.touching(level, this.mount().box(this.gate()).move(this.pos()));
    }

    @Override
    public int left() {
        return this.soon(this.rest.left());
    }

    @Override
    public int whole() {
        return this.soon(this.rest.whole());
    }

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        Vec3 mouth = this.ahead(level, 0.2);
        ElectrumBlaze self = this.self(level, ElectrumBlaze.class, mouth);
        if (self == null) return false;
        if (this.ticks++ < 0) this.spread();
        if (Bond.of(self) != null && this.ticks % 10 == 0) this.friends.learn(level, self, mouth, 15);
        this.rest.tick(this.pace());
        if (this.coming > 0) {
            if (this.leaps && this.coming % 4 == 3) this.crackle(level, mouth);
            boolean open = this.road.isOpen(level, this.leaps ? Leap.bounds(level, this.ships(level)) : List.of(new AABB(mouth, mouth)), this.aim(level), this.range());
            // It holds its breath until the world is there.
            if (this.coming == 1 && !open) {
                if (this.ticks % 4 == 0) this.crackle(level, mouth);
                if (this.ticks % 12 == 0) play(level, mouth, Content.ELECTRUM_CRACKLE.get(), 1, 0.9F);
                return true;
            }
            if (--this.coming > 0) return true;
            // They may have moved on in the meantime.
            List<BlockPos> ships = this.leaps ? this.ships(level) : List.of();
            this.rest.begin(ships.isEmpty() ? this.shoot(level, self, mouth) : this.leap(level, self, mouth, ships));
            if (ships.isEmpty()) this.rest.skip(SWISH);
            this.shots++;
            this.spread();
            return true;
        }
        boolean ready = this.rest.left() <= 0 || this.isStruck() && this.isQuick() && !(fueled && SubLevels.isOn(level, this.pos()));
        if (!this.isSignaled() || !ready) return true;
        List<BlockPos> ships = fueled ? this.ships(level) : List.of();
        boolean leaps = !ships.isEmpty();
        if (leaps && Leap.reach(level, ships, this.aim(level), this.range()) < 1) {
            // There is something right in front of them.
            play(level, mouth, Content.ELECTRUM_CRACKLE.get(), 1.4F, 0.7F);
            level.sendParticles(Glint.spark(Metal.ELECTRUM, 1), mouth.x, mouth.y, mouth.z, 20, 0.3, 0.3, 0.3, 0.3);
            this.rest.begin(LEAST * 2);
            this.spread();
            return true;
        }
        this.leaps = leaps;
        this.coming = leaps ? TEAR : SWISH;
        this.road = new Road();
        play(level, mouth, (leaps ? Content.PRISM_TEAR : Content.PRISM_SWISH).get(), leaps ? 5 : 2, 1);
        this.spread();
        return true;
    }

    /** Whether it does not have to wait for the end of its rest if there is a new signal. That is so unless it has moved a ship before. */
    private boolean isQuick() {
        return this.rest.whole() == PERIOD && this.rest.left() <= PERIOD - LEAST;
    }

    /** The same on clients, for goggles. */
    public boolean canHurry() {
        return this.isQuick() && !(this.pylon().hasFuel() && SubLevels.isOn(this.pylon().level(), this.pos()));
    }

    /** Small arcs feel their way ahead before all of it goes there. */
    private void crackle(ServerLevel level, Vec3 mouth) {
        RandomSource random = level.random;
        Vec3 way = this.aim(level).scale(2 + (TEAR - this.coming) * 0.4), aside = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).scale(0.12 * way.length());
        Arc.strike(level, mouth, mouth.add(way).add(aside), 1, 2, 4);
    }

    /** Returns for how many ticks it has to rest. */
    private int shoot(ServerLevel level, ElectrumBlaze self, Vec3 mouth) {
        Vec3 aim = this.aim(level);
        HitResult hit = ray(level, mouth, aim, this.range(), ClipContext.Block.COLLIDER);
        Vec3 end = hit.getLocation();
        // Not into the ground, and not back through the prism either.
        double far = end.distanceTo(mouth);
        for (Entity one : this.crew(level, self)) send(level, one, mouth, aim, far);
        Arc.strike(level, mouth, end, 3, 4, 8);
        playAlong(level, mouth, end, Content.PRISM_WHIP.get(), 2.5F);
        return PERIOD;
    }

    private List<Entity> crew(ServerLevel level, ElectrumBlaze self) {
        return level.getEntities((Entity) null, new AABB(this.ahead(level, 1.5), this.ahead(level, 1.5)).inflate(4 * this.swell()), one -> this.takes(level, self, one));
    }

    /** @param from where the way begins */
    private static void send(ServerLevel level, Entity one, Vec3 from, Vec3 aim, double far) {
        Vec3 there = room(level, one, from, aim, far);
        if (there == null) return;
        Vec3 before = one.position().add(0, one.getBbHeight() / 2, 0);
        one.teleportTo(there.x, there.y, there.z);
        one.fallDistance = 0;
        level.sendParticles(Glint.glow(Metal.ELECTRUM, 0.8F), before.x, before.y, before.z, 14, 0.3, 0.5, 0.3, 0.05);
    }

    private boolean takes(ServerLevel level, ElectrumBlaze self, Entity one) {
        if (one.isPassenger() || one.isSpectator() || !one.isAlive() || one instanceof BlockAttachedEntity || one instanceof Barrier || SubLevels.isOn(level, one.blockPosition())) return false;
        if (!this.everyone && !(one instanceof LivingEntity living && Bond.of(self) != null && this.friends.include(self, living))) return false;
        Vec3 at = this.mount().placeBack(this.inside(level, one.position().add(0, one.getBbHeight() / 2, 0)));
        return this.gate().inflate(one.getBbWidth() / 2, one.getBbHeight() / 2, one.getBbWidth() / 2).contains(at);
    }

    /** Where this one fits at the end of the way, or null if there is nothing beyond the place in front of the nozzle. */
    @Nullable
    private static Vec3 room(ServerLevel level, Entity one, Vec3 from, Vec3 aim, double far) {
        for (double at = far; at > 3; at -= 0.25) {
            Vec3 middle = from.add(aim.scale(at)), feet = middle.subtract(0, one.getBbHeight() / 2, 0);
            AABB box = one.getDimensions(one.getPose()).makeBoundingBox(feet);
            if (level.noCollision(one, box)) return feet;
            // Someone who gets shot at the ground stands on it afterwards.
            for (int up = 1; up <= 4; up++) if (level.noCollision(one, box.move(0, up * 0.25, 0))) return feet.add(0, up * 0.25, 0);
        }
        return null;
    }

    private int leap(ServerLevel level, ElectrumBlaze self, Vec3 mouth, List<BlockPos> ships) {
        Vec3 aim = this.aim(level);
        double far = Leap.reach(level, ships, aim, this.range());
        int rest = rest(Leap.mass(level, ships));
        // Something may have got in its way at the last moment.
        if (far < 1) return LEAST * 2;
        List<AABB> before = new ArrayList<>(Leap.bounds(level, ships));
        Leap.go(level, ships, aim.scale(far));
        if (!SubLevels.isOn(level, this.pos())) {
            // Whoever is on board has gone with the ship. Those beside it go just as far, so that they are beside it again.
            for (Entity one : this.crew(level, self)) send(level, one, one.position().add(0, one.getBbHeight() / 2, 0), aim, far);
            Arc.strike(level, mouth, mouth.add(aim.scale(far)), 3, 4, 8);
        }
        for (AABB box : before) {
            Vec3 middle = box.getCenter();
            Flourish.show(level, Metal.ELECTRUM, middle, middle.add(aim.scale(far)), (float) Math.clamp(box.getSize() / 6, 0.5, 4), 16);
        }
        playAlong(level, mouth, mouth.add(aim.scale(far)), Content.PRISM_STREAK.get(), 8);
        return rest;
    }

    /** It also recovers down in its cage. */
    @Override
    public boolean pause(ServerLevel level, boolean free) {
        this.rest.tick(this.pace());
        this.coming = 0;
        return super.pause(level, free);
    }

    // Looks

    /** From 0 to 1, whether one can go with it. */
    public float shown(float partialTick) {
        return this.shown.get(partialTick);
    }

    /** From 0 to 1, how much it has recovered. */
    public float ready(float partialTick) {
        return this.rest.ready(partialTick);
    }

    public Recharge recharge() {
        return this.rest;
    }

    public float sinceShot(float partialTick) {
        return this.sinceShot + partialTick;
    }

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        this.writeTicks(buffer);
        this.rest.write(buffer);
        buffer.writeVarInt(this.shots);
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        this.readTicks(buffer);
        this.rest.read(buffer);
        int shots = buffer.readVarInt();
        if (shots > this.shots && this.known) this.sinceShot = 0;
        this.shots = shots;
        this.known = true;
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        if (this.sinceShot < 100) this.sinceShot++;
        this.rest.tick(this.pace());
        this.shown.tick(this.ticks >= 0 ? 1 : 0);
        if (this.ticks >= 0) this.ticks++;
    }

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        this.rest.save(tag);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        this.rest.load(tag);
    }

    @Override
    public AABB extent() {
        return this.mount().box(this.gate().minmax(super.extent()).inflate(0.5));
    }
}
