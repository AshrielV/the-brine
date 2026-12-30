package thebrinetest;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.metal.NuclearBlast;
import io.github.ashrielv.thebrine.metal.RadiationWave;
import io.github.ashrielv.thebrine.metal.UraniumBlaze;
import io.github.ashrielv.thebrine.metal.UraniumFlicker;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static thebrinetest.MetalTests.blaze;
import static thebrinetest.MetalTests.flicker;
import static thebrinetest.Sea.YARD;

/** The uranium ones: waves that spare nobody, everybody else's fear, the beam and what it leaves, and the end. */
@GameTestHolder("the_brine_uranium")
@PrefixGameTestTemplate(false)
public final class UraniumTests {
    private static final int SIZE = 20;

    private UraniumTests() {
    }

    private static <T extends Mob> T dummy(Sea sea, EntityType<T> type, double x, double z, double health) {
        T mob = sea.add(type, x, YARD, z);
        mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        mob.targetSelector.removeAllGoals(goal -> true);
        mob.goalSelector.removeAllGoals(goal -> true);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        mob.setHealth((float) health);
        return mob;
    }

    private static float lost(LivingEntity mob) {
        return mob.getMaxHealth() - mob.getHealth();
    }

    static void tame(Sea sea, Mob mob, ServerPlayer owner) {
        mob.setData(Content.BOND, new Bond(owner.getUUID(), Bond.Order.FOLLOW, mob.blockPosition(), 0, Optional.empty()));
    }

    // The Flicker

    /** Its waves hit friends as well as enemies, but not those of its kind, and nobody is to blame for it. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void sparesNobody(GameTestHelper helper) {
        Sea sea = new Sea(helper, 0);
        sea.yard(SIZE, 60, 60, 0, 0);
        UraniumFlicker flicker = flicker(sea, Metal.URANIUM, 0, 0), other = flicker(sea, Metal.URANIUM, 0, 5);
        other.setNoAi(true);
        flicker.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        ServerPlayer owner = sea.player(-6, YARD, 0);
        tame(sea, flicker, owner);
        Husk husk = dummy(sea, EntityType.HUSK, 5, 0, 300);
        Cow cow = dummy(sea, EntityType.COW, 0, -7, 300);
        cow.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        Pig far = dummy(sea, EntityType.PIG, 0, -14, 10);
        boolean[] poisoned = {false}, known = {false};
        int[] waves = {0};
        sea.run(460, tick -> {
            if (tick < 60) {
                owner.setHealth(20);
                return false;
            }
            flicker.setTarget(husk);
            for (RadiationWave wave : sea.level.getEntitiesOfClass(RadiationWave.class, MetalTests.around(sea))) if (wave.tickCount == 1) waves[0]++;
            known[0] |= husk.getLastHurtByMob() == flicker;
            poisoned[0] |= owner.hasEffect(MobEffects.POISON) || cow.hasEffect(MobEffects.POISON);
            helper.assertTrue(owner.getLastHurtByMob() == null, "its owner blames " + owner.getLastHurtByMob());
            if (tick < 400) {
                if (owner.getHealth() < 8) owner.setHealth(8);
                return false;
            }
            DevTest.LOG.info("{} waves, husk lost {} and moved to {}, cow {}, owner {}", waves[0], lost(husk), sea.offset(husk), lost(cow), lost(owner));
            helper.assertTrue(waves[0] >= 8 && waves[0] <= 10, waves[0] + " waves");
            helper.assertTrue(lost(husk) > 5 && lost(cow) > 15 && lost(owner) > 5, "somebody got away: " + lost(husk) + ", " + lost(cow) + ", " + lost(owner));
            helper.assertTrue(sea.offset(husk).x > 6, "the husk was not pushed away");
            helper.assertTrue(known[0], "the husk does not know who did it");
            helper.assertTrue(lost(other) == 0 && lost(flicker) == 0, "hurt its own kind");
            helper.assertTrue(lost(far) == 0, "hits somebody 14 blocks away");
            helper.assertTrue(poisoned[0], "nobody was poisoned");
            return true;
        });
    }

    /** The same rods tap faster and faster the less health it has left, also between two quarters, and slower again once it gets better. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void tapsFasterWhenHurt(GameTestHelper helper) {
        Sea sea = new Sea(helper, 10);
        sea.yard(SIZE, 60, 60, 0, 0);
        UraniumFlicker flicker = flicker(sea, Metal.URANIUM, 0, 0);
        flicker.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        flicker.targetSelector.removeAllGoals(goal -> true);
        Husk husk = dummy(sea, EntityType.HUSK, 5, 0, 900);
        float[] health = {1, 0.8F, 0.55F, 0.3F, 0.05F, 1}, paces = new float[health.length];
        int[] taps = new int[health.length];
        float[] since = {0};
        sea.run(660, tick -> {
            if (tick < 40) {
                if (tick > 20) flicker.setTarget(husk);
                return false;
            }
            int time = tick - 40, step = time / 100;
            if (step == health.length) {
                DevTest.LOG.info("paces {}, taps of the first pair {}", paces, taps);
                for (int i = 1; i < 5; i++) helper.assertTrue(paces[i] > paces[i - 1] + 0.05F, "pace " + paces[i] + " after " + paces[i - 1]);
                helper.assertTrue(Math.abs(paces[0] - 1) < 0.01F && Math.abs(paces[5] - 1) < 0.01F && paces[4] > 1.5F, "paces from " + paces[0] + " to " + paces[4] + " and back to " + paces[5]);
                helper.assertTrue(taps[4] > taps[0] + 0.9F && taps[4] >= 4 && taps[0] <= 3, taps[4] + " taps of the same pair instead of " + taps[0]);
                return true;
            }
            flicker.setTarget(husk);
            husk.moveTo(sea.origin.add(5, YARD, 0));
            flicker.setHealth(flicker.getMaxHealth() * health[step]);
            if (time % 100 > 2) helper.assertTrue(flicker.moves().is(Move.TAP), "stopped tapping");
            float now = flicker.since(0, flicker.moves().ticks());
            if (now < since[0]) taps[step]++;
            since[0] = now;
            paces[step] = flicker.pace();
            return false;
        });
    }

    /** One pair of rods for each quarter of its health that is gone, and every pair has a beat of its own. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void moreRodsWhenHurt(GameTestHelper helper) {
        Sea sea = new Sea(helper, 1);
        sea.yard(SIZE, 60, 60, 0, 0);
        UraniumFlicker flicker = flicker(sea, Metal.URANIUM, 0, 0);
        flicker.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        flicker.targetSelector.removeAllGoals(goal -> true);
        Husk husk = dummy(sea, EntityType.HUSK, 5, 0, 900);
        int[] waves = new int[4], last = {0};
        Set<Integer> gaps = new HashSet<>();
        sea.run(860, tick -> {
            if (tick < 20) return false;
            int time = tick - 20, step = time / 200;
            if (step == 4) {
                DevTest.LOG.info("waves for each pair of rods more: {}, gaps {}", waves, gaps);
                for (int i = 1; i < 4; i++) helper.assertTrue(waves[i] > waves[i - 1] + 2, waves[i] + " waves after " + waves[i - 1]);
                helper.assertTrue(gaps.size() > 5, "all rods have the same beat: " + gaps);
                return true;
            }
            flicker.setTarget(husk);
            husk.moveTo(sea.origin.add(5, YARD, 0));
            flicker.setHealth(flicker.getMaxHealth() * (1 - step * 0.25F - 0.1F * Math.min(step, 1)));
            if (time % 200 > 30) helper.assertTrue(flicker.tapping() == step + 1, flicker.tapping() + " pairs with " + flicker.getHealth());
            for (RadiationWave wave : sea.level.getEntitiesOfClass(RadiationWave.class, MetalTests.around(sea))) if (wave.tickCount == 1 && time % 200 > 30) {
                waves[step]++;
                if (step == 3) gaps.add(tick - last[0]);
                last[0] = tick;
            }
            return false;
        });
    }

    /** It comes closer slowly, begins when it is close enough, and does not run when it is almost dead. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void isInNoHurry(GameTestHelper helper) {
        Sea sea = new Sea(helper, 2);
        sea.yard(SIZE, -14, 0, 2, 2);
        UraniumFlicker flicker = flicker(sea, Metal.URANIUM, -8, 0);
        ServerPlayer player = sea.player(8, YARD, 0);
        double[] closest = {100};
        sea.run(460, tick -> {
            player.setHealth(20);
            if (tick < 20) return false;
            flicker.setTarget(player);
            double distance = flicker.distanceTo(player);
            if (flicker.moves().is(Move.TAP)) closest[0] = Math.min(closest[0], distance);
            if (tick == 60) helper.assertTrue(!flicker.moves().is(Move.TAP), "taps although nobody is close");
            if (tick == 250) {
                helper.assertTrue(flicker.moves().is(Move.TAP), "does not tap, " + distance + " away");
                flicker.setHealth(1);
            }
            if (tick < 420) return false;
            helper.assertTrue(closest[0] < 5.5 && flicker.distanceTo(player) < 6, "ran away or never got there: " + closest[0] + ", " + flicker.distanceTo(player));
            return true;
        });
    }

    /** Everybody runs from both of them, except for those that were told to stay. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void everybodyIsAfraid(GameTestHelper helper) {
        Sea sea = new Sea(helper, 3);
        sea.yard(SIZE, 60, 60, 0, 0);
        ServerPlayer owner = sea.player(17, YARD, 17);
        for (boolean large : new boolean[]{false, true}) {
            Mob mob = large ? blaze(sea, Metal.URANIUM, 0, 9) : flicker(sea, Metal.URANIUM, 0, -9);
            mob.setNoAi(true);
        }
        List<Mob> cowards = List.of(sea.add(EntityType.COW, 3, YARD, -9), sea.add(EntityType.VILLAGER, -3, YARD, -9), sea.add(EntityType.ZOMBIE, 3, YARD, 9), sea.add(EntityType.IRON_GOLEM, -3, YARD, 9), flicker(sea, Metal.COPPER, 0, -12));
        for (Mob mob : cowards) mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        Wolf wolf = sea.add(EntityType.WOLF, 0, YARD, 6);
        wolf.tame(owner);
        wolf.setOrderedToSit(true);
        double[] far = new double[cowards.size()];
        sea.run(300, tick -> {
            owner.setHealth(20);
            // Nobody has anything to fight about.
            for (Mob mob : cowards) mob.setTarget(null);
            for (int i = 0; i < far.length; i++) {
                double nearest = sea.level.getEntitiesOfClass(Mob.class, MetalTests.around(sea), mob -> mob instanceof UraniumFlicker || mob instanceof UraniumBlaze).stream().mapToDouble(cowards.get(i)::distanceTo).min().orElse(0);
                far[i] = Math.max(far[i], nearest);
            }
            if (tick < 260) return false;
            for (int i = 0; i < far.length; i++) helper.assertTrue(far[i] > 7.5, cowards.get(i).getType() + " only got " + far[i] + " away");
            helper.assertTrue(sea.offset(wolf).distanceTo(new Vec3(0, YARD, 6)) < 1, "the wolf did not stay");
            return true;
        });
    }

    // The blaze

    /** It flies up and at somebody, shoots once it is bright enough, and has to get its rods back before it can do that again. */
    @GameTest(template = "pad", timeoutTicks = 600)
    public static void beams(GameTestHelper helper) {
        Sea sea = new Sea(helper, 4);
        sea.yard(SIZE, 60, 60, 0, 0);
        UraniumBlaze blaze = blaze(sea, Metal.URANIUM, -15, 0);
        blaze.targetSelector.removeAllGoals(goal -> true);
        Husk husk = dummy(sea, EntityType.HUSK, 12, 0, 300);
        husk.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
        int[] first = {-1, -1};
        double[] top = {0};
        sea.run(560, tick -> {
            if (tick < 20) return false;
            blaze.setTarget(husk);
            if (first[0] < 0) {
                if (blaze.moves().is(Move.LOOM)) top[0] = Math.max(top[0], sea.offset(blaze).y - YARD);
                if (lost(husk) == 0) return false;
                first[0] = tick;
                helper.assertTrue(lost(husk) > 23 && lost(husk) < 30, "lost " + lost(husk));
                helper.assertTrue(blaze.moves().is(Move.NOVA) && tick - 20 >= UraniumBlaze.CHARGED, "shot after " + (tick - 20));
                helper.assertTrue(top[0] > 1.6 && top[0] < 2.8, "flew " + top[0] + " high");
                helper.assertTrue(blaze.distanceTo(husk) < 15, "shot from " + blaze.distanceTo(husk) + " away");
                return false;
            }
            if (lost(husk) < 31) return false;
            DevTest.LOG.info("beams after {} and {} more ticks, {} high", first[0] - 20, tick - first[0], top[0]);
            helper.assertTrue(tick - first[0] >= UraniumBlaze.DRAWN + UraniumBlaze.CHARGED, "shot again after " + (tick - first[0]));
            return true;
        });
    }

    /** Those it kills are gone at once. They leave a stain, and that is good for a piece of coal. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void leavesStains(GameTestHelper helper) {
        Sea sea = new Sea(helper, 5);
        sea.yard(SIZE, 60, 60, 0, 0);
        List<UraniumBlaze> blazes = List.of(blaze(sea, Metal.URANIUM, -6, -10), blaze(sea, Metal.URANIUM, -6, 10));
        for (UraniumBlaze blaze : blazes) blaze.targetSelector.removeAllGoals(goal -> true);
        Villager villager = dummy(sea, EntityType.VILLAGER, 5.5, -9.5, 20);
        ServerPlayer player = sea.player(5.5, YARD, 10.5);
        int[] stage = {0};
        sea.run(460, tick -> {
            if (tick < 70) {
                player.setHealth(20);
                return false;
            }
            if (villager.isAlive()) blazes.get(0).setTarget(villager);
            if (player.isAlive()) blazes.get(1).setTarget(player);
            for (LivingEntity victim : List.of(villager, player)) if (victim.isDeadOrDying()) helper.assertTrue(victim.isRemoved(), victim + " is still lying around");
            if (!villager.isRemoved() || !player.isRemoved()) return false;
            for (int z : new int[]{-10, 10}) {
                BlockPos at = BlockPos.containing(sea.origin.add(5.5, YARD + 0.1, z + 0.5));
                helper.assertTrue(sea.level.getBlockState(at).is(Content.STAIN), "no stain, but " + sea.level.getBlockState(at));
                if (z > 0) continue;
                sea.level.destroyBlock(at, true);
                AABB near = new AABB(at).inflate(1);
                helper.assertTrue(sea.level.getEntitiesOfClass(ItemEntity.class, near).stream().anyMatch(item -> item.getItem().is(Items.COAL)), "no coal");
            }
            // It cannot stay without the ground below it.
            BlockPos at = BlockPos.containing(sea.origin.add(5.5, YARD + 0.1, 10.5));
            sea.level.setBlockAndUpdate(at.below(), Blocks.AIR.defaultBlockState());
            helper.assertTrue(sea.level.getBlockState(at).isAir(), "the stain floats");
            return true;
        });
    }

    /** A shield takes all of it, once. From behind it is of no use. */
    @GameTest(template = "pad", timeoutTicks = 600)
    public static void breaksShields(GameTestHelper helper) {
        Sea sea = new Sea(helper, 6);
        sea.yard(SIZE, 60, 60, 0, 0);
        List<UraniumBlaze> blazes = List.of(blaze(sea, Metal.URANIUM, -6, -10), blaze(sea, Metal.URANIUM, -6, 10));
        for (UraniumBlaze blaze : blazes) blaze.targetSelector.removeAllGoals(goal -> true);
        List<ServerPlayer> players = List.of(sea.player(5, YARD, -10), sea.player(5, YARD, 10));
        sea.run(560, tick -> {
            for (int i = 0; i < 2; i++) {
                ServerPlayer player = players.get(i);
                UraniumBlaze blaze = blazes.get(i);
                if (tick == 60) player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
                if (tick < 70) {
                    player.setHealth(20);
                    continue;
                }
                if (blaze.moves().is(Move.NOVA) || player.isRemoved()) continue;
                player.lookAt(EntityAnchorArgument.Anchor.EYES, i == 0 ? blaze.getEyePosition() : player.getEyePosition().add(5, 0, 0));
                if (!player.isUsingItem()) player.startUsingItem(InteractionHand.OFF_HAND);
                blaze.setTarget(player);
            }
            if (tick < 70 || !blazes.get(0).moves().is(Move.NOVA) || !players.get(1).isRemoved()) return false;
            ServerPlayer behind = players.get(0);
            helper.assertTrue(behind.getHealth() == 20, "lost " + lost(behind) + " behind a shield");
            helper.assertTrue(behind.getOffhandItem().isEmpty() && !behind.isUsingItem(), "still has " + behind.getOffhandItem());
            helper.assertTrue(behind.getCooldowns().isOnCooldown(Items.SHIELD), "could use another one right away");
            return true;
        });
    }

    /** Badly hurt it goes up, and then everything goes up. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void meltsDown(GameTestHelper helper) {
        Sea sea = new Sea(helper, 7);
        sea.yard(SIZE, 60, 60, 0, 0);
        BlockPos safe = BlockPos.containing(sea.origin.add(4, YARD - 1, 0));
        sea.level.setBlockAndUpdate(safe, Blocks.OBSIDIAN.defaultBlockState());
        UraniumBlaze blaze = blaze(sea, Metal.URANIUM, 0, 0);
        blaze.targetSelector.removeAllGoals(goal -> true);
        ServerPlayer close = sea.player(9, YARD, 0);
        Husk edge = dummy(sea, EntityType.HUSK, 18, 0, 1000);
        edge.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        double[] top = {0};
        int[] gone = {-1, 0};
        Vec3[] middle = {null};
        sea.run(460, tick -> {
            if (tick < 70) {
                close.setHealth(20);
                return false;
            }
            if (tick == 70) {
                helper.assertTrue(!blaze.moves().is(Move.MELTDOWN), "melts down although it is well");
                blaze.setTarget(close);
                blaze.setHealth(blaze.getMaxHealth() * 0.29F);
            }
            if (blaze.isAlive()) {
                top[0] = Math.max(top[0], sea.offset(blaze).y - YARD);
                middle[0] = blaze.position();
                // The blaze floats around as it likes, and how much this one loses depends on how far away it is.
                edge.setPos(blaze.getX() + (blaze.getX() > sea.origin.x ? -18 : 18), edge.getY(), blaze.getZ());
                if (tick > 72) helper.assertTrue(blaze.moves().is(Move.MELTDOWN), "changed its mind: " + blaze.moves().current());
                if (tick == 75) blaze.setHealth(blaze.getMaxHealth());
                helper.assertTrue(close.getHealth() == 20, "hurts before it blows up");
                return false;
            }
            if (gone[0] < 0) {
                gone[0] = tick;
                helper.assertTrue(blaze.isRemoved() && Math.abs(tick - 70 - UraniumBlaze.RISEN - UraniumBlaze.FUSE) < 6, "blew up after " + (tick - 70));
                helper.assertTrue(top[0] > 5.5 && top[0] < 8, "flew " + top[0] + " high");
            }
            if (tick < gone[0] + 45) return false;
            int holes = 0;
            double widest = 0;
            BlockPos under = new BlockPos((int) Math.floor(middle[0].x), (int) Math.floor(sea.origin.y) + YARD - 1, (int) Math.floor(middle[0].z));
            for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(sea.origin).offset(-SIZE, YARD - 1, -SIZE), BlockPos.containing(sea.origin).offset(SIZE, YARD - 1, SIZE))) {
                if (!sea.level.getBlockState(pos).isAir() && !sea.level.getBlockState(pos).is(Blocks.FIRE)) continue;
                holes++;
                widest = Math.max(widest, Math.sqrt(pos.distSqr(under)));
            }
            DevTest.LOG.info("{} holes, up to {} away, the husk lost {}, rose to {}, floated to {}", holes, widest, lost(edge), top[0], middle[0].subtract(sea.origin));
            helper.assertTrue(holes > 330 && holes < 720 && widest > 11 && widest < 16, holes + " holes, up to " + widest + " away");
            helper.assertTrue(sea.level.getBlockState(safe).is(Blocks.OBSIDIAN), "destroyed obsidian");
            helper.assertTrue(close.isDeadOrDying(), "somebody close to it survived with " + close.getHealth());
            helper.assertTrue(lost(edge) > 5 && lost(edge) < 100, "the one at the edge lost " + lost(edge));
            return true;
        });
    }

    /** Whoever kills it in time has nothing to worry about. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void canBeStopped(GameTestHelper helper) {
        Sea sea = new Sea(helper, 8);
        sea.yard(SIZE, 60, 60, 0, 0);
        UraniumBlaze blaze = blaze(sea, Metal.URANIUM, 0, 0);
        sea.run(360, tick -> {
            if (tick == 20) blaze.setHealth(3);
            if (tick == 150) {
                helper.assertTrue(blaze.moves().is(Move.MELTDOWN) && blaze.moves().phase() == 1, "does " + blaze.moves().current());
                blaze.hurt(sea.level.damageSources().magic(), 100);
            }
            helper.assertTrue(sea.level.getEntitiesOfClass(NuclearBlast.class, MetalTests.around(sea)).isEmpty(), "blew up all the same");
            return tick > 300;
        });
    }

    /** The rods come back in jerks, but they all come back. */
    @GameTest(template = "pad", timeoutTicks = 60)
    public static void allRodsComeBack(GameTestHelper helper) {
        for (int rod = 0; rod < UraniumBlaze.RODS; rod++) {
            float before = 0, fastest = 0;
            for (float ticks = 0; ticks <= UraniumBlaze.DRAWN; ticks += 0.5F) {
                float now = UraniumBlaze.drawn(rod, ticks);
                helper.assertTrue(now >= before - 0.0001F && now - before < 0.12F, "rod " + rod + " goes from " + before + " to " + now + " at " + ticks);
                fastest = Math.max(fastest, now - before);
                before = now;
            }
            helper.assertTrue(before == 1 && fastest > 0.03F, "rod " + rod + " only got to " + before + ", at most " + fastest + " at once");
        }
        helper.succeed();
    }
}
