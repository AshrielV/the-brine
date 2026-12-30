package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Config;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.Leap;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** The sub-level that it is on is somewhere further ahead before anybody has seen it move, and needs the longer to do that again the more it weighs. */
public final class MithrilDash extends PrismPower {
    private static final String REST = "Rest", LONG = "Long";
    public static final int RANGE = 32, FUELED_RANGE = 128;
    /** The shortest time that it needs, in ticks, and how long one can see where it has been. */
    private static final int LEAST = 20, TRAIL = 36;

    private int distance = RANGE, rest, whole = LEAST, dashes;
    // Only on clients.
    private int sinceDash = 100;
    private boolean known;

    public MithrilDash(Pylon pylon) {
        super(pylon);
    }

    /** How far it shall go, in blocks. */
    public void setDistance(int distance) {
        this.distance = distance;
    }

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        Vec3 mouth = this.ahead(level, 0.2);
        MithrilBlaze self = this.self(level, MithrilBlaze.class, mouth);
        if (self == null) return false;
        if (this.rest > 0 && --this.rest == 0) {
            play(level, mouth, Content.MITHRIL_CLEANSE.get(), 0.7F, 1.4F);
            this.spread();
        }
        if (!this.isStruck() || this.rest > 0) return true;
        double mass = Leap.mass(level, this.pos());
        // The ground does not go anywhere.
        if (mass <= 0) return true;
        Vec3 aim = this.aim(level);
        double far = Leap.reach(level, this.pos(), aim, Math.min(this.distance, fueled ? FUELED_RANGE : RANGE));
        if (far < 0.5) {
            play(level, mouth, Content.MITHRIL_CLEANSE.get(), 0.8F, 0.6F);
            return true;
        }
        List<AABB> before = Leap.bounds(level, this.pos());
        Leap.go(level, this.pos(), aim.scale(far));
        for (AABB box : before) Flourish.show(level, Metal.MITHRIL, box.getCenter(), box.getCenter().add(aim.scale(far)), (float) Math.max(box.getSize(), 1), TRAIL);
        play(level, mouth, Content.MITHRIL_DASH.get(), 3, 0.7F);
        play(level, mouth.add(aim.scale(far)), Content.MITHRIL_DASH.get(), 3, 0.85F);
        this.whole = this.rest = Math.max((int) (mass * Config.PRISM_DASH_COOLDOWN.get() * 20), LEAST);
        this.dashes++;
        this.spread();
        return true;
    }

    /** It also recovers down in its cage. */
    @Override
    public boolean pause(ServerLevel level, boolean free) {
        if (this.rest > 0) this.rest--;
        return super.pause(level, free);
    }

    // Looks

    /** From 0 to 1, how much it has recovered. */
    public float ready(float partialTick) {
        return 1 - Math.clamp((this.rest - partialTick) / this.whole, 0, 1);
    }

    public float sinceDash(float partialTick) {
        return this.sinceDash + partialTick;
    }

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(this.rest);
        buffer.writeVarInt(this.whole);
        buffer.writeVarInt(this.dashes);
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        this.rest = buffer.readVarInt();
        this.whole = Math.max(buffer.readVarInt(), 1);
        int dashes = buffer.readVarInt();
        if (dashes > this.dashes && this.known) this.sinceDash = 0;
        this.dashes = dashes;
        this.known = true;
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        if (this.sinceDash < 100) this.sinceDash++;
        if (this.rest > 0) this.rest--;
    }

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt(REST, this.rest);
        tag.putInt(LONG, this.whole);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        this.rest = tag.getInt(REST);
        this.whole = Math.max(tag.getInt(LONG), 1);
    }
}
