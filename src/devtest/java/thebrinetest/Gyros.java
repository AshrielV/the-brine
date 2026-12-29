package thebrinetest;

import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.github.ashrielv.thebrine.compat.create.TargetMode;
import io.github.ashrielv.thebrine.metal.LeadTurret;
import io.github.ashrielv.thebrine.metal.Metal;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/** Only with Create and Sable. Four ships that hang in the air: one with a pylon that waits, one with one that whirls, one with four of them, and one with one that has fuel. */
final class Gyros {
    private static final int FAR = 10;

    private Gyros() {
    }

    static void run(GameTestHelper helper) {
        Sea sea = CreateTests.Inside.sea(helper, 50, 24);
        ServerPlayer player = sea.player(0, Sea.YARD, 20);
        BlockPos[] first = new BlockPos[4], ship = new BlockPos[4];
        for (int i = 0; i < 4; i++) {
            first[i] = CreateTests.Inside.at(sea, (i - 1) * FAR - 8, -3).above(8);
            for (int x = 0; x < 7; x++) for (int z = 0; z < 7; z++) sea.level.setBlockAndUpdate(first[i].offset(x, 0, z), (x % 6 == 1 && z % 6 == 1 || x == 5 && z == 5 || x == 1 && z == 5 || x == 5 && z == 1 ? Blocks.REDSTONE_BLOCK : Blocks.OAK_PLANKS).defaultBlockState());
            for (int j = 0; j < (i == 2 ? 4 : 1); j++) PylonTests.place(player, CreateTests.Inside.packed(sea, player, Metal.LEAD), first[i].offset(j % 2 * 4 + 1, 0, j / 2 * 4 + 1));
        }
        Vec3 around = Vec3.atCenterOf(first[1]);
        double[] mass = new double[4];
        sea.run(400, tick -> {
            if (tick == 2) Wrecks.scrap(sea.level, around, 60);
            if (tick < 12) return false;
            if (tick == 12) {
                for (int i = 0; i < 4; i++) {
                    ship[i] = CreateTests.Inside.assemble(sea, first[i], first[i].offset(6, 1, 6));
                    if (i > 0) for (int j = 0; j < (i == 2 ? 4 : 1); j++) CreateTests.Inside.set(sea, pylon(ship[i], j), TargetMode.ALWAYS);
                }
                CreateTests.Inside.fill(sea, pylon(ship[3], 0), CreateTests.Inside.molten("lead"), 1000);
                return false;
            }
            for (int i = 0; i < 4; i++) {
                ServerSubLevel one = of(sea, ship[i]);
                RigidBodyHandle handle = RigidBodyHandle.of(one);
                // Nothing falls here, and nothing turns yet.
                Vector3d fall = handle.getLinearVelocity(new Vector3d()).negate(), spin = handle.getAngularVelocity(new Vector3d()).negate();
                handle.addLinearAndAngularVelocity(fall, tick < 150 ? spin : tick == 150 ? spin.add(0.5, 0.5, 0) : new Vector3d());
                mass[i] = one.getMassTracker().getMass();
            }
            if (tick == 150) helper.assertTrue(((LeadTurret) CreateTests.Inside.working(sea, pylon(ship[1], 0)).pylon().job()).spinner().pace() == 1 && ((LeadTurret) CreateTests.Inside.working(sea, pylon(ship[0], 0)).pylon().job()).spinner().pace() == 0, "does not whirl");
            if (tick < 151 || (tick - 151) % 10 != 0) return false;
            double[] tilt = new double[4], turn = new double[4];
            for (int i = 0; i < 4; i++) {
                ServerSubLevel one = of(sea, ship[i]);
                Vector3d spin = one.logicalPose().transformNormalInverse(RigidBodyHandle.of(one).getAngularVelocity(new Vector3d()));
                tilt[i] = Math.hypot(spin.x, spin.z);
                turn[i] = Math.abs(spin.y);
            }
            DevTest.LOG.info("GYRO after {}: tilt {} turn {} mass {} inertia {}", tick - 150, tilt, turn, mass, of(sea, ship[0]).getMassTracker().getInertiaTensor().m00());
            if (tick < 191) return false;
            helper.assertTrue(CreateTests.Inside.working(sea, pylon(ship[3], 0)).pylon().isFueled() && tilt[3] < tilt[1] * 0.7 && turn[3] > turn[0] * 0.8, "fuel makes no difference");
            helper.assertTrue(tilt[1] < tilt[0] * 0.7 && tilt[2] < tilt[1] && turn[1] > turn[0] * 0.8 && turn[2] > turn[0] * 0.8, "not steady");
            return true;
        });
    }

    private static BlockPos pylon(BlockPos start, int which) {
        return start.offset(which % 2 * 4 + 1, 1, which / 2 * 4 + 1);
    }

    private static ServerSubLevel of(Sea sea, BlockPos pos) {
        return (ServerSubLevel) SableCompanion.INSTANCE.getContaining(sea.level, pos);
    }
}
