package io.github.ashrielv.thebrine.pet;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.CreateMod;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.metal.Glint;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.PrismPower;
import io.github.ashrielv.thebrine.prism.Ascent;
import io.github.ashrielv.thebrine.prism.BlazePrism;
import io.github.ashrielv.thebrine.prism.PrismEntity;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/** Who is in a pylon, and what that looks like. It belongs to a block entity: without Create to one that does nothing else, and with it to one that puts the blaze to work. */
public final class Pylon {
    /** The block entity of a pylon. */
    public interface Holder {
        Pylon pylon();

        /** Every tick, on clients always and on servers if there is something to do. */
        void tick();

        /** There is somebody else in it now, or nobody. */
        default void changed() {
        }

        /** Somebody clicks on it with this hand. Returns whether that is fuel, or something else that it has a use for. */
        default boolean feed(Player player, InteractionHand hand) {
            return false;
        }

        /** Takes that many mB of its fuel, or as much as there is. Returns how much that was. */
        default int drink(int amount) {
            return 0;
        }

        /** Whether there is some of its fuel, also if nobody burns it at the moment. */
        default boolean hasFuel() {
            return false;
        }

        /** The pylons that have what it needs, which nearly always is only this one. */
        default List<Pylon> suppliers(Pylon own) {
            return List.of(own);
        }

        /** The block is gone. */
        default void destroyed() {
        }
    }

    private static final String SOUL = "Soul", PLACER = "Placer", OPEN = "KeepOpen", FUELED = "Fueled", LOOK = "Look", COVERED = "Covered";
    /** Ticks that the cage takes to come to rest. */
    public static final int SWING = 24;
    private static final int SIGHT = 7;
    /** When the blaze bumps into the lid if there is something on top of it, and how long it takes to calm down, in ticks. */
    public static final int[] BUMPS = {12, 24, 31, 38};
    public static final int FIT = 56;
    private static final byte[] NOTHING = {};
    /** How far its rods go round in a tick, in radians. */
    public static final float SPIN = 0.055F;

    private final BlockEntity entity;
    private final Holder holder;
    /** Whether it is not a pylon at all, but what comes out of a caged pipe below a prism. See {@link io.github.ashrielv.thebrine.prism.Guest}. */
    private final boolean guest;
    /** Whether its prism points into a combinerator. */
    private boolean plugged;
    /** How many blazes there are for this at once. Whatever takes some time takes that many times less. */
    private int helpers = 1;
    /** How many of them have been made into one by a combinerator. Whatever that does is that much larger instead. */
    private int magnitude = 1;
    @Nullable
    private Soul soul;
    /** Who has put it there. Wild blazes listen to them as well once they are in a pylon. */
    @Nullable
    private UUID placer;
    @Nullable
    private PylonJob job;
    /** What it does in a prism on top of its pylon, and how far it has got on its way up there. */
    @Nullable
    private PylonJob power;
    private final Ascent ascent = new Ascent();
    /** Whether its cage stays open while the blaze has nothing to do, or null if nobody has decided that. */
    @Nullable
    private Boolean keptOpen;
    /** Whether it burns molten metal, or lava, right now. */
    private boolean fueled;
    /** Whether there was something on top of it the last time that it has looked, and until when it is upset about that. Only servers know. */
    private boolean covered, fresh;
    private long upset;
    /** Until when somebody holds its cage shut. Only servers know that, and clients only as long as it is upset about it. */
    private long shut;
    private boolean held;
    // Only clients keep track of these. Whoever draws it without any ticks, such as Create on its contraptions, gets a cage at rest.
    private boolean open;
    private int sinceMoved = SWING, fit = FIT;
    private float yaw, yawO, pitch, pitchO, fire, fireO;

    public <T extends BlockEntity & Holder> Pylon(T entity) {
        this.entity = entity;
        this.holder = entity;
        this.guest = false;
        this.open = entity.getBlockState().getOptionalValue(BlazePylon.OPEN).orElse(true);
    }

    /** The one that a prism sees at the end of its pipe. */
    public Pylon(PrismEntity prism, Holder holder) {
        this.entity = prism;
        this.holder = holder;
        this.guest = true;
    }

    /** The one that lives in the block entity at this place, which is a prism for a guest. */
    @Nullable
    public static Pylon find(BlockGetter level, BlockPos address) {
        return level.getBlockEntity(address) instanceof PrismEntity prism ? prism.guest().pylon() : at(level, address);
    }

    /** See {@link #find}. For all but guests, that is where the pylon is. */
    public BlockPos address() {
        return this.entity.getBlockPos();
    }

    /** Whether it is still there, and that place is loaded. */
    public boolean isHere(Level level) {
        return this.level() == level && level.isLoaded(this.address()) && find(level, this.address()) == this;
    }

    public boolean isGuest() {
        return this.guest;
    }

    /** On both sides, every tick: whether its prism points into a combinerator. Then nothing may come out of that. */
    public void plug(boolean plugged) {
        this.plugged = plugged;
    }

    /** Whether its prism points into a combinerator. */
    public boolean isPlugged() {
        return this.plugged;
    }

    /** On both sides: its power for as long as something may come out of its prism, and null if there is none. */
    @Nullable
    public PylonJob shown() {
        return this.plugged ? null : this.power;
    }

    /** At least 1, on both sides. */
    public int helpers() {
        return this.helpers;
    }

    /** Only on servers. */
    public void setHelpers(int helpers) {
        if (this.helpers == Math.max(helpers, 1)) return;
        this.helpers = Math.max(helpers, 1);
        this.fresh = true;
    }

    /** At least 1, on both sides. */
    public int magnitude() {
        return this.magnitude;
    }

    /** Only on servers. */
    public void setMagnitude(int magnitude) {
        if (this.magnitude == Math.max(magnitude, 1)) return;
        this.magnitude = Math.max(magnitude, 1);
        this.fresh = true;
    }

    /** All pylons that whatever it does draws on. */
    public List<Pylon> suppliers() {
        return this.holder.suppliers(this);
    }

    /** The one at this place, or null if there is none. */
    @Nullable
    public static Pylon at(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof Holder holder ? holder.pylon() : null;
    }

    @Nullable
    public Soul soul() {
        return this.soul;
    }

    @Nullable
    public UUID placer() {
        return this.placer;
    }

    public void setPlacer(UUID placer) {
        this.placer = placer;
        this.setChanged();
    }

    /** Whether its cage stays open while the blaze is idle. Without Create they never do anything else, so it does unless somebody has shut it. */
    public boolean isKeptOpen() {
        return this.keptOpen != null ? this.keptOpen : !CreateMod.isLoaded();
    }

    void setKeptOpen(boolean open) {
        this.keptOpen = open;
        this.setChanged();
    }

    /** There is something new to save. */
    public void setChanged() {
        this.entity.setChanged();
    }

    /** Where the pylon is, or where the pipe ends that takes its place. */
    public BlockPos pos() {
        return this.guest ? this.entity.getBlockPos().relative(this.mount().base()) : this.entity.getBlockPos();
    }

    /** Which way it points. */
    public Mount mount() {
        return this.guest ? BlazePrism.mount(this.entity.getBlockState()) : Mount.of(this.entity.getBlockState());
    }

    @Nullable
    public Level level() {
        return this.entity.getLevel();
    }

    @Nullable
    public PylonJob job() {
        return this.job;
    }

    public void setJob(@Nullable PylonJob job) {
        this.job = job;
    }

    /** Not every kind of blaze has one. */
    @Nullable
    public PylonJob power() {
        return this.power;
    }

    public void setPower(@Nullable PylonJob power) {
        this.power = power;
    }

    /** Only on servers: something takes more fuel than usual. Returns how much there was. */
    public int drink(int amount) {
        return this.holder.drink(amount);
    }

    /** Only on servers: whether there is some fuel for it, also while it is idle. */
    public boolean hasFuel() {
        return this.holder.hasFuel();
    }

    /** Whether nothing but its rods goes up into a prism. */
    public boolean staysHome() {
        return !this.plugged && this.power instanceof PrismPower power && power.staysHome();
    }

    public Ascent ascent() {
        return this.ascent;
    }

    public boolean isFueled() {
        return this.fueled;
    }

    /** Whether it has something to burn, or still is burning the last of it. Only on servers. */
    public boolean hasFire() {
        return this.fueled || this.hasFuel();
    }

    private void change(@Nullable Soul soul) {
        // Still the same one, so that nobody has to draw it anew.
        if (soul == null ? this.soul == null : soul.equals(this.soul)) return;
        this.soul = soul;
        this.fueled = false;
        this.ascent.cancel();
        this.holder.changed();
    }

    // Something on top of it

    /** Only on servers. Returns whether there is something at the top that keeps the cage shut. If that is new, whoever is in there has something to say about it. */
    public boolean lookUp(ServerLevel level) {
        boolean covered = BlazePylon.isCovered(level, this.pos(), this.entity.getBlockState());
        if (covered == this.covered) return covered;
        this.covered = covered;
        this.setChanged();
        if (covered) this.complain(level);
        return covered;
    }

    /** Only on servers: it tries to open its cage, and cannot. */
    public void complain(ServerLevel level) {
        if (!this.isUpset(level)) this.rage(level, false);
    }

    private void rage(ServerLevel level, boolean held) {
        if (this.soul == null) return;
        this.upset = level.getGameTime() + FIT;
        level.blockEvent(this.pos(), this.entity.getBlockState().getBlock(), BlazePylon.COMPLAINT, held ? 1 : 0);
    }

    /** Only on servers: somebody else keeps the cage shut for so many ticks, and whoever is in there tries to get out. */
    public void shut(ServerLevel level, int ticks) {
        this.shut = level.getGameTime() + ticks;
        this.rage(level, true);
    }

    public boolean isShut(ServerLevel level) {
        return level.getGameTime() < this.shut;
    }

    /** On clients: whether somebody holds it shut, and it is still upset about that. */
    public boolean isHeld() {
        return this.held && this.fit < FIT;
    }

    public boolean isUpset(ServerLevel level) {
        return level.getGameTime() < this.upset;
    }

    void begin(boolean held) {
        this.fit = 0;
        this.held = held;
    }

    /** Every tick on clients. Those with a snort of their own use that. */
    private void rage(Level level, BlockPos pos) {
        if (this.fit >= FIT) return;
        // It has been let out in the meantime.
        if (this.soul == null || !this.held && !BlazePylon.isCovered(level, pos, this.entity.getBlockState())) this.fit = FIT;
        this.fit++;
        RandomSource random = level.random;
        for (int i = 0; i < BUMPS.length; i++) {
            if (this.fit == BUMPS[i] + 4) level.playLocalSound(pos, SoundEvents.CHAIN_STEP, SoundSource.BLOCKS, 0.9F, 0.8F + random.nextFloat() * 0.3F, false);
            if (this.fit != BUMPS[i]) continue;
            Metal metal = this.soul.metal();
            SoundEvent snort = metal == Metal.ZINC ? Content.ZINC_SNORT.get() : metal == Metal.BRONZE ? Content.BRONZE_SNORT.get() : SoundEvents.BLAZE_HURT;
            // The third one follows too soon for that.
            if (i != 2) level.playLocalSound(pos, snort, SoundSource.BLOCKS, 1.6F, 0.82F + random.nextFloat() * 0.12F, false);
            level.playLocalSound(pos, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1.2F, 0.7F + random.nextFloat() * 0.2F, false);
            level.playLocalSound(pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.7F, 1.2F + random.nextFloat() * 0.2F, false);
            BlockParticleOption dust = new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(pos.relative(this.mount().top())));
            for (int n = 0; n < (this.held ? 0 : 5); n++) {
                Direction side = Direction.Plane.HORIZONTAL.getRandomDirection(random);
                double along = random.nextDouble() - 0.5, x = side.getStepX() * 0.55 + side.getStepZ() * along, z = side.getStepZ() * 0.55 + side.getStepX() * along;
                Vec3 at = this.mount().place(new Vec3(0.5 + x, 1.02, 0.5 + z)), way = this.mount().way(new Vec3(x * 0.1, 0, z * 0.1));
                level.addParticle(dust, pos.getX() + at.x, pos.getY() + at.y, pos.getZ() + at.z, way.x, way.y, way.z);
            }
        }
    }

    /** Ticks since it has begun to bump its head into the lid, or {@link #FIT} if it does not. */
    public float fit(float partialTick) {
        return Math.min(this.fit + partialTick, FIT);
    }

    // What clients hear

    /** Only on servers. Tells everybody around if something has changed that they can see. */
    public void announce(boolean fueled) {
        // Each of them has to be asked, also after one of them has said yes.
        boolean news = this.ascent.takeNews() | this.fresh;
        this.fresh = false;
        if (this.job != null) news |= this.job.takeNews();
        if (this.power != null) news |= this.power.takeNews();
        if (fueled == this.fueled && !news) return;
        this.fueled = fueled;
        if (!(this.level() instanceof ServerLevel level)) return;
        List<ServerPlayer> watching = level.getChunkSource().chunkMap.getPlayers(new ChunkPos(this.address()), false);
        if (watching.isEmpty()) return;
        PylonNews what = new PylonNews(this.address(), fueled, this.look(level.registryAccess()));
        for (ServerPlayer player : watching) if (player.connection.hasChannel(PylonNews.TYPE)) PacketDistributor.sendToPlayer(player, what);
    }

    void hear(boolean fueled, byte[] look) {
        this.fueled = fueled;
        Level level = this.level();
        if (look.length == 0 || level == null) return;
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(look), level.registryAccess(), ConnectionType.NEOFORGE);
        this.ascent.read(buffer);
        this.helpers = Math.max(buffer.readVarInt(), 1);
        this.magnitude = Math.max(buffer.readVarInt(), 1);
        read(this.job, buffer);
        read(this.power, buffer);
    }

    private static void read(@Nullable PylonJob job, RegistryFriendlyByteBuf buffer) {
        byte[] look = buffer.readByteArray();
        if (job != null && look.length > 0) job.read(new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(look), buffer.registryAccess(), ConnectionType.NEOFORGE));
    }

    private byte[] look(RegistryAccess registries) {
        return this.soul == null ? NOTHING : bytes(registries, buffer -> {
            this.ascent.write(buffer);
            buffer.writeVarInt(this.helpers);
            buffer.writeVarInt(this.magnitude);
            buffer.writeByteArray(this.job == null ? NOTHING : bytes(registries, this.job::write));
            buffer.writeByteArray(this.power == null ? NOTHING : bytes(registries, this.power::write));
        });
    }

    private static byte[] bytes(RegistryAccess registries, Consumer<RegistryFriendlyByteBuf> writer) {
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries, ConnectionType.NEOFORGE);
        try {
            writer.accept(buffer);
            byte[] look = new byte[buffer.readableBytes()];
            buffer.readBytes(look);
            return look;
        } finally {
            buffer.release();
        }
    }

    // Saving

    public void save(CompoundTag tag) {
        if (this.soul != null) Soul.CODEC.encodeStart(NbtOps.INSTANCE, this.soul).ifSuccess(soul -> tag.put(SOUL, soul));
        if (this.placer != null) tag.putUUID(PLACER, this.placer);
        if (this.keptOpen != null) tag.putBoolean(OPEN, this.keptOpen);
        if (this.covered) tag.putBoolean(COVERED, true);
        this.ascent.save(tag);
    }

    public void load(CompoundTag tag) {
        this.placer = tag.hasUUID(PLACER) ? tag.getUUID(PLACER) : null;
        this.keptOpen = tag.contains(OPEN) ? tag.getBoolean(OPEN) : null;
        this.covered = tag.getBoolean(COVERED);
        this.change(tag.contains(SOUL, Tag.TAG_COMPOUND) ? Soul.CODEC.parse(NbtOps.INSTANCE, tag.getCompound(SOUL)).result().orElse(null) : null);
        this.ascent.load(tag);
    }

    /** What a client needs on top of that when it sees the pylon for the first time. */
    public void saveLook(CompoundTag tag) {
        // Clients ignore an empty tag, but have to know that somebody has left.
        tag.putBoolean(FUELED, this.fueled);
        if (this.level() instanceof ServerLevel level) tag.putByteArray(LOOK, this.look(level.registryAccess()));
    }

    public void loadLook(CompoundTag tag) {
        this.hear(tag.getBoolean(FUELED), tag.getByteArray(LOOK));
    }

    /** From the item to the block. */
    public void take(@Nullable Soul soul) {
        this.change(soul);
    }

    /** Another blaze of the same kind goes on with what this one has been doing. */
    public void relieve(Soul soul) {
        if (this.soul == null || this.soul.metal() != soul.metal()) this.change(soul);
        else this.soul = soul;
    }

    public void give(DataComponentMap.Builder builder) {
        if (this.soul != null) builder.set(Content.SOUL.get(), this.soul);
    }

    /** What is on the item does not have to be in the rest of it as well. */
    public static void forget(CompoundTag tag) {
        for (String key : new String[]{SOUL, PLACER, OPEN, COVERED, FUELED, LOOK}) tag.remove(key);
        Ascent.forget(tag);
    }

    // Looks

    /** Every tick on clients. */
    public void watch() {
        Level level = this.level();
        if (level == null) return;
        BlockPos pos = this.pos();
        BlockState state = this.entity.getBlockState();
        boolean open = state.getOptionalValue(BlazePylon.OPEN).orElse(true);
        if (this.sinceMoved < SWING) this.sinceMoved++;
        if (open != this.open) {
            this.open = open;
            this.sinceMoved = 0;
        }
        this.yawO = this.yaw;
        this.pitchO = this.pitch;
        this.fireO = this.fire;
        this.fire = Mth.approach(this.fire, this.fueled && this.soul != null ? 1 : 0, 0.07F);
        if (this.job != null) this.job.watch(this.fueled);
        if (this.shown() != null) this.shown().watch(this.fueled);
        this.ascent.watch(this.shown() instanceof PrismPower power && power.holdsStill(), spin(level, pos, 0), SPIN);
        if (!this.guest) this.rage(level, pos);
        if (state.getBlock() instanceof LitPylon lit) lit.burn(level, pos, state);
        if (this.soul == null) return;
        // While it is fueled it looks straight ahead, unless it is up in a prism.
        boolean high = this.ascent.ticks() > Ascent.HEAD && !this.staysHome();
        Vec3 middle = SubLevels.outside(level, pos, Vec3.atCenterOf(high ? pos.relative(this.mount().top()) : pos));
        Player near = this.fueled && !high ? null : level.getNearestPlayer(middle.x, middle.y, middle.z, SIGHT, false);
        float yaw = 0, pitch = 0;
        if (near != null) {
            Vec3 way = SubLevels.turnInside(level, pos, near.getEyePosition().subtract(middle));
            yaw = Mth.wrapDegrees((float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90 - (this.mount().isOnWall() ? this.mount().top() : this.mount().front()).toYRot());
            pitch = Mth.clamp((float) -(Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG), -35, 25);
        }
        this.yaw += Mth.wrapDegrees(yaw - this.yaw) * 0.2F;
        this.pitch += (pitch - this.pitch) * 0.2F;
        RandomSource random = level.random;
        // All of that comes out of the brazier.
        if (this.guest) return;
        Metal metal = this.soul.metal();
        if (random.nextInt(this.fueled ? 3 : 9) == 0) {
            Vec3 at = this.mount().place(new Vec3(0.25 + random.nextDouble() * 0.5, 0.5 + random.nextDouble() * 0.4, 0.25 + random.nextDouble() * 0.5)), rise = this.fueled ? this.mount().way(new Vec3(0, 0.07, 0)) : new Vec3(0, 0.02, 0);
            level.addParticle(metal == null ? ParticleTypes.SMALL_FLAME : Glint.flame(metal, 0.6F), pos.getX() + at.x, pos.getY() + at.y, pos.getZ() + at.z, rise.x, rise.y, rise.z);
        }
        if (random.nextInt(this.fueled ? 50 : 160) == 0) level.playLocalSound(pos, SoundEvents.BLAZE_BURN, SoundSource.BLOCKS, 0.35F, (this.fueled ? 0.6F : 0.8F) + random.nextFloat() * 0.4F, false);
    }

    /** How far its rods have gone round on their usual way, in radians. Works without any ticks. */
    public static float spin(Level level, BlockPos pos, float partialTick) {
        return (level.getGameTime() % 72000 + partialTick + (pos.hashCode() & 255)) * SPIN;
    }

    public boolean isOpen() {
        return this.open;
    }

    /** Ticks since the cage has begun to open or to close, but no more than {@link #SWING}. */
    public float sinceMoved(float partialTick) {
        return Math.min(this.sinceMoved + partialTick, SWING);
    }

    /** Where it looks, in degrees away from the front. */
    public float yaw(float partialTick) {
        return this.yawO + Mth.wrapDegrees(this.yaw - this.yawO) * partialTick;
    }

    public float pitch(float partialTick) {
        return Mth.lerp(partialTick, this.pitchO, this.pitch);
    }

    /** From 0 to 1, how much it looks like somebody who burns molten metal. */
    public float fire(float partialTick) {
        return Mth.lerp(partialTick, this.fireO, this.fire);
    }
}
