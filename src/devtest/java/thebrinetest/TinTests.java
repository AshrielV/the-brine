package thebrinetest;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.metal.TinBlaze;
import io.github.ashrielv.thebrine.metal.TinFlicker;
import io.github.ashrielv.thebrine.metal.TinMob;
import io.github.ashrielv.thebrine.metal.TinRod;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static thebrinetest.CopperTests.edit;
import static thebrinetest.MetalTests.around;
import static thebrinetest.MetalTests.blaze;
import static thebrinetest.MetalTests.dummy;
import static thebrinetest.MetalTests.flicker;
import static thebrinetest.Sea.YARD;

/** The tin ones: rods that fly, roll back and rejoin, going to pieces, the shriek, and errands. */
@GameTestHolder("the_brine_tin")
@PrefixGameTestTemplate(false)
public final class TinTests {
    private static final int SIZE = 26;

    private TinTests() {
    }

    private static List<TinRod> loose(Sea sea) {
        return sea.level.getEntitiesOfClass(TinRod.class, around(sea).inflate(20), Entity::isAlive);
    }

    private static <T extends Mob> T give(ServerPlayer owner, T pet, Bond.Order order) {
        Content.BOND.set(pet, new Bond(owner.getUUID(), order, pet.blockPosition(), 0, Optional.empty()));
        return pet;
    }

    private static double flat(Entity a, Entity b) {
        return a.position().subtract(b.position()).horizontalDistance();
    }

    @GameTest(template = "pad", timeoutTicks = 700)
    public static void flickerThrows(GameTestHelper helper) {
        throwsRods(helper, 0, false);
    }

    @GameTest(template = "pad", timeoutTicks = 700)
    public static void blazeSlings(GameTestHelper helper) {
        throwsRods(helper, 1, true);
    }

    /** They fly in arcs, hit, turn up on the ground, roll back and are thrown again. The last one stays. */
    private static void throwsRods(GameTestHelper helper, int place, boolean isBlaze) {
        Sea sea = new Sea(helper, place);
        sea.yard(SIZE, 60, 60, 0, 0);
        Mob mob = isBlaze ? blaze(sea, Metal.TIN, 0, 0) : flicker(sea, Metal.TIN, 0, 0);
        TinMob tin = (TinMob) mob;
        Husk husk = dummy(sea, 7, 0, 500);
        husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        Map<TinRod, int[]> seen = new HashMap<>();
        Map<TinRod, Double> top = new HashMap<>(), first = new HashMap<>();
        Map<TinRod, Vec3> last = new HashMap<>();
        int[] least = {99}, alone = {0}, frantic = {0}, changes = {0}, before = {99};
        double[] rolled = {0, 0, 0}, farthest = {0};
        Map<TinRod.State, Integer> states = new java.util.TreeMap<>();
        sea.run(640, tick -> {
            mob.setTarget(husk);
            int left = tin.rods().left();
            helper.assertTrue(left >= 1, "threw its last rod");
            if (left == 1) alone[0]++;
            if (left == 1) farthest[0] = Math.max(farthest[0], flat(mob, husk));
            if (left > before[0]) changes[0]++;
            before[0] = left;
            least[0] = Math.min(least[0], left);
            List<TinRod> now = loose(sea);
            helper.assertTrue(now.size() + left <= tin.rods().count(), now.size() + " rods out and " + left + " there");
            for (TinRod rod : now) {
                seen.computeIfAbsent(rod, r -> new int[]{tick, tick});
                seen.get(rod)[1] = tick;
                first.putIfAbsent(rod, rod.getY());
                states.merge(rod.state(), 1, Integer::sum);
                top.merge(rod, rod.getY(), Math::max);
                if (rod.state() == TinRod.State.ROLLING && last.containsKey(rod)) {
                    double step = rod.position().subtract(last.get(rod)).horizontalDistance();
                    rolled[0] += step;
                    rolled[1]++;
                    rolled[2] = Math.max(rolled[2], step);
                }
                last.put(rod, rod.position());
            }
            if (tick < 600) return false;
            double out = seen.values().stream().filter(times -> times[1] < tick).mapToInt(times -> times[1] - times[0]).average().orElse(0);
            double arc = seen.keySet().stream().mapToDouble(rod -> top.get(rod) - first.get(rod)).average().orElse(0);
            DevTest.LOG.info("TIN {}: {} throws in 30 s, {} came back, {} ticks out, dealt {}, least {} left, alone for {} ticks, then up to {} blocks away, arc {} blocks, rolls {} a tick, at most {}, ticks spent {}",
                    mob.getType(), seen.size(), changes[0], out, 500 - husk.getHealth(), least[0], alone[0], farthest[0], arc, rolled[0] / rolled[1], rolled[2], states);
            helper.assertTrue(seen.size() > (isBlaze ? 30 : 20), "threw " + seen.size());
            helper.assertTrue(changes[0] > 10, "got back " + changes[0]);
            helper.assertTrue(500 - husk.getHealth() > 20, "dealt " + (500 - husk.getHealth()));
            helper.assertTrue(arc > 0.5, "arc of " + arc);
            helper.assertTrue(least[0] <= (isBlaze ? 5 : 2), "always had " + least[0]);
            return true;
        });
    }

    /** A deadly blow knocks it to pieces, and the pieces bring it back with half its health. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void flickerReforms(GameTestHelper helper) {
        reforms(helper, 2, false, 0);
    }

    @GameTest(template = "pad", timeoutTicks = 400)
    public static void blazeReforms(GameTestHelper helper) {
        reforms(helper, 3, true, 0);
    }

    /** With some of the rods killed on their way there is less of it to bring back. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void fewerRodsLessHealth(GameTestHelper helper) {
        reforms(helper, 4, false, 4);
    }

    private static void reforms(GameTestHelper helper, int place, boolean isBlaze, int kills) {
        Sea sea = new Sea(helper, place);
        sea.yard(SIZE, 60, 60, 0, 0);
        Mob mob = isBlaze ? blaze(sea, Metal.TIN, 0, 0) : flicker(sea, Metal.TIN, 0, 0);
        TinMob tin = (TinMob) mob;
        ServerPlayer player = sea.player(-1.5, YARD, 0);
        int count = tin.rods().count();
        Vec3[] from = {null};
        int[] killed = {0}, at = {0};
        double[] flown = {0};
        sea.run(380, tick -> {
            player.setHealth(20);
            if (tick < 10) return false;
            if (tick == 10) {
                from[0] = mob.position();
                mob.setHealth(2);
                player.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(40);
                sea.hit(player, mob);
                helper.assertTrue(mob.isAlive() && mob.getHealth() == 1 && tin.isApart() && tin.rods().left() == 1, "has " + mob.getHealth() + " health and " + tin.rods().left() + " rods");
                helper.assertTrue(loose(sea).size() == count - 1, loose(sea).size() + " pieces");
                sea.put(player, 0, YARD, 20);
                return false;
            }
            if (tin.isApart()) {
                flown[0] = Math.max(flown[0], mob.position().subtract(from[0]).horizontalDistance());
                at[0] = tick;
            }
            if (tick >= 20 && killed[0] < kills) {
                TinRod rod = loose(sea).get(0);
                sea.hit(player, rod);
                helper.assertTrue(!rod.isAlive(), "a rod survived");
                killed[0]++;
            }
            if (tin.isApart()) return false;
            float want = 1 + (mob.getMaxHealth() / 2 - 1) * (count - 1 - kills) / (count - 1);
            DevTest.LOG.info("TIN {}: flew {} blocks, was back after {} ticks with {} rods and {} health", mob.getType(), flown[0], at[0] - 10, tin.rods().left(), mob.getHealth());
            helper.assertTrue(tin.rods().left() == count - kills && Math.abs(mob.getHealth() - want) < 0.3, "back with " + tin.rods().left() + " rods and " + mob.getHealth() + " health instead of " + want);
            helper.assertTrue(flown[0] > 2 && flown[0] < 12, "flew " + flown[0]);
            helper.assertTrue(at[0] < 220, "took " + at[0]);
            return true;
        });
    }

    /** With one rod under it, the next blow is the last. The rods crumble then. */
    @GameTest(template = "pad", timeoutTicks = 300)
    public static void headDies(GameTestHelper helper) {
        Sea sea = new Sea(helper, 5);
        sea.yard(SIZE, 60, 60, 0, 0);
        TinFlicker flicker = flicker(sea, Metal.TIN, 0, 0);
        ServerPlayer player = sea.player(-1.5, YARD, 0);
        player.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(40);
        sea.run(280, tick -> {
            player.setHealth(20);
            if (tick == 10) sea.hit(player, flicker);
            if (tick == 11) helper.assertTrue(flicker.isAlive(), "died from the first blow");
            if (tick == 22) {
                helper.assertTrue(flicker.rods().left() == 1, "has " + flicker.rods().left() + " rods");
                sea.hit(player, flicker);
                helper.assertTrue(flicker.isDeadOrDying(), "survived with one rod");
            }
            if (tick < 24) return false;
            return flicker.isRemoved() && loose(sea).isEmpty();
        });
    }

    /** Falling out of the world, or anything else that nobody deals out, is simply the end. */
    @GameTest(template = "pad", timeoutTicks = 200)
    public static void onlyBlowsShatter(GameTestHelper helper) {
        Sea sea = new Sea(helper, 6);
        sea.yard(SIZE, 60, 60, 0, 0);
        TinFlicker drowned = flicker(sea, Metal.TIN, 0, 0), killed = flicker(sea, Metal.TIN, 5, 0), burst = flicker(sea, Metal.TIN, -5, 0);
        sea.run(100, tick -> {
            if (tick < 5) return false;
            drowned.hurt(sea.level.damageSources().magic(), 100);
            killed.kill();
            burst.hurt(sea.level.damageSources().explosion(null, null), 100);
            helper.assertTrue(drowned.isDeadOrDying() && killed.isDeadOrDying(), "came back");
            helper.assertTrue(burst.isAlive() && burst.isApart(), "an explosion killed it");
            return true;
        });
    }

    /** Down to its last rod it only runs. A pet does not run from its owner. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void lastRodFlees(GameTestHelper helper) {
        Sea sea = new Sea(helper, 7);
        sea.yard(SIZE, 60, 60, 0, 0);
        TinFlicker wild = edit(flicker(sea, Metal.TIN, 0, -10), tag -> tag.putInt("Rods", 16)), pet = edit(flicker(sea, Metal.TIN, 0, 12), tag -> tag.putInt("Rods", 16));
        TinBlaze blaze = edit(blaze(sea, Metal.TIN, 3, 12), tag -> tag.putInt("Rods", 256));
        ServerPlayer owner = sea.player(2, YARD, 14);
        give(owner, pet, Bond.Order.FOLLOW);
        give(owner, blaze, Bond.Order.FOLLOW);
        Husk one = dummy(sea, 4, -10, 100), two = dummy(sea, 4, 10, 100);
        double[] far = {0, 0, 0, 0};
        sea.run(420, tick -> {
            owner.setHealth(20);
            wild.setTarget(one);
            pet.setTarget(two);
            blaze.setTarget(two);
            helper.assertTrue(loose(sea).isEmpty(), "threw its last rod");
            far[0] = Math.max(far[0], flat(wild, one));
            if (tick > 60) {
                far[1] = Math.max(far[1], flat(pet, owner));
                far[2] = Math.max(far[2], flat(blaze, owner));
                far[3] += flat(pet, two) / 340;
            }
            if (tick < 400) return false;
            DevTest.LOG.info("TIN: one alone ran {} blocks away, pets stayed within {} and {} of their owner, {} from the enemy", far[0], far[1], far[2], far[3]);
            helper.assertTrue(far[0] > 9, "only ran " + far[0]);
            helper.assertTrue(far[1] < 8 && far[2] < 8, "left its owner by " + far[1] + " and " + far[2]);
            return true;
        });
    }

    /** What heals it gives it new rods, and a blaze that is left alone grows them by itself. */
    @GameTest(template = "pad", timeoutTicks = 750)
    public static void healingGrowsRods(GameTestHelper helper) {
        Sea sea = new Sea(helper, 8);
        sea.yard(SIZE, 0, 0, 2, 2);
        TinFlicker hurt = edit(flicker(sea, Metal.TIN, 10, 0), tag -> tag.putInt("Rods", 16)), bather = edit(sea.add((net.minecraft.world.entity.EntityType<TinFlicker>) Content.flicker(Metal.TIN), 0, YARD - 0.5, 0), tag -> tag.putInt("Rods", 16));
        TinBlaze alone = edit(blaze(sea, Metal.TIN, -10, 0), tag -> tag.putInt("Rods", 256));
        hurt.setHealth(4);
        bather.setHealth(4);
        sea.run(720, tick -> {
            if (tick == 5) {
                hurt.heal(6);
                helper.assertTrue(hurt.rods().left() == 4, "has " + hurt.rods().left() + " rods after 6 health");
                hurt.heal(100);
                helper.assertTrue(hurt.rods().left() == 8, "has " + hurt.rods().left() + " rods after all of it");
            }
            if (tick < 640) return false;
            DevTest.LOG.info("TIN: {} rods from {} health in lava, {} by itself", bather.rods().left() - 1, bather.getHealth() - 4, alone.rods().left() - 1);
            helper.assertTrue(bather.rods().left() > 3, "grew " + (bather.rods().left() - 1) + " in lava");
            helper.assertTrue(alone.rods().left() == 2, "grew " + (alone.rods().left() - 1) + " by itself");
            return true;
        });
    }

    /** Players get weak from the shriek, and the rods run twice as fast. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void blazeShrieks(GameTestHelper helper) {
        Sea sea = new Sea(helper, 9);
        sea.yard(SIZE, 60, 60, 0, 0);
        TinBlaze blaze = blaze(sea, Metal.TIN, 0, 0);
        ServerPlayer player = sea.player(6, YARD, 0);
        Map<TinRod, Vec3> last = new HashMap<>();
        double[][] pace = new double[2][2];
        int[] weakAt = {-1}, shriekAt = {-1};
        sea.run(640, tick -> {
            player.setHealth(20);
            blaze.setTarget(player);
            if (blaze.moves().is(Move.SHRIEK) && shriekAt[0] < 0) shriekAt[0] = tick;
            if (player.hasEffect(MobEffects.WEAKNESS) && weakAt[0] < 0) weakAt[0] = tick;
            for (TinRod rod : loose(sea)) {
                Vec3 before = last.put(rod, rod.position());
                if (before == null || rod.state() != TinRod.State.ROLLING) continue;
                pace[rod.isHasty() ? 1 : 0][0] += rod.position().subtract(before).horizontalDistance();
                pace[rod.isHasty() ? 1 : 0][1]++;
            }
            if (weakAt[0] < 0 || tick < weakAt[0] + 140) return false;
            double slow = pace[0][0] / pace[0][1], fast = pace[1][0] / pace[1][1];
            DevTest.LOG.info("TIN: shrieks at {}, weak at {} for {}, rods roll {} and then {} a tick", shriekAt[0], weakAt[0], player.getEffect(MobEffects.WEAKNESS), slow, fast);
            helper.assertTrue(weakAt[0] - shriekAt[0] < 16, "weak only after " + (weakAt[0] - shriekAt[0]));
            helper.assertTrue(fast / slow > 1.6 && fast / slow < 2.3, "not twice as fast: " + slow + " and " + fast);
            return true;
        });
    }

    /** A pet has its rods bring things, except for what its owner threw away. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void blazeFetches(GameTestHelper helper) {
        Sea sea = new Sea(helper, 10);
        sea.yard(SIZE, 60, 60, 0, 0);
        TinBlaze blaze = blaze(sea, Metal.TIN, 0, 0);
        ServerPlayer owner = sea.player(3, YARD, 0);
        give(owner, blaze, Bond.Order.FOLLOW);
        // One of them lies behind a wall.
        BlockPos wall = BlockPos.containing(sea.origin).offset(-6, YARD, 0);
        for (BlockPos pos : BlockPos.betweenClosed(wall.offset(0, 0, -9), wall.offset(0, 2, 9))) sea.level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        double[][] spots = {{-9, 0}, {4, 9}, {-2, -8}, {8, 5}};
        var things = List.of(Items.DIAMOND, Items.EMERALD, Items.BLAZE_ROD, Items.COAL);
        for (int i = 0; i < 4; i++) sea.level.addFreshEntity(new ItemEntity(sea.level, sea.origin.x + spots[i][0], sea.origin.y + YARD, sea.origin.z + spots[i][1], new ItemStack(things.get(i), 3), 0, 0, 0));
        ItemEntity rubbish = new ItemEntity(sea.level, sea.origin.x + 5, sea.origin.y + YARD, sea.origin.z - 5, new ItemStack(Items.ROTTEN_FLESH), 0, 0, 0);
        rubbish.setThrower(owner.getUUID());
        sea.level.addFreshEntity(rubbish);
        int[] carried = {0}, got = new int[4];
        sea.run(850, tick -> {
            owner.setHealth(20);
            carried[0] = Math.max(carried[0], (int) loose(sea).stream().filter(rod -> !rod.load().isEmpty()).count());
            boolean all = true;
            for (int i = 0; i < 4; i++) {
                if (got[i] == 0 && owner.getInventory().countItem(things.get(i)) == 3) got[i] = tick;
                all &= got[i] > 0;
            }
            if (!all || blaze.rods().left() < 12) return false;
            DevTest.LOG.info("TIN: fetched things after {} ticks, {} at a time at most", java.util.Arrays.toString(got), carried[0]);
            helper.assertTrue(rubbish.isAlive() && owner.getInventory().countItem(Items.ROTTEN_FLESH) == 0, "brought back rubbish");
            return true;
        });
    }

    /** One that cannot get back is gone after a minute, and what it carried is not. The others come back over a wall. */
    @GameTest(template = "pad", timeoutTicks = 1500)
    public static void lostRodsVanish(GameTestHelper helper) {
        Sea sea = new Sea(helper, 11);
        sea.yard(SIZE, 60, 60, 0, 0);
        TinFlicker flicker = flicker(sea, Metal.TIN, 0, 0);
        flicker.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        BlockPos center = BlockPos.containing(sea.origin).above(YARD);
        // A wall all around, four blocks high, and a closed box.
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-4, 0, -4), center.offset(4, 3, 4))) {
            if (Math.abs(pos.getX() - center.getX()) == 4 || Math.abs(pos.getZ() - center.getZ()) == 4) sea.level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        }
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(8, 0, -1), center.offset(10, 2, 1))) if (!pos.equals(center.offset(9, 1, 0))) sea.level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        ServerPlayer player = sea.player(-1.5, YARD, 0);
        player.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(40);
        int[] back = {0}, gone = {0};
        TinRod[] boxed = {null};
        sea.run(1450, tick -> {
            player.setHealth(20);
            if (tick == 10) sea.hit(player, flicker);
            if (tick == 11) {
                List<TinRod> rods = loose(sea);
                boxed[0] = rods.get(0);
                boxed[0].moveTo(Vec3.atBottomCenterOf(center.offset(9, 1, 0)));
                edit(boxed[0], tag -> tag.put("Load", new ItemStack(Items.DIAMOND).save(new net.minecraft.nbt.CompoundTag())));
                for (int i = 1; i < rods.size(); i++) rods.get(i).moveTo(sea.origin.add(-9 + i, YARD, 9));
                sea.put(player, 0, YARD, -20);
            }
            if (tick < 20) return false;
            if (back[0] == 0 && flicker.rods().left() == 7) back[0] = tick;
            if (gone[0] == 0 && !boxed[0].isAlive()) gone[0] = tick;
            if (gone[0] == 0) return false;
            if (flicker.isApart()) return false;
            boolean kept = !sea.level.getEntitiesOfClass(ItemEntity.class, around(sea).inflate(20), item -> item.getItem().is(Items.DIAMOND)).isEmpty();
            DevTest.LOG.info("TIN: six over the wall after {} ticks, the lost one gone after {}, {} rods and {} health", back[0] - 10, gone[0] - 10, flicker.rods().left(), flicker.getHealth());
            helper.assertTrue(back[0] > 0 && back[0] < 260, "over the wall after " + back[0]);
            helper.assertTrue(Math.abs(gone[0] - 10 - 1200) < 10, "gone after " + (gone[0] - 10));
            helper.assertTrue(kept, "took the diamond with it");
            helper.assertTrue(flicker.rods().left() == 7, "has " + flicker.rods().left() + " rods");
            return true;
        });
    }

    /** Lighter than an ordinary one. */
    @GameTest(template = "pad", timeoutTicks = 200)
    public static void fliesFarther(GameTestHelper helper) {
        Sea sea = new Sea(helper, 12);
        sea.yard(SIZE, 60, 60, 0, 0);
        LivingEntity plain = sea.add(Content.FLICKER.get(), 0, YARD, 0), tin = flicker(sea, Metal.TIN, 0, 6);
        Vec3[] from = {null, null};
        double[] flown = {0, 0};
        sea.run(100, tick -> {
            if (tick == 10) {
                from[0] = plain.position();
                from[1] = tin.position();
                ServerPlayer player = sea.player(-2, YARD, 3);
                for (LivingEntity one : List.of(plain, tin)) {
                    sea.put(player, -2, YARD, sea.offset(one).z);
                    sea.hit(player, one);
                }
                sea.put(player, 20, YARD, 20);
            }
            if (tick < 11) return false;
            flown[0] = Math.max(flown[0], plain.position().subtract(from[0]).horizontalDistance());
            flown[1] = Math.max(flown[1], tin.position().subtract(from[1]).horizontalDistance());
            if (tick < 22) return false;
            DevTest.LOG.info("TIN: flies {} blocks from a blow, an ordinary one {}", flown[1], flown[0]);
            helper.assertTrue(flown[1] > flown[0] * 1.3, "flew " + flown[1] + " and " + flown[0]);
            return true;
        });
    }

    /** Rods on their way find back after the world was closed. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void survivesSaving(GameTestHelper helper) {
        Sea sea = new Sea(helper, 13);
        sea.yard(SIZE, 60, 60, 0, 0);
        TinFlicker flicker = flicker(sea, Metal.TIN, 0, 0);
        ServerPlayer player = sea.player(-1.5, YARD, 0);
        player.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(40);
        sea.run(380, tick -> {
            player.setHealth(20);
            if (tick == 10) sea.hit(player, flicker);
            if (tick == 14) {
                edit(flicker, tag -> {
                });
                loose(sea).forEach(rod -> edit(rod, tag -> {
                }));
                sea.put(player, 0, YARD, 20);
            }
            return tick > 14 && flicker.rods().left() == 8;
        });
    }
}
