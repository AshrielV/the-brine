package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Bond;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** A glow in front of the nozzle for as long as there is a signal, which does something to the friends of its owner who stand in it. It is larger if it is fueled. */
public abstract class Aura extends PrismPower {
    /** All that it fills. */
    public static final AABB SMALL = new AABB(0, 3, 0, 1, 5, 1), LARGE = new AABB(-1, 3, -1, 2, 6, 2);
    private static final int LOOK = 10;
    private static final double RANGE = 15;

    private final Friends friends = new Friends();
    private Set<UUID> inside = new HashSet<>();
    // Only on clients.
    private final Fade shown = new Fade(0.08F, 0), wide = new Fade(0.08F, 0);

    protected Aura(Pylon pylon) {
        super(pylon);
    }

    void setCircle(Friends.Circle circle) {
        this.friends.set(circle);
    }

    /** One of them, this many times as large. It always starts right in front of the nozzle. */
    public static AABB box(AABB usual, double swell) {
        double half = usual.getXsize() / 2 * swell;
        return new AABB(0.5 - half, usual.minY, 0.5 - half, 0.5 + half, usual.minY + usual.getYsize() * swell, 0.5 + half);
    }

    /** What it really fills. */
    private AABB field(boolean fueled) {
        return box(fueled ? LARGE : SMALL, this.swell());
    }

    /** It begins to glow. */
    protected void begin(ServerLevel level, Vec3 middle) {
    }

    /** Every tick for each of those who are in there. */
    protected abstract void touch(ServerLevel level, LivingEntity one, boolean fueled, boolean isNew);

    /** What floats around in there. */
    protected abstract ParticleOptions mote(RandomSource random);

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        Vec3 middle = this.ahead(level, 1);
        Blaze self = this.self(level, Blaze.class, middle);
        // Without an owner it is nobody's friend.
        if (self == null || Bond.of(self) == null) return false;
        if ((level.getGameTime() + this.pos().hashCode()) % LOOK == 0) this.friends.learn(level, self, middle, RANGE * this.swell());
        if (!this.isSignaled()) return this.pause(level, true);
        if (this.ticks < 0) {
            this.spread();
            this.begin(level, middle);
        }
        this.ticks++;
        AABB aura = this.field(fueled);
        Set<UUID> before = this.inside;
        this.inside = new HashSet<>();
        for (LivingEntity one : level.getEntitiesOfClass(LivingEntity.class, new AABB(middle, middle).inflate(4 * this.swell()), one -> this.friends.include(self, one))) {
            Vec3 at = this.mount().placeBack(this.inside(level, Combat.center(one)));
            // A ship may be tilted, so this is not exact, but nobody can see that.
            if (!aura.inflate(one.getBbWidth() / 2, one.getBbHeight() / 2, one.getBbWidth() / 2).contains(at)) continue;
            this.inside.add(one.getUUID());
            this.touch(level, one, fueled, !before.contains(one.getUUID()));
        }
        return true;
    }

    @Override
    public boolean pause(ServerLevel level, boolean free) {
        this.inside.clear();
        return super.pause(level, free);
    }

    // Looks

    /** From 0 to 1. */
    public float shown(float partialTick) {
        return this.shown.get(partialTick);
    }

    /** From 0 for the small one to 1 for the large one. */
    public float wide(float partialTick) {
        return this.wide.get(partialTick);
    }

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        this.writeTicks(buffer);
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        this.readTicks(buffer);
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        this.shown.tick(this.ticks >= 0 ? 1 : 0);
        this.wide.tick(fueled ? 1 : 0);
        Level level = this.pylonLevel();
        if (this.ticks < 0 || level == null) return;
        this.ticks++;
        RandomSource random = level.random;
        AABB aura = this.field(fueled);
        for (int i = 0; i < (fueled ? 3 : 1) * this.might(); i++) {
            Vec3 at = this.place(new Vec3(aura.minX + random.nextDouble() * aura.getXsize(), aura.minY + random.nextDouble() * aura.getYsize(), aura.minZ + random.nextDouble() * aura.getZsize())), way = this.way().scale(0.015);
            Vec3 real = SubLevels.outside(level, this.pos(), Vec3.atLowerCornerOf(this.pos()).add(at));
            ParticleOptions mote = this.mote(random);
            // What would be the speed of anything else is the color of a note.
            if (mote == ParticleTypes.NOTE) way = new Vec3(random.nextInt(25) / 24.0, 0, 0);
            level.addParticle(mote, real.x, real.y, real.z, way.x, way.y, way.z);
        }
    }

    @Override
    public AABB extent() {
        return this.mount().box(this.field(true).minmax(super.extent()));
    }
}
