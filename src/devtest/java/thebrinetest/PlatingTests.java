package thebrinetest;

import com.simibubi.create.foundation.utility.BlockHelper;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.create.FillMode;
import io.github.ashrielv.thebrine.metal.Breakage;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Plating;
import io.github.ashrielv.thebrine.metal.UraniumBlaze;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.BreakDoorGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rbasamoyai.createbigcannons.index.CBCEntityTypes;

import java.lang.reflect.Method;
import java.util.List;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import static thebrinetest.Sea.YARD;

/** What a zinc blaze in a pylon puts on the blocks around it, with Create, and with Sable, Create Big Cannons and Copycats+ if they are there. */
@GameTestHolder("the_brine_plating")
@PrefixGameTestTemplate(false)
public final class PlatingTests {
    private PlatingTests() {
    }

    /** Everything takes two hits, until it is back on all of them. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void takesTheFirstHit(GameTestHelper helper) {
        Inside.hits(helper);
    }

    /** With fuel, what has broken nevertheless is filled again. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void blastsAndHoles(GameTestHelper helper) {
        Inside.blasts(helper);
    }

    /** Fire, water, pistons, endermen, zombies and the drills of Create. */
    @GameTest(template = "pad", timeoutTicks = 300)
    public static void otherWaysToBreak(GameTestHelper helper) {
        Inside.others(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 300, batch = "cannons")
    public static void takesShells(GameTestHelper helper) {
        if (ModList.get().isLoaded("createbigcannons")) Inside.shells(helper);
        else helper.succeed();
    }

    /** That of this mod, or the one of Alex's Caves if it is there. */
    @GameTest(template = "pad", timeoutTicks = 600, batch = "nuke")
    public static void takesNuclearBombs(GameTestHelper helper) {
        Inside.nuke(helper);
    }

    /** One aboard looks after the world around the ship as well, and the other way round. */
    /** The beam of a Tremorzilla and the mines of Alex's Caves ask nobody. */
    @GameTest(template = "pad", timeoutTicks = 300)
    public static void takesBeams(GameTestHelper helper) {
        if (ModList.get().isLoaded("alexscaves")) Inside.beams(helper);
        else helper.succeed();
    }

    @GameTest(template = "pad", timeoutTicks = 500, batch = "ships")
    public static void platesShips(GameTestHelper helper) {
        if (ModList.get().isLoaded("sable")) Inside.ships(helper);
        else helper.succeed();
    }

    /** The game goes through all classes with tests in them, also without Create, so nothing above may mention it. */
    private static final class Inside {
        static BlockPos at(Sea sea, int x, int y, int z) {
            return CreateTests.Inside.at(sea, x, z).above(y);
        }

        static Sea sea(GameTestHelper helper, int index, int size) {
            Sea sea = CreateTests.Inside.sea(helper, index, size);
            // What the last time has left.
            for (BlockPos pos : BlockPos.betweenClosed(at(sea, -size, 0, -size), at(sea, size, 10, size))) if (!sea.level.getBlockState(pos).isAir()) sea.level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
            items(sea, size).forEach(ItemEntity::discard);
            return sea;
        }

        static List<ItemEntity> items(Sea sea, int size) {
            return sea.level.getEntitiesOfClass(ItemEntity.class, new AABB(at(sea, 0, 0, 0)).inflate(size + 2));
        }

        static BlockPos pylon(Sea sea, ServerPlayer player, int x, int z) {
            return CreateTests.Inside.pylon(sea, player, Metal.ZINC, x, z);
        }

        static Plating plating(Sea sea, BlockPos pos) {
            return (Plating) CreateTests.Inside.working(sea, pos).pylon().job();
        }

        static void fuel(Sea sea, BlockPos pos) {
            sea.helper.assertTrue(CreateTests.Inside.fill(sea, pos, CreateTests.Inside.molten("zinc"), 1000) == 1000, "takes no zinc");
        }

        static BlockPos put(Sea sea, int x, int y, int z, Block block) {
            BlockPos pos = at(sea, x, y, z);
            sea.level.setBlockAndUpdate(pos, block.defaultBlockState());
            return pos;
        }

        static boolean mine(Sea sea, ServerPlayer player, BlockPos pos) {
            BlockState before = sea.level.getBlockState(pos);
            sea.helper.assertTrue(!before.isAir(), "nothing to mine at " + pos);
            player.gameMode.destroyBlock(pos);
            return sea.level.getBlockState(pos).isAir();
        }

        static void hits(GameTestHelper helper) {
            Sea sea = sea(helper, 0, 24);
            ServerPlayer player = sea.player(-6, YARD, -6);
            BlockPos pos = pylon(sea, player, 0, 0), near = put(sea, 5, 0, 0, Blocks.OAK_PLANKS), edge = put(sea, 10, 0, 0, Blocks.OAK_PLANKS), beyond = put(sea, 11, 0, 0, Blocks.OAK_PLANKS), torch = put(sea, 0, 0, 6, Blocks.TORCH), door = at(sea, 3, 0, 3);
            sea.level.setBlockAndUpdate(door, Blocks.OAK_DOOR.defaultBlockState());
            sea.level.setBlockAndUpdate(door.above(), Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
            Plan plan = new Plan();
            plan.then(20, () -> {
                helper.assertTrue(plating(sea, pos).range() == Plating.NEAR && Plating.all(sea.level).contains(plating(sea, pos)), "does nothing");
                helper.assertTrue(!mine(sea, player, near) && !mine(sea, player, edge) && !mine(sea, player, torch) && !mine(sea, player, door.above()), "broke at once");
                helper.assertTrue(mine(sea, player, beyond), "reaches too far");
                helper.assertTrue(items(sea, 24).size() == 1, "dropped " + items(sea, 24));
            });
            plan.then(1, () -> {
                helper.assertTrue(mine(sea, player, near) && mine(sea, player, torch) && mine(sea, player, door), "does not break the second time");
                helper.assertTrue(sea.level.getBlockState(door.above()).isAir(), "half a door is left");
            });
            // What has nothing to hold on to any more is not kept by anything.
            plan.then(2, () -> {
                BlockPos ground = put(sea, 0, 0, 7, Blocks.OAK_PLANKS), on = put(sea, 0, 1, 7, Blocks.TORCH);
                helper.assertTrue(!mine(sea, player, ground) && mine(sea, player, ground), "the ground stays");
                helper.assertTrue(sea.level.getBlockState(on).isAir(), "hangs in the air");
                put(sea, 5, 0, 0, Blocks.OAK_PLANKS);
            });
            plan.then(Plating.SLOW - 30, () -> helper.assertTrue(mine(sea, player, edge), "back too early"));
            plan.then(40, () -> helper.assertTrue(!mine(sea, player, near), "not back: " + plating(sea, pos).range()));
            plan.then(5, () -> {
                CreateTests.Inside.signal(sea, pos, false);
                put(sea, 4, 0, 0, Blocks.OAK_PLANKS);
            });
            plan.then(5, () -> {
                helper.assertTrue(Plating.all(sea.level).stream().noneMatch(one -> one == plating(sea, pos)), "goes on without a signal");
                helper.assertTrue(mine(sea, player, at(sea, 4, 0, 0)), "still something on it");
                helper.assertTrue(Plating.length(true) == 100 && Plating.length(false) == 200, "not five and ten seconds");
            });
            sea.run(690, plan::run);
        }

        static void blasts(GameTestHelper helper) {
            Sea sea = sea(helper, 1, 24);
            ServerPlayer player = sea.player(-10, YARD, -10);
            BlockPos pos = pylon(sea, player, 0, 0);
            fuel(sea, pos);
            for (int x = 11; x <= 13; x++) for (int y = 0; y < 3; y++) for (int z = -2; z <= 2; z++) put(sea, x, y, z, Blocks.OAK_PLANKS);
            BlockPos slab = put(sea, 10, 0, 0, Blocks.OAK_SLAB), body = at(sea, 12, 1, 0);
            Vec3 bomb = sea.origin.add(11.5, YARD + 1.5, 0.5);
            Supplier<Integer> holes = () -> {
                int count = 0;
                for (BlockPos there : BlockPos.betweenClosed(at(sea, 6, -4, -8), at(sea, 14, 2, 8))) if (sea.level.getBlockState(there).isAir() && (there.getY() < at(sea, 0, 0, 0).getY() || there.getX() >= at(sea, 11, 0, 0).getX() && there.getX() <= at(sea, 13, 0, 0).getX() && Math.abs(there.getZ() - pos.getZ()) <= 2)) count++;
                return count;
            };
            Supplier<Integer> filled = () -> {
                int count = 0;
                for (BlockPos there : BlockPos.betweenClosed(at(sea, 6, -4, -8), at(sea, 14, 3, 8))) if (sea.level.getBlockState(there).is(Content.copycat().getBlock())) count++;
                return count;
            };
            Entity[] guest = {null};
            int[] lost = {0};
            Plan plan = new Plan();
            plan.then(20, () -> {
                helper.assertTrue(plating(sea, pos).range() == Plating.FAR, "not fueled");
                sea.level.explode(null, bomb.x, bomb.y, bomb.z, 4, Level.ExplosionInteraction.BLOCK);
                DevTest.LOG.info("PLATING first blast: {} holes, {} items", holes.get(), items(sea, 24).size());
                // Another one right away is a part of it.
                sea.level.explode(null, bomb.x, bomb.y, bomb.z, 4, Level.ExplosionInteraction.BLOCK);
                helper.assertTrue(holes.get() == 0 && !sea.level.getBlockState(slab).isAir() && items(sea, 24).isEmpty(), "it has not held: " + holes.get());
            });
            plan.then(12, () -> {
                sea.level.explode(null, bomb.x, bomb.y, bomb.z, 4, Level.ExplosionInteraction.BLOCK);
                lost[0] = holes.get();
                DevTest.LOG.info("PLATING second blast: {} holes, {} items", lost[0], items(sea, 24).size());
                helper.assertTrue(lost[0] > 8 && sea.level.getBlockState(slab).isAir(), "it holds forever: " + lost[0]);
                // Somebody stands in one of the holes.
                guest[0] = sea.still(EntityType.PIG, 12.5, YARD + 1, 0.5);
                guest[0].setNoGravity(true);
            });
            plan.then(Plating.QUICK - 18, () -> helper.assertTrue(filled.get() == 0 && holes.get() == lost[0], "filled too early"));
            plan.then(Plating.STRIKE + Plating.GROWTH + 14, () -> {
                DevTest.LOG.info("PLATING filled {} of {} with {}", filled.get(), lost[0], BuiltInRegistries.BLOCK.getKey(Content.copycat().getBlock()));
                helper.assertTrue(sea.level.getBlockState(body).isAir(), "somebody got walled in");
                helper.assertTrue(filled.get() == lost[0] - holes.get() && holes.get() > 0 && holes.get() < 5 && sea.level.getBlockState(slab).isAir(), filled.get() + " of " + lost[0] + ", still " + holes.get());
                helper.assertTrue(!mine(sea, player, at(sea, 11, 1, 0)), "not back on what has grown");
                guest[0].discard();
                boolean real = ModList.get().isLoaded("copycats");
                helper.assertTrue(BuiltInRegistries.BLOCK.getKey(Content.copycat().getBlock()).getNamespace().equals(real ? "copycats" : "the_brine"), "the wrong block");
                // What is in worlds from the time before that mod turns into the real one.
                helper.assertTrue(BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("the_brine", "copycat_block")) == Content.copycat().getBlock(), "it is lost with the other mod");
            });
            plan.then(Plating.QUICK + Plating.STRIKE + Plating.GROWTH + 14, () -> {
                helper.assertTrue(holes.get() == 0, "does not try again: " + holes.get());
                CreateTests.Inside.set(sea, pos, FillMode.LEAVE);
                for (int x = 11; x <= 13; x++) for (int y = 0; y < 3; y++) for (int z = -2; z <= 2; z++) put(sea, x, y, z, Blocks.OAK_PLANKS);
            });
            // Now it leaves them open.
            plan.then(5, () -> {
                for (int i = 0; i < 2; i++) sea.level.explode(null, bomb.x, bomb.y, bomb.z, 4, Level.ExplosionInteraction.BLOCK);
            });
            plan.then(14, () -> {
                sea.level.explode(null, bomb.x, bomb.y, bomb.z, 4, Level.ExplosionInteraction.BLOCK);
                lost[0] = holes.get();
                DevTest.LOG.info("PLATING leaves {} holes", lost[0]);
                helper.assertTrue(lost[0] > 8, "it holds forever: " + lost[0]);
            });
            plan.then(Plating.QUICK + Plating.STRIKE + Plating.GROWTH + 14, () -> helper.assertTrue(holes.get() == lost[0], "fills them nevertheless: " + holes.get() + " of " + lost[0]));
            sea.run(690, plan::run);
        }

        static void others(GameTestHelper helper) {
            Sea sea = sea(helper, 2, 24);
            ServerPlayer player = sea.player(-10, YARD, -10);
            BlockPos pos = pylon(sea, player, 0, 0), wool = put(sea, 4, 0, 4, Blocks.WHITE_WOOL), flower = at(sea, -5, 0, 4), dirt = put(sea, -5, -1, 4, Blocks.GRASS_BLOCK), pumpkin = put(sea, 6, 0, -4, Blocks.PUMPKIN), drilled = put(sea, -4, 0, -4, Blocks.STONE), taken = put(sea, 0, 0, 7, Blocks.GRASS_BLOCK), door = at(sea, 5, 0, 7);
            sea.level.setBlockAndUpdate(flower, Blocks.POPPY.defaultBlockState());
            sea.level.setBlockAndUpdate(at(sea, 5, 0, -4), Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST));
            sea.level.setBlockAndUpdate(door, Blocks.OAK_DOOR.defaultBlockState());
            sea.level.setBlockAndUpdate(door.above(), Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
            Runnable burn = () -> {
                try {
                    Method method = FireBlock.class.getDeclaredMethod("checkBurnOut", Level.class, BlockPos.class, int.class, RandomSource.class, int.class, Direction.class);
                    method.setAccessible(true);
                    method.invoke(Blocks.FIRE, sea.level, wool, 1, sea.level.random, 0, Direction.UP);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            };
            Runnable steal = () -> {
                try {
                    EnderMan thief = sea.still(EntityType.ENDERMAN, 0.5, YARD, 8.5);
                    Class<?> type = Class.forName("net.minecraft.world.entity.monster.EnderMan$EndermanTakeBlockGoal");
                    var maker = type.getDeclaredConstructor(EnderMan.class);
                    maker.setAccessible(true);
                    Goal goal = (Goal) maker.newInstance(thief);
                    // It only looks at one place at a time, and stops as soon as something comes of it.
                    boolean plated = Plating.isPlated(sea.level, taken);
                    for (int i = 0; i < 4000 && (plated ? Plating.isPlated(sea.level, taken) : thief.getCarriedBlock() == null); i++) goal.tick();
                    thief.discard();
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            };
            Runnable bash = () -> {
                Zombie zombie = sea.still(EntityType.ZOMBIE, 5.5, YARD, 8.5);
                new BreakDoorGoal(zombie, difficulty -> true) {
                    void go() {
                        this.doorPos = door;
                        for (int i = 0; i < 240; i++) this.tick();
                    }
                }.go();
                zombie.discard();
            };
            Plan plan = new Plan();
            plan.then(20, () -> {
                burn.run();
                bash.run();
                BlockHelper.destroyBlock(sea.level, drilled, 1);
                sea.level.setBlockAndUpdate(flower.west(2), Blocks.WATER.defaultBlockState());
                sea.level.setBlockAndUpdate(at(sea, 4, 0, -4), Blocks.REDSTONE_BLOCK.defaultBlockState());
                helper.assertTrue(sea.level.getBlockState(wool).is(Blocks.WHITE_WOOL), "it has burned up");
                helper.assertTrue(sea.level.getBlockState(door).is(Blocks.OAK_DOOR), "the door is broken");
                helper.assertTrue(sea.level.getBlockState(drilled).is(Blocks.STONE), "drilled away");
                helper.assertTrue(!Plating.isPlated(sea.level, wool) && !Plating.isPlated(sea.level, door.above()) && !Plating.isPlated(sea.level, drilled), "it does not come off");
            });
            plan.then(12, () -> {
                burn.run();
                bash.run();
                BlockHelper.destroyBlock(sea.level, drilled, 1);
                helper.assertTrue(!sea.level.getBlockState(wool).is(Blocks.WHITE_WOOL) && sea.level.getBlockState(door).isAir() && sea.level.getBlockState(drilled).isAir(), "it holds forever");
                steal.run();
                helper.assertTrue(sea.level.getBlockState(taken).is(Blocks.GRASS_BLOCK) && !Plating.isPlated(sea.level, taken), "taken at once");
            });
            plan.then(30, () -> {
                steal.run();
                helper.assertTrue(sea.level.getBlockState(taken).isAir(), "endermen cannot take it");
                DevTest.LOG.info("PLATING others: flower {}, next to it {}, pumpkin {}, piston {}", sea.level.getBlockState(flower), sea.level.getFluidState(flower.west()), sea.level.getBlockState(pumpkin), sea.level.getBlockState(pumpkin.west()));
                helper.assertTrue(!sea.level.getFluidState(flower.west()).isEmpty() && sea.level.getBlockState(flower).is(Blocks.POPPY), "washed away: " + sea.level.getBlockState(flower));
                helper.assertTrue(!Plating.isPlated(sea.level, flower), "the water has not tried");
                helper.assertTrue(sea.level.getBlockState(pumpkin).is(Blocks.PUMPKIN) && !sea.level.getBlockState(pumpkin.west()).getValue(PistonBaseBlock.EXTENDED), "crushed");
                helper.assertTrue(!Plating.isPlated(sea.level, pumpkin), "the piston has not tried");
                sea.level.setBlockAndUpdate(at(sea, 4, 0, -4), Blocks.AIR.defaultBlockState());
            });
            plan.then(4, () -> sea.level.setBlockAndUpdate(at(sea, 4, 0, -4), Blocks.REDSTONE_BLOCK.defaultBlockState()));
            plan.then(10, () -> {
                helper.assertTrue(sea.level.getBlockState(at(sea, 5, 0, -4)).getValue(PistonBaseBlock.EXTENDED), "the piston is stuck");
                // Whoever only cleans up after itself, without any drops, is not stopped.
                BlockPos own = put(sea, 0, 0, -6, Blocks.STONE);
                helper.assertTrue(sea.level.destroyBlock(own, false) && Breakage.isBreakable(Blocks.STONE.defaultBlockState()), "cannot be taken away");
                helper.assertTrue(!sea.level.destroyBlock(put(sea, 0, 0, -6, Blocks.STONE), true), "something else breaks it at once");
            });
            plan.then(12, () -> helper.assertTrue(sea.level.destroyBlock(at(sea, 0, 0, -6), true), "something else does not break it"));
            sea.run(290, plan::run);
        }

        static void shells(GameTestHelper helper) {
            Sea sea = sea(helper, 3, 30);
            ServerPlayer player = sea.player(-10, YARD, -20);
            BlockPos pos = pylon(sea, player, 0, 0);
            for (int y = 0; y < 5; y++) for (int z = -3; z <= 3; z++) put(sea, 6, y, z, Blocks.OAK_PLANKS);
            Supplier<Integer> left = () -> {
                int count = 0;
                for (int y = 0; y < 5; y++) for (int z = -3; z <= 3; z++) if (sea.level.getBlockState(at(sea, 6, y, z)).is(Blocks.OAK_PLANKS)) count++;
                return count;
            };
            Runnable shot = () -> {
                Entity ball = CBCEntityTypes.SHOT.get().create(sea.level);
                ball.moveTo(sea.origin.add(14.5, YARD + 2.5, 0.5));
                ball.setDeltaMovement(-4, 0, 0);
                sea.level.addFreshEntity(ball);
            };
            Plan plan = new Plan();
            plan.then(20, shot);
            plan.then(12, () -> {
                DevTest.LOG.info("PLATING after a shot: {} left, plated {}", left.get(), Plating.isPlated(sea.level, at(sea, 6, 2, 0)));
                helper.assertTrue(left.get() == 35, "went right through: " + left.get());
                helper.assertTrue(!Plating.isPlated(sea.level, at(sea, 6, 2, 0)), "it has not hit");
                shot.run();
            });
            plan.then(12, () -> {
                DevTest.LOG.info("PLATING after another shot: {} left", left.get());
                helper.assertTrue(left.get() < 35, "it holds forever");
            });
            sea.run(290, plan::run);
        }

        static int wall(Sea sea, int x) {
            int count = 0;
            for (BlockPos pos : BlockPos.betweenClosed(at(sea, x, 0, -2), at(sea, x + 1, 4, 2))) if (sea.level.getBlockState(pos).is(Blocks.OAK_PLANKS)) count++;
            return count;
        }

        static void beams(GameTestHelper helper) {
            Sea sea = sea(helper, 6, 24);
            pylon(sea, sea.player(-10, YARD, -10), 0, 0);
            for (int x : new int[]{5, -6}) for (BlockPos pos : BlockPos.betweenClosed(at(sea, x, 0, -2), at(sea, x + 1, 4, 2))) sea.level.setBlockAndUpdate(pos, Blocks.OAK_PLANKS.defaultBlockState());
            BlockPos low = at(sea, -2, 0, 6), split = at(sea, -4, 5, -7), end = at(sea, 4, 5, -4);
            for (BlockPos pos : BlockPos.betweenClosed(low, low.offset(4, 1, 2))) sea.level.setBlockAndUpdate(pos, Blocks.OAK_PLANKS.defaultBlockState());
            for (BlockPos pos : BlockPos.betweenClosed(split.below(3), end)) sea.level.setBlockAndUpdate(pos, Blocks.OAK_PLANKS.defaultBlockState());
            IntSupplier rubble = () -> (int) BlockPos.betweenClosedStream(low, low.offset(4, 1, 2)).filter(pos -> !sea.level.getBlockState(pos).is(Blocks.OAK_PLANKS)).count(), cracks = () -> (int) BlockPos.betweenClosedStream(split.below(3), end).filter(pos -> !sea.level.getBlockState(pos).is(Blocks.OAK_PLANKS)).count();
            Runnable shoot = () -> {
                Caves.stomp(sea.level, low.offset(2, 0, 1));
                Caves.split(sea.level, split, end);
                Caves.beam(sea.level, Vec3.atCenterOf(at(sea, 5, 2, 0)));
                Caves.mine(sea.level, Vec3.atCenterOf(at(sea, -4, 2, 0)));
            };
            Plan plan = new Plan();
            plan.then(20, () -> {
                items(sea, 24).forEach(ItemEntity::discard);
                shoot.run();
                DevTest.LOG.info("PLATING beam: {} left, mine: {} left, {} items", wall(sea, 5), wall(sea, -6), items(sea, 24).size());
                DevTest.LOG.info("PLATING giants: {} crushed, {} split", rubble.getAsInt(), cracks.getAsInt());
                helper.assertTrue(rubble.getAsInt() == 0 && cracks.getAsInt() == 0, "giants do not care: " + rubble.getAsInt() + " " + cracks.getAsInt());
                helper.assertTrue(wall(sea, 5) == 50 && wall(sea, -6) == 50 && items(sea, 24).isEmpty(), "it does not hold: " + wall(sea, 5) + " " + wall(sea, -6));
                helper.assertTrue(!Plating.isPlated(sea.level, at(sea, 5, 2, 0)) && !Plating.isPlated(sea.level, at(sea, -5, 2, 0)), "nothing comes off");
            });
            plan.then(12, () -> {
                shoot.run();
                DevTest.LOG.info("PLATING second beam: {} left, mine: {} left", wall(sea, 5), wall(sea, -6));
                DevTest.LOG.info("PLATING giants again: {} crushed, {} split", rubble.getAsInt(), cracks.getAsInt());
                helper.assertTrue(rubble.getAsInt() > 0 && cracks.getAsInt() > 0, "giants do nothing: " + rubble.getAsInt() + " " + cracks.getAsInt());
                helper.assertTrue(wall(sea, 5) < 20 && wall(sea, -6) < 50, "it holds forever: " + wall(sea, 5) + " " + wall(sea, -6));
            });
            sea.run(280, plan::run);
        }

        static void nuke(GameTestHelper helper) {
            Sea sea = sea(helper, 5, 24);
            ServerPlayer owner = sea.player(-40, YARD, -40);
            BlockPos pos = pylon(sea, owner, 0, 0);
            UraniumBlaze blaze = MetalTests.blaze(sea, Metal.URANIUM, -13, 0);
            int[] gone = {-1};
            sea.run(590, tick -> {
                if (tick == 40) blaze.setHealth(3);
                if (blaze.isAlive()) return false;
                if (gone[0] < 0) gone[0] = tick;
                // Before it puts everything back.
                if (tick < gone[0] + 60) return false;
                int inside = 0, outside = 0;
                for (int x = -24; x <= 24; x++) for (int z = -24; z <= 24; z++) {
                    BlockPos ground = at(sea, x, -1, z);
                    if (!sea.level.getBlockState(ground).isAir()) continue;
                    if (ground.closerThan(pos, Plating.NEAR)) inside++;
                    else outside++;
                }
                DevTest.LOG.info("PLATING nuclear bomb: {} holes inside, {} outside, of Alex's Caves: {}", inside, outside, ModList.get().isLoaded("alexscaves"));
                helper.assertTrue(plating(sea, pos) != null && inside == 0 && outside > 200, "holes: " + inside + " " + outside);
                return true;
            });
        }

        static void ships(GameTestHelper helper) {
            Sea sea = sea(helper, 4, 24);
            ServerPlayer player = sea.player(0, YARD, -16);
            BlockPos start = at(sea, 4, 0, -2), end = at(sea, 8, 1, 2), ashore = pylon(sea, player, 0, 0);
            for (BlockPos pos : BlockPos.betweenClosed(start, end)) sea.level.setBlockAndUpdate(pos, Blocks.OAK_PLANKS.defaultBlockState());
            BlockPos second = at(sea, -20, 0, -20), secondEnd = at(sea, -16, 2, -16);
            for (BlockPos pos : BlockPos.betweenClosed(second, secondEnd.below(2))) sea.level.setBlockAndUpdate(pos, Blocks.OAK_PLANKS.defaultBlockState());
            sea.level.setBlockAndUpdate(at(sea, -18, 0, -18), Blocks.REDSTONE_BLOCK.defaultBlockState());
            BlockPos aboard = at(sea, -18, 1, -18);
            PylonTests.place(player, CreateTests.Inside.packed(sea, player, Metal.ZINC), aboard.below());
            helper.assertTrue(plating(sea, aboard) != null, "not placed on what becomes a ship");
            BlockPos[] ship = new BlockPos[2];
            Supplier<Integer> left = () -> {
                int count = 0;
                for (BlockPos pos : BlockPos.betweenClosed(ship[0], ship[0].offset(end.subtract(start)))) if (sea.level.getBlockState(pos).is(Blocks.OAK_PLANKS)) count++;
                return count;
            };
            Runnable blast = () -> {
                Vec3 real = io.github.ashrielv.thebrine.compat.SubLevels.outside(sea.level, ship[0], Vec3.atCenterOf(ship[0].offset(2, 2, 2)));
                sea.level.explode(null, real.x, real.y, real.z, 4, Level.ExplosionInteraction.BLOCK);
            };
            Plan plan = new Plan();
            plan.then(5, () -> Wrecks.scrap(sea.level, Vec3.atCenterOf(at(sea, 0, 0, 0)), 40));
            plan.then(10, () -> {
                ship[0] = CreateTests.Inside.assemble(sea, start, end);
                ship[1] = CreateTests.Inside.assemble(sea, second, secondEnd);
            });
            plan.then(30, () -> {
                helper.assertTrue(left.get() == 50, "not all aboard: " + left.get());
                blast.run();
                DevTest.LOG.info("PLATING ship: {} left after a blast", left.get());
                helper.assertTrue(left.get() == 50, "the ship is damaged: " + left.get());
            });
            plan.then(12, () -> {
                blast.run();
                DevTest.LOG.info("PLATING ship: {} left after another", left.get());
                helper.assertTrue(left.get() < 50, "the blast does not reach it");
                BlockPos moved = ship[1].offset(aboard.subtract(second)), deck = ship[1], ground = at(sea, -14, -1, -18);
                helper.assertTrue(plating(sea, moved) != null && Plating.all(sea.level).contains(plating(sea, moved)), "does nothing aboard");
                helper.assertTrue(Plating.isPlated(sea.level, deck) && Plating.isPlated(sea.level, ground) && !Plating.isPlated(sea.level, at(sea, -2, -1, -18)), "looks after the wrong ones");
                helper.assertTrue(!mine(sea, player, deck) && !mine(sea, player, ground) && mine(sea, player, deck), "does not hold aboard");
            });
            sea.run(490, plan::run);
        }
    }
}
