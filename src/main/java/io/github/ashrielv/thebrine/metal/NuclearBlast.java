package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What a uranium blaze turns into in the end. It is as large and as strong as the explosion of a nucleeper in Alex's Caves, and the shape of its
 * crater is worked out in the same way. While that mod is there the real one takes its place, see {@link io.github.ashrielv.thebrine.compat.AlexsCaves}.
 */
public class NuclearBlast extends Entity {
    public static final int RADIUS = 15;
    /** Ticks for which it hurts, in which the crater opens, and for which there is something to see. */
    private static final int HOT = 40, CARVING = 20;
    public static final int GONE = 190;
    /** How far it reaches, compared to the crater. */
    private static final double REACH = 1.5, HEIGHT = 0.6;
    private static final float DAMAGE = 100, SHARE_OF_DROPS = 0.025F, SHARE_OF_FIRES = 0.15F, TOUGH = 1000;
    /** What a client does when there is one. */
    public static Consumer<NuclearBlast> watcher = blast -> {
    };

    @Nullable
    private LivingEntity source;
    private boolean griefing;
    /** What is still to be destroyed, the closest at the end. */
    @Nullable
    private LongArrayList left;
    private int share;

    public NuclearBlast(EntityType<? extends NuclearBlast> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
        this.setNoGravity(true);
    }

    NuclearBlast(LivingEntity source, Vec3 at, boolean griefing) {
        this(Content.NUCLEAR_BLAST.get(), source.level());
        this.source = source;
        this.griefing = griefing;
        this.setPos(at);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            watcher.accept(this);
            return;
        }
        if (this.tickCount == 1) this.playSound(Content.URANIUM_BLAST.get(), 16, 1);
        if (this.griefing && this.tickCount <= CARVING + 5) this.carve(level);
        if (this.tickCount <= HOT) this.burn(level);
        if (this.tickCount >= GONE) this.discard();
    }

    private void burn(ServerLevel level) {
        double max = RADIUS * REACH + 1;
        DamageSource source = this.damageSources().source(Content.MELTDOWN, this, this.source);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(this.position(), this.position()).inflate(RADIUS * REACH, RADIUS * HEIGHT, RADIUS * REACH))) {
            double far = victim.distanceTo(this), force = (max - far) / max;
            if (force <= 0 || Radiation.isOutOfReach(victim)) continue;
            // Those who live with it only feel the blast.
            boolean used = victim.getType().is(Content.IMMUNE_TO_RADIATION);
            victim.hurt(source, (float) (DAMAGE * force * (used ? 0.25 : 1)));
            if (!victim.isAlive()) continue;
            Radiation.contaminate(level, victim, 1, 2400, 1);
            Vec3 away = victim.position().subtract(this.position()).add(0, 0.3, 0).normalize();
            victim.setDeltaMovement(away.scale(force * (used ? 0.1 : victim instanceof Player ? 1.6 : 3)));
            victim.hurtMarked = true;
        }
    }

    // The crater

    /** Wider at the top than at the bottom, with a ragged edge. */
    private LongArrayList plan(ServerLevel level) {
        Cover cover = new Cover(level, this.position(), RADIUS, false);
        SimplexNoise noise = new SimplexNoise(new LegacyRandomSource(this.random.nextLong()));
        BlockPos middle = this.blockPosition();
        LongArrayList found = new LongArrayList();
        int wide = RADIUS + 1;
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-wide, -RADIUS, -wide), middle.offset(wide, RADIUS, wide))) {
            if (level.isOutsideBuildHeight(pos)) continue;
            double narrow = narrow(Math.abs(pos.getY() - middle.getY()) / (double) RADIUS);
            if (narrow <= 0) continue;
            double x = pos.getX() - middle.getX(), z = pos.getZ() - middle.getZ(), ragged = 1.55 + noise.getValue(pos.getX() / 15.0, pos.getY() / 15.0, pos.getZ() / 15.0) * 0.225;
            if (x * x + z * z <= narrow * ragged * RADIUS * RADIUS && !cover.covers(pos)) found.add(pos.asLong());
        }
        found.sort((a, b) -> Double.compare(BlockPos.of(b).distSqr(middle), BlockPos.of(a).distSqr(middle)));
        return found;
    }

    /** 0.6 - y with a round corner where that would be more than about half of it. */
    private static double narrow(double y) {
        double a = 0.6 - y, b = 0.6, blend = Math.max(0.2 - Math.abs(a - b), 0) / 0.2;
        return Math.min(a, b) - blend * blend * 0.2 / 4;
    }

    private void carve(ServerLevel level) {
        if (this.left == null) {
            this.left = this.plan(level);
            this.share = this.left.size() / CARVING + 1;
        }
        Explosion explosion = new Explosion(level, this, this.getX(), this.getY(), this.getZ(), 10, false, Explosion.BlockInteraction.DESTROY);
        boolean drops = level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS), fires = level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK);
        for (int i = 0; i < this.share && !this.left.isEmpty(); i++) {
            BlockPos pos = BlockPos.of(this.left.removeLong(this.left.size() - 1));
            if (!level.isLoaded(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || !isFragile(level, pos, state) || Breakage.prevent(level, pos)) continue;
            if (drops && state.getFluidState().isEmpty() && this.random.nextFloat() < SHARE_OF_DROPS) level.destroyBlock(pos, true);
            else state.onBlockExploded(level, pos, explosion);
            BlockPos below = pos.below();
            // What it does not reach burns.
            if (fires && this.random.nextFloat() < SHARE_OF_FIRES && level.getBlockState(below).isFaceSturdy(level, below, Direction.UP) && !this.left.contains(below.asLong()) && level.getBlockState(pos).isAir())
                level.setBlockAndUpdate(pos, BaseFireBlock.getState(level, pos));
        }
    }

    private static boolean isFragile(ServerLevel level, BlockPos pos, BlockState state) {
        return !state.is(Content.SURVIVES_MELTDOWNS) && state.getBlock().getExplosionResistance() < TOUGH && state.getDestroySpeed(level, pos) >= 0;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 320 * 320;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
