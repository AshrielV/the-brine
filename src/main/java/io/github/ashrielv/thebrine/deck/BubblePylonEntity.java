package io.github.ashrielv.thebrine.deck;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.Aboard;
import io.github.ashrielv.thebrine.compat.SubLevels;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;

/** What a bubble pylon knows: who belongs to it, and how fast they may leave. On a sub-level that is about its bounds, and elsewhere about a cube around the pylon. */
public class BubblePylonEntity extends BlockEntity {
    /** Half of the cube around it, in blocks. */
    public static final double REACH = 12;
    /** How many settings there are, and what they are about: meters in a second, for the loosest and for the tightest one. */
    public static final int STEPS = 15;
    private static final double LOOSEST = 74, TIGHTEST = 5.4;
    /** Somebody who stands on a ship is above it, and may jump. */
    private static final double RAIL = 1.5, HEADROOM = 3;
    /** Blocks in a tick from which on they have not moved, but are simply somewhere else. */
    private static final double JUMP = 10;
    /** From how many ticks it knows how fast somebody is. Whatever clients say comes in a bit unevenly. */
    private static final int MEMORY = 4;
    /** How much of its speed a ship loses in each tick while it waits. */
    private static final double BRAKE = 0.07;
    private static final String BOND = "Bond", TIGHT = "Tight";

    @Nullable
    private UUID bond;
    private int tight;
    private final Deque<Vec3> trail = new ArrayDeque<>();
    private boolean inside;
    // Only on clients.
    private float lean, leanO, pinch, pinchO;
    private boolean seen;

    public BubblePylonEntity(BlockPos pos, BlockState state) {
        super(Content.BUBBLE_PYLON_ENTITY.get(), pos, state);
    }

    /** What is too fast, in meters in a second. */
    public static double limit(int tight) {
        return LOOSEST * Math.pow(TIGHTEST / LOOSEST, tight / (STEPS - 1.0));
    }

    public int tight() {
        return this.tight;
    }

    @Nullable
    public UUID bond() {
        return this.bond;
    }

    // Clicks

    void click(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        boolean own = player.getUUID().equals(this.bond);
        if (player.isSecondaryUseActive()) {
            if (!own) return;
            this.bond = null;
            this.sync();
            level.playSound(null, this.worldPosition, Content.BUBBLE_PYLON_BOND.get(), SoundSource.BLOCKS, 1, 0.75F);
            this.say(player, Component.translatable("the_brine.bubble_pylon.free"));
            return;
        }
        if (own || this.bond != null) {
            this.say(player, Component.translatable(own ? "the_brine.bubble_pylon.already" : "the_brine.bubble_pylon.taken").withStyle(own ? ChatFormatting.WHITE : ChatFormatting.GOLD));
            return;
        }
        this.bond = player.getUUID();
        this.trail.clear();
        this.sync();
        level.playSound(null, this.worldPosition, Content.BUBBLE_PYLON_BOND.get(), SoundSource.BLOCKS, 1, 1);
        this.say(player, this.isWet(level) ? Component.translatable("the_brine.bubble_pylon.bound") : Component.translatable("the_brine.bubble_pylon.dry").withStyle(ChatFormatting.GOLD));
    }

    void tune(ServerPlayer player) {
        this.tight = (this.tight + 1) % STEPS;
        this.sync();
        player.serverLevel().playSound(null, this.worldPosition, Content.BUBBLE_PYLON_TUNE.get(), SoundSource.BLOCKS, 1, 0.7F + 0.9F * this.tight / (STEPS - 1));
        this.say(player, Component.translatable("the_brine.bubble_pylon.limit", Math.round(limit(this.tight))));
    }

    private void say(ServerPlayer player, Component what) {
        player.displayClientMessage(what, true);
    }

    // Water

    private static boolean isSource(Level level, BlockPos pos) {
        FluidState fluid = level.getFluidState(pos);
        return fluid.is(FluidTags.WATER) && fluid.isSource();
    }

    /** Takes a bucket of water out of a tank, a cauldron or anything else right below it that holds fluids, or only looks whether there is one. */
    private boolean sip(Level level, IFluidHandler.FluidAction how) {
        IFluidHandler tank = level.getCapability(Capabilities.FluidHandler.BLOCK, this.worldPosition.below(), Direction.UP);
        if (tank == null) return false;
        for (int i = 0; i < tank.getTanks(); i++) {
            FluidStack held = tank.getFluidInTank(i);
            if (held.isEmpty() || !held.is(FluidTags.WATER)) continue;
            FluidStack bucket = held.copyWithAmount(FluidType.BUCKET_VOLUME);
            if (tank.drain(bucket, IFluidHandler.FluidAction.SIMULATE).getAmount() < FluidType.BUCKET_VOLUME) continue;
            return how.simulate() || tank.drain(bucket, how).getAmount() >= FluidType.BUCKET_VOLUME;
        }
        return false;
    }

    private boolean isWet(Level level) {
        if (isSource(level, this.worldPosition) || this.sip(level, IFluidHandler.FluidAction.SIMULATE)) return true;
        for (Direction side : Direction.values()) if (isSource(level, this.worldPosition.relative(side))) return true;
        return false;
    }

    /** Uses up a bucket from the tank below it, or else one of the sources next to it, and its own one last. */
    private boolean drink(ServerLevel level) {
        if (this.sip(level, IFluidHandler.FluidAction.EXECUTE)) return true;
        List<BlockPos> places = new ArrayList<>();
        for (Direction side : Direction.values()) places.add(this.worldPosition.relative(side));
        places.add(this.worldPosition);
        for (BlockPos place : places) {
            BlockState state = level.getBlockState(place);
            if (isSource(level, place) && state.getBlock() instanceof BucketPickup pickup && !pickup.pickupBlock(null, level, place, state).isEmpty()) return true;
        }
        return false;
    }

    // Every tick

    void tick() {
        if (this.level instanceof ServerLevel server) this.work(server);
        else if (this.level != null) this.watch(this.level);
    }

    private void work(ServerLevel level) {
        boolean wet = this.isWet(level), lit = wet && this.bond != null;
        if (this.getBlockState().getValue(BubblePylon.LIT) != lit) level.setBlockAndUpdate(this.worldPosition, this.getBlockState().setValue(BubblePylon.LIT, lit));
        if (!lit || !(level.getPlayerByUUID(this.bond) instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator()) {
            this.trail.clear();
            this.inside = false;
            return;
        }
        if (player.getVehicle() instanceof Undertow undertow) {
            if (undertow.isFor(this.worldPosition)) Aboard.slow(level, this.worldPosition, BRAKE);
            this.trail.clear();
            this.inside = false;
            return;
        }
        AABB ship = Aboard.bounds(level, this.worldPosition);
        AABB area = ship == null ? new AABB(this.worldPosition).inflate(REACH - 0.5) : new AABB(ship.minX - RAIL, ship.minY - RAIL, ship.minZ - RAIL, ship.maxX + RAIL, ship.maxY + HEADROOM, ship.maxZ + RAIL);
        // On a ship this is as those on it see it, so its own speed does not matter.
        Vec3 here = SubLevels.inside(level, this.worldPosition, player.position());
        if (!this.trail.isEmpty() && this.trail.getLast().distanceTo(here) > JUMP) this.trail.clear();
        this.trail.add(here);
        while (this.trail.size() > MEMORY) this.trail.removeFirst();
        boolean before = this.inside;
        this.inside = area.contains(here.add(0, player.getBbHeight() / 2, 0));
        if (this.inside || !before || this.trail.size() < 2) return;
        double pace = here.distanceTo(this.trail.getFirst()) / (this.trail.size() - 1) * 20;
        if (pace > limit(this.tight) && this.drink(level)) Undertow.fetch(level, player, this.worldPosition);
    }

    // Looks

    private void watch(Level level) {
        boolean lit = this.getBlockState().getValue(BubblePylon.LIT);
        float pinch = this.tight / (STEPS - 1F);
        this.leanO = this.lean;
        this.pinchO = this.pinch;
        this.lean = this.seen ? Mth.approach(this.lean, lit ? 1 : 0, 0.08F) : lit ? 1 : 0;
        this.pinch = this.seen ? this.pinch + (pinch - this.pinch) * 0.25F : pinch;
        this.seen = true;
        RandomSource random = level.random;
        if (!lit || random.nextInt(4) != 0) return;
        double x = this.worldPosition.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.35, z = this.worldPosition.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.35;
        level.addParticle(Content.BUBBLE.get(), x, this.worldPosition.getY() + 0.85, z, 0, 0.03 + random.nextDouble() * 0.03, 0);
        if (random.nextInt(25) == 0) level.playLocalSound(this.worldPosition, SoundEvents.CONDUIT_AMBIENT_SHORT, SoundSource.BLOCKS, 0.3F, 1.3F, false);
    }

    /** How far the rods lean towards each other, from 0 to 1. */
    public float lean(float partialTick) {
        return Mth.lerp(partialTick, this.leanO, this.lean);
    }

    /** How close they are to the middle, from 0 to 1. */
    public float pinch(float partialTick) {
        return Mth.lerp(partialTick, this.pinchO, this.pinch);
    }

    // Saving

    private void sync() {
        this.setChanged();
        if (this.level != null) this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (this.bond != null) tag.putUUID(BOND, this.bond);
        tag.putInt(TIGHT, this.tight);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.bond = tag.hasUUID(BOND) ? tag.getUUID(BOND) : null;
        this.tight = Math.clamp(tag.getInt(TIGHT), 0, STEPS - 1);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return this.saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
