package thebrinetest;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.metal.BoneBlaze;
import io.github.ashrielv.thebrine.metal.BronzeBlaze;
import io.github.ashrielv.thebrine.metal.BronzeCross;
import io.github.ashrielv.thebrine.metal.BronzeFlicker;
import io.github.ashrielv.thebrine.metal.BronzeRod;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.MetalBlaze;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.metal.Orders;
import io.github.ashrielv.thebrine.metal.SoulCharge;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;

import static thebrinetest.MetalTests.around;
import static thebrinetest.MetalTests.blaze;
import static thebrinetest.MetalTests.dummy;
import static thebrinetest.MetalTests.flicker;
import static thebrinetest.MetalTests.use;
import static thebrinetest.Sea.YARD;

/** The bronze ones: the cross as a shield and as a weapon, a line of them, orders, fear, and the dead that rise. */
@GameTestHolder("the_brine_bronze")
@PrefixGameTestTemplate(false)
public final class BronzeTests {
    private static final int SIZE = 26;

    private BronzeTests() {
    }

    private static double flat(Entity a, Entity b) {
        return a.position().subtract(b.position()).horizontalDistance();
    }

    private static <T extends Entity> List<T> all(Sea sea, Class<T> type) {
        return sea.level.getEntitiesOfClass(type, around(sea).inflate(24), Entity::isAlive);
    }

    private static void face(LivingEntity mob, Entity other) {
        mob.lookAt(EntityAnchorArgument.Anchor.EYES, other.getEyePosition());
        mob.setYHeadRot(mob.getYRot());
        mob.setYBodyRot(mob.getYRot());
    }

    private static <T extends Mob> T own(ServerPlayer owner, T mob) {
        mob.setData(Content.BOND, new Bond(owner.getUUID(), Bond.Order.WANDER, mob.blockPosition(), 0, Optional.empty()));
        return mob;
    }

    private static void wall(Sea sea, int fromX, int toX, int fromZ, int toZ, int height) {
        BlockPos a = BlockPos.containing(sea.origin.add(fromX, YARD, fromZ)), b = BlockPos.containing(sea.origin.add(toX, YARD + height - 1, toZ));
        for (BlockPos pos : BlockPos.betweenClosed(a, b)) sea.level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
    }

    // The Flicker

    /** Nothing gets through from the front, and no weapon is ready for three seconds after that. From behind it is as easy to hit as any other. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void parries(GameTestHelper helper) {
        Sea sea = new Sea(helper, 0);
        sea.yard(SIZE, 60, 60, 0, 0);
        BronzeFlicker flicker = flicker(sea, Metal.BRONZE, 4, 0);
        ServerPlayer player = sea.player(0, YARD, 0), other = sea.player(12, YARD, 0);
        int[] since = {-1};
        sea.run(450, tick -> {
            flicker.setTarget(player);
            face(player, flicker);
            if (tick < 80) {
                if (tick > 30) helper.assertTrue(flicker.stance() == BronzeFlicker.Stance.GUARD && flicker.moves().idle(), "does not wait behind its cross");
                return false;
            }
            if (tick == 80) {
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_SWORD));
                helper.assertTrue(player.getAttackStrengthScale(0) == 1, "not ready before that");
                sea.hit(player, flicker);
                helper.assertTrue(flicker.getHealth() == flicker.getMaxHealth(), "the blow got through");
                helper.assertTrue(flicker.moves().is(Move.PARRY), "does not parry");
                return false;
            }
            if (tick == 85) {
                // Another weapon does not help.
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WOODEN_HOE));
            }
            if (tick == 110) helper.assertTrue(Math.abs(player.getAttackStrengthScale(0) - 0.5F) < 0.05F, "ready to " + player.getAttackStrengthScale(0) + " after half of the time");
            if (tick == 142) helper.assertTrue(player.getAttackStrengthScale(0) == 1, "never ready again");
            if (since[0] < 0 && sea.damage(flicker, player) > 0) since[0] = tick;
            if (tick < 142) return false;
            helper.assertTrue(since[0] > 0 && since[0] < 125, "answered at " + since[0]);
            if (tick != 170) return false;
            // From behind.
            Vec3 behind = flicker.position().subtract(Vec3.directionFromRotation(0, flicker.getYHeadRot()).scale(2)).subtract(sea.origin);
            sea.put(other, behind.x, behind.y, behind.z);
            float before = flicker.getHealth();
            sea.hit(other, flicker);
            helper.assertTrue(flicker.getHealth() < before, "covers its back as well");
            return true;
        });
    }

    /** Whoever is slammed flies, and a wall in their way hurts them once more. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void flingsIntoWalls(GameTestHelper helper) {
        Sea sea = new Sea(helper, 1);
        sea.yard(SIZE, 60, 60, 0, 0);
        wall(sea, -4, -4, -6, 6, 4);
        BronzeFlicker flicker = flicker(sea, Metal.BRONZE, 2, 0), free = flicker(sea, Metal.BRONZE, 2, 18);
        Husk husk = dummy(sea, -1.5, 0, 200), other = dummy(sea, -1.5, 18, 200);
        Vec3[] from = {null};
        double[] flown = {0};
        boolean[] crashed = {false, false};
        sea.run(380, tick -> {
            flicker.setTarget(husk);
            free.setTarget(other);
            face(husk, flicker);
            face(other, free);
            if (tick == 40) {
                from[0] = other.position();
                flicker.hurt(husk.damageSources().mobAttack(husk), 3);
                free.hurt(other.damageSources().mobAttack(other), 3);
                helper.assertTrue(flicker.moves().is(Move.PARRY) && flicker.getHealth() == flicker.getMaxHealth(), "does not parry a mob");
            }
            if (tick <= 40) return false;
            if (tick < 90) flown[0] = Math.max(flown[0], other.position().distanceTo(from[0]));
            crashed[0] |= husk.getLastDamageSource() != null && husk.getLastDamageSource().is(Content.SLAMMED);
            crashed[1] |= other.getLastDamageSource() != null && other.getLastDamageSource().is(Content.SLAMMED);
            if (tick < 90) return false;
            DevTest.LOG.info("Flung {} blocks", String.format("%.1f", flown[0]));
            helper.assertTrue(crashed[0], "the wall did not hurt");
            helper.assertTrue(!crashed[1], "hit a wall where there is none");
            helper.assertTrue(flown[0] > 3, "flew only " + flown[0]);
            return true;
        });
    }

    /** Then it stays close and throws the cross all the time, until somebody hits it. */
    @GameTest(template = "pad", timeoutTicks = 600)
    public static void pursuesUntilStruck(GameTestHelper helper) {
        Sea sea = new Sea(helper, 2);
        sea.yard(SIZE, 60, 60, 0, 0);
        BronzeFlicker flicker = flicker(sea, Metal.BRONZE, 2, 0);
        Husk husk = dummy(sea, -1.5, 0, 500);
        ServerPlayer player = sea.player(0, YARD, 14);
        Set<Integer> crosses = new HashSet<>();
        MetalTests.Blows blows = new MetalTests.Blows();
        int[] struck = {-1};
        sea.run(560, tick -> {
            flicker.setTarget(husk);
            face(husk, flicker);
            if (tick == 40) flicker.hurt(husk.damageSources().mobAttack(husk), 3);
            if (tick < 100) return false;
            for (BronzeCross cross : all(sea, BronzeCross.class)) crosses.add(cross.getId());
            if (struck[0] < 0) {
                blows.check(husk, tick);
                helper.assertTrue(flicker.stance() == BronzeFlicker.Stance.PRESS, "stance " + flicker.stance());
                helper.assertTrue(flat(flicker, husk) < 6, "too far away: " + flat(flicker, husk));
                helper.assertTrue(all(sea, BronzeCross.class).size() <= 1, "more than one cross");
                if (tick < 260) return false;
                DevTest.LOG.info("{} throws in 160 ticks, hits at {}: {}", crosses.size(), blows.ticks, blows.amounts);
                helper.assertTrue(blows.ticks.size() >= 7, "only " + blows.ticks.size() + " hits");
                Vec3 at = flicker.position().add(0, 0, 2).subtract(sea.origin);
                sea.put(player, at.x, at.y, at.z);
                sea.hit(player, flicker);
                sea.put(player, 0, YARD, 14);
                struck[0] = tick;
                return false;
            }
            helper.assertTrue(flicker.stance() == BronzeFlicker.Stance.GUARD, "goes on like that");
            if (tick < struck[0] + 60) return false;
            helper.assertTrue(!flicker.isCrossOut() && all(sea, BronzeCross.class).isEmpty(), "did not get the cross back");
            return true;
        });
    }

    /** It takes its time, and likes to have a wall behind it. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void prefersWalls(GameTestHelper helper) {
        Sea sea = new Sea(helper, 3);
        sea.yard(SIZE, 60, 60, 0, 0);
        wall(sea, -6, -6, -9, 9, 4);
        BronzeFlicker flicker = flicker(sea, Metal.BRONZE, 4, 1);
        Husk husk = dummy(sea, 0, 0, 200);
        double[] walked = {0};
        Vec3[] last = {null};
        int[] arrived = {-1};
        sea.run(650, tick -> {
            flicker.setTarget(husk);
            // Never out of its sight.
            face(husk, flicker);
            if (last[0] != null && tick > 40) walked[0] = Math.max(walked[0], flicker.position().subtract(last[0]).horizontalDistance());
            last[0] = flicker.position();
            helper.assertTrue(husk.getHealth() == husk.getMaxHealth(), "attacks by itself");
            double x = sea.offset(flicker).x;
            if (arrived[0] < 0 && x < -3.6) arrived[0] = tick;
            if (arrived[0] < 0 || tick < arrived[0] + 160) return false;
            DevTest.LOG.info("At the wall after {} ticks, at most {} blocks per tick, now at {}", arrived[0], String.format("%.2f", walked[0]), sea.offset(flicker));
            helper.assertTrue(x < -3, "left the wall");
            helper.assertTrue(walked[0] < 0.2, "too fast: " + walked[0]);
            return true;
        });
    }

    /** Whoever looks away gets slammed at once. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void slamsWhoLooksAway(GameTestHelper helper) {
        Sea sea = new Sea(helper, 4);
        sea.yard(SIZE, 60, 60, 0, 0);
        BronzeFlicker flicker = flicker(sea, Metal.BRONZE, 4, 0);
        Husk husk = sea.still(EntityType.HUSK, 0, YARD, 0);
        sea.run(450, tick -> {
            flicker.setTarget(husk);
            if (tick < 120) {
                face(husk, flicker);
                helper.assertTrue(!flicker.moves().is(Move.SLAM), "slams somebody who looks at it");
                return false;
            }
            husk.setYHeadRot(90);
            husk.setYRot(90);
            if (tick == 120) flicker.moveTo(husk.position().add(4, 0, 0));
            return tick < 160 && flicker.moves().is(Move.SLAM) || husk.getHealth() < husk.getMaxHealth();
        });
    }

    /** Too many of them: it backs off and snorts, sweeps all of them away, and leaps on the weakest one until that is dead. */
    @GameTest(template = "pad", timeoutTicks = 600)
    public static void sweepsAndLeaps(GameTestHelper helper) {
        Sea sea = new Sea(helper, 5);
        sea.yard(SIZE, 60, 60, 0, 0);
        // A wild one would spare them, as they are monsters like itself.
        BronzeFlicker flicker = own(sea.player(0, YARD, -20), flicker(sea, Metal.BRONZE, 0, 0));
        flicker.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
        flicker.setHealth(400);
        List<Husk> husks = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            Husk husk = sea.add(EntityType.HUSK, Math.cos(i * 0.7) * 6, YARD, Math.sin(i * 0.7) * 6);
            husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(i == 2 ? 24 : 60);
            husk.setHealth(husk.getMaxHealth());
            husks.add(husk);
        }
        Husk weak = husks.get(2);
        EnumSet<Move> seen = EnumSet.noneOf(Move.class);
        int[] swept = {0}, inReach = {0};
        boolean[] wrong = {false};
        sea.run(560, tick -> {
            for (Husk husk : husks) if (husk.isAlive()) husk.setTarget(flicker);
            if (flicker.getTarget() == null) flicker.setTarget(husks.get(0));
            Move move = flicker.moves().current();
            boolean fresh = seen.add(move);
            if (move == Move.CLANGOR && fresh) helper.assertTrue(!seen.contains(Move.SWOOP), "sweeps before it snorts");
            // How many of them come it cannot know, but nobody who is well in reach when it swings gets away.
            if (move == Move.SWOOP && flicker.moves().ticks() == BronzeFlicker.WIND && swept[0] == 0) inReach[0] = (int) husks.stream().filter(husk -> flicker.distanceTo(husk) < BronzeFlicker.REACH - 0.4).count();
            if (move == Move.SWOOP && flicker.moves().ticks() == BronzeFlicker.SWOOP_END - 1 && swept[0] == 0) swept[0] = (int) husks.stream().filter(husk -> husk.getHealth() < husk.getMaxHealth()).count();
            if (move == Move.POUNCE && weak.isAlive() && flicker.getTarget() != weak) wrong[0] = true;
            if (weak.isAlive()) return false;
            DevTest.LOG.info("{} of 4 swept, {} were close, the weakest is dead after {} ticks, the others have {}", swept[0], inReach[0], tick, husks.stream().map(LivingEntity::getHealth).toList());
            helper.assertTrue(seen.containsAll(List.of(Move.CLANGOR, Move.SWOOP, Move.POUNCE)), "only saw " + seen);
            helper.assertTrue(swept[0] >= Math.max(1, inReach[0]), "swept only " + swept[0] + " of " + inReach[0]);
            helper.assertTrue(!wrong[0], "leaps on the wrong one");
            return true;
        });
    }

    /** Somebody behind a shield makes it angry, and then nothing sends it back behind its cross. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void ragesAtShields(GameTestHelper helper) {
        Sea sea = new Sea(helper, 6);
        sea.yard(SIZE, 60, 60, 0, 0);
        BronzeFlicker flicker = flicker(sea, Metal.BRONZE, 3, 0);
        flicker.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        flicker.setHealth(200);
        ServerPlayer player = sea.player(0, YARD, 0);
        int[] raged = {-1};
        boolean[] clanged = {false};
        sea.run(650, tick -> {
            flicker.setTarget(player);
            face(player, flicker);
            player.setItemInHand(InteractionHand.OFF_HAND, player.isUsingItem() ? player.getOffhandItem() : new ItemStack(Items.SHIELD));
            if (tick < 70) return false;
            if (tick == 70) sea.hit(player, flicker);
            if (tick > 71 && !player.isUsingItem()) player.startUsingItem(InteractionHand.OFF_HAND);
            if (raged[0] < 0) {
                if (flicker.stance() == BronzeFlicker.Stance.RAGE) raged[0] = tick;
                return false;
            }
            clanged[0] |= flicker.moves().is(Move.CLANGOR);
            helper.assertTrue(flicker.stance() == BronzeFlicker.Stance.RAGE, "calmed down");
            if (tick % 20 == 0) {
                flicker.invulnerableTime = 0;
                flicker.hurt(player.damageSources().playerAttack(player), 1);
            }
            if (tick < raged[0] + 160) return false;
            DevTest.LOG.info("Furious after {} ticks, health {} of 200", raged[0], flicker.getHealth());
            helper.assertTrue(clanged[0], "did not snort");
            helper.assertTrue(flicker.getHealth() < 196, "still parries");
            return true;
        });
    }

    /** Three of them under one command: a line with all shields ahead, and then all of them leap on the same one at once. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void advancesInLine(GameTestHelper helper) {
        Sea sea = new Sea(helper, 7);
        sea.yard(SIZE, 60, 60, 0, 0);
        BronzeBlaze blaze = blaze(sea, Metal.BRONZE, 12, 0);
        List<BronzeFlicker> line = new ArrayList<>();
        for (int i = 0; i < 3; i++) line.add(flicker(sea, Metal.BRONZE, 9 + i, i * 4 - 5));
        IronGolem golem = sea.still(EntityType.IRON_GOLEM, -8, YARD, 0);
        golem.getAttribute(Attributes.MAX_HEALTH).setBaseValue(800);
        golem.setHealth(800);
        int[] formed = {0}, leapt = {-1};
        sea.run(860, tick -> {
            blaze.setTarget(golem);
            face(golem, blaze);
            if (tick < 40) return false;
            for (BronzeFlicker flicker : line) helper.assertTrue(Orders.of(flicker) != null, "has no orders");
            if (leapt[0] < 0) {
                Vec3 middle = line.stream().map(Entity::position).reduce(Vec3.ZERO, Vec3::add).scale(1 / 3.0), way = golem.position().subtract(middle).multiply(1, 0, 1).normalize(), aside = new Vec3(-way.z, 0, way.x);
                List<Double> places = line.stream().map(flicker -> flicker.position().subtract(middle).dot(aside)).sorted().toList();
                boolean straight = line.stream().allMatch(flicker -> Math.abs(flicker.position().subtract(middle).dot(way)) < 0.7 && flicker.stance() == BronzeFlicker.Stance.GUARD);
                if (straight && places.get(1) - places.get(0) > 0.7 && places.get(1) - places.get(0) < 1.7 && places.get(2) - places.get(1) > 0.7 && places.get(2) - places.get(1) < 1.7) formed[0]++;
                if (line.stream().anyMatch(flicker -> flicker.moves().is(Move.POUNCE))) leapt[0] = tick;
                return false;
            }
            if (tick < leapt[0] + 12) return false;
            DevTest.LOG.info("In line for {} ticks, leapt after {}, golem {}", formed[0], leapt[0], golem.getHealth());
            helper.assertTrue(line.stream().allMatch(flicker -> flicker.moves().is(Move.POUNCE) && flicker.getTarget() == golem), "not all of them leap");
            helper.assertTrue(formed[0] > 40, "in line for " + formed[0] + " ticks only");
            return true;
        });
    }

    // The blaze

    private static IronGolem foe(Sea sea, double x, double z) {
        IronGolem golem = sea.still(EntityType.IRON_GOLEM, x, YARD, z);
        golem.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        golem.setHealth(1000);
        return golem;
    }

    /** All monsters around follow its orders, and nothing that they do hurts another one. */
    @GameTest(template = "pad", timeoutTicks = 600)
    public static void commandsMonsters(GameTestHelper helper) {
        Sea sea = new Sea(helper, 8);
        sea.yard(SIZE, 60, 60, 0, 0);
        BronzeBlaze blaze = blaze(sea, Metal.BRONZE, 12, 0);
        IronGolem golem = foe(sea, -6, 0);
        List<Mob> monsters = new ArrayList<>();
        for (int i = 0; i < 3; i++) monsters.add(sea.add(EntityType.HUSK, 12, YARD, i * 3 - 9));
        Skeleton skeleton = sea.add(EntityType.SKELETON, 16, YARD, 5);
        monsters.add(skeleton);
        Creeper creeper = sea.add(EntityType.CREEPER, 14, YARD, -4);
        monsters.add(creeper);
        double[] high = {0};
        sea.run(560, tick -> {
            blaze.setTarget(golem);
            for (Mob monster : monsters) monster.clearFire();
            if (tick < 60) return false;
            if (tick == 60) {
                for (Mob monster : monsters) {
                    helper.assertTrue(Orders.of(monster) != null, monster + " has no orders");
                    helper.assertTrue(monster.getTarget() == golem, monster + " goes for " + monster.getTarget());
                }
                Mob husk = monsters.get(0);
                husk.invulnerableTime = 0;
                husk.hurt(husk.damageSources().mobAttack(skeleton), 5);
                helper.assertTrue(husk.getHealth() == husk.getMaxHealth(), "hurt by one of its own");
                helper.assertTrue(Orders.of(husk).flash() == sea.level.getGameTime(), "no flash");
                husk.setTarget(skeleton);
                helper.assertTrue(husk.getTarget() != skeleton, "goes for one of its own");
                husk.moveTo(creeper.position().add(1, 0, 0));
                creeper.ignite();
            }
            // The blast may throw it up for a moment, that does not count.
            if (creeper.isAlive()) high[0] = Math.max(high[0], sea.offset(blaze).y - YARD);
            helper.assertTrue(golem.getLastHurtByMob() != blaze, "fights by itself");
            // The golem may well have hit it.
            DamageSource last = monsters.get(0).getLastDamageSource();
            helper.assertTrue(last == null || last.getEntity() != creeper, "the creeper hurt its friend");
            if (creeper.isAlive() || tick < 200) return false;
            DevTest.LOG.info("The blaze is {} blocks up and {} away, the golem has {}", String.format("%.1f", high[0]), String.format("%.1f", flat(blaze, golem)), golem.getHealth());
            double now = sea.offset(blaze).y - YARD;
            helper.assertTrue(high[0] > 2 && high[0] < 4 && now > 2 && now < 4, "at a height of " + high[0] + ", now " + now);
            helper.assertTrue(golem.getHealth() < golem.getMaxHealth(), "nobody attacks");
            helper.assertTrue(flat(blaze, golem) > 8, "too close to the enemy");
            return true;
        });
    }

    /** With too few of them it rings, and sends out one rod for each that is missing. Skeletons rise, and when they are gone the rods come home. */
    @GameTest(template = "pad", timeoutTicks = 1100)
    public static void raisesSkeletons(GameTestHelper helper) {
        Sea sea = new Sea(helper, 9);
        sea.yard(SIZE, 60, 60, 0, 0);
        BronzeBlaze blaze = blaze(sea, Metal.BRONZE, 10, 0);
        IronGolem golem = foe(sea, -8, 0);
        for (int i = 0; i < 2; i++) sea.add(EntityType.HUSK, 13, YARD, i * 6 - 3);
        int[] most = {0, 0}, step = {0, 0};
        // A rod that finds no place is only replaced when it rings again.
        sea.run(1060, tick -> {
            blaze.setTarget(golem);
            List<BronzeRod> rods = all(sea, BronzeRod.class);
            List<Skeleton> skeletons = all(sea, Skeleton.class);
            most[0] = Math.max(most[0], rods.size());
            most[1] = Math.max(most[1], skeletons.size());
            long gone = IntStream.range(0, MetalBlaze.RODS).filter(blaze::isSpecial).count();
            helper.assertTrue(step[0] == 3 || gone == rods.size(), gone + " rods are gone, but " + rods.size() + " are out there");
            helper.assertTrue(skeletons.size() <= 8, "too many skeletons");
            if (step[0] == 0) {
                if (skeletons.size() < 8) return false;
                step[0] = 1;
                step[1] = tick;
                long swords = skeletons.stream().filter(skeleton -> skeleton.getMainHandItem().is(Items.STONE_SWORD) && skeleton.getOffhandItem().is(Items.SHIELD)).count(), bows = skeletons.stream().filter(skeleton -> skeleton.getMainHandItem().is(Items.BOW)).count();
                DevTest.LOG.info("8 skeletons after {} ticks, {} with swords, {} with bows", tick, swords, bows);
                helper.assertTrue(swords == 4 && bows == 4, swords + " with swords and " + bows + " with bows");
                return false;
            }
            for (Skeleton skeleton : skeletons) helper.assertTrue(Orders.of(skeleton) != null, "a skeleton without orders");
            if (step[0] == 1 && tick == step[1] + 40) {
                Skeleton victim = skeletons.get(0);
                helper.assertTrue(!victim.isNoAi() && victim.getTarget() == golem, "does not do anything");
                victim.hurt(golem.damageSources().mobAttack(golem), 100);
                step[0] = 2;
                step[1] = tick;
            }
            if (step[0] == 2) {
                if (rods.size() == 8) {
                    helper.assertTrue(tick < step[1] + 60, "the rod does not come back");
                    return false;
                }
                helper.assertTrue(rods.size() == 7, "all rods come back");
                step[0] = 3;
                step[1] = tick;
                blaze.hurt(golem.damageSources().mobAttack(golem), 100);
            }
            if (step[0] != 3 || tick < step[1] + 45) return false;
            helper.assertTrue(skeletons.isEmpty() && rods.isEmpty(), "still there without the blaze");
            helper.assertTrue(all(sea, ItemEntity.class).stream().noneMatch(item -> item.getItem().is(Items.BONE) || item.getItem().is(Items.SHIELD) || item.getItem().is(Items.ARROW)), "they left something");
            return true;
        });
    }

    /** A tame one makes monsters run away, most of them. A moment later they are back. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void scaresMonsters(GameTestHelper helper) {
        Sea sea = new Sea(helper, 10);
        sea.yard(SIZE, 60, 60, 0, 0);
        ServerPlayer owner = sea.player(8, YARD, 0);
        BronzeBlaze blaze = own(owner, blaze(sea, Metal.BRONZE, 8, 2));
        List<Husk> husks = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            Husk husk = sea.add(EntityType.HUSK, -1 - i % 3, YARD, i - 6);
            husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
            husk.setHealth(400);
            husks.add(husk);
        }
        int[] called = {-1};
        double[] before = new double[12];
        sea.run(660, tick -> {
            if (called[0] < 0) {
                blaze.setTarget(husks.get(0));
                for (Husk husk : husks) husk.setTarget(owner);
                if (!blaze.moves().is(Move.CALL)) return false;
                called[0] = tick;
            }
            if (tick < called[0] + 40) {
                for (int i = 0; i < 12; i++) before[i] = flat(husks.get(i), blaze);
                return false;
            }
            if (tick != called[0] + 85) return false;
            long calm = husks.stream().filter(husk -> husk.getTarget() == null).count();
            int farther = 0;
            for (int i = 0; i < 12; i++) if (flat(husks.get(i), blaze) > before[i] + 1) farther++;
            DevTest.LOG.info("{} of 12 have no target any more, {} ran", calm, farther);
            helper.assertTrue(calm >= 6, "only " + calm + " are afraid");
            helper.assertTrue(farther >= 6, "only " + farther + " run");
            return true;
        });
    }

    /** What a tame one raises is on the side of its owner, spits blue fire every three seconds, and is nothing that one could feed or shrink. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void raisesBoneBlazes(GameTestHelper helper) {
        Sea sea = new Sea(helper, 11);
        sea.yard(SIZE, 60, 60, 0, 0);
        ServerPlayer owner = sea.player(8, YARD, 0);
        BronzeBlaze blaze = own(owner, blaze(sea, Metal.BRONZE, 8, 2));
        Husk husk = dummy(sea, -5, 0, 2000);
        Set<Integer> charges = new HashSet<>();
        int[] full = {-1};
        boolean[] burnt = {false};
        sea.run(860, tick -> {
            blaze.setTarget(husk);
            husk.setTarget(owner);
            List<BoneBlaze> bones = all(sea, BoneBlaze.class);
            if (full[0] < 0) {
                if (bones.size() == 10) full[0] = tick;
                return false;
            }
            if (tick < full[0] + 60) return false;
            helper.assertTrue(bones.size() == 10, bones.size() + " of them");
            for (SoulCharge charge : all(sea, SoulCharge.class)) charges.add(charge.getId());
            burnt[0] |= husk.isOnFire();
            if (tick < full[0] + 240) return false;
            DevTest.LOG.info("10 bone blazes after {} ticks, {} charges in 180 ticks, the husk lost {}", full[0], charges.size(), husk.getMaxHealth() - husk.getHealth());
            helper.assertTrue(charges.size() >= 18 && charges.size() <= 40, charges.size() + " charges");
            helper.assertTrue(burnt[0] && husk.getHealth() < husk.getMaxHealth() - 10, "no harm done");
            helper.assertTrue(owner.getHealth() == owner.getMaxHealth(), "the owner got hurt");
            use(owner, bones.get(0), Items.WATER_BUCKET);
            helper.assertTrue(bones.get(0).isAlive() && !bones.get(0).isRemoved(), "shrinks");
            return true;
        });
    }
}
