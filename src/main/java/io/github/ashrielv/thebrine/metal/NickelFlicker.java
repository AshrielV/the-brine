package io.github.ashrielv.thebrine.metal;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** Stays far away and lets two of its rods do the work. */
public class NickelFlicker extends MetalFlicker implements NickelMob {
    private static final EntityDataAccessor<Byte> OUT = SynchedEntityData.defineId(NickelFlicker.class, EntityDataSerializers.BYTE);
    private final Arms arms = new Arms(this, OUT, this::rest, this::jolt, 0, 2);
    private final Gleam gleam = new Gleam(this);
    private int side = 1, sideTicks;

    public NickelFlicker(EntityType<? extends NickelFlicker> type, Level level) {
        super(type, level, Metal.NICKEL);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(OUT, (byte) 0);
    }

    @Override
    public Arms arms() {
        return this.arms;
    }

    // Fighting

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        this.watch(target);
        this.arms.consider(target, distance, sees);
        boolean out = this.moves.is(Move.REACH);
        if (this.arms.isResetting()) {
            this.getNavigation().stop();
            return;
        }
        if (this.isReady() && sees && distance < Arms.RANGE && !this.arms.isMoving()) this.moves.start(Move.REACH);
        if (--this.sideTicks <= 0 || this.horizontalCollision && this.sideTicks < 30) {
            this.side = -this.side;
            this.sideTicks = 50 + this.random.nextInt(70);
        }
        boolean close = distance < Arms.NEAR * 0.6;
        // With its back to a wall it looks for another way out.
        if (close && this.horizontalCollision) Footwork.flee(this, target.position(), 1.25);
        else if (this.horizontalCollision && !this.getNavigation().isDone() && distance < Arms.NEAR) return;
        else Footwork.hold(this, target, distance, sees, Arms.NEAR, Arms.FAR, close ? 1.25 : out ? 0.9 : 1.05, this.side * 0.55);
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        this.arms.perform(level, ticks);
    }

    @Override
    public void standDown() {
        this.arms.standDown();
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide || !this.isAlive()) return;
        this.arms.tick();
        this.arms.help((ServerLevel) this.level(), 1);
        if (this.getActiveEffects().isEmpty()) return;
        // From before it was of nickel.
        this.removeAllEffects();
        this.gleam.show();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        // Its friends have to do without it as long as it has to look after itself.
        if (hurt && !this.level().isClientSide && source.getEntity() instanceof LivingEntity attacker && attacker != this) this.arms.defend();
        return hurt;
    }

    // No effect

    @Override
    public Gleam gleam() {
        return this.gleam;
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return false;
    }

    @Override
    public boolean addEffect(MobEffectInstance effect, @Nullable Entity source) {
        this.gleam.show();
        return false;
    }

    @Override
    public void forceAddEffect(MobEffectInstance effect, @Nullable Entity source) {
        this.gleam.show();
    }

    /** Only potions and clouds ask this, each time they are about to have an effect on it. Some of them would do that without an effect that it could refuse. */
    @Override
    public boolean isAffectedByPotions() {
        this.gleam.show();
        return false;
    }

    // Looks

    @Override
    public void handleEntityEvent(byte event) {
        if (event == Gleam.EVENT) this.gleam.begin();
        else super.handleEntityEvent(event);
    }

    @Override
    protected float spinSpeed() {
        return super.spinSpeed() * this.arms.calm();
    }
}
