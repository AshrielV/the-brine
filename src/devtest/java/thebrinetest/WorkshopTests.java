package thebrinetest;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.content.logistics.filter.ListFilterItem;
import io.github.ashrielv.thebrine.metal.Etcher;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.PatternMenu;
import io.github.ashrielv.thebrine.prism.PrismEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/** What an invar blaze makes in a prism with the recipes of Create: Vintage, Immersive Engineering and Farmer's Delight. */
@GameTestHolder("the_brine_workshop")
@PrefixGameTestTemplate(false)
public final class WorkshopTests {
    private WorkshopTests() {
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void vintagePresses(GameTestHelper helper) {
        Inside.presses(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void vintageTables(GameTestHelper helper) {
        Inside.tables(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void vintageHammers(GameTestHelper helper) {
        Inside.hammers(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void engineersWork(GameTestHelper helper) {
        Inside.engineers(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void cooksCut(GameTestHelper helper) {
        Inside.cooks(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void knowsThemAll(GameTestHelper helper) {
        Inside.all(helper);
    }

    static final class Inside {
        private Inside() {
        }

        /** What goes in, how many come out, and what has to be left inside. */
        record Job(ItemStack target, String recipe, List<ItemStack> in, List<FluidStack> fluids, int least, int most, List<ItemStack> left) {
            Job(ItemStack target, String recipe, int out, ItemStack... in) {
                this(target, recipe, List.of(in), List.of(), out, out, List.of());
            }

            Job with(FluidStack... fluids) {
                return new Job(this.target, this.recipe, this.in, List.of(fluids), this.least, this.most, this.left);
            }

            Job upTo(int most) {
                return new Job(this.target, this.recipe, this.in, this.fluids, this.least, most, this.left);
            }

            Job keeps(ItemStack... left) {
                return new Job(this.target, this.recipe, this.in, this.fluids, this.least, this.most, List.of(left));
            }
        }

        static ItemStack item(String name) {
            return EtcherTests.Inside.item(name);
        }

        static ItemStack item(String name, int count) {
            return item(name).copyWithCount(count);
        }

        static ItemStack worn(ItemStack tool, int damage) {
            tool.setDamageValue(damage);
            return tool;
        }

        static FluidStack fluid(String name, int amount) {
            return new FluidStack(BuiltInRegistries.FLUID.getOptional(ResourceLocation.parse(name)).orElseThrow(), amount);
        }

        static void work(GameTestHelper helper, int index, java.util.function.Consumer<List<List<ItemStack>>> look, Job... jobs) {
            Sea sea = CreateTests.Inside.sea(helper, index, 28);
            ServerPlayer player = sea.player(-20, YARD, 0);
            List<BlockPos> pylons = new ArrayList<>(), boxes = new ArrayList<>();
            for (int i = 0; i < jobs.length; i++) {
                pylons.add(PrismTests.Inside.hanging(sea, player, Metal.INVAR, -12, -20 + 10 * i));
                boxes.add(EtcherTests.Inside.chest(sea, pylons.getLast(), 4));
                Job job = jobs[i];
                EtcherTests.Inside.choose(sea, pylons.get(i), job.target, job.recipe);
                for (ItemStack one : job.in) {
                    int in = EtcherTests.Inside.offer(sea, pylons.get(i), one, one.getCount());
                    helper.assertTrue(in == one.getCount(), job.recipe + " takes " + in + " of " + one);
                }
            }
            for (BlockPos pos : pylons) PrismTests.Inside.wake(sea, pos, true);
            Plan plan = new Plan();
            plan.then(30, () -> {
                for (int i = 0; i < jobs.length; i++) {
                    PrismTests.Inside.fuel(sea, pylons.get(i), "invar");
                    IFluidHandler port = sea.level.getCapability(Capabilities.FluidHandler.BLOCK, EtcherTests.Inside.chamber(sea, pylons.get(i)).getBlockPos(), Direction.SOUTH);
                    for (FluidStack fluid : jobs[i].fluids) helper.assertTrue(port.fill(fluid.copy(), IFluidHandler.FluidAction.EXECUTE) == fluid.getAmount(), jobs[i].recipe + " does not take " + fluid);
                }
            });
            plan.then(UP + 12, () -> {
                PrismTests.Inside.isUp(sea, pylons.toArray(BlockPos[]::new));
                for (BlockPos pos : pylons) PrismTests.Inside.trigger(sea, pos, true);
            });
            plan.then(Etcher.END + 6, () -> {
                List<List<ItemStack>> all = new ArrayList<>();
                for (int i = 0; i < jobs.length; i++) {
                    IItemHandler items = sea.level.getCapability(Capabilities.ItemHandler.BLOCK, boxes.get(i), null);
                    all.add(new ArrayList<>());
                    for (int slot = 0; slot < items.getSlots(); slot++) if (!items.getStackInSlot(slot).isEmpty()) all.getLast().add(items.getStackInSlot(slot));
                    DevTest.LOG.info("WORKSHOP {} has made {}, says {}", jobs[i].recipe, all.getLast(), EtcherTests.Inside.notes(sea, pylons.get(i)));
                }
                for (int i = 0; i < jobs.length; i++) {
                    Job job = jobs[i];
                    int made = all.get(i).stream().filter(one -> one.is(job.target.getItem())).mapToInt(ItemStack::getCount).sum();
                    helper.assertTrue(made >= job.least && made <= job.most, job.recipe + " has made " + made);
                    var store = EtcherTests.Inside.chamber(sea, pylons.get(i)).store();
                    helper.assertTrue(store.count(one -> true) == job.left.stream().mapToInt(ItemStack::getCount).sum(), job.recipe + " leaves " + store.count(one -> true));
                    for (ItemStack left : job.left) helper.assertTrue(store.count(one -> ItemStack.isSameItemSameComponents(one, left)) == left.getCount(), job.recipe + " does not leave " + left + " with damage " + left.getDamageValue());
                }
                look.accept(all);
            });
            sea.run(890, plan::run);
        }

        static void presses(GameTestHelper helper) {
            ItemStack star = new ItemStack(Items.NETHER_STAR), head = item("vintage:convex_curving_head");
            work(helper, 0, all -> {
            }, new Job(item("vintage:andesite_spring"), "vintage:coiling/andesite_rod", 12, item("vintage:andesite_rod", 12)),
                    new Job(new ItemStack(Items.BUCKET), "vintage:curving/iron_sheet", 10, item("create:iron_sheet", 10), head).keeps(worn(head.copy(), head.isDamageableItem() ? 50 : 0)),
                    new Job(new ItemStack(Items.EMERALD), "vintage:curving/diamond", 7, new ItemStack(Items.DIAMOND, 7), star).keeps(star),
                    new Job(item("vintage:netherite_sheet"), "vintage:hammering/netherite_ingot", 5, new ItemStack(Items.NETHERITE_INGOT, 5)),
                    new Job(item("vintage:copper_sulfate"), "vintage:pressurizing/copper_sulfate", 4, new ItemStack(Items.COPPER_INGOT, 4)).with(fluid("vintage:sulfuric_acid", 800), new FluidStack(Fluids.WATER, 800)));
        }

        static void tables(GameTestHelper helper) {
            work(helper, 1, all -> helper.assertTrue(all.get(4).stream().filter(one -> one.is(Items.GREEN_DYE)).mapToInt(ItemStack::getCount).sum() == 5, "no green dye"),
                    new Job(item("vintage:concave_curving_head"), "vintage:turning/concave_curving_head", 3, new ItemStack(Items.IRON_BLOCK, 3)),
                    new Job(new ItemStack(Items.SNOWBALL), "vintage:vibrating/snow", 20, new ItemStack(Items.SNOW, 10)),
                    new Job(item("create:acacia_window_pane"), "vintage:laser_cutting/acacia_window", 24, item("create:acacia_window", 4)),
                    new Job(new ItemStack(Items.POWDER_SNOW_BUCKET), "vintage:vacuumizing/powder_snow", 3, new ItemStack(Items.BUCKET, 3), new ItemStack(Items.SNOW_BLOCK, 3)),
                    new Job(new ItemStack(Items.BLUE_DYE), "vintage:centrifugation/cyan_dye", 5, new ItemStack(Items.CYAN_DYE, 10)));
        }

        static void hammers(GameTestHelper helper) {
            var registries = helper.getLevel().registryAccess();
            var sharp = registries.lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS);
            ItemStack sword = worn(new ItemStack(Items.DIAMOND_SWORD), 33), plate = new ItemStack(Items.IRON_CHESTPLATE);
            sword.enchant(sharp, 4);
            var trim = new net.minecraft.world.item.armortrim.ArmorTrim(registries.lookupOrThrow(net.minecraft.core.registries.Registries.TRIM_MATERIAL).getOrThrow(net.minecraft.world.item.armortrim.TrimMaterials.GOLD),
                    registries.lookupOrThrow(net.minecraft.core.registries.Registries.TRIM_PATTERN).getOrThrow(net.minecraft.world.item.armortrim.TrimPatterns.COAST));
            plate.set(net.minecraft.core.component.DataComponents.TRIM, trim);
            work(helper, 2, all -> {
                ItemStack better = all.get(0).stream().filter(one -> one.is(Items.NETHERITE_SWORD)).findFirst().orElseThrow();
                helper.assertTrue(better.getDamageValue() == 33 && better.getEnchantments().getLevel(sharp) == 4, "the sword is another one: " + better.getComponents());
                helper.assertTrue(all.get(1).stream().anyMatch(one -> trim.equals(one.get(net.minecraft.core.component.DataComponents.TRIM))), "no trim");
            }, new Job(new ItemStack(Items.NETHERITE_SWORD), "minecraft:netherite_sword_smithing", 1, sword, new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE), new ItemStack(Items.NETHERITE_INGOT)),
                    new Job(plate, "minecraft:coast_armor_trim_smithing_template_smithing_trim/minecraft/iron_chestplate/minecraft/gold", 1, new ItemStack(Items.IRON_CHESTPLATE), new ItemStack(Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE), new ItemStack(Items.GOLD_INGOT)),
                    new Job(new ItemStack(Items.BIRCH_SAPLING), "vintage:vibrating/leaves_vibrating/minecraft/birch_sapling", 1, new ItemStack(Items.BIRCH_LEAVES, 64)).upTo(40),
                    new Job(item("create:polished_rose_quartz"), "vintage:grinder_polishing/rose_quartz", 9, item("create:rose_quartz", 9)),
                    new Job(item("vintage:recipe_card"), "vintage:sequenced_assembly/recipe_card", 4, item("create:brass_sheet", 4), new ItemStack(Items.REDSTONE, 12)));
        }

        static void engineers(GameTestHelper helper) {
            ItemStack rod = item("immersiveengineering:mold_rod"), blueprint = blusunrize.immersiveengineering.api.crafting.BlueprintCraftingRecipe.getTypedBlueprint("components");
            work(helper, 3, all -> helper.assertTrue(all.get(1).stream().anyMatch(one -> one.is(item("immersiveengineering:slag").getItem())), "no slag"),
                    new Job(item("immersiveengineering:ingot_constantan"), "immersiveengineering:alloysmelter/constantan", 12, new ItemStack(Items.COPPER_INGOT, 6), item("immersiveengineering:ingot_nickel", 6)),
                    new Job(item("immersiveengineering:ingot_steel"), "immersiveengineering:arcfurnace/steel", 5, new ItemStack(Items.IRON_INGOT, 5), item("immersiveengineering:dust_coke", 5)),
                    new Job(new ItemStack(Items.BLAZE_ROD), "immersiveengineering:metalpress/blaze_rod", 4, new ItemStack(Items.BLAZE_POWDER, 20), rod).keeps(rod),
                    new Job(new ItemStack(Items.BLACK_CONCRETE), "immersiveengineering:bottling/black_concrete_powder", 8, new ItemStack(Items.BLACK_CONCRETE_POWDER, 8)).with(new FluidStack(Fluids.WATER, 1000)),
                    new Job(item("immersiveengineering:component_iron"), "immersiveengineering:blueprint/component_iron", 3, item("immersiveengineering:plate_iron", 6), new ItemStack(Items.COPPER_INGOT, 3), blueprint).keeps(blueprint));
        }

        static void cooks(GameTestHelper helper) {
            ItemStack knife = item("farmersdelight:iron_knife"), axe = new ItemStack(Items.IRON_AXE), shovel = new ItemStack(Items.IRON_SHOVEL);
            work(helper, 4, all -> helper.assertTrue(all.get(1).stream().filter(one -> one.is(item("farmersdelight:tree_bark").getItem())).mapToInt(ItemStack::getCount).sum() == 6, "no bark"),
                    new Job(item("farmersdelight:apple_pie_slice"), "farmersdelight:cutting/apple_pie", 20, item("farmersdelight:apple_pie", 5), knife).keeps(worn(knife.copy(), 5)),
                    new Job(new ItemStack(Items.STRIPPED_ACACIA_LOG), "farmersdelight:cutting/acacia_log", 6, new ItemStack(Items.ACACIA_LOG, 6), axe).keeps(worn(axe.copy(), 6)),
                    new Job(new ItemStack(Items.FLINT), "farmersdelight:cutting/gravel", 1, new ItemStack(Items.GRAVEL, 64), shovel).upTo(20).keeps(worn(shovel.copy(), 64)),
                    new Job(item("immersiveengineering:alu_catwalk"), "immersiveengineering:crafting/alu_catwalk", 12, item("immersiveengineering:stick_aluminum", 10), item("immersiveengineering:slab_alu_scaffolding_standard", 6)));
        }

        /** Every recipe that says what comes out has to be among the choices for that, and none of those that are left out. */
        static void all(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 5, 28);
            BlockPos pylon = PrismTests.Inside.hanging(sea, sea.player(-20, YARD, 0), Metal.INVAR, -12, 0);
            java.util.Map<String, int[]> counts = new java.util.TreeMap<>();
            List<String> missing = new ArrayList<>(), wrong = new ArrayList<>();
            var registries = helper.getLevel().registryAccess();
            for (var holder : helper.getLevel().getRecipeManager().getRecipes()) {
                var recipe = holder.value();
                String type = BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType()).toString();
                if (!type.startsWith("vintage:") && !type.startsWith("immersiveengineering:") && !type.startsWith("farmersdelight:cutting") && !type.equals("minecraft:smithing")) continue;
                ItemStack made;
                try {
                    made = recipe.getResultItem(registries);
                } catch (RuntimeException e) {
                    made = ItemStack.EMPTY;
                }
                int[] count = counts.computeIfAbsent(type, one -> new int[3]);
                count[0]++;
                if (made == null || made.isEmpty()) continue;
                count[1]++;
                etcher(sea, pylon).setFilter(made.copyWithCount(1));
                if (etcher(sea, pylon).options(made).stream().anyMatch(option -> option.id().equals(holder.id()))) {
                    count[2]++;
                    if (type.matches("immersiveengineering:(crusher|sawmill|coke_oven|blast_furnace|cloche|squeezer|fermenter|refinery|mixer)")) wrong.add(holder.id().toString());
                } else missing.add(type + " " + holder.id());
            }
            counts.forEach((type, count) -> DevTest.LOG.info("WORKSHOP knows {} of {} with a result, {} in all, of {}", count[2], count[1], count[0], type));
            missing.removeIf(one -> one.matches("immersiveengineering:(crusher|sawmill|coke_oven|blast_furnace|cloche|squeezer|fermenter|refinery|mixer).*"));
            // Trims have names of their own.
            missing.removeIf(one -> one.endsWith("_smithing_trim"));
            missing.forEach(one -> DevTest.LOG.info("WORKSHOP misses {}", one));
            helper.assertTrue(wrong.isEmpty(), "knows " + wrong);
            // Nobody has electrum rods here, and gravel is only about the flint.
            missing.removeAll(List.of("vintage:coiling vintage:coiling/electrum_rod", "farmersdelight:cutting farmersdelight:cutting/gravel"));
            helper.assertTrue(missing.isEmpty(), "does not know " + missing);
            helper.succeed();
        }

        private static Etcher etcher(Sea sea, BlockPos pylon) {
            return EtcherTests.Inside.etcher(sea, pylon);
        }
    }

    private static final int UP = 90, YARD = Sea.YARD;
}
