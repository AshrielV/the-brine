package thebrinetest;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.metal.Afterimage;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.MithrilBlaze;
import io.github.ashrielv.thebrine.metal.MithrilFlicker;
import io.github.ashrielv.thebrine.metal.MithrilGuard;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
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

/** The mithril ones: a guard that only axes get through, stabs in return, images that become sparks, and the lance. */
@GameTestHolder("the_brine_mithril")
@PrefixGameTestTemplate(false)
public final class MithrilTests {
    private static final int SIZE = 20;

    private MithrilTests() {
    }

    private static <T extends LivingEntity> T tough(T mob, double health) {
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        mob.setHealth((float) health);
        return mob;
    }

    /** Somebody who only stands there. */
    private static <T extends Mob> T dummy(Sea sea, EntityType<T> type, double x, double z) {
        T mob = sea.add(type, x, YARD, z);
        mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        mob.targetSelector.removeAllGoals(goal -> true);
        mob.goalSelector.removeAllGoals(goal -> true);
        return tough(mob, 400);
    }

    private static void hold(ServerPlayer player, Item item) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
    }

    private static Arrow shoot(Sea sea, LivingEntity shooter, LivingEntity at, double from) {
        Arrow arrow = new Arrow(sea.level, shooter, new ItemStack(Items.ARROW), null);
        Vec3 way = shooter.position().subtract(at.position()).normalize();
        arrow.setPos(at.getBoundingBox().getCenter().add(way.scale(from)));
        arrow.setNoGravity(true);
        arrow.shoot(-way.x, -way.y, -way.z, 1.6F, 0);
        sea.level.addFreshEntity(arrow);
        return arrow;
    }

    private static float lost(LivingEntity mob) {
        return mob.getMaxHealth() - mob.getHealth();
    }

    // The Flicker

    /** Blows from all sides and shots do nothing, and every blow is answered at once. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void parriesAndRipostes(GameTestHelper helper) {
        Sea sea = new Sea(helper, 0);
        sea.yard(SIZE, 60, 60, 0, 0);
        MithrilFlicker flicker = flicker(sea, Metal.MITHRIL, 0, 0);
        flicker.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        flicker.targetSelector.removeAllGoals(goal -> true);
        List<ServerPlayer> players = List.of(sea.player(2.2, YARD, 0), sea.player(-2.2, YARD, 0), sea.player(0, YARD, 2.2));
        ServerPlayer archer = sea.player(12, YARD, 0);
        for (ServerPlayer player : players) hold(player, Items.NETHERITE_SWORD);
        Arrow[] arrow = {null};
        sea.run(380, tick -> {
            // Nothing but answers.
            InvarTests.set(flicker, "rest", 1000);
            InvarTests.set(flicker, "dashRest", 1000);
            for (int i = 0; i < 3; i++) {
                ServerPlayer player = players.get(i);
                int since = tick - 70 - i * 30;
                if (since == 0) {
                    player.setHealth(20);
                    sea.hit(player, flicker);
                    helper.assertTrue(flicker.moves().is(Move.RIPOSTE), "no answer to " + i);
                }
                if (since == 2) helper.assertTrue(player.getHealth() == 20, "answered before it was struck");
                if (since == 6) helper.assertTrue(player.getHealth() < 20, "did not hit " + i + " from " + flicker.distanceTo(player) + " away");
            }
            if (tick < 160) {
                helper.assertTrue(flicker.getHealth() == flicker.getMaxHealth() && !flicker.guard().isBroken(), "hurt after " + tick);
                return false;
            }
            if (tick == 160) {
                arrow[0] = shoot(sea, archer, flicker, 5);
                archer.setHealth(20);
            }
            if (tick > 160 && tick < 175 && !arrow[0].isRemoved()) helper.assertTrue(!flicker.moves().is(Move.RIPOSTE), "stabs at somebody far away");
            if (tick == 175) {
                helper.assertTrue(arrow[0].isAlive() && arrow[0].position().subtract(flicker.position()).dot(new Vec3(1, 0, 0)) > 0.8, "the arrow did not bounce off: " + sea.offset(arrow[0]));
                helper.assertTrue(lost(flicker) == 0 && lost(archer) == 0, "somebody got hurt");
            }
            if (tick < 180) return false;
            // What nobody can beat aside.
            flicker.invulnerableTime = 0;
            helper.assertTrue(flicker.hurt(sea.level.damageSources().indirectMagic(archer, archer), 1), "parries magic");
            flicker.invulnerableTime = 0;
            helper.assertTrue(flicker.hurt(sea.level.damageSources().explosion(archer, archer), 1), "parries a blast");
            flicker.invulnerableTime = 0;
            helper.assertTrue(flicker.hurt(sea.level.damageSources().thorns(players.get(0)), 1), "parries thorns");
            helper.assertTrue(lost(flicker) == 3, "lost " + lost(flicker));
            return true;
        });
    }

    /** An axe gets through, and for five seconds so does everything else. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void axesBreakTheGuard(GameTestHelper helper) {
        Sea sea = new Sea(helper, 1);
        sea.yard(SIZE, 60, 60, 0, 0);
        for (boolean large : new boolean[]{false, true}) {
            double z = large ? 8 : -8;
            Mob mob = tough(large ? blaze(sea, Metal.MITHRIL, 0, z) : flicker(sea, Metal.MITHRIL, 0, z), 100);
            mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            mob.targetSelector.removeAllGoals(goal -> true);
            mob.goalSelector.removeAllGoals(goal -> true);
        }
        MithrilFlicker flicker = sea.level.getEntitiesOfClass(MithrilFlicker.class, MetalTests.around(sea)).get(0);
        MithrilBlaze blaze = sea.level.getEntitiesOfClass(MithrilBlaze.class, MetalTests.around(sea)).get(0);
        ServerPlayer first = sea.player(2, YARD, -8), second = sea.player(2, YARD, 8);
        int[] back = {-1};
        sea.run(380, tick -> {
            InvarTests.set(blaze, "rest", 1000);
            for (ServerPlayer player : List.of(first, second)) {
                Mob mob = player == first ? flicker : blaze;
                MithrilGuard guard = player == first ? flicker.guard() : blaze.guard();
                player.setHealth(20);
                if (tick == 40) {
                    hold(player, Items.IRON_AXE);
                    sea.hit(player, mob);
                    helper.assertTrue(guard.isBroken() && lost(mob) > 0, "stood its ground against an axe");
                }
                if (tick == 90) {
                    hold(player, Items.IRON_SWORD);
                    float before = mob.getHealth();
                    sea.hit(player, mob);
                    helper.assertTrue(mob.getHealth() < before && !(mob == flicker && flicker.moves().is(Move.RIPOSTE)), "parries with a broken guard");
                }
                if (tick == 120) helper.assertTrue(guard.isBroken(), "back too early");
                if (tick == 145) {
                    helper.assertFalse(guard.isBroken(), "still broken");
                    float before = mob.getHealth();
                    sea.hit(player, mob);
                    helper.assertTrue(mob.getHealth() == before, "does not parry again");
                    back[0] = tick;
                }
            }
            return tick > 160;
        });
    }

    /** It stays close, and gets behind somebody who does not turn around. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void getsBehind(GameTestHelper helper) {
        Sea sea = new Sea(helper, 2);
        sea.yard(SIZE, 60, 60, 0, 0);
        MithrilFlicker flicker = flicker(sea, Metal.MITHRIL, 6, 0);
        Husk husk = dummy(sea, EntityType.HUSK, 0, 0);
        int[] counts = {0, 0, 0, 0, -1};
        double[] fastest = {0};
        Vec3[] last = {null};
        sea.run(480, tick -> {
            flicker.setTarget(husk);
            // It looks at where it comes from all the time.
            husk.setYRot(-90);
            husk.setYHeadRot(-90);
            husk.setYBodyRot(-90);
            Vec3 at = sea.offset(flicker).subtract(sea.offset(husk));
            if (last[0] != null) fastest[0] = Math.max(fastest[0], at.subtract(last[0]).horizontalDistance());
            last[0] = at;
            // The first one may well be on its way there.
            if (flicker.moves().is(Move.SIDESTEP) && flicker.moves().ticks() == 1) counts[3]++;
            if (counts[4] < 0) {
                if (at.horizontalDistance() < 3) counts[4] = tick;
                helper.assertTrue(tick < 120, "does not come");
                return false;
            }
            counts[0]++;
            if (at.horizontalDistance() < 3.2) counts[1]++;
            if (at.x < 0) counts[2]++;
            if (tick < counts[4] + 300) return false;
            DevTest.LOG.info("There after {}: close in {} of {}, behind in {}, {} dashes, up to {} in a tick, did {}", counts[4], counts[1], counts[0], counts[2], counts[3], fastest[0], lost(husk));
            helper.assertTrue(counts[1] > counts[0] * 0.9, "keeps away");
            helper.assertTrue(counts[2] > counts[0] * 0.7, "does not get behind it");
            helper.assertTrue(counts[3] >= 1 && fastest[0] > 0.5, "does not dash");
            helper.assertTrue(lost(husk) > 20, "did only " + lost(husk));
            return true;
        });
    }

    /** Against somebody who always faces it, it dashes to and fro, also between walls, and does not fall off anything. A mob cannot follow that. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void dashesAround(GameTestHelper helper) {
        Sea sea = new Sea(helper, 3);
        sea.yard(4, 60, 60, 0, 0);
        MithrilFlicker flicker = flicker(sea, Metal.MITHRIL, 3, 0);
        Husk husk = dummy(sea, EntityType.HUSK, 0, 0);
        int[] counts = {0, 0};
        sea.run(600, tick -> {
            flicker.setTarget(husk);
            husk.lookAt(EntityAnchorArgument.Anchor.EYES, flicker.getEyePosition());
            husk.setYHeadRot(husk.getYRot());
            if (flicker.moves().is(Move.SIDESTEP) && flicker.moves().ticks() == 1) counts[0]++;
            helper.assertTrue(sea.offset(flicker).y > YARD - 0.6, "fell off at " + sea.offset(flicker));
            if (tick < 560) return false;
            DevTest.LOG.info("{} dashes in 28 s, did {}", counts[0], lost(husk));
            helper.assertTrue(counts[0] >= 8, "only " + counts[0] + " dashes");
            helper.assertTrue(lost(husk) > 30, "did only " + lost(husk));
            return true;
        });
    }

    /** Of its own accord it strikes at players who look at least a right angle past it, and at no others. */
    @GameTest(template = "pad", timeoutTicks = 600)
    public static void strikesFromTheSide(GameTestHelper helper) {
        Sea sea = new Sea(helper, 11);
        sea.yard(SIZE, 60, 60, 0, 0);
        MithrilFlicker flicker = flicker(sea, Metal.MITHRIL, 2, 0);
        flicker.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        ServerPlayer player = sea.player(0, YARD, 0);
        float[] lost = {0};
        int[] dashes = {0, 0};
        sea.run(560, tick -> {
            // The first moments nothing can hurt them.
            if (tick < 70) return false;
            // It stays on this side, and they turn away from it more and more. In the end it is free, and they follow it with their eyes.
            int time = tick - 70, part = time / 70;
            float off = new float[]{0, 60, 80, 100, 180, -100, 0}[part];
            if (part < 6) flicker.moveTo(sea.origin.add(2, YARD, 0));
            else flicker.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.23);
            flicker.setTarget(player);
            player.moveTo(sea.origin.add(0, YARD, 0));
            Vec3 way = flicker.position().subtract(player.position());
            float yaw = (float) Math.toDegrees(Math.atan2(way.z, way.x)) - 90 + off;
            player.setYRot(yaw);
            player.setYHeadRot(yaw);
            player.setYBodyRot(yaw);
            if (flicker.moves().is(Move.SIDESTEP) && flicker.moves().ticks() == 1) dashes[part < 6 ? 0 : 1]++;
            // What it has begun before they turned does not count.
            if (time % 70 > 14) lost[0] += lost(player);
            player.setHealth(player.getMaxHealth());
            if (time % 70 < 69) return false;
            DevTest.LOG.info("Player turned {} degrees away from it: lost {}, dashes {}", off, lost[0], dashes);
            if (Math.abs(off) < 90) helper.assertTrue(lost[0] == 0, "struck a player who looks only " + off + " degrees past it");
            else helper.assertTrue(lost[0] > 3, "did only " + lost[0] + " to a player who looks " + off + " degrees past it");
            lost[0] = 0;
            if (part == 6) helper.assertTrue(dashes[1] > 0, "does not even try to get behind them");
            return part == 6;
        });
    }

    // The blaze

    /** Its sweeps leave images, and those become sparks that take away what helps somebody, but not what harms them. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void sweepsAndSparks(GameTestHelper helper) {
        Sea sea = new Sea(helper, 4);
        sea.yard(SIZE, 60, 60, 0, 0);
        MithrilBlaze blaze = blaze(sea, Metal.MITHRIL, 7, 0);
        Husk husk = dummy(sea, EntityType.HUSK, 0, 0);
        Set<Integer> images = new HashSet<>(), sparks = new HashSet<>();
        double[] seen = {0, 0, 0, 100, 0};
        int[] at = {-1, 0, 0};
        Vec3[] last = {null};
        sea.run(680, tick -> {
            blaze.setTarget(husk);
            if (tick % 40 == 0) {
                husk.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 4000));
                husk.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 4000));
                husk.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 4000));
            }
            for (Afterimage image : sea.level.getEntitiesOfClass(Afterimage.class, MetalTests.around(sea))) {
                if (images.add(image.getId())) helper.assertTrue(image.sparks(0) < 0, "already a spark");
                if (image.sparks(0) >= 0) sparks.add(image.getId());
            }
            if (!husk.hasEffect(MobEffects.MOVEMENT_SPEED) && at[0] < 0) {
                at[0] = tick;
                helper.assertTrue(!husk.hasEffect(MobEffects.FIRE_RESISTANCE) && husk.hasEffect(MobEffects.WEAKNESS), "left with " + husk.getActiveEffects());
            }
            Vec3 way = blaze.position().subtract(husk.position());
            if (blaze.moves().is(Move.SWEEP) && blaze.moves().phase() == 1) {
                if (blaze.moves().ticks() == 1) at[1]++;
                if (last[0] != null) {
                    seen[0] = Math.max(seen[0], blaze.position().distanceTo(last[0]));
                    seen[1] += blaze.position().distanceTo(last[0]);
                    double turned = Math.abs(net.minecraft.util.Mth.wrapDegrees(Math.toDegrees(Math.atan2(way.z, way.x) - Math.atan2(last[0].z - husk.getZ(), last[0].x - husk.getX()))));
                    seen[2] += turned;
                }
                seen[3] = Math.min(seen[3], way.horizontalDistance());
                last[0] = blaze.position();
            } else last[0] = null;
            if (tick < 660) return false;
            DevTest.LOG.info("{} sweeps, {} images, {} sparks, up to {} a tick, {} blocks and {} degrees in all, never closer than {}, cleansed after {}, did {}", at[1], images.size(), sparks.size(), seen[0], seen[1], seen[2], seen[3], at[0], lost(husk));
            helper.assertTrue(at[1] >= 4, "only " + at[1] + " sweeps");
            helper.assertTrue(images.size() >= at[1] * 3 && sparks.size() >= images.size() * 0.8, images.size() + " images, " + sparks.size() + " sparks");
            helper.assertTrue(seen[2] / at[1] > 90, "hardly gets around");
            helper.assertTrue(at[0] > 0, "never cleansed");
            helper.assertTrue(lost(husk) > 10 && lost(husk) <= sparks.size() * 2 + 1, "did " + lost(husk));
            return true;
        });
    }

    /** A shield keeps the sparks off. */
    @GameTest(template = "pad", timeoutTicks = 300)
    public static void shieldsStopSparks(GameTestHelper helper) {
        Sea sea = new Sea(helper, 5);
        sea.yard(SIZE, 60, 60, 0, 0);
        MithrilBlaze blaze = blaze(sea, Metal.MITHRIL, 8, 0);
        blaze.setNoAi(true);
        ServerPlayer player = sea.player(0, YARD, 0);
        player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 4000));
        int[] gone = {-1};
        sea.run(280, tick -> {
            if (tick == 5) player.startUsingItem(InteractionHand.OFF_HAND);
            if (tick == 20) InvarTests.call(blaze, "leaveImage", sea.level, player);
            List<Afterimage> sparks = sea.level.getEntitiesOfClass(Afterimage.class, MetalTests.around(sea));
            if (!sparks.isEmpty()) player.lookAt(EntityAnchorArgument.Anchor.EYES, sparks.get(0).position());
            if (tick < 100 && tick > 20 && sparks.isEmpty() && gone[0] < 0) gone[0] = tick;
            if (tick < 120) return false;
            helper.assertTrue(gone[0] > 0 && player.isBlocking(), "the spark never came");
            helper.assertTrue(lost(player) == 0 && player.hasEffect(MobEffects.MOVEMENT_SPEED), "went through the shield");
            return true;
        });
    }

    /** It waits until somebody strikes it, and then they are on its lance until they have hurt it enough. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void impales(GameTestHelper helper) {
        Sea sea = new Sea(helper, 6);
        sea.yard(SIZE, 60, 60, 0, 0);
        MithrilBlaze blaze = blaze(sea, Metal.MITHRIL, 6, 0);
        ServerPlayer player = sea.player(0, YARD, 0);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        player.getFoodData().setFoodLevel(10);
        int[] at = {-1, -1, -1, 0};
        double[] highest = {0};
        float[] health = {0, 0};
        List<Float> pulses = new java.util.ArrayList<>();
        sea.run(880, tick -> {
            blaze.setTarget(player);
            player.invulnerableTime = Math.min(player.invulnerableTime, 10);
            if (at[0] < 0) {
                player.setHealth(200);
                helper.assertTrue(player.getVehicle() == null, "does not wait for anybody");
                if (!blaze.moves().is(Move.EN_GARDE) || blaze.moves().ticks() < 30 || blaze.distanceTo(player) > 4) return false;
                hold(player, Items.WOODEN_SWORD);
                float before = blaze.getHealth();
                sea.hit(player, blaze);
                helper.assertTrue(blaze.getHealth() == before && blaze.moves().is(Move.IMPALE), "does not answer");
                at[0] = tick;
                return false;
            }
            int since = tick - at[0];
            if (at[1] < 0) {
                helper.assertTrue(since < 12, "missed from " + blaze.distanceTo(player));
                if (player.getVehicle() != blaze) return false;
                at[1] = tick;
                health[0] = player.getHealth();
                helper.assertTrue(health[0] <= 200 - 8, "only did " + (200 - health[0]));
                health[1] = blaze.getHealth();
                return false;
            }
            since = tick - at[1];
            if (at[2] < 0) {
                // Whoever runs this puts the player back to where they were in every tick.
                highest[0] = Math.max(highest[0], sea.offset(blaze).y + blaze.hold(1).y - player.getBbHeight() / 2 - YARD);
                sea.put(player, sea.offset(blaze).x + blaze.hold(1).x, sea.offset(blaze).y + blaze.hold(1).y - player.getBbHeight() / 2, sea.offset(blaze).z + blaze.hold(1).z);
                if (since == 3) player.setShiftKeyDown(true);
                if (since == 8) player.setShiftKeyDown(false);
                if (player.getHealth() < health[0]) {
                    pulses.add(health[0] - player.getHealth());
                    health[0] = player.getHealth();
                }
                helper.assertTrue(player.getVehicle() == blaze, "off after " + since);
                if (since == 20) {
                    helper.assertTrue(player.canInteractWithEntity(blaze.getBoundingBox(), 0), "cannot reach it from " + player.getEyePosition().distanceTo(blaze.getEyePosition()));
                    helper.assertTrue(player.level().noCollision(player), "stuck in something");
                }
                if (since < 80) return false;
                // Not enough, and then it is. Its health does not change, even if there is hardly any left.
                blaze.setHealth(3);
                blaze.invulnerableTime = 0;
                blaze.hurt(sea.level.damageSources().playerAttack(player), 6);
                helper.assertTrue(player.getVehicle() == blaze, "lets go too early");
                blaze.invulnerableTime = 0;
                blaze.hurt(sea.level.damageSources().playerAttack(player), 4.5F);
                helper.assertTrue(player.getVehicle() == null, "does not let go");
                helper.assertTrue(blaze.isAlive() && blaze.getHealth() == 3, "has " + blaze.getHealth() + " health left");
                // From then on everything counts again.
                blaze.invulnerableTime = 0;
                blaze.hurt(sea.level.damageSources().magic(), 1);
                helper.assertTrue(blaze.getHealth() == 2, "still does not mind: " + blaze.getHealth());
                at[2] = tick;
                health[0] = (float) blaze.distanceTo(player);
                return false;
            }
            since = tick - at[2];
            if (since != 12) return false;
            DevTest.LOG.info("On the lance after {}, up to {} high, pulses {}, jumped from {} to {} away", at[1] - at[0], highest[0], pulses, health[0], blaze.distanceTo(player));
            helper.assertTrue(highest[0] > 2, "only got " + highest[0] + " high");
            helper.assertTrue(pulses.size() >= 4, "only " + pulses);
            for (int i = 1; i < pulses.size(); i++) helper.assertTrue(pulses.get(i) > pulses.get(i - 1), "no ramp: " + pulses);
            helper.assertTrue(blaze.distanceTo(player) > health[0] + 1.5, "does not get away");
            return true;
        });
    }

    /** Those who are too heavy only get struck, a shield helps against the lance, and below a ceiling nobody ends up in it. */
    @GameTest(template = "pad", timeoutTicks = 300)
    public static void lanceHasLimits(GameTestHelper helper) {
        Sea sea = new Sea(helper, 7);
        sea.yard(SIZE, 60, 60, 0, 0);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(sea.origin.add(-6, YARD + 3, 6)), BlockPos.containing(sea.origin.add(8, YARD + 3, 14)))) sea.level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
        MithrilBlaze[] blazes = new MithrilBlaze[3];
        for (int i = 0; i < 3; i++) {
            blazes[i] = blaze(sea, Metal.MITHRIL, 3, (i - 1) * 10);
            blazes[i].targetSelector.removeAllGoals(goal -> true);
            blazes[i].goalSelector.removeAllGoals(goal -> true);
        }
        Ravager ravager = dummy(sea, EntityType.RAVAGER, 0, -10);
        ServerPlayer blocker = sea.player(0, YARD, 0);
        blocker.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        Husk low = dummy(sea, EntityType.HUSK, 0, 10);
        LivingEntity[] foes = {ravager, blocker, low};
        boolean[] held = {false};
        sea.run(280, tick -> {
            if (tick == 5) blocker.startUsingItem(InteractionHand.OFF_HAND);
            blocker.lookAt(EntityAnchorArgument.Anchor.EYES, blazes[1].getEyePosition());
            if (tick < 20) return false;
            if (tick == 20) for (int i = 0; i < 3; i++) {
                InvarTests.set(blazes[i], "rest", 0);
                blazes[i].setTarget(foes[i]);
                helper.assertFalse(blazes[i].hurt(foes[i] == blocker ? sea.level.damageSources().playerAttack(blocker) : sea.level.damageSources().mobAttack(foes[i]), 3), "does not parry");
                helper.assertTrue(blazes[i].moves().is(Move.IMPALE), "does not answer " + i);
            }
            helper.assertTrue(!ravager.isPassenger() && !blocker.isPassenger(), "lifted one that it should not");
            if (low.getVehicle() == blazes[2]) {
                held[0] = true;
                helper.assertTrue(low.level().noCollision(low), "in the ceiling at " + sea.offset(low));
            }
            if (tick < 80) return false;
            helper.assertTrue(lost(ravager) >= 8, "hardly touched the ravager: " + lost(ravager));
            helper.assertTrue(lost(blocker) == 0, "went through the shield");
            helper.assertTrue(held[0], "did not get the one below the ceiling");
            return true;
        });
    }

    /** A tame one flicks sparks at its owner now and then, which take away what harms them and nothing else. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void cleansesItsOwner(GameTestHelper helper) {
        Sea sea = new Sea(helper, 8);
        sea.yard(SIZE, 60, 60, 0, 0);
        MithrilBlaze blaze = blaze(sea, Metal.MITHRIL, 4, 0);
        ServerPlayer owner = sea.player(0, YARD, 0), other = sea.player(2, YARD, 5);
        blaze.setData(Content.BOND, new Bond(owner.getUUID(), Bond.Order.FOLLOW, owner.blockPosition(), 0, Optional.empty()));
        for (ServerPlayer player : List.of(owner, other)) {
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40000));
            player.addEffect(new MobEffectInstance(MobEffects.POISON, 40000));
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40000));
        }
        Set<Integer> sparks = new HashSet<>();
        int[] clean = {-1};
        sea.run(880, tick -> {
            for (Afterimage image : sea.level.getEntitiesOfClass(Afterimage.class, MetalTests.around(sea))) {
                sparks.add(image.getId());
                helper.assertTrue(image.isGift(), "shoots at somebody");
            }
            other.setHealth(20);
            if (clean[0] < 0) {
                owner.setHealth(20);
                if (owner.hasEffect(MobEffects.POISON)) {
                    helper.assertTrue(tick < 260, "never comes");
                    return false;
                }
                clean[0] = tick;
                helper.assertTrue(!owner.hasEffect(MobEffects.WEAKNESS) && owner.hasEffect(MobEffects.MOVEMENT_SPEED), "left with " + owner.getActiveEffects());
            }
            helper.assertTrue(owner.getHealth() == 20, "hurt its owner");
            helper.assertTrue(other.hasEffect(MobEffects.POISON), "helps strangers");
            // It goes on without a reason, only not as often.
            if (sparks.size() < 2) return false;
            DevTest.LOG.info("Clean after {}, and the next spark after {}", clean[0], tick);
            return true;
        });
    }

    /** Two of them do not get anywhere, but nothing breaks. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void amongThemselves(GameTestHelper helper) {
        Sea sea = new Sea(helper, 9);
        sea.yard(SIZE, 60, 60, 0, 0);
        List<Mob> all = List.of(flicker(sea, Metal.MITHRIL, 0, 0), flicker(sea, Metal.MITHRIL, 3, 0), blaze(sea, Metal.MITHRIL, 0, 8), blaze(sea, Metal.MITHRIL, 5, 8));
        for (Mob mob : all) mob.targetSelector.removeAllGoals(goal -> true);
        int[] answers = {0};
        sea.run(480, tick -> {
            for (int i = 0; i < 4; i++) all.get(i).setTarget(all.get(i ^ 1));
            if (((MithrilFlicker) all.get(0)).moves().is(Move.RIPOSTE)) answers[0]++;
            helper.assertTrue(lost(all.get(0)) == 0 && lost(all.get(1)) == 0, "a Flicker got hurt");
            if (tick < 460) return false;
            helper.assertTrue(answers[0] > 10, "no duel");
            for (Entity mob : all) helper.assertTrue(sea.offset(mob).y > YARD - 1, mob + " is gone");
            return true;
        });
    }
}
