package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Bond;
import io.github.ashrielv.thebrine.pet.Mount;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.pet.PylonJob;
import io.github.ashrielv.thebrine.pet.Soul;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * A blaze that does something to those around its pylon. A stand-in of it, which is not in the world, takes the blame for all of that.
 * It deals with where things really are, also if one of both is on a sub-level of Sable.
 */
public abstract class CagedBlaze implements PylonJob {
    /** Ticks in which whatever it was doing fades away when it has to stop in the middle of it. */
    private static final int FADE = 9;

    /** Ticks until it forgets whom it was told to be after. */
    private static final int MARKED = 20;
    private final Pylon pylon;
    private Set<UUID> marked = Set.of();
    private long markedUntil;
    @Nullable
    private Blaze self;
    /** Since when it has been at it, or -1. */
    protected int ticks = -1;
    private boolean news;
    // Only on clients: at which tick it has stopped, and how many are left until that is forgotten.
    private float stopped;
    private int fading;

    protected CagedBlaze(Pylon pylon) {
        this.pylon = pylon;
    }

    // The stand-in

    /** @param eyes where it looks out from */
    @Nullable
    protected <T extends Blaze> T self(ServerLevel level, Class<T> type, Vec3 eyes) {
        if (this.self == null || this.self.level() != level) {
            Soul soul = this.pylon.soul();
            this.self = soul == null ? null : soul.create(level);
            if (this.self == null) return null;
            this.self.setInvulnerable(true);
            this.introduce(this.self);
            // It sides with whoever has put it there, no matter whose it is.
            if (this.pylon.placer() != null) this.self.setData(Content.BOND, new Bond(this.pylon.placer(), Bond.Order.STAY, this.pos(), 0, Optional.empty()));
        }
        Bond.mark(this.self, level.getGameTime() <= this.markedUntil ? this.marked : Set.of());
        this.self.setPos(eyes.x, eyes.y - this.self.getEyeHeight(), eyes.z);
        return type.isInstance(this.self) ? type.cast(this.self) : null;
    }

    /** For now it is after these players, even if one of them is whoever has put it there. */
    public void mark(ServerLevel level, Set<UUID> players) {
        this.marked = players;
        this.markedUntil = level.getGameTime() + MARKED;
    }

    @Nullable
    protected Blaze self() {
        return this.self;
    }

    /** There is a new stand-in. */
    protected void introduce(Blaze self) {
    }

    // Where things are

    public Pylon pylon() {
        return this.pylon;
    }

    protected BlockPos pos() {
        return this.pylon.pos();
    }

    /** Who has put its pylon there. */
    @Nullable
    protected UUID placer() {
        return this.pylon.placer();
    }

    @Nullable
    protected Level pylonLevel() {
        return this.pylon.level();
    }

    protected Mount mount() {
        return this.pylon.mount();
    }

    /** From a place in a pylon that stands on the ground to one in this pylon, both seen from the corner of the block. */
    public Vec3 place(Vec3 at) {
        return this.mount().place(at);
    }

    /** From a place seen from the corner of the block to a real one. */
    protected Vec3 outside(ServerLevel level, Vec3 at) {
        return SubLevels.outside(level, this.pos(), Vec3.atLowerCornerOf(this.pos()).add(at));
    }

    protected Vec3 inside(ServerLevel level, Vec3 at) {
        return SubLevels.inside(level, this.pos(), at).subtract(Vec3.atLowerCornerOf(this.pos()));
    }

    protected Vec3 turnInside(ServerLevel level, Vec3 direction) {
        return SubLevels.turnInside(level, this.pos(), direction);
    }

    @SuppressWarnings("deprecation")
    protected boolean sees(ServerLevel level, Vec3 from, Vec3 to) {
        // Looking at a chunk that is not there would load it.
        if (!level.hasChunksAt(Mth.floor(Math.min(from.x, to.x)), Mth.floor(Math.min(from.z, to.z)), Mth.floor(Math.max(from.x, to.x)), Mth.floor(Math.max(from.z, to.z)))) return false;
        return this.self != null && Combat.isClear(this.self, from, to);
    }

    protected static void play(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, volume, pitch);
    }

    // News

    protected void spread() {
        this.news = true;
    }

    @Override
    public boolean takeNews() {
        boolean news = this.news;
        this.news = false;
        return news;
    }

    protected void writeTicks(RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(this.ticks + 1);
    }

    protected void readTicks(RegistryFriendlyByteBuf buffer) {
        int before = this.ticks;
        this.ticks = buffer.readVarInt() - 1;
        if (this.ticks >= 0) this.fading = 0;
        else if (before >= 0) {
            this.stopped = before;
            this.fading = FADE;
        }
    }

    @Override
    public void watch(boolean fueled) {
        if (this.fading > 0) this.fading--;
    }

    /** Since it has begun, or -1 if it does nothing. */
    public float ticks(float partialTick) {
        return this.ticks < 0 ? -1 : this.ticks + partialTick;
    }

    /** How much there still is to see of what it has just stopped to do, from 1 to 0, and at which tick that was. */
    public float fading(float partialTick) {
        return this.fading <= 0 ? 0 : (this.fading - partialTick) / FADE;
    }

    public float stopped() {
        return this.stopped;
    }
}
