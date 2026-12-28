package thebrinetest;

import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity.SelectionMode;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.create.ArmPlacement;
import io.github.ashrielv.thebrine.compat.create.TargetMode;
import io.github.ashrielv.thebrine.compat.create.WorkingPylon;
import io.github.ashrielv.thebrine.metal.Couriers;
import io.github.ashrielv.thebrine.metal.HurledRod;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.pet.BlazePylon;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static thebrinetest.MetalTests.around;
import static thebrinetest.Sea.YARD;

/** Blazes that work in their pylons, which needs Create. The molten metals are those of Embers, and Sable has the sub-levels. */
@GameTestHolder("the_brine_create")
@PrefixGameTestTemplate(false)
public final class CreateTests {
    private CreateTests() {
    }

    /** Only its own metal goes in, only from below, and never out again. A sip every five seconds keeps it going, and the cage opens for as long. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void tank(GameTestHelper helper) {
        Inside.tank(helper);
    }

    /** A pump below it, as a player would have it. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void pump(GameTestHelper helper) {
        Inside.pump(helper);
    }

    /** Unpowered it flashes at monsters only, until it is told to go for everything. Never at players. */
    @GameTest(template = "pad", timeoutTicks = 1500)
    public static void platinum(GameTestHelper helper) {
        Inside.platinum(helper);
    }

    /** "All" are also players, but not the one who has put it there, their team, and their pets. */
    @GameTest(template = "pad", timeoutTicks = 1600)
    public static void players(GameTestHelper helper) {
        Inside.players(helper);
    }

    /** The whirl around it, and what is left of those who die in it. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void leadWhirl(GameTestHelper helper) {
        Inside.leadWhirl(helper);
    }

    /** With fuel it finds somebody 60 blocks away, but not behind a wall. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void leadRod(GameTestHelper helper) {
        Inside.leadRod(helper);
    }

    /** The worst that can happen to it: a crowd far away, and nobody in sight. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void leadSearch(GameTestHelper helper) {
        Inside.leadSearch(helper);
    }

    /** Three rods at a time, from all inputs to all outputs, one after the other. Those further away only work with fuel. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void nickel(GameTestHelper helper) {
        Inside.nickel(helper);
    }

    /** All the ways to choose, a full output, and a pylon that breaks while its rods are out. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void nickelModes(GameTestHelper helper) {
        Inside.nickelModes(helper);
    }

    /** A click with a nickel pylon in the hand is about reaching, and the depot keeps what it has. With another blaze in it, it is an ordinary block. */
    @GameTest(template = "pad", timeoutTicks = 100)
    public static void nickelClicks(GameTestHelper helper) {
        Inside.nickelClicks(helper);
    }

    /** Pylons on a sub-level hit those in the world, and one in the world hits somebody on a sub-level. */
    @GameTest(template = "pad", timeoutTicks = 1500)
    public static void subLevels(GameTestHelper helper) {
        Inside.subLevels(helper);
    }

    /** The game goes through all classes with tests in them, also without Create, so nothing above may mention it. */
    private static final class Inside {
        private static Sea sea(GameTestHelper helper, int index, int size) {
            Sea sea = new Sea(helper, index);
            sea.yard(size, 60, 60, 0, 0);
            return sea;
        }

        /** The block on the floor there. */
        private static BlockPos at(Sea sea, int x, int z) {
            return BlockPos.containing(sea.origin.add(x, YARD, z));
        }

        private static BlockPos pylon(Sea sea, ServerPlayer player, Blaze blaze, int x, int z) {
            ItemStack full = MetalTests.use(player, blaze, Content.BLAZE_PYLON_ITEM.get());
            sea.helper.assertTrue(full.has(Content.SOUL.get()), blaze + " did not go in");
            BlockPos pos = at(sea, x, z);
            PylonTests.place(player, full, pos.below());
            sea.helper.assertTrue(working(sea, pos).pylon().soul() != null, "not placed");
            return pos;
        }

        private static BlockPos pylon(Sea sea, ServerPlayer player, Metal metal, int x, int z) {
            return pylon(sea, player, PylonTests.give(player, MetalTests.blaze(sea, metal, x, z)), x, z);
        }

        private static WorkingPylon working(Sea sea, BlockPos pos) {
            return (WorkingPylon) sea.level.getBlockEntity(pos);
        }

        private static Fluid molten(String metal) {
            return BuiltInRegistries.FLUID.getOrCreateTag(TagKey.create(Registries.FLUID, ResourceLocation.fromNamespaceAndPath("c", "molten_" + metal))).stream().map(net.minecraft.core.Holder::value).filter(fluid -> fluid.isSource(fluid.defaultFluidState())).findFirst().orElseThrow();
        }

        private static int fill(Sea sea, BlockPos pos, Fluid fluid, int amount) {
            return sea.level.getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.DOWN).fill(new FluidStack(fluid, amount), IFluidHandler.FluidAction.EXECUTE);
        }

        private static void set(Sea sea, BlockPos pos, Enum<?> option) {
            ((SmartBlockEntity) sea.level.getBlockEntity(pos)).getBehaviour(ScrollValueBehaviour.TYPE).setValue(option.ordinal());
        }

        private static boolean isOpen(Sea sea, BlockPos pos) {
            return sea.level.getBlockState(pos).getValue(BlazePylon.OPEN);
        }

        private static void command(Sea sea, String command) {
            CommandSourceStack source = sea.level.getServer().createCommandSourceStack().withLevel(sea.level).withPosition(sea.origin.add(0, YARD, 0)).withSuppressedOutput();
            sea.level.getServer().getCommands().performPrefixedCommand(source, command);
        }

        // Fuel

        static void tank(GameTestHelper helper) {
            Sea sea = sea(helper, 0, 12);
            ServerPlayer player = sea.player(6, YARD, 6);
            BlockPos lead = pylon(sea, player, Metal.LEAD, 0, 0), gold = pylon(sea, player, Metal.GOLD, 4, 0), plain = pylon(sea, player, PylonTests.give(player, sea.add(EntityType.BLAZE, -4, YARD, 0)), -4, 0), empty = at(sea, 0, 4), roofed = pylon(sea, player, Metal.GOLD, 4, 4);
            PylonTests.place(player, new ItemStack(Content.BLAZE_PYLON_ITEM.get()), empty.below());
            for (Direction side : Direction.values()) if (side != Direction.DOWN) helper.assertTrue(sea.level.getCapability(Capabilities.FluidHandler.BLOCK, lead, side) == null, "takes fluid from " + side);
            helper.assertTrue(fill(sea, lead, Fluids.LAVA, 100) == 0 && fill(sea, lead, molten("gold"), 100) == 0 && fill(sea, plain, molten("lead"), 100) == 0 && fill(sea, empty, Fluids.LAVA, 100) == 0 && fill(sea, gold, Fluids.WATER, 100) == 0, "takes the wrong ones");
            helper.assertTrue(fill(sea, plain, Fluids.LAVA, 5000) == 1000, "does not take 1000 of lava");
            IFluidHandler window = sea.level.getCapability(Capabilities.FluidHandler.BLOCK, plain, null), below = sea.level.getCapability(Capabilities.FluidHandler.BLOCK, plain, Direction.DOWN);
            helper.assertTrue(window.getFluidInTank(0).getAmount() == 1000 && window.getTankCapacity(0) == 1000 && window.drain(100, IFluidHandler.FluidAction.EXECUTE).isEmpty() && below.drain(100, IFluidHandler.FluidAction.EXECUTE).isEmpty(), "something came out");
            sea.level.setBlockAndUpdate(roofed.above(), Blocks.GLASS.defaultBlockState());
            int[] burnt = new int[3], opened = {0, 0};
            sea.run(600, tick -> {
                if (tick == 20) {
                    helper.assertTrue(!isOpen(sea, gold) && !isOpen(sea, roofed) && isOpen(sea, empty) && isOpen(sea, plain), "cages: " + isOpen(sea, gold) + isOpen(sea, roofed) + isOpen(sea, empty) + isOpen(sea, plain));
                    // Two sips and a small one.
                    helper.assertTrue(fill(sea, gold, molten("gold"), 12) == 12 && fill(sea, roofed, molten("gold"), 12) == 12, "does not take gold");
                }
                if (working(sea, gold).pylon().isFueled()) {
                    burnt[0]++;
                    if (isOpen(sea, gold)) opened[0]++;
                }
                if (tick == 30) helper.assertTrue(isOpen(sea, gold), "still shut");
                helper.assertTrue(tick > 300 || !working(sea, roofed).pylon().isFueled(), "burns under a roof");
                if (tick == 300) {
                    DevTest.LOG.info("CREATE 12 mB lasted {} ticks, it was open for {} of them, lava left {}", burnt[0], opened[0], working(sea, plain).fuel().getAmount());
                    helper.assertTrue(burnt[0] >= 238 && burnt[0] <= 242, "burnt for " + burnt[0]);
                    helper.assertTrue(!isOpen(sea, gold) && working(sea, gold).fuel().isEmpty(), "still open");
                    helper.assertTrue(working(sea, roofed).fuel().getAmount() == 12 && !isOpen(sea, roofed), "used up under a roof");
                    helper.assertTrue(working(sea, plain).fuel().getAmount() == 1000 - 15, "lava left " + working(sea, plain).fuel().getAmount());
                    sea.level.setBlockAndUpdate(gold.north(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                    sea.level.removeBlock(roofed.above(), false);
                    // Saved and loaded again.
                    CompoundTag tag = working(sea, plain).saveWithFullMetadata(sea.level.registryAccess());
                    working(sea, plain).loadWithComponents(tag, sea.level.registryAccess());
                    helper.assertTrue(working(sea, plain).fuel().getAmount() == 985, "forgot its lava");
                }
                if (tick == 320) {
                    helper.assertTrue(isOpen(sea, gold), "redstone does not open it");
                    helper.assertTrue(working(sea, roofed).pylon().isFueled(), "does not go on without a roof");
                    sea.level.removeBlock(gold.north(), false);
                    // The wrench of Create takes it along.
                    player.setShiftKeyDown(true);
                    PylonTests.click(player, plain, new ItemStack(AllItems.WRENCH.get()));
                    player.setShiftKeyDown(false);
                    helper.assertTrue(sea.level.getBlockState(plain).isAir() && player.getInventory().items.stream().filter(stack -> stack.has(Content.SOUL.get())).count() == 1, "the wrench does nothing");
                }
                if (tick < 350) return false;
                helper.assertTrue(!isOpen(sea, gold), "wrong at the end");
                return true;
            });
        }

        static void pump(GameTestHelper helper) {
            Sea sea = sea(helper, 1, 12);
            ServerPlayer player = sea.player(6, YARD, 6);
            BlockPos pylon = at(sea, 0, 0), pump = pylon.below(), tank = pump.below();
            ItemStack full = MetalTests.use(player, PylonTests.give(player, sea.add(EntityType.BLAZE, 0, YARD, 0)), Content.BLAZE_PYLON_ITEM.get());
            command(sea, "setblock %d %d %d create:creative_fluid_tank{TankContent:{Fluid:{id:\"minecraft:lava\",amount:1000}}}".formatted(tank.getX(), tank.getY(), tank.getZ()));
            command(sea, "setblock %d %d %d create:mechanical_pump[facing=up]".formatted(pump.getX(), pump.getY(), pump.getZ()));
            command(sea, "setblock %d %d %d create:cogwheel[axis=y]".formatted(pump.getX() + 1, pump.getY(), pump.getZ()));
            command(sea, "setblock %d %d %d create:creative_motor[facing=up]".formatted(tank.getX() + 1, tank.getY(), tank.getZ()));
            PylonTests.place(player, full, pump);
            sea.run(300, tick -> {
                int fuel = working(sea, pylon).fuel().getAmount();
                if (fuel < 300) return false;
                DevTest.LOG.info("CREATE the pump has filled in {} by tick {}", fuel, tick);
                return working(sea, pylon).pylon().isFueled();
            });
        }

        // Platinum

        static void platinum(GameTestHelper helper) {
            Sea sea = sea(helper, 2, 24);
            ServerPlayer player = sea.player(3, YARD, 3);
            BlockPos pos = pylon(sea, player, Metal.PLATINUM, 0, 0);
            Mob cow = sea.still(EntityType.COW, 0, YARD, 5), husk = MetalTests.dummy(sea, 9, 0, 400), far = MetalTests.dummy(sea, -18, 0, 400);
            husk.setNoAi(true);
            far.setNoAi(true);
            float[] at = new float[4];
            int[] first = {0};
            sea.run(1400, tick -> {
                player.setHealth(20);
                if (tick == 300) {
                    at[0] = 400 - husk.getHealth();
                    DevTest.LOG.info("CREATE platinum: {} damage in 300 ticks", at[0]);
                    helper.assertTrue(at[0] > 0 && cow.getHealth() == cow.getMaxHealth() && isOpen(sea, pos), "damage " + at[0] + " cow " + cow.getHealth());
                    fill(sea, pos, molten("platinum"), 1000);
                }
                if (tick == 700) {
                    at[1] = 400 - husk.getHealth() - at[0];
                    DevTest.LOG.info("CREATE platinum: {} damage in 400 ticks with fuel", at[1]);
                    helper.assertTrue(at[1] > at[0] * 2, "fuel makes no difference");
                    helper.assertTrue(cow.getHealth() == cow.getMaxHealth() && far.getHealth() == 400, "hit a cow, or one too far away");
                    set(sea, pos, TargetMode.ALL);
                }
                if (tick > 700 && first[0] == 0 && cow.getHealth() < cow.getMaxHealth()) first[0] = tick;
                helper.assertTrue(player.getHealth() == 20 && sea.level.getEntitiesOfClass(Blaze.class, around(sea)).isEmpty(), "hurts players, or its stand-in is in the world");
                return first[0] > 0;
            });
        }

        /** "All" are also players, but not the one who has put it there, their team, and their pets. Whose blaze it is does not matter. */
        static void players(GameTestHelper helper) {
            Sea sea = sea(helper, 10, 40);
            ServerPlayer placer = sea.player(3, YARD, 3), mate = sea.player(-3, YARD, 3), stranger = sea.player(4, YARD, -4), creative = sea.player(-4, YARD, -4);
            var board = sea.level.getScoreboard();
            for (String name : List.of("pylon_ours", "pylon_theirs")) if (board.getPlayerTeam(name) != null) board.removePlayerTeam(board.getPlayerTeam(name));
            var ours = board.addPlayerTeam("pylon_ours");
            for (ServerPlayer one : List.of(placer, mate)) board.addPlayerToTeam(one.getScoreboardName(), ours);
            Blaze theirs = PylonTests.give(stranger, MetalTests.blaze(sea, Metal.PLATINUM, 0, 0));
            ItemStack platinum = MetalTests.use(stranger, theirs, Content.BLAZE_PYLON_ITEM.get());
            BlockPos head = at(sea, 0, 0), whirl = pylon(sea, placer, Metal.LEAD, 10, -4);
            PylonTests.place(placer, platinum, head.below());
            var wolf = sea.still(EntityType.WOLF, 0, YARD, 5);
            wolf.tame(placer);
            // One after the other, since nobody can be hurt again right after a hit.
            int[] stage = {0};
            sea.run(1500, tick -> {
                creative.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                for (ServerPlayer friend : List.of(placer, mate, creative)) helper.assertTrue(friend.getHealth() == 20, "hurts " + friend.getScoreboardName() + " on tick " + tick);
                helper.assertTrue(wolf.getHealth() == wolf.getMaxHealth(), "hurts a pet of its owner");
                boolean hurt = stranger.getHealth() < 20;
                var server = sea.level.getServer();
                if (tick == 1) server.setPvpAllowed(true);
                if (tick < 200) helper.assertTrue(!hurt, "a player is hostile");
                if (tick == 200) {
                    server.setPvpAllowed(false);
                    for (BlockPos pos : List.of(head, whirl)) set(sea, pos, TargetMode.ALL);
                }
                if (tick < 400) helper.assertTrue(!hurt, "hurts players where they must not fight");
                if (tick == 400) server.setPvpAllowed(true);
                if (tick <= 400) return false;
                var by = hurt && stranger.getLastDamageSource() != null ? stranger.getLastDamageSource().getEntity() : null;
                stranger.setHealth(20);
                boolean lead = by instanceof io.github.ashrielv.thebrine.metal.LeadBlaze;
                if (stage[0] == 0) {
                    helper.assertTrue(!lead, "the whirl hits somebody too far away");
                    if (!(by instanceof io.github.ashrielv.thebrine.metal.PlatinumBlaze)) return false;
                    sea.put(stranger, 10, YARD, -2.4);
                } else if (!lead) {
                    return false;
                } else if (stage[0] == 1) {
                    // Nothing else reaches as far as the rod.
                    sea.put(stranger, 10, YARD, 32);
                    fill(sea, whirl, molten("lead"), 1000);
                }
                DevTest.LOG.info("CREATE players: hit by {} on tick {}", by, tick);
                if (stage[0]++ < 2) return false;
                board.removePlayerTeam(ours);
                server.setPvpAllowed(false);
                return true;
            });
        }

        // Lead

        static void leadWhirl(GameTestHelper helper) {
            Sea sea = sea(helper, 3, 16);
            ServerPlayer player = sea.player(2, YARD, 0);
            BlockPos pos = pylon(sea, player, Metal.LEAD, 0, 0);
            List<Boolean> byPlayer = new ArrayList<>();
            Consumer<LivingDropsEvent> watch = event -> {
                if (event.getEntity().level() == sea.level && event.getEntity().distanceToSqr(sea.origin.add(0, YARD, 0)) < 400) byPlayer.add(event.isRecentlyHit());
            };
            NeoForge.EVENT_BUS.addListener(watch);
            Mob pig = sea.still(EntityType.PIG, 0, YARD, 1.6), husk = sea.still(EntityType.HUSK, 0, YARD, -1.6);
            sea.run(800, tick -> {
                helper.assertTrue(player.getHealth() == 20, "hits players");
                if (husk.isAlive()) {
                    helper.assertTrue(pig.getHealth() == pig.getMaxHealth(), "hits pigs");
                    return false;
                }
                if (byPlayer.isEmpty()) return false;
                if (byPlayer.size() == 1 && isOpen(sea, pos) && pig.isAlive()) set(sea, pos, TargetMode.ALL);
                if (pig.isAlive()) return false;
                if (isOpen(sea, pos)) return false;
                DevTest.LOG.info("CREATE lead: killed both by tick {}, as if by a player: {}", tick, byPlayer);
                NeoForge.EVENT_BUS.unregister(watch);
                helper.assertTrue(byPlayer.size() == 2 && !byPlayer.contains(false), "not as if by a player");
                return true;
            });
        }

        static void leadRod(GameTestHelper helper) {
            Sea sea = sea(helper, 4, 8);
            ServerPlayer player = sea.player(3, YARD, 0);
            BlockPos pos = pylon(sea, player, Metal.LEAD, 0, 0);
            for (int side : new int[]{-1, 1}) for (BlockPos floor : BlockPos.betweenClosed(at(sea, 60 * side - 2, -2).below(), at(sea, 60 * side + 2, 2).below())) sea.level.setBlock(floor, Blocks.STONE.defaultBlockState(), 2);
            Mob husk = MetalTests.dummy(sea, 60, 0, 200), hidden = MetalTests.dummy(sea, -60, 0, 200);
            husk.setNoAi(true);
            hidden.setNoAi(true);
            for (BlockPos wall : BlockPos.betweenClosed(at(sea, -57, -3), at(sea, -57, 3).above(5))) sea.level.setBlock(wall, Blocks.STONE.defaultBlockState(), 2);
            int[] rods = {0, 0};
            sea.run(800, tick -> {
                if (tick == 100) {
                    helper.assertTrue(husk.getHealth() == 200 && !isOpen(sea, pos), "attacks without fuel");
                    fill(sea, pos, molten("lead"), 500);
                }
                int now = sea.level.getEntitiesOfClass(HurledRod.class, around(sea).inflate(60)).size();
                if (now > rods[1]) rods[0] += now - rods[1];
                rods[1] = now;
                helper.assertTrue(hidden.getHealth() == 200, "through a wall");
                if (husk.getHealth() == 200) return false;
                DevTest.LOG.info("CREATE lead: rod {} did {} damage by tick {}, stuck {}", rods[0], 200 - husk.getHealth(), tick, husk.getDeltaMovement());
                return true;
            });
        }

        static void leadSearch(GameTestHelper helper) {
            Sea sea = sea(helper, 9, 8);
            ServerPlayer player = sea.player(6, YARD, 6);
            List<BlockPos> pylons = new ArrayList<>();
            for (int i = 0; i < 10; i++) pylons.add(pylon(sea, player, Metal.LEAD, i % 5 * 3 - 6, i / 5 * 3 - 6));
            for (BlockPos pos : pylons) fill(sea, pos, molten("lead"), 1000);
            for (BlockPos floor : BlockPos.betweenClosed(at(sea, 40, -8).below(), at(sea, 56, 8).below())) sea.level.setBlock(floor, Blocks.STONE.defaultBlockState(), 2);
            for (BlockPos wall : BlockPos.betweenClosed(at(sea, 38, -16).below(4), at(sea, 38, 16).above(10))) sea.level.setBlock(wall, Blocks.STONE.defaultBlockState(), 2);
            for (int i = 0; i < 200; i++) sea.still(EntityType.HUSK, 41 + i % 20 * 0.7, YARD, i / 20 * 1.5 - 7);
            long[] spent = {0};
            sea.run(300, tick -> {
                if (tick < 40) return false;
                // On top of what they do anyway.
                long before = System.nanoTime();
                for (BlockPos pos : pylons) working(sea, pos).pylon().job().work(sea.level, true);
                spent[0] += System.nanoTime() - before;
                if (tick < 240) return false;
                DevTest.LOG.info("CREATE lead: one of them takes {} microseconds per tick to look for 200 mobs behind a wall", spent[0] / 200 / 10 / 1000.0);
                helper.assertTrue(pylons.stream().allMatch(pos -> working(sea, pos).pylon().isFueled()), "no fuel");
                return true;
            });
        }

        // Nickel

        private static void depot(Sea sea, BlockPos pos, ItemStack stack) {
            sea.level.setBlockAndUpdate(pos, BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:depot")).defaultBlockState());
            if (!stack.isEmpty()) items(sea, pos).insertItem(0, stack, false);
        }

        private static IItemHandler items(Sea sea, BlockPos pos) {
            return sea.level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
        }

        private static int count(Sea sea, BlockPos pos, Item item) {
            IItemHandler items = items(sea, pos);
            int count = 0;
            for (int slot = 0; slot < items.getSlots(); slot++) if (items.getStackInSlot(slot).is(item)) count += items.getStackInSlot(slot).getCount();
            return count;
        }

        /** What the clicks of a player come to. */
        private static ArmInteractionPoint point(Sea sea, BlockPos pos, boolean input) {
            ArmInteractionPoint point = ArmInteractionPoint.create(sea.level, pos, sea.level.getBlockState(pos));
            sea.helper.assertTrue(point != null, "no arm could reach into " + sea.level.getBlockState(pos));
            while ((point.getMode() == ArmInteractionPoint.Mode.TAKE) != input) point.cycleMode();
            return point;
        }

        private static int carried(Sea sea, BlockPos pos) {
            Couriers couriers = (Couriers) working(sea, pos).pylon().job();
            int count = 0;
            for (int i = 0; i < Couriers.RODS; i++) count += couriers.rod(i).load().getCount();
            return count;
        }

        static void nickel(GameTestHelper helper) {
            Sea sea = sea(helper, 5, 20);
            ServerPlayer player = sea.player(2, YARD, -6);
            BlockPos pos = pylon(sea, player, Metal.NICKEL, 0, 0);
            List<ArmInteractionPoint> points = new ArrayList<>();
            BlockPos[] in = {at(sea, 3, -2), at(sea, 3, 0), at(sea, 3, 2), at(sea, 12, 0)}, out = {at(sea, -3, -2), at(sea, -3, 0), at(sea, -3, 2), at(sea, -3, 4)};
            Item[] what = {Items.APPLE, Items.BREAD, Items.CARROT, Items.POTATO};
            for (int i = 0; i < 4; i++) {
                depot(sea, in[i], new ItemStack(what[i], 32));
                depot(sea, out[i], ItemStack.EMPTY);
                points.add(point(sea, in[i], true));
                points.add(point(sea, out[i], false));
            }
            ArmPlacement.assign(sea.level, pos, points);
            int[] most = {0}, done = {0, 0};
            sea.run(800, tick -> {
                int[] there = new int[4];
                int total = carried(sea, pos), busy = 0;
                for (int i = 0; i < 4; i++) for (int o = 0; o < 4; o++) there[i] += count(sea, out[o], what[i]);
                for (int i = 0; i < 4; i++) total += there[i] + count(sea, in[i], what[i]);
                helper.assertTrue(total == 128, "there are " + total + " things now");
                Couriers couriers = (Couriers) working(sea, pos).pylon().job();
                for (int i = 0; i < Couriers.RODS; i++) if (!couriers.rod(i).isHome()) busy++;
                most[0] = Math.max(most[0], busy);
                if (done[0] == 0) {
                    if (there[0] + there[1] + there[2] < 96) return false;
                    done[0] = tick;
                    int used = 0;
                    for (BlockPos depot : out) if (!items(sea, depot).getStackInSlot(0).isEmpty()) used++;
                    DevTest.LOG.info("CREATE nickel: near ones done in {} ticks with {} rods, into {} depots", tick, most[0], used);
                    helper.assertTrue(most[0] == 3 && used == 3, "used " + most[0] + " rods and " + used + " depots");
                }
                if (tick == done[0] + 60) {
                    helper.assertTrue(there[3] == 0 && !isOpen(sea, pos) && busy == 0, "reaches too far, or is not at rest");
                    fill(sea, pos, molten("nickel"), 100);
                }
                if (there[3] < 32) return false;
                DevTest.LOG.info("CREATE nickel: the far one took {} ticks", tick - done[0] - 60);
                return true;
            });
        }

        static void nickelModes(GameTestHelper helper) {
            Sea sea = sea(helper, 6, 20);
            ServerPlayer player = sea.player(2, YARD, -6);
            BlockPos pos = pylon(sea, player, Metal.NICKEL, 0, 0), in = at(sea, 3, 0), first = at(sea, -3, 0), second = at(sea, -3, 3), third = at(sea, -3, -3);
            for (BlockPos depot : List.of(in, third)) depot(sea, depot, ItemStack.EMPTY);
            // A depot with something on it takes nothing else, but these do.
            for (BlockPos basin : List.of(first, second)) sea.level.setBlockAndUpdate(basin, BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:basin")).defaultBlockState());
            // It cannot get rid of anything there.
            items(sea, third).insertItem(0, new ItemStack(Items.DIRT, 64), false);
            ArmPlacement.assign(sea.level, pos, List.of(point(sea, in, true), point(sea, first, false), point(sea, second, false), point(sea, third, false)));
            set(sea, pos, SelectionMode.PREFER_FIRST);
            int[] stage = {0, 0};
            sea.run(800, tick -> {
                if (tick == 1) items(sea, in).insertItem(0, new ItemStack(Items.APPLE, 10), false);
                if (stage[0] == 0) {
                    if (count(sea, first, Items.APPLE) == 10) {
                        items(sea, in).insertItem(0, new ItemStack(Items.APPLE, 10), false);
                        stage[0] = 1;
                    }
                    return false;
                }
                if (stage[0] == 1) {
                    if (count(sea, first, Items.APPLE) < 20) return false;
                    helper.assertTrue(count(sea, second, Items.APPLE) == 0, "did not prefer the first");
                    set(sea, pos, SelectionMode.ROUND_ROBIN);
                    items(sea, in).insertItem(0, new ItemStack(Items.APPLE, 10), false);
                    stage[0] = 2;
                    stage[1] = tick;
                    return false;
                }
                if (stage[0] == 2) {
                    if (count(sea, first, Items.APPLE) + count(sea, second, Items.APPLE) < 30) return false;
                    items(sea, in).insertItem(0, new ItemStack(Items.APPLE, 10), false);
                    stage[0] = 3;
                    return false;
                }
                if (stage[0] == 3) {
                    if (count(sea, first, Items.APPLE) + count(sea, second, Items.APPLE) < 40) return false;
                    DevTest.LOG.info("CREATE nickel: in turns {} and {}", count(sea, first, Items.APPLE), count(sea, second, Items.APPLE));
                    helper.assertTrue(count(sea, first, Items.APPLE) == 30 && count(sea, second, Items.APPLE) == 10, "not in turns");
                    items(sea, in).insertItem(0, new ItemStack(Items.APPLE, 7), false);
                    stage[0] = 4;
                    return false;
                }
                if (carried(sea, pos) == 0) {
                    if (stage[0] == 4) return false;
                    List<ItemEntity> dropped = sea.level.getEntitiesOfClass(ItemEntity.class, around(sea), item -> item.getItem().is(Items.APPLE));
                    helper.assertTrue(dropped.stream().mapToInt(item -> item.getItem().getCount()).sum() == 7, "dropped " + dropped);
                    return true;
                }
                // It remembers what it holds, and drops it if it goes.
                CompoundTag tag = working(sea, pos).saveWithFullMetadata(sea.level.registryAccess());
                working(sea, pos).loadWithComponents(tag, sea.level.registryAccess());
                helper.assertTrue(carried(sea, pos) == 7, "forgot what it had");
                Pylon before = working(sea, pos).pylon();
                sea.level.destroyBlock(pos, false);
                helper.assertTrue(before.job() != null, "nobody was at work");
                List<ItemEntity> dropped = sea.level.getEntitiesOfClass(ItemEntity.class, around(sea), item -> item.getItem().is(Items.APPLE));
                helper.assertTrue(dropped.stream().mapToInt(item -> item.getItem().getCount()).sum() == 7, "dropped " + dropped);
                return true;
            });
        }

        static void nickelClicks(GameTestHelper helper) {
            Sea sea = sea(helper, 7, 12);
            ServerPlayer player = sea.player(3, YARD, 0);
            BlockPos depot = at(sea, 0, 0);
            depot(sea, depot, new ItemStack(Items.APPLE, 5));
            ItemStack nickel = MetalTests.use(player, PylonTests.give(player, MetalTests.blaze(sea, Metal.NICKEL, 0, 4)), Content.BLAZE_PYLON_ITEM.get()), lead = MetalTests.use(player, PylonTests.give(player, MetalTests.blaze(sea, Metal.LEAD, 0, 4)), Content.BLAZE_PYLON_ITEM.get());
            PylonTests.place(player, nickel, depot);
            helper.assertTrue(sea.level.getBlockState(depot.above()).isAir() && count(sea, depot, Items.APPLE) == 5 && nickel.getCount() == 1, "placed it, or took the apples: " + sea.level.getBlockState(depot.above()));
            helper.assertTrue(ArmPlacement.isArm(nickel) && !ArmPlacement.isArm(lead) && !ArmPlacement.isArm(new ItemStack(Content.BLAZE_PYLON_ITEM.get())), "takes the wrong ones for arms");
            sea.run(20, tick -> tick > 3);
        }

        // Sub-levels

        /** Returns where the first of these blocks is on its new sub-level. */
        private static BlockPos assemble(Sea sea, BlockPos first, BlockPos last) {
            List<BlockPos> blocks = new ArrayList<>();
            BlockPos.betweenClosed(first, last).forEach(pos -> blocks.add(pos.immutable()));
            try {
                Class<?> box = Class.forName("dev.ryanhcode.sable.companion.math.BoundingBox3i"), bounds = Class.forName("dev.ryanhcode.sable.companion.math.BoundingBox3ic");
                Object sub = Class.forName("dev.ryanhcode.sable.api.SubLevelAssemblyHelper").getMethod("assembleBlocks", net.minecraft.server.level.ServerLevel.class, BlockPos.class, Iterable.class, bounds)
                        .invoke(null, sea.level, first, blocks, box.getConstructor(BlockPos.class, BlockPos.class).newInstance(first, last));
                Object plot = sub.getClass().getMethod("getPlot").invoke(sub);
                return (BlockPos) plot.getClass().getMethod("getCenterBlock").invoke(plot);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        static void subLevels(GameTestHelper helper) {
            helper.assertTrue(ModList.get().isLoaded("sable"), "Sable is missing");
            Sea sea = sea(helper, 8, 28);
            ServerPlayer player = sea.player(0, YARD, 20);
            // One block up, on something that comes along.
            BlockPos[] start = {at(sea, -20, 0), at(sea, 0, 0)};
            Metal[] metals = {Metal.PLATINUM, Metal.LEAD};
            for (int i = 0; i < 2; i++) {
                sea.level.setBlockAndUpdate(start[i], Blocks.STONE.defaultBlockState());
                PylonTests.place(player, MetalTests.use(player, PylonTests.give(player, MetalTests.blaze(sea, metals[i], 0, 18)), Content.BLAZE_PYLON_ITEM.get()), start[i]);
            }
            BlockPos fixed = pylon(sea, player, Metal.PLATINUM, 20, 0), raft = at(sea, 20, -8);
            for (BlockPos pos : BlockPos.betweenClosed(raft.offset(-1, 0, -1), raft.offset(1, 0, 1))) sea.level.setBlockAndUpdate(pos, Blocks.OAK_PLANKS.defaultBlockState());
            List<LivingEntity> victims = new ArrayList<>();
            for (int x : new int[]{-20, 0, 20}) {
                Mob husk = MetalTests.dummy(sea, x, -8, 400);
                husk.setNoAi(x != 20);
                if (x == 20) husk.moveTo(sea.origin.add(20, YARD + 1, -8));
                victims.add(husk);
            }
            BlockPos[] there = new BlockPos[2];
            int[] hit = new int[4];
            sea.run(1400, tick -> {
                if (tick == 3) {
                    for (int i = 0; i < 2; i++) there[i] = assemble(sea, start[i], start[i].above()).above();
                    assemble(sea, raft.offset(-1, 0, -1), raft.offset(1, 0, 1));
                }
                if (tick < 10) return false;
                if (tick == 10) {
                    helper.assertTrue(sea.level.getBlockState(start[0].above()).isAir() && sea.level.getBlockState(raft).isAir(), "still here");
                    for (int i = 0; i < 2; i++) helper.assertTrue(working(sea, there[i]).pylon().soul() != null, "nobody in it any more");
                    fill(sea, there[1], molten("lead"), 500);
                }
                if (tick % 100 == 0) for (int i = 0; i < 3; i++) DevTest.LOG.info("CREATE sub-levels {}: {} at {} health {}", tick, i, sea.offset(victims.get(i)), victims.get(i).getHealth());
                for (int i = 0; i < 3; i++) if (hit[i] == 0 && victims.get(i).getHealth() < 400) hit[i] = tick;
                if (hit[0] * hit[1] * hit[2] == 0) return false;
                // And with everything that they have.
                if (hit[3] == 0) {
                    hit[3] = tick;
                    fill(sea, there[0], molten("platinum"), 500);
                    victims.get(0).setHealth(400);
                }
                if (400 - victims.get(0).getHealth() < 30) return false;
                DevTest.LOG.info("CREATE sub-levels: first hits after {}, {} and {} ticks, and the beam by {}, fixed one at {}", hit[0], hit[1], hit[2], tick, fixed);
                return true;
            });
        }
    }
}
