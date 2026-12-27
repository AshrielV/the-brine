package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Never fights itself. It runs from its enemies and sends motes of light to its friends, which make them stronger for a while. When there is
 * no fight a tame one patches up its owner, and then everybody else who belongs to them.
 */
public class GoldFlicker extends MetalFlicker {
    /** Ticks until the mote leaves the crown of rods, and until they are back. */
    public static final int RELEASE = 18, END = 28;
    /** Enough for a friend who fights on the other side of somebody it keeps away from. */
    static final double RANGE = 26;
    private static final int REST = 50;
    /** How far a tamed one runs from its owner at most. */
    private static final double LEASH = 12;

    @Nullable
    private LivingEntity friend;

    public GoldFlicker(EntityType<? extends GoldFlicker> type, Level level) {
        super(type, level, Metal.GOLD);
    }

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        if (this.moves.is(Move.BLESS)) {
            this.getNavigation().stop();
            return;
        }
        // Not while somebody is breathing down its neck.
        if (this.tickCount % 10 == 0 && this.isReady() && (distance > 4 || !sees) && this.bless(target)) return;
        Player owner = Bond.owner(this);
        if (owner != null && this.distanceTo(owner) > LEASH) this.approach(owner, 1.15);
        else if (distance < 13) Footwork.flee(this, target.position(), distance < 6 ? 1.3 : 1.05);
        else this.watch(target);
    }

    private boolean bless(@Nullable LivingEntity enemy) {
        this.friend = Allies.neediest(this, RANGE, enemy);
        if (this.friend == null) return false;
        this.moves.start(Move.BLESS);
        return true;
    }

    @Override
    protected void serverTick(ServerLevel level) {
        super.serverTick(level);
        if (this.tickCount % Allies.REGENERATION == 0 && !this.isDoused()) this.heal(1);
        // Looks after its owner and their friends without being told, also when there is no fight.
        if (this.tickCount % 10 == 0 && this.isReady() && (this.getTarget() == null ? !this.isWild() : Bond.stays(this))) this.bless(this.getTarget());
    }

    /** It would only run away. */
    @Override
    public boolean keepsPost() {
        return true;
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        LivingEntity friend = this.friend;
        if (friend != null) this.watch(friend);
        if (ticks == 2) this.playSound(Content.GOLD_GATHER.get(), 1, 1);
        if (ticks == RELEASE && friend != null && friend.isAlive()) {
            Vec3 from = this.position().add(0, this.getBbHeight() + 0.5, 0);
            level.addFreshEntity(new Mote(this, from, friend, Allies.gift(friend, this.getTarget())));
            this.playSound(Content.GOLD_SEND.get(), 1, 0.9F + this.random.nextFloat() * 0.2F);
        }
        if (ticks >= END) this.rest(REST);
    }

    @Override
    protected float spinSpeed() {
        return super.spinSpeed() * 1.35F;
    }
}
