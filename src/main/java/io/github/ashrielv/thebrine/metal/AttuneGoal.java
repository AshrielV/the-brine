package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

import javax.annotation.Nullable;
import java.util.EnumSet;

/** Goes to a plain sign that an invar Flicker of its own side has carved, and puts some of its power into it, each kind in its own way. What that is good for: {@link RunePower}. */
final class AttuneGoal<T extends PathfinderMob & MetalMob> extends Goal {
    /** How far it sees one, from where it reaches it, and how far a tamed one strays from its owner for that. */
    private static final double SIGHT = 9, HIGH = 4, NEAR = 1, FAR = 2.7, BEST = 1.8, LEASH = 9;
    private static final int PATIENCE = 180, SHORTEST = 160, LONGEST = 500;

    private final T mob;
    @Nullable
    private BlockPos rune;
    private int wait, ticks;

    AttuneGoal(T mob) {
        this.mob = mob;
        this.wait = 40 + mob.getRandom().nextInt(80);
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    private boolean isAtLeisure() {
        LivingEntity target = this.mob.getTarget();
        if (target != null && target.isAlive() || this.mob.isPassenger() || this.mob.isVehicle()) return false;
        return !(this.mob instanceof MetalFlicker flicker) || !flicker.isDoused() && !flicker.isBathing();
    }

    /** The sign there, if it is still plain and of our side, or null. */
    @Nullable
    private InvarRune.Origin origin(BlockPos pos) {
        return this.mob.level().getBlockEntity(pos) instanceof InvarRune.Origin origin && this.isOurs(origin) ? origin : null;
    }

    private boolean isOurs(InvarRune.Origin origin) {
        if (origin.metal() != null || origin.isClaimed(this.mob)) return false;
        Bond bond = Bond.of(this.mob);
        return bond == null ? origin.owner() == null : bond.owner().equals(origin.owner());
    }

    /** Whether it may go there. */
    private boolean isAllowed(Vec3 at) {
        Bond bond = Bond.of(this.mob);
        if (bond == null) return this.mob.isWithinRestriction(BlockPos.containing(at));
        return switch (bond.order()) {
            case STAY -> this.isInReach(at);
            case FOLLOW -> Bond.owner(this.mob) instanceof Player owner && owner.position().distanceTo(at) < LEASH;
            default -> this.mob.isWithinRestriction(BlockPos.containing(at));
        };
    }

    private boolean isInReach(Vec3 at) {
        return at.subtract(this.mob.position()).horizontalDistance() < FAR && Math.abs(at.y - this.mob.getEyeY()) < HIGH && this.sees(at);
    }

    private boolean sees(Vec3 at) {
        return this.mob.level().clip(new ClipContext(this.mob.getEyePosition(), at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.mob)).getType() == HitResult.Type.MISS;
    }

    /** A little in front of the sign. */
    private static Vec3 front(InvarRune.Origin origin) {
        Direction face = origin.getBlockState().getValue(InvarRune.FACING);
        return Vec3.atLowerCornerOf(origin.getBlockPos()).add(InvarRune.middle(face)).add(Vec3.atLowerCornerOf(face.getNormal()).scale(0.12));
    }

    @Nullable
    private BlockPos search() {
        ServerLevel level = (ServerLevel) this.mob.level();
        Vec3 here = this.mob.position();
        BlockPos best = null;
        double least = SIGHT;
        for (int x = SectionPos.posToSectionCoord(here.x - SIGHT); x <= SectionPos.posToSectionCoord(here.x + SIGHT); x++) {
            for (int z = SectionPos.posToSectionCoord(here.z - SIGHT); z <= SectionPos.posToSectionCoord(here.z + SIGHT); z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (BlockEntity entity : chunk.getBlockEntities().values()) {
                    if (!(entity instanceof InvarRune.Origin origin) || !this.isOurs(origin)) continue;
                    Vec3 at = front(origin);
                    double far = at.distanceTo(here);
                    if (far >= least || Math.abs(at.y - here.y) > HIGH || !this.isAllowed(at)) continue;
                    least = far;
                    best = origin.getBlockPos();
                }
            }
        }
        return best;
    }

    @Override
    public boolean canUse() {
        if (--this.wait > 0) return false;
        this.wait = this.adjustedTickDelay(30);
        // Invar has put into it what it has already, and the bones are not here for that.
        if (this.mob instanceof InvarFlicker || this.mob instanceof BoneBlaze || !this.isAtLeisure() || !this.mob.moves().idle() || !EventHooks.canEntityGrief(this.mob.level(), this.mob)) return false;
        this.rune = this.search();
        return this.rune != null;
    }

    @Override
    public boolean canContinueToUse() {
        if (this.rune == null || !this.isAtLeisure() || this.ticks > PATIENCE) return false;
        return this.mob.moves().is(Move.ATTUNE) || this.origin(this.rune) != null;
    }

    @Override
    public void start() {
        this.ticks = 0;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        // Whether to go on is only asked every other tick.
        if (this.rune == null || !(this.mob.level().getBlockEntity(this.rune) instanceof InvarRune.Origin origin)) {
            this.rune = null;
            return;
        }
        Vec3 at = front(origin), away = this.mob.position().subtract(at).multiply(1, 0, 1);
        this.mob.getLookControl().setLookAt(at.x, at.y, at.z, 30, 80);
        if (this.mob.moves().is(Move.ATTUNE)) {
            this.perform((ServerLevel) this.mob.level(), origin, at, this.mob.moves().ticks());
            return;
        }
        this.ticks++;
        origin.claim(this.mob);
        double far = away.horizontalDistance();
        if (far < FAR && far > NEAR && this.isInReach(at) || Bond.stays(this.mob)) {
            this.mob.getNavigation().stop();
            if (this.mob.moves().idle()) this.mob.moves().start(Move.ATTUNE);
        } else if (far <= NEAR) {
            // Right on top of it there is not much to see.
            Vec3 out = far > 0.1 ? away.scale(1 / far) : Vec3.directionFromRotation(0, this.mob.yBodyRot).scale(-1);
            this.mob.getNavigation().stop();
            this.mob.glide(out, 0.7);
        } else if (this.ticks % 10 == 1) {
            Vec3 stand = at.add(away.scale(BEST / far));
            BlockPos ground = BlockPos.containing(stand.x, at.y, stand.z);
            for (int down = 0; down < 4 && this.mob.level().getBlockState(ground.below()).getCollisionShape(this.mob.level(), ground.below()).isEmpty(); down++) ground = ground.below();
            // Not just to the block next to that, which is what it would do otherwise.
            this.mob.getNavigation().moveTo(this.mob.getNavigation().createPath(stand.x, ground.getY(), stand.z, 0), 0.9);
        }
    }

    private void perform(ServerLevel level, InvarRune.Origin origin, Vec3 at, int ticks) {
        this.mob.getNavigation().stop();
        Vec3 way = at.subtract(this.mob.position());
        this.mob.setYRot(Mth.approachDegrees(this.mob.getYRot(), (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90, 18));
        this.mob.yBodyRot = this.mob.getYRot();
        origin.claim(this.mob);
        this.sing(ticks);
        Metal metal = this.mob.metal();
        if (ticks == Attune.ACT) {
            if (metal == Metal.ELECTRUM) Arc.strike(level, this.mob.getEyePosition().add(at.subtract(this.mob.getEyePosition()).normalize().scale(0.6)), at, 1, 4, 5);
            // It flies over there by itself.
            for (int i = 0; i < 16; i++) {
                Vec3 from = this.mob.getEyePosition().add(this.mob.getRandom().nextGaussian() * 0.2, -0.1 + this.mob.getRandom().nextGaussian() * 0.15, this.mob.getRandom().nextGaussian() * 0.2), to = at.subtract(from);
                level.sendParticles(i % 4 == 0 ? Glint.spark(metal, 0.8F) : Glint.glow(metal, 0.6F), from.x, from.y, from.z, 0, to.x, to.y, to.z, 0.13 + this.mob.getRandom().nextDouble() * 0.06);
            }
        }
        if (ticks == Attune.LIT && this.isOurs(origin)) InvarRune.attune(level, origin.getBlockPos(), metal);
        if (ticks >= Attune.END) this.rune = null;
    }

    private void sing(int ticks) {
        for (Attune.Note note : Attune.of(this.mob.metal())) if (note.at() == ticks) this.mob.playSound(note.sound().get(), note.volume(), note.pitch());
    }

    @Override
    public void stop() {
        this.rune = null;
        this.wait = this.adjustedTickDelay(SHORTEST + this.mob.getRandom().nextInt(LONGEST - SHORTEST));
        this.mob.getNavigation().stop();
        if (this.mob.moves().is(Move.ATTUNE)) this.mob.moves().end();
    }
}
