package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Bond;
import io.github.ashrielv.thebrine.pet.FollowOwnerGoal;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import org.jetbrains.annotations.Nullable;

/**
 * No shot gets past its rods, neither to it nor to its owner while it is close to them. Whoever comes too close to it gets locked up between
 * them, carried off, swung like a chandelier, and thrown into the next best pool or abyss.
 */
public class ZincBlaze extends MetalBlaze {
    /** Ticks until a rod hits somebody, and until it is back. */
    public static final int SWAT = 7, SWAT_END = 17;
    /** Ticks until the cage snaps shut, that it swings, until it opens, and until the rods are back. */
    public static final int SNAP = 11, SWING = 29, FLARE = 2, SETTLE = 18;
    /** Ticks that a rod needs to bat something away, and how long before that it starts to. */
    public static final int BATTING = 11, LEAD = 3;
    /** The rods that make up the cage. The others are the crown that it hangs from, and bat things away in the meantime. */
    public static final int CROWN = 4;
    /** How far above its feet the cage hangs from its head. */
    private static final double PIVOT = 1.35;
    /** Blocks per tick: sideways it is much faster than up and down. */
    private static final double RUSH = 0.72, CLIMB = 0.27;
    /** How high it goes if there is no better place around. */
    private static final double HEIGHT = 20;
    private static final int PATIENCE = 110, REST = 55;
    /** How far from its owner it can still catch what flies at them, and how far they may be from an enemy that it goes for. */
    private static final double GUARD = 6, LEASH = 9;
    private static final int SLOTS = 3;
    /** The last three things its rods were sent after: which rod, a number, and where. */
    private static final EntityDataAccessor<Integer> BATS_0 = SynchedEntityData.defineId(ZincBlaze.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BATS_1 = SynchedEntityData.defineId(ZincBlaze.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BATS_2 = SynchedEntityData.defineId(ZincBlaze.class, EntityDataSerializers.INT);
    private static final double GRAIN = 0.05;

    /**
     * What a rod is batting at.
     *
     * @param at    where that is, seen from its feet
     * @param since when it began, on its own clock
     */
    public record Bat(Vec3 at, int since) {
    }

    private final Bat[] bats = new Bat[RODS];
    private final IntSet expected = new IntOpenHashSet();
    private int batted;

    @Nullable
    private LivingEntity victim;
    @Nullable
    private Hazards hazards;
    /** Where it wants to let go of them, and what they are to hit then. Straight up if this is null. */
    @Nullable
    private Vec3 stand, aim;
    private double start;
    private Vec3 toss = Vec3.ZERO;
    /** How the cage hangs: which way it swings, and how far in radians. */
    private Vec3 lean = Vec3.ZERO, leanO = Vec3.ZERO;

    public ZincBlaze(EntityType<? extends ZincBlaze> type, Level level) {
        super(type, level, Metal.ZINC);
    }

    public static void listen(IEventBus bus) {
        // What is so fast that it was not there yet a moment ago.
        bus.addListener((ProjectileImpactEvent event) -> {
            Projectile shot = event.getProjectile();
            if (!(shot.level() instanceof ServerLevel level) || !(event.getRayTraceResult() instanceof EntityHitResult hit) || !(hit.getEntity() instanceof Player player) || shot.getOwner() == player) return;
            for (ZincBlaze blaze : level.getEntitiesOfClass(ZincBlaze.class, player.getBoundingBox().inflate(GUARD), blaze -> blaze.charge() == player)) {
                if (!blaze.isBattable(shot)) continue;
                blaze.bat(shot, player);
                event.setCanceled(true);
                return;
            }
        });
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(BATS_0, 0);
        builder.define(BATS_1, 0);
        builder.define(BATS_2, 0);
    }

    private static EntityDataAccessor<Integer> slot(int index) {
        return index == 0 ? BATS_0 : index == 1 ? BATS_1 : BATS_2;
    }

    /** It stays close enough to its owner to look after them. */
    @Override
    protected Goal createFollowGoal() {
        return new FollowOwnerGoal(this, 3.5, 2);
    }

    // Shots

    /** The one it guards, if they are close enough. */
    @Nullable
    private Player charge() {
        Player owner = Bond.owner(this);
        return owner != null && this.isAlive() && owner.isAlive() && !owner.isSpectator() && this.distanceTo(owner) < GUARD ? owner : null;
    }

    private boolean isBattable(Projectile shot) {
        if (!shot.isAlive() || shot.getType().is(Content.CANNOT_BE_BATTED)) return false;
        Entity shooter = shot.getOwner();
        // Those of its friends, and those of its kind that go past it anyway.
        return shooter == null || shooter != this && !Bond.befriends(this, shooter) && !(shooter instanceof MetalMob && this.charge() == null && Combat.spares(shooter, this));
    }

    private void watchSky(ServerLevel level) {
        Player charge = this.charge();
        boolean quiet = true;
        for (Projectile shot : level.getEntitiesOfClass(Projectile.class, this.getBoundingBox().inflate(12), this::isBattable)) {
            // Those that are stuck somewhere may still think that they fly.
            Vec3 movement = shot.getDeltaMovement();
            if (movement.lengthSqr() < 0.02 || shot.tickCount > 1 && shot.position().distanceToSqr(shot.xo, shot.yo, shot.zo) < 0.002) continue;
            double toSelf = arrival(shot, movement, this), toCharge = charge == null ? Double.MAX_VALUE : arrival(shot, movement, charge);
            double time = Math.min(toSelf, toCharge);
            if (time > LEAD) continue;
            quiet = false;
            LivingEntity guarded = toSelf <= toCharge || charge == null ? this : charge;
            // Right in front of them.
            Vec3 at = shot.position().add(movement.scale(Math.max(0, time - 0.25 / movement.length())));
            if (time <= 1) {
                if (Combat.isClear(this, shot.position(), at)) shot.setPos(at);
                this.bat(shot, guarded);
            } else if (this.expected.add(shot.getId())) this.send(at);
        }
        if (quiet) this.expected.clear();
    }

    /** Ticks until this would hit somebody if it went on like that, or far too many if it would miss. */
    private static double arrival(Projectile shot, Vec3 movement, LivingEntity target) {
        Vec3 way = Combat.center(target).subtract(shot.getBoundingBox().getCenter());
        double time = way.dot(movement) / movement.lengthSqr(), reach = target.getBbHeight() / 2 + 0.35;
        if (time <= 0 || way.subtract(movement.scale(time)).length() > reach) return Double.MAX_VALUE;
        return Math.max(0, time - reach / movement.length());
    }

    /** Sends a rod there. */
    private void send(Vec3 at) {
        int rod = (this.batted * 5 + 1) % (this.isCaging() ? CROWN : RODS), slot = this.batted % SLOTS;
        this.batted++;
        Vec3 off = at.subtract(this.position());
        if (off.length() > 5.5) off = off.normalize().scale(5.5);
        this.entityData.set(slot(slot), rod | (this.batted / SLOTS & 15) << 4 | pack(off.x) << 8 | pack(off.y) << 16 | pack(off.z) << 24);
    }

    private static int pack(double offset) {
        return Mth.clamp((int) Math.round(offset / GRAIN), -127, 127) & 255;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
        super.onSyncedDataUpdated(data);
        for (int slot = 0; slot < SLOTS; slot++) {
            if (!slot(slot).equals(data) || this.tickCount == 0 || !this.level().isClientSide) continue;
            int bat = this.entityData.get(slot(slot));
            this.bats[(bat & 15) % RODS] = new Bat(new Vec3((byte) (bat >> 8) * GRAIN, (byte) (bat >> 16) * GRAIN, (byte) (bat >> 24) * GRAIN), this.tickCount);
        }
    }

    /** What this rod is after, for clients. */
    @Nullable
    public Bat bat(int rod) {
        Bat bat = this.bats[rod];
        return bat == null || this.tickCount - bat.since > BATTING ? null : bat;
    }

    /** Knocks something back to where it came from, more or less. */
    private void bat(Projectile shot, LivingEntity guarded) {
        if (!this.expected.remove(shot.getId())) this.send(shot.position());
        if (shot instanceof ShulkerBullet) shot.hurt(this.damageSources().mobAttack(this), 1);
        else shot.deflect((projectile, by, random) -> {
            Vec3 movement = projectile.getDeltaMovement(), out = projectile.position().subtract(Combat.center(guarded)).normalize();
            Vec3 way = movement.normalize().scale(-0.7).add(out.scale(0.6)).add(random.nextGaussian() * 0.22, 0.3 + random.nextDouble() * 0.25, random.nextGaussian() * 0.22).normalize();
            projectile.setDeltaMovement(way.scale(Math.max(0.5, movement.length() * 0.6)));
            projectile.setYRot((float) (Mth.atan2(way.x, way.z) * Mth.RAD_TO_DEG));
            projectile.setXRot((float) (Math.asin(way.y) * Mth.RAD_TO_DEG));
            projectile.hasImpulse = true;
        }, this, shot.getOwner(), false);
        this.playSound(Content.ZINC_BAT.get(), 1, 0.92F + this.random.nextFloat() * 0.16F);
        ((ServerLevel) this.level()).sendParticles(Glint.glow(Metal.ZINC, 0.6F), shot.getX(), shot.getY(), shot.getZ(), 9, 0.08, 0.08, 0.08, 0.14);
    }

    @Override
    public ProjectileDeflection deflection(Projectile shot) {
        if (!this.isAlive() || shot.getType().is(Content.CANNOT_BE_BATTED)) return super.deflection(shot);
        // The game is in the middle of deflecting it, so only the direction is still missing.
        return (projectile, by, random) -> {
            if (this.level() instanceof ServerLevel) this.bat(projectile, this);
        };
    }

    /** Those of other mods may not ask first. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.IS_PROJECTILE) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            Vec3 from = source.getSourcePosition();
            if (!this.level().isClientSide && this.isAlive() && from != null) {
                Vec3 middle = Combat.center(this);
                this.send(middle.add(from.subtract(middle).normalize()));
                this.playSound(Content.ZINC_BAT.get(), 1, 1);
            }
            return false;
        }
        return super.hurt(source, amount);
    }

    // Fighting

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        if (this.moves.is(Move.CAGE)) return;
        this.watch(target);
        this.hover().setAltitude(target.getY() + 0.5);
        double reach = 2 + (this.getBbWidth() + target.getBbWidth()) / 2;
        if (sees && distance < reach && this.moves.idle()) {
            if (this.isReady() && canCage(target)) {
                this.victim = target;
                this.moves.start(Move.CAGE);
                return;
            }
            // Until it can do that again, and for those who do not fit in there.
            if (this.rest <= 0 || this.rest < REST - 14 && this.rest % 22 == 0) {
                this.setActiveRod((this.activeRod() + 1) % CROWN, this.random.nextBoolean() ? 1 : -1);
                this.moves.start(Move.SWAT);
                return;
            }
        }
        Player charge = this.charge();
        if (charge == null || target.distanceTo(charge) < LEASH) {
            if (distance > reach * 0.6) Footwork.approach(this, target, 1.25);
            else this.getNavigation().stop();
            return;
        }
        // Between its owner and whoever shoots at them from over there.
        Vec3 post = charge.position().add(target.position().subtract(charge.position()).multiply(1, 0, 1).normalize().scale(1.7)), way = post.subtract(this.position()).multiply(1, 0, 1);
        this.hover().setAltitude(charge.getY() + 0.7);
        this.glide(way, Math.min(1.6 / Math.max(way.length(), 0.4), 2.5));
    }

    private static boolean canCage(LivingEntity target) {
        return !target.getType().is(Content.CANNOT_BE_CAGED) && !(target instanceof ZincBlaze) && target.getBbWidth() <= 1.7F && target.getBbHeight() <= 3.2F && !(target.getVehicle() instanceof ZincBlaze);
    }

    @Override
    public void standDown() {
        // Whoever is in there does not get out only because it looks somewhere else.
        if (!this.isCaging() && !this.moves.is(Move.SWAT)) super.standDown();
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        if (move == Move.SWAT) {
            LivingEntity target = this.getTarget();
            if (ticks == SWAT && target != null && this.distanceTo(target) < 2.6 + target.getBbWidth() / 2 && this.doHurtTarget(target)) {
                Vec3 way = target.position().subtract(this.position()).multiply(1, 0, 1).normalize().yRot(-this.activeSide() * 0.6F);
                target.push(way.x * 0.45, 0.15, way.z * 0.45);
                target.hurtMarked = true;
                this.playSound(Content.ZINC_BAT.get(), 1.2F, 0.75F);
                this.jolt();
            }
            if (ticks >= SWAT_END) {
                int left = this.rest;
                this.rest(Math.max(left, 10));
            }
            return;
        }
        if (move != Move.CAGE) return;
        // Clients have to know where it is all the time, or the cage would close next to somebody.
        this.hasImpulse = true;
        boolean held = this.victim != null && this.victim.getVehicle() == this && this.victim.isAlive();
        switch (this.moves.phase()) {
            case 0 -> this.lunge(level, ticks);
            case 1 -> {
                if (!held) this.rest(20);
                else this.carry(level, ticks);
            }
            case 2 -> {
                if (!held) this.rest(20);
                else this.swing(ticks);
            }
            default -> {
                if (ticks == FLARE && held) this.letGo();
                // The game has just told the player where they are, and that made them stop.
                if (ticks == FLARE + 1 && this.victim instanceof ServerPlayer player && player.getVehicle() == null) player.connection.send(new ClientboundSetEntityMotionPacket(player.getId(), this.toss));
                this.hover().drive(this.toss.multiply(-0.12, 0, -0.12));
                if (ticks < SETTLE) return;
                this.victim = null;
                this.rest(REST);
            }
        }
    }

    // The cage

    /** Whether somebody is in there. */
    public boolean isCaging() {
        return this.moves.is(Move.CAGE) && this.moves.phase() > 0 && (this.moves.phase() < 3 || this.moves.ticks() <= FLARE);
    }

    /** It opens its rods like a claw and comes down over them. */
    private void lunge(ServerLevel level, int ticks) {
        LivingEntity target = this.victim;
        if (target == null || !target.isAlive() || this.distanceTo(target) > 6) {
            this.rest(10);
            return;
        }
        if (ticks == 0) {
            this.hazards = new Hazards(level, this, target);
            this.playSound(Content.ZINC_OPEN.get(), 1.2F, 1);
        }
        this.hazards.search();
        Vec3 way = target.position().add(0, target.getBbHeight() - PIVOT + 0.25, 0).subtract(this.position());
        double far = way.length();
        // Draws back a little, and is above them before the rods close.
        if (ticks < 3) this.hover().drive(way.multiply(1, 0, 1).normalize().scale(-0.12).add(0, 0.1, 0));
        else this.hover().drive(far < 0.02 ? Vec3.ZERO : way.scale(Math.min(0.95, far * 0.36) / far), 0.6);
        this.watch(target);
        if (ticks < SNAP) return;
        if (way.horizontalDistance() > 1.3 || Math.abs(way.y) > 2.2) {
            // It snaps at nothing.
            this.playSound(Content.ZINC_CAGE.get(), 0.8F, 1.15F);
            this.rest(25);
            return;
        }
        this.doHurtTarget(target);
        if (!target.isAlive()) {
            this.rest(25);
            return;
        }
        target.stopRiding();
        if (!target.startRiding(this, true)) {
            this.rest(40);
            return;
        }
        this.playSound(Content.ZINC_CAGE.get(), 1.4F, 1);
        this.jolt();
        this.setDeltaMovement(this.getDeltaMovement().scale(0.2));
        this.start = this.getY();
        Hazards.Spot spot = this.hazards.best();
        this.hazards = null;
        this.stand = spot == null ? null : Hazards.stand(level, this, spot);
        // Over the edge rather than onto it.
        this.aim = this.stand == null ? null : spot.pool() ? spot.at() : spot.at().add(0, -5, 0);
        this.moves.nextPhase();
    }

    private void carry(ServerLevel level, int ticks) {
        if (ticks == 6 && this.victim instanceof Player player) player.displayClientMessage(Component.translatable("the_brine.caged", this.getDisplayName()), true);
        if (this.stand == null) {
            // Nothing around, so the ground has to do.
            this.hover().drive(new Vec3(0, CLIMB * Math.min(1, (ticks + 3) / 8.0), 0));
            boolean blocked = ticks > 5 && this.verticalCollision && !this.onGround();
            if (this.getY() >= this.start + HEIGHT || blocked || ticks > PATIENCE) this.open(null);
            return;
        }
        Vec3 way = this.stand.subtract(this.position());
        double flat = way.horizontalDistance(), speed = Math.min(RUSH, 0.06 + flat * 0.22) * Math.min(1, (ticks + 1) / 6.0), climb = Mth.clamp(way.y * 0.25, -CLIMB, CLIMB);
        // The one in the cage must not get dragged over the ground, and what is in the way has to be flown over.
        double room = this.victim.getBbHeight() - PIVOT + 0.9;
        if (this.horizontalCollision || this.getY() - this.hover().ground() < room) climb = CLIMB;
        this.hover().drive(new Vec3(way.x / Math.max(flat, 0.01) * speed, climb, way.z / Math.max(flat, 0.01) * speed));
        if (flat > 0.5) this.face(way);
        if (flat < 1.1 && Math.abs(way.y) < 1.3) {
            this.moves.nextPhase();
            this.playSound(Content.ZINC_SWING.get(), 1, 0.8F);
        } else if (ticks > PATIENCE) {
            // There is no way there after all.
            this.stand = this.aim = null;
            this.start = this.getY();
        }
    }

    private void face(Vec3 way) {
        float yaw = Mth.approachDegrees(this.getYRot(), (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90, 25);
        this.setYRot(yaw);
        this.yBodyRot = this.yHeadRot = yaw;
    }

    /** Back and forth, farther every time. */
    private void swing(int ticks) {
        Vec3 way = this.aim.subtract(this.position()).multiply(1, 0, 1).normalize();
        this.face(way);
        // The weight below pulls it along.
        this.hover().drive(this.stand.subtract(this.position()).scale(0.2).add(way.scale(-swingAt(ticks) * 0.12)));
        if (ticks % 7 == 3) this.playSound(Content.ZINC_SWING.get(), 0.8F + ticks * 0.02F, 0.8F + ticks * 0.015F);
        if (ticks >= SWING) this.open(this.aim);
    }

    /** Works out how hard they have to be thrown to come down there. */
    private void open(@Nullable Vec3 at) {
        while (this.moves.phase() < 3) this.moves.nextPhase();
        this.toss = at == null ? Vec3.ZERO : arc(this.victim, at);
        this.playSound(Content.ZINC_TOSS.get(), 1.3F, 1);
        this.jolt();
    }

    private static Vec3 arc(LivingEntity thrown, Vec3 at) {
        Vec3 way = at.subtract(thrown.position());
        double rise = 0.42, gravity = thrown.getAttributeValue(Attributes.GRAVITY), height = 0, speed = rise, reach = 0, carry = 1;
        // What the game does to whoever is in the air, until they are down there.
        for (int tick = 0; tick < 70 && (speed > 0 || height > way.y); tick++) {
            height += speed;
            speed = (speed - gravity) * 0.98;
            reach += carry;
            carry *= 0.91;
        }
        double flat = way.horizontalDistance(), force = Mth.clamp(flat / Math.max(reach, 1), 0.3, 2.6);
        return new Vec3(way.x / Math.max(flat, 0.01) * force, rise, way.z / Math.max(flat, 0.01) * force);
    }

    private void letGo() {
        LivingEntity thrown = this.victim;
        thrown.stopRiding();
        thrown.setDeltaMovement(this.toss);
        thrown.resetFallDistance();
        thrown.hasImpulse = true;
        thrown.hurtMarked = true;
        thrown.setOnGround(false);
        Vec3 middle = Combat.center(thrown);
        ((ServerLevel) this.level()).sendParticles(ParticleTypes.LARGE_SMOKE, middle.x, middle.y, middle.z, 14, 0.4, 0.5, 0.4, 0.04);
    }

    /** How far the cage swings this long after it began to, in radians. Ahead is where they are to be thrown. */
    private static float swingAt(float ticks) {
        return 0.9F * Mth.clamp(ticks / 20, 0, 1) * Mth.sin(ticks * 0.449F);
    }

    /** Which way the cage hangs, and how far, in radians. */
    public Vec3 lean(float partialTick) {
        return this.leanO.lerp(this.lean, partialTick);
    }

    /** Where the middle of the cage is, seen from its feet, for somebody who is this tall. */
    public Vec3 cage(float partialTick, double height) {
        Vec3 lean = this.lean(partialTick);
        double angle = lean.length(), rope = height / 2 + 0.25;
        Vec3 way = angle < 0.001 ? Vec3.ZERO : lean.scale(Math.sin(angle) / angle);
        return new Vec3(way.x * rope, PIVOT - Math.cos(angle) * rope, way.z * rope);
    }

    private void swayCage() {
        this.leanO = this.lean;
        if (this.moves.is(Move.CAGE) && this.moves.phase() == 2) {
            this.lean = this.lean.lerp(Vec3.directionFromRotation(0, this.yBodyRot).scale(swingAt(this.moves.ticks() + 1)), 0.6);
            return;
        }
        // Whoever is in there trails behind.
        Vec3 step = this.isCaging() ? this.position().subtract(this.xo, this.yo, this.zo).multiply(-0.9, 0, -0.9) : Vec3.ZERO;
        this.lean = this.lean.lerp(step, 0.22);
    }

    @Override
    protected void positionRider(Entity rider, MoveFunction move) {
        Vec3 at = this.position().add(this.cage(1, rider.getBbHeight()));
        move.accept(rider, at.x, at.y - rider.getBbHeight() / 2, at.z);
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity rider) {
        return rider.position();
    }

    /** Whoever is in there does not steer it. */
    @Override
    @Nullable
    public LivingEntity getControllingPassenger() {
        return null;
    }

    /** They hang in there and kick. */
    @Override
    public boolean shouldRiderSit() {
        return false;
    }

    /** But they can hit it. */
    @Override
    public boolean canRiderInteract() {
        return true;
    }

    @Override
    protected void serverTick(ServerLevel level) {
        if (this.isVehicle() && !this.isCaging()) this.ejectPassengers();
        this.watchSky(level);
    }

    @Override
    public void tick() {
        super.tick();
        this.swayCage();
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!this.level().isClientSide && this.dead) this.ejectPassengers();
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return this.moves.is(Move.CAGE) ? super.getBoundingBoxForCulling().inflate(1.5) : super.getBoundingBoxForCulling();
    }

    @Override
    protected double hoverHeight() {
        return 0.7;
    }

    @Override
    protected float spinSpeed() {
        return this.isCaging() ? 0.6F : 1;
    }
}
