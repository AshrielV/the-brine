package thebrinetest;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.github.ashrielv.thebrine.Config;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.Hold;
import io.github.ashrielv.thebrine.compat.Pull;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.compat.create.AidMode;
import io.github.ashrielv.thebrine.compat.create.CircleMode;
import io.github.ashrielv.thebrine.compat.create.DropMode;
import io.github.ashrielv.thebrine.compat.create.PrismNotes;
import io.github.ashrielv.thebrine.compat.create.ShieldMode;
import io.github.ashrielv.thebrine.compat.create.SwapMode;
import io.github.ashrielv.thebrine.compat.create.TargetMode;
import io.github.ashrielv.thebrine.metal.Bastion;
import io.github.ashrielv.thebrine.metal.BoneBlaze;
import io.github.ashrielv.thebrine.metal.Bulwark;
import io.github.ashrielv.thebrine.metal.ElectrumGate;
import io.github.ashrielv.thebrine.metal.EmberCaster;
import io.github.ashrielv.thebrine.metal.Gale;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.MithrilDash;
import io.github.ashrielv.thebrine.metal.NickelTether;
import io.github.ashrielv.thebrine.metal.PrismPower;
import io.github.ashrielv.thebrine.metal.Recharge;
import io.github.ashrielv.thebrine.metal.ZincBeam;
import io.github.ashrielv.thebrine.pet.BlazePylon;
import io.github.ashrielv.thebrine.pet.Mount;
import io.github.ashrielv.thebrine.prism.BlazePrism;
import io.github.ashrielv.thebrine.prism.PrismEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.WeightedPressurePlateBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

import java.util.ArrayList;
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
    public static void dawnstoneFillsItsPylon(GameTestHelper helper) {
        Inside.buffer(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void nozzleHoldsLevers(GameTestHelper helper) {
        Inside.levers(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void bronzeCompanionsNeedFuel(GameTestHelper helper) {
        Inside.crumble(helper);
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

    /** The beam, and where its shocks go, but not next to it, and not through a wall. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void platinumBurns(GameTestHelper helper) {
        Inside.glare(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void uraniumShoots(GameTestHelper helper) {
        Inside.uranium(helper);
    }

    /** Those of Subterrous, and whatever else is in that tag. */
    @GameTest(template = "pad", timeoutTicks = 900, batch = "uranium")
    public static void darkGlassesHelp(GameTestHelper helper) {
        Inside.glasses(helper);
    }

    /** The explosions of uranium and of an ordinary one also make holes into sub-levels, no matter which other mods have their own idea of explosions. */
    @GameTest(template = "pad", timeoutTicks = 900, batch = "ships")
    public static void explosionsTearShips(GameTestHelper helper) {
        Inside.tears(helper);
    }

    /** Whoever burns up on a deck leaves the stain there, and not on the ground below. */
    @GameTest(template = "pad", timeoutTicks = 900, batch = "ships")
    public static void uraniumStainsDecks(GameTestHelper helper) {
        Inside.deck(helper);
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
    public static void electrumMovesOtherShips(GameTestHelper helper) {
        Inside.ferry(helper);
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

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void dawnstoneBeams(GameTestHelper helper) {
        Inside.beam(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void dawnstoneBeamsWide(GameTestHelper helper) {
        Inside.wideBeam(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900, batch = "ships")
    public static void dawnstoneReachesShips(GameTestHelper helper) {
        Inside.beamAboard(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900, batch = "ships")
    public static void nickelKeepsDistance(GameTestHelper helper) {
        Inside.tether(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 700, batch = "ships")
    public static void nickelShowsItsStrain(GameTestHelper helper) {
        Inside.strain(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900, batch = "ships")
    public static void nickelTellsComparators(GameTestHelper helper) {
        Inside.comparators(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900, batch = "ships")
    public static void nickelIsStiff(GameTestHelper helper) {
        Inside.stiff(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 700, batch = "ships")
    public static void nickelHammock(GameTestHelper helper) {
        Inside.hammock(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900, batch = "ships")
    public static void nickelSlidesOnRails(GameTestHelper helper) {
        Inside.rails(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void zincCarriesMobs(GameTestHelper helper) {
        Inside.lift(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900, batch = "ships")
    public static void zincHoldsShips(GameTestHelper helper) {
        Inside.grip(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void ordinaryThrowsCharges(GameTestHelper helper) {
        Inside.charges(helper);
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
                for (BlockPos pos : there) Arrows.watch(PrismTests.Inside.ship(sea, pos));
                since[0] = 0;
            });
            plan.then(12, () -> chamber(sea, there[1]).store().add(new ItemStack(Items.BLAZE_POWDER, 4)));
            plan.then(12, () -> {
                double mass = PrismTests.Inside.ship(sea, there[0]).getMassTracker().getMass();
                DevTest.LOG.info("PRISM sails: {} kpg, one stream {}, nine {} and hot {}", mass, speeds[0][0], speeds[1][0], speeds[1][1]);
                // To the back, in blocks per second for each second.
                double usual = 138.2 / mass;
                for (int i = 0; i < 2; i++) {
                    List<Arrows.Arrow> arrows = Arrows.of(PrismTests.Inside.ship(sea, there[i]));
                    DevTest.LOG.info("ARROWS of a sail: {}", arrows);
                    helper.assertTrue(arrows.size() == 1 && arrows.get(0).kind().equals("propulsion") && arrows.get(0).at().distanceTo(Vec3.atCenterOf(there[i].east(3))) < 1.1, i + " has the arrows " + arrows);
                    helper.assertTrue(Math.abs(arrows.get(0).force().x / (speeds[i][i] * PrismTests.Inside.ship(sea, there[i]).getMassTracker().getMass()) - 1) < 0.1, i + " is not as strong as that");
                }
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

        /** Every tick: it weighs nothing, but moves as it likes. */
        static void drift(Sea sea, ServerSubLevel ship) {
            RigidBodyHandle.of(ship).addLinearAndAngularVelocity(DimensionPhysicsData.getGravity(sea.level).mul(-0.05, new Vector3d()), new Vector3d());
        }

        static void nudge(ServerSubLevel ship, double x, double y, double z) {
            RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new Vector3d(x, y, z), new Vector3d());
        }

        static NickelTether anchor(Sea sea, BlockPos pylon) {
            return (NickelTether) PrismTests.Inside.pylon(sea, pylon).power();
        }

        /** How long the link of this one is, or -1. */
        static double link(Sea sea, BlockPos pylon) {
            Pull.Spot anchor = anchor(sea, pylon).anchor();
            Vec3 way = Mount.of(sea.level.getBlockState(pylon)).way(new Vec3(0, 1, 0));
            return anchor == null ? -1 : anchor.real(sea.level).distanceTo(SubLevels.outside(sea.level, pylon, Vec3.atCenterOf(pylon).add(way.scale(2.5))));
        }

        static void tether(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 28, 36);
            ServerPlayer owner = sea.player(-14, YARD, -24);
            // One on a ship in front of a wall, one on the ground in front of a ship, and one that has nothing but walls.
            BlockPos base = CreateTests.Inside.at(sea, 0, -14).above(12), raft = CreateTests.Inside.at(sea, 0, 13).above(4);
            hull(sea, owner, Metal.NICKEL, base);
            sea.level.setBlockAndUpdate(base, Blocks.REDSTONE_BLOCK.defaultBlockState());
            wall(sea, CreateTests.Inside.at(sea, 9, -20).above(6), CreateTests.Inside.at(sea, 9, -8).above(18), Blocks.STONE);
            BlockPos ground = PrismTests.Inside.hanging(sea, owner, Metal.NICKEL, -8, 5, 14), idle = PrismTests.Inside.hanging(sea, owner, Metal.NICKEL, -8, 5, 0);
            wall(sea, raft, raft.offset(2, 2, 2), Blocks.IRON_BLOCK);
            wall(sea, CreateTests.Inside.at(sea, 2, -1).above(4), CreateTests.Inside.at(sea, 2, 1).above(6), Blocks.STONE);
            PrismTests.Inside.wake(sea, ground, true);
            PrismTests.Inside.wake(sea, idle, true);
            BlockPos[] there = new BlockPos[2];
            Plan plan = new Plan();
            plan.then(UP, () -> {
                there[0] = launch(sea, base);
                there[1] = CreateTests.Inside.assemble(sea, raft, raft.offset(2, 2, 2));
                // From two sides, so that it may slide.
                sea.level.setBlockAndUpdate(there[0].east(2).above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                sea.level.setBlockAndUpdate(there[0].east(2).north(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                PrismTests.Inside.trigger(sea, ground, true);
                PrismTests.Inside.trigger(sea, idle, true);
                set(sea, there[0], 10);
                set(sea, ground, 14);
            });
            plan.then(25, () -> {
                DevTest.LOG.info("PRISM tether at first: {} and {}, pulls {}", link(sea, there[0]), link(sea, ground), anchor(sea, there[0]).pulls());
                helper.assertTrue(link(sea, there[0]) > 4 && link(sea, ground) > 4, "has not found anything");
                helper.assertTrue(!anchor(sea, there[0]).pulls() && link(sea, idle) > 0, "pulls instead of pushing");
            });
            plan.then(120, () -> {
                DevTest.LOG.info("PRISM tether pushes to {} and {}", link(sea, there[0]), link(sea, ground));
                helper.assertTrue(Math.abs(link(sea, there[0]) - 10) < 0.4 && Math.abs(link(sea, ground) - 14) < 0.4, "wrong distance: %s and %s".formatted(link(sea, there[0]), link(sea, ground)));
                set(sea, there[0], 3);
            });
            plan.then(15, () -> helper.assertTrue(anchor(sea, there[0]).pulls(), "does not pull"));
            plan.then(100, () -> {
                DevTest.LOG.info("PRISM tether pulls to {}", link(sea, there[0]));
                helper.assertTrue(Math.abs(link(sea, there[0]) - 3) < 0.4, "wrong distance: " + link(sea, there[0]));
                // Somebody takes the wall away.
                wall(sea, CreateTests.Inside.at(sea, 9, -20).above(6), CreateTests.Inside.at(sea, 9, -8).above(18), Blocks.AIR);
                PrismTests.Inside.trigger(sea, ground, false);
            });
            plan.then(5, () -> helper.assertTrue(anchor(sea, there[0]).anchor() == null && anchor(sea, ground).anchor() == null, "still holds on to something"));
            sea.run(890, tick -> {
                for (BlockPos pos : there) if (pos != null) drift(sea, PrismTests.Inside.ship(sea, pos));
                // It is pushed far away from its middle, and nothing else keeps it from turning.
                if (there[0] != null) {
                    RigidBodyHandle handle = RigidBodyHandle.of(PrismTests.Inside.ship(sea, there[0]));
                    handle.addLinearAndAngularVelocity(new Vector3d(), handle.getAngularVelocity(new Vector3d()).negate());
                }
                return plan.run(tick);
            });
        }

        /** Where this direction of a ship really points. */
        private static Vector3d side(Sea sea, BlockPos aboard, double x, double y, double z) {
            return PrismTests.Inside.ship(sea, aboard).logicalPose().transformNormal(new Vector3d(x, y, z));
        }

        private static void stop(Sea sea, BlockPos aboard) {
            RigidBodyHandle handle = RigidBodyHandle.of(PrismTests.Inside.ship(sea, aboard));
            handle.addLinearAndAngularVelocity(handle.getLinearVelocity(new Vector3d()).negate(), handle.getAngularVelocity(new Vector3d()).negate());
        }

        /** Three ships, and two of them have all of their weight on a single anchor. One may slide to the side, one not at all, and one in every direction. */
        static void stiff(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 49, 36);
            ServerPlayer owner = sea.player(-14, YARD, -30);
            BlockPos[] bases = new BlockPos[3], there = new BlockPos[3];
            for (int i = 0; i < 3; i++) {
                int z = i * 22 - 22;
                bases[i] = CreateTests.Inside.at(sea, 0, z).above(16);
                hull(sea, owner, Metal.NICKEL, bases[i]);
                sea.level.setBlockAndUpdate(bases[i], Blocks.REDSTONE_BLOCK.defaultBlockState());
                wall(sea, CreateTests.Inside.at(sea, 12, z - 9).above(2), CreateTests.Inside.at(sea, 12, z + 9).above(28), Blocks.STONE);
            }
            java.util.function.Consumer<String> note = when -> {
                for (int i = 0; i < 3; i++) DevTest.LOG.info("PRISM stiff {} {}: nozzle to {}, up {}, dip {}, strain {}", when, i, side(sea, there[i], 1, 0, 0), side(sea, there[i], 0, 1, 0), dip(sea, there[i]), anchor(sea, there[i]).strain());
            };
            boolean[] held = {true}, free = {false}, heavy = {false};
            Plan plan = new Plan();
            plan.then(UP, () -> {
                for (int i = 0; i < 3; i++) {
                    there[i] = launch(sea, bases[i]);
                    BlockPos burner = there[i].east(2);
                    for (BlockPos signal : i == 0 ? List.of(burner.north()) : i == 1 ? List.of(burner.above(), burner.north(), burner.south(), burner.below()) : List.of(burner.above(), burner.north())) sea.level.setBlockAndUpdate(signal, Blocks.REDSTONE_BLOCK.defaultBlockState());
                    set(sea, there[i], 7);
                }
            });
            plan.then(50, () -> {
                for (BlockPos pos : there) helper.assertTrue(anchor(sea, pos).anchor() != null, "has not found anything");
                for (BlockPos pos : there) Arrows.watch(PrismTests.Inside.ship(sea, pos));
                held[0] = false;
            });
            plan.then(120, () -> {
                note.accept("hangs");
                for (int i = 0; i < 2; i++) {
                    helper.assertTrue(side(sea, there[i], 0, 1, 0).y > 0.99, i + " hangs down from its nozzle: " + side(sea, there[i], 0, 1, 0));
                    helper.assertTrue(dip(sea, there[i]) > 0.02 && dip(sea, there[i]) < 1, i + " dips by " + dip(sea, there[i]));
                    Arrows.expect(sea, "anchored ship", PrismTests.Inside.ship(sea, there[i]), "magnetic_force", Vec3.atLowerCornerOf(there[i]).add(2.5, 0, 0).add(0.5, 0.5, 0.5), Arrows.weight(PrismTests.Inside.ship(sea, there[i])), 0.15);
                }
                helper.assertTrue(side(sea, there[1], 1, 0, 0).x > 0.99, "the fixed one turns to the side: " + side(sea, there[1], 1, 0, 0));
                // Somebody pushes them to the side, and twists them.
                free[0] = true;
                for (BlockPos pos : there) RigidBodyHandle.of(PrismTests.Inside.ship(sea, pos)).addLinearAndAngularVelocity(new Vector3d(), new Vector3d(0, 1, 0).add(side(sea, pos, 3, 0, 0)));
            });
            // Nobody can twist the last one, but it may turn up and down as well.
            plan.then(4, () -> {
                // Without anything that holds it, this would be more than half of a radian by now.
                helper.assertTrue(Math.abs(side(sea, there[2], 0, 0, 1).y) < 0.25, "the free one twists: " + side(sea, there[2], 0, 0, 1));
                stop(sea, there[2]);
                RigidBodyHandle.of(PrismTests.Inside.ship(sea, there[2])).addLinearAndAngularVelocity(new Vector3d(), new Vector3d(0, 0, 1.5));
            });
            plan.then(12, () -> {
                note.accept("is pushed");
                helper.assertTrue(Math.abs(side(sea, there[0], 1, 0, 0).z) > 0.2, "is no hinge: " + side(sea, there[0], 1, 0, 0));
                helper.assertTrue(side(sea, there[1], 1, 0, 0).x > 0.98, "the fixed one turns: " + side(sea, there[1], 1, 0, 0));
                for (int i = 0; i < 2; i++) helper.assertTrue(Math.abs(side(sea, there[i], 0, 0, 1).y) < 0.15, i + " twists: " + side(sea, there[i], 0, 0, 1));
                helper.assertTrue(side(sea, there[2], 1, 0, 0).y > 0.4, "the free one does not turn: " + side(sea, there[2], 1, 0, 0));
                // From now on the last one may only slide to the side as well, no matter how far it looks up, and it has a weight again.
                heavy[0] = true;
                sea.level.setBlockAndUpdate(there[2].east(2).above(), Blocks.AIR.defaultBlockState());
            });
            plan.then(120, () -> {
                note.accept("is lifted");
                helper.assertTrue(anchor(sea, there[2]).rails() == 1 && side(sea, there[2], 0, 1, 0).y > 0.98, "does not get up again: " + side(sea, there[2], 0, 1, 0));
                // Whoever comes back later finds it as it was.
                var pylon = sea.level.getBlockEntity(there[2]);
                pylon.loadWithComponents(pylon.saveWithFullMetadata(sea.level.registryAccess()), sea.level.registryAccess());
            });
            plan.then(60, () -> {
                note.accept("is loaded again");
                helper.assertTrue(anchor(sea, there[2]).anchor() != null && side(sea, there[2], 0, 1, 0).y > 0.98, "has forgotten how: " + side(sea, there[2], 0, 1, 0));
            });
            sea.run(890, tick -> {
                if (held[0]) for (BlockPos pos : there) if (pos != null) stop(sea, pos);
                if (!held[0] && !free[0]) stop(sea, there[2]);
                if (free[0] && !heavy[0]) drift(sea, PrismTests.Inside.ship(sea, there[2]));
                return plan.run(tick);
            });
        }

        /** How much lower the nozzle is than the anchor. */
        private static double dip(Sea sea, BlockPos pylon) {
            Pull.Spot anchor = anchor(sea, pylon).anchor();
            Vec3 way = Mount.of(sea.level.getBlockState(pylon)).way(new Vec3(0, 1, 0));
            return anchor == null ? Double.NaN : anchor.real(sea.level).y - SubLevels.outside(sea.level, pylon, Vec3.atCenterOf(pylon).add(way.scale(2.5))).y;
        }

        /** It hangs between two walls, with a weight at one of its sides. */
        static void hammock(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 50, 36);
            ServerPlayer owner = sea.player(-14, YARD, -24);
            BlockPos middle = CreateTests.Inside.at(sea, 0, 0).above(14);
            wall(sea, middle.offset(-4, -1, -1), middle.offset(4, -1, 1), Blocks.IRON_BLOCK);
            wall(sea, middle.offset(-1, -1, 2), middle.offset(1, -1, 3), Blocks.IRON_BLOCK);
            for (Direction side : List.of(Direction.EAST, Direction.WEST)) {
                BlockPos base = middle.relative(side);
                sea.level.setBlockAndUpdate(base, Blocks.STONE.defaultBlockState());
                PylonTests.useOn(owner, CreateTests.Inside.packed(sea, owner, Metal.NICKEL), base, side);
                PrismTests.Inside.put(sea, owner, base.relative(side));
                sea.level.setBlockAndUpdate(base, Blocks.REDSTONE_BLOCK.defaultBlockState());
                wall(sea, middle.offset(side.getStepX() * 12, -8, -8), middle.offset(side.getStepX() * 12, 10, 8), Blocks.STONE);
            }
            BlockPos[] there = new BlockPos[2];
            boolean[] held = {true};
            Plan plan = new Plan();
            plan.then(UP, () -> {
                BlockPos at = CreateTests.Inside.assemble(sea, middle.offset(-4, -1, -1), middle.offset(4, 1, 3));
                for (BlockPos pos : BlockPos.betweenClosed(at.offset(-9, -9, -9), at.offset(9, 9, 9))) if (PrismTests.Inside.pylon(sea, pos) != null) there[there[0] == null ? 0 : 1] = pos.immutable();
                for (BlockPos pos : there) {
                    BlockPos burner = pos.relative(Mount.of(sea.level.getBlockState(pos)).top(), 2);
                    sea.level.setBlockAndUpdate(burner.north(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                    set(sea, pos, 7);
                }
            });
            plan.then(50, () -> {
                for (BlockPos pos : there) helper.assertTrue(anchor(sea, pos).anchor() != null && anchor(sea, pos).rails() == 1, "has not found anything");
                held[0] = false;
            });
            plan.then(150, () -> {
                DevTest.LOG.info("PRISM hammock: across {}, along {}, dips {} and {}, strain {} and {}", side(sea, there[0], 0, 0, 1), side(sea, there[0], 1, 0, 0), dip(sea, there[0]), dip(sea, there[1]), anchor(sea, there[0]).strain(), anchor(sea, there[1]).strain());
                helper.assertTrue(Math.abs(side(sea, there[0], 0, 0, 1).y) < 0.1, "it rolls over: " + side(sea, there[0], 0, 0, 1));
                for (BlockPos pos : there) helper.assertTrue(dip(sea, pos) > 0.02 && dip(sea, pos) < 1, "dips by " + dip(sea, pos));
                RigidBodyHandle.of(PrismTests.Inside.ship(sea, there[0])).addLinearAndAngularVelocity(new Vector3d(), side(sea, there[0], 4, 0, 0));
            });
            plan.then(12, () -> helper.assertTrue(Math.abs(side(sea, there[0], 0, 0, 1).y) < 0.2, "somebody can roll it over: " + side(sea, there[0], 0, 0, 1)));
            sea.run(690, tick -> {
                if (held[0] && there[0] != null) stop(sea, there[0]);
                return plan.run(tick);
            });
        }

        /** Something pulls the ship away from the wall that it holds on to, harder and harder. */
        static void strain(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 48, 36);
            ServerPlayer owner = sea.player(-14, YARD, -24);
            BlockPos base = CreateTests.Inside.at(sea, 0, 0).above(12);
            hull(sea, owner, Metal.NICKEL, base);
            sea.level.setBlockAndUpdate(base, Blocks.REDSTONE_BLOCK.defaultBlockState());
            wall(sea, CreateTests.Inside.at(sea, 12, -6).above(6), CreateTests.Inside.at(sea, 12, 6).above(18), Blocks.STONE);
            BlockPos[] there = new BlockPos[1];
            double[] pull = new double[1];
            float[] most = new float[1];
            Plan plan = new Plan();
            plan.then(UP, () -> {
                there[0] = launch(sea, base);
                sea.level.setBlockAndUpdate(there[0].east(2).above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                sea.level.setBlockAndUpdate(there[0].east(2).north(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                set(sea, there[0], 4);
            });
            // It uses all of its force for a while to get there, but nothing holds it back.
            plan.then(160, () -> {
                DevTest.LOG.info("PRISM strain on the way there {}, then {} at {}", most[0], anchor(sea, there[0]).strain(), link(sea, there[0]));
                helper.assertTrue(Math.abs(link(sea, there[0]) - 4) < 0.4, "wrong distance: " + link(sea, there[0]));
                helper.assertTrue(most[0] < 0.35 && anchor(sea, there[0]).strain() == 0, "complains without a reason: " + most[0]);
                pull[0] = 0.5;
            });
            plan.then(60, () -> {
                helper.assertTrue(anchor(sea, there[0]).strain() == 0, "half of it is too much already");
                pull[0] = 0.88;
            });
            plan.then(60, () -> {
                DevTest.LOG.info("PRISM strain at 88 percent: {} at {}", anchor(sea, there[0]).strain(), link(sea, there[0]));
                helper.assertTrue(anchor(sea, there[0]).strain() > 0.2 && anchor(sea, there[0]).strain() < 0.9, "strain " + anchor(sea, there[0]).strain());
                helper.assertTrue(Math.abs(link(sea, there[0]) - 4) < 1.5, "gives way too early: " + link(sea, there[0]));
                pull[0] = 1.4;
            });
            plan.then(30, () -> {
                DevTest.LOG.info("PRISM strain at 140 percent: {} at {}", anchor(sea, there[0]).strain(), link(sea, there[0]));
                helper.assertTrue(anchor(sea, there[0]).anchor() != null && anchor(sea, there[0]).strain() == 1, "strain " + anchor(sea, there[0]).strain());
                pull[0] = 0;
            });
            plan.then(100, () -> helper.assertTrue(anchor(sea, there[0]).strain() == 0 && Math.abs(link(sea, there[0]) - 4) < 0.4, "has not recovered: %s at %s".formatted(anchor(sea, there[0]).strain(), link(sea, there[0]))));
            sea.run(690, tick -> {
                if (there[0] != null) {
                    ServerSubLevel ship = PrismTests.Inside.ship(sea, there[0]);
                    drift(sea, ship);
                    RigidBodyHandle handle = RigidBodyHandle.of(ship);
                    handle.addLinearAndAngularVelocity(new Vector3d(), handle.getAngularVelocity(new Vector3d()).negate());
                    nudge(ship, -pull[0] * Config.PRISM_TETHER.get() / ship.getMassTracker().getMass() / 20, 0, 0);
                    most[0] = Math.max(most[0], anchor(sea, there[0]).strain());
                }
                return plan.run(tick);
            });
        }

        /** Something pulls at the ship, harder each time, and two comparators next to both halves of the prism say how hard. */
        static void comparators(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 54, 36);
            ServerPlayer owner = sea.player(-14, YARD, -24);
            BlockPos base = CreateTests.Inside.at(sea, 0, 0).above(12);
            hull(sea, owner, Metal.NICKEL, base);
            sea.level.setBlockAndUpdate(base, Blocks.REDSTONE_BLOCK.defaultBlockState());
            for (int x = 2; x <= 3; x++) sea.level.setBlockAndUpdate(base.offset(x, 0, 1), Blocks.COMPARATOR.defaultBlockState().setValue(net.minecraft.world.level.block.ComparatorBlock.FACING, Direction.NORTH));
            wall(sea, CreateTests.Inside.at(sea, 12, -6).above(6), CreateTests.Inside.at(sea, 12, 6).above(18), Blocks.STONE);
            BlockPos[] there = new BlockPos[1];
            double[] pull = new double[1];
            java.util.function.IntUnaryOperator says = away -> ((net.minecraft.world.level.block.entity.ComparatorBlockEntity) sea.level.getBlockEntity(there[0].east(away).south())).getOutputSignal();
            Plan plan = new Plan();
            plan.then(UP, () -> {
                there[0] = launch(sea, base);
                helper.assertTrue(says.applyAsInt(1) == 0 && says.applyAsInt(2) == 0, "says something without an anchor");
                sea.level.setBlockAndUpdate(there[0].east(2).above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                sea.level.setBlockAndUpdate(there[0].east(2).north(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                set(sea, there[0], 4);
            });
            plan.then(160, () -> pull[0] = 0);
            double[] shares = {0, 0.02, 0.05, 0.1, 0.25, 0.5, 0.75, 1.4};
            int[] right = {0, 2, 4, 6, 9, 12, 13, 15};
            for (int i = 0; i < shares.length; i++) {
                int step = i;
                plan.then(i == 0 ? 1 : 45, () -> {
                    DevTest.LOG.info("PRISM comparators at {} percent: {} and {}, should be {}, strain {}", Math.round(pull[0] * 100), says.applyAsInt(1), says.applyAsInt(2), right[step], anchor(sea, there[0]).strain());
                    helper.assertTrue(says.applyAsInt(1) == says.applyAsInt(2) && Math.abs(says.applyAsInt(1) - right[step]) <= (step == 0 || step == shares.length - 1 ? 0 : 1), "says %s at %s".formatted(says.applyAsInt(1), pull[0]));
                    pull[0] = step + 1 < shares.length ? shares[step + 1] : 0.5;
                });
            }
            // The ship first has to come back from where it has been pulled to, and that also takes some force.
            plan.then(120, () -> {
                helper.assertTrue(Math.abs(says.applyAsInt(1) - 12) <= 1, "does not go down again: " + says.applyAsInt(1));
                var pylon = sea.level.getBlockEntity(there[0]);
                pylon.loadWithComponents(pylon.saveWithFullMetadata(sea.level.registryAccess()), sea.level.registryAccess());
            });
            plan.then(5, () -> {
                helper.assertTrue(Math.abs(says.applyAsInt(1) - 12) <= 2, "has forgotten that: " + says.applyAsInt(1));
                sea.level.setBlockAndUpdate(there[0].east(2).above(), Blocks.AIR.defaultBlockState());
                sea.level.setBlockAndUpdate(there[0].east(2).north(), Blocks.AIR.defaultBlockState());
            });
            plan.then(12, () -> helper.assertTrue(says.applyAsInt(1) == 0 && says.applyAsInt(2) == 0, "says something although it has let go: " + says.applyAsInt(1)));
            sea.run(890, tick -> {
                if (there[0] != null) {
                    ServerSubLevel ship = PrismTests.Inside.ship(sea, there[0]);
                    drift(sea, ship);
                    RigidBodyHandle handle = RigidBodyHandle.of(ship);
                    handle.addLinearAndAngularVelocity(new Vector3d(), handle.getAngularVelocity(new Vector3d()).negate());
                    nudge(ship, -pull[0] * Config.PRISM_TETHER.get() / ship.getMassTracker().getMass() / 20, 0, 0);
                }
                return plan.run(tick);
            });
        }

        static void rails(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 29, 36);
            ServerPlayer owner = sea.player(-14, YARD, -30);
            BlockPos[] bases = new BlockPos[3], there = new BlockPos[3];
            for (int i = 0; i < 3; i++) {
                int z = i * 22 - 22;
                bases[i] = CreateTests.Inside.at(sea, 0, z).above(14);
                hull(sea, owner, Metal.NICKEL, bases[i]);
                sea.level.setBlockAndUpdate(bases[i], Blocks.REDSTONE_BLOCK.defaultBlockState());
                wall(sea, CreateTests.Inside.at(sea, 10, z - 9).above(2), CreateTests.Inside.at(sea, 10, z + 9).above(28), Blocks.STONE);
            }
            Vec3[] before = new Vec3[3], tips = new Vec3[3];
            Runnable note = () -> {
                for (int i = 0; i < 3; i++) {
                    before[i] = middle(PrismTests.Inside.ship(sea, there[i]));
                    helper.assertTrue(anchor(sea, there[i]).anchor() != null, i + " has let go");
                    tips[i] = anchor(sea, there[i]).anchor().real(sea.level);
                }
            };
            java.util.function.IntFunction<Vec3> gone = i -> middle(PrismTests.Inside.ship(sea, there[i])).subtract(before[i]), slid = i -> anchor(sea, there[i]).anchor().real(sea.level).subtract(tips[i]);
            Plan plan = new Plan();
            plan.then(UP, () -> {
                for (int i = 0; i < 3; i++) {
                    there[i] = launch(sea, bases[i]);
                    // From above, from two sides, and from all of them.
                    BlockPos burner = there[i].east(2);
                    List<BlockPos> signals = i == 0 ? List.of(burner.above()) : i == 1 ? List.of(burner.above(), burner.north()) : List.of(burner.above(), burner.north(), burner.south(), burner.below());
                    for (BlockPos signal : signals) sea.level.setBlockAndUpdate(signal, Blocks.REDSTONE_BLOCK.defaultBlockState());
                    set(sea, there[i], 6);
                }
            });
            plan.then(80, () -> {
                note.run();
                DevTest.LOG.info("PRISM rails: {} {} {}", anchor(sea, there[0]).rails(), anchor(sea, there[1]).rails(), anchor(sea, there[2]).rails());
                helper.assertTrue(anchor(sea, there[0]).rails() == 1 && anchor(sea, there[1]).rails() == 0 && anchor(sea, there[2]).rails() == 2, "wrong rails");
                for (BlockPos pos : there) nudge(PrismTests.Inside.ship(sea, pos), 0, 0, 2.5);
            });
            plan.then(40, () -> {
                for (int i = 0; i < 3; i++) DevTest.LOG.info("PRISM rails sideways {}: ship {}, anchor {}", i, gone.apply(i), slid.apply(i));
                helper.assertTrue(Math.abs(gone.apply(0).z) < 0.7 && Math.abs(slid.apply(0).z) < 0.05, "the rail gives way: " + gone.apply(0));
                helper.assertTrue(gone.apply(1).z > 3 && slid.apply(1).z > 3, "does not slide freely: " + gone.apply(1));
                helper.assertTrue(Math.abs(gone.apply(2).z) < 0.7 && slid.apply(2).length() < 0.05, "the fixed one gives way: " + gone.apply(2));
                note.run();
                nudge(PrismTests.Inside.ship(sea, there[0]), 0, 2.5, 0);
                nudge(PrismTests.Inside.ship(sea, there[2]), 0, 2.5, 0);
            });
            plan.then(40, () -> {
                for (int i = 0; i < 3; i++) DevTest.LOG.info("PRISM rails upwards {}: ship {}, anchor {}, link {}", i, gone.apply(i), slid.apply(i), link(sea, there[i]));
                helper.assertTrue(gone.apply(0).y > 3 && slid.apply(0).y > 3 && Math.abs(slid.apply(0).z) < 0.05, "does not slide on its rail: " + gone.apply(0));
                helper.assertTrue(Math.abs(gone.apply(2).y) < 0.7 && slid.apply(2).length() < 0.05, "the fixed one gives way: " + gone.apply(2));
            });
            sea.run(890, tick -> {
                for (BlockPos pos : there) if (pos != null) drift(sea, PrismTests.Inside.ship(sea, pos));
                return plan.run(tick);
            });
        }

        static BlockPos ordinary(Sea sea, ServerPlayer player, int x, int z) {
            Blaze blaze = EntityType.BLAZE.create(sea.level);
            blaze.moveTo(sea.origin.add(x, YARD, z));
            sea.level.addFreshEntity(blaze);
            return PrismTests.Inside.hanging(sea, player, CreateTests.Inside.packed(sea, player, PylonTests.give(player, blaze)), null, x, 0, z);
        }

        /** Its owner stands in the way of both of them, and those that they are after a bit further away. */
        static void charges(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 32, 28);
            ServerPlayer owner = sea.player(-20, YARD, 7);
            BlockPos cold = ordinary(sea, owner, -12, 0), hot = ordinary(sea, owner, -12, 14);
            Husk near = PrismTests.Inside.target(sea, 4.5, 0.5, 400), far = PrismTests.Inside.target(sea, 7.5, 14.5, 400), aside = PrismTests.Inside.target(sea, 8.3, 15.7, 400);
            for (Husk one : List.of(near, far, aside)) one.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 10, 0));
            wall(sea, hot.offset(22, 0, -2), hot.offset(22, 3, 2), Blocks.OAK_PLANKS);
            PrismTests.Inside.wake(sea, cold, true);
            PrismTests.Inside.wake(sea, hot, true);
            sea.level.getCapability(Capabilities.FluidHandler.BLOCK, hot, Mount.of(sea.level.getBlockState(hot)).top().getOpposite())
                    .fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.LAVA, 1000), net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            java.util.Set<Integer> small = new java.util.HashSet<>();
            List<Integer> large = new ArrayList<>();
            java.util.Set<Integer> known = new java.util.HashSet<>();
            int[] burning = {0};
            float[] before = new float[1];
            Plan plan = new Plan();
            plan.then(UP, () -> {
                PrismTests.Inside.isUp(sea, cold, hot);
                sea.put(owner, -5, YARD, 0.5);
                before[0] = owner.getHealth();
                PrismTests.Inside.trigger(sea, cold, true);
            });
            plan.then(100, () -> {
                DevTest.LOG.info("PRISM charges: {} in 100 ticks, {} lost, owner {} of {}", small.size(), PrismTests.Inside.lost(near), owner.getHealth(), before[0]);
                helper.assertTrue(small.size() >= 10 && small.size() <= 11, "not two in a second: " + small.size());
                helper.assertTrue(PrismTests.Inside.lost(near) >= 5 && owner.getHealth() == before[0] && !owner.isOnFire(), "hits the wrong ones");
                PrismTests.Inside.trigger(sea, cold, false);
                sea.put(owner, 4.5, YARD, 14.5);
                PrismTests.Inside.trigger(sea, hot, true);
            });
            plan.then(200, () -> {
                DevTest.LOG.info("PRISM fireballs: at {}, {} and {} lost, owner {} of {}, {} fires", large, PrismTests.Inside.lost(far), PrismTests.Inside.lost(aside), owner.getHealth(), before[0], burning[0]);
                helper.assertTrue(large.size() == 4 && large.get(2) - large.get(1) == 60 && large.get(1) - large.get(0) == 60, "wrong pace: " + large);
                helper.assertTrue(PrismTests.Inside.lost(far) > 6 && PrismTests.Inside.lost(aside) > 0, "nobody is hit by it");
                helper.assertTrue(owner.getHealth() == before[0], "hurts its owner");
                helper.assertTrue(burning[0] > 0, "sets nothing on fire");
            });
            sea.run(890, tick -> {
                AABB yard = new AABB(CreateTests.Inside.at(sea, 0, 0)).inflate(27);
                for (var one : sea.level.getEntitiesOfClass(net.minecraft.world.entity.projectile.SmallFireball.class, yard)) small.add(one.getId());
                for (var one : sea.level.getEntitiesOfClass(net.minecraft.world.entity.projectile.Fireball.class, yard, one -> one.getType() == EntityType.FIREBALL)) if (known.add(one.getId())) large.add((int) tick);
                burning[0] = Math.max(burning[0], left(sea, hot.offset(14, -1, -3), hot.offset(24, 4, 4), Blocks.FIRE));
                return plan.run(tick);
            });
        }

        private static final ResourceLocation ZINC = ResourceLocation.fromNamespaceAndPath("create", "zinc_block");

        static Mob walker(Sea sea, double x, double z) {
            Mob pig = EntityType.PIG.create(sea.level);
            pig.moveTo(sea.origin.add(x, YARD, z));
            pig.goalSelector.removeAllGoals(goal -> true);
            sea.level.addFreshEntity(pig);
            return pig;
        }

        static void lift(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 30, 28);
            ServerPlayer player = sea.player(-24, YARD, 0);
            BlockPos pos = PrismTests.Inside.hanging(sea, player, Metal.ZINC, -12, 0), bare = PrismTests.Inside.hanging(sea, player, Metal.ZINC, -12, 14);
            // Three blocks away from the chamber, which is one further than the pylon.
            BlockPos perch = pos.offset(1, 1, 3), far = bare.offset(1, 1, 4);
            wall(sea, perch.below(), perch.below(), Blocks.STONE);
            wall(sea, perch, perch, BuiltInRegistries.BLOCK.get(ZINC));
            wall(sea, far, far, BuiltInRegistries.BLOCK.get(ZINC));
            Mob first = walker(sea, 2.5, 0.5), second = walker(sea, 6.5, 0.5), other = walker(sea, 2.5, 14.5);
            PrismTests.Inside.wake(sea, pos, true);
            PrismTests.Inside.wake(sea, bare, true);
            Vec3 top = Vec3.atBottomCenterOf(perch.above());
            Plan plan = new Plan();
            plan.then(UP, () -> {
                PrismTests.Inside.isUp(sea, pos, bare);
                helper.assertTrue(!sea.level.getBlockState(pos).getValue(BlazePylon.OPEN), "the cage has opened");
                helper.assertTrue(PrismNotes.lines(sea.level, PrismTests.Inside.pylon(sea, pos).power()).isEmpty() && PrismNotes.lines(sea.level, PrismTests.Inside.pylon(sea, bare).power()).size() == 2, "the goggles are wrong");
                PrismTests.Inside.trigger(sea, pos, true);
                PrismTests.Inside.trigger(sea, bare, true);
            });
            plan.then(15, () -> {
                DevTest.LOG.info("PRISM lift: first at {}", first.position().subtract(sea.origin));
                helper.assertTrue(first.getY() > sea.origin.y + YARD + 0.4, "is not lifted: " + first.position().subtract(sea.origin));
            });
            plan.then(75, () -> {
                DevTest.LOG.info("PRISM lift: {} and {} away, the other one {}", first.position().distanceTo(top), second.position().distanceTo(top), other.position().subtract(sea.origin));
                helper.assertTrue(first.position().distanceTo(top) < 0.8 && first.getHealth() == first.getMaxHealth(), "is not there: " + first.position().subtract(sea.origin));
                helper.assertTrue(other.position().distanceTo(sea.origin.add(2.5, YARD, 14.5)) < 0.5, "carries somebody without any zinc");
                // It drops whoever it carries as soon as there is no signal.
                second.moveTo(sea.origin.add(8.5, YARD, 0.5));
            });
            plan.then(10, () -> {
                helper.assertTrue(second.getY() > sea.origin.y + YARD + 0.2, "does not take the next one: " + second.position().subtract(sea.origin));
                PrismTests.Inside.trigger(sea, pos, false);
            });
            plan.then(30, () -> helper.assertTrue(second.onGround() && second.position().distanceTo(top) > 3, "still holds it: " + second.position().subtract(sea.origin)));
            sea.run(890, plan::run);
        }

        /** The first ship holds another one, and that stays where it is in front of it, even if the first one turns. */
        static void grip(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 31, 36);
            ServerPlayer owner = sea.player(-14, YARD, -24);
            BlockPos base = CreateTests.Inside.at(sea, -8, 0).above(14), raft = CreateTests.Inside.at(sea, 8, -1).above(13);
            hull(sea, owner, Metal.ZINC, base);
            sea.level.setBlockAndUpdate(base, Blocks.REDSTONE_BLOCK.defaultBlockState());
            PrismTests.Inside.fuel(sea, base.east(), "zinc");
            wall(sea, raft, raft.offset(2, 2, 2), Blocks.IRON_BLOCK);
            BlockPos[] there = new BlockPos[2];
            int[] fuel = {0};
            java.util.function.IntSupplier tank = () -> sea.level.getCapability(Capabilities.FluidHandler.BLOCK, there[0], Mount.of(sea.level.getBlockState(there[0])).top().getOpposite()).getFluidInTank(0).getAmount();
            java.util.function.Supplier<ServerSubLevel> home = () -> PrismTests.Inside.ship(sea, there[0]), load = () -> PrismTests.Inside.ship(sea, there[1]);
            // Where the load is, as the first ship sees it.
            java.util.function.Supplier<Vec3> place = () -> SubLevels.inside(sea.level, there[0], middle(load.get())).subtract(Vec3.atLowerCornerOf(there[0]));
            Vec3[] before = new Vec3[2];
            Plan plan = new Plan();
            plan.then(UP, () -> {
                there[0] = launch(sea, base);
                there[1] = CreateTests.Inside.assemble(sea, raft, raft.offset(2, 2, 2));
                set(sea, there[0], 8);
                sea.level.setBlockAndUpdate(there[0].east(2).above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                Arrows.watch(home.get());
                Arrows.watch(load.get());
            });
            plan.then(80, () -> {
                before[0] = place.get();
                fuel[0] = tank.getAsInt();
                Hold hold = ((ZincBeam) PrismTests.Inside.pylon(sea, there[0]).power()).held();
                helper.assertTrue(hold != null, "holds nothing");
                double length = SubLevels.inside(sea.level, there[0], hold.spot().real(sea.level)).subtract(Vec3.atCenterOf(there[0])).x - 2.5;
                DevTest.LOG.info("PRISM grip: {} away, load at {}, home moves {}", length, before[0], RigidBodyHandle.of(home.get()).getLinearVelocity(new Vector3d()).length());
                helper.assertTrue(Math.abs(length - 8) < 0.15, "wrong distance: " + length);
                helper.assertTrue(RigidBodyHandle.of(home.get()).getLinearVelocity(new Vector3d()).length() < 0.3, "pulls at its own ship");
            });
            plan.then(100, () -> {
                double mass = load.get().getMassTracker().getMass();
                DevTest.LOG.info("PRISM grip: {} mB in 5 seconds for {} kpg, has moved {}", fuel[0] - tank.getAsInt(), mass, place.get().distanceTo(before[0]));
                helper.assertTrue(place.get().distanceTo(before[0]) < 0.1, "the load drifts");
                Arrows.expect(sea, "load", load.get(), "propulsion", ((ZincBeam) PrismTests.Inside.pylon(sea, there[0]).power()).held().spot().at().add(0.5, 0, 0), Arrows.weight(load.get()), 0.1);
                helper.assertTrue(Arrows.of(home.get()).isEmpty(), "its holder has the arrows " + Arrows.of(home.get()));
                // Five of them would be gone anyway.
                helper.assertTrue(Math.abs(fuel[0] - tank.getAsInt() - 5 - mass / 40 * 5) <= 3, "takes " + (fuel[0] - tank.getAsInt()));
                fuel[0] = tank.getAsInt();
                before[1] = middle(load.get());
                RigidBodyHandle.of(home.get()).addLinearAndAngularVelocity(new Vector3d(0, 0, 0), new Vector3d(0, 0.5, 0));
            });
            plan.then(60, () -> {
                double turned = 2 * Math.acos(Math.min(1, Math.abs(new org.joml.Quaterniond(home.get().logicalPose().orientation()).conjugate().mul(load.get().logicalPose().orientation()).w)));
                DevTest.LOG.info("PRISM grip: turning, the load has gone {} and is {} off, turned {} to its holder, {} mB", middle(load.get()).distanceTo(before[1]), place.get().distanceTo(before[0]), turned, fuel[0] - tank.getAsInt());
                helper.assertTrue(middle(load.get()).distanceTo(before[1]) > 4 && place.get().distanceTo(before[0]) < 0.6 && turned < 0.1, "does not come along");
                for (BlockPos signal : List.of(there[0].east(2).above())) sea.level.setBlockAndUpdate(signal, Blocks.AIR.defaultBlockState());
                before[1] = middle(load.get());
            });
            plan.then(25, () -> {
                DevTest.LOG.info("PRISM grip: falls {}", middle(load.get()).y - before[1].y);
                helper.assertTrue(middle(load.get()).y < before[1].y - 2, "does not let go");
            });
            sea.run(890, tick -> {
                if (there[0] != null) drift(sea, home.get());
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

        /** The block next to the chamber of a prism, at one of its two ports. */
        static BlockPos port(Sea sea, BlockPos pylon, int side) {
            Mount mount = Mount.of(sea.level.getBlockState(pylon));
            Vec3 way = mount.way(new Vec3(side, 0, 0));
            return pylon.relative(mount.top()).relative(Direction.getNearest(way.x, way.y, way.z));
        }

        static void cell(Sea sea, BlockPos pos, double ember) {
            sea.level.setBlockAndUpdate(pos, HearthTests.Inside.block("embers:copper_cell").defaultBlockState());
            HearthTests.Inside.charge(sea, pos, ember);
        }

        static void core(Sea sea, BlockPos pos, Direction facing) {
            sea.level.setBlockAndUpdate(pos, HearthTests.Inside.block("embers:mechanical_core").defaultBlockState().setValue(BlockStateProperties.FACING, facing));
        }

        /** Faces the beam, on a block that is out of its way. */
        static BlockPos receptor(Sea sea, BlockPos pos, Direction facing) {
            sea.level.setBlockAndUpdate(pos.relative(facing, -1), Blocks.OBSIDIAN.defaultBlockState());
            sea.level.setBlockAndUpdate(pos, HearthTests.Inside.block("embers:ember_receiver").defaultBlockState().setValue(BlockStateProperties.FACING, facing));
            return pos;
        }

        static EmberCaster caster(Sea sea, BlockPos pylon) {
            return (EmberCaster) PrismTests.Inside.pylon(sea, pylon).job();
        }

        /** Fills up the pylon out of the machines while nobody asks for anything, and lives on that when there are no machines any more. */
        static void buffer(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 42, 28);
            ServerPlayer player = sea.player(-24, YARD, 0);
            BlockPos asleep = PrismTests.Inside.hanging(sea, player, Metal.DAWNSTONE, -16, -10), awake = PrismTests.Inside.hanging(sea, player, Metal.DAWNSTONE, -16, 6), bare = PrismTests.Inside.hanging(sea, player, Metal.DAWNSTONE, -16, 18);
            BlockPos small = port(sea, asleep, 1), large = port(sea, awake, 1);
            cell(sea, small, 3000);
            cell(sea, large, 24000);
            // This one has no prism, so there are no ports next to it either.
            BlockPos lone = port(sea, bare, 1);
            sea.level.destroyBlock(bare.east(), false);
            cell(sea, lone, 24000);
            Husk husk = PrismTests.Inside.target(sea, 0.5, 6.5, 500);
            BlockPos goal = receptor(sea, CreateTests.Inside.at(sea, 6, 6), Direction.WEST);
            PrismTests.Inside.wake(sea, awake, true);
            double[] start = {caster(sea, asleep).ember(), 0};
            sea.run(900, tick -> {
                if (tick == 10) {
                    double got = caster(sea, asleep).ember() - start[0], gone = 3000 - HearthTests.Inside.ember(sea, small);
                    DevTest.LOG.info("PRISM buffer: {} in the pylon, {} out of the cell, starts with {}", got, gone, start[0]);
                    helper.assertTrue(gone >= 800 && gone <= 1100 && got >= gone - 0.01 && got < gone + 20, "%s in the pylon, %s out of the cell".formatted(got, gone));
                }
                if (tick == 60) {
                    helper.assertTrue(HearthTests.Inside.ember(sea, small) == 0 && caster(sea, asleep).ember() >= 3000, "not all of a small one");
                    helper.assertTrue(HearthTests.Inside.ember(sea, lone) == 24000, "without a prism");
                }
                if (tick == 280) {
                    PrismTests.Inside.isUp(sea, awake);
                    helper.assertTrue(caster(sea, awake).ember() == EmberCaster.CAPACITY && HearthTests.Inside.ember(sea, large) < 1000, "%s in the pylon, %s in the cell".formatted(caster(sea, awake).ember(), HearthTests.Inside.ember(sea, large)));
                    sea.level.removeBlock(large, false);
                    PrismTests.Inside.trigger(sea, awake, true);
                }
                // It does not hold much.
                if (tick > 280) HearthTests.Inside.charge(sea, goal, 0);
                if (tick < 320) return false;
                DevTest.LOG.info("PRISM buffer: {} left, husk lost {}", caster(sea, awake).ember(), PrismTests.Inside.lost(husk));
                helper.assertTrue(PrismTests.Inside.lost(husk) > 40 && caster(sea, awake).ember() < EmberCaster.CAPACITY - 2000, "does not live on what is in the pylon");
                helper.assertTrue(String.valueOf(caster(sea, awake).stock().getString()).contains("24000"), "says " + caster(sea, awake).stock());
                return true;
            });
        }

        /** Levers, buttons, torches and dust on all sides of a nozzle, and what they do to the prism. */
        static void levers(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 43, 28);
            ServerPlayer player = sea.player(0, YARD, 10);
            BlockPos lying = PrismTests.Inside.hanging(sea, player, Metal.IRON, -8, 3, -6), upright = PrismTests.Inside.standing(sea, player, Metal.IRON, 4, -6);
            BlockPos burner = lying.east(2), top = upright.above(2);
            for (Direction side : Direction.values()) {
                if (side.getAxis() != Direction.Axis.X) lever(sea, player, burner, side);
                if (side.getAxis() != Direction.Axis.Y) lever(sea, player, top, side);
            }
            for (var state : List.of(sea.level.getBlockState(burner), sea.level.getBlockState(top))) {
                Direction way = state.getValue(BlazePrism.FACING);
                helper.assertTrue(!state.isFaceSturdy(sea.level, burner, way), "something would fit over its mouth");
            }
            PylonTests.useOn(player, new ItemStack(Items.LEVER), burner, Direction.EAST);
            helper.assertTrue(sea.level.getBlockState(burner.east()).isAir(), "there is a lever in front of its mouth");
            sea.level.removeBlock(burner.above(), false);
            helper.assertTrue(Blocks.REDSTONE_WIRE.defaultBlockState().canSurvive(sea.level, burner.above()), "no place for dust");
            for (BlockPos one : List.of(lying, upright)) PrismTests.Inside.wake(sea, one, true);
            Husk ahead = PrismTests.Inside.target(sea, -1.5, -5.5, 500), above = PrismTests.Inside.target(sea, 4.5, -5.5, 500);
            ahead.moveTo(sea.origin.add(-1.5, YARD + 2.6, -5.5));
            above.moveTo(sea.origin.add(4.5, YARD + 4, -5.5));
            for (Husk husk : List.of(ahead, above)) husk.setNoGravity(true);
            float[] lost = new float[2];
            sea.run(600, tick -> {
                if (tick == UP) {
                    PrismTests.Inside.isUp(sea, lying, upright);
                    helper.assertTrue(PrismTests.Inside.lost(ahead) == 0 && PrismTests.Inside.lost(above) == 0, "goes off by itself");
                    flip(sea, player, burner.north());
                    flip(sea, player, top.south());
                }
                if (tick == UP + 40) {
                    helper.assertTrue(PrismTests.Inside.lost(ahead) > 3 && PrismTests.Inside.lost(above) > 3, "does not listen to a lever: " + PrismTests.Inside.lost(ahead) + " and " + PrismTests.Inside.lost(above));
                    flip(sea, player, burner.north());
                    flip(sea, player, top.south());
                }
                if (tick == UP + 60) {
                    for (Husk husk : List.of(ahead, above)) husk.clearFire();
                    lost[0] = PrismTests.Inside.lost(ahead);
                    lost[1] = PrismTests.Inside.lost(above);
                }
                if (tick == UP + 90) {
                    helper.assertTrue(PrismTests.Inside.lost(ahead) == lost[0] && PrismTests.Inside.lost(above) == lost[1], "does not stop");
                    sea.level.destroyBlock(burner, false);
                }
                if (tick < UP + 94) return false;
                for (Direction side : Direction.values()) helper.assertTrue(!sea.level.getBlockState(burner.relative(side)).is(Blocks.LEVER), "a lever hangs in the air");
                return true;
            });
        }

        private static void lever(Sea sea, ServerPlayer player, BlockPos burner, Direction side) {
            PylonTests.useOn(player, new ItemStack(Items.LEVER), burner, side);
            sea.helper.assertTrue(sea.level.getBlockState(burner.relative(side)).is(Blocks.LEVER), "no lever fits there, " + side + ": " + sea.level.getBlockState(burner.relative(side)));
        }

        private static void flip(Sea sea, ServerPlayer player, BlockPos lever) {
            sea.level.getBlockState(lever).useWithoutItem(sea.level, player, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(lever), Direction.UP, lever, false));
        }

        /** Those that are only there because of the molten bronze go with it, whatever the reason is. The others stay for their time. */
        static void crumble(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 44, 28);
            ServerPlayer player = sea.player(-20, YARD, 0);
            BlockPos pos = PrismTests.Inside.hanging(sea, player, Metal.BRONZE, -10, 0), other = PrismTests.Inside.hanging(sea, player, Metal.BRONZE, -10, 18);
            for (BlockPos one : List.of(pos, other)) PrismTests.Inside.wake(sea, one, true);
            Vec3 in = new Vec3(-10 + 5, YARD, 0.5), next = new Vec3(-10 + 5, YARD, 18.5), out = new Vec3(-20, YARD, 0);
            Plan plan = new Plan();
            plan.then(UP - 20, () -> {
                for (BlockPos one : List.of(pos, other)) PrismTests.Inside.fuel(sea, one, "bronze");
            });
            plan.then(20, () -> {
                PrismTests.Inside.isUp(sea, pos, other);
                for (BlockPos one : List.of(pos, other)) PrismTests.Inside.trigger(sea, one, true);
                sea.put(player, in.x, in.y, in.z);
            });
            plan.then(10, () -> sea.put(player, out.x, out.y, out.z));
            plan.then(60, () -> {
                helper.assertTrue(crew(sea).size() == 4, crew(sea).size() + " at first");
                for (BoneBlaze bones : crew(sea)) {
                    bones.setTicksFrozen(100);
                    helper.assertTrue(!bones.canFreeze() && !bones.hurt(sea.level.damageSources().freeze(), 5) && bones.getHealth() == bones.getMaxHealth(), "minds the cold");
                }
                // The prism does not need its own signal for them, but the pylon needs its one.
                PrismTests.Inside.trigger(sea, pos, false);
            });
            plan.then(30, () -> {
                DevTest.LOG.info("PRISM souls: {} without a signal for the prism", crew(sea).size());
                PrismTests.Inside.wake(sea, pos, false);
            });
            plan.then(30, () -> {
                helper.assertTrue(crew(sea).size() == 2, crew(sea).size() + " without power");
                sea.put(player, next.x, next.y, next.z);
            });
            plan.then(10, () -> sea.put(player, out.x, out.y, out.z));
            plan.then(20, () -> {
                helper.assertTrue(crew(sea).size() == 4, crew(sea).size() + " with the other one");
                drain(sea, other);
            });
            plan.then(30, () -> {
                helper.assertTrue(crew(sea).size() == 2, crew(sea).size() + " without molten bronze");
                PrismTests.Inside.fuel(sea, other, "bronze");
                sea.put(player, next.x, next.y, next.z);
            });
            plan.then(10, () -> sea.put(player, out.x, out.y, out.z));
            plan.then(20, () -> {
                helper.assertTrue(crew(sea).size() == 4, crew(sea).size() + " after it was filled again");
                sea.level.destroyBlock(other, false);
            });
            plan.then(30, () -> {
                helper.assertTrue(crew(sea).size() == 2, crew(sea).size() + " without a pylon");
                crew(sea).forEach(BoneBlaze::discard);
            });
            sea.run(890, plan::run);
        }

        /** Nothing gets out of it through its base, so this goes the long way. */
        private static void drain(Sea sea, BlockPos pylon) {
            var entity = sea.level.getBlockEntity(pylon);
            var saved = entity.saveWithoutMetadata(sea.level.registryAccess());
            for (String key : List.of("Tank", "Burning")) saved.remove(key);
            entity.loadWithComponents(saved, sea.level.registryAccess());
        }

        static void beam(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 25, 28);
            ServerPlayer player = sea.player(-24, YARD, 0);
            BlockPos pos = PrismTests.Inside.hanging(sea, player, Metal.DAWNSTONE, -16, 0), far = PrismTests.Inside.hanging(sea, player, Metal.DAWNSTONE, -16, 14);
            // Through two cores, round a corner.
            BlockPos first = port(sea, pos, 1);
            Direction side = Direction.getNearest(Vec3.atLowerCornerOf(first.subtract(pos.east())));
            BlockPos second = first.relative(side), source = second.relative(side.getAxis() == Direction.Axis.Y ? Direction.SOUTH : Direction.UP);
            core(sea, first, side);
            core(sea, second, side);
            cell(sea, source, 20000);
            BlockPos goal = receptor(sea, CreateTests.Inside.at(sea, 6, 0), Direction.WEST);
            Husk husk = PrismTests.Inside.target(sea, 0.5, 0.5, 500), beside = PrismTests.Inside.target(sea, 0.5, 2.5, 500), late = PrismTests.Inside.target(sea, 9.5, 0.5, 500);
            // The nozzle of the other one ends at -13, so the last block that it gets to is the one at 18.
            BlockPos near = receptor(sea, CreateTests.Inside.at(sea, 18, 14), Direction.WEST);
            cell(sea, port(sea, far, -1), 20000);
            PrismTests.Inside.wake(sea, pos, true);
            PrismTests.Inside.wake(sea, far, true);
            double[] before = new double[2];
            float[] lost = {0};
            // With a full pylon the machines only have to give what the beam takes.
            for (BlockPos one : List.of(pos, far)) caster(sea, one).add(EmberCaster.CAPACITY, true);
            sea.run(900, tick -> {
                if (tick == UP) {
                    PrismTests.Inside.isUp(sea, pos, far);
                    helper.assertTrue(HearthTests.Inside.ember(sea, source) == 20000 && PrismTests.Inside.lost(husk) == 0, "works without a signal");
                    PrismTests.Inside.trigger(sea, pos, true);
                    PrismTests.Inside.trigger(sea, far, true);
                }
                if (tick == UP + 3) {
                    helper.assertTrue(Math.abs(PrismTests.Inside.lost(husk) - 25) < 1.1F, "the first blow: " + PrismTests.Inside.lost(husk));
                    HearthTests.Inside.charge(sea, goal, 0);
                    before[0] = HearthTests.Inside.ember(sea, source);
                }
                if (tick == UP + 8) {
                    double spent = before[0] - HearthTests.Inside.ember(sea, source), got = HearthTests.Inside.ember(sea, goal);
                    DevTest.LOG.info("PRISM beam: {} from the cell in 5 ticks, {} in the receptor, {} in the far one", spent, got, HearthTests.Inside.ember(sea, near));
                    helper.assertTrue(spent == 500 && got == 500, "carries %s, %s arrives".formatted(spent, got));
                    helper.assertTrue(HearthTests.Inside.ember(sea, near) > 0, "not 32 blocks far");
                }
                if (tick == UP + 60) {
                    DevTest.LOG.info("PRISM beam: husk lost {}, beside {}, behind {}", PrismTests.Inside.lost(husk), PrismTests.Inside.lost(beside), PrismTests.Inside.lost(late));
                    helper.assertTrue(PrismTests.Inside.lost(husk) > 120 && PrismTests.Inside.lost(beside) == 0 && PrismTests.Inside.lost(late) == 0, "burns the wrong ones");
                    // A wall in front of all that. It is not fueled, so nothing happens to it.
                    sea.level.setBlockAndUpdate(CreateTests.Inside.at(sea, -5, 0), Blocks.STONE.defaultBlockState());
                    HearthTests.Inside.charge(sea, goal, 0);
                }
                if (tick == UP + 70) {
                    lost[0] = PrismTests.Inside.lost(husk);
                    HearthTests.Inside.charge(sea, goal, 0);
                }
                if (tick < UP + 110) return false;
                helper.assertTrue(PrismTests.Inside.lost(husk) == lost[0] && HearthTests.Inside.ember(sea, goal) == 0, "goes through stone");
                helper.assertTrue(sea.level.getBlockState(CreateTests.Inside.at(sea, -5, 0)).is(Blocks.STONE), "breaks stone without fuel");
                return true;
            });
        }

        static void wideBeam(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 26, 28);
            ServerPlayer player = sea.player(-24, YARD, 0);
            BlockPos pos = PrismTests.Inside.hanging(sea, player, Metal.DAWNSTONE, -34, 5, 0), source = port(sea, pos, 1);
            cell(sea, source, 24000);
            BlockPos a = CreateTests.Inside.at(sea, -10, -3).above(2), b = CreateTests.Inside.at(sea, -9, 3).above(8);
            wall(sea, a, b, Blocks.STONE);
            // Only in the middle does this hold it.
            BlockPos edge = CreateTests.Inside.at(sea, -6, -1).above(5);
            wall(sea, edge, edge, HearthTests.Inside.block("embers:dawnstone_block"));
            BlockPos[] goals = {receptor(sea, CreateTests.Inside.at(sea, 0, 1).above(4), Direction.SOUTH), receptor(sea, CreateTests.Inside.at(sea, 3, -1).above(6), Direction.UP), receptor(sea, CreateTests.Inside.at(sea, 20, 0).above(5), Direction.WEST)};
            // The blocks that hold the first two are in the beam, too.
            BlockPos c = CreateTests.Inside.at(sea, 24, -1).above(4), d = CreateTests.Inside.at(sea, 24, 1).above(6);
            wall(sea, c, d, Blocks.STONE);
            Husk husk = PrismTests.Inside.target(sea, 10.5, 1.5, 500);
            husk.moveTo(sea.origin.add(10.5, YARD + 4, 1.5));
            husk.setNoGravity(true);
            int stones = left(sea, a, b, Blocks.STONE);
            PrismTests.Inside.wake(sea, pos, true);
            double[] before = new double[1];
            caster(sea, pos).add(EmberCaster.CAPACITY, true);
            sea.run(900, tick -> {
                if (tick == UP - 30) PrismTests.Inside.fuel(sea, pos, "dawnstone");
                if (tick == UP) {
                    PrismTests.Inside.isUp(sea, pos);
                    PrismTests.Inside.trigger(sea, pos, true);
                }
                if (tick == UP + 4) helper.assertTrue(left(sea, a, b, Blocks.STONE) == stones, "too fast");
                if (tick == UP + 60) {
                    DevTest.LOG.info("PRISM wide beam: {} of {} stones, husk lost {}, receptors {} {} {}", left(sea, a, b, Blocks.STONE), stones, PrismTests.Inside.lost(husk), HearthTests.Inside.ember(sea, goals[0]), HearthTests.Inside.ember(sea, goals[1]), HearthTests.Inside.ember(sea, goals[2]));
                    helper.assertTrue(left(sea, a, b, Blocks.STONE) == stones - 18, "wrong hole: " + left(sea, a, b, Blocks.STONE) + " of " + stones);
                    int cobble = sea.level.getEntitiesOfClass(ItemEntity.class, AABB.encapsulatingFullBlocks(a, b).inflate(8), item -> item.getItem().is(Items.COBBLESTONE)).stream().mapToInt(item -> item.getItem().getCount()).sum();
                    helper.assertTrue(cobble == 18, cobble + " drops");
                    helper.assertTrue(!sea.level.getBlockState(edge).isAir() && PrismTests.Inside.lost(husk) > 20, "the edge is wrong");
                    for (BlockPos goal : goals) HearthTests.Inside.charge(sea, goal, 0);
                    HearthTests.Inside.charge(sea, source, 20000);
                }
                if (tick == UP + 63) {
                    double spent = 20000 - HearthTests.Inside.ember(sea, source), sum = 0;
                    for (BlockPos goal : goals) sum += HearthTests.Inside.ember(sea, goal);
                    DevTest.LOG.info("PRISM wide beam: {} spent, {} {} {}", spent, HearthTests.Inside.ember(sea, goals[0]), HearthTests.Inside.ember(sea, goals[1]), HearthTests.Inside.ember(sea, goals[2]));
                    helper.assertTrue(Math.abs(spent - 600) < 0.01 && Math.abs(sum - spent) < 0.01, "%s spent, %s arrives".formatted(spent, sum));
                    for (BlockPos goal : goals) helper.assertTrue(Math.abs(HearthTests.Inside.ember(sea, goal) - 200) < 0.01, "not split evenly");
                }
                if (tick < UP + 90) return false;
                helper.assertTrue(left(sea, c, d, Blocks.STONE) == 9, "goes on behind the receptor in its middle");
                return true;
            });
        }

        /** Machines on the ground, and a receptor on a ship that is somewhere else than its blocks. */
        static void beamAboard(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 27, 28);
            ServerPlayer player = sea.player(-24, YARD, 0);
            BlockPos pos = PrismTests.Inside.hanging(sea, player, Metal.DAWNSTONE, -16, 1, 0), source = port(sea, pos, 1);
            cell(sea, source, 20000);
            BlockPos deck = CreateTests.Inside.at(sea, 0, -2), goal = receptor(sea, CreateTests.Inside.at(sea, 1, 0).above(1), Direction.WEST);
            wall(sea, deck, deck.offset(4, 0, 4), Blocks.IRON_BLOCK);
            caster(sea, pos).add(EmberCaster.CAPACITY, true);
            PrismTests.Inside.wake(sea, pos, true);
            BlockPos[] there = {null};
            sea.run(900, tick -> {
                if (tick == 5) there[0] = CreateTests.Inside.assemble(sea, deck, deck.offset(4, 3, 4));
                if (tick == UP) {
                    PrismTests.Inside.isUp(sea, pos);
                    PrismTests.Inside.trigger(sea, pos, true);
                }
                if (tick < UP + 40) return false;
                double got = -1;
                for (BlockPos at : BlockPos.betweenClosed(there[0].offset(-8, -8, -8), there[0].offset(8, 8, 8))) if (sea.level.getBlockState(at).is(HearthTests.Inside.block("embers:ember_receiver"))) got = HearthTests.Inside.ember(sea, at);
                DevTest.LOG.info("PRISM beam aboard: {} arrived, {} left", got, HearthTests.Inside.ember(sea, source));
                helper.assertTrue(got > 0 && Math.abs(got + HearthTests.Inside.ember(sea, source) - 20000) < 0.01, "%s arrives on the ship".formatted(got));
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

        static void glare(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 40, 28);
            ServerPlayer player = sea.player(-24, YARD, 0);
            BlockPos prism = PrismTests.Inside.hanging(sea, player, Metal.PLATINUM, -16, 1, 0);
            wall(sea, CreateTests.Inside.at(sea, -2, -5), CreateTests.Inside.at(sea, -2, 5).above(5), Blocks.OBSIDIAN);
            Husk line = PrismTests.Inside.target(sea, -8, 0.5, 100), front = PrismTests.Inside.target(sea, -2.6, 1.9, 100), beside = PrismTests.Inside.target(sea, -8, 1.9, 100), out = PrismTests.Inside.target(sea, -2.6, 3.6, 100), behind = PrismTests.Inside.target(sea, -0.6, 0.5, 100);
            Mob villager = PrismTests.Inside.still(sea.add(EntityType.VILLAGER, -5, YARD, 0.5));
            PrismTests.Inside.wake(sea, prism, true);
            sea.run(900, tick -> {
                if (tick == UP) {
                    PrismTests.Inside.isUp(sea, prism);
                    helper.assertTrue(PrismTests.Inside.lost(line) == 0, "without a signal");
                    PrismTests.Inside.trigger(sea, prism, true);
                }
                if (tick == UP + 5) helper.assertTrue(PrismTests.Inside.lost(line) == 5 && PrismTests.Inside.lost(front) == 5 && PrismTests.Inside.lost(villager) == 5, "at once: %s, %s and %s".formatted(PrismTests.Inside.lost(line), PrismTests.Inside.lost(front), PrismTests.Inside.lost(villager)));
                if (tick < UP + 36) return false;
                helper.assertTrue(PrismTests.Inside.lost(line) == 20 && PrismTests.Inside.lost(front) == 20, "later: %s and %s".formatted(PrismTests.Inside.lost(line), PrismTests.Inside.lost(front)));
                helper.assertTrue(PrismTests.Inside.lost(beside) == 0 && PrismTests.Inside.lost(out) == 0 && PrismTests.Inside.lost(behind) == 0, "the others: %s, %s and %s".formatted(PrismTests.Inside.lost(beside), PrismTests.Inside.lost(out), PrismTests.Inside.lost(behind)));
                return true;
            });
        }

        /** Three players look at the same flash: one just like that, one with something else on their head, and one with dark glasses. */
        static void glasses(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 51, 28);
            ServerPlayer owner = sea.player(-24, YARD, 0);
            BlockPos prism = PrismTests.Inside.hanging(sea, owner, Metal.URANIUM, -20, 0);
            wall(sea, CreateTests.Inside.at(sea, 4, -3), CreateTests.Inside.at(sea, 5, 3).above(4), Blocks.OBSIDIAN);
            // The real ones if that mod is there.
            Item glasses = net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(net.minecraft.resources.ResourceLocation.parse("subterrous:citrine_spectacles")).orElse(Items.TURTLE_HELMET);
            List<ServerPlayer> all = List.of(sea.player(-14, YARD, 15), sea.player(-14, YARD, 17), sea.player(-14, YARD, 19));
            all.get(1).setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            all.get(2).setItemSlot(EquipmentSlot.HEAD, new ItemStack(glasses));
            PrismTests.Inside.wake(sea, prism, true);
            sea.run(700, tick -> {
                for (ServerPlayer player : all) player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, sea.origin.add(3, YARD + 1.5, 0.5));
                if (tick == UP - 30) PrismTests.Inside.fuel(sea, prism, "uranium");
                if (tick == UP + 210) PrismTests.Inside.trigger(sea, prism, true);
                if (tick < UP + 216) return false;
                List<Boolean> blind = all.stream().map(player -> player.getExistingDataOrNull(Content.DAZZLED) != null).toList();
                DevTest.LOG.info("PRISM glasses: {} helps, blind are {}", glasses, blind);
                helper.assertTrue(blind.equals(List.of(true, true, false)), "blind are " + blind);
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
            // Those die of it, with something in their hands and as if a player had hit them, and somebody else with a diamond does as well.
            double[][] places = {{-4, -18}, {-4, -9.5}, {-4, 19}};
            List<Husk> prey = java.util.Arrays.stream(places).map(place -> PrismTests.Inside.target(sea, place[0], place[1], 20)).toList();
            ServerPlayer stranger = sea.player(-6.5, YARD, -14 + 4.5);
            PrismTests.Inside.wake(sea, cold, true);
            PrismTests.Inside.wake(sea, hot, true);
            sea.run(900, tick -> {
                if (tick == UP - 30) PrismTests.Inside.fuel(sea, hot, "uranium");
                if (tick == UP + 200) {
                    for (Husk husk : prey) {
                        husk.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_SWORD));
                        husk.setGuaranteedDrop(EquipmentSlot.MAINHAND);
                        husk.setLastHurtByPlayer(player);
                    }
                    stranger.getInventory().clearContent();
                    stranger.getInventory().add(new ItemStack(Items.DIAMOND));
                }
                // Without that it spares them.
                if (tick == UP + 210 || tick == UP + 215) sea.level.getServer().setPvpAllowed(tick == UP + 210);
                if (tick == UP) PrismTests.Inside.isUp(sea, cold, hot);
                if (tick == UP + 210) {
                    PrismTests.Inside.trigger(sea, cold, true);
                    PrismTests.Inside.trigger(sea, hot, true);
                }
                if (tick == UP + 215) {
                    helper.assertTrue(Math.abs(PrismTests.Inside.lost(near) - 30) < 1.1F && Math.abs(PrismTests.Inside.lost(strong) - 60) < 1.1F && PrismTests.Inside.lost(out) < 1.1F, "%s, %s and %s".formatted(PrismTests.Inside.lost(near), PrismTests.Inside.lost(strong), PrismTests.Inside.lost(out)));
                    helper.assertTrue(left(sea, a, b, Blocks.STONE) < stones - 10, "no hole: " + left(sea, a, b, Blocks.STONE) + " of " + stones);
                    helper.assertTrue(sea.level.getEntitiesOfClass(ItemEntity.class, AABB.encapsulatingFullBlocks(a, b).inflate(8)).isEmpty(), "something drops");
                    for (int i = 0; i < places.length; i++) {
                        helper.assertTrue(prey.get(i).isRemoved(), "still there: " + prey.get(i));
                        BlockPos feet = BlockPos.containing(sea.origin.add(places[i][0], YARD + 0.1, places[i][1]));
                        helper.assertTrue(BlockPos.betweenClosedStream(feet.below(8), feet).anyMatch(pos -> sea.level.getBlockState(pos).is(Content.STAIN)), "no stain below " + feet);
                    }
                    AABB all = new AABB(sea.origin.add(-20, YARD - 9, -26), sea.origin.add(20, YARD + 9, 26));
                    helper.assertTrue(sea.level.getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class, all).isEmpty(), "experience");
                    List<ItemStack> things = sea.level.getEntitiesOfClass(ItemEntity.class, all).stream().map(ItemEntity::getItem).toList();
                    helper.assertTrue(stranger.isDeadOrDying() && things.size() == 1 && things.getFirst().is(Items.DIAMOND), stranger.getHealth() + " left, and there is " + things);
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

        /** Three shots of uranium at a ship in the air, a tilted one and one in water, and the fireballs of an ordinary blaze. */
        static void tears(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 56, 30);
            ServerPlayer player = sea.player(-24, YARD, 0);
            BlockPos[] prisms = new BlockPos[4], ships = new BlockPos[4];
            for (int i = 0; i < 4; i++) {
                prisms[i] = i == 3 ? ordinary(sea, player, -20, 18) : PrismTests.Inside.hanging(sea, player, Metal.URANIUM, -20, 0, i * 12 - 18);
                PrismTests.Inside.wake(sea, prisms[i], true);
            }
            java.util.function.IntUnaryOperator left = i -> (int) BlockPos.betweenClosedStream(ships[i].offset(-5, -5, -5), ships[i].offset(5, 5, 5)).filter(pos -> sea.level.getBlockState(pos).is(i == 3 ? Blocks.OAK_PLANKS : Blocks.IRON_BLOCK)).count();
            sea.run(700, tick -> {
                if (tick == UP - 30) for (int i = 0; i < 4; i++) {
                    if (i < 3) PrismTests.Inside.fuel(sea, prisms[i], "uranium");
                    else sea.level.getCapability(Capabilities.FluidHandler.BLOCK, prisms[i], Direction.WEST).fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.LAVA, 1000), net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                }
                if (tick == UP + 180) for (int i = 0; i < 4; i++) {
                    BlockPos from = CreateTests.Inside.at(sea, -4, i * 12 - 20), to = from.offset(4, 4, 4);
                    if (i == 2) {
                        wall(sea, from.offset(-2, 0, -2), to.offset(2, -1, 2), Blocks.GLASS);
                        wall(sea, from.offset(-1, 0, -1), to.offset(1, -1, 1), Blocks.WATER);
                        // The beam comes through here, as somebody else would hold it up.
                        wall(sea, from.offset(-2, 0, 2), from.offset(-2, 0, 2), Blocks.AIR);
                    }
                    wall(sea, from, to, i == 3 ? Blocks.OAK_PLANKS : Blocks.IRON_BLOCK);
                    ships[i] = CreateTests.Inside.assemble(sea, from, to).offset(2, 2, 2);
                    if (i != 1) continue;
                    ServerSubLevel ship = PrismTests.Inside.ship(sea, ships[i]);
                    RigidBodyHandle.of(ship).teleport(new Vector3d(ship.logicalPose().position()).add(1, 0.5, 0), new org.joml.Quaterniond().rotateY(0.6).rotateX(0.4));
                }
                if (tick < UP + 181) return false;
                for (BlockPos ship : ships) if (PrismTests.Inside.ship(sea, ship) != null) hold(PrismTests.Inside.ship(sea, ship));
                if (tick == UP + 225) for (BlockPos prism : prisms) PrismTests.Inside.trigger(sea, prism, true);
                if (tick < UP + 400) return false;
                int[] all = java.util.stream.IntStream.range(0, 4).map(left).toArray();
                DevTest.LOG.info("PRISM tears ships: {} left in the air, {} of a tilted one, {} in water, {} of the planks", all[0], all[1], all[2], all[3]);
                helper.assertTrue(all[0] < 112 && all[1] < 112 && all[2] < 112, "leaves " + java.util.Arrays.toString(all));
                helper.assertTrue(all[3] < 125, "the fireballs do nothing");
                return true;
            });
        }

        static void deck(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 41, 28);
            ServerPlayer player = sea.player(-24, YARD, 0);
            BlockPos prism = PrismTests.Inside.hanging(sea, player, Metal.URANIUM, -20, 0), raft = CreateTests.Inside.at(sea, -4, 3).above(4);
            wall(sea, CreateTests.Inside.at(sea, 0, -2), CreateTests.Inside.at(sea, 0, 2).above(3), Blocks.STONE);
            Husk husk = PrismTests.Inside.target(sea, 20, 20, 20);
            BlockPos[] at = {raft};
            PrismTests.Inside.wake(sea, prism, true);
            sea.run(900, tick -> {
                if (tick == UP + 170) {
                    wall(sea, raft, raft.offset(4, 0, 4), Blocks.IRON_BLOCK);
                    at[0] = CreateTests.Inside.assemble(sea, raft, raft.offset(4, 0, 4));
                }
                if (tick < UP + 171) return false;
                ServerSubLevel ship = PrismTests.Inside.ship(sea, at[0]);
                hold(ship);
                Vec3 middle = middle(ship);
                if (tick == UP + 190) husk.teleportTo(middle.x, ship.boundingBox().maxY() + 0.05, middle.z);
                if (tick == UP + 210) PrismTests.Inside.trigger(sea, prism, true);
                if (tick < UP + 215) return false;
                helper.assertTrue(husk.isRemoved(), "%s has %s left at %s, and the deck is at %s".formatted(husk, husk.getHealth(), husk.position(), middle));
                List<BlockPos> stains = BlockPos.betweenClosedStream(at[0].offset(-6, -3, -6), at[0].offset(6, 3, 6)).filter(pos -> sea.level.getBlockState(pos).is(Content.STAIN)).map(BlockPos::immutable).toList();
                helper.assertTrue(stains.size() == 1 && PrismTests.Inside.ship(sea, stains.getFirst()) == ship, "stains aboard: " + stains);
                BlockPos ground = CreateTests.Inside.at(sea, 0, 0);
                helper.assertTrue(BlockPos.betweenClosedStream(ground.offset(-12, -2, -12), ground.offset(12, 3, 12)).noneMatch(pos -> sea.level.getBlockState(pos).is(Content.STAIN)), "one on the ground");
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
                if (tick == UP + 2) helper.assertTrue(husk.getX() < sea.origin.x - 10, "gone before the bolt");
                if (tick == UP + 8) {
                    helper.assertTrue(husk.getX() > sea.origin.x + 12 && husk.getX() < sea.origin.x + 14 && !husk.isInWall(), "the husk is at " + husk.position().subtract(sea.origin));
                    helper.assertTrue(friend.getX() > sea.origin.x + 12 && friend.getX() < sea.origin.x + 14 && foe.getX() < sea.origin.x - 10 && beside.getX() < sea.origin.x - 10, "%s, %s and %s".formatted(friend.position().subtract(sea.origin), foe.position().subtract(sea.origin), beside.position().subtract(sea.origin)));
                    husk.teleportTo(sea.origin.x - 20 + 4.5, husk.getY(), husk.getZ());
                }
                if (tick == UP + 190) helper.assertTrue(husk.getX() < sea.origin.x - 10, "too early");
                if (tick < UP + 214) return false;
                helper.assertTrue(husk.getX() > sea.origin.x + 12, "not again after 10 seconds");
                return true;
            });
        }

        private static String notes(Sea sea, BlockPos pylon) {
            return PrismNotes.lines(sea.level, PrismTests.Inside.pylon(sea, pylon).power()).stream().map(net.minecraft.network.chat.Component::getString).collect(java.util.stream.Collectors.joining(" / "));
        }

        /** What goggles show while it is ready: how long the rest will be with this ship. */
        private static void says(Sea sea, BlockPos pylon, String title, ServerSubLevel ship) {
            PrismPower power = (PrismPower) PrismTests.Inside.pylon(sea, pylon).power();
            Recharge rest = power instanceof MithrilDash dash ? dash.recharge() : ((ElectrumGate) power).recharge();
            double mass = ship.getMassTracker().getMass(), seconds = power instanceof MithrilDash ? Math.max(mass * 0.05, 1) : Math.max(mass * 0.1, 2);
            String said = notes(sea, pylon);
            DevTest.LOG.info("PRISM goggles say {} for {} kpg", said, mass);
            sea.helper.assertTrue(said.startsWith(title) && said.contains("Ready") && Math.abs(rest.weight() - mass) < 1 && Math.abs(rest.next() / 20.0 - seconds) < 0.1, said + " for " + mass);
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
                    says(sea, at[0], "Teleport", ship);
                    PrismTests.Inside.trigger(sea, at[0], true);
                }
                if (tick == UP + 50) {
                    String said = notes(sea, at[0]);
                    DevTest.LOG.info("PRISM goggles say {}", said);
                    helper.assertTrue(said.contains("recharging") || said.contains("Recharging: "), said);
                }
                if (tick > UP + 20 && tick < UP + 30) DevTest.LOG.info("PRISM {} ship at {}, pig at {}", tick - UP - 20, middle(ship).subtract(sea.origin), pig.position().subtract(sea.origin));
                if (tick < UP + 60) return false;
                double way = middle(ship).x - before[0], carried = pig.getX() - before[1];
                helper.assertTrue(way > 33 && way < 36.5, "went " + way);
                helper.assertTrue(Math.abs(carried - way) < 0.6 && pig.getY() > base.getY() - 2, "the pig went " + carried + " instead of " + way);
                return true;
            });
        }

        /** Both prisms are in the world, with a ship in front of each of them, and one more beside the first one. Only the one with fuel takes its ship along, and whoever is on it or next to it. */
        static void ferry(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 46, 28);
            ServerPlayer player = sea.player(-24, YARD, 0);
            BlockPos hot = PrismTests.Inside.hanging(sea, player, Metal.ELECTRUM, -20, 8, -8), cold = PrismTests.Inside.hanging(sea, player, Metal.ELECTRUM, -20, 8, 12);
            BlockPos end = CreateTests.Inside.at(sea, 20, 0);
            wall(sea, end.offset(0, 2, -20), end.offset(0, 14, 20), Blocks.STONE);
            // The gate goes from -17 to -14, and from 7 to 10 above the ground. The last one is right beside it. They sink a bit until then.
            List<BlockPos> corners = List.of(hot.offset(5, 1, -1), cold.offset(5, 1, -1), hot.offset(5, 1, 2));
            for (BlockPos corner : corners) wall(sea, corner, corner.offset(0, 1, 2), Blocks.IRON_BLOCK);
            BlockPos[] at = new BlockPos[3];
            Husk husk = PrismTests.Inside.target(sea, -16.5, -7.5, 100);
            Pig pig = sea.add(EntityType.PIG, -14.5, YARD + 9.1, -7.5);
            PrismTests.Inside.still(pig);
            for (Mob mob : List.of(husk, pig)) mob.setNoGravity(true);
            for (BlockPos one : List.of(hot, cold)) PrismTests.Inside.wake(sea, one, true);
            Vec3[] before = new Vec3[5];
            sea.run(900, tick -> {
                if (tick == 5) for (int i = 0; i < 3; i++) at[i] = CreateTests.Inside.assemble(sea, corners.get(i), corners.get(i).offset(0, 1, 2));
                if (tick < 6) return false;
                ServerSubLevel[] ships = {PrismTests.Inside.ship(sea, at[0]), PrismTests.Inside.ship(sea, at[1]), PrismTests.Inside.ship(sea, at[2])};
                for (ServerSubLevel ship : ships) hold(ship);
                if (tick == UP - 30) PrismTests.Inside.fuel(sea, hot, "electrum");
                if (tick == UP + 42) {
                    PrismTests.Inside.isUp(sea, hot, cold);
                    husk.moveTo(sea.origin.add(-16.5, YARD + 7.2, -7.5));
                    double top = ships[0].boundingBox().maxY();
                    pig.moveTo(sea.origin.x - 14.5, top + 0.05, sea.origin.z - 7.5);
                    for (int i = 0; i < 3; i++) before[i] = middle(ships[i]);
                    before[3] = husk.position();
                    before[4] = pig.position();
                    DevTest.LOG.info("PRISM ferry: ships at {} {} {}, goggles say {} and {}", before[0].subtract(sea.origin), before[1].subtract(sea.origin), before[2].subtract(sea.origin), notes(sea, hot), notes(sea, cold));
                    helper.assertTrue(notes(sea, hot).contains("kpg") && !notes(sea, cold).contains("kpg"), "goggles say " + notes(sea, hot) + " and " + notes(sea, cold));
                    PrismTests.Inside.trigger(sea, hot, true);
                    PrismTests.Inside.trigger(sea, cold, true);
                }
                if (tick == UP + 50) helper.assertTrue(Math.abs(middle(ships[0]).x - before[0].x) < 0.5, "gone at once");
                if (tick == UP + 75) {
                    double way = middle(ships[0]).x - before[0].x, mass = ships[0].getMassTracker().getMass();
                    Recharge rest = ((ElectrumGate) PrismTests.Inside.pylon(sea, hot).power()).recharge();
                    DevTest.LOG.info("PRISM ferry: ways {} {} {}, husk {}, pig {}, {} kpg rest for {}", way, middle(ships[1]).x - before[1].x, middle(ships[2]).x - before[2].x, husk.getX() - before[3].x, pig.getX() - before[4].x, mass, rest.whole());
                    helper.assertTrue(way > 33 && way < 34.5, "the ship went " + way);
                    helper.assertTrue(Math.abs(middle(ships[1]).x - before[1].x) < 0.5, "one without fuel moves a ship");
                    helper.assertTrue(Math.abs(middle(ships[2]).x - before[2].x) < 0.5, "takes the ship beside it along");
                    helper.assertTrue(Math.abs(husk.getX() - before[3].x - way) < 0.6 && Math.abs(pig.getX() - before[4].x - way) < 0.6, "the husk went %s and the pig %s".formatted(husk.getX() - before[3].x, pig.getX() - before[4].x));
                    helper.assertTrue(rest.whole() == Math.max((int) (mass * 0.1 * 20), 40), "rests for " + rest.whole());
                    for (BlockPos one : List.of(hot, cold)) PrismTests.Inside.trigger(sea, one, false);
                    // Something is in the way of the next one.
                    wall(sea, hot.offset(7, -2, -2), hot.offset(7, 2, 2), Blocks.STONE);
                    husk.moveTo(sea.origin.add(-16.5, YARD + 7.2, -7.5));
                }
                return tick >= UP + 80;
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
                    says(sea, at[0], "Dash", ship);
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
