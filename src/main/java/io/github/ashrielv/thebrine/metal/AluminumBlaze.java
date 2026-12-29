package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.compat.Air;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.mixin.HangTimeAccessor;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Its middle ring is a rotor, and it swims through the air with it, along the line on which it moves. To turn back it does not turn around:
 * its head slips through its rods to the other end. Shots bend away from it, breezes run from it, and it rams people in a very fast and very low pass.
 */
public class AluminumBlaze extends MetalBlaze {
    /** Ticks it pulls itself together, and until it has caught itself after a pass. */
    public static final int COIL = 15, RECOVER = 12;
    /** Blocks per tick. */
    private static final double PASS = 1.45, CIRCLE = 0.42;
    private static final int REST = 45;
    /** How far above their feet it passes someone, and how far it goes on behind them. */
    private static final double SKIM = 0.35, BEYOND = 9;
    private static final double RANGE = 17, CLOSEST = 4.5;
    /** How far from it shots go past, from how far away it bends them, and by how much in a tick, in radians. */
    private static final double BERTH = 2.4, WIND = 13, BEND = 0.3;
    /** Within this many blocks no breeze wants to be. */
    private static final double SCARY = 14;

    /** Ticks until it is above somebody at the latest, how long it draws everybody up, how long it is upset, and how long it blows them away. */
    public static final int RISE = 45, DRAW = 80, BUZZ = 14, BLAST = 7;
    /** How far above somebody's feet it does that, how far its wind reaches, and from how far away it catches them. */
    private static final double ABOVE = 5.5, REACH = 20, CATCH = 12;
    /** From here on it tosses them, at this speed. */
    private static final double CLOSE = 2.3, TOSS = 1;
    /** A nozzle of Create divides the distance by this. */
    private static final double WEIGHT = 32, FASTEST = 1.6;
    private static final int UPDRAFTS = 220, FLIES = 40;
    private static final ResourceLocation THIN_AIR = TheBrine.id("thin_air");
    /** How much air there is around it: 1 on the ground, and 0 where there is none. */
    private static final EntityDataAccessor<Float> AIR = SynchedEntityData.defineId(AluminumBlaze.class, EntityDataSerializers.FLOAT);

    private int side = 1, sideTicks, waited;
    private int untilUpdraft = 100;
    /** When it has let go of whom, by its own age. */
    private final Map<Entity, Integer> tossed = new WeakHashMap<>();
    private final Fade fallen = new Fade(0.05F, 0);
    /** The way of the pass: down to somebody in a curve, and up again behind them. */
    private Vec3 from = Vec3.ZERO, low = Vec3.ZERO, ahead = Vec3.ZERO;
    private double along;
    private final Set<Entity> rammed = new HashSet<>();

    // What clients know about how it swims.
    private Vec3 flow = Vec3.ZERO, axis = new Vec3(0, 1, 0), axisO = this.axis;
    private int leading = 1, sinceSwap = 100, calm;
    private float slip = 1, slipO = 1, rotor, rotorO, haste, hasteO;

    public AluminumBlaze(EntityType<? extends AluminumBlaze> type, Level level) {
        super(type, level, Metal.ALUMINUM);
        this.moveControl = new SwimControl(this);
    }

    public static void listen(IEventBus bus) {
        bus.addListener((LivingChangeTargetEvent event) -> {
            if (event.getEntity() instanceof Breeze breeze && event.getNewAboutToBeSetTarget() != null
                    && !breeze.level().getEntitiesOfClass(AluminumBlaze.class, breeze.getBoundingBox().inflate(SCARY), LivingEntity::isAlive).isEmpty()) event.setCanceled(true);
        });
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(AIR, 1F);
    }

    // The air. It swims in it, so it is only as fast and as strong as there is some.

    public float air() {
        return this.entityData.get(AIR);
    }

    /** Whether there is nothing that it could swim in, so that it lies on the ground. */
    public boolean isGrounded() {
        return this.air() <= 0;
    }

    /** How much of it has fallen to pieces, from 0 to 1. */
    public float fallen(float partialTick) {
        return this.fallen.get(partialTick);
    }

    private void breathe(ServerLevel level) {
        float air = Math.round(Air.pressure(level, this.position()) * 50) / 50F;
        if (air == this.air()) return;
        this.entityData.set(AIR, air);
        for (Holder<Attribute> attribute : List.of(Attributes.ATTACK_DAMAGE, Attributes.MOVEMENT_SPEED)) {
            AttributeInstance instance = this.getAttribute(attribute);
            if (instance != null) instance.addOrUpdateTransientModifier(new AttributeModifier(THIN_AIR, air - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    @Override
    protected boolean isReady() {
        return super.isReady() && !this.isGrounded();
    }

    /** It is light, and used to falling. */
    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean smolders() {
        return !this.isGrounded() && super.smolders();
    }

    @Override
    protected Goal createStrollGoal() {
        return new SwimAboutGoal(this);
    }

    /** Swims in this direction, in blocks per tick. */
    void swim(Vec3 to, double speed) {
        Vec3 way = to.subtract(this.position());
        double length = way.length();
        speed *= this.air();
        this.hover().drive(length < 0.05 ? Vec3.ZERO : way.scale(Math.min(speed, length * 0.3) / length), 0.12);
    }

    // The pass

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        if (this.isGrounded()) return;
        if (this.moves.is(Move.UPDRAFT)) {
            this.watch(target);
            return;
        }
        if (this.moves.is(Move.PASS)) {
            if (this.moves.phase() == 0) this.watch(target);
            return;
        }
        this.watch(target);
        if (!sees) {
            Footwork.approach(this, target, 1.2);
            return;
        }
        if (this.isReady() && this.tickCount % 4 == 0 && distance < RANGE) {
            if (this.untilUpdraft <= 0 && this.above(target) != null) {
                this.untilUpdraft = UPDRAFTS + this.random.nextInt(120);
                this.tossed.clear();
                this.moves.start(Move.UPDRAFT);
                return;
            }
            this.waited += 4;
            Vec3 way = target.position().subtract(this.position());
            // From above if there is room for that.
            if (way.horizontalDistance() > CLOSEST && (way.y < -2.2 || this.waited > 50) && this.plan(target)) {
                this.waited = 0;
                this.moves.start(Move.PASS);
                return;
            }
        }
        this.circle(target);
    }

    /** Around its target, up and down, now and then the other way around. */
    private void circle(LivingEntity target) {
        if (--this.sideTicks <= 0 || this.horizontalCollision && this.sideTicks < 40) {
            this.side = -this.side;
            this.sideTicks = 50 + this.random.nextInt(60);
        }
        double around = Mth.atan2(this.getZ() - target.getZ(), this.getX() - target.getX()) + this.side * 0.5, wave = (this.tickCount + this.getId() * 7) * 0.045;
        double height = 4 + 1.5 * Math.sin(wave), radius = 8 + 1.5 * Math.cos(wave * 0.7);
        for (double[] place : new double[][]{{radius, height}, {radius, 1.2}, {CLOSEST + 0.7, height * 0.6}, {CLOSEST + 0.7, 0.8}}) {
            Vec3 to = target.position().add(Math.cos(around) * place[0], place[1], Math.sin(around) * place[0]);
            if (!this.isClear(to)) continue;
            this.swim(to, CIRCLE);
            return;
        }
        Footwork.approach(this, target, 1);
    }

    boolean isClear(Vec3 to) {
        return this.level().noCollision(this, this.getDimensions(this.getPose()).makeBoundingBox(to)) && Combat.isClear(this, Combat.center(this), to.add(0, this.getBbHeight() / 2, 0));
    }

    /** Works out the way of the pass. Returns whether there is one. */
    private boolean plan(LivingEntity target) {
        this.from = this.position();
        this.low = this.lowest(target);
        Vec3 way = this.low.subtract(this.from).multiply(1, 0, 1);
        if (way.lengthSqr() < 1) return false;
        this.ahead = way.normalize();
        AABB box = this.getBoundingBox().deflate(0.05, 0.1, 0.05);
        // How it ends does not matter that much.
        for (double at = 0.12; at < 1.4; at += 0.12) if (!this.level().noCollision(this, box.move(this.pass(at).subtract(this.position())))) return false;
        return true;
    }

    /** Just above the ground, or above the water that somebody swims in. */
    private Vec3 lowest(LivingEntity target) {
        Vec3 feet = target.position();
        HitResult surface = SubLevels.clip(this.level(), new ClipContext(feet.add(0, 2, 0), feet, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this));
        return feet.add(0, SKIM + (surface.getType() == HitResult.Type.MISS ? 0 : surface.getLocation().y - feet.y), 0);
    }

    /** Where it is on its way, from 0 to 1 until it gets to its target, and from there to 2. */
    private Vec3 pass(double at) {
        if (at <= 1) return curve(this.from, this.low.subtract(this.ahead.scale(this.low.subtract(this.from).horizontalDistance() * 0.55)), this.low, at);
        return curve(this.low, this.low.add(this.ahead.scale(BEYOND * 0.55)), this.low.add(this.ahead.scale(BEYOND)).add(0, 5, 0), at - 1);
    }

    private static Vec3 curve(Vec3 a, Vec3 b, Vec3 c, double at) {
        return a.scale((1 - at) * (1 - at)).add(b.scale(2 * at * (1 - at))).add(c.scale(at * at));
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        LivingEntity target = this.getTarget();
        if (this.isGrounded()) {
            this.rest(20);
            return;
        }
        if (move == Move.UPDRAFT) {
            this.updraft(level, target, ticks);
            return;
        }
        switch (this.moves.phase()) {
            case 0 -> {
                if (target == null) {
                    this.rest(10);
                    return;
                }
                if (ticks == 1) this.playSound(Content.ALUMINUM_COIL.get(), 1.2F, 1);
                // It draws back a little, like a spring.
                Vec3 back = this.position().subtract(target.position()).normalize().scale(this.air());
                this.hover().drive(back.scale(0.09 * Math.max(0, 1 - ticks / (double) COIL)), 0.3);
                if (ticks < COIL) return;
                if (!this.plan(target)) {
                    this.rest(12);
                    return;
                }
                this.along = 0;
                this.rammed.clear();
                this.moves.nextPhase();
                // From where it circles, it is loudest when it gets there.
                level.playSound(null, this, Content.ALUMINUM_PASS.get(), this.getSoundSource(), 1.6F, 1);
                this.rush();
            }
            case 1 -> {
                this.ram(level);
                if (this.along >= 2) this.moves.nextPhase();
                else if (ticks > 2 && (this.horizontalCollision || this.verticalCollision && this.along > 1.1)) {
                    // Bounces off, head last.
                    this.playSound(Content.ALUMINUM_LAND.get(), 1.2F, 0.7F);
                    this.setDeltaMovement(this.ahead.scale(-0.5).add(0, 0.3, 0));
                    this.ahead = this.ahead.scale(-1);
                    this.moves.nextPhase();
                } else {
                    if (target != null && this.along < 0.7) {
                        Vec3 off = this.lowest(target).subtract(this.low);
                        this.low = this.low.add(off.length() < 0.2 ? off : off.normalize().scale(0.2));
                    }
                    this.rush();
                }
            }
            default -> {
                double left = 1 - ticks / (double) RECOVER;
                this.hover().drive(this.ahead.scale(0.6 * left).add(0, 0.22 * left, 0), 0.25);
                if (ticks >= RECOVER) this.rest(REST + this.random.nextInt(30));
            }
        }
    }

    private void rush() {
        Vec3 here = this.pass(this.along);
        double step = 0.02, pace = this.pass(this.along + step).distanceTo(here) / step;
        // It picks up speed on the way down.
        this.along += PASS * this.air() * Math.min(0.55 + this.along * 0.9, 1) / Math.max(pace, 0.5);
        this.hover().drive(this.pass(Math.min(this.along, 2)).subtract(this.position()), 1);
        this.hasImpulse = true;
    }

    /** Whoever is in the way takes off, nobody knows where to. */
    private void ram(ServerLevel level) {
        Vec3 moved = this.position().subtract(this.xo, this.yo, this.zo);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().expandTowards(moved.scale(-1)).inflate(0.35, 0.1, 0.35))) {
            if (Combat.spares(this, entity) || !Combat.brushes(this, moved, entity, 0.35) || !this.rammed.add(entity) || !this.doHurtTarget(entity)) continue;
            this.jolt();
            this.playSound(Content.ALUMINUM_HIT.get(), 1.3F, 1);
            level.sendParticles(Glint.glow(Metal.ALUMINUM, 1.4F), entity.getX(), entity.getY(0.5), entity.getZ(), 10, 0.2, 0.3, 0.2, 0.2);
            double firm = 1 - Mth.clamp(entity.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0, 1), around = this.random.nextDouble() * Math.PI * 2, far = 0.45 + this.random.nextDouble() * 0.45;
            entity.setDeltaMovement(new Vec3(Math.cos(around) * far, 0.75 + this.random.nextDouble() * 0.3, Math.sin(around) * far).scale(firm * this.air()));
            entity.hasImpulse = true;
            entity.hurtMarked = true;
        }
    }

    // The updraft

    /** Where it wants to be above somebody, or null if there is no room for that. */
    @Nullable
    private Vec3 above(LivingEntity target) {
        for (double height = ABOVE; height > 3.4; height -= 1) {
            Vec3 to = target.position().add(0, height, 0);
            if (this.level().noCollision(this, this.getDimensions(this.getPose()).makeBoundingBox(to)) && Combat.isClear(this, Combat.center(target), to)) return to;
        }
        return null;
    }

    private void updraft(ServerLevel level, @Nullable LivingEntity target, int ticks) {
        switch (this.moves.phase()) {
            case 0 -> {
                Vec3 to = target == null ? null : this.above(target);
                if (to == null || ticks > RISE) {
                    this.rest(15);
                    return;
                }
                this.swim(to, 0.6);
                if (this.position().distanceToSqr(to) > 1) return;
                this.moves.nextPhase();
                level.playSound(null, this, Content.ALUMINUM_UPDRAFT.get(), this.getSoundSource(), 1.6F, 1);
            }
            case 1 -> {
                // Slowly enough that one can run away from below it.
                Vec3 to = target == null ? null : this.above(target);
                this.swim(to == null || Math.abs(to.y - this.getY()) > 3 ? this.position() : to, 0.12);
                this.blow(false);
                if (ticks >= DRAW) this.rest(REST);
            }
            case 2 -> {
                this.hover().drive(Vec3.ZERO, 0.4);
                if (ticks < BUZZ) return;
                this.moves.nextPhase();
                level.playSound(null, this, Content.ALUMINUM_BLAST.get(), this.getSoundSource(), 2, 1);
            }
            case 3 -> {
                this.hover().drive(Vec3.ZERO, 0.4);
                this.blow(true);
                if (ticks >= BLAST) this.moves.nextPhase();
            }
            default -> {
                this.hover().drive(Vec3.ZERO, 0.2);
                if (ticks >= RECOVER) this.rest(REST);
            }
        }
    }

    /**
     * What a nozzle does. Everybody but its friends is drawn towards it, or blown away. Players move on their own computer.
     *
     * @param away whether it has had enough of them
     */
    private void blow(boolean away) {
        Vec3 middle = Combat.center(this);
        float air = this.air();
        for (Entity one : this.level().getEntities(this, AABB.ofSize(middle, CATCH * 2, CATCH * 2, CATCH * 2), Blower::isLight)) {
            Vec3 center = one.getBoundingBox().getCenter(), way = center.subtract(middle);
            double distance = way.length();
            Integer when = this.tossed.get(one);
            if (distance > CATCH || distance < 0.01 || !one.isAlive() || Bond.of(this) != null && Bond.protects(this, one) || !away && when != null && this.tickCount - when < FLIES || !Combat.isClear(this, middle, center)) continue;
            boolean server = !this.level().isClientSide;
            if (!away && distance < CLOSE + one.getBbHeight() * 0.3) {
                this.tossed.put(one, this.tickCount);
                if (server) this.toss(one, air);
                continue;
            }
            one.fallDistance = 0;
            if (one instanceof ServerPlayer player) ((HangTimeAccessor) player.connection).the_brine$setHangTime(0);
            if (one instanceof Player player ? server || !player.isLocalPlayer() : !server) continue;
            way = way.scale((away ? 1 : -1) / distance);
            double push = Math.min(air * (REACH - distance) / WEIGHT, FASTEST - one.getDeltaMovement().dot(way));
            if (push <= 0) continue;
            one.setDeltaMovement(one.getDeltaMovement().add(way.scale(push)));
            one.hasImpulse = true;
            one.hurtMarked = true;
        }
    }

    private void toss(Entity one, float air) {
        double around = this.random.nextDouble() * Math.PI * 2, far = 0.15 + this.random.nextDouble() * 0.3;
        one.setDeltaMovement(new Vec3(Math.cos(around) * far, TOSS + this.random.nextDouble() * 0.2, Math.sin(around) * far).scale(air));
        one.hasImpulse = true;
        one.hurtMarked = true;
        one.fallDistance = 0;
        if (one instanceof LivingEntity) this.playSound(Content.ALUMINUM_HIT.get(), 1, 1.2F);
        if (this.level() instanceof ServerLevel level) level.sendParticles(ParticleTypes.SMALL_GUST, one.getX(), one.getY(0.5), one.getZ(), 3, 0.3, 0.3, 0.3, 0);
    }

    /** Nobody disturbs it in the middle of that. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!super.hurt(source, amount)) return false;
        if (this.level() instanceof ServerLevel level && this.isAlive() && this.moves.is(Move.UPDRAFT) && this.moves.phase() < 2) {
            while (this.moves.phase() < 2) this.moves.nextPhase();
            level.playSound(null, this, Content.ALUMINUM_BUZZ.get(), this.getSoundSource(), 1.8F, 1);
        }
        return true;
    }

    // The wind around it

    /** Turns whatever would hit it aside, a little in every tick. There is no room for that if somebody shoots from right in front of it. */
    private void bend(ServerLevel level) {
        for (Projectile shot : level.getEntitiesOfClass(Projectile.class, this.getBoundingBox().inflate(WIND), shot -> Combat.isThreat(this, shot) && Combat.flies(shot))) {
            Vec3 movement = shot.getDeltaMovement(), way = Combat.center(this).subtract(shot.getBoundingBox().getCenter());
            double speed = movement.length(), distance = way.length();
            Vec3 heading = movement.scale(1 / speed);
            double before = way.dot(heading);
            if (before <= 0 || distance < 0.1) continue;
            Vec3 past = heading.scale(before).subtract(way);
            double miss = past.length();
            if (miss >= BERTH) continue;
            // Straight at it, one side is as good as the other, as long as it is not the ground.
            Vec3 aside = miss > 0.15 ? past.scale(1 / miss) : heading.cross(new Vec3(0, (shot.getId() & 1) == 0 ? 1 : -1, 0)).add(0, 0.4, 0).normalize();
            // Not into the ground right in front of it.
            if (aside.y < 0) aside = new Vec3(aside.x, 0, aside.z).add(heading.cross(new Vec3(0, (shot.getId() & 1) == 0 ? 0.3 : -0.3, 0))).normalize();
            double needed = Math.asin(Math.min(BERTH / distance, 1)) - Math.asin(Math.min(miss / distance, 1)), turn = Math.min(needed, BEND * this.air());
            Vec3 bent = heading.scale(Math.cos(turn)).add(aside.scale(Math.sin(turn))).normalize();
            shot.setDeltaMovement(bent.scale(speed));
            shot.setYRot((float) (Mth.atan2(bent.x, bent.z) * Mth.RAD_TO_DEG));
            shot.setXRot((float) (Math.asin(bent.y) * Mth.RAD_TO_DEG));
            shot.hasImpulse = true;
            level.sendParticles(ParticleTypes.SMALL_GUST, shot.getX(), shot.getY(), shot.getZ(), 1, 0, 0, 0, 0);
        }
    }

    /** Breezes forget whom they are after and get away from it. */
    private void scare(ServerLevel level) {
        for (Breeze breeze : level.getEntitiesOfClass(Breeze.class, this.getBoundingBox().inflate(SCARY), LivingEntity::isAlive)) {
            Brain<Breeze> brain = breeze.getBrain();
            brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
            if (brain.hasMemoryValue(MemoryModuleType.WALK_TARGET)) continue;
            Vec3 away = null;
            for (int i = 0; i < 5; i++) {
                Vec3 to = DefaultRandomPos.getPosAway(breeze, 16, 7, this.position());
                if (to != null && (away == null || to.distanceToSqr(this.position()) > away.distanceToSqr(this.position()))) away = to;
            }
            if (away != null) brain.setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(away, 1, 1));
        }
    }

    @Override
    protected void serverTick(ServerLevel level) {
        if (this.tickCount % 10 == 1) this.breathe(level);
        this.untilUpdraft--;
        if (this.isGrounded()) return;
        this.bend(level);
        if (this.tickCount % 10 == 0) this.scare(level);
    }

    // How it looks from outside

    /** Clients would see it a few blocks behind where it is, and whoever it rams would fly off before it is there. */
    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        super.lerpTo(x, y, z, yRot, xRot, this.moves.is(Move.PASS) && this.moves.phase() > 0 ? 1 : steps);
    }

    @Override
    public void tick() {
        super.tick();
        this.fallen.tick(this.isGrounded() ? 1 : 0);
        if (!this.level().isClientSide || !this.isAlive()) return;
        this.drift();
        if (this.moves.is(Move.UPDRAFT) && (this.moves.phase() == 1 || this.moves.phase() == 3)) this.blow(this.moves.phase() == 3);
    }

    /** Which way it lies in the air, and which end its head is at. */
    private void drift() {
        this.axisO = this.axis;
        this.slipO = this.slip;
        this.rotorO = this.rotor;
        this.hasteO = this.haste;
        this.flow = this.flow.lerp(this.position().subtract(this.xo, this.yo, this.zo), 0.4);
        double speed = this.flow.length();
        this.calm = speed < 0.08 ? this.calm + 1 : 0;
        // It gets up when it has stopped, but not when it is only about to turn back.
        Vec3 up = new Vec3(0, 1, 0), wish = this.calm == 0 ? this.flow.scale(1 / speed) : this.calm < 10 ? this.axis.scale(this.leading) : up;
        boolean coils = this.moves.is(Move.PASS) && this.moves.phase() == 0;
        if (coils) wish = this.getViewVector(1);
        boolean draws = this.moves.is(Move.UPDRAFT);
        if (draws || this.isGrounded()) wish = up;
        wish = wish.lengthSqr() < 0.01 ? up : wish.normalize();
        this.sinceSwap++;
        // Backwards: that end goes first from now on.
        if (this.axis.dot(wish) * this.leading < -0.4 && this.sinceSwap > 12) {
            this.leading = -this.leading;
            this.sinceSwap = 0;
        }
        Vec3 to = wish.scale(this.leading);
        if (this.axis.dot(to) > -0.95) this.axis = Combat.turn(this.axis, to, coils || this.moves.is(Move.PASS) ? 0.4 : this.calm > 0 ? 0.11 : 0.2);
        this.slip = Mth.approach(this.slip, this.leading, 0.2F);
        this.haste = Mth.lerp(0.25F, this.haste, (float) Math.min(speed / 0.5, 1.6));
        this.rotor += 0.5F + this.haste * 0.45F + (coils ? 0.5F : draws ? 0.9F : 0);
        if (this.isGrounded()) this.rotor = this.rotorO;
    }

    /** From its lower rods to its upper ones. */
    public Vec3 axis(float partialTick) {
        return this.axisO.lerp(this.axis, partialTick).normalize();
    }

    /** From 1 while its head is at its upper end to -1 at the other one. */
    public float slip(float partialTick) {
        return Mth.lerp(partialTick, this.slipO, this.slip);
    }

    /** How far its rotor has turned. */
    public float rotor(float partialTick) {
        return Mth.lerp(partialTick, this.rotorO, this.rotor);
    }

    /** How fast it is, where 1 is as fast as it usually gets. */
    public float haste(float partialTick) {
        return Mth.lerp(partialTick, this.hasteO, this.haste);
    }

    @Override
    protected void show() {
        boolean draws = this.moves.is(Move.UPDRAFT);
        if (this.tickCount % 7 == 0 && !this.isSilent() && !this.isGrounded()) {
            this.level().playLocalSound(this.getX(), this.getY(0.5), this.getZ(), Content.ALUMINUM_ROTOR.get(), this.getSoundSource(), 0.5F + this.haste * 0.3F + (draws ? 0.4F : 0), 0.9F + this.haste * 0.25F + (draws ? 0.2F : 0), false);
        }
        if (draws) this.showUpdraft();
        if (!this.moves.is(Move.PASS)) return;
        Vec3 middle = Combat.center(this), front = this.axis.scale(this.leading);
        if (this.moves.phase() == 0) {
            // The fire is pressed out of it, mostly at the back.
            int count = 2 + this.moves.ticks() / 3;
            for (int i = 0; i < count; i++) {
                Vec3 out = new Vec3(this.random.nextGaussian(), this.random.nextGaussian(), this.random.nextGaussian()).normalize();
                out = out.subtract(front.scale(out.dot(front) * 0.6 + 0.5)).scale(0.16 + this.moves.ticks() * 0.012);
                this.level().addParticle(this.random.nextInt(3) == 0 ? new Glint(Content.FIRE_BREATH.get(), Metal.ALUMINUM.flame, Metal.ALUMINUM.core, 0.7F) : Glint.flame(Metal.ALUMINUM, 0.9F), middle.x, middle.y, middle.z, out.x, out.y, out.z);
            }
        } else if (this.moves.phase() == 1) {
            for (int i = 0; i < 5; i++) {
                Vec3 at = middle.subtract(this.flow.scale(this.random.nextDouble()));
                this.level().addParticle(Glint.flame(Metal.ALUMINUM, 1), at.x + this.random.nextGaussian() * 0.2, at.y + this.random.nextGaussian() * 0.2, at.z + this.random.nextGaussian() * 0.2, 0, 0.01, 0);
            }
        }
    }

    private void showUpdraft() {
        Vec3 middle = Combat.center(this);
        switch (this.moves.phase()) {
            case 1 -> {
                // Up from below in a funnel, around and around.
                for (int i = 0; i < 3; i++) {
                    double around = this.random.nextDouble() * Math.PI * 2, down = 1.5 + this.random.nextDouble() * 4.5, wide = 0.5 + down * 0.55;
                    Vec3 off = new Vec3(Math.cos(around) * wide, -down, Math.sin(around) * wide), pace = off.scale(-0.12).add(-off.z * 0.07, 0, off.x * 0.07);
                    this.level().addParticle(i == 0 ? Glint.flame(Metal.ALUMINUM, 0.9F) : ParticleTypes.POOF, middle.x + off.x, middle.y + off.y, middle.z + off.z, pace.x, pace.y, pace.z);
                }
                BlockPos below = BlockPos.containing(this.getX(), HoverControl.ground(this) - 0.1, this.getZ());
                BlockState ground = this.level().getBlockState(below);
                if (ground.isAir() || !ground.getFluidState().isEmpty()) return;
                double around = this.random.nextDouble() * Math.PI * 2, wide = 1 + this.random.nextDouble() * 2.5;
                this.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), this.getX() + Math.cos(around) * wide, below.getY() + 1.1, this.getZ() + Math.sin(around) * wide, -Math.cos(around) * 0.2, 0.35, -Math.sin(around) * 0.2);
            }
            case 2 -> {
                for (int i = 0; i < 3; i++) this.level().addParticle(Glint.glow(Metal.ALUMINUM, 1), middle.x, middle.y, middle.z, this.random.nextGaussian() * 0.2, this.random.nextGaussian() * 0.2, this.random.nextGaussian() * 0.2);
            }
            case 3 -> {
                if (this.moves.ticks() > 2) return;
                for (int i = 0; i < 30; i++) {
                    Vec3 out = new Vec3(this.random.nextGaussian(), this.random.nextGaussian(), this.random.nextGaussian()).normalize().scale(0.7 + this.random.nextDouble() * 0.5);
                    this.level().addParticle(i % 4 == 0 ? Glint.flame(Metal.ALUMINUM, 1.2F) : ParticleTypes.POOF, middle.x + out.x, middle.y + out.y, middle.z + out.z, out.x, out.y, out.z);
                }
            }
            default -> {
            }
        }
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return super.getBoundingBoxForCulling().inflate(1.2);
    }

    /** Whether it belongs to somebody whom it has to stay with. */
    @Nullable
    LivingEntity company() {
        Bond bond = Bond.of(this);
        return bond != null && bond.order() == Bond.Order.FOLLOW ? Bond.owner(this) : null;
    }
}
