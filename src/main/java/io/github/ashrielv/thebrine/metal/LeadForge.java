package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

/** With a signal its rods weld a large one in front of the nozzle, which flies off as soon as it glows. One that is fueled does not take that much care, and shoots small ones as fast as it can for as long as there is a signal. */
public final class LeadForge extends PrismPower {
    private static final String REST = "Rest";
    /** In ticks: when the rods are where they weld, when they are done with that, when it flies off, and when the rods are back. */
    /** For how long one can hear it, in ticks. */
    private static final int HEARD = 42;
    public static final int GATHERED = 10, WELDED = 34, SHOT = 40, END = 54;
    /** Ticks between two of the large ones, and how many small ones there are in a second. */
    private static final int RELOAD = 160, RATE = 3;
    /** Where the middle of the large one is while it is made. */
    public static final Vec3 ANVIL = MUZZLE.add(0, 1.1, 0);

    private int rest, shots;
    // Only on servers: how much of the next small one there is.
    private int feed;
    // Only on clients.
    private int sinceShot = 100, sinceWeld = 100, welded = -1;
    private boolean known;

    public LeadForge(Pylon pylon) {
        super(pylon);
    }

    /** The large one also takes a while until it is off. */
    @Override
    public double flight(double distance) {
        return this.pylon().isFueled() ? distance / LeadPin.SPEED : distance / LeadBolt.SPEED + (this.ticks < 0 ? 0 : this.soon(Math.max(SHOT - this.ticks, 0)));
    }

    /** The small ones only stick to whatever they hit. */
    @Override
    public boolean digs(ServerLevel level) {
        return !this.pylon().isFueled() && EventHooks.canEntityGrief(level, this.self());
    }

    @Override
    public boolean breaks(Level level, BlockPos pos, BlockState state) {
        return super.breaks(level, pos, state) && state.getDestroySpeed(level, pos) <= LeadBolt.HARDNESS * this.might();
    }

    @Override
    public int left() {
        return this.soon(this.ticks >= 0 && this.ticks < SHOT ? RELOAD - this.ticks : this.rest);
    }

    @Override
    public int whole() {
        return this.pylon().isFueled() ? 0 : this.soon(RELOAD);
    }

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        Vec3 mouth = this.ahead(level, 0.3);
        LeadBlaze self = this.self(level, LeadBlaze.class, mouth);
        if (self == null) return false;
        this.rest = Math.max(this.rest - this.pace(), 0);
        if (this.ticks >= 0) this.weld(level, self);
        else if (fueled) this.pin(level, self, mouth);
        else if (this.isSignaled() && this.rest <= 0) {
            this.ticks = 0;
            this.spread();
        }
        return true;
    }

    private void weld(ServerLevel level, LeadBlaze self) {
        int before = this.ticks;
        this.ticks += this.pace();
        Vec3 at = this.ahead(level, ANVIL.y - MUZZLE.y);
        if (before < SHOT && this.ticks >= SHOT) {
            level.addFreshEntity(new LeadBolt(self, at, this.aim(level), this.might()));
            play(level, at, Content.LEAD_HURL.get(), 1.8F, 0.6F);
            play(level, at, SoundEvents.FIRECHARGE_USE, 1.2F, 0.5F);
            this.rest = RELOAD - SHOT;
        }
        if (this.ticks < END) return;
        this.ticks = -1;
        this.spread();
    }

    private void pin(ServerLevel level, LeadBlaze self, Vec3 mouth) {
        if (!this.isSignaled()) {
            this.feed = 20 - RATE;
            return;
        }
        this.feed += RATE;
        if (this.feed < 20) return;
        this.feed -= 20;
        level.addFreshEntity(new LeadPin(self, mouth, this.aim(level), this.might()));
        play(level, mouth, Content.LEAD_SPIT.get(), 1, 1.1F + level.random.nextFloat() * 0.2F);
        this.shots++;
        this.spread();
    }

    /** The sparks, the last blow and all of that are in there already. */
    @Override
    @Nullable
    protected Hum hum(Level level, boolean fueled) {
        if (!this.pylon().ascent().isThere() || fueled || this.sinceWeld * this.tempo() > HEARD) return null;
        Vec3 core = this.core(level, MUZZLE);
        return new Hum(Content.PRISM_WELD.get(), 1.3F, this.sinceWeld, this.tempo(), core, core);
    }

    // Looks

    /** Ticks since it has shot a small one, and which of its rods it was. */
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
        // It is always heard from its beginning, and never any longer than the next one takes.
        this.sinceWeld = this.ticks >= 0 && (this.welded < 0 || this.ticks < this.welded) ? 0 : this.sinceWeld + 1;
        this.welded = this.ticks;
        super.watch(fueled);
        if (this.sinceShot < 100) this.sinceShot++;
        if (this.ticks < 0) return;
        this.ticks += this.pace();
        Level level = this.pylonLevel();
        if (level == null || this.ticks <= GATHERED || this.ticks >= WELDED) return;
        RandomSource random = level.random;
        for (int i = 0; i < 4; i++) {
            Vec3 at = this.place(ANVIL.add(random.nextGaussian() * 0.12, (random.nextDouble() - 0.5) * 1.3, random.nextGaussian() * 0.12)), real = SubLevels.outside(level, this.pos(), Vec3.atLowerCornerOf(this.pos()).add(at));
            level.addParticle(Glint.spark(Metal.IRON, 1), real.x, real.y, real.z, random.nextGaussian() * 0.12, random.nextDouble() * 0.12, random.nextGaussian() * 0.12);
        }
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
