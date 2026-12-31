package thebrinetest;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.metal.Dazzled;
import io.github.ashrielv.thebrine.metal.ForceField;
import io.github.ashrielv.thebrine.metal.InvarRune;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.MetalFlicker;
import io.github.ashrielv.thebrine.metal.MetalMob;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static thebrinetest.InvarTests.call;
import static thebrinetest.InvarTests.set;
import static thebrinetest.MetalTests.blaze;
import static thebrinetest.MetalTests.flicker;
import static thebrinetest.Sea.YARD;

/** The signs of an invar Flicker after somebody of another metal has put some of its power into them. */
@GameTestHolder("the_brine_runes")
@PrefixGameTestTemplate(false)
public final class RuneTests {
    private static final int SIZE = 20;

    private RuneTests() {
    }

    private static BlockPos sign(Sea sea, double x, double z, UUID owner, Metal metal) {
        BlockPos pos = BlockPos.containing(sea.origin.add(x, YARD, z));
        sea.helper.assertTrue((boolean) call(InvarRune.class, "carve", sea.level, pos, Direction.UP, 3, owner), "cannot carve");
        if (metal != null) {
            call(InvarRune.class, "attune", sea.level, pos, metal);
            sea.helper.assertTrue(sea.level.getBlockEntity(pos) instanceof InvarRune.Origin origin && origin.metal() == metal && sea.level.getBlockState(pos).getLightEmission(sea.level, pos) > 0, "no power in it");
        }
        return pos;
    }

    private static <T extends Mob> T dummy(Sea sea, EntityType<T> type, double x, double z, double health) {
        T mob = sea.add(type, x, YARD, z);
        mob.goalSelector.removeAllGoals(goal -> true);
        mob.targetSelector.removeAllGoals(goal -> true);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        mob.setHealth((float) health);
        return mob;
    }

    private static float lost(LivingEntity mob) {
        return mob.getMaxHealth() - mob.getHealth();
    }

    private static <T extends Mob> T own(ServerPlayer owner, T mob) {
        mob.setData(Content.BOND, new Bond(owner.getUUID(), Bond.Order.WANDER, mob.blockPosition(), 0, Optional.empty()));
        return mob;
    }

    /** Each of them walks or flies to a plain sign of its own side, and leaves its metal in it. Neither those of invar Flickers nor those of others get any. */
    private static void attunes(GameTestHelper helper, int place, List<Metal> metals, boolean blazes) {
        Sea sea = new Sea(helper, place);
        sea.yard(SIZE, 60, 60, 0, 0);
        ServerPlayer owner = sea.player(0, YARD + 12, 19);
        Map<Metal, Mob> mobs = new EnumMap<>(Metal.class);
        Map<Metal, BlockPos> signs = new EnumMap<>(Metal.class);
        for (int i = 0; i < metals.size(); i++) {
            Metal metal = metals.get(i);
            double x = i % 3 * 15 - 15, z = i / 3 * 15 - 15;
            // Walls keep them apart.
            for (int dx = -7; dx <= 7; dx++) for (int dz = -7; dz <= 7; dz++) if (Math.abs(dx) == 7 || Math.abs(dz) == 7) for (int y = 0; y < 5; y++) {
                sea.level.setBlock(BlockPos.containing(sea.origin.add(x + dx, YARD + y, z + dz)), net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState(), 2);
            }
            Mob mob = blazes ? blaze(sea, metal, x - 3, z) : flicker(sea, metal, x - 3, z);
            mob.targetSelector.removeAllGoals(goal -> true);
            mobs.put(metal, own(owner, mob));
            signs.put(metal, sign(sea, x + 2, z, owner.getUUID(), null));
            // That of a stranger is none of its business.
            sign(sea, x + 2, z + 3, UUID.randomUUID(), null);
        }
        Map<Metal, Integer> begun = new EnumMap<>(Metal.class), done = new EnumMap<>(Metal.class);
        sea.run(780, tick -> {
            mobs.forEach((metal, mob) -> {
                for (WrappedGoal wrapped : mob.goalSelector.getAvailableGoals()) if (wrapped.getGoal().getClass().getSimpleName().equals("AttuneGoal") && !done.containsKey(metal)) set(wrapped.getGoal(), "wait", 0);
                if (((MetalMob) mob).moves().is(Move.ATTUNE)) begun.putIfAbsent(metal, tick);
                BlockState state = sea.level.getBlockState(signs.get(metal));
                helper.assertTrue(state.is(Content.INVAR_RUNE.get()), metal + " has lost its sign");
                Metal in = ((InvarRune.Origin) sea.level.getBlockEntity(signs.get(metal))).metal();
                if (in != null && done.putIfAbsent(metal, tick) == null) helper.assertTrue(in == metal && begun.containsKey(metal) && tick - begun.get(metal) >= 25, metal + " made it " + in + ", began at " + begun.get(metal) + ", now " + tick);
            });
            if (tick == 770) DevTest.LOG.info("Attuned {} blazes {}: {}, begun {}", place, blazes, done, begun);
            if (tick % 100 == 99) mobs.forEach((metal, mob) -> {
                if (!done.containsKey(metal)) DevTest.LOG.info("Still at it: {} at {}, does {}, runs {}", metal, sea.offset(mob), ((MetalMob) mob).moves().current(), mob.goalSelector.getAvailableGoals().stream().filter(WrappedGoal::isRunning).map(goal -> goal.getGoal().getClass().getSimpleName()).toList());
            });
            if (done.size() < metals.size()) return false;
            DevTest.LOG.info("Attuned {} blazes {}: {}, begun {}", place, blazes, done, begun);
            mobs.forEach((metal, mob) -> helper.assertTrue(((InvarRune.Origin) sea.level.getBlockEntity(signs.get(metal).south(3))).metal() == null, metal + " helps strangers"));
            return true;
        });
    }

    @GameTest(template = "pad", timeoutTicks = 800)
    public static void flickersAttuneA(GameTestHelper helper) {
        attunes(helper, 0, List.of(Metal.values()).subList(0, 9), false);
    }

    @GameTest(template = "pad", timeoutTicks = 800)
    public static void flickersAttuneB(GameTestHelper helper) {
        attunes(helper, 1, List.of(Metal.values()).stream().skip(9).filter(metal -> metal != Metal.INVAR).toList(), false);
    }

    @GameTest(template = "pad", timeoutTicks = 800)
    public static void blazesAttuneA(GameTestHelper helper) {
        attunes(helper, 2, List.of(Metal.values()).subList(0, 9), true);
    }

    @GameTest(template = "pad", timeoutTicks = 800)
    public static void blazesAttuneB(GameTestHelper helper) {
        attunes(helper, 3, List.of(Metal.values()).subList(9, 18), true);
    }

    /** What happens to somebody who stands on one, and what does not happen to a friend and to the pet of a friend. */
    private static void bursts(GameTestHelper helper, int place, Metal metal, int until, Check check) {
        Sea sea = new Sea(helper, place);
        sea.yard(SIZE, 60, 60, 0, 0);
        ServerPlayer owner = sea.player(2, YARD, 0.5);
        Wolf wolf = dummy(sea, EntityType.WOLF, 0.5, 2.5, 40);
        wolf.tame(owner);
        Husk victim = dummy(sea, EntityType.HUSK, 0.5, 0.5, 100);
        victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 2000));
        victim.addEffect(new MobEffectInstance(MobEffects.POISON, 2, 0));
        sign(sea, 0.5, 0.5, owner.getUUID(), metal);
        Seen seen = new Seen();
        sea.run(until + 5, tick -> {
            helper.assertTrue(owner.getHealth() == owner.getMaxHealth() && owner.getActiveEffects().isEmpty() && !owner.isOnFire() && owner.getExistingDataOrNull(Content.DAZZLED) == null, metal + " hits the owner");
            helper.assertTrue(lost(wolf) == 0 && wolf.getActiveEffects().isEmpty() && !wolf.isOnFire(), metal + " hits a pet");
            if (tick > 3 && tick < 14) helper.assertTrue(lost(victim) < 2 && sea.offset(victim).y < YARD + 0.1, metal + " is too early, after " + tick);
            seen.high = Math.max(seen.high, sea.offset(victim).y - YARD);
            seen.far = Math.max(seen.far, sea.offset(victim).subtract(0.5, 0, 0.5).horizontalDistance());
            if (tick < until) return false;
            DevTest.LOG.info("Rune of {}: lost {}, up to {} high and {} away, effects {}", metal, lost(victim), seen.high, seen.far, victim.getActiveEffects());
            check.check(sea, victim, seen);
            helper.assertFalse(sea.level.getBlockState(BlockPos.containing(sea.origin.add(0.5, YARD, 0.5))).is(Content.INVAR_RUNE.get()), "still there");
            return true;
        });
    }

    private static final class Seen {
        double high, far;
    }

    private interface Check {
        void check(Sea sea, Husk victim, Seen seen);
    }

    @GameTest(template = "pad", timeoutTicks = 200)
    public static void ironBurns(GameTestHelper helper) {
        bursts(helper, 4, Metal.IRON, 24, (sea, victim, seen) -> helper.assertTrue(lost(victim) >= 4 && victim.isOnFire(), "lost " + lost(victim)));
    }

    @GameTest(template = "pad", timeoutTicks = 200)
    public static void copperLaunches(GameTestHelper helper) {
        bursts(helper, 5, Metal.COPPER, 60, (sea, victim, seen) -> helper.assertTrue(seen.high > 6 && seen.high < 13 && seen.far < 1.5, "flew " + seen.high + " high, " + seen.far + " away"));
    }

    @GameTest(template = "pad", timeoutTicks = 200)
    public static void silverStabs(GameTestHelper helper) {
        bursts(helper, 6, Metal.SILVER, 24, (sea, victim, seen) -> helper.assertTrue(Math.abs(lost(victim) - 20) < 1.5, "lost " + lost(victim) + " of 100"));
    }

    @GameTest(template = "pad", timeoutTicks = 200)
    public static void mithrilCleanses(GameTestHelper helper) {
        bursts(helper, 7, Metal.MITHRIL, 24, (sea, victim, seen) -> helper.assertTrue(victim.getActiveEffects().isEmpty() && lost(victim) < 1, "has " + victim.getActiveEffects()));
    }

    /** They cannot leave, somebody else can go in and out, and at the end it is gone. */
    @GameTest(template = "pad", timeoutTicks = 300)
    public static void constantanTraps(GameTestHelper helper) {
        Sea sea = new Sea(helper, 8);
        sea.yard(SIZE, 60, 60, 0, 0);
        Husk victim = dummy(sea, EntityType.HUSK, 0.5, 0.5, 100), visitor = dummy(sea, EntityType.HUSK, 6.5, 0.5, 100);
        sign(sea, 0.5, 0.5, UUID.randomUUID(), Metal.CONSTANTAN);
        double[] far = {0};
        int[] most = {0};
        sea.run(280, tick -> {
            List<ForceField> walls = sea.level.getEntitiesOfClass(ForceField.class, new AABB(sea.origin, sea.origin).move(0, YARD, 0).inflate(12));
            most[0] = Math.max(most[0], walls.size());
            // Somebody who wants to get away with all their might.
            if (tick > 22 && tick < 110) {
                victim.setDeltaMovement(0.25, victim.getDeltaMovement().y, 0.1);
                visitor.setDeltaMovement(-0.2, visitor.getDeltaMovement().y, 0);
                far[0] = Math.max(far[0], sea.offset(victim).subtract(0.5, 0, 0.5).horizontalDistance());
            }
            if (tick == 110) {
                DevTest.LOG.info("Trapped by {} walls, got {} away, the other one is at {}", most[0], far[0], sea.offset(visitor));
                helper.assertTrue(most[0] >= 5 && far[0] < 2, most[0] + " walls, got " + far[0] + " away");
                helper.assertTrue(sea.offset(visitor).x < -1, "stops others at " + sea.offset(visitor));
            }
            if (tick < 160) return false;
            helper.assertTrue(walls.isEmpty(), walls.size() + " walls are still there");
            return true;
        });
    }

    /** Nobody sees anything: a player who looks at it has a white screen, and a monster forgets whom it was after. */
    @GameTest(template = "pad", timeoutTicks = 300)
    public static void uraniumBlinds(GameTestHelper helper) {
        Sea sea = new Sea(helper, 9);
        sea.yard(SIZE, 60, 60, 0, 0);
        ServerPlayer owner = sea.player(15, YARD, 0.5), foe = sea.player(-12.5, YARD, 0.5);
        Husk husk = dummy(sea, EntityType.HUSK, 12.5, 0.5, 100);
        // They help against a prism, but not here.
        foe.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.TURTLE_HELMET));
        sign(sea, -12.5, 0.5, null, Metal.URANIUM);
        sign(sea, 12.5, 0.5, owner.getUUID(), Metal.URANIUM);
        sea.run(200, tick -> {
            if (tick < 30) {
                if (tick < 15) helper.assertTrue(foe.getExistingDataOrNull(Content.DAZZLED) == null, "too early");
                husk.setTarget(owner);
                return false;
            }
            if (tick == 30) {
                helper.assertTrue(owner.getExistingDataOrNull(Content.DAZZLED) == null && Dazzled.whiteness(foe, 0) == 1, "whiteness " + Dazzled.whiteness(foe, 0));
                helper.assertTrue(husk.hasEffect(MobEffects.BLINDNESS) && lost(foe) == 0, "sees well");
                husk.setTarget(owner);
            }
            if (tick == 32) helper.assertTrue(husk.getTarget() == null, "still after " + husk.getTarget());
            if (tick < 150) return false;
            helper.assertTrue(Dazzled.whiteness(foe, 0) == 0, "blind for good");
            return true;
        });
    }

    /** A wild one calls monsters, and that of a tame one the other pets of its owner. */
    @GameTest(template = "pad", timeoutTicks = 200)
    public static void bronzeCalls(GameTestHelper helper) {
        Sea sea = new Sea(helper, 10);
        sea.yard(SIZE, 60, 60, 0, 0);
        ServerPlayer owner = sea.player(14, YARD, 14), foe = sea.player(-8.5, YARD, -8.5);
        List<Husk> monsters = List.of(sea.add(EntityType.HUSK, 6, YARD, -16), sea.add(EntityType.HUSK, -18, YARD, 4));
        monsters.forEach(mob -> mob.targetSelector.removeAllGoals(goal -> true));
        Husk victim = dummy(sea, EntityType.HUSK, 8.5, 8.5, 100);
        MetalFlicker pet = own(owner, flicker(sea, Metal.LEAD, 15, 5));
        pet.targetSelector.removeAllGoals(goal -> true);
        sign(sea, -8.5, -8.5, null, Metal.BRONZE);
        sign(sea, 8.5, 8.5, owner.getUUID(), Metal.BRONZE);
        sea.run(60, tick -> {
            foe.setHealth(20);
            if (tick < 20) return false;
            helper.assertTrue(monsters.stream().allMatch(mob -> mob.getTarget() == foe) && foe.hasEffect(MobEffects.GLOWING), "they are after " + monsters.stream().map(Mob::getTarget).toList());
            helper.assertTrue(pet.getTarget() == victim, "the pet is after " + pet.getTarget());
            return true;
        });
    }

    @GameTest(template = "pad", timeoutTicks = 200)
    public static void brassWithers(GameTestHelper helper) {
        bursts(helper, 11, Metal.BRASS, 40, (sea, victim, seen) -> helper.assertTrue(victim.hasEffect(MobEffects.WITHER), "has " + victim.getActiveEffects()));
    }

    /** Heavy for a while, and then as light as ever. */
    @GameTest(template = "pad", timeoutTicks = 300)
    public static void leadWeighs(GameTestHelper helper) {
        bursts(helper, 12, Metal.LEAD, 130, (sea, victim, seen) -> {
            helper.assertTrue(victim.getAttributeValue(Attributes.GRAVITY) < 0.081 && victim.getAttribute(Attributes.JUMP_STRENGTH).getModifiers().isEmpty(), "heavy for good");
            sign(sea, 5.5, 0.5, UUID.randomUUID(), Metal.LEAD);
            victim.moveTo(sea.origin.add(5.5, YARD, 0.5));
            int[] ticks = {0};
            helper.onEachTick(() -> {
                if (++ticks[0] == 30) helper.assertTrue(victim.getAttributeValue(Attributes.GRAVITY) > 0.15, "gravity " + victim.getAttributeValue(Attributes.GRAVITY));
            });
        });
    }

    @GameTest(template = "pad", timeoutTicks = 200)
    public static void platinumShines(GameTestHelper helper) {
        bursts(helper, 13, Metal.PLATINUM, 45, (sea, victim, seen) -> helper.assertTrue(lost(victim) >= 7 && lost(victim) < 10, "lost " + lost(victim)));
    }

    @GameTest(template = "pad", timeoutTicks = 200)
    public static void dawnstoneExplodes(GameTestHelper helper) {
        bursts(helper, 14, Metal.DAWNSTONE, 30, (sea, victim, seen) -> {
            helper.assertTrue(lost(victim) >= 5 && lost(victim) < 12, "lost " + lost(victim));
            for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(sea.origin.add(-3, YARD - 1, -3)), BlockPos.containing(sea.origin.add(4, YARD - 1, 4)))) helper.assertFalse(sea.level.getBlockState(pos).isAir(), "broke a block");
        });
    }

    @GameTest(template = "pad", timeoutTicks = 200)
    public static void tinWeakens(GameTestHelper helper) {
        bursts(helper, 15, Metal.TIN, 24, (sea, victim, seen) -> helper.assertTrue(victim.hasEffect(MobEffects.WEAKNESS), "has " + victim.getActiveEffects()));
    }

    @GameTest(template = "pad", timeoutTicks = 200)
    public static void zincBats(GameTestHelper helper) {
        bursts(helper, 16, Metal.ZINC, 50, (sea, victim, seen) -> helper.assertTrue(seen.far > 4, "flew only " + seen.far + " away"));
    }

    @GameTest(template = "pad", timeoutTicks = 200)
    public static void aluminumWhirls(GameTestHelper helper) {
        bursts(helper, 17, Metal.ALUMINUM, 80, (sea, victim, seen) -> helper.assertTrue(seen.high > 1.2 && seen.far > 1.5 && lost(victim) < 6, "up to " + seen.high + " high, " + seen.far + " away"));
    }

    /** From one to the next, but not to the pet in between. */
    @GameTest(template = "pad", timeoutTicks = 200)
    public static void electrumLeaps(GameTestHelper helper) {
        Sea sea = new Sea(helper, 18);
        sea.yard(SIZE, 60, 60, 0, 0);
        ServerPlayer owner = sea.player(2.5, YARD, 1.5);
        List<Husk> row = new ArrayList<>();
        for (int i = 0; i < 6; i++) row.add(dummy(sea, EntityType.HUSK, 0.5 + i * 3.5, 0.5, 100));
        sign(sea, 0.5, 0.5, owner.getUUID(), Metal.ELECTRUM);
        sea.run(40, tick -> {
            if (tick < 24) return false;
            List<Float> lost = row.stream().map(RuneTests::lost).toList();
            DevTest.LOG.info("Lightning: {}", lost);
            for (int i = 0; i < 6; i++) helper.assertTrue(i == 5 ? lost.get(i) == 0 : lost.get(i) > 1 && (i == 0 || lost.get(i) < lost.get(i - 1)), "lost " + lost);
            helper.assertTrue(owner.getHealth() == owner.getMaxHealth(), "hits its owner");
            return true;
        });
    }

    /** They walk away as fast as they can, and do not get far. */
    @GameTest(template = "pad", timeoutTicks = 200)
    public static void nickelHolds(GameTestHelper helper) {
        Sea sea = new Sea(helper, 19);
        sea.yard(SIZE, 60, 60, 0, 0);
        Husk victim = dummy(sea, EntityType.HUSK, 0.5, 0.5, 100), other = dummy(sea, EntityType.HUSK, 5.5, 0.5, 100);
        sign(sea, 0.5, 0.5, UUID.randomUUID(), Metal.NICKEL);
        double[] far = {0};
        sea.run(180, tick -> {
            Vec3 at = sea.offset(victim);
            if (tick > 17 && tick < 80) {
                victim.setDeltaMovement(victim.getDeltaMovement().add(0.05, 0, 0));
                far[0] = Math.max(far[0], at.x - 0.5);
            }
            if (tick < 80) return false;
            DevTest.LOG.info("Magnet: {} away, the other one is at {}", far[0], sea.offset(other));
            helper.assertTrue(far[0] < 2 && sea.offset(other).x < 3.5, far[0] + " away, the other one is at " + sea.offset(other));
            return true;
        });
    }

    @GameTest(template = "pad", timeoutTicks = 200)
    public static void invarCursesTwice(GameTestHelper helper) {
        bursts(helper, 20, Metal.INVAR, 24, (sea, victim, seen) -> helper.assertTrue(victim.getActiveEffects().size() == 3, "has " + victim.getActiveEffects()));
    }

    /** The friends of the one who carved it get something out of it. */
    @GameTest(template = "pad", timeoutTicks = 200)
    public static void goldHelpsFriends(GameTestHelper helper) {
        Sea sea = new Sea(helper, 21);
        sea.yard(SIZE, 60, 60, 0, 0);
        ServerPlayer owner = sea.player(5, YARD, 0.5);
        Husk victim = dummy(sea, EntityType.HUSK, 0.5, 0.5, 100);
        sign(sea, 0.5, 0.5, owner.getUUID(), Metal.GOLD);
        owner.setHealth(6);
        owner.getFoodData().setFoodLevel(10);
        sea.run(180, tick -> {
            if (owner.getHealth() < 7 && owner.getActiveEffects().isEmpty()) return false;
            DevTest.LOG.info("Gold: {} health, {} after {} ticks", owner.getHealth(), owner.getActiveEffects(), tick);
            helper.assertTrue(lost(victim) == 0, "hurts");
            return true;
        });
    }

    /** It keeps the metal, and nobody puts another one into it. */
    @GameTest(template = "pad", timeoutTicks = 100)
    public static void runesRemember(GameTestHelper helper) {
        Sea sea = new Sea(helper, 22);
        sea.yard(SIZE, 60, 60, 0, 0);
        BlockPos pos = sign(sea, 0.5, 0.5, UUID.randomUUID(), Metal.TIN);
        InvarRune.Origin origin = (InvarRune.Origin) sea.level.getBlockEntity(pos), twin = new InvarRune.Origin(pos, sea.level.getBlockState(pos));
        twin.loadWithComponents(origin.saveWithoutMetadata(sea.level.registryAccess()), sea.level.registryAccess());
        helper.assertTrue(twin.metal() == Metal.TIN && origin.getUpdateTag(sea.level.registryAccess()).contains("Metal"), "forgot " + twin.metal());
        sea.run(5, tick -> true);
    }
}
