package thebrinetest;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.github.ashrielv.thebrine.compat.create.AidMode;
import io.github.ashrielv.thebrine.compat.create.CircleMode;
import io.github.ashrielv.thebrine.compat.create.DropMode;
import io.github.ashrielv.thebrine.compat.create.ShieldMode;
import io.github.ashrielv.thebrine.compat.create.SwapMode;
import io.github.ashrielv.thebrine.compat.create.TargetMode;
import io.github.ashrielv.thebrine.metal.Bastion;
import io.github.ashrielv.thebrine.metal.BoneBlaze;
import io.github.ashrielv.thebrine.metal.Bulwark;
import io.github.ashrielv.thebrine.metal.Gale;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.MithrilDash;
import io.github.ashrielv.thebrine.pet.Mount;
import io.github.ashrielv.thebrine.prism.PrismEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.WeightedPressurePlateBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

import java.util.List;

import static thebrinetest.Sea.YARD;

/** The second batch of what blazes do up in a prism. */
@GameTestHolder("the_brine_prism")
@PrefixGameTestTemplate(false)
public final class PrismPowerTests {
    private PrismPowerTests() {
    }

    /** There is one panel, but it says something else with a prism, and neither of both is forgotten. */
    @GameTest(template = "pad", timeoutTicks = 300)
    public static void panelsRemember(GameTestHelper helper) {
        Inside.panels(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 700)
    public static void tinShrieks(GameTestHelper helper) {
        Inside.tin(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void bronzeRaisesCompanions(GameTestHelper helper) {
        Inside.bronze(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void brassPlaysOn(GameTestHelper helper) {
        Inside.brass(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void platinumDigs(GameTestHelper helper) {
        Inside.platinum(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void uraniumShoots(GameTestHelper helper) {
        Inside.uranium(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void electrumTakesAlong(GameTestHelper helper) {
        Inside.electrum(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900, batch = "ships")
    public static void electrumTeleportsShips(GameTestHelper helper) {
        Inside.teleport(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900, batch = "ships")
    public static void mithrilDashes(GameTestHelper helper) {
        Inside.dash(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void constantanWalls(GameTestHelper helper) {
        Inside.bulwark(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900, batch = "ships")
    public static void constantanWallsHulls(GameTestHelper helper) {
        Inside.hulls(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void aluminumBlows(GameTestHelper helper) {
        Inside.gale(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900, batch = "ships")
    public static void aluminumPushesShips(GameTestHelper helper) {
        Inside.sail(helper);
    }

    /** Refers to other mods, so it must not be loaded before a test needs it. */
    static final class Inside {
        private static final int UP = PrismTests.Inside.UP;

        @Nullable
        static ScrollValueBehaviour panel(Sea sea, BlockPos pos) {
            return ((SmartBlockEntity) sea.level.getBlockEntity(pos)).getBehaviour(ScrollValueBehaviour.TYPE);
        }

        static void set(Sea sea, BlockPos pos, int value) {
            ScrollValueBehaviour panel = panel(sea, pos);
            sea.helper.assertTrue(panel != null, "no panel on " + sea.level.getBlockState(pos));
            panel.setValue(value);
        }

        /** On its side, with a block behind it for the signal, a prism that points along the x axis, and a floor. Returns where the pylon was put on a ship. */
        static void hull(Sea sea, ServerPlayer player, Metal metal, BlockPos base) {
            for (int x = -1; x <= 4; x++) for (int z = -1; z <= 1; z++) sea.level.setBlockAndUpdate(base.offset(x, -1, z), Blocks.IRON_BLOCK.defaultBlockState());
            sea.level.setBlockAndUpdate(base, Blocks.STONE.defaultBlockState());
            PylonTests.useOn(player, CreateTests.Inside.packed(sea, player, metal), base, Direction.EAST);
            PrismTests.Inside.put(sea, player, base.east());
        }

        static BlockPos launch(Sea sea, BlockPos base) {
            BlockPos at = CreateTests.Inside.assemble(sea, base.offset(-1, -1, -1), base.offset(4, 1, 1));
            return find(sea, at);
        }

        static BlockPos find(Sea sea, BlockPos near) {
            for (BlockPos pos : BlockPos.betweenClosed(near.offset(-8, -8, -8), near.offset(8, 8, 8))) if (PrismTests.Inside.pylon(sea, pos) != null) return pos.immutable();
            throw new net.minecraft.gametest.framework.GameTestAssertException("no pylon aboard");
        }

        /** A signal of this strength for the prism. */
        static void strength(Sea sea, BlockPos pylon, int power) {
            sea.level.setBlock(pylon.relative(Mount.of(sea.level.getBlockState(pylon)).top(), 2).above(), Blocks.LIGHT_WEIGHTED_PRESSURE_PLATE.defaultBlockState().setValue(WeightedPressurePlateBlock.POWER, power), 3);
        }

        static Bastion shield(Sea sea, BlockPos pos) {
            return ((Bulwark) PrismTests.Inside.pylon(sea, pos).power()).shield();
        }

        static String text(Bastion shield) {
            StringBuilder text = new StringBuilder();
            for (Direction side : Direction.values()) text.append(side.getName().charAt(0)).append(shield.health(side)).append(' ');
            return text.append("of ").append(shield.strength()).append(" half ").append(shield.cube().half()).toString();
        }

        static Entity arrow(Sea sea, ServerPlayer owner, Vec3 from, Vec3 speed) {
            Arrow arrow = EntityType.ARROW.create(sea.level);
            arrow.moveTo(sea.origin.add(from));
            arrow.setDeltaMovement(speed);
            arrow.setOwner(owner);
            sea.level.addFreshEntity(arrow);
            return arrow;
        }

        static void bulwark(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 21, 28);
            ServerPlayer owner = sea.player(-14, YARD, -12);
            BlockPos pos = PrismTests.Inside.hanging(sea, owner, Metal.CONSTANTAN, -12, 4, 0);
            PrismTests.Inside.wake(sea, pos, true);
            Plan plan = new Plan();
            Entity[] shots = new Entity[4];
            float[] left = {0};
            java.util.function.DoubleSupplier wall = () -> shield(sea, pos).cube().middle().x + shield(sea, pos).cube().half() - sea.origin.x;
            java.util.function.ToDoubleFunction<Entity> walk = one -> {
                Vec3 before = one.position();
                for (int i = 0; i < 12; i++) one.move(MoverType.SELF, new Vec3(-0.5, 0, 0));
                double way = before.x - one.getX();
                one.moveTo(before);
                return way;
            };
            Mob husk = sea.still(EntityType.HUSK, 3.5, YARD, 0.5);
            plan.then(UP, () -> {
                PrismTests.Inside.isUp(sea, pos);
                helper.assertTrue(!shield(sea, pos).stands(Direction.EAST), "a wall without a signal");
                strength(sea, pos, 5);
            });
            plan.then(20, () -> {
                DevTest.LOG.info("PRISM wall at {}: {}", wall.getAsDouble(), text(shield(sea, pos)));
                for (Direction side : Direction.values()) helper.assertTrue(shield(sea, pos).stands(side) == (side == Direction.EAST), "wrong wall: " + side);
                helper.assertTrue(shield(sea, pos).health(Direction.EAST) == 30 && Math.abs(wall.getAsDouble() + 4) < 0.01, "wall at " + wall.getAsDouble());
                left[0] = 30;
                // Against it, past it, and out through it.
                shots[0] = arrow(sea, owner, new Vec3(1, YARD + 4.5, 0.5), new Vec3(-2, 0, 0));
                shots[1] = arrow(sea, owner, new Vec3(1, YARD + 10.5, 0.5), new Vec3(-2, 0, 0));
                shots[2] = arrow(sea, owner, new Vec3(-7, YARD + 6.5, 0.5), new Vec3(2, 0, 0));
            });
            plan.then(6, () -> {
                float health = shield(sea, pos).health(Direction.EAST);
                DevTest.LOG.info("PRISM wall has {} left, arrows {} {} {}", health, shots[0].isRemoved(), sea.offset(shots[1]), sea.offset(shots[2]));
                helper.assertTrue(shots[0].isRemoved() && health < 30 && health > 20, "the arrow: " + health);
                helper.assertTrue(!shots[1].isRemoved() && sea.offset(shots[1]).x < -5, "the one above it");
                helper.assertTrue(!shots[2].isRemoved() && sea.offset(shots[2]).x > -2, "the one from behind");
                helper.assertTrue(walk.applyAsDouble(husk) > 5.5, "stops people");
                set(sea, pos, ShieldMode.ENTITIES.ordinal());
                sea.level.setBlockAndUpdate(BlockPos.containing(sea.origin.x - 6, sea.origin.y + YARD, sea.origin.z), Blocks.GLASS.defaultBlockState());
            });
            plan.then(6, () -> {
                double way = walk.applyAsDouble(husk);
                DevTest.LOG.info("PRISM wall lets a husk {} far", way);
                // Up to the wall, less half of its own width.
                helper.assertTrue(way > 5.5 || way < 0.1, "stopped where there is nothing: " + way);
                husk.moveTo(sea.origin.add(-0.5, YARD, 0.5));
            });
            plan.then(2, () -> {
                double way = walk.applyAsDouble(husk);
                DevTest.LOG.info("PRISM wall lets a husk {} far from closer", way);
                helper.assertTrue(way > 2.5 && way < 3.5, "gets " + way + " far");
                husk.moveTo(sea.origin.add(10, YARD, 10));
                left[0] = shield(sea, pos).health(Direction.EAST);
                sea.level.explode(null, sea.origin.x - 2, sea.origin.y + YARD + 1.5, sea.origin.z + 0.5, 2, Level.ExplosionInteraction.TNT);
            });
            plan.then(2, () -> {
                float health = shield(sea, pos).health(Direction.EAST);
                DevTest.LOG.info("PRISM wall has {} of {} left after a blast", health, left[0]);
                helper.assertTrue(health < left[0] && sea.level.getBlockState(BlockPos.containing(sea.origin.x - 6, sea.origin.y + YARD, sea.origin.z)).is(Blocks.GLASS), "the blast got through");
                left[0] = health;
                strength(sea, pos, 10);
            });
            plan.then(4, () -> helper.assertTrue(wall.getAsDouble() > -3.9 && wall.getAsDouble() < 0, "it jumps: " + wall.getAsDouble()));
            plan.then(30, () -> {
                helper.assertTrue(Math.abs(wall.getAsDouble() - 1) < 0.01, "wall at " + wall.getAsDouble());
                left[0] = shield(sea, pos).health(Direction.EAST);
                PrismTests.Inside.fuel(sea, pos, "constantan");
            });
            plan.then(30, () -> {
                DevTest.LOG.info("PRISM wall with fuel at {}: {}", wall.getAsDouble(), text(shield(sea, pos)));
                helper.assertTrue(shield(sea, pos).cube().half() == 7.5 && Math.abs(wall.getAsDouble() - 1) < 0.01 && shield(sea, pos).strength() == 60, "not larger");
                helper.assertTrue(shield(sea, pos).health(Direction.EAST) >= left[0] + 30, "not stronger");
                // Far more than it can take.
                shots[3] = arrow(sea, owner, new Vec3(12, YARD + 10.5, 0.5), new Vec3(-40, 0, 0));
            });
            plan.then(3, () -> {
                helper.assertTrue(!shield(sea, pos).stands(Direction.EAST), "too strong: " + text(shield(sea, pos)));
                strength(sea, pos, 0);
            });
            plan.then(50, () -> {
                helper.assertTrue(!shield(sea, pos).stands(Direction.EAST), "there without a signal");
                strength(sea, pos, 1);
            });
            plan.then(20, () -> helper.assertTrue(shield(sea, pos).stands(Direction.EAST) && Math.abs(wall.getAsDouble() + 8) < 0.01, "not back: " + wall.getAsDouble()));
            sea.run(890, plan::run);
        }

        /** One wall that keeps a wreck away, and one that is on a ship itself. */
        static void hulls(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 22, 36);
            ServerPlayer owner = sea.player(-14, YARD, -20);
            BlockPos pos = PrismTests.Inside.hanging(sea, owner, Metal.CONSTANTAN, -12, 4, -8), base = CreateTests.Inside.at(sea, -12, 10).above(12);
            PrismTests.Inside.wake(sea, pos, true);
            hull(sea, owner, Metal.CONSTANTAN, base);
            sea.level.setBlockAndUpdate(base, Blocks.REDSTONE_BLOCK.defaultBlockState());
            BlockPos[] there = new BlockPos[1];
            ServerSubLevel[] ships = new ServerSubLevel[2];
            Entity[] shot = new Entity[1];
            double[] least = {100};
            Plan plan = new Plan();
            plan.then(UP, () -> {
                strength(sea, pos, 5);
                PrismTests.Inside.trigger(sea, base.east(), true);
                set(sea, pos, ShieldMode.SUB_LEVELS.ordinal());
                there[0] = launch(sea, base);
                ships[0] = PrismTests.Inside.ship(sea, there[0]);
            });
            plan.then(25, () -> {
                helper.assertTrue(shield(sea, pos).stands(Direction.EAST) && shield(sea, there[0]).stands(Direction.EAST), "no walls: " + text(shield(sea, there[0])));
                BlockPos wreck = CreateTests.Inside.at(sea, 0, -8).above(4);
                for (BlockPos one : BlockPos.betweenClosed(wreck, wreck.offset(1, 0, 1))) sea.level.setBlockAndUpdate(one, Blocks.OAK_PLANKS.defaultBlockState());
                ships[1] = PrismTests.Inside.ship(sea, CreateTests.Inside.assemble(sea, wreck, wreck.offset(1, 0, 1)));
                RigidBodyHandle.of(ships[1]).addLinearAndAngularVelocity(new Vector3d(-6, 0, 0), new Vector3d());
                Vec3 nose = io.github.ashrielv.thebrine.compat.SubLevels.outside(sea.level, there[0], there[0].getCenter().add(21, 0, 0)).subtract(sea.origin);
                shot[0] = arrow(sea, owner, nose, new Vec3(-2, 0, 0));
            });
            plan.then(40, () -> {
                DevTest.LOG.info("PRISM hull: the wreck got to {}, the wall on the ship has {}", least[0], text(shield(sea, there[0])));
                helper.assertTrue(least[0] > -4.3 && least[0] < -2.5, "the wreck got to " + least[0]);
                helper.assertTrue(middle(ships[1]).x - sea.origin.x > least[0] + 1.5, "no bounce");
                helper.assertTrue(shot[0].isRemoved() && shield(sea, there[0]).health(Direction.EAST) < 30, "no wall for the ship");
            });
            sea.run(890, tick -> {
                if (ships[0] != null) hold(ships[0]);
                if (ships[1] != null) {
                    Vector3d fall = RigidBodyHandle.of(ships[1]).getLinearVelocity(new Vector3d());
                    RigidBodyHandle.of(ships[1]).addLinearAndAngularVelocity(new Vector3d(0, -fall.y, 0), new Vector3d());
                    least[0] = Math.min(least[0], ships[1].boundingBox().minX() - sea.origin.x);
                }
                return plan.run(tick);
            });
        }

        static PrismEntity chamber(Sea sea, BlockPos pylon) {
            return (PrismEntity) sea.level.getBlockEntity(pylon.relative(Mount.of(sea.level.getBlockState(pylon)).top()));
        }

        /** The one in front has no fuel and washes, the one behind it gets some, and blaze powder later on. */
        static void gale(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 23, 28);
            ServerPlayer player = sea.player(-14, YARD, -13);
            BlockPos alone = PrismTests.Inside.hanging(sea, player, Metal.ALUMINUM, -12, 1, -6), wide = PrismTests.Inside.hanging(sea, player, Metal.ALUMINUM, -12, 1, 6);
            // A water source that cannot get away, and a wall for only one of the nine.
            sea.level.setBlockAndUpdate(alone.offset(5, 0, 0), Blocks.IRON_BARS.defaultBlockState().setValue(IronBarsBlock.WATERLOGGED, true));
            sea.level.setBlockAndUpdate(wide.offset(6, 1, 0), Blocks.STONE.defaultBlockState());
            for (BlockPos pos : List.of(alone, wide)) PrismTests.Inside.wake(sea, pos, true);
            IItemHandler side = sea.level.getCapability(Capabilities.ItemHandler.BLOCK, wide.east(), Direction.NORTH), top = sea.level.getCapability(Capabilities.ItemHandler.BLOCK, wide.east(), Direction.UP);
            ItemEntity[] items = new ItemEntity[2];
            Mob[] pigs = new Mob[2];
            Plan plan = new Plan();
            plan.then(UP, () -> {
                helper.assertTrue(top == null && side != null, "the wrong sides are open");
                helper.assertTrue(side.insertItem(0, new ItemStack(Items.GUNPOWDER, 4), false).getCount() == 4, "takes anything");
                helper.assertTrue(side.insertItem(0, new ItemStack(Items.BLAZE_POWDER, 20), true).getCount() == 4 && chamber(sea, wide).store().isEmpty(), "how much fits in");
                PrismTests.Inside.fuel(sea, wide, "aluminum");
                for (BlockPos pos : List.of(alone, wide)) PrismTests.Inside.trigger(sea, pos, true);
            });
            plan.then(4, () -> {
                float[] one = ((Gale) PrismTests.Inside.pylon(sea, alone).power()).wind().lengths(), nine = ((Gale) PrismTests.Inside.pylon(sea, wide).power()).wind().lengths();
                DevTest.LOG.info("PRISM winds: {} and {}", one, nine);
                helper.assertTrue(one.length == 1 && nine.length == 9, "wrong number");
                int stopped = 0;
                for (float length : nine) if (length < 4) stopped++;
                helper.assertTrue(stopped == 1 && nine[4] == 32, "not one by one");
                // Something to wash, and something that gets carried away.
                items[0] = new ItemEntity(sea.level, sea.origin.x + 1, sea.origin.y + YARD + 1.2, sea.origin.z - 5.5, new ItemStack(Items.RED_WOOL, 4), 0, 0, 0);
                sea.level.addFreshEntity(items[0]);
                items[0].setPickUpDelay(400);
                sea.level.setBlockAndUpdate(alone.offset(20, 0, 0), Blocks.STONE.defaultBlockState());
                // The stream runs above the floor, so there has to be something for it to lie on.
                for (int x = 6; x <= 20; x++) sea.level.setBlockAndUpdate(alone.offset(x, -1, 0), Blocks.STONE.defaultBlockState());
                pigs[0] = pig(sea, -7, 6.5);
            });
            plan.then(60, () -> {
                DevTest.LOG.info("PRISM wind has carried a pig to {}", sea.offset(pigs[0]));
                helper.assertTrue(sea.offset(pigs[0]).x > 0, "the pig is still at " + sea.offset(pigs[0]));
                pigs[0].discard();
                for (int z = -1; z <= 1; z++) sea.level.setBlockAndUpdate(wide.offset(18, -1, z), Blocks.STONE.defaultBlockState());
                items[1] = new ItemEntity(sea.level, sea.origin.x + 1, sea.origin.y + YARD + 1.2, sea.origin.z + 6.5, new ItemStack(Items.RAW_IRON, 2), 0, 0, 0);
                sea.level.addFreshEntity(items[1]);
                items[1].setPickUpDelay(600);
                helper.assertTrue(side.insertItem(0, new ItemStack(Items.BLAZE_POWDER, 2), false).isEmpty() && side.extractItem(0, 1, false).isEmpty(), "gives it back");
            });
            plan.then(30, () -> helper.assertTrue(chamber(sea, wide).store().count(one -> one.is(Items.BLAZE_POWDER)) == 1, "powder: " + chamber(sea, wide).store().all()));
            plan.then(170, () -> {
                List<ItemEntity> all = sea.level.getEntitiesOfClass(ItemEntity.class, MetalTests.around(sea));
                DevTest.LOG.info("PRISM winds have made {}, powder {}", all, chamber(sea, wide).store().all());
                helper.assertTrue(all.stream().anyMatch(one -> one.getItem().is(Items.WHITE_WOOL)), "not washed");
                helper.assertTrue(all.stream().anyMatch(one -> one.getItem().is(Items.IRON_INGOT)), "not blasted");
                // A third of it, and only one of the two signals that it needs.
                set(sea, alone, 16);
                PrismTests.Inside.trigger(sea, wide, false);
                chamber(sea, wide).store().add(new ItemStack(Items.BLAZE_POWDER, 3));
                sea.level.setBlockAndUpdate(alone.offset(20, 0, 0), Blocks.AIR.defaultBlockState());
            });
            plan.then(14, () -> {
                float[] one = ((Gale) PrismTests.Inside.pylon(sea, alone).power()).wind().lengths();
                helper.assertTrue(one.length == 1 && one[0] == 16, "the panel says half: " + java.util.Arrays.toString(one));
                helper.assertTrue(((Gale) PrismTests.Inside.pylon(sea, wide).power()).wind().lengths().length == 0, "blows without a signal");
                sea.level.destroyBlock(wide.east(), true);
            });
            plan.then(2, () -> {
                int powder = sea.level.getEntitiesOfClass(ItemEntity.class, MetalTests.around(sea)).stream().filter(one -> one.getItem().is(Items.BLAZE_POWDER)).mapToInt(one -> one.getItem().getCount()).sum();
                helper.assertTrue(powder >= 3 && powder <= 4, "lost its powder: " + powder);
            });
            sea.run(890, plan::run);
        }

        private static Mob pig(Sea sea, double x, double z) {
            Pig pig = EntityType.PIG.create(sea.level);
            pig.goalSelector.removeAllGoals(goal -> true);
            pig.moveTo(sea.origin.add(x, YARD, z));
            sea.level.addFreshEntity(pig);
            return pig;
        }

        /** The same ship with one, and with nine streams. */
        static void sail(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 24, 36);
            ServerPlayer owner = sea.player(-14, YARD, -20);
            BlockPos[] bases = {CreateTests.Inside.at(sea, 0, -12).above(12), CreateTests.Inside.at(sea, 0, 12).above(12)}, there = new BlockPos[2];
            for (BlockPos base : bases) {
                hull(sea, owner, Metal.ALUMINUM, base);
                sea.level.setBlockAndUpdate(base, Blocks.REDSTONE_BLOCK.defaultBlockState());
            }
            PrismTests.Inside.fuel(sea, bases[1].east(), "aluminum");
            double[][] speeds = new double[2][3];
            int[] since = {-1};
            Plan plan = new Plan();
            plan.then(UP, () -> {
                for (int i = 0; i < 2; i++) there[i] = launch(sea, bases[i]);
                for (BlockPos pos : there) sea.level.setBlockAndUpdate(pos.east(2).above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                since[0] = 0;
            });
            plan.then(12, () -> chamber(sea, there[1]).store().add(new ItemStack(Items.BLAZE_POWDER, 4)));
            plan.then(12, () -> {
                double mass = PrismTests.Inside.ship(sea, there[0]).getMassTracker().getMass();
                DevTest.LOG.info("PRISM sails: {} kpg, one stream {}, nine {} and hot {}", mass, speeds[0][0], speeds[1][0], speeds[1][1]);
                // To the back, in blocks per second for each second.
                double usual = 138.2 / mass;
                helper.assertTrue(speeds[0][0] < 0 && Math.abs(-speeds[0][0] / usual - 1) < 0.35, "one: " + speeds[0][0] + " instead of " + -usual);
                // Three of the nine blow against its own deck. The one alone is worth two.
                helper.assertTrue(speeds[1][0] / speeds[0][0] > 2.7 && speeds[1][0] / speeds[0][0] < 3.3, "nine: " + speeds[1][0]);
                helper.assertTrue(speeds[1][1] / speeds[1][0] > 1.6 && speeds[1][1] / speeds[1][0] < 2.2, "hot: " + speeds[1][1]);
            });
            sea.run(890, tick -> {
                if (since[0] >= 0) {
                    since[0]++;
                    for (int i = 0; i < 2; i++) {
                        ServerSubLevel ship = PrismTests.Inside.ship(sea, there[i]);
                        if (ship == null) continue;
                        // What it has gained in a tick. It never gets any faster than that.
                        double gained = RigidBodyHandle.of(ship).getLinearVelocity(new Vector3d()).x * 20;
                        if (since[0] == 11) speeds[i][0] = gained;
                        if (since[0] == 22) speeds[i][1] = gained;
                        hold(ship);
                    }
                }
                return plan.run(tick);
            });
        }

        /** Nothing falls, and nothing turns. */
        static void hold(ServerSubLevel ship) {
            RigidBodyHandle handle = RigidBodyHandle.of(ship);
            handle.addLinearAndAngularVelocity(handle.getLinearVelocity(new Vector3d()).negate(), handle.getAngularVelocity(new Vector3d()).negate());
        }

        static Vec3 middle(ServerSubLevel ship) {
            AABB box = new AABB(ship.boundingBox().minX(), ship.boundingBox().minY(), ship.boundingBox().minZ(), ship.boundingBox().maxX(), ship.boundingBox().maxY(), ship.boundingBox().maxZ());
            return box.getCenter();
        }

        static void wall(Sea sea, BlockPos from, BlockPos to, Block block) {
            for (BlockPos pos : BlockPos.betweenClosed(from, to)) sea.level.setBlockAndUpdate(pos, block.defaultBlockState());
        }

        static int left(Sea sea, BlockPos from, BlockPos to, Block block) {
            int count = 0;
            for (BlockPos pos : BlockPos.betweenClosed(from, to)) if (sea.level.getBlockState(pos).is(block)) count++;
            return count;
        }

        static void panels(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 12, 12);
            ServerPlayer player = sea.player(0, YARD, 8);
            BlockPos gold = CreateTests.Inside.at(sea, 0, 0), lead = CreateTests.Inside.at(sea, -6, 0);
            PylonTests.place(player, CreateTests.Inside.packed(sea, player, Metal.GOLD), gold.below());
            PylonTests.place(player, CreateTests.Inside.packed(sea, player, Metal.LEAD), lead.below());
            sea.run(200, tick -> {
                if (tick == 5) {
                    set(sea, gold, AidMode.OWN.ordinal());
                    set(sea, lead, TargetMode.ALWAYS.ordinal());
                    PrismTests.Inside.put(sea, player, gold);
                    PrismTests.Inside.put(sea, player, lead);
                }
                if (tick == 10) {
                    helper.assertTrue(panel(sea, lead) == null, "lead has nothing to choose from up there");
                    helper.assertTrue(panel(sea, gold).getValue() == AidMode.EVERYONE.ordinal(), "the prism of gold has its own: " + panel(sea, gold).getValue());
                    // As if the world were loaded again.
                    for (BlockPos pos : new BlockPos[]{gold, lead}) {
                        CompoundTag tag = sea.level.getBlockEntity(pos).saveWithFullMetadata(sea.level.registryAccess());
                        sea.level.getBlockEntity(pos).loadWithComponents(tag, sea.level.registryAccess());
                    }
                    sea.level.destroyBlock(gold.above(), false);
                    sea.level.destroyBlock(lead.above(), false);
                }
                if (tick == 15) {
                    helper.assertTrue(panel(sea, gold).getValue() == AidMode.OWN.ordinal() && panel(sea, lead).getValue() == TargetMode.ALWAYS.ordinal(), "forgotten: " + panel(sea, gold).getValue() + " and " + panel(sea, lead).getValue());
                    set(sea, gold, AidMode.EVERYONE.ordinal());
                    PrismTests.Inside.put(sea, player, gold);
                }
                if (tick == 20) set(sea, gold, AidMode.OWN.ordinal());
                if (tick == 22) sea.level.destroyBlock(gold.above(), false);
                if (tick == 25) {
                    helper.assertTrue(panel(sea, gold).getValue() == AidMode.EVERYONE.ordinal(), "the cage has what was meant for the prism");
                    PrismTests.Inside.put(sea, player, gold);
                }
                if (tick < 30) return false;
                helper.assertTrue(panel(sea, gold).getValue() == AidMode.OWN.ordinal(), "the prism has forgotten it");
                return true;
            });
        }

        static void tin(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 13, 28);
            ServerPlayer player = sea.player(-24, YARD, 0);
            BlockPos cold = PrismTests.Inside.hanging(sea, player, Metal.TIN, -20, -14), hot = PrismTests.Inside.hanging(sea, player, Metal.TIN, -20, 14);
            Husk near = PrismTests.Inside.target(sea, 10, -14, 100), side = PrismTests.Inside.target(sea, -12, -7, 100), far = PrismTests.Inside.target(sea, 10, 14, 100);
            Pig pig = PrismTests.Inside.still(sea.add(EntityType.PIG, 4, YARD, -14)) instanceof Pig one ? one : null, other = PrismTests.Inside.still(sea.add(EntityType.PIG, 4, YARD, 14)) instanceof Pig one ? one : null;
            // It goes through walls.
            wall(sea, CreateTests.Inside.at(sea, 0, 12), CreateTests.Inside.at(sea, 0, 16).above(3), Blocks.STONE);
            PrismTests.Inside.wake(sea, cold, true);
            PrismTests.Inside.wake(sea, hot, true);
            sea.run(700, tick -> {
                if (tick == 10) set(sea, hot, TargetMode.ALL.ordinal());
                if (tick == UP - 30) PrismTests.Inside.fuel(sea, hot, "tin");
                if (tick == UP) {
                    PrismTests.Inside.isUp(sea, cold, hot);
                    helper.assertTrue(near.getEffect(MobEffects.WEAKNESS) == null, "without a signal");
                    PrismTests.Inside.trigger(sea, cold, true);
                    PrismTests.Inside.trigger(sea, hot, true);
                }
                if (tick == UP + 35) {
                    MobEffectInstance weak = near.getEffect(MobEffects.WEAKNESS), weaker = far.getEffect(MobEffects.WEAKNESS), slow = far.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
                    helper.assertTrue(weak != null && weak.getAmplifier() == 0 && near.getEffect(MobEffects.MOVEMENT_SLOWDOWN) == null, "without fuel: " + near.getActiveEffects());
                    helper.assertTrue(weaker != null && weaker.getAmplifier() == 1 && slow != null && slow.getAmplifier() == 1, "with fuel: " + far.getActiveEffects());
                    helper.assertTrue(side.getActiveEffects().isEmpty(), "beside the cone: " + side.getActiveEffects());
                    helper.assertTrue(pig.getActiveEffects().isEmpty() && !other.getActiveEffects().isEmpty() && player.getActiveEffects().isEmpty(), "pigs: %s and %s".formatted(pig.getActiveEffects(), other.getActiveEffects()));
                    near.removeAllEffects();
                }
                if (tick == UP + 150) helper.assertTrue(near.getActiveEffects().isEmpty(), "too early");
                if (tick < UP + 200) return false;
                helper.assertTrue(near.getEffect(MobEffects.WEAKNESS) != null, "not again after 8 seconds");
                return true;
            });
        }

        static List<BoneBlaze> crew(Sea sea) {
            return sea.level.getEntitiesOfClass(BoneBlaze.class, new AABB(CreateTests.Inside.at(sea, 0, 0)).inflate(28), LivingEntity::isAlive);
        }

        static void bronze(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 14, 28);
            BlockPos cold = null, hot = null;
            ServerPlayer player = sea.player(-20, YARD, 0), friend = sea.player(-20, YARD, 4);
            cold = PrismTests.Inside.hanging(sea, player, Metal.BRONZE, -10, -8);
            hot = PrismTests.Inside.hanging(sea, player, Metal.BRONZE, -10, 8);
            BlockPos small = cold, large = hot;
            PrismTests.Inside.wake(sea, cold, true);
            PrismTests.Inside.wake(sea, hot, true);
            Vec3 in = new Vec3(-10 + 4.2, YARD, -7.5), wide = new Vec3(-10 + 5, YARD, 8.5), out = new Vec3(-20, YARD, 0);
            sea.run(900, tick -> {
                if (tick == 10) set(sea, small, CircleMode.OWNER.ordinal());
                if (tick == UP - 30) PrismTests.Inside.fuel(sea, large, "bronze");
                if (tick == UP) {
                    PrismTests.Inside.isUp(sea, small, large);
                    PrismTests.Inside.trigger(sea, small, true);
                    PrismTests.Inside.trigger(sea, large, true);
                }
                if (tick == UP + 10) sea.put(friend, in.x, in.y, in.z);
                if (tick == UP + 20) {
                    helper.assertTrue(crew(sea).isEmpty(), "only its owner");
                    sea.put(friend, out.x, out.y, out.z + 4);
                    sea.put(player, in.x, in.y, in.z);
                }
                if (tick == UP + 30) {
                    List<BoneBlaze> crew = crew(sea);
                    helper.assertTrue(crew.size() == 2, crew.size() + " without fuel");
                    crew.getFirst().discard();
                    sea.put(player, out.x, out.y, out.z);
                }
                if (tick == UP + 40) {
                    helper.assertTrue(crew(sea).size() == 1, "one is gone");
                    sea.put(player, in.x, in.y, in.z);
                }
                if (tick == UP + 50) {
                    helper.assertTrue(crew(sea).size() == 2, crew(sea).size() + " after coming back");
                    sea.put(player, out.x, out.y, out.z);
                    sea.put(friend, wide.x, wide.y, wide.z);
                }
                if (tick == UP + 60) helper.assertTrue(crew(sea).size() == 6, crew(sea).size() + " with four of a friend");
                if (tick == UP + 70) sea.put(player, wide.x, wide.y, wide.z);
                if (tick < UP + 80) return false;
                helper.assertTrue(crew(sea).size() == 8, crew(sea).size() + " with four for both");
                crew(sea).forEach(BoneBlaze::discard);
                return true;
            });
        }

        static void brass(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 15, 28);
            ServerPlayer player = sea.player(-20, YARD, 0), friend = sea.player(-20, YARD, 4);
            BlockPos cold = PrismTests.Inside.hanging(sea, player, Metal.BRASS, -10, -8), hot = PrismTests.Inside.hanging(sea, player, Metal.BRASS, -10, 8);
            PrismTests.Inside.wake(sea, cold, true);
            PrismTests.Inside.wake(sea, hot, true);
            Vec3 in = new Vec3(-10 + 4.2, YARD, -7.5), wide = new Vec3(-10 + 5, YARD, 8.5), out = new Vec3(-20, YARD, 0);
            sea.run(900, tick -> {
                if (tick == UP - 30) PrismTests.Inside.fuel(sea, hot, "brass");
                if (tick == UP) {
                    PrismTests.Inside.isUp(sea, cold, hot);
                    PrismTests.Inside.trigger(sea, cold, true);
                    PrismTests.Inside.trigger(sea, hot, true);
                    for (ServerPlayer one : new ServerPlayer[]{player, friend}) {
                        one.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 1200, 1));
                        one.addEffect(new MobEffectInstance(MobEffects.LUCK, 9000));
                    }
                    sea.put(player, in.x, in.y, in.z);
                    sea.put(friend, wide.x, wide.y, wide.z);
                }
                if (tick == UP + 20) {
                    int short1 = player.getEffect(MobEffects.MOVEMENT_SPEED).getDuration(), long1 = friend.getEffect(MobEffects.MOVEMENT_SPEED).getDuration();
                    helper.assertTrue(short1 > 3450 && short1 <= 3600 && long1 > 7000 && long1 <= 7200 && player.getEffect(MobEffects.MOVEMENT_SPEED).getAmplifier() == 1, "%s and %s".formatted(short1, long1));
                    helper.assertTrue(player.getEffect(MobEffects.LUCK).getDuration() > 8900, "what lasts longer stays");
                    sea.put(player, out.x, out.y, out.z);
                    sea.put(friend, out.x, out.y, out.z + 4);
                }
                if (tick == UP + 160) {
                    helper.assertTrue(friend.getEffect(MobEffects.MOVEMENT_SPEED).getDuration() > 6900, "it still plays");
                    // The fire goes out with the signal for the pylon.
                    PrismTests.Inside.wake(sea, cold, false);
                    PrismTests.Inside.wake(sea, hot, false);
                }
                if (tick < UP + 200) return false;
                int short2 = player.getEffect(MobEffects.MOVEMENT_SPEED).getDuration(), long2 = friend.getEffect(MobEffects.MOVEMENT_SPEED).getDuration();
                helper.assertTrue(short2 > 3300 && long2 > 3200 && long2 < 3600, "%s and %s after the end".formatted(short2, long2));
                helper.assertTrue(friend.getEffect(MobEffects.LUCK).getDuration() > 8600, "nothing was added to that");
                return true;
            });
        }

        static void platinum(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 16, 28);
            ServerPlayer player = sea.player(-24, YARD, 0);
            BlockPos cold = PrismTests.Inside.hanging(sea, player, Metal.PLATINUM, -16, 2, -14), hot = PrismTests.Inside.hanging(sea, player, Metal.PLATINUM, -16, 5, 10);
            // Two layers of stone, then obsidian, and one at the very end that it does not get to.
            BlockPos a = CreateTests.Inside.at(sea, -8, -18), b = CreateTests.Inside.at(sea, -7, -10).above(4);
            wall(sea, a, b, Blocks.STONE);
            wall(sea, a.east(2), b.east(1), Blocks.OBSIDIAN);
            BlockPos c = CreateTests.Inside.at(sea, -4, 4), d = CreateTests.Inside.at(sea, -4, 16).above(10);
            wall(sea, c, d, Blocks.DEEPSLATE);
            BlockPos end = CreateTests.Inside.at(sea, 17, 10).above(5);
            wall(sea, end, end, Blocks.STONE);
            int stones = left(sea, a, b, Blocks.STONE), slates = left(sea, c, d, Blocks.DEEPSLATE);
            PrismTests.Inside.wake(sea, cold, true);
            PrismTests.Inside.wake(sea, hot, true);
            sea.run(900, tick -> {
                if (tick == 10) set(sea, hot, DropMode.NOTHING.ordinal());
                if (tick == UP - 30) PrismTests.Inside.fuel(sea, hot, "platinum");
                if (tick == UP) {
                    PrismTests.Inside.isUp(sea, cold, hot);
                    PrismTests.Inside.trigger(sea, cold, true);
                    PrismTests.Inside.trigger(sea, hot, true);
                }
                // Stone takes 8 ticks, deepslate with the better one takes 9 for 10 / 3 / 30.
                if (tick == UP + 6) helper.assertTrue(left(sea, a, b, Blocks.STONE) == stones, "too fast");
                if (tick == UP + 14) helper.assertTrue(left(sea, a, b, Blocks.STONE) == stones - 9, "after 14 ticks: %s of %s".formatted(left(sea, a, b, Blocks.STONE), stones));
                if (tick == UP + 16) helper.assertTrue(left(sea, c, d, Blocks.DEEPSLATE) == slates - 9 * 9, "the wide one: %s of %s".formatted(left(sea, c, d, Blocks.DEEPSLATE), slates));
                if (tick < UP + 60) return false;
                helper.assertTrue(left(sea, a, b, Blocks.STONE) == stones - 18 && left(sea, a.east(2), b.east(1), Blocks.OBSIDIAN) == 9 * 5, "in the end: %s of %s".formatted(left(sea, a, b, Blocks.STONE), stones));
                int cobble = sea.level.getEntitiesOfClass(ItemEntity.class, new AABB(a).inflate(12), item -> item.getItem().is(Items.COBBLESTONE)).stream().mapToInt(item -> item.getItem().getCount()).sum();
                helper.assertTrue(cobble == 18, cobble + " drops");
                helper.assertTrue(sea.level.getEntitiesOfClass(ItemEntity.class, AABB.encapsulatingFullBlocks(c, d).inflate(4), item -> item.getItem().is(Items.COBBLED_DEEPSLATE)).isEmpty(), "drops although it must not");
                helper.assertTrue(sea.level.getBlockState(end).isAir(), "not 32 blocks far");
                return true;
            });
        }

        static void uranium(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 17, 28);
            ServerPlayer player = sea.player(-24, YARD, 0);
            BlockPos cold = PrismTests.Inside.hanging(sea, player, Metal.URANIUM, -20, -14), hot = PrismTests.Inside.hanging(sea, player, Metal.URANIUM, -20, 14);
            wall(sea, CreateTests.Inside.at(sea, 0, -16), CreateTests.Inside.at(sea, 0, -12).above(3), Blocks.STONE);
            BlockPos a = CreateTests.Inside.at(sea, 0, 10), b = CreateTests.Inside.at(sea, 3, 18).above(5);
            wall(sea, a, b, Blocks.STONE);
            Husk near = PrismTests.Inside.target(sea, -3, -11, 200), out = PrismTests.Inside.target(sea, -12, -14 + 3, 200), strong = PrismTests.Inside.target(sea, -3, 9, 200);
            int stones = left(sea, a, b, Blocks.STONE);
            PrismTests.Inside.wake(sea, cold, true);
            PrismTests.Inside.wake(sea, hot, true);
            sea.run(900, tick -> {
                if (tick == UP - 30) PrismTests.Inside.fuel(sea, hot, "uranium");
                if (tick == UP) PrismTests.Inside.isUp(sea, cold, hot);
                if (tick == UP + 210) {
                    PrismTests.Inside.trigger(sea, cold, true);
                    PrismTests.Inside.trigger(sea, hot, true);
                }
                if (tick == UP + 215) {
                    helper.assertTrue(Math.abs(PrismTests.Inside.lost(near) - 30) < 1.1F && Math.abs(PrismTests.Inside.lost(strong) - 60) < 1.1F && PrismTests.Inside.lost(out) < 1.1F, "%s, %s and %s".formatted(PrismTests.Inside.lost(near), PrismTests.Inside.lost(strong), PrismTests.Inside.lost(out)));
                    helper.assertTrue(left(sea, a, b, Blocks.STONE) < stones - 10, "no hole: " + left(sea, a, b, Blocks.STONE) + " of " + stones);
                    helper.assertTrue(sea.level.getEntitiesOfClass(ItemEntity.class, AABB.encapsulatingFullBlocks(a, b).inflate(8)).isEmpty(), "something drops");
                    near.heal(200);
                    near.removeAllEffects();
                    PrismTests.Inside.trigger(sea, cold, false);
                }
                // After two seconds it is not worth much yet.
                if (tick == UP + 215 + 40) PrismTests.Inside.trigger(sea, cold, true);
                if (tick < UP + 215 + 45) return false;
                helper.assertTrue(PrismTests.Inside.lost(near) < 1.1F, "a small one does not reach that far: " + PrismTests.Inside.lost(near));
                return true;
            });
        }

        static void electrum(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 18, 28);
            ServerPlayer player = sea.player(-24, YARD, 0);
            BlockPos any = PrismTests.Inside.hanging(sea, player, Metal.ELECTRUM, -20, -10), own = PrismTests.Inside.hanging(sea, player, Metal.ELECTRUM, -20, 10);
            for (int z : new int[]{-10, 10}) wall(sea, CreateTests.Inside.at(sea, 14, z - 3), CreateTests.Inside.at(sea, 14, z + 3).above(4), Blocks.STONE);
            Husk husk = PrismTests.Inside.target(sea, -20 + 4.5, -8.6, 100), foe = PrismTests.Inside.target(sea, -20 + 4.5, 11.4, 100), beside = PrismTests.Inside.target(sea, -20 + 4.5, -5.5, 100);
            Mob friend = PrismTests.Inside.still(sea.add(EntityType.VILLAGER, -20 + 4.5, YARD, 10));
            PrismTests.Inside.wake(sea, any, true);
            PrismTests.Inside.wake(sea, own, true);
            sea.run(900, tick -> {
                if (tick == 10) set(sea, own, SwapMode.FRIENDS.ordinal());
                if (tick == UP) {
                    PrismTests.Inside.isUp(sea, any, own);
                    helper.assertTrue(husk.getX() < sea.origin.x - 10, "gone without a signal");
                    PrismTests.Inside.trigger(sea, any, true);
                    PrismTests.Inside.trigger(sea, own, true);
                }
                if (tick == UP + 3) {
                    helper.assertTrue(husk.getX() > sea.origin.x + 12 && husk.getX() < sea.origin.x + 14 && !husk.isInWall(), "the husk is at " + husk.position().subtract(sea.origin));
                    helper.assertTrue(friend.getX() > sea.origin.x + 12 && friend.getX() < sea.origin.x + 14 && foe.getX() < sea.origin.x - 10 && beside.getX() < sea.origin.x - 10, "%s, %s and %s".formatted(friend.position().subtract(sea.origin), foe.position().subtract(sea.origin), beside.position().subtract(sea.origin)));
                    husk.teleportTo(sea.origin.x - 20 + 4.5, husk.getY(), husk.getZ());
                }
                if (tick == UP + 190) helper.assertTrue(husk.getX() < sea.origin.x - 10, "too early");
                if (tick < UP + 210) return false;
                helper.assertTrue(husk.getX() > sea.origin.x + 12, "not again after 10 seconds");
                return true;
            });
        }

        /** With a pig on deck, and a wall far ahead. */
        static void teleport(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 19, 28);
            ServerPlayer player = sea.player(-24, YARD, 10);
            BlockPos base = CreateTests.Inside.at(sea, -20, 0).above(8);
            hull(sea, player, Metal.ELECTRUM, base);
            wall(sea, CreateTests.Inside.at(sea, 20, -4).above(3), CreateTests.Inside.at(sea, 20, 4).above(14), Blocks.STONE);
            BlockPos[] at = {base.east()};
            Pig pig = sea.add(EntityType.PIG, 0, YARD, 20);
            pig.goalSelector.removeAllGoals(goal -> true);
            double[] before = new double[2];
            sea.run(900, tick -> {
                if (tick == 5) at[0] = launch(sea, base);
                if (tick < 6) return false;
                ServerSubLevel ship = PrismTests.Inside.ship(sea, at[0]);
                hold(ship);
                if (tick == 8) PrismTests.Inside.wake(sea, at[0], true);
                if (tick == UP) pig.teleportTo(sea.origin.x - 19.5, base.getY() + 1.1, sea.origin.z + 0.5);
                if (tick == UP - 20) PrismTests.Inside.fuel(sea, at[0], "electrum");
                if (tick == UP + 20) {
                    PrismTests.Inside.isUp(sea, at[0]);
                    before[0] = middle(ship).x;
                    before[1] = pig.getX();
                    DevTest.LOG.info("PRISM ship at {} with a pig at {}, weighs {}", middle(ship).subtract(sea.origin), pig.position().subtract(sea.origin), ship.getMassTracker().getMass());
                    PrismTests.Inside.trigger(sea, at[0], true);
                }
                if (tick > UP + 20 && tick < UP + 30) DevTest.LOG.info("PRISM {} ship at {}, pig at {}", tick - UP - 20, middle(ship).subtract(sea.origin), pig.position().subtract(sea.origin));
                if (tick < UP + 60) return false;
                double way = middle(ship).x - before[0], carried = pig.getX() - before[1];
                helper.assertTrue(way > 33 && way < 36.5, "went " + way);
                helper.assertTrue(Math.abs(carried - way) < 0.6 && pig.getY() > base.getY() - 2, "the pig went " + carried + " instead of " + way);
                return true;
            });
        }

        /** Through one that is on its way, but not into the one that is at the end of it. */
        static void dash(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 20, 28);
            ServerPlayer player = sea.player(-24, YARD, 14);
            BlockPos base = CreateTests.Inside.at(sea, -24, 0).above(8), middle = CreateTests.Inside.at(sea, -10, -2).above(6), last = CreateTests.Inside.at(sea, 11, -2).above(6);
            hull(sea, player, Metal.MITHRIL, base);
            wall(sea, middle, middle.offset(1, 5, 4), Blocks.IRON_BLOCK);
            wall(sea, last, last.offset(1, 5, 4), Blocks.IRON_BLOCK);
            BlockPos[] at = {base.east(), middle, last};
            double[] before = new double[1];
            sea.run(900, tick -> {
                if (tick == 5) {
                    at[0] = launch(sea, base);
                    at[1] = CreateTests.Inside.assemble(sea, middle, middle.offset(1, 5, 4));
                    at[2] = CreateTests.Inside.assemble(sea, last, last.offset(1, 5, 4));
                }
                if (tick < 6) return false;
                ServerSubLevel ship = PrismTests.Inside.ship(sea, at[0]);
                for (BlockPos pos : at) hold(PrismTests.Inside.ship(sea, pos));
                if (tick == 8) PrismTests.Inside.wake(sea, at[0], true);
                if (tick == 12) set(sea, at[0], 12);
                if (tick == UP + 20) {
                    PrismTests.Inside.isUp(sea, at[0]);
                    before[0] = middle(ship).x;
                    // Twelve blocks would end inside of the first one, so it stops before that.
                    PrismTests.Inside.trigger(sea, at[0], true);
                }
                if (tick == UP + 25) {
                    double way = middle(ship).x - before[0];
                    DevTest.LOG.info("PRISM dash {} rests {}", way, ((MithrilDash) PrismTests.Inside.pylon(sea, at[0]).power()).ready(0));
                    helper.assertTrue(way > 8 && way < 10.3, "dashed " + way + " and not up to the first one");
                    PrismTests.Inside.trigger(sea, at[0], false);
                    set(sea, at[0], 26);
                }
                if (tick == UP + 27) {
                    PrismTests.Inside.trigger(sea, at[0], true);
                    before[0] = middle(ship).x;
                }
                if (tick == UP + 29) {
                    helper.assertTrue(Math.abs(middle(ship).x - before[0]) < 0.5, "without a rest");
                    PrismTests.Inside.trigger(sea, at[0], false);
                }
                if (tick == UP + 100) {
                    before[0] = middle(ship).x;
                    PrismTests.Inside.trigger(sea, at[0], true);
                }
                if (tick < UP + 105) return false;
                double way = middle(ship).x - before[0];
                DevTest.LOG.info("PRISM dash {}", way);
                // Beyond the first one, up to the second one.
                helper.assertTrue(way > 20 && way < 21.5, "dashed " + way + " and not up to the second one");
                return true;
            });
        }
    }
}
