package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.compat.EmberLinks;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** A dawnstone blaze in a pylon keeps ember like a Copper Cell of Embers, always makes a little of it, and throws it at receivers. Without Embers it has nothing to do. */
public final class EmberCaster extends LinkedBlaze {
    private static final String EMBER = "Ember";
    public static final int NEAR = 16, FAR = 32, MOST = 32;
    /** As much as a Copper Cell. */
    public static final double CAPACITY = 24000;
    /** What it makes in a tick. A melter needs 1. */
    private static final double TRICKLE = 0.2, STREAM = 4;
    /** As much as an Ember Emitter and an Ember Ejector put into one packet, and which part of that has to be there for each of them. */
    private static final double PACKET = 40, LARGE_PACKET = 400, LEAST = 0.25;
    /** Ticks from one volley to the next, like an emitter, and when it goes off. */
    public static final int CYCLE = 20, FIRE = 13;
    /** Where the ember gathers if the pylon stands on the ground. */
    public static final Vec3 CROWN = new Vec3(0.5, 1.55, 0.5);

    private record Packet(Entity entity, BlockPos goal) {
    }

    private double ember, told;
    private boolean strong;
    /** Those that the next volley is for, seen from the pylon. */
    private List<BlockPos> goals = List.of();
    /** Those that are still flying. */
    private final List<Packet> packets = new ArrayList<>();
    // Only on clients.
    private final Fade raised = new Fade(0.1F, 0);

    public EmberCaster(Pylon pylon) {
        super(pylon);
    }

    @Override
    protected int most() {
        return MOST;
    }

    @Override
    protected int reach() {
        return FAR;
    }

    // Ember

    public double ember() {
        return this.ember;
    }

    /** Where the ember goes, seen from the corner of the block. */
    public Vec3 heart() {
        return this.place(new Vec3(0.5, 0.6, 0.5));
    }

    /** Returns how much of it has found room. */
    public double add(double amount, boolean real) {
        double added = Mth.clamp(amount, 0, CAPACITY - this.ember);
        if (real && added > 0) {
            this.ember += added;
            this.pylon().setChanged();
        }
        return added;
    }

    /** Takes out as much of this as there is. */
    double take(double amount) {
        double taken = Math.min(amount, this.ember);
        this.ember -= taken;
        return taken;
    }

    private void make(ServerLevel level, boolean fueled) {
        this.ember = Math.min(CAPACITY, this.ember + (fueled ? STREAM : TRICKLE));
        this.packets.removeIf(packet -> !EmberLinks.guide(level, packet.entity, packet.goal));
        if (level.getGameTime() % 20 != 0) return;
        this.pylon().setChanged();
        if (Math.abs(this.ember - this.told) < 1) return;
        this.told = this.ember;
        this.spread();
    }

    // Working

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        if (!EmberLinks.LOADED) return false;
        this.make(level, fueled);
        if (this.ticks < 0) return this.begin(level, fueled);
        this.ticks++;
        if (this.ticks == FIRE) this.shoot(level);
        if (this.ticks < CYCLE) return true;
        this.ticks = -1;
        if (!this.begin(level, fueled)) this.spread();
        return true;
    }

    private boolean begin(ServerLevel level, boolean fueled) {
        // There is no need to ask everybody all the time.
        if (this.links().isEmpty() || (level.getGameTime() + this.pos().hashCode() & 3) != 0 && this.goals.isEmpty()) return false;
        this.strong = fueled;
        this.goals = this.thirsty(level);
        if (this.goals.isEmpty() || this.ember < this.goals.size() * this.packet() * LEAST) {
            this.goals = List.of();
            return false;
        }
        this.ticks = 0;
        this.spread();
        return true;
    }

    private double packet() {
        return this.strong ? LARGE_PACKET : PACKET;
    }

    private List<BlockPos> thirsty(ServerLevel level) {
        List<BlockPos> thirsty = new ArrayList<>();
        for (BlockPos place : this.links()) if (isWithin(place, this.strong ? FAR : NEAR) && EmberLinks.hasRoom(level, this.pos().offset(place), this.packet())) thirsty.add(place);
        return thirsty;
    }

    /** The same for each of them. */
    private void shoot(ServerLevel level) {
        List<BlockPos> thirsty = this.thirsty(level);
        thirsty.retainAll(this.goals);
        if (thirsty.isEmpty()) return;
        double share = Math.min(this.packet(), this.ember / thirsty.size());
        Vec3 from = this.outside(level, this.place(CROWN)), up = this.outside(level, this.place(CROWN.add(0, 1, 0))).subtract(from);
        for (BlockPos place : thirsty) {
            Entity packet = EmberLinks.send(level, this.pos(), from, up, this.pos().offset(place), share);
            if (packet == null) continue;
            this.packets.add(new Packet(packet, this.pos().offset(place)));
            this.ember -= share;
        }
        this.ember = Math.max(this.ember, 0);
        this.pylon().setChanged();
        EmberLinks.playShot(level, from, this.strong);
    }

    @Override
    public boolean pause(ServerLevel level, boolean free) {
        if (!EmberLinks.LOADED) return false;
        this.make(level, false);
        if (this.ticks >= 0) {
            this.ticks = -1;
            this.goals = List.of();
            this.spread();
        }
        return false;
    }

    // Saving

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        super.save(tag, registries);
        tag.putDouble(EMBER, this.ember);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        super.load(tag, registries);
        this.ember = Mth.clamp(tag.getDouble(EMBER), 0, CAPACITY);
    }

    // What clients see

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        this.writeTicks(buffer);
        buffer.writeBoolean(this.strong);
        buffer.writeFloat((float) this.ember);
        buffer.writeCollection(this.goals, (to, place) -> to.writeBlockPos(place));
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        this.readTicks(buffer);
        this.strong = buffer.readBoolean();
        this.ember = buffer.readFloat();
        List<BlockPos> goals = buffer.readCollection(ArrayList::new, from -> from.readBlockPos());
        if (!goals.isEmpty()) this.goals = List.copyOf(goals);
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        this.raised.tick(this.ticks >= 0 ? 1 : 0);
        if (this.ticks < 0) return;
        if (this.ticks < CYCLE) this.ticks++;
        Level level = this.pylonLevel();
        if (level == null || this.ticks >= FIRE) return;
        // Sparks are drawn into the light.
        Vec3 heart = Vec3.atLowerCornerOf(this.pos()).add(this.place(CROWN));
        for (int i = 0; i < (this.strong ? 3 : 1); i++) {
            Vec3 off = new Vec3(level.random.nextGaussian(), level.random.nextGaussian() * 0.6, level.random.nextGaussian()).scale(0.4);
            level.addParticle(Glint.spark(Metal.DAWNSTONE, 0.5F), heart.x + off.x, heart.y + off.y, heart.z + off.z, -off.x * 0.12, -off.y * 0.12, -off.z * 0.12);
        }
    }

    public boolean isStrong() {
        return this.strong;
    }

    public List<BlockPos> goals() {
        return this.goals;
    }

    /** How far its rods are out of the cage, from 0 to 1. */
    public float raised(float partialTick) {
        return this.raised.get(partialTick);
    }

    /** How much ember there is, or null if there is no such thing. */
    @Nullable
    public Component stock() {
        return EmberLinks.LOADED ? Component.translatable("the_brine.pylon.ember", (int) this.ember, (int) CAPACITY) : null;
    }

    @Override
    public AABB extent() {
        return this.mount().box(new AABB(-0.7, 0, -0.7, 1.7, 2.6, 1.7));
    }
}
