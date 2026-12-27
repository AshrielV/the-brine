package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.Embers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Lines up its rods like the barrels of a gun and shoots what the Ancient Golems shoot, twice as often while it stands in something molten. */
public class DawnstoneFlicker extends MetalFlicker {
    /** Ticks until the shot, and until the barrels have come to rest. */
    public static final int FIRE = 14, END = 24;
    /** Ticks from one shot to the next. */
    static final int INTERVAL = 60;

    public DawnstoneFlicker(EntityType<? extends DawnstoneFlicker> type, Level level) {
        super(type, level, Metal.DAWNSTONE);
    }

    /** It shoots twice as fast in there. */
    @Override
    protected boolean seeksPools() {
        return true;
    }

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        this.watch(target);
        if (this.moves.is(Move.SHOOT)) this.getNavigation().stop();
        else if (sees && distance < 17 && this.isReady()) this.moves.start(Move.SHOOT);
        // In lava it shoots so fast that it had better stay there.
        else if (this.isBathing() && sees && distance < 17) this.getNavigation().stop();
        else Footwork.hold(this, target, distance, sees, 6, 13, 0.9, 0);
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        if (ticks == 1) this.playSound(Content.DAWNSTONE_CHARGE.get(), 0.8F, 1.3F);
        if (ticks == FIRE) {
            LivingEntity target = this.getTarget();
            Vec3 from = this.getEyePosition();
            Vec3 direction = target != null ? Combat.center(target).subtract(from).normalize() : this.getLookAngle();
            from = from.add(direction.scale(0.6));
            if (Embers.LOADED) Embers.golemShot(this, from, direction);
            else {
                level.addFreshEntity(new MoltenGlob(this, from, direction.scale(0.8), 0.7F, 4));
                this.playSound(Content.LEAD_SPIT.get(), 1, 1.4F);
            }
        }
        if (ticks >= END) {
            this.moves.end();
            this.rest = (this.isBathing() ? INTERVAL / 2 : INTERVAL) - END - 1;
        }
    }
}
