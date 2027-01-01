package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Config;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.Leap;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import io.github.ashrielv.thebrine.compat.Road;

/** The sub-level that it is on is somewhere further ahead before anybody has seen it move, and needs the longer to do that again the more it weighs. */
public final class MithrilDash extends PrismPower {
    public static final int RANGE = 32, FUELED_RANGE = 128;
    /** The shortest time that it needs, in ticks, and how long one can see where it has been. */
    private static final int LEAST = 20, TRAIL = 36;
    /** Ticks between two looks at how much the ship weighs. */
    private static final int WEIGH = 40;

    private final Recharge rest = new Recharge();
    private int distance = RANGE, dashes;
    /** It is about to go, as soon as the world is there. */
    @Nullable
    private Road road;
    // Only on clients.
    private int sinceDash = 100, sinceReady = 100;
    private final Fade fueled = new Fade(0.1F, 0);
    private boolean known;

    public MithrilDash(Pylon pylon) {
        super(pylon);
    }

    /** How far it shall go, in blocks. */
    public void setDistance(int distance) {
        this.distance = distance;
    }

    /** Also while it is down in its cage: goggles say how long the next one would take. */
    @Override
    public void look(ServerLevel level, @Nullable BlockPos chamber) {
        super.look(level, chamber);
        if ((level.getGameTime() + this.pos().hashCode()) % WEIGH != 0) return;
        double mass = Leap.mass(level, this.pos());
        if (this.rest.expect(mass > 0 ? rest(mass) : 0, mass)) this.spread();
    }

    /** Ticks that it needs after it has moved that much. */
    private static int rest(double mass) {
        return Math.max((int) (mass * Config.PRISM_DASH_COOLDOWN.get() * 20), LEAST);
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
        MithrilBlaze self = this.self(level, MithrilBlaze.class, mouth);
        if (self == null) return false;
        if (this.rest.tick(this.pace())) {
            play(level, mouth, Content.MITHRIL_CLEANSE.get(), 0.7F, 1.4F);
            this.spread();
        }
        if (this.isStruck() && this.rest.left() <= 0 && this.road == null) this.road = new Road();
        if (this.road == null) return true;
        double mass = Leap.mass(level, this.pos()), range = Math.min(this.distance, (fueled ? FUELED_RANGE : RANGE) * this.might());
        // The ground does not go anywhere.
        if (mass <= 0) {
            this.road = null;
            return true;
        }
        Vec3 aim = this.aim(level);
        if (!this.road.isOpen(level, Leap.bounds(level, this.pos()), aim, range)) {
            level.sendParticles(Glint.glow(Metal.MITHRIL, 0.8F), mouth.x, mouth.y, mouth.z, 2, 0.3, 0.3, 0.3, 0.05);
            return true;
        }
        this.road = null;
        double far = Leap.reach(level, this.pos(), aim, range);
        if (far < 0.5) {
            play(level, mouth, Content.MITHRIL_CLEANSE.get(), 0.8F, 0.6F);
            return true;
        }
        List<AABB> before = Leap.bounds(level, this.pos());
        Leap.go(level, this.pos(), aim.scale(far));
        for (AABB box : before) Flourish.show(level, Metal.MITHRIL, box.getCenter(), box.getCenter().add(aim.scale(far)), (float) Math.max(box.getSize(), 1), TRAIL);
        play(level, mouth, Content.MITHRIL_DASH.get(), 3, 0.7F);
        play(level, mouth.add(aim.scale(far)), Content.MITHRIL_DASH.get(), 3, 0.85F);
        this.rest.begin(rest(mass));
        this.dashes++;
        this.spread();
        return true;
    }

    /** It also recovers down in its cage. */
    @Override
    public boolean pause(ServerLevel level, boolean free) {
        this.rest.tick(this.pace());
        this.road = null;
        return super.pause(level, free);
    }

    // Looks

    /** From 0 to 1, how much it has recovered. */
    public float ready(float partialTick) {
        return this.rest.ready(partialTick);
    }

    public Recharge recharge() {
        return this.rest;
    }

    /** From 0 to 1, as it takes a moment until that shows. */
    public float fueled(float partialTick) {
        return this.fueled.get(partialTick);
    }

    /** Ticks since it has recovered. */
    public float sinceReady(float partialTick) {
        return this.sinceReady + partialTick;
    }

    public float sinceDash(float partialTick) {
        return this.sinceDash + partialTick;
    }

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        this.rest.write(buffer);
        buffer.writeVarInt(this.dashes);
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        boolean rested = this.rest.left() == 0;
        this.rest.read(buffer);
        if (!rested && this.rest.left() == 0) this.sinceReady = 0;
        int dashes = buffer.readVarInt();
        if (dashes > this.dashes && this.known) this.sinceDash = 0;
        this.dashes = dashes;
        this.known = true;
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        if (this.sinceDash < 100) this.sinceDash++;
        this.fueled.tick(fueled ? 1 : 0);
        if (this.sinceReady < 100) this.sinceReady++;
        if (this.rest.tick(this.pace())) this.sinceReady = 0;
    }

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        this.rest.save(tag);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        this.rest.load(tag);
    }
}
