package io.github.ashrielv.thebrine.deck;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.Aboard;
import io.github.ashrielv.thebrine.compat.Stowage;
import io.github.ashrielv.thebrine.compat.SubLevels;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Keeps a ship and all that is mounted on it. Clients only know its name. */
public class EnchantedBubbleEntity extends BlockEntity {
    /** Everywhere on servers, so that explosions find them. */
    private static final Map<Level, Set<EnchantedBubbleEntity>> ALL = new WeakHashMap<>();
    private static final String CARGO = "Cargo", MASS = "Mass", NAME = "Name", AT = "At", COUNT = "Count";
    /** Ticks between two ripples from the same place. Whoever keeps the button pressed hits it all the time. */
    private static final int PAUSE = 4;
    /** From how fast on it runs into something and does not just touch it, and when it cannot get any louder, in blocks a second. */
    private static final double SOFT = 1.5, HARD = 14;
    /** So long after it has touched the ground it still rolls over that, in ticks. */
    private static final int TOUCH = 10;

    /** All that is in it. Only {@link Stowage} knows more about it. */
    private CompoundTag cargo = new CompoundTag();
    private double mass;
    private String name = "";
    private Vec3 at = Vec3.ZERO;
    private int count;
    private long last;
    /** How fast it has run into something since the last tick, in blocks a second, and when it has last touched anything or made a sound of that. */
    private double knock;
    private long touched = Long.MIN_VALUE / 2, knocked = Long.MIN_VALUE / 2;
    /** Which of its sides is at the bottom. */
    @Nullable
    private Direction bottom;
    // Only on clients.
    private int since = 1000;

    public EnchantedBubbleEntity(BlockPos pos, BlockState state) {
        super(Content.ENCHANTED_BUBBLE_ENTITY.get(), pos, state);
    }

    public void fill(CompoundTag cargo, double mass, String name) {
        this.cargo = cargo;
        this.mass = mass;
        this.name = name;
        this.sync();
    }

    public CompoundTag cargo() {
        return this.cargo;
    }

    /** What the bubble itself weighs, or 0 if it does not know yet. */
    public double mass() {
        return this.mass;
    }

    /** That of the ship, or nothing if it has none. */
    public String name() {
        return this.name;
    }

    // Ripples

    /** @param real where, in the world */
    static void shake(ServerLevel level, Vec3 real, double range) {
        for (EnchantedBubbleEntity bubble : List.copyOf(ALL.getOrDefault(level, Set.of()))) {
            Vec3 there = SubLevels.inside(level, bubble.worldPosition, real);
            if (!bubble.isRemoved() && there.distanceTo(Vec3.atCenterOf(bubble.worldPosition)) <= range + 1) bubble.ripple(there);
        }
    }

    void touch(Player player) {
        Vec3 from = SubLevels.inside(this.level, this.worldPosition, player.getEyePosition()), way = SubLevels.turnInside(this.level, this.worldPosition, player.getLookAngle());
        this.ripple(new AABB(this.worldPosition).clip(from, from.add(way.scale(16))).orElse(from));
    }

    /** @param at where it has been hit, as the block sees it. The closest place on its surface counts. */
    void ripple(Vec3 at) {
        if (!(this.level instanceof ServerLevel server) || server.getGameTime() - this.last < PAUSE) return;
        this.last = server.getGameTime();
        Vec3 in = at.subtract(Vec3.atCenterOf(this.worldPosition));
        double most = Math.max(Math.max(Math.abs(in.x), Math.abs(in.y)), Math.abs(in.z));
        this.at = most < 1.0E-4 ? new Vec3(0, 0.5, 0) : in.scale(0.5 / most);
        this.count++;
        this.sync();
        Vec3 real = SubLevels.outside(server, this.worldPosition, Vec3.atCenterOf(this.worldPosition));
        server.playSound(null, real.x, real.y, real.z, Content.BUBBLE_HIT.get(), SoundSource.BLOCKS, 1, 0.95F + server.random.nextFloat() * 0.1F);
    }

    /** It touches something. Sable calls this for each contact, over and over. */
    public void knock(double speed) {
        if (this.level == null) return;
        this.touched = this.level.getGameTime();
        this.knock = Math.max(this.knock, speed);
    }

    /** The harder it runs into something, the louder and deeper that is. If it only rolls over, each side that comes down makes a sound. */
    private void tumble(ServerLevel level) {
        long now = level.getGameTime();
        Vec3 down = SubLevels.turnInside(level, this.worldPosition, new Vec3(0, -1, 0));
        Direction before = this.bottom;
        this.bottom = Direction.getNearest(down.x, down.y, down.z);
        double speed = this.knock;
        this.knock = 0;
        boolean hard = speed > SOFT, over = before != null && before != this.bottom && now - this.touched < TOUCH;
        if (!hard && !over || now - this.knocked < PAUSE) return;
        this.knocked = now;
        float force = (float) Mth.clamp((speed - SOFT) / (HARD - SOFT), 0, 1);
        Vec3 real = SubLevels.outside(level, this.worldPosition, Vec3.atCenterOf(this.worldPosition));
        if (hard) level.playSound(null, real.x, real.y, real.z, Content.BUBBLE_IMPACT.get(), SoundSource.BLOCKS, 0.4F + 1.2F * force, 1.15F - 0.3F * force);
        else level.playSound(null, real.x, real.y, real.z, Content.BUBBLE_TUMBLE.get(), SoundSource.BLOCKS, 0.7F, 0.9F + level.random.nextFloat() * 0.2F);
    }

    void tick() {
        if (this.level instanceof ServerLevel server) {
            Aboard.keepAboveVoid(server, this.worldPosition);
            this.tumble(server);
            return;
        }
        this.since++;
        if (this.level != null && this.level.random.nextInt(600) == 0) {
            this.level.playLocalSound(this.worldPosition, Content.BUBBLE_AMBIENT.get(), SoundSource.BLOCKS, 0.15F, 0.95F + this.level.random.nextFloat() * 0.1F, false);
        }
    }

    /** Where the last ripple has begun, from the middle of the block. */
    public Vec3 at() {
        return this.at;
    }

    /** Ticks since then. */
    public float since(float partialTick) {
        return this.since + partialTick;
    }

    // Saving

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level instanceof ServerLevel) ALL.computeIfAbsent(this.level, one -> Collections.newSetFromMap(new WeakHashMap<>())).add(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        Set<EnchantedBubbleEntity> all = ALL.get(this.level);
        if (all != null) all.remove(this);
    }

    private void sync() {
        this.setChanged();
        if (this.level != null) this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(CARGO, this.cargo);
        tag.putDouble(MASS, this.mass);
        tag.putString(NAME, this.name);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.cargo = tag.getCompound(CARGO);
        this.mass = tag.getDouble(MASS);
        this.name = tag.getString(NAME);
        if (!tag.contains(COUNT)) return;
        this.at = new Vec3(tag.getDouble(AT + "X"), tag.getDouble(AT + "Y"), tag.getDouble(AT + "Z"));
        if (tag.getInt(COUNT) != this.count && tag.getInt(COUNT) > 0) this.since = 0;
        this.count = tag.getInt(COUNT);
    }

    /** A ship may be a lot, and clients need nothing of it. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putDouble(MASS, this.mass);
        tag.putString(NAME, this.name);
        tag.putDouble(AT + "X", this.at.x);
        tag.putDouble(AT + "Y", this.at.y);
        tag.putDouble(AT + "Z", this.at.z);
        tag.putInt(COUNT, this.count);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
