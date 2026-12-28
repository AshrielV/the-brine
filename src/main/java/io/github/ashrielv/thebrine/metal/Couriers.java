package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.pet.PylonJob;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The rods of a nickel blaze that fetch and carry things for its pylon, each of them on its own, right through whatever is in the way. This is what they look like. Where they go is up to others. */
public abstract class Couriers implements PylonJob {
    public static final int RODS = 3;
    /** Where they belong, seen from the corner of the block. */
    public static final Vec3 HOME = new Vec3(0.5, 0.8, 0.5);

    /** One of the rods, on its way from one place to another. */
    public static final class Rod {
        private Vec3 from = HOME, to = HOME;
        /** Since when it has been on its way, and how long that takes. */
        private int ticks, length;
        private ItemStack load = ItemStack.EMPTY;

        public ItemStack load() {
            return this.load;
        }

        public void setLoad(ItemStack load) {
            this.load = load;
        }

        public void send(Vec3 to) {
            this.from = this.at(0);
            this.to = to;
            this.ticks = 0;
            this.length = 6 + (int) (this.from.distanceTo(to) * 1.1);
        }

        public boolean hasArrived() {
            return this.ticks >= this.length;
        }

        public boolean isHome() {
            return this.to == HOME && this.hasArrived();
        }

        public boolean isGoingHome() {
            return this.to == HOME;
        }

        public void tick() {
            if (this.ticks < this.length) this.ticks++;
        }

        /** It starts and ends gently. */
        private float share(float partialTick) {
            float share = this.length == 0 ? 1 : Math.min((this.ticks + partialTick) / this.length, 1);
            return share * share * (3 - 2 * share);
        }

        public Vec3 at(float partialTick) {
            return this.from.lerp(this.to, this.share(partialTick));
        }

        /** From 0 if it is where it belongs to 1 if it is anywhere else. */
        public float out(float partialTick) {
            return Mth.clamp((float) this.at(partialTick).distanceTo(HOME) / 0.8F, 0, 1);
        }

        /** How fast it is, from 0 to 1. */
        public float haste(float partialTick) {
            if (this.ticks >= this.length) return 0;
            return Mth.sin(Mth.clamp((this.ticks + partialTick) / this.length, 0, 1) * Mth.PI);
        }

        /** Whether it has just picked something up or put it down. */
        public float grip(float partialTick) {
            return this.from == HOME ? 0 : Math.max(0, 1 - (this.ticks + partialTick) / 5);
        }

        private void write(RegistryFriendlyByteBuf buffer) {
            buffer.writeBoolean(this.to == HOME);
            buffer.writeVector3f(this.from.toVector3f());
            buffer.writeVector3f(this.to.toVector3f());
            buffer.writeVarInt(this.ticks);
            buffer.writeVarInt(this.length);
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, this.load);
        }

        private void read(RegistryFriendlyByteBuf buffer) {
            boolean home = buffer.readBoolean();
            Vec3 from = new Vec3(buffer.readVector3f()), to = new Vec3(buffer.readVector3f());
            this.from = from.distanceToSqr(HOME) < 0.0001 ? HOME : from;
            this.to = home ? HOME : to;
            this.ticks = buffer.readVarInt();
            this.length = buffer.readVarInt();
            this.load = ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer);
        }
    }

    private final Rod[] rods = new Rod[RODS];
    private boolean news;

    protected Couriers() {
        for (int i = 0; i < RODS; i++) this.rods[i] = new Rod();
    }

    public Rod rod(int i) {
        return this.rods[i];
    }

    protected void spread() {
        this.news = true;
    }

    @Override
    public boolean takeNews() {
        boolean news = this.news;
        this.news = false;
        return news;
    }

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        for (Rod rod : this.rods) rod.write(buffer);
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        for (Rod rod : this.rods) rod.read(buffer);
    }

    @Override
    public void watch(boolean fueled) {
        for (Rod rod : this.rods) rod.tick();
    }

    @Override
    public AABB extent() {
        AABB box = new AABB(0, 0, 0, 1, 1, 1);
        for (Rod rod : this.rods) box = box.minmax(new AABB(rod.from, rod.from)).minmax(new AABB(rod.to, rod.to));
        return box.inflate(1);
    }
}
