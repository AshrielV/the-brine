package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;

/**
 * A zinc blaze in a pylon covers all blocks around it with something that nobody can see. When one of them would break, only that comes off, as black flakes of char, and
 * the block stays. Then the blaze has to gather its strength until it can put it back, on all of them at once. If it is fueled, that takes half as long and reaches further,
 * and where a whole block has broken nevertheless it lets something grow into the hole.
 */
public final class Plating extends CagedBlaze {
    private static final String UP = "Up", RANGE = "Range", MISSING = "Missing";
    /** How far it reaches, without fuel and with it. */
    public static final int NEAR = 10, FAR = 15;
    /** Ticks until it can put back what has come off, without fuel and with it. */
    public static final int SLOW = 200, QUICK = 100;
    /** How far the shine runs over the blocks in a tick. */
    public static final float PACE = 0.55F;
    /** Ticks from the beginning of that until it strikes its rods together, and from there until the holes are filled. */
    public static final int STRIKE = 30, GROWTH = 16;
    /** When whoever wants to put something else there notices what it is up to. */
    private static final int NOTICED = 8;
    /** How far away others can see and hear something of it, and how many blocks they hear about at once. */
    private static final double SEEN_FROM = 72;
    static final int MOST = 4096;

    /** All that are up. Both sides have worlds of their own. */
    private static final Map<Level, Set<Plating>> ALL = new ConcurrentHashMap<>();
    /** What has come off in this tick. */
    private static final Map<ServerLevel, List<BlockPos>> PEELED = new ConcurrentHashMap<>();

    private boolean up, fills = true;
    private int range = NEAR;
    /** Those that nothing would save now, and since when. On clients, as far as they have heard. */
    private final Map<BlockPos, Long> bare = new HashMap<>();
    /** Where whole blocks have broken. Only servers know. */
    private final Set<BlockPos> missing = new LinkedHashSet<>();
    /** Holes that something grows into. Clients count for how many ticks it has. */
    private final Map<BlockPos, Integer> growing = new LinkedHashMap<>();
    /** Ticks since the last shine if there is something to fill after it, or -1. Clients only hear whether there is. */
    private int mending = -1;
    /** For how many ticks something has been growing. */
    private int grown;
    /** How often it has let a shine out, how often it has struck its rods together, and how often somebody has kept it from that. */
    private byte shines, strikes, failures;
    // Only on clients: ticks since the last time.
    private boolean heard;
    private int sinceShine = 1000, sinceStrike = 1000, sinceFailure = 1000;
    private final Fade held = new Fade(0.07F, 0), free = new Fade(0.14F, 1);

    public Plating(Pylon pylon) {
        super(pylon);
    }

    /** @param fills whether it lets something grow where a whole block has broken */
    public void setFills(boolean fills) {
        this.fills = fills;
        if (fills || this.missing.isEmpty() && this.mending < 0) return;
        this.missing.clear();
        this.mending = -1;
        this.spread();
    }

    // Everybody in a world

    static void listen(IEventBus bus) {
        bus.addListener((LevelEvent.Unload event) -> {
            if (event.getLevel() instanceof Level level) ALL.remove(level);
            if (event.getLevel() instanceof ServerLevel level) PEELED.remove(level);
        });
        bus.addListener((LevelTickEvent.Post event) -> {
            if (!(event.getLevel() instanceof ServerLevel level)) return;
            List<BlockPos> peeled = PEELED.remove(level);
            if (peeled != null) tell(level, peeled);
        });
    }

    /** All that are up. */
    public static Set<Plating> all(Level level) {
        Set<Plating> all = ALL.get(level);
        if (all == null) return Set.of();
        all.removeIf(one -> !one.isThere(level));
        return all;
    }

    private boolean isThere(Level level) {
        if (!this.up || this.pylonLevel() != level || !level.isLoaded(this.pos())) return false;
        Pylon pylon = Pylon.at(level, this.pos());
        return pylon != null && pylon.job() == this;
    }

    private void join(Level level) {
        ALL.computeIfAbsent(level, one -> ConcurrentHashMap.newKeySet()).add(this);
    }

    /** Where the middle of this block really is, also if that is on a sub-level. */
    private static Vec3 middle(Level level, BlockPos pos) {
        return SubLevels.outside(level, pos, Vec3.atCenterOf(pos));
    }

    /** @param at a real place */
    private boolean reaches(Level level, Vec3 at) {
        return at.closerThan(middle(level, this.pos()), this.range + 0.5);
    }

    /**
     * Something is about to break this block.
     *
     * @param ticks if something has come off of it that recently, it is still the same blow
     * @return whether that only took off what was on it
     */
    static boolean save(ServerLevel level, BlockPos pos, BlockState state, int ticks) {
        Vec3 at = middle(level, pos);
        BlockPos root = Breakage.root(state, pos);
        List<Plating> near = all(level).stream().filter(one -> one.reaches(level, at)).toList();
        long now = level.getGameTime();
        boolean saved = false, peels = false;
        for (Plating one : near) {
            Long since = one.bare.putIfAbsent(root, now);
            peels |= since == null;
            saved |= since == null || now - since < ticks;
        }
        if (peels) PEELED.computeIfAbsent(level, one -> new ArrayList<>()).add(pos);
        else if (!saved && state.isCollisionShapeFullBlock(level, pos)) for (Plating one : near) if (one.range == FAR && one.fills) one.missing.add(pos);
        return saved;
    }

    /** Whether this block would not break. Clients want to know that before they pretend that it is gone. */
    public static boolean isPlated(Level level, BlockPos pos) {
        Set<Plating> all = all(level);
        if (all.isEmpty()) return false;
        BlockState state = level.getBlockState(pos);
        if (!state.canSurvive(level, pos)) return false;
        Vec3 at = middle(level, pos);
        BlockPos root = Breakage.root(state, pos);
        for (Plating one : all) if (one.reaches(level, at) && !one.bare.containsKey(root)) return true;
        return false;
    }

    /** On clients: it has come off from these. */
    static void strip(Level level, List<BlockPos> blocks) {
        for (Plating one : all(level)) {
            for (BlockPos pos : blocks) if (one.reaches(level, middle(level, pos))) one.bare.put(Breakage.root(level.getBlockState(pos), pos), 0L);
        }
    }

    /** Everybody who is close enough sees and hears it. If there is a lot of it, it cracks in a few places, and deeper. */
    private static void tell(ServerLevel level, List<BlockPos> peeled) {
        RandomSource random = level.random;
        int cracks = Math.min(peeled.size(), 5);
        float many = Math.min(peeled.size() / 60F, 1);
        for (int i = 0; i < cracks; i++) {
            Vec3 at = middle(level, peeled.get(peeled.size() <= cracks ? i : random.nextInt(peeled.size())));
            play(level, at, Content.ZINC_CHAR.get(), 0.9F + many * 1.6F, (i == 0 ? 1 - many * 0.35F : 1) * (0.92F + random.nextFloat() * 0.16F));
        }
        for (ServerPlayer player : level.players()) {
            if (!player.connection.hasChannel(CharNews.TYPE)) continue;
            List<BlockPos> near = peeled.stream().filter(pos -> middle(level, pos).closerThan(player.position(), SEEN_FROM)).limit(MOST).toList();
            if (!near.isEmpty()) PacketDistributor.sendToPlayer(player, new CharNews(near));
        }
    }

    // Working

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        int range = fueled ? FAR : NEAR;
        boolean wider = range > this.range, fresh = !this.up;
        if (range != this.range) this.spread();
        this.range = range;
        this.up = true;
        this.join(level);
        if (fresh || wider) this.shine(level, fueled);
        if (this.ticks < 0 && this.mending < 0 && this.growing.isEmpty() && (!this.bare.isEmpty() || fueled && !this.missing.isEmpty())) {
            this.ticks = 0;
            play(level, this.outside(level, this.heart()), SoundEvents.GRINDSTONE_USE, 0.35F, fueled ? 0.75F : 0.55F);
            this.spread();
        }
        if (this.ticks >= 0 && ++this.ticks >= length(fueled)) {
            this.ticks = -1;
            this.shine(level, fueled);
        }
        this.mend(level);
        return true;
    }

    /** How long it takes to put everything back. */
    public static int length(boolean fueled) {
        return fueled ? QUICK : SLOW;
    }

    /** All of them are safe again. */
    private void shine(ServerLevel level, boolean fueled) {
        this.bare.clear();
        this.shines++;
        Vec3 at = this.outside(level, this.heart());
        play(level, at, SoundEvents.BEACON_POWER_SELECT, 0.6F, 1.7F);
        play(level, at, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2F, 0.7F);
        if (fueled && this.mending < 0 && !this.missing.isEmpty()) this.mending = 0;
        this.spread();
    }

    private void mend(ServerLevel level) {
        if (this.mending >= 0 && ++this.mending == NOTICED) this.giveWay(level);
        if (this.mending >= STRIKE) {
            this.mending = -1;
            if (this.pylon().isShut(level)) {
                this.failures++;
                this.spread();
                return;
            }
            for (BlockPos pos : List.copyOf(this.missing)) {
                if (!level.isLoaded(pos)) continue;
                this.missing.remove(pos);
                // Somebody else may have filled it, or the ship that it was on is gone.
                if (level.getBlockState(pos).canBeReplaced() && this.reaches(level, middle(level, pos))) this.growing.put(pos, 0);
            }
            if (this.growing.isEmpty()) return;
            this.grown = 0;
            this.strikes++;
            play(level, this.outside(level, this.heart()), Content.ZINC_BAT.get(), 1.6F, 0.75F);
            this.spread();
        }
        if (this.growing.isEmpty() || ++this.grown < GROWTH) return;
        BlockState filling = Content.copycat();
        this.growing.keySet().forEach(pos -> {
            if (!level.isLoaded(pos) || !level.getBlockState(pos).canBeReplaced()) return;
            // Nobody gets walled in. It tries again the next time.
            if (!level.isUnobstructed(filling, pos, CollisionContext.empty())) this.missing.add(pos);
            else level.setBlockAndUpdate(pos, filling);
        });
        play(level, middle(level, this.growing.keySet().iterator().next()), filling.getSoundType().getPlaceSound(), 1, 0.8F);
        this.growing.clear();
        this.spread();
    }

    /** Where an invar blaze is going to put back what was there, it must not. If it tries, that comes and holds its cage shut. */
    private void giveWay(ServerLevel level) {
        Mason first = null;
        for (BlockPos pos : List.copyOf(this.missing)) {
            Mason other = level.isLoaded(pos) ? Mason.claimant(level, pos) : null;
            if (other == null) continue;
            this.missing.remove(pos);
            if (first == null) first = other;
        }
        if (first != null && !first.restrain(level, this.pos()) && this.missing.isEmpty()) {
            // They are busy with somebody else.
            this.mending = -1;
            this.failures++;
            this.spread();
        }
    }

    @Override
    public boolean pause(ServerLevel level, boolean free) {
        if (this.up) this.drop(level);
        return false;
    }

    @Override
    public void end(ServerLevel level) {
        this.drop(level);
    }

    private void drop(ServerLevel level) {
        this.up = false;
        this.range = NEAR;
        this.ticks = this.mending = -1;
        this.bare.clear();
        this.missing.clear();
        this.growing.clear();
        this.spread();
    }

    // Saving

    @Override
    public void turn(UnaryOperator<BlockPos> turned) {
        List<BlockPos> missing = this.missing.stream().map(pos -> turned.apply(pos.subtract(this.pos())).offset(this.pos())).toList();
        this.missing.clear();
        this.missing.addAll(missing);
    }

    /** Only what is in the same space as the pylon can be found again. */
    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        if (!this.up) return;
        tag.putBoolean(UP, true);
        tag.putInt(RANGE, this.range);
        List<BlockPos> holes = new ArrayList<>(this.missing);
        holes.addAll(this.growing.keySet());
        tag.put(MISSING, new LongArrayTag(holes.stream().map(pos -> pos.subtract(this.pos())).filter(pos -> pos.closerThan(BlockPos.ZERO, FAR + 1)).mapToLong(BlockPos::asLong).toArray()));
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        this.up = tag.getBoolean(UP);
        if (!this.up) return;
        this.range = tag.getInt(RANGE);
        this.missing.clear();
        for (long hole : tag.getLongArray(MISSING)) this.missing.add(BlockPos.of(hole).offset(this.pos()));
    }

    // What clients see

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        this.writeTicks(buffer);
        buffer.writeBoolean(this.up);
        buffer.writeVarInt(this.range);
        buffer.writeByte(this.shines);
        buffer.writeByte(this.strikes);
        buffer.writeByte(this.failures);
        buffer.writeBoolean(this.mending >= 0);
        buffer.writeCollection(this.growing.keySet(), (to, pos) -> to.writeBlockPos(pos));
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        this.readTicks(buffer);
        this.up = buffer.readBoolean();
        this.range = buffer.readVarInt();
        byte shines = buffer.readByte(), strikes = buffer.readByte(), failures = buffer.readByte();
        if (shines != this.shines) this.bare.clear();
        if (this.heard && this.up && shines != this.shines) this.sinceShine = 0;
        if (this.heard && this.up && strikes != this.strikes) this.sinceStrike = 0;
        if (this.heard && this.up && failures != this.failures) this.sinceFailure = 0;
        this.shines = shines;
        this.strikes = strikes;
        this.failures = failures;
        this.mending = buffer.readBoolean() ? 0 : -1;
        List<BlockPos> growing = buffer.readList(from -> from.readBlockPos());
        this.growing.keySet().retainAll(growing);
        for (BlockPos pos : growing) this.growing.putIfAbsent(pos, 0);
        if (!this.heard && this.up) this.held.set(1);
        this.heard = true;
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        Level level = this.pylonLevel();
        if (this.up && level != null) this.join(level);
        if (this.ticks >= 0) this.ticks++;
        this.held.tick(this.up ? 1 : 0);
        this.sinceShine++;
        this.sinceStrike++;
        this.sinceFailure++;
        this.free.tick(this.pylon().isHeld() ? 0 : 1);
        this.growing.replaceAll((pos, age) -> age + 1);
    }

    /** From 0 to 1, whether it is at work. While somebody holds its cage shut it has other worries. */
    public float held(float partialTick) {
        return this.held.get(partialTick) * this.free.get(partialTick);
    }

    /** Ticks since somebody has kept it from filling a hole. */
    public float sinceFailure(float partialTick) {
        return this.sinceFailure + partialTick;
    }

    public int range() {
        return this.range;
    }

    /** Changes with each shine. */
    public int shines() {
        return this.shines;
    }

    /** Ticks since the last one. */
    public float sinceShine(float partialTick) {
        return this.sinceShine + partialTick;
    }

    /** Ticks since it has struck its rods together. */
    public float sinceStrike(float partialTick) {
        return this.sinceStrike + partialTick;
    }

    /** Whether it is about to do that. */
    public boolean isMending() {
        return this.mending >= 0;
    }

    /** Where something grows, and for how many ticks it has. */
    public Map<BlockPos, Integer> growing() {
        return this.growing;
    }

    /** Whether there is something to see of the shine. */
    public boolean isShining(float partialTick) {
        return this.sinceShine(partialTick) * PACE < this.range + 4;
    }

    /** Where it gathers its strength, seen from the corner of the block. */
    public Vec3 heart() {
        return this.place(new Vec3(0.5, 1.1, 0.5));
    }

    @Override
    public AABB extent() {
        AABB box = this.mount().box(new AABB(-1, 0, -1, 2, 3, 2));
        return this.isShining(0) || !this.growing.isEmpty() ? box.minmax(new AABB(BlockPos.ZERO).inflate(this.range + 1)) : box;
    }
}
