package thebrinetest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.entity.Flicker;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.compat.GlowingBlood;
import io.github.ashrielv.thebrine.metal.DawnstoneBlaze;
import io.github.ashrielv.thebrine.metal.GoldBlaze;
import io.github.ashrielv.thebrine.metal.GoldFlicker;
import io.github.ashrielv.thebrine.metal.IronBlaze;
import io.github.ashrielv.thebrine.metal.IronFlicker;
import io.github.ashrielv.thebrine.metal.LeadBlaze;
import io.github.ashrielv.thebrine.metal.LeadFlicker;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.MetalBlaze;
import io.github.ashrielv.thebrine.metal.TinMob;
import io.github.ashrielv.thebrine.metal.MetalFlicker;
import io.github.ashrielv.thebrine.metal.MetalMob;
import io.github.ashrielv.thebrine.metal.MoltenGlob;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.metal.SilverBlaze;
import io.github.ashrielv.thebrine.metal.SilverSpike;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static thebrinetest.Sea.YARD;

/** The metal Flickers and blazes in a game without Embers, where they only come from eggs. */
@GameTestHolder("the_brine_metal")
@PrefixGameTestTemplate(false)
public final class MetalTests {
    /** Longer ago than anything that may be left of an earlier test in the same place. */
    private static final int YARD_SIZE = 26;

    private MetalTests() {
    }

    static AABB around(Sea sea) {
        return AABB.ofSize(sea.origin.add(0, YARD, 0), 90, 40, 90);
    }

    @SuppressWarnings("unchecked")
    static <T extends MetalFlicker> T flicker(Sea sea, Metal metal, double x, double z) {
        return (T) sea.add(Content.flicker(metal), x, YARD, z);
    }

    @SuppressWarnings("unchecked")
    static <T extends MetalBlaze> T blaze(Sea sea, Metal metal, double x, double z) {
        return (T) sea.add(Content.blaze(metal), x, YARD + 0.5, z);
    }

    static ItemStack use(ServerPlayer player, Mob mob, Item item) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        player.interactOn(mob, InteractionHand.MAIN_HAND);
        ItemStack left = player.getMainHandItem();
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        return left;
    }

    /** Water shrinks a blaze and puts out what is left, lava wins it over. */
    static <T extends Flicker> T tame(Sea sea, ServerPlayer owner, T flicker) {
        use(owner, flicker, Items.WATER_BUCKET);
        use(owner, flicker, Items.LAVA_BUCKET);
        sea.helper.assertTrue(Bond.of(flicker) != null && !flicker.isDoused(), "not tamed");
        return flicker;
    }

    /** Somebody who can take a lot and stays where they are. */
    static Husk dummy(Sea sea, double x, double z, double health) {
        Husk husk = sea.add(EntityType.HUSK, x, YARD, z);
        husk.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        husk.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(0);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        husk.setHealth((float) health);
        return husk;
    }

    /** Counts blows by the health that is gone, and refills it. */
    static final class Blows {
        final List<Integer> ticks = new ArrayList<>();
        final List<Float> amounts = new ArrayList<>();

        void check(LivingEntity victim, int tick) {
            float lost = victim.getMaxHealth() - victim.getHealth();
            if (lost <= 0) return;
            this.ticks.add(tick);
            this.amounts.add(lost);
            victim.setHealth(victim.getMaxHealth());
        }
    }

    /** Damage that comes from burning does not count in the tests, so nobody here burns. */
    private static void cool(LivingEntity entity) {
        entity.clearFire();
    }

    /** Comes slowly, whirls faster and faster at the same pace, and hits again and again without stopping. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void leadFlickerWhirls(GameTestHelper helper) {
        whirls(helper, 0, false, 5);
    }

    /** Has twice as many arms, so its hits come one after the other. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void leadBlazeWhirls(GameTestHelper helper) {
        whirls(helper, 1, true, 8);
    }

    private static void whirls(GameTestHelper helper, int place, boolean isBlaze, int hits) {
        Sea sea = new Sea(helper, place);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        ServerPlayer player = sea.player(6, YARD, 0);
        Mob mob = isBlaze ? blaze(sea, Metal.LEAD, 0, 0) : flicker(sea, Metal.LEAD, 0, 0);
        Blows blows = new Blows();
        float[] first = {-1};
        double[] fastest = {0};
        Vec3[] last = {mob.position()};
        sea.run(800, tick -> {
            cool(player);
            boolean spinning = ((MetalMob) mob).moves().is(Move.SPIN);
            int before = blows.ticks.size();
            blows.check(player, tick);
            float pace = mob instanceof LeadBlaze blaze ? blaze.spinner().pace() : ((LeadFlicker) mob).spinner().pace();
            if (blows.ticks.size() > before && before == 0) first[0] = pace;
            if (spinning) fastest[0] = Math.max(fastest[0], mob.position().subtract(last[0]).horizontalDistance());
            last[0] = mob.position();
            if (blows.ticks.size() < hits) return false;
            helper.assertTrue(spinning && pace > 0.95F, "stopped whirling, pace " + pace);
            helper.assertTrue(first[0] > 0.1F, "hit before it got going");
            helper.assertTrue(fastest[0] < 0.2, "too fast: " + fastest[0]);
            int apart = blows.ticks.get(hits - 1) - blows.ticks.get(hits - 3);
            DevTest.LOG.info("whirl of the {}: hits at {} for {}, pace at the first {}", isBlaze ? "blaze" : "Flicker", blows.ticks, blows.amounts, first[0]);
            helper.assertTrue(apart <= 26, "too long between hits: " + blows.ticks);
            return true;
        });
    }

    /** From afar it lobs a glob that slows and burns whom it hits. One that misses starts a fire. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void leadFlickerLobs(GameTestHelper helper) {
        Sea sea = new Sea(helper, 2);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        sea.level.getGameRules().getRule(GameRules.RULE_DOFIRETICK).set(true, sea.level.getServer());
        ServerPlayer player = sea.player(13, YARD, 0);
        LeadFlicker flicker = flicker(sea, Metal.LEAD, 0, 0);
        boolean[] hit = {false};
        int[] airborne = {0};
        sea.run(800, tick -> {
            player.setHealth(20);
            var globs = sea.level.getEntitiesOfClass(MoltenGlob.class, around(sea));
            airborne[0] += globs.size();
            if (!hit[0]) {
                if (!player.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)) return false;
                helper.assertTrue(player.isOnFire(), "does not burn");
                helper.assertTrue(airborne[0] >= 15, "not a slow arc: " + airborne[0]);
                hit[0] = true;
                flicker.discard();
                flicker(sea, Metal.LEAD, 0, -8);
                return false;
            }
            cool(player);
            // Steps aside as soon as the next one is on its way.
            if (!globs.isEmpty()) sea.put(player, 13, YARD, 14);
            return BlockPos.betweenClosedStream(around(sea).deflate(0, 18, 0)).anyMatch(pos -> sea.level.getBlockState(pos).is(Blocks.FIRE));
        });
    }

    /** The rod flings its victim far away, or pins it to the wall behind it, off the ground. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void leadBlazePins(GameTestHelper helper) {
        Sea sea = new Sea(helper, 3);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        for (int z = -6; z <= 6; z++) for (int y = 0; y < 6; y++) sea.level.setBlock(BlockPos.containing(sea.origin).offset(15, YARD + y, z), Blocks.STONE.defaultBlockState(), 2);
        Husk victim = dummy(sea, 10.5, 0.5, 100);
        LeadBlaze blaze = blaze(sea, Metal.LEAD, 0, 0.5);
        int[] pinned = {0};
        double[] range = {99, -99};
        sea.run(800, tick -> {
            blaze.setTarget(victim);
            cool(victim);
            if (!victim.hasEffect(Content.PINNED)) {
                if (pinned[0] == 0) return false;
                helper.assertTrue(pinned[0] >= 25, "only pinned for " + pinned[0]);
                DevTest.LOG.info("pinned for {} ticks at {} to {}, lost {}", pinned[0], range[0], range[1], 100 - victim.getHealth());
                helper.assertTrue(range[1] - range[0] < 0.1, "slid from " + range[0] + " to " + range[1]);
                helper.assertTrue(blaze.isSpecial(blaze.activeRod()), "still has its rod");
                return true;
            }
            pinned[0]++;
            Vec3 at = sea.offset(victim);
            helper.assertTrue(at.x > 13.9, "not at the wall but at " + at);
            if (pinned[0] > 2) {
                range[0] = Math.min(range[0], at.y);
                range[1] = Math.max(range[1], at.y);
            }
            return false;
        });
    }

    /** Four damage per flash, and it drifts away from whoever comes close. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void platinumFlickerSnipes(GameTestHelper helper) {
        Sea sea = new Sea(helper, 4);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        ServerPlayer player = sea.player(-16, YARD, 0);
        MetalFlicker flicker = flicker(sea, Metal.PLATINUM, -8, 0);
        Blows blows = new Blows();
        sea.run(800, tick -> {
            blows.check(player, tick);
            if (blows.ticks.size() < 4) return false;
            DevTest.LOG.info("platinum Flicker: {} at {}, now {} blocks away", blows.amounts, blows.ticks, flicker.distanceTo(player));
            helper.assertTrue(blows.amounts.stream().allMatch(amount -> Math.abs(amount - 4) < 0.01), "wrong damage: " + blows.amounts);
            helper.assertTrue(flicker.distanceTo(player) > 12, "stays close: " + flicker.distanceTo(player));
            return true;
        });
    }

    /** One long beam that hits many times. It does not touch any blocks and does not go through them. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void platinumBlazeBeams(GameTestHelper helper) {
        Sea sea = new Sea(helper, 5);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        ServerPlayer player = sea.player(12, YARD, 0);
        MetalBlaze blaze = blaze(sea, Metal.PLATINUM, 0, 0);
        Blows blows = new Blows();
        int[] start = {0};
        sea.run(800, tick -> {
            blows.check(player, tick);
            boolean beaming = blaze.moves().is(Move.BEAM);
            if (beaming && start[0] == 0) start[0] = tick;
            // The first beam is all over the player, the second one meets a wall that was built meanwhile.
            if (start[0] > 0 && !beaming && start[0] < 10000) {
                DevTest.LOG.info("platinum blaze: began at {}, hits at {} for {}", start[0], blows.ticks, blows.amounts);
                helper.assertTrue(blows.ticks.size() >= 7, "only " + blows.ticks.size() + " hits");
                helper.assertTrue(blows.ticks.get(0) - start[0] >= 50, "no time to react: " + (blows.ticks.get(0) - start[0]));
                start[0] = 10000 + tick;
                blows.ticks.clear();
            }
            if (start[0] < 10000) return false;
            if (blaze.moves().is(Move.BEAM) && blaze.moves().phase() == 0 && blaze.moves().ticks() == 20) {
                BlockPos wall = BlockPos.containing(player.position().add(blaze.position().subtract(player.position()).normalize().scale(4)));
                for (BlockPos pos : BlockPos.betweenClosed(wall.offset(-4, -1, -4), wall.offset(0, 6, 4))) sea.level.setBlock(pos, Blocks.GLASS.defaultBlockState(), 2);
            }
            if (!blaze.moves().is(Move.BEAM) || blaze.moves().phase() != 1 || blaze.moves().ticks() < 20) return false;
            helper.assertTrue(blows.ticks.isEmpty(), "shone through a wall");
            return true;
        });
    }

    /** Flees from the player and strengthens the monsters around it, the undead ones with harm. */
    @GameTest(template = "pad", timeoutTicks = 1200)
    public static void goldFlickerHelpsMonsters(GameTestHelper helper) {
        Sea sea = new Sea(helper, 6);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        ServerPlayer player = sea.player(0, YARD, 0);
        GoldFlicker flicker = flicker(sea, Metal.GOLD, 6, 0);
        Husk husk = dummy(sea, 8, 6, 40);
        husk.setHealth(10);
        Pillager pillager = sea.add(EntityType.PILLAGER, 8, YARD, -6);
        pillager.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        pillager.setTarget(player);
        Set<String> seen = new java.util.TreeSet<>();
        double[] farthest = {0};
        boolean[] wounded = {false};
        sea.run(1100, tick -> {
            player.setHealth(20);
            farthest[0] = Math.max(farthest[0], flicker.distanceTo(player));
            helper.assertTrue(sea.damage(flicker, player) == 0, "it attacked");
            helper.assertTrue(sea.damage(flicker, husk) == 0, "it hurt the husk");
            if (husk.getHealth() > 14) seen.add("healed");
            pillager.getActiveEffects().forEach(effect -> seen.add(effect.getEffect().getRegisteredName()));
            if (seen.contains("minecraft:strength") && !wounded[0]) {
                wounded[0] = true;
                pillager.setHealth(8);
            }
            if (!seen.containsAll(Set.of("healed", "minecraft:strength", "minecraft:regeneration"))) {
                helper.assertTrue(tick < 1090, "only gave " + seen + ", husk " + husk.getHealth());
                return false;
            }
            DevTest.LOG.info("gold Flicker after {} ticks: {}, was {} blocks away", tick, seen, farthest[0]);
            helper.assertTrue(farthest[0] > 9, "did not flee: " + farthest[0]);
            return true;
        });
    }

    /** Its friend fights on the other side of the player, whom it stays away from. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void goldFlickerReachesFar(GameTestHelper helper) {
        Sea sea = new Sea(helper, 23);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        ServerPlayer player = sea.player(0, YARD, 0);
        GoldFlicker flicker = flicker(sea, Metal.GOLD, -6, 12);
        flicker.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        Pillager pillager = sea.add(EntityType.PILLAGER, 8, YARD, -6);
        pillager.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        pillager.setTarget(player);
        sea.run(300, tick -> {
            helper.assertTrue(tick < 290, "did nothing for somebody " + flicker.distanceTo(pillager) + " blocks away, after " + flicker.getTarget() + ", who is after " + pillager.getTarget());
            if (!pillager.hasEffect(MobEffects.DAMAGE_BOOST)) return false;
            DevTest.LOG.info("gold Flicker helped somebody {} blocks away after {} ticks", flicker.distanceTo(pillager), tick);
            return true;
        });
    }

    /** A tamed one looks after its owner instead. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void goldFlickerHelpsOwner(GameTestHelper helper) {
        Sea sea = new Sea(helper, 7);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        ServerPlayer player = sea.player(0, YARD, 0);
        MetalFlicker flicker = tame(sea, player, flicker(sea, Metal.GOLD, 2, 0));
        IronGolem golem = sea.still(EntityType.IRON_GOLEM, 14, YARD, 0);
        boolean[] healed = {false};
        sea.run(800, tick -> {
            if (!healed[0]) {
                player.setHealth(6);
                healed[0] = player.hasEffect(MobEffects.REGENERATION);
                if (healed[0]) {
                    player.removeAllEffects();
                    player.setHealth(20);
                }
                return false;
            }
            // Something to fight.
            player.setHealth(20);
            if (tick % 20 == 0) player.setLastHurtMob(golem);
            helper.assertTrue(golem.getHealth() == golem.getMaxHealth(), "it attacked");
            return player.hasEffect(MobEffects.DAMAGE_BOOST) && player.hasEffect(MobEffects.DAMAGE_RESISTANCE);
        });
    }

    /** Heals, feeds and cools whoever it is tied to. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void goldBlazeNourishes(GameTestHelper helper) {
        Sea sea = new Sea(helper, 8);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        ServerPlayer player = sea.player(0, YARD, 0);
        MetalFlicker flicker = tame(sea, player, flicker(sea, Metal.GOLD, 2, 0));
        flicker.discard();
        GoldBlaze blaze = blaze(sea, Metal.GOLD, 5, 0);
        // The only other way to a tamed blaze leads through a lot of molten gold.
        blaze.setData(Content.BOND, Bond.of(flicker));
        player.setHealth(2);
        player.getFoodData().setFoodLevel(6);
        player.getFoodData().setSaturation(0);
        int[] tied = {0};
        double[] height = {0};
        sea.run(800, tick -> {
            if (blaze.other() == player && tied[0] == 0) tied[0] = tick;
            if (tied[0] == 0) return false;
            int since = tick - tied[0];
            if (since == 5) {
                player.igniteForSeconds(5);
                player.hurt(player.damageSources().lava(), 4);
            }
            if (since == 25) helper.assertTrue(!player.isOnFire() && player.hasEffect(MobEffects.FIRE_RESISTANCE), "still burns");
            if (since > 100) height[0] = Math.max(height[0], blaze.distanceTo(player));
            if (since < 200) return false;
            DevTest.LOG.info("tied to its owner for {} ticks: health {}, food {}, saturation {}, up to {} blocks away", since, player.getHealth(), player.getFoodData().getFoodLevel(), player.getFoodData().getSaturationLevel(), height[0]);
            helper.assertTrue(player.getHealth() >= 20, "health " + player.getHealth());
            helper.assertTrue(player.getFoodData().getFoodLevel() == 20 && player.getFoodData().getSaturationLevel() > 15, "food " + player.getFoodData().getFoodLevel() + ", " + player.getFoodData().getSaturationLevel());
            helper.assertTrue(height[0] < 5, "strays to " + height[0]);
            return true;
        });
    }

    /** Alone it hovers above its target and grows up to four arms. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void goldBlazeLashes(GameTestHelper helper) {
        Sea sea = new Sea(helper, 9);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        ServerPlayer player = sea.player(0, YARD, 0);
        GoldBlaze blaze = blaze(sea, Metal.GOLD, 9, 0);
        Blows blows = new Blows();
        int[] arms = {0};
        sea.run(800, tick -> {
            cool(player);
            blows.check(player, tick);
            arms[0] = Math.max(arms[0], blaze.armCount());
            if (blows.ticks.size() < 8 || arms[0] < 4) return false;
            Vec3 above = blaze.position().subtract(player.position());
            DevTest.LOG.info("gold blaze: {} at {}, {} arms, is {} above", blows.amounts, blows.ticks, arms[0], above);
            helper.assertTrue(above.y > 2.5 && above.horizontalDistance() < 3, "not above its target: " + above);
            helper.assertTrue(blows.amounts.stream().allMatch(amount -> amount <= 3.01), "too strong: " + blows.amounts);
            return true;
        });
    }

    /** Takes much longer than others to heat up, and then burns everything in front of it for seconds. In between it bumps into people. */
    @GameTest(templateNamespace = "the_brine_metalmore", template = "pad", timeoutTicks = 900)
    public static void ironFlickerBreathes(GameTestHelper helper) {
        Sea sea = new Sea(helper, 10);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        ServerPlayer player = sea.player(4, YARD, 0);
        IronFlicker flicker = flicker(sea, Metal.IRON, 0, 0);
        Blows blows = new Blows();
        int[] times = {0, 0, 0};
        sea.run(800, tick -> {
            boolean breath = flicker.moves().is(Move.BREATH);
            if (breath && flicker.moves().phase() == 0) times[0]++;
            if (breath && flicker.moves().phase() == 1) times[1]++;
            if (times[2] == 0) {
                if (blows.ticks.size() > 3) helper.assertTrue(player.isOnFire(), "does not burn");
                blows.check(player, tick);
                if (times[1] == 0 || breath) return false;
                DevTest.LOG.info("iron Flicker: {} ticks to heat up, {} of fire, hits at {} for {}", times[0], times[1], blows.ticks, blows.amounts);
                helper.assertTrue(times[0] >= 75 && times[1] >= 60, "heated up for " + times[0] + ", burnt for " + times[1]);
                helper.assertTrue(blows.ticks.size() >= 6, "only " + blows.ticks.size() + " hits");
                times[2] = tick;
            }
            cool(player);
            player.setHealth(20);
            sea.put(player, sea.offset(flicker).x + 1.1, YARD, sea.offset(flicker).z);
            if (flicker.moves().is(Move.BASH)) times[2] = -1;
            return times[2] < 0 && sea.damage(flicker, player) > 0 && !flicker.moves().is(Move.BASH);
        });
    }

    /** Four crosses take four blows. They come back after five seconds, or after ten if it was an axe. */
    @GameTest(templateNamespace = "the_brine_metalmore", template = "pad", timeoutTicks = 1200)
    public static void ironBlazeGuards(GameTestHelper helper) {
        Sea sea = new Sea(helper, 11);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        ServerPlayer player = sea.player(2.5, YARD, 0);
        IronBlaze blaze = blaze(sea, Metal.IRON, 0, 0);
        int[] step = {0, 0};
        int[] lost = {-1, -1, -1, -1};
        List<Integer> back = new ArrayList<>();
        sea.run(1100, tick -> {
            cool(player);
            player.setHealth(20);
            int up = 0;
            for (int i = 0; i < IronBlaze.SHIELDS; i++) {
                if (blaze.isUp(i)) up++;
                if (blaze.isUp(i) && lost[i] >= 0) {
                    back.add(tick - lost[i]);
                    lost[i] = -1;
                }
            }
            sea.put(player, sea.offset(blaze).x + 2, YARD, sea.offset(blaze).z);
            if (step[0] == 0) {
                if (up < 4) return false;
                step[0] = 1;
                step[1] = tick + 30;
            }
            if (tick < step[1] || step[0] > 5) {
                if (step[0] <= 5 || back.size() < 4) return false;
                DevTest.LOG.info("crosses came back after {}", back);
                helper.assertTrue(back.subList(0, 3).stream().allMatch(ticks -> Math.abs(ticks - 100) <= 2) && Math.abs(back.get(3) - 200) <= 2, "came back after " + back);
                return true;
            }
            // The first of them with an axe.
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(step[0] == 1 ? Items.IRON_AXE : Items.IRON_SWORD));
            player.resetAttackStrengthTicker();
            float before = blaze.getHealth();
            sea.hit(player, blaze);
            if (step[0] <= 4) {
                helper.assertTrue(blaze.getHealth() == before, "blow " + step[0] + " went through with " + up + " crosses up");
                for (int i = 0; i < IronBlaze.SHIELDS; i++) if (!blaze.isUp(i) && lost[i] < 0) lost[i] = tick;
            } else helper.assertTrue(blaze.getHealth() < before, "still protected with " + up + " crosses");
            step[0]++;
            step[1] = tick + 14;
            return false;
        });
    }

    /** Breathes for as long as somebody is there. */
    @GameTest(templateNamespace = "the_brine_metalmore", template = "pad", timeoutTicks = 900)
    public static void ironBlazeBreathes(GameTestHelper helper) {
        Sea sea = new Sea(helper, 12);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        ServerPlayer player = sea.player(6, YARD, 0);
        IronBlaze blaze = blaze(sea, Metal.IRON, 0, 0);
        Blows blows = new Blows();
        int[] breath = {0};
        sea.run(800, tick -> {
            blows.check(player, tick);
            breath[0] = blaze.moves().is(Move.BREATH) ? breath[0] + 1 : 0;
            if (breath[0] < 300) return false;
            DevTest.LOG.info("iron blaze breathed for 300 ticks and hit {} times", blows.ticks.size());
            helper.assertTrue(blows.ticks.size() > 20 && player.isOnFire(), "hit " + blows.ticks.size() + " times");
            sea.put(player, 6, YARD, 24);
            blaze.discard();
            return true;
        });
    }

    /** Shoots every three seconds, and twice as often in lava. */
    @GameTest(templateNamespace = "the_brine_metalmore", template = "pad", timeoutTicks = 1300)
    public static void dawnstoneFlickerShoots(GameTestHelper helper) {
        Sea sea = new Sea(helper, 13);
        sea.yard(YARD_SIZE, 0, 0, 2, 2);
        ServerPlayer player = sea.player(12, YARD, 0);
        MetalFlicker[] flicker = {flicker(sea, Metal.DAWNSTONE, 5, 0)};
        List<Integer> shots = new ArrayList<>(), dry = new ArrayList<>();
        boolean[] shooting = {false};
        sea.run(1200, tick -> {
            cool(player);
            player.setHealth(20);
            boolean now = flicker[0].moves().is(Move.SHOOT);
            if (now && !shooting[0]) shots.add(tick);
            shooting[0] = now;
            if (dry.isEmpty()) {
                helper.assertTrue(!flicker[0].isBathing(), "bathes");
                if (shots.size() < 4) return false;
                dry.addAll(shots);
                shots.clear();
                flicker[0].discard();
                flicker[0] = sea.add(Content.flicker(Metal.DAWNSTONE), 0, YARD - 1, 0);
                shooting[0] = false;
                return false;
            }
            if (shots.size() < 6) return false;
            int slow = (dry.get(3) - dry.get(0)) / 3, fast = (shots.get(5) - shots.get(2)) / 3;
            DevTest.LOG.info("dawnstone Flicker: every {} ticks, in lava every {}", slow, fast);
            helper.assertTrue(Math.abs(slow - 60) <= 3 && Math.abs(fast - 30) <= 2, "shoots every " + slow + " and " + fast + " ticks");
            return true;
        });
    }

    /** Every shot takes the color of a rod for twenty seconds. */
    @GameTest(templateNamespace = "the_brine_metalmore", template = "pad", timeoutTicks = 1500)
    public static void dawnstoneBlazeSpendsRods(GameTestHelper helper) {
        Sea sea = new Sea(helper, 14);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        ServerPlayer player = sea.player(12, YARD, 0);
        DawnstoneBlaze blaze = blaze(sea, Metal.DAWNSTONE, 0, 0);
        int[] spent = new int[MetalBlaze.RODS];
        List<Integer> recharged = new ArrayList<>();
        int[] most = {0, 0};
        Set<Integer> sides = new java.util.HashSet<>();
        boolean[] comet = {false};
        sea.run(1400, tick -> {
            cool(player);
            if (blaze.moves().is(Move.RAY)) sides.add(blaze.activeSide());
            comet[0] |= blaze.moves().is(Move.COMET) && blaze.moves().phase() == 2;
            player.setHealth(20);
            int dull = 0;
            for (int i = 0; i < spent.length; i++) {
                if (blaze.isSpecial(i)) {
                    dull++;
                    if (spent[i] == 0) spent[i] = tick;
                } else if (spent[i] > 0) {
                    recharged.add(tick - spent[i]);
                    spent[i] = 0;
                }
            }
            most[0] = Math.max(most[0], dull);
            if (recharged.size() < 4 || !comet[0]) return false;
            DevTest.LOG.info("dawnstone blaze: up to {} rods spent, recharged after {}, dealt {}", most[0], recharged, sea.damage(blaze, player));
            helper.assertTrue(recharged.stream().allMatch(ticks -> Math.abs(ticks - 400) <= 2), "recharged after " + recharged);
            helper.assertTrue(sides.size() == 2 && most[0] >= 5, "sides " + sides + ", rods " + most[0]);
            helper.assertTrue(sea.damage(blaze, player) > 0, "never hit");
            return true;
        });
    }

    /** Its strength is against those without armor. Everything that helps against other weapons helps against silver too. */
    @GameTest(templateNamespace = "the_brine_metalmore", template = "pad", timeoutTicks = 200)
    public static void armorHelpsAgainstSilver(GameTestHelper helper) {
        Sea sea = new Sea(helper, 21);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        Husk bare = dummy(sea, 0, 0, 100), armored = dummy(sea, 3, 0, 100), enchanted = dummy(sea, 6, 0, 100), resistant = dummy(sea, 9, 0, 100);
        var protection = sea.level.registryAccess().holderOrThrow(Enchantments.PROTECTION);
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        Item[] armor = {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS};
        for (int i = 0; i < 4; i++) {
            armored.setItemSlot(slots[i], new ItemStack(armor[i]));
            ItemStack better = new ItemStack(armor[i]);
            better.enchant(protection, 4);
            enchanted.setItemSlot(slots[i], better);
        }
        resistant.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 1000, 1));
        sea.run(180, tick -> {
            if (tick < 5) return false;
            float[] lost = new float[4];
            Husk[] husks = {bare, armored, enchanted, resistant};
            for (int i = 0; i < 4; i++) {
                float base = husks[i].getArmorValue();
                husks[i].hurt(sea.level.damageSources().source(Content.SILVER), 10);
                lost[i] = 100 - husks[i].getHealth();
                DevTest.LOG.info("SILVER: a spike of 10 does {} against {} armor, {}", lost[i], base, husks[i].getActiveEffects());
            }
            helper.assertTrue(lost[0] > 9 && lost[1] < 5 && lost[2] < lost[1] * 0.5 && Math.abs(lost[3] - lost[0] * 0.6) < 0.01, "lost " + java.util.Arrays.toString(lost));
            return true;
        });
    }

    /** A tenth of the maximum health for everyone, and five for bosses, less what armor and effects keep off: the wither has four points of armor. */
    @GameTest(templateNamespace = "the_brine_metalmore", template = "pad", timeoutTicks = 1500)
    public static void silverFlickerHitsHard(GameTestHelper helper) {
        Sea sea = new Sea(helper, 15);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        IronGolem golem = sea.still(EntityType.IRON_GOLEM, 10, YARD, 0);
        MetalFlicker flicker = flicker(sea, Metal.SILVER, 0, 0);
        WitherBoss[] wither = {null};
        Blows blows = new Blows();
        int[] unseen = {0};
        double[] closest = {99};
        sea.run(1400, tick -> {
            LivingEntity victim = wither[0] != null ? wither[0] : golem;
            flicker.setTarget(victim);
            if (flicker.isInvisible()) unseen[0]++;
            if (tick > 100) closest[0] = Math.min(closest[0], flicker.distanceTo(victim));
            blows.check(victim, tick);
            if (blows.ticks.size() < 3) return false;
            DevTest.LOG.info("silver Flicker against {}: {} at {}, unseen for {} ticks, never closer than {}", victim.getType(), blows.amounts, blows.ticks, unseen[0], closest[0]);
            float expected = wither[0] == null ? 10 : CombatRules.getDamageAfterAbsorb(wither[0], 5, sea.level.damageSources().generic(), 4, 0);
            helper.assertTrue(blows.amounts.stream().allMatch(amount -> Math.abs(amount - expected) < 0.01), "wrong damage: " + blows.amounts);
            if (wither[0] == null) {
                wither[0] = sea.still(EntityType.WITHER, 10, YARD, 0);
                wither[0].setHealth(wither[0].getMaxHealth());
                helper.assertTrue(wither[0].getType().is(Tags.EntityTypes.BOSSES), "the wither is no boss");
                golem.discard();
                blows.ticks.clear();
                blows.amounts.clear();
                return false;
            }
            helper.assertTrue(closest[0] > 6, "came as close as " + closest[0]);
            return unseen[0] > 30;
        });
    }

    /** The undead keep away from it. */
    @GameTest(templateNamespace = "the_brine_metalmore", template = "pad", timeoutTicks = 500)
    public static void undeadFearSilver(GameTestHelper helper) {
        Sea sea = new Sea(helper, 16);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        MetalFlicker flicker = sea.add(Content.flicker(Metal.SILVER), 0, YARD, 0);
        flicker.setNoAi(true);
        Husk near = sea.add(EntityType.HUSK, 3, YARD, 0);
        sea.run(400, tick -> tick > 40 && near.distanceTo(flicker) > 8);
    }

    /** Nobody sees it before its first attack. Then three to five spikes fly, and every single one of them counts. */
    @GameTest(templateNamespace = "the_brine_metalmore", template = "pad", timeoutTicks = 1200)
    public static void silverBlazeFansOut(GameTestHelper helper) {
        Sea sea = new Sea(helper, 17);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        SilverBlaze blaze = blaze(sea, Metal.SILVER, 0, 0);
        IronGolem golem = sea.still(EntityType.IRON_GOLEM, 9, YARD, 0);
        Blows blows = new Blows();
        int[] halos = {0, 0, 0};
        List<Integer> sizes = new ArrayList<>();
        boolean[] before = {false};
        sea.run(1100, tick -> {
            if (tick == 40) helper.assertTrue(blaze.isInvisible(), "visible from the start");
            if (tick > 40) blaze.setTarget(golem);
            boolean now = blaze.moves().is(Move.HALO);
            if (now) helper.assertTrue(blaze.moves().ticks() < 3 || !blaze.isInvisible(), "attacks unseen");
            if (now && !before[0]) blows.ticks.clear();
            blows.check(golem, tick);
            if (!now && before[0]) halos[1] = tick;
            // Time for the last one to arrive.
            if (halos[1] > 0 && tick == halos[1] + 15) {
                sizes.add(blows.ticks.size());
                helper.assertTrue(blows.ticks.size() == blaze.spikes() && blaze.spikes() >= 3 && blaze.spikes() <= 5, "only " + blows.ticks + " of " + blaze.spikes() + " spikes counted");
                halos[1] = 0;
            }
            before[0] = now;
            if (sizes.size() < 5) return false;
            DevTest.LOG.info("silver blaze: fans of {}, last hits at {}", sizes, blows.ticks);
            helper.assertTrue(blows.amounts.stream().allMatch(amount -> Math.abs(amount - 10) < 0.01), "wrong damage: " + blows.amounts);
            return true;
        });
    }

    /** Without the other mods they drop what plain ones drop, water shrinks a blaze to a Flicker of its metal, and lava does not make it grow. */
    @GameTest(templateNamespace = "the_brine_metalmore", template = "pad", timeoutTicks = 600)
    public static void dropsAndShrinks(GameTestHelper helper) {
        Sea sea = new Sea(helper, 18);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        ServerPlayer player = sea.player(0, YARD, 0);
        for (Metal metal : Metal.values()) {
            MetalBlaze blaze = blaze(sea, metal, 2, 0);
            use(player, blaze, Items.WATER_BUCKET);
            List<MetalFlicker> small = sea.level.getEntitiesOfClass(MetalFlicker.class, around(sea));
            helper.assertTrue(blaze.isRemoved() && small.size() == 1 && small.get(0).metal() == metal, metal + ": water left " + small);
            // Copper cannot be lit with lava without turning into an ordinary one, see CopperTests.
            if (metal == Metal.COPPER) small.get(0).setData(Content.BOND, new Bond(player.getUUID(), Bond.Order.FOLLOW, player.blockPosition(), 0, java.util.Optional.empty()));
            MetalFlicker flicker = metal == Metal.COPPER ? small.get(0) : tame(sea, player, small.get(0));
            if (metal != Metal.COPPER) for (int i = 0; i < 12; i++) helper.assertTrue(use(player, flicker, Items.LAVA_BUCKET).is(Items.BUCKET), "did not drink");
            helper.assertTrue(flicker.isAlive() && Bond.of(flicker) != null && Bond.of(flicker).lava() == 0, metal + ": lava counts");
            flicker.discard();
            for (Mob mob : List.<Mob>of(flicker(sea, metal, 3, 0), blaze(sea, metal, 3, 0))) {
                Item rod = strangeRod(metal, mob);
                Set<Item> drops = drops(sea, player, mob);
                helper.assertTrue(drops.equals(Set.of(rod)), mob.getType() + " dropped " + drops);
            }
        }
        sea.run(10, tick -> true);
    }

    /** What it drops without the mods that have metal rods. Two metals have one here, see the tags of the tests: the drops do not care where it is from. */
    static Item strangeRod(Metal metal, Mob mob) {
        return switch (metal) {
            case DAWNSTONE -> Items.LIGHTNING_ROD;
            case ALUMINUM -> Items.BREEZE_ROD;
            default -> mob instanceof MetalFlicker ? Content.FLICKERING_ROD.get() : Items.BLAZE_ROD;
        };
    }

    private static void helperAssertDead(Sea sea, Mob victim) {
        sea.helper.assertTrue(victim.isDeadOrDying(), victim.getType() + " survived");
    }

    /** What forty of them leave behind. */
    static Set<Item> drops(Sea sea, ServerPlayer killer, Mob mob) {
        sea.level.getGameRules().getRule(GameRules.RULE_DOMOBLOOT).set(true, sea.level.getServer());
        Set<Item> items = new java.util.HashSet<>();
        for (int i = 0; i < 40; i++) {
            Mob victim = i == 0 ? mob : (Mob) mob.getType().create(sea.level);
            if (i > 0) {
                victim.moveTo(mob.position());
                sea.level.addFreshEntity(victim);
            }
            // They would parry a blow.
            boolean parries = victim instanceof io.github.ashrielv.thebrine.metal.MithrilMob;
            victim.hurt(parries ? sea.level.damageSources().indirectMagic(killer, killer) : sea.level.damageSources().playerAttack(killer), 1000);
            if (victim instanceof TinMob tin && tin.isApart()) {
                // It takes a second one.
                victim.invulnerableTime = 0;
                victim.hurt(sea.level.damageSources().playerAttack(killer), 1000);
            }
            helperAssertDead(sea, victim);
            victim.discard();
        }
        for (ItemEntity item : sea.level.getEntitiesOfClass(ItemEntity.class, around(sea))) {
            items.add(item.getItem().getItem());
            item.discard();
        }
        return items;
    }

    /** Nobody hurts their owner or the owner's other pets, whatever they do. */
    @GameTest(templateNamespace = "the_brine_metalmore", template = "pad", timeoutTicks = 900)
    public static void petsSpareFriends(GameTestHelper helper) {
        Sea sea = new Sea(helper, 19);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        ServerPlayer player = sea.player(5, YARD, 0);
        IronGolem golem = sea.still(EntityType.IRON_GOLEM, 9, YARD, 0);
        List<Mob> pets = new ArrayList<>();
        MetalFlicker first = tame(sea, player, flicker(sea, Metal.IRON, 0, 0));
        pets.add(first);
        for (Metal metal : Metal.values()) {
            // Those spare nobody.
            if (metal == Metal.URANIUM) continue;
            MetalBlaze blaze = blaze(sea, metal, -1, metal.ordinal() - 3);
            blaze.setData(Content.BOND, Bond.of(first));
            MetalFlicker flicker = flicker(sea, metal, -3, metal.ordinal() - 3);
            flicker.setData(Content.BOND, Bond.of(first));
            pets.addAll(List.of(blaze, flicker));
        }
        sea.run(800, tick -> {
            golem.setHealth(100);
            for (Mob pet : pets) {
                if (pet.getTarget() == null) pet.setTarget(golem);
                if (pet.getHealth() == pet.getMaxHealth()) continue;
                // One that falls into the sea drowns there, which is nobody's fault.
                DamageSource by = pet.getLastDamageSource();
                helper.assertTrue(by != null && by.getEntity() == null && by.getDirectEntity() == null, pet.getType() + " got hurt by " + by + " from " + (by == null ? null : by.getEntity()));
                DevTest.LOG.info("{} was hurt by {}", pet.getType(), by);
                pet.setHealth(pet.getMaxHealth());
            }
            helper.assertTrue(player.getHealth() == 20 && !player.isOnFire(), "the owner got hurt");
            return tick > 600;
        });
    }

    /** With Cruor every living thing of the mod bleeds what it should, and its blood glows at any brightness, but nobody else's does. */
    @GameTest(template = "pad", timeoutTicks = 100)
    public static void bloodOfAll(GameTestHelper helper) throws IOException {
        Map<String, JsonObject> bleeds = new HashMap<>();
        List<Path> files;
        try (Stream<Path> all = Files.list(ModList.get().getModFileById(TheBrine.MODID).getFile().findResource("assets", TheBrine.MODID, "blood_types"))) {
            files = all.toList();
        }
        GlowingBlood.forget();
        for (Path file : files) {
            JsonObject blood = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            for (JsonElement entity : blood.getAsJsonArray("entities")) {
                helper.assertTrue(BuiltInRegistries.ENTITY_TYPE.containsKey(ResourceLocation.parse(entity.getAsString())), file + ": who is " + entity);
                helper.assertTrue(bleeds.put(entity.getAsString(), blood) == null, entity + " bleeds twice");
            }
            if (blood.has("emissive")) GlowingBlood.add(color(blood, "color"), color(blood, "dried"));
        }
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            String id = EntityType.getKey(type).toString();
            if (id.startsWith(TheBrine.MODID + ":") && DefaultAttributes.hasSupplier(type)) helper.assertTrue(bleeds.containsKey(id), id + " bleeds red");
        }
        for (Metal metal : Metal.values()) for (EntityType<?> type : List.of(Content.flicker(metal), Content.blaze(metal))) {
            JsonObject blood = bleeds.get(EntityType.getKey(type).toString());
            helper.assertTrue(color(blood, "color") == metal.flame && blood.get("emissive").getAsBoolean(), type + " bleeds " + blood);
        }
        for (JsonObject blood : bleeds.values()) {
            if (!blood.has("color")) continue;
            int fresh = color(blood, "color"), dried = color(blood, "dried");
            // As Cruor does it: the drop has its own shade, and so has the stain it leaves.
            for (float drop = 0.85F; drop <= 1.15F; drop += 0.05F) {
                helper.assertTrue(GlowingBlood.glows(shade(fresh, drop)), "%s is dark at %s".formatted(blood.get("name"), drop));
                for (float stain = 0.86F; stain <= 1.1F; stain += 0.03F) for (float dry = 0; dry < 1; dry += 0.25F) {
                    // Drops also fall from what is half dry, and leave a stain once more.
                    int now = shade(shade(blend(fresh, dried, dry), drop), stain), then = shade(shade(dried, stain), stain);
                    helper.assertTrue(GlowingBlood.glows(now, then), "%s is dark at %s, %s, %s".formatted(blood.get("name"), drop, stain, dry));
                }
            }
        }
        // What the others bleed: people, zombies, creepers, endermen, spiders, golems, magma cubes, phantoms, wardens, slimes and squids, and what one can choose instead of red.
        int[][] others = {{0x8E1111, 0x4E140E}, {0x64201A, 0x3D1710}, {0x3E7A2A, 0x1C3313}, {0x5A1A7A, 0x220A30}, {0x7A8A1E, 0x3A3F12}, {0x4E4B47, 0x6A6560}, {0xEEF4F7, 0xC9D4DA}, {0xD2500E, 0x3A1405},
                {0x4A5A6E, 0x1E242C}, {0x0F3B40, 0x06171A}, {0x5FB04F, 0x2E5A25}, {0x2B4FA8, 0x14224A}, {0x7A0A0A, 0x390805}};
        for (int[] other : others) for (float drop = 0.85F; drop <= 1.15F; drop += 0.05F) for (float stain = 0.86F; stain <= 1.1F; stain += 0.03F) {
            helper.assertFalse(GlowingBlood.glows(shade(shade(other[0], drop), stain), shade(other[1], stain)), "%06X glows".formatted(other[0]));
        }
        GlowingBlood.forget();
        helper.succeed();
    }

    private static int color(JsonObject blood, String name) {
        return Integer.parseInt(blood.get(name).getAsString().substring(1), 16);
    }

    private static int blend(int fresh, int dried, float dry) {
        int blend = 0;
        for (int shift = 0; shift <= 16; shift += 8) blend |= (int) ((fresh >> shift & 255) * (1 - dry) + (dried >> shift & 255) * dry) << shift;
        return blend;
    }

    private static int shade(int color, float shade) {
        int shaded = 0;
        for (int shift = 0; shift <= 16; shift += 8) shaded |= Math.min(255, (int) ((color >> shift & 255) * shade)) << shift;
        return shaded;
    }
}
