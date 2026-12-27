package thebrinetest;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.data.Game;
import io.github.ashrielv.thebrine.metal.ElectrumBlaze;
import io.github.ashrielv.thebrine.metal.ElectrumFlicker;
import io.github.ashrielv.thebrine.metal.ElectrumRod;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static thebrinetest.CopperTests.edit;
import static thebrinetest.MetalTests.around;
import static thebrinetest.MetalTests.blaze;
import static thebrinetest.MetalTests.dummy;
import static thebrinetest.MetalTests.flicker;
import static thebrinetest.Sea.YARD;

/** The electrum ones: lightning that no shield stops, being somewhere else, rods all around somebody, and the one that is hidden. */
@GameTestHolder("the_brine_electrum")
@PrefixGameTestTemplate(false)
public final class ElectrumTests {
    private static final int SIZE = 26;

    private ElectrumTests() {
    }

    private static List<ElectrumRod> rods(Sea sea, boolean hidden) {
        return sea.level.getEntitiesOfClass(ElectrumRod.class, around(sea).inflate(20), rod -> rod.isAlive() && rod.isHidden() == hidden);
    }

    private static double flat(Entity a, Entity b) {
        return a.position().subtract(b.position()).horizontalDistance();
    }

    private static int missing(ElectrumBlaze blaze) {
        int missing = 0;
        for (int i = 0; i < 12; i++) if (blaze.isSpecial(i)) missing++;
        return missing;
    }

    private static Husk heavy(Sea sea, double x, double z, double health) {
        Husk husk = dummy(sea, x, z, health);
        husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        return husk;
    }

    /** A stone ceiling with this much room under it. */
    private static void ceiling(Sea sea, int room, int radius) {
        BlockPos middle = BlockPos.containing(sea.origin).above(YARD + room);
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-radius, 0, -radius), middle.offset(radius, 0, radius))) sea.level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2 | 16);
    }

    /** It goes around its target at a distance and shoots all the time. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void flickerStrafes(GameTestHelper helper) {
        Sea sea = new Sea(helper, 0);
        sea.yard(SIZE, 60, 60, 0, 0);
        ElectrumFlicker flicker = flicker(sea, Metal.ELECTRUM, 0, 0);
        Husk husk = heavy(sea, 7, 0, 500);
        double[] turned = {0, 0, 99, 0};
        int[] zaps = {0, -1};
        sea.run(640, tick -> {
            flicker.setTarget(husk);
            double angle = Math.atan2(flicker.getZ() - husk.getZ(), flicker.getX() - husk.getX());
            if (tick > 0) turned[0] += Math.abs(net.minecraft.util.Mth.wrapDegrees(Math.toDegrees(angle - turned[1])));
            turned[1] = angle;
            if (tick > 60) {
                turned[2] = Math.min(turned[2], flat(flicker, husk));
                turned[3] = Math.max(turned[3], flat(flicker, husk));
            }
            if (flicker.moves().is(Move.ZAP) && flicker.moves().count() != zaps[1]) {
                zaps[0]++;
                zaps[1] = flicker.moves().count();
            }
            if (tick < 600) return false;
            float dealt = 500 - husk.getHealth();
            DevTest.LOG.info("ELECTRUM: {} zaps in 30 s dealt {}, went around by {} degrees, {} to {} blocks away", zaps[0], dealt, turned[0], turned[2], turned[3]);
            helper.assertTrue(zaps[0] > 9, zaps[0] + " zaps");
            helper.assertTrue(dealt > zaps[0] * 3, "dealt " + dealt);
            helper.assertTrue(turned[0] > 400, "went around by " + turned[0]);
            helper.assertTrue(turned[2] > 3.5 && turned[3] < 12, "kept " + turned[2] + " to " + turned[3] + " blocks away");
            return true;
        });
    }

    /** A shield stops an arrow, but not this. The rods of the blaze are things that fly, so it stops those. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void ignoresShields(GameTestHelper helper) {
        Sea sea = new Sea(helper, 1);
        sea.yard(SIZE, 60, 60, 0, 0);
        ElectrumFlicker flicker = flicker(sea, Metal.ELECTRUM, 0, 0);
        ServerPlayer player = sea.player(7, YARD, 0);
        player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        sea.run(440, tick -> {
            player.setHealth(20);
            flicker.setTarget(player);
            player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, flicker.getEyePosition());
            if (!player.isUsingItem()) player.startUsingItem(InteractionHand.OFF_HAND);
            if (tick == 30) {
                helper.assertTrue(player.isBlocking(), "does not hold up the shield");
                helper.assertTrue(player.isDamageSourceBlocked(Game.source(sea.level, Content.SKEWER, flicker)), "a rod gets through a shield");
                helper.assertTrue(!player.isDamageSourceBlocked(Game.source(sea.level, Content.SHOCK, flicker)), "a shield stops lightning");
            }
            if (sea.damage(flicker, player) < 8) return false;
            DevTest.LOG.info("ELECTRUM: dealt {} through a shield in {} ticks", sea.damage(flicker, player), tick);
            return true;
        });
    }

    /** It has made up its mind a moment before it shoots, so that whoever runs across is not where it shoots. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void missesRunners(GameTestHelper helper) {
        Sea sea = new Sea(helper, 2);
        sea.yard(SIZE, 60, 60, 0, 0);
        ElectrumFlicker one = flicker(sea, Metal.ELECTRUM, 0, 0);
        one.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        ServerPlayer player = sea.player(8, YARD, -8);
        int[] zaps = {0, -1};
        double[] z = {-8, 0.28};
        sea.run(640, tick -> {
            player.setHealth(20);
            one.setTarget(player);
            if (Math.abs(z[0]) > 8) z[1] = -Math.copySign(0.28, z[0]);
            z[0] += z[1];
            sea.put(player, 8, YARD, z[0]);
            if (one.moves().is(Move.ZAP) && one.moves().count() != zaps[1]) {
                zaps[0]++;
                zaps[1] = one.moves().count();
            }
            if (tick < 600) return false;
            float hits = sea.damage(one, player) / 4;
            DevTest.LOG.info("ELECTRUM: hit a runner about {} times in {} zaps", hits, zaps[0]);
            helper.assertTrue(zaps[0] > 7 && hits < zaps[0] * 0.4, "hit " + hits + " times in " + zaps[0]);
            return true;
        });
    }

    /** Somebody comes close and hits it, and it is gone. Then it is spent for two seconds. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void blinksAway(GameTestHelper helper) {
        Sea sea = new Sea(helper, 3);
        sea.yard(SIZE, 60, 60, 0, 0);
        ElectrumFlicker flicker = flicker(sea, Metal.ELECTRUM, 0, 0);
        ServerPlayer player = sea.player(20, YARD, 0);
        Vec3[] last = {null};
        List<Integer> jumps = new ArrayList<>(), spent = new ArrayList<>();
        List<Double> far = new ArrayList<>();
        int[] since = {-1};
        sea.run(460, tick -> {
            player.setHealth(20);
            flicker.setHealth(flicker.getMaxHealth());
            flicker.setTarget(player);
            if (last[0] != null && flicker.position().distanceTo(last[0]) > 2) {
                jumps.add(tick);
                far.add(flicker.position().distanceTo(last[0]));
                helper.assertTrue(flat(flicker, player) > 5, "is only " + flat(flicker, player) + " away");
                helper.assertTrue(flicker.isSpent(), "is not spent");
                since[0] = tick;
            }
            last[0] = flicker.position();
            if (since[0] >= 0 && !flicker.isSpent()) {
                spent.add(tick - since[0]);
                since[0] = -1;
            }
            if (flicker.isSpent()) helper.assertTrue(!flicker.moves().is(Move.ZAP) && !(flicker.moves().is(Move.BLINK) && flicker.moves().phase() == 0), "does something although it is spent");
            // Follows it whenever it could leave again, sometimes only once it is about to shoot.
            if (tick > 20 && !flicker.isSpent() && flicker.onGround() && (jumps.size() % 2 == 0 ? flicker.moves().idle() : flicker.moves().is(Move.ZAP) && flicker.moves().ticks() == 6)) {
                Vec3 at = sea.offset(flicker);
                sea.put(player, at.x + 1.2, at.y, at.z);
                sea.hit(player, flicker);
            }
            if (spent.size() < 4) return false;
            helper.assertTrue(sea.damage(flicker, player) == 0, "still hit somebody who had startled it");
            DevTest.LOG.info("ELECTRUM: jumped at {} by {}, spent for {}", jumps, far, spent);
            helper.assertTrue(spent.stream().allMatch(ticks -> Math.abs(ticks - 40) <= 2), "spent for " + spent);
            helper.assertTrue(far.stream().allMatch(blocks -> blocks > 3 && blocks < 10.5), "jumped by " + far);
            return true;
        });
    }

    /** Whoever is too far away or behind something is caught up with. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void blinksAfter(GameTestHelper helper) {
        Sea sea = new Sea(helper, 4);
        sea.yard(SIZE, 60, 60, 0, 0);
        ElectrumFlicker flicker = flicker(sea, Metal.ELECTRUM, -10, 0);
        Husk husk = heavy(sea, 10, 0, 100);
        Vec3[] last = {null};
        int[] at = {0, 0};
        double[] gained = {0};
        sea.run(300, tick -> {
            flicker.setTarget(husk);
            if (last[0] != null && flicker.position().distanceTo(last[0]) > 2) {
                gained[0] += last[0].distanceTo(husk.position()) - flicker.distanceTo(husk);
                at[0]++;
            }
            last[0] = flicker.position();
            if (husk.getHealth() == 100) return false;
            DevTest.LOG.info("ELECTRUM: {} jumps brought it {} blocks closer, first hit after {} ticks", at[0], gained[0], tick);
            helper.assertTrue(at[0] > 0 && gained[0] > 3, "did not catch up: " + at[0] + ", " + gained[0]);
            return true;
        });
    }

    @GameTest(template = "pad", timeoutTicks = 500)
    public static void squareOutside(GameTestHelper helper) {
        snare(helper, 5, false);
    }

    @GameTest(template = "pad", timeoutTicks = 500)
    public static void tetrahedronInside(GameTestHelper helper) {
        snare(helper, 6, true);
    }

    /** Four rods get stuck around somebody, shake, go through them all at once, and come back. */
    private static void snare(GameTestHelper helper, int place, boolean roofed) {
        Sea sea = new Sea(helper, place);
        sea.yard(SIZE, 60, 60, 0, 0);
        if (roofed) ceiling(sea, 6, 16);
        ElectrumBlaze blaze = blaze(sea, Metal.ELECTRUM, -7, 0);
        Husk husk = heavy(sea, 2, 0, 500);
        Map<ElectrumRod, Integer> lodged = new HashMap<>(), struck = new HashMap<>();
        Set<ElectrumRod> all = new HashSet<>();
        Map<ElectrumRod, Vec3> spots = new HashMap<>();
        int[] ties = {0}, start = {-1}, back = {0};
        double[] rose = {0, 0};
        float[] before = {0};
        sea.run(460, tick -> {
            blaze.setTarget(start[0] < 0 || blaze.moves().is(Move.SNARE) ? husk : null);
            if (!blaze.moves().is(Move.SNARE) && start[0] < 0) {
                rose[0] = blaze.getY();
                return false;
            }
            if (start[0] < 0) start[0] = tick;
            rose[1] = Math.max(rose[1], blaze.getY() - rose[0]);
            for (ElectrumRod rod : rods(sea, false)) {
                all.add(rod);
                if (rod.state() == ElectrumRod.State.LODGED && !lodged.containsKey(rod)) {
                    lodged.put(rod, tick);
                    spots.put(rod, rod.position().add(0, 0.25, 0).subtract(husk.position()));
                }
                if (rod.state() == ElectrumRod.State.STRIKING && !struck.containsKey(rod)) {
                    if (struck.isEmpty()) before[0] = husk.getHealth();
                    struck.put(rod, tick);
                }
            }
            if (struck.isEmpty()) ties[0] = Math.max(ties[0], rods(sea, false).stream().mapToInt(rod -> rod.tied().size()).sum());
            if (struck.size() < 4 || !all.stream().allMatch(Entity::isRemoved)) return false;
            if (back[0]++ == 0) return false;
            int first = lodged.values().stream().min(Comparator.naturalOrder()).orElse(0), last = lodged.values().stream().max(Comparator.naturalOrder()).orElse(0);
            int yank = struck.values().stream().min(Comparator.naturalOrder()).orElse(0);
            float dealt = before[0] - husk.getHealth();
            DevTest.LOG.info("ELECTRUM {}: rose {}, stuck from {} to {}, yanked at {}, all back at {}, {} ties, dealt {} before and {} at once, spots {}", roofed ? "inside" : "outside", rose[1], first - start[0], last - start[0], yank - start[0],
                    tick - start[0], ties[0], 500 - before[0], dealt, spots.values());
            helper.assertTrue(all.size() == 4 && lodged.size() == 4, all.size() + " rods, " + lodged.size() + " got stuck");
            helper.assertTrue(ties[0] == (roofed ? 6 : 4), ties[0] + " ties");
            helper.assertTrue(dealt > 13, "all of them dealt " + dealt);
            helper.assertTrue(missing(blaze) - rods(sea, true).size() == 0, missing(blaze) + " rods missing, hidden: " + rods(sea, true));
            helper.assertTrue(rose[1] < 3.6, "rose " + rose[1]);
            List<Vec3> low = spots.values().stream().filter(at -> at.y < 1).toList();
            helper.assertTrue(low.size() == (roofed ? 3 : 4), low.size() + " on the ground");
            if (roofed) helper.assertTrue(spots.values().stream().anyMatch(at -> at.y > 5 && at.horizontalDistance() < 2.5), "none above");
            // They stand around their target.
            double[] angles = low.stream().mapToDouble(at -> Math.toDegrees(Math.atan2(at.z, at.x))).sorted().toArray();
            for (int i = 0; i < angles.length; i++) {
                double gap = i == 0 ? angles[0] + 360 - angles[angles.length - 1] : angles[i] - angles[i - 1];
                helper.assertTrue(gap < (roofed ? 170 : 140), "a gap of " + gap + " degrees");
            }
            // One of three is behind it, where the blaze is not.
            if (roofed) helper.assertTrue(low.stream().filter(at -> at.x > 1).count() == 1, "not one behind and two in front");
            return true;
        });
    }

    /** Running through the lightning hurts, standing next to it does not. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void tethersShock(GameTestHelper helper) {
        Sea sea = new Sea(helper, 7);
        sea.yard(SIZE, 60, 60, 0, 0);
        ElectrumBlaze blaze = blaze(sea, Metal.ELECTRUM, -7, 0);
        ServerPlayer bait = sea.player(2, YARD, 0), runner = sea.player(2, YARD, 12);
        bait.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        float[] shocked = {0, 0};
        sea.run(460, tick -> {
            bait.setHealth(20);
            runner.setHealth(20);
            blaze.setTarget(bait);
            List<ElectrumRod> rods = rods(sea, false);
            boolean up = rods.size() == 4 && rods.stream().allMatch(rod -> rod.state() == ElectrumRod.State.LODGED || rod.state() == ElectrumRod.State.SHAKING);
            if (!up) return false;
            for (ElectrumRod rod : rods) {
                if (rod.tied().isEmpty()) continue;
                Vec3 middle = rod.position().add(rod.tied().get(0).position()).scale(0.5).subtract(sea.origin);
                sea.put(runner, middle.x, YARD, middle.z);
                shocked[1]++;
                break;
            }
            shocked[0] = sea.damage(blaze, runner);
            if (shocked[1] < 25) return false;
            DevTest.LOG.info("ELECTRUM: {} damage in {} ticks inside the lightning, {} in the middle", shocked[0], shocked[1], sea.damage(blaze, bait));
            helper.assertTrue(shocked[0] >= 4 && shocked[0] <= 8, "dealt " + shocked[0]);
            helper.assertTrue(sea.damage(blaze, bait) == 0, "dealt " + sea.damage(blaze, bait) + " in the middle");
            return true;
        });
    }

    /** What would kill it only sends it to the rod that it has hidden. After that there is none. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void fleesToItsRod(GameTestHelper helper) {
        Sea sea = new Sea(helper, 8);
        sea.yard(SIZE, 60, 60, 0, 0);
        ElectrumBlaze blaze = blaze(sea, Metal.ELECTRUM, -4, 0);
        ServerPlayer player = sea.player(4, YARD, 0);
        player.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(200);
        Vec3[] rod = {null, null};
        int[] at = {0};
        float[] health = {0};
        sea.run(860, tick -> {
            player.setHealth(20);
            blaze.setTarget(player);
            if (rod[0] == null) {
                List<ElectrumRod> hidden = rods(sea, true);
                if (hidden.isEmpty() || hidden.get(0).state() != ElectrumRod.State.LODGED) return false;
                rod[0] = hidden.get(0).position();
                double far = rod[0].distanceTo(player.position());
                DevTest.LOG.info("ELECTRUM: hid a rod after {} ticks, {} blocks away from its foe, {} from itself", tick, far, rod[0].distanceTo(blaze.position()));
                helper.assertTrue(far > 9.5, "hid it only " + far + " blocks away");
                blaze.hurt(sea.level.damageSources().playerAttack(player), 6);
                health[0] = blaze.getHealth();
                rod[1] = blaze.position();
                sea.hit(player, blaze);
                helper.assertTrue(blaze.isAlive() && blaze.getHealth() == health[0], "has " + blaze.getHealth() + " health left of " + health[0]);
                sea.hit(player, blaze);
                helper.assertTrue(blaze.isAlive(), "the next blow killed it before it was gone");
                at[0] = tick;
                return false;
            }
            if (tick == at[0] + 3) helper.assertTrue(blaze.position().distanceTo(rod[1]) < 0.5, "left before its lightning got there");
            if (tick < at[0] + 12) return false;
            if (tick == at[0] + 12) {
                double off = blaze.position().distanceTo(rod[0]);
                DevTest.LOG.info("ELECTRUM: ended up {} blocks from its rod", off);
                helper.assertTrue(off < 2.6, "is " + off + " blocks away from its rod");
            }
            helper.assertTrue(tick > at[0] + 60 || blaze.moves().idle() || blaze.moves().is(Move.BLINK), "attacks at once");
            if (tick < at[0] + 40) return false;
            helper.assertTrue(rods(sea, true).isEmpty() && rods(sea, false).isEmpty() && missing(blaze) == 0, "rods are missing: " + missing(blaze));
            sea.hit(player, blaze);
            helper.assertTrue(blaze.isDeadOrDying(), "survived without a rod");
            return true;
        });
    }

    /** If somebody finds the rod and breaks it, there is no way out. Another one grows in its place. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void rodCanBeBroken(GameTestHelper helper) {
        Sea sea = new Sea(helper, 9);
        sea.yard(SIZE, 60, 60, 0, 0);
        ElectrumBlaze blaze = blaze(sea, Metal.ELECTRUM, -4, 0);
        ServerPlayer player = sea.player(4, YARD, 0), hunter = sea.player(20, YARD, 20);
        int[] at = {0, 0};
        sea.run(860, tick -> {
            player.setHealth(20);
            hunter.setHealth(20);
            blaze.setTarget(at[0] == 0 ? player : null);
            if (at[0] == 0) {
                List<ElectrumRod> hidden = rods(sea, true);
                if (hidden.isEmpty() || hidden.get(0).state() != ElectrumRod.State.LODGED) return false;
                ElectrumRod rod = hidden.get(0);
                helper.assertTrue(rod.isPickable(), "cannot be hit");
                // It has to do with a sword what it can do with a sword.
                int blows = 0;
                while (rod.isAlive() && blows++ < 9) {
                    hunter.resetAttackStrengthTicker();
                    for (int i = 0; i < 20; i++) hunter.doTick();
                    hunter.attack(rod);
                }
                DevTest.LOG.info("ELECTRUM: broke the rod with {} blows", blows);
                helper.assertTrue(!rod.isAlive() && blows <= 3, "took " + blows + " blows");
                at[0] = tick;
                return false;
            }
            if (missing(blaze) > 0 || at[1] > 0 || !blaze.moves().idle()) {
                if (at[1] == 0) return false;
            } else at[1] = tick;
            DevTest.LOG.info("ELECTRUM: has all its rods again after {} ticks", at[1] - at[0]);
            blaze.hurt(sea.level.damageSources().playerAttack(player), 200);
            helper.assertTrue(blaze.isDeadOrDying(), "survived without its rod");
            return true;
        });
    }

    /** Without the block it sticks in it falls apart. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void rodNeedsItsBlock(GameTestHelper helper) {
        Sea sea = new Sea(helper, 13);
        sea.yard(SIZE, 60, 60, 0, 0);
        ElectrumBlaze blaze = blaze(sea, Metal.ELECTRUM, -4, 0);
        Husk husk = heavy(sea, 5, 0, 1000);
        int[] at = {0};
        sea.run(860, tick -> {
            blaze.setTarget(husk);
            List<ElectrumRod> hidden = rods(sea, true);
            if (at[0] == 0) {
                if (hidden.isEmpty() || hidden.get(0).state() != ElectrumRod.State.LODGED) return false;
                at[0] = tick;
            }
            if (tick < at[0] + 50) {
                helper.assertTrue(!hidden.isEmpty(), "gone after " + (tick - at[0]));
                return false;
            }
            if (tick == at[0] + 50) {
                BlockPos middle = hidden.get(0).blockPosition();
                for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-1, -2, -1), middle.offset(1, 2, 1))) sea.level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            }
            return tick > at[0] + 62 && hidden.isEmpty();
        });
    }

    /** The rod is still there after a break, and its blaze knows it. The others that were out are not, and it has them again. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void rodIsSaved(GameTestHelper helper) {
        Sea sea = new Sea(helper, 10);
        sea.yard(SIZE, 60, 60, 0, 0);
        ElectrumBlaze[] blaze = {blaze(sea, Metal.ELECTRUM, -4, 0)};
        Husk husk = heavy(sea, 5, 0, 1000);
        int[] at = {0};
        sea.run(860, tick -> {
            if (at[0] == 0) {
                blaze[0].setTarget(husk);
                List<ElectrumRod> hidden = rods(sea, true);
                if (hidden.isEmpty() || hidden.get(0).state() != ElectrumRod.State.LODGED || rods(sea, false).isEmpty()) return false;
                helper.assertTrue(hidden.get(0).shouldBeSaved() && rods(sea, false).stream().noneMatch(Entity::shouldBeSaved), "saves the wrong ones");
                Vec3 was = hidden.get(0).position();
                List<net.minecraft.nbt.CompoundTag> saved = new ArrayList<>();
                for (Entity entity : List.of(blaze[0], hidden.get(0))) {
                    net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
                    helper.assertTrue(entity.save(tag), "cannot save " + entity);
                    saved.add(tag);
                    entity.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
                }
                rods(sea, false).forEach(rod -> rod.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK));
                for (net.minecraft.nbt.CompoundTag tag : saved) {
                    Entity entity = net.minecraft.world.entity.EntityType.create(tag, sea.level).orElseThrow();
                    sea.level.addFreshEntity(entity);
                    if (entity instanceof ElectrumBlaze again) blaze[0] = again;
                }
                helper.assertTrue(rods(sea, true).get(0).position().distanceTo(was) < 0.01, "it has moved");
                at[0] = tick;
                return false;
            }
            if (tick < at[0] + 60) return false;
            // It holds on to what is there, until that is gone.
            helper.assertTrue(rods(sea, true).size() == 1 && missing(blaze[0]) == 1, rods(sea, true).size() + " hidden, " + missing(blaze[0]) + " missing");
            Vec3 rod = rods(sea, true).get(0).position();
            if (tick == at[0] + 60) blaze[0].hurt(sea.level.damageSources().mobAttack(husk), 200);
            helper.assertTrue(blaze[0].isAlive(), "it did not help");
            return blaze[0].position().distanceTo(rod) < 2.6 || tick > at[0] + 60 && blaze[0].moves().is(Move.BLINK);
        });
    }

    /** Nothing is left of them when it dies, and when it calms down it fetches the hidden one. */
    @GameTest(template = "pad", timeoutTicks = 1300)
    public static void leavesNothingBehind(GameTestHelper helper) {
        Sea sea = new Sea(helper, 11);
        sea.yard(SIZE, 60, 60, 0, 0);
        ElectrumBlaze blaze = blaze(sea, Metal.ELECTRUM, -4, 0);
        Husk husk = heavy(sea, 5, 0, 1000);
        int[] at = {0, 0};
        sea.run(1250, tick -> {
            if (at[0] == 0) {
                blaze.setTarget(husk);
                if (rods(sea, true).isEmpty() || !blaze.moves().is(Move.SNARE)) return false;
                at[0] = tick;
            }
            if (at[1] == 0) {
                blaze.setTarget(null);
                if (missing(blaze) > 0) return false;
                DevTest.LOG.info("ELECTRUM: had all rods back {} ticks after the fight", tick - at[0]);
                helper.assertTrue(tick - at[0] > 250 && rods(sea, true).isEmpty(), "fetched it after " + (tick - at[0]));
                at[1] = tick;
            }
            blaze.setTarget(husk);
            if (blaze.isAlive()) {
                if (rods(sea, false).size() > 2) blaze.kill();
                return false;
            }
            return blaze.isRemoved() && rods(sea, false).isEmpty() && rods(sea, true).isEmpty();
        });
    }

    /** A pet does not hurt its owner, neither with its rods nor with the lightning between them. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void sparesFriends(GameTestHelper helper) {
        Sea sea = new Sea(helper, 12);
        sea.yard(SIZE, 60, 60, 0, 0);
        ElectrumBlaze blaze = blaze(sea, Metal.ELECTRUM, -4, 3);
        ElectrumFlicker flicker = flicker(sea, Metal.ELECTRUM, -4, -3);
        ServerPlayer owner = sea.player(4.2, YARD, 0);
        for (Mob pet : List.of(blaze, flicker)) Content.BOND.set(pet, new Bond(owner.getUUID(), Bond.Order.FOLLOW, pet.blockPosition(), 0, Optional.empty()));
        Husk husk = heavy(sea, 5, 0, 1000);
        int[] strikes = {0};
        sea.run(860, tick -> {
            blaze.setTarget(husk);
            flicker.setTarget(husk);
            helper.assertTrue(sea.damage(blaze, owner) == 0 && sea.damage(flicker, owner) == 0, "hurt its owner");
            if (blaze.moves().is(Move.SNARE) && blaze.moves().phase() == 4 && blaze.moves().ticks() == 1) strikes[0]++;
            return strikes[0] >= 2 && tick > 300 && sea.damage(blaze, husk) > 20 && sea.damage(flicker, husk) > 10;
        });
    }
}
