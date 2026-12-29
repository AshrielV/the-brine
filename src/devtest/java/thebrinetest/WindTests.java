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
import io.github.ashrielv.thebrine.compat.create.BlowMode;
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

    private static final class Inside {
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
            double[] sum = new double[4];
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
                if (tick % 60 != 0) return false;
                double[] height = new double[4];
                for (int i = 0; i < 4; i++) height[i] = SableCompanion.INSTANCE.getContaining(sea.level, ship[i]).logicalPose().position().y() - sea.origin.y - YARD;
                DevTest.LOG.info("WIND after {} carries: pylon {}, with fuel {}, nozzle {}, nothing {}", tick, height[0], height[1], height[2], height[3]);
                for (int i = 0; i < 4; i++) sum[i] += height[i] / 7;
                if (tick < 420) return false;
                // The pylon is one block closer to the raft than the nozzle, which has a fan in between.
                helper.assertTrue(Math.abs(sum[0] + 1 - sum[2]) < 1.5 && sum[2] > 4 && sum[1] > sum[0] * 2.5 && sum[3] < 1.1, "not like a nozzle");
                return true;
            });
        }
    }
}
