package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.Embers;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Has next to nothing of its own, but it is curious. It looks others up and down until it has found out how they do it, and turns one of its rods
 * into one of theirs, see {@link Imitation}. When there is nobody to look at it carves signs into everything, see {@link InvarRune}.
 */
public class InvarFlicker extends MetalFlicker implements RodHome, Beamer {
    public static final int RODS = 8;
    /** What its rods are made of, five bits for each: nothing for invar, or the number of the metal plus one. */
    private static final EntityDataAccessor<Long> COPIES = SynchedEntityData.defineId(InvarFlicker.class, EntityDataSerializers.LONG);
    private static final int BITS = 5;
    /** The rod it uses, and after that the one it has thrown, plus one, or nothing if they are all there. */
    private static final EntityDataAccessor<Integer> ACTIVE = SynchedEntityData.defineId(InvarFlicker.class, EntityDataSerializers.INT);
    private static final int AWAY = 3;
    /** Where the rod goes, or the light, seen from its feet. */
    private static final EntityDataAccessor<Vector3f> WAY = SynchedEntityData.defineId(InvarFlicker.class, EntityDataSerializers.VECTOR3);
    /** Where it carves: the block that the sign will be in, which one, and the face. */
    private static final EntityDataAccessor<BlockPos> PLACE = SynchedEntityData.defineId(InvarFlicker.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Integer> SIGN = SynchedEntityData.defineId(InvarFlicker.class, EntityDataSerializers.INT);

    /** Carving: ticks until its rods have met, for each dot of the sign, and until they are back. */
    public static final int JOIN = 16, DOT = 2, PART = 16;
    /** Ticks it looks somebody up and down, then until its own rod changes, and until that is back. */
    public static final int GAZE = 54, CHANGE = 40, SHOW = 66;
    /** How far above the ground it carves, and how far from a wall. */
    static final double HOVER = 0.6, STANDOFF = 0.95;
    private static final int PATIENCE = 60;
    private static final double NEAR = 7, FAR = 13;

    private final Harmony harmony = new Harmony(this);
    private final Beam beam = new Beam(this, WAY);
    private final Spinner spinner = new Spinner(0.0065F, 0.36F);
    /** Ticks until it can use each rod again. */
    private final int[] rests = new int[RODS];
    private Vec3 aim = Vec3.ZERO, stand = Vec3.ZERO;
    private int patience;
    @Nullable
    private LivingEntity subject, friend;
    /** Who has just struck it. */
    @Nullable
    private LivingEntity striker;
    @Nullable
    private UUID thrown;
    private int thrownFor;
    /** Clients: a rod that has just come back. */
    @Nullable
    private Rods.Arrival arrival;

    public InvarFlicker(EntityType<? extends InvarFlicker> type, Level level) {
        super(type, level, Metal.INVAR);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(COPIES, 0L);
        builder.define(ACTIVE, 0);
        builder.define(WAY, new Vector3f());
        builder.define(PLACE, BlockPos.ZERO);
        builder.define(SIGN, 0);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(0, new InvarGoals.Examine(this));
        this.goalSelector.addGoal(0, new InvarGoals.Etch(this));
    }

    // What it has seen

    /** What this rod is made of now, or null if it is still its own. */
    @Nullable
    public Metal copied(int rod) {
        int id = (int) (this.entityData.get(COPIES) >> rod * BITS) & (1 << BITS) - 1;
        return id == 0 || id > Metal.values().length ? null : Metal.values()[id - 1];
    }

    private void copy(int rod, Metal metal) {
        long mask = (1L << BITS) - 1 << rod * BITS;
        this.entityData.set(COPIES, this.entityData.get(COPIES) & ~mask | (long) (metal.ordinal() + 1) << rod * BITS);
    }

    /** The rod that is made of this, or -1. */
    private int rodOf(Metal metal) {
        for (int rod = 0; rod < RODS; rod++) if (this.copied(rod) == metal) return rod;
        return -1;
    }

    /** The next rod that is still its own, or -1. */
    private int ownRod() {
        // Those of the upper ring first, which are easier to see.
        for (int rod = 0; rod < RODS; rod++) if (this.copied(rod) == null) return rod;
        return -1;
    }

    /** Whether it could learn something from this one. */
    boolean isCurious(LivingEntity other) {
        return other != this && other.isAlive() && other instanceof MetalMob metal && Imitation.of(metal.metal()) != null && !(other instanceof BoneBlaze) && !other.isInvisible()
                && this.rodOf(metal.metal()) < 0 && this.ownRod() >= 0;
    }

    /** The rod it is busy with. */
    public int activeRod() {
        return this.entityData.get(ACTIVE) & (1 << AWAY) - 1;
    }

    private void setActiveRod(int rod) {
        this.entityData.set(ACTIVE, this.entityData.get(ACTIVE) >> AWAY << AWAY | rod);
    }

    /** Whether it has thrown this one. */
    public boolean isAway(int rod) {
        return this.entityData.get(ACTIVE) >> AWAY == rod + 1;
    }

    private void setAway(int rod) {
        this.entityData.set(ACTIVE, this.activeRod() | rod + 1 << AWAY);
    }

    /** What it does in {@link Move#MIMIC}. */
    @Nullable
    public Imitation imitation() {
        return Imitation.of(this.copied(this.activeRod()));
    }

    void examine(LivingEntity subject) {
        this.subject = subject;
        this.moves.start(Move.EXAMINE);
    }

    /** Where it looks while it looks somebody up and down: 0 for their feet, and 1 for as high as they go. */
    public static float gaze(float ticks) {
        if (ticks < 12) return Mth.lerp(ease(ticks / 10), 0.6F, 0);
        if (ticks < 29) return ease((ticks - 12) / 13);
        if (ticks < 44) return 1 - ease((ticks - 29) / 12);
        return 0.55F * ease((ticks - 44) / 7);
    }

    private static float ease(float t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private void look(ServerLevel level, int ticks) {
        LivingEntity subject = this.subject;
        if (this.moves.phase() == 0) {
            if (subject == null || !this.isCurious(subject) || this.distanceTo(subject) > 7) {
                this.rest(10);
                return;
            }
            this.getLookControl().setLookAt(subject.getX(), subject.getY() - 0.4 + (subject.getBbHeight() + 1) * gaze(ticks), subject.getZ(), 40, 90);
            if (ticks == 13 || ticks == 30) this.playSound(Content.INVAR_EXAMINE.get(), 0.9F, ticks == 13 ? 1.15F : 0.9F);
            if (ticks < GAZE) return;
            this.setActiveRod(this.ownRod());
            this.moves.nextPhase();
            return;
        }
        // It holds its own rod right in front of its eyes.
        Vec3 ahead = subject != null ? subject.position().subtract(this.position()).multiply(1, 0, 1) : Vec3.directionFromRotation(0, this.getYHeadRot());
        if (ahead.lengthSqr() > 0.01) this.getLookControl().setLookAt(this.getEyePosition().add(ahead.normalize().scale(3)));
        if (ticks == CHANGE - 20) this.playSound(Content.INVAR_CHANGE.get(), 1, 1);
        if (ticks == CHANGE) {
            if (subject instanceof MetalMob metal && this.rodOf(metal.metal()) < 0 && this.copied(this.activeRod()) == null) {
                this.copy(this.activeRod(), metal.metal());
                this.rests[this.activeRod()] = 0;
                Vec3 at = this.getEyePosition().add(this.getLookAngle().scale(0.6));
                level.sendParticles(Glint.glow(metal.metal(), 0.8F), at.x, at.y, at.z, 14, 0.12, 0.1, 0.12, 0.07);
                level.sendParticles(Glint.spark(metal.metal(), 0.9F), at.x, at.y, at.z, 12, 0.1, 0.1, 0.1, 0.16);
            }
        }
        if (ticks >= SHOW) {
            this.subject = null;
            this.rest(10);
        }
    }

    // Signs

    public BlockPos place() {
        return this.entityData.get(PLACE);
    }

    public int sign() {
        return this.entityData.get(SIGN) & 15;
    }

    public Direction face() {
        return Direction.values()[Math.min(this.entityData.get(SIGN) >> 4 & 7, 5)];
    }

    /** How many dots of the sign are there after this many ticks. */
    public int dots(float ticks) {
        return Mth.clamp((int) (ticks / DOT), 0, InvarRune.dots(this.sign()));
    }

    /** Where it has to be to carve there. */
    static Vec3 stand(BlockPos pos, Direction face) {
        Vec3 at = Vec3.atLowerCornerOf(pos).add(InvarRune.middle(face));
        return face == Direction.UP ? at.add(0, HOVER, 0) : at.add(Vec3.atLowerCornerOf(face.getNormal()).scale(STANDOFF)).add(0, -0.55, 0);
    }

    void etch(BlockPos pos, Direction face, int sign) {
        this.entityData.set(PLACE, pos);
        this.entityData.set(SIGN, sign | face.ordinal() << 4);
        this.stand = stand(pos, face);
        // It takes a while to get up there.
        this.patience = PATIENCE + (int) (Math.max(0, this.stand.y - this.getY()) * 12);
        this.moves.start(Move.ETCH);
    }

    private void carve(ServerLevel level, int ticks) {
        int phase = this.moves.phase(), dots = InvarRune.dots(this.sign());
        // Gravity wants its share as well.
        Vec3 way = this.stand.subtract(this.position());
        if (phase < 2) this.setDeltaMovement(Mth.clamp(way.x * 0.25, -0.12, 0.12), Mth.clamp(way.y * 0.2, -0.12, 0.13), Mth.clamp(way.z * 0.25, -0.12, 0.12));
        this.fallDistance = 0;
        Vec3 corner = Vec3.atLowerCornerOf(this.place());
        int dot = phase == 1 ? Mth.clamp((ticks - 1) / DOT, 0, dots - 1) : phase == 0 ? 0 : dots - 1;
        Vec3 mark = corner.add(InvarRune.dot(this.face(), this.sign(), dot, 0)).lerp(corner.add(InvarRune.middle(this.face())), 0.5);
        // Straight down is no direction to turn to, so that is always a bit ahead of it.
        if (this.face() == Direction.UP) mark = mark.add(Vec3.directionFromRotation(0, this.yBodyRot).scale(0.35));
        this.getLookControl().setLookAt(mark);
        switch (phase) {
            case 0 -> {
                if (ticks == 3) this.playSound(Content.INVAR_JOIN.get(), 0.7F, 1);
                if (ticks >= JOIN && way.length() < 0.2) this.moves.nextPhase();
                else if (ticks > this.patience) this.rest(10);
            }
            case 1 -> {
                // As long as it takes.
                if (ticks == 1) this.playSound((dots < 14 ? Content.INVAR_CARVE_SHORT : dots < 19 ? Content.INVAR_CARVE : Content.INVAR_CARVE_LONG).get(), 0.8F, 0.97F + this.random.nextFloat() * 0.06F);
                if (ticks < dots * DOT + 2) return;
                Bond bond = Bond.of(this);
                if (InvarRune.carve(level, this.place(), this.face(), this.sign(), bond == null ? null : bond.owner())) {
                    this.playSound(Content.INVAR_ETCHED.get(), 0.9F, 1);
                    Vec3 at = corner.add(InvarRune.middle(this.face())).add(Vec3.atLowerCornerOf(this.face().getNormal()).scale(0.08));
                    level.sendParticles(Glint.glow(Metal.INVAR, 0.7F), at.x, at.y, at.z, 9, 0.12, 0.12, 0.12, 0.03);
                }
                this.moves.nextPhase();
            }
            default -> {
                if (ticks >= PART) this.rest(10);
            }
        }
    }

    // Fighting

    /** The rod whose turn it is, or -1 if there is none that is of any use here. */
    private int choose(@Nullable LivingEntity target, double distance, boolean sees, boolean now) {
        int best = -1;
        for (int rod = 0; rod < RODS; rod++) {
            Imitation what = Imitation.of(this.copied(rod));
            if (what == null || what.isReaction() || this.isAway(rod) || best >= 0 && this.rests[rod] >= this.rests[best]) continue;
            if (what.isForFriends()) {
                if (!now || this.rests[rod] > 0 || Allies.neediest(this, GoldFlicker.RANGE, target) == null) continue;
            } else if (now && (this.rests[rod] > 0 || !sees || distance > what.far + 0.5 || distance < what.near - 1.5)) continue;
            best = rod;
        }
        return best;
    }

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        this.watch(target);
        double gap = distance - target.getBbWidth() / 2;
        if (this.moves.is(Move.MIMIC)) {
            if (this.imitation() == Imitation.WHIRL && gap > 0.8) this.approach(target, 0.9);
            else this.getNavigation().stop();
            return;
        }
        if (!this.moves.idle()) {
            this.getNavigation().stop();
            return;
        }
        if (this.isReady()) {
            int rod = this.choose(target, gap, sees, true);
            if (rod >= 0) {
                this.mimic(rod);
                return;
            }
        }
        int next = this.choose(target, gap, sees, false);
        if (next >= 0 && this.rests[next] < 30) {
            Imitation what = Imitation.of(this.copied(next));
            Footwork.hold(this, target, gap, sees, what.near, what.far, 1.05, 0.3 * ((this.tickCount / 90 & 1) * 2 - 1));
        } else if (next < 0 && this.isReady() && sees && gap < Flint.RANGE - 0.7) this.moves.start(Move.SPARK);
        else {
            Player owner = Bond.owner(this);
            if (owner != null && this.distanceTo(owner) > FAR) this.approach(owner, 1.1);
            else if (distance < NEAR) Footwork.flee(this, target.position(), 1.2);
            else Footwork.hold(this, target, distance, sees, NEAR, FAR, 0.9, 0);
        }
    }

    /** Whatever it was doing, there is something more important. */
    private boolean canReact() {
        return !this.isDoused() && (this.moves.idle() || this.moves.is(Move.ETCH) || this.moves.is(Move.EXAMINE));
    }

    private int reaction(Imitation what) {
        int rod = this.canReact() ? this.rodOf(what.metal) : -1;
        return rod >= 0 && this.rests[rod] <= 0 ? rod : -1;
    }

    private void mimic(int rod) {
        this.setActiveRod(rod);
        this.moves.start(Move.MIMIC);
    }

    private void mimic(ServerLevel level, int ticks) {
        Imitation what = this.imitation();
        if (what == null) {
            this.moves.end();
            return;
        }
        LivingEntity target = this.getTarget();
        // It answers whoever has struck it, whomever else it fights.
        if (what == Imitation.RIPOSTE && this.striker != null) target = this.striker;
        Vec3 eyes = this.getEyePosition(), wanted = target != null ? Combat.center(target).subtract(eyes).normalize() : this.getLookAngle();
        if (ticks <= Math.max(1, what.act - 3)) this.aim = wanted;
        switch (what) {
            case WHIRL -> {
                if (ticks < what.end - LeadFlicker.WIND_DOWN) LeadFlicker.whirl(this, this.spinner, 1, (LeadFlicker.armRadius(this.spinner.pace()) + 4) * 0.875 / 16 + 0.15);
            }
            case BEAM -> {
                if (ticks == 8) this.playSound(Content.PLATINUM_SLAM.get(), 0.6F, 1.5F);
                if (ticks != what.act) break;
                LivingEntity hit = this.beam.shine(this.aim, what.far + 4);
                this.playSound(Content.PLATINUM_FLASH.get(), 1.2F, 1.3F);
                if (hit != null) hit.hurt(this.damageSources().source(Content.LIGHT, this), 2);
            }
            case MOTE -> {
                if (ticks == 1) this.friend = target == null ? this.owner() : Allies.neediest(this, GoldFlicker.RANGE, target);
                if (this.friend != null) this.watch(this.friend);
                if (ticks == 2) this.playSound(Content.GOLD_GATHER.get(), 0.7F, 1.2F);
                if (ticks != what.act || this.friend == null || !this.friend.isAlive()) break;
                level.addFreshEntity(new Mote(this, this.position().add(0, this.getBbHeight() + 0.75, 0), this.friend, Allies.gift(this.friend, target), 0.5F));
                this.playSound(Content.GOLD_SEND.get(), 0.8F, 1.1F + this.random.nextFloat() * 0.2F);
            }
            case BREATH -> {
                if (ticks == 1) this.playSound(Content.IRON_CHARGE.get(), 0.9F, 0.9F);
                if (ticks < what.act || ticks > what.end - 12) break;
                this.aim = Combat.turn(this.aim, wanted, 0.05);
                IronFlicker.breathe(this, this.aim, ticks - what.act, what.far + 1, IronFlicker.SPREAD, 1, 3);
            }
            case SHOT -> {
                if (ticks == 1) this.playSound(Content.DAWNSTONE_CHARGE.get(), 0.6F, 1.6F);
                if (ticks != what.act) break;
                Vec3 from = eyes.add(this.aim.scale(0.6));
                if (Embers.LOADED) Embers.spark(this, from, this.aim, 2);
                else {
                    level.addFreshEntity(new MoltenGlob(this, from, this.aim.scale(0.8), 0.4F, 2).of(Metal.DAWNSTONE));
                    this.playSound(Content.LEAD_SPIT.get(), 0.7F, 1.7F);
                }
            }
            case SPIKE -> {
                if (ticks == 1) this.playSound(Content.SILVER_FORM.get(), 0.8F, 1.15F);
                if (ticks != what.act) break;
                Vec3 from = this.position().add(0, this.getBbHeight() + 0.45, 0);
                level.addFreshEntity(new SilverSpike(this, from, target != null ? SilverSpike.lead(from, target) : this.getLookAngle(), SilverFlicker.BOSS_DAMAGE).weaken(0.6F));
                this.playSound(Content.SILVER_SHOOT.get(), 0.8F, 1.1F + this.random.nextFloat() * 0.2F);
            }
            case KICK, JAB -> {
                boolean kicks = what == Imitation.KICK;
                double reach = kicks ? what.far + 0.9 : what.far + 1;
                if (ticks == 2 && kicks) this.playSound(Content.COPPER_COCK.get(), 0.5F, 1.6F);
                if (ticks == what.act - 2) this.reach(this.aim, Kick.guess(this, target, reach));
                if (ticks != what.act) break;
                if (kicks) {
                    this.playSound(Content.COPPER_KICK.get(), 0.6F, 1.4F);
                    this.reach(this.aim, Kick.strike(level, this, this.aim, reach, 0.6, 1.3F));
                } else {
                    this.playSound(Content.ALUMINUM_JAB.get(), 0.8F, 1.1F);
                    if (this.rayFrom(this.aim, reach) instanceof LivingEntity victim && victim.hurt(this.damageSources().mobAttack(this), 1)) this.jolt();
                    if (this.onGround()) this.setDeltaMovement(-this.aim.x * 0.55, 0.3, -this.aim.z * 0.55);
                }
            }
            case THROW -> {
                if (ticks != what.act) break;
                Vec3 from = eyes.add(0, 0.25, 0);
                double far = target != null ? target.position().subtract(this.position()).horizontalDistance() : 6;
                Vec3 to = target != null ? Combat.center(target) : from.add(this.aim.scale(6));
                double time = Mth.clamp(far / 0.75, 4, 14);
                Vec3 movement = to.subtract(from).scale(1 / time).add(0, TinRod.GRAVITY * time / 2, 0);
                TinRod rod = new TinRod(this, this.activeRod(), from, movement, 2, 20);
                this.thrown = rod.getUUID();
                this.thrownFor = 0;
                this.setAway(this.activeRod());
                level.addFreshEntity(rod);
                this.playSound(Content.TIN_THROW.get(), 0.8F, 1.1F);
            }
            case BOLT -> {
                if (ticks == 1) this.playSound(Content.ELECTRUM_CHARGE.get(), 0.6F, 1.3F);
                if (ticks != what.act) break;
                HitResult hit = Combat.ray(this, eyes, this.aim, what.far + 1.5);
                Arc.strike(level, eyes.add(this.aim.scale(0.75)), hit.getLocation(), 1, 3, 4);
                this.playSound(Content.ELECTRUM_ZAP.get(), 0.9F, 1.2F);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, hit.getLocation().x, hit.getLocation().y, hit.getLocation().z, 7, 0.05, 0.05, 0.05, 0.25);
                if (hit instanceof EntityHitResult entity) entity.getEntity().hurt(this.damageSources().source(Content.SHOCK, this), 2);
            }
            case STRIKE -> {
                if (ticks == 2) this.playSound(Content.NICKEL_WIND.get(), 0.6F, 1.3F);
                if (ticks == what.act - 2) this.reach(this.aim, Kick.guess(this, target, what.far + 1));
                if (ticks == what.act - 1) this.playSound(Content.NICKEL_STRIKE.get(), 0.7F, 1.2F);
                if (ticks == what.act && this.rayFrom(this.aim, what.far + 1) instanceof LivingEntity victim && victim.hurt(this.damageSources().mobAttack(this), 2)) this.playSound(Content.NICKEL_HIT.get(), 0.8F, 1.2F);
                if (ticks == what.act + 5) this.playSound(Content.NICKEL_RETRACT.get(), 0.6F, 1.3F);
            }
            case WHISTLE -> {
                if (ticks != what.act || target == null) break;
                this.playSound(Content.BRASS_WHISTLE.get(), 1, 1.3F);
                this.harmony.send(level, eyes.add(this.aim.scale(0.6)).add(0, 0.35, 0), target, 0.9, to -> {
                    // Monsters fight as well as ever when they are blind.
                    if (to instanceof Player) to.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60), this);
                    else to.addEffect(new MobEffectInstance(MobEffects.WITHER, 80), this);
                });
            }
            case WALL -> {
                if (ticks != what.act) break;
                Direction side = Direction.getNearest(this.aim.x, 0, this.aim.z);
                if (side.getAxis().isVertical()) side = this.getDirection();
                Vec3 out = Vec3.atLowerCornerOf(side.getNormal()), across = new Vec3(-out.z, 0, out.x).scale(1.25), at = this.position().add(out.scale(1.4));
                AABB sheet = new AABB(at.subtract(across), at.add(across).add(out.scale(1 / 8.0))).expandTowards(0, 2.25, 0);
                ForceField.wall(level, this, sheet, side, 5).last(60);
            }
            case RIPOSTE -> {
                if (target != null) this.watch(target);
                if (ticks == what.act - 2) this.reach(this.aim, Kick.guess(this, target, what.far));
                if (ticks != what.act) break;
                this.playSound(Content.MITHRIL_STAB.get(), 0.7F, 1.15F);
                if (this.rayFrom(this.aim, what.far) instanceof LivingEntity victim && victim.hurt(this.damageSources().mobAttack(this), 2)) this.jolt();
            }
            case CHIRP -> {
                if (ticks == what.act) UraniumFlicker.chirp(level, this, this.position().add(0, this.getBbHeight() * 0.35, 0));
            }
            case BAT, PARRY -> {
            }
        }
        if (ticks < what.end) return;
        this.rests[this.activeRod()] = this.isBathing() ? what.rest * 2 / 5 : what.rest;
        this.rest(14 + this.random.nextInt(12));
    }

    /** Tells clients how far the rod goes. */
    private void reach(Vec3 aim, double far) {
        this.entityData.set(WAY, Combat.center(this).add(aim.scale(far)).subtract(this.position()).toVector3f());
    }

    /** Whom the rod hits if it goes there. */
    @Nullable
    private Entity rayFrom(Vec3 aim, double far) {
        Vec3 from = Combat.center(this);
        HitResult hit = Combat.ray(this, from, aim, far);
        this.reach(aim, Math.max(hit.getLocation().distanceTo(from), 0.8));
        return hit instanceof EntityHitResult entity ? entity.getEntity() : null;
    }

    @Nullable
    private Player owner() {
        return Bond.owner(this);
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        switch (move) {
            case ETCH -> this.carve(level, ticks);
            case EXAMINE -> this.look(level, ticks);
            case MIMIC -> this.mimic(level, ticks);
            case SPARK -> {
                if (ticks == Flint.STRIKE) Flint.strike(this, 1, 3);
                if (ticks >= Flint.END) this.rest(30);
            }
            default -> {
            }
        }
    }

    // What others do to it

    @Override
    public boolean hurt(DamageSource source, float amount) {
        int rod = this.level().isClientSide || amount <= 0 || !this.isAlive() || this.isInvulnerableTo(source) ? -1 : this.parrying(source);
        if (rod >= 0 && this.level() instanceof ServerLevel level) {
            Metal metal = this.copied(rod);
            boolean answers = metal == Metal.MITHRIL;
            Vec3 at = this.getEyePosition().add(Vec3.directionFromRotation(0, this.getYHeadRot()).scale(0.55));
            this.striker = source.getEntity() instanceof LivingEntity attacker && !Combat.spares(this, attacker) && this.canAttack(attacker) ? attacker : null;
            this.mimic(rod);
            if (answers) this.playSound(Content.MITHRIL_PARRY.get(), 1, 1.12F);
            else this.playSound(Content.BRONZE_CLANG.get(), 1.1F, 1.2F);
            level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 9, 0.1, 0.1, 0.1, 0.35);
            level.sendParticles(Glint.glow(metal, 1), at.x, at.y, at.z, 4, 0.1, 0.1, 0.1, 0.06);
            this.jolt();
            if (this.striker != null && this.getTarget() == null) this.setTarget(this.striker);
            return false;
        }
        return super.hurt(source, amount);
    }

    /** The rod with which it can beat this aside, or -1. */
    private int parrying(DamageSource source) {
        Vec3 from = source.getSourcePosition();
        if (from == null || source.getEntity() == null || source.is(DamageTypeTags.BYPASSES_SHIELD)) return -1;
        Vec3 way = from.subtract(this.position()).multiply(1, 0, 1);
        // Only what it sees coming.
        if (way.lengthSqr() > 0.01 && Vec3.directionFromRotation(0, this.getYHeadRot()).dot(way.normalize()) <= 0.2) return -1;
        int rod = this.reaction(Imitation.PARRY);
        if (rod >= 0) return rod;
        return MithrilGuard.covers(source) && !MithrilGuard.isBrokenBy(source) ? this.reaction(Imitation.RIPOSTE) : -1;
    }

    private void watchSky(ServerLevel level) {
        int rod = this.reaction(Imitation.BAT);
        if (rod < 0) return;
        for (Projectile shot : level.getEntitiesOfClass(Projectile.class, this.getBoundingBox().inflate(6), other -> Combat.isThreat(this, other) && Combat.flies(other))) {
            Vec3 movement = shot.getDeltaMovement();
            if (Combat.arrival(shot, movement, this) > 1) continue;
            this.aim = movement.normalize().scale(-1);
            this.mimic(rod);
            this.reach(this.aim, 1);
            ZincBlaze.deflect(this, shot, this);
            return;
        }
    }

    // The rod that it throws

    @Override
    public boolean rejoin(TinRod rod) {
        if (!rod.getUUID().equals(this.thrown)) return false;
        this.lose(rod);
        this.playSound(Content.TIN_REJOIN.get(), 0.6F, 1.3F);
        return true;
    }

    @Override
    public void lose(TinRod rod) {
        if (!rod.getUUID().equals(this.thrown)) return;
        this.thrown = null;
        this.setAway(-1);
    }

    @Override
    public void arrive(int rod, Vec3 at, Quaternionf turn) {
        this.arrival = new Rods.Arrival(at, turn, this.tickCount);
    }

    @Nullable
    public Rods.Arrival arrival() {
        if (this.arrival != null && this.tickCount - this.arrival.since() > Rods.ARRIVAL) this.arrival = null;
        return this.arrival;
    }

    // Every tick

    @Override
    protected void serverTick(ServerLevel level) {
        super.serverTick(level);
        if (this.isRemoved()) return;
        for (int rod = 0; rod < RODS; rod++) if (!this.isAway(rod)) this.rests[rod]--;
        if (this.thrown != null && ++this.thrownFor > TinRod.LIFE / 2) {
            this.thrown = null;
            this.setAway(-1);
        }
        this.harmony.tick();
        this.watchSky(level);
        if (this.tickCount % 20 != 0 || this.getTarget() != null || !this.isReady() || !(this.owner() instanceof Player owner)) return;
        // What the golden ones do for their owner.
        int gift = this.rodOf(Metal.GOLD);
        if (gift >= 0 && this.rests[gift] <= 0 && owner.getHealth() < owner.getMaxHealth() * 0.6F && this.distanceTo(owner) < GoldFlicker.RANGE && this.hasLineOfSight(owner)) this.mimic(gift);
    }

    public Spinner spinner() {
        return this.spinner;
    }

    @Override
    public void tick() {
        Imitation what = this.moves.is(Move.MIMIC) ? this.imitation() : null;
        this.spinner.tick(what == Imitation.WHIRL && this.moves.ticks() < what.end - LeadFlicker.WIND_DOWN);
        super.tick();
        this.beam.tick(this.beamPower(0) > 0);
        if (this.level().isClientSide && this.beamPower(0) > 0.5F) PlatinumFlicker.sparkle(this, this.beam.end(1), 2);
    }

    @Override
    protected void show() {
        Flint.spray(this);
        int ticks = this.moves.ticks();
        Imitation what = this.moves.is(Move.MIMIC) ? this.imitation() : null;
        if (what == Imitation.BREATH && ticks >= what.act && ticks <= what.end - 12) IronFlicker.blow(this, what.far + 1, IronFlicker.SPREAD, 14);
        if (!this.moves.is(Move.ETCH) || this.moves.phase() != 1) return;
        Direction face = this.face();
        int dot = this.dots(ticks);
        if (dot >= InvarRune.dots(this.sign())) return;
        Vec3 at = Vec3.atLowerCornerOf(this.place()).add(InvarRune.dot(face, this.sign(), dot, 0.03)), out = Vec3.atLowerCornerOf(face.getNormal()).scale(0.1);
        for (int i = 0; i < 2; i++) this.level().addParticle(Glint.spark(Metal.INVAR, 0.6F), at.x, at.y, at.z, out.x + this.random.nextGaussian() * 0.05, out.y + this.random.nextGaussian() * 0.05 + 0.04, out.z + this.random.nextGaussian() * 0.05);
        if (this.random.nextInt(3) == 0) this.level().addParticle(ParticleTypes.SMOKE, at.x, at.y, at.z, out.x * 0.2, 0.02, out.z * 0.2);
    }

    /** Where the rod goes that it uses, seen from its feet. */
    public Vec3 way() {
        return new Vec3(this.entityData.get(WAY));
    }

    @Override
    public float beamPower(float partialTick) {
        Imitation what = this.moves.is(Move.MIMIC) ? this.imitation() : null;
        float since = this.moves.ticks(partialTick) - Imitation.BEAM.act;
        if (what != Imitation.BEAM || since < 0 || since > 9) return 0;
        float left = 1 - since / 9;
        return Math.min((since + 0.5F) * 1.5F, 1) * left * (2 - left);
    }

    @Override
    public Vec3 beamEnd(float partialTick) {
        return this.beam.end(partialTick);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        AABB box = super.getBoundingBoxForCulling();
        return this.moves.is(Move.MIMIC) ? box.expandTowards(this.way()).inflate(0.5) : this.moves.is(Move.ETCH) ? box.minmax(new AABB(this.place())) : box;
    }

    /** It stops halfway if there is somebody to fight, but does not leave things in the air. */
    @Override
    public void standDown() {
        if (!this.moves.is(Move.MIMIC)) this.moves.end();
    }

    @Override
    protected float spinSpeed() {
        return super.spinSpeed() * (this.moves.is(Move.EXAMINE) ? 0.5F : this.moves.is(Move.ETCH) ? 0.35F : 1);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        ListTag copies = new ListTag();
        for (int rod = 0; rod < RODS; rod++) copies.add(StringTag.valueOf(this.copied(rod) instanceof Metal metal ? metal.getSerializedName() : ""));
        tag.put("Copies", copies);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        ListTag copies = tag.getList("Copies", Tag.TAG_STRING);
        this.entityData.set(COPIES, 0L);
        for (int rod = 0; rod < Math.min(RODS, copies.size()); rod++) {
            for (Metal metal : Metal.values()) if (metal.getSerializedName().equals(copies.getString(rod)) && Imitation.of(metal) != null && this.rodOf(metal) < 0) this.copy(rod, metal);
        }
    }
}
