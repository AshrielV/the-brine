package thebrinetest;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.contraptions.glue.SuperGlueEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.content.kinetics.simpleRelays.CogWheelBlock;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.compat.create.ArmPlacement;
import io.github.ashrielv.thebrine.compat.tether.AttackMode;
import io.github.ashrielv.thebrine.compat.tether.BlazeTether;
import io.github.ashrielv.thebrine.compat.tether.Chase;
import io.github.ashrielv.thebrine.compat.tether.ControlMode;
import io.github.ashrielv.thebrine.compat.tether.FieldOfFire;
import io.github.ashrielv.thebrine.compat.tether.FireMode;
import io.github.ashrielv.thebrine.compat.tether.Follow;
import io.github.ashrielv.thebrine.compat.tether.LinkEntity;
import io.github.ashrielv.thebrine.compat.tether.TetherEntity;
import io.github.ashrielv.thebrine.compat.tether.TetherLink;
import io.github.ashrielv.thebrine.compat.tether.TetherParts;
import io.github.ashrielv.thebrine.compat.tether.Trigger;
import io.github.ashrielv.thebrine.metal.Cupbearers;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Pipework;
import io.github.ashrielv.thebrine.metal.ZincBeam;
import io.github.ashrielv.thebrine.pet.Mount;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.prism.PrismEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

import static thebrinetest.Sea.YARD;

/** Blaze tethers and what is on top of them, with Create and Sable. */
@GameTestHolder("the_brine_tether")
@PrefixGameTestTemplate(false)
public final class TetherTests {
    private TetherTests() {
    }

    /** Cones, what is between them, and nothing between opposite ones. */
    /** What other mods can tell it. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void obeysOtherMods(GameTestHelper helper) {
        Inside.obeys(helper);
    }

    /** A blaze below the tether, and its prism on top of that. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void blazesPassThrough(GameTestHelper helper) {
        Inside.passes(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 100, batch = "small")
    public static void conesJoin(GameTestHelper helper) {
        Inside.cones(helper);
    }

    /** What they are made of, which depends on what else is there. */
    @GameTest(template = "pad", timeoutTicks = 100, batch = "small")
    public static void areCrafted(GameTestHelper helper) {
        Inside.recipes(helper);
    }

    /** What is next to a link hears of it as well, and so does what is behind a block next to it. */
    @GameTest(template = "pad", timeoutTicks = 100, batch = "small")
    public static void linkPowersOthers(GameTestHelper helper) {
        Inside.chain(helper);
    }

    /** Through pumps and pipes on both sides of it, also if they are not on the same sub-level. */
    @GameTest(template = "pad", timeoutTicks = 400, batch = "pipes")
    public static void feedsThroughPipes(GameTestHelper helper) {
        Inside.pipes(helper);
    }

    /** It turns to a monster in its cone, fires, leaves those outside of that alone, and goes back in the end. */
    @GameTest(template = "pad", timeoutTicks = 900, batch = "aims")
    public static void aimsAndFires(GameTestHelper helper) {
        Inside.aims(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 700)
    public static void hangsOnWalls(GameTestHelper helper) {
        Inside.sideways(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 400)
    public static void displaysReadIt(GameTestHelper helper) {
        Inside.displays(helper);
    }

    /** With nobody in there it only lets fluids through, and with a Flicker they go on to what it holds. */
    @GameTest(template = "pad", timeoutTicks = 500, batch = "small")
    public static void passesFluids(GameTestHelper helper) {
        Inside.fluids(helper);
    }

    static final class Honey {
        static void glued(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 15, 12);
            ServerPlayer player = sea.player(-6, YARD, 6);
            BlockPos tether = CreateTests.Inside.at(sea, 0, 0);
            PylonTests.place(player, Inside.flickering(sea, player), tether.below());
            for (int x = 0; x < 3; x++) for (int y = 1; y < 3; y++) sea.level.setBlockAndUpdate(tether.offset(x, y, 0), Blocks.OAK_PLANKS.defaultBlockState());
            // Not a part of that.
            sea.level.setBlockAndUpdate(tether.offset(3, 1, 0), Blocks.STONE.defaultBlockState());
            AABB box = new AABB(tether.above()).expandTowards(2, 1, 0);
            var honey = new dev.simulated_team.simulated.content.entities.honey_glue.HoneyGlueEntity(sea.level, box);
            sea.level.addFreshEntity(honey);
            honey.setBoundsAndSync(box);
            Plan plan = new Plan();
            plan.then(5, () -> Inside.click(player, tether));
            plan.then(5, () -> {
                for (int x = 0; x < 3; x++) for (int y = 1; y < 3; y++) helper.assertTrue(sea.level.getBlockState(tether.offset(x, y, 0)).isAir(), "leaves something behind at " + x + ", " + y);
                helper.assertTrue(sea.level.getBlockState(tether.offset(3, 1, 0)).is(Blocks.STONE), "takes too much");
                Inside.crouch(player, tether);
            });
            plan.then(5, () -> {
                for (int x = 0; x < 3; x++) for (int y = 1; y < 3; y++) helper.assertTrue(sea.level.getBlockState(tether.offset(x, y, 0)).is(Blocks.OAK_PLANKS), "does not put it back at " + x + ", " + y);
                helper.assertTrue(sea.level.getEntitiesOfClass(dev.simulated_team.simulated.content.entities.honey_glue.HoneyGlueEntity.class, box.inflate(0.5)).size() == 1, "the glue is not there");
            });
            sea.run(100, plan::run);
        }
    }

    /** Somebody looks, and it follows. */
    @GameTest(template = "pad", timeoutTicks = 700, batch = "aims")
    public static void followsEyes(GameTestHelper helper) {
        Inside.steered(helper);
    }

    /** It never turns into a wall. Where that is in the way there is no target. */
    @GameTest(template = "pad", timeoutTicks = 900, batch = "walls")
    public static void minesWalls(GameTestHelper helper) {
        Inside.walls(helper);
    }

    /** Eggs, pages, blocks and bosses. */
    @GameTest(template = "pad", timeoutTicks = 1500, batch = "walls")
    public static void picksItsTargets(GameTestHelper helper) {
        Inside.filters(helper);
    }

    /** Whatever takes time to charge gets its signal when it is ready, and not before that. */
    @GameTest(template = "pad", timeoutTicks = 1500, batch = "charges")
    public static void waitsForCharges(GameTestHelper helper) {
        Inside.charges(helper);
    }

    /** Copper finds water by itself. */
    @GameTest(template = "pad", timeoutTicks = 900, batch = "charges")
    public static void copperFindsWater(GameTestHelper helper) {
        Inside.water(helper);
    }

    /** Without its tether, a turret is made of blocks again. */
    @GameTest(template = "pad", timeoutTicks = 600, batch = "small")
    public static void givesItBack(GameTestHelper helper) {
        Inside.breaks(helper);
    }

    /** Only if somebody clicks it with an empty hand it takes something, and the next click puts that back, no matter how it is turned. */
    @GameTest(template = "pad", timeoutTicks = 700, batch = "small")
    public static void shotsAreFollowed(GameTestHelper helper) {
        Inside.follows(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 700)
    public static void beamsAreNotFollowed(GameTestHelper helper) {
        Inside.beam(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 500)
    public static void assemblesByHand(GameTestHelper helper) {
        Inside.byHand(helper);
    }

    /** A click fires a silver one, no matter what the panel says, how short it is, and whether it has to load first. */
    @GameTest(template = "pad", timeoutTicks = 600, batch = "small")
    public static void clicksFireSilver(GameTestHelper helper) {
        Inside.silverByHand(helper);
    }

    /** Two on the same ship: each of them takes one, unless there is only one, or one of them must not take the other. */
    @GameTest(template = "pad", timeoutTicks = 900, batch = "decks")
    public static void sharesOutTargets(GameTestHelper helper) {
        Inside.shares(helper);
    }

    /** A wrench makes its signal weaker, step by step, and then as strong as before. */
    @GameTest(template = "pad", timeoutTicks = 200, batch = "small")
    public static void wrenchTweaksLinks(GameTestHelper helper) {
        Inside.tweaks(helper);
    }

    /** The link goes on every side of both halves of a prism, and always lies the same way as that. */
    @GameTest(template = "pad", timeoutTicks = 500, batch = "small")
    public static void linksLineUp(GameTestHelper helper) {
        Inside.linesUp(helper);
    }

    /** With Create Aeronautics it also takes what its honey glue holds together. */
    @GameTest(template = "pad", timeoutTicks = 200, batch = "small")
    public static void takesHoneyGlue(GameTestHelper helper) {
        if (ModList.get().isLoaded("simulated")) Honey.glued(helper);
        else helper.succeed();
    }

    /** On a ship as well, and nothing starts to shake or to spin because of it. */
    @GameTest(template = "pad", timeoutTicks = 1000, batch = "ships")
    public static void worksOnShips(GameTestHelper helper) {
        Inside.aboard(helper);
    }

    /** A copper pylon brings fluids to a ship, follows it when that moves, and gives up when it is too far away. */
    @GameTest(template = "pad", timeoutTicks = 1500, batch = "ships")
    public static void copperServesShips(GameTestHelper helper) {
        Inside.serves(helper);
    }

    /** The same the other way around: the pylon is on the ship, and draws from the ground. */
    @GameTest(template = "pad", timeoutTicks = 700, batch = "ships")
    public static void copperDrawsFromTheGround(GameTestHelper helper) {
        Inside.draws(helper);
    }

    /** It also fuels a turret, no matter that somebody has chosen that before the tether took it. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void copperFuelsTurrets(GameTestHelper helper) {
        Inside.fuels(helper);
    }

    /** A tin pylon on a ship brings things to a chest on the ground, and one on the ground to a chest on a ship. */
    @GameTest(template = "pad", timeoutTicks = 900, batch = "ships")
    public static void tinReachesOtherShips(GameTestHelper helper) {
        Inside.gathers(helper);
    }

    /** What stands on a seeker or a tether is on a sub-level too, and may turn away from the chest. */
    @GameTest(template = "pad", timeoutTicks = 700, batch = "ships")
    public static void tinServesFromTurrets(GameTestHelper helper) {
        Inside.collects(helper);
    }

    /** A zinc prism on a ship holds on to the ground, and pulls its ship there. */
    @GameTest(template = "pad", timeoutTicks = 900, batch = "ships")
    public static void zincHoldsOnToTheGround(GameTestHelper helper) {
        Inside.anchor(helper);
    }

    static final class Inside {
        static final String[] MOODS = {"empty", "bare", "rigid", "loose", "still", "homing", "free", "steered", "searching", "blocked", "turning", "aimed", "jammed", "locked", "spoilt"};

        /** What a test has built. The places of the last three are on the turret as soon as there is one. */
        static final class Turret {
            final Sea sea;
            BlockPos tether;
            final Direction front;
            BlockPos first, pylon, link;

            Turret(Sea sea, BlockPos tether) {
                this(sea, tether, Direction.UP, Direction.EAST, Direction.NORTH);
            }

            /** @param links where the link is on the prism */
            Turret(Sea sea, BlockPos tether, Direction top, Direction front, Direction links) {
                this.sea = sea;
                this.tether = tether;
                this.front = front;
                this.first = tether.relative(top);
                this.pylon = this.first.relative(front);
                this.link = this.pylon.relative(front).relative(links);
            }

            TetherEntity tether() {
                return (TetherEntity) this.sea.level.getBlockEntity(this.tether);
            }

            LinkEntity link() {
                return (LinkEntity) this.sea.level.getBlockEntity(this.link);
            }

            Pylon pylon() {
                return Pylon.at(this.sea.level, this.pylon);
            }

            PrismEntity prism() {
                return (PrismEntity) this.sea.level.getBlockEntity(this.pylon.relative(this.front));
            }

            ServerSubLevel ship() {
                return PrismTests.Inside.ship(this.sea, this.first);
            }

            /** After it has been taken. */
            void find() {
                BlockPos before = this.first;
                BlockPos now = BlockPos.of(this.tether().saveWithFullMetadata(this.sea.level.registryAccess()).getCompound("Rig").contains("First") ? net.minecraft.nbt.NbtUtils.readBlockPos(this.tether().saveWithFullMetadata(this.sea.level.registryAccess()).getCompound("Rig"), "First").orElseThrow().asLong() : before.asLong());
                this.sea.helper.assertTrue(!now.equals(before) && this.sea.level.getBlockState(before).isAir(), "has not been taken: " + this.sea.level.getBlockState(before) + " " + this.mood());
                BlockPos step = now.subtract(before);
                this.first = now;
                this.pylon = this.pylon.offset(step);
                this.link = this.link.offset(step);
            }

            CompoundTag shown() {
                return this.tether().getUpdateTag(this.sea.level.registryAccess());
            }

            String mood() {
                CompoundTag tag = this.shown();
                return MOODS[tag.getInt("Mood")] + (tag.contains("Prey") ? " " + tag.get("Prey") : "");
            }

            void is(String mood) {
                this.sea.helper.assertTrue(this.mood().startsWith(mood), "is " + this.mood() + ", and not " + mood);
            }

            boolean fires() {
                return this.sea.level.getBlockState(this.link).getValue(TetherLink.POWERED);
            }

            /** Where the nozzle points. */
            Vec3 aim() {
                return SubLevels.outside(this.sea.level, this.first, Vec3.atCenterOf(this.first).add(Vec3.atLowerCornerOf(this.front.getNormal()))).subtract(SubLevels.outside(this.sea.level, this.first, Vec3.atCenterOf(this.first)));
            }

            Vec3 pivot() {
                return SubLevels.outside(this.sea.level, this.first, Vec3.atCenterOf(this.first));
            }

            void lever(Direction side, boolean on) {
                this.sea.level.setBlockAndUpdate(this.tether.relative(side), Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, side == Direction.UP ? AttachFace.FLOOR : side == Direction.DOWN ? AttachFace.CEILING : AttachFace.WALL).setValue(LeverBlock.FACING, side.getAxis().isVertical() ? Direction.NORTH : side).setValue(LeverBlock.POWERED, on));
                this.sea.level.updateNeighborsAt(this.tether, Blocks.LEVER);
            }

            void filter(ItemStack stack) {
                this.sea.helper.assertTrue(this.link().filter(stack), "does not take " + stack);
            }
        }

        static ItemStack flickering(Sea sea, ServerPlayer player) {
            ItemStack full = MetalTests.use(player, sea.add(Content.FLICKER.get(), 0, YARD, 1), TetherParts.BLAZE_TETHER_ITEM.get());
            sea.helper.assertTrue(full.has(Content.SOUL.get()), "the Flicker did not go in");
            return full;
        }

        /** @param metal null for an ordinary blaze */
        static ItemStack blaze(Sea sea, ServerPlayer player, Metal metal) {
            Blaze blaze = metal == null ? sea.add(EntityType.BLAZE, 0, YARD, 0) : MetalTests.blaze(sea, metal, 0, 0);
            return CreateTests.Inside.packed(sea, player, PylonTests.give(player, blaze));
        }

        /** With an empty hand. */
        /** Names whatever it is after. */
        static Mob called(Mob mob, String name) {
            mob.setCustomName(net.minecraft.network.chat.Component.literal(name));
            return strong(mob);
        }

        private static void shares(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 53, 40);
            ServerPlayer player = sea.player(-20, YARD, 20);
            BlockPos deck = CreateTests.Inside.at(sea, 0, 0).above(6);
            BlockPos first = deck.offset(-9, 0, -3), last = deck.offset(9, 0, 3);
            PrismPowerTests.Inside.wall(sea, first, last, Blocks.IRON_BLOCK);
            BlockPos[] tethers = {deck.offset(-6, 1, 0), deck.offset(4, 1, 0)};
            for (BlockPos pos : tethers) build(sea, player, pos, null, 128).lever(Direction.NORTH, true);
            Mob[] mobs = {called(PrismTests.Inside.target(sea, -1.5, -20.5, 400), "near"), null};
            Turret[] up = new Turret[2];
            ServerSubLevel[] raft = new ServerSubLevel[1];
            Plan plan = new Plan();
            plan.then(3, () -> {
                BlockPos center = CreateTests.Inside.assemble(sea, first, last.above(2));
                List<BlockPos> there = new ArrayList<>();
                for (BlockPos pos : BlockPos.betweenClosed(center.offset(-14, -10, -14), center.offset(14, 10, 14))) if (sea.level.getBlockEntity(pos) instanceof TetherEntity) there.add(pos.immutable());
                helper.assertTrue(there.size() == 2, "there are " + there.size() + " tethers on the raft");
                raft[0] = PrismTests.Inside.ship(sea, there.getFirst());
                for (BlockPos pos : tethers) for (SuperGlueEntity glue : sea.level.getEntitiesOfClass(SuperGlueEntity.class, new AABB(pos.above()))) glue.discard();
                for (int i = 0; i < 2; i++) {
                    sea.level.addFreshEntity(new SuperGlueEntity(sea.level, new AABB(there.get(i).above()).expandTowards(1, 0, 0)));
                    up[i] = new Turret(sea, there.get(i));
                    click(player, there.get(i));
                }
            });
            plan.then(30, () -> {
                for (Turret one : up) one.find();
            });
            Runnable log = () -> DevTest.LOG.info("TETHER shares: {} and {}", up[0].mood(), up[1].mood());
            plan.then(PrismTests.Inside.UP + 60, () -> {
                log.run();
                // There is nobody else.
                for (Turret one : up) helper.assertTrue(one.mood().startsWith("aimed") && one.mood().contains("near"), "does not help: " + one.mood());
                mobs[1] = called(sea.add(EntityType.PILLAGER, 2.5, YARD, -24.5), "far");
            });
            Runnable apart = () -> {
                log.run();
                for (Turret one : up) one.is("aimed");
                helper.assertTrue(up[0].mood().contains("near") != up[1].mood().contains("near") && up[0].mood().contains("far") != up[1].mood().contains("far"), "both go for the same: " + up[0].mood() + " " + up[1].mood());
            };
            int[] picky = new int[1];
            plan.then(60, () -> {
                apart.run();
                // Whoever has the far one must not have that any more, so the other one has to make room.
                picky[0] = up[0].mood().contains("far") ? 0 : 1;
                up[picky[0]].filter(new ItemStack(Items.HUSK_SPAWN_EGG));
            });
            plan.then(80, () -> {
                apart.run();
                helper.assertTrue(up[picky[0]].mood().contains("near"), "takes what it must not");
                mobs[1].discard();
            });
            plan.then(60, () -> {
                log.run();
                for (Turret one : up) helper.assertTrue(one.mood().contains("near"), "does not come back: " + one.mood());
            });
            sea.run(800, tick -> {
                if (raft[0] != null && !raft[0].isRemoved()) still(raft[0], 0);
                return plan.run(tick);
            });
        }

        static void tweaks(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 48, 20);
            ServerPlayer player = sea.player(-3, YARD, 2);
            Direction[] sides = {Direction.UP, Direction.DOWN, Direction.NORTH, Direction.EAST};
            BlockPos[] all = new BlockPos[sides.length];
            for (int i = 0; i < sides.length; i++) {
                BlockPos on = CreateTests.Inside.at(sea, i * 5 - 7, -3).above(3);
                all[i] = on.relative(sides[i]);
                sea.level.setBlockAndUpdate(on, Blocks.STONE.defaultBlockState());
                sea.level.setBlockAndUpdate(all[i], TetherParts.TETHER_LINK.get().defaultBlockState().setValue(TetherLink.FACING, sides[i]).setValue(TetherLink.POWERED, true));
            }
            // It gets its signal through the stone.
            BlockPos lamp = all[0].below(2), wire = all[0].east();
            sea.level.setBlockAndUpdate(wire.below(), Blocks.STONE.defaultBlockState());
            sea.level.setBlockAndUpdate(wire, Blocks.REDSTONE_WIRE.defaultBlockState());
            sea.run(100, tick -> {
                // Links without a tether go out by themselves.
                for (BlockPos pos : all) sea.level.setBlockAndUpdate(pos, sea.level.getBlockState(pos).setValue(TetherLink.POWERED, true));
                if (tick < 5) return false;
                int clicks = tick - 5, strength = 15 - clicks % 15;
                for (int i = 0; i < all.length; i++) {
                    BlockState state = sea.level.getBlockState(all[i]);
                    helper.assertTrue(state.getValue(TetherLink.STRENGTH) == strength && sea.level.getSignal(all[i], Direction.UP) == strength && sea.level.getDirectSignal(all[i], Direction.WEST) == strength, sides[i] + " after " + clicks + ": " + state);
                }
                helper.assertTrue(sea.level.getBlockState(wire).getValue(net.minecraft.world.level.block.RedStoneWireBlock.POWER) == strength && sea.level.getSignal(lamp.above(), Direction.UP) == strength, "nobody hears of that: " + sea.level.getBlockState(wire));
                if (clicks >= 16) return true;
                for (int i = 0; i < all.length; i++) PylonTests.useOn(player, com.simibubi.create.AllItems.WRENCH.asStack(), all[i], sides[i]);
                return false;
            });
        }

        static void click(ServerPlayer player, BlockPos tether) {
            PylonTests.useOn(player, ItemStack.EMPTY, tether, Direction.NORTH);
        }

        /** The same while they crouch, with something in the other hand. */
        static void crouch(ServerPlayer player, BlockPos tether) {
            player.setShiftKeyDown(true);
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TORCH));
            click(player, tether);
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            player.setShiftKeyDown(false);
        }

        /** The same as below, and somebody has made the tether take it. */
        static Turret turret(Sea sea, ServerPlayer player, BlockPos tether, Metal metal, int speed) {
            Turret turret = build(sea, player, tether, metal, speed);
            click(player, tether);
            return turret;
        }

        /** A tether with a cog in the west of it, and a turret that points to the east, with the pylon, the prism and the link. The block that carries all of that also keeps the pylon awake. */
        static Turret build(Sea sea, ServerPlayer player, BlockPos tether, Metal metal, int speed) {
            return build(sea, player, tether, Direction.UP, Direction.EAST, Direction.NORTH, Direction.WEST, metal, speed);
        }

        /** The same in any direction. */
        static Turret build(Sea sea, ServerPlayer player, BlockPos tether, Direction top, Direction front, Direction links, Direction cogs, Metal metal, int speed) {
            Turret turret = new Turret(sea, tether, top, front, links);
            BlockPos cog = tether.relative(cogs), motor = cog.relative(top, -1);
            sea.level.setBlockAndUpdate(motor, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING, top));
            sea.level.setBlockAndUpdate(cog, AllBlocks.COGWHEEL.getDefaultState().setValue(CogWheelBlock.AXIS, top.getAxis()));
            ((SmartBlockEntity) sea.level.getBlockEntity(motor)).getBehaviour(ScrollValueBehaviour.TYPE).setValue(speed);
            PylonTests.useOn(player, flickering(sea, player), tether.relative(top, -1), top);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            sea.helper.assertTrue(sea.level.getBlockState(tether).getBlock() instanceof BlazeTether && sea.level.getBlockState(tether).getValue(BlazeTether.OCCUPIED) && turret.tether().soul() != null, "no tether there: " + sea.level.getBlockState(tether));
            ItemStack link = new ItemStack(TetherParts.TETHER_LINK_ITEM.get()), packed = blaze(sea, player, metal);
            PylonTests.useOn(player, link, tether, Direction.NORTH);
            sea.helper.assertTrue(player.getMainHandItem().has(TetherParts.TUNED.get()) && player.getMainHandItem().getCount() == 1, "is not tuned: " + player.getMainHandItem());
            link = player.getMainHandItem();
            sea.level.setBlockAndUpdate(turret.first, Blocks.REDSTONE_BLOCK.defaultBlockState());
            PylonTests.useOn(player, packed, turret.first, front);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            PrismTests.Inside.put(sea, player, turret.pylon);
            PylonTests.useOn(player, link, turret.pylon.relative(front), links);
            sea.helper.assertTrue(turret.link() != null && player.getMainHandItem().isEmpty(), "no link there");
            sea.level.addFreshEntity(new SuperGlueEntity(sea.level, new AABB(turret.first).expandTowards(Vec3.atLowerCornerOf(front.getNormal()))));
            return turret;
        }

        static void recipes(GameTestHelper helper) {
            // Usually there is neither a broken anchor nor a swivel bearing here.
            java.util.function.BiFunction<String, net.minecraft.world.item.Item, ItemStack> either = (id, other) -> new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(net.minecraft.resources.ResourceLocation.parse(id)).orElse(other));
            var things = java.util.Map.of('r', new ItemStack(Content.FLICKERING_ROD.get()), 'i', AllBlocks.INDUSTRIAL_IRON_BLOCK.asStack(), 'c', either.apply("better_respawn:broken_anchor", Items.LODESTONE), 'p', either.apply("simulated:swivel_bearing", Items.REDSTONE_BLOCK), 'b', com.simibubi.create.AllItems.BRASS_SHEET.asStack(), 't', com.simibubi.create.AllItems.TRANSMITTER.asStack());
            for (var one : java.util.Map.of("riricirpr", TetherParts.BLAZE_TETHER_ITEM.get(), ".r.btb.b.", TetherParts.TETHER_LINK_ITEM.get()).entrySet()) {
                var grid = net.minecraft.world.item.crafting.CraftingInput.of(3, 3, one.getKey().chars().mapToObj(c -> things.getOrDefault((char) c, ItemStack.EMPTY)).toList());
                var recipes = helper.getLevel().getRecipeManager().getRecipesFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, grid, helper.getLevel());
                helper.assertTrue(recipes.size() == 1 && recipes.getFirst().value().assemble(grid, helper.getLevel().registryAccess()).is(one.getValue()), one.getKey() + " makes " + recipes);
                DevTest.LOG.info("TETHER recipes: {}", recipes.stream().map(net.minecraft.world.item.crafting.RecipeHolder::id).toList());
                long all = helper.getLevel().getRecipeManager().getRecipes().stream().filter(recipe -> recipe.value().getResultItem(helper.getLevel().registryAccess()).is(one.getValue())).count();
                helper.assertTrue(all == 1, "there are " + all + " recipes for " + one.getValue());
            }
            helper.succeed();
        }

        static void cones(GameTestHelper helper) {
            int east = FieldOfFire.bit(Direction.EAST), west = FieldOfFire.bit(Direction.WEST), north = FieldOfFire.bit(Direction.NORTH), up = FieldOfFire.bit(Direction.UP), all4 = east | west | north | FieldOfFire.bit(Direction.SOUTH);
            // The smallest convex piece of a sphere with two such cones in it is the half that looks in between them, but never too far up or down.
            Object[][] all = {
                    {east, new Vec3(1, 0, 0), true}, {east, new Vec3(1, 0.98, 0), true}, {east, new Vec3(1, 1.05, 0), false}, {east, new Vec3(1, 0.8, 0.8), false}, {east, new Vec3(0, 0, 1), false},
                    {east | north, new Vec3(1, 0, -1), true}, {east | north, new Vec3(1, 0.98, -1), true}, {east | north, new Vec3(1, 0, 1.05), false}, {east | north, new Vec3(0.1, 1, -0.1), false}, {east | north, new Vec3(1, 1.38, -1), true}, {east | north, new Vec3(1, 1.45, -1), false}, {east | north, new Vec3(1, -1.45, -1), false},
                    {east | west, new Vec3(-1, 0.5, 0), true}, {east | west, new Vec3(0, 1, 0), false}, {east | west, new Vec3(0, 0, 1), false},
                    {up, new Vec3(0, 1, 0), false}, {all4, new Vec3(0, 1, 0), false}, {all4, new Vec3(0.3, 0.2, -1), true}, {east | west | north, new Vec3(-1, 0, -1), true}, {east | west | north, new Vec3(0.2, 0, 1), false}, {0, new Vec3(1, 0, 0), false}};
            for (Object[] one : all) helper.assertTrue(FieldOfFire.contains((int) one[0], (Vec3) one[1]) == (boolean) one[2], one[0] + " and " + one[1]);
            // Six degrees for each step. Only two of the widest ones have something between them.
            int narrow = FieldOfFire.bits(Direction.EAST, 5), thin = FieldOfFire.bits(Direction.EAST, 1);
            java.util.function.BiFunction<Integer, Double, Boolean> level = (sides, degrees) -> FieldOfFire.contains(sides, new Vec3(Math.cos(Math.toRadians(degrees)), 0, -Math.sin(Math.toRadians(degrees))));
            java.util.function.BiFunction<Integer, Double, Boolean> tall = (sides, degrees) -> FieldOfFire.contains(sides, new Vec3(Math.cos(Math.toRadians(degrees)), Math.sin(Math.toRadians(degrees)), 0));
            for (int strength = 1; strength <= 15; strength++) for (double sign : new double[]{1, -1}) for (var way : List.of(level, tall))
                helper.assertTrue(way.apply(FieldOfFire.bits(Direction.EAST, strength), sign * (3 * strength - 0.1)) && !way.apply(FieldOfFire.bits(Direction.EAST, strength), sign * (3 * strength + 0.1)), "wrong angle for " + strength);
            helper.assertTrue(FieldOfFire.bits(Direction.EAST, 0) == 0 && !level.apply(narrow | north, 30.0) && level.apply(narrow | north, 14.0) && level.apply(narrow | north, 46.0) && !level.apply(narrow | thin << 8, 45.0), "something between them");
            helper.assertTrue(level.apply(thin, 0.0) && FieldOfFire.contains(narrow, FieldOfFire.clamp(narrow, new Vec3(1, 3, 1))), "nothing in the narrow ones");
            // Whatever is outside goes to the edge, and not further.
            for (Vec3 way : new Vec3[]{new Vec3(0, 0, 1), new Vec3(-1, 0.2, 0), new Vec3(1, 3, 1)}) {
                Vec3 edge = FieldOfFire.clamp(east, way);
                helper.assertTrue(FieldOfFire.contains(east, edge) && edge.normalize().x < 0.75, way + " becomes " + edge);
            }
            Vec3 high = FieldOfFire.clamp(east | north, new Vec3(0.3, 5, -0.3));
            helper.assertTrue(high.distanceTo(new Vec3(0.5, Math.sqrt(0.5), -0.5)) < 0.001, "up becomes " + high);
            helper.succeed();
        }

        static void aims(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 0, 26);
            ServerPlayer player = sea.player(-14, YARD, 6);
            Turret turret = turret(sea, player, CreateTests.Inside.at(sea, 0, 0), null, 64);
            Mob north = PrismTests.Inside.still(PrismTests.Inside.target(sea, 3.5, -15.5, 400)), south = PrismTests.Inside.still(PrismTests.Inside.target(sea, 0.5, 9.5, 400));
            Mob pig = PrismTests.Inside.still(sea.add(EntityType.PIG, 0.5, YARD, -9.5));
            float[] stress = new float[2];
            Plan plan = new Plan();
            plan.then(30, () -> {
                turret.find();
                turret.is("rigid");
                KineticBlockEntity tether = turret.tether();
                helper.assertTrue(tether.getSpeed() == 0 && !sea.level.getBlockState(turret.tether).getValue(BlazeTether.ACTIVE) && !turret.fires(), "it already turns");
                helper.assertTrue(sea.level.getBlockState(turret.link).getValue(TetherLink.LINKED), "the link does not find its tether");
                double mass = turret.ship().getMassTracker().getMass();
                stress[0] = tether.calculateStressApplied();
                DevTest.LOG.info("TETHER aims: carries {} kpg and takes {} SU per rpm, at {}", mass, stress[0], turret.pivot());
                helper.assertTrue(Math.abs(stress[0] - 4 - mass / 4) < 0.1, "takes " + stress[0]);
                helper.assertTrue(turret.pivot().distanceTo(Vec3.atCenterOf(turret.tether.above())) < 0.05, "it is somewhere else");
                // Dust that runs into it is not enough.
                sea.level.setBlockAndUpdate(turret.tether.south(2), Blocks.REDSTONE_BLOCK.defaultBlockState());
                sea.level.setBlockAndUpdate(turret.tether.south(), Blocks.REDSTONE_WIRE.defaultBlockState());
                sea.level.updateNeighborsAt(turret.tether.south(2), Blocks.REDSTONE_BLOCK);
            });
            plan.then(4, () -> {
                BlockState dust = sea.level.getBlockState(turret.tether.south());
                helper.assertTrue(sea.level.getDirectSignal(turret.tether.south(), Direction.SOUTH) > 0, "that dust does nothing: " + dust);
                turret.is("rigid");
                sea.level.setBlockAndUpdate(turret.tether.south(), Blocks.AIR.defaultBlockState());
                sea.level.setBlockAndUpdate(turret.tether.south(2), Blocks.AIR.defaultBlockState());
                // Neither is anything below it, no matter how strong.
                sea.level.setBlockAndUpdate(turret.tether.below(2), Blocks.STONE.defaultBlockState());
                sea.level.setBlockAndUpdate(turret.tether.below(), Blocks.REDSTONE_TORCH.defaultBlockState());
            });
            plan.then(6, () -> {
                helper.assertTrue(sea.level.getDirectSignal(turret.tether.below(), Direction.DOWN) > 0, "that torch does nothing: " + sea.level.getBlockState(turret.tether.below()));
                turret.is("rigid");
                helper.assertTrue(!sea.level.getBlockState(turret.tether).getValue(BlazeTether.ACTIVE), "listens to what is below it");
                sea.level.setBlockAndUpdate(turret.tether.below(), Blocks.STONE.defaultBlockState());
            });
            // Its blaze has to fly up first.
            plan.then(PrismTests.Inside.UP, () -> {
                helper.assertTrue(turret.pylon().ascent().isThere() && turret.aim().x > 0.999, "is not ready: " + turret.aim());
                turret.lever(Direction.NORTH, true);
            });
            plan.then(4, () -> helper.assertTrue(turret.tether().getSpeed() != 0 && sea.level.getBlockState(turret.tether).getValue(BlazeTether.ACTIVE), "no cog turns it"));
            plan.then(76, () -> {
                Vec3 wish = north.getBoundingBox().getCenter().subtract(turret.pivot()).normalize();
                DevTest.LOG.info("TETHER aims: {} points at {}, wanted {}, the target has lost {}", turret.mood(), turret.aim(), wish, PrismTests.Inside.lost(north));
                turret.is("aimed");
                helper.assertTrue(turret.aim().dot(wish) > 0.995 && turret.fires(), "points at " + turret.aim() + ", not " + wish);
                for (Direction side : Direction.values()) helper.assertTrue(sea.level.getSignal(turret.link, side) == 15 && sea.level.getDirectSignal(turret.link, side) == 15, "nothing else hears of that " + side);
                helper.assertTrue(turret.pivot().distanceTo(Vec3.atCenterOf(turret.tether.above())) < 0.1, "it moves away: " + turret.pivot());
            });
            plan.then(40, () -> {
                helper.assertTrue(PrismTests.Inside.lost(north) > 5, "does not hit it: " + PrismTests.Inside.lost(north));
                helper.assertTrue(PrismTests.Inside.lost(south) == 0 && pig.getHealth() == pig.getMaxHealth(), "hits somebody else");
                // Only aiming.
                turret.tether().choose(ControlMode.AUTO, FireMode.NONE);
                pig.discard();
            });
            plan.then(5, () -> {
                turret.is("aimed");
                helper.assertTrue(!turret.fires(), "still fires");
                for (Direction side : Direction.values()) helper.assertTrue(sea.level.getSignal(turret.link, side) == 0 && sea.level.getDirectSignal(turret.link, side) == 0, "still powers what is " + side);
                north.discard();
            });
            plan.then(90, () -> {
                DevTest.LOG.info("TETHER aims: without a target it is {}, points at {}", turret.mood(), turret.aim());
                turret.is("searching");
                helper.assertTrue(turret.aim().x > 0.999, "does not go back: " + turret.aim());
                turret.lever(Direction.NORTH, false);
            });
            plan.then(5, () -> {
                turret.is("rigid");
                helper.assertTrue(turret.tether().getSpeed() == 0 && !sea.level.getBlockState(turret.tether).getValue(BlazeTether.ACTIVE), "still turns");
            });
            sea.run(600, plan::run);
        }

        /** On a wall that is in the west of it, so that it turns around an axis that lies flat. */
        static void sideways(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 18, 24);
            ServerPlayer player = sea.player(-10, YARD, 6);
            BlockPos at = CreateTests.Inside.at(sea, 0, 0).above(6);
            for (BlockPos pos : BlockPos.betweenClosed(at.offset(-1, -5, -5), at.offset(-1, 5, 5))) sea.level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            Turret turret = build(sea, player, at, Direction.EAST, Direction.SOUTH, Direction.UP, Direction.NORTH, null, 128);
            helper.assertTrue(sea.level.getBlockState(at).getValue(BlazeTether.TOP) == Direction.EAST, "does not hang on the wall: " + sea.level.getBlockState(at));
            BlockPos first = turret.first, pylon = turret.pylon, roof = at.offset(1, 9, 0);
            BlockState before = sea.level.getBlockState(pylon);
            click(player, at);
            // One right in front of it, which is above it as it sees that, one above it, and one below it.
            Mob[] mob = new Mob[1];
            Vec3 middle = Vec3.atCenterOf(first);
            java.util.function.Consumer<Vec3> stand = place -> {
                if (mob[0] != null) mob[0].discard();
                mob[0] = PrismTests.Inside.still(PrismTests.Inside.target(sea, 6, 6, 400));
                mob[0].setNoGravity(true);
                mob[0].moveTo(place.x, place.y, place.z);
            };
            java.util.function.Supplier<Double> off = () -> turret.aim().normalize().dot(mob[0].getBoundingBox().getCenter().subtract(turret.pivot()).normalize());
            Plan plan = new Plan();
            plan.then(20, () -> {
                turret.find();
                turret.is("rigid");
                helper.assertTrue(turret.pivot().distanceTo(middle) < 0.05, "it is somewhere else: " + turret.pivot());
            });
            plan.then(PrismTests.Inside.UP, () -> {
                helper.assertTrue(turret.pylon().ascent().isThere() && turret.aim().z > 0.999, "is not ready: " + turret.aim());
                // Out of the wall is where an upright one would have to look straight up.
                stand.accept(middle.add(9, -1, 0));
                for (Direction side : List.of(Direction.UP, Direction.DOWN, Direction.SOUTH)) turret.lever(side, true);
            });
            plan.then(40, () -> {
                DevTest.LOG.info("TETHER sideways, in front of the wall: {} at {}", turret.mood(), turret.aim());
                helper.assertTrue(turret.tether().getSpeed() != 0 && !turret.mood().startsWith("aimed") && !turret.fires() && turret.aim().x < 0.75, "aims where it must not: " + turret.mood() + " " + turret.aim());
                for (Direction side : List.of(Direction.DOWN, Direction.SOUTH)) sea.level.setBlockAndUpdate(at.relative(side), Blocks.AIR.defaultBlockState());
                stand.accept(middle.add(1, 8, 0.5));
            });
            plan.then(70, () -> {
                DevTest.LOG.info("TETHER sideways, above: {} at {}, off by {}", turret.mood(), turret.aim(), off.get());
                turret.is("aimed");
                helper.assertTrue(turret.aim().y > 0.9 && off.get() > 0.99 && turret.pivot().distanceTo(middle) < 0.1, "points at " + turret.aim());
                // Now below it, through the other side.
                stand.accept(middle.add(1.5, -5, 1));
            });
            plan.then(50, () -> {
                helper.assertTrue(!turret.mood().startsWith("aimed"), "aims without a signal from there: " + turret.aim());
                sea.level.setBlockAndUpdate(at.above(), Blocks.AIR.defaultBlockState());
                turret.lever(Direction.DOWN, true);
            });
            plan.then(90, () -> {
                DevTest.LOG.info("TETHER sideways, below: {} at {}, off by {}", turret.mood(), turret.aim(), off.get());
                turret.is("aimed");
                helper.assertTrue(turret.aim().y < -0.8 && off.get() > 0.99, "points at " + turret.aim());
                mob[0].discard();
                sea.level.setBlockAndUpdate(at.below(), Blocks.AIR.defaultBlockState());
            });
            plan.then(60, () -> {
                turret.is("rigid");
                crouch(player, at);
            });
            plan.then(4, () -> {
                helper.assertTrue(sea.level.getBlockState(pylon) == before || sea.level.getBlockState(pylon).getBlock() == before.getBlock(), "does not put it back: " + sea.level.getBlockState(pylon));
                helper.assertTrue(sea.level.getBlockState(first).is(Blocks.REDSTONE_BLOCK) && !sea.level.getEntitiesOfClass(SuperGlueEntity.class, new AABB(first)).isEmpty(), "not where it was: " + sea.level.getBlockState(first));
                // Fluids go in through the wall.
                for (BlockPos pos : List.of(first, pylon, pylon.south(), pylon.south(2), pylon.south().above())) sea.level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                sea.level.setBlockAndUpdate(first, AllBlocks.FLUID_TANK.getDefaultState());
                click(player, at);
            });
            plan.then(10, () -> {
                helper.assertTrue(sea.level.getBlockState(first).isAir(), "does not take the tank");
                helper.assertTrue(sea.level.getCapability(Capabilities.FluidHandler.BLOCK, at, Direction.DOWN) == null, "there is an end at its side");
                int in = sea.level.getCapability(Capabilities.FluidHandler.BLOCK, at, Direction.WEST).fill(new FluidStack(Fluids.LAVA, 700), IFluidHandler.FluidAction.EXECUTE);
                helper.assertTrue(in == 700, "only takes " + in);
            });
            sea.run(690, plan::run);
        }

        /** What is written on a sign next to a display link that reads this block. */
        private static java.util.function.Supplier<List<String>> display(Sea sea, BlockPos link, Direction from, String source, CompoundTag config) {
            BlockPos sign = link.relative(from).above(2);
            sea.level.setBlockAndUpdate(sign.below(), Blocks.STONE.defaultBlockState());
            // Without anything from before.
            sea.level.setBlockAndUpdate(sign, Blocks.AIR.defaultBlockState());
            sea.level.setBlockAndUpdate(sign, Blocks.OAK_SIGN.defaultBlockState());
            sea.level.setBlockAndUpdate(link, AllBlocks.DISPLAY_LINK.getDefaultState().setValue(com.simibubi.create.content.redstone.displayLink.DisplayLinkBlock.FACING, from.getOpposite()));
            var entity = (com.simibubi.create.content.redstone.displayLink.DisplayLinkBlockEntity) sea.level.getBlockEntity(link);
            entity.target(sign);
            var all = com.simibubi.create.api.behaviour.display.DisplaySource.getAll(sea.level, entity.getSourcePosition());
            entity.activeSource = all.stream().filter(one -> com.simibubi.create.api.registry.CreateBuiltInRegistries.DISPLAY_SOURCE.getKey(one).toString().equals("the_brine:" + source)).findFirst().orElseThrow(() -> new net.minecraft.gametest.framework.GameTestAssertException(source + " is not there, only " + all));
            entity.getSourceConfig().merge(config);
            return () -> {
                entity.updateGatheredData();
                return java.util.Arrays.stream(((net.minecraft.world.level.block.entity.SignBlockEntity) sea.level.getBlockEntity(sign)).getFrontText().getMessages(false)).map(net.minecraft.network.chat.Component::getString).filter(line -> !line.isBlank()).toList();
            };
        }

        private static final List<String> READINGS = List.of("state", "target", "distance", "prism", "heading", "elevation", "weight", "stress", "control", "firing");

        static void displays(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 19, 20);
            ServerPlayer player = sea.player(-10, YARD, 6);
            Turret turret = turret(sea, player, CreateTests.Inside.at(sea, 0, 0), null, 64);
            CompoundTag[] config = new CompoundTag[READINGS.size()];
            for (int i = 0; i < config.length; i++) {
                config[i] = new CompoundTag();
                config[i].putInt("Reading", i);
            }
            // A prism that has nothing to do with it, seen from both of its halves.
            BlockPos silver = PrismTests.Inside.hanging(sea, player, Metal.SILVER, 0, 9), invar = PrismTests.Inside.hanging(sea, player, Metal.INVAR, 0, -11);
            PrismTests.Inside.wake(sea, silver, true);
            PrismTests.Inside.wake(sea, invar, true);
            Direction top = Mount.of(sea.level.getBlockState(silver)).top();
            Plan plan = new Plan();
            plan.then(20, () -> {
                turret.find();
                PrismTests.Inside.still(PrismTests.Inside.target(sea, 8.5, 0.5, 400));
                turret.lever(Direction.EAST, true);
            });
            plan.then(PrismTests.Inside.UP + 20, () -> {
                turret.is("aimed");
                java.util.Map<String, List<String>> all = new java.util.LinkedHashMap<>();
                for (String reading : READINGS) all.put(reading, display(sea, turret.tether.south(), Direction.NORTH, "tether_value", config[READINGS.indexOf(reading)]).get());
                DevTest.LOG.info("DISPLAY tether: {}", all);
                List<String> status = display(sea, turret.tether.south(), Direction.NORTH, "tether_status", new CompoundTag()).get();
                DevTest.LOG.info("DISPLAY tether status: {}", status);
                helper.assertTrue(status.size() == 4, "the sign says " + status);
                for (String reading : READINGS) helper.assertTrue(all.get(reading).size() == 1 && !all.get(reading).getFirst().equals("-"), reading + " says " + all.get(reading));
            });
            plan.then(1, () -> {
                for (int half = 1; half <= 2; half++) {
                    BlockPos link = silver.relative(top, half).north();
                    List<String> recharge = display(sea, link, Direction.SOUTH, "prism_recharge", mode(2)).get(), status = display(sea, link, Direction.SOUTH, "prism_status", new CompoundTag()).get();
                    DevTest.LOG.info("DISPLAY silver from its half {}: {} and {}", half, recharge, status);
                    helper.assertTrue(recharge.size() == 1 && status.size() >= 2, "the sign says " + recharge + " and " + status);
                    sea.level.setBlockAndUpdate(link, Blocks.AIR.defaultBlockState());
                }
                PrismTests.Inside.trigger(sea, silver, true);
            });
            plan.then(6, () -> {
                BlockPos link = silver.relative(top, 1).north();
                List<String> time = display(sea, link, Direction.SOUTH, "prism_recharge", mode(2)).get(), percent = display(sea, link, Direction.SOUTH, "prism_recharge", mode(1)).get(), bar = display(sea, link, Direction.SOUTH, "prism_recharge", mode(0)).get();
                DevTest.LOG.info("DISPLAY silver recharges: {}, {}, {}", time, percent, bar);
                helper.assertTrue(!time.isEmpty() && !percent.isEmpty() && !bar.isEmpty() && !time.equals(percent) && !percent.equals(bar), "all say " + time);
                // The other one wants to make something.
                PrismEntity chamber = PrismTests.Inside.chamber(sea, invar);
                BlockPos other = invar.relative(Mount.of(sea.level.getBlockState(invar)).top(), 1).north();
                List<String> empty = display(sea, other, Direction.SOUTH, "prism_contents", new CompoundTag()).get();
                EtcherTests.Inside.etcher(sea, invar).setFilter(new ItemStack(Items.TNT));
                chamber.store().insert(new ItemStack(Items.GUNPOWDER, 2), false);
                chamber.store().insert(new ItemStack(Items.SAND, 3), false);
                List<String> some = display(sea, other, Direction.SOUTH, "prism_contents", new CompoundTag()).get();
                DevTest.LOG.info("DISPLAY invar: {}, then {}", empty, some);
                helper.assertTrue(empty.size() == 1 && some.size() == 2 && some.stream().anyMatch(line -> line.startsWith("2/5")) && some.stream().anyMatch(line -> line.startsWith("3/4")), "the sign says " + empty + " and then " + some);
            });
            sea.run(390, plan::run);
        }

        private static CompoundTag mode(int mode) {
            CompoundTag config = new CompoundTag();
            config.putInt("Mode", mode);
            return config;
        }

        static void fluids(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 1, 12);
            ServerPlayer player = sea.player(-6, YARD, 6);
            BlockPos[] at = {CreateTests.Inside.at(sea, 0, 0), CreateTests.Inside.at(sea, 5, 0)};
            for (int i = 0; i < 2; i++) {
                PylonTests.place(player, i == 0 ? new ItemStack(TetherParts.BLAZE_TETHER_ITEM.get()) : flickering(sea, player), at[i].below());
                sea.level.setBlockAndUpdate(at[i].above(), AllBlocks.FLUID_TANK.getDefaultState());
                helper.assertTrue(sea.level.getCapability(Capabilities.FluidHandler.BLOCK, at[i], Direction.NORTH) == null, "has more than one end");
                click(player, at[i]);
            }
            java.util.function.IntFunction<IFluidHandler> pipe = i -> sea.level.getCapability(Capabilities.FluidHandler.BLOCK, at[i], Direction.DOWN);
            Plan plan = new Plan();
            plan.then(30, () -> {
                helper.assertTrue(sea.level.getBlockState(at[0].above()).getBlock() == AllBlocks.FLUID_TANK.get(), "takes it without a Flicker");
                helper.assertTrue(sea.level.getBlockState(at[1].above()).isAir(), "does not take it");
                for (int one = 0; one < 2; one++) {
                    int i = one;
                    java.util.function.BooleanSupplier rises = () -> ((TetherEntity) sea.level.getBlockEntity(at[i])).getUpdateTag(sea.level.registryAccess()).getBoolean("Rising");
                    int in = pipe.apply(i).fill(new FluidStack(Fluids.LAVA, 700), IFluidHandler.FluidAction.EXECUTE);
                    helper.assertTrue(rises.getAsBoolean(), "it seems to sink");
                    FluidStack out = pipe.apply(i).drain(200, IFluidHandler.FluidAction.EXECUTE), rest = pipe.apply(i).getFluidInTank(0);
                    DevTest.LOG.info("TETHER fluids {}: {} in, {} out, {} left", i, in, out, rest);
                    helper.assertTrue(in == 700 && out.is(Fluids.LAVA) && out.getAmount() == 200 && rest.getAmount() == 500, "%s in, %s out, %s left".formatted(in, out, rest));
                    CompoundTag tag = ((TetherEntity) sea.level.getBlockEntity(at[i])).getUpdateTag(sea.level.registryAccess());
                    helper.assertTrue(tag.contains("Flow"), "nobody can see it flow");
                    helper.assertTrue(!rises.getAsBoolean(), "it still seems to rise");
                }
            });
            plan.then(30, () -> helper.assertTrue(!((TetherEntity) sea.level.getBlockEntity(at[1])).getUpdateTag(sea.level.registryAccess()).contains("Flow"), "still flows"));
            // Doused ones, metal ones and those of somebody else stay out.
            plan.then(1, () -> {
                for (Mob mob : List.<Mob>of(MetalTests.flicker(sea, Metal.IRON, 2, 3), sea.add(EntityType.BLAZE, 2, YARD, 5))) {
                    helper.assertTrue(!MetalTests.use(player, mob, TetherParts.BLAZE_TETHER_ITEM.get()).has(Content.SOUL.get()) && mob.isAlive(), "takes " + mob);
                    mob.discard();
                }
            });
            sea.run(200, plan::run);
        }

        static void obeys(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 66, 26);
            ServerPlayer player = sea.player(-14, YARD, 6);
            Turret turret = build(sea, player, CreateTests.Inside.at(sea, 0, 0), null, 256);
            turret.lever(Direction.EAST, true);
            var tether = io.github.ashrielv.thebrine.api.Turret.at(sea.level, turret.tether);
            helper.assertTrue(tether.heldShip() == null && !tether.letGo() && tether.takeHold(), "does not take hold");
            java.util.UUID[] ships = new java.util.UUID[2];
            for (int i = 0; i < 2; i++) {
                BlockPos center = CreateTests.Inside.at(sea, 13 + i * 5, i == 0 ? -8 : 8).above(1);
                PrismPowerTests.Inside.wall(sea, center.offset(-1, -1, -1), center.offset(1, 1, 1), Blocks.OBSIDIAN);
                ships[i] = PrismTests.Inside.ship(sea, CreateTests.Inside.assemble(sea, center.offset(-1, -1, -1), center.offset(1, 1, 1))).getUniqueId();
            }
            java.util.function.Supplier<io.github.ashrielv.thebrine.api.TargetLink> link = () -> io.github.ashrielv.thebrine.api.TargetLink.at(sea.level, turret.link);
            // The nearer one is in the north.
            java.util.function.BiConsumer<String, Integer> at = (what, side) -> {
                DevTest.LOG.info("TETHER api, {}: {}, {}, fires {}", what, turret.mood(), tether.aim(), turret.fires());
                if (side != 0) turret.is("aimed");
                helper.assertTrue(side == 0 ? !turret.mood().startsWith("aimed") : tether.aim().z * side > 0.2, what + ": " + turret.mood() + " " + tether.aim());
            };
            Plan plan = new Plan();
            plan.then(30, () -> {
                turret.find();
                helper.assertTrue(turret.ship().getUniqueId().equals(tether.heldShip()), "holds " + tether.heldShip());
            });
            plan.then(PrismTests.Inside.UP, () -> {
                helper.assertTrue(link.get().targets().equals("hostile") && link.get().targetChoices().contains("ships") && !link.get().setTargets("mobs") && link.get().setTargets("ships") && link.get().targets().equals("ships"), "choices: " + link.get().targetChoices() + " " + link.get().targets());
            });
            plan.then(60, () -> {
                at.accept("the nearest one", -1);
                helper.assertTrue(turret.fires() && link.get().firesByItself(), "does not fire");
                link.get().spareShips(List.of(ships[0]));
                link.get().setFiresByItself(false);
            });
            plan.then(60, () -> {
                at.accept("the other one", 1);
                helper.assertTrue(!turret.fires() && !link.get().firesByItself(), "still fires");
                link.get().spareShips(List.of(ships));
            });
            plan.then(60, () -> {
                at.accept("none", 0);
                link.get().spareShips(List.of());
                link.get().setOnlyShip(ships[1]);
                // This is all in there when it is saved.
                CompoundTag tag = turret.link().saveWithFullMetadata(sea.level.registryAccess());
                link.get().setOnlyShip(null);
                turret.link().loadWithComponents(tag, sea.level.registryAccess());
                helper.assertTrue(ships[1].equals(link.get().onlyShip()), "has forgotten the only one");
            });
            plan.then(60, () -> {
                at.accept("only the far one", 1);
                link.get().setOnlyShip(ships[0]);
            });
            plan.then(60, () -> {
                at.accept("only the near one", -1);
                tether.aimAt(turret.pivot().add(20, 6, 20), true);
            });
            plan.then(60, () -> {
                double off = tether.aim().normalize().dot(new Vec3(20, 6, 20).normalize());
                DevTest.LOG.info("TETHER api, a place: {}, {}, fires {}", turret.mood(), off, turret.fires());
                helper.assertTrue(off > 0.998 && turret.fires(), "points past it: " + off);
                tether.aimAt(turret.pivot().add(20, 6, 20), false);
            });
            plan.then(5, () -> {
                helper.assertTrue(!turret.fires(), "still fires there");
                tether.aimFreely();
            });
            plan.then(60, () -> {
                at.accept("the near one again", -1);
                helper.assertTrue(tether.letGo(), "does not let go");
            });
            plan.then(60, () -> helper.assertTrue(tether.heldShip() == null, "still holds it"));
            sea.run(800, plan::run);
        }

        static void passes(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 65, 16);
            ServerPlayer player = sea.player(-6, YARD, 6);
            BlockPos pylon = CreateTests.Inside.at(sea, 0, 0), tether = pylon.above(3), prism = tether.above(2);
            PylonTests.place(player, CreateTests.Inside.packed(sea, player, Metal.SILVER), pylon.below());
            io.github.ashrielv.thebrine.hood.HoodEntity hood = HoodTests.Inside.hood(sea, player, pylon, new ItemStack(Content.BLAZE_HOOD_ITEM.get()));
            HoodTests.Inside.pipe(sea, player, pylon.above(2), pylon.above(2));
            PylonTests.useOn(player, flickering(sea, player), pylon.above(2), Direction.UP);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            HoodTests.Inside.pipe(sea, player, tether.above(), tether.above());
            HoodTests.Inside.prism(sea, prism, Direction.UP);
            HoodTests.Inside.pipe(sea, player, tether.above(), tether.above());
            HoodTests.Inside.link(sea, player, prism, hood);
            java.util.UUID id = ((io.github.ashrielv.thebrine.prism.PrismEntity) sea.level.getBlockEntity(prism)).id();
            PrismTests.Inside.wake(sea, pylon, true);
            Plan plan = new Plan();
            plan.then(100, () -> {
                DevTest.LOG.info("TETHER hood before: {}, pipes {} {}", hood.status(), sea.level.getBlockState(pylon.above(2)), sea.level.getBlockState(tether.above()));
                helper.assertTrue(hood.status() == io.github.ashrielv.thebrine.hood.HoodEntity.Status.LINKED, "not through a tether at rest: " + hood.status());
                click(player, tether);
            });
            plan.then(120, () -> {
                io.github.ashrielv.thebrine.prism.PrismEntity goal = (io.github.ashrielv.thebrine.prism.PrismEntity) hood.route(sea.level);
                DevTest.LOG.info("TETHER hood after: {}, {} at {}", hood.status(), goal, goal == null ? null : goal.getBlockPos());
                helper.assertTrue(sea.level.getBlockState(prism).isAir() && hood.status() == io.github.ashrielv.thebrine.hood.HoodEntity.Status.LINKED && goal != null && goal.id().equals(id), "not onto the sub-level: " + hood.status());
                helper.assertTrue(goal.pylon() != null && goal.pylon().ascent().isThere(), "nobody is up there");
                BlockState low = sea.level.getBlockState(goal.getBlockPos().below());
                helper.assertTrue(io.github.ashrielv.thebrine.hood.CagedPipe.isOpen(low, Direction.DOWN) && !io.github.ashrielv.thebrine.hood.CagedPipe.isOpen(low, Direction.NORTH), "bends away: " + low);
            });
            sea.run(400, plan::run);
        }

        static void follows(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 62, 34);
            ServerPlayer player = sea.player(-2.5, YARD, 2.5);
            Turret turret = turret(sea, player, CreateTests.Inside.at(sea, 0, 0), null, 128);
            for (int y = 0; y < 9; y++) for (int z = -4; z < 5; z++) sea.level.setBlockAndUpdate(CreateTests.Inside.at(sea, 20, z).above(y), Blocks.OBSIDIAN.defaultBlockState());
            turret.tether().choose(ControlMode.MANUAL, FireMode.NONE);
            turret.lever(Direction.EAST, true);
            Vec3 wall = sea.origin.add(20, YARD + 3, 0.5);
            Chase.Shot[] shot = new Chase.Shot[4];
            Plan plan = new Plan();
            plan.then(30, turret::find);
            plan.then(PrismTests.Inside.UP + 90, () -> click(player, turret.tether));
            plan.then(60, () -> {
                turret.is("steered");
                helper.assertTrue(Chase.last(player) == null, "has fired already");
                new Follow(true).handle(player);
                new Trigger(turret.tether, true).handle(player);
                new Trigger(turret.tether, false).handle(player);
            });
            plan.then(6, () -> {
                shot[0] = Chase.last(player);
                helper.assertTrue(shot[0] != null && !shot[0].hasLanded() && !Chase.isWatched(shot[0].entity()), "has not fired anything");
                new Follow(true).handle(player);
                helper.assertTrue(Chase.isWatched(shot[0].entity()), "nobody follows it");
            });
            plan.then(60, () -> {
                DevTest.LOG.info("CHASE {} ends at {}, the wall is at {}", shot[0].entity(), shot[0].at().subtract(sea.origin), wall.subtract(sea.origin));
                helper.assertTrue(shot[0].hasLanded() && Math.abs(shot[0].at().x - wall.x) < 0.8, "has not hit the wall: " + shot[0].at().subtract(sea.origin));
                helper.assertTrue(!Chase.isWatched(shot[0].entity()) && Chase.last(player) == null, "never ends");
                // A long barrel sticks out of it. Somebody else shoots at it. And two of them at once: the later one counts.
                fly(sea, "minecraft:arrow", sea.origin.add(12, YARD + 3, 12), new Vec3(-1, 0, -1));
                helper.assertTrue(Chase.last(player) == null, "that one is not from the turret");
                fly(sea, "minecraft:arrow", sea.origin.add(8, YARD + 2, 0.5), new Vec3(3, 0, 0));
                shot[1] = Chase.last(player);
                helper.assertTrue(shot[1] != null, "does not see the barrel");
            });
            plan.then(2, () -> {
                fly(sea, "createbigcannons:shot", sea.origin.add(8, YARD + 2, 0.5), new Vec3(3, 0, 0));
                shot[2] = Chase.last(player);
                helper.assertTrue(shot[2] != shot[1], "takes the older one");
            });
            plan.then(20, () -> {
                for (int i = 1; i < 3; i++) {
                    DevTest.LOG.info("CHASE {} ends at {}", shot[i].entity(), shot[i].at().subtract(sea.origin));
                    helper.assertTrue(shot[i].hasLanded() && Math.abs(shot[i].at().x - wall.x) < 0.8, "has not hit the wall: " + shot[i].at().subtract(sea.origin));
                }
            });
            // Out of sight.
            plan.then(20, () -> {
                fly(sea, "minecraft:arrow", sea.origin.add(0.5, YARD + 2, 10), new Vec3(0, 0.6, 3));
                shot[3] = Chase.last(player);
                new Follow(true).handle(player);
                helper.assertTrue(Chase.isWatched(shot[3].entity()), "nobody follows the last one");
            });
            plan.then(14, () -> {
                DevTest.LOG.info("CHASE {} is lost at {}", shot[3].entity(), shot[3].at().subtract(sea.origin));
                helper.assertTrue(!shot[3].hasLanded() && !Chase.isWatched(shot[3].entity()), "somebody still sees that at " + shot[3].at().subtract(sea.origin));
            });
            sea.run(600, tick -> {
                player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, wall);
                return plan.run(tick);
            });
        }

        /** Something flies here, or an arrow if there is no such thing. */
        private static void fly(Sea sea, String what, Vec3 at, Vec3 speed) {
            net.minecraft.world.entity.Entity shot = net.minecraft.world.entity.EntityType.byString(what).orElse(net.minecraft.world.entity.EntityType.ARROW).create(sea.level);
            shot.setPos(at);
            shot.setDeltaMovement(speed);
            sea.level.addFreshEntity(shot);
        }

        static void beam(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 63, 26);
            ServerPlayer player = sea.player(-2.5, YARD, 2.5);
            Turret turret = turret(sea, player, CreateTests.Inside.at(sea, 0, 0), Metal.IRON, 128);
            Mob husk = PrismTests.Inside.still(PrismTests.Inside.target(sea, 14.5, 0.5, 400));
            turret.tether().choose(ControlMode.MANUAL, FireMode.NONE);
            turret.lever(Direction.EAST, true);
            boolean[] fires = new boolean[1];
            Plan plan = new Plan();
            plan.then(30, turret::find);
            plan.then(PrismTests.Inside.UP + 60, () -> click(player, turret.tether));
            plan.then(60, () -> new Trigger(turret.tether, true).handle(player));
            plan.then(60, () -> {
                helper.assertTrue(fires[0], "does not fire");
                new Trigger(turret.tether, false).handle(player);
            });
            sea.run(500, tick -> {
                player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, husk.getBoundingBox().getCenter());
                if (turret.ship() != null) fires[0] |= turret.fires();
                helper.assertTrue(Chase.last(player) == null, "a beam is no shot");
                return plan.run(tick);
            });
        }

        static void steered(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 2, 26);
            ServerPlayer player = sea.player(-2.5, YARD, 2.5);
            Turret turret = turret(sea, player, CreateTests.Inside.at(sea, 0, 0), null, 64);
            Mob husk = PrismTests.Inside.still(PrismTests.Inside.target(sea, 14.5, -5.5, 400));
            turret.tether().choose(ControlMode.MANUAL, FireMode.AUTO);
            turret.lever(Direction.EAST, true);
            boolean[] looks = new boolean[1];
            Plan plan = new Plan();
            plan.then(30, turret::find);
            plan.then(PrismTests.Inside.UP, () -> {
                turret.is("free");
                PylonTests.useOn(player, ItemStack.EMPTY, turret.tether, Direction.NORTH);
                looks[0] = true;
            });
            plan.then(60, () -> {
                Vec3 wish = husk.getBoundingBox().getCenter().subtract(turret.pivot()).normalize();
                DevTest.LOG.info("TETHER steered: {} points at {}, wanted {}", turret.mood(), turret.aim(), wish);
                turret.is("steered");
                helper.assertTrue(turret.aim().dot(wish) > 0.995 && !turret.fires() && PrismTests.Inside.lost(husk) == 0, "points at " + turret.aim());
                new Trigger(turret.tether, true).handle(player);
            });
            plan.then(50, () -> {
                helper.assertTrue(turret.fires() && PrismTests.Inside.lost(husk) > 5, "does not fire: " + PrismTests.Inside.lost(husk));
                new Trigger(turret.tether, false).handle(player);
            });
            plan.then(5, () -> {
                helper.assertTrue(!turret.fires(), "still fires");
                // Further than it may: it stays at the edge.
                looks[0] = false;
                player.setYRot(180);
                player.setXRot(0);
            });
            plan.then(60, () -> {
                DevTest.LOG.info("TETHER steered: at the edge it points at {}", turret.aim());
                helper.assertTrue(turret.aim().x > 0.68 && turret.aim().x < 0.76 && turret.aim().z < -0.6, "is not at the edge: " + turret.aim());
                player.setShiftKeyDown(true);
            });
            plan.then(5, () -> {
                player.setShiftKeyDown(false);
                turret.is("free");
            });
            plan.then(90, () -> {
                helper.assertTrue(turret.aim().x > 0.999, "does not go back: " + turret.aim());
                click(player, turret.tether);
            });
            // Whoever crouches takes it down, even with a signal and in the middle of aiming.
            plan.then(5, () -> {
                turret.is("steered");
                helper.assertTrue(turret.ship() != null, "a click takes it down");
                crouch(player, turret.tether);
            });
            plan.then(5, () -> {
                helper.assertTrue(sea.level.getBlockState(turret.tether.above()).is(Blocks.REDSTONE_BLOCK) && turret.ship() == null, "does not put it back");
                turret.is("bare");
            });
            sea.run(600, tick -> {
                if (looks[0]) player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, husk.getBoundingBox().getCenter());
                else if (tick > 200) {
                    player.setYRot(180);
                    player.setXRot(0);
                }
                return plan.run(tick);
            });
        }

        /** The turret is four blocks long. */
        static void walls(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 3, 26);
            ServerPlayer player = sea.player(-14, YARD, 6);
            Turret turret = turret(sea, player, CreateTests.Inside.at(sea, 0, 0), null, 128);
            Mob north = PrismTests.Inside.still(PrismTests.Inside.target(sea, 0.5, -14.5, 400));
            // In the way of the turret, but not of what it shoots.
            BlockPos post = turret.first.offset(2, 0, -2);
            sea.level.setBlockAndUpdate(post, Blocks.STONE.defaultBlockState());
            BlockPos other = turret.first.offset(-2, 0, -2);
            sea.level.setBlockAndUpdate(other, Blocks.STONE.defaultBlockState());
            // And above and below that, so there is no way around.
            for (BlockPos at : new BlockPos[]{post, other}) for (int y = -1; y <= 1; y++) sea.level.setBlockAndUpdate(at.above(y), Blocks.STONE.defaultBlockState());
            PrismPowerTests.Inside.wall(sea, turret.first.offset(-6, 2, -6), turret.first.offset(6, 2, 6), Blocks.STONE);
            turret.lever(Direction.NORTH, true);
            Plan plan = new Plan();
            plan.then(30, turret::find);
            plan.then(PrismTests.Inside.UP + 60, () -> {
                DevTest.LOG.info("TETHER walls: {} points at {}", turret.mood(), turret.aim());
                turret.is("blocked");
                helper.assertTrue(turret.aim().x > 0.999 && PrismTests.Inside.lost(north) == 0, "has turned to " + turret.aim());
                for (int y = -1; y <= 1; y++) sea.level.setBlockAndUpdate(other.above(y), Blocks.AIR.defaultBlockState());
            });
            // Now it can go all the way around, past the other side.
            plan.then(200, () -> {
                DevTest.LOG.info("TETHER walls: the long way around, {} points at {}, the target has lost {}", turret.mood(), turret.aim(), PrismTests.Inside.lost(north));
                turret.is("aimed");
                helper.assertTrue(turret.aim().z < -0.99 && PrismTests.Inside.lost(north) > 0, "has not found the way: " + turret.aim());
                helper.assertTrue(turret.pivot().distanceTo(Vec3.atCenterOf(turret.tether.above())) < 0.1, "has been pushed away: " + turret.pivot());
                // Something new, right where it goes back.
                sea.level.setBlockAndUpdate(turret.tether.above().offset(-2, 0, 0), Blocks.STONE.defaultBlockState());
                north.discard();
            });
            plan.then(160, () -> {
                DevTest.LOG.info("TETHER walls: with that shut as well, {} points at {}", turret.mood(), turret.aim());
                helper.assertTrue(turret.aim().z < -0.6 && turret.pivot().distanceTo(Vec3.atCenterOf(turret.tether.above())) < 0.1, "goes through walls: " + turret.aim() + " " + turret.pivot());
            });
            sea.run(700, plan::run);
        }

        private static void next(Plan plan, int later, Turret turret, String what, java.util.function.Supplier<LivingEntity> hit, List<? extends LivingEntity> all) {
            plan.then(later, () -> {
                StringBuilder lost = new StringBuilder();
                for (LivingEntity one : all) lost.append(' ').append(one.getType().toShortString()).append(' ').append(PrismTests.Inside.lost(one));
                DevTest.LOG.info("TETHER filters: {}, {}, lost:{}", what, turret.mood(), lost);
                for (LivingEntity one : all) turret.sea.helper.assertTrue(PrismTests.Inside.lost(one) > 0 == (one == hit.get()), what + " hits " + one + ":" + lost + ", " + turret.mood());
                all.forEach(one -> one.setHealth(one.getMaxHealth()));
            });
        }

        static Mob strong(Mob mob) {
            mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400);
            mob.setHealth(400);
            mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            return PrismTests.Inside.still(mob);
        }

        static void filters(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 4, 26);
            ServerPlayer player = sea.player(-14, YARD, 6);
            Turret turret = turret(sea, player, CreateTests.Inside.at(sea, 0, 0), Metal.PLATINUM, 128);
            turret.lever(Direction.EAST, true);
            Mob husk = strong(PrismTests.Inside.target(sea, 12.5, 9.5, 400)), pig = strong(sea.add(EntityType.PIG, 13.5, YARD, 3.5)), cow = strong(sea.add(EntityType.COW, 13.5, YARD, -2.5)), calf = strong(sea.add(EntityType.SHEEP, 14.5, YARD, -10.5));
            ((net.minecraft.world.entity.AgeableMob) calf).setBaby(true);
            List<Mob> all = List.of(husk, pig, cow, calf);
            BlockPos ore = CreateTests.Inside.at(sea, 12, 0).above(8);
            sea.level.setBlockAndUpdate(ore, Blocks.GOLD_BLOCK.defaultBlockState());
            Plan plan = new Plan();
            plan.then(30, turret::find);
            next(plan, PrismTests.Inside.UP + 60, turret, "hostile only", () -> husk, all);
            plan.then(0, () -> {
                // It says more than the other slot.
                turret.link().choose(AttackMode.SHIPS);
                turret.filter(new ItemStack(Items.SHEEP_SPAWN_EGG));
            });
            plan.then(30, () -> all.forEach(one -> one.setHealth(400)));
            next(plan, 60, turret, "an egg of a sheep", () -> calf, all);
            if (ModList.get().isLoaded("fieldguide")) {
                plan.then(0, () -> turret.filter(page("minecraft:cow")));
                plan.then(30, () -> all.forEach(one -> one.setHealth(400)));
                next(plan, 60, turret, "a page about cows", () -> cow, all);
                plan.then(0, () -> helper.assertTrue(!turret.link().filter(page("minecraft:oak_tree")), "takes a page about something else"));
            }
            plan.then(0, () -> {
                turret.filter(new ItemStack(Items.GOLD_BLOCK));
                turret.link().choose(AttackMode.BLOCKS);
            });
            plan.then(30, () -> all.forEach(one -> one.setHealth(400)));
            next(plan, 200, turret, "blocks of gold", () -> null, all);
            plan.then(0, () -> {
                helper.assertTrue(sea.level.getBlockState(ore).isAir(), "the block is still there");
                turret.filter(ItemStack.EMPTY);
                turret.link().choose(AttackMode.ALL);
            });
            plan.then(100, () -> {
                turret.is("aimed");
                helper.assertTrue(PrismTests.Inside.lost(husk) + PrismTests.Inside.lost(pig) + PrismTests.Inside.lost(cow) > 0, "with all of them there is nobody");
                // Water is nothing to dig.
                helper.assertTrue(!turret.link().filter(new ItemStack(Items.WATER_BUCKET)), "takes a bucket");
            });
            sea.run(1400, plan::run);
        }

        @SuppressWarnings("unchecked")
        static ItemStack page(String entry) {
            Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse("fieldguide:page"));
            ItemStack stack = new ItemStack(item);
            stack.set((DataComponentType<ResourceLocation>) BuiltInRegistries.DATA_COMPONENT_TYPE.get(ResourceLocation.parse("fieldguide:entry_id")), ResourceLocation.parse(entry));
            return stack;
        }

        static void charges(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 5, 40);
            ServerPlayer player = sea.player(-20, YARD, 20);
            Turret silver = turret(sea, player, CreateTests.Inside.at(sea, 0, 0), Metal.SILVER, 128), uranium = turret(sea, player, CreateTests.Inside.at(sea, 0, 26), Metal.URANIUM, 128);
            silver.lever(Direction.EAST, true);
            uranium.lever(Direction.EAST, true);
            Mob husk = strong(PrismTests.Inside.target(sea, 14.5, -5.5, 400)), wither = strong(sea.add(EntityType.WITHER, 14.5, YARD, 4.5)), far = strong(PrismTests.Inside.target(sea, 34.5, 26.5, 1000));
            int[] pulses = new int[2], last = {-1000, -1000}, least = {1000, 1000};
            boolean[] was = new boolean[2];
            Plan plan = new Plan();
            plan.then(30, () -> {
                silver.find();
                uranium.find();
                PrismTests.Inside.fuel(sea, silver.pylon, "silver");
                silver.link().choose(AttackMode.BOSSES);
            });
            plan.then(500, () -> {
                DevTest.LOG.info("TETHER charges: silver {} pulses, at least {} ticks apart, {}, husk {} wither {}; uranium {} pulses, {} apart, {}, husk {}", pulses[0], least[0], silver.mood(), PrismTests.Inside.lost(husk), PrismTests.Inside.lost(wither), pulses[1], least[1], uranium.mood(), PrismTests.Inside.lost(far));
                helper.assertTrue(pulses[0] >= 2 && least[0] > 80 && PrismTests.Inside.lost(husk) == 0 && PrismTests.Inside.lost(wither) > 50, "silver does not hit the boss");
                helper.assertTrue(pulses[1] >= 1 && least[1] >= 150 && PrismTests.Inside.lost(far) > 20, "uranium does not fire");
            });
            sea.run(700, tick -> {
                for (int i = 0; i < 2 && tick > 40; i++) {
                    boolean fires = (i == 0 ? silver : uranium).fires();
                    if (fires && !was[i]) {
                        pulses[i]++;
                        least[i] = Math.min(least[i], tick - last[i]);
                        last[i] = tick;
                    }
                    was[i] = fires;
                }
                return plan.run(tick);
            });
        }

        static void water(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 6, 26);
            ServerPlayer player = sea.player(-14, YARD, 6);
            Turret turret = turret(sea, player, CreateTests.Inside.at(sea, 0, 0), Metal.COPPER, 128);
            turret.lever(Direction.NORTH, true);
            int water = 12;
            // Under the floor is the whole sea, but it cannot see that.
            PrismPowerTests.Inside.wall(sea, CreateTests.Inside.at(sea, 2, -15).below(), CreateTests.Inside.at(sea, 4, -12).below(), Blocks.WATER);
            Plan plan = new Plan();
            plan.then(30, turret::find);
            plan.then(PrismTests.Inside.UP + 150, () -> {
                FluidStack fluid = turret.prism().tank().getFluid();
                DevTest.LOG.info("TETHER water: {} points at {}, has {} of {} sources", turret.mood(), turret.aim(), fluid, water);
                helper.assertTrue(fluid.is(Fluids.WATER) && fluid.getAmount() >= 1000, "has fetched nothing: " + fluid + ", " + turret.mood());
                turret.filter(new ItemStack(Items.LAVA_BUCKET));
            });
            plan.then(60, () -> helper.assertTrue(turret.mood().startsWith("searching") && !turret.fires(), "goes on with water: " + turret.mood()));
            sea.run(500, plan::run);
        }

        private static boolean isGlued(Sea sea, BlockPos first) {
            return SuperGlueEntity.isGlued(sea.level, first, Direction.EAST, null);
        }

        /** A pump below the tether, and pipes on top of it: on the left with a Flicker, where they lead into a pylon on its side, and on the right without one, where they lead into a tank. */
        static void pipes(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 10, 14);
            ServerPlayer player = sea.player(-6, YARD, 6);
            BlockPos[] tanks = {CreateTests.Inside.at(sea, 0, 0), CreateTests.Inside.at(sea, 6, 0)};
            Fluid lava = Fluids.LAVA;
            for (int i = 0; i < 2; i++) {
                BlockPos tank = tanks[i], tether = tank.above(3), pipe = tether.above();
                sea.level.setBlockAndUpdate(tank, AllBlocks.FLUID_TANK.getDefaultState());
                sea.level.setBlockAndUpdate(tank.above(2), Blocks.STONE.defaultBlockState());
                PylonTests.place(player, i == 0 ? flickering(sea, player) : new ItemStack(TetherParts.BLAZE_TETHER_ITEM.get()), tether.below());
                helper.assertTrue(sea.level.getBlockState(tether).getBlock() instanceof BlazeTether, "no tether there");
                if (i == 0) {
                    ItemStack packed = blaze(sea, player, null);
                    sea.level.setBlockAndUpdate(pipe, Blocks.STONE.defaultBlockState());
                    PylonTests.useOn(player, packed, pipe, Direction.EAST);
                    helper.assertTrue(Pylon.at(sea.level, pipe.east()) != null, "no pylon there");
                    sea.level.addFreshEntity(new SuperGlueEntity(sea.level, new AABB(pipe).expandTowards(1, 0, 0)));
                } else sea.level.setBlockAndUpdate(pipe.east(), AllBlocks.FLUID_TANK.getDefaultState());
                sea.level.setBlockAndUpdate(tank.above(2), pipe(sea, tank.above(2)));
                sea.level.setBlockAndUpdate(pipe, pipe(sea, pipe));
                sea.level.setBlockAndUpdate(tank.above(), AllBlocks.MECHANICAL_PUMP.getDefaultState().setValue(com.simibubi.create.content.fluids.pump.PumpBlock.FACING, Direction.UP));
                sea.level.setBlockAndUpdate(tank.west(), AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING, Direction.UP));
                sea.level.setBlockAndUpdate(tank.west().above(), AllBlocks.COGWHEEL.getDefaultState().setValue(CogWheelBlock.AXIS, Direction.Axis.Y));
                ((SmartBlockEntity) sea.level.getBlockEntity(tank.west())).getBehaviour(ScrollValueBehaviour.TYPE).setValue(64);
                helper.assertTrue(sea.level.getCapability(Capabilities.FluidHandler.BLOCK, tank, Direction.UP).fill(new FluidStack(lava, 4000), IFluidHandler.FluidAction.EXECUTE) == 4000, "the tank takes nothing");
                click(player, tether);
            }
            java.util.function.IntUnaryOperator left = i -> sea.level.getCapability(Capabilities.FluidHandler.BLOCK, tanks[i], Direction.UP).getFluidInTank(0).getAmount();
            Plan plan = new Plan();
            plan.then(120, () -> {
                Turret turret = new Turret(sea, tanks[0].above(3));
                turret.find();
                BlockState pipe = sea.level.getBlockState(turret.first), other = sea.level.getBlockState(tanks[1].above(4));
                IFluidHandler base = sea.level.getCapability(Capabilities.FluidHandler.BLOCK, turret.pylon, Direction.WEST), end = sea.level.getCapability(Capabilities.FluidHandler.BLOCK, tanks[1].above(4).east(), Direction.WEST);
                DevTest.LOG.info("TETHER pipes: {} left and {} in the pylon behind {}, {} left and {} in the tank behind {}", left.applyAsInt(0), base.getFluidInTank(0), pipe, left.applyAsInt(1), end.getFluidInTank(0), other);
                helper.assertTrue(base.getFluidInTank(0).getAmount() >= 500 && left.applyAsInt(0) + base.getFluidInTank(0).getAmount() <= 4000, "the pylon gets nothing");
                helper.assertTrue(end.getFluidInTank(0).getAmount() >= 500 && left.applyAsInt(1) + end.getFluidInTank(0).getAmount() <= 4000, "the tank gets nothing");
                for (BlockState one : new BlockState[]{pipe, other}) helper.assertTrue(one.getValue(net.minecraft.world.level.block.PipeBlock.DOWN) && one.getValue(net.minecraft.world.level.block.PipeBlock.EAST) && !one.getValue(net.minecraft.world.level.block.PipeBlock.WEST), "looks like it ends there: " + one);
                // The pylon is full by now, and nothing flows.
                helper.assertTrue(!turret.shown().contains("Flow") && ((TetherEntity) sea.level.getBlockEntity(tanks[1].above(3))).getUpdateTag(sea.level.registryAccess()).contains("Flow"), "one can see something else flow");
            });
            sea.run(300, plan::run);
        }

        private static BlockState pipe(Sea sea, BlockPos pos) {
            return ((com.simibubi.create.content.fluids.pipes.FluidPipeBlock) AllBlocks.FLUID_PIPE.get()).updateBlockState(AllBlocks.FLUID_PIPE.getDefaultState(), Direction.UP, null, sea.level, pos);
        }

        // Copper pylons

        private static IFluidHandler tank(Sea sea, BlockPos pos) {
            return sea.level.getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.UP);
        }

        private static int amount(Sea sea, BlockPos pos) {
            return tank(sea, pos).getFluidInTank(0).getAmount();
        }

        private static Cupbearers bearers(Sea sea, BlockPos pylon) {
            return (Cupbearers) Pylon.at(sea.level, pylon).job();
        }

        private static int carried(Sea sea, BlockPos pylon) {
            int all = 0;
            for (int i = 0; i < Cupbearers.RODS; i++) all += bearers(sea, pylon).rod(i).load().getAmount();
            return all;
        }

        private static void put(Sea sea, BlockPos pos, int lava) {
            sea.level.setBlockAndUpdate(pos, AllBlocks.FLUID_TANK.getDefaultState());
            if (lava > 0) sea.helper.assertTrue(tank(sea, pos).fill(new FluidStack(Fluids.LAVA, lava), IFluidHandler.FluidAction.EXECUTE) == lava, "the tank takes nothing");
        }

        private static void connect(Sea sea, BlockPos pylon, BlockPos input, BlockPos output) {
            Pipework pipes = new Pipework();
            pipes.click(input);
            pipes.click(output);
            ArmPlacement.assign(sea.level, pylon, pipes);
        }

        /** Where the rods are that pour or draw something at this block, measured from its middle, or -1 if there is none. */
        private static double apart(Sea sea, BlockPos pylon, BlockPos block, Cupbearers.Stage stage) {
            double most = -1;
            Vec3 middle = SubLevels.outside(sea.level, block, Vec3.atCenterOf(block));
            for (int i = 0; i < Cupbearers.RODS; i++) {
                Cupbearers.Rod rod = bearers(sea, pylon).rod(i);
                if (rod.stage() == stage) most = Math.max(most, SubLevels.outside(sea.level, pylon, Vec3.atLowerCornerOf(pylon).add(rod.at(0))).distanceTo(middle));
            }
            return most;
        }

        static void place(Sea sea, ServerSubLevel ship, Vec3 at, org.joml.Quaterniond turn) {
            dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(sea.level).physicsSystem().getPipeline().teleport(ship, new org.joml.Vector3d(at.x, at.y, at.z), turn);
        }

        static void still(ServerSubLevel ship, double spin) {
            dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle handle = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
            handle.addLinearAndAngularVelocity(handle.getLinearVelocity(new org.joml.Vector3d()).negate(), handle.getAngularVelocity(new org.joml.Vector3d()).negate().add(0, spin, 0));
        }

        static void serves(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 11, 40);
            ServerPlayer player = sea.player(2, YARD, -12);
            BlockPos pylon = CreateTests.Inside.pylon(sea, player, Metal.COPPER, 0, 0), input = CreateTests.Inside.at(sea, 4, 0), deck = CreateTests.Inside.at(sea, -6, 0).above(4), corner = deck.offset(-1, 0, -1);
            CreateTests.Inside.signal(sea, pylon, false);
            put(sea, input, 8000);
            PrismPowerTests.Inside.wall(sea, corner, deck.offset(1, 0, 1), Blocks.IRON_BLOCK);
            put(sea, deck.above(), 0);
            // Somebody has chosen that tank while it was still a part of the world.
            connect(sea, pylon, input, deck.above());
            ServerSubLevel[] ship = new ServerSubLevel[1];
            BlockPos[] goal = new BlockPos[1];
            Vec3[] at = new Vec3[1];
            double[] seen = {-1, -1};
            int[] before = new int[1];
            java.util.function.IntSupplier all = () -> amount(sea, input) + amount(sea, goal[0]) + carried(sea, pylon);
            Plan plan = new Plan();
            plan.then(3, () -> {
                BlockPos center = CreateTests.Inside.assemble(sea, corner, deck.offset(1, 1, 1));
                goal[0] = deck.above().subtract(corner).offset(center);
                ship[0] = PrismTests.Inside.ship(sea, goal[0]);
                helper.assertTrue(ship[0] != null && tank(sea, goal[0]) != null, "there is no tank on the ship");
                helper.assertTrue(bearers(sea, pylon).pipes().places().equals(java.util.Set.of(input.subtract(pylon), goal[0].subtract(pylon))), "has lost it: " + bearers(sea, pylon).pipes().routes());
                // Whoever comes back later finds that as well.
                CompoundTag tag = sea.level.getBlockEntity(pylon).saveWithFullMetadata(sea.level.registryAccess());
                sea.level.getBlockEntity(pylon).loadWithComponents(tag, sea.level.registryAccess());
                helper.assertTrue(bearers(sea, pylon).pipes().isInput(input.subtract(pylon)) && bearers(sea, pylon).pipes().places().size() == 2, "forgets it");
                CreateTests.Inside.signal(sea, pylon, true);
            });
            plan.then(200, () -> {
                DevTest.LOG.info("COPPER ship: {} in the tank aboard, {} on the way, rods up to {} away from it, and {} from the other one, {}", amount(sea, goal[0]), carried(sea, pylon), seen[0], seen[1], bearers(sea, pylon));
                helper.assertTrue(amount(sea, goal[0]) >= 2000 && seen[0] > 0 && seen[0] < 1.9 && seen[1] > 0 && seen[1] < 1.9, "brings " + amount(sea, goal[0]) + ", " + seen[0] + " and " + seen[1] + " away");
                // Off it goes, while they are still busy.
                at[0] = new Vec3(ship[0].logicalPose().position().x() - 18, ship[0].logicalPose().position().y(), ship[0].logicalPose().position().z());
                place(sea, ship[0], at[0], new org.joml.Quaterniond(ship[0].logicalPose().orientation()));
            });
            plan.then(120, () -> before[0] = amount(sea, goal[0]));
            plan.then(100, () -> {
                double far = Math.sqrt(SubLevels.distanceSqr(sea.level, pylon, goal[0]));
                DevTest.LOG.info("COPPER ship: {} blocks away it has {}, and {} are on the way, {}", far, amount(sea, goal[0]), carried(sea, pylon), bearers(sea, pylon));
                helper.assertTrue(far > 17 && far < 31, "is " + far + " away");
                helper.assertTrue(amount(sea, goal[0]) == before[0] && carried(sea, pylon) == 0, "reaches it from " + far + " blocks away");
                // With fuel it reaches twice as far.
                helper.assertTrue(CreateTests.Inside.fill(sea, pylon, CreateTests.Inside.molten("copper"), 1000) == 1000, "does not take fuel");
            });
            plan.then(200, () -> {
                DevTest.LOG.info("COPPER ship: with fuel {} instead of {}", amount(sea, goal[0]), before[0]);
                helper.assertTrue(amount(sea, goal[0]) > before[0], "does not reach it with fuel either");
                CreateTests.Inside.signal(sea, pylon, false);
            });
            plan.then(150, () -> {
                for (int i = 0; i < Cupbearers.RODS; i++) helper.assertTrue(bearers(sea, pylon).rod(i).isHome(), "is not home: " + bearers(sea, pylon));
            });
            sea.run(1200, tick -> {
                if (ship[0] != null) {
                    still(ship[0], 0.4);
                    seen[0] = Math.max(seen[0], tick < 203 ? apart(sea, pylon, goal[0], Cupbearers.Stage.POUR) : -1);
                    seen[1] = Math.max(seen[1], tick < 203 ? apart(sea, pylon, input, Cupbearers.Stage.SCOOP) : -1);
                    helper.assertTrue(all.getAsInt() == 8000, "there are " + all.getAsInt() + " on tick " + tick + ", " + bearers(sea, pylon));
                }
                return plan.run(tick);
            });
        }

        static void draws(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 12, 36);
            ServerPlayer player = sea.player(2, YARD, -12);
            BlockPos deck = CreateTests.Inside.at(sea, 0, 0).above(4), input = CreateTests.Inside.at(sea, 7, 0), corner = deck.offset(-2, 0, -1), stand = deck.above();
            PrismPowerTests.Inside.wall(sea, corner, deck.offset(1, 0, 1), Blocks.IRON_BLOCK);
            put(sea, input, 6000);
            put(sea, deck.offset(-2, 1, 0), 0);
            PylonTests.place(player, CreateTests.Inside.packed(sea, player, Metal.COPPER), deck);
            helper.assertTrue(Pylon.at(sea.level, stand) != null, "no pylon there: " + sea.level.getBlockState(stand));
            connect(sea, stand, input, deck.offset(-2, 1, 0));
            // Next to it, so that it comes along.
            sea.level.setBlockAndUpdate(deck, Blocks.REDSTONE_BLOCK.defaultBlockState());
            ServerSubLevel[] ship = new ServerSubLevel[1];
            BlockPos[] places = new BlockPos[2];
            Plan plan = new Plan();
            plan.then(3, () -> {
                BlockPos center = CreateTests.Inside.assemble(sea, corner, deck.offset(1, 1, 1));
                places[0] = stand.subtract(corner).offset(center);
                places[1] = deck.offset(-2, 1, 0).subtract(corner).offset(center);
                ship[0] = PrismTests.Inside.ship(sea, places[0]);
                Pipework pipes = bearers(sea, places[0]).pipes();
                helper.assertTrue(pipes.isInput(input.subtract(places[0])) && pipes.places().contains(places[1].subtract(places[0])), "has lost something: " + pipes.routes());
                // It leans quite a bit, too.
                place(sea, ship[0], new Vec3(ship[0].logicalPose().position().x(), ship[0].logicalPose().position().y(), ship[0].logicalPose().position().z()), new org.joml.Quaterniond().rotationZ(0.4));
            });
            double[] seen = {-1};
            plan.then(300, () -> {
                DevTest.LOG.info("COPPER ship: draws {} from the ground, up to {} away, {}", amount(sea, places[1]), seen[0], bearers(sea, places[0]));
                helper.assertTrue(amount(sea, places[1]) >= 2000 && seen[0] > 0 && seen[0] < 1.9, "draws " + amount(sea, places[1]) + " from " + seen[0]);
            });
            sea.run(400, tick -> {
                if (ship[0] != null) {
                    still(ship[0], 0);
                    seen[0] = Math.max(seen[0], apart(sea, places[0], input, Cupbearers.Stage.SCOOP));
                    int all = amount(sea, input) + amount(sea, places[1]) + carried(sea, places[0]);
                    helper.assertTrue(all == 6000, "there are " + all + " on tick " + tick);
                }
                return plan.run(tick);
            });
        }

        static void fuels(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 13, 26);
            ServerPlayer player = sea.player(-14, YARD, 6);
            Turret turret = turret(sea, player, CreateTests.Inside.at(sea, 0, 0), null, 64);
            BlockPos pylon = CreateTests.Inside.pylon(sea, player, Metal.COPPER, 0, -7), input = CreateTests.Inside.at(sea, 4, -7);
            put(sea, input, 4000);
            connect(sea, pylon, input, turret.pylon);
            Plan plan = new Plan();
            plan.then(30, () -> {
                turret.find();
                helper.assertTrue(bearers(sea, pylon).pipes().places().contains(turret.pylon.subtract(pylon)), "does not know where it is now: " + bearers(sea, pylon).pipes().routes());
            });
            plan.then(200, () -> {
                DevTest.LOG.info("COPPER ship: the turret is fueled: {}, {} left", turret.pylon().isFueled(), amount(sea, input));
                helper.assertTrue(turret.pylon().isFueled() && amount(sea, input) < 4000, "brings no lava: " + bearers(sea, pylon));
            });
            sea.run(400, plan::run);
        }

        private static void drop(Sea sea, net.minecraft.world.item.Item item, double x, double z) {
            Vec3 at = sea.origin.add(x, YARD + 0.3, z);
            sea.level.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(sea.level, at.x, at.y, at.z, new ItemStack(item, 3), 0, 0, 0));
        }

        /** A platform with a tin pylon in the middle, on top of its signal. Returns where that is. */
        private static BlockPos gatherer(Sea sea, ServerPlayer player, BlockPos deck, int half) {
            PrismPowerTests.Inside.wall(sea, deck.offset(-half, 0, -half), deck.offset(half, 0, half), Blocks.IRON_BLOCK);
            PylonTests.place(player, CreateTests.Inside.packed(sea, player, Metal.TIN), deck);
            sea.helper.assertTrue(Pylon.at(sea.level, deck.above()) != null, "no pylon there");
            sea.level.setBlockAndUpdate(deck, Blocks.REDSTONE_BLOCK.defaultBlockState());
            return deck.above();
        }

        static void gathers(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 55, 40);
            ServerPlayer player = sea.player(2, YARD, -14);
            // This one flies, and its chest does not.
            BlockPos deck = CreateTests.Inside.at(sea, -8, 0).above(2), chest = CreateTests.Inside.at(sea, -4, 0), stand = gatherer(sea, player, deck, 1);
            // And here it is the other way around.
            BlockPos ground = CreateTests.Inside.pylon(sea, player, Metal.TIN, 6, 0), raft = CreateTests.Inside.at(sea, 9, 0).above(), crate = raft.above();
            PrismPowerTests.Inside.wall(sea, raft.offset(-1, 0, -1), raft.offset(1, 0, 1), Blocks.IRON_BLOCK);
            for (BlockPos pos : new BlockPos[]{chest, crate}) sea.level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
            io.github.ashrielv.thebrine.compat.create.ArmPlacement.assign(sea.level, stand, chest);
            io.github.ashrielv.thebrine.compat.create.ArmPlacement.assign(sea.level, ground, crate);
            ServerSubLevel[] ships = new ServerSubLevel[2];
            BlockPos[] places = new BlockPos[2];
            Plan plan = new Plan();
            plan.then(3, () -> {
                BlockPos center = CreateTests.Inside.assemble(sea, deck.offset(-1, 0, -1), deck.offset(1, 1, 1));
                places[0] = stand.subtract(deck.offset(-1, 0, -1)).offset(center);
                ships[0] = PrismTests.Inside.ship(sea, places[0]);
                center = CreateTests.Inside.assemble(sea, raft.offset(-1, 0, -1), raft.offset(1, 1, 1));
                places[1] = crate.subtract(raft.offset(-1, 0, -1)).offset(center);
                ships[1] = PrismTests.Inside.ship(sea, places[1]);
                helper.assertTrue(Pylon.at(sea.level, places[0]) != null && sea.level.getBlockState(places[1]).is(Blocks.CHEST), "not where they should be");
            });
            plan.then(20, () -> {
                drop(sea, Items.DIAMOND, -8, 3);
                drop(sea, Items.EMERALD, 5.5, 3);
            });
            plan.then(330, () -> {
                int first = CreateTests.Inside.count(sea, chest, Items.DIAMOND), second = CreateTests.Inside.count(sea, places[1], Items.EMERALD);
                DevTest.LOG.info("TIN ships: {} from the ship to the ground, {} from the ground to the ship", first, second);
                helper.assertTrue(first == 3 && second == 3, "brought " + first + " and " + second);
                // Now it is out of reach, and so nobody goes out any more.
                place(sea, ships[0], new Vec3(ships[0].logicalPose().position().x() - 10, ships[0].logicalPose().position().y(), ships[0].logicalPose().position().z()), new org.joml.Quaterniond());
                drop(sea, Items.APPLE, -18, 3);
            });
            plan.then(120, () -> helper.assertTrue(CreateTests.Inside.count(sea, chest, Items.APPLE) == 0 && sea.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(chest).inflate(20)).stream().anyMatch(item -> item.getItem().is(Items.APPLE)), "still brings something from too far away"));
            sea.run(600, tick -> {
                for (ServerSubLevel ship : ships) if (ship != null && !ship.isRemoved()) still(ship, 0);
                return plan.run(tick);
            });
        }

        static void collects(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 56, 30);
            ServerPlayer player = sea.player(-14, YARD, 6);
            SeekerTests.Inside.Base base = SeekerTests.Inside.base(sea, player, CreateTests.Inside.at(sea, 0, 0), 64);
            BlockPos deck = base.pos.above(), stand = gatherer(sea, player, deck, 0), chest = CreateTests.Inside.at(sea, 3, 0);
            SeekerTests.Inside.glue(sea, deck, stand);
            sea.level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
            io.github.ashrielv.thebrine.compat.create.ArmPlacement.assign(sea.level, stand, chest);
            click(player, base.pos);
            Plan plan = new Plan();
            plan.then(30, () -> {
                helper.assertTrue(Pylon.at(sea.level, base.moved(stand)) != null && sea.level.getBlockState(stand).isAir(), "has not been taken: " + base.mood());
                drop(sea, Items.DIAMOND, 0, 3.5);
            });
            plan.then(330, () -> {
                int brought = CreateTests.Inside.count(sea, chest, Items.DIAMOND);
                DevTest.LOG.info("TIN ships: {} from a seeker to the ground", brought);
                helper.assertTrue(brought == 3, "brought " + brought);
            });
            sea.run(500, plan::run);
        }

        static void silverByHand(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 17, 26);
            ServerPlayer player = sea.player(-2.5, YARD, 2.5);
            Turret turret = turret(sea, player, CreateTests.Inside.at(sea, 0, 0), Metal.SILVER, 128);
            Mob husk = strong(PrismTests.Inside.target(sea, 14.5, 0.5, 400));
            turret.tether().choose(ControlMode.MANUAL, FireMode.NONE);
            turret.lever(Direction.EAST, true);
            float[] lost = new float[1];
            java.util.function.Consumer<Boolean> key = down -> new Trigger(turret.tether, down).handle(player);
            Plan plan = new Plan();
            plan.then(30, turret::find);
            // It is up and has a spear by then.
            plan.then(PrismTests.Inside.UP + 90, () -> click(player, turret.tether));
            plan.then(40, () -> {
                turret.is("steered");
                helper.assertTrue(PrismTests.Inside.lost(husk) == 0, "fires by itself");
                key.accept(true);
                key.accept(false);
            });
            plan.then(20, () -> {
                lost[0] = PrismTests.Inside.lost(husk);
                DevTest.LOG.info("TETHER silver by hand: a click takes {}", lost[0]);
                helper.assertTrue(lost[0] > 50 && !turret.fires(), "a click does not fire: " + lost[0]);
                // Now it has to load. Somebody holds the key until then.
                key.accept(true);
            });
            plan.then(10, () -> helper.assertTrue(PrismTests.Inside.lost(husk) == lost[0], "fires right away"));
            plan.then(90, () -> {
                helper.assertTrue(PrismTests.Inside.lost(husk) > lost[0] + 50, "does not fire once it is ready: " + PrismTests.Inside.lost(husk));
                key.accept(false);
            });
            sea.run(500, tick -> {
                player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, husk.getBoundingBox().getCenter());
                return plan.run(tick);
            });
        }

        static void chain(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 20, 12);
            var prism = io.github.ashrielv.thebrine.Content.BLAZE_PRISM.get().defaultBlockState();
            BlockPos at = CreateTests.Inside.at(sea, 0, 0).above(3), link = at.north();
            sea.level.setBlock(at, prism, 2 | 16);
            sea.level.setBlock(at.above(), prism.setValue(io.github.ashrielv.thebrine.prism.BlazePrism.PART, io.github.ashrielv.thebrine.prism.BlazePrism.Part.BURNER), 2 | 16);
            BlockState off = TetherParts.TETHER_LINK.get().defaultBlockState().setValue(TetherLink.FACING, Direction.NORTH).setValue(TetherLink.LINKED, true), on = off.setValue(TetherLink.POWERED, true);
            // One lamp next to it, one behind a stone, and dust on top of another one.
            BlockPos[] lamps = {link.west(), link.north(2)};
            for (BlockPos lamp : lamps) sea.level.setBlockAndUpdate(lamp, Blocks.REDSTONE_LAMP.defaultBlockState());
            for (BlockPos stone : new BlockPos[]{link.north(), link.east()}) sea.level.setBlockAndUpdate(stone, Blocks.STONE.defaultBlockState());
            BlockPos dust = link.east().above();
            sea.level.setBlockAndUpdate(dust, Blocks.REDSTONE_WIRE.defaultBlockState());
            java.util.function.BiConsumer<String, Boolean> check = (when, lit) -> {
                for (BlockPos lamp : lamps) helper.assertTrue(sea.level.getBlockState(lamp).getValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT) == lit, when + ": the lamp " + lamp.subtract(link) + " of it is " + sea.level.getBlockState(lamp));
                int power = sea.level.getBlockState(dust).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWER);
                helper.assertTrue(power == (lit ? 15 : 0), when + ": the dust has " + power);
            };
            Plan plan = new Plan();
            plan.then(1, () -> {
                sea.level.setBlockAndUpdate(link, off);
                check.accept("silent", false);
                sea.level.setBlockAndUpdate(link, on);
                check.accept("on", true);
            });
            // It belongs to no tether, so it soon goes out by itself.
            plan.then(14, () -> {
                helper.assertTrue(!sea.level.getBlockState(link).getValue(TetherLink.POWERED), "still on");
                check.accept("off", false);
                sea.level.setBlockAndUpdate(link, on);
                check.accept("on again", true);
                sea.level.removeBlock(link, false);
            });
            plan.then(8, () -> check.accept("gone", false));
            sea.run(60, plan::run);
        }

        static void linesUp(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 16, 26);
            ServerPlayer player = sea.player(-14, YARD, 6);
            // Otherwise that would tune it to the prism.
            player.setShiftKeyDown(true);
            var prism = io.github.ashrielv.thebrine.Content.BLAZE_PRISM.get().defaultBlockState();
            BlockPos at = CreateTests.Inside.at(sea, 8, 8).above(3);
            for (Direction top : Direction.values()) {
                BlockState chamber = prism.setValue(io.github.ashrielv.thebrine.prism.BlazePrism.FACING, top).setValue(io.github.ashrielv.thebrine.prism.BlazePrism.PORTS, top.getAxis() == Direction.Axis.Z ? Direction.Axis.X : top.getAxis() == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X);
                BlockState burner = chamber.setValue(io.github.ashrielv.thebrine.prism.BlazePrism.PART, io.github.ashrielv.thebrine.prism.BlazePrism.Part.BURNER);
                BlockPos end = at.relative(top);
                sea.level.setBlock(at, chamber, 2 | 16);
                sea.level.setBlock(end, burner, 2 | 16);
                for (BlockPos half : new BlockPos[]{at, end}) {
                    for (Direction side : Direction.values()) {
                        if (side.getAxis() == top.getAxis()) continue;
                        BlockPos link = half.relative(side);
                        PylonTests.useOn(player, new ItemStack(TetherParts.TETHER_LINK_ITEM.get()), half, side);
                        BlockState there = sea.level.getBlockState(link);
                        String where = "on the " + side + " of " + (half == at ? "the glass" : "the burner") + " of one that points " + top + ": " + there;
                        helper.assertTrue(there.getBlock() instanceof TetherLink && there.getValue(TetherLink.FACING) == side, "no link " + where);
                        // Its longer side.
                        AABB box = there.getShape(sea.level, link).bounds();
                        helper.assertTrue(box.max(top.getAxis()) - box.min(top.getAxis()) > 0.8, "lies across it " + where);
                        // One from before it could turn.
                        sea.level.setBlockAndUpdate(link, there.setValue(TetherLink.TURNED, !there.getValue(TetherLink.TURNED)));
                        for (int i = 0; i < 5; i++) ((LinkEntity) sea.level.getBlockEntity(link)).look((ServerLevel) sea.level);
                        helper.assertTrue(sea.level.getBlockState(link) == there, "does not line up later " + where);
                        sea.level.removeBlock(link, false);
                    }
                }
                // The ledge at the collar of the glass, where the burner is in the way.
                Direction side = top.getAxis().isVertical() ? Direction.EAST : Direction.UP;
                Vec3 ledge = Vec3.atCenterOf(at).add(Vec3.atLowerCornerOf(side.getNormal()).scale(0.4)).add(Vec3.atLowerCornerOf(top.getNormal()).scale(-0.375));
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(TetherParts.TETHER_LINK_ITEM.get()));
                player.gameMode.useItemOn(player, sea.level, player.getMainHandItem(), InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(ledge, top, at, false));
                helper.assertTrue(sea.level.getBlockState(at.relative(side)).getBlock() instanceof TetherLink, "not from the ledge of one that points " + top);
                for (BlockPos pos : new BlockPos[]{at.relative(side), end, at}) sea.level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);

            player.setShiftKeyDown(false);
            // All of the others are on the glass. This one is on the burner.
            Turret turret = build(sea, player, CreateTests.Inside.at(sea, 0, 0), null, 256);
            sea.level.removeBlock(turret.link, false);
            turret.link = turret.pylon.east(2).north();
            PylonTests.useOn(player, new ItemStack(TetherParts.TETHER_LINK_ITEM.get()), turret.tether, Direction.NORTH);
            PylonTests.useOn(player, player.getMainHandItem(), turret.pylon.east(2), Direction.NORTH);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            click(player, turret.tether);
            turret.lever(Direction.NORTH, true);
            Mob husk = PrismTests.Inside.still(PrismTests.Inside.target(sea, 0.5, -14.5, 400));
            Plan plan = new Plan();
            plan.then(30, turret::find);
            plan.then(PrismTests.Inside.UP + 90, () -> {
                DevTest.LOG.info("TETHER link on the burner: {}, lost {}", turret.mood(), PrismTests.Inside.lost(husk));
                turret.is("aimed");
                helper.assertTrue(sea.level.getBlockState(turret.link).getValue(TetherLink.LINKED) && turret.fires() && PrismTests.Inside.lost(husk) > 0, "does not work from there");
            });
            sea.run(300, plan::run);
        }

        static void byHand(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 14, 20);
            ServerPlayer player = sea.player(-10, YARD, 6);
            BlockPos bare = CreateTests.Inside.at(sea, -6, -6);
            PylonTests.place(player, flickering(sea, player), bare.below());
            Turret turret = build(sea, player, CreateTests.Inside.at(sea, 0, 0), null, 256);
            BlockPos first = turret.first, pylon = turret.pylon, link = turret.link;
            java.util.function.Supplier<String> back = () -> sea.level.getBlockState(first) + ", " + sea.level.getBlockState(pylon) + ", " + sea.level.getBlockState(link);
            java.util.function.BooleanSupplier whole = () -> sea.level.getBlockState(first).is(Blocks.REDSTONE_BLOCK) && Pylon.at(sea.level, pylon) != null && Pylon.at(sea.level, pylon).soul() != null
                    && sea.level.getBlockState(pylon.east()).getBlock() instanceof io.github.ashrielv.thebrine.prism.BlazePrism && sea.level.getBlockState(link).getBlock() instanceof TetherLink;
            BlockPos chest = pylon.east(2);
            ServerSubLevel[] ship = new ServerSubLevel[1];
            Plan plan = new Plan();
            plan.then(40, () -> {
                helper.assertTrue(whole.getAsBoolean() && turret.mood().equals("bare"), "takes it by itself: " + turret.mood());
                TetherEntity empty = (TetherEntity) sea.level.getBlockEntity(bare);
                click(player, bare);
                helper.assertTrue(!empty.click(false) && !empty.click(true) && empty.getUpdateTag(sea.level.registryAccess()).getInt("Bursts") == 0, "there is nothing on that one");
                click(player, turret.tether);
            });
            plan.then(3, () -> {
                turret.find();
                ship[0] = turret.ship();
                CompoundTag shown = turret.shown();
                helper.assertTrue(ship[0] != null && shown.getInt("Bursts") == 1 && shown.getBoolean("Held"), "nobody sees that: " + shown);
                helper.assertTrue(turret.pylon().soul() != null && turret.prism() != null && isGlued(sea, turret.first), "has not taken all of it");
                turret.lever(Direction.NORTH, true);
                PrismTests.Inside.still(PrismTests.Inside.target(sea, 0.5, -14.5, 400));
            });
            plan.then(PrismTests.Inside.UP + 60, () -> {
                DevTest.LOG.info("TETHER by hand: {} points at {}", turret.mood(), turret.aim());
                helper.assertTrue(turret.aim().z < -0.9, "has not turned: " + turret.aim());
                // Meanwhile somebody has put something else there, and something that nobody can break.
                sea.level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
                ((net.minecraft.world.level.block.entity.ChestBlockEntity) sea.level.getBlockEntity(chest)).setItem(3, new ItemStack(Items.DIAMOND, 5));
                sea.level.setBlockAndUpdate(pylon, Blocks.BEDROCK.defaultBlockState());
                click(player, turret.tether);
            });
            // It is up already, and nobody crouches.
            plan.then(3, () -> {
                helper.assertTrue(turret.ship() == ship[0] && !turret.shown().contains("LastException"), "takes it down without crouching");
                crouch(player, turret.tether);
            });
            plan.then(3, () -> {
                helper.assertTrue(turret.ship() == ship[0] && sea.level.getBlockEntity(chest) != null && turret.shown().contains("LastException"), "does not mind the bedrock: " + turret.shown());
                sea.level.setBlockAndUpdate(pylon, Blocks.AIR.defaultBlockState());
                crouch(player, turret.tether);
            });
            plan.then(3, () -> {
                helper.assertTrue(whole.getAsBoolean(), "does not put it back: " + back.get());
                helper.assertTrue(sea.level.getBlockState(turret.first).isAir() && isGlued(sea, first) && !isGlued(sea, turret.first), "there are two of them");
                helper.assertTrue(ship[0].isRemoved(), "the sub-level is still there");
                List<ItemEntity> items = sea.level.getEntitiesOfClass(ItemEntity.class, new AABB(chest).inflate(4));
                helper.assertTrue(items.stream().anyMatch(item -> item.getItem().is(Items.DIAMOND) && item.getItem().getCount() == 5) && items.stream().anyMatch(item -> item.getItem().is(Items.CHEST)), "the chest is lost: " + items);
                helper.assertTrue(!turret.shown().contains("LastException") && !turret.shown().getBoolean("Held") && turret.tether().calculateStressApplied() == 4, "still holds something: " + turret.shown());
                helper.assertTrue(!sea.level.getBlockState(turret.tether).getValue(BlazeTether.ACTIVE), "its rods are still out");
            });
            plan.then(40, () -> {
                helper.assertTrue(whole.getAsBoolean() && !sea.level.getBlockState(link).getValue(TetherLink.LINKED), "does not stay like that: " + back.get());
                click(player, turret.tether);
            });
            plan.then(20, () -> {
                helper.assertTrue(sea.level.getBlockState(first).isAir() && turret.tether().getUpdateTag(sea.level.registryAccess()).getInt("Bursts") == 2, "only works once");
            });
            sea.run(400, plan::run);
        }

        static void breaks(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 7, 20);
            ServerPlayer player = sea.player(-10, YARD, 6);
            Turret turret = turret(sea, player, CreateTests.Inside.at(sea, 0, 0), Metal.IRON, 64);
            BlockPos before = turret.first;
            double[] high = new double[1];
            java.util.UUID[] soul = new java.util.UUID[1];
            Plan plan = new Plan();
            plan.then(30, () -> {
                turret.find();
                // Whoever comes back later finds it as it was.
                CompoundTag tag = turret.tether().saveWithFullMetadata(sea.level.registryAccess());
                turret.tether().loadWithComponents(tag, sea.level.registryAccess());
            });
            plan.then(20, () -> {
                turret.is("rigid");
                helper.assertTrue(turret.ship() != null && turret.pylon().soul() != null, "forgets it");
                helper.assertTrue(isGlued(sea, turret.first) && !isGlued(sea, before), "leaves the glue behind");
                high[0] = turret.pivot().y;
                sea.level.destroyBlock(turret.tether, true);
            });
            plan.then(5, () -> {
                // It is a sub-level like any other now.
                helper.assertTrue(turret.ship() != null && sea.level.getBlockState(before).isAir(), "is a part of the world again: " + sea.level.getBlockState(before));
                helper.assertTrue(sea.level.getBlockState(turret.first).is(Blocks.REDSTONE_BLOCK) && turret.pylon() != null && turret.pylon().soul() != null && turret.link() != null && isGlued(sea, turret.first), "it falls apart: " + sea.level.getBlockState(turret.first));
                List<ItemEntity> items = sea.level.getEntitiesOfClass(ItemEntity.class, new AABB(before).inflate(6));
                helper.assertTrue(items.size() == 1 && items.getFirst().getItem().is(TetherParts.BLAZE_TETHER_ITEM.get()) && items.getFirst().getItem().has(Content.SOUL.get()), "drops " + items.stream().map(ItemEntity::getItem).toList());
                // The Flicker comes out again as well.
                player.setShiftKeyDown(true);
                PylonTests.useOn(player, items.getFirst().getItem().copy(), CreateTests.Inside.at(sea, -4, 4).below(), Direction.UP);
                player.setShiftKeyDown(false);
                helper.assertTrue(!player.getMainHandItem().has(Content.SOUL.get()) && sea.level.getEntitiesOfClass(io.github.ashrielv.thebrine.entity.Flicker.class, new AABB(before).inflate(12)).size() == 1, "nobody comes out");
            });
            plan.then(25, () -> {
                DevTest.LOG.info("TETHER breaks: the turret has fallen from {} to {}", high[0], turret.pivot().y);
                helper.assertTrue(turret.ship() != null && turret.pivot().y < high[0] - 0.5, "something still holds it: " + turret.pivot().y + " after " + high[0]);
                helper.assertTrue(!sea.level.getBlockState(turret.link).getValue(TetherLink.LINKED) && !turret.fires(), "the link still knows it");
            });
            sea.run(200, plan::run);
        }

        /** The tether is on a raft with a motor. */
        static void aboard(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 8, 40);
            ServerPlayer player = sea.player(-20, YARD, 20);
            BlockPos deck = CreateTests.Inside.at(sea, 0, 0).above(6), base = deck.above();
            PrismPowerTests.Inside.wall(sea, deck.offset(-3, 0, -3), deck.offset(5, 0, 3), Blocks.IRON_BLOCK);
            Turret turret = build(sea, player, base, null, 128);
            turret.lever(Direction.NORTH, true);
            Mob husk = strong(PrismTests.Inside.target(sea, 2.5, -20.5, 400));
            ServerSubLevel[] raft = new ServerSubLevel[1];
            BlockPos[] there = new BlockPos[1];
            boolean[] turns = new boolean[1];
            Plan plan = new Plan();
            plan.then(3, () -> {
                // Before the tether has taken anything, so all of that goes onto the ship as it is.
                BlockPos center = CreateTests.Inside.assemble(sea, deck.offset(-3, 0, -3), deck.offset(5, 2, 3));
                for (BlockPos pos : BlockPos.betweenClosed(center.offset(-10, -10, -10), center.offset(10, 10, 10))) if (sea.level.getBlockEntity(pos) instanceof TetherEntity) there[0] = pos.immutable();
                helper.assertTrue(there[0] != null, "there is no tether on the raft");
                raft[0] = PrismTests.Inside.ship(sea, there[0]);
                // Whatever makes ships takes the glue along, but Sable itself does not.
                for (SuperGlueEntity glue : sea.level.getEntitiesOfClass(SuperGlueEntity.class, new AABB(base.above()))) glue.discard();
                sea.level.addFreshEntity(new SuperGlueEntity(sea.level, new AABB(there[0].above()).expandTowards(1, 0, 0)));
                click(player, there[0]);
            });
            Turret[] up = new Turret[1];
            plan.then(30, () -> {
                up[0] = new Turret(sea, there[0]);
                sea.helper.assertTrue(up[0].tether().soul() != null, "nobody in it any more");
                up[0].find();
                helper.assertTrue(up[0].ship() != null && up[0].ship() != raft[0], "is a part of the raft");
            });
            plan.then(PrismTests.Inside.UP + 100, () -> {
                Vec3 wish = husk.getBoundingBox().getCenter().subtract(up[0].pivot()).normalize();
                DevTest.LOG.info("TETHER aboard: {} points at {}, wanted {}, lost {}, spin {}", up[0].mood(), up[0].aim(), wish, PrismTests.Inside.lost(husk), PrismPowerTests.Inside.middle(raft[0]));
                up[0].is("aimed");
                helper.assertTrue(up[0].aim().dot(wish) > 0.99 && PrismTests.Inside.lost(husk) > 0, "does not hit it");
                turns[0] = true;
            });
            plan.then(60, () -> {
                Vec3 wish = husk.getBoundingBox().getCenter().subtract(up[0].pivot()).normalize();
                double off = up[0].pivot().distanceTo(raft[0].logicalPose().transformPosition(Vec3.atCenterOf(there[0].above())));
                DevTest.LOG.info("TETHER aboard: on a turning raft {} points at {}, wanted {}, {} off its place", up[0].mood(), up[0].aim(), wish, off);
                helper.assertTrue(up[0].aim().dot(wish) > 0.98 && off < 0.2, "does not keep up: " + up[0].aim() + " " + wish + " " + off);
            });
            sea.run(700, tick -> {
                if (raft[0] != null) {
                    dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle handle = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(raft[0]);
                    org.joml.Vector3d spin = handle.getAngularVelocity(new org.joml.Vector3d()).negate();
                    if (turns[0]) spin.add(0, 0.25, 0);
                    handle.addLinearAndAngularVelocity(handle.getLinearVelocity(new org.joml.Vector3d()).negate(), spin);
                }
                return plan.run(tick);
            });
        }

        /** A ship in the air with a fueled zinc prism that points at a cliff. */
        static void anchor(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 9, 36);
            ServerPlayer owner = sea.player(-14, YARD, -24);
            BlockPos base = CreateTests.Inside.at(sea, -8, 0).above(14);
            PrismPowerTests.Inside.hull(sea, owner, Metal.ZINC, base);
            sea.level.setBlockAndUpdate(base, Blocks.REDSTONE_BLOCK.defaultBlockState());
            PrismTests.Inside.fuel(sea, base.east(), "zinc");
            PrismPowerTests.Inside.wall(sea, base.offset(24, -8, -6), base.offset(25, 8, 6), Blocks.STONE);
            BlockPos[] there = new BlockPos[1];
            int[] fuel = new int[1];
            java.util.function.Supplier<ServerSubLevel> home = () -> PrismTests.Inside.ship(sea, there[0]);
            java.util.function.IntSupplier tank = () -> sea.level.getCapability(Capabilities.FluidHandler.BLOCK, there[0], io.github.ashrielv.thebrine.pet.Mount.of(sea.level.getBlockState(there[0])).top().getOpposite()).getFluidInTank(0).getAmount();
            java.util.function.Supplier<io.github.ashrielv.thebrine.compat.Hold> held = () -> ((ZincBeam) PrismTests.Inside.pylon(sea, there[0]).power()).held();
            Vec3[] before = new Vec3[1];
            Plan plan = new Plan();
            plan.then(PrismTests.Inside.UP, () -> {
                there[0] = PrismPowerTests.Inside.launch(sea, base);
                PrismPowerTests.Inside.set(sea, there[0], 8);
                sea.level.setBlockAndUpdate(there[0].east(2).above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                before[0] = Vec3.atCenterOf(base).add(1.5, 0, 0);
                Arrows.watch(home.get());
            });
            plan.then(160, () -> {
                fuel[0] = tank.getAsInt();
                helper.assertTrue(held.get() != null && held.get().isGrounded(), "does not hold on to the wall");
                Vec3 now = PrismPowerTests.Inside.middle(home.get());
                double length = held.get().spot().real(sea.level).distanceTo(SubLevels.outside(sea.level, there[0], Vec3.atCenterOf(there[0]).add(2.5, 0, 0)));
                DevTest.LOG.info("TETHER anchor: the ship has gone {}, {} away from the wall", now.subtract(before[0]), length);
                helper.assertTrue(Math.abs(length - 8) < 0.3, "wrong distance: " + length);
                helper.assertTrue(Math.abs(now.y - before[0].y) < 3 && now.x > before[0].x + 5, "has not pulled itself there: " + now.subtract(before[0]));
                before[0] = now;
            });
            plan.then(100, () -> {
                double mass = home.get().getMassTracker().getMass();
                Vec3 now = PrismPowerTests.Inside.middle(home.get());
                DevTest.LOG.info("TETHER anchor: {} mB in 5 seconds for {} kpg, has moved {}", fuel[0] - tank.getAsInt(), mass, now.distanceTo(before[0]));
                helper.assertTrue(now.distanceTo(before[0]) < 0.2, "drifts: " + now.subtract(before[0]));
                Arrows.expect(sea, "ship on a cliff", home.get(), "propulsion", Vec3.atCenterOf(there[0]).add(2.5, 0, 0), Arrows.weight(home.get()), 0.1);
                helper.assertTrue(Math.abs(fuel[0] - tank.getAsInt() - 5 - mass / 40 * 5) <= 4, "takes " + (fuel[0] - tank.getAsInt()));
                for (BlockPos signal : List.of(there[0].east(2).above())) sea.level.setBlockAndUpdate(signal, Blocks.AIR.defaultBlockState());
            });
            plan.then(30, () -> helper.assertTrue(PrismPowerTests.Inside.middle(home.get()).y < before[0].y - 2, "does not let go"));
            sea.run(600, plan::run);
        }
    }
}
