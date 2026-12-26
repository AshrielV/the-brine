package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Whirls with a rod held out to each of its four sides, and hurls single rods so hard that they nail people to walls. */
public class LeadBlaze extends MetalBlaze {
    public static final int ARMS = 4;
    /** Ticks until the rod is above its head, until it is red hot, and until it flies. */
    public static final int RAISED = 14, HOT = 36, HURL = 40, HURL_END = 54;
    public static final int WIND_DOWN = 16;
    private static final int HURL_REST = 130, REGROW = 90;

    private final Spinner spinner = new Spinner(0.0045F, 0.34F);
    private int hurlRest = 40;

    public LeadBlaze(EntityType<? extends LeadBlaze> type, Level level) {
        super(type, level, Metal.LEAD);
    }

    public Spinner spinner() {
        return this.spinner;
    }

    public static float armRadius(float pace) {
        return Mth.lerp(pace, 13, 23);
    }

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        this.watch(target);
        this.hover().setAltitude(target.getY() + 0.25);
        boolean canHurl = sees && this.hurlRest <= 0 && distance > 4.5 && distance < 24;
        switch (this.moves.current()) {
            case HURL -> this.getNavigation().stop();
            case SPIN -> {
                if (this.moves.phase() == 0) {
                    Footwork.approach(this, target, 0.75);
                    if (distance > 16 || canHurl && distance > 7) this.moves.nextPhase();
                }
            }
            default -> {
                if (canHurl && this.isReady()) this.beginHurl();
                else if (distance < 7 && this.isReady()) this.moves.start(Move.SPIN);
                else Footwork.approach(this, target, 0.9);
            }
        }
    }

    private void beginHurl() {
        // One from the middle ring, those are not needed for the whirl.
        for (int i = 0; i < 4; i++) {
            int rod = 4 + (this.activeRod() + 1 + i) % 4;
            if (this.isSpecial(rod)) continue;
            this.setActiveRod(rod, 1);
            this.moves.start(Move.HURL);
            return;
        }
    }

    @Override
    public void standDown() {
        if (!this.moves.is(Move.SPIN)) this.moves.end();
        else if (this.moves.phase() == 0) this.moves.nextPhase();
    }

    @Override
    protected void serverTick(ServerLevel level) {
        this.hurlRest--;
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
                if (ticks >= WIND_DOWN) this.rest(8);
                return;
            }
            LeadFlicker.whirl(this, this.spinner, ARMS, (armRadius(this.spinner.pace()) + 4) / 16.0 + 0.15);
        } else if (move == Move.HURL) {
            if (ticks == 1) this.playSound(Content.LEAD_RAISE.get(), 1, 1);
            if (ticks >= RAISED && ticks < HOT && ticks % 4 == 0) this.playSound(Content.LEAD_RATTLE.get(), 0.7F, 0.7F + 0.8F * (ticks - RAISED) / (HOT - RAISED));
            if (ticks == HURL) {
                LivingEntity target = this.getTarget();
                Vec3 from = this.position().add(0, 2.35, 0);
                Vec3 aim = target != null ? Combat.center(target).add(target.getDeltaMovement().multiply(2, 0, 2)).subtract(from) : this.getLookAngle();
                level.addFreshEntity(new HurledRod(this, from, aim.normalize()));
                this.mark(this.activeRod(), REGROW);
                this.playSound(Content.LEAD_HURL.get(), 1.5F, 1);
                this.jolt();
            }
            if (ticks >= HURL_END) {
                this.hurlRest = HURL_REST;
                this.rest(6);
            }
        }
    }

    @Override
    protected float spinSpeed() {
        return 1 + this.spinner.pace() * 1.5F;
    }

    @Override
    protected double hoverHeight() {
        return 0.35;
    }
}
