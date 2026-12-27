package thebrinetest;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.metal.ZincBlaze;
import io.github.ashrielv.thebrine.metal.ZincFlicker;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.PortalInfo;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.ITeleporter;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static thebrinetest.MetalTests.blaze;
import static thebrinetest.MetalTests.dummy;
import static thebrinetest.MetalTests.flicker;
import static thebrinetest.Sea.YARD;

/** The zinc ones: darting about, sitting on somebody, batting shots away, and the cage. */
@GameTestHolder("the_brine_zinc")
@PrefixGameTestTemplate(false)
public final class ZincTests {
    private static final int SIZE = 26;

    private ZincTests() {
    }

    private static <T extends Mob> T give(ServerPlayer owner, T pet, Bond.Order order) {
        Content.BOND.set(pet, new Bond(owner.getUUID(), order, pet.blockPosition(), 0, Optional.empty()));
        return pet;
    }

    private static double speed(LivingEntity mob) {
        return mob.position().subtract(mob.xo, mob.yo, mob.zo).horizontalDistance();
    }

    // The Flicker

    /** Short and fast, with breaks in between, and not only in one direction. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void darts(GameTestHelper helper) {
        Sea sea = new Sea(helper, 0);
        sea.yard(SIZE, 60, 60, 0, 0);
        ZincFlicker flicker = flicker(sea, Metal.ZINC, 0, 0);
        int[] count = new int[3];
        double[] top = {0, 0};
        boolean[] was = {false};
        sea.run(660, tick -> {
            boolean darts = flicker.moves().is(Move.ZIP);
            if (darts && !was[0]) count[0]++;
            was[0] = darts;
            top[0] = Math.max(top[0], speed(flicker));
            top[1] = Math.max(top[1], sea.offset(flicker).horizontalDistance());
            if (speed(flicker) < 0.02) count[1]++;
            else if (!darts) count[2]++;
            if (tick < 600) return false;
            DevTest.LOG.info("ZINC: darted {} times in 30 s, {} blocks a tick at most, stood still for {} ticks and walked for {}, got {} blocks away", count[0], top[0], count[1], count[2], top[1]);
            helper.assertTrue(count[0] >= 9, "only darted " + count[0] + " times");
            helper.assertTrue(top[0] > 0.6, "never faster than " + top[0]);
            helper.assertTrue(count[1] > 200, "only stood still for " + count[1] + " ticks");
            helper.assertTrue(sea.offset(flicker).y > YARD - 1, "fell down");
            return true;
        });
    }

    /** It wants nothing to do with players, and does not hit back either. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void runsFromPlayers(GameTestHelper helper) {
        Sea sea = new Sea(helper, 1);
        sea.yard(SIZE, 60, 60, 0, 0);
        ZincFlicker flicker = flicker(sea, Metal.ZINC, 4, 0);
        ServerPlayer player = sea.player(0, YARD, 0);
        sea.run(360, tick -> {
            if (tick == 100) sea.hit(player, flicker);
            helper.assertTrue(flicker.getTarget() == null, "wants to fight");
            if (tick < 200) return false;
            double distance = flicker.distanceTo(player);
            DevTest.LOG.info("ZINC: ran {} blocks away", distance);
            helper.assertTrue(distance > 10, "only ran " + distance);
            helper.assertTrue(sea.damage(flicker, player) == 0, "hurt somebody");
            return true;
        });
    }

    /** It finds a monster and sits on it. That one is as good as armored, and it feels a tenth of what gets through. When the monster dies it snorts and goes. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void guardsMonsters(GameTestHelper helper) {
        Sea sea = new Sea(helper, 2);
        sea.yard(SIZE, 60, 60, 0, 0);
        ZincFlicker flicker = flicker(sea, Metal.ZINC, 0, 0);
        Husk husk = dummy(sea, 9, 3, 100);
        ServerPlayer player = sea.player(-12, YARD, 0);
        int armor = husk.getArmorValue();
        int[] at = {-1, -1, -1};
        float[] health = {0, 0};
        sea.run(660, tick -> {
            if (at[0] < 0) {
                if (flicker.getVehicle() == husk) at[0] = tick;
                return false;
            }
            int since = tick - at[0];
            if (since == 30) {
                helper.assertTrue(husk.getArmorValue() == armor + 20, "armor of " + husk.getArmorValue());
                helper.assertTrue(flicker.ward() == husk, "guards " + flicker.ward());
                double above = flicker.getBoundingBox().minY - husk.getBoundingBox().maxY;
                helper.assertTrue(above > 0 && above < 0.5 && flicker.getBbHeight() < 0.6, above + " above, " + flicker.getBbHeight() + " tall");
                health[0] = husk.getHealth();
                health[1] = flicker.getHealth();
                husk.invulnerableTime = 0;
                husk.hurt(sea.level.damageSources().playerAttack(player), 20);
                float lost = health[0] - husk.getHealth(), felt = health[1] - flicker.getHealth();
                DevTest.LOG.info("ZINC: sat down after {} ticks, a blow of 20 cost {} and the Flicker {}", at[0], lost, felt);
                helper.assertTrue(lost < 11 && lost > 5, "a blow of 20 cost " + lost);
                helper.assertTrue(Math.abs(felt - lost / 10) < 0.01, "felt " + felt + " of " + lost);
            }
            // Its head can still be hit.
            if (since == 50) {
                float before = flicker.getHealth();
                sea.hit(player, flicker);
                helper.assertTrue(flicker.getHealth() < before, "cannot be hit up there");
                helper.assertTrue(flicker.getVehicle() == husk, "was knocked off");
            }
            if (since == 60) {
                husk.invulnerableTime = 0;
                flicker.setHealth(5);
                husk.hurt(sea.level.damageSources().playerAttack(player), 5000);
                helper.assertTrue(husk.isDeadOrDying() && flicker.isAlive(), "died along with its monster");
            }
            if (since > 60 && at[1] < 0 && flicker.moves().is(Move.SNORT)) at[1] = tick;
            if (since > 60 && at[2] < 0 && !flicker.isPassenger()) at[2] = tick;
            if (since < 100) return false;
            DevTest.LOG.info("ZINC: snorted {} ticks after the end of its monster and left after {}", at[1] - at[0] - 60, at[2] - at[0] - 60);
            helper.assertTrue(at[1] > 0 && at[2] > at[1], "did not snort before it left");
            helper.assertTrue(flicker.getBbHeight() > 1, "still small");
            return true;
        });
    }

    /** Hurt badly enough it gives up on its monster, runs to the lava, goes under, and stays there until it feels better. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void hidesInLava(GameTestHelper helper) {
        Sea sea = new Sea(helper, 3);
        sea.yard(SIZE, 10, 0, 3, 3);
        ZincFlicker flicker = flicker(sea, Metal.ZINC, -3, 0);
        Husk husk = dummy(sea, -6, 0, 200);
        ServerPlayer player = sea.player(-9, YARD, 3);
        int[] at = {-1, -1, -1};
        int[] under = {0};
        float[] health = {0};
        sea.run(860, tick -> {
            if (at[0] < 0) {
                if (flicker.getVehicle() == husk) at[0] = tick;
                return false;
            }
            if (tick == at[0] + 20) flicker.hurt(sea.level.damageSources().playerAttack(player), flicker.getHealth() - 3);
            if (at[1] < 0 && tick > at[0] + 20 && !flicker.isPassenger()) at[1] = tick;
            if (at[1] < 0) return false;
            if (at[2] < 0) {
                if (flicker.isBathing()) {
                    at[2] = tick;
                    health[0] = flicker.getHealth();
                }
                return false;
            }
            int since = tick - at[2];
            // The player comes after it, up to the edge.
            if (since == 10) sea.put(player, 5, YARD, 0);
            if (since > 60 && flicker.isEyeInFluid(FluidTags.LAVA)) under[0]++;
            if (since < 300) return false;
            DevTest.LOG.info("ZINC: left its monster at 3 health after {} ticks, was in the lava {} later, under it for {} of 240 ticks, {} blocks from the player, {} health after 300 ticks",
                    at[1] - at[0] - 20, at[2] - at[1], under[0], flicker.distanceTo(player), flicker.getHealth());
            helper.assertTrue(under[0] > 180, "only under for " + under[0] + " ticks");
            helper.assertTrue(flicker.distanceTo(player) > 4, "only " + flicker.distanceTo(player) + " blocks away");
            float healed = flicker.getHealth() - health[0];
            helper.assertTrue(healed >= 6 && healed <= 8, "healed " + healed);
            return true;
        });
    }

    /** One health in 4 seconds, two in lava. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void regenerates(GameTestHelper helper) {
        Sea sea = new Sea(helper, 4);
        sea.yard(SIZE, 0, 0, 2, 3);
        ZincFlicker dry = flicker(sea, Metal.ZINC, 12, 0), wet = flicker(sea, Metal.ZINC, 0, 0);
        wet.setPos(sea.origin.add(0, YARD - 1, 0));
        dry.setHealth(3);
        wet.setHealth(3);
        float[] start = {0, 0};
        int[] began = {-1};
        sea.run(480, tick -> {
            // Not on its own feet, or it would look for the lava as well.
            dry.setPos(sea.origin.add(12, YARD, 0));
            wet.setPos(sea.origin.add(0, YARD - 1, 0));
            if (began[0] < 0) {
                if (tick > 5 && dry.tickCount % 80 == 1 && wet.tickCount % 80 == dry.tickCount % 80) {
                    began[0] = tick;
                    start[0] = dry.getHealth();
                    start[1] = wet.getHealth();
                }
                return false;
            }
            if (tick < began[0] + 240) return false;
            float one = dry.getHealth() - start[0], two = wet.getHealth() - start[1];
            DevTest.LOG.info("ZINC: healed {} on land and {} in lava within 12 s", one, two);
            helper.assertTrue(one == 3 && two == 6, "healed " + one + " and " + two);
            return true;
        });
    }

    /** One on top of the other. Both feel all of it, and if the lower one dies the other one takes its place. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void stacks(GameTestHelper helper) {
        Sea sea = new Sea(helper, 5);
        sea.yard(SIZE, 60, 60, 0, 0);
        Husk husk = dummy(sea, 5, 0, 200);
        ZincFlicker one = flicker(sea, Metal.ZINC, 0, 2), two = flicker(sea, Metal.ZINC, 0, -2);
        int armor = husk.getArmorValue();
        int[] at = {-1};
        sea.run(660, tick -> {
            if (at[0] < 0) {
                if (one.ward() == husk && two.ward() == husk) at[0] = tick;
                return false;
            }
            int since = tick - at[0];
            ZincFlicker lower = one.getVehicle() == husk ? one : two, upper = lower == one ? two : one;
            if (since == 20) {
                helper.assertTrue(upper.getVehicle() == lower && upper.storey() == 1, "no stack");
                helper.assertTrue(husk.getArmorValue() == armor + 40, "armor of " + husk.getArmorValue());
                float before = husk.getHealth(), first = lower.getHealth(), second = upper.getHealth();
                husk.hurt(sea.level.damageSources().generic(), 1);
                husk.invulnerableTime = 0;
                husk.hurt(sea.level.damageSources().mobAttack(husk), 30);
                float lost = before - husk.getHealth();
                DevTest.LOG.info("ZINC: two of them after {} ticks, a blow of 30 cost {}, and them {} and {}", at[0], lost, first - lower.getHealth(), second - upper.getHealth());
                helper.assertTrue(Math.abs(first - lower.getHealth() - lost / 10) < 0.01 && Math.abs(second - upper.getHealth() - lost / 10) < 0.01, "did not both feel it");
            }
            if (since == 40) lower.hurt(sea.level.damageSources().generic(), 100);
            if (since < 45) return false;
            helper.assertTrue(upper.isAlive() && upper.ward() == husk || lower.isAlive() && lower.getVehicle() == husk, "nobody took over");
            helper.assertTrue(husk.getArmorValue() == armor + 20, "armor of " + husk.getArmorValue() + " with one left");
            return true;
        });
    }

    /** It gets on its owner by itself, gets off when they click on it, and only comes back when it is told to follow. It is saved with the world meanwhile. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void ridesItsOwner(GameTestHelper helper) {
        Sea sea = new Sea(helper, 6);
        sea.yard(SIZE, 60, 60, 0, 0);
        ServerPlayer owner = sea.player(0, YARD, 0);
        ZincFlicker flicker = give(owner, flicker(sea, Metal.ZINC, 8, 0), Bond.Order.FOLLOW);
        int[] at = {-1, -1};
        sea.run(660, tick -> {
            if (at[0] < 0) {
                if (flicker.getVehicle() == owner) at[0] = tick;
                return false;
            }
            int since = tick - at[0];
            if (since == 90) {
                helper.assertTrue(owner.getArmorValue() == 20, "armor of " + owner.getArmorValue());
                CompoundTag tag = new CompoundTag();
                helper.assertTrue(flicker.shouldBeSaved() && flicker.save(tag) && tag.contains("id"), "would get lost in a crash");
                float before = owner.getHealth(), its = flicker.getHealth();
                owner.invulnerableTime = 0;
                owner.hurt(sea.level.damageSources().mobAttack(flicker(sea, Metal.IRON, 20, 20)), 10);
                float lost = before - owner.getHealth(), felt = its - flicker.getHealth();
                DevTest.LOG.info("ZINC: on its owner after {} ticks, a blow of 10 cost them {} and it {}", at[0], lost, felt);
                helper.assertTrue(lost > 2 && lost < 5 && Math.abs(felt - lost / 10) < 0.01, "cost " + lost + " and " + felt);
                // Even under water it is safe up there.
                helper.assertTrue(!flicker.isSensitiveToWater(), "would not survive a bath");
            }
            if (since == 100) {
                owner.interactOn(flicker, InteractionHand.MAIN_HAND);
                helper.assertTrue(Bond.of(flicker).order() == Bond.Order.STAY, "order is " + Bond.of(flicker).order());
            }
            if (since == 103) helper.assertTrue(!flicker.isPassenger(), "still sits there");
            if (since > 103 && since < 240) helper.assertTrue(!flicker.isPassenger(), "came back by itself");
            if (since == 240) {
                DevTest.LOG.info("ZINC: got off, {} blocks from its owner", flicker.distanceTo(owner));
                helper.assertTrue(flicker.distanceTo(owner) < 5 && flicker.distanceTo(owner) > 0.4, flicker.distanceTo(owner) + " blocks away");
                owner.interactOn(flicker, InteractionHand.MAIN_HAND);
            }
            if (since < 240 || at[1] < 0 && flicker.getVehicle() != owner) return false;
            DevTest.LOG.info("ZINC: back on its owner {} ticks after it was told to follow", since - 240);
            return true;
        });
    }

    /** Through a portal as well. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void comesAlong(GameTestHelper helper) {
        Sea sea = new Sea(helper, 7);
        sea.yard(SIZE, 60, 60, 0, 0);
        ServerPlayer owner = Sea.join(sea.level, "traveler");
        owner.moveTo(sea.origin.add(0, YARD, 0));
        ZincFlicker flicker = give(owner, flicker(sea, Metal.ZINC, 3, 0), Bond.Order.FOLLOW);
        ServerLevel far = sea.level.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, new ResourceLocation("the_brine_devtest:ocean")));
        BlockPos there = BlockPos.containing(sea.origin.x, 200, sea.origin.z);
        // Nobody plays there, so somebody has to make sure that time passes.
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) far.setChunkForced((there.getX() >> 4) + x, (there.getZ() >> 4) + z, true);
        for (BlockPos pos : BlockPos.betweenClosed(there.offset(-4, -1, -4), there.offset(4, 4, 4))) far.setBlock(pos, (pos.getY() < 200 ? Blocks.NETHERRACK : Blocks.AIR).defaultBlockState(), 2);
        int[] at = {-1};
        sea.run(660, tick -> {
            owner.doTick();
            if (at[0] < 0) {
                if (flicker.getVehicle() != owner) return false;
                at[0] = tick;
            }
            if (tick == at[0] + 20) owner.changeDimension(far, new ITeleporter() {
                @Override
                public PortalInfo getPortalInfo(Entity entity, ServerLevel to, java.util.function.Function<ServerLevel, PortalInfo> usual) {
                    return new PortalInfo(Vec3.atBottomCenterOf(there), Vec3.ZERO, 0, 0);
                }
            });
            if (tick < at[0] + 40) return false;
            List<? extends ZincFlicker> found = far.getEntitiesOfClass(ZincFlicker.class, owner.getBoundingBox().inflate(12));
            DevTest.LOG.info("ZINC: {} came along, on its owner again: {}", found.size(), owner.getFirstPassenger());
            helper.assertTrue(found.size() == 1 && flicker.isRemoved(), found.size() + " over there, the old one removed: " + flicker.isRemoved());
            if (tick < at[0] + 200 && !(owner.getFirstPassenger() instanceof ZincFlicker)) return false;
            helper.assertTrue(owner.getFirstPassenger() == found.get(0), "does not sit on its owner");
            found.get(0).discard();
            sea.level.getServer().getPlayerList().remove(owner);
            return true;
        });
    }

    // The blaze

    private static <T extends Projectile> T shoot(Sea sea, T shot, Vec3 from, Vec3 to, double speed, @Nullable LivingEntity shooter) {
        shot.setPos(from);
        shot.setOwner(shooter);
        shot.setDeltaMovement(to.subtract(from).normalize().scale(speed));
        shot.hasImpulse = true;
        sea.level.addFreshEntity(shot);
        return shot;
    }

    private static List<Projectile> volley(Sea sea, LivingEntity target, @Nullable LivingEntity shooter) {
        Vec3 to = target.getBoundingBox().getCenter();
        List<Projectile> shots = new ArrayList<>();
        shots.add(shoot(sea, new Arrow(EntityType.ARROW, sea.level), to.add(9, 0.5, 2), to.add(0, 0.2, 0), 2.4, shooter));
        shots.add(shoot(sea, new Arrow(EntityType.ARROW, sea.level), to.add(-3, 0.2, -8), to, 5, shooter));
        shots.add(shoot(sea, new Snowball(EntityType.SNOWBALL, sea.level), to.add(-7, 1, 3), to.add(0, 0.3, 0), 1.4, shooter));
        shots.add(shoot(sea, new SmallFireball(EntityType.SMALL_FIREBALL, sea.level), to.add(0, 0.5, 9), to, 1, shooter));
        return shots;
    }

    /** Nothing that flies hurts it. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void batsShotsAway(GameTestHelper helper) {
        Sea sea = new Sea(helper, 8);
        sea.yard(SIZE, 60, 60, 0, 0);
        ZincBlaze blaze = blaze(sea, Metal.ZINC, 0, 0);
        List<Projectile> shots = new ArrayList<>();
        int[] back = {0, 0};
        sea.run(460, tick -> {
            if (tick % 40 == 20 && tick < 400) {
                shots.clear();
                shots.addAll(volley(sea, blaze, null));
            }
            // Away from it by now, or gone.
            if (tick % 40 == 35 && tick < 400) for (Projectile shot : shots) {
                back[0]++;
                if (!shot.isRemoved() && shot.distanceTo(blaze) > 2) back[1]++;
            }
            helper.assertTrue(blaze.getHealth() == blaze.getMaxHealth(), "was hurt, " + blaze.getHealth() + " health left");
            helper.assertTrue(!blaze.isOnFire(), "burns");
            if (tick < 420) return false;
            DevTest.LOG.info("ZINC: {} of {} shots flew off", back[1], back[0]);
            helper.assertTrue(back[1] >= back[0] - 4, "only " + back[1] + " of " + back[0] + " shots flew off");
            return true;
        });
    }

    /** And nothing gets to its owner. */
    @GameTest(template = "pad", timeoutTicks = 600)
    public static void guardsItsOwner(GameTestHelper helper) {
        Sea sea = new Sea(helper, 9);
        sea.yard(SIZE, 60, 60, 0, 0);
        ServerPlayer owner = sea.player(0, YARD, 0);
        ZincBlaze blaze = give(owner, blaze(sea, Metal.ZINC, 8, 0), Bond.Order.FOLLOW);
        Husk far = dummy(sea, 16, 0, 100);
        double[] most = {0};
        sea.run(560, tick -> {
            if (tick < 100) return false;
            // Somebody shoots at them from over there.
            if (tick == 250) blaze.setTarget(far);
            most[0] = Math.max(most[0], blaze.distanceTo(owner));
            if (tick % 40 == 20 && tick < 480) volley(sea, owner, tick < 250 ? null : far);
            helper.assertTrue(owner.getHealth() == 20, "the owner was hurt at " + tick + ", " + owner.getHealth() + " health left");
            if (tick < 500) return false;
            DevTest.LOG.info("ZINC: guarded its owner from 10 volleys, {} blocks from them at most", most[0]);
            return true;
        });
    }

    /** Runs a cage from the start to the end of it. Returns how long it took, how high it got, and where the victim hit something. */
    private static void cage(Sea sea, ZincBlaze blaze, LivingEntity victim, int timeout, java.util.function.Predicate<double[]> check) {
        int[] at = {-1, -1};
        double[] facts = new double[5];
        Vec3[] from = {null};
        float[] health = {0};
        sea.run(timeout, tick -> {
            blaze.setTarget(at[1] < 0 ? victim : null);
            if (at[0] < 0) {
                if (victim.getVehicle() != blaze) return false;
                at[0] = tick;
                from[0] = victim.position();
            }
            if (at[1] < 0) {
                facts[0] = Math.max(facts[0], speed(blaze));
                facts[1] = Math.max(facts[1], victim.getY() - from[0].y);
                facts[3] = Math.max(facts[3], blaze.getY() - blaze.yo);
                double feet = victim.getY() - blaze.getY(), side = victim.position().subtract(blaze.position()).horizontalDistance();
                sea.helper.assertTrue(feet < 1 && feet > -3 && side < 1.6, "hangs " + side + " to the side and " + feet + " up");
                if (victim.getVehicle() == blaze) return false;
                at[1] = tick;
                health[0] = victim.getHealth();
                facts[2] = victim.getDeltaMovement().horizontalDistance();
                facts[4] = tick - at[0];
            }
            double[] now = {facts[0], facts[1], facts[2], facts[3], facts[4], tick - at[1], health[0] - victim.getHealth()};
            return check.test(now);
        });
    }

    private static Husk prisoner(Sea sea, double x, double y, double z) {
        Husk husk = sea.add(EntityType.HUSK, x, y, z);
        husk.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        husk.setHealth(200);
        return husk;
    }

    @GameTest(template = "pad", timeoutTicks = 700)
    public static void throwsIntoLava(GameTestHelper helper) {
        Sea sea = new Sea(helper, 10);
        sea.yard(SIZE, 14, 0, 2, 3);
        ZincBlaze blaze = blaze(sea, Metal.ZINC, -6, 0);
        Husk husk = prisoner(sea, -3, YARD, 0);
        cage(sea, blaze, husk, 660, facts -> {
            if (!husk.isInLava() && facts[5] < 60) return false;
            DevTest.LOG.info("ZINC: lava, flew {} and rose {} blocks a tick, took {} ticks, threw at {}, there after {}: {}", facts[0], facts[3], facts[4], facts[2], facts[5], sea.offset(husk));
            helper.assertTrue(husk.isInLava(), "landed at " + sea.offset(husk));
            helper.assertTrue(facts[2] > 0.4, "only thrown at " + facts[2]);
            helper.assertTrue(facts[0] > facts[3] * 1.8, "as fast upwards as sideways");
            return true;
        });
    }

    @GameTest(template = "pad", timeoutTicks = 700)
    public static void throwsOffCliffs(GameTestHelper helper) {
        Sea sea = new Sea(helper, 11);
        sea.yard(SIZE, 60, 60, 0, 0);
        int top = (int) sea.origin.y + YARD + 15;
        sea.platform(-24, 4, -6, 6, top);
        ZincBlaze blaze = sea.add((EntityType<ZincBlaze>) Content.blaze(Metal.ZINC), 0, YARD + 16.5, 0);
        Husk husk = prisoner(sea, 2, YARD + 16, 0);
        cage(sea, blaze, husk, 660, facts -> {
            if (!husk.onGround() && facts[5] < 100) return false;
            DevTest.LOG.info("ZINC: cliff, took {} ticks, threw at {}, fell for {} and lost {} health: {}", facts[4], facts[2], facts[5], facts[6], sea.offset(husk));
            helper.assertTrue(sea.offset(husk).y < YARD + 3, "landed at " + sea.offset(husk));
            helper.assertTrue(facts[6] > 8, "only lost " + facts[6]);
            helper.assertTrue(facts[1] < 8, "went up first");
            return true;
        });
    }

    @GameTest(template = "pad", timeoutTicks = 700)
    public static void dropsFromHighUp(GameTestHelper helper) {
        Sea sea = new Sea(helper, 12);
        sea.yard(SIZE, 60, 60, 0, 0);
        ZincBlaze blaze = blaze(sea, Metal.ZINC, 0, 0);
        Husk husk = prisoner(sea, 3, YARD, 0);
        cage(sea, blaze, husk, 660, facts -> {
            if (!husk.onGround() && facts[5] < 100) return false;
            DevTest.LOG.info("ZINC: nothing around, went up {} blocks in {} ticks, {} a tick, lost {} health", facts[1], facts[4], facts[3], facts[6]);
            helper.assertTrue(facts[1] > 18.5 && facts[1] < 22, "went up " + facts[1]);
            helper.assertTrue(facts[6] > 13, "only lost " + facts[6]);
            return true;
        });
    }

    /** Players do not get out by sneaking, but they can hit it, and when it dies they are free. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void cagesPlayers(GameTestHelper helper) {
        Sea sea = new Sea(helper, 13);
        sea.yard(SIZE, 60, 60, 0, 0);
        ZincBlaze blaze = blaze(sea, Metal.ZINC, 0, 0);
        ServerPlayer player = sea.player(3, YARD, 0);
        int[] at = {-1};
        sea.run(660, tick -> {
            if (tick < 80) {
                blaze.setTarget(null);
                return false;
            }
            player.setHealth(20);
            if (at[0] < 0) {
                blaze.setTarget(player);
                if (player.getVehicle() == blaze) at[0] = tick;
                return false;
            }
            int since = tick - at[0];
            helper.assertTrue(since > 25 || player.getVehicle() == blaze, "got out after " + since);
            if (since == 5) player.setShiftKeyDown(true);
            if (since == 10) player.setShiftKeyDown(false);
            if (since == 15) {
                helper.assertTrue(blaze.canRiderInteract() && player.canReach(blaze, 0), "cannot reach it");
                float before = blaze.getHealth();
                sea.hit(player, blaze);
                helper.assertTrue(blaze.getHealth() < before, "cannot be hit from inside");
            }
            if (since == 25) blaze.hurt(sea.level.damageSources().playerAttack(player), 1000);
            if (since < 27) return false;
            helper.assertTrue(player.getVehicle() == null, "still in there");
            DevTest.LOG.info("ZINC: caged a player, who hit it and got out when it died");
            return true;
        });
    }

    /** Some do not fit in there. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void swatsBigOnes(GameTestHelper helper) {
        Sea sea = new Sea(helper, 14);
        sea.yard(SIZE, 60, 60, 0, 0);
        ZincBlaze blaze = blaze(sea, Metal.ZINC, 0, 0);
        Ravager ravager = sea.add(EntityType.RAVAGER, 5, YARD, 0);
        ravager.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        ravager.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(0);
        sea.run(460, tick -> {
            blaze.setTarget(ravager);
            ravager.setTarget(null);
            helper.assertTrue(!ravager.isPassenger(), "caged a ravager");
            float lost = ravager.getMaxHealth() - ravager.getHealth();
            if (tick < 300) return false;
            DevTest.LOG.info("ZINC: swatted a ravager for {} in 15 s", lost);
            helper.assertTrue(lost > 15, "only hit it for " + lost);
            return true;
        });
    }
}
