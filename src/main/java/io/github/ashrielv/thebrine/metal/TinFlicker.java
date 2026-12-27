package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Keeps back and throws its rods, which roll back to it. The fewer it has left, the worse it hovers. It keeps the last one and runs.
 * A deadly blow only knocks it to pieces, as long as it has pieces to be knocked to. As a pet it has them bring things to its owner.
 */
public class TinFlicker extends MetalFlicker implements TinMob {
    private static final EntityDataAccessor<Integer> RODS_LEFT = SynchedEntityData.defineId(TinFlicker.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TRANCE = SynchedEntityData.defineId(TinFlicker.class, EntityDataSerializers.INT);
    public static final int RODS = 8;
    /** Ticks until the rod leaves, and until it is ready for the next one. */
    public static final int RELEASE = 6, END = 9;
    private static final int REST = 5;
    private static final double RANGE = 14, KNOCKBACK = 1.9;

    private final Rods rods = new Rods(this, RODS_LEFT, RODS);
    private final Trance trance = new Trance(this, TRANCE);
    private int side = 1, peace;

    public TinFlicker(EntityType<? extends TinFlicker> type, Level level) {
        super(type, level, Metal.TIN);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(RODS_LEFT, (1 << RODS) - 1);
        builder.define(TRANCE, 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
        super.onSyncedDataUpdated(data);
        if (RODS_LEFT.equals(data)) this.rods.check();
        if (TRANCE.equals(data)) this.trance.check();
    }

    @Override
    public Rods rods() {
        return this.rods;
    }

    @Override
    public Trance trance() {
        return this.trance;
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        return this.trance != null && this.trance.isLoose() ? Trance.HEAD : super.getDefaultDimensions(pose);
    }

    @Override
    public void tick() {
        super.tick();
        this.trance.tick();
    }

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        this.watch(target);
        if (this.rods.isFrantic()) {
            TinMob.escape(this, target, 1.35);
            return;
        }
        if (sees && distance < RANGE && this.isReady() && this.rods.next(-1) >= 0) {
            this.rods.setActive(this.rods.next(-1));
            this.moves.start(Move.THROW);
            if (this.random.nextInt(4) == 0) this.side = -this.side;
        }
        Footwork.hold(this, target, distance, sees, 6.5, 11, 1.1, this.side * 0.35);
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        if (move == Move.TRANCE) {
            this.trance.perform(level, ticks);
            return;
        }
        if (move == Move.SCATTER) {
            if (this.rods.gather(level)) this.rest(this.rods.left() > 1 ? 8 : 0);
            return;
        }
        if (move != Move.THROW) return;
        if (ticks == RELEASE) {
            LivingEntity target = this.getTarget();
            int rod = this.rods.active();
            if (target == null || !this.rods.has(rod) || this.rods.left() <= 1) {
                this.moves.end();
                return;
            }
            Vec3 look = target.position().subtract(this.position()).multiply(1, 0, 1).normalize(), from = this.position().add(look.x * 0.25, 1.65, look.z * 0.25);
            // The worse it wobbles, the worse it aims.
            this.rods.launch(level, rod, from, Rods.lob(from, target, 0.12 + 0.55 * this.rods.loss(), this.random), this.rods.damage(), 5 + this.random.nextInt(9));
            this.playSound(Content.TIN_THROW.get(), 0.8F, 1.1F + this.random.nextFloat() * 0.3F);
        }
        // It gets hectic towards the end.
        if (ticks >= END) this.rest(Math.round(REST * (1 - 2 * this.rods.loss())));
    }

    @Override
    public void standDown() {
        TinMob.super.standDown();
    }

    @Override
    protected void serverTick(ServerLevel level) {
        super.serverTick(level);
        if (this.isRemoved()) return;
        this.rods.tick(level);
        this.peace = this.getTarget() != null || this.isTooBusyToFight() || this.isDoused() ? 0 : this.peace + 1;
        if (this.peace > 10) Errands.tick(level, this);
    }

    // Being struck, and coming back from it

    @Override
    protected void actuallyHurt(DamageSource source, float amount) {
        super.actuallyHurt(source, amount);
        this.rods.shatter(source);
    }

    @Override
    public void knockback(double strength, double x, double z) {
        // The blow that took it apart has already thrown its head.
        if (!this.isApart() || this.moves.ticks() > 0) super.knockback(strength * KNOCKBACK, x, z);
    }

    @Override
    public void heal(float amount) {
        super.heal(amount);
        this.rods.mend(amount);
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || this.isApart() && this.moves.phase() < 2 || this.trance.isOn();
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy()) {
            this.trance.release();
            this.rods.dismiss();
        }
        super.remove(reason);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        this.rods.save(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.rods.load(tag);
    }
}
