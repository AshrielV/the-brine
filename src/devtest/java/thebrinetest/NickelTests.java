package thebrinetest;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.metal.Arms;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.metal.NickelBlaze;
import io.github.ashrielv.thebrine.metal.NickelFlicker;
import io.github.ashrielv.thebrine.metal.NickelRod;
import io.github.ashrielv.thebrine.metal.Scrap;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static thebrinetest.MetalTests.around;
import static thebrinetest.MetalTests.blaze;
import static thebrinetest.MetalTests.dummy;
import static thebrinetest.MetalTests.flicker;
import static thebrinetest.Sea.YARD;

/** The nickel ones: arms on tethers, shields, things and blocks that fly, and effects that do nothing. */
@GameTestHolder("the_brine_nickel")
@PrefixGameTestTemplate(false)
public final class NickelTests {
    private static final int SIZE = 26;

    private NickelTests() {
    }

    private static double flat(Entity a, Entity b) {
        return a.position().subtract(b.position()).horizontalDistance();
    }

    private static List<NickelRod> rods(Sea sea) {
        List<NickelRod> rods = new ArrayList<>(sea.level.getEntitiesOfClass(NickelRod.class, around(sea).inflate(20), Entity::isAlive));
        rods.sort(Comparator.comparingInt(NickelRod::arm));
        return rods;
    }

    private static List<Scrap> scraps(Sea sea) {
        return sea.level.getEntitiesOfClass(Scrap.class, around(sea).inflate(20), Entity::isAlive);
    }

    private static List<ItemEntity> items(Sea sea) {
        return sea.level.getEntitiesOfClass(ItemEntity.class, around(sea).inflate(20), Entity::isAlive);
    }

    private static Husk heavy(Sea sea, double x, double z, double health) {
        Husk husk = dummy(sea, x, z, health);
        husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        return husk;
    }

    private static BlockPos at(Sea sea, int x, int y, int z) {
        return BlockPos.containing(sea.origin.add(x, YARD + y, z));
    }

    private static ItemEntity lay(Sea sea, ItemStack stack, double x, double z) {
        Vec3 at = sea.origin.add(x, YARD + 0.1, z);
        ItemEntity item = new ItemEntity(sea.level, at.x, at.y, at.z, stack, 0, 0, 0);
        item.setNoPickUpDelay();
        sea.level.addFreshEntity(item);
        return item;
    }

    /** How many of these there are: on the ground, in the ground, and in the air. */
    private static int count(Sea sea, Block block) {
        int count = 0;
        for (ItemEntity item : items(sea)) if (item.getItem().is(block.asItem())) count += item.getItem().getCount();
        for (Scrap scrap : scraps(sea)) if (scrap.state() != Scrap.State.TEARING && (scrap.item().is(block.asItem()) || scrap.item().isEmpty() && scrap.block().is(block))) count++;
        BlockPos middle = at(sea, 0, 0, 0);
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-24, -3, -24), middle.offset(24, 6, 24))) {
            BlockState state = sea.level.getBlockState(pos);
            // Doors are two blocks high.
            if (state.is(block) && !(state.hasProperty(DoorBlock.HALF) && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER)) count++;
        }
        return count;
    }

    // The Flicker

    /** It hits somebody from far away, with both of its rods, and stays there. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void strikesFromAfar(GameTestHelper helper) {
        Sea sea = new Sea(helper, 0);
        sea.yard(SIZE, 60, 60, 0, 0);
        NickelFlicker flicker = flicker(sea, Metal.NICKEL, -9, 0);
        Husk husk = heavy(sea, 8, 0, 500);
        double[] distance = {99, 0};
        int[] arms = {0, 0};
        sea.run(640, tick -> {
            flicker.setTarget(husk);
            distance[0] = Math.min(distance[0], flat(flicker, husk));
            distance[1] = Math.max(distance[1], flat(flicker, husk));
            for (NickelRod rod : rods(sea)) if (rod.state() == NickelRod.State.STRIKING) arms[rod.arm()]++;
            helper.assertTrue(rods(sea).size() <= 2, "too many rods");
            if (tick < 600) return false;
            float dealt = 500 - husk.getHealth();
            DevTest.LOG.info("NICKEL: dealt {} in 30 s from {} to {} blocks away, the arms were striking for {} and {} ticks", dealt, distance[0], distance[1], arms[0], arms[1]);
            helper.assertTrue(dealt >= 45 && dealt <= 110, "dealt " + dealt);
            helper.assertTrue(distance[0] > 9 && distance[1] < 21, "was " + distance[0] + " to " + distance[1] + " blocks away");
            helper.assertTrue(arms[0] > 20 && arms[1] > 20, "strikes with " + arms[0] + " and " + arms[1]);
            helper.assertTrue(flicker.arms().isOut(0) || flicker.arms().isOut(1), "does not know that they are out");
            return true;
        });
    }

    /** Whoever comes close only makes it go away, with its rods still out. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void keepsItsDistance(GameTestHelper helper) {
        Sea sea = new Sea(helper, 1);
        sea.yard(SIZE, 60, 60, 0, 0);
        NickelFlicker flicker = flicker(sea, Metal.NICKEL, 0, 0);
        Husk husk = heavy(sea, 4, 0, 500);
        sea.run(300, tick -> {
            flicker.setTarget(husk);
            if (tick < 100) return false;
            helper.assertTrue(flat(flicker, husk) > 9, "still " + flat(flicker, husk) + " blocks away");
            helper.assertTrue(husk.getHealth() < 500, "has not hit it");
            return true;
        });
    }

    /** Hitting the rods does not hurt it. Enough of that makes it take them back, spin, and send them out again. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void takesThemBack(GameTestHelper helper) {
        Sea sea = new Sea(helper, 2);
        sea.yard(SIZE, 60, 60, 0, 0);
        NickelFlicker flicker = flicker(sea, Metal.NICKEL, -8, 0);
        ServerPlayer player = sea.player(5, YARD, 0);
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        int[] state = {0, 0, -100, 0, 0};
        List<Integer> phases = new ArrayList<>();
        sea.run(860, tick -> {
            player.setHealth(20);
            flicker.setTarget(player);
            helper.assertTrue(flicker.getHealth() == flicker.getMaxHealth(), "got hurt");
            int phase = flicker.moves().is(Move.REACH) ? flicker.moves().phase() : -1;
            if (phases.isEmpty() || phases.getLast() != phase) {
                phases.add(phase);
                if (phase == Arms.TAKE_BACK) state[3] = tick;
                if (phase == Arms.RESET) {
                    helper.assertTrue(rods(sea).isEmpty() && !flicker.arms().isOut(0) && !flicker.arms().isOut(1), "spins without its rods");
                    state[4]++;
                }
            }
            if (state[4] == 0 && tick - state[2] > 14) for (NickelRod rod : rods(sea)) {
                if (rod.state() == NickelRod.State.RETURNING || rod.distanceTo(player) > 3.5) continue;
                player.attack(rod);
                state[0]++;
                state[2] = tick;
                break;
            }
            if (state[4] == 0 || phase != Arms.HOLD || rods(sea).isEmpty()) return false;
            DevTest.LOG.info("NICKEL: {} blows with an iron sword, phases {}", state[0], phases);
            helper.assertTrue(state[0] >= 2 && state[0] <= 4, state[0] + " blows");
            int back = phases.lastIndexOf(Arms.TAKE_BACK);
            helper.assertTrue(phases.get(back + 1) == Arms.RESET, "phases " + phases);
            return true;
        });
    }

    /** Somebody with a shield is hit from two opposite sides at the same time, whichever way they turn. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void getsAroundShields(GameTestHelper helper) {
        Sea sea = new Sea(helper, 3);
        sea.yard(SIZE, 60, 60, 0, 0);
        NickelFlicker flicker = flicker(sea, Metal.NICKEL, -8, 0);
        ServerPlayer player = sea.player(6, YARD, 0);
        player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        player.getInventory().armor.clear();
        List<Double> apart = new ArrayList<>();
        int[] alone = {0};
        boolean[] was = {false, false};
        sea.run(860, tick -> {
            player.setHealth(20);
            flicker.setTarget(player);
            player.getOffhandItem().setDamageValue(0);
            player.getCooldowns().removeCooldown(Items.SHIELD);
            player.lookAt(EntityAnchorArgument.Anchor.EYES, flicker.getEyePosition());
            if (!player.isUsingItem()) player.startUsingItem(InteractionHand.OFF_HAND);
            if (tick < 80) return false;
            List<NickelRod> rods = rods(sea);
            boolean[] strikes = {false, false};
            for (NickelRod rod : rods) strikes[rod.arm()] = rod.state() == NickelRod.State.STRIKING;
            if (strikes[0] && !was[0] || strikes[1] && !was[1]) {
                if (rods.size() == 2 && strikes[0] && strikes[1]) {
                    Vec3 a = rods.get(0).position().subtract(player.position()).multiply(1, 0, 1).normalize(), b = rods.get(1).position().subtract(player.position()).multiply(1, 0, 1).normalize();
                    apart.add(Math.toDegrees(Math.acos(Mth.clamp(a.dot(b), -1, 1))));
                } else alone[0]++;
            }
            was[0] = strikes[0];
            was[1] = strikes[1];
            if (apart.size() < 6) return false;
            DevTest.LOG.info("NICKEL: dealt {} to somebody behind a shield, strikes {} degrees apart, {} by one of them alone", sea.damage(flicker, player), apart, alone[0]);
            helper.assertTrue(apart.stream().allMatch(angle -> angle > 130), "not from opposite sides: " + apart);
            helper.assertTrue(alone[0] <= 1, alone[0] + " times by one of them alone");
            helper.assertTrue(sea.damage(flicker, player) >= 12, "dealt " + sea.damage(flicker, player));
            return true;
        });
    }

    /** The tethers do not go through walls. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void wallsCutTethers(GameTestHelper helper) {
        Sea sea = new Sea(helper, 4);
        sea.yard(SIZE, 60, 60, 0, 0);
        NickelFlicker flicker = flicker(sea, Metal.NICKEL, -8, 0);
        flicker.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        Husk husk = heavy(sea, 6, 0, 500);
        int[] built = {-1, 0};
        sea.run(460, tick -> {
            flicker.setTarget(husk);
            if (built[0] < 0) {
                if (rods(sea).size() < 2 || rods(sea).stream().anyMatch(rod -> rod.distanceTo(husk) > 4)) return false;
                for (BlockPos pos : BlockPos.betweenClosed(at(sea, -2, 0, -20), at(sea, -2, 12, 20))) sea.level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2 | 16);
                built[0] = tick;
                return false;
            }
            if (tick == built[0] + 60) {
                helper.assertTrue(rods(sea).isEmpty() && !flicker.arms().isOut(0) && !flicker.arms().isOut(1), "still reaches through the wall");
                built[1] = (int) husk.getHealth();
            }
            if (tick < built[0] + 160) return false;
            helper.assertTrue((int) husk.getHealth() == built[1], "hits somebody behind a wall");
            return true;
        });
    }

    /** Its rods do not hurt its friends, and its friends cannot hurt them. Without it, they are gone. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void rodsBelongToIt(GameTestHelper helper) {
        Sea sea = new Sea(helper, 5);
        sea.yard(SIZE, 60, 60, 0, 0);
        ServerPlayer owner = sea.player(-7, YARD, 4);
        NickelFlicker flicker = MetalTests.tame(sea, owner, flicker(sea, Metal.NICKEL, -8, 0));
        owner.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        Husk husk = heavy(sea, 5, 0, 500);
        int[] gone = {-1};
        sea.run(400, tick -> {
            if (gone[0] >= 0) {
                if (tick < gone[0] + 5) return false;
                helper.assertTrue(rods(sea).isEmpty(), "its rods are still there");
                return true;
            }
            flicker.setTarget(husk);
            if (tick < 100 || rods(sea).size() < 2) return false;
            NickelRod rod = rods(sea).get(0);
            helper.assertTrue(!rod.hurt(sea.level.damageSources().playerAttack(owner), 20), "its owner can hit its rods");
            helper.assertTrue(rod.hurt(sea.level.damageSources().mobAttack(husk), 1), "nobody can hit its rods");
            helper.assertTrue(owner.getHealth() == 20, "hurts its owner");
            flicker.discard();
            gone[0] = tick;
            return false;
        });
    }

    // Effects

    private static void splash(Sea sea, net.minecraft.core.Holder<Potion> potion, Entity target) {
        ThrownPotion thrown = new ThrownPotion(sea.level, target.getX(), target.getY() + 3, target.getZ());
        ItemStack stack = new ItemStack(Items.SPLASH_POTION);
        stack.set(DataComponents.POTION_CONTENTS, new PotionContents(potion));
        thrown.setItem(stack);
        thrown.setDeltaMovement(0, -0.6, 0);
        sea.level.addFreshEntity(thrown);
    }

    /** Neither kind of potion, nor an arrow, nor a cloud, nor a command does anything but make it shine and ping. */
    @GameTest(template = "pad", timeoutTicks = 800)
    public static void shrugsOffEffects(GameTestHelper helper) {
        Sea sea = new Sea(helper, 6);
        sea.yard(SIZE, 60, 60, 0, 0);
        List<Mob> both = List.of(sea.still(Content.flicker(Metal.NICKEL), -6, YARD, 0), sea.still(Content.blaze(Metal.NICKEL), 6, YARD, 0));
        int[] pings = {0, 0};
        Consumer<PlayLevelSoundEvent.AtPosition> listener = event -> {
            if (event.getSound() == null || !event.getSound().is(Content.NICKEL_PING.getId()) || event.getLevel() != sea.level) return;
            for (int i = 0; i < 2; i++) if (event.getPosition().distanceToSqr(both.get(i).position()) < 4) pings[i]++;
        };
        NeoForge.EVENT_BUS.addListener(listener);
        int[][] seen = new int[6][];
        sea.run(790, tick -> {
            for (Mob mob : both) {
                helper.assertTrue(mob.getActiveEffects().isEmpty(), "has an effect: " + mob.getActiveEffects());
                helper.assertTrue(mob.getHealth() == mob.getMaxHealth() || tick > 370 && tick < 450, "got hurt");
                if (tick == 10) splash(sea, Potions.POISON, mob);
                if (tick == 100) splash(sea, Potions.STRONG_HARMING, mob);
                if (tick == 190) helper.assertTrue(!mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 100)), "got faster");
                if (tick == 280) mob.forceAddEffect(new MobEffectInstance(MobEffects.GLOWING, 100), null);
                if (tick == 370) {
                    Arrow arrow = new Arrow(sea.level, mob.getX() - 2, mob.getY() + 1, mob.getZ(), new ItemStack(Items.ARROW), null);
                    arrow.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100));
                    arrow.shoot(1, 0, 0, 1.5F, 0);
                    sea.level.addFreshEntity(arrow);
                }
                if (tick == 440) mob.setHealth(mob.getMaxHealth());
                if (tick == 460) {
                    AreaEffectCloud cloud = new AreaEffectCloud(sea.level, mob.getX(), mob.getY(), mob.getZ());
                    cloud.setPotionContents(new PotionContents(Potions.POISON));
                    cloud.setRadius(2);
                    cloud.setDuration(240);
                    sea.level.addFreshEntity(cloud);
                }
                // And somebody who does not give up.
                if (tick >= 460 && tick < 700) mob.addEffect(new MobEffectInstance(MobEffects.POISON, 100));
            }
            if (tick % 90 == 9 && tick / 90 < 6) seen[tick / 90] = pings.clone();
            if (tick < 720) return false;
            NeoForge.EVENT_BUS.unregister(listener);
            DevTest.LOG.info("NICKEL: pings after nothing, poison, harming, addEffect, forceAddEffect and an arrow {}, after a cloud {}", java.util.Arrays.deepToString(seen), pings);
            for (int i = 0; i < 2; i++) {
                for (int step = 0; step < 6; step++) helper.assertTrue(seen[step][i] == step, "pings " + java.util.Arrays.deepToString(seen));
                // Only every few seconds while that never stops.
                helper.assertTrue(pings[i] >= 7 && pings[i] <= 9, pings[i] + " pings in the end");
            }
            return true;
        });
    }

    /** What it had from before it bathed is gone as well. */
    @GameTest(template = "pad", timeoutTicks = 100)
    public static void forgetsOldEffects(GameTestHelper helper) {
        Sea sea = new Sea(helper, 7);
        sea.yard(SIZE, 60, 60, 0, 0);
        List<LivingEntity> both = List.of(flicker(sea, Metal.NICKEL, -3, 0), blaze(sea, Metal.NICKEL, 3, 0));
        for (LivingEntity mob : both) CopperTests.edit(mob, tag -> {
            net.minecraft.nbt.ListTag effects = new net.minecraft.nbt.ListTag();
            effects.add(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 1000, 1).save());
            tag.put("active_effects", effects);
        });
        for (LivingEntity mob : both) helper.assertTrue(!mob.getActiveEffects().isEmpty(), "the test does not work");
        sea.run(60, tick -> {
            if (tick < 5) return false;
            for (LivingEntity mob : both) helper.assertTrue(mob.getActiveEffects().isEmpty(), "still slow");
            return true;
        });
    }

    // The blaze

    /** It picks up a sword, circles it around, puts it above its head, and shoots it. It hits as hard as a sword does, and lies there again. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void throwsThings(GameTestHelper helper) {
        Sea sea = new Sea(helper, 8);
        sea.yard(SIZE, 60, 60, 0, 0);
        NickelBlaze blaze = blaze(sea, Metal.NICKEL, -4, 0);
        Husk husk = heavy(sea, 5, 0, 500);
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.setDamageValue(77);
        lay(sea, sword, -4, 4);
        lay(sea, new ItemStack(Items.GOLDEN_SWORD), -4, -4);
        lay(sea, new ItemStack(Items.STICK, 5), -3, -4);
        List<Scrap.State> states = new ArrayList<>();
        MetalTests.Blows blows = new MetalTests.Blows();
        sea.run(660, tick -> {
            blaze.setTarget(husk);
            blows.check(husk, tick);
            List<Scrap> scraps = scraps(sea);
            for (Scrap scrap : scraps) {
                helper.assertTrue(scrap.item().is(Items.IRON_SWORD), "took " + scrap.item() + scrap.block());
                if (states.isEmpty() || states.getLast() != scrap.state()) states.add(scrap.state());
                if (scrap.state() == Scrap.State.RAISED && blaze.moves().phase() == NickelBlaze.RING)
                    helper.assertTrue(scrap.getY() > blaze.getY() + blaze.getBbHeight() && flat(scrap, blaze) < 0.8, "holds it at " + scrap.position().subtract(blaze.position()));
            }
            int swords = scraps.size() + (int) items(sea).stream().filter(item -> item.getItem().is(Items.IRON_SWORD)).count();
            helper.assertTrue(swords == 1, swords + " swords");
            if (blows.amounts.size() < 3) return false;
            DevTest.LOG.info("NICKEL: a sword hit for {} at {}, states {}", blows.amounts, blows.ticks, states);
            helper.assertTrue(blows.amounts.stream().allMatch(amount -> Math.abs(amount - 6 * armor(husk)) < 0.3), "hit for " + blows.amounts);
            helper.assertTrue(states.subList(0, 4).equals(List.of(Scrap.State.PULLED, Scrap.State.ORBITING, Scrap.State.RAISED, Scrap.State.THROWN)), "went through " + states);
            helper.assertTrue(items(sea).stream().filter(item -> !item.getItem().is(Items.IRON_SWORD)).mapToInt(item -> item.getItem().getCount()).sum() == 6, "took something that is not magnetic");
            for (ItemEntity item : items(sea)) if (item.getItem().is(Items.IRON_SWORD)) helper.assertTrue(item.getItem().getDamageValue() == 77, "it is another sword");
            return true;
        });
    }

    /** What the armor of a husk leaves of a blow of 6. */
    private static float armor(LivingEntity victim) {
        return net.minecraft.world.damagesource.CombatRules.getDamageAfterAbsorb(victim, 6, victim.level().damageSources().generic(), victim.getArmorValue(), (float) victim.getAttributeValue(Attributes.ARMOR_TOUGHNESS)) / 6;
    }

    /** Watches what is thrown: from where it came, and what is there once it has come down. */
    private static final class Landings {
        /** Where it was when it was thrown, and where it was last. */
        private final Map<Scrap, Vec3[]> flying = new HashMap<>();
        /** How far past somebody each of them came down, along the way that it flew. Less than 0 is in front of them. */
        final List<Double> past = new ArrayList<>();
        final List<BlockPos> places = new ArrayList<>();
        int items;

        void check(Sea sea, Entity target) {
            for (Scrap scrap : scraps(sea)) if (scrap.state() == Scrap.State.THROWN) this.flying.computeIfAbsent(scrap, key -> new Vec3[]{scrap.position(), null})[1] = scrap.position();
            this.flying.entrySet().removeIf(entry -> {
                if (entry.getKey().isAlive()) return false;
                Vec3 way = target.position().subtract(entry.getValue()[0]).multiply(1, 0, 1).normalize();
                Block block = entry.getKey().block().isAir() ? Block.byItem(entry.getKey().item().getItem()) : entry.getKey().block().getBlock();
                BlockPos near = BlockPos.containing(entry.getValue()[1]), at = null;
                for (BlockPos pos : BlockPos.betweenClosed(near.offset(-2, -2, -2), near.offset(2, 2, 2))) {
                    if (sea.level.getBlockState(pos).is(block) && !this.places.contains(pos) && (at == null || pos.distSqr(near) < at.distSqr(near))) at = pos.immutable();
                }
                if (at == null) this.items++;
                else {
                    this.places.add(at);
                    this.past.add(Vec3.atBottomCenterOf(at).subtract(target.position()).dot(way));
                }
                return true;
            });
        }
    }

    /** It tears whole blocks out of the ground. Hard ones hit harder. They go through somebody and are put on the ground behind them, and nothing that is not magnetic is touched. */
    @GameTest(template = "pad", timeoutTicks = 1100)
    public static void throwsBlocks(GameTestHelper helper) {
        Sea sea = new Sea(helper, 9);
        sea.yard(SIZE, 60, 60, 0, 0);
        NickelBlaze blaze = blaze(sea, Metal.NICKEL, -4, 0);
        Husk husk = heavy(sea, 6, 0, 500);
        for (int i = 0; i < 3; i++) {
            sea.level.setBlock(at(sea, -6 + i, -1, 3), Blocks.IRON_BLOCK.defaultBlockState(), 3);
            sea.level.setBlock(at(sea, -6 + i, -1, -3), Blocks.BASALT.defaultBlockState(), 3);
        }
        sea.level.setBlock(at(sea, -2, -2, 0), Blocks.IRON_BLOCK.defaultBlockState(), 3);
        sea.level.setBlock(at(sea, -3, 0, 5), Blocks.GOLD_BLOCK.defaultBlockState(), 3);
        MetalTests.Blows blows = new MetalTests.Blows();
        Landings landings = new Landings();
        int[] most = {0, 0};
        sea.run(1000, tick -> {
            blaze.setTarget(husk);
            blows.check(husk, tick);
            landings.check(sea, husk);
            int coming = (int) scraps(sea).stream().filter(scrap -> scrap.state() == Scrap.State.TEARING || scrap.state() == Scrap.State.PULLED).count();
            most[0] = Math.max(most[0], coming);
            if (blaze.moves().is(Move.HEAVE) && blaze.moves().phase() < NickelBlaze.THROWN) most[1] = Math.max(most[1], coming);
            if (tick % 20 == 0) {
                helper.assertTrue(count(sea, Blocks.IRON_BLOCK) == 4, count(sea, Blocks.IRON_BLOCK) + " blocks of iron");
                helper.assertTrue(count(sea, Blocks.BASALT) == 3, count(sea, Blocks.BASALT) + " basalt");
                helper.assertTrue(sea.level.getBlockState(at(sea, -2, -2, 0)).is(Blocks.IRON_BLOCK), "took one that is all covered");
            }
            if (landings.past.size() + landings.items < 6) return false;
            DevTest.LOG.info("NICKEL: blocks hit for {} at {}, landed {} blocks behind the target at {}, {} as items, up to {} on their way at once, {} while it was about to throw one", blows.amounts, blows.ticks, landings.past, landings.places, landings.items, most[0], most[1]);
            float share = armor(husk);
            helper.assertTrue(blows.amounts.size() >= 6 && Math.abs(blows.amounts.get(0) - 8 * share) < 0.4, "iron does not come first: " + blows.amounts);
            for (float amount : blows.amounts) helper.assertTrue(Math.abs(amount - 8 * share) < 0.4 || Math.abs(amount - 3.5 * share) < 0.4, "neither iron nor basalt: " + blows.amounts);
            helper.assertTrue(blows.amounts.stream().filter(amount -> amount > 6).count() >= 3, "not all of the iron: " + blows.amounts);
            helper.assertTrue(landings.items == 0 && items(sea).isEmpty(), landings.items + " of them became items");
            // Later ones may pile up against the first.
            helper.assertTrue(landings.past.get(0) > 2, "the first landed right behind the target: " + landings.past);
            helper.assertTrue(landings.past.stream().allMatch(past -> past > 0.3 && past < 9), "landed " + landings.past + " behind the target");
            helper.assertTrue(landings.places.get(0).getY() == at(sea, 0, 0, 0).getY() && landings.places.stream().allMatch(pos -> !sea.level.getBlockState(pos.below()).isAir()), "not on the ground: " + landings.places);
            helper.assertTrue(most[0] > 1 && most[1] > 0, "only one at a time: " + most[0] + " and " + most[1]);
            helper.assertTrue(sea.level.getBlockState(at(sea, -3, 0, 5)).is(Blocks.GOLD_BLOCK), "took gold");
            return true;
        });
    }

    /** One block hits everybody in a row. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void blocksHitAll(GameTestHelper helper) {
        Sea sea = new Sea(helper, 15);
        sea.yard(SIZE, 60, 60, 0, 0);
        NickelBlaze blaze = blaze(sea, Metal.NICKEL, -4, 0);
        blaze.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        Husk first = heavy(sea, 5, 0, 500);
        // Another monster would be its friend, and a player another target.
        Mob second = sea.still(net.minecraft.world.entity.EntityType.VILLAGER, 7, YARD, 0);
        lay(sea, new ItemStack(Items.IRON_BLOCK), -4, 3);
        Landings landings = new Landings();
        sea.run(360, tick -> {
            blaze.setTarget(first);
            landings.check(sea, first);
            if (landings.past.size() + landings.items < 1) return false;
            DevTest.LOG.info("NICKEL: one block did {} and {}, landed {} behind the first", 500 - first.getHealth(), 20 - second.getHealth(), landings.past);
            helper.assertTrue(Math.abs(500 - first.getHealth() - 8 * armor(first)) < 0.4, "hit the first for " + (500 - first.getHealth()));
            helper.assertTrue(Math.abs(20 - second.getHealth() - 8) < 0.4, "hit the second for " + (20 - second.getHealth()));
            helper.assertTrue(landings.items == 0, "one that was an item is not put on the ground");
            return true;
        });
    }

    /** A shield stops a block. It comes down in front of it. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void shieldsStopBlocks(GameTestHelper helper) {
        Sea sea = new Sea(helper, 16);
        sea.yard(SIZE, 60, 60, 0, 0);
        NickelBlaze blaze = blaze(sea, Metal.NICKEL, -4, 0);
        ServerPlayer player = sea.player(6, YARD, 0);
        player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        // Players cannot be hurt in their first three seconds, so that would prove nothing.
        blaze.setNoAi(true);
        sea.level.setBlock(at(sea, -4, -1, 3), Blocks.IRON_BLOCK.defaultBlockState(), 3);
        Landings landings = new Landings();
        sea.run(360, tick -> {
            if (tick < 70) return false;
            blaze.setNoAi(false);
            blaze.setTarget(player);
            player.lookAt(EntityAnchorArgument.Anchor.EYES, blaze.getEyePosition());
            if (!player.isUsingItem()) player.startUsingItem(InteractionHand.OFF_HAND);
            landings.check(sea, player);
            if (landings.past.size() + landings.items < 1) return false;
            DevTest.LOG.info("NICKEL: a block that hit a shield landed {} behind it", landings.past);
            helper.assertTrue(player.getHealth() == 20, "hurts somebody behind a shield");
            helper.assertTrue(landings.items == 0 && landings.past.get(0) < 0, "went through a shield: " + landings.past);
            return true;
        });
    }

    /** With a wall behind somebody, blocks end up at the foot of it. Lanterns that hung somewhere stand there, and doors are whole. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void placesAllKinds(GameTestHelper helper) {
        Sea sea = new Sea(helper, 17);
        sea.yard(SIZE, 60, 60, 0, 0);
        NickelBlaze blaze = blaze(sea, Metal.NICKEL, -4, 0);
        blaze.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        Husk husk = heavy(sea, 5, 0, 900);
        for (BlockPos pos : BlockPos.betweenClosed(at(sea, 8, 0, -12), at(sea, 8, 9, 12))) sea.level.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
        sea.level.setBlock(at(sea, -6, 3, -4), Blocks.STONE.defaultBlockState(), 3);
        sea.level.setBlock(at(sea, -6, 2, -4), Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true), 3);
        BlockPos door = at(sea, -4, 0, 4);
        sea.level.setBlock(door, Blocks.IRON_DOOR.defaultBlockState(), 2 | 16);
        sea.level.setBlock(door.above(), Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 2 | 16);
        lay(sea, new ItemStack(Items.RAIL, 2), -6, 2);
        List<Block> kinds = List.of(Blocks.LANTERN, Blocks.IRON_DOOR, Blocks.RAIL);
        Landings landings = new Landings();
        sea.run(860, tick -> {
            blaze.setTarget(husk);
            landings.check(sea, husk);
            if (landings.past.size() + landings.items < 4) return false;
            DevTest.LOG.info("NICKEL: landed {} behind the target in front of a wall, as {}, {} as items", landings.past, landings.places.stream().map(sea.level::getBlockState).toList(), landings.items);
            helper.assertTrue(landings.items == 0 && items(sea).isEmpty(), landings.items + " of them became items");
            for (Block kind : kinds) helper.assertTrue(landings.places.stream().anyMatch(pos -> sea.level.getBlockState(pos).is(kind)), "there is no " + kind);
            for (BlockPos pos : landings.places) {
                BlockState state = sea.level.getBlockState(pos);
                helper.assertTrue(pos.getX() < at(sea, 8, 0, 0).getX() && pos.getX() >= at(sea, 5, 0, 0).getX(), "not in front of the wall: " + pos);
                if (state.is(Blocks.LANTERN)) helper.assertTrue(!state.getValue(net.minecraft.world.level.block.LanternBlock.HANGING), "a lantern hangs from nothing");
            }
            helper.assertTrue(count(sea, Blocks.IRON_DOOR) == 1 && sea.level.getBlockState(door).isAir(), count(sea, Blocks.IRON_DOOR) + " doors");
            for (BlockPos pos : landings.places) if (sea.level.getBlockState(pos).is(Blocks.IRON_DOOR)) {
                BlockPos lower = sea.level.getBlockState(pos).getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
                helper.assertTrue(sea.level.getBlockState(lower).is(Blocks.IRON_DOOR) && sea.level.getBlockState(lower.above()).is(Blocks.IRON_DOOR), "half a door");
            }
            return true;
        });
    }

    /** Without anything magnetic that it may take it fights like the Flicker, with three arms, and never throws anything of its own. Once there is something, it takes them back and throws that. */
    @GameTest(template = "pad", timeoutTicks = 1100)
    public static void hasThreeArms(GameTestHelper helper) {
        Sea sea = new Sea(helper, 10);
        sea.yard(SIZE, 60, 60, 0, 0);
        NickelBlaze blaze = blaze(sea, Metal.NICKEL, -7, 0);
        Husk husk = heavy(sea, 5, 0, 500);
        boolean[] may = {false};
        Consumer<EntityMobGriefingEvent> tame = event -> {
            if (event.getEntity() == blaze) event.setCanGrief(may[0]);
        };
        NeoForge.EVENT_BUS.addListener(tame);
        MetalTests.Blows blows = new MetalTests.Blows();
        int[] arms = {0, 0, 0}, most = {0, 0, 0};
        List<Integer> phases = new ArrayList<>();
        ItemEntity[] sword = {null};
        sea.run(1060, tick -> {
            blaze.setTarget(husk);
            blows.check(husk, tick);
            if (tick == 5) {
                sword[0] = lay(sea, new ItemStack(Items.IRON_SWORD), -7, 3);
                sea.level.setBlock(at(sea, -7, 0, -3), Blocks.LANTERN.defaultBlockState(), 3);
            }
            most[0] = Math.max(most[0], rods(sea).size());
            for (NickelRod rod : rods(sea)) if (rod.state() == NickelRod.State.STRIKING) arms[rod.arm()]++;
            if (tick < 600) {
                helper.assertTrue(scraps(sea).isEmpty(), "threw something");
                return false;
            }
            if (tick == 600) {
                DevTest.LOG.info("NICKEL: three arms hit for {}, were striking for {} ticks, up to {} at once, {} blocks away", blows.amounts, arms, most[0], flat(blaze, husk));
                helper.assertTrue(most[0] == 3, "had " + most[0] + " arms out");
                helper.assertTrue(arms[0] > 15 && arms[1] > 15 && arms[2] > 15, "strikes with " + java.util.Arrays.toString(arms));
                helper.assertTrue(blows.amounts.stream().allMatch(amount -> Math.abs(amount - 3 * armor(husk)) < 0.2), "hit for " + blows.amounts);
                helper.assertTrue(blows.amounts.size() >= 20, "only " + blows.amounts.size() + " hits");
                helper.assertTrue(sword[0].isAlive() && sea.level.getBlockState(at(sea, -7, 0, -3)).is(Blocks.LANTERN), "took something");
                // Now it may, and there is something close to it.
                may[0] = true;
                Vec3 at = blaze.position().subtract(sea.origin);
                lay(sea, new ItemStack(Items.IRON_AXE), at.x, at.z + 2);
                return false;
            }
            int phase = blaze.moves().is(Move.REACH) ? blaze.moves().phase() : blaze.moves().is(Move.HEAVE) ? 10 : -1;
            if (phases.isEmpty() || phases.getLast() != phase) phases.add(phase);
            if (!blaze.moves().is(Move.HEAVE)) return false;
            NeoForge.EVENT_BUS.unregister(tame);
            DevTest.LOG.info("NICKEL: took {} ticks from its arms to a throw, phases {}", tick - 600, phases);
            helper.assertTrue(rods(sea).isEmpty() && !blaze.arms().isOut(0) && !blaze.arms().isOut(1) && !blaze.arms().isOut(2), "throws with its arms out");
            helper.assertTrue(tick < 760, "took " + (tick - 600) + " ticks");
            return true;
        });
    }

    /** Its three arms come from all around as well if somebody has a shield, and it takes them back after enough blows. */
    @GameTest(template = "pad", timeoutTicks = 1300)
    public static void blazeArmsGetAroundShields(GameTestHelper helper) {
        Sea sea = new Sea(helper, 18);
        sea.yard(SIZE, 60, 60, 0, 0);
        NickelBlaze blaze = blaze(sea, Metal.NICKEL, -7, 0);
        ServerPlayer player = sea.player(6, YARD, 0);
        player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        int[] state = {0, 0, 0, -1};
        boolean[] was = {false};
        sea.run(1260, tick -> {
            player.setHealth(20);
            blaze.setTarget(player);
            player.getOffhandItem().setDamageValue(0);
            player.getCooldowns().removeCooldown(Items.SHIELD);
            player.lookAt(EntityAnchorArgument.Anchor.EYES, blaze.getEyePosition());
            if (!player.isUsingItem()) player.startUsingItem(InteractionHand.OFF_HAND);
            List<NickelRod> rods = rods(sea), striking = rods.stream().filter(rod -> rod.state() == NickelRod.State.STRIKING).toList();
            if (state[3] < 0) {
                if (!striking.isEmpty() && !was[0]) {
                    int behind = 0;
                    for (NickelRod rod : striking) if (rod.position().subtract(player.position()).dot(player.getLookAngle()) < 0) behind++;
                    if (striking.size() == 3 && behind >= 1 && behind < 3) state[0]++;
                    else state[1]++;
                }
                was[0] = !striking.isEmpty();
                if (state[0] < 5) return false;
                DevTest.LOG.info("NICKEL: three arms struck {} times together and {} times otherwise, dealt {} to somebody behind a shield", state[0], state[1], sea.damage(blaze, player));
                helper.assertTrue(state[1] <= 1, state[1] + " times not from all sides");
                helper.assertTrue(sea.damage(blaze, player) >= 20, "dealt " + sea.damage(blaze, player));
                state[3] = tick;
                return false;
            }
            if (state[2] < 2) {
                // 14 in all is enough, 7 is not.
                List<NickelRod> open = rods.stream().filter(rod -> rod.state() != NickelRod.State.RETURNING).toList();
                if (blaze.moves().phase() != Arms.HOLD || open.isEmpty() || tick < state[3] + 10) return false;
                open.get(0).hurt(sea.level.damageSources().playerAttack(player), 7);
                state[2]++;
                state[3] = tick;
                return false;
            }
            helper.assertTrue(blaze.getHealth() == blaze.getMaxHealth(), "got hurt");
            helper.assertTrue(tick < state[3] + 100, "does not spin");
            return blaze.moves().is(Move.REACH) && blaze.moves().phase() == Arms.RESET && rods.isEmpty();
        });
    }

    /** After a fight blocks go back to where they were, and things fall to the ground. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void putsBlocksBack(GameTestHelper helper) {
        Sea sea = new Sea(helper, 11);
        sea.yard(SIZE, 60, 60, 0, 0);
        NickelBlaze blaze = blaze(sea, Metal.NICKEL, -4, 0);
        Husk husk = heavy(sea, 5, 0, 500);
        List<BlockPos> places = List.of(at(sea, -6, -1, 3), at(sea, -4, -1, 3), at(sea, -4, 0, -3));
        sea.level.setBlock(places.get(0), Blocks.IRON_BLOCK.defaultBlockState(), 3);
        sea.level.setBlock(places.get(1), Blocks.IRON_ORE.defaultBlockState(), 3);
        sea.level.setBlock(places.get(2), Blocks.LANTERN.defaultBlockState(), 3);
        lay(sea, new ItemStack(Items.CROSSBOW), -7, 0);
        int[] state = {-1, 0};
        sea.run(660, tick -> {
            if (state[0] < 0) {
                blaze.setTarget(husk);
                long held = scraps(sea).stream().filter(scrap -> scrap.state() == Scrap.State.ORBITING).count();
                state[1] = Math.max(state[1], (int) held);
                // Before it can throw anything.
                if (held < 1 || !blaze.moves().is(Move.HEAVE)) return false;
                husk.discard();
                blaze.setTarget(null);
                state[0] = tick;
                return false;
            }
            if (tick < state[0] + 200) return false;
            for (int i = 0; i < 3; i++) helper.assertTrue(!sea.level.getBlockState(places.get(i)).isAir(), "left a hole at " + i);
            helper.assertTrue(scraps(sea).isEmpty(), "still holds " + scraps(sea).size());
            helper.assertTrue(items(sea).size() == 1 && items(sea).get(0).getItem().is(Items.CROSSBOW), "on the ground: " + items(sea).stream().map(item -> item.getItem().toString()).toList());
            return true;
        });
    }

    /** What it holds when it dies falls down. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void dropsWhatItHolds(GameTestHelper helper) {
        Sea sea = new Sea(helper, 12);
        sea.yard(SIZE, 60, 60, 0, 0);
        NickelBlaze blaze = blaze(sea, Metal.NICKEL, -4, 0);
        Husk husk = heavy(sea, 5, 0, 500);
        lay(sea, new ItemStack(Items.IRON_INGOT, 3), -4, 4);
        sea.level.setBlock(at(sea, -4, -1, 3), Blocks.IRON_BLOCK.defaultBlockState(), 3);
        int[] dead = {-1};
        sea.run(460, tick -> {
            if (blaze.isAlive()) {
                blaze.setTarget(husk);
                if (scraps(sea).stream().filter(scrap -> scrap.state() == Scrap.State.ORBITING || scrap.state() == Scrap.State.RAISED).count() < 3) return false;
                blaze.hurt(sea.level.damageSources().genericKill(), 1000);
                dead[0] = tick;
                return false;
            }
            if (tick < dead[0] + 60) return false;
            helper.assertTrue(scraps(sea).isEmpty(), "still in the air: " + scraps(sea).size());
            int ingots = items(sea).stream().filter(item -> item.getItem().is(Items.IRON_INGOT)).mapToInt(item -> item.getItem().getCount()).sum();
            helper.assertTrue(ingots == 3 && count(sea, Blocks.IRON_BLOCK) == 1, ingots + " ingots and " + count(sea, Blocks.IRON_BLOCK) + " blocks");
            return true;
        });
    }

    /** A door comes out as a whole. What has something in it stays where it is, and so do spawners. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void leavesSomeAlone(GameTestHelper helper) {
        Sea sea = new Sea(helper, 13);
        sea.yard(SIZE, 60, 60, 0, 0);
        NickelBlaze blaze = blaze(sea, Metal.NICKEL, -4, 0);
        Husk husk = heavy(sea, 5, 0, 500);
        BlockPos door = at(sea, -4, 0, 4), spawner = at(sea, -6, 0, -3), full = at(sea, -4, 0, -4), empty = at(sea, -2, 0, -4);
        sea.level.setBlock(door, Blocks.IRON_DOOR.defaultBlockState(), 2 | 16);
        sea.level.setBlock(door.above(), Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 2 | 16);
        sea.level.setBlock(spawner, Blocks.SPAWNER.defaultBlockState(), 3);
        sea.level.setBlock(full, Blocks.HOPPER.defaultBlockState(), 3);
        sea.level.setBlock(empty, Blocks.HOPPER.defaultBlockState(), 3);
        ((HopperBlockEntity) sea.level.getBlockEntity(full)).setItem(0, new ItemStack(Items.DIAMOND));
        sea.run(660, tick -> {
            blaze.setTarget(husk);
            husk.setHealth(500);
            if (tick < 400) return false;
            helper.assertTrue(sea.level.getBlockState(spawner).is(Blocks.SPAWNER) && sea.level.getBlockState(full).is(Blocks.HOPPER), "took what it should not");
            helper.assertTrue(sea.level.getBlockState(door).isAir() && sea.level.getBlockState(door.above()).isAir(), "left half a door");
            helper.assertTrue(sea.level.getBlockState(empty).isAir(), "left an empty hopper");
            helper.assertTrue(count(sea, Blocks.IRON_DOOR) == 1 && count(sea, Blocks.HOPPER) == 2, count(sea, Blocks.IRON_DOOR) + " doors and " + count(sea, Blocks.HOPPER) + " hoppers");
            helper.assertTrue(items(sea).stream().noneMatch(item -> item.getItem().is(Items.DIAMOND)), "spilled a hopper");
            return true;
        });
    }

    /** The lists work without Alex's Caves, and what somebody adds to the ones of that mod counts as well. */
    @GameTest(template = "pad", timeoutTicks = 100)
    public static void knowsWhatIsMagnetic(GameTestHelper helper) {
        for (Item item : List.of(Items.IRON_SWORD, Items.NETHERITE_AXE, Items.IRON_INGOT, Items.RAIL, Items.ANVIL, Items.LODESTONE, Items.BASALT, Items.SHIELD, Items.RAW_IRON_BLOCK, Items.HEART_OF_THE_SEA)) {
            helper.assertTrue(new ItemStack(item).is(Content.MAGNETIC_ITEMS), item + " is not magnetic");
        }
        for (Item item : List.of(Items.GOLDEN_SWORD, Items.DIAMOND, Items.COPPER_INGOT)) helper.assertTrue(!new ItemStack(item).is(Content.MAGNETIC_ITEMS), item + " is magnetic");
        for (Block block : List.of(Blocks.IRON_BLOCK, Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE, Blocks.ANCIENT_DEBRIS, Blocks.BASALT, Blocks.POWERED_RAIL, Blocks.CHIPPED_ANVIL, Blocks.CAULDRON)) {
            helper.assertTrue(block.defaultBlockState().is(Content.MAGNETIC_BLOCKS), block + " is not magnetic");
        }
        helper.assertTrue(!Blocks.STONE.defaultBlockState().is(Content.MAGNETIC_BLOCKS), "stone is magnetic");
        helper.succeed();
    }

    /** Somebody may leave in the middle of it. What it had is still there afterwards, and falls down if the blaze does not come back. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void remembersThings(GameTestHelper helper) {
        Sea sea = new Sea(helper, 14);
        sea.yard(SIZE, 60, 60, 0, 0);
        NickelBlaze blaze = blaze(sea, Metal.NICKEL, -4, 0);
        Husk husk = heavy(sea, 5, 0, 500);
        lay(sea, new ItemStack(Items.IRON_AXE), -4, 4);
        boolean[] saved = {false};
        sea.run(460, tick -> {
            if (!saved[0]) {
                blaze.setTarget(husk);
                List<Scrap> held = scraps(sea).stream().filter(scrap -> scrap.state() == Scrap.State.ORBITING || scrap.state() == Scrap.State.RAISED).toList();
                if (held.isEmpty()) return false;
                CompoundTag tag = new CompoundTag();
                helper.assertTrue(held.get(0).save(tag), "is not saved");
                held.get(0).discard();
                blaze.discard();
                Entity again = net.minecraft.world.entity.EntityType.loadEntityRecursive(tag, sea.level, entity -> entity);
                sea.level.addFreshEntity(again);
                saved[0] = true;
                return false;
            }
            if (!scraps(sea).isEmpty()) return false;
            helper.assertTrue(items(sea).size() == 1 && items(sea).get(0).getItem().is(Items.IRON_AXE), "there is " + items(sea).size());
            return true;
        });
    }

    // The guns of Iron's Arms 'n Artifice

    private static final List<String> GUNS = List.of("musket", "six_shooter", "blunderbuss", "flintlock");

    private static ItemStack artifice(String name) {
        return new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("irons_artifice", name)));
    }

    private static boolean skips(GameTestHelper helper) {
        if (net.neoforged.fml.ModList.get().isLoaded("irons_artifice")) return false;
        helper.succeed();
        return true;
    }

    private static int bullets(Sea sea, java.util.Set<Integer> known) {
        for (Entity entity : sea.level.getEntitiesOfClass(Entity.class, around(sea).inflate(40))) {
            if (net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString().equals("irons_artifice:bullet")) known.add(entity.getId());
        }
        return known.size();
    }

    private static int lying(Sea sea, Item item) {
        return items(sea).stream().map(ItemEntity::getItem).filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    /** One gun for each tether. It lets go of one to sweep up bullets, throws nothing meanwhile, uses up every last one of them, and goes back to throwing then. */
    @GameTest(template = "pad", timeoutTicks = 1300)
    public static void slingsGuns(GameTestHelper helper) {
        if (skips(helper)) return;
        Sea sea = new Sea(helper, 19);
        sea.yard(SIZE, 60, 60, 0, 0);
        NickelBlaze blaze = blaze(sea, Metal.NICKEL, -5, 0);
        blaze.setItemSlot(EquipmentSlot.HEAD, artifice("tricorne"));
        Husk husk = heavy(sea, 7, 0, 5000);
        Item bullet = artifice("bullet").getItem();
        for (int i = 0; i < GUNS.size(); i++) lay(sea, artifice(GUNS.get(i)), -6 + i, 4);
        java.util.Set<Integer> shots = new java.util.HashSet<>();
        int[] seen = {0, 0, 0, -1}, first = {-1, 0};
        java.util.function.IntPredicate check = tick -> {
            if (seen[3] < 0) blaze.setTarget(husk);
            bullets(sea, shots);
            List<Scrap> guns = scraps(sea).stream().filter(Scrap::isGun).toList(), ammo = scraps(sea).stream().filter(Scrap::isAmmo).toList();
            long wielded = guns.stream().filter(gun -> gun.state() != Scrap.State.STOWED).count(), coming = ammo.stream().filter(one -> one.state() == Scrap.State.PULLED).count();
            helper.assertTrue(guns.size() <= 3 && wielded + coming <= 3, wielded + " guns and " + coming + " stacks on three tethers");
            boolean loaded = ammo.stream().anyMatch(one -> one.state() == Scrap.State.ORBITING) || guns.stream().anyMatch(gun -> io.github.ashrielv.thebrine.compat.Gunplay.isLoaded(gun.item()));
            if (tick == 60) {
                helper.assertTrue(guns.size() == 3, "holds " + guns.size() + " guns");
                lay(sea, new ItemStack(bullet, 20), -8, -3);
                lay(sea, new ItemStack(bullet, 15), -4, -4);
                lay(sea, new ItemStack(Items.IRON_SWORD), -7, 2);
            }
            if (wielded == 2 && coming == 1) seen[0]++;
            seen[1] = Math.max(seen[1], ammo.stream().mapToInt(one -> one.item().getCount()).sum());
            // It hears of the bullets one tick after they have come.
            first[1] = loaded ? first[1] + 1 : 0;
            if (tick > 70 && first[1] > 3) helper.assertTrue(scraps(sea).stream().allMatch(one -> one.isGun() || one.isAmmo() || one.state() == Scrap.State.LEAVING || one.state() == Scrap.State.THROWN), "grabs things while it has guns");
            if (tick < 120) return false;
            if (loaded && seen[3] < 0) return false;
            if (first[0] < 0) {
                first[0] = tick;
                DevTest.LOG.info("GUNSLINGER: {} bullets until tick {}, dealt {}, swept for {} ticks, had up to {} rounds", shots.size(), tick, 5000 - husk.getHealth(), seen[0], seen[1]);
                helper.assertTrue(seen[0] > 3 && seen[1] >= 15 && seen[1] <= 35, "swept for " + seen[0] + " ticks, had " + seen[1]);
                helper.assertTrue(lying(sea, bullet) == 0 && shots.size() >= 40, shots.size() + " bullets, " + lying(sea, bullet) + " left");
            }
            for (Scrap one : scraps(sea)) if (one.state() == Scrap.State.THROWN) seen[2]++;
            if (seen[2] == 0) return false;
            // Not one gun is lost, and all of them are empty.
            if (seen[3] < 0) {
                seen[3] = tick;
                helper.assertTrue(guns.size() == 3 && wielded == 0, guns.size() + " guns, " + wielded + " on tethers");
                blaze.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                blaze.setTarget(null);
            }
            if (tick < seen[3] + 20) return false;
            for (String gun : GUNS) helper.assertTrue(lying(sea, artifice(gun).getItem()) == 1, gun + " is there " + lying(sea, artifice(gun).getItem()) + " times");
            return true;
        };
        sea.run(1200, tick -> {
            try {
                return check.test(tick);
            } catch (RuntimeException e) {
                DevTest.LOG.info("GUNSLINGER: tick {}: {}", tick, e.getMessage());
                throw e;
            }
        });
    }

    /** No hat, no guns. The tricorne counts as well, and what one leaves behind when it dies is all of them. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void needsTheHat(GameTestHelper helper) {
        if (skips(helper)) return;
        Sea sea = new Sea(helper, 20);
        sea.yard(SIZE, 60, 60, 0, 0);
        NickelBlaze blaze = blaze(sea, Metal.NICKEL, 0, 0);
        blaze.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        for (int i = 0; i < 9; i++) lay(sea, artifice("flintlock"), -4 + i, 4);
        sea.run(400, tick -> {
            long guns = scraps(sea).stream().filter(Scrap::isGun).count();
            if (tick == 100) {
                helper.assertTrue(guns == 0, "takes guns with a helmet on");
                blaze.setItemSlot(EquipmentSlot.HEAD, artifice("tricorne"));
            }
            if (tick == 250) {
                helper.assertTrue(guns == NickelBlaze.FAN, "holds " + guns);
                lay(sea, artifice("bullet").copyWithCount(30), 2, -4);
            }
            if (tick == 300) {
                helper.assertTrue(lying(sea, artifice("bullet").getItem()) == 0, "leaves bullets lying around");
                blaze.kill();
            }
            if (tick < 360) return false;
            int left = items(sea).stream().map(ItemEntity::getItem).filter(item -> item.is(artifice("flintlock").getItem())).mapToInt(ItemStack::getCount).sum();
            helper.assertTrue(left == 9 && guns == 0 && lying(sea, artifice("bullet").getItem()) == 30, left + " on the ground, " + guns + " in the air");
            return true;
        });
    }

    /** Which guns go with which hat. With the other hat on it drops those that do not go with that, and takes others. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void hatsHaveTheirGuns(GameTestHelper helper) {
        if (skips(helper)) return;
        Sea sea = new Sea(helper, 22);
        sea.yard(SIZE, 60, 60, 0, 0);
        NickelBlaze blaze = blaze(sea, Metal.NICKEL, 0, 0);
        Map<String, List<String>> goes = Map.of("cowboy_hat", List.of("arquebus", "blackpowder_revolver", "six_shooter", "clockwork_rifle"), "tricorne", List.of("flintlock", "musket", "blunderbuss", "clockwork_rifle"));
        for (var hat : goes.entrySet()) {
            blaze.setItemSlot(EquipmentSlot.HEAD, artifice(hat.getKey()));
            for (String gun : List.of("arquebus", "blackpowder_revolver", "six_shooter", "clockwork_rifle", "flintlock", "musket", "blunderbuss")) {
                helper.assertTrue(blaze.canWield(artifice(gun)) == hat.getValue().contains(gun), gun + " with a " + hat.getKey());
            }
        }
        blaze.setItemSlot(EquipmentSlot.HEAD, artifice("cowboy_hat"));
        List<String> laid = List.of("musket", "six_shooter", "clockwork_rifle");
        for (int i = 0; i < laid.size(); i++) lay(sea, artifice(laid.get(i)), -1 + i, 4);
        sea.run(300, tick -> {
            java.util.Set<String> held = new java.util.HashSet<>();
            for (Scrap gun : scraps(sea)) held.add(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(gun.item().getItem()).getPath());
            if (tick == 100) {
                helper.assertTrue(held.equals(java.util.Set.of("six_shooter", "clockwork_rifle")), "holds " + held + " with a cowboy hat");
                blaze.setItemSlot(EquipmentSlot.HEAD, artifice("tricorne"));
            }
            if (tick < 200) return false;
            helper.assertTrue(held.equals(java.util.Set.of("musket", "clockwork_rifle")), "holds " + held + " with a tricorne");
            helper.assertTrue(lying(sea, artifice("six_shooter").getItem()) == 1, "the six shooter is gone");
            return true;
        });
    }

    /** Its owner hands it bullets. Those of its owner may stand right in front of it. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void bulletsPassFriends(GameTestHelper helper) {
        if (skips(helper)) return;
        Sea sea = new Sea(helper, 21);
        sea.yard(SIZE, 60, 60, 0, 0);
        ServerPlayer owner = sea.player(-12, YARD, -12);
        NickelBlaze blaze = blaze(sea, Metal.NICKEL, -7, 0);
        NickelFlicker friend = flicker(sea, Metal.NICKEL, 1, 0);
        friend.setNoAi(true);
        for (Mob pet : List.of(blaze, friend)) pet.setData(Content.BOND, new io.github.ashrielv.thebrine.pet.Bond(owner.getUUID(), io.github.ashrielv.thebrine.pet.Bond.Order.STAY, pet.blockPosition(), 0, java.util.Optional.empty()));
        blaze.setItemSlot(EquipmentSlot.HEAD, artifice("cowboy_hat"));
        lay(sea, artifice("arquebus"), -7, 3);
        lay(sea, artifice("six_shooter"), -6, 3);
        Husk husk = heavy(sea, 7, 0, 5000);
        java.util.Set<Integer> shots = new java.util.HashSet<>();
        sea.run(420, tick -> {
            if (tick == 5 || tick == 100) {
                owner.setItemInHand(InteractionHand.MAIN_HAND, artifice("bullet").copyWithCount(40));
                owner.interactOn(blaze, InteractionHand.MAIN_HAND);
                helper.assertTrue(owner.getMainHandItem().isEmpty(), "does not take the bullets");
            }
            blaze.setTarget(husk);
            bullets(sea, shots);
            if (tick < 400) return false;
            DevTest.LOG.info("GUNSLINGER: {} bullets past a friend, dealt {}", shots.size(), 5000 - husk.getHealth());
            helper.assertTrue(shots.size() > 30 && husk.getHealth() < 4950, shots.size() + " bullets, " + husk.getHealth());
            helper.assertTrue(friend.isAlive() && friend.getHealth() == friend.getMaxHealth(), "hits its friend");
            return true;
        });
    }
}
