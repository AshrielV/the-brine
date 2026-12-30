package io.github.ashrielv.thebrine.prism;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.util.Mth;

/**
 * How far the blaze of a pylon has got on its way up into the prism on top of that. First its cage opens, then a sleeve comes down around it, the rods fly up through the chamber one after the other and out of the burner,
 * the head follows them into the chamber, and at last the crystal in the nozzle lights up. On its way back all of that happens in reverse. Servers and clients count for themselves, and servers say which way it goes.
 */
public final class Ascent {
    private static final String TICKS = "Ascent", UP = "Rises";
    /** In ticks: when the cage is open, when the sleeve is down, when each of the rods sets out and how long it takes, when the head is on its way, and when the crystal shines. */
    public static final int CAGE = 7, SLEEVE = 18, FIRST_ROD = 12, NEXT_ROD = 3, ROD = 21, HEAD = 28, IN_CHAMBER = 42, LIT = 43, TOP = 52;
    private static final float QUARTER = Mth.HALF_PI, HASTE = 0.09F;

    private int ticks, before;
    private boolean up, news;
    // Only on clients: how far the rods are ahead of where they would be if they had always gone round at the same pace. They only fit through the burner where its holes are.
    private float drift, driftO;

    /** Every tick on servers. Hands over whether it should be up there. */
    public void go(boolean up) {
        if (up != this.up) {
            this.up = up;
            this.news = true;
        }
        this.move();
    }

    private void move() {
        this.before = this.ticks;
        this.ticks = Mth.clamp(this.ticks + (this.up ? 1 : -1), 0, TOP);
    }

    /** Home at once, as there is something else in its way. */
    public void cancel() {
        if (this.ticks == 0 && !this.up) return;
        this.ticks = this.before = 0;
        this.up = false;
        this.news = true;
    }

    /**
     * Every tick on clients.
     *
     * @param still whether its rods have to keep their places for some other reason
     * @param spin  how far they would have gone round without any of this, and by how much more every tick
     */
    public void watch(boolean still, float spin, float pace) {
        this.move();
        this.driftO = this.drift;
        if (this.ticks == 0 || !still && this.up && this.ticks > IN_CHAMBER) return;
        float now = spin + this.drift, hole = Math.round(now / QUARTER) * QUARTER;
        this.drift += Mth.clamp(hole - now, -HASTE, HASTE) - pace;
    }

    public float drift(float partialTick) {
        return Mth.lerp(partialTick, this.driftO, this.drift);
    }

    /** Whether it is anywhere but in its cage. */
    public boolean isAway() {
        return this.ticks > 0;
    }

    /** Whether it is all the way up, so that it can do something there. */
    public boolean isThere() {
        return this.up && this.ticks >= TOP;
    }

    public boolean isLit() {
        return this.ticks > (LIT + TOP) / 2;
    }

    public int ticks() {
        return this.ticks;
    }

    public float ticks(float partialTick) {
        return Mth.lerp(partialTick, this.before, this.ticks);
    }

    boolean isGoingUp() {
        return this.up;
    }

    // News and saving

    public boolean takeNews() {
        boolean news = this.news;
        this.news = false;
        return news;
    }

    public void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeByte(this.ticks);
        buffer.writeBoolean(this.up);
    }

    public void read(RegistryFriendlyByteBuf buffer) {
        int ticks = buffer.readByte();
        this.up = buffer.readBoolean();
        // It does not jump if it is only a little behind.
        if (Math.abs(ticks - this.ticks) > 4) this.ticks = this.before = ticks;
    }

    public void save(CompoundTag tag) {
        if (this.ticks == 0) return;
        tag.putInt(TICKS, this.ticks);
        tag.putBoolean(UP, this.up);
    }

    public void load(CompoundTag tag) {
        this.up = tag.getBoolean(UP);
        int ticks = Mth.clamp(tag.getInt(TICKS), 0, TOP);
        if (Math.abs(ticks - this.ticks) > 4 || ticks == 0) this.ticks = this.before = ticks;
    }

    public static void forget(CompoundTag tag) {
        tag.remove(TICKS);
        tag.remove(UP);
    }
}
