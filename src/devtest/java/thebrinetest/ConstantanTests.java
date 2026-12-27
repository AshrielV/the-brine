package thebrinetest;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.metal.ConstantanBlaze;
import io.github.ashrielv.thebrine.metal.ConstantanFlicker;
import io.github.ashrielv.thebrine.metal.ForceField;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static thebrinetest.MetalTests.blaze;
import static thebrinetest.MetalTests.flicker;
import static thebrinetest.Sea.YARD;

/** The constantan ones: the shield and what it pushes around, straight lines, and walls that close in on somebody or keep their master safe. */
@GameTestHolder("the_brine_constantan")
@PrefixGameTestTemplate(false)
public final class ConstantanTests {
    private static final int SIZE = 20;

    private ConstantanTests() {
    }

    private static <T extends Mob> T own(ServerPlayer owner, T mob) {
        mob.setData(Content.BOND, new Bond(owner.getUUID(), Bond.Order.WANDER, mob.blockPosition(), 0, Optional.empty()));
        return mob;
    }

    private static <T extends LivingEntity> T tough(T mob, double health) {
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        mob.setHealth((float) health);
        return mob;
    }

    /** Somebody who stays where they are, unless something moves them. */
    private static <T extends Mob> T still(Sea sea, EntityType<T> type, double x, double z) {
        T mob = sea.add(type, x, YARD, z);
        mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        return tough(mob, 400);
    }

    private static void stone(Sea sea, double x0, double y0, double z0, double x1, double y1, double z1) {
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(sea.origin.add(x0, YARD + y0, z0)), BlockPos.containing(sea.origin.add(x1, YARD + y1, z1)))) sea.level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
    }

    private static List<ForceField> fields(Sea sea) {
        return new ArrayList<>(sea.level.getEntitiesOfClass(ForceField.class, new AABB(BlockPos.containing(sea.origin.add(0, YARD, 0))).inflate(40), ForceField::stands));
    }

    // The Flicker

    /** Which way this is, or null if it is not along one of the axes. */
    private static Direction axis(Vec3 step) {
        Direction way = Direction.getNearest(step);
        return step.normalize().dot(Vec3.atLowerCornerOf(way.getNormal())) > 0.999 ? way : null;
    }

    /** Over a lip, up a stair and over a wall that is much too long to go around, and never along anything but the axes. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void fliesAlongAxes(GameTestHelper helper) {
        Sea sea = new Sea(helper, 0);
        sea.yard(SIZE, 60, 60, 0, 0);
        stone(sea, 9, 0, -SIZE, 9, 0, SIZE);
        stone(sea, 3, 0, -SIZE, 5, 0, SIZE);
        stone(sea, 3, 1, -SIZE, 4, 1, SIZE);
        stone(sea, 0, 0, -SIZE, 0, 5, SIZE);
        ConstantanFlicker flicker = flicker(sea, Metal.CONSTANTAN, 14, 3);
        flicker.goalSelector.removeAllGoals(goal -> true);
        Vec3 goal = sea.origin.add(-6, YARD, -4);
        Vec3[] last = {null};
        Direction[] line = {null};
        List<Direction> lines = new ArrayList<>();
        double[] top = {0};
        int[] still = {0};
        sea.run(680, tick -> {
            if (tick < 30) return false;
            if (tick % 20 == 0) flicker.getNavigation().moveTo(goal.x, goal.y, goal.z, 1);
            Vec3 at = flicker.position();
            Vec3 step = last[0] == null ? Vec3.ZERO : at.subtract(last[0]);
            last[0] = at;
            top[0] = Math.max(top[0], sea.offset(flicker).y - YARD);
            if (step.length() > 0.02) {
                Direction way = axis(step);
                helper.assertTrue(way != null, "goes " + step + " at " + sea.offset(flicker));
                if (way != line[0]) lines.add(way);
                line[0] = way;
                still[0] = 0;
            } else still[0]++;
            helper.assertTrue(still[0] < 25 || at.subtract(goal).horizontalDistance() < 1.7, "stuck at " + sea.offset(flicker));
            // The next block is close enough for any path.
            if (at.distanceTo(goal) > 1.7) return false;
            DevTest.LOG.info("Got there in {} ticks: {}, up to {}", tick - 30, lines, top[0]);
            helper.assertTrue(lines.contains(Direction.UP) && lines.contains(Direction.DOWN) && lines.size() <= 14 && top[0] >= 6 && top[0] < 8, lines + ", up to " + top[0]);
            return true;
        });
    }

    /** With no wall and no cliff around it comes down on somebody from above, and lets them out again in the end. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void pressesIntoGround(GameTestHelper helper) {
        Sea sea = new Sea(helper, 12);
        sea.yard(SIZE, 60, 60, 0, 0);
        ServerPlayer owner = sea.player(0, YARD, 9);
        ConstantanFlicker flicker = own(owner, flicker(sea, Metal.CONSTANTAN, 6, 1));
        Husk husk = still(sea, EntityType.HUSK, 0, 0);
        int[] stuck = {0}, done = {-1};
        double[] low = {0}, high = {0};
        sea.run(680, tick -> {
            husk.setTarget(null);
            low[0] = Math.min(low[0], sea.offset(husk).y - YARD);
            high[0] = Math.max(high[0], sea.offset(flicker).y - YARD);
            if (done[0] >= 0) {
                if (flicker.moves().is(Move.RAM)) return false;
                helper.assertTrue(Math.abs(sea.offset(husk).y - YARD) < 0.3 && !husk.isInWall(), "still down there, at " + sea.offset(husk));
                helper.assertTrue(husk.position().subtract(sea.origin).horizontalDistance() < 3, "pushed away to " + sea.offset(husk));
                DevTest.LOG.info("Buried after {} as deep as {}, from {}, lost {}, out again after {}", done[0], low[0], high[0], 400 - husk.getHealth(), tick - done[0]);
                return true;
            }
            flicker.setTarget(husk);
            if (husk.isInWall()) stuck[0]++;
            if (stuck[0] < 15) return false;
            helper.assertTrue(flicker.heading() == Direction.DOWN && low[0] < -1.6 && low[0] > -2.6, "only " + low[0] + " deep, pushed " + flicker.heading());
            helper.assertTrue(sea.offset(flicker).y > YARD - 0.1 && high[0] > 3, "the Flicker is at " + sea.offset(flicker) + ", was up at " + high[0]);
            done[0] = tick;
            return false;
        });
    }

    /** The wall is to the side of the victim, so it has to go to the other side first. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void pushesIntoWalls(GameTestHelper helper) {
        Sea sea = new Sea(helper, 1);
        sea.yard(SIZE, 60, 60, 0, 0);
        stone(sea, -6, 0, -6, 6, 4, -4);
        ServerPlayer owner = sea.player(0, YARD, 14);
        ConstantanFlicker flicker = own(owner, flicker(sea, Metal.CONSTANTAN, 7, 0));
        Husk husk = still(sea, EntityType.HUSK, 0, 0);
        int[] stuck = {0}, done = {-1};
        sea.run(680, tick -> {
            husk.setTarget(null);
            if (done[0] >= 0) {
                // It lets go in the end, and nobody has to stay in there.
                if (flicker.moves().is(Move.RAM)) return false;
                helper.assertFalse(husk.isInWall(), "still in the wall, at " + sea.offset(husk));
                helper.assertTrue(flicker.getZ() > husk.getZ() + 1, "does not back off");
                return true;
            }
            flicker.setTarget(husk);
            if (husk.isInWall()) stuck[0]++;
            if (stuck[0] < 25 && husk.getHealth() > 397) return false;
            float lost = 400 - husk.getHealth();
            DevTest.LOG.info("In the wall for {} ticks after {}, lost {}, at {}", stuck[0], tick, lost, sea.offset(husk));
            helper.assertTrue(husk.getLastDamageSource() != null && husk.getLastDamageSource().getMsgId().equals("inWall"), "hurt by " + husk.getLastDamageSource());
            helper.assertTrue(sea.offset(husk).z < -2.75, "not in the wall: " + sea.offset(husk));
            helper.assertTrue(!flicker.isInWall(), "went in there as well");
            done[0] = tick;
            return false;
        });
    }

    @GameTest(template = "pad", timeoutTicks = 700)
    public static void pushesOffCliffs(GameTestHelper helper) {
        Sea sea = new Sea(helper, 2);
        sea.yard(SIZE, 60, 60, 0, 0);
        ServerPlayer owner = sea.player(0, YARD, 0);
        ConstantanFlicker flicker = own(owner, flicker(sea, Metal.CONSTANTAN, 15, 6));
        Husk husk = still(sea, EntityType.HUSK, 16, 0);
        sea.run(680, tick -> {
            husk.setTarget(null);
            if (sea.offset(husk).y > YARD - 3) {
                flicker.setTarget(husk);
                return false;
            }
            DevTest.LOG.info("Over the edge after {}: {}, the Flicker at {}", tick, sea.offset(husk), sea.offset(flicker));
            helper.assertTrue(sea.offset(flicker).y > YARD - 0.5, "jumped after it");
            return true;
        });
    }

    /** Friends walk and shoot through the shield, and everybody else bumps into it. */
    @GameTest(template = "pad", timeoutTicks = 200)
    public static void friendsPassThrough(GameTestHelper helper) {
        Sea sea = new Sea(helper, 3);
        sea.yard(SIZE, 60, 60, 0, 0);
        ServerPlayer owner = sea.player(0, YARD, 5);
        ConstantanFlicker tame = own(owner, flicker(sea, Metal.CONSTANTAN, 0, 0)), wild = flicker(sea, Metal.CONSTANTAN, 0, -12);
        for (ConstantanFlicker flicker : List.of(tame, wild)) flicker.goalSelector.removeAllGoals(goal -> true);
        wild.targetSelector.removeAllGoals(goal -> true);
        Wolf wolf = still(sea, EntityType.WOLF, 4, 0);
        wolf.tame(owner);
        Husk foe = still(sea, EntityType.HUSK, -4, 0);
        Zombie friend = still(sea, EntityType.HUSK, 4, -12);
        for (Mob mob : List.of(wolf, foe, friend)) mob.targetSelector.removeAllGoals(goal -> true);
        Arrow[] arrows = new Arrow[2];
        sea.run(180, tick -> {
            if (tick < 40) return false;
            if (tick == 40) {
                helper.assertTrue(tame.shield() != null && wild.shield() != null, "no shield");
                tame.setTarget(foe);
                for (Mob mob : List.of(wolf, foe, friend)) mob.move(MoverType.SELF, new Vec3(mob == foe ? 8 : -8, 0, 0));
                helper.assertTrue(sea.offset(wolf).x < -3.9, "the wolf gets stuck at " + sea.offset(wolf));
                helper.assertTrue(sea.offset(friend).x < -3.9, "the monster gets stuck at " + sea.offset(friend));
                double x = sea.offset(foe).x;
                helper.assertTrue(x > -1.4 && x < -1.1, "the enemy gets to " + x);
                helper.assertFalse(owner.canCollideWith(tame.shield()), "in the way of its owner");
                helper.assertTrue(owner.canCollideWith(wild.shield()), "a wild one lets players through");
                foe.setPos(sea.origin.add(-5, YARD, 0));
                foe.setNoAi(true);
                wolf.discard();
                for (int i = 0; i < 2; i++) {
                    Arrow arrow = arrows[i] = new Arrow(sea.level, i == 0 ? owner : foe, new ItemStack(Items.ARROW), null);
                    arrow.setPos(sea.origin.add(i == 0 ? 4 : -2.5, YARD + 1.6, 0));
                    arrow.setNoGravity(true);
                    arrow.shoot(i == 0 ? -1 : 1, 0, 0, 1.2F, 0);
                    sea.level.addFreshEntity(arrow);
                }
                return false;
            }
            tame.setTarget(foe);
            if (tick < 70) return false;
            helper.assertTrue(foe.getHealth() < 400, "the arrow of the owner did not get through");
            helper.assertTrue(arrows[1].isRemoved() && tame.shield().health() < ConstantanFlicker.SHIELD && tame.getHealth() == tame.getMaxHealth(), "the other arrow is at " + sea.offset(arrows[1]) + ", shield " + tame.shield().health());
            return true;
        });
    }

    /** What the shield takes, what it does not mind, and what becomes of the Flicker without it. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void breaksDown(GameTestHelper helper) {
        Sea sea = new Sea(helper, 4);
        sea.yard(SIZE, 60, 60, 0, 0);
        ServerPlayer player = sea.player(3, YARD, 0);
        ConstantanFlicker flicker = flicker(sea, Metal.CONSTANTAN, 0, 0);
        flicker.goalSelector.removeAllGoals(goal -> true);
        int[] broke = {-1};
        int[] phases = new int[4];
        Vec3[] lies = {null};
        sea.run(380, tick -> {
            if (tick < 40) return false;
            var sources = sea.level.damageSources();
            if (tick == 40) {
                ForceField shield = flicker.shield();
                helper.assertTrue(shield != null && shield.health() == 20, "shield " + shield);
                helper.assertTrue(Math.abs(shield.getBoundingBox().getXsize() - shield.getBoundingBox().getYsize()) < 0.01 && Math.abs(shield.getBoundingBox().getXsize() - shield.getBoundingBox().getZsize()) < 0.01, "not a cube");
                flicker.hurt(sources.lightningBolt(), 50);
                shield.hurt(sources.lightningBolt(), 50);
                shield.hurt(sources.onFire(), 50);
                shield.hurt(sources.lava(), 50);
                shield.hurt(sources.source(Content.SHOCK, player), 50);
                helper.assertTrue(shield.health() == 20, "fire or lightning hurt it: " + shield.health());
                // Through the shield, as those with long arms would do it.
                flicker.hurt(sources.playerAttack(player), 12);
                shield.hurt(sources.playerAttack(player), 7.5F);
                helper.assertTrue(shield.stands() && Math.abs(shield.health() - 0.5) < 0.01, "after 19.5: " + shield.health());
                shield.hurt(sources.playerAttack(player), 1);
                helper.assertTrue(!shield.stands() && flicker.getHealth() == flicker.getMaxHealth(), "it stands");
                helper.assertTrue(flicker.moves().is(Move.DAZE) && flicker.isOut(), "does not mind");
                broke[0] = tick;
                lies[0] = flicker.position();
                return false;
            }
            if (flicker.moves().is(Move.DAZE)) {
                phases[flicker.moves().phase()]++;
                helper.assertTrue(flicker.shield() == null, "has a shield already");
                helper.assertTrue(flicker.position().subtract(lies[0]).horizontalDistance() < 0.3, "crawls away");
                if (tick == 60) {
                    flicker.hurt(sources.magic(), 4);
                    helper.assertTrue(flicker.getHealth() < flicker.getMaxHealth(), "still protected");
                }
                return false;
            }
            DevTest.LOG.info("Lay there for {}, got up in {}, shook its head for {} and squeezed for {}", phases[0], phases[1], phases[2], phases[3]);
            helper.assertTrue(Math.abs(phases[0] - 40) <= 1, "lay there for " + phases[0]);
            helper.assertTrue(phases[1] > 15 && phases[2] > 15 && phases[3] > 10, "too fast");
            helper.assertTrue(flicker.shield() != null && flicker.shield().health() == 20, "no new shield");
            return true;
        });
    }

    // The blaze

    private static IronGolem prey(Sea sea, double x, double z) {
        IronGolem golem = still(sea, EntityType.IRON_GOLEM, x, z);
        golem.targetSelector.removeAllGoals(goal -> true);
        return golem;
    }

    /** One wall after the other, the first one in between, and then all of them close in. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void wallsIn(GameTestHelper helper) {
        bashes(helper, 5, false);
    }

    @GameTest(template = "pad", timeoutTicks = 700)
    public static void bashesAgainstCeiling(GameTestHelper helper) {
        bashes(helper, 6, true);
    }

    private static void bashes(GameTestHelper helper, int place, boolean ceiling) {
        Sea sea = new Sea(helper, place);
        sea.yard(SIZE, 60, 60, 0, 0);
        if (ceiling) stone(sea, -SIZE, 5, -SIZE, SIZE, 5, SIZE);
        ConstantanBlaze blaze = blaze(sea, Metal.CONSTANTAN, 9, 0);
        IronGolem golem = prey(sea, 0, 0);
        List<Integer> raised = new ArrayList<>(), hits = new ArrayList<>();
        List<Double> heights = new ArrayList<>();
        int[] seen = {0}, freed = {-1};
        float[] health = {400};
        double[] top = {0}, narrow = {9};
        sea.run(680, tick -> {
            blaze.setTarget(golem);
            List<ForceField> fields = fields(sea);
            if (fields.size() > seen[0]) {
                raised.add(tick);
                if (seen[0] == 0) {
                    ForceField first = fields.get(0);
                    AABB box = first.getBoundingBox();
                    helper.assertTrue(first.side() == Direction.EAST && Math.abs(box.getYsize() - 3) < 0.01 && Math.abs(box.getZsize() - 3) < 0.01 && box.minX > golem.getX() && box.maxX < blaze.getX(), "the first one is on the side " + first.side() + ": " + box);
                }
                seen[0] = fields.size();
            }
            top[0] = Math.max(top[0], sea.offset(golem).y - YARD);
            if (golem.getHealth() < health[0]) {
                hits.add(tick);
                heights.add(sea.offset(golem).y - YARD);
                helper.assertTrue(health[0] - golem.getHealth() == 3, "lost " + (health[0] - golem.getHealth()));
                health[0] = golem.getHealth();
            }
            if (golem.getVehicle() instanceof ForceField lid) {
                AABB box = lid.getBoundingBox();
                narrow[0] = Math.min(narrow[0], box.getXsize());
                helper.assertTrue(fields.size() == 5, "only " + fields.size() + " walls");
                helper.assertFalse(golem.isInWall(), "in the ceiling");
            }
            if (hits.isEmpty() || golem.isPassenger() || !blaze.moves().is(Move.CRUSH) || blaze.moves().phase() < 2) return false;
            if (freed[0] < 0) freed[0] = tick;
            if (tick < freed[0] + 12) return false;
            DevTest.LOG.info("Walls at {}, hits at {} from {}, top {}, {} wide", raised, hits, heights, top[0], narrow[0]);
            helper.assertTrue(raised.size() == 5, raised.size() + " walls");
            for (int i = 1; i < 5; i++) helper.assertTrue(Math.abs(raised.get(i) - raised.get(i - 1) - 40) <= 6, "walls at " + raised);
            helper.assertTrue(Math.abs(narrow[0] - golem.getBbWidth() - 0.2) < 0.05, "it is " + narrow[0] + " wide");
            helper.assertTrue(hits.size() == 6, hits.size() + " hits");
            long high = heights.stream().filter(y -> y > 1).count();
            helper.assertTrue(ceiling ? high == 3 && top[0] > 2 && top[0] < 2.35 : high == 0 && top[0] > 2.4, high + " hits up there, top " + top[0]);
            helper.assertTrue(fields.isEmpty(), "walls are left");
            helper.assertTrue(Math.abs(sea.offset(golem).y - YARD) < 0.1, "ended up at " + sea.offset(golem));
            return true;
        });
    }

    /** Nine damage do not break a wall, and neither does any fire. Ten do, and then whoever was in there is free. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void brokenWallFrees(GameTestHelper helper) {
        Sea sea = new Sea(helper, 7);
        sea.yard(SIZE, 60, 60, 0, 0);
        ConstantanBlaze blaze = blaze(sea, Metal.CONSTANTAN, 9, 0);
        IronGolem golem = prey(sea, 0, 0);
        int[] broke = {-1};
        sea.run(480, tick -> {
            blaze.setTarget(golem);
            if (broke[0] < 0) {
                if (!(golem.getVehicle() instanceof ForceField lid) || blaze.moves().ticks() != 5) return false;
                var sources = sea.level.damageSources();
                ForceField wall = fields(sea).stream().filter(field -> field != lid).findFirst().orElseThrow();
                wall.hurt(sources.source(Content.SCORCH, golem), 100);
                wall.hurt(sources.mobAttack(golem), 9);
                helper.assertTrue(wall.stands() && golem.isPassenger(), "broke too early");
                wall.hurt(sources.mobAttack(golem), 1);
                helper.assertTrue(!wall.stands() && !golem.isPassenger(), "it does not let go");
                broke[0] = tick;
                return false;
            }
            if (tick < broke[0] + 15) return false;
            helper.assertTrue(fields(sea).isEmpty(), "the others still stand");
            return true;
        });
    }

    /** Badly hurt, it sits behind walls on all sides until it feels better. */
    @GameTest(template = "pad", timeoutTicks = 1100)
    public static void hides(GameTestHelper helper) {
        Sea sea = new Sea(helper, 8);
        sea.yard(SIZE, 60, 60, 0, 0);
        ConstantanBlaze blaze = blaze(sea, Metal.CONSTANTAN, 0, 0);
        IronGolem golem = prey(sea, 7, 0);
        int[] closed = {-1};
        sea.run(1080, tick -> {
            blaze.setTarget(golem);
            if (tick < 5) return false;
            if (tick == 5) blaze.setHealth(8);
            List<ForceField> fields = fields(sea);
            if (closed[0] < 0) {
                helper.assertTrue(tick < 160, "only " + fields.size() + " walls");
                if (tick == 45) helper.assertTrue(!fields.isEmpty() && fields.get(0).side() == Direction.EAST, "the first one is not in between: " + fields);
                if (fields.size() < 5) return false;
                closed[0] = tick;
                float before = blaze.getHealth();
                golem.setPos(blaze.position().add(2.5, -0.4, 0));
                blaze.hurt(sea.level.damageSources().mobAttack(golem), 5);
                helper.assertTrue(blaze.getHealth() == before, "gets hit through the wall");
                helper.assertTrue(fields(sea).stream().anyMatch(field -> field.health() == 5), "and that has nothing");
                DevTest.LOG.info("Behind walls after {}", tick - 5);
                return false;
            }
            if (blaze.isHiding()) {
                helper.assertTrue(blaze.position().distanceTo(sea.origin.add(0, YARD + 0.6, 0)) < 3, "leaves its walls");
                return false;
            }
            DevTest.LOG.info("Out again after {} with {} health", tick - closed[0], blaze.getHealth());
            helper.assertTrue(blaze.getHealth() >= 0.7 * blaze.getMaxHealth(), "comes out with " + blaze.getHealth());
            return true;
        });
    }

    /** In a tunnel one wall is enough. */
    @GameTest(template = "pad", timeoutTicks = 300)
    public static void closesPassage(GameTestHelper helper) {
        Sea sea = new Sea(helper, 9);
        sea.yard(SIZE, 60, 60, 0, 0);
        // Three wide and three high, with an end at the back.
        stone(sea, -10, 0, -2, 12, 3, -2);
        stone(sea, -10, 0, 2, 12, 3, 2);
        stone(sea, -10, 3, -2, 12, 3, 2);
        stone(sea, -10, 0, -2, -10, 3, 2);
        ConstantanBlaze blaze = blaze(sea, Metal.CONSTANTAN, -5, 0);
        IronGolem golem = prey(sea, 5, 0);
        sea.run(280, tick -> {
            blaze.setTarget(golem);
            if (tick == 5) blaze.setHealth(8);
            if (tick < 160) return false;
            List<ForceField> fields = fields(sea);
            helper.assertTrue(fields.size() == 1 && blaze.isHiding(), fields.size() + " walls");
            AABB box = fields.get(0).getBoundingBox().move(sea.origin.reverse());
            DevTest.LOG.info("One wall at {}, the blaze at {}", box, sea.offset(blaze));
            helper.assertTrue(box.minZ <= -0.95 && box.maxZ >= 1.95 && box.minY <= YARD + 0.05 && box.maxY >= YARD + 2.95 && box.minX > sea.offset(blaze).x, "does not close it: " + box);
            golem.move(MoverType.SELF, new Vec3(-20, 0, 0));
            helper.assertTrue(golem.getX() > fields.get(0).getX(), "walks through");
            return true;
        });
    }

    /** Players who do not want to hold still have the most to do with the first wall. Nothing may go wrong when they leave. */
    @GameTest(template = "pad", timeoutTicks = 600)
    public static void startsOver(GameTestHelper helper) {
        Sea sea = new Sea(helper, 10);
        sea.yard(SIZE, 60, 60, 0, 0);
        ConstantanBlaze blaze = blaze(sea, Metal.CONSTANTAN, 0, 10);
        ServerPlayer player = tough(sea.player(0, YARD, 0), 100);
        int[] most = {0};
        sea.run(580, tick -> {
            blaze.setTarget(player);
            if (tick % 90 == 0) sea.put(player, tick / 90 % 2 == 0 ? 0 : 6, YARD, 0);
            List<ForceField> fields = fields(sea);
            most[0] = Math.max(most[0], fields.size());
            helper.assertTrue(fields.size() <= 6, fields.size() + " walls");
            helper.assertTrue(!blaze.moves().is(Move.CRUSH), "closes in on nobody");
            if (tick == 420) player.discard();
            if (tick < 560) return false;
            helper.assertTrue(most[0] >= 2 && fields.isEmpty(), most[0] + " at most, now " + fields.size());
            return true;
        });
    }

    @GameTest(template = "pad", timeoutTicks = 200)
    public static void regenerates(GameTestHelper helper) {
        Sea sea = new Sea(helper, 11);
        sea.yard(SIZE, 60, 60, 0, 0);
        ConstantanBlaze blaze = blaze(sea, Metal.CONSTANTAN, 0, 0);
        sea.run(180, tick -> {
            if (tick == 5) blaze.setHealth(18);
            if (tick < 150) return false;
            helper.assertTrue(blaze.getHealth() >= 22 && fields(sea).isEmpty(), "has " + blaze.getHealth());
            return true;
        });
    }
}
