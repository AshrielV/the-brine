package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Heavy and slow. It whirls faster and faster with two rods held out, and now and then spits a glob of molten lead. */
public class LeadFlicker extends MetalFlicker {
    public static final int ARMS = 2;
    /** Ticks until the glob flies, and until it is done with that. */
    public static final int LOB = 26, LOB_END = 40;
    public static final int WIND_DOWN = 14;
    private static final int LOB_REST = 160;

    private final Spinner spinner = new Spinner(0.0045F, 0.36F);
    private int lobRest = 60;

    public LeadFlicker(EntityType<? extends LeadFlicker> type, Level level) {
        super(type, level, Metal.LEAD);
    }

    public Spinner spinner() {
        return this.spinner;
    }

    /** Distance of the rods it holds out from its middle, in pixels of the model. They drift outwards as it speeds up. */
    public static float armRadius(float pace) {
        return Mth.lerp(pace, 11, 19);
    }

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        this.watch(target);
        boolean canLob = sees && this.lobRest <= 0 && distance > 5 && distance < 20;
        switch (this.moves.current()) {
            case LOB -> this.getNavigation().stop();
            case SPIN -> {
                if (this.moves.phase() == 0) {
                    this.approach(target, 0.8);
                    if (distance > 14 || canLob && distance > 7 || this.wantsToFlee()) this.moves.nextPhase();
                }
            }
            default -> {
                if (canLob && this.isReady()) this.moves.start(Move.LOB);
                else if (distance < 7 && this.isReady()) this.moves.start(Move.SPIN);
                else this.approach(target, 0.85);
            }
        }
    }

    @Override
    public void standDown() {
        if (!this.moves.is(Move.SPIN)) this.moves.end();
        else if (this.moves.phase() == 0) this.moves.nextPhase();
    }

    @Override
    protected void serverTick(ServerLevel level) {
        super.serverTick(level);
        this.lobRest -= this.isBathing() ? 2 : 1;
    }

    @Override
    public void tick() {
        this.spinner.tick(this.moves.is(Move.SPIN) && this.moves.phase() == 0);
        super.tick();
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        if (move == Move.SPIN) {
            if (this.moves.phase() == 1) {
                if (ticks >= WIND_DOWN) this.rest(10);
                return;
            }
            whirl(this, this.spinner, ARMS, (armRadius(this.spinner.pace()) + 4) * 0.875 / 16 + 0.15);
        } else if (move == Move.LOB) {
            if (ticks == 2) this.playSound(Content.LEAD_GATHER.get(), 1, 1);
            if (ticks == LOB) {
                LivingEntity target = this.getTarget();
                Vec3 from = this.position().add(0, this.getBbHeight() + 0.45, 0);
                level.addFreshEntity(new MoltenGlob(this, from, target != null ? target.position().add(0, target.getBbHeight() * 0.3, 0) : from.add(this.getLookAngle().scale(8))));
                this.playSound(Content.LEAD_SPIT.get(), 1.2F, 1);
            }
            if (ticks >= LOB_END) {
                this.lobRest = LOB_REST;
                this.rest(6);
            }
        }
    }

    /** Hits everyone whom the rods pass over, again and again, without pushing them out of reach. */
    static <T extends PathfinderMob & MetalMob> void whirl(T mob, Spinner spinner, int arms, double reach) {
        float pace = spinner.pace();
        int half = (int) (spinner.angle(1) / Mth.PI), before = (int) (spinner.angle(0) / Mth.PI);
        if (half != before) mob.playSound(Content.LEAD_WHIRL.get(), 0.35F + pace * 0.5F, 0.6F + pace * 0.6F);
        // The rods have to be out first.
        if (pace < 0.12F) return;
        float damage = (float) mob.getAttributeValue(Attributes.ATTACK_DAMAGE);
        Combat.sweep(mob, spinner, arms, reach, entity -> {
            Vec3 movement = entity.getDeltaMovement(), away = entity.position().subtract(mob.position()).multiply(1, 0, 1).normalize();
            if (!entity.hurt(mob.damageSources().mobAttack(mob), damage)) return;
            // Dragged along with the rods instead of knocked away.
            entity.setDeltaMovement(movement.multiply(0.5, 1, 0.5).add(-away.z * 0.16, 0.04, away.x * 0.16));
            entity.hurtMarked = true;
            mob.level().broadcastEntityEvent(mob, MetalFlicker.JOLT);
            mob.playSound(Content.LEAD_SMACK.get(), 0.9F, 0.9F + mob.getRandom().nextFloat() * 0.2F);
        });
    }

    @Override
    protected float spinSpeed() {
        return super.spinSpeed() + this.spinner.pace() * 1.5F;
    }
}
