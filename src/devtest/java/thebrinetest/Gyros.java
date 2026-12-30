package thebrinetest;

import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.github.ashrielv.thebrine.compat.create.GyroNotes;
import io.github.ashrielv.thebrine.compat.create.TargetMode;
import io.github.ashrielv.thebrine.metal.LeadTurret;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.pet.BlazePylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WeightedPressurePlateBlock;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/** Only with Create and Sable. Five ships that hang in the air: one with a pylon that waits, one with one that whirls, one with four of them, one with one that has fuel, and one with one below it. All but the first come back when they have been turned over. */
final class Gyros {
    private static final int FAR = 10;

    private Gyros() {
    }

    static void run(GameTestHelper helper) {
        Sea sea = CreateTests.Inside.sea(helper, 50, 24);
        ServerPlayer player = sea.player(0, Sea.YARD, 20);
        BlockPos[] first = new BlockPos[5], ship = new BlockPos[5];
        for (int i = 0; i < 5; i++) {
            first[i] = CreateTests.Inside.at(sea, (i - 1) * FAR - 14, -3).above(8);
            for (int x = 0; x < 7; x++) for (int z = 0; z < 7; z++) sea.level.setBlockAndUpdate(first[i].offset(x, 0, z), (x % 6 == 1 && z % 6 == 1 || x == 5 && z == 5 || x == 1 && z == 5 || x == 5 && z == 1 ? Blocks.REDSTONE_BLOCK : Blocks.IRON_BLOCK).defaultBlockState());
            if (i == 4) PylonTests.useOn(player, CreateTests.Inside.packed(sea, player, Metal.LEAD), first[i].offset(1, 0, 1), Direction.DOWN);
            else for (int j = 0; j < (i == 2 ? 4 : 1); j++) PylonTests.place(player, CreateTests.Inside.packed(sea, player, Metal.LEAD), first[i].offset(j % 2 * 4 + 1, 0, j / 2 * 4 + 1));
        }
        Vec3 around = Vec3.atCenterOf(first[1]);
        double[] mass = new double[5];
        sea.run(460, tick -> {
            if (tick == 2) Wrecks.scrap(sea.level, around, 60);
            if (tick < 12) return false;
            if (tick == 12) {
                for (int i = 0; i < 5; i++) {
                    ship[i] = CreateTests.Inside.assemble(sea, first[i].below(), first[i].offset(6, 1, 6)).above();
                    if (i > 0) for (int j = 0; j < (i == 2 ? 4 : 1); j++) CreateTests.Inside.set(sea, i == 4 ? ship[4].offset(1, -1, 1) : pylon(ship[i], j), TargetMode.ALWAYS);
                }
                CreateTests.Inside.fill(sea, pylon(ship[3], 0), CreateTests.Inside.molten("lead"), 1000);
                return false;
            }
            for (int i = 0; i < 5; i++) {
                ServerSubLevel one = of(sea, ship[i]);
                RigidBodyHandle handle = RigidBodyHandle.of(one);
                // Nothing falls here, and nothing turns yet.
                Vector3d fall = handle.getLinearVelocity(new Vector3d()).negate(), spin = handle.getAngularVelocity(new Vector3d()).negate();
                handle.addLinearAndAngularVelocity(fall, tick < 150 ? spin : tick == 150 ? spin.add(0.5, 0.5, 0) : tick > 195 && tick < 220 ? spin.add(2, 0, 0.3) : tick == 220 ? spin : new Vector3d());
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
            double[] up = new double[5];
            for (int i = 0; i < 5; i++) up[i] = of(sea, ship[i]).logicalPose().transformNormal(new Vector3d(0, 1, 0)).y;
            DevTest.LOG.info("GYRO points up {}", up);
            if (tick == 221) for (int i = 0; i < 5; i++) helper.assertTrue(up[i] < 0, "not turned over: " + up[i]);
            if (tick == 431) for (int i = 0; i < 5; i++) helper.assertTrue(i == 0 ? up[i] < 0.5 : up[i] > 0.98, i + " points up " + up[i]);
            if (tick == 431) return true;
            if (tick != 191) return false;
            helper.assertTrue(CreateTests.Inside.working(sea, pylon(ship[3], 0)).pylon().isFueled() && tilt[3] < tilt[1] * 0.7 && turn[3] > turn[0] * 0.8, "fuel makes no difference");
            helper.assertTrue(tilt[1] < tilt[0] * 0.7 && tilt[2] < tilt[1] && turn[1] > turn[0] * 0.8 && turn[2] > turn[0] * 0.8, "not steady");
            return false;
        });
    }

    static void steer(GameTestHelper helper) {
        Sea sea = CreateTests.Inside.sea(helper, 56, 34);
        ServerPlayer player = sea.player(0, Sea.YARD, 30);
        int count = 7;
        BlockPos[] first = new BlockPos[count], ship = new BlockPos[count];
        // Those on a wall are a block higher. Their base is in the south.
        java.util.function.IntFunction<BlockPos> on = i -> i == 4 || i == 6 ? new BlockPos(3, 2, 3) : new BlockPos(3, 1, 3);
        for (int i = 0; i < count; i++) {
            first[i] = CreateTests.Inside.at(sea, i % 4 * 13 - 23, i / 4 * 15 - 12).above(12);
            for (int x = 0; x < 7; x++) for (int z = 0; z < 7; z++) sea.level.setBlockAndUpdate(first[i].offset(x, 0, z), Blocks.IRON_BLOCK.defaultBlockState());
            net.minecraft.world.item.ItemStack packed = CreateTests.Inside.packed(sea, player, Metal.LEAD);
            if (i == 4 || i == 6) {
                for (int y = 1; y < 3; y++) sea.level.setBlockAndUpdate(first[i].offset(3, y, 4), Blocks.IRON_BLOCK.defaultBlockState());
                PylonTests.useOn(player, packed, first[i].offset(3, 2, 4), Direction.NORTH);
            } else {
                PylonTests.place(player, packed, first[i].offset(3, 0, 3));
                BlockPos pos = first[i].offset(on.apply(i));
                sea.level.setBlockAndUpdate(pos, sea.level.getBlockState(pos).setValue(BlazePylon.FACING, i == 2 ? Direction.SOUTH : Direction.NORTH));
            }
        }
        double[] early = new double[count];
        sea.run(560, tick -> {
            if (tick < 12) return false;
            if (tick == 12) {
                for (int i = 0; i < count; i++) {
                    ship[i] = CreateTests.Inside.assemble(sea, first[i], first[i].offset(6, 3, 6));
                    CreateTests.Inside.set(sea, ship[i].offset(on.apply(i)), TargetMode.ALWAYS);
                }
                return false;
            }
            LeadTurret[] turrets = new LeadTurret[count];
            double[] east = new double[count], up = new double[count], turn = new double[count], drift = new double[count];
            for (int i = 0; i < count; i++) {
                ServerSubLevel one = of(sea, ship[i]);
                RigidBodyHandle handle = RigidBodyHandle.of(one);
                Vector3d fall = handle.getLinearVelocity(new Vector3d()).negate(), spin = handle.getAngularVelocity(new Vector3d());
                // The second one has turned west in the meantime.
                handle.addLinearAndAngularVelocity(fall, tick < 60 ? new Vector3d(spin).negate().add(0, i == 1 && tick >= 20 ? Math.PI / 4 : 0, 0) : new Vector3d());
                turrets[i] = (LeadTurret) CreateTests.Inside.working(sea, ship[i].offset(on.apply(i))).pylon().job();
                east[i] = one.logicalPose().transformNormal(i == 2 ? new Vector3d(0, 0, 1) : new Vector3d(0, 0, -1)).x;
                up[i] = one.logicalPose().transformNormal(new Vector3d(0, 1, 0)).y;
                turn[i] = spin.y;
                drift[i] = turrets[i].spinner().drift();
            }
            if (tick == 60) {
                helper.assertTrue(of(sea, ship[1]).logicalPose().transformNormal(new Vector3d(0, 0, -1)).x < -0.95, "has not turned west");
                for (int i = 0; i < count; i++) {
                    BlockPos pos = ship[i].offset(on.apply(i));
                    if (i == 4 || i == 6) sea.level.setBlockAndUpdate(pos.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                    else if (i == 5) sea.level.setBlock(pos.east(), Blocks.LIGHT_WEIGHTED_PRESSURE_PLATE.defaultBlockState().setValue(WeightedPressurePlateBlock.POWER, 1), 18);
                    else sea.level.setBlockAndUpdate(pos.east(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                    // With a signal from the base the sides do not count, neither on the floor nor on a wall.
                    if (i == 6) sea.level.setBlockAndUpdate(pos.south(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                    if (i == 3) sea.level.setBlockAndUpdate(pos.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                }
            }
            if (tick % 20 == 0 || tick > 300 && tick < 306) DevTest.LOG.info("STEER {}: face east {}, up {}, turns {}, rods {}", tick, east, up, turn, drift);
            // Somebody tips the axis of the last one, which lies flat on its wall, and rolls the ship around it.
            Vector3d axis = of(sea, ship[6]).logicalPose().transformNormal(new Vector3d(0, 0, -1));
            if (tick >= 102 && tick < 112) RigidBodyHandle.of(of(sea, ship[6])).addLinearAndAngularVelocity(new Vector3d(), RigidBodyHandle.of(of(sea, ship[6])).getAngularVelocity(new Vector3d()).negate().add(1.2, 0, 0.6));
            if (tick >= 112 && tick % 20 == 0 && tick <= 300 || tick == 112) DevTest.LOG.info("STEER {}: axis on the wall points {}, up {}", tick, axis, up[6]);
            if (tick == 112) helper.assertTrue(Math.abs(axis.y) > 0.3, "is not tipped: " + axis);
            if (tick == 300) helper.assertTrue(Math.abs(axis.y) < 0.03 && axis.z < -0.99 && turrets[6].toward() == null, "does not level its axis: " + axis);
            if (tick == 75) System.arraycopy(east, 0, early, 0, count);
            if (tick == 100) {
                for (int i = 0; i < count; i++) helper.assertTrue(turrets[i].toward() == (i == 3 || i == 6 ? null : i == 4 ? Direction.DOWN : Direction.EAST), i + " wants to face " + turrets[i].toward());
                helper.assertTrue(GyroNotes.lines(turrets[4]).get(1).getContents() instanceof TranslatableContents text && text.getKey().equals("the_brine.gyroscope.down") && GyroNotes.lines(turrets[3]).isEmpty() && GyroNotes.lines(turrets[6]).isEmpty(), "says something else");
                helper.assertTrue(early[0] > early[5] * 1.5, "a weak signal is as good: " + early[5]);
                // Seen from above the first one turns clockwise, and its rods go the other way. The third one turns counterclockwise.
                helper.assertTrue(drift[0] < 0 && drift[2] > 0, "rods whirl the same way as the ship");
            }
            if (tick == 300) {
                for (int i = 0; i < count; i++) helper.assertTrue(i == 6 || (i == 4 ? up[i] < -0.98 : up[i] > 0.98), i + " points up " + up[i]);
                for (int i = 0; i < 3; i++) helper.assertTrue(east[i] > 0.98, i + " points east " + east[i]);
                helper.assertTrue(Math.abs(east[3]) < 0.1 && Math.abs(east[6]) < 0.1, "turns though it should only hold");
                BlockPos pos = ship[0].offset(on.apply(0));
                sea.level.removeBlock(pos.east(), false);
                sea.level.setBlockAndUpdate(pos.west(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            }
            // The force is there at once, while the rods take their time.
            if (tick == 304) helper.assertTrue(Math.abs(turn[0]) > 0.05, "takes a while");
            if (tick == 304) early[0] = drift[0];
            if (tick == 312) helper.assertTrue(Math.abs(drift[0]) > 0.4, "rods turn at once");
            if (tick < 540) return false;
            helper.assertTrue(east[0] < -0.98, "points east " + east[0]);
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
