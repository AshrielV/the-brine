package io.github.ashrielv.thebrine.metal;

import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.Cannons;
import io.github.ashrielv.thebrine.compat.Hulls;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.mixin.FireworkRocketInvoker;
import io.github.ashrielv.thebrine.mixin.ProjectileInvoker;
import io.github.ashrielv.thebrine.pet.Bond;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.entity.projectile.windcharge.AbstractWindCharge;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import io.github.ashrielv.thebrine.prism.PrismEntity;

/**
 * Keeps a cube of force up around its pylon. Each of the six walls swallows whatever somebody shoots at it from the outside until that was too much for it, and is
 * back after the time that a constantan blaze takes for that. What explodes outside does nothing to the blocks inside, not even if it breaks a wall. If it is fueled,
 * the cube is larger, and becomes one with others of its kind. It happens in the space that the pylon is in, so on a sub-level of Sable it turns with that.
 */
public final class Bastion extends CagedBlaze {
    /** What cannot get through it. */
    public enum Mode {
        PROJECTILES, ENTITIES, SUB_LEVELS
    }

    /** What a wall can take, and how much more than that for each other cube that it is joined with. */
    public static final float HEALTH = 10, BUFF = 10;
    /** From the middle to its walls, without fuel and with it, and how much of that it gets larger in a tick. */
    public static final double SMALL = 4.5, LARGE = 8.5;
    private static final double GROWTH = 0.5;
    /** The same for a single wall in front of a prism, and what that can take. */
    public static final double PANE = 4.5, LARGE_PANE = 7.5;
    public static final float PANE_HEALTH = 30, LARGE_PANE_HEALTH = 60;
    /** From the middle of the pylon to the end of the nozzle, how much closer or further away the wall gets in a tick, and how far behind it everything is safe from explosions. */
    private static final double NOZZLE = 2.5, PACE = 0.25, SHADOW = 64;
    /** Ticks until a broken wall is back, as with those of the free ones. */
    public static final int DOWN = 40;
    /** Ticks for which one can still see something of a wall that is gone. */
    public static final int LEFTOVER = 18;
    /** For how long one can see where something has hit it. */
    public static final int RIPPLE = 14;
    /** Ticks between two looks at whether everybody still belongs to the same team. */
    private static final int REVIEW = 40;
    private static final String WALLS = "Walls", HALF = "Half", FAR = "Far";
    private static final Direction[] SIDES = Direction.values();
    private static final Logger LOGGER = LogUtils.getLogger();

    /** All that are up in a world, and how often something about them has changed. */
    private static final class Realm {
        final List<Bastion> all = new ArrayList<>();
        int changes;
        long checked = -1;

        void check(Level level) {
            if (this.checked == level.getGameTime()) return;
            this.checked = level.getGameTime();
            if (this.all.removeIf(one -> !one.isThere(level)) | this.checked % REVIEW == 0) this.changes++;
        }
    }

    /** Both sides have worlds of their own. */
    private static final Map<Level, Realm> REALMS = new ConcurrentHashMap<>();

    /** Where somebody has hit a wall, seen from the middle, and how many ticks ago. */
    public static final class Ripple {
        public final Vec3 at;
        private int age;

        private Ripple(Vec3 at) {
            this.at = at;
        }

        public float age(float partialTick) {
            return this.age + partialTick;
        }
    }

    /** Whether there is only the wall in front of a prism. Its cube then is behind that wall, and nothing but a way to reckon with it. */
    private final boolean pane;
    private int distance = 1;
    private double far = 1, farO = 1;
    private final float[] health = new float[6];
    /** How often each wall was hit, and where the last time, seen from the middle. */
    private final byte[] hits = new byte[6];
    private final Vec3[] spots = new Vec3[6];
    private boolean up, full, fueled;
    private Mode mode = Mode.PROJECTILES;
    private double half = SMALL, halfO = SMALL;
    @Nullable
    private Cube cube;
    /** Those that are one with it, and itself. */
    private List<Bastion> joined = List.of(this);
    private int seen = -1;
    /** Where the shots around it were in the last tick, in its own space, as that may move as well. */
    private final Map<Projectile, Vec3> paths = new WeakHashMap<>();
    /** Clients need these to tell friends from foes, also if the owner is far away. */
    private String owner = "";
    private boolean pvp = true;
    // Only on servers.
    private final int[] down = new int[6];
    @Nullable
    private BastionWalls walls;
    private final Hulls hulls = new Hulls();
    // Only on clients.
    private boolean heard;
    private final int[] age = new int[6], ended = new int[6];
    private final boolean[] broken = new boolean[6];
    private final Fade[] flash = new Fade[6];
    private final Fade held = new Fade(0.08F, 0), jolt = new Fade(0.12F, 0), glance = new Fade(0.15F, 0);
    private final List<List<Ripple>> ripples = new ArrayList<>();
    private int looks, layout;
    private Vec3 lookedAt = Vec3.ZERO;

    public Bastion(Pylon pylon) {
        this(pylon, false);
    }

    Bastion(Pylon pylon, boolean pane) {
        super(pylon);
        this.pane = pane;
        if (pane) this.half = this.halfO = PANE;
        Arrays.fill(this.spots, Vec3.ZERO);
        Arrays.fill(this.ended, LEFTOVER);
        for (int i = 0; i < 6; i++) {
            this.flash[i] = new Fade(0.1F, 0);
            this.ripples.add(new ArrayList<>());
        }
    }

    // Everybody in a world

    /** All that are up. */
    static List<Bastion> all(Level level) {
        Realm realm = REALMS.get(level);
        if (realm == null) return List.of();
        realm.check(level);
        return List.copyOf(realm.all);
    }

    private boolean isThere(Level level) {
        if (!this.up || this.pylonLevel() != level || !level.isLoaded(this.pos())) return false;
        return at(level, this.home()) == this;
    }

    /** The block that knows it: its pylon, or its prism if it has come there through a pipe. Then there is no pylon behind that. */
    private BlockPos home() {
        return this.pylon().isGuest() ? this.pos().relative(this.mount().top()) : this.pos();
    }

    /** The one of this pylon, or of this prism with a hood, that is at work, or null. */
    @Nullable
    static Bastion at(Level level, BlockPos pos) {
        if (!level.isLoaded(pos)) return null;
        Pylon pylon = level.getBlockEntity(pos) instanceof PrismEntity prism ? prism.guest().pylon() : Pylon.at(level, pos);
        if (pylon == null) return null;
        if (pylon.power() instanceof Bulwark bulwark && bulwark.shield().up) return bulwark.shield();
        return pylon.job() instanceof Bastion bastion ? bastion : null;
    }

    /** Joins the others, or leaves them, and finds out what has changed about them. */
    private void mingle(Level level) {
        Realm realm = this.up ? REALMS.computeIfAbsent(level, one -> new Realm()) : REALMS.get(level);
        boolean full = !this.pane && this.up && this.fueled && this.half == LARGE;
        if (realm != null) {
            realm.check(level);
            if (this.up ? !realm.all.contains(this) && realm.all.add(this) : realm.all.remove(this)) realm.changes++;
            if (full != this.full) realm.changes++;
        }
        this.full = full;
        if (realm != null && this.seen != realm.changes || this.cube == null || this.cube.half() != this.half || this.pane && !this.cube.middle().equals(this.middle())) {
            this.seen = realm == null ? -1 : realm.changes;
            this.join(realm == null ? List.of() : realm.all);
        }
    }

    // Its shape

    Vec3 middle() {
        Vec3 middle = Vec3.atCenterOf(this.pos());
        return this.pane ? middle.add(this.offset(this.far, this.half)) : middle;
    }

    private Vec3 offset(double far, double half) {
        return Vec3.atLowerCornerOf(this.mount().top().getNormal()).scale(NOZZLE + far - half);
    }

    /** On clients: where its middle is, seen from the middle of the pylon. */
    public Vec3 offset(float partialTick) {
        return this.pane ? this.offset(Mth.lerp(partialTick, this.farO, this.far), this.half(partialTick)) : Vec3.ZERO;
    }

    /** How far the wall is away from the nozzle, in blocks. */
    void setDistance(int distance) {
        if (this.distance == distance) return;
        this.distance = distance;
        this.spread();
    }

    /** Only while it is up. */
    public Cube cube() {
        if (this.cube == null) this.join(List.of());
        return this.cube;
    }

    BlockPos place() {
        return this.pos();
    }

    /** From a real place to one in the space that its blocks are in. */
    Vec3 inside(Vec3 real) {
        Level level = this.pylonLevel();
        return level == null ? real : SubLevels.inside(level, this.pos(), real);
    }

    private Vec3 outside(Vec3 at) {
        Level level = this.pylonLevel();
        return level == null ? at : SubLevels.outside(level, this.pos(), at);
    }

    private boolean isInside(BlockPos block) {
        BlockPos pos = this.pos();
        return Math.abs(block.getX() - pos.getX()) <= Cube.REACH && Math.abs(block.getY() - pos.getY()) <= Cube.REACH && Math.abs(block.getZ() - pos.getZ()) <= Cube.REACH;
    }

    /** Whether both are large, overlap, and belong to friends. */
    private boolean joins(Bastion other) {
        BlockPos pos = this.pos(), there = other.pos();
        int reach = 2 * Cube.REACH;
        if (!this.full || !other.full || Math.abs(pos.getX() - there.getX()) > reach || Math.abs(pos.getY() - there.getY()) > reach || Math.abs(pos.getZ() - there.getZ()) > reach) return false;
        PlayerTeam team = this.team();
        return Objects.equals(this.placer(), other.placer()) || team != null && team == other.team();
    }

    /** Works out with whom it is one, how much its walls can take from that, and what is left of them. */
    private void join(List<Bastion> all) {
        List<Bastion> joined = new ArrayList<>(List.of(this));
        if (this.full) {
            ArrayDeque<Bastion> next = new ArrayDeque<>(joined);
            while (!next.isEmpty()) {
                Bastion one = next.poll();
                for (Bastion other : all) {
                    if (joined.contains(other) || !one.joins(other)) continue;
                    joined.add(other);
                    next.add(other);
                }
            }
        }
        float before = this.strength();
        this.joined = List.copyOf(joined);
        float more = this.strength() - before;
        if (more != 0 && !this.isClient()) {
            for (int i = 0; i < 6; i++) if (this.health[i] > 0) this.health[i] = Math.min(this.health[i] + Math.max(more, 0), this.strength());
            this.spread();
        }
        this.cube = new Cube(this.middle(), this.half, joined.size() == 1 ? null : this.gone(), this.pane ? List.of(this.shadow()) : joined.stream().map(one -> Cube.room(one.middle(), one == this ? this.half : LARGE)).toList());
        this.layout++;
    }

    /** Everything behind a single wall. Whether something gets there through that wall is another question. */
    private AABB shadow() {
        Direction top = this.mount().top();
        Vec3 wall = this.middle().add(Vec3.atLowerCornerOf(top.getNormal()).scale(this.half));
        return AABB.ofSize(wall, SHADOW * 2, SHADOW * 2, SHADOW * 2).move(Vec3.atLowerCornerOf(top.getNormal()).scale(-SHADOW));
    }

    /** The cells of its walls that are inside of another cube. If two walls are in the same place, only one of them has the cells there. */
    private boolean[][] gone() {
        boolean[][] gone = new boolean[6][Cube.CELLS * Cube.CELLS];
        for (Direction side : SIDES) {
            for (int i = 0; i < Cube.CELLS; i++) for (int j = 0; j < Cube.CELLS; j++) {
                BlockPos in = this.pos().relative(side, Cube.REACH).relative(Cube.across(side), i - Cube.REACH).relative(Cube.along(side), j - Cube.REACH), out = in.relative(side);
                for (Bastion other : this.joined) {
                    if (other == this || !other.isInside(out) && !(other.isInside(in) && other.pos().compareTo(this.pos()) < 0)) continue;
                    gone[side.ordinal()][j * Cube.CELLS + i] = true;
                    break;
                }
            }
        }
        return gone;
    }

    private boolean isClient() {
        Level level = this.pylonLevel();
        return level != null && level.isClientSide;
    }

    /** How much one of its walls can take. */
    public float strength() {
        return this.pane ? (this.fueled ? LARGE_PANE_HEALTH : PANE_HEALTH) * this.pylon().magnitude() : HEALTH + BUFF * (this.joined.size() - 1);
    }

    /** How many cubes are one, with this one. */
    public int joined() {
        return this.joined.size();
    }

    public float health(Direction side) {
        return this.health[side.ordinal()];
    }

    public boolean stands(Direction side) {
        return this.up && this.health[side.ordinal()] > 0 && this.has(side);
    }

    private boolean has(Direction side) {
        return !this.pane || side == this.mount().top();
    }

    Mode mode() {
        return this.mode;
    }

    public void setMode(Mode mode) {
        if (this.mode == mode) return;
        this.mode = mode;
        this.spread();
    }

    // Working

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        if (this.self(level, ConstantanBlaze.class, this.outside(this.middle())) == null) return false;
        if (!this.up) {
            this.up = true;
            // It springs up right where it belongs.
            this.far = this.farO = this.distance;
            Arrays.fill(this.health, 0);
            Arrays.fill(this.down, ConstantanBlaze.SQUEEZE);
            this.spread();
        }
        this.know(level);
        if (this.pane && this.fueled != fueled) {
            // Whatever it has lost stays lost.
            float before = this.strength();
            this.fueled = fueled;
            for (int i = 0; i < 6; i++) if (this.health[i] > 0) this.health[i] = Math.clamp(this.health[i] + Math.max(this.strength() - before, 0), 1, this.strength());
            this.spread();
        }
        this.grow(fueled);
        this.mingle(level);
        boolean raises = false;
        for (Direction side : SIDES) {
            int i = side.ordinal();
            if (this.health[i] > 0 || !this.has(side)) continue;
            // As a free one would, it pulls itself together for a moment before that.
            if (this.down[i] == ConstantanBlaze.SQUEEZE && (this.ticks < 0 || this.ticks >= ConstantanBlaze.SQUEEZE)) {
                this.ticks = 0;
                play(level, this.outside(this.middle()), Content.CONSTANTAN_RAISE.get(), 1, 0.96F + level.random.nextFloat() * 0.08F);
                this.spread();
            }
            if (--this.down[i] > 0) continue;
            this.health[i] = this.strength();
            this.hulls.letPass(side);
            raises = true;
        }
        if (raises) {
            play(level, this.outside(this.middle()), Content.CONSTANTAN_SPRING.get(), 1.6F, (this.full || this.pane ? 0.8F : 0.95F) + level.random.nextFloat() * 0.1F);
            this.spread();
        }
        if (this.ticks >= 0 && ++this.ticks >= ConstantanBlaze.WALL_END) {
            this.ticks = -1;
            this.spread();
        }
        boolean fixed = !SubLevels.isOn(level, this.pos());
        this.block(level, fixed && this.mode != Mode.PROJECTILES);
        if (fixed && this.mode == Mode.SUB_LEVELS) this.hulls.meet(level, this);
        return true;
    }

    /** Something solid that is in the way of those who cannot get through. */
    private void block(ServerLevel level, boolean wanted) {
        if (this.walls != null && (!wanted || this.walls.isRemoved())) {
            this.walls.discard();
            this.walls = null;
        }
        if (!wanted || this.walls != null) return;
        this.walls = new BastionWalls(level, Vec3.atCenterOf(this.home()));
        level.addFreshEntity(this.walls);
    }

    boolean owns(BastionWalls walls) {
        return this.walls == walls;
    }

    private void grow(boolean fueled) {
        this.fueled = fueled;
        this.halfO = this.half;
        // Whole pixels, and a block in the middle.
        double goal = this.pane ? Math.round((fueled ? LARGE_PANE : PANE) * Math.sqrt(this.pylon().magnitude()) - 0.5) + 0.5 : fueled ? LARGE : SMALL;
        this.half = this.half < goal ? Math.min(this.half + GROWTH, goal) : Math.max(this.half - GROWTH, goal);
        this.farO = this.far;
        this.far = this.far < this.distance ? Math.min(this.far + PACE, this.distance) : Math.max(this.far - PACE, this.distance);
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
        this.ticks = -1;
        this.half = this.pane ? PANE : SMALL;
        Arrays.fill(this.health, 0);
        this.paths.clear();
        this.block(level, false);
        this.mingle(level);
        this.spread();
    }

    /** Its walls are the same after a pause of the game, or on a sub-level that it has just become a part of. */
    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        if (!this.up) return;
        ListTag walls = new ListTag();
        for (int i = 0; i < 6; i++) walls.add(FloatTag.valueOf(this.health[i] > 0 ? this.health[i] : -this.down[i]));
        tag.put(WALLS, walls);
        tag.putDouble(HALF, this.half);
        if (this.pane) tag.putDouble(FAR, this.far);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag walls = tag.getList(WALLS, Tag.TAG_FLOAT);
        if (walls.size() != 6) return;
        this.up = true;
        this.half = this.halfO = tag.getDouble(HALF);
        if (tag.contains(FAR)) this.distance = (int) Math.round(this.far = this.farO = tag.getDouble(FAR));
        for (int i = 0; i < 6; i++) {
            this.health[i] = Math.max(walls.getFloat(i), 0);
            this.down[i] = (int) Math.max(-walls.getFloat(i), 0);
        }
    }

    /**
     * A wall gets hit.
     *
     * @param at where, in the space that its blocks are in
     */
    void strike(ServerLevel level, Direction side, float damage, Vec3 at) {
        int i = side.ordinal();
        if (!this.stands(side)) return;
        this.health[i] -= Math.max(damage, 0);
        this.hits[i]++;
        this.spots[i] = at.subtract(this.middle());
        Vec3 real = this.outside(at);
        boolean breaks = this.health[i] <= 0;
        level.sendParticles(Glint.flame(Metal.CONSTANTAN, 0.9F), real.x, real.y, real.z, breaks ? 30 : 9, 0.25, 0.25, 0.25, breaks ? 0.15 : 0.06);
        if (breaks) {
            this.health[i] = 0;
            this.down[i] = DOWN;
            play(level, real, Content.CONSTANTAN_SHATTER.get(), 1.8F, 0.85F + level.random.nextFloat() * 0.1F);
        } else play(level, real, Content.CONSTANTAN_HIT.get(), 1.4F, 0.9F + 0.4F * (1 - this.health[i] / this.strength()) + level.random.nextFloat() * 0.06F);
        this.spread();
    }

    /** Something large has run into it, and has been thrown back already. If that weighs more than the wall can take, it breaks. */
    public void bump(ServerLevel level, Direction side, double weight, Vec3 at) {
        this.strike(level, side, weight > this.health(side) ? this.health(side) : 0, at);
    }

    // Friends and foes

    /** What clients cannot find out by themselves. */
    private void know(ServerLevel level) {
        if (level.getGameTime() % REVIEW != 0 && !this.owner.isEmpty()) return;
        MinecraftServer server = level.getServer();
        UUID placer = this.placer();
        String owner = nameOf(level, placer);
        if (owner.equals(this.owner) && this.pvp == server.isPvpAllowed()) return;
        this.owner = owner;
        this.pvp = server.isPvpAllowed();
        this.spread();
    }

    /** As teams know them. Only servers can tell. */
    private static String nameOf(Level level, @Nullable UUID player) {
        MinecraftServer server = level.getServer();
        if (server == null || player == null) return "";
        ServerPlayer online = server.getPlayerList().getPlayer(player);
        if (online != null) return online.getScoreboardName();
        return server.getProfileCache() == null ? "" : server.getProfileCache().get(player).map(GameProfile::getName).orElse("");
    }

    @Nullable
    private PlayerTeam team() {
        Level level = this.pylonLevel();
        return level == null ? null : team(level, this.owner);
    }

    @Nullable
    private static PlayerTeam team(Level level, String name) {
        return name.isEmpty() ? null : level.getScoreboard().getPlayersTeam(name);
    }

    /** Whoever has put it there, their team, and those who could not do them any harm. */
    private boolean welcomes(Player player) {
        if (player.isSpectator() || player.getAbilities().invulnerable) return true;
        UUID placer = this.placer();
        if (placer == null) return false;
        PlayerTeam team = this.team();
        return player.getUUID().equals(placer) || team != null && player.getTeam() == team || !this.pvp;
    }

    /** Whether this one cannot get through its walls. What somebody shoots is another matter. */
    boolean stops(Entity entity) {
        if (!this.up || this.mode == Mode.PROJECTILES || entity instanceof Projectile || entity.isSpectator() || entity.getType().is(Content.PASSES_BASTIONS)) return false;
        boolean ridden = false;
        for (Entity rider : entity.getIndirectPassengers()) {
            if (!(rider instanceof Player player)) continue;
            if (this.welcomes(player)) return false;
            ridden = true;
        }
        if (ridden) return true;
        if (entity instanceof Player player) return !this.welcomes(player);
        // Servers move all the others.
        if (entity instanceof TinRod rod && rod.crew() instanceof Scavengers crew) {
            PlayerTeam team = this.team();
            return !Objects.equals(this.placer(), crew.pylon().placer()) && (team == null || team != team(rod.level(), nameOf(rod.level(), crew.pylon().placer())));
        }
        if (entity instanceof LivingEntity) return this.isClient() || this.self() == null || !Bond.protects(this.self(), entity);
        return entity instanceof VehicleEntity || entity instanceof PrimedTnt || entity instanceof FallingBlockEntity;
    }

    // Shots

    public static void listen(IEventBus bus) {
        bus.addListener((LevelEvent.Unload event) -> {
            if (event.getLevel() instanceof Level level) REALMS.remove(level);
        });
        bus.addListener((EntityTickEvent.Pre event) -> {
            if (REALMS.isEmpty() || !(event.getEntity() instanceof Projectile shot) || !isCaught(shot)) return;
            for (Bastion bastion : all(shot.level())) {
                if (!bastion.meet(shot)) continue;
                event.setCanceled(true);
                return;
            }
        });
        bus.addListener((ExplosionEvent.Detonate event) -> {
            if (REALMS.isEmpty() || !(event.getLevel() instanceof ServerLevel level)) return;
            Explosion explosion = event.getExplosion();
            // Those of wind charges and the like only push.
            Cover cover = new Cover(level, explosion.center(), explosion.radius(), explosion.getBlockInteraction() == Explosion.BlockInteraction.TRIGGER_BLOCK);
            if (cover.isEmpty()) return;
            event.getAffectedBlocks().removeIf(cover::covers);
            event.getAffectedEntities().removeIf(entity -> cover.covers(entity.getBoundingBox().getCenter()));
        });
    }

    /** Not what comes back to its owner, or carries them. */
    static boolean isCaught(Projectile shot) {
        return !shot.isRemoved() && !shot.getType().is(Content.PASSES_BASTIONS) && !(shot instanceof AbstractArrow arrow && arrow.isNoPhysics()) && !(shot instanceof FireworkRocketEntity rocket && ((FireworkRocketInvoker) rocket).theBrine$isAttached());
    }

    /** Where this way gets to a wall that is there, or null. */
    @Nullable
    private Cube.Entry meet(Vec3 from, Vec3 to) {
        Cube.Entry entry = this.cube().enter(from, to);
        return entry != null && this.stands(entry.side()) && this.cube().isThere(entry.side(), entry.at()) ? entry : null;
    }

    /** Returns whether it swallows this one. */
    private boolean meet(Projectile shot) {
        Level level = shot.level();
        // Whatever has just been shot on a sub-level may still be in the space of that.
        Vec3 real = SubLevels.outside(level, shot.blockPosition(), shot.position());
        if (Cannons.sift(shot, real, (from, to, damage) -> {
            Cube.Entry entry = this.meet(this.inside(from), this.inside(to));
            if (entry != null && level instanceof ServerLevel server) this.strike(server, entry.side(), damage, entry.at());
            return entry != null;
        })) return false;
        Vec3 now = real.add(0, shot.getBbHeight() / 2, 0), here = this.inside(now), there = this.inside(now.add(shot.getDeltaMovement())), before = this.paths.put(shot, here);
        if (shot.getDeltaMovement().lengthSqr() < 1.0E-6) return false;
        Cube.Entry entry = before == null ? null : this.meet(before, here);
        if (entry == null) {
            entry = this.meet(here, there);
            // Not if there is something in front of it.
            if (entry != null && hits(level, shot, now, this.outside(entry.at()))) entry = null;
        }
        if (entry == null) return false;
        Vec3 out = Vec3.atLowerCornerOf(entry.side().getNormal());
        Vec3 at = this.outside(entry.at().add(out.scale(0.05))).subtract(0, shot.getBbHeight() / 2, 0);
        // Clients leave it there until they hear what becomes of it.
        shot.setPos(at);
        if (level instanceof ServerLevel server) this.swallow(server, shot, entry);
        return true;
    }

    /** Whether there is anything on its way. */
    static boolean hits(Level level, Projectile shot, Vec3 from, Vec3 to) {
        if (level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shot)).getType() != HitResult.Type.MISS) return true;
        return ProjectileUtil.getEntityHitResult(level, shot, from, to, new AABB(from, to).inflate(1), ((ProjectileInvoker) shot)::theBrine$canHit) != null;
    }

    private void swallow(ServerLevel level, Projectile shot, Cube.Entry entry) {
        this.strike(level, entry.side(), harm(level, shot), entry.at());
        if (shot instanceof ThrownTrident trident) {
            // Nobody should lose one to that. Those with loyalty are on their way back already.
            if (trident.isNoPhysics()) return;
            ItemEntity item = trident.pickup == AbstractArrow.Pickup.ALLOWED ? trident.spawnAtLocation(trident.getWeaponItem().copy()) : null;
            if (item != null) item.setDeltaMovement(this.outside(entry.at().add(Vec3.atLowerCornerOf(entry.side().getNormal()))).subtract(this.outside(entry.at())).scale(0.12).add(0, 0.1, 0));
        }
        shot.discard();
    }

    /** What somebody would feel who gets hit by this. */
    private static float harm(ServerLevel level, Projectile shot) {
        float shell = Cannons.damage(shot);
        if (shell >= 0) return shell;
        // Both would go off.
        if (shot instanceof AbstractWindCharge) return 1;
        if (shot instanceof FireworkRocketEntity rocket) {
            Fireworks fireworks = rocket.getItem().get(DataComponents.FIREWORKS);
            return fireworks == null || fireworks.explosions().isEmpty() ? 0 : 5 + fireworks.explosions().size() * 2;
        }
        Dummy dummy = new Dummy(level);
        dummy.setPos(shot.position());
        try {
            ((ProjectileInvoker) shot).theBrine$hitEntity(new EntityHitResult(dummy, shot.position()));
        } catch (RuntimeException e) {
            // Somebody who counts on hitting a mob.
            LOGGER.warn("Cannot tell how much damage {} does", shot, e);
            return 1;
        }
        // It sends itself back only once it has hit something.
        if (shot instanceof ThrownTrident trident && dummy.isHit && trident.getOwner() != null && EnchantmentHelper.getTridentReturnToOwnerAcceleration(level, trident.getWeaponItem(), trident) > 0) trident.setNoPhysics(true);
        return dummy.damage;
    }

    /** Somebody to try it on. It is not in the world. */
    private static final class Dummy extends Entity {
        private float damage;
        private boolean isHit;

        Dummy(Level level) {
            super(Content.FORCE_FIELD.get(), level);
        }

        @Override
        public boolean hurt(DamageSource source, float amount) {
            this.isHit = true;
            if (!source.is(Content.CANNOT_HURT_FORCE_FIELDS)) this.damage += amount;
            return true;
        }

        @Override
        protected void defineSynchedData(SynchedEntityData.Builder builder) {
        }

        @Override
        protected void readAdditionalSaveData(CompoundTag tag) {
        }

        @Override
        protected void addAdditionalSaveData(CompoundTag tag) {
        }
    }

    // What clients see

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        this.writeTicks(buffer);
        buffer.writeBoolean(this.up);
        buffer.writeVarInt(this.distance);
        buffer.writeEnum(this.mode);
        buffer.writeUtf(this.owner);
        buffer.writeBoolean(this.pvp);
        for (int i = 0; i < 6; i++) {
            buffer.writeFloat(this.health[i]);
            buffer.writeByte(this.hits[i]);
            buffer.writeVector3f(this.spots[i].toVector3f());
        }
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        this.readTicks(buffer);
        boolean before = this.up;
        this.up = buffer.readBoolean();
        this.distance = buffer.readVarInt();
        if (this.up && !before) this.far = this.farO = this.distance;
        this.mode = buffer.readEnum(Mode.class);
        this.owner = buffer.readUtf();
        this.pvp = buffer.readBoolean();
        for (int i = 0; i < 6; i++) {
            float health = buffer.readFloat();
            byte hits = buffer.readByte();
            Vec3 spot = new Vec3(buffer.readVector3f());
            if (health > 0 && this.health[i] <= 0) this.age[i] = this.heard ? 0 : 1000;
            if (health <= 0 && this.health[i] > 0) {
                this.ended[i] = 0;
                this.broken[i] = this.up;
            }
            if (this.heard && hits != this.hits[i]) {
                this.flash[i].set(1);
                this.jolt.set(1);
                this.ripples.get(i).add(new Ripple(spot));
                this.looks = 30;
                this.lookedAt = spot;
            }
            this.health[i] = health;
            this.hits[i] = hits;
            this.spots[i] = spot;
        }
        if (!this.heard && this.up) this.held.set(1);
        this.heard = true;
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        if (this.ticks >= 0) this.ticks++;
        // What is left of it stays as it was.
        if (this.up || Arrays.stream(this.ended).min().orElse(0) >= LEFTOVER) {
            this.grow(fueled);
            Level level = this.pylonLevel();
            if (level != null) this.mingle(level);
        } else {
            this.halfO = this.half;
            this.farO = this.far;
        }
        this.held.tick(this.up ? 1 : 0);
        this.jolt.tick(0);
        this.glance.tick(this.looks > 0 ? 1 : 0);
        if (this.looks > 0) this.looks--;
        for (int i = 0; i < 6; i++) {
            this.flash[i].tick(0);
            this.age[i]++;
            this.ended[i]++;
            this.ripples.get(i).removeIf(ripple -> ++ripple.age >= RIPPLE);
        }
    }

    /** From its middle to its walls. */
    public float half(float partialTick) {
        return (float) Mth.lerp(partialTick, this.halfO, this.half);
    }

    /** Whether it is as large as it gets, so that some cells of its walls may be missing. */
    public boolean isFull() {
        return this.full;
    }

    /** Changes together with its {@link #cube()}. */
    public int layout() {
        return this.layout;
    }

    /** Ticks since this wall has sprung up. */
    public float age(Direction side, float partialTick) {
        return this.age[side.ordinal()] + partialTick;
    }

    /** Ticks since it has come to its end. */
    public float ended(Direction side, float partialTick) {
        return this.ended[side.ordinal()] + partialTick;
    }

    /** Whether that was because somebody has broken it. */
    public boolean isBroken(Direction side) {
        return this.broken[side.ordinal()];
    }

    public Vec3 spot(Direction side) {
        return this.spots[side.ordinal()];
    }

    public float flash(Direction side, float partialTick) {
        return this.flash[side.ordinal()].get(partialTick);
    }

    public List<Ripple> ripples(Direction side) {
        return this.ripples.get(side.ordinal());
    }

    /** From 0 to 1, how much of its strength is gone. */
    public float damage(Direction side) {
        return 1 - Mth.clamp(this.health(side) / this.strength(), 0, 1);
    }

    /** From 0 to 1, whether it is at work. */
    public float held(float partialTick) {
        return this.held.get(partialTick);
    }

    public float jolt(float partialTick) {
        return this.jolt.get(partialTick);
    }

    /** Where it has been hit the last time, seen from the middle, and from 0 to 1 how much the blaze looks there. */
    public Vec3 lookedAt() {
        return this.lookedAt;
    }

    public float glance(float partialTick) {
        return this.glance.get(partialTick);
    }

    @Override
    public AABB extent() {
        AABB box = this.mount().box(new AABB(-1, 0, -1, 2, 3, 2));
        boolean any = this.up;
        for (int ended : this.ended) any |= ended < LEFTOVER;
        return any ? box.minmax(new AABB(BlockPos.ZERO).move(this.offset(1)).inflate(this.half + 1)) : box;
    }
}
