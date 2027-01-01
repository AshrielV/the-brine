package thebrinetest;

import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintConfiguration;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.github.ashrielv.thebrine.api.Tunable;
import io.github.ashrielv.thebrine.compat.create.WorkingPylon;
import io.github.ashrielv.thebrine.metal.Gale;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.PrismPower;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.EnumMap;
import java.util.Map;

/** How far everything goes through a combinerator, and who comes along. */
@GameTestHolder("the_brine_prism")
@PrefixGameTestTemplate(false)
public class RangeTests {
    /** Three times 128 blocks, most of which are not loaded, with another sub-level that is riveted to it, and somebody on a seat there. */
    @GameTest(template = "pad", timeoutTicks = 4000, batch = "far")
    public static void teleportsFarWithRivets(GameTestHelper helper) {
        Inside.far(helper, 75, Metal.ELECTRUM, 384);
    }

    @GameTest(template = "pad", timeoutTicks = 4000, batch = "farther")
    public static void dashesFarWithRivets(GameTestHelper helper) {
        Inside.far(helper, 76, Metal.MITHRIL, 96);
    }

    @GameTest(template = "pad", timeoutTicks = 700)
    public static void everyRangeGrows(GameTestHelper helper) {
        Inside.ranges(helper);
    }

    /** Each blaze more adds half of what the one before it did: 30, 45, 52.5 and 56.25 percent. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void silverGetsLessFromMore(GameTestHelper helper) {
        Inside.silver(helper);
    }

    /** With a third of the signal, an iron prism burns a third as much, and not as far. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void ironFollowsItsSignal(GameTestHelper helper) {
        Inside.iron(helper);
    }

    /** The weaker the signal, the narrower the tunnel, also while it digs. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void platinumFollowsItsSignal(GameTestHelper helper) {
        Inside.platinum(helper);
    }

    static final class Inside {
        static void platinum(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 80, 28);
            ServerPlayer player = sea.player(-20, Sea.YARD, 0);
            BlockPos cold = PrismTests.Inside.hanging(sea, player, Metal.PLATINUM, -12, 6, -14), hot = PrismTests.Inside.hanging(sea, player, Metal.PLATINUM, -12, 6, 8);
            PrismTests.Inside.wake(sea, cold, true);
            PrismTests.Inside.wake(sea, hot, true);
            int[] signals = {1, 2, 5, 6, 7, 8, 9, 10, 13, 14, 15}, before = new int[2], thin = {1, 1, 1, 1, 1, 9, 9, 9, 9, 9, 9}, wide = {1, 9, 9, 25, 25, 25, 25, 49, 49, 81, 81};
            BlockPos[] walls = {cold.east(8), hot.east(8)};
            sea.run(480, tick -> {
                if (tick == PrismTests.Inside.UP - 30) PrismTests.Inside.fuel(sea, hot, "platinum");
                int since = tick - PrismTests.Inside.UP, step = since / 20;
                if (since < 0) return false;
                if (since % 20 == 0) {
                    for (BlockPos wall : walls) for (BlockPos pos : BlockPos.betweenClosed(wall.offset(0, -6, -6), wall.offset(0, 6, 6))) sea.level.setBlock(pos, Blocks.DIRT.defaultBlockState(), 2);
                    for (BlockPos pos : new BlockPos[]{cold, hot}) PrismPowerTests.Inside.strength(sea, pos, signals[step]);
                }
                if (since % 20 != 19) return false;
                for (int i = 0; i < 2; i++) {
                    int dug = 0;
                    for (BlockPos pos : BlockPos.betweenClosed(walls[i].offset(0, -6, -6), walls[i].offset(0, 6, 6))) if (sea.level.getBlockState(pos).isAir()) dug++;
                    helper.assertTrue(dug == (i == 0 ? thin : wide)[step], "with %s the %s one digs %s blocks".formatted(signals[step], i == 0 ? "cold" : "fueled", dug));
                }
                return step == signals.length - 1;
            });
        }

        static void iron(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 79, 28);
            ServerPlayer player = sea.player(0, Sea.YARD, 22);
            BlockPos[] places = new BlockPos[2];
            Husk[] near = new Husk[2], far = new Husk[2];
            for (int i = 0; i < 2; i++) {
                places[i] = PrismTests.Inside.hanging(sea, player, Metal.IRON, -10, -8 + 16 * i);
                near[i] = PrismTests.Inside.target(sea, -3.5, -7.5 + 16 * i, 900);
                far[i] = PrismTests.Inside.target(sea, 2, -7.5 + 16 * i, 900);
                PrismTests.Inside.wake(sea, places[i], true);
            }
            float[] first = new float[2];
            sea.run(450, tick -> {
                if (tick == PrismTests.Inside.UP) for (int i = 0; i < 2; i++) PrismPowerTests.Inside.strength(sea, places[i], i == 0 ? 15 : 5);
                for (int i = 0; i < 2; i++) {
                    near[i].clearFire();
                    far[i].clearFire();
                    if (tick == PrismTests.Inside.UP + 30) first[i] = PrismTests.Inside.lost(near[i]);
                }
                if (tick < PrismTests.Inside.UP + 130) return false;
                float full = PrismTests.Inside.lost(near[0]) - first[0], weak = PrismTests.Inside.lost(near[1]) - first[1];
                DevTest.LOG.info("IRON burns {} with 15 and {} with 5, further away {} and {}", full, weak, PrismTests.Inside.lost(far[0]), PrismTests.Inside.lost(far[1]));
                helper.assertTrue(Math.abs(full - 20) <= 2 && Math.abs(weak * 3 - full) <= 2, "burns " + full + " and " + weak);
                helper.assertTrue(PrismTests.Inside.lost(far[0]) > 0 && PrismTests.Inside.lost(far[1]) == 0, "reaches the wrong ones");
                return true;
            });
        }

        static void silver(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 78, 28);
            ServerPlayer player = sea.player(0, Sea.YARD, 26);
            BlockPos[] places = new BlockPos[5];
            Husk[] husks = new Husk[4];
            for (int i = 0; i < 5; i++) places[i] = PrismTests.Inside.hanging(sea, player, Metal.SILVER, -14, -20 + 9 * i);
            for (int i = 0; i < 4; i++) husks[i] = PrismTests.Inside.target(sea, -4.5, -19.5 + 9 * i, 200);
            net.minecraft.world.entity.boss.wither.WitherBoss wither = sea.add(net.minecraft.world.entity.EntityType.WITHER, -4.5, Sea.YARD, 16.5);
            PrismTests.Inside.still(wither);
            wither.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(0);
            for (BlockPos pos : places) PrismTests.Inside.wake(sea, pos, true);
            sea.run(450, tick -> {
                for (int i = 0; i < 5; i++) PrismTests.Inside.pylon(sea, places[i]).setMagnitude(i == 4 ? 4 : i + 1);
                if (tick == PrismTests.Inside.UP + 90) for (BlockPos pos : places) PrismTests.Inside.trigger(sea, pos, true);
                if (tick < PrismTests.Inside.UP + 120) return false;
                DevTest.LOG.info("SILVER takes {}, {}, {} and {} of 200, and {} of a boss", PrismTests.Inside.lost(husks[0]), PrismTests.Inside.lost(husks[1]), PrismTests.Inside.lost(husks[2]), PrismTests.Inside.lost(husks[3]), PrismTests.Inside.lost(wither));
                double[] wanted = {60, 90, 105, 112.5};
                for (int i = 0; i < 4; i++) helper.assertTrue(Math.abs(PrismTests.Inside.lost(husks[i]) - wanted[i]) < 0.2, (i + 1) + " take " + PrismTests.Inside.lost(husks[i]));
                helper.assertTrue(Math.abs(PrismTests.Inside.lost(wither) - 18.75) < 0.1, "a boss loses " + PrismTests.Inside.lost(wither));
                return true;
            });
        }

        /** What a rivet does: a tiny sub-level, and a joint that lets nothing move. */
        private static void rivet(Sea sea, ServerSubLevel one, ServerSubLevel other) {
            PhysicsPipeline pipeline = SubLevelContainer.getContainer(sea.level).physicsSystem().getPipeline();
            Vector3d at = new Vector3d(other.boundingBox().center(new Vector3d()));
            Quaterniond turn = new Quaterniond(one.logicalPose().orientation()).conjugate().mul(other.logicalPose().orientation());
            sea.helper.assertTrue(pipeline.addConstraint(one, other, new FixedConstraintConfiguration(one.logicalPose().transformPositionInverse(new Vector3d(at)), other.logicalPose().transformPositionInverse(new Vector3d(at)), turn)) != null, "no joint");
        }

        static void far(GameTestHelper helper, int index, Metal metal, double goal) {
            Sea sea = CreateTests.Inside.sea(helper, index, 28);
            ServerPlayer player = sea.player(-24, Sea.YARD, 10);
            BlockPos base = CreateTests.Inside.at(sea, -20, 0).above(70);
            PrismPowerTests.Inside.hull(sea, player, metal, base);
            BlockPos pin = base.offset(0, -1, 2), plate = base.offset(0, -1, 3);
            sea.level.setBlockAndUpdate(pin, Blocks.IRON_BLOCK.defaultBlockState());
            PrismPowerTests.Inside.wall(sea, plate, plate.offset(2, 0, 2), Blocks.IRON_BLOCK);
            BlockPos chair = plate.offset(1, 1, 1);
            sea.level.setBlockAndUpdate(chair, com.simibubi.create.AllBlocks.SEATS.get(net.minecraft.world.item.DyeColor.RED).getDefaultState());
            BlockPos[] at = new BlockPos[3];
            Vec3[] before = new Vec3[3];
            int[] gone = {-1};
            sea.run(3900, tick -> {
                if (tick == 5) {
                    at[0] = PrismPowerTests.Inside.launch(sea, base);
                    at[1] = CreateTests.Inside.assemble(sea, pin, pin);
                    at[2] = CreateTests.Inside.assemble(sea, plate, plate.offset(2, 1, 2));
                }
                if (tick < 6) return false;
                ServerSubLevel[] ships = new ServerSubLevel[3];
                for (int i = 0; i < 3; i++) {
                    ships[i] = PrismTests.Inside.ship(sea, at[i]);
                    if (ships[i] == null) DevTest.LOG.info("FAR {} part {} is gone in tick {}", metal, i, tick);
                }
                for (ServerSubLevel ship : ships) PrismPowerTests.Inside.hold(ship);
                PrismTests.Inside.pylon(sea, at[0]).setMagnitude(3);
                if (tick == 7) {
                    rivet(sea, ships[0], ships[1]);
                    rivet(sea, ships[1], ships[2]);
                }
                if (tick == 8) PrismTests.Inside.wake(sea, at[0], true);
                if (tick == 30 && metal == Metal.MITHRIL) PrismPowerTests.Inside.set(sea, at[0], 128);
                if (tick == PrismTests.Inside.UP && metal == Metal.ELECTRUM) PrismTests.Inside.fuel(sea, at[0], metal.name().toLowerCase(java.util.Locale.ROOT));
                if (tick == PrismTests.Inside.UP + 40) {
                    for (int i = 0; i < 3; i++) before[i] = PrismPowerTests.Inside.middle(ships[i]);
                    PrismTests.Inside.trigger(sea, at[0], true);
                    if (metal == Metal.ELECTRUM) {
                        BlockPos seat = BlockPos.betweenClosedStream(at[2].offset(-4, -4, -4), at[2].offset(4, 4, 4)).filter(pos -> sea.level.getBlockState(pos).getBlock() instanceof com.simibubi.create.content.contraptions.actors.seat.SeatBlock).findFirst().orElseThrow().immutable();
                        com.simibubi.create.content.contraptions.actors.seat.SeatBlock.sitDown(sea.level, seat, player);
                        helper.assertTrue(player.isPassenger(), "nobody sits there");
                    }
                }
                if (tick <= PrismTests.Inside.UP + 40) return false;
                if (gone[0] < 0 && PrismPowerTests.Inside.middle(ships[0]).x - before[0].x > 20) {
                    gone[0] = tick;
                    DevTest.LOG.info("FAR {} gone after {} ticks", metal, tick - PrismTests.Inside.UP - 40);
                }
                if (gone[0] < 0 || tick < gone[0] + 30) return false;
                if (metal == Metal.ELECTRUM) {
                    double away = player.position().distanceTo(PrismPowerTests.Inside.middle(ships[2]));
                    DevTest.LOG.info("FAR the player is {} blocks away from their seat, still on it: {}", away, player.isPassenger());
                    helper.assertTrue(player.isPassenger() && away < 2, "the player is left behind, " + away);
                }
                for (int i = 0; i < 3; i++) {
                    double way = PrismPowerTests.Inside.middle(ships[i]).x - before[i].x;
                    DevTest.LOG.info("FAR {} part {} went {}", metal, i, way);
                    helper.assertTrue(Math.abs(way - goal) < 3, "part " + i + " went " + way);
                }
                return true;
            });
        }

        static void ranges(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 77, 24);
            ServerPlayer player = sea.player(-20, Sea.YARD, 20);
            Map<Metal, BlockPos> all = new EnumMap<>(Metal.class);
            Metal[] metals = {Metal.IRON, Metal.TIN, Metal.PLATINUM, Metal.COPPER, Metal.ALUMINUM, Metal.CONSTANTAN, Metal.ZINC, Metal.NICKEL, Metal.MITHRIL};
            for (int i = 0; i < metals.length; i++) all.put(metals[i], PrismTests.Inside.standing(sea, player, metals[i], i % 3 * 14 - 14, i / 3 * 14 - 14));
            Husk burned = above(sea, all.get(Metal.IRON), 42), scared = above(sea, all.get(Metal.TIN), 180);
            BlockPos rock = all.get(Metal.PLATINUM).above(60), pool = all.get(Metal.COPPER).above(160);
            sea.level.setBlockAndUpdate(rock, Blocks.DIRT.defaultBlockState());
            all.values().forEach(pos -> PrismTests.Inside.wake(sea, pos, true));
            Plan plan = new Plan();
            plan.then(100, () -> {
                sea.level.setBlock(pool, Blocks.WATER.defaultBlockState(), 2);
                all.values().forEach(pos -> PrismTests.Inside.trigger(sea, pos, true));
            });
            plan.then(8, () -> helper.assertTrue(!sea.level.getFluidState(pool).isSource(), "copper does not get that far"));
            plan.then(60, () -> {
                float[] winds = ((Gale) PrismTests.Inside.pylon(sea, all.get(Metal.ALUMINUM)).power()).wind().lengths();
                double wall = ((PrismPower) PrismTests.Inside.pylon(sea, all.get(Metal.CONSTANTAN)).power()).extent().maxY;
                DevTest.LOG.info("RANGES iron {}, tin {}, rock {}, wind {}, wall {}", burned.getHealth(), scared.getActiveEffects(), sea.level.getBlockState(rock), winds[0], wall);
                helper.assertTrue(burned.getHealth() < burned.getMaxHealth(), "iron does not get that far");
                helper.assertTrue(scared.hasEffect(MobEffects.WEAKNESS), "tin does not get that far");
                helper.assertTrue(sea.level.getBlockState(rock).isAir(), "platinum does not get that far");
                helper.assertTrue(winds[0] > 127, "the wind gets " + winds[0] + " blocks far");
                helper.assertTrue(wall > 60, "the wall is at " + wall);
                most(sea, all.get(Metal.ZINC), 256, 200);
                most(sea, all.get(Metal.NICKEL), 256, 77);
                most(sea, all.get(Metal.MITHRIL), 128, 48);
            });
            sea.run(650, tick -> {
                all.values().forEach(pos -> PrismTests.Inside.pylon(sea, pos).setMagnitude(4));
                return plan.run(tick);
            });
        }

        private static Husk above(Sea sea, BlockPos pylon, int blocks) {
            Husk husk = PrismTests.Inside.target(sea, 0.5, 0.5, 100);
            husk.setNoGravity(true);
            husk.setPos(pylon.getX() + 0.5, pylon.getY() + 3 + blocks, pylon.getZ() + 0.5);
            return husk;
        }

        /** What can be chosen there, for other mods as well. */
        private static void most(Sea sea, BlockPos pos, int most, int some) {
            WorkingPylon pylon = (WorkingPylon) sea.level.getBlockEntity(pos);
            Tunable dial = pylon.tunables().stream().filter(one -> one.id().getPath().equals("prism_distance")).findFirst().orElseThrow();
            dial.set(some);
            DevTest.LOG.info("RANGES {} up to {}, set to {}, which makes {}", sea.level.getBlockState(pos), dial.most(), some, dial.value());
            sea.helper.assertTrue(dial.most() == most && dial.value() == some, "up to %s, and %s makes %s".formatted(dial.most(), some, dial.value()));
        }
    }
}
