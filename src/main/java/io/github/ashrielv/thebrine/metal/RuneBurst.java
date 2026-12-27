package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** A sign that somebody has touched. It comes off the block, glows brighter and brighter, and bursts, which does them no good. If there is the power of another metal in it, that decides what happens then, see {@link RunePower}. */
public class RuneBurst extends Entity {
    /** Which one it is, and the face. */
    private static final EntityDataAccessor<Integer> SIGN = SynchedEntityData.defineId(RuneBurst.class, EntityDataSerializers.INT);
    /** Whose power is in it, or -1 if it is a plain one, and where something comes out of the ground, seen from here. */
    private static final EntityDataAccessor<Integer> METAL = SynchedEntityData.defineId(RuneBurst.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Vector3f> SPOT = SynchedEntityData.defineId(RuneBurst.class, EntityDataSerializers.VECTOR3);
    /** Ticks until it bursts. */
    public static final int BURST = 15;
    /** How long somebody has to put up with what they get. */
    static final int LASTS = 160;
    /** For how many ticks one can see a spike of silver, and how high a pillar of platinum light is, in blocks. */
    public static final int SPIKE = 24, PILLAR = 9;

    @Nullable
    private LivingEntity victim;
    @Nullable
    private RunePower power;

    public RuneBurst(EntityType<? extends RuneBurst> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    RuneBurst(ServerLevel level, BlockPos pos, Direction face, int sign, @Nullable Metal metal, LivingEntity victim, @Nullable UUID owner) {
        this(Content.RUNE_BURST.get(), level);
        this.victim = victim;
        this.entityData.set(SIGN, sign | face.ordinal() << 4);
        this.entityData.set(METAL, metal == null ? -1 : metal.ordinal());
        this.setPos(Vec3.atLowerCornerOf(pos).add(InvarRune.middle(face)));
        // Whoever fights with somebody has to know whose side this is on.
        if (owner != null) this.setData(Content.BOND, new Bond(owner, Bond.Order.STAY, pos, 0, Optional.empty()));
    }

    static boolean isPending(ServerLevel level, LivingEntity victim) {
        return !level.getEntitiesOfClass(RuneBurst.class, victim.getBoundingBox().inflate(4), burst -> burst.victim == victim && burst.tickCount < BURST - 5).isEmpty();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(SIGN, 0);
        builder.define(METAL, -1);
        builder.define(SPOT, new Vector3f());
    }

    public int sign() {
        return this.entityData.get(SIGN) & 15;
    }

    /** Whose power is in it, or null. */
    @Nullable
    public Metal metal() {
        int metal = this.entityData.get(METAL);
        return metal < 0 ? null : Metal.values()[metal];
    }

    /** The metal whose colors it has. */
    public Metal color() {
        Metal metal = this.metal();
        return metal == null ? Metal.INVAR : metal;
    }

    /** Where something comes out of the ground, seen from here. */
    public Vec3 spot() {
        return new Vec3(this.entityData.get(SPOT));
    }

    void show(Vec3 spot) {
        this.entityData.set(SPOT, spot.subtract(this.position()).toVector3f());
    }

    /** Whether it would do something to this one. */
    boolean isEnemy(LivingEntity other) {
        Bond bond = Bond.of(this);
        return InvarRune.isEnemy(this, bond == null ? null : bond.owner(), other);
    }

    public Direction face() {
        return Direction.values()[this.entityData.get(SIGN) >> 4 & 7];
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            if (this.tickCount < BURST) for (int i = 0; i < 2; i++) this.level().addParticle(Glint.glow(this.color(), 0.35F), this.getX() + this.random.nextGaussian() * 0.12, this.getY() + this.random.nextGaussian() * 0.12,
                    this.getZ() + this.random.nextGaussian() * 0.12, 0, 0.02, 0);
            return;
        }
        if (this.tickCount == 1) this.playSound(Content.INVAR_GLOW.get(), 1, 0.97F + this.random.nextFloat() * 0.06F);
        if (this.tickCount < BURST) return;
        Metal metal = this.metal();
        if (metal != null) {
            if (this.power == null) {
                this.power = new RunePower(this, level, metal, this.victim);
                this.power.release();
            } else if (this.power.tick()) this.discard();
            return;
        }
        Vec3 at = this.position().add(Vec3.atLowerCornerOf(this.face().getNormal()).scale(0.3));
        level.sendParticles(Glint.glow(Metal.INVAR, 1), at.x, at.y, at.z, 16, 0.08, 0.08, 0.08, 0.13);
        level.sendParticles(Glint.flame(Metal.INVAR, 0.6F), at.x, at.y, at.z, 8, 0.1, 0.1, 0.1, 0.05);
        if (this.victim != null && this.victim.isAlive() && this.victim.level() == level) this.curse(this.victim);
        this.discard();
    }

    @Override
    public void remove(RemovalReason reason) {
        if (this.power != null) this.power.end();
        super.remove(reason);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return this.metal() == Metal.PLATINUM || this.metal() == Metal.SILVER ? super.getBoundingBoxForCulling().inflate(5, PILLAR + 2, 5) : super.getBoundingBoxForCulling();
    }

    /** One of its own effects, if possible one that they do not have yet. */
    void curse(LivingEntity victim) {
        List<MobEffectInstance> all = new ArrayList<>(), news = new ArrayList<>();
        for (Holder<MobEffect> effect : victim.level().registryAccess().registryOrThrow(Registries.MOB_EFFECT).getTagOrEmpty(Content.RUNE_CURSES)) {
            // Those that do all they do at once are never in there, whatever a data pack says.
            if (effect.value().isInstantenous()) continue;
            MobEffectInstance curse = new MobEffectInstance(effect, LASTS);
            if (!victim.canBeAffected(curse)) continue;
            all.add(curse);
            if (!victim.hasEffect(effect)) news.add(curse);
        }
        List<MobEffectInstance> choice = news.isEmpty() ? all : news;
        if (!choice.isEmpty()) victim.addEffect(choice.get(this.random.nextInt(choice.size())), this);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public boolean isPickable() {
        return false;
    }
}
