package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A rod that an electrum blaze has shot into a block. Lightning runs from it to the others, until it tears itself out, goes right through
 * whomever its blaze is after, and swoops back. One of them just sticks somewhere out of the way: that is where its blaze flees to, unless
 * somebody finds and breaks it before that.
 */
public class ElectrumRod extends Entity {
    public enum State {
        FLYING, LODGED, SHAKING, STRIKING, RETURNING
    }

    private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(ElectrumRod.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> HIDDEN = SynchedEntityData.defineId(ElectrumRod.class, EntityDataSerializers.BOOLEAN);
    /** Not a rod at all, but a spike of silver. It takes a part of the health that somebody has at best, and does not come back. */
    private static final EntityDataAccessor<Boolean> SILVER = SynchedEntityData.defineId(ElectrumRod.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> MASTER = SynchedEntityData.defineId(ElectrumRod.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> SLOT = SynchedEntityData.defineId(ElectrumRod.class, EntityDataSerializers.BYTE);
    /** Which way it went into the block. */
    private static final EntityDataAccessor<Vector3f> HEADING = SynchedEntityData.defineId(ElectrumRod.class, EntityDataSerializers.VECTOR3);
    /** The rods it is tied to, of which each knows only those that were there before it. */
    private static final List<EntityDataAccessor<Integer>> TIES = List.of(SynchedEntityData.defineId(ElectrumRod.class, EntityDataSerializers.INT),
            SynchedEntityData.defineId(ElectrumRod.class, EntityDataSerializers.INT), SynchedEntityData.defineId(ElectrumRod.class, EntityDataSerializers.INT));

    /** Blocks per tick. */
    private static final double SHOT = 1.7, SNEAK = 1.2, STRIKE = 1.4, RETURN = 1.15;
    private static final float DAMAGE = 4, GRAZE = 2, SHOCK = 2;
    /** What a spike takes with one point of the above. Bosses get off lightly. */
    private static final float SHARE = 0.025F, BOSS_SHARE = 1;
    /** How far out of the block its middle is, and how far behind its target it turns back. */
    private static final double DEPTH = 0.13, BEYOND = 3;
    private static final float HEALTH = 6;
    private static final int FORGET = 400, LATE = 120;
    private static final byte STRUCK = 60;

    @Nullable
    private UUID master;
    private Vec3 goal = Vec3.ZERO, direction = Vec3.ZERO;
    private double left;
    private float health = HEALTH;
    private int stage, alone;
    private final Set<Entity> struck = new HashSet<>();
    // Clients
    private Vec3 pointing = new Vec3(0, 1, 0), pointingO = this.pointing;
    private Vec3 sent;
    private boolean fresh = true;
    private int stateSince, hitAt = -100;

    public ElectrumRod(EntityType<? extends ElectrumRod> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    /** @param to a point on the surface of a block */
    ElectrumRod(ElectrumBlaze master, int slot, Vec3 from, Vec3 to, boolean hidden) {
        this(Content.ELECTRUM_ROD.get(), master.level());
        this.master = master.getUUID();
        this.entityData.set(MASTER, master.getId());
        this.entityData.set(SLOT, (byte) slot);
        this.entityData.set(HIDDEN, hidden);
        Bond bond = Bond.of(master);
        if (bond != null) this.setData(Content.BOND, bond);
        this.direction = to.subtract(from).normalize();
        this.goal = to.subtract(this.direction.scale(DEPTH));
        this.entityData.set(HEADING, this.direction.toVector3f());
        this.center(from);
        this.setOldPosAndRot();
        this.setDeltaMovement(this.direction.scale(hidden ? SNEAK : SHOT));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(STATE, (byte) 0);
        builder.define(HIDDEN, false);
        builder.define(SILVER, false);
        builder.define(MASTER, -1);
        builder.define(SLOT, (byte) 0);
        builder.define(HEADING, new Vector3f(0, -1, 0));
        for (EntityDataAccessor<Integer> tie : TIES) builder.define(tie, -1);
    }

    private Vec3 center() {
        return this.position().add(0, this.getBbHeight() / 2, 0);
    }

    private void center(Vec3 at) {
        this.setPos(at.x, at.y - this.getBbHeight() / 2, at.z);
    }

    public State state() {
        return State.values()[this.entityData.get(STATE)];
    }

    private void setState(State state) {
        this.entityData.set(STATE, (byte) state.ordinal());
        this.stage = 0;
    }

    boolean isLodged() {
        return this.state() == State.LODGED;
    }

    /** Whether it is the one that its blaze flees to. */
    public boolean isHidden() {
        return this.entityData.get(HIDDEN);
    }

    public boolean isSilver() {
        return this.entityData.get(SILVER);
    }

    void turnSilver() {
        this.entityData.set(SILVER, true);
    }

    /** What it is made of. */
    public Metal metal() {
        return this.isSilver() ? Metal.SILVER : Metal.ELECTRUM;
    }

    public int slot() {
        return this.entityData.get(SLOT);
    }

    /** The one it belongs to. On clients this only works while that is around. */
    @Nullable
    public ElectrumBlaze master() {
        Entity entity = this.level() instanceof ServerLevel level ? this.master == null ? null : level.getEntity(this.master) : this.level().getEntity(this.entityData.get(MASTER));
        return entity instanceof ElectrumBlaze blaze && blaze.isAlive() ? blaze : null;
    }

    // Tied together

    void tie(ElectrumRod other) {
        for (EntityDataAccessor<Integer> tie : TIES) {
            if (this.entityData.get(tie) >= 0) continue;
            this.entityData.set(tie, other.getId());
            return;
        }
    }

    void untie(@Nullable ElectrumRod other) {
        for (EntityDataAccessor<Integer> tie : TIES) if (other == null || this.entityData.get(tie) == other.getId()) this.entityData.set(tie, -1);
    }

    /** Those at the other ends of its lightning. */
    public List<ElectrumRod> tied() {
        List<ElectrumRod> tied = new ArrayList<>();
        for (EntityDataAccessor<Integer> tie : TIES) {
            int id = this.entityData.get(tie);
            if (id >= 0 && this.level().getEntity(id) instanceof ElectrumRod other && !other.isRemoved()) tied.add(other);
        }
        return tied;
    }

    /** Where the end is that sticks out. */
    private Vec3 end() {
        return this.center().subtract(new Vec3(this.entityData.get(HEADING)).scale(0.25));
    }

    /** Whoever runs into its lightning. */
    private void shock(ServerLevel level, @Nullable ElectrumBlaze master) {
        for (ElectrumRod other : this.tied()) {
            Vec3 from = this.end(), to = other.end();
            for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(0.2))) {
                if (Combat.spares(master != null ? master : this, entity) || entity.getBoundingBox().inflate(0.12).clip(from, to).isEmpty()) continue;
                if (!entity.hurt(this.damageSources().source(Content.SHOCK, this, master), SHOCK * (master == null ? 1 : master.surge().boost()))) continue;
                level.sendParticles(Glint.glow(Metal.ELECTRUM, 0.9F), entity.getX(), entity.getY(0.6), entity.getZ(), 8, 0.2, 0.3, 0.2, 0.12);
                entity.playSound(Content.ELECTRUM_HIT.get(), 0.8F, 1.5F);
            }
        }
    }

    /** Whether there still is something around its tip. */
    private boolean isHeld(ServerLevel level) {
        Vec3 tip = this.center().add(new Vec3(this.entityData.get(HEADING)).scale(DEPTH));
        return level.getBlockCollisions(this, AABB.ofSize(tip, 0.3, 0.3, 0.3)).iterator().hasNext();
    }

    // What its blaze tells it

    void shake() {
        if (this.isLodged()) this.setState(State.SHAKING);
    }

    /** Tears itself out and goes for this point, and on. */
    void strike(ServerLevel level, Vec3 to) {
        if (this.state() != State.LODGED && this.state() != State.SHAKING) return;
        Vec3 way = to.subtract(this.center());
        this.untie(null);
        this.splinter(level, 10);
        this.direction = way.normalize();
        this.left = way.length() + BEYOND;
        this.struck.clear();
        this.setDeltaMovement(this.direction.scale(STRIKE));
        this.setState(State.STRIKING);
    }

    void comeHome() {
        if (this.state() == State.RETURNING) return;
        this.untie(null);
        if (this.isSilver()) {
            if (this.isRemoved()) return;
            this.playSound(Content.SILVER_HIT.get(), 0.9F, 0.9F + this.random.nextFloat() * 0.3F);
            this.crumble();
            return;
        }
        this.setState(State.RETURNING);
    }

    /** There is nothing left of it. */
    void crumble() {
        if (this.isRemoved()) return;
        if (this.level() instanceof ServerLevel level) {
            Vec3 at = this.center();
            level.sendParticles(this.isSilver() ? Glint.glow(Metal.SILVER, 0.7F) : Glint.flame(Metal.ELECTRUM, 0.8F), at.x, at.y, at.z, this.isSilver() ? 14 : 9, 0.12, 0.12, 0.12, this.isSilver() ? 0.14 : 0.06);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 8, 0.1, 0.1, 0.1, 0.2);
        }
        this.discard();
    }

    /** Bits of the block it sticks in. */
    private void splinter(ServerLevel level, int count) {
        Vec3 at = this.center(), into = new Vec3(this.entityData.get(HEADING));
        BlockState state = level.getBlockState(this.support());
        if (!state.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), at.x, at.y, at.z, count, 0.08, 0.08, 0.08, 0.1);
        Vec3 out = at.subtract(into.scale(0.2));
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, out.x, out.y, out.z, count / 2, 0.08, 0.08, 0.08, 0.15);
    }

    private BlockPos support() {
        return BlockPos.containing(this.center().add(new Vec3(this.entityData.get(HEADING)).scale(DEPTH + 0.15)));
    }

    // What it does

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            this.follow();
            return;
        }
        this.stage++;
        ElectrumBlaze master = this.master();
        this.alone = master == null ? this.alone + 1 : 0;
        // Its blaze may just not be loaded yet.
        if (this.alone > (this.isHidden() ? FORGET : 5) || master != null && !master.owns(this)) {
            this.crumble();
            return;
        }
        if (master != null && this.entityData.get(MASTER) != master.getId()) this.entityData.set(MASTER, master.getId());
        switch (this.state()) {
            case FLYING -> this.fly(level, master);
            case LODGED, SHAKING -> {
                if (!this.isHidden()) this.shock(level, master);
                else if (this.stage % 10 == 0 && !this.isHeld(level)) this.breakDown(level, master);
            }
            case STRIKING -> this.pierce(level, master);
            case RETURNING -> this.swoop(master);
        }
    }

    private void fly(ServerLevel level, @Nullable ElectrumBlaze master) {
        Vec3 way = this.goal.subtract(this.center());
        double pace = this.isHidden() ? SNEAK : SHOT, distance = way.length();
        if (!this.isHidden()) this.pass(level, master, way.scale(Math.min(1, pace / Math.max(distance, 0.01))), GRAZE);
        if (distance > pace) {
            this.setPos(this.position().add(way.scale(pace / distance)));
            return;
        }
        this.center(this.goal);
        this.setDeltaMovement(Vec3.ZERO);
        this.setState(State.LODGED);
        this.splinter(level, this.isHidden() ? 3 : 14);
        this.playSound(Content.ELECTRUM_LODGE.get(), this.isHidden() ? 0.15F : 1.1F, 0.9F + this.random.nextFloat() * 0.2F);
        if (master != null) master.lodged(this);
    }

    private void pierce(ServerLevel level, @Nullable ElectrumBlaze master) {
        Vec3 from = this.center(), step = this.direction.scale(Math.min(STRIKE, Math.max(this.left, 0.1)));
        // It has to get out of its own block first.
        HitResult wall = this.stage < 2 ? null : SubLevels.clip(level, new ClipContext(from, from.add(step.scale(1.3)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        boolean blocked = wall != null && wall.getType() != HitResult.Type.MISS;
        if (blocked) step = step.scale(Mth.clamp((wall.getLocation().distanceTo(from) - 0.3) / step.length(), 0, 1));
        this.pass(level, master, step, DAMAGE);
        this.setPos(this.position().add(step));
        this.left -= step.length();
        if (!blocked && this.left > 0.1) return;
        if (blocked) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY(0.5), this.getZ(), 6, 0.05, 0.05, 0.05, 0.2);
            this.playSound(Content.ELECTRUM_LODGE.get(), 0.5F, 1.6F);
        }
        this.setDeltaMovement(this.direction.scale(blocked ? -0.35 : STRIKE * 0.9));
        this.comeHome();
    }

    /** Goes through everyone on this bit of its way. */
    private void pass(ServerLevel level, @Nullable ElectrumBlaze master, Vec3 step, float strength) {
        Vec3 from = this.center(), to = from.add(step);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(0.5))) {
            if (Combat.spares(master != null ? master : this, entity)) continue;
            AABB box = entity.getBoundingBox().inflate(0.3);
            if (!box.contains(from) && box.clip(from, to).isEmpty() || !this.struck.add(entity)) continue;
            float damage = strength;
            if (this.isSilver()) {
                // One after the other goes through them, and each of them counts.
                entity.invulnerableTime = 0;
                damage *= entity.getType().is(Tags.EntityTypes.BOSSES) ? BOSS_SHARE : entity.getMaxHealth() * SHARE;
            }
            if (!entity.hurt(this.damageSources().source(this.isSilver() ? Content.SILVER : Content.SKEWER, this, master), damage)) continue;
            level.sendParticles(Glint.glow(this.metal(), 1.1F), entity.getX(), entity.getY(0.6), entity.getZ(), 7, 0.15, 0.25, 0.15, 0.14);
            this.playSound(Content.ELECTRUM_HIT.get(), 1.1F, 0.9F + this.random.nextFloat() * 0.3F);
        }
    }

    /** Back in a wide curve, through whatever is in the way. */
    private void swoop(@Nullable ElectrumBlaze master) {
        if (master == null) return;
        Vec3 way = Combat.center(master).subtract(this.center()), movement = this.getDeltaMovement();
        double distance = way.length(), pace = Math.min(0.45 + this.stage * 0.07, RETURN);
        if (this.stage > 2 && distance < 1.3 || this.stage > LATE) {
            master.rejoin(this);
            this.discard();
            return;
        }
        Vec3 wish = way.scale(Math.min(pace, distance) / Math.max(distance, 0.01)).add(0, 0.5 * Math.max(0, 1 - this.stage / 9.0), 0);
        this.setDeltaMovement(movement.lerp(wish, this.stage < 7 ? 0.17 : 0.34));
        this.setPos(this.position().add(this.getDeltaMovement()));
    }

    // Getting broken

    @Override
    public boolean isPickable() {
        return this.isHidden() && this.isLodged() && !this.isRemoved();
    }

    @Override
    public boolean isAttackable() {
        return this.isPickable();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!(this.level() instanceof ServerLevel level) || !this.isPickable() || this.isInvulnerableTo(source) || amount <= 0) return false;
        if (source.is(DamageTypeTags.IS_FIRE) || source.is(Content.SHOCK) || source.getEntity() != null && Bond.befriends(this, source.getEntity())) return false;
        this.health -= amount;
        level.broadcastEntityEvent(this, STRUCK);
        if (this.health <= 0) this.breakDown(level, this.master());
        else this.playSound(Content.ELECTRUM_LODGE.get(), 0.8F, 1.5F);
        return true;
    }

    private void breakDown(ServerLevel level, @Nullable ElectrumBlaze master) {
        this.splinter(level, 12);
        this.playSound(Content.ELECTRUM_BREAK.get(), 1.2F, 1);
        if (master != null) master.lose(this);
        this.crumble();
    }

    // Clients

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
        super.onSyncedDataUpdated(data);
        if (STATE.equals(data)) this.stateSince = this.tickCount;
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        this.sent = new Vec3(x, y, z);
    }

    /** The server tells where it is, once per tick. */
    private void follow() {
        if (this.sent != null) this.setPos(this.sent);
        State state = this.state();
        Vec3 moved = this.position().subtract(this.xo, this.yo, this.zo);
        boolean stuck = state == State.LODGED || state == State.SHAKING;
        Vec3 wanted = stuck || moved.lengthSqr() < 0.01 ? new Vec3(this.entityData.get(HEADING)) : moved.normalize();
        this.pointingO = this.pointing;
        // It has no front, so it never turns around to go back.
        if (!this.fresh && !this.isSilver() && this.pointing.dot(wanted) < 0) wanted = wanted.scale(-1);
        Vec3 turned = this.pointing.lerp(wanted, state == State.RETURNING ? 0.4 : 0.8);
        this.pointing = this.fresh || turned.lengthSqr() < 0.01 ? wanted : turned.normalize();
        if (this.fresh) this.pointingO = this.pointing;
        this.fresh = false;
        if (this.isHidden() && state != State.RETURNING) return;
        if (stuck) {
            if (this.random.nextInt(state == State.SHAKING ? 2 : 7) == 0) {
                Vec3 end = this.end();
                this.level().addParticle(ParticleTypes.ELECTRIC_SPARK, end.x, end.y, end.z, this.random.nextGaussian() * 0.12, this.random.nextGaussian() * 0.12, this.random.nextGaussian() * 0.12);
            }
            if (!this.tied().isEmpty() && this.random.nextInt(9) == 0 && !this.isSilent()) {
                this.level().playLocalSound(this.getX(), this.getY(), this.getZ(), Content.ELECTRUM_CRACKLE.get(), this.getSoundSource(), 0.5F, 0.8F + this.random.nextFloat() * 0.6F, false);
            }
            return;
        }
        for (int i = 0; i < 4; i++) {
            Vec3 at = this.center().subtract(moved.scale(this.random.nextDouble()));
            this.level().addParticle(Glint.flame(this.metal(), 0.5F), at.x, at.y, at.z, 0, 0.005, 0);
        }
    }

    @Override
    public void handleEntityEvent(byte event) {
        if (event == STRUCK) this.hitAt = this.tickCount;
        else super.handleEntityEvent(event);
    }

    /** Ticks since it began to do what it is doing. */
    public float stateTicks(float partialTick) {
        return this.tickCount - this.stateSince + partialTick;
    }

    /** From 1 just after somebody has hit it, down to 0. */
    public float jolt(float partialTick) {
        return Mth.clamp(1 - (this.tickCount - this.hitAt + partialTick) / 8, 0, 1);
    }

    /** Which way it points. */
    public Vec3 pointing(float partialTick) {
        return this.pointingO.lerp(this.pointing, partialTick).normalize();
    }

    /** Turns a rod as it is in the model, where its hot end is at the top, into the world. */
    public static Quaternionf turn(Vec3 pointing) {
        return new Quaternionf().rotationTo(new Vector3f(0, -1, 0), pointing.toVector3f());
    }

    /** Where its middle is, seen from its feet. */
    public Vec3 middle() {
        return new Vec3(0, this.getBbHeight() / 2, 0);
    }

    /** It goes over into its circle without a jump. */
    @Override
    public void onClientRemoval() {
        super.onClientRemoval();
        ElectrumBlaze master = this.master();
        if (this.state() == State.RETURNING && master != null && master.distanceToSqr(this) < 16) {
            master.arrive(this.slot(), this.center(), turn(this.pointing));
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 80 * 80;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        AABB box = super.getBoundingBoxForCulling().inflate(0.5);
        for (ElectrumRod other : this.tied()) box = box.minmax(other.getBoundingBox());
        return box;
    }

    // Saving

    /** Only the hidden one is still of use after a break. */
    @Override
    public boolean shouldBeSaved() {
        return super.shouldBeSaved() && this.isHidden() && this.isLodged();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (this.master != null) tag.putUUID("Master", this.master);
        tag.putByte("Slot", (byte) this.slot());
        tag.putFloat("Health", this.health);
        Vector3f into = this.entityData.get(HEADING);
        tag.putFloat("HeadingX", into.x);
        tag.putFloat("HeadingY", into.y);
        tag.putFloat("HeadingZ", into.z);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Master")) this.master = tag.getUUID("Master");
        this.entityData.set(SLOT, tag.getByte("Slot"));
        this.entityData.set(HIDDEN, true);
        this.health = tag.contains("Health") ? tag.getFloat("Health") : HEALTH;
        if (tag.contains("HeadingY")) this.entityData.set(HEADING, new Vector3f(tag.getFloat("HeadingX"), tag.getFloat("HeadingY"), tag.getFloat("HeadingZ")));
        this.setState(State.LODGED);
    }
}
