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
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** A sign that somebody has touched. It comes off the block, glows brighter and brighter, and bursts, which does them no good. */
public class RuneBurst extends Entity {
    /** Which one it is, and the face. */
    private static final EntityDataAccessor<Integer> SIGN = SynchedEntityData.defineId(RuneBurst.class, EntityDataSerializers.INT);
    /** Ticks until it bursts. */
    public static final int BURST = 15;
    /** How long somebody has to put up with what they get. */
    static final int LASTS = 160;

    @Nullable
    private LivingEntity victim;

    public RuneBurst(EntityType<? extends RuneBurst> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    RuneBurst(ServerLevel level, BlockPos pos, Direction face, int sign, LivingEntity victim, @Nullable UUID owner) {
        this(Content.RUNE_BURST.get(), level);
        this.victim = victim;
        this.entityData.set(SIGN, sign | face.ordinal() << 4);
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
    }

    public int sign() {
        return this.entityData.get(SIGN) & 15;
    }

    public Direction face() {
        return Direction.values()[this.entityData.get(SIGN) >> 4 & 7];
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            if (this.tickCount < BURST) for (int i = 0; i < 2; i++) this.level().addParticle(Glint.glow(Metal.INVAR, 0.35F), this.getX() + this.random.nextGaussian() * 0.12, this.getY() + this.random.nextGaussian() * 0.12,
                    this.getZ() + this.random.nextGaussian() * 0.12, 0, 0.02, 0);
            return;
        }
        if (this.tickCount == 1) this.playSound(Content.INVAR_GLOW.get(), 0.9F, 0.9F + this.random.nextFloat() * 0.2F);
        if (this.tickCount < BURST) return;
        Vec3 at = this.position().add(Vec3.atLowerCornerOf(this.face().getNormal()).scale(0.3));
        level.sendParticles(Glint.glow(Metal.INVAR, 1), at.x, at.y, at.z, 16, 0.08, 0.08, 0.08, 0.13);
        level.sendParticles(Glint.flame(Metal.INVAR, 0.6F), at.x, at.y, at.z, 8, 0.1, 0.1, 0.1, 0.05);
        this.playSound(Content.INVAR_BURST.get(), 1, 0.9F + this.random.nextFloat() * 0.2F);
        if (this.victim != null && this.victim.isAlive() && this.victim.level() == level) this.curse(level, this.victim);
        this.discard();
    }

    private void curse(ServerLevel level, LivingEntity victim) {
        List<MobEffectInstance> all = new ArrayList<>(), news = new ArrayList<>();
        for (Holder<MobEffect> effect : level.registryAccess().registryOrThrow(Registries.MOB_EFFECT).getTagOrEmpty(Content.RUNE_CURSES)) {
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
