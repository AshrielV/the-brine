package thebrinetest;

import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.github.ashrielv.thebrine.Config;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.metal.FluidCube;
import io.github.ashrielv.thebrine.metal.IronJet;
import io.github.ashrielv.thebrine.metal.LeadPin;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.SilverSpear;
import io.github.ashrielv.thebrine.pet.BlazePylon;
import io.github.ashrielv.thebrine.pet.Mount;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.prism.BlazePrism;
import io.github.ashrielv.thebrine.prism.PrismEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static thebrinetest.Sea.YARD;

/** Prisms on top of pylons, with Create and Sable. */
@GameTestHolder("the_brine_prism")
@PrefixGameTestTemplate(false)
public final class PrismTests {
    private PrismTests() {
    }

    /** It goes on top of a pylon that points anywhere, does not shut it, and both halves are one thing. */
    @GameTest(template = "pad", timeoutTicks = 200)
    public static void goesOnTop(GameTestHelper helper) {
        Inside.placing(helper);
    }

    /** The blaze flies up with a signal and comes down without one, and leaves its usual job alone in the meantime. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void fliesUp(GameTestHelper helper) {
        Inside.flight(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void ironBurns(GameTestHelper helper) {
        Inside.iron(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900, batch = "ships")
    public static void ironPushes(GameTestHelper helper) {
        Inside.thrust(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 700)
    public static void goldGilds(GameTestHelper helper) {
        Inside.gold(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 700)
    public static void copperFetchesWater(GameTestHelper helper) {
        Inside.water(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void copperFetchesLava(GameTestHelper helper) {
        Inside.lava(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 700)
    public static void leadPierces(GameTestHelper helper) {
        Inside.bolt(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 500)
    public static void leadPins(GameTestHelper helper) {
        Inside.pins(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 300)
    public static void loosePinsAreHarmless(GameTestHelper helper) {
        Inside.loose(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 700, batch = "ships")
    public static void pinsWeighShipsDown(GameTestHelper helper) {
        Inside.weights(helper);
    }

    /** Five wide and six high, and never the other one at the same time. */
    @GameTest(template = "pad")
    public static void prismComesOutOfCrafters(GameTestHelper helper) {
        Inside.recipe(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 1200)
    public static void silverTakesShares(GameTestHelper helper) {
        Inside.silver(helper);
    }

    /** On a ship, everything goes where the nozzle really points. */
    @GameTest(template = "pad", timeoutTicks = 700, batch = "ships")
    public static void worksAboard(GameTestHelper helper) {
        Inside.aboard(helper);
    }

    /** The game goes through all classes with tests in them, also without Create, so nothing above may mention it. */
    static final class Inside {
        static void recipe(GameTestHelper helper) {
            var things = java.util.Map.of('x', com.simibubi.create.AllBlocks.INDUSTRIAL_IRON_BLOCK.asStack(), 'q', new ItemStack(Items.SMOOTH_QUARTZ), 'r', new ItemStack(Items.REDSTONE), 's', new ItemStack(Content.FLICKERING_ROD.get()),
                    'a', new ItemStack(Items.TINTED_GLASS), 'b', com.simibubi.create.AllItems.BRASS_SHEET.asStack(), 'g', new ItemStack(Items.GLASS));
            for (ItemStack glass : List.of(new ItemStack(Items.GLASS), new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("create:framed_glass"))), new ItemStack(Items.RED_STAINED_GLASS))) {
                List<ItemStack> grid = (".xqx." + ".xrx." + "xsasx" + "bg.gb" + "bg.gb" + "xsasx").chars().mapToObj(one -> one == 'g' ? glass : things.getOrDefault((char) one, ItemStack.EMPTY)).toList();
                // As the crafters hand them on to each other. There, up is up.
                net.minecraft.nbt.ListTag cells = new net.minecraft.nbt.ListTag();
                for (int i = 0; i < grid.size(); i++) {
                    net.minecraft.nbt.CompoundTag cell = new net.minecraft.nbt.CompoundTag();
                    cell.putInt("x", i % 5);
                    cell.putInt("y", 5 - i / 5);
                    cell.put("item", grid.get(i).saveOptional(helper.getLevel().registryAccess()));
                    cells.add(cell);
                }
                net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
                tag.put("Grid", cells);
                ItemStack made = com.simibubi.create.content.kinetics.crafter.RecipeGridHandler.tryToApplyRecipe(helper.getLevel(), com.simibubi.create.content.kinetics.crafter.RecipeGridHandler.GroupedItems.read(tag, helper.getLevel().registryAccess()));
                DevTest.LOG.info("PRISM crafters: {} makes {}", glass, made);
                helper.assertTrue(glass.is(Items.RED_STAINED_GLASS) ? made == null : made != null && made.is(Content.BLAZE_PRISM_ITEM.get()) && made.getCount() == 1, glass + " makes " + made);
            }
            var all = helper.getLevel().getRecipeManager().getRecipes().stream().filter(recipe -> recipe.value().getResultItem(helper.getLevel().registryAccess()).is(Content.BLAZE_PRISM_ITEM.get())).map(net.minecraft.world.item.crafting.RecipeHolder::id).toList();
            helper.assertTrue(all.size() == 1, "there are " + all);
            helper.succeed();
        }

        /** Until the blaze is up there: the cage has to open first. */
        static final int UP = 90;

        /** A pylon on a wall with a prism on it that points along the x axis, right above the floor. Its nozzle ends three blocks further. */
        static BlockPos hanging(Sea sea, ServerPlayer player, Metal metal, int x, int z) {
            return hanging(sea, player, metal, x, 0, z);
        }

        static BlockPos hanging(Sea sea, ServerPlayer player, Metal metal, int x, int high, int z) {
            return hanging(sea, player, CreateTests.Inside.packed(sea, player, metal), metal, x, high, z);
        }

        /** @param metal null for an ordinary one */
        static BlockPos hanging(Sea sea, ServerPlayer player, ItemStack packed, Metal metal, int x, int high, int z) {
            BlockPos wall = CreateTests.Inside.at(sea, x - 1, z).above(high), pos = wall.east();
            sea.level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
            // A plain click with one of bronze sends that off to guard the place.
            player.setShiftKeyDown(metal == Metal.BRONZE);
            PylonTests.useOn(player, packed, wall, Direction.EAST);
            player.setShiftKeyDown(false);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            sea.helper.assertTrue(PylonTests.cell(sea, pos) != null && Mount.of(sea.level.getBlockState(pos)).top() == Direction.EAST, "the pylon does not hang there: " + sea.level.getBlockState(pos));
            put(sea, player, pos);
            return pos;
        }

        static BlockPos standing(Sea sea, ServerPlayer player, Metal metal, int x, int z) {
            BlockPos pos = CreateTests.Inside.at(sea, x, z);
            PylonTests.place(player, CreateTests.Inside.packed(sea, player, metal), pos.below());
            put(sea, player, pos);
            return pos;
        }

        /** Clicks on whichever side. */
        static void put(Sea sea, ServerPlayer player, BlockPos pylon) {
            PylonTests.useOn(player, new ItemStack(Content.BLAZE_PRISM_ITEM.get()), pylon, Direction.NORTH);
            sea.helper.assertTrue(player.getMainHandItem().isEmpty() && BlazePrism.on(sea.level, pylon, sea.level.getBlockState(pylon)) != null, "no prism on " + sea.level.getBlockState(pylon));
        }

        /** The signal for the pylon, from behind or below. */
        static void wake(Sea sea, BlockPos pylon, boolean on) {
            sea.level.setBlockAndUpdate(pylon.relative(Mount.of(sea.level.getBlockState(pylon)).top(), -1), (on ? Blocks.REDSTONE_BLOCK : Blocks.STONE).defaultBlockState());
        }

        /** The one for the prism, below the burner or beside it. */
        static void trigger(Sea sea, BlockPos pylon, boolean on) {
            Direction top = Mount.of(sea.level.getBlockState(pylon)).top();
            BlockPos burner = pylon.relative(top, 2);
            if (top.getAxis().isHorizontal()) sea.level.setBlockAndUpdate(burner.below(), (on ? Blocks.REDSTONE_BLOCK : Blocks.STONE).defaultBlockState());
            else sea.level.setBlockAndUpdate(burner.north(), (on ? Blocks.REDSTONE_BLOCK : Blocks.AIR).defaultBlockState());
        }

        static Pylon pylon(Sea sea, BlockPos pos) {
            return Pylon.at(sea.level, pos);
        }

        static PrismEntity chamber(Sea sea, BlockPos pos) {
            return (PrismEntity) sea.level.getBlockEntity(pos.relative(Mount.of(sea.level.getBlockState(pos)).top()));
        }

        static void isUp(Sea sea, BlockPos... pylons) {
            for (BlockPos pos : pylons) sea.helper.assertTrue(pylon(sea, pos).ascent().isThere(), "not up there: " + pylon(sea, pos).ascent().ticks() + " " + sea.level.getBlockState(pos));
        }

        static void fuel(Sea sea, BlockPos pos, String metal) {
            IFluidHandler base = sea.level.getCapability(Capabilities.FluidHandler.BLOCK, pos, Mount.of(sea.level.getBlockState(pos)).top().getOpposite());
            sea.helper.assertTrue(base.fill(new FluidStack(CreateTests.Inside.molten(metal), 1000), IFluidHandler.FluidAction.EXECUTE) == 1000, "takes no " + metal);
        }

        static Mob still(Mob mob) {
            mob.setNoAi(true);
            return mob;
        }

        /** At the height of a nozzle that is level, this far along. */
        static Husk target(Sea sea, double x, double z, double health) {
            Husk husk = MetalTests.dummy(sea, x, z, health);
            husk.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            husk.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            husk.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(0);
            return husk;
        }

        static float lost(LivingEntity one) {
            return one.getMaxHealth() - one.getHealth();
        }

        static ServerSubLevel ship(Sea sea, BlockPos pos) {
            return (ServerSubLevel) SableCompanion.INSTANCE.getContaining(sea.level, pos);
        }

        static void placing(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 0, 12);
            ServerPlayer player = sea.player(0, YARD, 8);
            BlockPos floor = standing(sea, player, Metal.IRON, 0, 0), wall = hanging(sea, player, Metal.GOLD, -8, 0), roof = CreateTests.Inside.at(sea, 6, 0).above(4), low = CreateTests.Inside.at(sea, 0, -6);
            sea.level.setBlockAndUpdate(roof, Blocks.STONE.defaultBlockState());
            PylonTests.useOn(player, CreateTests.Inside.packed(sea, player, Metal.LEAD), roof, Direction.DOWN);
            put(sea, player, roof.below());
            // The ports are above the sides to which the cage opens, and there are no plaques on those.
            for (BlockPos pos : new BlockPos[]{floor, roof.below()}) {
                BlockState state = sea.level.getBlockState(pos), prism = sea.level.getBlockState(pos.relative(Mount.of(state).top()));
                helper.assertTrue(prism.getValue(BlazePrism.PORTS) != state.getValue(BlazePylon.FACING).getAxis(), state + " below " + prism);
            }
            // With something in the way of the upper half it does not go there.
            PylonTests.place(player, CreateTests.Inside.packed(sea, player, Metal.TIN), low.below());
            sea.level.setBlockAndUpdate(low.above(2), Blocks.STONE.defaultBlockState());
            PylonTests.useOn(player, new ItemStack(Content.BLAZE_PRISM_ITEM.get()), low, Direction.NORTH);
            helper.assertTrue(player.getMainHandItem().getCount() == 1 && sea.level.getBlockState(low.above()).isAir(), "went where there is no room");
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            sea.run(100, tick -> {
                if (tick < 40) return false;
                for (BlockPos pos : new BlockPos[]{floor, wall, roof.below()}) helper.assertTrue(!BlazePylon.isCovered(sea.level, pos, sea.level.getBlockState(pos)) && pylon(sea, pos).soul() != null && !sea.level.getBlockState(pos).getValue(BlazePylon.OPEN), "covered: " + sea.level.getBlockState(pos));
                // One half goes with the other, and there is one item for both.
                sea.level.destroyBlock(floor.above(2), true);
                sea.level.destroyBlock(wall.east(), true);
                helper.assertTrue(sea.level.getBlockState(floor.above()).isAir() && sea.level.getBlockState(wall.east(2)).isAir(), "half of it is still there");
                List<ItemEntity> items = sea.level.getEntitiesOfClass(ItemEntity.class, new AABB(floor).inflate(12), item -> item.getItem().is(Content.BLAZE_PRISM_ITEM.get()));
                helper.assertTrue(items.stream().mapToInt(item -> item.getItem().getCount()).sum() == 2, "drops " + items);
                items.forEach(ItemEntity::discard);
                // With a wrench, it goes straight into the pocket.
                player.setShiftKeyDown(true);
                PylonTests.useOn(player, new ItemStack(com.simibubi.create.AllItems.WRENCH.get()), roof.below(2), Direction.UP);
                player.setShiftKeyDown(false);
                helper.assertTrue(player.getInventory().countItem(Content.BLAZE_PRISM_ITEM.get()) == 1 && sea.level.getBlockState(roof.below(3)).isAir() && pylon(sea, roof.below()).soul() != null, "the wrench does not take it down");
                // Anything else on top of a pylon shuts it.
                sea.level.setBlockAndUpdate(floor.above(), Blocks.STONE.defaultBlockState());
                helper.assertTrue(BlazePylon.isCovered(sea.level, floor, sea.level.getBlockState(floor)), "a stone does not cover it");
                return true;
            });
        }

        static void flight(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 1, 12);
            ServerPlayer player = sea.player(0, YARD, 9);
            BlockPos pos = standing(sea, player, Metal.LEAD, 0, 0);
            // This one has nothing to do up there, but goes there all the same.
            BlockPos lazy = standing(sea, player, Metal.TIN, -8, 0);
            wake(sea, lazy, true);
            // This one would whirl at them.
            Husk close = target(sea, 1.9, 0.5, 200);
            wake(sea, pos, true);
            sea.run(400, tick -> {
                BlockState burner = sea.level.getBlockState(pos.above(2));
                if (tick == UP) {
                    isUp(sea, pos, lazy);
                    trigger(sea, lazy, true);
                    wake(sea, lazy, false);
                    helper.assertTrue(burner.getValue(BlazePrism.LIT) && sea.level.getBlockState(pos).getValue(BlazePylon.OPEN) && burner.getLightEmission(sea.level, pos.above(2)) == 10, "no light: " + burner);
                    wake(sea, pos, false);
                }
                if (tick == UP + 80) helper.assertTrue(!pylon(sea, lazy).ascent().isAway() && !pylon(sea, pos).ascent().isAway() && !burner.getValue(BlazePrism.LIT) && !sea.level.getBlockState(pos).getValue(BlazePylon.OPEN), "still away: " + pylon(sea, pos).ascent().ticks());
                if (tick == UP + 80) {
                    helper.assertTrue(lost(close) == 0, "did its usual job as well: " + lost(close));
                    // Without the prism it goes back to work, also if that is taken away while the blaze is up there.
                    wake(sea, pos, true);
                }
                if (tick == UP * 2 + 80) {
                    isUp(sea, pos);
                    sea.level.destroyBlock(pos.above(), false);
                }
                return tick > UP * 2 + 90 && lost(close) > 0;
            });
        }

        static void iron(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 2, 24);
            ServerPlayer player = sea.player(0, YARD, 20);
            BlockPos cold = hanging(sea, player, Metal.IRON, -10, -8), hot = hanging(sea, player, Metal.IRON, -10, 8);
            Husk far = target(sea, -7 + 9, -7.5, 900), further = target(sea, -7 + 15, -7.5, 900), burnt = target(sea, -7 + 9, 8.5, 900);
            Pig pet = sea.add(EntityType.PIG, -7 + 5, YARD, -7.5);
            still(pet);
            pet.setData(Content.BOND, io.github.ashrielv.thebrine.pet.Bond.of(PylonTests.give(player, MetalTests.blaze(sea, Metal.TIN, 0, 18))));
            wake(sea, cold, true);
            wake(sea, hot, true);
            float[] first = new float[2];
            sea.run(800, tick -> {
                if (tick == UP - 30) fuel(sea, hot, "iron");
                if (tick == UP) {
                    isUp(sea, cold, hot);
                    helper.assertTrue(lost(far) == 0 && lost(burnt) == 0, "burns without a signal");
                    trigger(sea, cold, true);
                    trigger(sea, hot, true);
                }
                for (Husk husk : List.of(far, further, burnt)) husk.clearFire();
                if (tick == UP + 30) {
                    first[0] = lost(far);
                    first[1] = lost(burnt);
                }
                if (tick < UP + 130) return false;
                float cool = lost(far) - first[0], warm = lost(burnt) - first[1];
                // As often as the breath of an iron blaze: nobody takes the same damage twice in half a second.
                helper.assertTrue(first[0] > 0 && Math.abs(cool - 20) <= 2 && Math.abs(warm - 40) <= 4, "burns %s and %s in five seconds".formatted(cool, warm));
                helper.assertTrue(lost(further) == 0 && lost(pet) == 0, "burns %s of one who is too far away and %s of a friend".formatted(lost(further), lost(pet)));
                return true;
            });
        }

        /** Two platforms that hang in the air. */
        static void thrust(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 3, 24);
            ServerPlayer player = sea.player(0, YARD, 22);
            BlockPos[] pylons = new BlockPos[2];
            for (int i = 0; i < 2; i++) {
                BlockPos first = CreateTests.Inside.at(sea, i * 14 - 10, 0).above(100);
                for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) sea.level.setBlockAndUpdate(first.offset(x, 0, z), Blocks.IRON_BLOCK.defaultBlockState());
                sea.level.setBlockAndUpdate(first, Blocks.REDSTONE_BLOCK.defaultBlockState());
                PylonTests.place(player, CreateTests.Inside.packed(sea, player, Metal.IRON), first);
                put(sea, player, first.above());
                pylons[i] = first.above();
            }
            BlockPos[] at = new BlockPos[2];
            double[] sum = new double[2], strongest = new double[1];
            sea.run(900, tick -> {
                if (tick == 5) for (int i = 0; i < 2; i++) at[i] = CreateTests.Inside.assemble(sea, pylons[i].offset(-2, -1, -2), pylons[i].offset(2, 2, 2));
                if (tick < 10) return false;
                if (tick == 10) for (int i = 0; i < 2; i++) for (BlockPos pos : BlockPos.betweenClosed(at[i].offset(-8, -8, -8), at[i].offset(8, 8, 8))) if (pylon(sea, pos) != null) pylons[i] = pos.immutable();
                if (tick == 60) fuel(sea, pylons[1], "iron");
                if (tick == 60) for (BlockPos pos : pylons) Arrows.watch(ship(sea, pos));
                if (tick == 10 + UP + 400) {
                    isUp(sea, pylons);
                    for (int i = 0; i < 2; i++) sea.level.setBlockAndUpdate(pylons[i].above(3).north(), Blocks.AIR.defaultBlockState());
                    for (BlockPos pos : pylons) trigger(sea, pos, true);
                }
                int since = tick - 10 - UP - 400;
                Vec3[] speed = new Vec3[2];
                for (int i = 0; i < 2; i++) {
                    RigidBodyHandle handle = RigidBodyHandle.of(ship(sea, pylons[i]));
                    Vector3d now = handle.getLinearVelocity(new Vector3d());
                    speed[i] = new Vec3(now.x, now.y, now.z);
                    // Nothing moves until then.
                    if (since < IronJet.BREATH - 1 || since > IronJet.BREATH + 2) handle.addLinearAndAngularVelocity(now.negate(), handle.getAngularVelocity(new Vector3d()).negate());
                }
                if (since < 1) return false;
                // There is nothing of the ship above the nozzle, so it is drawn from the middle of that block.
                Vec3 nozzle = Vec3.atLowerCornerOf(pylons[1]).add(io.github.ashrielv.thebrine.metal.PrismPower.MUZZLE).subtract(0, 0.5, 0);
                // It takes a breath first. Then the blow does all of that in a single tick.
                if (since < IronJet.BREATH + 10) for (Arrows.Arrow arrow : Arrows.of(ship(sea, pylons[1]))) if (arrow.force().length() > strongest[0]) {
                    strongest[0] = arrow.force().length();
                    sea.helper.assertTrue(arrow.kind().equals("propulsion") && arrow.at().distanceTo(nozzle) < 0.05 && arrow.force().y < 0, "the blow is drawn as " + arrow);
                }
                if (since == IronJet.BREATH + 20) {
                    DevTest.LOG.info("ARROWS of the blow: {}", strongest[0]);
                    sea.helper.assertTrue(Math.abs(strongest[0] / (Config.PRISM_BURST.get() * 20.0) - 1) < 0.05, "the blow is drawn with " + strongest[0]);
                    Arrows.expect(sea, "jet", ship(sea, pylons[0]), "propulsion", Vec3.atLowerCornerOf(pylons[0]).add(io.github.ashrielv.thebrine.metal.PrismPower.MUZZLE).subtract(0, 0.5, 0), new Vec3(0, -Config.PRISM_THRUST.get(), 0), 0.02);
                    Arrows.expect(sea, "fueled jet", ship(sea, pylons[1]), "propulsion", nozzle, new Vec3(0, -Config.PRISM_THRUST_FUELED.get(), 0), 0.15);
                }
                double[] mass = {ship(sea, pylons[0]).getMassTracker().getMass(), ship(sea, pylons[1]).getMassTracker().getMass()};
                if (since == IronJet.BREATH + 2) {
                    DevTest.LOG.info("PRISM after the blow {} mass {}", speed, mass);
                    // The burst pushes it down against the nozzle, by its impulse for each kpg.
                    helper.assertTrue(speed[1].y - speed[0].y < -0.75 * Config.PRISM_BURST.get() / mass[1], "no blow: " + speed[1] + " and " + speed[0]);
                }
                // Held in place again, each of them only gets as fast as it does in a tick.
                if (since > IronJet.BREATH + 4) for (int i = 0; i < 2; i++) sum[i] += speed[i].y;
                if (since > IronJet.BREATH + 24) {
                    if (since < IronJet.BREATH + 40) return false;
                    Arrows.expect(sea, "weak jet", ship(sea, pylons[0]), "propulsion", Vec3.atLowerCornerOf(pylons[0]).add(io.github.ashrielv.thebrine.metal.PrismPower.MUZZLE).subtract(0, 0.5, 0), new Vec3(0, -Config.PRISM_THRUST.get() / 3.0, 0), 0.02);
                    return true;
                }
                if (since < IronJet.BREATH + 24) return false;
                double slow = sum[0], fast = sum[1];
                DevTest.LOG.info("PRISM {} and {} m/s2, mass {}", slow, fast, mass);
                // Both fall as well, so only the difference between them says something.
                double more = (Config.PRISM_THRUST_FUELED.get() - Config.PRISM_THRUST.get()) / mass[0];
                helper.assertTrue(Math.abs(slow - fast - more) < more * 0.4, "pushes with %s and %s, wanted a difference of %s".formatted(slow, fast, more));
                // A third of the signal is a third of the force.
                ((IronJet) pylon(sea, pylons[0]).power()).fire(5);
                return false;
            });
        }

        static void gold(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 4, 24);
            BlockPos cold, hot;
            ServerPlayer player = sea.player(-7 + 1.2, YARD, -7.5), friend = sea.player(-7 + 2.4, YARD, 9.2), away = sea.player(-7 + 2.6, YARD, -7.5 + 1.2);
            cold = hanging(sea, player, Metal.GOLD, -10, -8);
            hot = hanging(sea, friend, Metal.GOLD, -10, 8);
            Husk foe = target(sea, -7 + 1.5, 8.2, 100);
            wake(sea, cold, true);
            wake(sea, hot, true);
            float[] before = new float[1];
            sea.run(700, tick -> {
                if (tick == UP - 30) fuel(sea, hot, "gold");
                if (tick == UP) {
                    isUp(sea, cold, hot);
                    helper.assertTrue(player.getAbsorptionAmount() == 0 && friend.getAbsorptionAmount() == 0, "without a signal");
                    trigger(sea, cold, true);
                    trigger(sea, hot, true);
                }
                if (tick == UP + 25) {
                    before[0] = player.getAbsorptionAmount();
                    helper.assertTrue(friend.getAbsorptionAmount() == 24 && before[0] >= 1 && before[0] <= 2, "%s and %s after a second".formatted(friend.getAbsorptionAmount(), before[0]));
                }
                if (tick == UP + 125) helper.assertTrue(Math.abs(player.getAbsorptionAmount() - before[0] - 5) <= 1, "%s after %s in five seconds".formatted(player.getAbsorptionAmount(), before[0]));
                if (tick < UP + 330) return false;
                helper.assertTrue(player.getAbsorptionAmount() == 12 && player.getEffect(MobEffects.ABSORPTION).getAmplifier() == 2 && friend.getAbsorptionAmount() == 24, "%s and %s in the end".formatted(player.getAbsorptionAmount(), friend.getAbsorptionAmount()));
                helper.assertTrue(away.getAbsorptionAmount() == 0 && foe.getAbsorptionAmount() == 0, "%s beside it, and %s for a foe".formatted(away.getAbsorptionAmount(), foe.getAbsorptionAmount()));
                return true;
            });
        }

        /** Sets up a basin along the x axis, and returns how many blocks are in there. */
        static int pool(Sea sea, int x, int z, int wide, int high, Block fluid) {
            BlockPos first = CreateTests.Inside.at(sea, x, z - wide / 2);
            for (BlockPos pos : BlockPos.betweenClosed(first.offset(0, 0, -1), first.offset(wide, high - 1, wide))) sea.level.setBlock(pos, Blocks.GLASS.defaultBlockState(), 2 | 16);
            for (BlockPos pos : BlockPos.betweenClosed(first, first.offset(wide - 1, high - 1, wide - 1))) sea.level.setBlock(pos, fluid.defaultBlockState(), 2 | 16);
            return wide * wide * high;
        }

        static int count(Sea sea, BlockPos around, int reach, Fluid fluid) {
            int[] found = {0};
            BlockPos.betweenClosed(around.offset(-reach, -2, -reach), around.offset(reach, 12, reach)).forEach(pos -> {
                if (sea.level.getFluidState(pos).isSource() && sea.level.getFluidState(pos).is(fluid) && sea.level.getBlockState(pos).getBlock() instanceof LiquidBlock) found[0]++;
            });
            return found[0];
        }

        static void water(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 5, 24);
            ServerPlayer player = sea.player(0, YARD, 22);
            BlockPos lots = hanging(sea, player, Metal.COPPER, -18, -14), few = hanging(sea, player, Metal.COPPER, -18, 0), wrong = hanging(sea, player, Metal.COPPER, -18, 14);
            // Lava does not make new sources, but water does, so this one is only one block high and has walls between its blocks.
            int all = pool(sea, 2, -14, 5, 5, Blocks.WATER);
            BlockPos cell = CreateTests.Inside.at(sea, 4, 0);
            for (Direction side : Direction.values()) if (side != Direction.WEST && side.getAxis() != Direction.Axis.Y) sea.level.setBlockAndUpdate(cell.relative(side), Blocks.GLASS.defaultBlockState());
            sea.level.setBlockAndUpdate(cell, Blocks.WATER.defaultBlockState());
            pool(sea, 2, 14, 3, 3, Blocks.LAVA);
            for (BlockPos pos : new BlockPos[]{lots, few, wrong}) wake(sea, pos, true);
            int[] seen = new int[1];
            sea.run(700, tick -> {
                if (tick == UP) {
                    isUp(sea, lots, few, wrong);
                    for (BlockPos pos : new BlockPos[]{lots, few, wrong}) trigger(sea, pos, true);
                }
                if (tick > UP) for (FluidCube cube : sea.level.getEntitiesOfClass(FluidCube.class, new AABB(lots).inflate(30, 8, 3))) seen[0] = Math.max(seen[0], cube.amount());
                if (tick == UP + 10) {
                    helper.assertTrue(seen[0] == 27000, "takes " + seen[0]);
                    trigger(sea, few, false);
                }
                if (tick == UP + 100) {
                    helper.assertTrue(chamber(sea, lots).tank().getFluidAmount() == 27000 && chamber(sea, lots).tank().getFluid().is(Fluids.WATER), "holds " + chamber(sea, lots).tank().getFluid());
                    helper.assertTrue(chamber(sea, few).tank().getFluidAmount() == 1000, "holds " + chamber(sea, few).tank().getFluidAmount() + " of one block");
                    helper.assertTrue(chamber(sea, wrong).tank().isEmpty() && count(sea, CreateTests.Inside.at(sea, 3, 14), 4, Fluids.LAVA) == 27, "touches lava without fuel");
                    // Only out of its sides, and nothing goes in there.
                    BlockPos chamber = lots.east();
                    List<Direction> open = new ArrayList<>();
                    for (Direction side : Direction.values()) if (sea.level.getCapability(Capabilities.FluidHandler.BLOCK, chamber, side) != null) open.add(side);
                    helper.assertTrue(open.equals(List.of(Direction.NORTH, Direction.SOUTH)), "ports at " + open);
                    helper.assertTrue(sea.level.getCapability(Capabilities.FluidHandler.BLOCK, chamber.east(), Direction.NORTH) == null, "a port in the burner");
                    IFluidHandler port = sea.level.getCapability(Capabilities.FluidHandler.BLOCK, chamber, Direction.NORTH);
                    helper.assertTrue(port.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.SIMULATE) == 0 && port.drain(26000, IFluidHandler.FluidAction.EXECUTE).getAmount() == 26000, "does not come out");
                    seen[0] = 0;
                }
                // There still is a signal, so it goes on as soon as there is room, and what is too much waits in front of it.
                if (tick == UP + 220) {
                    helper.assertTrue(seen[0] > 20000 && chamber(sea, lots).tank().getFluidAmount() == 27000, "%s in the second one, %s inside".formatted(seen[0], chamber(sea, lots).tank().getFluidAmount()));
                }
                return tick > UP + 220;
            });
        }

        static void lava(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 6, 24);
            ServerPlayer player = sea.player(0, YARD, 22);
            BlockPos hot = hanging(sea, player, Metal.COPPER, -18, 0);
            int all = pool(sea, 2, 0, 7, 6, Blocks.LAVA);
            wake(sea, hot, true);
            BlockPos middle = CreateTests.Inside.at(sea, 0, 0);
            sea.run(900, tick -> {
                if (tick == UP - 30) fuel(sea, hot, "copper");
                if (tick == UP) {
                    isUp(sea, hot);
                    trigger(sea, hot, true);
                }
                List<FluidCube> cubes = sea.level.getEntitiesOfClass(FluidCube.class, new AABB(middle).inflate(30, 20, 30));
                if (tick == UP + 10) helper.assertTrue(cubes.size() == 1 && cubes.getFirst().amount() == 125_000 && cubes.getFirst().source().is(Blocks.LAVA) && count(sea, middle, 22, Fluids.LAVA) == all - 125, "takes " + cubes + " of " + all + ", left " + count(sea, middle, 22, Fluids.LAVA));
                if (tick == UP + 200) {
                    // The rest of it waits at the nozzle until somebody makes room, and is worth 98 buckets.
                    helper.assertTrue(cubes.size() == 1 && cubes.getFirst().amount() == 98_000 && chamber(sea, hot).tank().getFluidAmount() == 27000, "left " + cubes.stream().map(FluidCube::amount).toList() + ", inside " + chamber(sea, hot).tank().getFluidAmount());
                    helper.assertTrue(cubes.getFirst().position().distanceTo(Vec3.atCenterOf(hot).add(2.5, 0, 0)) < 4.5, "waits at " + cubes.getFirst().position());
                    sea.level.getCapability(Capabilities.FluidHandler.BLOCK, hot.east(), Direction.SOUTH).drain(500, IFluidHandler.FluidAction.EXECUTE);
                }
                if (tick == UP + 210) {
                    helper.assertTrue(cubes.size() == 1 && cubes.getFirst().amount() == 97_500, "left " + cubes.stream().map(FluidCube::amount).toList());
                    trigger(sea, hot, false);
                }
                if (tick < UP + 260) return false;
                // Half a bucket is lost.
                helper.assertTrue(cubes.isEmpty() && count(sea, middle, 22, Fluids.LAVA) == all - 125 + 97, "%s blocks after it fell, of %s".formatted(count(sea, middle, 22, Fluids.LAVA), all));
                return true;
            });
        }

        static void bolt(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 7, 24);
            ServerPlayer player = sea.player(0, YARD, 20);
            BlockPos soft = hanging(sea, player, Metal.LEAD, -14, -8), hard = hanging(sea, player, Metal.LEAD, -14, 8);
            Husk first = target(sea, -4.5, -7.5, 200), second = target(sea, -1.5, -7.5, 200);
            BlockPos wall = CreateTests.Inside.at(sea, 2, -8), rock = CreateTests.Inside.at(sea, 0, 8);
            for (int i = 0; i < 6; i++) sea.level.setBlockAndUpdate(wall.east(i), Blocks.STONE.defaultBlockState());
            for (int i = 0; i < 6; i++) sea.level.setBlockAndUpdate(rock.east(i), (i == 2 ? Blocks.OBSIDIAN : Blocks.OAK_PLANKS).defaultBlockState());
            wake(sea, soft, true);
            wake(sea, hard, true);
            List<Integer> shots = new ArrayList<>();
            List<Integer> known = new ArrayList<>();
            sea.run(600, tick -> {
                if (tick == UP) {
                    isUp(sea, soft, hard);
                    trigger(sea, soft, true);
                    trigger(sea, hard, true);
                }
                if (tick == UP + 5) trigger(sea, hard, false);
                for (Entity bolt : sea.level.getEntitiesOfClass(io.github.ashrielv.thebrine.metal.LeadBolt.class, new AABB(soft).inflate(40, 6, 2))) {
                    if (known.contains(bolt.getId())) continue;
                    known.add(bolt.getId());
                    shots.add(tick);
                }
                if (tick == UP + 80) {
                    helper.assertTrue(lost(first) == 30 && lost(second) == 30, "takes %s and %s".formatted(lost(first), lost(second)));
                    int gone = 0, logs = 0;
                    for (int i = 0; i < 6; i++) if (sea.level.getBlockState(wall.east(i)).isAir()) gone++;
                    // Six of the twelve go to the two husks, and stone takes one and a half.
                    helper.assertTrue(gone == 4, "goes through " + gone + " of stone");
                    for (int i = 0; i < 6; i++) if (sea.level.getBlockState(rock.east(i)).isAir()) logs++;
                    helper.assertTrue(logs == 2, "goes through " + logs + " in front of obsidian");
                }
                if (tick < UP + 380) return false;
                helper.assertTrue(shots.size() == 3 && shots.get(1) - shots.get(0) == 160 && shots.get(2) - shots.get(1) == 160, "shoots at " + shots);
                return true;
            });
        }

        /** Hundreds of them in a single block, which breaks right above somebody. */
        static void loose(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 47, 12);
            sea.player(0, YARD, 8);
            BlockPos block = CreateTests.Inside.at(sea, 0, 0).above(5);
            sea.level.setBlockAndUpdate(block, Blocks.STONE.defaultBlockState());
            Husk victim = MetalTests.dummy(sea, -0.3, 0.5, 300);
            AABB around = new AABB(block).inflate(6);
            Map<Long, Integer> sounds = new HashMap<>();
            Consumer<PlayLevelSoundEvent.AtPosition> ear = event -> {
                if (event.getSound() != null && event.getSound().value() == Content.LEAD_IMPACT.get() | event.getSound().value() == SoundEvents.ARROW_HIT && around.contains(event.getPosition())) sounds.merge(sea.level.getGameTime(), 1, Integer::sum);
            };
            sea.run(200, tick -> {
                if (tick >= 5 && tick < 25) for (int i = 0; i < 15; i++) {
                    LeadPin pin = Content.LEAD_PIN.get().create(sea.level);
                    pin.setPos(block.getX() - 1.5, block.getY() + 0.1 + 0.8 * sea.level.random.nextDouble(), block.getZ() + 0.1 + 0.8 * sea.level.random.nextDouble());
                    pin.shoot(1, 0, 0, 2.2F, 0);
                    sea.level.addFreshEntity(pin);
                }
                List<LeadPin> pins = sea.level.getEntitiesOfClass(LeadPin.class, around);
                if (tick == 60) {
                    helper.assertTrue(pins.size() == 300 && pins.stream().allMatch(LeadPin::isStuck), pins.size() + " are in there");
                    NeoForge.EVENT_BUS.addListener(ear);
                    sea.level.destroyBlock(block, false);
                }
                if (tick == 63) helper.assertTrue(pins.stream().noneMatch(LeadPin::isStuck), "some of them hang in the air");
                if (tick < 120) return false;
                NeoForge.EVENT_BUS.unregister(ear);
                helper.assertTrue(pins.size() == 300 && pins.stream().allMatch(LeadPin::isStuck), pins.size() + " are left");
                helper.assertTrue(lost(victim) == 0, "they hurt somebody: " + lost(victim));
                helper.assertTrue(!sounds.isEmpty() && sounds.values().stream().allMatch(count -> count <= 3), "sounds: " + sounds);
                return true;
            });
        }

        static void pins(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 8, 24);
            ServerPlayer player = sea.player(0, YARD, 20);
            BlockPos hot = hanging(sea, player, Metal.LEAD, -14, -8), other = hanging(sea, player, Metal.LEAD, -14, 8);
            BlockPos wall = CreateTests.Inside.at(sea, 0, -8);
            for (int y = 0; y < 3; y++) for (int z = -1; z < 2; z++) {
                sea.level.setBlockAndUpdate(wall.offset(0, y, z), Blocks.STONE.defaultBlockState());
                sea.level.setBlockAndUpdate(wall.offset(0, y, z + 16), Blocks.STONE.defaultBlockState());
            }
            Husk victim = MetalTests.dummy(sea, -4.5, 8.5, 300);
            victim.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(0);
            wake(sea, hot, true);
            wake(sea, other, true);
            boolean[] pinned = new boolean[1];
            sea.run(500, tick -> {
                if (tick == UP - 30) {
                    fuel(sea, hot, "lead");
                    fuel(sea, other, "lead");
                }
                if (tick == UP) {
                    isUp(sea, hot, other);
                    trigger(sea, hot, true);
                    trigger(sea, other, true);
                }
                pinned[0] |= victim.hasEffect(Content.PINNED);
                List<LeadPin> pins = sea.level.getEntitiesOfClass(LeadPin.class, new AABB(wall).inflate(20, 4, 3));
                if (tick == UP + 100) trigger(sea, hot, false);
                if (tick < UP + 130) return false;
                helper.assertTrue(Math.abs(pins.size() - 15) <= 1 && pins.stream().allMatch(LeadPin::isStuck), pins.size() + " pins in five seconds: " + pins.stream().map(pin -> pin.position() + " " + pin.isStuck()).toList());
                helper.assertTrue(lost(victim) >= 30 && pinned[0] && victim.getX() > sea.origin.x - 1.5, "takes %s, pinned %s at %s".formatted(lost(victim), pinned[0], victim.getX() - sea.origin.x));
                // They fall when the wall is gone, but nobody can pick them up.
                sea.level.destroyBlock(wall, false);
                return true;
            });
        }

        /** Three seconds of pins in a ship that hangs in the air: they stay with it, and make it heavier. */
        static void weights(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 9, 24);
            ServerPlayer player = sea.player(0, YARD, 20);
            BlockPos hot = hanging(sea, player, Metal.LEAD, -14, 0), first = CreateTests.Inside.at(sea, 0, -2);
            for (int y = 0; y < 3; y++) for (int z = 0; z < 5; z++) for (int x = 0; x < 2; x++) sea.level.setBlockAndUpdate(first.offset(x, y, z), Blocks.OAK_PLANKS.defaultBlockState());
            wake(sea, hot, true);
            BlockPos[] at = new BlockPos[1];
            List<Double> speeds = new ArrayList<>();
            sea.run(600, tick -> {
                if (tick == 5) at[0] = CreateTests.Inside.assemble(sea, first, first.offset(1, 2, 4));
                if (tick < 10) return false;
                ServerSubLevel ship = ship(sea, at[0]);
                RigidBodyHandle handle = RigidBodyHandle.of(ship);
                Vector3d speed = handle.getLinearVelocity(new Vector3d());
                if (tick == UP - 30) fuel(sea, hot, "lead");
                if (tick == UP) {
                    isUp(sea, hot);
                    trigger(sea, hot, true);
                }
                if (tick == UP + 61) trigger(sea, hot, false);
                int since = tick - UP - 100;
                // Nothing moves until all of them are there, and then the floor is gone, and it falls for a moment.
                if (since == -5) for (BlockPos pos : BlockPos.betweenClosed(first.offset(-2, -8, -2), first.offset(3, -1, 6))) sea.level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
                if (since < 0) handle.addLinearAndAngularVelocity(speed.negate(), handle.getAngularVelocity(new Vector3d()).negate());
                if (since == 10) speeds.add(speed.y);
                if (since < 10) return false;
                var box = ship.getPlot().getBoundingBox();
                List<LeadPin> pins = sea.level.getEntitiesOfClass(LeadPin.class, new AABB(box.minX(), box.minY(), box.minZ(), box.maxX() + 1, box.maxY() + 1, box.maxZ() + 1).inflate(2));
                DevTest.LOG.info("PINS {} in a ship of {} that falls with {}", pins.size(), ship.getMassTracker().getMass(), speeds);
                helper.assertTrue(pins.size() >= 8 && pins.size() <= 10 && pins.stream().allMatch(LeadPin::isStuck), pins.size() + " pins in it");
                // It would fall with 9.8 or so without them. With them there is their weight, but not their inertia.
                double mass = ship.getMassTracker().getMass(), usual = dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData.getGravity(sea.level).y() * 0.05 * 10, wanted = usual * (1 + pins.size() / mass);
                helper.assertTrue(speeds.getFirst() < usual * (1 + pins.size() / mass * 0.5), "falls with %s, usually %s, wanted %s".formatted(speeds, usual, wanted));
                return true;
            });
        }

        static void silver(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 10, 28);
            ServerPlayer player = sea.player(0, YARD, 26);
            BlockPos cold = hanging(sea, player, Metal.SILVER, -14, -20), armored = hanging(sea, player, Metal.SILVER, -14, -12), boss = hanging(sea, player, Metal.SILVER, -14, -4),
                    hot = hanging(sea, player, Metal.SILVER, -14, 6), ready = hanging(sea, player, Metal.SILVER, -14, 14);
            Husk plain = target(sea, -4.5, -19.5, 200), plated = target(sea, -4.5, -11.5, 200), waited = target(sea, -4.5, 6.5, 200);
            plated.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(20);
            WitherBoss wither = sea.add(EntityType.WITHER, -4.5, YARD, -3.5), strong = sea.add(EntityType.WITHER, -4.5, YARD, 14.5);
            for (WitherBoss one : List.of(wither, strong)) {
                still(one);
                one.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
                one.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(0);
                one.setHealth(1000);
            }
            for (BlockPos pos : new BlockPos[]{cold, armored, boss, hot, ready}) wake(sea, pos, true);
            int[] hits = new int[2];
            float[] last = {200};
            sea.run(1100, tick -> {
                if (tick == UP - 30) {
                    fuel(sea, hot, "silver");
                    fuel(sea, ready, "silver");
                }
                if (tick == UP + 90) {
                    isUp(sea, cold, armored, boss, hot, ready);
                    for (BlockPos pos : new BlockPos[]{cold, armored, boss}) trigger(sea, pos, true);
                }
                if (plain.getHealth() < last[0]) {
                    // Always as much as the first time, however little is left.
                    helper.assertTrue(Math.abs(last[0] - plain.getHealth() - Math.min(60, last[0])) < 0.1F, "takes %s of %s".formatted(last[0] - plain.getHealth(), last[0]));
                    if (hits[0]++ > 0) helper.assertTrue(tick - hits[1] == 81 || tick - hits[1] == 80, "reloads for " + (tick - hits[1]));
                    hits[1] = tick;
                    last[0] = plain.getHealth();
                }
                if (tick == UP + 110) {
                    helper.assertTrue(lost(wither) == 10, "takes %s of a boss".formatted(lost(wither)));
                    // Sixty, of which so much armor takes a sixth part away when it is hit that hard.
                    helper.assertTrue(Math.abs(lost(plated) - 50.4F) < 0.1F, "armor: " + lost(plated));
                }
                if (tick == UP + 260) {
                    trigger(sea, hot, true);
                    trigger(sea, ready, true);
                }
                if (tick == UP + 280) helper.assertTrue(lost(waited) == 100 && lost(strong) == 120, "after waiting: %s of 200 and %s of a boss with 1000".formatted(lost(waited), lost(strong)));
                // The next one has not waited, but still has fuel.
                if (tick == UP + 370) helper.assertTrue(Math.abs(lost(waited) - 160) < 0.1F && lost(strong) == 150, "right after that: %s and %s".formatted(lost(waited), lost(strong)));
                return tick > UP + 370 && hits[0] >= 3;
            });
        }

        /** A turret that lies on its side in the air. */
        static void aboard(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 11, 24);
            ServerPlayer player = sea.player(0, YARD, 22);
            BlockPos first = CreateTests.Inside.at(sea, -10, 0).above(5);
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) sea.level.setBlockAndUpdate(first.offset(x, 0, z), Blocks.IRON_BLOCK.defaultBlockState());
            sea.level.setBlockAndUpdate(first, Blocks.REDSTONE_BLOCK.defaultBlockState());
            PylonTests.place(player, CreateTests.Inside.packed(sea, player, Metal.SILVER), first);
            put(sea, player, first.above());
            BlockPos[] at = {first.above(), null};
            boolean[] shot = new boolean[1];
            sea.run(600, tick -> {
                if (tick == 5) at[1] = CreateTests.Inside.assemble(sea, first.offset(-1, 0, -1), first.offset(1, 3, 1));
                if (tick < 10) return false;
                if (tick == 10) for (BlockPos pos : BlockPos.betweenClosed(at[1].offset(-8, -8, -8), at[1].offset(8, 8, 8))) if (pylon(sea, pos) != null) at[0] = pos.immutable();
                ServerSubLevel ship = ship(sea, at[0]);
                RigidBodyHandle handle = RigidBodyHandle.of(ship);
                Vector3d fall = handle.getLinearVelocity(new Vector3d()).negate(), spin = handle.getAngularVelocity(new Vector3d()).negate();
                Vector3d up = ship.logicalPose().transformNormal(new Vector3d(0, 1, 0));
                handle.addLinearAndAngularVelocity(fall, up.y > 0.1 && tick > UP + 20 ? spin.add(0, 0, -1) : spin);
                if (tick == UP + 100) {
                    isUp(sea, at[0]);
                    trigger(sea, at[0], true);
                }
                for (SilverSpear spear : sea.level.getEntitiesOfClass(SilverSpear.class, new AABB(first).inflate(20))) {
                    Vec3 way = spear.getDeltaMovement().normalize();
                    helper.assertTrue(way.dot(new Vec3(up.x, up.y, up.z)) > 0.98 && way.x > 0.9, "flies %s, wanted %s".formatted(way, up));
                    shot[0] = true;
                }
                return shot[0];
            });
        }
    }
}
