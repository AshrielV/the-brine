package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

/** An ordinary blaze. For as long as there is a signal it throws the same fire charges as in its cage, two in a second. One that is fueled lets a single one grow in front of the nozzle until that is as large as that of a ghast. */
public final class ChargeThrower extends PrismPower {
    private static final String REST = "Rest";
    /** Ticks between two of the small ones, and between two of the large ones. */
    public static final int RATE = 10, RELOAD = 60;
    /** In ticks: when a large one is as large as it gets, when it flies off, and when the rods are back. */
    public static final int GROWN = 12, SHOT = 16, END = 28;
    /** Where the middle of the large one is while it grows. */
    public static final Vec3 PLACE = MUZZLE.add(0, 0.75, 0);

    /** Ticks until the next one, of either kind. */
    private int rest, shots;
    // Only on clients.
    private int sinceShot = 100;
    private boolean known;

    public ChargeThrower(Pylon pylon) {
        super(pylon);
    }

    @Override
    public double flight(double distance) {
        return PylonCharge.flight(distance);
    }

    @Override
    public int left() {
        return this.soon(this.rest);
    }

    @Override
    public int whole() {
        return this.soon(Math.max(this.rest, this.pylon().isFueled() ? RELOAD : RATE));
    }

    /** Only the large ones do, and it does not take much to stop these either. */
    @Override
    public boolean digs(ServerLevel level) {
        return this.pylon().isFueled() && EventHooks.canEntityGrief(level, this.self());
    }

    @Override
    public boolean breaks(Level level, BlockPos pos, BlockState state) {
        return super.breaks(level, pos, state) && bursts(state, GreatCharge.power(this.might()));
    }

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        Vec3 mouth = this.ahead(level, 0.3);
        Blaze self = this.self(level, Blaze.class, mouth);
        if (self == null) return false;
        this.rest = Math.max(this.rest - this.pace(), 0);
        if (this.ticks >= 0) this.grow(level, self);
        else if (this.isSignaled() && this.rest <= 0) {
            if (fueled) {
                this.ticks = 0;
                this.rest = RELOAD;
                this.spread();
                play(level, mouth, SoundEvents.FIRECHARGE_USE, 1.2F, 0.6F);
            } else this.toss(level, self, mouth);
        }
        return true;
    }

    private void toss(ServerLevel level, Blaze self, Vec3 mouth) {
        this.rest = RATE;
        level.addFreshEntity(new PylonCharge(self, mouth, this.aim(level), this.might()));
        play(level, mouth, SoundEvents.BLAZE_SHOOT, 1.4F, 0.9F + level.random.nextFloat() * 0.25F);
        this.shots++;
        this.spread();
    }

    private void grow(ServerLevel level, Blaze self) {
        int before = this.ticks;
        this.ticks += this.pace();
        if (before < SHOT && this.ticks >= SHOT) {
            Vec3 at = this.ahead(level, PLACE.y - MUZZLE.y);
            level.addFreshEntity(new GreatCharge(self, at, this.aim(level), this.might()));
            play(level, at, SoundEvents.GHAST_SHOOT, 2, 0.8F + level.random.nextFloat() * 0.15F);
        }
        if (this.ticks < END) return;
        this.ticks = -1;
        this.spread();
    }

    // Looks

    /** Ticks since it has thrown a small one, and how many that were. */
    public float sinceShot(float partialTick) {
        return this.sinceShot + partialTick;
    }

    public int shots() {
        return this.shots;
    }

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        this.writeTicks(buffer);
        buffer.writeVarInt(this.shots);
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        this.readTicks(buffer);
        int shots = buffer.readVarInt();
        if (shots > this.shots && this.known) this.sinceShot = 0;
        this.shots = shots;
        this.known = true;
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        if (this.sinceShot < 100) this.sinceShot++;
        int before = this.ticks;
        if (this.ticks >= 0) this.ticks += this.pace();
        boolean shoots = before < SHOT && this.ticks >= SHOT;
        Level level = this.pylonLevel();
        if (level == null) return;
        // It draws them in from all around the nozzle, and they burst out of it afterwards.
        if (this.ticks > 0 && this.ticks < GROWN) for (int i = 0; i < 3; i++) {
            Vec3 off = new Vec3(level.random.nextGaussian(), level.random.nextGaussian() * 0.6, level.random.nextGaussian()).normalize();
            this.puff(level, PLACE.add(off.scale(1.3)), off.scale(-0.11));
        }
        if (this.sinceShot == 1 || shoots) for (int i = 0; i < (shoots ? 22 : 5); i++) {
            Vec3 off = new Vec3(level.random.nextGaussian() * 0.06, 0.04 + level.random.nextDouble() * 0.12, level.random.nextGaussian() * 0.06);
            this.puff(level, MUZZLE.add(0, 0.15, 0), shoots ? off.scale(1.8) : off);
        }
    }

    private void puff(Level level, Vec3 at, Vec3 movement) {
        Vec3 corner = Vec3.atLowerCornerOf(this.pos()), from = SubLevels.outside(level, this.pos(), corner.add(this.place(at))), way = SubLevels.outside(level, this.pos(), corner.add(this.place(at.add(movement)))).subtract(from);
        level.addParticle(ParticleTypes.FLAME, from.x, from.y, from.z, way.x, way.y, way.z);
    }

    @Override
    public AABB extent() {
        return this.mount().box(new AABB(-1, 0, -1, 2, 6, 2).inflate(bulk(this.might()) - 1));
    }

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt(REST, this.rest);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        this.rest = tag.getInt(REST);
    }
}
