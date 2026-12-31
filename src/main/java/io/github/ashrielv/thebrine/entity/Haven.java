package io.github.ashrielv.thebrine.entity;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.entity.Brine.Move;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ConduitBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** A conduit that is on makes a brine happy. It dances for it, stays from then on, and keeps monsters away from there until somebody breaks it. */
public final class Haven {
    /** How far away it notices a conduit, and how close it gets to dance. */
    private static final double SIGHT = 32, CLOSE = 5.5;
    /** How far from the conduit it goes for monsters, and how far it follows them. */
    private static final double RANGE = 16, LEASH = 28;
    private static final int CHECK_INTERVAL = 10, SEARCH_INTERVAL = 40;
    /** Ticks that it tries to get to one, and that it needs before it looks for the next one. */
    private static final int PATIENCE = 600, REST = 600;
    /** A conduit that has just been loaded needs so many ticks to find out whether it is on. */
    private static final int WAKING = 45;

    private final Brine brine;
    /** One that it has found, but not danced for yet. */
    @Nullable
    private BlockPos found;
    @Nullable
    private BlockPos home;
    private int seeking, rest;

    Haven(Brine brine) {
        this.brine = brine;
    }

    /** Where it stays, or null. */
    @Nullable
    public BlockPos home() {
        return this.home;
    }

    public boolean isSettled() {
        return this.home != null;
    }

    /** The conduit that it has to do with right now: on its way there, or while it dances. */
    @Nullable
    public BlockPos found() {
        return this.found;
    }

    void tick(ServerLevel level) {
        if (this.rest > 0) this.rest--;
        if (this.brine.tickCount % CHECK_INTERVAL != 0) return;
        if (this.home != null) this.keep(level, this.home);
        else if (!this.brine.isFree()) this.found = null;
        else if (this.found == null) this.search(level);
        else if (!isOn(level, this.found) || (this.seeking += CHECK_INTERVAL) > PATIENCE) this.giveUp();
    }

    private void giveUp() {
        this.found = null;
        this.rest = REST;
        if (this.brine.getMove() == Move.DANCE) this.brine.setMove(Move.NONE);
    }

    private void search(ServerLevel level) {
        if (this.rest > 0 || this.brine.tickCount % SEARCH_INTERVAL != 0 || !this.brine.isInWaterOrBubble()) return;
        ChunkPos first = new ChunkPos(BlockPos.containing(this.brine.getX() - SIGHT, 0, this.brine.getZ() - SIGHT)), last = new ChunkPos(BlockPos.containing(this.brine.getX() + SIGHT, 0, this.brine.getZ() + SIGHT));
        double best = SIGHT * SIGHT;
        for (int x = first.x; x <= last.x; x++) for (int z = first.z; z <= last.z; z++) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
            if (chunk == null) continue;
            for (BlockEntity entity : chunk.getBlockEntities().values()) {
                double distance = entity.getBlockPos().distToCenterSqr(this.brine.position());
                if (!(entity instanceof ConduitBlockEntity conduit) || !conduit.isActive() || distance >= best) continue;
                best = distance;
                this.found = entity.getBlockPos();
            }
        }
        this.seeking = 0;
    }

    private static boolean isOn(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof ConduitBlockEntity conduit && (conduit.isActive() || conduit.tickCount < WAKING);
    }

    /** Whether it is close enough to dance. */
    public boolean isThere() {
        return this.found != null && this.found.distToCenterSqr(this.brine.getEyePosition()) < CLOSE * CLOSE;
    }

    public void dance() {
        this.brine.setMove(Move.DANCE);
        this.brine.playSound(Content.BRINE_HAPPY.get(), 1.5F, 1);
    }

    /** It has danced to the end. */
    void settle(ServerLevel level) {
        if (this.found == null) return;
        this.home = this.found;
        this.found = null;
        level.sendParticles(ParticleTypes.HEART, this.brine.getX(), this.brine.getY(1) + 0.35, this.brine.getZ(), 6, 0.35, 0.2, 0.35, 0);
    }

    private void keep(ServerLevel level, BlockPos home) {
        if (!level.isLoaded(home)) return;
        if (!isOn(level, home)) {
            this.lose();
            return;
        }
        LivingEntity target = this.brine.getTarget();
        if (target instanceof Enemy && home.distToCenterSqr(target.position()) > LEASH * LEASH) this.brine.setTarget(null);
        if (this.brine.getTarget() == null && this.brine.isFree()) this.brine.setTarget(this.intruder(level, home));
    }

    @Nullable
    private LivingEntity intruder(ServerLevel level, BlockPos home) {
        List<LivingEntity> all = level.getEntitiesOfClass(LivingEntity.class, new AABB(home).inflate(RANGE), this::isUnwelcome);
        return level.getNearestEntity(all, TargetingConditions.forCombat().ignoreInvisibilityTesting(), this.brine, this.brine.getX(), this.brine.getY(), this.brine.getZ());
    }

    /** Monsters, but not those that belong to somebody or have no quarrel with anyone. */
    private boolean isUnwelcome(LivingEntity mob) {
        if (!(mob instanceof Enemy) || mob instanceof NeutralMob neutral && !neutral.isAngry() || Bond.of(mob) != null || mob instanceof OwnableEntity pet && pet.getOwnerUUID() != null) return false;
        return this.brine.canAttack(mob) && !this.brine.isAlliedTo(mob);
    }

    /** It hangs its head, and sets off into the ocean again. It holds that against nobody. */
    private void lose() {
        this.home = null;
        this.rest = REST;
        this.brine.getNavigation().stop();
        this.brine.playSound(Content.BRINE_SAD.get(), 1.5F, 1);
        if (this.brine.getTarget() == null) this.brine.setMove(Move.MOPE);
    }

    void save(CompoundTag tag) {
        if (this.home != null) tag.putLong("Conduit", this.home.asLong());
    }

    void load(CompoundTag tag) {
        this.home = tag.contains("Conduit") ? BlockPos.of(tag.getLong("Conduit")) : null;
    }
}
