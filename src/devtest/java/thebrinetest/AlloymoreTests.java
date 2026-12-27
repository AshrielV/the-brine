package thebrinetest;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.metal.BoneBlaze;
import io.github.ashrielv.thebrine.metal.BrassBlaze;
import io.github.ashrielv.thebrine.metal.BrassFlicker;
import io.github.ashrielv.thebrine.metal.BronzeBlaze;
import io.github.ashrielv.thebrine.metal.BronzeCross;
import io.github.ashrielv.thebrine.metal.BronzeFlicker;
import io.github.ashrielv.thebrine.metal.CopperBlaze;
import io.github.ashrielv.thebrine.metal.CopperFlicker;
import io.github.ashrielv.thebrine.metal.CopperMob;
import io.github.ashrielv.thebrine.metal.ElectrumBlaze;
import io.github.ashrielv.thebrine.metal.ElectrumRod;
import io.github.ashrielv.thebrine.metal.GuardNote;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.MetalMob;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.metal.Orders;
import io.github.ashrielv.thebrine.metal.TinBlaze;
import io.github.ashrielv.thebrine.metal.TinFlicker;
import io.github.ashrielv.thebrine.metal.TinRod;
import io.github.ashrielv.thebrine.metal.Trance;
import io.github.ashrielv.thebrine.metal.ZincFlicker;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static thebrinetest.AlloyTests.all;
import static thebrinetest.AlloyTests.isTied;
import static thebrinetest.AlloyTests.own;
import static thebrinetest.AlloyTests.tough;
import static thebrinetest.AlloyTests.yard;
import static thebrinetest.MetalTests.blaze;
import static thebrinetest.MetalTests.flicker;
import static thebrinetest.Sea.YARD;

/** More of what alloys and the metals they are made of do for each other: bronze, brass, and electrum with silver spikes. */
@GameTestHolder("the_brine_alloymore")
@PrefixGameTestTemplate(false)
public final class AlloymoreTests {
    private AlloymoreTests() {
    }

    // Bronze and tin

    private static IronGolem golem(Sea sea, double x, double z, double health) {
        return tough(sea.still(EntityType.IRON_GOLEM, x, YARD, z), health);
    }

    private static List<TinRod> rods(Sea sea, Mob tin) {
        List<TinRod> rods = all(sea, TinRod.class);
        rods.removeIf(rod -> rod.master() != tin);
        return rods;
    }

    /** Three lose their heads when it rings, and no more. All of their rods raise somebody, which makes 46 in the end. When it is over they are whole again. */
    @GameTest(template = "pad", timeoutTicks = 1500)
    public static void raisesAnArmy(GameTestHelper helper) {
        Sea sea = yard(helper, 19);
        // Somebody has to be close, or else the skeletons despawn as soon as there are players anywhere.
        sea.player(0, YARD, -17).setGameMode(GameType.CREATIVE);
        IronGolem golem = golem(sea, -14, 0, 9000);
        BronzeBlaze blaze = tough(blaze(sea, Metal.BRONZE, 4, 0), 900);
        List<TinBlaze> tins = new ArrayList<>();
        for (int i = 0; i < 4; i++) tins.add(tough(blaze(sea, Metal.TIN, 8, -4.5 + i * 3), 900));
        int[] full = {-1}, over = {-1}, most = {0};
        double[] high = {-9}, low = {9}, wide = {0};
        // What was thrown over the edge lies in the sea, and only grows back after a while.
        Map<Integer, Mob> sunk = new HashMap<>();
        sea.run(1450, tick -> {
            for (TinRod rod : all(sea, TinRod.class)) if (sea.offset(rod).y < YARD - 3 && rod.master() != null) sunk.put(rod.getId(), rod.master());
            if (over[0] < 0) blaze.setTarget(golem);
            List<Mob> heads = blaze.heads();
            helper.assertTrue(heads.size() <= 3, "too many heads");
            most[0] = Math.max(most[0], blaze.ranks().size());
            if (over[0] < 0) {
                for (Mob head : heads) {
                    Trance trance = ((TinBlaze) head).trance();
                    if (trance.isLoose()) helper.assertTrue(((TinBlaze) head).rods().left() == 0 && head.getBbHeight() < 0.6, "more than a head");
                    if (!trance.isLoose() || head.tickCount % 3 != 0 || ((TinBlaze) head).moves().phase() < Trance.ORBITS) continue;
                    Vec3 off = head.position().add(0, 0.25, 0).subtract(blaze.position());
                    high[0] = Math.max(high[0], off.y);
                    low[0] = Math.min(low[0], off.y);
                    wide[0] = Math.max(wide[0], off.horizontalDistance());
                }
                if (heads.size() == 3 && blaze.ranks().size() >= 46) full[0] = full[0] < 0 ? tick : full[0];
                if (full[0] < 0 || tick < full[0] + 40) return false;
                // The fourth one does what it is told, like any other monster.
                helper.assertTrue(tins.stream().filter(tin -> !tin.trance().isOn()).count() == 1, "the fourth one as well");
                long skeletons = blaze.ranks().stream().filter(mob -> mob.getType() == EntityType.SKELETON).count();
                DevTest.LOG.info("{} under command after {} ticks, {} of them skeletons, heads from {} to {} above it and up to {} beside it", most[0], full[0], skeletons, low[0], high[0], wide[0]);
                helper.assertTrue(high[0] > 2.2 && low[0] < -0.8 && wide[0] > 1.5 && wide[0] < 3.2, "strange orbits");
                // Without its head the rods have nobody to go back to, and nothing holds the skeletons together.
                Mob victim = heads.getFirst();
                int before = blaze.ranks().size();
                victim.hurt(sea.level.damageSources().genericKill(), 9000);
                helper.assertTrue(!victim.isAlive(), "a head that cannot die");
                over[0] = tick;
                most[0] = before;
                return false;
            }
            if (tick == over[0] + 3) helper.assertTrue(blaze.ranks().size() <= most[0] - 10, "still " + blaze.ranks().size() + " of " + most[0]);
            if (tick < over[0] + 10) return false;
            blaze.setTarget(null);
            blaze.ranks().forEach(mob -> mob.setTarget(null));
            if (tick < over[0] + 460) return false;
            helper.assertTrue(blaze.heads().isEmpty() && all(sea, Skeleton.class).isEmpty(), "it never ends");
            for (TinBlaze tin : tins) if (tin.isAlive()) helper.assertTrue(!tin.trance().isOn() && tin.rods().left() >= 12 - Collections.frequency(sunk.values(), tin) && tin.getBbHeight() > 1 && !tin.isApart(), "not whole again: " + tin.rods().left() + ", " + tin.moves().current());
            return true;
        });
    }

    /** A tame one does the same, for its owner: the skeletons leave them alone, and go for their enemy. A tin one that has to stay does not hear it. */
    @GameTest(template = "pad", timeoutTicks = 1000)
    public static void raisesForItsOwner(GameTestHelper helper) {
        Sea sea = yard(helper, 20);
        ServerPlayer owner = sea.player(10, YARD, 2);
        owner.setHealth(20);
        Husk husk = tough(sea.still(EntityType.HUSK, -8, YARD, 0), 3000);
        BronzeBlaze blaze = own(owner, blaze(sea, Metal.BRONZE, 6, 0));
        TinFlicker tin = own(owner, flicker(sea, Metal.TIN, 9, -3)), stays = own(owner, flicker(sea, Metal.TIN, 9, 5));
        stays.setData(Content.BOND, new Bond(owner.getUUID(), Bond.Order.STAY, stays.blockPosition(), 0, Optional.empty()));
        int[] armed = {-1};
        sea.run(950, tick -> {
            blaze.setTarget(husk);
            helper.assertTrue(!stays.trance().isOn(), "leaves its post");
            List<Skeleton> skeletons = all(sea, Skeleton.class);
            for (Skeleton skeleton : skeletons) helper.assertTrue(skeleton.getTarget() != owner, "after its owner");
            if (armed[0] < 0 && skeletons.size() == 8) armed[0] = tick;
            if (armed[0] < 0 || tick < armed[0] + 200) return false;
            float hurt = 0;
            for (Skeleton skeleton : skeletons) hurt += sea.damage(skeleton, husk);
            DevTest.LOG.info("8 skeletons of the owner after {} ticks, {} damage, {} bone blazes", armed[0], hurt, all(sea, BoneBlaze.class).size());
            helper.assertTrue(tin.trance().isOn() && hurt > 10, "only " + hurt);
            helper.assertTrue(all(sea, BoneBlaze.class).size() == BronzeBlaze.WANTED, "the tin rods count for the others");
            return true;
        });
    }

    private static void strike(Sea sea, BronzeFlicker flicker, Mob from, double angle, float amount) {
        Vec3 way = Vec3.directionFromRotation(0, flicker.getYHeadRot() + (float) angle);
        from.setPos(flicker.position().add(way.scale(2)));
        flicker.invulnerableTime = 0;
        flicker.hurt(sea.level.damageSources().mobAttack(from), amount);
    }

    /** Two of tin give two rods each. With those a bronze one is open only from behind. One that breaks comes back, and in the end they all go home. */
    @GameTest(template = "pad", timeoutTicks = 1200)
    public static void carriesTinCrosses(GameTestHelper helper) {
        Sea sea = yard(helper, 21);
        BronzeFlicker flicker = tough(flicker(sea, Metal.BRONZE, 0, 0), 400);
        TinFlicker one = flicker(sea, Metal.TIN, 7, 3), other = flicker(sea, Metal.TIN, 7, -3), late = flicker(sea, Metal.TIN, -9, 0);
        Husk husk = sea.still(EntityType.HUSK, 12, YARD, 12);
        int[] stage = {0}, since = {0};
        sea.run(1150, tick -> {
            husk.setTarget(null);
            for (TinFlicker tin : List.of(one, other, late)) helper.assertTrue(!tin.isAlive() || tin.rods().left() >= 6, "gives away too much");
            if (stage[0] == 0) {
                if (flicker.spares().held() < 2) return false;
                DevTest.LOG.info("Both crosses after {} ticks", tick);
                helper.assertTrue(one.rods().left() + other.rods().left() + late.rods().left() == 20, "wrong number of rods");
                // It does not grow new ones for those, no matter how well it feels.
                for (TinFlicker tin : List.of(one, other, late)) tin.heal(400);
                stage[0] = 1;
                since[0] = tick;
            }
            int late0 = tick - since[0];
            if (stage[0] == 1) {
                if (late0 == 5) for (double angle : new double[]{90, -90, 60, -60, 0}) {
                    float before = flicker.getHealth();
                    strike(sea, flicker, husk, angle, 1);
                    helper.assertTrue(flicker.getHealth() == before, "gets through from " + angle);
                }
                if (late0 == 6) {
                    float before = flicker.getHealth();
                    strike(sea, flicker, husk, 180, 2);
                    helper.assertTrue(flicker.getHealth() < before, "covers its back");
                    strike(sea, flicker, husk, 90, 30);
                    helper.assertTrue(flicker.spares().held() == 1, "does not break");
                    husk.setPos(sea.origin.add(12, YARD, 12));
                }
                if (late0 < 7 || flicker.spares().held() < 2) return false;
                DevTest.LOG.info("The broken one is back after {} ticks", late0 - 6);
                helper.assertTrue(one.rods().left() + other.rods().left() + late.rods().left() == 20, "grew some, or got some back: " + one.rods().left() + ", " + other.rods().left() + ", " + late.rods().left());
                flicker.hurt(sea.level.damageSources().genericKill(), 9000);
                stage[0] = 2;
                since[0] = tick;
                return false;
            }
            if (late0 > 400) helper.fail("still not back: " + one.rods().left() + ", " + other.rods().left() + ", " + late.rods().left());
            return one.rods().left() == 8 && other.rods().left() == 8 && late.rods().left() == 8;
        });
    }

    /** It throws them all the time, and still there is always one in front of it. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void attacksAndBlocks(GameTestHelper helper) {
        Sea sea = yard(helper, 22);
        BronzeFlicker flicker = tough(flicker(sea, Metal.BRONZE, 0, 0), 400), plain = tough(flicker(sea, Metal.BRONZE, 0, 15), 400);
        TinBlaze tin = blaze(sea, Metal.TIN, -6, -8), more = blaze(sea, Metal.TIN, -6, -12);
        IronGolem golem = golem(sea, 5, 0, 5000), second = golem(sea, 5, 15, 5000);
        int[] ready = {-1}, open = {0}, thrown = {0};
        Set<Integer> crosses = new HashSet<>();
        float[] before = {0, 0};
        sea.run(850, tick -> {
            if (ready[0] < 0) {
                if (plain.spares().held() > 0) helper.fail("helps the wrong one");
                if (flicker.spares().held() < 2) return false;
                ready[0] = tick;
                tin.discard();
                more.discard();
            }
            flicker.setTarget(golem);
            plain.setTarget(second);
            if (tick == ready[0] + 60) {
                before[0] = golem.getHealth();
                before[1] = second.getHealth();
            }
            if (tick <= ready[0] + 60) return false;
            for (BronzeCross cross : all(sea, BronzeCross.class)) if (cross.number() > 0 && crosses.add(cross.getId())) thrown[0]++;
            if (flicker.spares().held() == 0 && flicker.isCrossOut()) open[0]++;
            if (tick < ready[0] + 360) return false;
            float with = before[0] - golem.getHealth(), without = before[1] - second.getHealth();
            DevTest.LOG.info("{} throws in 300 ticks, {} damage instead of {}, open for {} ticks", thrown[0], with, without, open[0]);
            helper.assertTrue(thrown[0] >= 12 && open[0] == 0 && with > without * 1.3, "not worth it: " + thrown[0] + " throws, " + with + " against " + without + ", open for " + open[0]);
            return true;
        });
    }

    // Bronze and copper

    /** Two of copper look after a blaze, better blazes than Flickers, and go for whoever attacks it. None of them listens to its bell. */
    @GameTest(template = "pad", timeoutTicks = 1100)
    public static void guardsBlaze(GameTestHelper helper) {
        Sea sea = yard(helper, 23);
        BronzeBlaze blaze = tough(blaze(sea, Metal.BRONZE, 0, 0), 900);
        List<CopperFlicker> flickers = new ArrayList<>();
        for (int i = 0; i < 3; i++) flickers.add(tough(flicker(sea, Metal.COPPER, 10, -6 + i * 6), 200));
        List<CopperBlaze> blazes = new ArrayList<>();
        IronGolem golem = golem(sea, -12, 0, 5000);
        int[] near = {0}, counted = {0}, kicked = {-1};
        double[] wall = {0};
        sea.run(1050, tick -> {
            for (Mob copper : blaze.guards()) helper.assertTrue(Orders.of(copper) == null, "takes orders");
            if (tick == 100) {
                helper.assertTrue(blaze.guards().size() == 2 && blaze.guards().stream().allMatch(CopperFlicker.class::isInstance), "guarded by " + blaze.guards().size());
                for (int i = 0; i < 2; i++) blazes.add(tough(blaze(sea, Metal.COPPER, 9, -3 + i * 6), 200));
            }
            if (tick == 200) {
                helper.assertTrue(blaze.guards().size() == 2 && new HashSet<Object>(blaze.guards()).equals(new HashSet<Object>(blazes)), "not relieved");
                helper.assertTrue(flickers.stream().allMatch(flicker -> flicker.duty().ward() == null), "still on duty");
            }
            if (tick > 200 && tick < 400) {
                for (CopperBlaze guard : blazes) {
                    // The blaze may have strolled up to the golem.
                    if (guard.getTarget() != null) continue;
                    counted[0]++;
                    if (guard.distanceTo(blaze) < 7.5) near[0]++;
                }
            }
            if (tick < 400) return false;
            // Somebody comes to destroy it.
            blaze.setTarget(golem);
            if (tick == 400) helper.assertTrue(counted[0] > 60 && near[0] > counted[0] * 0.9, "strays: " + near[0] + " of " + counted[0]);
            if (tick == 520) {
                golem.setPos(blaze.position().add(4, 0, 0));
                blaze.hurt(sea.level.damageSources().mobAttack(golem), 1);
            }
            if (tick > 520 && kicked[0] < 0 && blazes.stream().anyMatch(guard -> sea.damage(guard, golem) > 0)) kicked[0] = tick - 520;
            if (tick > 520) helper.assertTrue(blazes.stream().allMatch(guard -> guard.distanceTo(blaze) < 24), "gone");
            if (kicked[0] < 0) return false;
            DevTest.LOG.info("Near it for {} of {} ticks, and kicked somebody away after {}", near[0], counted[0], kicked[0]);
            return true;
        });
    }

    /** A tame bronze blaze frightens zombies, but nothing that is made of copper. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void copperKnowsNoFear(GameTestHelper helper) {
        Sea sea = yard(helper, 24);
        ServerPlayer owner = sea.player(4, YARD, 0);
        BronzeBlaze blaze = own(owner, blaze(sea, Metal.BRONZE, 2, 0));
        List<Mob> copper = new ArrayList<>();
        for (int i = 0; i < 3; i++) copper.add(flicker(sea, Metal.COPPER, -5, -4 + i * 4));
        copper.add(blaze(sea, Metal.COPPER, -7, 2));
        Husk husk = MetalTests.dummy(sea, -6, 8, 500);
        int[] called = {-1};
        sea.run(650, tick -> {
            owner.setHealth(20);
            blaze.setTarget(husk);
            husk.setTarget(owner);
            for (Mob mob : copper) helper.assertTrue(!mob.hasData(Content.AFRAID) && Orders.of(mob) == null, "impressed");
            if (called[0] < 0 && blaze.moves().is(Move.CALL)) called[0] = tick;
            return called[0] >= 0 && tick > called[0] + 60;
        });
    }

    /** Four of copper stand all around the target of a bronze Flicker. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void surroundsTarget(GameTestHelper helper) {
        Sea sea = yard(helper, 25);
        BronzeFlicker leader = tough(flicker(sea, Metal.BRONZE, 7, 0), 500);
        List<CopperFlicker> squad = new ArrayList<>();
        for (int i = 0; i < 4; i++) squad.add(tough(flicker(sea, Metal.COPPER, 10, -5 + i * 3), 200));
        IronGolem golem = golem(sea, -3, 0, 5000);
        int[] around = {0};
        double[] gap = {0};
        sea.run(650, tick -> {
            leader.setTarget(golem);
            if (tick < 30) return false;
            for (CopperFlicker one : squad) helper.assertTrue(one.getTarget() == golem && one.duty().leader() == leader, "does not follow");
            if (tick < 160) return false;
            // The biggest part of the circle in which nobody stands, over some time.
            double[] angles = squad.stream().mapToDouble(one -> Math.atan2(one.getZ() - golem.getZ(), one.getX() - golem.getX())).sorted().toArray();
            double widest = angles[0] + Math.PI * 2 - angles[3];
            for (int i = 0; i < 3; i++) widest = Math.max(widest, angles[i + 1] - angles[i]);
            gap[0] += Math.toDegrees(widest);
            around[0]++;
            if (tick < 360) return false;
            float hurt = 0;
            for (CopperFlicker one : squad) hurt += sea.damage(one, golem);
            DevTest.LOG.info("The widest gap was {} degrees on average, {} damage, kicks {}, away {}, leader {}", gap[0] / around[0], hurt, squad.stream().map(one -> one.moves().count()).toList(), squad.stream().map(one -> one.distanceTo(golem)).toList(), sea.damage(leader, golem));
            helper.assertTrue(gap[0] / around[0] < 165 && hurt > 3 && squad.stream().allMatch(one -> one.moves().count() >= 8), "not surrounded: " + gap[0] / around[0] + ", " + hurt);
            return true;
        });
    }

    /** Tied to a silver one it keeps all of its rods and sticks spikes of silver in the ground, which take a tenth of what somebody has at best. */
    @GameTest(template = "pad", timeoutTicks = 1200)
    public static void plantsSilverSpikes(GameTestHelper helper) {
        Sea sea = yard(helper, 26);
        ElectrumBlaze electrum = tough(blaze(sea, Metal.ELECTRUM, 6, 0), 500);
        Mob silver = tough(blaze(sea, Metal.SILVER, 10, 2), 500);
        silver.targetSelector.removeAllGoals(goal -> true);
        Husk husk = MetalTests.dummy(sea, -5, 0, 1000);
        Set<Integer> spikes = new HashSet<>();
        int[] missing = {0}, most = {0}, ties = {0};
        float[] worst = {0};
        sea.run(1100, tick -> {
            boolean tied = isTied(silver, electrum);
            if (tied || electrum.moves().is(Move.SNARE)) electrum.setTarget(husk);
            else electrum.setTarget(null);
            silver.setTarget(null);
            List<ElectrumRod> out = all(sea, ElectrumRod.class);
            for (ElectrumRod rod : out) {
                if (rod.isHidden()) continue;
                helper.assertTrue(rod.isSilver(), "one of its own rods");
                spikes.add(rod.getId());
                if (rod.state() == ElectrumRod.State.LODGED && rod.getY() > sea.origin.y + YARD + 0.4) helper.fail("not in the ground: " + sea.offset(rod));
                ties[0] = Math.max(ties[0], rod.tied().size());
            }
            if (electrum.moves().is(Move.SNARE)) for (int i = 0; i < 12; i++) if (electrum.isSpecial(i) && out.stream().noneMatch(ElectrumRod::isHidden)) missing[0]++;
            most[0] = Math.max(most[0], (int) out.stream().filter(rod -> !rod.isHidden()).count());
            float hurt = sea.damage(electrum, husk);
            worst[0] = Math.max(worst[0], hurt);
            if (spikes.size() < 8 || out.stream().anyMatch(rod -> !rod.isHidden())) return false;
            DevTest.LOG.info("{} spikes, {} at once, tied to {} others, the husk with 1000 lost {} by now", spikes.size(), most[0], ties[0], hurt);
            helper.assertTrue(missing[0] == 0, "some of its rods are gone");
            helper.assertTrue(most[0] >= 3 && most[0] <= 4 && ties[0] > 0, "no fence");
            // Three or four of them twice, less what its armor and a miss or two keep away.
            helper.assertTrue(hurt > 300 && hurt < 1100, "wrong damage: " + hurt);
            return true;
        });
    }

    // Brass

    private static int level(LivingEntity mob, Holder<MobEffect> effect) {
        MobEffectInstance has = mob.getEffect(effect);
        return has == null ? -1 : has.getAmplifier();
    }

    private static int left(LivingEntity mob, Holder<MobEffect> effect) {
        MobEffectInstance has = mob.getEffect(effect);
        return has == null ? 0 : has.getDuration();
    }

    /** One that stands still, fights nobody and has a lot of health. */
    private static <T extends Mob> T calm(T mob) {
        mob.goalSelector.removeAllGoals(goal -> true);
        mob.targetSelector.removeAllGoals(goal -> true);
        return tough(mob, 400);
    }

    /** What the Flicker of brass plays gets two levels stronger with two of copper. The third one only listens. */
    @GameTest(template = "pad", timeoutTicks = 1300)
    public static void copperPlaysAlong(GameTestHelper helper) {
        Sea sea = yard(helper, 27);
        BrassFlicker brass = tough(flicker(sea, Metal.BRASS, 0, 0), 400);
        List<Mob> copper = List.of(calm(flicker(sea, Metal.COPPER, 4, 2)), calm(blaze(sea, Metal.COPPER, 4, -2)), calm(flicker(sea, Metal.COPPER, 7, 0)));
        Husk friend = MetalTests.dummy(sea, 0, 5, 400);
        IronGolem golem = golem(sea, -12, 0, 5000);
        Set<Move> played = new HashSet<>();
        int[] strength = {-1}, speed = {-1}, cure = {-1}, wither = {-1}, most = {0};
        sea.run(1250, tick -> {
            brass.setTarget(golem);
            friend.setTarget(golem);
            // Close enough to be whistled at, and to be heard by those of copper.
            if (brass.moves().idle() && (brass.distanceTo(golem) > 9 || sea.offset(brass).horizontalDistance() > 6)) {
                brass.setPos(sea.origin.add(0, YARD, 0));
                golem.setPos(sea.origin.add(-8, YARD, 0));
            }
            long playing = copper.stream().filter(mob -> ((CopperMob) mob).horn().isPlaying()).count();
            most[0] = Math.max(most[0], (int) playing);
            helper.assertTrue(playing <= 2, "three at once");
            for (Mob mob : copper) helper.assertTrue(!((CopperMob) mob).horn().isPlaying() || ((CopperMob) mob).horn().leader() == brass, "plays with nobody");
            if (playing == 2) played.add(brass.moves().current());
            for (LivingEntity one : List.of(friend, copper.get(0), copper.get(1), copper.get(2))) {
                strength[0] = Math.max(strength[0], level(one, MobEffects.DAMAGE_BOOST));
                speed[0] = Math.max(speed[0], level(one, MobEffects.MOVEMENT_SPEED));
                cure[0] = Math.max(cure[0], Math.max(level(one, MobEffects.REGENERATION), level(one, MobEffects.POISON)));
            }
            wither[0] = Math.max(wither[0], level(golem, MobEffects.WITHER));
            if (tick % 200 == 199) DevTest.LOG.info("SONG {}: strength {}, speed {}, cure {}, wither {}, with {}, brass {}, golem {} away", tick, strength[0], speed[0], cure[0], wither[0], played, brass.moves().current(), brass.distanceTo(golem));
            if (strength[0] < 3 || speed[0] < 2 || cure[0] < 3 || wither[0] < 2) return false;
            DevTest.LOG.info("After {} ticks: strength {}, speed {}, regeneration {}, wither {}, played along with {}", tick, strength[0], speed[0], cure[0], wither[0], played);
            helper.assertTrue(strength[0] == 3 && speed[0] == 2 && cure[0] == 3 && wither[0] == 2 && most[0] == 2, "too strong");
            return true;
        });
    }

    /** The alarm, the notes of the harp and the hum of the blaze. A blow makes one of copper stop humming. */
    @GameTest(template = "pad", timeoutTicks = 1700)
    public static void copperHumsAlong(GameTestHelper helper) {
        Sea sea = yard(helper, 28);
        BrassBlaze brass = tough(blaze(sea, Metal.BRASS, 0, 0), 400);
        CopperFlicker one = calm(flicker(sea, Metal.COPPER, 4, 2));
        CopperBlaze other = calm(blaze(sea, Metal.COPPER, 4, -2));
        Husk friend = MetalTests.dummy(sea, 2, 6, 400);
        IronGolem golem = golem(sea, -10, 0, 5000);
        int[] haste = {-1}, notes = {0}, wither = {-1}, slow = {-1}, hushed = {-1};
        sea.run(1650, tick -> {
            brass.setTarget(golem);
            haste[0] = Math.max(haste[0], level(friend, MobEffects.DIG_SPEED));
            GuardNote note = GuardNote.of(friend);
            if (note != null) notes[0] = Math.max(notes[0], note.hits());
            wither[0] = Math.max(wither[0], level(golem, MobEffects.WITHER));
            slow[0] = Math.max(slow[0], level(golem, MobEffects.MOVEMENT_SLOWDOWN));
            boolean hums = brass.moves().is(Move.THRUM) && brass.moves().phase() == 1;
            if (hums && brass.moves().ticks() == 30) helper.assertTrue(one.moves().is(Move.THRUM) && one.moves().phase() == 1 && other.moves().is(Move.THRUM) && other.moves().phase() == 1, "they do not hum");
            if (haste[0] < 2 || notes[0] < 3 || wither[0] < 2) return false;
            if (hushed[0] < 0) {
                if (!hums || brass.moves().ticks() != 45) return false;
                helper.assertTrue(haste[0] == 2 && notes[0] == 3 && wither[0] == 2 && slow[0] == 5, "too strong: " + slow[0]);
                // It has got a note as well, which would take that.
                other.removeData(Content.GUARD_NOTE);
                other.hurt(sea.level.damageSources().mobAttack(golem), 1);
                helper.assertTrue(other.moves().phase() == 2 && one.moves().phase() == 1, "goes on");
                hushed[0] = tick;
                return false;
            }
            if (tick < hushed[0] + 80) return false;
            DevTest.LOG.info("Haste {}, {} notes, wither {}, slowness {}, and wither {} after one of them was hit", haste[0], notes[0], wither[0], slow[0], level(golem, MobEffects.WITHER));
            helper.assertTrue(level(golem, MobEffects.WITHER) == 1, "still as strong: " + level(golem, MobEffects.WITHER));
            // The three notes take one hit each.
            float before = friend.getHealth();
            for (int i = 0; i < 4; i++) {
                friend.invulnerableTime = 0;
                friend.hurt(sea.level.damageSources().mobAttack(golem), 5);
                helper.assertTrue(friend.getHealth() == before == i < 3, "hit " + i);
            }
            return true;
        });
    }

    /** Zinc keeps what brass gives it for a minute and a half. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void zincKeepsBuffs(GameTestHelper helper) {
        Sea sea = yard(helper, 29);
        BrassFlicker brass = tough(flicker(sea, Metal.BRASS, 0, 0), 400);
        ZincFlicker zinc = calm(flicker(sea, Metal.ZINC, 4, 2));
        IronGolem golem = golem(sea, -12, 0, 5000);
        int[] speed = {0}, cure = {0}, strength = {0};
        sea.run(650, tick -> {
            brass.setTarget(golem);
            speed[0] = Math.max(speed[0], left(zinc, MobEffects.MOVEMENT_SPEED));
            cure[0] = Math.max(cure[0], left(zinc, MobEffects.REGENERATION));
            strength[0] = Math.max(strength[0], left(zinc, MobEffects.DAMAGE_BOOST));
            if (speed[0] == 0 || cure[0] == 0 || strength[0] == 0) return false;
            helper.assertTrue(speed[0] > 1790 && cure[0] > 1790 && strength[0] > 1790 && speed[0] <= 1800, speed[0] + ", " + cure[0] + ", " + strength[0]);
            return true;
        });
    }

    /** What works on a zinc Flicker works on whom it sits on, and stops doing that as soon as it leaves. What they had before is still theirs. */
    @GameTest(template = "pad", timeoutTicks = 420)
    public static void zincSharesEffects(GameTestHelper helper) {
        Sea sea = yard(helper, 30);
        ZincFlicker zinc = calm(flicker(sea, Metal.ZINC, 0, 0)), second = calm(flicker(sea, Metal.ZINC, 0, 8));
        Husk husk = MetalTests.dummy(sea, 0, 1, 400);
        Spider spider = tough(sea.add(EntityType.SPIDER, 0, YARD, 9), 100);
        spider.goalSelector.removeAllGoals(goal -> true);
        zinc.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 1800, 2));
        zinc.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60, 1));
        zinc.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 1800, 1));
        husk.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 600, 0));
        husk.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 600, 3));
        second.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 1800, 0));
        husk.setHealth(100);
        sea.run(400, tick -> {
            husk.setTarget(null);
            if (tick == 5) {
                helper.assertTrue(level(husk, MobEffects.DAMAGE_BOOST) < 0, "too early");
                zinc.startRiding(husk, true);
                second.startRiding(spider, true);
            }
            if (tick == 8) {
                helper.assertTrue(level(husk, MobEffects.DAMAGE_BOOST) == 2 && level(husk, MobEffects.MOVEMENT_SPEED) == 1 && level(husk, MobEffects.DIG_SPEED) == 3, "not shared");
                // It is a poison to it, which is what heals the undead.
                helper.assertTrue(level(husk, MobEffects.POISON) == 1 && level(husk, MobEffects.REGENERATION) < 0, "wrong cure");
                helper.assertTrue(level(spider, MobEffects.DIG_SPEED) == 0, "not shared with the spider");
            }
            if (tick == 90) {
                // The speed of the Flicker is over, and that of the husk is not.
                helper.assertTrue(level(husk, MobEffects.MOVEMENT_SPEED) == 0 && Math.abs(left(husk, MobEffects.MOVEMENT_SPEED) - 510) < 6, "speed " + level(husk, MobEffects.MOVEMENT_SPEED) + " for " + left(husk, MobEffects.MOVEMENT_SPEED));
                helper.assertTrue(husk.getHealth() > 102, "not healed");
                // Something new in the middle of the ride.
                zinc.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 500));
                // And something stronger of their own, which is nobody else's business.
                spider.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 700, 2));
            }
            if (tick == 100) {
                helper.assertTrue(level(husk, MobEffects.FIRE_RESISTANCE) == 0, "nothing new");
                zinc.stopRiding();
                second.stopRiding();
                helper.assertTrue(level(husk, MobEffects.DAMAGE_BOOST) < 0 && level(husk, MobEffects.FIRE_RESISTANCE) < 0 && level(husk, MobEffects.POISON) < 0, "keeps them");
                helper.assertTrue(level(husk, MobEffects.MOVEMENT_SPEED) == 0 && level(husk, MobEffects.DIG_SPEED) == 3 && level(spider, MobEffects.DIG_SPEED) == 2, "lost its own");
                helper.assertTrue(level(zinc, MobEffects.DAMAGE_BOOST) == 2, "lost by the Flicker");
            }
            return tick > 105;
        });
    }

    private static void dashes(GameTestHelper helper, int place, boolean ofBlaze) {
        Sea sea = yard(helper, place);
        Mob brass = ofBlaze ? tough(blaze(sea, Metal.BRASS, 2, 0), 400) : tough(flicker(sea, Metal.BRASS, 2, 0), 400);
        ZincFlicker zinc = calm(flicker(sea, Metal.ZINC, 2, 1));
        IronGolem golem = golem(sea, -2, 0, 5000);
        int[] began = {-1}, dashes = {0};
        Vec3[] from = {null};
        double[] far = {0};
        sea.run(400, tick -> {
            brass.setTarget(golem);
            if (tick == 3) helper.assertTrue(!((MetalMob) brass).moves().is(Move.ZIP), "dashes by itself");
            if (tick == 4) zinc.startRiding(brass, true);
            if (tick < 5) return false;
            boolean zips = ((MetalMob) brass).moves().is(Move.ZIP);
            if (zips && began[0] < 0) {
                began[0] = tick;
                from[0] = brass.position();
                dashes[0]++;
            }
            if (began[0] >= 0 && !zips) {
                far[0] = brass.position().distanceTo(from[0]);
                DevTest.LOG.info("Dashed {} blocks in {} ticks, now {} away", far[0], tick - began[0], brass.distanceTo(golem));
                helper.assertTrue(far[0] > 3.4 && tick - began[0] < 24 && brass.distanceTo(golem) > golem.distanceToSqr(from[0]) / golem.position().distanceTo(from[0]) + 2, "did not get away");
                helper.assertTrue(zinc.getVehicle() == brass, "lost the Flicker");
                return true;
            }
            return false;
        });
    }

    /** With a zinc Flicker on top those of brass can dash as well. */
    @GameTest(template = "pad", timeoutTicks = 420)
    public static void flickerDashes(GameTestHelper helper) {
        dashes(helper, 31, false);
    }

    @GameTest(template = "pad", timeoutTicks = 420)
    public static void blazeDashes(GameTestHelper helper) {
        dashes(helper, 32, true);
    }
}
