package thebrinetest;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.metal.HurledRod;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.MetalBlaze;
import io.github.ashrielv.thebrine.metal.PlatinumTurret;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static thebrinetest.Sea.YARD;

/** Shots and rays that hit the sub-levels of Sable. Their blocks are far away from where everybody sees them, and nothing may end up there. */
@GameTestHolder("the_brine_bastion")
@PrefixGameTestTemplate(false)
public final class ShipTests {
    private ShipTests() {
    }

    /** A wall of a ship is behind the target, once for a pylon on the ground, and once for one that is on board. */
    @GameTest(template = "pad", batch = "ships", timeoutTicks = 700)
    public static void shipBeam(GameTestHelper helper) {
        Inside.beam(helper);
    }

    /** What blazes shoot without a pylon. */
    @GameTest(template = "pad", batch = "ships", timeoutTicks = 700)
    public static void shipShots(GameTestHelper helper) {
        Inside.shots(helper);
    }

    /** Fire charges as well, from the ground and from a ship. */
    @GameTest(template = "pad", batch = "ships", timeoutTicks = 500)
    public static void shipCharges(GameTestHelper helper) {
        Inside.charges(helper);
    }

    /** Blazes fly as high above a ship as they do above the ground. */
    @GameTest(template = "pad", batch = "ships", timeoutTicks = 500)
    public static void shipHover(GameTestHelper helper) {
        Inside.hover(helper);
    }

    private static final class Inside {
        /** Blocks around the target of a ship that is this long and wide. */
        static void build(Sea sea, BlockPos first, BlockPos last) {
            for (BlockPos pos : BlockPos.betweenClosed(first, last)) sea.level.setBlockAndUpdate(pos, Blocks.OAK_PLANKS.defaultBlockState());
        }

        static BlockPos at(Sea sea, int x, int y, int z) {
            return CreateTests.Inside.at(sea, x, z).above(y);
        }

        static Mob husk(Sea sea, double x, double y, double z) {
            Mob husk = MetalTests.dummy(sea, x, z, 800);
            husk.setNoAi(true);
            husk.moveTo(sea.origin.add(x, YARD + y, z));
            return husk;
        }

        static double aim(Sea sea, BlockPos pos) {
            return Pylon.at(sea.level, pos).job() instanceof PlatinumTurret turret ? turret.aim(1).length() : -1;
        }

        static void beam(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 8, 30);
            ServerPlayer player = sea.player(-10, YARD, 5);
            BlockPos ground = CreateTests.Inside.pylon(sea, player, Metal.PLATINUM, 0, 0), deck = at(sea, -2, 0, 17), aboard = at(sea, 0, 1, 20);
            build(sea, at(sea, 11, 0, -3), at(sea, 14, 4, 3));
            build(sea, deck, at(sea, 14, 0, 23));
            build(sea, at(sea, 12, 1, 17), at(sea, 14, 5, 23));
            sea.level.setBlockAndUpdate(aboard.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            PylonTests.place(player, MetalTests.use(player, PylonTests.give(player, MetalTests.blaze(sea, Metal.PLATINUM, 0, 10)), Content.BLAZE_PYLON_ITEM.get()), aboard.below());
            Mob[] husks = {husk(sea, 8.5, 0, 0.5), husk(sea, 8.5, 1, 20.5)};
            BlockPos[] pylons = {ground, null};
            double[] farthest = new double[2];
            float[] without = new float[2];
            sea.run(600, tick -> {
                if (tick == 5) {
                    CreateTests.Inside.assemble(sea, at(sea, 11, 0, -3), at(sea, 14, 4, 3));
                    pylons[1] = CreateTests.Inside.assemble(sea, deck, at(sea, 14, 5, 23)).offset(aboard.subtract(deck));
                }
                if (tick < 10) return false;
                if (tick == 10) helper.assertTrue(Pylon.at(sea.level, pylons[1]) != null && sea.level.getBlockState(aboard).isAir(), "not on board");
                for (int i = 0; i < 2; i++) farthest[i] = Math.max(farthest[i], aim(sea, pylons[i]));
                if (tick == 200) for (int i = 0; i < 2; i++) {
                    without[i] = 800 - husks[i].getHealth();
                    husks[i].setHealth(800);
                    CreateTests.Inside.fill(sea, pylons[i], CreateTests.Inside.molten("platinum"), 1000);
                }
                if (tick < 550) return false;
                DevTest.LOG.info("SHIP beam: on the ground {} damage without fuel, {} with it, up to {} blocks; on board {}, {}, {}", without[0], 800 - husks[0].getHealth(), farthest[0], without[1], 800 - husks[1].getHealth(), farthest[1]);
                for (int i = 0; i < 2; i++) {
                    helper.assertTrue(farthest[i] < 20, "a beam of " + farthest[i] + " blocks");
                    helper.assertTrue(without[i] > 0 && 800 - husks[i].getHealth() > 30, "goes past its target");
                }
                return true;
            });
        }

        static void shots(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 9, 30);
            build(sea, at(sea, 6, 0, -4), at(sea, 9, 5, 4));
            build(sea, at(sea, 11, 0, 15), at(sea, 14, 5, 23));
            Mob husk = husk(sea, 8.5, 0, 19.5);
            MetalBlaze blaze = MetalTests.blaze(sea, Metal.PLATINUM, 0, 19.5);
            HurledRod[] rod = {null};
            double[] stuck = {-1};
            sea.run(600, tick -> {
                if (tick == 5) {
                    CreateTests.Inside.assemble(sea, at(sea, 6, 0, -4), at(sea, 9, 5, 4));
                    CreateTests.Inside.assemble(sea, at(sea, 11, 0, 15), at(sea, 14, 5, 23));
                }
                if (tick < 20) return false;
                if (tick == 20) {
                    rod[0] = Content.HURLED_ROD.get().create(sea.level);
                    rod[0].setPos(sea.origin.add(0.5, YARD + 2.5, 0.5));
                    rod[0].setDeltaMovement(new Vec3(1.7, 0, 0));
                    sea.level.addFreshEntity(rod[0]);
                }
                if (tick < 60) for (double far = sea.offset(rod[0]).x; far > stuck[0]; ) stuck[0] = far;
                if (tick % 5 == 0) blaze.setTarget(husk);
                if (tick < 500) return false;
                DevTest.LOG.info("SHIP shots: the rod got to {}, the light did {} damage", stuck[0], 800 - husk.getHealth());
                helper.assertTrue(stuck[0] > 4 && stuck[0] < 6.5, "the rod is at " + stuck[0]);
                helper.assertTrue(husk.getHealth() < 780, "the light goes past its target");
                return true;
            });
        }

        static void charges(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 11, 30);
            ServerPlayer player = sea.player(-10, YARD, 5);
            BlockPos ground = CreateTests.Inside.pylon(sea, player, PylonTests.give(player, sea.add(EntityType.BLAZE, 0, YARD, 3)), 0, 0), deck = at(sea, -2, 0, 17), aboard = at(sea, 0, 1, 20);
            build(sea, at(sea, 11, 0, -3), at(sea, 14, 4, 3));
            build(sea, deck, at(sea, 14, 0, 23));
            build(sea, at(sea, 12, 1, 17), at(sea, 14, 5, 23));
            sea.level.setBlockAndUpdate(aboard.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            PylonTests.place(player, CreateTests.Inside.packed(sea, player, PylonTests.give(player, sea.add(EntityType.BLAZE, 0, YARD, 10))), aboard.below());
            // Right in front of the walls of both ships.
            Mob[] husks = {husk(sea, 10.6, 0, 0.5), husk(sea, 11.6, 1, 20.5)};
            sea.run(450, tick -> {
                if (tick == 5) {
                    CreateTests.Inside.assemble(sea, at(sea, 11, 0, -3), at(sea, 14, 4, 3));
                    CreateTests.Inside.assemble(sea, deck, at(sea, 14, 5, 23));
                }
                if (tick < 400) return false;
                DevTest.LOG.info("SHIP charges: {} damage from the ground, {} on board", 800 - husks[0].getHealth(), 800 - husks[1].getHealth());
                for (Mob husk : husks) helper.assertTrue(husk.getHealth() <= 775, "they go past their target");
                return true;
            });
        }

        static void hover(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 10, 30);
            build(sea, at(sea, -12, 0, -12), at(sea, 12, 3, 12));
            MetalBlaze blaze = MetalTests.blaze(sea, Metal.PLATINUM, 0, 0);
            blaze.moveTo(sea.origin.add(0.5, YARD + 6, 0.5));
            double[] highest = {0};
            sea.run(450, tick -> {
                if (tick == 5) CreateTests.Inside.assemble(sea, at(sea, -12, 0, -12), at(sea, 12, 3, 12));
                Vec3 at = sea.offset(blaze);
                if (Math.abs(at.x) < 12 && Math.abs(at.z) < 12) highest[0] = Math.max(highest[0], at.y - YARD - 4);
                if (tick < 400) return false;
                DevTest.LOG.info("SHIP hover: up to {} blocks above the deck, now at {}", highest[0], at);
                helper.assertTrue(blaze.isAlive() && highest[0] < 14, "it flies away: " + highest[0]);
                return true;
            });
        }
    }
}
