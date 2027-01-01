package thebrinetest;

import io.github.ashrielv.thebrine.Config;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.entity.Flicker;
import io.github.ashrielv.thebrine.kindle.Kindle;
import io.github.ashrielv.thebrine.kindle.Scorchling;
import io.github.ashrielv.thebrine.deck.Foolglass;
import io.github.ashrielv.thebrine.kindle.Sparkling;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

import static thebrinetest.Sea.YARD;

/** The small ones: sparks that jump out of fires, lumps of coal, and what comes of the two. */
@GameTestHolder("the_brine_kindle")
@PrefixGameTestTemplate(false)
public final class KindleTests {
    private static final int SIZE = 20;

    private KindleTests() {
    }

    private static <T extends Entity> List<T> all(Sea sea, Class<T> type) {
        return sea.level.getEntitiesOfClass(type, MetalTests.around(sea), Entity::isAlive);
    }

    private static BlockPos at(Sea sea, int x, int y, int z) {
        return BlockPos.containing(sea.origin).offset(x, YARD + y, z);
    }

    private static void fill(Sea sea, BlockState state, int fromX, int toX, int y, int fromZ, int toZ) {
        for (BlockPos pos : BlockPos.betweenClosed(at(sea, fromX, y, fromZ), at(sea, toX, y, toZ))) sea.level.setBlock(pos, state, 2 | 16);
    }

    private static void hold(ServerPlayer player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
    }

    // Sparklings

    /** With a chance of one in one. All of them come from the fire, never two at once, and none without a player or if mobs do not spawn. */
    @GameTest(template = "pad", timeoutTicks = 900, batch = "fires")
    public static void jumpOutOfFires(GameTestHelper helper) {
        Sea sea = new Sea(helper, 0);
        sea.yard(SIZE, 60, 60, 0, 0);
        fill(sea, Blocks.NETHERRACK.defaultBlockState(), -1, 1, -1, -1, 1);
        for (BlockPos pos : BlockPos.betweenClosed(at(sea, -1, 0, -1), at(sea, 1, 0, 1))) sea.level.setBlock(pos, Blocks.FIRE.defaultBlockState(), 3);
        int rarity = Config.SPARKLING_RARITY.get();
        GameRules.BooleanValue spawning = sea.level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING);
        int[] seen = {0};
        ServerPlayer[] player = {null};
        sea.run(800, tick -> {
            if (tick == 0) {
                Config.SPARKLING_RARITY.set(1);
                spawning.set(true, sea.level.getServer());
            }
            List<Sparkling> sparklings = all(sea, Sparkling.class);
            helper.assertTrue(sparklings.size() <= 1, sparklings.size() + " at once");
            if (tick < 100) {
                helper.assertTrue(sparklings.isEmpty(), "one for nobody");
                return false;
            }
            if (tick == 100) player[0] = sea.player(18, YARD + 6, 0);
            if (tick == 500) spawning.set(false, sea.level.getServer());
            for (Sparkling sparkling : sparklings) {
                helper.assertTrue(tick <= 500, "one spawned although mobs do not");
                seen[0]++;
                Vec3 from = sea.offset(sparkling);
                helper.assertTrue(Math.abs(from.x) < 2.2 && Math.abs(from.z) < 2.2, "came from " + from);
                sparkling.discard();
            }
            if (tick < 620) return false;
            Config.SPARKLING_RARITY.set(rarity);
            DevTest.LOG.info("{} sparklings from nine fires in 400 ticks if each has one", seen[0]);
            helper.assertTrue(seen[0] > 40, "only " + seen[0]);
            helper.assertTrue(rarity == 2500, "the usual rarity is " + rarity);
            return true;
        });
    }

    /** It gets there, there is a fire where the player stands, and it is gone. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void setsFireToTheFeet(GameTestHelper helper) {
        Sea sea = new Sea(helper, 1);
        sea.yard(SIZE, 60, 60, 0, 0);
        ServerPlayer player = sea.player(9.5, YARD, 0.5);
        Sparkling sparkling = sea.add(Content.SPARKLING.get(), -2, YARD, 0);
        int[] gone = {0};
        sea.run(300, tick -> {
            if (gone[0] == 0) {
                helper.assertTrue(sparkling.isAlive() || sea.level.getBlockState(player.blockPosition()).is(Blocks.FIRE), "gone without a fire");
                if (sparkling.isAlive()) return false;
                gone[0] = tick;
            }
            if (tick < gone[0] + 20) return false;
            DevTest.LOG.info("the player burns after {} ticks and has {} health", gone[0], player.getHealth());
            helper.assertTrue(player.isOnFire(), "the player does not burn");
            helper.assertTrue(all(sea, Sparkling.class).isEmpty() && all(sea, ItemEntity.class).isEmpty(), "there is something left of it");
            return true;
        });
    }

    /** Those come out of soul fire, although that never takes a turn of its own. */
    @GameTest(template = "pad", timeoutTicks = 900, batch = "soul_fires")
    public static void jumpOutOfSoulFires(GameTestHelper helper) {
        Sea sea = new Sea(helper, 10);
        sea.yard(SIZE, 60, 60, 0, 0);
        fill(sea, Blocks.SOUL_SAND.defaultBlockState(), -1, 1, -1, -1, 1);
        for (BlockPos pos : BlockPos.betweenClosed(at(sea, -1, 0, -1), at(sea, 1, 0, 1))) sea.level.setBlock(pos, Blocks.SOUL_FIRE.defaultBlockState(), 3);
        helper.assertTrue(Blocks.SOUL_FIRE.defaultBlockState().isRandomlyTicking(), "soul fire never gets a tick");
        int rarity = Config.SPARKLING_RARITY.get();
        GameRules.BooleanValue spawning = sea.level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING);
        GameRules.IntegerValue speed = sea.level.getGameRules().getRule(GameRules.RULE_RANDOMTICKING);
        int usual = speed.get();
        int[] seen = {0};
        ServerPlayer player = sea.player(18, YARD + 6, 0);
        sea.run(800, tick -> {
            // Chunks only get random ticks if there is a player nearby, and for this one nobody has told them.
            sea.level.getChunkSource().move(player);
            if (tick == 0) {
                spawning.set(true, sea.level.getServer());
                // As many ticks as there are, and a chance that is as good as at the usual speed.
                speed.set(300, sea.level.getServer());
                Config.SPARKLING_RARITY.set(1);
            }
            List<Sparkling> sparklings = all(sea, Sparkling.class);
            helper.assertTrue(sparklings.size() <= 1, sparklings.size() + " at once");
            for (Sparkling sparkling : sparklings) {
                helper.assertTrue(sparkling.isBlue(), "an ordinary one");
                seen[0]++;
                sparkling.discard();
            }
            if (tick < 400) return false;
            Config.SPARKLING_RARITY.set(rarity);
            speed.set(usual, sea.level.getServer());
            spawning.set(false, sea.level.getServer());
            // The same nine fires in the same time give about one in every 34.5 ticks for each, if nothing gets in the way.
            DevTest.LOG.info("{} soul sparklings from nine fires in 400 ticks, {} would be as many as from ordinary ones", seen[0], 9 * 400 / 34.5);
            helper.assertTrue(seen[0] > 50 && seen[0] < 160, "not as many as from fire: " + seen[0]);
            return true;
        });
    }

    /** On any ground there is only somebody who burns, and on soul sand there is soul fire as well. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void blueOnesSetFireToPlayers(GameTestHelper helper) {
        Sea sea = new Sea(helper, 11);
        sea.yard(SIZE, 60, 60, 0, 0);
        fill(sea, Blocks.SOUL_SAND.defaultBlockState(), 4, 10, -1, 5, 11);
        ServerPlayer stone = sea.player(8.5, YARD, -7.5), sand = sea.player(7.5, YARD, 8.5);
        Sparkling one = sea.add(Content.SOUL_SPARKLING.get(), 2, YARD, -7), two = sea.add(Content.SOUL_SPARKLING.get(), 2, YARD, 8);
        int[] gone = {0};
        sea.run(300, tick -> {
            if (one.isAlive()) one.setTarget(stone);
            if (two.isAlive()) two.setTarget(sand);
            if (gone[0] == 0) {
                if (one.isAlive() || two.isAlive()) return false;
                gone[0] = tick;
                return false;
            }
            if (tick < gone[0] + 3) return false;
            DevTest.LOG.info("BLUE on stone: {} burns for {}, on sand: {} burns for {}", sea.level.getBlockState(stone.blockPosition()), stone.getRemainingFireTicks(), sea.level.getBlockState(at(sea, 7, 0, 8)), sand.getRemainingFireTicks());
            helper.assertTrue(stone.getRemainingFireTicks() > 100 && sand.getRemainingFireTicks() > 100, "they do not burn");
            helper.assertTrue(sea.level.getBlockState(stone.blockPosition()).isAir() && sea.level.getBlockState(at(sea, 7, 0, 8)).is(Blocks.SOUL_FIRE), "the wrong fire");
            return true;
        });
    }

    /** One glass takes either kind, and looks like what is in there, until that is let out. */
    @GameTest(template = "pad", timeoutTicks = 60)
    public static void glassesTakeBlueOnes(GameTestHelper helper) {
        Sea sea = new Sea(helper, 12);
        sea.yard(SIZE, 60, 60, 0, 0);
        ServerPlayer player = sea.player(0, YARD, 4);
        for (boolean blue : new boolean[]{false, true}) {
            BlockPos ground = at(sea, blue ? 2 : -2, -1, 4), there = ground.above();
            ItemStack glass = MetalTests.use(player, sea.add(blue ? Content.SOUL_SPARKLING.get() : Content.SPARKLING.get(), blue ? 1 : -1, YARD, 3), Content.FOOLGLASS_ITEM.get());
            helper.assertTrue(glass.has(Content.SOUL.get()) && Sparkling.isBlue(glass.get(Content.SOUL.get())) == blue && all(sea, Sparkling.class).isEmpty(), "not caught: " + glass);
            helper.assertTrue(glass.getDescriptionId().equals("block.the_brine.sparkling_foolglass") && glass.getHoverName().equals(net.minecraft.network.chat.Component.translatable(blue ? "block.the_brine.soul_sparkling_foolglass" : "block.the_brine.sparkling_foolglass")), "is called " + glass.getHoverName());
            PylonTests.useOn(player, glass, ground, net.minecraft.core.Direction.UP);
            BlockState state = sea.level.getBlockState(there);
            helper.assertTrue(state.is(Content.FOOLGLASS.get()) && state.getValue(Foolglass.LIT) && state.getValue(Foolglass.SOUL) == blue && state.getLightEmission(sea.level, there) == (blue ? 10 : 15), "looks wrong: " + state);
            List<ItemStack> drops = net.minecraft.world.level.block.Block.getDrops(state, sea.level, there, sea.level.getBlockEntity(there));
            helper.assertTrue(drops.size() == 1 && Sparkling.isBlue(drops.get(0).get(Content.SOUL.get())) == blue, "drops " + drops);
            player.setShiftKeyDown(true);
            PylonTests.useOn(player, drops.get(0), ground.south(2), net.minecraft.core.Direction.UP);
            player.setShiftKeyDown(false);
            List<Sparkling> out = all(sea, Sparkling.class);
            helper.assertTrue(out.size() == 1 && out.get(0).isBlue() == blue && !player.getMainHandItem().has(Content.SOUL.get()), "not let out: " + out);
            out.get(0).discard();
        }
        sea.run(5, tick -> true);
    }

    /** One block up is too much for it, and two slabs are not. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void cannotClimb(GameTestHelper helper) {
        Sea sea = new Sea(helper, 2);
        sea.yard(SIZE, 60, 60, 0, 0);
        fill(sea, Blocks.STONE.defaultBlockState(), 4, 9, 0, -4, 4);
        ServerPlayer player = sea.player(5.5, YARD + 1, 0.5);
        Sparkling sparkling = sea.add(Content.SPARKLING.get(), -3, YARD, 0);
        double[] close = {99};
        sea.run(800, tick -> {
            close[0] = Math.min(close[0], player.distanceTo(sparkling));
            if (tick < 300) {
                helper.assertTrue(sparkling.isAlive() && sea.offset(sparkling).y < YARD + 0.5, "it got up to " + sea.offset(sparkling));
                return false;
            }
            if (tick == 300) {
                helper.assertTrue(close[0] < 3.5, "it does not even try: " + close[0]);
                fill(sea, Blocks.STONE_SLAB.defaultBlockState(), 3, 3, 0, -4, 4);
            }
            // Right behind the wall it cannot see them, and would forget them after a while.
            if (sparkling.isAlive()) sparkling.setTarget(player);
            if (sparkling.isAlive()) return false;
            DevTest.LOG.info("came as close as {}, and took {} ticks over the slabs", close[0], tick - 300);
            helper.assertTrue(player.isOnFire() || sea.level.getBlockState(player.blockPosition()).is(Blocks.FIRE), "gone without a fire");
            return true;
        });
    }

    /** A scorchling is more important than a player, and what comes of it belongs to nobody. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void lightsScorchlings(GameTestHelper helper) {
        Sea sea = new Sea(helper, 3);
        sea.yard(SIZE, 60, 60, 0, 0);
        Scorchling scorchling = sea.add(Content.SCORCHLING.get(), 7, YARD, 0);
        Sparkling sparkling = sea.add(Content.SPARKLING.get(), 0, YARD, 0);
        ServerPlayer player = sea.player(-7, YARD, 0);
        sea.run(400, tick -> {
            if (scorchling.isAlive()) {
                helper.assertTrue(sparkling.isAlive(), "the sparkling is gone and the scorchling is not lit");
                return false;
            }
            List<Kindle> kindles = all(sea, Kindle.class);
            DevTest.LOG.info("lit after {} ticks", tick);
            helper.assertTrue(kindles.size() == 1 && !sparkling.isAlive(), kindles.size() + " kindles");
            helper.assertTrue(kindles.get(0).isWild(), "it belongs to somebody");
            helper.assertTrue(player.getHealth() == player.getMaxHealth(), "the player was hurt");
            return true;
        });
    }

    // Scorchlings

    /** It leaves everybody alone, hits back, and drops coal. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void onlyHitsBack(GameTestHelper helper) {
        Sea sea = new Sea(helper, 4);
        sea.yard(SIZE, 60, 60, 0, 0);
        ServerPlayer player = sea.player(0, YARD, 0);
        Scorchling scorchling = sea.add(Content.SCORCHLING.get(), 2, YARD, 0);
        sea.run(600, tick -> {
            if (tick < 150) {
                helper.assertTrue(player.getHealth() == player.getMaxHealth() && scorchling.getTarget() == null, "it started it");
                return false;
            }
            if (tick == 150) {
                scorchling.moveTo(sea.origin.add(2, YARD, 0));
                sea.hit(player, scorchling);
                return false;
            }
            if (scorchling.isAlive()) {
                if (sea.damage(scorchling, player) == 0) return false;
                DevTest.LOG.info("it hit back after {} ticks, for {}", tick - 150, sea.damage(scorchling, player));
                helper.assertTrue(sea.damage(scorchling, player) <= 2.5F, "too strong");
                scorchling.setHealth(1);
                sea.hit(player, scorchling);
                return false;
            }
            List<ItemEntity> drops = all(sea, ItemEntity.class);
            if (drops.isEmpty()) return false;
            helper.assertTrue(drops.stream().allMatch(drop -> drop.getItem().is(Items.COAL)), "dropped " + drops);
            return true;
        });
    }

    /** Lava pools are the best thing there is. It is a kindle after a few seconds, which stays in there and is a Flicker after a minute. */
    @GameTest(template = "pad", timeoutTicks = 6000)
    public static void bathesUntilItIsAFlicker(GameTestHelper helper) {
        Sea sea = new Sea(helper, 5);
        sea.yard(SIZE, 7, 0, 3, 2);
        Scorchling scorchling = sea.add(Content.SCORCHLING.get(), -4, YARD, 0);
        int[] in = {0}, lit = {0};
        double[] low = {99}, high = {-99}, way = {0};
        sea.run(5900, tick -> {
            if (scorchling.isAlive()) {
                if (in[0] == 0 && scorchling.isInLava()) in[0] = tick;
                if (in[0] > 0) way[0] += Math.hypot(scorchling.getX() - scorchling.xo, scorchling.getZ() - scorchling.zo);
                helper.assertTrue(in[0] == 0 || scorchling.isInLava() || tick < in[0] + 10, "it got out again");
                return false;
            }
            if (lit[0] == 0) {
                lit[0] = tick;
                DevTest.LOG.info("in the lava after {} ticks, swam {} blocks, and burnt {} ticks later", in[0], way[0], tick - in[0]);
                helper.assertTrue(tick - in[0] >= 95 && tick - in[0] <= 110, "took " + (tick - in[0]));
                helper.assertTrue(way[0] > 1.5, "it does not swim");
            }
            List<Kindle> kindles = all(sea, Kindle.class);
            if (!kindles.isEmpty()) {
                Kindle kindle = kindles.get(0);
                helper.assertTrue(tick < lit[0] + 40 || kindle.isBathing(), "the kindle got out");
                helper.assertTrue(kindle.isWild(), "it belongs to somebody");
                if (tick > lit[0] + 60) {
                    low[0] = Math.min(low[0], sea.offset(kindle).y - YARD);
                    high[0] = Math.max(high[0], sea.offset(kindle).y - YARD);
                }
                return false;
            }
            List<Flicker> flickers = all(sea, Flicker.class);
            DevTest.LOG.info("a Flicker after {} ticks, was between {} and {}", tick - lit[0], low[0], high[0]);
            helper.assertTrue(flickers.size() == 1 && flickers.get(0).getType() == Content.FLICKER.get(), flickers + " came of it");
            helper.assertTrue(tick - lit[0] >= 1195 && tick - lit[0] <= 1260, "took " + (tick - lit[0]));
            helper.assertTrue(low[0] > -0.75 && high[0] < 0, "it does not float at the surface");
            return true;
        });
    }

    // Kindles

    /** Flint and steel makes a friend, who listens, does not run from anybody, and stays one as a Flicker. */
    @GameTest(template = "pad", timeoutTicks = 5600)
    public static void lightingMakesAFriend(GameTestHelper helper) {
        Sea sea = new Sea(helper, 6);
        sea.yard(SIZE, 60, 60, 0, 0);
        ServerPlayer player = sea.player(0, YARD, 0), other = sea.player(-14, YARD, 0);
        Scorchling scorchling = sea.add(Content.SCORCHLING.get(), 2, YARD, 0);
        Kindle[] kindle = {null};
        Husk[] husk = {null};
        int[] killed = {0}, tumbles = {0}, butts = {0};
        // It can take it two minutes to get the better of the husk, and then it bathes for one.
        sea.run(5500, tick -> {
            if (tick == 5) {
                hold(player, new ItemStack(Items.FLINT_AND_STEEL));
                player.interactOn(scorchling, InteractionHand.MAIN_HAND);
                kindle[0] = all(sea, Kindle.class).get(0);
                helper.assertTrue(!scorchling.isAlive() && player.getMainHandItem().getDamageValue() == 1, "not lit");
                Bond bond = kindle[0].getData(Content.BOND);
                helper.assertTrue(bond.owner().equals(player.getUUID()) && bond.order() == Bond.Order.FOLLOW, "does not belong to the player");
                hold(player, ItemStack.EMPTY);
                return false;
            }
            if (tick < 40) return false;
            Kindle pet = kindle[0];
            if (tick == 40) {
                // Nobody else can tell it what to do.
                other.interactOn(pet, InteractionHand.MAIN_HAND);
                helper.assertTrue(pet.getData(Content.BOND).order() == Bond.Order.FOLLOW, "listens to anybody");
                player.interactOn(pet, InteractionHand.MAIN_HAND);
                helper.assertTrue(pet.getData(Content.BOND).order() == Bond.Order.STAY, "does not stay");
                sea.put(player, 0, YARD, 12);
            }
            if (tick < 140) {
                helper.assertTrue(pet.getTarget() == null, "goes for " + pet.getTarget());
                return false;
            }
            if (tick == 140) {
                helper.assertTrue(pet.distanceTo(player) > 6, "it did not stay");
                player.interactOn(pet, InteractionHand.MAIN_HAND);
            }
            if (tick < 260) return false;
            if (tick == 260) {
                helper.assertTrue(pet.distanceTo(player) < 6, "it did not follow, " + pet.distanceTo(player));
                husk[0] = sea.add(EntityType.HUSK, 3, YARD, 12);
                husk[0].getAttribute(Attributes.MAX_HEALTH).setBaseValue(12);
                husk[0].setHealth(12);
            }
            if (killed[0] == 0) {
                pet.setHealth(8);
                player.setHealth(20);
                if (pet.isTumbling()) tumbles[0]++;
                if (husk[0].hurtTime == 9 && husk[0].getLastDamageSource() != null && husk[0].getLastDamageSource().getEntity() == pet) butts[0]++;
                helper.assertTrue(!pet.isAfraid(), "it is afraid");
                husk[0].setTarget(pet);
                if (pet.getTarget() == null) pet.setLastHurtByMob(husk[0]);
                if (husk[0].isAlive()) return false;
                killed[0] = tick;
                DevTest.LOG.info("the husk is dead after {} ticks, {} of them in the air or on the ground. {} butts took {}", tick - 260, tumbles[0], butts[0], sea.damage(pet, husk[0]));
                helper.assertTrue(butts[0] > 1 && sea.damage(pet, husk[0]) > 1, "it did not fight");
                BlockPos lava = at(sea, 5, -1, 12);
                for (BlockPos pos : BlockPos.betweenClosed(lava.offset(-1, 0, -1), lava.offset(1, 0, 1))) sea.level.setBlock(pos, Blocks.LAVA.defaultBlockState(), 2 | 16);
                return false;
            }
            if (pet.isAlive()) {
                helper.assertTrue(tick < killed[0] + 150 || pet.isBathing(), "it did not dive in");
                return false;
            }
            Flicker flicker = all(sea, Flicker.class).get(0);
            helper.assertTrue(!flicker.isWild() && flicker.getData(Content.BOND).owner().equals(player.getUUID()), "it has forgotten its owner");
            return true;
        });
    }

    /** A wild one attacks, burns whom it hits, and runs from the first blow, which sends it flying. */
    @GameTest(template = "pad", timeoutTicks = 1200)
    public static void isACoward(GameTestHelper helper) {
        Sea sea = new Sea(helper, 7);
        sea.yard(SIZE, 60, 60, 0, 0);
        ServerPlayer player = sea.player(0, YARD, 0);
        Kindle kindle = sea.add(Content.KINDLE.get(), 8, YARD, 0);
        int[] hit = {0}, down = {0}, up = {0};
        double[] thrown = {0}, far = {0};
        Vec3[] from = {null};
        boolean[] burnt = {false};
        sea.run(1100, tick -> {
            burnt[0] |= player.isOnFire();
            if (hit[0] == 0) {
                player.setHealth(20);
                if (sea.damage(kindle, player) == 0) return false;
                if (kindle.distanceTo(player) > 2.5) return false;
                helper.assertTrue(burnt[0], "the player does not burn");
                hit[0] = tick;
                from[0] = kindle.position();
                DevTest.LOG.info("first blow after {} ticks, {} damage so far", tick, sea.damage(kindle, player));
                hold(player, ItemStack.EMPTY);
                sea.hit(player, kindle);
                helper.assertTrue(kindle.isAlive() && kindle.isTumbling() && kindle.isAfraid(), "it does not mind");
                return false;
            }
            int since = tick - hit[0];
            if (down[0] == 0) {
                if (kindle.isTumbling()) return false;
                down[0] = since;
                thrown[0] = kindle.position().distanceTo(from[0]);
            }
            if (kindle.isAfraid()) {
                far[0] = Math.max(far[0], kindle.distanceTo(player));
                helper.assertTrue(kindle.getTarget() == null, "it attacks while it is afraid");
                return false;
            }
            if (up[0] == 0) {
                up[0] = since;
                kindle.moveTo(sea.origin.add(7, YARD, 0));
            }
            if (kindle.getTarget() != player) return false;
            DevTest.LOG.info("thrown {} blocks, up again after {} ticks, got {} blocks away, was calm after {}, and is back for more after {}", thrown[0], down[0], far[0], up[0], since);
            helper.assertTrue(thrown[0] > 4 && thrown[0] < 9, "thrown " + thrown[0]);
            helper.assertTrue(down[0] > 14 && down[0] < 62, "up again after " + down[0]);
            helper.assertTrue(far[0] > thrown[0] + 2, "it does not run");
            helper.assertTrue(up[0] > 115 && up[0] < 185 && since < up[0] + 60, "it is back after " + since);
            return true;
        });
    }

    /** Molten metal of any mod makes a Flicker of that metal. It drops everything for it, but does not know about what it cannot see. */
    @GameTest(template = "pad", timeoutTicks = 1700)
    public static void divesIntoMetal(GameTestHelper helper) {
        Sea sea = new Sea(helper, 8);
        sea.yard(SIZE, 60, 60, 0, 0);
        // Behind a wall there is lava, which is closer.
        fill(sea, Blocks.LAVA.defaultBlockState(), -4, -2, -1, -1, 1);
        for (int y = 0; y < 4; y++) for (BlockPos pos : BlockPos.betweenClosed(at(sea, -5, y, -2), at(sea, -1, y, 2))) {
            BlockPos off = pos.subtract(at(sea, -3, y, 0));
            if (Math.abs(off.getX()) == 2 || Math.abs(off.getZ()) == 2 || y == 3) sea.level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2 | 16);
        }
        fill(sea, DevTest.COPPER.get().defaultFluidState().createLegacyBlock(), 8, 10, -1, -1, 1);
        ServerPlayer player = sea.player(0, YARD, -9);
        Kindle kindle = sea.add(Content.KINDLE.get(), 1, YARD, 0);
        List<Double> ripe = new ArrayList<>();
        int[] in = {0};
        sea.run(1600, tick -> {
            if (in[0] == 0) {
                if (!kindle.isBathing()) return false;
                in[0] = tick;
                DevTest.LOG.info("in the copper after {} ticks at {}", tick, sea.offset(kindle));
                helper.assertTrue(tick < 130, "it took its time");
                helper.assertTrue(player.getHealth() == player.getMaxHealth(), "it attacked first");
            }
            if (kindle.isAlive()) {
                helper.assertTrue(kindle.isBathing() || tick < in[0] + 20, "it got out");
                if (tick == in[0] + 600) {
                    helper.assertTrue(kindle.into() == Metal.COPPER && Math.abs(kindle.ripeness(0) - 0.5F) < 0.05F, "half of it: " + kindle.ripeness(0) + " " + kindle.into());
                }
                return false;
            }
            List<Flicker> flickers = all(sea, Flicker.class);
            helper.assertTrue(flickers.size() == 1 && flickers.get(0).metal() == Metal.COPPER, "it is " + flickers);
            helper.assertTrue(tick - in[0] > 1190 && tick - in[0] < 1260, "after " + (tick - in[0]));
            return true;
        });
    }

    /** They hover right above the ground, get up a block, and none of them minds rain or a fall. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void getsAround(GameTestHelper helper) {
        Sea sea = new Sea(helper, 9);
        sea.yard(SIZE, 60, 60, 0, 0);
        fill(sea, Blocks.STONE.defaultBlockState(), 4, 12, 0, -6, 6);
        ServerPlayer player = sea.player(8, YARD + 1, 0);
        Kindle kindle = sea.add(Content.KINDLE.get(), -2, YARD, 0), falling = sea.add(Content.KINDLE.get(), -12, YARD + 9, 6);
        Mob drowning = sea.add(Content.KINDLE.get(), -14, YARD, -14);
        sea.level.setBlock(drowning.blockPosition(), Blocks.WATER.defaultBlockState(), 3);
        sea.run(300, tick -> {
            player.setHealth(20);
            if (sea.damage(kindle, player) == 0 || tick < 100) return false;
            helper.assertTrue(falling.getHealth() == falling.getMaxHealth() && falling.onGround(), "hurt by the fall");
            helper.assertTrue(drowning.getHealth() < drowning.getMaxHealth(), "it does not mind water");
            return true;
        });
    }
}
