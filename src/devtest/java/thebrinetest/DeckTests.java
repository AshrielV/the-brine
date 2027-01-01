package thebrinetest;

import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.Bubbles;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.compat.tether.GlassEntity;
import io.github.ashrielv.thebrine.compat.tether.TetherParts;
import io.github.ashrielv.thebrine.deck.BubbleCoreEntity;
import io.github.ashrielv.thebrine.deck.BubblePylon;
import io.github.ashrielv.thebrine.deck.BubblePylonEntity;
import io.github.ashrielv.thebrine.deck.EnchantedBubbleEntity;
import io.github.ashrielv.thebrine.deck.FlickeringHelm;
import io.github.ashrielv.thebrine.deck.Foolglass;
import io.github.ashrielv.thebrine.deck.HelmEntity;
import io.github.ashrielv.thebrine.deck.Undertow;
import io.github.ashrielv.thebrine.entity.Brine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static thebrinetest.Sea.SURFACE;
import static thebrinetest.Sea.YARD;

/** The blocks for ships together with Create and Sable. */
@GameTestHolder("the_brine_tether")
@PrefixGameTestTemplate(false)
public final class DeckTests {
    private DeckTests() {
    }

    /** A tether aims with a glass, above its target if it should. */
    @GameTest(template = "pad", timeoutTicks = 700, batch = "glass")
    public static void foolglassAims(GameTestHelper helper) {
        Inside.glass(helper);
    }

    /** One with a soul sparkling aims ahead of somebody who moves, and with both kinds side by side it also aims above them. */
    @GameTest(template = "pad", timeoutTicks = 900, batch = "glass")
    public static void soulGlassLeads(GameTestHelper helper) {
        Inside.leads(helper);
    }

    /** Two tethers at one helm go where somebody at the helm looks. */
    @GameTest(template = "pad", timeoutTicks = 700, batch = "glass")
    public static void helmSteersTethers(GameTestHelper helper) {
        Inside.helm(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900, batch = "bubbles")
    public static void bubbleIsBuiltOn(GameTestHelper helper) {
        if (ModList.get().isLoaded("sable") && ModList.get().isLoaded("create")) Inside.built(helper);
        else helper.succeed();
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void shipGoesIntoBubble(GameTestHelper helper) {
        Inside.bubble(helper);
    }

    @GameTest(template = "pad")
    public static void wandIsCraftedWithBrass(GameTestHelper helper) {
        PylonDeckTests.wand(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 700, batch = "bubbles")
    public static void bubbleLiftsShips(GameTestHelper helper) {
        Inside.lift(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 500, batch = "bubbles")
    public static void bubblePylonWaitsOnShips(GameTestHelper helper) {
        Inside.overboard(helper);
    }

    private static final class Inside {
        private static ServerSubLevel assemble(Sea sea, BlockPos first, BlockPos last) {
            List<BlockPos> blocks = new ArrayList<>();
            BlockPos.betweenClosed(first, last).forEach(pos -> blocks.add(pos.immutable()));
            return SubLevelAssemblyHelper.assembleBlocks(sea.level, first, blocks, new BoundingBox3i(first, last));
        }

        private static float elevation(TetherTests.Inside.Turret turret) {
            Vec3 aim = turret.aim();
            return (float) (Mth.atan2(aim.y, aim.horizontalDistance()) * Mth.RAD_TO_DEG);
        }

        static void glass(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 57, 20);
            ServerPlayer player = sea.player(-8, YARD, 6);
            BlockPos tether = CreateTests.Inside.at(sea, 0, 0);
            TetherTests.Inside.Turret turret = TetherTests.Inside.build(sea, player, tether, null, 64);
            // The glass goes where the prism has been, and there is no pylon at all.
            sea.level.setBlockAndUpdate(turret.link, Blocks.AIR.defaultBlockState());
            for (int i = 3; i >= 1; i--) sea.level.setBlockAndUpdate(turret.first.east(i), Blocks.AIR.defaultBlockState());
            ItemStack link = new ItemStack(TetherParts.TETHER_LINK_ITEM.get());
            PylonTests.useOn(player, link, tether, Direction.NORTH);
            link = player.getMainHandItem();
            BlockPos glass = turret.first.east();
            PylonTests.useOn(player, MetalTests.use(player, sea.add(Content.SPARKLING.get(), -4, YARD, 4), Content.FOOLGLASS_ITEM.get()), turret.first, Direction.EAST);
            helper.assertTrue(sea.level.getBlockState(glass).is(Content.FOOLGLASS.get()) && sea.level.getBlockState(glass).getValue(Foolglass.FACING) == Direction.EAST, "no glass there: " + sea.level.getBlockState(glass));
            PylonTests.useOn(player, link, glass, Direction.NORTH);
            helper.assertTrue(sea.level.getBlockState(glass.north()).is(TetherParts.TETHER_LINK.get()), "no link on the glass: " + sea.level.getBlockState(glass.north()));
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            turret.link = glass.north();
            Mob target = PrismTests.Inside.still(PrismTests.Inside.target(sea, 12.5, 0.5, 400));
            TetherTests.Inside.click(player, tether);
            Plan plan = new Plan();
            plan.then(20, () -> {
                turret.find();
                turret.lever(Direction.EAST, true);
            });
            plan.then(100, () -> {
                DevTest.LOG.info("DECK glass: {}, {} degrees up, fires {}", turret.mood(), elevation(turret), turret.fires());
                turret.is("aimed");
                helper.assertTrue(turret.fires() && Math.abs(elevation(turret)) < 12, "points " + elevation(turret) + " degrees up");
                ((GlassEntity) sea.level.getBlockEntity(turret.first.east())).choose(30);
            });
            float[] flat = new float[1];
            plan.then(60, () -> {
                DevTest.LOG.info("DECK glass with 30: {}, {} degrees up, fires {}", turret.mood(), elevation(turret), turret.fires());
                helper.assertTrue(turret.fires() && Math.abs(elevation(turret) - 30) < 12, "points " + elevation(turret) + " degrees up");
                flat[0] = elevation(turret);
                target.discard();
            });
            sea.run(600, plan::run);
        }

        private static float yaw(Vec3 way) {
            return (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG);
        }

        static void leads(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 67, 24);
            ServerPlayer player = sea.player(-8, YARD, 6);
            BlockPos tether = CreateTests.Inside.at(sea, 0, 0);
            TetherTests.Inside.Turret turret = TetherTests.Inside.build(sea, player, tether, null, 64);
            sea.level.setBlockAndUpdate(turret.link, Blocks.AIR.defaultBlockState());
            for (int i = 3; i >= 1; i--) sea.level.setBlockAndUpdate(turret.first.east(i), Blocks.AIR.defaultBlockState());
            PylonTests.useOn(player, new ItemStack(TetherParts.TETHER_LINK_ITEM.get()), tether, Direction.NORTH);
            ItemStack link = player.getMainHandItem();
            BlockPos glass = turret.first.east();
            PylonTests.useOn(player, MetalTests.use(player, sea.add(Content.SOUL_SPARKLING.get(), -4, YARD, 4), Content.FOOLGLASS_ITEM.get()), turret.first, Direction.EAST);
            helper.assertTrue(sea.level.getBlockEntity(glass) instanceof GlassEntity.Speed, "no soul glass: " + sea.level.getBlockState(glass));
            // The other one is above it, on top of the same block.
            sea.level.setBlockAndUpdate(turret.first.above(), Blocks.IRON_BLOCK.defaultBlockState());
            sea.put(player, 3, YARD, 4);
            PylonTests.useOn(player, MetalTests.use(player, sea.add(Content.SPARKLING.get(), 2, YARD, 4), Content.FOOLGLASS_ITEM.get()), turret.first.above(), Direction.EAST);
            helper.assertTrue(sea.level.getBlockEntity(glass.above()) instanceof GlassEntity.Arc, "no glass: " + sea.level.getBlockState(glass.above()));
            PylonTests.useOn(player, link, glass, Direction.NORTH);
            helper.assertTrue(sea.level.getBlockState(glass.north()).is(TetherParts.TETHER_LINK.get()), "no link: " + sea.level.getBlockState(glass.north()));
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            sea.put(player, -8, YARD, 6);
            turret.link = glass.north();
            Mob target = PrismTests.Inside.still(PrismTests.Inside.target(sea, 16.5, 0.5, 400));
            target.setNoGravity(true);
            sea.level.addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(sea.level, new net.minecraft.world.phys.AABB(turret.first).expandTowards(1, 1, 0)));
            TetherTests.Inside.click(player, tether);
            // It goes back and forth, 3 blocks in a second.
            double pace = 0.15;
            double[] sum = new double[2];
            int[] count = new int[1];
            int[] phase = new int[1];
            int period = 120;
            sea.run(800, tick -> {
                int part = tick % (2 * period);
                double z = -9 + pace * (part < period ? part : 2 * period - part) + 0.5;
                target.setPos(sea.origin.add(16.5, YARD, z));
                if (tick == 20) {
                    turret.find();
                    turret.lever(Direction.EAST, true);
                }
                // There is a block of redstone behind it.
                if (tick == 2 * period) ((GlassEntity) sea.level.getBlockEntity(turret.first.east())).choose(40);
                if (tick == 4 * period) io.github.ashrielv.thebrine.api.ArcGlass.at(sea.level, turret.first.east().above()).setArc(25);
                if (tick < 50) return false;
                // How much further along it points than where the target is, while that keeps going.
                if (part % period > 50 && part % period < period - 8) {
                    Vec3 aim = turret.aim();
                    double along = aim.z / aim.x * 15.5 - (z - 0.5);
                    sum[0] += part < period ? along : -along;
                    sum[1] += elevation(turret);
                    count[0]++;
                }
                if (tick % (2 * period) != 2 * period - 1) return false;
                double ahead = sum[0] / count[0], up = sum[1] / count[0];
                DevTest.LOG.info("DECK glass {}: {} blocks ahead, {} degrees up", phase[0], ahead, up);
                sum[0] = sum[1] = count[0] = 0;
                // Set to nothing, it does not lead. With 40 blocks in a second, the shot takes about 8 ticks.
                if (phase[0] == 0) helper.assertTrue(Math.abs(ahead) < 0.6, "leads without a velocity: " + ahead);
                else helper.assertTrue(ahead > 0.7 && ahead < 2.2, "ahead by " + ahead);
                helper.assertTrue(Math.abs(up - (phase[0] == 2 ? 25 : 0)) < 12, "up by " + up);
                if (++phase[0] < 3) return false;
                net.minecraft.nbt.CompoundTag told = sea.level.getBlockEntity(turret.first.east().north()).getUpdateTag(sea.level.registryAccess());
                helper.assertTrue(told.getFloat("Arc") == 25 && told.getFloat("Speed") == 40, "the link says " + told);
                return true;
            });
        }

        static void helm(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 58, 24);
            ServerPlayer player = sea.player(-8, YARD, 8);
            TetherTests.Inside.Turret[] turrets = {TetherTests.Inside.build(sea, player, CreateTests.Inside.at(sea, 0, 0), null, 64), TetherTests.Inside.build(sea, player, CreateTests.Inside.at(sea, 0, -9), null, 64)};
            BlockPos floor = CreateTests.Inside.at(sea, -8, 5).below(), helm = floor.above();
            PylonTests.useOn(player, MetalTests.use(player, sea.add(Content.FLICKER.get(), -6, YARD, 8), Content.FLICKERING_HELM_ITEM.get()), floor, Direction.UP);
            for (TetherTests.Inside.Turret turret : turrets) {
                PylonTests.useOn(player, new ItemStack(TetherParts.TETHER_LINK_ITEM.get()), helm, Direction.UP);
                ItemStack link = player.getMainHandItem();
                helper.assertTrue(link.has(TetherParts.HELM.get()), "is not tuned to the helm: " + link);
                PylonTests.useOn(player, link, turret.tether, Direction.NORTH);
                helper.assertTrue(sea.level.getBlockState(turret.tether.north()).is(TetherParts.TETHER_LINK.get()), "no link on the tether: " + sea.level.getBlockState(turret.tether.north()));
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                TetherTests.Inside.click(player, turret.tether);
            }
            HelmEntity wheel = (HelmEntity) sea.level.getBlockEntity(helm);
            Plan plan = new Plan();
            plan.then(20, () -> {
                for (TetherTests.Inside.Turret turret : turrets) turret.find();
                player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, sea.origin.add(3, YARD + 3, -40));
                TetherTests.Inside.click(player, helm);
                helper.assertTrue(wheel.pilot(sea.level) == player, "nobody steers");
            });
            plan.then(120, () -> {
                for (TetherTests.Inside.Turret turret : turrets) {
                    DevTest.LOG.info("DECK helm: {} at {}", turret.mood(), turret.aim());
                    turret.is("steered");
                    helper.assertTrue(turret.aim().normalize().z < -0.8, "points to " + turret.aim());
                }
                helper.assertTrue(sea.level.getBlockState(helm).getValue(FlickeringHelm.RAISED), "the cage is still down");
                // Something above it ends that.
                sea.level.setBlockAndUpdate(helm.above(), Blocks.STONE.defaultBlockState());
            });
            plan.then(5, () -> {
                helper.assertTrue(wheel.pilot(sea.level) == null && !sea.level.getBlockState(helm).getValue(FlickeringHelm.RAISED), "works below a block");
                TetherTests.Inside.click(player, helm);
                helper.assertTrue(wheel.pilot(sea.level) == null, "can be steered below a block");
            });
            sea.run(600, plan::run);
        }

        /** A raft with a core that has a brine and water in it, and a lever. Returns where the core is then. */
        private static BlockPos raft(Sea sea, ServerPlayer player, BlockPos deck, int half) {
            PrismPowerTests.Inside.wall(sea, deck.offset(-half, 0, -half), deck.offset(half, 0, half), Blocks.OAK_PLANKS);
            BlockPos core = deck.above();
            Brine brine = sea.brine(player.getX() - sea.origin.x + 1, player.getY() - sea.origin.y, player.getZ() - sea.origin.z);
            ItemStack full = MetalTests.use(player, brine, Content.BUBBLE_CORE_ITEM.get());
            sea.helper.assertTrue(full.has(Content.SOUL.get()), "no brine in there: " + full);
            PylonTests.useOn(player, full, deck, Direction.UP);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            sea.helper.assertTrue(sea.level.getBlockEntity(core) instanceof BubbleCoreEntity, "no core there: " + sea.level.getBlockState(core));
            var tank = sea.level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK, core, Direction.NORTH);
            tank.fill(new FluidStack(Fluids.LAVA, 1000), IFluidHandler.FluidAction.EXECUTE);
            sea.helper.assertTrue(tank.getFluidInTank(0).isEmpty(), "takes lava");
            tank.fill(new FluidStack(Fluids.WATER, 40000), IFluidHandler.FluidAction.EXECUTE);
            sea.level.setBlockAndUpdate(core.east(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            return core;
        }

        private static BlockPos find(Sea sea, ServerSubLevel ship, net.minecraft.world.level.block.Block block) {
            var box = ship.getPlot().getBoundingBox();
            return BlockPos.betweenClosedStream(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()).filter(pos -> sea.level.getBlockState(pos).is(block)).map(BlockPos::immutable).findFirst().orElseThrow();
        }

        private static ServerSubLevel bubbleOf(Sea sea) {
            for (ServerSubLevel one : SubLevelContainer.getContainer(sea.level).getAllSubLevels()) {
                if (one.isRemoved() || one.logicalPose().position().distance(sea.origin.x, sea.origin.y + YARD, sea.origin.z) > 30) continue;
                var box = one.getPlot().getBoundingBox();
                if (BlockPos.betweenClosedStream(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()).anyMatch(pos -> sea.level.getBlockState(pos).is(Content.ENCHANTED_BUBBLE.get()))) return one;
            }
            return null;
        }

        /** Blocks stay on it and keep it closed. If it goes somewhere else with them, the ship in it goes along. */
        static void built(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 64, 24);
            ServerPlayer player = sea.player(-12, YARD, 0);
            BlockPos deck = CreateTests.Inside.at(sea, 0, 0).above(4), world = CreateTests.Inside.at(sea, 0, 0).above(12);
            raft(sea, player, deck, 3);
            ServerSubLevel ship = assemble(sea, deck.offset(-3, 0, -3), deck.offset(3, 1, 3));
            UUID id = ship.getUniqueId();
            ItemStack wand = new ItemStack(Content.SEAFARERS_WAND.get());
            BlockPos[] bubble = new BlockPos[1];
            double[] mass = new double[1];
            Plan plan = new Plan();
            plan.then(20, () -> PylonTests.useOn(player, wand, find(sea, ship, Content.BUBBLE_CORE.get()), Direction.UP));
            plan.then(40, () -> {
                ServerSubLevel own = bubbleOf(sea);
                helper.assertTrue(own != null, "there is no bubble");
                bubble[0] = find(sea, own, Content.ENCHANTED_BUBBLE.get());
                mass[0] = own.getMassTracker().getMass();
                player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                ItemStack stones = new ItemStack(Items.STONE, 5);
                PylonTests.useOn(player, stones, bubble[0], Direction.UP);
                helper.assertTrue(sea.level.getBlockState(bubble[0].above()).is(Blocks.STONE) && stones.getCount() == 4, "no stone on it, and " + stones + " left");
                PylonTests.useOn(player, stones, bubble[0].above(), Direction.UP);
                helper.assertTrue(sea.level.getBlockState(bubble[0].above(2)).is(Blocks.STONE) && stones.getCount() == 3, "no second stone, and " + stones + " left");
            });
            if (ModList.get().isLoaded("simulated")) Assembler.refuses(sea, plan, bubble, CreateTests.Inside.at(sea, 14, 14).above());
            plan.then(10, () -> {
                PylonTests.useOn(player, wand, bubble[0], Direction.NORTH);
                helper.assertTrue(bubbleOf(sea) != null && SubLevelContainer.getContainer(sea.level).getSubLevel(id) == null, "pops with stones on it");
                // The two parts of it go separate ways.
                sea.level.destroyBlock(bubble[0].above(), false);
            });
            plan.then(20, () -> {
                ServerSubLevel own = bubbleOf(sea);
                helper.assertTrue(own != null, "the bubble is gone");
                double now = own.getMassTracker().getMass();
                helper.assertTrue(Math.abs(now - mass[0]) < 0.01 * mass[0], "weighs " + now + " instead of " + mass[0]);
                BlockPos from = find(sea, own, Content.ENCHANTED_BUBBLE.get());
                dev.ryanhcode.sable.api.SubLevelAssemblyHelper.moveBlocks(sea.level, new dev.ryanhcode.sable.api.SubLevelAssemblyHelper.AssemblyTransform(from, world, 0, net.minecraft.world.level.block.Rotation.NONE, sea.level), List.of(from));
            });
            plan.then(10, () -> {
                helper.assertTrue(sea.level.getBlockState(world).is(Content.ENCHANTED_BUBBLE.get()), "is not in the world");
                PylonTests.useOn(player, wand, world, Direction.UP);
                helper.assertTrue(SubLevelContainer.getContainer(sea.level).getSubLevel(id) != null && sea.level.getBlockState(world).isAir(), "the ship does not come back out of the world");
            });
            sea.run(400, plan::run);
        }

        /** Only ever loaded together with Create: Simulated. */
        private static final class Assembler {
            static void refuses(Sea sea, Plan plan, BlockPos[] bubble, BlockPos other) {
                var block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("simulated", "physics_assembler"));
                ServerSubLevel[] plain = new ServerSubLevel[1];
                plan.then(5, () -> {
                    sea.level.setBlockAndUpdate(bubble[0].north(), block.defaultBlockState());
                    ((dev.simulated_team.simulated.content.blocks.physics_assembler.PhysicsAssemblerBlockEntity) sea.level.getBlockEntity(bubble[0].north())).assembleOrDisassemble();
                    sea.level.setBlockAndUpdate(other, Blocks.STONE.defaultBlockState());
                    plain[0] = assemble(sea, other, other);
                });
                plan.then(60, () -> {
                    var entity = (dev.simulated_team.simulated.content.blocks.physics_assembler.PhysicsAssemblerBlockEntity) sea.level.getBlockEntity(bubble[0].north());
                    sea.helper.assertTrue(entity != null && entity.getLastAssemblyException() != null && entity.getLastAssemblyException().component.getString().contains("Enchanted Bubble"), "the assembler does not refuse: " + (entity == null ? null : entity.getLastAssemblyException()));
                    ServerSubLevel own = bubbleOf(sea);
                    dev.simulated_team.simulated.util.SimAssemblyHelper.disassembleSubLevel(sea.level, own, bubble[0], other.above(5), net.minecraft.world.level.block.Rotation.NONE, false);
                    sea.helper.assertTrue(sea.level.getBlockState(bubble[0]).is(Content.ENCHANTED_BUBBLE.get()) && sea.level.getBlockState(other.above(5)).isAir(), "something else takes it apart");
                    // Others are none of its business.
                    dev.simulated_team.simulated.util.SimAssemblyHelper.disassembleSubLevel(sea.level, plain[0], find(sea, plain[0], Blocks.STONE), other.above(5), net.minecraft.world.level.block.Rotation.NONE, false);
                    sea.helper.assertTrue(sea.level.getBlockState(other.above(5)).is(Blocks.STONE), "nothing at all comes apart any more");
                    sea.level.removeBlock(bubble[0].north(), false);
                });
            }
        }

        static void bubble(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 59, 24);
            ServerPlayer player = sea.player(-12, YARD, 0);
            BlockPos deck = CreateTests.Inside.at(sea, 0, 0).above(4), chest = deck.offset(2, 1, 2);
            raft(sea, player, deck, 3);
            sea.level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
            ((net.minecraft.world.level.block.entity.ChestBlockEntity) sea.level.getBlockEntity(chest)).setItem(3, new ItemStack(Items.DIAMOND, 7));
            sea.level.setBlockAndUpdate(deck.offset(-2, 1, -2), Blocks.STONE.defaultBlockState());
            ServerSubLevel[] ship = {assemble(sea, deck.offset(-3, 0, -3), deck.offset(3, 1, 3)), null, null};
            ship[0].setName("Old Mackerel");
            UUID id = ship[0].getUniqueId();
            ItemStack wand = new ItemStack(Content.SEAFARERS_WAND.get());
            net.minecraft.world.entity.decoration.ItemFrame frame = new net.minecraft.world.entity.decoration.ItemFrame(sea.level, find(sea, ship[0], Blocks.STONE).north(), Direction.NORTH);
            sea.level.addFreshEntity(frame);
            double[] mass = new double[1];
            BlockPos[] bubble = new BlockPos[1];
            java.util.Map<String, Integer> heard = new java.util.TreeMap<>();
            java.util.function.Consumer<net.neoforged.neoforge.event.PlayLevelSoundEvent.AtPosition> ear = event -> {
                if (event.getSound() != null && event.getLevel() == sea.level && event.getPosition().distanceTo(Vec3.atCenterOf(deck)) < 30 && event.getSound().getRegisteredName().contains("enchanted_bubble")) heard.merge(event.getSound().getRegisteredName().replaceAll(".*\\.", ""), 1, Integer::sum);
            };
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(ear);
            Plan plan = new Plan();
            plan.then(20, () -> {
                BlockPos core = find(sea, ship[0], Content.BUBBLE_CORE.get());
                BubbleCoreEntity entity = (BubbleCoreEntity) sea.level.getBlockEntity(core);
                helper.assertTrue(entity.isRunning() && entity.bubble() != null && entity.bubble().box().getXsize() == 9 && entity.bubble().box().getYsize() == 9, "no bubble: " + entity.bubble());
                Vec3 real = SubLevels.outside(sea.level, core, core.above(2).getCenter());
                helper.assertTrue(Bubbles.isInside(sea.level, real) && !Bubbles.isInside(sea.level, real.add(0, 9, 0)) && Bubbles.isAround(id), "the bubble is somewhere else");
                mass[0] = ship[0].getMassTracker().getMass();
                PylonTests.useOn(player, wand, core, Direction.UP);
                helper.assertTrue(entity.isClosing() && player.getMainHandItem().getDamageValue() == 1, "does not close: " + player.getMainHandItem());
            });
            plan.then(40, () -> {
                ServerSubLevelContainer container = SubLevelContainer.getContainer(sea.level);
                helper.assertTrue(ship[0].isRemoved() || container.getSubLevel(id) == null, "the ship is still there");
                for (ServerSubLevel one : container.getAllSubLevels()) if (sea.level.getBlockState(one.getPlot().getCenterBlock()).is(Content.ENCHANTED_BUBBLE.get()) && one.logicalPose().position().distance(sea.origin.x, sea.origin.y + YARD, sea.origin.z) < 30) ship[1] = one;
                helper.assertTrue(ship[1] != null, "there is no bubble");
                bubble[0] = ship[1].getPlot().getCenterBlock();
                double now = ship[1].getMassTracker().getMass();
                DevTest.LOG.info("DECK bubble: mass {} of {}, at {}", now, mass[0], ship[1].logicalPose().position());
                helper.assertTrue(Math.abs(now - mass[0] / 100) < mass[0] / 1000, "weighs " + now + " of " + mass[0]);
                EnchantedBubbleEntity entity = (EnchantedBubbleEntity) sea.level.getBlockEntity(bubble[0]);
                helper.assertTrue(entity.name().equals("Old Mackerel") && !entity.getUpdateTag(sea.level.registryAccess()).contains("Cargo"), "is called " + entity.name());
                // Nothing breaks it.
                player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                player.gameMode.destroyBlock(bubble[0]);
                player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                Vec3 real = SubLevels.outside(sea.level, bubble[0], bubble[0].getCenter());
                sea.level.explode(null, real.x, real.y + 1.2, real.z, 6, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
                helper.assertTrue(sea.level.getBlockState(bubble[0]).is(Content.ENCHANTED_BUBBLE.get()), "is broken");
                helper.assertTrue(entity.getUpdateTag(sea.level.registryAccess()).getInt("Count") > 0, "no ripples");
                // It turns while it is there, which must not matter.
                dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship[1]).addLinearAndAngularVelocity(new org.joml.Vector3d(), new org.joml.Vector3d(5, 2, 0));
                // Nobody else gets the place of the ship.
                sea.level.setBlockAndUpdate(CreateTests.Inside.at(sea, 14, 14), Blocks.STONE.defaultBlockState());
                ship[2] = assemble(sea, CreateTests.Inside.at(sea, 14, 14), CreateTests.Inside.at(sea, 14, 14));
            });
            BlockPos[] cage = new BlockPos[1];
            plan.then(60, () -> {
                DevTest.LOG.info("DECK bubble sounds: {}", heard);
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(ear);
                helper.assertTrue(heard.containsKey("hit") && heard.containsKey("impact") && heard.getOrDefault("impact", 0) < 12, "sounds like " + heard);
                BlockPos real = BlockPos.containing(SubLevels.outside(sea.level, bubble[0], bubble[0].getCenter()));
                cage[0] = real;
                for (BlockPos pos : BlockPos.betweenClosed(real.offset(-2, 0, -2), real.offset(2, 12, 2))) if (Math.abs(pos.getX() - real.getX()) == 2 || Math.abs(pos.getZ() - real.getZ()) == 2) sea.level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
                PylonTests.useOn(player, wand, bubble[0], Direction.UP);
                helper.assertTrue(SubLevelContainer.getContainer(sea.level).getSubLevel(id) == null && !ship[1].isRemoved(), "opens without any room");
                for (BlockPos pos : BlockPos.betweenClosed(real.offset(-2, 0, -2), real.offset(2, 12, 2))) if (Math.abs(pos.getX() - real.getX()) == 2 || Math.abs(pos.getZ() - real.getZ()) == 2) sea.level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
                int damage = player.getMainHandItem().getDamageValue();
                PylonTests.useOn(player, wand, bubble[0], Direction.UP);
                ServerSubLevel back = SubLevelContainer.getContainer(sea.level).getSubLevel(id) instanceof ServerSubLevel one ? one : null;
                helper.assertTrue(back != null, "the ship does not come back");
                helper.assertTrue(damage == player.getMainHandItem().getDamageValue(), "uses up the wand");
                ship[0] = back;
                helper.assertTrue(Math.abs(back.logicalPose().orientation().w()) > 0.995 && "Old Mackerel".equals(back.getName()), "is turned: " + back.logicalPose().orientation() + " " + back.getName());
            });
            plan.then(15, () -> {
                helper.assertTrue(((net.minecraft.world.level.block.entity.ChestBlockEntity) sea.level.getBlockEntity(find(sea, ship[0], Blocks.CHEST))).getItem(3).getCount() == 7, "the chest is empty");
                helper.assertTrue(sea.level.getBlockState(bubble[0]).isAir(), "the bubble is still there");
                BlockPos stone = find(sea, ship[0], Blocks.STONE);
                helper.assertTrue(sea.level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class, new AABB(stone).inflate(1)).size() == 1, "the item frame is gone");
                helper.assertTrue(((BubbleCoreEntity) sea.level.getBlockEntity(find(sea, ship[0], Content.BUBBLE_CORE.get()))).isRunning(), "does not run any more");
                helper.assertTrue(Math.abs(ship[0].getMassTracker().getMass() - mass[0]) < 0.01 * mass[0], "weighs something else");
            });
            sea.run(700, plan::run);
        }

        /** Thick Air and Create: Deep Seas, if they are there. */
        private static void neighbors(GameTestHelper helper, ServerLevel level, Vec3 inside) {
            try {
                if (net.neoforged.fml.ModList.get().isLoaded("thick_air")) {
                    var quality = Class.forName("com.leclowndu93150.thick_air.api.AirQualityHelper").getMethod("getAirQualityAtLocation", net.minecraft.world.level.Level.class, Vec3.class);
                    Object in = quality.invoke(null, level, inside), out = quality.invoke(null, level, inside.add(40, 0, 0));
                    DevTest.LOG.info("DECK air inside {}, outside {}", in, out);
                    helper.assertTrue(((Enum<?>) in).name().equals("GREEN") && in != out, "the air is " + in + " and outside " + out);
                }
                if (net.neoforged.fml.ModList.get().isLoaded("create_submarine")) {
                    var methods = java.util.Arrays.stream(Class.forName("com.maxenonyme.createsubmarine.submarine.system.SubmarinePressureSystem").getDeclaredMethods()).map(java.lang.reflect.Method::getName).filter(name -> name.contains("theBrine$")).toList();
                    DevTest.LOG.info("DECK pressure {}", methods);
                    helper.assertTrue(!methods.isEmpty(), "pressure does not know about bubbles");
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        static void lift(GameTestHelper helper) {
            Sea sea = new Sea(helper, 60);
            ServerPlayer player = sea.player(-14, YARD, 0);
            BlockPos deck = BlockPos.containing(sea.origin).above(-6);
            BlockPos core = raft(sea, player, deck, 2);
            sea.level.setBlockAndUpdate(core.east(), Blocks.IRON_BLOCK.defaultBlockState());
            ServerSubLevel ship = assemble(sea, deck.offset(-2, 0, -2), deck.offset(2, 1, 2));
            double[] y = new double[3];
            Plan plan = new Plan();
            plan.then(20, () -> {
                y[0] = ship.logicalPose().position().y();
                sea.level.setBlockAndUpdate(find(sea, ship, Blocks.IRON_BLOCK), Blocks.REDSTONE_BLOCK.defaultBlockState());
            });
            plan.then(12, () -> {
                BlockPos there = find(sea, ship, Content.BUBBLE_CORE.get());
                player.setPos(SubLevels.outside(sea.level, there, there.above(2).getBottomCenter()));
                player.baseTick();
                helper.assertTrue(!player.isInWater() && !player.isUnderWater(), "is still in the water");
                neighbors(helper, sea.level, SubLevels.outside(sea.level, there, Vec3.atCenterOf(there.above())));
                y[1] = ship.logicalPose().position().y();
            });
            plan.then(200, () -> {
                y[2] = ship.logicalPose().position().y();
                BubbleCoreEntity entity = (BubbleCoreEntity) sea.level.getBlockEntity(find(sea, ship, Content.BUBBLE_CORE.get()));
                DevTest.LOG.info("DECK lift: from {} over {} to {}, water {}", y[0], y[1], y[2], entity.tank().getFluidAmount());
                helper.assertTrue(y[2] > y[0] + 15 && y[2] < SURFACE + 8, "is at " + y[2]);
                helper.assertTrue(Math.abs(40000 - 212 * 50 - entity.tank().getFluidAmount()) < 600, "has used " + (40000 - entity.tank().getFluidAmount()));
            });
            sea.run(400, plan::run);
        }

        static void overboard(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 61, 20);
            BlockPos deck = CreateTests.Inside.at(sea, 0, 0).above(12);
            PrismPowerTests.Inside.wall(sea, deck.offset(-3, 0, -3), deck.offset(3, 0, 3), Blocks.OAK_PLANKS);
            sea.level.setBlockAndUpdate(deck.above(), Content.BUBBLE_PYLON.get().defaultBlockState().setValue(BubblePylon.WATERLOGGED, true));
            ServerSubLevel ship = assemble(sea, deck.offset(-3, 0, -3), deck.offset(3, 1, 3));
            BlockPos pylon = find(sea, ship, Content.BUBBLE_PYLON.get());
            ServerPlayer player = Sea.join(sea.level, "sailor");
            Vector3d speed = new Vector3d();
            boolean[] flies = {true}, falls = new boolean[1], fetched = new boolean[1];
            double[] out = {1.5, 0, -1};
            Plan plan = new Plan();
            plan.then(5, () -> {
                PylonTests.useOn(player, ItemStack.EMPTY, pylon, Direction.NORTH);
                for (int i = 0; i < 12; i++) PylonTests.useOn(player, new ItemStack(Items.TRIDENT), pylon, Direction.NORTH);
                helper.assertTrue(player.getUUID().equals(((BubblePylonEntity) sea.level.getBlockEntity(pylon)).bond()), "is not bound");
                // The ship itself is fast, and nobody minds.
                speed.set(0, 0, 8);
            });
            plan.then(20, () -> {
                helper.assertTrue(player.getVehicle() == null, "fetches somebody who is on board");
                falls[0] = true;
            });
            plan.then(14, () -> {
                falls[0] = false;
                DevTest.LOG.info("DECK overboard: {} in {}, ship at {}", sea.offset(player), player.getVehicle(), ship.logicalPose().position());
                helper.assertTrue(fetched[0], "falls and falls: " + sea.offset(player));
            });
            plan.then(40, () -> {
                helper.assertTrue(player.getVehicle() == null && out[2] >= 0 && out[2] < 5, "is not back: " + out[2]);
                player.discard();
            });
            sea.run(300, tick -> {
                if (flies[0]) {
                    var handle = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
                    handle.addLinearAndAngularVelocity(handle.getLinearVelocity(new Vector3d()).negate().add(speed), handle.getAngularVelocity(new Vector3d()).negate());
                }
                if (fetched[0] && player.getVehicle() == null && out[2] < 0) out[2] = player.position().distanceTo(SubLevels.outside(sea.level, pylon, pylon.getCenter()));
                fetched[0] |= player.getVehicle() instanceof Undertow;
                if (!fetched[0] && player.getVehicle() == null && !player.isRemoved()) {
                    if (falls[0]) out[1] -= 0.8;
                    if (falls[0]) out[0] = 6;
                    if (flies[0]) player.setPos(SubLevels.outside(sea.level, pylon, pylon.getBottomCenter().add(out[0], out[1], 0)));
                }
                return plan.run(tick);
            });
        }
    }
}
