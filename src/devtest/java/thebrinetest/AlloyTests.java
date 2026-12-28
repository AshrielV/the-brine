package thebrinetest;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.metal.ConstantanBlaze;
import io.github.ashrielv.thebrine.metal.ConstantanFlicker;
import io.github.ashrielv.thebrine.metal.CopperBlaze;
import io.github.ashrielv.thebrine.metal.CopperFlicker;
import io.github.ashrielv.thebrine.metal.CopperMob;
import io.github.ashrielv.thebrine.metal.ElectrumBlaze;
import io.github.ashrielv.thebrine.metal.ElectrumFlicker;
import io.github.ashrielv.thebrine.metal.ElectrumMob;
import io.github.ashrielv.thebrine.metal.ElectrumRod;
import io.github.ashrielv.thebrine.metal.ForceField;
import io.github.ashrielv.thebrine.metal.GoldBlaze;
import io.github.ashrielv.thebrine.metal.GoldFlicker;
import io.github.ashrielv.thebrine.metal.LentRod;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.metal.NickelBlaze;
import io.github.ashrielv.thebrine.metal.NickelFlicker;
import io.github.ashrielv.thebrine.metal.NickelRod;
import io.github.ashrielv.thebrine.metal.SilverBlaze;
import io.github.ashrielv.thebrine.metal.SilverFlicker;
import io.github.ashrielv.thebrine.metal.SilverSpike;
import io.github.ashrielv.thebrine.metal.Surge;
import io.github.ashrielv.thebrine.metal.Tandem;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static thebrinetest.MetalTests.blaze;
import static thebrinetest.MetalTests.flicker;
import static thebrinetest.Sea.YARD;

/** What alloys and the metals they are made of do for each other. */
@GameTestHolder("the_brine_alloys")
@PrefixGameTestTemplate(false)
public final class AlloyTests {
    private static final int SIZE = 20;

    private AlloyTests() {
    }

    static <T extends Mob> T own(ServerPlayer owner, T mob) {
        mob.setData(Content.BOND, new Bond(owner.getUUID(), Bond.Order.WANDER, mob.blockPosition(), 0, Optional.empty()));
        return mob;
    }

    static <T extends LivingEntity> T tough(T mob, double health) {
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        mob.setHealth((float) health);
        return mob;
    }

    static Sea yard(GameTestHelper helper, int place) {
        Sea sea = new Sea(helper, place);
        sea.yard(SIZE, 60, 60, 0, 0);
        return sea;
    }

    static <T extends Entity> List<T> all(Sea sea, Class<T> type) {
        return new ArrayList<>(sea.level.getEntitiesOfClass(type, new AABB(BlockPos.containing(sea.origin.add(0, YARD, 0))).inflate(45), Entity::isAlive));
    }

    private static List<ForceField> fields(Sea sea) {
        List<ForceField> fields = all(sea, ForceField.class);
        fields.removeIf(field -> !field.stands());
        return fields;
    }

    /** Keeps running this way, as somebody would who holds down a key. */
    private static void run(Mob mob, double x, double z) {
        mob.setDeltaMovement(x, mob.getDeltaMovement().y, z);
    }

    /** Runs as fast as somebody who sprints, and looks for a way around whatever stops them. */
    private static final class Runner {
        private final Sea sea;
        private final Husk husk;
        private Vec3 way = new Vec3(1, 0, 0), last;
        private int stuck, ran, held;
        private double far;

        Runner(Sea sea, Husk husk) {
            this.sea = sea;
            this.husk = husk;
            this.last = husk.position();
        }

        void tick() {
            this.husk.setTarget(null);
            double step = this.husk.position().subtract(this.last).horizontalDistance();
            this.last = this.husk.position();
            if (this.husk.isPassenger()) {
                this.held++;
                return;
            }
            this.ran++;
            this.far += step;
            this.stuck = step < 0.1 ? this.stuck + 1 : 0;
            Vec3 off = this.last.subtract(this.sea.origin);
            if (off.multiply(1, 0, 1).dot(this.way) > 14) this.way = this.way.reverse();
            else if (this.stuck > 3) {
                this.way = this.husk.getRandom().nextBoolean() ? new Vec3(this.way.z, 0, -this.way.x) : new Vec3(-this.way.z, 0, this.way.x);
                this.stuck = 0;
            }
            run(this.husk, this.way.x * 0.28, this.way.z * 0.28);
        }
    }

    /** Somebody who can be told to run, against a tame constantan blaze and those that help it. */
    private static Husk runner(Sea sea) {
        Husk husk = sea.add(EntityType.HUSK, -14, YARD, 0);
        husk.goalSelector.removeAllGoals(goal -> true);
        husk.targetSelector.removeAllGoals(goal -> true);
        return tough(husk, 1000);
    }

    // Nickel and constantan

    /** Up and down the yard, for so long. Returns for how much of the time it was running it did not get anywhere. */
    private static void chase(GameTestHelper helper, int place, int helpers) {
        chase(helper, place, helpers, true);
    }

    private static void chase(GameTestHelper helper, int place, int helpers, boolean runs) {
        Sea sea = yard(helper, place);
        ServerPlayer owner = sea.player(0, YARD, -17);
        Husk husk = runner(sea);
        ConstantanBlaze blaze = own(owner, blaze(sea, Metal.CONSTANTAN, -8, 6));
        List<NickelFlicker> nickels = new ArrayList<>();
        for (int i = 0; i < helpers; i++) nickels.add(own(owner, flicker(sea, Metal.NICKEL, -6 + i * 4, 10)));
        Runner runner = new Runner(sea, husk);
        int[] held = {0}, moved = {0};
        Set<ForceField> charged = new HashSet<>(), travelling = new HashSet<>();
        sea.run(900, tick -> {
            blaze.setTarget(husk);
            for (NickelFlicker nickel : nickels) nickel.setTarget(husk);
            if (runs) runner.tick();
            else if (husk.isPassenger()) runner.held++;
            for (ForceField field : fields(sea)) {
                if (field.isTravelling() && travelling.add(field)) moved[0]++;
                if (!field.isTravelling()) travelling.remove(field);
                if (!field.isCharged()) continue;
                charged.add(field);
                helper.assertTrue(field.health() <= ConstantanBlaze.WALL + ForceField.CHARGE, "a wall with " + field.health());
            }
            held[0] += (int) all(sea, NickelRod.class).stream().filter(rod -> rod.state() == NickelRod.State.GRIPPING).count();
            if (tick < 880) return false;
            DevTest.LOG.info("With {} of nickel: ran {} blocks in {} ticks, was in their grip for {} ticks. Walls moved {} times, {} of them charged, held for {} ticks, lost {} health",
                    helpers, runner.far, runner.ran, runner.held, moved[0], charged.size(), held[0], 1000 - husk.getHealth());
            if (!runs) {
                helper.assertTrue(runner.held > 150, "only caught for " + runner.held);
                return true;
            }
            if (helpers == 0) {
                helper.assertTrue(moved[0] == 0 && charged.isEmpty(), "somebody helped");
                return true;
            }
            helper.assertTrue(moved[0] > 5 && charged.size() >= Math.min(helpers, 3), "moved " + moved[0] + ", charged " + charged.size());
            helper.assertTrue(helpers < 4 || runner.held > 150, "only caught for " + runner.held);
            return true;
        });
    }

    /** Nobody can be caught more often than somebody who does not even try to get away. */
    @GameTest(template = "pad", timeoutTicks = 950)
    public static void catchesWhoStandsStill(GameTestHelper helper) {
        chase(helper, 18, 0, false);
    }

    @GameTest(template = "pad", timeoutTicks = 950)
    public static void runsFromOne(GameTestHelper helper) {
        chase(helper, 0, 0);
    }

    @GameTest(template = "pad", timeoutTicks = 950)
    public static void oneHelps(GameTestHelper helper) {
        chase(helper, 1, 1);
    }

    @GameTest(template = "pad", timeoutTicks = 950)
    public static void nobodyRunsFromFour(GameTestHelper helper) {
        chase(helper, 2, 4);
    }

    /** Walls that keep it safe stay where it has put them. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void leavesDefencesAlone(GameTestHelper helper) {
        Sea sea = yard(helper, 3);
        ServerPlayer owner = sea.player(0, YARD, -17);
        Husk husk = runner(sea);
        ConstantanBlaze blaze = own(owner, blaze(sea, Metal.CONSTANTAN, 0, 0));
        blaze.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        blaze.setHealth(20);
        NickelFlicker nickel = own(owner, flicker(sea, Metal.NICKEL, 4, 9));
        NickelBlaze other = own(owner, blaze(sea, Metal.NICKEL, -4, 9));
        int[] most = {0};
        sea.run(380, tick -> {
            blaze.setTarget(husk);
            nickel.setTarget(husk);
            other.setTarget(husk);
            husk.setTarget(null);
            List<ForceField> walls = fields(sea);
            most[0] = Math.max(most[0], walls.size());
            for (ForceField wall : walls) helper.assertTrue(!wall.isTravelling() && !wall.isCharged(), "moved its " + wall.side());
            helper.assertTrue(all(sea, NickelRod.class).stream().noneMatch(rod -> rod.state() == NickelRod.State.GRIPPING), "grips one");
            if (tick < 360) return false;
            helper.assertTrue(blaze.isHiding() && most[0] >= 5, "only " + most[0] + " walls");
            return true;
        });
    }

    /** A short zap for the shield of a Flicker, from both of them, and only one for each. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void zapsShields(GameTestHelper helper) {
        Sea sea = yard(helper, 4);
        ConstantanFlicker first = flicker(sea, Metal.CONSTANTAN, -5, 0), second = flicker(sea, Metal.CONSTANTAN, 5, 0);
        NickelFlicker nickel = flicker(sea, Metal.NICKEL, -5, 6);
        NickelBlaze blaze = blaze(sea, Metal.NICKEL, 5, 6);
        int[] zaps = {0};
        Set<NickelRod> rods = new HashSet<>();
        sea.run(480, tick -> {
            for (NickelRod rod : all(sea, NickelRod.class)) if (rods.add(rod)) zaps[0]++;
            if (tick < 460) return false;
            for (ConstantanFlicker flicker : List.of(first, second)) {
                ForceField shield = flicker.shield();
                helper.assertTrue(shield != null && shield.isCharged() && shield.health() == ConstantanFlicker.SHIELD + ForceField.CHARGE && shield.damage() == 0, "shield with " + (shield == null ? 0 : shield.health()));
            }
            helper.assertTrue(zaps[0] == 2 && all(sea, NickelRod.class).isEmpty() && !nickel.arms().isOut(0) && !blaze.arms().isOut(0), zaps[0] + " zaps");
            return true;
        });
    }

    /** With walls to move and somebody to fight at the same time, one of its three arms goes on fighting. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void blazeDoesBoth(GameTestHelper helper) {
        Sea sea = yard(helper, 5);
        ServerPlayer owner = sea.player(0, YARD, -17);
        Husk husk = runner(sea);
        ConstantanBlaze blaze = own(owner, blaze(sea, Metal.CONSTANTAN, -8, 6));
        NickelBlaze nickel = own(owner, blaze(sea, Metal.NICKEL, 0, 10));
        Runner runner = new Runner(sea, husk);
        int[] both = {0}, most = {0};
        Set<Integer> held = new HashSet<>();
        float[] pierced = {0};
        sea.run(880, tick -> {
            blaze.setTarget(husk);
            nickel.setTarget(husk);
            husk.setTarget(null);
            runner.tick();
            int grips = 0;
            boolean fights = false;
            for (NickelRod rod : all(sea, NickelRod.class)) {
                if (rod.state() == NickelRod.State.GRIPPING) {
                    grips++;
                    held.add(rod.arm());
                } else if (rod.state() == NickelRod.State.STRIKING) fights = true;
            }
            most[0] = Math.max(most[0], grips);
            if (grips > 0 && fights) both[0]++;
            if (husk.getLastDamageSource() != null && husk.getLastDamageSource().getDirectEntity() instanceof NickelRod) pierced[0]++;
            if (tick < 860) return false;
            DevTest.LOG.info("The blaze held up to {} walls with {}, struck in {} ticks of that, hit {}", most[0], held, both[0], pierced[0]);
            helper.assertTrue(most[0] >= 1 && most[0] <= 2 && !held.contains(2) && both[0] > 0 && pierced[0] > 0, "held " + most[0] + ", struck " + both[0]);
            return true;
        });
    }

    /** Whoever hits it has its full attention. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void defendsItself(GameTestHelper helper) {
        Sea sea = yard(helper, 6);
        ServerPlayer owner = sea.player(0, YARD, -17);
        Husk husk = runner(sea), other = tough(sea.still(EntityType.HUSK, 8, YARD, 14), 400);
        ConstantanBlaze blaze = own(owner, blaze(sea, Metal.CONSTANTAN, -8, 6));
        NickelFlicker nickel = own(owner, flicker(sea, Metal.NICKEL, 0, 10));
        tough(nickel, 100);
        Runner runner = new Runner(sea, husk);
        int[] hit = {-1}, struck = {0};
        sea.run(880, tick -> {
            blaze.setTarget(husk);
            husk.setTarget(null);
            if (hit[0] < 0) nickel.setTarget(husk);
            runner.tick();
            List<NickelRod> rods = all(sea, NickelRod.class);
            boolean grips = rods.stream().anyMatch(rod -> rod.state() == NickelRod.State.GRIPPING);
            if (hit[0] < 0) {
                helper.assertTrue(tick < 500, "never helped");
                if (!grips || tick < 40) return false;
                helper.assertTrue(nickel.hurt(sea.level.damageSources().mobAttack(other), 1), "does not hurt");
                hit[0] = tick;
                return false;
            }
            int since = tick - hit[0];
            if (since < 190) helper.assertTrue(!grips, "still helps after " + since);
            if (rods.stream().anyMatch(rod -> rod.state() == NickelRod.State.STRIKING)) struck[0]++;
            if (since < 190) return false;
            DevTest.LOG.info("Went for {} and struck for {} ticks", nickel.getTarget(), struck[0]);
            helper.assertTrue(nickel.getTarget() == other && struck[0] > 0, "goes for " + nickel.getTarget() + ", struck " + struck[0]);
            return true;
        });
    }

    // Copper and constantan

    private static List<LentRod> guarding(Sea sea) {
        List<LentRod> rods = all(sea, LentRod.class);
        rods.removeIf(rod -> rod.state() != LentRod.State.GUARDING);
        return rods;
    }

    /** Those on the lower corners lie on the ground if there is any. */
    private static boolean isOutwards(Vec3 off, Vec3 out) {
        double way = off.normalize().dot(out);
        return out.y > 0 ? way > 0.999 : way > 0.9 && off.x * out.x > 0 && off.z * out.z > 0;
    }

    /** Four rods from a Flicker and eight from a blaze, one on each corner, pointing outwards. Each takes one hit, whatever that is, and flies home. */
    private static void lends(GameTestHelper helper, int place, CopperKind kind) {
        Sea sea = yard(helper, place);
        ServerPlayer player = sea.player(3, YARD, 0);
        ConstantanFlicker constantan = flicker(sea, Metal.CONSTANTAN, 0, 0);
        constantan.goalSelector.removeAllGoals(goal -> true);
        constantan.targetSelector.removeAllGoals(goal -> true);
        Mob copper = kind == CopperKind.FLICKER ? flicker(sea, Metal.COPPER, 0, 7) : blaze(sea, Metal.COPPER, 0, 7);
        copper.goalSelector.removeAllGoals(goal -> true);
        copper.targetSelector.removeAllGoals(goal -> true);
        int count = kind == CopperKind.FLICKER ? 4 : 8;
        int[] since = {-1}, hits = {0};
        LentRod[] flying = {null};
        double[] farthest = {0};
        sea.run(680, tick -> {
            ForceField shield = constantan.shield();
            List<LentRod> rods = guarding(sea);
            helper.assertTrue(all(sea, LentRod.class).size() <= count, "too many of them");
            if (since[0] < 0) {
                if (rods.size() < count) return false;
                Set<Integer> corners = new HashSet<>();
                for (LentRod rod : rods) {
                    Vec3 off = rod.getBoundingBox().getCenter().subtract(shield.position());
                    helper.assertTrue(corners.add(rod.corner()) && isOutwards(off, shield.outwards(rod.corner())), "a rod at " + off);
                    helper.assertTrue(Math.abs(off.length() - (Math.sqrt(3) * ConstantanFlicker.SIZE / 2 + LentRod.GAP)) < 0.2 && rod.getBoundingBox().getCenter().y > constantan.getY(), "a rod at " + off);
                    if (kind == CopperKind.FLICKER) helper.assertTrue(off.y > 0, "below while there is room above");
                }
                DevTest.LOG.info("{}: {} rods on their corners after {} ticks", kind, rods.size(), tick);
                since[0] = tick;
                return false;
            }
            int ticks = tick - since[0];
            // A hit that would have broken it.
            if (ticks % 5 == 4 && hits[0] < count) {
                float before = shield.health();
                helper.assertTrue(rods.size() == count - hits[0], rods.size() + " rods left after " + hits[0] + " hits");
                shield.hurt(sea.level.damageSources().playerAttack(player), 50);
                hits[0]++;
                helper.assertTrue(shield.stands() && shield.health() == before, "that went through");
                List<LentRod> left = guarding(sea);
                helper.assertTrue(left.size() == count - hits[0], left.size() + " rods left");
                rods.removeAll(left);
                flying[0] = rods.getFirst();
                helper.assertTrue(flying[0].state() == LentRod.State.RETURNING, "one that is " + flying[0].state());
            }
            if (hits[0] < count) return false;
            if (ticks == count * 5 + 45) {
                helper.assertTrue(!((CopperMob) copper).loans().any() && all(sea, LentRod.class).isEmpty(), "not all of them are back");
                shield.hurt(sea.level.damageSources().playerAttack(player), 50);
                helper.assertTrue(!shield.stands(), "still takes everything");
            }
            return ticks > count * 5 + 45;
        });
    }

    private enum CopperKind {
        FLICKER, BLAZE
    }

    @GameTest(template = "pad", timeoutTicks = 700)
    public static void flickerLendsFour(GameTestHelper helper) {
        lends(helper, 7, CopperKind.FLICKER);
    }

    @GameTest(template = "pad", timeoutTicks = 700)
    public static void blazeLendsEight(GameTestHelper helper) {
        lends(helper, 8, CopperKind.BLAZE);
    }

    /** Without its rods it cannot drink. More than 15 blocks away from them it gets them back, and then it can. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void cannotDrinkWithoutRods(GameTestHelper helper) {
        Sea sea = yard(helper, 9);
        // So that something happens around here at all.
        sea.player(0, YARD, -17);
        ConstantanFlicker constantan = flicker(sea, Metal.CONSTANTAN, -12, 0);
        constantan.goalSelector.removeAllGoals(goal -> true);
        constantan.targetSelector.removeAllGoals(goal -> true);
        CopperBlaze copper = blaze(sea, Metal.COPPER, -12, 5);
        copper.targetSelector.removeAllGoals(goal -> true);
        // It must not wander off, as it gets its rods back then.
        copper.goalSelector.removeAllGoals(goal -> goal instanceof net.minecraft.world.entity.ai.goal.RandomStrollGoal);
        for (int x : new int[]{-12, 8}) for (int i = 0; i < 2; i++) sea.level.setBlockAndUpdate(BlockPos.containing(sea.origin.add(x + 2 + i * 2, YARD - 1, 8)), Blocks.LAVA.defaultBlockState());
        int[] moved = {-1};
        boolean[] back = {false};
        sea.run(880, tick -> {
            if (moved[0] < 0) {
                helper.assertTrue(tick < 200 || copper.loans().any(), "has not lent any");
                if (tick < 200) {
                    // It may have had time for a sip before that.
                    if (!copper.loans().any()) return false;
                }
                if (copper.loans().any()) helper.assertTrue(!copper.moves().is(Move.DRINK), "drinks without its rods");
                if (tick < 330) return false;
                helper.assertTrue(guarding(sea).size() == 8, guarding(sea).size() + " lent");
                copper.teleportTo(sea.origin.x + 8, sea.origin.y + YARD, sea.origin.z + 5);
                moved[0] = tick;
                return false;
            }
            if (tick == moved[0] + 2) helper.assertTrue(guarding(sea).isEmpty(), "they stay there");
            if (!copper.loans().any()) back[0] = true;
            helper.assertTrue(back[0] || tick < moved[0] + 90, "they do not come back");
            if (!copper.moves().is(Move.DRINK)) return false;
            helper.assertTrue(back[0], "drinks without its rods");
            DevTest.LOG.info("Drinks {} ticks after it was moved", tick - moved[0]);
            return true;
        });
    }

    /** Single walls have four corners, and the rods stay on them while somebody of nickel moves those. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void allOfThemTogether(GameTestHelper helper) {
        Sea sea = yard(helper, 10);
        ServerPlayer owner = sea.player(0, YARD, -17);
        Husk husk = runner(sea);
        ConstantanBlaze blaze = own(owner, blaze(sea, Metal.CONSTANTAN, -8, 6));
        for (int i = 0; i < 2; i++) own(owner, (NickelFlicker) flicker(sea, Metal.NICKEL, -6 + i * 8, 11)).setTarget(husk);
        CopperBlaze copper = own(owner, blaze(sea, Metal.COPPER, -10, 3));
        CopperFlicker small = own(owner, flicker(sea, Metal.COPPER, -6, 3));
        Runner runner = new Runner(sea, husk);
        int[] on = {0}, travelled = {0};
        sea.run(880, tick -> {
            for (Mob mob : all(sea, Mob.class)) if (mob != husk) mob.setTarget(husk);
            husk.setTarget(null);
            runner.tick();
            for (LentRod rod : guarding(sea)) {
                ForceField wall = rod.field();
                if (wall == null) continue;
                on[0]++;
                if (wall.isTravelling()) travelled[0]++;
                Vec3 out = wall.outwards(rod.corner()), off = rod.getBoundingBox().getCenter().subtract(wall.position());
                helper.assertTrue(rod.corner() < 4 && Math.abs(out.get(wall.side().getAxis())) < 0.001 && off.dot(out) > 0.6, "points " + out + " from a wall to the " + wall.side());
            }
            helper.assertTrue(all(sea, LentRod.class).stream().filter(rod -> rod.master() == small.loans()).count() <= 4 && all(sea, LentRod.class).stream().filter(rod -> rod.master() == copper.loans()).count() <= 8, "too many");
            if (tick < 860) return false;
            DevTest.LOG.info("Rods sat on walls for {} ticks, {} of them on the way", on[0], travelled[0]);
            helper.assertTrue(on[0] > 200 && travelled[0] > 0, "sat there for " + on[0] + ", " + travelled[0]);
            return true;
        });
    }

    // Gold and electrum

    private static void give(Mob mob, int ticks) {
        try {
            Method give = Surge.class.getDeclaredMethod("give", Entity.class, int.class);
            give.setAccessible(true);
            give.invoke(null, mob, ticks);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private record Hit(String type, float amount, Entity from, boolean charged) {
    }

    /** Writes down whatever hurts this one, before armor and the like. */
    private static List<Hit> watch(LivingEntity victim) {
        List<Hit> hits = new ArrayList<>();
        NeoForge.EVENT_BUS.addListener((LivingIncomingDamageEvent event) -> {
            if (event.getEntity() == victim) hits.add(new Hit(event.getSource().getMsgId(), event.getAmount(), event.getSource().getDirectEntity(), event.getSource().getEntity() instanceof ElectrumMob electrum && electrum.surge().isOn()));
        });
        return hits;
    }

    /** What golden ones do for them when they fight together, and how long that lasts. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void goldChargesFlicker(GameTestHelper helper) {
        Sea sea = yard(helper, 11);
        ServerPlayer owner = sea.player(0, YARD, -17);
        Husk husk = tough(sea.still(EntityType.HUSK, 0, YARD, 0), 1000);
        ElectrumFlicker electrum = own(owner, flicker(sea, Metal.ELECTRUM, 7, 0));
        GoldFlicker gold = own(owner, flicker(sea, Metal.GOLD, 9, 4));
        List<Hit> hits = watch(husk);
        int[] since = {-1}, longest = {0}, plain = {0}, strong = {0};
        sea.run(880, tick -> {
            electrum.setTarget(husk);
            gold.setTarget(husk);
            husk.invulnerableTime = 0;
            for (Hit hit : hits) if (hit.from == electrum) {
                helper.assertTrue(hit.amount == (hit.charged ? 8 : 4), "hits with " + hit.amount + ", surge " + hit.charged);
                (hit.amount == 8 ? strong : plain)[0]++;
            }
            hits.clear();
            if (electrum.surge().isOn()) {
                if (since[0] < 0) since[0] = tick;
                longest[0] = Math.max(longest[0], tick - since[0]);
            } else since[0] = -1;
            if (tick < 860) return false;
            DevTest.LOG.info("Charged for up to {} ticks, {} plain strokes and {} strong ones", longest[0], plain[0], strong[0]);
            helper.assertTrue(longest[0] >= 158 && strong[0] > 3, "charged for " + longest[0] + ", " + strong[0] + " strong strokes");
            return true;
        });
    }

    /** As long as the tether is there, and not much longer. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void goldChargesBlaze(GameTestHelper helper) {
        Sea sea = yard(helper, 12);
        ServerPlayer owner = sea.player(0, YARD, -14);
        Husk husk = tough(sea.still(EntityType.HUSK, 0, YARD, 0), 1000);
        ElectrumBlaze electrum = own(owner, blaze(sea, Metal.ELECTRUM, 9, 0));
        electrum.setHealth(5);
        GoldBlaze gold = own(owner, blaze(sea, Metal.GOLD, 11, 2));
        int[] on = {0}, gone = {-1};
        sea.run(480, tick -> {
            owner.setHealth(20);
            electrum.setHealth(Math.min(electrum.getHealth(), 10));
            electrum.setTarget(husk);
            if (gone[0] >= 0) {
                if (tick - gone[0] < 14) return false;
                helper.assertTrue(!electrum.surge().isOn(), "still charged");
                return true;
            }
            boolean tied = gold.other() == electrum;
            on[0] = tied ? on[0] + 1 : 0;
            if (on[0] > 1) helper.assertTrue(electrum.surge().isOn(), "not charged");
            if (on[0] < 40) return false;
            gold.discard();
            gone[0] = tick;
            return false;
        });
    }

    /** Its fences are twice as strong, but not the rods themselves. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void strongFences(GameTestHelper helper) {
        Sea sea = yard(helper, 13);
        ServerPlayer owner = sea.player(0, YARD, -17);
        Husk husk = tough(sea.still(EntityType.HUSK, 0, YARD, 0), 1000);
        ElectrumBlaze electrum = own(owner, blaze(sea, Metal.ELECTRUM, 9, 0));
        List<Hit> hits = watch(husk);
        int[] fences = {0}, rods = {0};
        sea.run(880, tick -> {
            electrum.setTarget(husk);
            give(electrum, 20);
            husk.invulnerableTime = 0;
            // Into one of the fences, wherever they are.
            List<ElectrumRod> stuck = all(sea, ElectrumRod.class);
            stuck.removeIf(rod -> rod.tied().isEmpty());
            if (!stuck.isEmpty()) {
                ElectrumRod one = stuck.getFirst(), other = one.tied().getFirst();
                Vec3 middle = one.position().add(other.position()).scale(0.5);
                if (tick % 2 == 0) husk.setPos(middle.x, Math.max(middle.y - 1, sea.origin.y + YARD), middle.z);
            }
            for (Hit hit : hits) {
                boolean fence = hit.type.contains("shock");
                helper.assertTrue(hit.amount == (fence ? 4 : 4) || !fence && hit.amount == 2, hit.type + " with " + hit.amount);
                (fence ? fences : rods)[0]++;
            }
            hits.clear();
            if (fences[0] < 5 || rods[0] < 3) return false;
            DevTest.LOG.info("{} hits by fences, {} by rods", fences[0], rods[0]);
            return true;
        });
    }

    /** Whoever hits it with metal gets hit by that, and nobody else. */
    @GameTest(template = "pad", timeoutTicks = 280)
    public static void strikesBack(GameTestHelper helper) {
        Sea sea = yard(helper, 14);
        ServerPlayer player = sea.player(0, YARD, 0);
        Mob[] both = {flicker(sea, Metal.ELECTRUM, 2, 0), blaze(sea, Metal.ELECTRUM, -2, 0)};
        for (Mob mob : both) {
            mob.setNoAi(true);
            tough(mob, 500);
        }
        List<Hit> hits = watch(player);
        sea.run(260, time -> {
            player.setHealth(20);
            player.invulnerableTime = 0;
            // Nothing hurts players in their first three seconds.
            int tick = time - 80, turn = tick / 20;
            if (tick < 0) return false;
            Mob mob = both[turn % 2];
            boolean on = turn / 2 % 2 == 1, metal = turn / 4 == 0;
            if (turn >= 8) return true;
            if (tick % 20 == 1) {
                player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(metal ? Items.IRON_SWORD : Items.WOODEN_SWORD));
                if (on) give(mob, 15);
            }
            if (tick % 20 == 5) {
                hits.clear();
                mob.invulnerableTime = 0;
                helper.assertTrue(((ElectrumMob) mob).surge().isOn() == on, "surge is " + !on);
                player.attack(mob);
                helper.assertTrue(mob.getHealth() < 500, "missed");
                mob.setHealth(500);
                boolean struck = hits.size() == 1 && hits.getFirst().from == mob && hits.getFirst().amount == 4;
                helper.assertTrue(struck == (on && metal) && (struck || hits.isEmpty()), mob + ", charged " + on + ", with metal " + metal + ": " + hits);
            }
            return false;
        });
    }

    // Silver and electrum

    static boolean isTied(Mob silver, Mob electrum) {
        Tandem tandem = silver instanceof SilverFlicker flicker ? flicker.tandem() : ((SilverBlaze) silver).tandem();
        return tandem.isTiedTo(electrum);
    }

    /** They find each other, and stay together. */
    private static void findsCompanion(GameTestHelper helper, int place, boolean ofBlaze) {
        Sea sea = yard(helper, place);
        ServerPlayer player = sea.player(0, YARD, -17);
        player.setGameMode(GameType.SPECTATOR);
        Mob silver = ofBlaze ? blaze(sea, Metal.SILVER, -8, 0) : flicker(sea, Metal.SILVER, -8, 0), electrum = ofBlaze ? blaze(sea, Metal.ELECTRUM, 6, 0) : flicker(sea, Metal.ELECTRUM, 6, 0);
        // Comes later, and nobody needs two of them.
        Mob[] second = {null};
        int[] tied = {0}, since = {-1}, last = {0};
        sea.run(700, tick -> {
            if (tick == 60) second[0] = flicker(sea, Metal.SILVER, 6, 12);
            boolean now = isTied(silver, electrum);
            helper.assertTrue(!now || silver.distanceTo(electrum) <= 8.8, "tied over " + silver.distanceTo(electrum));
            helper.assertTrue(!now || second[0] == null || !isTied(second[0], electrum), "two at once");
            if (since[0] < 0 && now) since[0] = tick;
            if (since[0] >= 0 && now) tied[0]++;
            last[0] = now ? last[0] + 1 : 0;
            // A silver blaze nearly always hides, and the other one with it.
            if (ofBlaze && last[0] > 30) helper.assertTrue(((ElectrumMob) electrum).cloak().isVeiled() && electrum.isInvisible(), "still visible, tied for " + last[0]);
            if (tick < 680) return false;
            DevTest.LOG.info("Together after {} ticks, tied for {} of {}", since[0], tied[0], tick - since[0]);
            // Both of them stroll about before they meet.
            helper.assertTrue(since[0] >= 0 && since[0] < 350 && tied[0] > (tick - since[0]) * 0.8, "tied for " + tied[0] + " since " + since[0]);
            silver.discard();
            return true;
        });
    }

    @GameTest(template = "pad", timeoutTicks = 750)
    public static void silverFlickerFindsCompanion(GameTestHelper helper) {
        findsCompanion(helper, 15, false);
    }

    @GameTest(template = "pad", timeoutTicks = 750)
    public static void silverBlazeFindsCompanion(GameTestHelper helper) {
        findsCompanion(helper, 16, true);
    }

    /** The one of electrum goes up high, stays there for a while and comes down again. The tether has to hold all the time, fight or no fight. */
    private static void risesWithCompanion(GameTestHelper helper, int place, boolean ofBlaze) {
        Sea sea = yard(helper, place);
        Husk husk = MetalTests.dummy(sea, 0, 0, 5000);
        Mob silver = tough(ofBlaze ? blaze(sea, Metal.SILVER, 9, 3) : flicker(sea, Metal.SILVER, 9, 3), 500);
        ElectrumBlaze electrum = tough(blaze(sea, Metal.ELECTRUM, 8, 0), 500);
        electrum.goalSelector.removeAllGoals(goal -> true);
        electrum.targetSelector.removeAllGoals(goal -> true);
        silver.targetSelector.removeAllGoals(goal -> true);
        int[] began = {-1}, since = {0}, fired = {0}, round = {0};
        double[] top = {0}, longest = {0};
        Vec3 post = electrum.position();
        sea.run(1100, tick -> {
            // At first there is nobody to fight.
            silver.setTarget(round[0] == 0 ? null : husk);
            since[0] = isTied(silver, electrum) ? since[0] + 1 : 0;
            if (began[0] < 0) {
                electrum.setPos(post);
                if (since[0] > 40) began[0] = tick;
                return false;
            }
            int ticks = tick - began[0];
            double up = Math.min(Math.min(ticks * 0.16, 12), Math.max(0, (300 - ticks) * 0.16));
            electrum.setPos(post.add(0, up, 0));
            electrum.setDeltaMovement(Vec3.ZERO);
            double gap = silver.distanceTo(electrum);
            longest[0] = Math.max(longest[0], gap);
            helper.assertTrue(isTied(silver, electrum), "the tether broke at " + gap + " with the other one up at " + up);
            top[0] = Math.max(top[0], sea.offset(silver).y - YARD);
            fired[0] += (int) all(sea, SilverSpike.class).stream().filter(spike -> spike.tickCount == 1).count();
            if (ticks < 380) return false;
            double height = sea.offset(silver).y - YARD;
            DevTest.LOG.info("Went up to {}, at most {} apart, {} spikes, {} above the ground after that", top[0], longest[0], fired[0], height);
            helper.assertTrue(top[0] > 10 && top[0] < 14, "went up to " + top[0]);
            // On its way somewhere, or in a fight, it floats up to two blocks above the ground anyway.
            helper.assertTrue(height < 3, "still up at " + height);
            helper.assertTrue(round[0] == 0 || fired[0] > 0, "does not fight up there");
            began[0] = -1;
            since[0] = 0;
            top[0] = 0;
            return ++round[0] == 2;
        });
    }

    @GameTest(template = "pad", timeoutTicks = 1150)
    public static void silverFlickerRisesWithCompanion(GameTestHelper helper) {
        risesWithCompanion(helper, 33, false);
    }

    @GameTest(template = "pad", timeoutTicks = 1150)
    public static void silverBlazeRisesWithCompanion(GameTestHelper helper) {
        risesWithCompanion(helper, 34, true);
    }

    /** When the one of electrum leaves in a flash, the silver one is at the same spot at once, and nobody can see them. After that they can. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void leavesWithCompanion(GameTestHelper helper) {
        Sea sea = yard(helper, 17);
        ServerPlayer owner = sea.player(0, YARD, -17);
        Husk husk = tough(sea.still(EntityType.HUSK, 0, YARD, 0), 1000);
        ElectrumFlicker electrum = tough(own(owner, flicker(sea, Metal.ELECTRUM, 6, 0)), 500);
        SilverFlicker silver = tough(own(owner, flicker(sea, Metal.SILVER, 8, 3)), 500);
        Vec3[] last = {electrum.position()};
        int[] jumps = {0}, hidden = {-1};
        boolean[] shown = {false}, together = {false};
        sea.run(880, tick -> {
            electrum.setTarget(husk);
            silver.setTarget(husk);
            // Close enough for it to go away.
            if (tick % 40 == 0 && !electrum.moves().is(Move.BLINK)) {
                husk.setPos(electrum.position().add(1.5, 0, 0));
                electrum.hurt(sea.level.damageSources().mobAttack(husk), 1);
            }
            boolean tied = isTied(silver, electrum), jumped = electrum.position().distanceTo(last[0]) > 3;
            last[0] = electrum.position();
            if (!electrum.moves().is(Move.BLINK)) together[0] = tied;
            else if (electrum.moves().phase() == 0 && tied && together[0]) helper.assertTrue(electrum.cloak().isVeiled(), "everybody sees it leave");
            if (jumped && tied) {
                helper.assertTrue(silver.distanceTo(electrum) < 0.8, "left the silver one behind: " + silver.distanceTo(electrum));
                jumps[0]++;
                hidden[0] = tick;
            }
            if (hidden[0] >= 0 && tick == hidden[0] + 15 && isTied(silver, electrum)) helper.assertTrue(silver.isInvisible() && electrum.isInvisible(), "one can see them");
            if (jumps[0] > 0 && !electrum.cloak().isVeiled() && !electrum.isInvisible()) shown[0] = true;
            if (jumps[0] < 3 || !shown[0]) return false;
            DevTest.LOG.info("Left together {} times in {} ticks", jumps[0], tick);
            return true;
        });
    }
}
