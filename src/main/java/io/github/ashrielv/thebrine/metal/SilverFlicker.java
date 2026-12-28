package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Circles its target from afar, slips out of sight whenever things get tight, and shoots spikes of silver. The undead run from it. */
public class SilverFlicker extends MetalFlicker implements Veiled {
    /** The one of electrum that it is tied to. */
    private static final EntityDataAccessor<Integer> TIED = SynchedEntityData.defineId(SilverFlicker.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> VEILED = SynchedEntityData.defineId(SilverFlicker.class, EntityDataSerializers.BOOLEAN);
    /** Ticks until the spike has formed, until it flies, and until the rods are back. */
    public static final int FORMED = 16, FIRE = 20, END = 32;
    static final float BOSS_DAMAGE = 5;
    private static final int REST = 34, VEIL = 60, BETWEEN_VEILS = 160;

    private final Tandem tandem = new Tandem(this, TIED, this::isVeiled, this::startle);
    private final Fade shown = new Fade(0.1F, 1);
    private int veilTicks, nextVeil = 80, turnIn = 40;
    private double side = 1;

    public SilverFlicker(EntityType<? extends SilverFlicker> type, Level level) {
        super(type, level, Metal.SILVER);
        if (!level.isClientSide) this.goalSelector.addGoal(4, this.tandem.goal());
    }

    public Tandem tandem() {
        return this.tandem;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        this.tandem.rise();
    }

    /** It does not slide along when the other one is suddenly somewhere else. */
    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        if (Arc.jumps(this, x, y, z)) steps = 1;
        super.lerpTo(x, y, z, yRot, xRot, steps);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        Mob other = this.tandem.seen();
        AABB box = super.getBoundingBoxForCulling();
        return other == null ? box : box.minmax(other.getBoundingBox());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(TIED, -1);
        builder.define(VEILED, false);
    }

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        this.watch(target);
        if (--this.turnIn <= 0) {
            this.side = -this.side;
            this.turnIn = 30 + this.random.nextInt(60);
        }
        if (this.moves.idle() && sees && distance < 18 && this.isReady()) {
            this.veil(0);
            this.moves.start(Move.SPIKE);
        } else if (this.moves.idle() && this.nextVeil <= 0 && distance < 14) this.veil(VEIL);
        double speed = this.moves.idle() ? this.isVeiled() ? 1.3 : 1.05 : 0.6;
        if (!this.tandem.keepUp(Math.max(speed, 1))) Footwork.hold(this, target, distance, sees, 9, 14, speed, this.side);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        // Startled out of sight.
        if (hurt && !this.level().isClientSide && source.getEntity() != null && this.nextVeil < BETWEEN_VEILS - 60 && !this.isDoused()) this.nextVeil = 0;
        return hurt;
    }

    /** Nobody has to look for what is left of it. */
    @Override
    public void die(DamageSource source) {
        super.die(source);
        this.entityData.set(VEILED, false);
        this.setInvisible(false);
    }

    @Override
    public void tick() {
        super.tick();
        this.tandem.tick();
        if (this.level().isClientSide && !this.isAlive()) this.show();
    }

    /** The one it is tied to is about to leave in a flash. */
    private void startle() {
        if (this.isDoused() || this.isVeiled() && this.veilTicks > VEIL / 2) return;
        if (this.moves.is(Move.SPIKE)) this.moves.end();
        this.veil(VEIL);
    }

    private boolean isVeiled() {
        return this.entityData.get(VEILED);
    }

    private void veil(int ticks) {
        if (ticks > 0) {
            this.nextVeil = BETWEEN_VEILS;
            this.rest = Math.max(this.rest, 24);
            this.playSound(Content.SILVER_VEIL.get(), 0.9F, 1);
        }
        this.veilTicks = ticks;
        this.entityData.set(VEILED, ticks > 0);
    }

    @Override
    protected void serverTick(ServerLevel level) {
        super.serverTick(level);
        this.nextVeil--;
        if (this.isVeiled() && (--this.veilTicks <= 0 || this.isDoused())) this.veil(0);
        this.setInvisible(this.isVeiled() && this.veilTicks < VEIL - 8);
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        if (ticks == 1) this.playSound(Content.SILVER_FORM.get(), 1, 1);
        if (ticks == FIRE) {
            LivingEntity target = this.getTarget();
            Vec3 from = this.position().add(0, this.getBbHeight() + 0.55, 0);
            level.addFreshEntity(new SilverSpike(this, from, target != null ? SilverSpike.lead(from, target) : this.getLookAngle(), BOSS_DAMAGE));
            this.playSound(Content.SILVER_SHOOT.get(), 1, 0.9F + this.random.nextFloat() * 0.2F);
        }
        if (ticks >= END) this.rest(REST);
    }

    @Override
    protected void show() {
        this.shown.tick(this.isVeiled() ? 0 : 1);
    }

    @Override
    public float presence(float partialTick) {
        return this.shown.get(partialTick);
    }

    @Override
    public float presence(float partialTick, @Nullable Player viewer) {
        return Veiled.presence(this, this.shown.get(partialTick), viewer);
    }
}
