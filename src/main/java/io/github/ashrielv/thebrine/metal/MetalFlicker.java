package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.entity.Flicker;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

/** A Flicker that has bathed in a molten metal. It fights in its own way, and most of them no longer care for pools. */
public abstract class MetalFlicker extends Flicker implements MetalMob {
    private static final EntityDataAccessor<Integer> MOVE = SynchedEntityData.defineId(MetalFlicker.class, EntityDataSerializers.INT);
    /** Told to clients when it should flinch from what it just did. */
    static final byte JOLT = 100;

    private final Metal metal;
    protected final Moves moves;
    private final Fade jolt = new Fade(0.12F, 0);
    /** Ticks until it may begin its next move. */
    protected int rest;

    protected MetalFlicker(EntityType<? extends MetalFlicker> type, Level level, Metal metal) {
        super(type, level);
        this.metal = metal;
        this.moves = new Moves(this.entityData, MOVE);
        this.moveControl = new GlideControl(this);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MOVE, 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
        super.onSyncedDataUpdated(data);
        if (MOVE.equals(data)) this.moves.check();
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(0, new AttuneGoal<>(this));
    }

    @Override
    protected Goal createFightGoal() {
        return new FightGoal<>(this);
    }

    @Override
    public Metal metal() {
        return this.metal;
    }

    @Override
    public Moves moves() {
        return this.moves;
    }

    @Override
    public boolean isHome(FluidState state) {
        return super.isHome(state) || this.metal.is(state);
    }

    @Override
    public boolean isBusy() {
        return !this.moves.idle();
    }

    @Override
    public void setDoused(boolean doused) {
        super.setDoused(doused);
        if (doused) this.moves.end();
    }

    // Fighting

    protected boolean isReady() {
        return this.rest <= 0 && this.moves.idle() && !this.isDoused();
    }

    /** Ends the move. In lava, or in its own metal, it is ready for the next one much sooner. */
    protected void rest(int ticks) {
        this.moves.end();
        this.rest = this.isBathing() ? ticks * 2 / 5 : ticks;
    }

    /** While it licks its wounds it stays in its pool. */
    private boolean isHiding() {
        return this.isFrightened() && this.isBathing();
    }

    protected void approach(LivingEntity target, double speed) {
        if (this.isHiding()) this.getNavigation().stop();
        else Footwork.approach(this, target, speed);
    }

    @Override
    public void glide(Vec3 direction, double speed) {
        if (this.isHiding()) this.getNavigation().stop();
        else ((GlideControl) this.moveControl).glide(direction, speed);
    }

    protected void watch(LivingEntity target) {
        this.getLookControl().setLookAt(target, 25, 40);
    }

    /** Runs on the server in every tick of a move. */
    protected abstract void perform(ServerLevel level, Move move, int ticks);

    /** Runs on clients in every tick, for sparks and the like. */
    protected void show() {
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.isAlive()) return;
        if (this.level() instanceof ServerLevel level) {
            this.rest--;
            if (!this.moves.idle() && !this.moves.is(Move.ATTUNE)) this.perform(level, this.moves.current(), this.moves.ticks());
        } else {
            this.jolt.tick(0);
            this.show();
        }
        this.moves.tick();
    }

    // Looks and sounds

    protected void jolt() {
        this.level().broadcastEntityEvent(this, JOLT);
    }

    @Override
    public void handleEntityEvent(byte event) {
        if (event == JOLT) this.jolt.set(1);
        else super.handleEntityEvent(event);
    }

    @Override
    public float jolt(float partialTick) {
        return this.jolt.get(partialTick);
    }

    @Override
    protected ParticleOptions flame() {
        return Glint.flame(this.metal, 0.6F);
    }

    @Override
    protected void smoke() {
        if (this.presence(1) < 0.6F) return;
        // Less while it shows what it can do, so that nobody misses it.
        if (this.isDoused() || this.random.nextInt(this.moves.idle() ? 3 : 6) < 2) super.smoke();
        if (!this.isDoused() && this.random.nextInt(7) == 0) this.addParticle(this.flame(), 0.02);
    }

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * MetalBlaze.voice(this.metal);
    }
}
