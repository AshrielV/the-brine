package thebrinetest;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.metal.AluminumBlaze;
import io.github.ashrielv.thebrine.metal.AluminumFlicker;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static thebrinetest.MetalTests.blaze;
import static thebrinetest.MetalTests.dummy;
import static thebrinetest.MetalTests.flicker;
import static thebrinetest.Sea.YARD;

/** The aluminum ones: leaps, dives, stabs, cartwheels, swimming through the air, low passes, bent shots, and scared breezes. */
@GameTestHolder("the_brine_aluminum")
@PrefixGameTestTemplate(false)
public final class AluminumTests {
    private static final int SIZE = 26;

    private AluminumTests() {
    }

    private static <T extends Mob> T give(ServerPlayer owner, T pet, Bond.Order order) {
        pet.setData(Content.BOND, new Bond(owner.getUUID(), order, pet.blockPosition(), 0, Optional.empty()));
        return pet;
    }

    private static Vec3 moved(LivingEntity mob) {
        return mob.position().subtract(mob.xo, mob.yo, mob.zo);
    }

    private static Projectile shoot(Sea sea, Projectile shot, Vec3 from, Vec3 to, double speed, @Nullable LivingEntity shooter) {
        shot.setPos(from);
        shot.setDeltaMovement(to.subtract(from).normalize().scale(speed));
        shot.setOwner(shooter);
        sea.level.addFreshEntity(shot);
        return shot;
    }

    // The Flicker

    /** Up, a pirouette, down like a dart, a second to breathe, a stab, and off. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void leaps(GameTestHelper helper) {
        Sea sea = new Sea(helper, 0);
        sea.yard(SIZE, 60, 60, 0, 0);
        AluminumFlicker flicker = flicker(sea, Metal.ALUMINUM, -5, 0);
        Husk husk = dummy(sea, 3, 0, 200);
        husk.setNoAi(true);
        MetalTests.Blows blows = new MetalTests.Blows();
        List<Integer> dives = new ArrayList<>(), landings = new ArrayList<>(), jabs = new ArrayList<>(), dances = new ArrayList<>();
        double[] top = {0, 0, 0};
        int[] last = {-1};
        sea.run(860, tick -> {
            flicker.setTarget(husk);
            blows.check(husk, tick);
            husk.setDeltaMovement(0, husk.getDeltaMovement().y, 0);
            top[0] = Math.max(top[0], sea.offset(flicker).y - YARD);
            top[1] = Math.max(top[1], -moved(flicker).y);
            int now = flicker.moves().current().ordinal() * 10 + flicker.moves().phase();
            if (now != last[0]) {
                if (flicker.moves().is(Move.LEAP) && flicker.moves().phase() == 3) dives.add(tick);
                if (flicker.moves().is(Move.LEAP) && flicker.moves().phase() == 4) landings.add(tick);
                if (flicker.moves().is(Move.JAB)) jabs.add(tick);
                if (flicker.moves().is(Move.DANCE)) dances.add(tick);
            }
            if (flicker.moves().is(Move.DANCE)) top[2] = Math.max(top[2], flicker.distanceTo(husk));
            last[0] = now;
            helper.assertTrue(flicker.getHealth() == flicker.getMaxHealth(), "got hurt, " + flicker.getHealth() + " left");
            if (dances.size() < 3 || flicker.moves().is(Move.DANCE)) return false;
            DevTest.LOG.info("ALUMINUM: {} blocks high, down at {} blocks a tick, dived at {}, landed at {}, stabbed at {}, danced at {} up to {} blocks away, blows {} of {}", top[0], top[1], dives, landings, jabs, dances, top[2], blows.ticks, blows.amounts);
            helper.assertTrue(top[0] > 5 && top[0] < 9, "got " + top[0] + " blocks high");
            helper.assertTrue(top[1] > 1, "fell at " + top[1]);
            helper.assertTrue(landings.size() >= 3 && jabs.size() >= 2, landings.size() + " landings, " + jabs.size() + " stabs");
            for (int jab : jabs) helper.assertTrue(landings.stream().anyMatch(landing -> jab - landing == 20 || jab - landing == 21), "stabbed at " + jab + ", landed at " + landings);
            helper.assertTrue(blows.amounts.stream().filter(amount -> amount > 4).count() >= 3 && blows.amounts.stream().filter(amount -> amount < 2.5).count() >= 2, "blows of " + blows.amounts);
            helper.assertTrue(top[2] > 4, "only danced " + top[2] + " away");
            return true;
        });
    }

    /** Whoever uses that second is spared the stab. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void leavesWhenHit(GameTestHelper helper) {
        Sea sea = new Sea(helper, 1);
        sea.yard(SIZE, 60, 60, 0, 0);
        AluminumFlicker flicker = flicker(sea, Metal.ALUMINUM, -5, 0);
        flicker.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        flicker.setHealth(100);
        // It would start before the player can be hurt.
        flicker.setNoAi(true);
        ServerPlayer player = sea.player(3, YARD, 0);
        int[] hits = {0, -1};
        sea.run(660, tick -> {
            if (tick < 90) return false;
            flicker.setNoAi(false);
            player.setHealth(20);
            flicker.setTarget(player);
            helper.assertTrue(!flicker.moves().is(Move.JAB), "stabbed after all");
            if (flicker.moves().is(Move.LEAP) && flicker.moves().phase() == 4 && flicker.moves().ticks() == 6) {
                sea.hit(player, flicker);
                hits[0]++;
                hits[1] = tick;
            }
            if (hits[1] == tick - 3) helper.assertTrue(flicker.moves().is(Move.DANCE), "does " + flicker.moves().current() + " after it was hit");
            return hits[0] >= 3 && tick > hits[1] + 10;
        });
    }

    /** Whoever keeps running gets away from the dart. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void missesRunners(GameTestHelper helper) {
        Sea sea = new Sea(helper, 2);
        sea.yard(SIZE, 60, 60, 0, 0);
        AluminumFlicker flicker = flicker(sea, Metal.ALUMINUM, -4, 0);
        Husk husk = dummy(sea, 3, 0, 200);
        MetalTests.Blows blows = new MetalTests.Blows();
        int[] dives = {0, 0};
        sea.run(660, tick -> {
            flicker.setTarget(husk);
            husk.clearFire();
            // Around in a circle, as fast as somebody who sprints.
            double angle = tick * 0.28 / 6;
            husk.moveTo(sea.origin.add(Math.cos(angle) * 6, YARD, Math.sin(angle) * 6));
            boolean dives3 = flicker.moves().is(Move.LEAP) && flicker.moves().phase() == 3;
            if (dives3 && dives[1] == 0) dives[0]++;
            dives[1] = dives3 ? 1 : 0;
            blows.check(husk, tick);
            if (tick < 600) return false;
            long hits = blows.amounts.stream().filter(amount -> amount > 4).count();
            DevTest.LOG.info("ALUMINUM: hit somebody who runs with {} of {} dives", hits, dives[0]);
            helper.assertTrue(dives[0] >= 3, "only dived " + dives[0] + " times");
            helper.assertTrue(hits <= dives[0] / 2, "hit a runner with " + hits + " of " + dives[0]);
            return true;
        });
    }

    /** Without room above it, it has to stab right away. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void stabsUnderCeilings(GameTestHelper helper) {
        Sea sea = new Sea(helper, 3);
        sea.yard(SIZE, 60, 60, 0, 0);
        sea.platform(-20, 20, -20, 20, 45 + YARD + 3);
        AluminumFlicker flicker = flicker(sea, Metal.ALUMINUM, -5, 0);
        Husk husk = dummy(sea, 1, 0, 200);
        MetalTests.Blows blows = new MetalTests.Blows();
        sea.run(460, tick -> {
            flicker.setTarget(husk);
            blows.check(husk, tick);
            helper.assertTrue(!flicker.moves().is(Move.LEAP), "leaps under a ceiling");
            if (blows.ticks.size() < 3) return false;
            DevTest.LOG.info("ALUMINUM: stabbed under a ceiling at {}", blows.ticks);
            return true;
        });
    }

    /** Cartwheels. Not in time for everything, but for most of it. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void dodges(GameTestHelper helper) {
        Sea sea = new Sea(helper, 4);
        sea.yard(SIZE, 60, 60, 0, 0);
        AluminumFlicker flicker = flicker(sea, Metal.ALUMINUM, 0, 0);
        int[] count = {0, 0, 0};
        boolean[] was = {false};
        Set<Double> sides = new HashSet<>();
        sea.run(860, tick -> {
            if (flicker.getHealth() < flicker.getMaxHealth()) {
                count[1]++;
                DevTest.LOG.info("ALUMINUM: hit on tick {} by {} for {}", tick, flicker.getLastDamageSource(), flicker.getMaxHealth() - flicker.getHealth());
                flicker.setHealth(flicker.getMaxHealth());
            }
            boolean rolls = flicker.moves().is(Move.WHEEL);
            if (rolls && !was[0]) count[2]++;
            was[0] = rolls;
            if (tick % 50 == 30 && tick < 800) {
                double angle = tick;
                Vec3 middle = flicker.getBoundingBox().getCenter(), from = middle.add(Math.cos(angle) * 12, 0.8, Math.sin(angle) * 12);
                shoot(sea, count[0]++ % 2 == 0 ? new Arrow(EntityType.ARROW, sea.level) : new Snowball(sea.level, from.x, from.y, from.z), from, middle.add(0, 0.3, 0), 1.5, null);
            }
            if (tick < 850) return false;
            DevTest.LOG.info("ALUMINUM: {} shots, {} cartwheels, hit {} times", count[0], count[2], count[1]);
            helper.assertTrue(count[2] >= count[0] * 0.8, "only " + count[2] + " cartwheels for " + count[0] + " shots");
            helper.assertTrue(count[1] <= 1, "was hit " + count[1] + " times");
            helper.assertTrue(sea.offset(flicker).y > YARD - 1, "fell down");
            return true;
        });
    }

    /** It never dances or rolls off the edge of something. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void staysOnTop(GameTestHelper helper) {
        Sea sea = new Sea(helper, 5);
        sea.platform(-5, 5, -5, 5, 45 + YARD - 1);
        AluminumFlicker flicker = flicker(sea, Metal.ALUMINUM, -3, 0);
        Husk husk = dummy(sea, 2, 0, 200);
        husk.setNoAi(true);
        int[] dances = {0};
        boolean[] was = {false};
        sea.run(860, tick -> {
            flicker.setTarget(husk);
            husk.setHealth(200);
            husk.clearFire();
            husk.moveTo(sea.origin.add(2, YARD, 0));
            boolean dance = flicker.moves().is(Move.DANCE);
            if (dance && !was[0]) dances[0]++;
            was[0] = dance;
            if (tick % 100 == 0) DevTest.LOG.info("ALUMINUM: on top on tick {}: {} dances, {} at {}, husk at {}", tick, dances[0], flicker.moves().current(), sea.offset(flicker), sea.offset(husk));
            helper.assertTrue(sea.offset(flicker).y > YARD - 1, "fell off after " + tick + " ticks and " + dances[0] + " dances, during " + flicker.moves().current());
            return tick > 800 && dances[0] >= 4;
        });
    }

    /** Somebody who has fallen off a ledge gets back up. */
    @GameTest(template = "pad", timeoutTicks = 300)
    public static void climbsLedges(GameTestHelper helper) {
        Sea sea = new Sea(helper, 14);
        sea.platform(-5, 5, -5, 5, 45 + YARD - 1);
        AluminumFlicker flicker = flicker(sea, Metal.ALUMINUM, 0, 0);
        flicker.moveTo(sea.origin.add(0.5, YARD - 0.85, 6.31));
        Husk husk = dummy(sea, 2, 0, 200);
        int[] back = {0};
        sea.run(260, tick -> {
            flicker.setTarget(husk);
            husk.setHealth(200);
            if (back[0] == 0 && flicker.onGround()) DevTest.LOG.info("ALUMINUM: back on the ledge on tick {}", back[0] = tick);
            return back[0] > 0 && !flicker.moves().idle();
        });
    }

    // The blaze

    /** It swims about, up and down, without getting lost. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void swims(GameTestHelper helper) {
        Sea sea = new Sea(helper, 6);
        sea.yard(SIZE, 60, 60, 0, 0);
        AluminumBlaze blaze = blaze(sea, Metal.ALUMINUM, 0, 0);
        // Or it leaves the yard some time, and has more room below it.
        blaze.restrictTo(blaze.blockPosition(), 16);
        double[] facts = {100, 0, 0, 0};
        Vec3[] was = {Vec3.ZERO};
        int[] turns = {0, 0};
        sea.run(860, tick -> {
            Vec3 moved = moved(blaze);
            double high = sea.offset(blaze).y - YARD;
            facts[0] = Math.min(facts[0], high);
            facts[1] = Math.max(facts[1], high);
            facts[2] += moved.length();
            facts[3] = Math.max(facts[3], moved.length());
            if (moved.horizontalDistance() > 0.1) {
                if (was[0].dot(moved.normalize()) < -0.7) turns[0]++;
                was[0] = moved.normalize();
            } else turns[1]++;
            if (tick < 800) return false;
            DevTest.LOG.info("ALUMINUM: swam {} blocks in 40 s, {} to {} above the ground, {} a tick at most, turned back {} times, rested {} ticks, ended {} away", facts[2], facts[0], facts[1], facts[3], turns[0], turns[1], sea.offset(blaze).horizontalDistance());
            helper.assertTrue(facts[2] > 60, "only swam " + facts[2]);
            helper.assertTrue(facts[0] > -0.1 && facts[1] > 2 && facts[1] < 9, "between " + facts[0] + " and " + facts[1] + " above the ground");
            helper.assertTrue(turns[0] >= 1, "never turned back");
            helper.assertTrue(sea.offset(blaze).horizontalDistance() < 19, "left its place");
            return true;
        });
    }

    /** Fast, low, and nobody knows where the target will land. */
    @GameTest(template = "pad", timeoutTicks = 1500)
    public static void rams(GameTestHelper helper) {
        Sea sea = new Sea(helper, 7);
        sea.yard(SIZE, 60, 60, 0, 0);
        AluminumBlaze blaze = blaze(sea, Metal.ALUMINUM, -8, 0);
        untilUpdraft(blaze, 100000);
        Husk husk = dummy(sea, 0, 0, 200);
        MetalTests.Blows blows = new MetalTests.Blows();
        List<Integer> ways = new ArrayList<>();
        double[] facts = {0, 100, 100};
        int[] passes = {0, 0, -100};
        sea.run(1460, tick -> {
            blaze.setTarget(husk);
            husk.clearFire();
            int before = blows.ticks.size();
            // Those of the fall do not count.
            if (husk.getHealth() > 194.5) husk.setHealth(200);
            blows.check(husk, tick);
            boolean passing = blaze.moves().is(Move.PASS) && blaze.moves().phase() == 1;
            if (passing && passes[1] == 0) passes[0]++;
            passes[1] = passing ? 1 : 0;
            if (passing) {
                facts[0] = Math.max(facts[0], moved(blaze).length());
                facts[1] = Math.min(facts[1], sea.offset(blaze).y - YARD);
            }
            if (blows.ticks.size() > before) passes[2] = tick;
            if (passes[2] == tick - 1) {
                Vec3 off = moved(husk);
                ways.add((int) (Mth.atan2(off.z, off.x) * Mth.RAD_TO_DEG));
                facts[2] = Math.min(facts[2], off.y);
            }
            // Back to its place, or it would fall off some time.
            if (passes[2] > 0 && tick == passes[2] + 35) husk.moveTo(sea.origin.add(0, YARD, 0));
            if (ways.size() < 5) return false;
            DevTest.LOG.info("ALUMINUM: rammed {} times in {} passes at {}, {} blocks a tick, {} above the ground, blows {}, tossed towards {}, up at {} at least", blows.ticks.size(), passes[0], blows.ticks, facts[0], facts[1], blows.amounts, ways, facts[2]);
            helper.assertTrue(facts[0] > 1.2, "only " + facts[0] + " blocks a tick");
            helper.assertTrue(facts[1] < 0.8 && facts[1] > 0, facts[1] + " above the ground");
            helper.assertTrue(facts[2] > 0.5, "tossed up at " + facts[2]);
            helper.assertTrue(blows.ticks.size() >= passes[0] - 1, "only hit with " + blows.ticks.size() + " of " + passes[0]);
            helper.assertTrue(ways.stream().mapToInt(way -> way).max().orElse(0) - ways.stream().mapToInt(way -> way).min().orElse(0) > 60, "always tossed towards " + ways);
            return true;
        });
    }

    /** When it may do that next. */
    private static void untilUpdraft(AluminumBlaze blaze, int ticks) {
        try {
            var field = AluminumBlaze.class.getDeclaredField("untilUpdraft");
            field.setAccessible(true);
            field.setInt(blaze, ticks);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** It draws up everybody below it, and tosses them. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void updraft(GameTestHelper helper) {
        Sea sea = new Sea(helper, 12);
        sea.yard(SIZE, 60, 60, 0, 0);
        AluminumBlaze blaze = blaze(sea, Metal.ALUMINUM, -7, 0);
        untilUpdraft(blaze, 0);
        Entity[] all = {dummy(sea, 0, 0, 200), sea.add(EntityType.PIG, 4, YARD, 1), sea.add(EntityType.PIG, -2, YARD, 5), new ItemEntity(sea.level, sea.origin.x + 2, sea.origin.y + YARD, sea.origin.z - 2, new ItemStack(Items.APPLE))};
        sea.level.addFreshEntity(all[3]);
        double[] top = new double[4];
        int[] draws = {0};
        sea.run(360, tick -> {
            blaze.setTarget((LivingEntity) all[0]);
            for (int i = 0; i < 4; i++) top[i] = Math.max(top[i], sea.offset(all[i]).y - YARD);
            if (blaze.moves().is(Move.UPDRAFT)) draws[0]++;
            helper.assertTrue(!blaze.moves().is(Move.PASS), "shoots past instead");
            if (draws[0] == 0 || blaze.moves().is(Move.UPDRAFT)) return false;
            DevTest.LOG.info("ALUMINUM: drew for {} ticks, everybody got {} blocks high, husk has {} left", draws[0], top, ((LivingEntity) all[0]).getHealth());
            for (double height : top) helper.assertTrue(height > 6, "only " + height + " blocks high");
            return true;
        });
    }

    /** Whoever hits it in the middle of that is blown away, and so is everybody else, but not its owner. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void retort(GameTestHelper helper) {
        Sea sea = new Sea(helper, 13);
        sea.yard(SIZE, 60, 60, 0, 0);
        AluminumBlaze blaze = blaze(sea, Metal.ALUMINUM, -7, 0);
        untilUpdraft(blaze, 0);
        Husk husk = dummy(sea, 0, 0, 200);
        Mob pig = sea.add(EntityType.PIG, 5, YARD, 0), friend = sea.add(EntityType.WOLF, 2, YARD, 3);
        ServerPlayer owner = sea.player(0, YARD, 14);
        ((net.minecraft.world.entity.animal.Wolf) friend).tame(owner);
        give(owner, blaze, Bond.Order.STAY);
        int[] hit = {-1};
        double[] far = {0, 0, 0, 0};
        sea.run(360, tick -> {
            blaze.setTarget(husk);
            if (hit[0] < 0 && blaze.moves().is(Move.UPDRAFT) && blaze.moves().phase() == 1 && blaze.moves().ticks() == 4) {
                blaze.invulnerableTime = 0;
                blaze.hurt(sea.level.damageSources().mobAttack(husk), 1);
                hit[0] = tick;
                helper.assertTrue(blaze.moves().phase() == 2, "does not mind: " + blaze.moves().phase());
                far[3] = friend.getY();
            }
            if (hit[0] < 0) return false;
            far[0] = Math.max(far[0], husk.distanceTo(blaze));
            far[1] = Math.max(far[1], pig.distanceTo(blaze));
            helper.assertTrue(friend.getY() < far[3] + 1.5, "draws up a friend");
            if (tick < hit[0] + 70) return false;
            DevTest.LOG.info("ALUMINUM: blew them {} and {} blocks away", far[0], far[1]);
            helper.assertTrue(far[0] > 14 && far[1] > 10, "only " + far[0] + " and " + far[1] + " blocks away");
            return true;
        });
    }

    /** Nothing that is shot at it from a distance gets there. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void bendsShots(GameTestHelper helper) {
        Sea sea = new Sea(helper, 8);
        sea.yard(SIZE, 60, 60, 0, 0);
        AluminumBlaze blaze = blaze(sea, Metal.ALUMINUM, 0, 0);
        List<Projectile> shots = new ArrayList<>();
        double[] nearest = {100};
        int[] count = {0, 0};
        sea.run(860, tick -> {
            if (tick % 25 == 20 && tick < 800) {
                Vec3 middle = blaze.getBoundingBox().getCenter();
                for (int i = 0; i < 3; i++) {
                    double angle = tick + i * 2.1;
                    Vec3 from = middle.add(Math.cos(angle) * 12, i * 1.5, Math.sin(angle) * 12);
                    Projectile shot = switch (i) {
                        case 0 -> new Arrow(EntityType.ARROW, sea.level);
                        case 1 -> new Snowball(sea.level, from.x, from.y, from.z);
                        default -> new SmallFireball(sea.level, from.x, from.y, from.z, Vec3.ZERO);
                    };
                    shots.add(shoot(sea, shot, from, middle, i == 0 ? 2.5 : 1.2, null));
                    count[0]++;
                }
            }
            shots.removeIf(Projectile::isRemoved);
            for (Projectile shot : shots) if (shot.getDeltaMovement().length() > 0.1) nearest[0] = Math.min(nearest[0], shot.distanceTo(blaze));
            if (blaze.getHealth() < blaze.getMaxHealth()) {
                count[1]++;
                blaze.setHealth(blaze.getMaxHealth());
            }
            if (tick < 830) return false;
            DevTest.LOG.info("ALUMINUM: {} shots, {} of them hit it, the nearest went past {} blocks away", count[0], count[1], nearest[0]);
            helper.assertTrue(count[1] == 0, "was hit by " + count[1] + " of " + count[0]);
            return true;
        });
    }

    /** The shots of its owner fly straight. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void letsFriendsShoot(GameTestHelper helper) {
        Sea sea = new Sea(helper, 9);
        sea.yard(SIZE, 60, 60, 0, 0);
        ServerPlayer owner = sea.player(-12, YARD, 0);
        AluminumBlaze blaze = give(owner, blaze(sea, Metal.ALUMINUM, 0, 1.6), Bond.Order.STAY);
        blaze.setNoAi(true);
        Husk husk = dummy(sea, 12, 0, 100);
        sea.run(360, tick -> {
            if (tick == 100) shoot(sea, new Arrow(EntityType.ARROW, sea.level), sea.origin.add(-10, YARD + 1.5, 0), sea.origin.add(12, YARD + 1.9, 0), 3, owner);
            if (tick < 130) return false;
            helper.assertTrue(sea.damage(owner, husk) > 0, "the arrow did not get there");
            return true;
        });
    }

    /** Breezes want nothing but to get away from it. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void scaresBreezes(GameTestHelper helper) {
        Sea sea = new Sea(helper, 10);
        sea.yard(SIZE, 60, 60, 0, 0);
        Breeze breeze = sea.add(EntityType.BREEZE, 2, YARD, 0);
        ServerPlayer player = sea.player(8, YARD, 4);
        AluminumBlaze[] blaze = {null};
        int[] angry = {0, 0};
        double[] distance = {0, 0};
        sea.run(660, tick -> {
            player.setHealth(20);
            boolean fights = breeze.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET);
            if (tick < 160) {
                if (tick > 90 && fights) angry[0]++;
                return false;
            }
            if (tick == 160) {
                blaze[0] = blaze(sea, Metal.ALUMINUM, 0, 0);
                blaze[0].setNoAi(true);
                breeze.moveTo(sea.origin.add(3, YARD, 0));
                return false;
            }
            if (tick > 175 && fights && breeze.distanceTo(blaze[0]) < 12) angry[1]++;
            distance[0] = Math.max(distance[0], breeze.distanceTo(blaze[0]));
            if (tick < 400) return false;
            DevTest.LOG.info("ALUMINUM: the breeze was after the player for {} of 70 ticks before, {} after, and got {} blocks away", angry[0], angry[1], distance[0]);
            helper.assertTrue(angry[0] > 20, "the breeze had nothing against the player anyway");
            helper.assertTrue(angry[1] <= 10, "still after the player for " + angry[1] + " ticks");
            helper.assertTrue(distance[0] > 10, "only got " + distance[0] + " blocks away");
            return true;
        });
    }

    /** A pet stays where it is told to, and stays close when it follows. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void obeys(GameTestHelper helper) {
        Sea sea = new Sea(helper, 11);
        sea.yard(SIZE, 60, 60, 0, 0);
        ServerPlayer owner = sea.player(0, YARD, 0);
        AluminumBlaze stays = give(owner, blaze(sea, Metal.ALUMINUM, 10, 10), Bond.Order.STAY), follows = give(owner, blaze(sea, Metal.ALUMINUM, -6, 0), Bond.Order.FOLLOW);
        AluminumFlicker small = give(owner, flicker(sea, Metal.ALUMINUM, -6, 3), Bond.Order.FOLLOW);
        Vec3 post = stays.position();
        double[] far = {0, 0, 0, 0};
        sea.run(860, tick -> {
            if (tick == 300) sea.put(owner, -14, YARD, -14);
            far[0] = Math.max(far[0], stays.position().distanceTo(post));
            if (tick > 100 && tick < 300 || tick > 420) {
                far[1] = Math.max(far[1], follows.distanceTo(owner));
                far[2] = Math.max(far[2], small.distanceTo(owner));
            }
            far[3] += moved(follows).length();
            if (tick < 800) return false;
            DevTest.LOG.info("ALUMINUM: stayed within {}, followed within {} and {}, swam {} blocks", far[0], far[1], far[2], far[3]);
            helper.assertTrue(far[0] < 3.5, "left its post by " + far[0]);
            helper.assertTrue(far[1] < 13 && far[2] < 13, "was " + far[1] + " and " + far[2] + " away from its owner");
            return true;
        });
    }
}
