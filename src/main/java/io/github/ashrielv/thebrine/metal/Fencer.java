package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.Cannons;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.mixin.ShulkerBulletAccessor;
import io.github.ashrielv.thebrine.pet.Bond;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Nothing that somebody shoots gets close to it: it beats all of that back to where it came from. What flies from the inside to the outside is free to go.
 * Now and then it sends a spark to a friend who feels unwell, which washes that away, or to a few of them if it is fueled.
 */
public final class Fencer extends CagedBlaze {
    /** How close shots get, from the middle of the block, without fuel and with it. */
    public static final double NEAR = 5, FAR = 15;
    /** Where the sparks leave, if the pylon stands on the ground. */
    public static final Vec3 CROWN = new Vec3(0.5, 1.55, 0.5);
    /** Ticks between two looks at its friends, and to how many of them it sends a spark. */
    private static final int REST = 200, REST_FUELED = 100, SPARKS = 1, SPARKS_FUELED = 3;
    /** Ticks until the first spark leaves, from one to the next, and until it is done. */
    public static final int FLICK = 9, NEXT = 4, END = 26;
    /** For how many ticks one can see that it has beaten something back. */
    public static final int PARRY = 16;
    /** How many of those clients hear about at once. */
    private static final int SHOWN = 4;
    /** Ticks between two looks at who fights with whom. */
    private static final int LOOK = 10;
    /** How far outside of its reach a shot is after that. */
    private static final double CLEAR = 0.05;
    private static final String GUARDS = "Guards";

    /** All that are up. Both sides have worlds of their own. */
    private static final Map<Level, List<Fencer>> REALMS = new ConcurrentHashMap<>();

    /** Where a shot was in the last tick, seen from the middle, and in the world. */
    private record Path(Vec3 from, Vec3 real) {
    }

    /** Where it has beaten something back, seen from the corner of the block, with which of its rods, and how many ticks ago. */
    public static final class Parry {
        public final Vec3 at;
        public final int number;
        private int age;

        private Parry(Vec3 at, int number) {
            this.at = at;
            this.number = number;
        }

        public float age(float partialTick) {
            return this.age + partialTick;
        }
    }

    private final Map<Projectile, Path> paths = new WeakHashMap<>();
    private boolean up;
    private double reach = NEAR;
    /** Where its middle was in the last tick, and how far it has moved since then. It may be on a sub-level. */
    @Nullable
    private Vec3 middle;
    private Vec3 drift = Vec3.ZERO;
    private int count;
    // Only on servers.
    private final Friends friends = new Friends();
    private final List<LivingEntity> unwell = new ArrayList<>();
    private final List<Vec3> spots = new ArrayList<>();
    private int rest;
    private long rang = -1;
    // Only on clients.
    private final List<Parry> parries = new ArrayList<>();
    private final Fade held = new Fade(0.08F, 0), glance = new Fade(0.12F, 0);
    private boolean heard;
    private int looks;

    public Fencer(Pylon pylon) {
        super(pylon);
    }

    /** @param circle 0 for all of its friends, 1 for its owner and their pets, and 2 only for its owner */
    public void setFriends(int circle) {
        this.friends.set(Friends.Circle.values()[circle]);
    }

    public double reach() {
        return this.reach;
    }

    // Everybody in a world

    private boolean isThere(Level level) {
        if (!this.up || this.pylonLevel() != level || !level.isLoaded(this.pos())) return false;
        Pylon pylon = Pylon.at(level, this.pos());
        return pylon != null && pylon.job() == this;
    }

    private void mingle(Level level, boolean fueled) {
        List<Fencer> all = REALMS.computeIfAbsent(level, one -> new ArrayList<>());
        if (!this.up) {
            all.remove(this);
            this.paths.clear();
            this.middle = null;
            return;
        }
        if (!all.contains(this)) all.add(this);
        this.reach = fueled ? FAR : NEAR;
        Vec3 now = SubLevels.outside(level, this.pos(), Vec3.atCenterOf(this.pos()));
        this.drift = this.middle == null || this.middle.distanceToSqr(now) > 256 ? Vec3.ZERO : now.subtract(this.middle);
        this.middle = now;
    }

    // Working

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        Vec3 crown = this.outside(level, this.place(CROWN));
        MithrilBlaze self = this.self(level, MithrilBlaze.class, crown);
        if (self == null) return false;
        if (!this.up) {
            this.up = true;
            this.rest = 20;
            this.spread();
        }
        this.mingle(level, fueled);
        // Without an owner it is nobody's friend.
        if (Bond.of(self) != null) this.tend(level, self, crown, fueled);
        return true;
    }

    @Override
    public boolean pause(ServerLevel level, boolean free) {
        this.drop(level);
        return false;
    }

    @Override
    public void end(ServerLevel level) {
        this.drop(level);
    }

    private void drop(ServerLevel level) {
        if (!this.up) return;
        this.up = false;
        this.ticks = -1;
        this.unwell.clear();
        this.mingle(level, false);
        this.spread();
    }

    // Its friends

    private void tend(ServerLevel level, MithrilBlaze self, Vec3 crown, boolean fueled) {
        if ((level.getGameTime() + this.pos().hashCode()) % LOOK == 0) this.friends.learn(level, self, crown, this.reach);
        if (this.ticks >= 0) {
            this.ticks++;
            int since = this.ticks - FLICK;
            if (since >= 0 && since % NEXT == 0 && since / NEXT < this.unwell.size()) this.send(level, self, crown, this.unwell.get(since / NEXT));
            if (this.ticks >= END) {
                this.ticks = -1;
                this.unwell.clear();
                this.spread();
            }
        }
        this.rest = Math.min(this.rest, fueled ? REST_FUELED : REST);
        if (--this.rest > 0) return;
        this.rest = fueled ? REST_FUELED : REST;
        Vec3 middle = this.middle;
        this.unwell.clear();
        level.getEntitiesOfClass(LivingEntity.class, new AABB(middle, middle).inflate(this.reach + 1), one -> Combat.realCenter(one).distanceToSqr(middle) <= this.reach * this.reach && isUnwell(one) && this.friends.include(self, one)).stream()
                .sorted(Comparator.<LivingEntity>comparingInt(one -> one == Bond.owner(self) ? 0 : one instanceof Player ? 1 : Friends.isOwn(self, one) ? 2 : 3).thenComparingDouble(one -> one.distanceToSqr(middle)))
                .limit(fueled ? SPARKS_FUELED : SPARKS).forEach(this.unwell::add);
        if (this.unwell.isEmpty()) return;
        this.ticks = 0;
        this.spread();
    }

    private static boolean isUnwell(LivingEntity one) {
        return one.getActiveEffects().stream().anyMatch(effect -> effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL);
    }

    private void send(ServerLevel level, MithrilBlaze self, Vec3 crown, LivingEntity friend) {
        if (!friend.isAlive() || friend.level() != level) return;
        play(level, crown, Content.MITHRIL_FLICK.get(), 1, 0.95F + level.random.nextFloat() * 0.1F);
        level.addFreshEntity(new Afterimage(self, friend, crown));
    }

    // Shots

    public static void listen(IEventBus bus) {
        bus.addListener((LevelEvent.Unload event) -> {
            if (event.getLevel() instanceof Level level) REALMS.remove(level);
        });
        bus.addListener((EntityTickEvent.Pre event) -> {
            if (REALMS.isEmpty() || !(event.getEntity() instanceof Projectile shot)) return;
            List<Fencer> all = REALMS.get(shot.level());
            if (all == null || all.isEmpty() || !isParried(shot)) return;
            all.removeIf(one -> !one.isThere(shot.level()));
            for (Fencer one : all) one.meet(shot);
        });
    }

    private static boolean isParried(Projectile shot) {
        return Bastion.isCaught(shot) && !shot.getType().is(Content.CANNOT_BE_BATTED) && !(shot instanceof Afterimage image && image.isGift()) && !(shot instanceof Scrap scrap && !scrap.isThrown());
    }

    /** Where the way between these two, seen from the middle, gets within its reach, or null if it does not or begins there. */
    @Nullable
    private Vec3 enter(Vec3 from, Vec3 to) {
        double reach = this.reach;
        if (from.lengthSqr() <= reach * reach) return null;
        Vec3 way = to.subtract(from);
        double a = way.lengthSqr(), b = from.dot(way), root = b * b - a * (from.lengthSqr() - reach * reach);
        if (a < 1.0E-9 || b >= 0 || root < 0) return null;
        double along = (-b - Math.sqrt(root)) / a;
        return along > 1 ? null : from.add(way.scale(along));
    }

    private void meet(Projectile shot) {
        if (this.middle == null) return;
        Level level = shot.level();
        // Whatever has just been shot on a sub-level may still be in the space of that.
        Vec3 real = SubLevels.outside(level, shot.blockPosition(), shot.position());
        if (Cannons.turn(shot, real, (from, to) -> {
            Vec3 at = this.enter(from.subtract(this.middle), to.subtract(this.middle));
            if (at == null) return null;
            this.parry(level, at);
            return this.middle.add(this.clear(at));
        })) return;
        Vec3 up = new Vec3(0, shot.getBbHeight() / 2, 0), now = real.add(up), here = now.subtract(this.middle), speed = shot.getDeltaMovement().subtract(this.drift);
        Path before = this.paths.put(shot, new Path(here, now));
        // It is stuck somewhere, no matter how fast it thinks it is.
        if (shot.getDeltaMovement().lengthSqr() < 1.0E-6 || before != null && before.real.distanceToSqr(now) < 1.0E-6) return;
        Vec3 at = before == null ? null : this.enter(before.from, here);
        if (at == null) {
            at = this.enter(here, here.add(speed));
            // Not if there is something in front of it.
            if (at != null && Bastion.hits(level, shot, now, this.middle.add(at))) at = null;
        }
        if (at == null) return;
        Vec3 there = this.clear(at), back = this.drift.subtract(speed);
        shot.setPos(this.middle.add(there).subtract(up));
        shot.setDeltaMovement(back);
        shot.setYRot(shot.getYRot() + 180);
        shot.yRotO += 180;
        shot.setXRot(-shot.getXRot());
        shot.xRotO = -shot.xRotO;
        shot.hasImpulse = true;
        this.paths.put(shot, new Path(there, now));
        // This one would come back at once.
        if (level instanceof ServerLevel && shot instanceof ShulkerBullet bullet) {
            ((ShulkerBulletAccessor) bullet).the_brine$setTarget(bullet.getOwner());
            ((ShulkerBulletAccessor) bullet).the_brine$turn(null);
        }
        this.parry(level, at);
    }

    private Vec3 clear(Vec3 at) {
        return at.scale((this.reach + CLEAR) / at.length());
    }

    /** @param at where, seen from the middle, but not turned */
    private void parry(Level level, Vec3 at) {
        if (!(level instanceof ServerLevel server)) return;
        Vec3 real = this.middle.add(at);
        this.count++;
        this.spots.add(this.inside(server, real));
        if (this.spots.size() > SHOWN) this.spots.removeFirst();
        this.spread();
        server.sendParticles(Glint.spark(Metal.MITHRIL, 1), real.x, real.y, real.z, 9, 0.05, 0.05, 0.05, 0.22);
        server.sendParticles(Glint.glow(Metal.MITHRIL, 0.8F), real.x, real.y, real.z, 3, 0.05, 0.05, 0.05, 0.05);
        // One of these is enough for a whole volley.
        if (this.rang == server.getGameTime()) return;
        this.rang = server.getGameTime();
        play(server, real, Content.MITHRIL_PARRY.get(), 1.4F, 0.96F + server.random.nextFloat() * 0.08F);
    }

    // What clients see

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        this.writeTicks(buffer);
        buffer.writeBoolean(this.up);
        buffer.writeVarInt(this.count);
        buffer.writeVarInt(this.spots.size());
        for (Vec3 spot : this.spots) buffer.writeVector3f(spot.toVector3f());
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        this.readTicks(buffer);
        this.up = buffer.readBoolean();
        int before = this.count, size;
        this.count = buffer.readVarInt();
        size = buffer.readVarInt();
        for (int i = 0; i < size; i++) {
            Vec3 at = new Vec3(buffer.readVector3f());
            int number = this.count - size + i + 1;
            // What happened before this player came here is not news.
            if (!this.heard || number <= before) continue;
            this.parries.add(new Parry(at, number));
            this.looks = 24;
        }
        this.heard = true;
    }

    @Override
    public void saveShown(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveShown(tag, registries);
        tag.putBoolean(GUARDS, this.up);
        tag.putInt("Parries", this.count);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        if (!tag.contains(GUARDS)) return;
        this.up = tag.getBoolean(GUARDS);
        if (this.heard) return;
        this.count = tag.getInt("Parries");
        this.heard = true;
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        if (this.ticks >= 0) this.ticks++;
        Level level = this.pylonLevel();
        if (level != null) this.mingle(level, fueled);
        this.held.tick(this.up ? 1 : 0);
        if (this.looks > 0) this.looks--;
        this.glance.tick(this.looks > 0 ? 1 : 0);
        this.parries.removeIf(parry -> ++parry.age >= PARRY);
    }

    public List<Parry> parries() {
        return this.parries;
    }

    /** From 0 to 1, whether it is on its guard. */
    public float held(float partialTick) {
        return this.held.get(partialTick);
    }

    /** From 0 to 1, how much it looks at what it has beaten back the last time. */
    public float glance(float partialTick) {
        return this.glance.get(partialTick);
    }

    @Override
    public AABB extent() {
        return new AABB(0, 0, 0, 1, 1, 1).inflate(this.up || !this.parries.isEmpty() ? FAR + 1 : 2);
    }
}
