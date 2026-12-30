package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Soul fire. Players who step into it get skeletons of blazes that fight for them for a while. Whoever comes back gets those again that have fallen, and more time with the others.
 * With fuel there are more of them, but those fall to pieces as soon as the pylon has none any more, or is somewhere where nothing happens.
 */
public final class SoulAura extends Aura {
    private static final int COUNT = 2, FUELED_COUNT = 4;
    /** Ticks until they fall to pieces. */
    public static final int LASTING = 3600, FUELED_LASTING = 7200;
    /** For how many ticks those that are only there because of the fuel can do without that. */
    private static final int GRACE = 10;

    /** When it has burned some fuel for the last time. */
    private long burned = Long.MIN_VALUE / 2;

    public SoulAura(Pylon pylon) {
        super(pylon);
    }

    /** Nobody has to tell it that its pylon is gone, or that nobody is around who could see it: it does not get here any more then. */
    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        if (fueled) this.burned = level.getGameTime();
        return super.work(level, fueled);
    }

    /** Whether there is still something that holds together those that it has only raised because of the fuel. */
    boolean holds(ServerLevel level) {
        return level.getGameTime() - this.burned <= GRACE;
    }

    /** @param only whether it does nothing for anybody but its owner */
    public void setOwner(boolean only) {
        this.setCircle(only ? Friends.Circle.OWNER : Friends.Circle.EVERYONE);
    }

    @Override
    protected void begin(ServerLevel level, Vec3 middle) {
        play(level, middle, Content.BRONZE_CALL.get(), 1, 0.8F);
    }

    @Override
    protected void touch(ServerLevel level, LivingEntity one, boolean fueled, boolean isNew) {
        if (!isNew || !(one instanceof Player player) || level.getDifficulty() == Difficulty.PEACEFUL) return;
        // No matter which aura they come from, or nobody would ever have enough of them.
        List<? extends BoneBlaze> crew = level.getEntities(EntityTypeTest.forClass(BoneBlaze.class), bones -> bones.isAlive() && bones.follows(player));
        int ticks = fueled ? FUELED_LASTING : LASTING, wanted = fueled ? FUELED_COUNT : COUNT, lasting = (int) crew.stream().filter(bones -> !bones.isHeld()).count();
        crew.forEach(bones -> bones.stayFor(ticks));
        // From now on it is this one that they need.
        if (fueled) crew.stream().filter(BoneBlaze::isHeld).forEach(bones -> bones.holdBy(this));
        for (int i = crew.size(); i < wanted; i++) {
            BoneBlaze bones = BoneBlaze.raise(level, player, beside(level, player, i), ticks);
            if (bones == null) continue;
            // As many as there are without fuel stay for their time, whatever happens to the pylon.
            if (lasting++ >= COUNT) bones.holdBy(this);
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, bones.getX(), bones.getY() + 0.1, bones.getZ(), 14, 0.3, 0.1, 0.3, 0.05);
        }
        Vec3 at = Combat.center(player);
        level.sendParticles(ParticleTypes.SOUL, at.x, at.y, at.z, 8, 0.3, 0.5, 0.3, 0.03);
        if (crew.size() < wanted) play(level, at, Content.PRISM_BELL.get(), 1.4F, 1);
        else play(level, at, Content.BRONZE_PLANT.get(), 1, 1.1F);
    }

    /** Some place next to somebody where one can stand, or else where they are. */
    private static Vec3 beside(ServerLevel level, Player player, int turn) {
        for (int i = 0; i < 8; i++) {
            float around = (turn * 2 + i) * Mth.PI / 4 + player.getYRot() * Mth.DEG_TO_RAD;
            for (int down = -1; down < 3; down++) {
                Vec3 at = new Vec3(player.getX() + Mth.cos(around) * 1.6, Mth.floor(player.getY()) - down, player.getZ() + Mth.sin(around) * 1.6);
                BlockPos ground = BlockPos.containing(at).below();
                if (level.getBlockState(ground).isFaceSturdy(level, ground, Direction.UP) && level.noCollision(AABB.ofSize(at.add(0, 1.05, 0), 0.6, 1.9, 0.6))) return at;
            }
        }
        return player.position();
    }

    @Override
    protected ParticleOptions mote(RandomSource random) {
        return random.nextInt(5) == 0 ? ParticleTypes.SOUL : ParticleTypes.SOUL_FIRE_FLAME;
    }
}
