package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Nobody but its owner sees it until a fan of silver spikes opens above its head. */
public class SilverBlaze extends MetalBlaze implements Veiled {
    /** The one of electrum that it is tied to. */
    private static final EntityDataAccessor<Integer> TIED = SynchedEntityData.defineId(SilverBlaze.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> VEILED = SynchedEntityData.defineId(SilverBlaze.class, EntityDataSerializers.BOOLEAN);
    /** How many spikes its fan has, plus eight times the number of those that are gone. */
    private static final EntityDataAccessor<Integer> SPIKES = SynchedEntityData.defineId(SilverBlaze.class, EntityDataSerializers.INT);
    /** Ticks until the fan is open, between two spikes, which is just longer than a hit protects from the next, and until it is over. */
    public static final int OPEN = 24, INTERVAL = 12, CLOSE = 14;
    static final float BOSS_DAMAGE = 8;
    private static final int REST = 70, UNSEEN_AFTER = 50;
    /** How far apart the spikes are, in degrees, and how far from the middle of its head. */
    private static final float SPACING = 27;
    private static final double RADIUS = 1.15;

    private final Tandem tandem = new Tandem(this, TIED, () -> this.entityData.get(VEILED), () -> {
    });
    private final Fade shown = new Fade(0.09F, 0);
    private int calm = UNSEEN_AFTER, turnIn = 40;
    private double side = 1;

    public SilverBlaze(EntityType<? extends SilverBlaze> type, Level level) {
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
        builder.define(VEILED, true);
        builder.define(SPIKES, 0);
    }

    public int spikes() {
        return this.entityData.get(SPIKES) & 7;
    }

    public int fired() {
        return this.entityData.get(SPIKES) >> 3;
    }

    /** The angle of a spike in the fan, in degrees from straight up. */
    public static float spread(int spike, int count) {
        return (spike - (count - 1) / 2F) * SPACING;
    }

    /** Outer ones first, from side to side, the middle one last. */
    public static int order(int shot, int count) {
        return (shot & 1) == 0 ? shot / 2 : count - 1 - shot / 2;
    }

    /** Where a spike sits, seen from its feet. */
    public static Vec3 place(float angle, float bodyYaw, double openness) {
        double radius = RADIUS * openness, sin = Math.sin(angle * Mth.DEG_TO_RAD), cos = Math.cos(angle * Mth.DEG_TO_RAD);
        Vec3 right = Vec3.directionFromRotation(0, bodyYaw + 90), back = Vec3.directionFromRotation(0, bodyYaw + 180);
        return new Vec3(0, 1.62 + cos * radius, 0).add(right.scale(sin * radius)).add(back.scale(0.32));
    }

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        this.watch(target);
        this.hover().setAltitude(target.getY() + 1);
        if (--this.turnIn <= 0) {
            this.side = -this.side;
            this.turnIn = 40 + this.random.nextInt(60);
        }
        if (sees && distance < 17 && this.isReady()) {
            this.entityData.set(SPIKES, 3 + this.random.nextInt(3));
            this.moves.start(Move.HALO);
        }
        if (this.moves.is(Move.HALO)) this.getNavigation().stop();
        else if (!this.tandem.keepUp(1)) Footwork.hold(this, target, distance, sees, 8, 14, 0.9, this.side * 0.6);
    }

    @Override
    protected void serverTick(ServerLevel level) {
        this.calm = this.moves.idle() ? this.calm + 1 : 0;
        boolean veiled = this.calm >= UNSEEN_AFTER;
        if (veiled != this.entityData.get(VEILED)) {
            this.entityData.set(VEILED, veiled);
            if (veiled) this.playSound(Content.SILVER_VEIL.get(), 1, 0.8F);
        }
        // Only when it has faded, or it would be gone at once for those who do not know better.
        this.setInvisible(this.calm > UNSEEN_AFTER + 12);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        // A blow gives it away.
        if (hurt && !this.level().isClientSide) this.calm = Math.min(this.calm, UNSEEN_AFTER - 20);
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

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        int count = this.spikes();
        if (this.moves.phase() == 0) {
            if (ticks < OPEN && ticks % 4 == 2 && ticks / 4 < count) this.playSound(Content.SILVER_FORM.get(), 0.8F, 0.9F + ticks * 0.025F);
            if (ticks >= OPEN) this.moves.nextPhase();
        } else if (this.moves.phase() == 1) {
            if (ticks % INTERVAL != 1) return;
            int shot = this.fired();
            if (shot >= count) {
                this.moves.nextPhase();
                return;
            }
            LivingEntity target = this.getTarget();
            Vec3 from = this.position().add(place(spread(order(shot, count), count), this.yBodyRot, 1));
            level.addFreshEntity(new SilverSpike(this, from, target != null ? SilverSpike.lead(from, target) : this.getLookAngle(), BOSS_DAMAGE));
            this.entityData.set(SPIKES, count | shot + 1 << 3);
            this.playSound(Content.SILVER_SHOOT.get(), 1.1F, 0.9F + shot * 0.06F);
            this.jolt();
        } else if (ticks >= CLOSE) this.rest(REST);
    }

    @Override
    protected void show() {
        this.shown.tick(this.entityData.get(VEILED) ? 0 : 1);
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
