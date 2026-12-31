package io.github.ashrielv.thebrine.deck;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.jetbrains.annotations.Nullable;

/** The bubble that brings somebody back to their bubble pylon, straight through everything. They sit in it until it is there. */
public class Undertow extends Entity {
    /** Blocks in a tick: at the end, for each block that is left, and at most. */
    private static final double SLOW = 0.3, PULL = 0.06, FAST = 4, THERE = 1.3;
    /** Ticks until it gives up, and puts them down there at once. */
    private static final int LONGEST = 600;

    private BlockPos pylon = BlockPos.ZERO;
    @Nullable
    private Vec3 goal;
    private boolean done;

    public Undertow(EntityType<? extends Undertow> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public static void listen(IEventBus bus) {
        bus.addListener((EntityMountEvent event) -> {
            if (event.isDismounting() && event.getEntityBeingMounted() instanceof Undertow undertow && !undertow.done && !undertow.isRemoved() && event.getEntityMounting().isAlive() && !event.getLevel().isClientSide) event.setCanceled(true);
        });
        // There is nothing but water around them, whatever they are in.
        bus.addListener((LivingIncomingDamageEvent event) -> {
            if (event.getEntity().getVehicle() instanceof Undertow && (event.getSource().is(DamageTypes.IN_WALL) || event.getSource().is(DamageTypeTags.IS_FALL) || event.getSource().is(DamageTypes.FLY_INTO_WALL))) event.setCanceled(true);
        });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player && player.getVehicle() instanceof Undertow undertow) undertow.arrive(player);
        });
    }

    /** Brings them there from wherever they are. */
    public static void fetch(ServerLevel level, ServerPlayer player, BlockPos pylon) {
        Undertow undertow = new Undertow(Content.UNDERTOW.get(), level);
        undertow.pylon = pylon;
        undertow.moveTo(player.getX(), player.getY(), player.getZ(), 0, 0);
        player.stopRiding();
        player.stopFallFlying();
        level.addFreshEntity(undertow);
        if (!player.startRiding(undertow, true)) {
            undertow.discard();
            return;
        }
        player.setData(Content.IN_BUBBLE, true);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), Content.BUBBLE_PYLON_FETCH.get(), SoundSource.PLAYERS, 1.2F, 1);
        level.sendParticles(Content.BUBBLE.get(), player.getX(), player.getY(0.5), player.getZ(), 24, 0.5, 0.8, 0.5, 0.05);
    }

    boolean isFor(BlockPos pos) {
        return this.pylon.equals(pos);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.getFirstPassenger() instanceof Player rider) {
            rider.noPhysics = true;
            rider.resetFallDistance();
        }
        if (!(this.level() instanceof ServerLevel level)) return;
        if (!(this.getFirstPassenger() instanceof ServerPlayer player)) {
            this.discard();
            return;
        }
        Vec3 before = this.goal, next = level.isLoaded(this.pylon) && level.getBlockEntity(this.pylon) instanceof BubblePylonEntity ? SubLevels.outside(level, this.pylon, Vec3.atBottomCenterOf(this.pylon)) : before;
        if (next == null || this.tickCount > LONGEST) {
            this.arrive(player);
            return;
        }
        this.goal = next;
        // It goes along with a ship first, or it would never catch up with a fast one.
        Vec3 here = this.position().add(before == null ? Vec3.ZERO : next.subtract(before)), way = next.subtract(here);
        double far = way.length(), step = Math.min(Math.min(SLOW + far * PULL, FAST), far);
        this.setPos(far < 1.0E-4 ? next : here.add(way.scale(step / far)));
        if (this.tickCount % 2 == 0) level.sendParticles(Content.BUBBLE.get(), this.getX(), this.getY() + 0.9, this.getZ(), 2, 0.4, 0.6, 0.4, 0.02);
        if (far - step < THERE) this.arrive(player);
    }

    /** Lets go of them where there is room next to the pylon. */
    private void arrive(ServerPlayer player) {
        ServerLevel level = (ServerLevel) this.level();
        this.done = true;
        player.stopRiding();
        Vec3 at = this.goal == null ? this.position() : level.getBlockEntity(this.pylon) instanceof BubblePylonEntity ? SubLevels.outside(level, this.pylon, this.room(level, player)) : this.goal;
        player.teleportTo(at.x, at.y, at.z);
        player.setDeltaMovement(Vec3.ZERO);
        player.hurtMarked = true;
        player.resetFallDistance();
        if (!player.hasEffect(Content.BUBBLED) && !player.hasEffect(Content.ALEXS_BUBBLED)) player.removeData(Content.IN_BUBBLE);
        level.playSound(null, at.x, at.y, at.z, Content.WATER_BOLT_HIT.get(), SoundSource.PLAYERS, 1, 1.1F);
        level.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 1, at.z, 40, 0.4, 0.7, 0.4, 0.1);
        this.discard();
    }

    /** The closest place to stand, in the space of the pylon. If there is none, on top of it. */
    private Vec3 room(ServerLevel level, ServerPlayer player) {
        Vec3 best = Vec3.atBottomCenterOf(this.pylon.above());
        double least = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(this.pylon.offset(-2, -2, -2), this.pylon.offset(2, 2, 2))) {
            Vec3 at = Vec3.atBottomCenterOf(pos);
            // Somebody who has solid ground below them does not fall off again at once.
            double worth = pos.distSqr(this.pylon) + (level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty() ? 20 : 0);
            if (worth >= least || !level.noCollision(player, player.getDimensions(player.getPose()).makeBoundingBox(at).deflate(1.0E-3))) continue;
            least = worth;
            best = at;
        }
        return best;
    }

    // Riding

    @Override
    protected void positionRider(Entity rider, MoveFunction move) {
        move.accept(rider, this.getX(), this.getY(), this.getZ());
    }

    @Override
    public boolean shouldRiderSit() {
        return false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
