package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Bond;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A glow in front of the nozzle for as long as there is a signal. Friends who stand in it get golden hearts, one half at a time, or all of them at once if it is fueled. */
public final class GoldAura extends PrismPower {
    /** All that it fills. */
    public static final AABB SMALL = new AABB(0, 3, 0, 1, 5, 1), LARGE = new AABB(-1, 3, -1, 2, 6, 2);
    /** In half hearts, as levels of absorption that hold as many: 4 for each. */
    private static final int LEVEL = 2, FUELED_LEVEL = 5;
    /** Ticks between two half hearts, how long they last, and how much of that has to be gone before it starts over. */
    private static final int PACE = 20, LASTING = 2400, WORN = 100, LOOK = 10;
    private static final double RANGE = 15;

    private final Friends friends = new Friends();
    // Only on clients.
    private final Fade shown = new Fade(0.08F, 0), wide = new Fade(0.08F, 0);

    public GoldAura(Pylon pylon) {
        super(pylon);
    }

    /** @param everyone whether it also helps those who are neither its owner nor a pet of theirs */
    public void setEveryone(boolean everyone) {
        this.friends.set(everyone ? Friends.Circle.EVERYONE : Friends.Circle.OWN);
    }

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        Vec3 middle = this.ahead(level, 1);
        GoldBlaze self = this.self(level, GoldBlaze.class, middle);
        // Without an owner it is nobody's friend.
        if (self == null || Bond.of(self) == null) return false;
        if ((level.getGameTime() + this.pos().hashCode()) % LOOK == 0) this.friends.learn(level, self, middle, RANGE);
        if (!this.isSignaled()) return this.pause(level, true);
        if (this.ticks < 0) {
            this.spread();
            play(level, middle, Content.GOLD_GATHER.get(), 1, 0.8F);
        }
        this.ticks++;
        AABB aura = fueled ? LARGE : SMALL;
        for (LivingEntity one : level.getEntitiesOfClass(LivingEntity.class, new AABB(middle, middle).inflate(4), one -> this.friends.include(self, one))) {
            Vec3 at = this.mount().placeBack(this.inside(level, Combat.center(one)));
            // A ship may be tilted, so this is not exact, but nobody can see that.
            if (aura.inflate(one.getBbWidth() / 2, one.getBbHeight() / 2, one.getBbWidth() / 2).contains(at)) this.gild(level, one, fueled);
        }
        return true;
    }

    /** The game fills them up at once whenever somebody gets that effect. */
    private void gild(ServerLevel level, LivingEntity one, boolean fueled) {
        int amplifier = fueled ? FUELED_LEVEL : LEVEL, most = 4 * (amplifier + 1);
        float before = one.getAbsorptionAmount();
        boolean more = before < most && (fueled || this.ticks % PACE == 0);
        MobEffectInstance now = one.getEffect(MobEffects.ABSORPTION);
        if (!more && (before < 1 || now == null || now.getAmplifier() > amplifier || now.getDuration() > LASTING - WORN)) return;
        one.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, LASTING, amplifier), this.self());
        float after = !more ? before : fueled ? most : Math.min(before + 1, most);
        one.setAbsorptionAmount(after);
        if (!more) return;
        level.sendParticles(Glint.glow(Metal.GOLD, 0.6F), one.getX(), one.getY(0.6), one.getZ(), fueled ? 24 : 4, one.getBbWidth() / 2, one.getBbHeight() / 4, one.getBbWidth() / 2, 0.02);
        if (fueled) play(level, Combat.center(one), Content.GOLD_BLESS.get(), 1, 1);
        else play(level, Combat.center(one), Content.GOLD_TETHER.get(), 0.5F, 0.9F + after / most * 0.6F);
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
        AABB aura = fueled ? LARGE : SMALL;
        for (int i = 0; i < (fueled ? 3 : 1); i++) {
            Vec3 at = this.place(new Vec3(aura.minX + random.nextDouble() * aura.getXsize(), aura.minY + random.nextDouble() * aura.getYsize(), aura.minZ + random.nextDouble() * aura.getZsize())), way = this.way().scale(0.015);
            Vec3 real = SubLevels.outside(level, this.pos(), Vec3.atLowerCornerOf(this.pos()).add(at));
            level.addParticle(Glint.glow(Metal.GOLD, 0.4F + random.nextFloat() * 0.3F), real.x, real.y, real.z, way.x, way.y, way.z);
        }
    }

    @Override
    public AABB extent() {
        return this.mount().box(LARGE.minmax(super.extent()));
    }
}
