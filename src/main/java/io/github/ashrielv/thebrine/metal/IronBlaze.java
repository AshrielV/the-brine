package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;

/**
 * Breathes fire for as long as somebody is close. In a fight the lower rods rise and lock crosswise onto the middle ones,
 * and it keeps those crosses between itself and its enemy. Every blow knocks one of them down for a while. In between it fans the fire of
 * invar blazes, with both hands so to speak.
 */
public class IronBlaze extends MetalBlaze {
    /** The rods of the middle ring, and the lower ones that lie across them. */
    public static final int UPRIGHT = 4, CROSSWISE = 8, SHIELDS = 4;
    /** Ticks until it breathes out, and until the crosses are locked after it saw somebody. */
    public static final int INHALE = 12, RAISE = 16;
    public static final int SETTLE = 10;
    private static final EntityDataAccessor<Boolean> GUARD = SynchedEntityData.defineId(IronBlaze.class, EntityDataSerializers.BOOLEAN);
    private static final double RANGE = 5, SPREAD = 0.38, TURN = 0.09;
    private static final float DAMAGE = 2;
    private static final int KNOCKED_DOWN = 100, CHOPPED_DOWN = 200;
    /** How far to each side a cross covers it, in degrees. */
    private static final float COVER = 48;

    private Vec3 direction = Vec3.ZERO;
    private int guardTicks, calm, out;

    public IronBlaze(EntityType<? extends IronBlaze> type, Level level) {
        super(type, level, Metal.IRON);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(GUARD, false);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(0, new FanGoal<>(this));
    }

    // The crosses

    public boolean isGuarding() {
        return this.entityData.get(GUARD);
    }

    public boolean isUp(int shield) {
        return this.isGuarding() && !this.isSpecial(CROSSWISE + shield);
    }

    /** Where this cross stands, in degrees from the direction it faces. They close ranks in front when some are missing. */
    public float slot(int shield) {
        int up = 0, before = 0;
        for (int i = 0; i < SHIELDS; i++) {
            if (!this.isUp(i)) continue;
            if (i < shield) before++;
            up++;
        }
        return switch (up) {
            case 1 -> 0;
            case 2 -> before == 0 ? -34 : 34;
            case 3 -> (before - 1) * 66;
            default -> before * 90;
        };
    }

    /** The cross between it and this point, or -1. */
    private int shieldTowards(Vec3 from) {
        if (this.guardTicks < RAISE) return -1;
        Vec3 way = from.subtract(this.position());
        float bearing = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90 - this.yBodyRot;
        int best = -1;
        float closest = COVER;
        for (int i = 0; i < SHIELDS; i++) {
            float off = Math.abs(Mth.wrapDegrees(bearing - this.slot(i)));
            if (!this.isUp(i) || off > closest) continue;
            closest = off;
            best = i;
        }
        return best;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        Vec3 from = source.getSourcePosition();
        if (this.level().isClientSide || from == null || amount <= 0 || source.is(DamageTypeTags.BYPASSES_SHIELD) || this.isInvulnerableTo(source)) return super.hurt(source, amount);
        int shield = this.shieldTowards(from);
        if (shield < 0) return super.hurt(source, amount);
        // Blows that come too fast count as one, like they always do.
        if (this.invulnerableTime > 10) return false;
        this.invulnerableTime = 20;
        ItemStack weapon = source.getWeaponItem();
        boolean chopped = weapon != null && weapon.canPerformAction(ItemAbilities.AXE_DIG) && source.isDirect();
        this.mark(CROSSWISE + shield, chopped ? CHOPPED_DOWN : KNOCKED_DOWN);
        this.playSound(Content.IRON_BLOCK.get(), 1.2F, chopped ? 0.7F : 1);
        this.jolt();
        Vec3 at = this.position().add(0, 1, 0).add(Vec3.directionFromRotation(0, this.yBodyRot + this.slot(shield)).scale(0.8));
        ((ServerLevel) this.level()).sendParticles(Glint.glow(Metal.IRON, 0.6F), at.x, at.y, at.z, 10, 0.1, 0.25, 0.1, 0.12);
        if (source.getEntity() instanceof LivingEntity attacker) {
            this.setLastHurtByMob(attacker);
            if (source.isDirect()) this.knockback(0.2, attacker.getX() - this.getX(), attacker.getZ() - this.getZ());
        }
        return false;
    }

    // The fire

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        this.hover().setAltitude(target.getY() + 0.3);
        boolean near = sees && distance < RANGE + 0.5;
        if (this.moves.is(Move.BREATH)) {
            this.out = near ? 0 : this.out + 1;
            // It follows whoever backs away, without closing its mouth.
            if (distance > 2.8) Footwork.approach(this, target, 0.8);
            else this.getNavigation().stop();
            if (this.moves.phase() < 2 && this.out > 25) this.end();
            return;
        }
        this.watch(target);
        this.out = 0;
        if (near && distance < RANGE - 0.8 && this.isReady()) this.moves.start(Move.BREATH);
        else Footwork.approach(this, target, 1);
    }

    private void end() {
        while (this.moves.phase() < 2) this.moves.nextPhase();
    }

    @Override
    public void standDown() {
        if (this.moves.is(Move.BREATH)) this.end();
    }

    @Override
    protected void serverTick(ServerLevel level) {
        this.calm = this.getTarget() != null ? 0 : this.calm + 1;
        boolean guard = this.calm < 40 && this.tickCount > 5;
        if (guard != this.isGuarding()) {
            this.entityData.set(GUARD, guard);
            if (guard) this.playSound(Content.IRON_GUARD.get(), 1, 1);
        }
        this.guardTicks = guard ? this.guardTicks + 1 : 0;
    }

    @Override
    protected void unmark(int rod) {
        super.unmark(rod);
        if (this.isGuarding()) this.playSound(Content.IRON_GUARD.get(), 0.7F, 1.3F);
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        if (move == Move.FAN) {
            Fan.perform(this, 2, ticks);
            return;
        }
        LivingEntity target = this.getTarget();
        Vec3 wanted = target != null ? Combat.center(target).subtract(this.getEyePosition()).normalize() : this.getLookAngle();
        switch (this.moves.phase()) {
            case 0 -> {
                this.direction = wanted;
                if (ticks == 1) this.playSound(Content.IRON_INHALE.get(), 1, 1);
                if (ticks >= INHALE) this.moves.nextPhase();
            }
            case 1 -> {
                this.direction = Combat.turn(this.direction, wanted, TURN);
                IronFlicker.breathe(this, this.direction, ticks, RANGE, SPREAD, DAMAGE, 3);
            }
            default -> {
                if (ticks >= SETTLE) this.rest(4);
            }
        }
    }

    @Override
    protected void show() {
        Fan.show(this, 2);
        if (this.moves.is(Move.BREATH) && this.moves.phase() == 1) IronFlicker.blow(this, RANGE, SPREAD, 20);
    }

    @Override
    protected double hoverHeight() {
        return 0.4;
    }

    @Override
    protected float spinSpeed() {
        return 0.8F;
    }
}
