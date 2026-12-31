package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.pet.PylonJob;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A tin blaze in a pylon. It throws its rods, which run after things that lie around and bring them to one place. While they are out they are {@link TinRod}s,
 * but what they carry belongs to the pylon and is saved with it. What that place is, and what they may take, is up to whoever extends this.
 */
public abstract class Scavengers implements PylonJob {
    public static final int RODS = 4;
    /** How far they go without and with fuel. */
    public static final int NEAR = 5, FAR = 15;
    /** Ticks from when it raises a rod to when it lets go of that, and for how long one that is back glides into its place. */
    public static final int RELEASE = 8, ARRIVAL = 9;
    /** After this many ticks a rod that is not done yet finds itself back on top of the pylon. */
    public static final int PATIENCE = 15 * 20;
    /** Ticks between two looks around, between two tries to get rid of something, until a lost rod is back, and for how long it leaves something alone that it could not get. */
    private static final int LOOK = 5, AGAIN = 30, REGROW = 200, SHUN = 30 * 20;
    /** How far away from a rod that is out already the next thing may be. For anything further away they get thrown again, if there is fuel for that. */
    private static final double DETOUR = 6;
    /** Where they belong, and where they fly off, seen from the corner of the block. */
    private static final Vec3 TOP = new Vec3(0.5, 0.95, 0.5), GATE = new Vec3(0.5, 1.15, 0.5), ABOVE = new Vec3(0.5, 1.3, 0.5);
    private static final String LOADS = "Loads", ROD = "Rod", ITEM = "Item";

    public enum State {
        HOME, RAISED, OUT, GONE
    }

    /** What a rod that is out has to do. */
    enum Errand {
        FETCH, BRING, RETURN
    }

    /** The place of one rod. */
    public static final class Slot {
        private State state = State.HOME;
        private int ticks = 100;
        private ItemStack load = ItemStack.EMPTY;
        /** Which way it is about to fly, seen from above. */
        private float bearing;
        // Servers
        @Nullable
        private TinRod rod;
        @Nullable
        private ItemEntity prey;
        private int rest;
        /** The chest is full, so it comes back with what it has. */
        private boolean full;
        // Clients
        @Nullable
        private Rods.Arrival arrival;
        private int landed = ARRIVAL;

        public State state() {
            return this.state;
        }

        /** What the rod carries. Clients only know that while it is with the pylon. */
        public ItemStack load() {
            return this.load;
        }

        /** Since when it has been doing that. */
        public float ticks(float partialTick) {
            return this.ticks + partialTick;
        }

        public float bearing() {
            return this.bearing;
        }

        /** Where it was when it came back, for as long as it is on its way from there. */
        @Nullable
        public Rods.Arrival arrival() {
            return this.landed < ARRIVAL ? this.arrival : null;
        }

        public float landed(float partialTick) {
            return Math.min(this.landed + partialTick, ARRIVAL);
        }
    }

    private final Pylon pylon;
    private final Slot[] slots = new Slot[RODS];
    /** The things that they could not get, and until when they do not try it again. */
    private final Map<UUID, Long> shunned = new HashMap<>();
    /** Whether they may work, and whether there is a place for what they find. */
    private boolean active, ready;
    private boolean fueled, open, news;
    private int look;

    protected Scavengers(Pylon pylon) {
        this.pylon = pylon;
        for (int i = 0; i < RODS; i++) this.slots[i] = new Slot();
    }

    public Slot slot(int rod) {
        return this.slots[rod & 3];
    }

    public Pylon pylon() {
        return this.pylon;
    }

    // Where all of it goes

    /** Whether there is a place no further away than this. */
    protected abstract boolean isReady(ServerLevel level, int reach);

    /** The block that takes all of it. Only asked for while there is one. */
    protected abstract BlockPos chest();

    /** Where the rods let go of what they have, seen from the world that the block is in. */
    protected abstract Vec3 mouth(ServerLevel level);

    /** Returns what does not fit. */
    protected abstract ItemStack insert(ServerLevel level, ItemStack stack, boolean simulate);

    /** Whether they should pick this up at all. */
    protected abstract boolean accepts(ItemStack stack);

    // Working

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        this.active = true;
        this.fueled = fueled;
        this.ready = this.isReady(level, fueled ? FAR : NEAR);
        boolean busy = false, bringing = false, waiting = false;
        for (int i = 0; i < RODS; i++) {
            Slot slot = this.slots[i];
            this.advance(level, slot);
            if (slot.state == State.RAISED && slot.ticks >= RELEASE) this.launch(level, i);
            if (fueled && slot.state == State.OUT) slot.rod.hasten(20);
            busy |= slot.state == State.RAISED || slot.state == State.OUT;
            bringing |= slot.state != State.HOME && !slot.load.isEmpty();
            waiting |= slot.state == State.HOME && !slot.load.isEmpty();
        }
        if (--this.look <= 0) {
            this.look = LOOK;
            if (this.ready) this.assign(level, fueled ? FAR : NEAR);
        }
        // It opens for the first thing that comes, and closes after the last one.
        this.open = this.ready && busy && (bringing || this.open);
        if (this.open) Lids.hold(level, this.chest());
        // Those that have come back with something stand on top of it, so the cage cannot close.
        return busy || waiting;
    }

    /** They come home and put down what they have on top of the pylon, unless there is something in the way. */
    @Override
    public boolean pause(ServerLevel level, boolean free) {
        this.active = this.fueled = this.open = false;
        boolean busy = false;
        for (Slot slot : this.slots) {
            this.advance(level, slot);
            this.release(slot);
            if (slot.state == State.RAISED) this.change(slot, State.HOME);
            if (free && slot.state == State.HOME && !slot.load.isEmpty()) this.putDown(level, slot);
            busy |= slot.state == State.OUT;
        }
        return busy;
    }

    private void advance(ServerLevel level, Slot slot) {
        if (slot.ticks < 10000) slot.ticks++;
        if (slot.rest > 0) slot.rest--;
        // The world around it is not there any more. What it had is still here.
        if (slot.state == State.OUT && (slot.rod == null || slot.rod.isRemoved())) this.settle(slot);
        if (slot.prey != null && !this.isThere(level, slot.prey)) this.release(slot);
        if (slot.state == State.GONE && slot.ticks >= REGROW) {
            this.change(slot, State.HOME);
            this.play(level, this.top(level), Content.TIN_GROW.get(), 0.7F, 1.2F);
        }
    }

    private boolean isThere(ServerLevel level, ItemEntity item) {
        return item.isAlive() && item.level() == level && item.position().closerThan(this.middle(level), FAR + 4);
    }

    /** It does not go for that any longer. */
    private void release(Slot slot) {
        slot.prey = null;
        if (slot.rod != null) slot.rod.fetch(null);
    }

    private void change(Slot slot, State state) {
        slot.state = state;
        slot.ticks = 0;
        this.news = true;
    }

    /** It is back. */
    private void settle(Slot slot) {
        slot.rod = null;
        slot.prey = null;
        slot.full = false;
        slot.rest = slot.load.isEmpty() ? 3 : AGAIN;
        this.change(slot, State.HOME);
    }

    private void setLoad(Slot slot, ItemStack load) {
        slot.load = load;
        if (slot.rod != null) slot.rod.show(load);
        this.pylon.setChanged();
        this.news = true;
    }

    // Who goes where

    /** Finds something to do for those who have nothing. It raises one rod at a time, and those that are out just turn around. */
    private void assign(ServerLevel level, int reach) {
        Slot home = null;
        List<Slot> roaming = new ArrayList<>();
        for (Slot slot : this.slots) {
            if (slot.state == State.HOME && slot.rest == 0) {
                if (slot.load.isEmpty()) {
                    if (home == null) home = slot;
                } else if (this.room(level, slot.load, slot) > 0) {
                    // This one still has to get rid of something.
                    this.raise(level, slot, null);
                    return;
                }
            } else if (slot.state == State.OUT && slot.prey == null && slot.load.isEmpty() && slot.rod.isFree()) roaming.add(slot);
        }
        if (home == null && roaming.isEmpty()) return;
        List<ItemEntity> items = this.find(level, reach);
        for (ItemEntity item : items) {
            if (home == null && roaming.isEmpty()) return;
            Slot near = roaming.stream().min(Comparator.comparingDouble(slot -> slot.rod.distanceToSqr(item))).orElse(null);
            if (near != null && this.fueled && near.rod.distanceToSqr(item) > DETOUR * DETOUR) near = null;
            Slot slot = near != null ? near : home;
            if (slot == null || this.room(level, item.getItem(), slot) <= 0 || this.isClaimed(level, item)) continue;
            if (near != null) {
                roaming.remove(near);
                near.prey = item;
                near.rod.fetch(item);
                near.rod.begin();
            } else {
                home = null;
                this.raise(level, slot, item);
            }
        }
    }

    /** All that they may pick up, the nearest first. It does not matter whether it lies in the world or on a sub-level. */
    private List<ItemEntity> find(ServerLevel level, int reach) {
        Vec3 middle = this.middle(level);
        long now = level.getGameTime();
        this.shunned.values().removeIf(until -> until <= now);
        List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, AABB.ofSize(middle, 1, 1, 1).inflate(reach), item -> item.isAlive() && !item.hasPickUpDelay()
                // Other mods mark what lies on their belts with this, so that magnets leave it alone.
                && !item.getPersistentData().getBoolean("PreventRemoteMovement")
                && item.position().closerThan(middle, reach + 0.5) && !this.shunned.containsKey(item.getUUID()) && this.accepts(item.getItem()));
        for (Slot slot : this.slots) if (slot.prey != null) items.remove(slot.prey);
        items.sort(Comparator.comparingDouble(item -> item.distanceToSqr(middle)));
        return items;
    }

    /** Whether the rod of somebody else is after this. */
    private boolean isClaimed(ServerLevel level, ItemEntity item) {
        return !level.getEntitiesOfClass(TinRod.class, item.getBoundingBox().inflate(FAR), rod -> rod.prey() == item).isEmpty();
    }

    /** How much of this there is room for, apart from what is already on its way there. */
    private int room(ServerLevel level, ItemStack stack, Slot asking) {
        int coming = 0;
        for (Slot slot : this.slots) {
            if (slot == asking) continue;
            ItemStack theirs = slot.prey != null ? slot.prey.getItem() : slot.load;
            if (ItemStack.isSameItemSameComponents(theirs, stack)) coming += theirs.getCount();
        }
        int all = stack.getCount() + coming;
        return Math.min(all - this.insert(level, stack.copyWithCount(all), true).getCount() - coming, stack.getCount());
    }

    private void raise(ServerLevel level, Slot slot, @Nullable ItemEntity prey) {
        slot.prey = prey;
        Vec3 way = (prey == null ? this.mouth(level) : prey.position()).subtract(this.middle(level));
        way = this.pylon.mount().wayBack(SubLevels.turnInside(level, this.pylon.pos(), way));
        slot.bearing = (float) Mth.atan2(way.z, way.x);
        this.change(slot, State.RAISED);
    }

    /** With enough fuel it throws them all the way. Otherwise they only hop off, and go on by themselves. */
    private void launch(ServerLevel level, int rod) {
        Slot slot = this.slots[rod];
        boolean loaded = !slot.load.isEmpty();
        if (loaded ? !this.ready : slot.prey == null) {
            this.change(slot, State.HOME);
            return;
        }
        Vec3 from = this.outside(level, ABOVE), to = loaded ? this.mouth(level) : slot.prey.position(), way = to.subtract(from), flat = way.multiply(1, 0, 1);
        if (!loaded && !this.fueled && flat.length() > 1.7) to = from.add(flat.normalize().scale(1.7)).subtract(0, 1.2, 0);
        slot.rod = new TinRod(level, this.pylon.pos(), rod, from, arc(from, to), 1 + level.random.nextInt(4));
        slot.rod.fetch(slot.prey);
        slot.rod.show(slot.load);
        if (this.fueled) slot.rod.hasten(20);
        this.change(slot, State.OUT);
        level.addFreshEntity(slot.rod);
        this.play(level, from, Content.TIN_THROW.get(), 0.7F, 0.95F + 0.1F * rod);
    }

    /** How it has to fly off to get there. */
    private static Vec3 arc(Vec3 from, Vec3 to) {
        Vec3 way = to.subtract(from);
        double ticks = Mth.clamp(way.horizontalDistance() / 0.62, 9, 28);
        return new Vec3(way.x / ticks, way.y / ticks + TinRod.GRAVITY * (ticks - 1) / 2, way.z / ticks);
    }

    // What the rods ask for while they are out

    private Slot of(TinRod rod) {
        return this.slots[rod.slot() & 3];
    }

    boolean expects(TinRod rod) {
        return this.of(rod).rod == rod;
    }

    Errand errand(TinRod rod) {
        Slot slot = this.of(rod);
        return !this.active ? Errand.RETURN : slot.prey != null ? Errand.FETCH : !slot.load.isEmpty() && this.ready && !slot.full ? Errand.BRING : Errand.RETURN;
    }

    /** Where it has to go for that. */
    Vec3 destination(ServerLevel level, TinRod rod, Errand errand) {
        return switch (errand) {
            case FETCH -> this.of(rod).prey.position();
            case BRING -> this.mouth(level);
            case RETURN -> this.top(level);
        };
    }

    /** The block that it brings something to, or that it comes back to. */
    BlockPos goal(Errand errand) {
        return errand == Errand.BRING ? this.chest() : this.pylon.pos();
    }

    /** It has got to what it was sent for. */
    void take(ServerLevel level, TinRod rod) {
        Slot slot = this.of(rod);
        ItemEntity item = slot.prey;
        this.release(slot);
        if (item == null || !this.accepts(item.getItem())) return;
        ItemStack stack = item.getItem();
        int amount = Math.min(this.room(level, stack, slot), stack.getMaxStackSize());
        if (amount <= 0) return;
        this.setLoad(slot, stack.copyWithCount(amount));
        if (amount >= stack.getCount()) item.discard();
        else item.setItem(stack.copyWithCount(stack.getCount() - amount));
        this.play(level, rod.position(), Content.TIN_PICK.get(), 0.7F, 1.2F);
    }

    /** It is at the chest. What does not fit goes back to the pylon with it. */
    void bring(ServerLevel level, TinRod rod) {
        Slot slot = this.of(rod);
        ItemStack before = slot.load, left = this.insert(level, before.copy(), false);
        this.setLoad(slot, left);
        slot.full = !left.isEmpty();
        if (left.getCount() < before.getCount()) this.play(level, rod.position(), Content.TIN_PICK.get(), 0.6F, 0.8F);
        rod.begin();
        // It gets out of there, to where it has come from.
        Vec3 way = this.top(level).subtract(rod.position()).multiply(1, 0, 1);
        rod.hop(way.lengthSqr() < 0.01 ? Vec3.ZERO : way.normalize().scale(0.13));
    }

    /** Returns whether there is still a place for it. */
    boolean rejoin(ServerLevel level, TinRod rod) {
        if (!this.expects(rod)) return false;
        this.settle(this.of(rod));
        this.play(level, this.top(level), Content.TIN_REJOIN.get(), 0.5F, 1.2F);
        return true;
    }

    /** It has taken too long. It is back at once, together with what it has. */
    void callBack(ServerLevel level, TinRod rod) {
        Slot slot = this.of(rod);
        if (slot.prey != null) this.shunned.put(slot.prey.getUUID(), level.getGameTime() + SHUN);
        Vec3 there = Combat.center(rod), top = this.outside(level, ABOVE);
        this.settle(slot);
        rod.discard();
        for (Vec3 at : new Vec3[]{there, top}) {
            level.sendParticles(ParticleTypes.POOF, at.x, at.y, at.z, 5, 0.12, 0.12, 0.12, 0.02);
            level.sendParticles(Glint.flame(Metal.TIN, 0.8F), at.x, at.y, at.z, 10, 0.15, 0.15, 0.15, 0.05);
        }
        this.play(level, there, Content.TIN_BREAK.get(), 0.4F, 1.5F);
        this.play(level, top, Content.TIN_REJOIN.get(), 0.7F, 0.9F);
    }

    /** Somebody has struck it down. It leaves what it had there, and a new one grows after a while. */
    void lose(TinRod rod) {
        Slot slot = this.of(rod);
        if (!this.expects(rod)) return;
        if (!slot.load.isEmpty()) Block.popResource(rod.level(), rod.blockPosition(), slot.load);
        slot.rod = null;
        slot.prey = null;
        this.setLoad(slot, ItemStack.EMPTY);
        this.change(slot, State.GONE);
    }

    // Around the pylon

    /** From a place in a pylon that stands on the ground, seen from the corner of the block, to where that really is. */
    private Vec3 outside(Level level, Vec3 place) {
        return SubLevels.outside(level, this.pylon.pos(), Vec3.atLowerCornerOf(this.pylon.pos()).add(this.pylon.mount().place(place)));
    }

    Vec3 top(Level level) {
        return this.outside(level, TOP);
    }

    /** From where they can see that there is nothing in their way to that. */
    Vec3 gate(Level level) {
        return this.outside(level, GATE);
    }

    private Vec3 middle(Level level) {
        return this.outside(level, new Vec3(0.5, 0.5, 0.5));
    }

    private void play(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, volume, pitch);
    }

    private void putDown(ServerLevel level, Slot slot) {
        Vec3 at = this.outside(level, Couriers.ON_TOP).subtract(0, 0.125, 0);
        ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, slot.load, 0, 0, 0);
        item.setDefaultPickUpDelay();
        level.addFreshEntity(item);
        this.play(level, at, Content.TIN_PICK.get(), 0.5F, 0.8F);
        this.setLoad(slot, ItemStack.EMPTY);
    }

    @Override
    public void forgetLoads() {
        for (Slot slot : this.slots) this.setLoad(slot, ItemStack.EMPTY);
    }

    @Override
    public void end(ServerLevel level) {
        for (Slot slot : this.slots) {
            TinRod rod = slot.rod;
            if (!slot.load.isEmpty()) Block.popResource(level, rod == null ? this.pylon.pos() : rod.blockPosition(), slot.load);
            this.setLoad(slot, ItemStack.EMPTY);
            slot.rod = null;
            slot.prey = null;
            slot.state = State.HOME;
            if (rod != null) rod.fallLimp();
        }
    }

    // Saving

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag loads = new ListTag();
        for (int i = 0; i < RODS; i++) {
            if (this.slots[i].load.isEmpty()) continue;
            CompoundTag load = new CompoundTag();
            load.putByte(ROD, (byte) i);
            load.put(ITEM, this.slots[i].load.save(registries));
            loads.add(load);
        }
        tag.put(LOADS, loads);
    }

    /** All rods are back after that. Those that are still out there notice that nobody waits for them any longer. */
    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        // Clients see what the rods hold in another way.
        if (this.pylon.level() != null && this.pylon.level().isClientSide) return;
        for (Slot slot : this.slots) {
            slot.load = ItemStack.EMPTY;
            slot.rod = null;
            slot.prey = null;
            slot.state = State.HOME;
        }
        for (Tag one : tag.getList(LOADS, Tag.TAG_COMPOUND)) if (one instanceof CompoundTag load) this.slots[load.getByte(ROD) & 3].load = ItemStack.parseOptional(registries, load.getCompound(ITEM));
    }

    // What clients see

    @Override
    public boolean takeNews() {
        boolean news = this.news;
        this.news = false;
        return news;
    }

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        for (Slot slot : this.slots) {
            buffer.writeByte(slot.state.ordinal());
            buffer.writeVarInt(Math.min(slot.ticks, 100));
            buffer.writeFloat(slot.bearing);
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, slot.load);
        }
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        for (Slot slot : this.slots) {
            slot.state = State.values()[buffer.readByte() & 3];
            slot.ticks = buffer.readVarInt();
            slot.bearing = buffer.readFloat();
            slot.load = ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer);
        }
    }

    /** On clients: where a rod was when it stopped being on its own. */
    void arrive(int rod, Vec3 at, Quaternionf turn) {
        Slot slot = this.slot(rod);
        slot.arrival = new Rods.Arrival(at, turn, 0);
        slot.landed = 0;
    }

    @Override
    public void watch(boolean fueled) {
        for (Slot slot : this.slots) {
            if (slot.ticks < 100) slot.ticks++;
            if (slot.landed < ARRIVAL) slot.landed++;
        }
    }

    @Override
    public AABB extent() {
        return new AABB(0, 0, 0, 1, 1, 1).inflate(1.2);
    }

    /** Whoever has put the pylon there does not hit the rods by accident. */
    boolean isMaster(@Nullable Entity entity) {
        return entity != null && entity.getUUID().equals(this.pylon.placer());
    }
}
