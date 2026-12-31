package thebrinetest;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.contraptions.glue.SuperGlueEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.content.kinetics.simpleRelays.CogWheelBlock;
import com.simibubi.create.content.redstone.analogLever.AnalogLeverBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.compat.tether.AttackMode;
import io.github.ashrielv.thebrine.compat.tether.BlazeSeeker;
import io.github.ashrielv.thebrine.compat.tether.BlazeTether;
import io.github.ashrielv.thebrine.compat.tether.ControlMode;
import io.github.ashrielv.thebrine.compat.tether.FireMode;
import io.github.ashrielv.thebrine.compat.tether.LinkEntity;
import io.github.ashrielv.thebrine.compat.tether.Lock;
import io.github.ashrielv.thebrine.compat.tether.SeekerEntity;
import io.github.ashrielv.thebrine.compat.tether.TetherEntity;
import io.github.ashrielv.thebrine.compat.tether.TetherLink;
import io.github.ashrielv.thebrine.compat.tether.TetherParts;
import io.github.ashrielv.thebrine.compat.tether.Trigger;
import io.github.ashrielv.thebrine.entity.Flicker;
import io.github.ashrielv.thebrine.metal.Metal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

import static thebrinetest.Sea.YARD;

/** Blaze seekers with tethers on top of them, and what came together with them. */
@GameTestHolder("the_brine_tether")
@PrefixGameTestTemplate(false)
public final class SeekerTests {
    private SeekerTests() {
    }

    /** One out of an empty tether, and none out of a full one. */
    @GameTest(template = "pad", timeoutTicks = 100, batch = "small")
    public static void isCrafted(GameTestHelper helper) {
        Inside.recipe(helper);
    }

    /** Whoever sneaks lets the Flicker out, on the ground and in the air. */
    @GameTest(template = "pad", timeoutTicks = 200, batch = "small")
    public static void letsItOut(GameTestHelper helper) {
        Inside.out(helper);
    }

    /** What a click with a link does, and what the link says about that. */
    @GameTest(template = "pad", timeoutTicks = 500, batch = "seek")
    public static void knowsItsLinks(GameTestHelper helper) {
        Inside.links(helper);
    }

    /** It only looks around the sides with a link and with signals, and turns the powered side of the tether there. */
    @GameTest(template = "pad", timeoutTicks = 1100, batch = "seek")
    public static void turnsItsTether(GameTestHelper helper) {
        Inside.turns(helper);
    }

    /** The tether lies on its side, so that one takes care of the height. */
    @GameTest(template = "pad", timeoutTicks = 900, batch = "seek")
    public static void leavesTheHeightToIt(GameTestHelper helper) {
        Inside.height(helper);
    }

    /** The only powered side of the tether is up, so turning does nothing to that. */
    @GameTest(template = "pad", timeoutTicks = 900, batch = "lift")
    public static void turnsUpwardTethers(GameTestHelper helper) {
        Inside.upward(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 1100, batch = "lift")
    public static void standsOnAnother(GameTestHelper helper) {
        Inside.stacked(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 1500, batch = "lists")
    public static void readsLists(GameTestHelper helper) {
        Inside.lists(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 400, batch = "lists")
    public static void letsFluidsThrough(GameTestHelper helper) {
        Inside.fluids(helper);
    }

    /** Whoever aims with the tether turns the seeker as well. */
    @GameTest(template = "pad", timeoutTicks = 700, batch = "lists")
    public static void followsThemToo(GameTestHelper helper) {
        Inside.steered(helper);
    }

    /** On a ship, neither of them is after that ship. */
    @GameTest(template = "pad", timeoutTicks = 1100, batch = "decks")
    public static void sparesItsShip(GameTestHelper helper) {
        Inside.aboard(helper);
    }

    /** Two of them on the same ship, each with a tether on it. */
    @GameTest(template = "pad", timeoutTicks = 800, batch = "decks")
    public static void seekersShareOutTargets(GameTestHelper helper) {
        Inside.shares(helper);
    }

    /** While the tether on it holds something. */
    @GameTest(template = "pad", timeoutTicks = 800, batch = "decks")
    public static void putsTethersBack(GameTestHelper helper) {
        Inside.back(helper);
    }

    /** With its panel each of the two only turns around its own axis, or also tips over. */
    @GameTest(template = "pad", timeoutTicks = 1600, batch = "panel")
    public static void obeysItsPanel(GameTestHelper helper) {
        Inside.panel(helper);
    }

    /** Both are locked to their axes as soon as there is a link for one on its side, and somebody can change that. */
    @GameTest(template = "pad", timeoutTicks = 900, batch = "locks")
    public static void setsItsPanel(GameTestHelper helper) {
        Inside.sets(helper);
    }

    /** With two powered sides, whichever is closer from how it is turned right now, and with four of them none. */
    @GameTest(template = "pad", timeoutTicks = 1300, batch = "locks")
    public static void bringsTheNearestSide(GameTestHelper helper) {
        Inside.nearest(helper);
    }

    /** A weak signal opens a narrow arc. */
    @GameTest(template = "pad", timeoutTicks = 700, batch = "locks")
    public static void measuresSignals(GameTestHelper helper) {
        Inside.strength(helper);
    }

    /** Its own platform has a wall between the turret and the target. */
    @GameTest(template = "pad", timeoutTicks = 500, batch = "past")
    public static void seekerTurnsPastWalls(GameTestHelper helper) {
        Inside.past(helper, 48, Lock.NONE, 0);
    }

    @GameTest(template = "pad", timeoutTicks = 500, batch = "past")
    public static void seekerTurnsPastWallsForLocked(GameTestHelper helper) {
        Inside.past(helper, 49, Lock.TETHER, 0);
    }

    /** From up there it can also look over it. */
    @GameTest(template = "pad", timeoutTicks = 500, batch = "past")
    public static void seekerLeansOverWalls(GameTestHelper helper) {
        Inside.past(helper, 50, Lock.NONE, 4);
    }

    /** There is not enough room to lean over as far as it should. */
    @GameTest(template = "pad", timeoutTicks = 500, batch = "past")
    public static void seekerLeansAsFarAsItCan(GameTestHelper helper) {
        Inside.strains(helper);
    }

    static final class Inside {
        /** Puts a floor of planks around this block, as wide as that to every side, and glues all of it together up to this height. */
        private static void platform(Sea sea, BlockPos stand, int half, int high) {
            for (BlockPos pos : BlockPos.betweenClosed(stand.offset(-half, 0, -half), stand.offset(half, 0, half))) if (sea.level.getBlockState(pos).isAir()) sea.level.setBlockAndUpdate(pos, Blocks.OAK_PLANKS.defaultBlockState());
            sea.level.addFreshEntity(new SuperGlueEntity(sea.level, new AABB(stand.offset(-half, 0, -half)).minmax(new AABB(stand.offset(half, high, half)))));
        }

        static void past(GameTestHelper helper, int index, Lock lock, int high) {
            Sea sea = CreateTests.Inside.sea(helper, index, 26);
            ServerPlayer player = sea.player(-10, YARD, 10);
            for (int i = 0; i < high; i++) sea.level.setBlockAndUpdate(CreateTests.Inside.at(sea, 0, 0).above(i), Blocks.STONE.defaultBlockState());
            Base base = base(sea, player, CreateTests.Inside.at(sea, 0, 0).above(high), 64);
            BlockPos stand = base.pos.above(), tether = stand.above();
            sea.level.setBlockAndUpdate(stand, Blocks.IRON_BLOCK.defaultBlockState());
            TetherTests.Inside.Turret turret = TetherTests.Inside.build(sea, player, tether, null, 128);
            for (int i = 1; i <= 5; i++) sea.level.setBlockAndUpdate(stand.north(i), Blocks.OAK_PLANKS.defaultBlockState());
            for (BlockPos pos : BlockPos.betweenClosed(stand.offset(-2, 1, -5), stand.offset(2, 3, -5))) sea.level.setBlockAndUpdate(pos, Blocks.OAK_PLANKS.defaultBlockState());
            sea.level.addFreshEntity(new SuperGlueEntity(sea.level, new AABB(stand.offset(-3, 0, -5)).minmax(new AABB(stand.offset(3, 1, 3)))));
            sea.level.addFreshEntity(new SuperGlueEntity(sea.level, new AABB(stand.offset(-2, 0, -5)).minmax(new AABB(stand.offset(2, 3, -5)))));
            turret.lever(Direction.NORTH, true);
            TetherTests.Inside.click(player, tether);
            Mob mob = TetherTests.Inside.strong(PrismTests.Inside.target(sea, 14.5, 2.5, 400));
            mob.moveTo(sea.origin.add(14.5, YARD + 2.5, 2.5));
            Plan plan = new Plan();
            plan.then(30, () -> {
                turret.find();
                base.link(player, turret.tether, Direction.EAST);
                base.seeker().choose(lock);
                TetherTests.Inside.click(player, base.pos);
            });
            plan.then(PrismTests.Inside.UP + 90, () -> {
                turret.tether = base.moved(turret.tether);
                Vec3 way = to(turret, mob).normalize(), side = face(sea, turret.tether, Direction.NORTH);
                double leans = lean(sea, turret.tether), past = Math.toDegrees(Math.acos(Math.clamp(level(side, way), -1, 1)));
                DevTest.LOG.info("SEEKER past {} from {} up: {}, its tether is {}, leans over by {}, {} past it, lost {}", lock, high, base.mood(), turret.mood(), leans, past, PrismTests.Inside.lost(mob));
                base.is("aimed");
                turret.is("aimed");
                helper.assertTrue(turret.aim().normalize().dot(way) > 0.998 && PrismTests.Inside.lost(mob) > 5, "does not hit it");
                helper.assertTrue(high > 0 ? leans > 3 : leans < 1 && past > 5, "leans over by " + leans + ", " + past + " past it");
            });
            sea.run(400, plan::run);
        }

        static void strains(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 51, 26);
            ServerPlayer player = sea.player(-3.5, YARD, 3.5);
            Base base = base(sea, player, CreateTests.Inside.at(sea, 0, 0), 64);
            BlockPos stand = base.pos.above(), tether = stand.above();
            sea.level.setBlockAndUpdate(stand, Blocks.IRON_BLOCK.defaultBlockState());
            TetherTests.Inside.Turret turret = TetherTests.Inside.build(sea, player, tether, null, 128);
            platform(sea, stand, 3, 1);
            turret.lever(Direction.NORTH, true);
            TetherTests.Inside.click(player, tether);
            Mob mob = TetherTests.Inside.strong(PrismTests.Inside.target(sea, 14.5, 2.5, 400));
            mob.moveTo(sea.origin.add(14.5, YARD + 13, 2.5));
            boolean[] looks = {false};
            Plan plan = new Plan();
            plan.then(30, () -> {
                turret.find();
                turret.tether().choose(ControlMode.MANUAL, FireMode.AUTO);
                base.link(player, turret.tether, Direction.EAST);
                base.seeker().choose(Lock.TETHER);
                TetherTests.Inside.click(player, base.pos);
            });
            plan.then(PrismTests.Inside.UP + 30, () -> {
                turret.tether = base.moved(turret.tether);
                DevTest.LOG.info("SEEKER strains, before: {}, its tether is {}", base.mood(), turret.mood());
                base.is("blocked");
                TetherTests.Inside.click(player, turret.tether);
                looks[0] = true;
            });
            plan.then(80, () -> {
                double leans = lean(sea, turret.tether);
                DevTest.LOG.info("SEEKER strains: {}, its tether is {}, leans over by {}", base.mood(), turret.mood(), leans);
                base.is("steered");
                helper.assertTrue(leans > 8 && leans < 30, "leans over by " + leans);
            });
            sea.run(400, tick -> {
                if (looks[0]) player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, mob.getBoundingBox().getCenter());
                return plan.run(tick);
            });
        }

        /** A seeker with a cog in the west of it. */
        static final class Base {
            final Sea sea;
            BlockPos pos;

            Base(Sea sea, BlockPos pos) {
                this.sea = sea;
                this.pos = pos;
            }

            SeekerEntity seeker() {
                return (SeekerEntity) this.sea.level.getBlockEntity(this.pos);
            }

            BlockState state() {
                return this.sea.level.getBlockState(this.pos);
            }

            CompoundTag saved() {
                return this.seeker().saveWithFullMetadata(this.sea.level.registryAccess());
            }

            UUID id() {
                return this.saved().getUUID("Id");
            }

            String mood() {
                CompoundTag tag = this.seeker().getUpdateTag(this.sea.level.registryAccess());
                return TetherTests.Inside.MOODS[tag.getInt("Mood")] + (tag.contains("Prey") ? " " + tag.get("Prey") : "");
            }

            void is(String mood) {
                this.sea.helper.assertTrue(this.mood().startsWith(mood), "the seeker is " + this.mood() + ", and not " + mood);
            }

            /** Where that is now what has been there above it. */
            BlockPos moved(BlockPos before) {
                CompoundTag rig = this.saved().getCompound("Rig");
                this.sea.helper.assertTrue(rig.contains("First"), "the seeker has not taken anything: " + this.mood());
                return before.offset(NbtUtils.readBlockPos(rig, "First").orElseThrow().subtract(this.pos.above()));
            }

            void lever(Direction side) {
                TetherTests.Inside.Turret place = new TetherTests.Inside.Turret(this.sea, this.pos);
                place.lever(side, true);
            }

            LinkEntity link(Direction side) {
                return (LinkEntity) this.sea.level.getBlockEntity(this.pos.relative(side));
            }

            /** Tunes one to that, and puts it onto this side. */
            void link(ServerPlayer player, BlockPos tuned, Direction side) {
                PylonTests.useOn(player, new ItemStack(TetherParts.TETHER_LINK_ITEM.get()), tuned, Direction.SOUTH);
                this.sea.helper.assertTrue(player.getMainHandItem().has(TetherParts.TUNED.get()), "is not tuned to " + this.sea.level.getBlockState(tuned));
                PylonTests.useOn(player, player.getMainHandItem(), this.pos, side);
                this.sea.helper.assertTrue(this.link(side) != null && player.getMainHandItem().isEmpty(), "there is no link: " + this.sea.level.getBlockState(this.pos.relative(side)));
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            }
        }

        static ItemStack flickering(Sea sea, ServerPlayer player) {
            ItemStack full = MetalTests.use(player, sea.add(Content.FLICKER.get(), 0, YARD, 1), TetherParts.BLAZE_SEEKER_ITEM.get());
            sea.helper.assertTrue(full.is(TetherParts.BLAZE_SEEKER_ITEM.get()) && full.has(Content.SOUL.get()), "the Flicker did not go in");
            return full;
        }

        static Base base(Sea sea, ServerPlayer player, BlockPos pos, int speed) {
            BlockPos cog = pos.west(), motor = cog.below();
            sea.level.setBlockAndUpdate(motor, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING, Direction.UP));
            sea.level.setBlockAndUpdate(cog, AllBlocks.COGWHEEL.getDefaultState().setValue(CogWheelBlock.AXIS, Direction.Axis.Y));
            ((SmartBlockEntity) sea.level.getBlockEntity(motor)).getBehaviour(ScrollValueBehaviour.TYPE).setValue(speed);
            PylonTests.useOn(player, flickering(sea, player), pos.below(), Direction.UP);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            Base base = new Base(sea, pos);
            sea.helper.assertTrue(base.state().getBlock() instanceof BlazeSeeker && base.state().getValue(BlazeTether.OCCUPIED) && base.seeker().soul() != null, "no seeker there: " + base.state());
            return base;
        }

        static void glue(Sea sea, BlockPos one, BlockPos other) {
            sea.level.addFreshEntity(new SuperGlueEntity(sea.level, new AABB(one).minmax(new AABB(other))));
        }

        /** An upright tether on a block on top of the seeker, with a cog in the west and a powered side in the north. It already holds its turret, which points to the east. */
        static TetherTests.Inside.Turret upright(Sea sea, ServerPlayer player, BlockPos seeker, Metal metal) {
            BlockPos stand = seeker.above(), tether = stand.above();
            sea.level.setBlockAndUpdate(stand, Blocks.IRON_BLOCK.defaultBlockState());
            TetherTests.Inside.Turret turret = TetherTests.Inside.build(sea, player, tether, metal, 128);
            glue(sea, stand.west(), tether);
            turret.lever(Direction.NORTH, true);
            TetherTests.Inside.click(player, tether);
            return turret;
        }

        /** It hangs at the eastern side of a column of two blocks, and its nozzle points to the north. */
        static TetherTests.Inside.Turret sideways(Sea sea, ServerPlayer player, BlockPos seeker, Direction cogs, Direction powered) {
            BlockPos foot = seeker.above(), tether = foot.above().east();
            for (BlockPos pos : List.of(foot, foot.above())) sea.level.setBlockAndUpdate(pos, Blocks.IRON_BLOCK.defaultBlockState());
            TetherTests.Inside.Turret turret = TetherTests.Inside.build(sea, player, tether, Direction.EAST, Direction.NORTH, Direction.EAST, cogs, null, 128);
            glue(sea, foot, tether.relative(cogs));
            turret.lever(powered, true);
            TetherTests.Inside.click(player, tether);
            return turret;
        }

        /** Which way this side of a block on a ship really looks. */
        static Vec3 face(Sea sea, BlockPos pos, Direction side) {
            Vec3 middle = Vec3.atCenterOf(pos);
            return SubLevels.outside(sea.level, pos, middle.add(Vec3.atLowerCornerOf(side.getNormal()))).subtract(SubLevels.outside(sea.level, pos, middle));
        }

        static double level(Vec3 one, Vec3 other) {
            return one.multiply(1, 0, 1).normalize().dot(other.multiply(1, 0, 1).normalize());
        }

        static Vec3 to(TetherTests.Inside.Turret turret, LivingEntity one) {
            return one.getBoundingBox().getCenter().subtract(turret.pivot());
        }

        /** Upright on a block on top of the seeker, with a powered side in the north. Its nozzle points there as well, but a block further to the east than what it turns around. */
        static TetherTests.Inside.Turret aside(Sea sea, ServerPlayer player, BlockPos seeker) {
            BlockPos stand = seeker.above(), tether = stand.above(), motor = stand.west(), cog = tether.west();
            sea.level.setBlockAndUpdate(stand, Blocks.IRON_BLOCK.defaultBlockState());
            sea.level.setBlockAndUpdate(motor, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING, Direction.UP));
            sea.level.setBlockAndUpdate(cog, AllBlocks.COGWHEEL.getDefaultState().setValue(CogWheelBlock.AXIS, Direction.Axis.Y));
            ((SmartBlockEntity) sea.level.getBlockEntity(motor)).getBehaviour(ScrollValueBehaviour.TYPE).setValue(128);
            PylonTests.useOn(player, TetherTests.Inside.flickering(sea, player), stand, Direction.UP);
            TetherTests.Inside.Turret turret = new TetherTests.Inside.Turret(sea, tether, Direction.UP, Direction.NORTH, Direction.UP);
            BlockPos arm = turret.first.east();
            turret.pylon = arm.north();
            turret.link = turret.pylon.north().above();
            PylonTests.useOn(player, new ItemStack(TetherParts.TETHER_LINK_ITEM.get()), tether, Direction.SOUTH);
            ItemStack link = player.getMainHandItem(), packed = TetherTests.Inside.blaze(sea, player, null);
            sea.level.setBlockAndUpdate(turret.first, Blocks.IRON_BLOCK.defaultBlockState());
            sea.level.setBlockAndUpdate(arm, Blocks.REDSTONE_BLOCK.defaultBlockState());
            PylonTests.useOn(player, packed, arm, Direction.NORTH);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            PrismTests.Inside.put(sea, player, turret.pylon);
            PylonTests.useOn(player, link, turret.pylon.north(), Direction.UP);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            sea.helper.assertTrue(turret.link() != null, "no link there: " + sea.level.getBlockState(turret.link));
            glue(sea, turret.first, turret.pylon);
            glue(sea, motor, tether);
            turret.lever(Direction.NORTH, true);
            TetherTests.Inside.click(player, tether);
            return turret;
        }

        /** How far what is on the seeker leans over, in degrees. */
        static double lean(Sea sea, BlockPos on) {
            return Math.toDegrees(Math.acos(Math.min(face(sea, on, Direction.UP).normalize().y, 1)));
        }

        /** How far the turret has tipped over on its tether, in degrees. */
        static double tip(TetherTests.Inside.Turret turret) {
            return Math.toDegrees(Math.asin(Math.clamp(turret.aim().normalize().dot(face(turret.sea, turret.tether, Direction.UP).normalize()), -1, 1)));
        }

        static void panel(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 32, 26);
            ServerPlayer player = sea.player(-10, YARD, 10);
            Base base = base(sea, player, CreateTests.Inside.at(sea, 0, 0), 64);
            TetherTests.Inside.Turret turret = aside(sea, player, base.pos);
            Mob mob = TetherTests.Inside.strong(PrismTests.Inside.target(sea, 8.5, 3.5, 400));
            java.util.function.Consumer<Vec3> next = at -> {
                mob.moveTo(sea.origin.add(at.x, YARD + at.y, at.z));
                mob.setHealth(400);
            };
            // How far the one leans over, how far the other one tips over, and whether it hits.
            record Range(double least, double most) {
                boolean has(double angle) {
                    return Math.abs(angle) >= this.least && Math.abs(angle) <= this.most;
                }
            }
            interface Check {
                void see(String what, Range lean, Range tip, boolean hits);
            }
            Check check = (what, lean, tip, hits) -> {
                double leans = lean(sea, turret.tether), tips = tip(turret);
                DevTest.LOG.info("SEEKER panel, {}: {}, its tether is {}, leans over by {}, tips over by {}, the nozzle points at {}, wanted {}, lost {}", what, base.mood(), turret.mood(), leans, tips, turret.aim(), to(turret, mob).normalize(), PrismTests.Inside.lost(mob));
                base.is(hits ? "aimed" : "searching");
                turret.is(hits ? "aimed" : "searching");
                helper.assertTrue(lean.has(leans) && tip.has(tips), what + ": leans over by " + leans + " and tips over by " + tips);
                helper.assertTrue(hits == PrismTests.Inside.lost(mob) > 5, what + ": it lost " + PrismTests.Inside.lost(mob));
            };
            Range none = new Range(0, 0.6);
            // The one is too high for the tether alone, and the other one is not.
            Vec3 high = new Vec3(8.5, 12, 3.5), low = new Vec3(10.5, 8, -3.5), level = new Vec3(12.5, 2.5, 5.5);
            next.accept(high);
            Plan plan = new Plan();
            plan.then(30, () -> {
                turret.find();
                base.link(player, turret.tether, Direction.EAST);
                helper.assertTrue(base.seeker().lock() == Lock.NONE, "is locked from the start");
                TetherTests.Inside.click(player, base.pos);
            });
            plan.then(PrismTests.Inside.UP + 80, () -> {
                turret.tether = base.moved(turret.tether);
                check.see("free, high up", new Range(4, 25), new Range(30, 45.1), true);
                next.accept(low);
            });
            plan.then(100, () -> {
                check.see("free, not that high", none, new Range(20, 40), true);
                base.seeker().choose(Lock.SEEKER);
                mob.setHealth(400);
            });
            plan.then(60, () -> {
                check.see("the seeker is locked, not that high", none, new Range(20, 40), true);
                next.accept(high);
            });
            plan.then(20, () -> mob.setHealth(400));
            plan.then(150, () -> {
                check.see("the seeker is locked, high up", none, none, false);
                base.seeker().choose(Lock.TETHER);
                next.accept(low);
            });
            plan.then(120, () -> {
                check.see("the tether is locked", new Range(20, 40), none, true);
                base.seeker().choose(Lock.BOTH);
            });
            plan.then(20, () -> mob.setHealth(400));
            plan.then(180, () -> {
                check.see("both are locked", none, none, false);
                next.accept(level);
            });
            plan.then(100, () -> {
                check.see("both are locked, as high as the nozzle", none, none, true);
                base.seeker().choose(Lock.NONE);
                mob.discard();
            });
            plan.then(150, () -> helper.assertTrue(level(face(sea, turret.tether, Direction.NORTH), new Vec3(0, 0, -1)) > 0.9999 && lean(sea, turret.tether) < 0.6, "is not back at home"));
            sea.run(1300, plan::run);
        }

        static void sets(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 33, 26);
            ServerPlayer player = sea.player(-10, YARD, 10);
            Base base = base(sea, player, CreateTests.Inside.at(sea, 0, 0), 64);
            TetherTests.Inside.Turret turret = sideways(sea, player, base.pos, Direction.UP, Direction.NORTH);
            java.util.function.Consumer<Lock> has = lock -> helper.assertTrue(base.seeker().lock() == lock && lock.name().equals(base.saved().getString("Axes")), "is set to " + base.seeker().lock() + ", and not to " + lock);
            java.util.function.Consumer<Lock> press = lock -> base.seeker().getBehaviour(ScrollValueBehaviour.TYPE).setValueSettings(player, new ValueSettingsBehaviour.ValueSettings(0, lock.ordinal()), false);
            Plan plan = new Plan();
            plan.then(30, () -> {
                turret.find();
                has.accept(Lock.NONE);
                // Too early, as the tether is not on what the seeker holds yet.
                base.link(player, turret.tether, Direction.EAST);
                has.accept(Lock.NONE);
                TetherTests.Inside.click(player, base.pos);
            });
            // On a busy computer it takes the tether a while to find out where it is now.
            plan.then(80, () -> {
                turret.tether = base.moved(turret.tether);
                has.accept(Lock.BOTH);
                press.accept(Lock.NONE);
                has.accept(Lock.NONE);
            });
            plan.then(30, () -> {
                has.accept(Lock.NONE);
                sea.level.destroyBlock(base.pos.east(), false);
                base.link(player, turret.tether, Direction.NORTH);
                has.accept(Lock.BOTH);
                press.accept(Lock.TETHER);
            });
            plan.then(30, () -> {
                has.accept(Lock.TETHER);
                // Only two of its sides have a panel.
                for (Direction side : Direction.values()) {
                    ValueBoxTransform.Sided slot = (ValueBoxTransform.Sided) base.seeker().getBehaviour(ScrollValueBehaviour.TYPE).getSlotPositioning();
                    slot.fromSide(side);
                    boolean there = side.getAxis() == base.state().getValue(BlazeTether.PANELS);
                    Vec3 hit = new Vec3(0.5, 3 / 16.0, 0.5).add(Vec3.atLowerCornerOf(side.getNormal()).scale(0.5));
                    helper.assertTrue(there == slot.testHit(sea.level, base.pos, base.state(), hit), "is there a panel in the " + side + "?");
                }
            });
            sea.run(300, plan::run);
        }

        static void nearest(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 34, 26);
            ServerPlayer player = sea.player(-10, YARD, 10);
            Base base = base(sea, player, CreateTests.Inside.at(sea, 0, 0), 64);
            TetherTests.Inside.Turret turret = upright(sea, player, base.pos, null);
            Mob[] mob = {TetherTests.Inside.strong(PrismTests.Inside.target(sea, 12.5, 6.5, 400))};
            java.util.function.BiConsumer<String, Direction> faces = (what, side) -> {
                double off = level(face(sea, turret.tether, side), to(turret, mob[0]));
                DevTest.LOG.info("SEEKER nearest, {}: {}, its tether is {}, {} of it is {} off, lost {}", what, base.mood(), turret.mood(), side, Math.toDegrees(Math.acos(Math.min(off, 1))), PrismTests.Inside.lost(mob[0]));
                base.is("aimed");
                turret.is("aimed");
                helper.assertTrue(off > 0.998 && PrismTests.Inside.lost(mob[0]) > 5, what + ": the " + side + " of the tether is not in front of it");
            };
            Runnable home = () -> {
                helper.assertTrue(base.mood().startsWith("searching") && level(face(sea, turret.tether, Direction.NORTH), new Vec3(0, 0, -1)) > 0.9999, "is not back at home: " + base.mood() + " " + face(sea, turret.tether, Direction.NORTH));
            };
            Plan plan = new Plan();
            plan.then(30, () -> {
                turret.find();
                turret.lever(Direction.SOUTH, true);
                base.link(player, turret.tether, Direction.EAST);
                TetherTests.Inside.click(player, base.pos);
            });
            plan.then(PrismTests.Inside.UP + 80, () -> {
                turret.tether = base.moved(turret.tether);
                faces.accept("a bit south", Direction.SOUTH);
                mob[0].discard();
                mob[0] = TetherTests.Inside.strong(PrismTests.Inside.target(sea, 12.5, -5.5, 400));
            });
            // It would be the other one from where it has started.
            plan.then(60, () -> {
                faces.accept("a bit north from there", Direction.SOUTH);
                mob[0].discard();
            });
            // It waits for three seconds, and then it needs some time for the way.
            plan.then(50, () -> helper.assertTrue(level(face(sea, turret.tether, Direction.NORTH), new Vec3(0, 0, -1)) < 0.9, "does not wait"));
            plan.then(90, () -> {
                home.run();
                mob[0] = TetherTests.Inside.strong(PrismTests.Inside.target(sea, 12.5, -5.5, 400));
            });
            plan.then(80, () -> {
                faces.accept("a bit north from home", Direction.NORTH);
                mob[0].discard();
                turret.sea.level.destroyBlock(turret.tether.south(), false);
                turret.lever(Direction.EAST, true);
            });
            plan.then(130, () -> {
                home.run();
                mob[0] = TetherTests.Inside.strong(PrismTests.Inside.target(sea, 12.5, 4.5, 400));
            });
            plan.then(80, () -> {
                faces.accept("sides next to each other", Direction.EAST);
                turret.lever(Direction.SOUTH, true);
                turret.lever(Direction.WEST, true);
            });
            plan.then(60, () -> {
                base.is("spoilt");
                helper.assertTrue(level(face(sea, turret.tether, Direction.NORTH), new Vec3(0, 0, -1)) > 0.9999, "still turns to something");
            });
            sea.run(900, plan::run);
        }

        static void strength(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 35, 26);
            ServerPlayer player = sea.player(-10, YARD, 10);
            TetherTests.Inside.Turret turret = TetherTests.Inside.turret(sea, player, CreateTests.Inside.at(sea, 0, 0), null, 128);
            BlockPos at = turret.tether.east();
            sea.level.setBlockAndUpdate(at, AllBlocks.ANALOG_LEVER.getDefaultState().setValue(LeverBlock.FACE, AttachFace.WALL).setValue(LeverBlock.FACING, Direction.EAST));
            java.util.function.IntConsumer turn = strength -> {
                AnalogLeverBlockEntity lever = (AnalogLeverBlockEntity) sea.level.getBlockEntity(at);
                while (lever.getState() != strength) lever.changeState(lever.getState() > strength);
            };
            // Twenty degrees to the side.
            Mob husk = TetherTests.Inside.strong(PrismTests.Inside.target(sea, 0.5 + 12 * Math.cos(Math.toRadians(20)), 0.5 + 12 * Math.sin(Math.toRadians(20)), 400));
            Plan plan = new Plan();
            plan.then(30, () -> {
                turret.find();
                turret.is("rigid");
                turn.accept(6);
            });
            plan.then(PrismTests.Inside.UP + 30, () -> {
                turret.is("searching");
                helper.assertTrue(PrismTests.Inside.lost(husk) == 0, "is too wide");
                turn.accept(8);
            });
            plan.then(60, () -> {
                turret.is("aimed");
                helper.assertTrue(PrismTests.Inside.lost(husk) > 5, "is too narrow");
                turn.accept(5);
            });
            plan.then(20, () -> {
                turret.is("searching");
                turn.accept(0);
            });
            plan.then(60, () -> turret.is("rigid"));
            sea.run(350, plan::run);
        }

        static void recipe(GameTestHelper helper) {
            var recipes = helper.getLevel().getRecipeManager();
            for (boolean full : new boolean[]{false, true}) {
                ItemStack tether = new ItemStack(TetherParts.BLAZE_TETHER_ITEM.get());
                if (full) tether.set(Content.SOUL.get(), io.github.ashrielv.thebrine.pet.Soul.of(Content.FLICKER.get().create(helper.getLevel())));
                for (int size = 1; size < 4; size++) {
                    List<ItemStack> grid = new java.util.ArrayList<>(java.util.Collections.nCopies(size * size, ItemStack.EMPTY));
                    grid.set(size * size - 1, tether);
                    CraftingInput input = CraftingInput.of(size, size, grid);
                    ItemStack made = recipes.getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).map(recipe -> recipe.value().assemble(input, helper.getLevel().registryAccess())).orElse(ItemStack.EMPTY);
                    helper.assertTrue(full ? made.isEmpty() : made.is(TetherParts.BLAZE_SEEKER_ITEM.get()) && made.getCount() == 1, (full ? "a full one" : "an empty one") + " makes " + made);
                }
            }
            helper.succeed();
        }

        static void out(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 21, 12);
            ServerPlayer player = sea.player(-3.5, YARD, 3.5);
            player.setYRot(-90);
            Plan plan = new Plan();
            for (boolean seeker : new boolean[]{false, true}) for (boolean ground : new boolean[]{false, true}) plan.then(3, () -> {
                String what = (seeker ? "a seeker" : "a tether") + (ground ? " on the ground" : " in the air");
                ItemStack full = seeker ? flickering(sea, player) : TetherTests.Inside.flickering(sea, player);
                helper.assertTrue(sea.level.getEntitiesOfClass(Flicker.class, player.getBoundingBox().inflate(12)).isEmpty(), "there still is one");
                player.setItemInHand(InteractionHand.MAIN_HAND, full);
                player.setShiftKeyDown(true);
                if (ground) PylonTests.useOn(player, full, CreateTests.Inside.at(sea, 3, 3).below(), Direction.UP);
                else player.gameMode.useItem(player, sea.level, full, InteractionHand.MAIN_HAND);
                player.setShiftKeyDown(false);
                List<Flicker> free = sea.level.getEntitiesOfClass(Flicker.class, player.getBoundingBox().inflate(12));
                ItemStack left = player.getMainHandItem();
                helper.assertTrue(free.size() == 1 && !left.has(Content.SOUL.get()) && left.is(seeker ? TetherParts.BLAZE_SEEKER_ITEM.get() : TetherParts.BLAZE_TETHER_ITEM.get()), what + " leaves " + left + " and " + free);
                helper.assertTrue(sea.level.noCollision(free.getFirst()), what + " puts it into a wall: " + free);
                free.getFirst().discard();
            });
            sea.run(40, plan::run);
        }

        static void links(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 22, 16);
            ServerPlayer player = sea.player(-6, YARD, 6);
            Base base = base(sea, player, CreateTests.Inside.at(sea, 0, 0), 64);
            TetherTests.Inside.Turret turret = upright(sea, player, base.pos, null);
            java.util.function.Function<Direction, String> why = side -> new String[]{"none", "lost", "place", "taken", "side"}[base.link(side).getUpdateTag(sea.level.registryAccess()).getInt("Why")];
            Plan plan = new Plan();
            plan.then(30, () -> {
                turret.find();
                // One that knows nothing learns to know the seeker, and one that knows the tether goes onto that.
                PylonTests.useOn(player, new ItemStack(TetherParts.TETHER_LINK_ITEM.get()), base.pos, Direction.NORTH);
                helper.assertTrue(base.id().equals(player.getMainHandItem().get(TetherParts.TUNED.get())) && sea.level.getBlockState(base.pos.north()).isAir(), "is not tuned to the seeker: " + player.getMainHandItem());
                PylonTests.useOn(player, player.getMainHandItem(), turret.tether, Direction.SOUTH);
                UUID tether = player.getMainHandItem().get(TetherParts.TUNED.get());
                helper.assertTrue(!base.id().equals(tether), "still knows the seeker");
                player.setShiftKeyDown(true);
                PylonTests.useOn(player, player.getMainHandItem(), base.pos, Direction.NORTH);
                helper.assertTrue(base.id().equals(player.getMainHandItem().get(TetherParts.TUNED.get())), "does not change its mind");
                PylonTests.useOn(player, new ItemStack(TetherParts.TETHER_LINK_ITEM.get()), base.pos, Direction.NORTH);
                player.setShiftKeyDown(false);
                helper.assertTrue(why.apply(Direction.NORTH).equals("lost"), "an empty one says " + why.apply(Direction.NORTH));
                base.link(player, turret.tether, Direction.EAST);
                // The tether is not on anything that the seeker holds yet.
                helper.assertTrue(why.apply(Direction.EAST).equals("place"), "too early it says " + why.apply(Direction.EAST));
                TetherTests.Inside.click(player, base.pos);
            });
            plan.then(30, () -> {
                turret.tether = base.moved(turret.tether);
                helper.assertTrue(turret.tether().soul() != null && turret.ship() != null, "there is something wrong with the tether: " + turret.mood());
                helper.assertTrue(why.apply(Direction.EAST).equals("none") && sea.level.getBlockState(base.pos.east()).getValue(TetherLink.LINKED), "now it says " + why.apply(Direction.EAST));
                helper.assertTrue(base.state().getValue(BlazeTether.ACTIVE), "is not active: " + base.mood());
                base.is("searching");
                base.link(player, turret.tether, Direction.SOUTH);
                helper.assertTrue(why.apply(Direction.SOUTH).equals("taken"), "the second one says " + why.apply(Direction.SOUTH));
                sea.level.destroyBlock(base.pos.east(), false);
            });
            // The other one takes over.
            plan.then(15, () -> {
                helper.assertTrue(why.apply(Direction.SOUTH).equals("none"), "now the second one says " + why.apply(Direction.SOUTH));
                sea.level.destroyBlock(base.pos.south(), false);
            });
            plan.then(15, () -> {
                base.is("rigid");
                helper.assertTrue(!base.state().getValue(BlazeTether.ACTIVE), "is still active");
                // Only a signal is not enough.
                base.lever(Direction.EAST);
            });
            plan.then(15, () -> {
                base.is("rigid");
                helper.assertTrue(!base.state().getValue(BlazeTether.ACTIVE), "is active without a link");
            });
            sea.run(200, plan::run);
        }

        static void turns(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 23, 26);
            ServerPlayer player = sea.player(-10, YARD, 10);
            Base base = base(sea, player, CreateTests.Inside.at(sea, 0, 0), 64);
            TetherTests.Inside.Turret turret = upright(sea, player, base.pos, null);
            Mob husk = TetherTests.Inside.strong(PrismTests.Inside.target(sea, 14.5, 6.5, 400));
            Mob[] other = new Mob[1];
            Plan plan = new Plan();
            plan.then(30, () -> {
                turret.find();
                base.link(player, turret.tether, Direction.EAST);
                TetherTests.Inside.click(player, base.pos);
            });
            plan.then(PrismTests.Inside.UP + 80, () -> {
                turret.tether = base.moved(turret.tether);
                Vec3 way = to(turret, husk), face = face(sea, turret.tether, Direction.NORTH);
                DevTest.LOG.info("SEEKER turns: {}, its tether is {}, the side looks at {}, the nozzle at {}, wanted {}, lost {}, {} SU", base.mood(), turret.mood(), face, turret.aim(), way.normalize(), PrismTests.Inside.lost(husk), base.seeker().calculateStressApplied());
                base.is("aimed");
                turret.is("aimed");
                helper.assertTrue(level(face, way) > 0.998, "the side points at " + face + ", and not at " + way);
                helper.assertTrue(turret.aim().normalize().dot(way.normalize()) > 0.99 && PrismTests.Inside.lost(husk) > 5, "does not hit it: " + PrismTests.Inside.lost(husk));
                // It carries the turret as well.
                helper.assertTrue(base.seeker().calculateStressApplied() > turret.tether().calculateStressApplied(), "is lighter than its tether");
                other[0] = TetherTests.Inside.strong(PrismTests.Inside.target(sea, 3.5, -12.5, 400));
                husk.discard();
            });
            plan.then(150, () -> {
                DevTest.LOG.info("SEEKER turns: {} with somebody in the north", base.mood());
                base.is("searching");
                helper.assertTrue(level(face(sea, turret.tether, Direction.NORTH), new Vec3(0, 0, -1)) > 0.999, "does not go back: " + face(sea, turret.tether, Direction.NORTH));
                // At first the tether has that in front of it by itself.
                base.lever(Direction.NORTH);
            });
            plan.then(60, () -> {
                Vec3 way = to(turret, other[0]);
                base.is("aimed");
                helper.assertTrue(level(face(sea, turret.tether, Direction.NORTH), way) > 0.998 && PrismTests.Inside.lost(other[0]) > 5, "does not look for those in the north");
                sea.level.destroyBlock(base.pos.east(), false);
            });
            plan.then(60, () -> {
                base.is("rigid");
                helper.assertTrue(!base.state().getValue(BlazeTether.ACTIVE) && level(face(sea, turret.tether, Direction.NORTH), new Vec3(0, 0, -1)) > 0.9999, "is not back at home");
            });
            sea.run(700, plan::run);
        }

        static Mob floating(Sea sea, Vec3 at) {
            Mob husk = TetherTests.Inside.strong(PrismTests.Inside.target(sea, 6, 6, 400));
            husk.setNoGravity(true);
            husk.moveTo(at.x, at.y - husk.getBbHeight() / 2, at.z);
            return husk;
        }

        static void height(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 24, 26);
            ServerPlayer player = sea.player(-10, YARD, 10);
            Base base = base(sea, player, CreateTests.Inside.at(sea, 0, 0), 64);
            TetherTests.Inside.Turret turret = sideways(sea, player, base.pos, Direction.UP, Direction.NORTH);
            Vec3 middle = Vec3.atCenterOf(base.pos.above(2));
            Mob[] mob = new Mob[1];
            Plan plan = new Plan();
            plan.then(30, () -> {
                turret.find();
                base.link(player, turret.tether, Direction.EAST);
                TetherTests.Inside.click(player, base.pos);
                mob[0] = floating(sea, middle.add(11, 9, 6));
            });
            plan.then(PrismTests.Inside.UP + 80, () -> {
                turret.tether = base.moved(turret.tether);
                Vec3 way = to(turret, mob[0]).normalize(), axis = face(sea, turret.tether, Direction.EAST);
                DevTest.LOG.info("SEEKER height: {}, its tether is {}, the nozzle points at {}, wanted {}, the axis is {}, lost {}", base.mood(), turret.mood(), turret.aim(), way, axis, PrismTests.Inside.lost(mob[0]));
                base.is("aimed");
                turret.is("aimed");
                helper.assertTrue(turret.aim().normalize().dot(way) > 0.99 && PrismTests.Inside.lost(mob[0]) > 5, "does not hit it");
                helper.assertTrue(Math.abs(axis.y) < 0.01 && Math.abs(axis.dot(way)) < 0.06, "the tether has to tip over for that: " + axis.dot(way));
                mob[0].discard();
                // Too high for the tether, although it is in the arc of the seeker. A bit further away there is another one.
                mob[0] = floating(sea, middle.add(1, 11, 5));
            });
            plan.then(60, () -> {
                DevTest.LOG.info("SEEKER height: {} with one that is too high", base.mood());
                helper.assertTrue(base.mood().startsWith("searching") && !turret.fires(), "turns for somebody out of reach: " + base.mood());
            });
            sea.run(400, plan::run);
        }

        static void upward(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 25, 26);
            ServerPlayer player = sea.player(-10, YARD, 10);
            Base base = base(sea, player, CreateTests.Inside.at(sea, 0, 0), 64);
            TetherTests.Inside.Turret turret = sideways(sea, player, base.pos, Direction.SOUTH, Direction.UP);
            Vec3 middle = Vec3.atCenterOf(base.pos.above(2));
            Mob[] mob = new Mob[1];
            Plan plan = new Plan();
            plan.then(30, () -> {
                turret.find();
                base.link(player, turret.tether, Direction.EAST);
                TetherTests.Inside.click(player, base.pos);
                mob[0] = floating(sea, middle.add(6, 13, 4));
            });
            plan.then(PrismTests.Inside.UP + 80, () -> {
                turret.tether = base.moved(turret.tether);
                Vec3 way = to(turret, mob[0]).normalize(), axis = face(sea, turret.tether, Direction.EAST);
                DevTest.LOG.info("SEEKER upward: {}, its tether is {}, the nozzle points at {}, wanted {}, the axis is {}, lost {}", base.mood(), turret.mood(), turret.aim(), way, axis, PrismTests.Inside.lost(mob[0]));
                base.is("aimed");
                turret.is("aimed");
                helper.assertTrue(turret.aim().normalize().dot(way) > 0.99 && PrismTests.Inside.lost(mob[0]) > 5, "does not hit it");
                helper.assertTrue(Math.abs(axis.dot(way)) < 0.06, "the tether has to tip over for that: " + axis.dot(way));
            });
            sea.run(300, plan::run);
        }

        static void stacked(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 26, 26);
            ServerPlayer player = sea.player(-10, YARD, 10);
            Base low = base(sea, player, CreateTests.Inside.at(sea, 0, 0), 64);
            sea.level.setBlockAndUpdate(low.pos.above(), Blocks.IRON_BLOCK.defaultBlockState());
            Base high = base(sea, player, low.pos.above(2), 64);
            glue(sea, low.pos.above().west(), high.pos);
            TetherTests.Inside.Turret turret = upright(sea, player, high.pos, null);
            Mob husk = TetherTests.Inside.strong(PrismTests.Inside.target(sea, 14.5, 7.5, 400));
            Plan plan = new Plan();
            plan.then(30, () -> {
                turret.find();
                high.link(player, turret.tether, Direction.NORTH);
                TetherTests.Inside.click(player, high.pos);
            });
            plan.then(30, () -> {
                turret.tether = high.moved(turret.tether);
                helper.assertTrue(high.state().getValue(BlazeTether.ACTIVE), "the upper one is " + high.mood());
                low.link(player, high.pos, Direction.EAST);
                TetherTests.Inside.click(player, low.pos);
            });
            plan.then(PrismTests.Inside.UP + 60, () -> {
                high.pos = low.moved(high.pos);
                Vec3 way = to(turret, husk), lower = face(sea, high.pos, Direction.NORTH), upper = face(sea, turret.tether, Direction.NORTH);
                DevTest.LOG.info("SEEKER stacked: {}, {}, {}, the lower side looks at {}, the upper one at {}, the nozzle at {}, wanted {}, lost {}", low.mood(), high.mood(), turret.mood(), lower, upper, turret.aim(), way.normalize(), PrismTests.Inside.lost(husk));
                low.is("aimed");
                high.is("aimed");
                turret.is("aimed");
                helper.assertTrue(level(lower, way) > 0.998 && level(upper, way) > 0.998, "they do not line up");
                helper.assertTrue(turret.aim().normalize().dot(way.normalize()) > 0.99 && PrismTests.Inside.lost(husk) > 5, "does not hit it");
                // It still turns around its own axis, and that is all it needs.
                high.seeker().choose(Lock.SEEKER);
                husk.moveTo(sea.origin.add(13.5, YARD, -4.5));
                husk.setHealth(400);
            });
            for (boolean own : new boolean[]{true, false}) plan.then(100, () -> {
                Vec3 way = to(turret, husk), upper = face(sea, turret.tether, Direction.NORTH);
                DevTest.LOG.info("SEEKER stacked, locked by {}: {}, {}, {}, the upper side looks at {}, wanted {}, lost {}", own ? "itself" : "the lower one", low.mood(), high.mood(), turret.mood(), upper, way.normalize(), PrismTests.Inside.lost(husk));
                low.is("aimed");
                high.is("aimed");
                turret.is("aimed");
                helper.assertTrue(level(upper, way) > 0.998 && PrismTests.Inside.lost(husk) > 5, "does not line it up any more");
                if (!own) return;
                high.seeker().choose(Lock.NONE);
                low.seeker().choose(Lock.TETHER);
                husk.moveTo(sea.origin.add(13.5, YARD, 5.5));
                husk.setHealth(400);
            });
            sea.run(700, plan::run);
        }

        static ItemStack list(boolean deny, ItemStack... all) {
            ItemStack list = AllItems.FILTER.asStack();
            list.set(AllDataComponents.FILTER_ITEMS, ItemContainerContents.fromItems(List.of(all)));
            if (deny) list.set(AllDataComponents.FILTER_ITEMS_BLACKLIST, true);
            return list;
        }

        private static void next(Plan plan, int later, TetherTests.Inside.Turret turret, String what, List<Mob> all, Mob... hit) {
            plan.then(30, () -> all.forEach(one -> one.setHealth(400)));
            plan.then(later, () -> {
                DevTest.LOG.info("SEEKER lists, {}: {}, lost {}", what, turret.mood(), all.stream().map(one -> one.getType().toShortString() + " " + PrismTests.Inside.lost(one)).toList());
                for (Mob one : all) turret.sea.helper.assertTrue(PrismTests.Inside.lost(one) > 0 == List.of(hit).contains(one), what + ": " + one.getType().toShortString() + " lost " + PrismTests.Inside.lost(one));
            });
        }

        static void lists(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 27, 26);
            ServerPlayer player = sea.player(-14, YARD, 6);
            TetherTests.Inside.Turret turret = TetherTests.Inside.turret(sea, player, CreateTests.Inside.at(sea, 0, 0), Metal.PLATINUM, 128);
            turret.lever(Direction.EAST, true);
            // The nearest one is what no list is about.
            Mob spider = TetherTests.Inside.strong(sea.add(EntityType.CAVE_SPIDER, 9.5, YARD, 0.5)), husk = TetherTests.Inside.strong(PrismTests.Inside.target(sea, 12.5, 9.5, 400));
            Mob pig = TetherTests.Inside.strong(sea.add(EntityType.PIG, 12.5, YARD, 4.5)), cow = TetherTests.Inside.strong(sea.add(EntityType.COW, 13.5, YARD, -6.5));
            List<Mob> all = List.of(spider, husk, pig, cow);
            BlockPos ore = CreateTests.Inside.at(sea, 12, 0).above(8);
            sea.level.setBlockAndUpdate(ore, Blocks.GOLD_BLOCK.defaultBlockState());
            ItemStack many = list(false, new ItemStack(Items.PIG_SPAWN_EGG), new ItemStack(Items.HUSK_SPAWN_EGG), new ItemStack(Items.GOLD_BLOCK), new ItemStack(Items.WATER_BUCKET));
            Plan plan = new Plan();
            plan.then(30, turret::find);
            plan.then(PrismTests.Inside.UP, () -> turret.filter(many));
            next(plan, 60, turret, "hostile, and a list with a pig, a husk and gold", all, husk);
            plan.then(0, () -> turret.link().choose(AttackMode.ALL));
            next(plan, 60, turret, "all of the list", all, pig);
            plan.then(0, () -> pig.moveTo(sea.origin.add(-15, YARD, 15)));
            next(plan, 60, turret, "all of the list without the pig", all, husk);
            plan.then(0, () -> turret.filter(list(true, new ItemStack(Items.CAVE_SPIDER_SPAWN_EGG), new ItemStack(Items.HUSK_SPAWN_EGG))));
            next(plan, 60, turret, "all but a spider and a husk", all, cow);
            plan.then(0, () -> {
                turret.link().choose(AttackMode.HOSTILE);
                turret.filter(list(false, new ItemStack(Items.COW_SPAWN_EGG)));
            });
            // Nothing in it matters, so it is as if it was not there.
            next(plan, 60, turret, "hostile, and a list with a cow", all, spider);
            if (ModList.get().isLoaded("fieldguide")) {
                plan.then(0, () -> turret.filter(list(false, TetherTests.Inside.page("minecraft:husk"), TetherTests.Inside.page("minecraft:cow"))));
                next(plan, 60, turret, "a list of pages", all, husk);
            }
            plan.then(0, () -> {
                turret.filter(many);
                turret.link().choose(AttackMode.BLOCKS);
            });
            next(plan, 200, turret, "the blocks of the list", all);
            plan.then(0, () -> helper.assertTrue(sea.level.getBlockState(ore).isAir(), "the gold is still there"));
            sea.run(1400, plan::run);
        }

        static void fluids(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 28, 12);
            ServerPlayer player = sea.player(-6, YARD, 6);
            BlockPos at = CreateTests.Inside.at(sea, 0, 0), tether = at.above();
            Base base = new Base(sea, at);
            PylonTests.useOn(player, flickering(sea, player), at.below(), Direction.UP);
            PylonTests.useOn(player, TetherTests.Inside.flickering(sea, player), at, Direction.UP);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            sea.level.setBlockAndUpdate(tether.above(), AllBlocks.FLUID_TANK.getDefaultState());
            Runnable pour = () -> {
                IFluidHandler pipe = sea.level.getCapability(Capabilities.FluidHandler.BLOCK, at, Direction.DOWN);
                int in = pipe.fill(new FluidStack(Fluids.LAVA, 300), IFluidHandler.FluidAction.EXECUTE);
                FluidStack out = pipe.drain(100, IFluidHandler.FluidAction.EXECUTE);
                helper.assertTrue(in == 300 && out.is(Fluids.LAVA) && out.getAmount() == 100, in + " in, " + out + " out");
                helper.assertTrue(base.seeker().getUpdateTag(sea.level.registryAccess()).contains("Flow"), "nobody can see it flow");
            };
            Plan plan = new Plan();
            plan.then(2, () -> {
                pour.run();
                TetherTests.Inside.click(player, tether);
            });
            plan.then(30, () -> {
                helper.assertTrue(sea.level.getBlockState(tether.above()).isAir(), "the tether has not taken it");
                pour.run();
                TetherTests.Inside.click(player, at);
            });
            plan.then(30, () -> {
                BlockPos now = base.moved(tether);
                helper.assertTrue(sea.level.getBlockState(tether).isAir() && sea.level.getBlockEntity(now) instanceof TetherEntity, "the seeker has not taken it");
                pour.run();
                FluidStack all = sea.level.getCapability(Capabilities.FluidHandler.BLOCK, at, Direction.DOWN).getFluidInTank(0);
                helper.assertTrue(all.getAmount() == 600, "there should be 600 in it: " + all);
            });
            sea.run(120, plan::run);
        }

        static void steered(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 29, 26);
            ServerPlayer player = sea.player(-3.5, YARD, 3.5);
            Base base = base(sea, player, CreateTests.Inside.at(sea, 0, 0), 64);
            TetherTests.Inside.Turret turret = upright(sea, player, base.pos, null);
            turret.tether().choose(ControlMode.MANUAL, FireMode.AUTO);
            Mob husk = TetherTests.Inside.strong(PrismTests.Inside.target(sea, 14.5, 5.5, 400));
            boolean[] looks = new boolean[1];
            Plan plan = new Plan();
            plan.then(30, () -> {
                turret.find();
                base.link(player, turret.tether, Direction.EAST);
                TetherTests.Inside.click(player, base.pos);
            });
            plan.then(PrismTests.Inside.UP + 30, () -> {
                turret.tether = base.moved(turret.tether);
                turret.is("free");
                TetherTests.Inside.click(player, turret.tether);
                looks[0] = true;
            });
            plan.then(60, () -> {
                Vec3 way = to(turret, husk).normalize();
                DevTest.LOG.info("SEEKER steered: {}, its tether is {}, the side looks at {}, the nozzle at {}, wanted {}", base.mood(), turret.mood(), face(sea, turret.tether, Direction.NORTH), turret.aim(), way);
                turret.is("steered");
                base.is("steered");
                helper.assertTrue(level(face(sea, turret.tether, Direction.NORTH), way) > 0.995 && turret.aim().normalize().dot(way) > 0.99 && !turret.fires(), "does not follow");
                new Trigger(turret.tether, true).handle(player);
            });
            plan.then(40, () -> {
                helper.assertTrue(PrismTests.Inside.lost(husk) > 5, "does not fire");
                new Trigger(turret.tether, false).handle(player);
                base.seeker().choose(Lock.TETHER);
                husk.moveTo(sea.origin.add(14.5, YARD, -5.5));
            });
            plan.then(80, () -> {
                Vec3 way = to(turret, husk).normalize(), side = face(sea, turret.tether, Direction.NORTH);
                DevTest.LOG.info("SEEKER steered and locked: {}, its tether is {}, the side looks at {}, the nozzle at {}, wanted {}", base.mood(), turret.mood(), side, turret.aim(), way);
                turret.is("steered");
                base.is("steered");
                helper.assertTrue(turret.aim().normalize().dot(way) > 0.999 && Math.abs(tip(turret)) < 0.6, "does not follow while it is locked: " + tip(turret));
            });
            sea.run(500, tick -> {
                if (looks[0]) player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, husk.getBoundingBox().getCenter());
                return plan.run(tick);
            });
        }

        /** The floor of one ship that hangs in the air, with both of them on it. */
        /** Makes this tether go for that block, no matter whose it is. */
        private static void blame(Sea sea, BlockPos tether, BlockPos block) {
            BlockState state = sea.level.getBlockState(block);
            sea.helper.assertTrue(state.is(Blocks.IRON_BLOCK), "there is only " + state);
            try {
                Class<?> place = Class.forName("io.github.ashrielv.thebrine.compat.tether.Prey$Place");
                var make = place.getDeclaredConstructors()[0];
                make.setAccessible(true);
                java.lang.reflect.Field hunt = null;
                for (Class<?> type = sea.level.getBlockEntity(tether).getClass(); hunt == null; type = type.getSuperclass()) for (var field : type.getDeclaredFields()) if (field.getName().equals("hunt")) hunt = field;
                hunt.setAccessible(true);
                Object of = hunt.get(sea.level.getBlockEntity(tether));
                var prey = of.getClass().getDeclaredField("prey");
                prey.setAccessible(true);
                prey.set(of, make.newInstance(new io.github.ashrielv.thebrine.compat.Pull.Spot(block, Vec3.atCenterOf(block)), state, false));
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        static void shares(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 54, 40);
            ServerPlayer player = sea.player(-20, YARD, 20);
            BlockPos deck = CreateTests.Inside.at(sea, 0, 0).above(6);
            BlockPos first = deck.offset(-10, 0, -4), last = deck.offset(10, 0, 4);
            PrismPowerTests.Inside.wall(sea, first, last, Blocks.IRON_BLOCK);
            Base[] bases = new Base[2];
            TetherTests.Inside.Turret[] turrets = new TetherTests.Inside.Turret[2];
            for (int i = 0; i < 2; i++) {
                bases[i] = base(sea, player, deck.offset(i * 12 - 6, 1, 0), 64);
                turrets[i] = upright(sea, player, bases[i].pos, null);
            }
            ServerSubLevel[] raft = new ServerSubLevel[1];
            Plan plan = new Plan();
            plan.then(30, () -> {
                for (int i = 0; i < 2; i++) {
                    turrets[i].find();
                    bases[i].link(player, turrets[i].tether, Direction.NORTH);
                    TetherTests.Inside.click(player, bases[i].pos);
                }
            });
            plan.then(30, () -> {
                for (int i = 0; i < 2; i++) turrets[i].tether = bases[i].moved(turrets[i].tether);
                BlockPos center = CreateTests.Inside.assemble(sea, first, last.above());
                java.util.List<BlockPos> there = new java.util.ArrayList<>();
                for (BlockPos pos : BlockPos.betweenClosed(center.offset(-24, -10, -24), center.offset(24, 10, 24))) if (sea.level.getBlockEntity(pos) instanceof SeekerEntity) there.add(pos.immutable());
                helper.assertTrue(there.size() == 2, "there are " + there.size() + " seekers on the ship");
                for (int i = 0; i < 2; i++) bases[i].pos = there.get(i);
                raft[0] = PrismTests.Inside.ship(sea, there.getFirst());
                TetherTests.Inside.called(PrismTests.Inside.target(sea, -1.5, -20.5, 400), "near");
                TetherTests.Inside.called(sea.add(EntityType.PILLAGER, 2.5, YARD, -24.5), "far");
            });
            plan.then(PrismTests.Inside.UP + 160, () -> {
                DevTest.LOG.info("SEEKER shares: seekers {} and {}, tethers {} and {}", bases[0].mood(), bases[1].mood(), turrets[0].mood(), turrets[1].mood());
                for (TetherTests.Inside.Turret one : turrets) one.is("aimed");
                helper.assertTrue(bases[0].mood().contains("near") != bases[1].mood().contains("near"), "both seekers go for the same");
                helper.assertTrue(turrets[0].mood().contains("near") != turrets[1].mood().contains("near"), "both tethers go for the same");
            });
            sea.run(700, tick -> {
                if (raft[0] != null && !raft[0].isRemoved()) TetherTests.Inside.still(raft[0], 0);
                return plan.run(tick);
            });
        }

        static void aboard(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 30, 40);
            ServerPlayer player = sea.player(-20, YARD, 20);
            BlockPos deck = CreateTests.Inside.at(sea, 0, 0).above(8), at = deck.above();
            PrismPowerTests.Inside.wall(sea, deck.offset(-4, 0, -4), deck.offset(4, 0, 4), Blocks.IRON_BLOCK);
            Base base = base(sea, player, at, 64);
            TetherTests.Inside.Turret turret = upright(sea, player, base.pos, null);
            ServerSubLevel[] ships = new ServerSubLevel[2];
            BlockPos rock = deck.offset(18, 3, 6);
            Plan plan = new Plan();
            plan.then(30, () -> {
                turret.find();
                base.link(player, turret.tether, Direction.EAST);
                turret.link().choose(AttackMode.SHIPS);
                TetherTests.Inside.click(player, base.pos);
            });
            plan.then(30, () -> {
                turret.tether = base.moved(turret.tether);
                base.link(Direction.EAST).choose(AttackMode.SHIPS);
                // Now the ship itself, with the seeker on it.
                BlockPos center = CreateTests.Inside.assemble(sea, deck.offset(-4, 0, -4), deck.offset(4, 1, 4));
                BlockPos now = null;
                for (BlockPos pos : BlockPos.betweenClosed(center.offset(-10, -10, -10), center.offset(10, 10, 10))) if (sea.level.getBlockEntity(pos) instanceof SeekerEntity) now = pos.immutable();
                helper.assertTrue(now != null, "there is no seeker on the ship");
                base.pos = now;
                ships[0] = PrismTests.Inside.ship(sea, now);
            });
            plan.then(PrismTests.Inside.UP + 40, () -> {
                DevTest.LOG.info("SEEKER aboard: alone it is {}, and its tether {}", base.mood(), turret.mood());
                base.is("searching");
                turret.is("searching");
                // At the moment when all of this became a ship, it may have taken that for somebody else's.
                blame(sea, turret.tether, base.pos.offset(4, -1, 0));
            });
            plan.then(3, () -> {
                turret.is("searching");
                PrismPowerTests.Inside.wall(sea, rock.offset(-1, -1, -1), rock.offset(1, 1, 1), Blocks.STONE);
                BlockPos center = CreateTests.Inside.assemble(sea, rock.offset(-1, -1, -1), rock.offset(1, 1, 1));
                ships[1] = PrismTests.Inside.ship(sea, center);
            });
            plan.then(80, () -> {
                Vec3 way = Vec3.atCenterOf(rock).subtract(turret.pivot()).normalize();
                DevTest.LOG.info("SEEKER aboard: {}, its tether is {}, the side looks at {}, the nozzle at {}, wanted about {}", base.mood(), turret.mood(), face(sea, turret.tether, Direction.NORTH), turret.aim(), way);
                base.is("aimed");
                turret.is("aimed");
                helper.assertTrue(level(face(sea, turret.tether, Direction.NORTH), way) > 0.97 && turret.aim().normalize().dot(way) > 0.97, "does not point at the other one");
            });
            sea.run(500, tick -> {
                for (ServerSubLevel ship : ships) if (ship != null && !ship.isRemoved()) TetherTests.Inside.still(ship, 0);
                return plan.run(tick);
            });
        }

        static void back(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 31, 26);
            ServerPlayer player = sea.player(-10, YARD, 10);
            Base base = base(sea, player, CreateTests.Inside.at(sea, 0, 0), 64);
            BlockPos before = base.pos.above(2);
            TetherTests.Inside.Turret turret = upright(sea, player, base.pos, null);
            Mob husk = TetherTests.Inside.strong(PrismTests.Inside.target(sea, 14.5, 3.5, 400));
            Plan plan = new Plan();
            plan.then(30, () -> {
                turret.find();
                base.link(player, turret.tether, Direction.EAST);
                TetherTests.Inside.click(player, base.pos);
            });
            plan.then(PrismTests.Inside.UP + 60, () -> {
                turret.tether = base.moved(turret.tether);
                base.is("aimed");
                TetherTests.Inside.crouch(player, base.pos);
            });
            plan.then(30, () -> {
                base.is("bare");
                turret.tether = before;
                helper.assertTrue(sea.level.getBlockEntity(before) instanceof TetherEntity && turret.tether().soul() != null && turret.ship() != null, "the tether is not back: " + sea.level.getBlockState(before));
                helper.assertTrue(turret.pivot().distanceTo(Vec3.atCenterOf(before.above())) < 0.1, "its turret is at " + turret.pivot());
                husk.moveTo(sea.origin.add(4.5, YARD, -13.5));
                husk.setHealth(400);
            });
            plan.then(60, () -> {
                turret.is("aimed");
                helper.assertTrue(PrismTests.Inside.lost(husk) > 5, "the tether does nothing any more");
                TetherTests.Inside.click(player, base.pos);
            });
            // Without a seeker, what it has held is free.
            plan.then(30, () -> {
                turret.tether = base.moved(before);
                ServerSubLevel ship = PrismTests.Inside.ship(sea, turret.tether);
                sea.level.destroyBlock(base.pos, false);
                helper.assertTrue(ship != null && !ship.isRemoved(), "is gone as well");
            });
            plan.then(20, () -> helper.assertTrue(sea.level.getBlockEntity(turret.tether) instanceof TetherEntity && turret.pivot().y < before.getY() + 1.4, "does not fall: " + turret.pivot()));
            sea.run(500, plan::run);
        }
    }
}
