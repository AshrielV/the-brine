package thebrinetest;

import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.compat.create.ShieldMode;
import io.github.ashrielv.thebrine.metal.Bastion;
import io.github.ashrielv.thebrine.metal.BastionWalls;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.UraniumBlaze;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rbasamoyai.createbigcannons.index.CBCEntityTypes;
import rbasamoyai.createbigcannons.index.CBCItems;
import rbasamoyai.createbigcannons.munitions.big_cannon.FuzedBigCannonProjectile;
import rbasamoyai.createbigcannons.munitions.fragment_burst.CBCProjectileBurst;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static thebrinetest.Sea.YARD;

/** The field of force around the pylon of a constantan blaze, with Create, the molten metal of Embers, the sub-levels of Sable, and the shells of Create Big Cannons. */
@GameTestHolder("the_brine_bastion")
@PrefixGameTestTemplate(false)
public final class BastionTests {
    private BastionTests() {
    }

    /** Whatever comes in from the outside ends at a wall, which takes the damage. Nothing keeps shots from getting out. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void shieldShots(GameTestHelper helper) {
        Inside.shots(helper);
    }

    /** Blocks behind a wall stay whole, even if that breaks. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void shieldBlasts(GameTestHelper helper) {
        Inside.blasts(helper);
    }

    /** Only if its panel says so. Its owner, their team and their pets can walk through. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void shieldEntities(GameTestHelper helper) {
        Inside.entities(helper);
    }

    /** With fuel it is larger, and becomes one with those of friends. Each of them makes all walls stronger. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void shieldJoins(GameTestHelper helper) {
        Inside.joins(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 400, batch = "ships")
    public static void shieldAboard(GameTestHelper helper) {
        Inside.aboard(helper);
    }

    /** They bounce off. If they are too heavy, the wall breaks. */
    @GameTest(template = "pad", timeoutTicks = 900, batch = "ships")
    public static void shieldHulls(GameTestHelper helper) {
        Inside.hulls(helper);
    }

    /** They do not explode, and what explodes outside does not scorch anything inside. */
    @GameTest(template = "pad", timeoutTicks = 500, batch = "cannons")
    public static void shieldCannons(GameTestHelper helper) {
        Inside.cannons(helper);
    }

    /** With Alex's Caves it is the bomb of that. */
    @GameTest(template = "pad", timeoutTicks = 700, batch = "nuke")
    public static void shieldMeltdown(GameTestHelper helper) {
        Inside.meltdown(helper);
    }

    /** The game goes through all classes with tests in them, also without Create, so nothing above may mention it. */
    private static final class Inside {
        static Sea sea(GameTestHelper helper, int index, int size) {
            return CreateTests.Inside.sea(helper, index, size);
        }

        static BlockPos pylon(Sea sea, ServerPlayer player, int x, int z) {
            return CreateTests.Inside.pylon(sea, player, Metal.CONSTANTAN, x, z);
        }

        static Bastion bastion(Sea sea, BlockPos pos) {
            return (Bastion) CreateTests.Inside.working(sea, pos).pylon().job();
        }

        static void fuel(Sea sea, BlockPos pos) {
            sea.helper.assertTrue(CreateTests.Inside.fill(sea, pos, CreateTests.Inside.molten("constantan"), 1000) == 1000, "takes no constantan");
        }

        static <T extends Entity> T shoot(Sea sea, T shot, Entity owner, Vec3 from, Vec3 speed) {
            shot.moveTo(sea.origin.add(from));
            shot.setDeltaMovement(speed);
            if (shot instanceof Projectile projectile) projectile.setOwner(owner);
            sea.level.addFreshEntity(shot);
            return shot;
        }

        static <T extends Entity> T shoot(Sea sea, EntityType<T> type, Entity owner, double x, double z, double speedX) {
            return shoot(sea, type.create(sea.level), owner, new Vec3(x, YARD + 1.5, z), new Vec3(speedX, 0, 0));
        }

        static String text(Bastion bastion) {
            StringBuilder text = new StringBuilder();
            for (Direction side : Direction.values()) text.append(side.getName().charAt(0)).append(bastion.health(side)).append(' ');
            return text.append("of ").append(bastion.strength()).append(" half ").append(bastion.cube().half()).append(" joined ").append(bastion.joined()).toString();
        }

        static void shots(GameTestHelper helper) {
            Sea sea = sea(helper, 0, 24);
            ServerPlayer owner = sea.player(-14, YARD, -8);
            BlockPos pos = pylon(sea, owner, 0, 0);
            Plan plan = new Plan();
            List<Entity> shots = new ArrayList<>();
            float[] left = {0};
            Consumer<Consumer<Float>> check = action -> {
                for (Entity shot : shots) helper.assertTrue(shot.isRemoved(), shot + " is still there at " + sea.offset(shot));
                shots.clear();
                action.accept(left[0] - bastion(sea, pos).health(Direction.WEST));
            };
            plan.then(4, () -> helper.assertTrue(!bastion(sea, pos).stands(Direction.WEST), "it is there at once"));
            plan.then(16, () -> {
                DevTest.LOG.info("BASTION shots: {}", text(bastion(sea, pos)));
                for (Direction side : Direction.values()) helper.assertTrue(bastion(sea, pos).health(side) == 10, "no wall to the " + side);
                helper.assertTrue(bastion(sea, pos).cube().half() == 4.5, "wrong size");
                left[0] = 10;
                shots.add(shoot(sea, EntityType.ARROW, owner, -9, 0.5, 2));
            });
            plan.then(8, () -> check.accept(hurt -> {
                DevTest.LOG.info("BASTION an arrow does {}", hurt);
                helper.assertTrue(hurt >= 3 && hurt <= 5, "arrow: " + hurt);
                left[0] = bastion(sea, pos).health(Direction.WEST);
                // These have nothing to offer.
                for (EntityType<?> type : List.of(EntityType.SNOWBALL, EntityType.EGG, EntityType.ENDER_PEARL, EntityType.POTION, EntityType.DRAGON_FIREBALL)) shots.add(shoot(sea, type, owner, -9, 0.5, 1.4));
            }));
            Vec3 stood = owner.position();
            plan.then(10, () -> check.accept(hurt -> {
                helper.assertTrue(hurt == 0, "harmless ones: " + hurt);
                helper.assertTrue(owner.position().distanceTo(stood) < 1, "the pearl has worked");
                shots.add(shoot(sea, EntityType.WIND_CHARGE, owner, -9, 0.5, 1));
            }));
            plan.then(8, () -> check.accept(hurt -> {
                helper.assertTrue(hurt == 1, "wind charge: " + hurt);
                // From the inside, against a wall, and past it.
                shots.add(shoot(sea, EntityType.ARROW, owner, -1, 0.5, -2));
                Entity over = shoot(sea, EntityType.ARROW, owner, -9, 0.5, 0);
                over.discard();
                shoot(sea, EntityType.SNOWBALL.create(sea.level), owner, new Vec3(-9, YARD + 8, 0.5), new Vec3(3, 0, 0));
            }));
            plan.then(2, () -> {
                helper.assertTrue(!shots.getFirst().isRemoved() && sea.offset(shots.getFirst()).x < -4, "did not get out: " + sea.offset(shots.getFirst()));
                helper.assertTrue(sea.level.getEntitiesOfClass(Projectile.class, MetalTests.around(sea)).size() == 2, "the one above it is gone");
                shots.clear();
            });
            plan.then(10, () -> {
                // In front of the wall there is something else.
                sea.level.getEntitiesOfClass(Projectile.class, MetalTests.around(sea)).forEach(Entity::discard);
                sea.level.setBlockAndUpdate(CreateTests.Inside.at(sea, -5, 0).above(), Blocks.GLASS.defaultBlockState());
                shots.add(shoot(sea, EntityType.ARROW, owner, -9, 0.5, 3));
            });
            plan.then(10, () -> {
                helper.assertTrue(!shots.getFirst().isRemoved() && bastion(sea, pos).health(Direction.WEST) == left[0] - 1, "went through a block");
                shots.getFirst().discard();
                shots.clear();
                sea.level.removeBlock(CreateTests.Inside.at(sea, -5, 0).above(), false);
                // Much more than it can take. The next one gets through, if it is not too late.
                shots.add(shoot(sea, EntityType.ARROW, owner, -9, 0.5, 10));
            });
            plan.then(2, () -> check.accept(hurt -> {
                helper.assertTrue(bastion(sea, pos).health(Direction.WEST) == 0 && bastion(sea, pos).health(Direction.EAST) == 10, "still there: " + text(bastion(sea, pos)));
                // Saved and loaded again.
                var tag = CreateTests.Inside.working(sea, pos).saveWithFullMetadata(sea.level.registryAccess());
                CreateTests.Inside.working(sea, pos).loadWithComponents(tag, sea.level.registryAccess());
                helper.assertTrue(bastion(sea, pos).health(Direction.WEST) == 0 && bastion(sea, pos).health(Direction.EAST) == 10, "forgot its walls: " + text(bastion(sea, pos)));
                shots.add(shoot(sea, EntityType.SNOWBALL, owner, -9, 0.5, 2));
            }));
            plan.then(5, () -> {
                helper.assertTrue(shots.getFirst().isRemoved() || sea.offset(shots.getFirst()).x > -3, "stopped by a broken wall");
                shots.getFirst().discard();
                shots.clear();
            });
            plan.then(31, () -> helper.assertTrue(!bastion(sea, pos).stands(Direction.WEST), "back too soon"));
            plan.then(6, () -> {
                helper.assertTrue(bastion(sea, pos).health(Direction.WEST) == 10, "not back in time");
                ThrownTrident trident = new ThrownTrident(sea.level, owner, new ItemStack(Items.TRIDENT));
                trident.pickup = AbstractArrow.Pickup.ALLOWED;
                shots.add(shoot(sea, trident, owner, new Vec3(-9, YARD + 1.5, 0.5), new Vec3(2, 0, 0)));
                left[0] = 10;
            });
            ThrownTrident[] loyal = new ThrownTrident[1];
            plan.then(20, () -> check.accept(hurt -> {
                helper.assertTrue(hurt == 8, "trident: " + hurt);
                List<ItemEntity> items = sea.level.getEntitiesOfClass(ItemEntity.class, MetalTests.around(sea), item -> item.getItem().is(Items.TRIDENT));
                helper.assertTrue(items.size() == 1 && sea.offset(items.getFirst()).x < -4, "the trident is lost: " + items.stream().map(sea::offset).toList());
                items.getFirst().discard();
                ItemStack stack = new ItemStack(Items.TRIDENT);
                stack.enchant(sea.level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.LOYALTY), 3);
                loyal[0] = new ThrownTrident(sea.level, owner, stack);
                loyal[0].pickup = AbstractArrow.Pickup.ALLOWED;
                shoot(sea, loyal[0], owner, new Vec3(-9, YARD + 1.5, -1.5), new Vec3(2, 0, 0));
            }));
            plan.then(60, () -> {
                helper.assertTrue(owner.getInventory().contains(new ItemStack(Items.TRIDENT)) || owner.getInventory().items.stream().anyMatch(stack -> stack.is(Items.TRIDENT)), "it does not come back: " + loyal[0].isRemoved() + " " + sea.offset(loyal[0]));
                CreateTests.Inside.signal(sea, pos, false);
            });
            plan.then(3, () -> {
                helper.assertTrue(!bastion(sea, pos).stands(Direction.WEST) && !bastion(sea, pos).stands(Direction.UP), "works without a signal");
                shots.add(shoot(sea, EntityType.SNOWBALL, owner, -9, 0.5, 2));
            });
            plan.then(5, () -> helper.assertTrue(shots.getFirst().isRemoved() || sea.offset(shots.getFirst()).x > -3, "stopped by nothing"));
            sea.run(690, plan::run);
        }

        static void blasts(GameTestHelper helper) {
            Sea sea = sea(helper, 1, 24);
            ServerPlayer owner = sea.player(-14, YARD, -14);
            BlockPos pos = pylon(sea, owner, 0, 0), in = CreateTests.Inside.at(sea, -4, 0), out = CreateTests.Inside.at(sea, -5, 0);
            Mob inside = sea.still(EntityType.PIG, -3, YARD, 1.5), outside = sea.still(EntityType.PIG, -6, YARD, 3.5);
            Runnable build = () -> {
                for (int y = 0; y < 3; y++) for (BlockPos one : List.of(in, out)) sea.level.setBlockAndUpdate(one.above(y), Blocks.GLASS.defaultBlockState());
            };
            java.util.function.Supplier<String> glass = () -> {
                int[] left = new int[2];
                for (int y = 0; y < 3; y++) for (int i = 0; i < 2; i++) if (sea.level.getBlockState((i == 0 ? in : out).above(y)).is(Blocks.GLASS)) left[i]++;
                return left[0] + "+" + left[1];
            };
            Vec3 at = sea.origin.add(-6.5, YARD + 1, 0.5);
            Plan plan = new Plan();
            plan.then(20, () -> {
                build.run();
                // Only the wind.
                sea.level.explode(null, null, new net.minecraft.world.level.ExplosionDamageCalculator(), at, 1.2F, false, Level.ExplosionInteraction.TRIGGER);
                helper.assertTrue(bastion(sea, pos).health(Direction.WEST) == 10, "a breeze harms it");
                sea.level.explode(null, at.x, at.y, at.z, 4, Level.ExplosionInteraction.TNT);
                DevTest.LOG.info("BASTION blasts: {}, glass {}, pigs {} {}", text(bastion(sea, pos)), glass.get(), inside.getHealth(), outside.getHealth());
                helper.assertTrue(glass.get().equals("3+0"), "glass left: " + glass.get());
                helper.assertTrue(inside.getHealth() == inside.getMaxHealth() && outside.getHealth() < outside.getMaxHealth(), "pigs: " + inside.getHealth() + " " + outside.getHealth());
                helper.assertTrue(!bastion(sea, pos).stands(Direction.WEST) && bastion(sea, pos).stands(Direction.EAST) && bastion(sea, pos).stands(Direction.UP), text(bastion(sea, pos)));
                helper.assertTrue(sea.level.getBlockState(pos).is(Content.BLAZE_PYLON.get()), "the pylon is gone");
            });
            plan.then(5, () -> {
                // Now there is nothing in its way.
                sea.level.explode(null, at.x, at.y, at.z, 4, Level.ExplosionInteraction.TNT);
                helper.assertTrue(glass.get().equals("0+0"), "a broken wall helps: " + glass.get());
            });
            plan.then(45, () -> {
                build.run();
                helper.assertTrue(bastion(sea, pos).stands(Direction.WEST), "not back");
                // From the inside it can do whatever it wants.
                sea.level.explode(null, sea.origin.x - 2.5, sea.origin.y + YARD + 1.5, sea.origin.z + 0.5, 3, Level.ExplosionInteraction.TNT);
                helper.assertTrue(glass.get().startsWith("0") && bastion(sea, pos).health(Direction.WEST) == 10, "inside: " + glass.get() + " " + text(bastion(sea, pos)));
            });
            sea.run(390, plan::run);
        }

        static void entities(GameTestHelper helper) {
            Sea sea = sea(helper, 2, 24);
            ServerPlayer owner = sea.player(-10, YARD, -14), stranger = sea.player(-8, YARD, 3), mate = sea.player(-8, YARD, 10);
            var board = sea.level.getScoreboard();
            if (board.getPlayerTeam("shield_ours") != null) board.removePlayerTeam(board.getPlayerTeam("shield_ours"));
            var ours = board.addPlayerTeam("shield_ours");
            for (ServerPlayer one : List.of(owner, mate)) board.addPlayerToTeam(one.getScoreboardName(), ours);
            BlockPos pos = pylon(sea, owner, 0, 0);
            Mob husk = sea.still(EntityType.HUSK, -8, YARD, 0.5), pig = sea.still(EntityType.PIG, -8, YARD, -3);
            var wolf = sea.still(EntityType.WOLF, -8, YARD, -1.5);
            wolf.tame(owner);
            var boat = EntityType.BOAT.create(sea.level);
            shoot(sea, boat, null, new Vec3(-8, YARD, 2), Vec3.ZERO);
            var server = sea.level.getServer();
            // How far each of them gets towards the pylon.
            java.util.function.ToDoubleFunction<Entity> walk = one -> {
                Vec3 before = one.position();
                for (int i = 0; i < 12; i++) one.move(MoverType.SELF, new Vec3(0.5, 0, 0));
                double way = one.getX() - before.x;
                one.moveTo(before);
                return way;
            };
            Plan plan = new Plan();
            plan.then(20, () -> {
                server.setPvpAllowed(true);
                for (Entity one : List.of(husk, pig, wolf, boat, owner, stranger, mate)) helper.assertTrue(walk.applyAsDouble(one) > 5, "stops " + one + " for no reason");
                helper.assertTrue(sea.level.getEntitiesOfClass(BastionWalls.class, MetalTests.around(sea)).isEmpty(), "walls that nobody needs");
                CreateTests.Inside.set(sea, pos, ShieldMode.ENTITIES);
            });
            plan.then(45, () -> {
                for (Entity one : List.of(husk, pig, wolf, boat, owner, stranger, mate)) DevTest.LOG.info("BASTION {} gets {} far", one, walk.applyAsDouble(one));
                for (Entity one : List.of(husk, pig, boat, stranger)) helper.assertTrue(walk.applyAsDouble(one) < 4.1, "does not stop " + one);
                for (Entity one : List.of(wolf, owner, mate)) helper.assertTrue(walk.applyAsDouble(one) > 5, "stops " + one);
                ItemEntity item = shoot(sea, new ItemEntity(sea.level, 0, 0, 0, new ItemStack(Items.STICK)), null, new Vec3(-8, YARD, 2), Vec3.ZERO);
                helper.assertTrue(walk.applyAsDouble(item) > 5, "stops items");
                item.discard();
                BastionWalls walls = sea.level.getEntitiesOfClass(BastionWalls.class, MetalTests.around(sea)).getFirst();
                PartEntity<?> west = walls.getParts()[Direction.WEST.ordinal()];
                sea.put(stranger, -4.6, YARD, 0.5);
                stranger.setYRot(-90);
                sea.put(owner, -4.6, YARD, -2);
                stranger.attack(west);
                helper.assertTrue(bastion(sea, pos).health(Direction.WEST) < 10, "cannot be hit");
                float left = bastion(sea, pos).health(Direction.WEST);
                owner.attack(west);
                helper.assertTrue(bastion(sea, pos).health(Direction.WEST) == left, "its owner hits it");
                server.setPvpAllowed(false);
            });
            plan.then(45, () -> {
                sea.put(stranger, -8, YARD, 3);
                stranger.moveTo(sea.origin.add(-8, YARD, 3));
                helper.assertTrue(walk.applyAsDouble(stranger) > 5, "stops players where they must not fight");
                CreateTests.Inside.set(sea, pos, ShieldMode.PROJECTILES);
            });
            plan.then(3, () -> {
                helper.assertTrue(walk.applyAsDouble(husk) > 5 && sea.level.getEntitiesOfClass(BastionWalls.class, MetalTests.around(sea)).isEmpty(), "still stops them");
                CreateTests.Inside.set(sea, pos, ShieldMode.ENTITIES);
            });
            plan.then(3, () -> {
                helper.assertTrue(walk.applyAsDouble(husk) < 4.1, "does not stop them again");
                sea.level.removeBlock(pos, false);
            });
            plan.then(5, () -> {
                helper.assertTrue(walk.applyAsDouble(husk) > 5 && sea.level.getEntitiesOfClass(BastionWalls.class, MetalTests.around(sea)).isEmpty(), "the walls are still there");
                board.removePlayerTeam(ours);
            });
            sea.run(390, plan::run);
        }

        static void joins(GameTestHelper helper) {
            Sea sea = sea(helper, 3, 36);
            ServerPlayer owner = sea.player(-20, YARD, -20), stranger = sea.player(-20, YARD, 20);
            BlockPos one = pylon(sea, owner, 0, 0), two = pylon(sea, owner, 12, 0), three = pylon(sea, owner, 24, 4), theirs = pylon(sea, stranger, 0, 10), plain = pylon(sea, owner, 0, -8);
            Plan plan = new Plan();
            Entity[] shot = new Entity[1];
            plan.then(20, () -> {
                for (BlockPos pos : List.of(one, two, three, theirs, plain)) helper.assertTrue(bastion(sea, pos).joined() == 1 && bastion(sea, pos).strength() == 10, "joined without fuel");
                fuel(sea, one);
                fuel(sea, theirs);
            });
            plan.then(20, () -> {
                DevTest.LOG.info("BASTION joins: one {}, theirs {}", text(bastion(sea, one)), text(bastion(sea, theirs)));
                helper.assertTrue(bastion(sea, one).cube().half() == 8.5 && bastion(sea, one).joined() == 1 && bastion(sea, one).health(Direction.UP) == 10, text(bastion(sea, one)));
                fuel(sea, two);
            });
            plan.then(20, () -> {
                helper.assertTrue(bastion(sea, one).joined() == 2 && bastion(sea, one).health(Direction.UP) == 20 && bastion(sea, two).health(Direction.UP) == 20, text(bastion(sea, one)));
                fuel(sea, three);
            });
            plan.then(20, () -> {
                // The first and the last do not touch.
                for (BlockPos pos : List.of(one, two, three)) helper.assertTrue(bastion(sea, pos).joined() == 3 && bastion(sea, pos).health(Direction.UP) == 30, text(bastion(sea, pos)));
                helper.assertTrue(bastion(sea, theirs).joined() == 1 && bastion(sea, plain).joined() == 1, "joined with the wrong ones");
                var cube = bastion(sea, one).cube();
                int east = 0, up = 0, both = 0;
                for (int x = 0; x < 17; x++) for (int y = 0; y < 17; y++) {
                    if (cube.isThere(Direction.EAST, x, y)) east++;
                    if (cube.isThere(Direction.UP, x, y)) up++;
                    // Those of the first two are in the same height, and only one of them has the cells there.
                    if (x >= 12 && cube.isThere(Direction.UP, x, y) == bastion(sea, two).cube().isThere(Direction.UP, x - 12, y)) both++;
                }
                DevTest.LOG.info("BASTION cells of the first one: {} in the east, {} at the top, {} wrong", east, up, both);
                helper.assertTrue(east == 0 && both == 0, "cells: " + east + " " + up + " " + both);
                // Through all three of them.
                shot[0] = shoot(sea, EntityType.SNOWBALL.create(sea.level), owner, new Vec3(2, YARD + 3, 2), new Vec3(4, 0, 0));
            });
            plan.then(4, () -> {
                helper.assertTrue(!shot[0].isRemoved() && sea.offset(shot[0]).x > 16, "stopped at " + sea.offset(shot[0]));
                shot[0].discard();
                shot[0] = shoot(sea, EntityType.ARROW.create(sea.level), owner, new Vec3(12.5, YARD + 14, 0.5), new Vec3(0, -3, 0));
            });
            plan.then(5, () -> {
                float first = bastion(sea, one).health(Direction.UP), second = bastion(sea, two).health(Direction.UP);
                helper.assertTrue(shot[0].isRemoved() && first == 30 && second < 26 && second > 18, "from above: " + first + " " + second);
                CreateTests.Inside.signal(sea, two, false);
            });
            plan.then(4, () -> {
                helper.assertTrue(bastion(sea, one).joined() == 1 && bastion(sea, one).health(Direction.UP) == 10 && bastion(sea, three).joined() == 1, "still joined: " + text(bastion(sea, one)));
                sea.level.explode(null, sea.origin.x + 10.5, sea.origin.y + YARD + 2, sea.origin.z + 0.5, 4, Level.ExplosionInteraction.TNT);
                helper.assertTrue(!bastion(sea, one).stands(Direction.EAST), "its wall is not back: " + text(bastion(sea, one)));
            });
            sea.run(690, plan::run);
        }

        // Sub-levels

        static ServerSubLevel assemble(Sea sea, BlockPos first, BlockPos last) {
            List<BlockPos> blocks = new ArrayList<>();
            BlockPos.betweenClosed(first, last).forEach(pos -> blocks.add(pos.immutable()));
            return SubLevelAssemblyHelper.assembleBlocks(sea.level, first, blocks, new BoundingBox3i(first, last));
        }

        static void aboard(GameTestHelper helper) {
            Sea sea = sea(helper, 4, 24);
            ServerPlayer owner = sea.player(-14, YARD, -8);
            BlockPos start = CreateTests.Inside.at(sea, 0, 0);
            for (BlockPos pos : BlockPos.betweenClosed(start.offset(-1, 0, -1), start.offset(1, 0, 1))) sea.level.setBlockAndUpdate(pos, Blocks.REDSTONE_BLOCK.defaultBlockState());
            PylonTests.place(owner, MetalTests.use(owner, PylonTests.give(owner, MetalTests.blaze(sea, Metal.CONSTANTAN, 0, 10)), Content.BLAZE_PYLON_ITEM.get()), start);
            BlockPos[] there = new BlockPos[1];
            Entity[] shot = new Entity[1];
            Plan plan = new Plan();
            plan.then(3, () -> {
                ServerSubLevel ship = assemble(sea, start.offset(-1, 0, -1), start.offset(1, 1, 1));
                there[0] = BlockPos.betweenClosedStream(ship.getPlot().getBoundingBox().minX(), ship.getPlot().getBoundingBox().minY(), ship.getPlot().getBoundingBox().minZ(), ship.getPlot().getBoundingBox().maxX(), ship.getPlot().getBoundingBox().maxY(), ship.getPlot().getBoundingBox().maxZ())
                        .filter(pos -> sea.level.getBlockState(pos).is(Content.BLAZE_PYLON.get())).map(BlockPos::immutable).findFirst().orElseThrow();
            });
            plan.then(40, () -> {
                Vec3 middle = SubLevels.outside(sea.level, there[0], Vec3.atCenterOf(there[0]));
                DevTest.LOG.info("BASTION aboard: at {}, really {}, {}", there[0], middle.subtract(sea.origin), text(bastion(sea, there[0])));
                helper.assertTrue(middle.distanceTo(start.getCenter()) < 4 && there[0].getCenter().distanceTo(start.getCenter()) > 100, "not on a sub-level");
                helper.assertTrue(bastion(sea, there[0]).health(Direction.WEST) == 10, text(bastion(sea, there[0])));
                CreateTests.Inside.set(sea, there[0], ShieldMode.SUB_LEVELS);
                shot[0] = shoot(sea, EntityType.ARROW, owner, -9, 0.5, 2);
            });
            plan.then(8, () -> {
                helper.assertTrue(shot[0].isRemoved() && bastion(sea, there[0]).health(Direction.WEST) < 8, "no protection there: " + sea.offset(shot[0]) + " " + text(bastion(sea, there[0])));
                sea.level.explode(null, sea.origin.x - 6, sea.origin.y + YARD + 1.5, sea.origin.z + 0.5, 4, Level.ExplosionInteraction.TNT);
                helper.assertTrue(!bastion(sea, there[0]).stands(Direction.WEST) && sea.level.getBlockState(there[0]).is(Content.BLAZE_PYLON.get()) && sea.level.getBlockState(there[0].below()).is(Blocks.REDSTONE_BLOCK), "the blast got in");
                helper.assertTrue(sea.level.getEntitiesOfClass(BastionWalls.class, new AABB(there[0]).inflate(4)).isEmpty(), "solid walls on a sub-level");
            });
            sea.run(390, plan::run);
        }

        static void hulls(GameTestHelper helper) {
            Sea sea = sea(helper, 5, 40);
            ServerPlayer owner = sea.player(-30, YARD, -30);
            int[] places = {-20, 0, 20};
            BlockPos[] pylons = new BlockPos[3];
            for (int i = 0; i < 3; i++) pylons[i] = pylon(sea, owner, places[i], 0);
            ServerSubLevel[] ships = new ServerSubLevel[3];
            double[] lowest = {100, 100, 100}, highest = new double[3];
            boolean[] broke = new boolean[3];
            int[] left = {-1};
            Plan plan = new Plan();
            plan.then(30, () -> {
                for (int i = 0; i < 3; i++) {
                    // The last one does not care about them.
                    CreateTests.Inside.set(sea, pylons[i], i == 2 ? ShieldMode.ENTITIES : ShieldMode.SUB_LEVELS);
                    BlockPos corner = pylons[i].above(12), end = i == 1 ? corner.offset(2, 2, 2) : corner.offset(1, 0, 0);
                    for (BlockPos pos : BlockPos.betweenClosed(corner, end)) sea.level.setBlockAndUpdate(pos, (i == 1 ? Blocks.IRON_BLOCK : Blocks.OAK_PLANKS).defaultBlockState());
                    ships[i] = assemble(sea, corner, end);
                    DevTest.LOG.info("BASTION hull {} weighs {}", i, ships[i].getMassTracker().getMass());
                }
            });
            plan.then(220, () -> {
                DevTest.LOG.info("BASTION hulls: lowest {} {} {}, then up to {} {}, broke {} {} {}", lowest[0], lowest[1], lowest[2], highest[0], highest[1], broke[0], broke[1], broke[2]);
                helper.assertTrue(lowest[0] > 3.7 && !broke[0], "the light one: " + lowest[0]);
                helper.assertTrue(broke[1] && highest[1] > 0.3, "the heavy one: " + lowest[1]);
                helper.assertTrue(lowest[2] < 2 && !broke[2], "the one that may pass: " + lowest[2]);
            });
            plan.then(500, () -> helper.assertTrue(left[0] > 0, "still on top"));
            sea.run(890, tick -> {
                for (int i = 0; i < 3; i++) {
                    if (ships[i] == null || ships[i].isRemoved()) continue;
                    double low = ships[i].boundingBox().minY() - pylons[i].getY() - 0.5;
                    double aside = Math.max(Math.abs(ships[i].logicalPose().position().x() - pylons[i].getX() - 0.5), Math.abs(ships[i].logicalPose().position().z() - pylons[i].getZ() - 0.5));
                    if (i == 0 && aside > 5.5 && left[0] < 0) {
                        left[0] = tick;
                        DevTest.LOG.info("BASTION hull has slipped off on tick {}", tick);
                    }
                    if ((i > 0 || aside < 3.5) && tick < 240 && (i != 1 || !broke[1])) lowest[i] = Math.min(lowest[i], low);
                    if (!bastion(sea, pylons[i]).stands(Direction.UP) && tick > 31) broke[i] = true;
                    if (lowest[i] < 6) highest[i] = Math.max(highest[i], low - lowest[i]);
                    if (tick % 10 == 0 && tick < 160) DevTest.LOG.info("BASTION hull {} on tick {}: {} {}", i, tick, low, text(bastion(sea, pylons[i])));
                }
                return plan.run(tick);
            });
        }

        // Cannons

        static void cannons(GameTestHelper helper) {
            Sea sea = sea(helper, 6, 30);
            ServerPlayer owner = sea.player(-20, YARD, -20);
            BlockPos pos = pylon(sea, owner, 0, 0), in = CreateTests.Inside.at(sea, -4, 0), out = CreateTests.Inside.at(sea, -9, 0);
            Block soft = Blocks.GRASS_BLOCK;
            for (int x = -12; x < 0; x++) for (int z = -3; z <= 3; z++) sea.level.setBlockAndUpdate(CreateTests.Inside.at(sea, x, z).below(), soft.defaultBlockState());
            sea.level.setBlockAndUpdate(in, Blocks.GLASS.defaultBlockState());
            Entity[] shot = new Entity[1];
            java.util.function.Supplier<Integer> scorched = () -> {
                int count = 0;
                for (int x = -4; x < 0; x++) for (int z = -3; z <= 3; z++) if (!sea.level.getBlockState(CreateTests.Inside.at(sea, x, z).below()).is(soft)) count++;
                return count;
            };
            java.util.function.Supplier<FuzedBigCannonProjectile> shell = () -> {
                FuzedBigCannonProjectile one = CBCEntityTypes.HE_SHELL.get().create(sea.level);
                one.setFuze(new ItemStack(CBCItems.IMPACT_FUZE.get()));
                return one;
            };
            // Usually one in three does not, and digs into the ground first.
            rbasamoyai.createbigcannons.config.CBCConfigs.server().munitions.impactFuzeDetonationChance.set(1.0);
            Plan plan = new Plan();
            plan.then(20, () -> shot[0] = shoot(sea, shell.get(), owner, new Vec3(-18, YARD + 1.5, 0.5), new Vec3(6, 0, 0)));
            plan.then(8, () -> {
                DevTest.LOG.info("BASTION shell: {} {}", shot[0].isRemoved(), text(bastion(sea, pos)));
                helper.assertTrue(shot[0].isRemoved() && !bastion(sea, pos).stands(Direction.WEST) && bastion(sea, pos).stands(Direction.UP), "the shell went on: " + sea.offset(shot[0]));
                helper.assertTrue(scorched.get() == 0 && sea.level.getBlockState(out.below()).is(soft) && sea.level.getBlockState(in).is(Blocks.GLASS), "it has exploded");
            });
            plan.then(50, () -> {
                helper.assertTrue(bastion(sea, pos).stands(Direction.WEST), "not back");
                // Down to the ground right outside.
                shot[0] = shoot(sea, shell.get(), owner, new Vec3(-7.5, YARD + 6, 0.5), new Vec3(0, -4, 0));
            });
            plan.then(8, () -> {
                DevTest.LOG.info("BASTION shell outside: {}, scorched {}", text(bastion(sea, pos)), scorched.get());
                helper.assertTrue(!sea.level.getBlockState(CreateTests.Inside.at(sea, -8, 0).below()).is(soft), "it has not exploded");
                helper.assertTrue(scorched.get() == 0 && sea.level.getBlockState(in).is(Blocks.GLASS), "scorched " + scorched.get());
                helper.assertTrue(!bastion(sea, pos).stands(Direction.WEST), "the wall does not mind");
            });
            plan.then(50, () -> {
                CBCProjectileBurst burst = CBCEntityTypes.GRAPESHOT_BURST.get().create(sea.level);
                for (int i = 0; i < 5; i++) burst.addSubProjectile(0, i * 0.1, 0, 2, 0, i == 4 ? 4 : 0);
                shot[0] = shoot(sea, burst, owner, new Vec3(-9, YARD + 1.5, 0.5), new Vec3(2, 0, 0));
            });
            plan.then(6, () -> {
                DevTest.LOG.info("BASTION grapeshot: {} pieces left, {}", ((CBCProjectileBurst) shot[0]).getSubProjectileCount(), text(bastion(sea, pos)));
                helper.assertTrue(!bastion(sea, pos).stands(Direction.WEST) || bastion(sea, pos).health(Direction.WEST) < 10, "the pieces do nothing");
                helper.assertTrue(sea.level.getBlockState(in).is(Blocks.GLASS), "the pieces got in");
                shot[0].discard();
            });
            plan.then(50, () -> {
                var bullet = CBCEntityTypes.MACHINE_GUN_BULLET.get().create(sea.level);
                bullet.setLifetime(100);
                shot[0] = shoot(sea, bullet, owner, new Vec3(-18, YARD + 1.5, 0.5), new Vec3(8, 0, 0));
            });
            plan.then(6, () -> {
                DevTest.LOG.info("BASTION bullet: {} {}, {}", shot[0].isRemoved(), sea.offset(shot[0]), text(bastion(sea, pos)));
                helper.assertTrue(shot[0].isRemoved() && bastion(sea, pos).health(Direction.WEST) < 10, "the bullet got in");
            });
            sea.run(490, plan::run);
        }

        static void meltdown(GameTestHelper helper) {
            Sea sea = sea(helper, 7, 24);
            ServerPlayer owner = sea.player(-40, YARD, -40);
            BlockPos pos = pylon(sea, owner, 0, 0);
            UraniumBlaze blaze = MetalTests.blaze(sea, Metal.URANIUM, -12, 0);
            int[] gone = {-1};
            sea.run(690, tick -> {
                if (tick == 40) blaze.setHealth(3);
                if (blaze.isAlive()) return false;
                if (gone[0] < 0) gone[0] = tick;
                if (tick < gone[0] + 60) return false;
                int inside = 0, outside = 0;
                for (int x = -24; x <= 24; x++) for (int z = -24; z <= 24; z++) {
                    if (!sea.level.getBlockState(CreateTests.Inside.at(sea, x, z).below()).isAir()) continue;
                    if (Math.abs(x) <= 4 && Math.abs(z) <= 4) inside++;
                    else outside++;
                }
                DevTest.LOG.info("BASTION meltdown: {} holes inside, {} outside, bombs {}", inside, outside, BuiltInRegistries.ENTITY_TYPE.containsKey(ResourceLocation.parse("alexscaves:nuclear_explosion")));
                helper.assertTrue(inside == 0 && outside > 200, "holes: " + inside + " " + outside);
                return true;
            });
        }
    }
}
