package thebrinetest;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.fan.EncasedFanBlock;
import com.simibubi.create.content.kinetics.fan.NozzleBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.github.ashrielv.thebrine.compat.Air;
import io.github.ashrielv.thebrine.compat.create.BlowMode;
import io.github.ashrielv.thebrine.metal.AluminumBlaze;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;

import static thebrinetest.Sea.YARD;

/** The pylon of an aluminum blaze, which is a nozzle on a fast fan. */
@GameTestHolder("the_brine_hearth")
@PrefixGameTestTemplate(false)
public final class WindTests {
    private WindTests() {
    }

    @GameTest(template = "pad", timeoutTicks = 600)
    public static void windPushes(GameTestHelper helper) {
        Inside.pushes(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 700)
    public static void windCarries(GameTestHelper helper) {
        Inside.carries(helper);
    }

    /** A weak signal makes a weak wind, and far up there is no air. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void windDependsOnSignal(GameTestHelper helper) {
        Inside.weak(helper);
    }

    /** An aluminum blaze needs air to fly. */
    @GameTest(template = "pad", timeoutTicks = 300)
    public static void needsAir(GameTestHelper helper) {
        if (ModList.get().isLoaded("sable")) Inside.air(helper);
        else helper.succeed();
    }

    private static final class Inside {
        static void air(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 55, 12);
            AluminumBlaze[] blazes = new AluminumBlaze[3];
            double[] heights = {YARD, 300 - sea.origin.y, 1500 - sea.origin.y}, damage = new double[3], pace = new double[3];
            for (int i = 0; i < 3; i++) blazes[i] = (AluminumBlaze) MetalTests.blaze(sea, Metal.ALUMINUM, i * 3, 0);
            sea.run(200, tick -> {
                if (tick == 2) for (int i = 1; i < 3; i++) blazes[i].setPos(sea.origin.add(i * 3, heights[i], 0));
                if (tick < 40) return false;
                for (int i = 0; i < 3; i++) {
                    damage[i] = blazes[i].getAttributeValue(Attributes.ATTACK_DAMAGE);
                    pace[i] = blazes[i].getY() - blazes[i].yo;
                }
                DevTest.LOG.info("WIND air {} {} {}, damage {}, falls {}, fallen {}", blazes[0].air(), blazes[1].air(), blazes[2].air(), damage, pace, blazes[2].fallen(1));
                helper.assertTrue(!blazes[0].isGrounded() && !blazes[1].isGrounded() && blazes[2].isGrounded(), "wrong air");
                helper.assertTrue(Math.abs(damage[1] / damage[0] - blazes[1].air() / blazes[0].air()) < 0.05 && damage[2] == 0, "hits as hard as ever");
                helper.assertTrue(pace[2] < -0.25 && pace[1] > -0.12 && blazes[2].fallen(1) == 1, "does not fall: " + pace[2]);
                return true;
            });
        }

        static void weak(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 52, 60);
            ServerPlayer player = sea.player(0, YARD, 50);
            int[] signals = {1, 5, 15};
            Mob[] mobs = new Mob[3];
            double[] pace = new double[3], most = new double[3];
            for (int i = 0; i < 3; i++) {
                BlockPos pos = CreateTests.Inside.pylon(sea, player, Metal.ALUMINUM, i * 45 - 45, 0);
                CreateTests.Inside.signal(sea, pos, false);
                int length = 16 - signals[i];
                for (int j = length; j > 0; j--) sea.level.setBlockAndUpdate(pos.south(j), Blocks.REDSTONE_WIRE.defaultBlockState());
                sea.level.setBlockAndUpdate(pos.south(length + 1), Blocks.REDSTONE_BLOCK.defaultBlockState());
            }
            sea.run(200, tick -> {
                if (tick == 20) for (int i = 0; i < 3; i++) {
                    mobs[i] = sea.still(EntityType.PIG, i * 45 - 45, YARD, -4);
                    loose(mobs[i]);
                }
                if (tick > 20) for (int i = 0; i < 3; i++) {
                    pace[i] = mobs[i].getDeltaMovement().horizontalDistance();
                    if (tick < 30) most[i] = Math.max(most[i], pace[i]);
                }
                if (tick < 60) return false;
                double[] air = {pressure(sea, 0), pressure(sea, 300), pressure(sea, 1000), pressure(sea, 100000)};
                DevTest.LOG.info("WIND of {}: {}, air {}", signals, most, air);
                helper.assertTrue(most[0] > 0 && most[0] < most[1] && most[1] < most[2] * 0.6, "the signal makes no difference");
                if (ModList.get().isLoaded("sable")) helper.assertTrue(air[0] > 0.8 && air[1] < air[0] && air[3] == 0, "there is air everywhere");
                else helper.assertTrue(air[3] == 1, "no air without Sable");
                return true;
            });
        }

        static double pressure(Sea sea, double y) {
            return Air.pressure(sea.level, new Vec3(sea.origin.x, y, sea.origin.z));
        }

        static double away(Sea sea, Mob mob) {
            return mob.position().distanceTo(sea.origin.add(0.5, YARD, 0.5));
        }

        /** The wind can move it, but it does not walk by itself. */
        static void loose(Mob mob) {
            mob.setNoAi(false);
            mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        }

        static void pushes(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 16, 46);
            ServerPlayer player = sea.player(0, YARD, 40);
            BlockPos pos = CreateTests.Inside.pylon(sea, player, Metal.ALUMINUM, 0, 0);
            Mob[] mobs = {null, null, null};
            double[] far = {0, 0, 0};
            sea.run(500, tick -> {
                if (tick == 20) {
                    mobs[0] = sea.still(EntityType.PIG, 4, YARD, 0);
                    mobs[1] = sea.still(EntityType.PIG, 0, YARD, 14);
                    for (int i = 0; i < 2; i++) loose(mobs[i]);
                }
                if (tick > 20) for (int i = 0; i < 3; i++) if (mobs[i] != null) far[i] = away(sea, mobs[i]);
                if (tick == 100) {
                    DevTest.LOG.info("WIND pushes to {}, the other one is at {}", far[0], far[1]);
                    helper.assertTrue(far[0] > 14 && far[0] < 30 && far[1] < 20, "pushed to " + far[0] + ", " + far[1]);
                    CreateTests.Inside.set(sea, pos, BlowMode.PULL);
                    mobs[0].discard();
                    mobs[1].discard();
                    mobs[2] = sea.still(EntityType.PIG, 0, YARD, 8);
                    loose(mobs[2]);
                }
                if (tick == 180) {
                    DevTest.LOG.info("WIND pulls to {}", far[2]);
                    helper.assertTrue(far[2] < 4, "pulled to " + far[2]);
                    mobs[2].moveTo(sea.origin.add(0, YARD, 24));
                    CreateTests.Inside.fill(sea, pos, CreateTests.Inside.molten("aluminum"), 1000);
                }
                if (tick == 290) {
                    DevTest.LOG.info("WIND pulls with fuel to {}", far[2]);
                    helper.assertTrue(far[2] < 6, "pulled with fuel to " + far[2]);
                    CreateTests.Inside.signal(sea, pos, false);
                }
                if (tick == 300) {
                    mobs[2].setDeltaMovement(0, 0, 0);
                    mobs[2].moveTo(sea.origin.add(0, YARD, 7));
                }
                if (tick < 340) return false;
                helper.assertTrue(far[2] > 3, "still pulls");
                return true;
            });
        }

        /** Four rafts side by side: with a pylon below, with a pylon that has fuel, with a nozzle, and with nothing. */
        static void carries(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 17, 70);
            ServerPlayer player = sea.player(0, YARD, 60);
            BlockPos[] first = new BlockPos[4], ship = new BlockPos[4];
            for (int i = 0; i < 4; i++) {
                first[i] = CreateTests.Inside.at(sea, i * 36 - 56, -3).above(3);
                for (int x = 2; x < 5; x++) for (int z = 2; z < 5; z++) sea.level.setBlockAndUpdate(first[i].offset(x, 2, z), Blocks.OAK_PLANKS.defaultBlockState());
                BlockPos middle = first[i].offset(3, 0, 3);
                sea.level.setBlockAndUpdate(middle.above(3), Blocks.REDSTONE_BLOCK.defaultBlockState());
                if (i < 2) {
                    sea.level.setBlockAndUpdate(middle.above(2), Blocks.REDSTONE_BLOCK.defaultBlockState());
                    PylonTests.useOn(player, CreateTests.Inside.packed(sea, player, Metal.ALUMINUM), middle.above(2), Direction.DOWN);
                    helper.assertTrue(Pylon.at(sea.level, middle.above()) != null, "no pylon");
                } else if (i == 2) {
                    sea.level.setBlockAndUpdate(middle.above(2), AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING, Direction.DOWN));
                    sea.level.setBlockAndUpdate(middle.above(), AllBlocks.ENCASED_FAN.getDefaultState().setValue(EncasedFanBlock.FACING, Direction.DOWN));
                    sea.level.setBlockAndUpdate(middle, AllBlocks.NOZZLE.getDefaultState().setValue(NozzleBlock.FACING, Direction.DOWN));
                }
            }
            double[] sum = new double[4], lift = new double[4], gain = new double[4];
            int[] count = new int[4];
            sea.run(600, tick -> {
                if (tick == 3) {
                    int speed = 256;
                    ((SmartBlockEntity) sea.level.getBlockEntity(first[2].offset(3, 2, 3))).getBehaviour(ScrollValueBehaviour.TYPE).setValue(speed);
                }
                if (tick == 12) for (int i = 0; i < 4; i++) ship[i] = CreateTests.Inside.assemble(sea, first[i], first[i].offset(6, 3, 6));
                if (tick < 14) return false;
                if (tick == 14) for (BlockPos pos : BlockPos.betweenClosed(ship[1].offset(-9, -9, -9), ship[1].offset(9, 9, 9))) if (Pylon.at(sea.level, pos) != null) CreateTests.Inside.fuel(sea, pos.immutable(), "aluminum");
                // One wind alone would tip any raft over.
                for (BlockPos one : ship) {
                    RigidBodyHandle handle = RigidBodyHandle.of((ServerSubLevel) SableCompanion.INSTANCE.getContaining(sea.level, one));
                    handle.addLinearAndAngularVelocity(new Vector3d(), handle.getAngularVelocity(new Vector3d()).negate());
                }
                if (tick == 14) for (BlockPos one : ship) Arrows.watch((ServerSubLevel) SableCompanion.INSTANCE.getContaining(sea.level, one));
                for (int i = 0; i < 4 && (tick == 360 || tick == 420); i++) {
                    ServerSubLevel one = (ServerSubLevel) SableCompanion.INSTANCE.getContaining(sea.level, ship[i]);
                    gain[i] += (tick == 360 ? -1 : 1) * one.getMassTracker().getMass() * RigidBodyHandle.of(one).getLinearVelocity(new Vector3d()).y / 3;
                }
                if (tick > 360) for (int i = 0; i < 4; i++) for (Arrows.Arrow arrow : Arrows.of((ServerSubLevel) SableCompanion.INSTANCE.getContaining(sea.level, ship[i]))) if (arrow.kind().equals("propulsion")) {
                    lift[i] += arrow.force().y / 60;
                    count[i]++;
                }
                if (tick % 60 != 0) return false;
                double[] height = new double[4];
                for (int i = 0; i < 4; i++) height[i] = SableCompanion.INSTANCE.getContaining(sea.level, ship[i]).logicalPose().position().y() - sea.origin.y - YARD;
                DevTest.LOG.info("WIND after {} carries: pylon {}, with fuel {}, nozzle {}, nothing {}", tick, height[0], height[1], height[2], height[3]);
                for (int i = 0; i < 4; i++) sum[i] += height[i] / 7;
                if (tick < 420) return false;
                // The pylon is one block closer to the raft than the nozzle, which has a fan in between.
                helper.assertTrue(Math.abs(sum[0] + 1 - sum[2]) < 1.5 && sum[2] > 4 && sum[1] > sum[0] * 2.5 && sum[3] < 1.1, "not like a nozzle");
                double[] weight = new double[4];
                for (int i = 0; i < 4; i++) weight[i] = Arrows.weight((ServerSubLevel) SableCompanion.INSTANCE.getContaining(sea.level, ship[i])).y;
                DevTest.LOG.info("ARROWS of the winds: {} in 60 ticks, {} on average, the rafts weigh {} and got faster by {}", count, lift, weight, gain);
                // All three carry just that. The one with fuel still hops, and is too high up for its own wind in between.
                for (int i = 0; i < 3; i++) helper.assertTrue((i == 1 ? count[i] > 20 : count[i] == 60) && Math.abs(lift[i] / (weight[i] + gain[i]) - 1) < 0.15, i + " is drawn with " + lift[i]);
                helper.assertTrue(count[3] == 0, "the one without wind has an arrow");
                return true;
            });
        }
    }
}
