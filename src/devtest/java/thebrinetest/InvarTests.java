package thebrinetest;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.entity.Flicker;
import io.github.ashrielv.thebrine.metal.ForceField;
import io.github.ashrielv.thebrine.metal.Forged;
import io.github.ashrielv.thebrine.metal.ForgedArms;
import io.github.ashrielv.thebrine.metal.Forgeling;
import io.github.ashrielv.thebrine.metal.Imitation;
import io.github.ashrielv.thebrine.metal.InvarBlaze;
import io.github.ashrielv.thebrine.metal.InvarFlicker;
import io.github.ashrielv.thebrine.metal.InvarRune;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.MetalBlaze;
import io.github.ashrielv.thebrine.metal.MetalMob;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.metal.NickelBlaze;
import io.github.ashrielv.thebrine.metal.RuneBurst;
import io.github.ashrielv.thebrine.metal.Scrap;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static thebrinetest.MetalTests.blaze;
import static thebrinetest.MetalTests.flicker;
import static thebrinetest.Sea.YARD;

/** The invar ones: signs in floors and walls, what a curious Flicker learns from others, and a smith with its forgelings. */
@GameTestHolder("the_brine_invar")
@PrefixGameTestTemplate(false)
public final class InvarTests {
    private static final int SIZE = 20;

    private InvarTests() {
    }

    // Looking behind the scenes

    private static Object value(Object on, String name) {
        try {
            return field(on, name).get(on);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    static Object call(Object on, String name, Object... with) {
        for (Class<?> type = on instanceof Class<?> c ? c : on.getClass(); type != null; type = type.getSuperclass()) {
            for (Method method : type.getDeclaredMethods()) {
                if (!method.getName().equals(name) || method.getParameterCount() != with.length || method.isBridge()) continue;
                try {
                    method.setAccessible(true);
                    return method.invoke(on instanceof Class<?> ? null : on, with);
                } catch (IllegalArgumentException ignored) {
                    // Another one of the same name.
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
        throw new IllegalStateException("no " + name);
    }

    private static Field field(Object on, String name) {
        for (Class<?> type = on.getClass(); type != null; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
            }
        }
        throw new IllegalStateException("no " + name);
    }

    static void set(Object on, String name, Object value) {
        try {
            field(on, name).set(on, value);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Nobody wants to wait for minutes until it feels like it. */
    static void hurry(Mob mob, String goal) {
        for (WrappedGoal wrapped : mob.goalSelector.getAvailableGoals()) if (wrapped.getGoal().getClass().getSimpleName().equals(goal)) set(wrapped.getGoal(), "wait", 0);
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

    private static <T extends Mob> T still(Sea sea, EntityType<T> type, double x, double z) {
        T mob = sea.add(type, x, YARD, z);
        mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        mob.targetSelector.removeAllGoals(goal -> true);
        return tough(mob, 400);
    }

    private static BlockPos at(Sea sea, double x, double y, double z) {
        return BlockPos.containing(sea.origin.add(x, YARD + y, z));
    }

    private static void fill(Sea sea, BlockState state, double x0, double y0, double z0, double x1, double y1, double z1) {
        for (BlockPos pos : BlockPos.betweenClosed(at(sea, x0, y0, z0), at(sea, x1, y1, z1))) sea.level.setBlock(pos, state, 2);
    }

    private static List<BlockPos> runes(Sea sea) {
        List<BlockPos> runes = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(at(sea, -SIZE, -1, -SIZE), at(sea, SIZE, 6, SIZE))) if (sea.level.getBlockState(pos).is(Content.INVAR_RUNE.get())) runes.add(pos.immutable());
        return runes;
    }

    private static List<Forgeling> forgelings(Sea sea) {
        return sea.level.getEntitiesOfClass(Forgeling.class, MetalTests.around(sea), Entity::isAlive);
    }

    // Signs

    /** It carves the ground and walls, up to four blocks high, but only whole blocks. */
    @GameTest(template = "pad", timeoutTicks = 2400)
    public static void carvesFloorsAndWalls(GameTestHelper helper) {
        Sea sea = new Sea(helper, 0);
        sea.yard(SIZE, 60, 60, 0, 0);
        // It cannot get out of there.
        for (int side = -1; side <= 1; side += 2) {
            fill(sea, Blocks.STONE.defaultBlockState(), -6, 0, side * 6, 6, 5, side * 6);
            fill(sea, Blocks.STONE.defaultBlockState(), side * 6, 0, -6, side * 6, 5, 6);
        }
        // Nothing for its ray: glass is whole, but slabs and stairs are not.
        fill(sea, Blocks.STONE_SLAB.defaultBlockState(), 5, 0, -5, 5, 0, 5);
        fill(sea, Blocks.STONE_STAIRS.defaultBlockState(), -4, 0, 5, 4, 0, 5);
        InvarFlicker flicker = flicker(sea, Metal.INVAR, 0, 0);
        double[] highest = {0};
        Set<Direction> faces = EnumSet.noneOf(Direction.class);
        int[] signs = {0, 0};
        sea.run(2380, tick -> {
            hurry(flicker, "Etch");
            if (flicker.moves().is(Move.ETCH) && flicker.moves().phase() == 1) {
                highest[0] = Math.max(highest[0], sea.offset(flicker).y - YARD);
                double off = Math.abs(Vec3.atLowerCornerOf(flicker.place()).add(InvarRune.middle(flicker.face())).subtract(flicker.position()).horizontalDistance() - (flicker.face() == Direction.UP ? 0 : 0.95));
                helper.assertTrue(off < 0.35, "carves " + flicker.face() + " from " + off + " away");
            }
            if (tick % 10 != 0) return false;
            int count = 0;
            for (BlockPos pos : runes(sea)) {
                BlockState state = sea.level.getBlockState(pos);
                Direction face = state.getValue(InvarRune.FACING);
                faces.add(face);
                helper.assertTrue(sea.level.getBlockState(pos.relative(face.getOpposite())).is(Blocks.STONE), "carved " + sea.level.getBlockState(pos.relative(face.getOpposite())));
                helper.assertTrue(state.getShape(sea.level, pos).max(Direction.Axis.X) > 0, "carved nothing");
                count++;
            }
            signs[0] = count;
            if (count < 6 || faces.size() < 2 || highest[0] < 1) return false;
            DevTest.LOG.info("{} signs after {} ticks on {}, up to {} above the ground", count, tick, faces, highest[0]);
            helper.assertTrue(count <= 16, count + " signs");
            return true;
        });
    }

    /** Every face in there that there is still room for a sign on, seen from the yard. */
    private static int bare(Sea sea, int size, int height) {
        int bare = 0;
        for (BlockPos pos : BlockPos.betweenClosed(at(sea, -size, 0, -size), at(sea, size, height - 1, size))) {
            for (Direction face : InvarRune.FACING.getPossibleValues()) if ((boolean) call(InvarRune.class, "isFree", sea.level, pos, face)) bare++;
        }
        return bare;
    }

    private static void walls(Sea sea, int size, int height) {
        for (int side = -size; side <= size; side += size * 2) {
            fill(sea, Blocks.STONE.defaultBlockState(), -size, 0, side, size, height - 1, side);
            fill(sea, Blocks.STONE.defaultBlockState(), side, 0, -size, side, height - 1, size);
        }
    }

    /** Given time, there is no place left without a sign. */
    @GameTest(template = "pad", timeoutTicks = 4100)
    public static void coversEverything(GameTestHelper helper) {
        Sea sea = new Sea(helper, 19);
        sea.yard(SIZE, 60, 60, 0, 0);
        walls(sea, 2, 6);
        List<Mob> flickers = List.of(flicker(sea, Metal.INVAR, -1, 0), flicker(sea, Metal.INVAR, 1, 0), flicker(sea, Metal.INVAR, 0, 1));
        int[] most = {0};
        sea.run(4000, tick -> {
            flickers.forEach(flicker -> hurry(flicker, "Etch"));
            if (tick % 20 != 0) return false;
            int count = runes(sea).size(), bare = bare(sea, 1, 6);
            if (tick % 400 == 0) DevTest.LOG.info("{} signs after {} ticks, {} places are still bare", count, tick, bare);
            most[0] = Math.max(most[0], count);
            if (bare > 0) return false;
            DevTest.LOG.info("Everything is covered after {} ticks, with {} signs", tick, count);
            // The ground, and five more rows of what is along the walls.
            helper.assertTrue(count == 9 + 5 * 8, count + " signs");
            return true;
        });
    }

    /** When everything around it is covered, it goes to what is left farther away, and at last to what is high up. */
    @GameTest(template = "pad", timeoutTicks = 1900)
    public static void findsTheLastPlaces(GameTestHelper helper) {
        Sea sea = new Sea(helper, 20);
        sea.yard(SIZE, 60, 60, 0, 0);
        walls(sea, 7, 11);
        // Where it can get from one to the next, in the order in which it is supposed to.
        BlockPos far = at(sea, 5, 0, -5), low = at(sea, 6, 2, 4), high = at(sea, -6, 9, 2);
        for (BlockPos pos : BlockPos.betweenClosed(at(sea, -6, 0, -6), at(sea, 6, 10, 6))) {
            if (pos.equals(far) || pos.equals(low) || pos.equals(high)) continue;
            for (Direction face : InvarRune.FACING.getPossibleValues()) if ((boolean) call(InvarRune.class, "isFree", sea.level, pos, face)) carve(sea, pos.immutable(), face, 0, null);
        }
        helper.assertTrue(bare(sea, 6, 11) == 3, bare(sea, 6, 11) + " places");
        InvarFlicker flicker = flicker(sea, Metal.INVAR, 0, 0);
        List<String> order = new ArrayList<>();
        sea.run(1850, tick -> {
            hurry(flicker, "Etch");
            for (BlockPos pos : List.of(far, low, high)) {
                String name = pos == far ? "far" : pos == low ? "low" : "high";
                if (!order.contains(name) && sea.level.getBlockState(pos).is(Content.INVAR_RUNE.get())) {
                    order.add(name);
                    DevTest.LOG.info("The {} one after {} ticks", name, tick);
                }
            }
            if (order.size() < 3) return false;
            helper.assertTrue(order.getLast().equals("high"), "went up first: " + order);
            helper.assertTrue(bare(sea, 6, 11) == 0, "not all of them");
            return true;
        });
    }

    private static void carve(Sea sea, BlockPos pos, Direction face, int sign, UUID owner) {
        sea.helper.assertTrue((boolean) call(InvarRune.class, "carve", sea.level, pos, face, sign, owner), "cannot carve " + face);
    }

    /** Wild ones hit players and pets but no monsters and no animals, and those of a tame one only its enemies. On walls it is the same. */
    @GameTest(template = "pad", timeoutTicks = 200)
    public static void runesKnowTheirFriends(GameTestHelper helper) {
        Sea sea = new Sea(helper, 1);
        sea.yard(SIZE, 60, 60, 0, 0);
        fill(sea, Blocks.STONE.defaultBlockState(), -14, 0, -9, 14, 2, -9);
        UUID stranger = UUID.randomUUID();
        ServerPlayer owner = sea.player(-12.5, YARD, 0.5), visitor = sea.player(-8.5, YARD, 0.5), climber = sea.player(-4.5, YARD, -7.65);
        Husk wildHusk = still(sea, EntityType.HUSK, 0.5, 0.5), foe = still(sea, EntityType.HUSK, 4.5, 0.5);
        Mob cow = still(sea, EntityType.COW, 8.5, 0.5);
        Wolf wolf = still(sea, EntityType.WOLF, 12.5, 0.5);
        wolf.tame(owner);
        for (Mob mob : List.of(wildHusk, foe, cow, wolf)) mob.goalSelector.removeAllGoals(goal -> true);
        List<LivingEntity> spared = List.of(owner, wildHusk, cow, wolf), struck = List.of(visitor, climber, foe);
        carve(sea, owner.blockPosition(), Direction.UP, 0, owner.getUUID());
        carve(sea, visitor.blockPosition(), Direction.UP, 1, null);
        carve(sea, climber.blockPosition(), Direction.SOUTH, 2, null);
        carve(sea, wildHusk.blockPosition(), Direction.UP, 3, null);
        carve(sea, foe.blockPosition(), Direction.UP, 4, owner.getUUID());
        carve(sea, cow.blockPosition(), Direction.UP, 5, null);
        carve(sea, wolf.blockPosition(), Direction.UP, 15, owner.getUUID());
        helper.assertFalse((boolean) call(InvarRune.class, "carve", sea.level, owner.blockPosition(), Direction.UP, 7, null), "two in one block");
        Set<String> effects = new HashSet<>();
        sea.run(180, tick -> {
            for (LivingEntity victim : struck) {
                // One after the other.
                long around = sea.level.getEntitiesOfClass(RuneBurst.class, victim.getBoundingBox().inflate(3)).size();
                helper.assertTrue(around <= 1, around + " at once");
                if (tick < 14) helper.assertTrue(victim.getActiveEffects().isEmpty(), "too early, after " + tick);
                for (MobEffectInstance effect : victim.getActiveEffects()) {
                    helper.assertTrue(effect.getDuration() <= 160 && !effect.getEffect().value().isInstantenous(), "got " + effect);
                    effects.add(effect.getEffect().getRegisteredName());
                }
            }
            for (LivingEntity victim : spared) helper.assertTrue(victim.getActiveEffects().isEmpty() && sea.level.getBlockState(victim.blockPosition()).is(Content.INVAR_RUNE.get()), "hit " + victim);
            if (tick < 40) return false;
            for (LivingEntity victim : struck) {
                helper.assertTrue(!victim.getActiveEffects().isEmpty(), "spared " + victim);
                helper.assertFalse(sea.level.getBlockState(victim.blockPosition()).is(Content.INVAR_RUNE.get()), "still there below " + victim);
            }
            DevTest.LOG.info("Effects of runes: {}", effects);
            helper.assertTrue(struck.stream().allMatch(victim -> victim.getActiveEffects().size() == 1), "more than one");
            helper.assertTrue(sea.level.getEntitiesOfClass(ItemEntity.class, MetalTests.around(sea)).isEmpty(), "dropped something");
            // Without what is below it, it is gone, and there is nothing to be had.
            BlockPos pos = owner.blockPosition();
            sea.level.destroyBlock(pos.below(), false);
            helper.assertTrue(sea.level.getBlockState(pos).isAir(), "hangs in the air");
            BlockPos last = wolf.blockPosition();
            sea.level.destroyBlock(last, true, owner);
            helper.assertTrue(sea.level.getEntitiesOfClass(ItemEntity.class, MetalTests.around(sea)).isEmpty(), "can be picked up");
            return true;
        });
    }

    // Curiosity

    /** Goes to somebody else, looks at them, and gets one rod like theirs. Not twice for the same metal, and not more than it has rods. */
    @GameTest(template = "pad", timeoutTicks = 1400)
    public static void learnsFromOthers(GameTestHelper helper) {
        Sea sea = new Sea(helper, 2);
        sea.yard(SIZE, 60, 60, 0, 0);
        InvarFlicker flicker = flicker(sea, Metal.INVAR, 0, 0);
        List<Mob> others = List.<Mob>of(flicker(sea, Metal.LEAD, 5, 0), blaze(sea, Metal.LEAD, -5, 2), blaze(sea, Metal.COPPER, 4, 5), sea.add(Content.FLICKER.get(), 1, YARD, -6));
        others.forEach(mob -> mob.setNoAi(true));
        double[] low = {90}, high = {-90}, close = {99};
        int[] since = {-1, 0};
        sea.run(1380, tick -> {
            hurry(flicker, "Examine");
            boolean looks = flicker.moves().is(Move.EXAMINE);
            if (looks && flicker.moves().phase() == 0) {
                low[0] = Math.min(low[0], -flicker.getXRot());
                high[0] = Math.max(high[0], -flicker.getXRot());
                close[0] = Math.min(close[0], others.stream().mapToDouble(flicker::distanceTo).min().orElse(99));
            }
            if (looks && flicker.moves().ticks() == 1 && flicker.moves().phase() == 0) since[1]++;
            List<Metal> known = new ArrayList<>();
            for (int rod = 0; rod < InvarFlicker.RODS; rod++) if (flicker.copied(rod) != null) known.add(flicker.copied(rod));
            if (known.size() < 2) return false;
            if (since[0] < 0) since[0] = tick;
            if (tick < since[0] + 260) return false;
            DevTest.LOG.info("Learned {} after {} ticks, looked from {} to {} degrees, from {} away", known, since[0], low[0], high[0], close[0]);
            helper.assertTrue(known.size() == 2 && known.containsAll(List.of(Metal.LEAD, Metal.COPPER)), "learned " + known);
            helper.assertTrue(since[1] == 2, "looked " + since[1] + " times");
            helper.assertTrue(high[0] - low[0] > 30 && low[0] < 0, "hardly moved its head: " + low[0] + " to " + high[0]);
            // All of that survives.
            CompoundTag tag = new CompoundTag();
            flicker.saveWithoutId(tag);
            InvarFlicker twin = flicker(sea, Metal.INVAR, 10, 10);
            twin.load(tag);
            for (int rod = 0; rod < InvarFlicker.RODS; rod++) helper.assertTrue(twin.copied(rod) == flicker.copied(rod), "forgot rod " + rod);
            // Eight rods, eight powers.
            List<Metal> all = new ArrayList<>(List.of(Metal.values()));
            all.removeAll(List.of(Metal.LEAD, Metal.COPPER, Metal.INVAR));
            for (int rod = 2; rod < InvarFlicker.RODS; rod++) call(flicker, "copy", rod, all.get(rod));
            Mob another = blaze(sea, all.getLast(), 3, 3);
            helper.assertFalse((boolean) call(flicker, "isCurious", another), "wants a ninth one");
            return true;
        });
    }

    private record Outcome(float lost, boolean burning, Vec3 moved, Set<String> effects) {
    }

    /** One after the other, with nothing but that power. */
    private static void powers(GameTestHelper helper, int place, Imitation... all) {
        Sea sea = new Sea(helper, place);
        sea.yard(SIZE, 60, 60, 0, 0);
        InvarFlicker[] flicker = {null};
        Husk[] foe = {null};
        Husk[] friend = {null};
        int[] at = {-1, 0, 0};
        boolean[] seen = {false, false};
        sea.run(all.length * 420, tick -> {
            if (at[0] >= 0 && !seen[1]) {
                Imitation what = all[at[0]];
                InvarFlicker me = flicker[0];
                me.setTarget(foe[0]);
                at[1]++;
                Husk victim = foe[0];
                if (me.moves().is(Move.MIMIC)) {
                    helper.assertTrue(me.imitation() == what, "does " + me.imitation() + " instead of " + what);
                    seen[0] = true;
                }
                helper.assertFalse(me.moves().is(Move.SPARK), "strikes sparks although it can do " + what);
                if (what == Imitation.BAT && at[1] == 40) {
                    Arrow arrow = new Arrow(sea.level, victim, new ItemStack(Items.ARROW), null);
                    arrow.setPos(me.getEyePosition().add(victim.position().subtract(me.position()).normalize().scale(5)));
                    arrow.setNoGravity(true);
                    Vec3 way = me.getEyePosition().subtract(arrow.position());
                    arrow.shoot(way.x, way.y, way.z, 1.2F, 0);
                    sea.level.addFreshEntity(arrow);
                }
                if ((what == Imitation.PARRY || what == Imitation.RIPOSTE) && at[1] == 40) {
                    if (what == Imitation.RIPOSTE) me.moveTo(victim.getX() - 1.8, victim.getY(), victim.getZ());
                    float before = me.getHealth();
                    me.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, victim.getEyePosition());
                    me.yHeadRot = me.getYRot();
                    helper.assertFalse(me.hurt(sea.level.damageSources().mobAttack(victim), 4), "hurt by the first blow");
                    helper.assertTrue(me.getHealth() == before && me.moves().is(Move.MIMIC), "no parry");
                    // That would push it away before it can stab back.
                    if (what == Imitation.PARRY) {
                        me.invulnerableTime = 0;
                        helper.assertTrue(me.hurt(sea.level.damageSources().mobAttack(victim), 1), "parries everything");
                    }
                    seen[0] = true;
                }
                Outcome outcome = new Outcome(400 - victim.getHealth(), victim.isOnFire(), sea.offset(victim).subtract(0, YARD, 0), new HashSet<>());
                victim.getActiveEffects().forEach(effect -> outcome.effects.add(effect.getEffect().getRegisteredName()));
                boolean worked = seen[0] && switch (what) {
                    case MOTE -> !friend[0].getActiveEffects().isEmpty();
                    case BREATH -> outcome.burning && outcome.lost > 0;
                    case KICK -> outcome.lost > 0 && outcome.moved.horizontalDistance() > 0.5;
                    case BAT -> sea.level.getEntitiesOfClass(Arrow.class, me.getBoundingBox().inflate(12)).stream().allMatch(arrow -> arrow.getDeltaMovement().dot(arrow.position().subtract(me.position())) > 0) && at[1] > 46 && me.getHealth() == me.getMaxHealth();
                    case PARRY -> true;
                    case WHISTLE -> outcome.effects.contains("minecraft:wither");
                    case WALL -> !sea.level.getEntitiesOfClass(ForceField.class, me.getBoundingBox().inflate(8)).isEmpty();
                    default -> outcome.lost > 0;
                };
                if (what == Imitation.THROW && worked) for (int rod = 0; rod < 8; rod++) if (me.isAway(rod)) helper.assertTrue(me.copied(rod) == Metal.TIN, "threw another one");
                helper.assertTrue(at[1] < 410, what + " does nothing: " + outcome + ", seen: " + seen[0] + ", distance " + me.distanceTo(victim) + ", " + me.moves().current());
                if (!worked) return false;
                DevTest.LOG.info("{} after {} ticks: lost {}, moved {}, {}, friend: {}", what, at[1], outcome.lost, outcome.moved, outcome.effects, friend[0].getActiveEffects());
                seen[1] = true;
                at[2] = tick;
            }
            if (at[0] >= 0 && tick < at[2] + 50) return false;
            for (Mob mob : sea.level.getEntitiesOfClass(Mob.class, MetalTests.around(sea))) mob.discard();
            sea.level.getEntitiesOfClass(Entity.class, MetalTests.around(sea), entity -> !(entity instanceof LivingEntity)).forEach(Entity::discard);
            if (++at[0] >= all.length) return true;
            Imitation what = all[at[0]];
            flicker[0] = flicker(sea, Metal.INVAR, -5, 0);
            flicker[0].targetSelector.removeAllGoals(goal -> true);
            call(flicker[0], "copy", 0, what.metal);
            foe[0] = still(sea, EntityType.HUSK, 0, 0);
            foe[0].setPersistenceRequired();
            foe[0].getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
            // Those have a common enemy.
            friend[0] = still(sea, EntityType.HUSK, -7, 3);
            friend[0].setTarget(foe[0]);
            seen[0] = seen[1] = false;
            at[1] = 0;
            return false;
        });
    }

    @GameTest(template = "pad", timeoutTicks = 2200)
    public static void powersOne(GameTestHelper helper) {
        powers(helper, 3, Imitation.WHIRL, Imitation.BEAM, Imitation.MOTE, Imitation.BREATH, Imitation.SHOT);
    }

    @GameTest(template = "pad", timeoutTicks = 2200)
    public static void powersTwo(GameTestHelper helper) {
        powers(helper, 4, Imitation.SPIKE, Imitation.KICK, Imitation.THROW, Imitation.BAT, Imitation.JAB);
    }

    @GameTest(template = "pad", timeoutTicks = 2200)
    public static void powersThree(GameTestHelper helper) {
        powers(helper, 5, Imitation.BOLT, Imitation.STRIKE, Imitation.PARRY, Imitation.WHISTLE, Imitation.WALL);
    }

    @GameTest(template = "pad", timeoutTicks = 2200)
    public static void powersFour(GameTestHelper helper) {
        powers(helper, 30, Imitation.RIPOSTE, Imitation.CHIRP);
    }

    /** With nothing to show it strikes sparks at whoever gets too close, and would rather be somewhere else. */
    @GameTest(template = "pad", timeoutTicks = 600)
    public static void sparksAndKeepsAway(GameTestHelper helper) {
        Sea sea = new Sea(helper, 6);
        sea.yard(SIZE, 60, 60, 0, 0);
        InvarFlicker flicker = flicker(sea, Metal.INVAR, 0, 0);
        flicker.targetSelector.removeAllGoals(goal -> true);
        Husk foe = still(sea, EntityType.HUSK, 2.2, 0);
        int[] burnt = {-1};
        sea.run(580, tick -> {
            flicker.setTarget(foe);
            if (burnt[0] < 0 && foe.isOnFire()) burnt[0] = tick;
            if (burnt[0] < 0 || flicker.distanceTo(foe) < 7) return false;
            DevTest.LOG.info("Lit after {} ticks, gone after {}, foe lost {}", burnt[0], tick, 400 - foe.getHealth());
            helper.assertTrue(foe.getHealth() > 390, "lost " + (400 - foe.getHealth()));
            return true;
        });
    }

    // The smith

    private static List<Forgeling> make(Sea sea, InvarBlaze blaze, int count) {
        return make(sea.level, blaze, count);
    }

    static List<Forgeling> make(ServerLevel level, InvarBlaze blaze, int count) {
        List<Forgeling> all = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Forgeling forgeling = new Forgeling(Content.FORGELING.get(), level);
            set(forgeling, "maker", blaze.getUUID());
            forgeling.moveTo(blaze.position().add(Math.cos(i) * 2, 0.1, Math.sin(i) * 2));
            call(forgeling, "share", blaze);
            level.addFreshEntity(forgeling);
            call(blaze, "adopt", forgeling);
            call(forgeling, "release");
            all.add(forgeling);
        }
        return all;
    }

    /** One after the other, but not more than six. They harden when they cool, and stay close to it. */
    @GameTest(template = "pad", timeoutTicks = 2000)
    public static void makesForgelings(GameTestHelper helper) {
        Sea sea = new Sea(helper, 7);
        sea.yard(SIZE, 60, 60, 0, 0);
        InvarBlaze blaze = blaze(sea, Metal.INVAR, 0, 0);
        int[] full = {-1};
        boolean[] checked = {false};
        sea.run(1980, tick -> {
            set(blaze, "broodRest", 0);
            List<Forgeling> all = forgelings(sea);
            helper.assertTrue(all.size() <= 6, all.size() + " of them");
            if (!checked[0] && all.size() == 1 && all.getFirst().state() == Forgeling.State.ROLLING) {
                Forgeling first = all.getFirst();
                checked[0] = true;
                helper.assertTrue(first.getMaxHealth() == 6 && first.getHealth() == 6 && first.heat() > 0.9F, "health " + first.getHealth() + ", heat " + first.heat());
                helper.assertFalse(first.hurt(sea.level.damageSources().lava(), 4) || first.hurt(sea.level.damageSources().onFire(), 4), "burns");
                call(first, "cool");
            }
            if (full[0] < 0 && all.size() == 6 && all.stream().allMatch(one -> one.state() == Forgeling.State.ROLLING)) full[0] = tick;
            if (full[0] < 0 || tick < full[0] + 300) return false;
            Forgeling oldest = all.stream().min(Comparator.comparingDouble(Forgeling::heat)).orElseThrow();
            DevTest.LOG.info("All six after {} ticks, the first one is at {}, they are {} away", full[0], oldest.heat(), all.stream().map(blaze::distanceTo).toList());
            for (Forgeling one : all) helper.assertTrue(blaze.distanceTo(one) < 9, "lost one at " + sea.offset(one));
            for (int i = 0; i < 1300; i++) call(oldest, "cool");
            helper.assertTrue(oldest.getMaxHealth() == 12 && oldest.getHealth() == 12 && oldest.heat() == 0, "after a minute: " + oldest.getHealth() + "/" + oldest.getMaxHealth());
            helper.assertTrue(all.stream().noneMatch(one -> one == oldest) || Bond.of(oldest) == null, "tame");
            return true;
        });
    }

    /** Three of six go up and shoot from there, the others from the ground. Each shot throws them back. */
    @GameTest(template = "pad", timeoutTicks = 800)
    public static void forgelingsFight(GameTestHelper helper) {
        Sea sea = new Sea(helper, 8);
        sea.yard(SIZE, 60, 60, 0, 0);
        InvarBlaze blaze = blaze(sea, Metal.INVAR, 0, 0);
        blaze.targetSelector.removeAllGoals(goal -> true);
        make(sea, blaze, 6);
        Husk foe = still(sea, EntityType.HUSK, 8, 0);
        int[] orbit = {0, -1};
        double[] back = {0};
        sea.run(780, tick -> {
            if (tick < 20) return false;
            blaze.setTarget(foe);
            helper.assertFalse(blaze.moves().is(Move.SPARK), "fights by itself");
            List<Forgeling> all = forgelings(sea);
            int up = (int) all.stream().filter(one -> one.state() == Forgeling.State.ORBIT).count();
            helper.assertTrue(up <= 3, up + " in orbit");
            orbit[0] = Math.max(orbit[0], up);
            if (up == 3 && orbit[1] < 0) orbit[1] = tick;
            for (Forgeling one : all) if (one.state() == Forgeling.State.ROLLING) back[0] = Math.max(back[0], one.getDeltaMovement().horizontalDistance());
            float lost = 400 - foe.getHealth();
            if (lost < 24 || orbit[1] < 0 || tick < orbit[1] + 120) return false;
            DevTest.LOG.info("Three up after {} ticks, {} lost after {}, thrown back with {}", orbit[1], lost, tick, back[0]);
            for (Forgeling one : all) if (one.state() == Forgeling.State.ORBIT) helper.assertTrue(one.distanceTo(blaze) < 4, "out of its orbit: " + one.distanceTo(blaze));
            helper.assertTrue(back[0] > 0.35, "stands like a rock: " + back[0]);
            return true;
        });
    }

    /** Whoever kills the blaze gets rolled over, without any fire. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void forgelingsAvenge(GameTestHelper helper) {
        Sea sea = new Sea(helper, 9);
        sea.yard(SIZE, 60, 60, 0, 0);
        InvarBlaze blaze = blaze(sea, Metal.INVAR, 0, 0);
        make(sea, blaze, 3);
        ServerPlayer player = sea.player(6, YARD, 0);
        int[] rams = {0};
        sea.run(680, tick -> {
            if (tick == 30) {
                blaze.setHealth(1);
                sea.hit(player, blaze);
                helper.assertTrue(blaze.isDeadOrDying(), "still alive");
                player.setHealth(20);
                player.clearFire();
            }
            if (tick < 32) return false;
            for (Forgeling one : forgelings(sea)) helper.assertTrue(one.state() == Forgeling.State.BEREFT && !one.isAiming(), "is " + one.state());
            if (tick < 40) return false;
            helper.assertFalse(player.isOnFire(), "shoots at them");
            if (player.getHealth() < 20) {
                rams[0]++;
                player.setHealth(20);
            }
            if (rams[0] < 4) return false;
            DevTest.LOG.info("Rammed {} times in {} ticks", rams[0], tick);
            // They are mortal.
            Forgeling one = forgelings(sea).getFirst();
            one.hurt(sea.level.damageSources().playerAttack(player), 50);
            return true;
        });
    }

    /** Lava makes an ordinary Flicker, which belongs to whomever the blaze belongs to. */
    @GameTest(template = "pad", timeoutTicks = 1200)
    public static void forgesFlickers(GameTestHelper helper) {
        Sea sea = new Sea(helper, 10);
        sea.yard(SIZE, 5, 0, 2, 2);
        forge(helper, sea, Content.FLICKER.get());
    }

    /** Shared with the tests of Embers, where it is molten metal. */
    static void forge(GameTestHelper helper, Sea sea, EntityType<? extends Flicker> kind) {
        ServerPlayer owner = sea.player(-5, YARD, 0);
        InvarBlaze blaze = own(owner, blaze(sea, Metal.INVAR, 0, 0));
        Forgeling forgeling = make(sea, blaze, 1).getFirst();
        int[] bars = {0}, made = {-1};
        double[] low = {99};
        sea.run(1180, tick -> {
            set(blaze, "forgeRest", 0);
            if (forgeling.isAlive()) {
                bars[0] = Math.max(bars[0], forgeling.bars());
                helper.assertTrue(forgeling.bars() == 0 || blaze.moves().is(Move.FORGE), "bars without a smith");
                return false;
            }
            Flicker flicker = sea.level.getEntitiesOfClass(Flicker.class, MetalTests.around(sea)).stream().findFirst().orElse(null);
            helper.assertTrue(flicker != null, "gone, and nobody came of it");
            if (made[0] < 0) {
                made[0] = tick;
                helper.assertTrue(flicker.getType() == kind, "became " + flicker.getType());
                helper.assertTrue(bars[0] == 8, bars[0] + " bars");
                helper.assertTrue(Forged.heat(flicker, 0) > 0.9F && flicker.isNoAi(), "cold");
                Bond bond = Bond.of(flicker);
                helper.assertTrue(bond != null && bond.owner().equals(owner.getUUID()), "belongs to " + bond);
                low[0] = flicker.getY();
            }
            if (tick == made[0] + Forged.RISE + 2) helper.assertTrue(flicker.getY() > low[0] + 1.2 && Forged.lift(flicker, 0) < 0.05, "still down there: " + (flicker.getY() - low[0]));
            if (tick < made[0] + Forged.COOL + 5) return false;
            DevTest.LOG.info("Made {} after {} ticks, now at {}", flicker.getType(), made[0], sea.offset(flicker));
            helper.assertTrue(!flicker.isNoAi() && Forged.heat(flicker, 0) == 0 && flicker.getExistingDataOrNull(Content.FORGED) == null, "never gets going");
            return true;
        });
    }

    /** Turns everything molten in the yard into something else. */
    private static void pour(Sea sea, BlockState state) {
        BlockPos center = BlockPos.containing(sea.origin).above(YARD - 1);
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(3, -1, -2), center.offset(7, 0, 2))) if (!sea.level.getFluidState(pos).isEmpty()) sea.level.setBlock(pos, state, 2 | 16);
    }

    private static List<ItemStack> arms(Sea sea) {
        return Stream.concat(sea.level.getEntitiesOfClass(Scrap.class, MetalTests.around(sea)).stream().map(Scrap::item), sea.level.getEntitiesOfClass(ItemEntity.class, MetalTests.around(sea)).stream().map(ItemEntity::getItem))
                .filter(stack -> ForgedArms.metal(stack) != null).toList();
    }

    /** Lava has no weapons in it. They only come out of molten metal, and only as long as it is there. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void noArmsFromLava(GameTestHelper helper) {
        Sea sea = new Sea(helper, 18);
        sea.yard(SIZE, 5, 0, 2, 2);
        InvarBlaze smith = blaze(sea, Metal.INVAR, 0, 0);
        NickelBlaze nickel = blaze(sea, Metal.NICKEL, -3, 4);
        for (Mob mob : List.of(smith, nickel)) mob.targetSelector.removeAllGoals(goal -> true);
        int[] step = {0, 0};
        sea.run(880, tick -> {
            set(smith, "smithRest", 0);
            set(smith, "broodRest", 99);
            set(smith, "forgeRest", 99);
            helper.assertTrue(arms(sea).isEmpty(), "got " + arms(sea));
            switch (step[0]) {
                case 0 -> {
                    helper.assertTrue(!smith.moves().is(Move.SMITH), "makes a weapon out of lava");
                    if (tick < 260) return false;
                    pour(sea, DevTest.COPPER_BLOCK.get().defaultBlockState());
                }
                case 1 -> {
                    // Now it works, until somebody pours lava in again.
                    if (!smith.moves().is(Move.SMITH) || smith.moves().phase() < 2 || smith.moves().ticks() < 40) return false;
                    helper.assertTrue(ForgedArms.metal(smith.workpiece()) == Metal.COPPER, "pulls out " + smith.workpiece());
                    DevTest.LOG.info("Molten copper after {} ticks, {} after {}", 260, smith.workpiece(), tick);
                    pour(sea, Blocks.LAVA.defaultBlockState());
                }
                default -> {
                    if (tick < step[1] + 3) return false;
                    helper.assertTrue(!smith.moves().is(Move.SMITH) && smith.workpiece().isEmpty(), "goes on without the metal");
                    return tick > step[1] + 200;
                }
            }
            step[0]++;
            step[1] = tick;
            return false;
        });
    }

    /** Pulls a sword or an axe out of molten metal for a nickel blaze, slowly. That one keeps it, throws it at somebody, and takes it back afterwards. */
    @GameTest(template = "pad", timeoutTicks = 1200)
    public static void armsNickelBlazes(GameTestHelper helper) {
        Sea sea = new Sea(helper, 17);
        sea.yard(SIZE, 5, 0, 2, 2);
        pour(sea, DevTest.COPPER_BLOCK.get().defaultBlockState());
        InvarBlaze smith = blaze(sea, Metal.INVAR, 0, 0);
        NickelBlaze nickel = blaze(sea, Metal.NICKEL, -3, 4);
        for (Mob mob : List.of(smith, nickel)) mob.targetSelector.removeAllGoals(goal -> true);
        Husk foe = still(sea, EntityType.HUSK, -14, 0);
        int[] begun = {-1}, given = {-1}, thrown = {-1}, back = {-1};
        ItemStack[] weapon = {ItemStack.EMPTY};
        sea.run(1180, tick -> {
            List<Scrap> held = sea.level.getEntitiesOfClass(Scrap.class, MetalTests.around(sea));
            if (given[0] < 0) {
                set(smith, "smithRest", 0);
                set(smith, "broodRest", 99);
                if (smith.moves().is(Move.SMITH) && smith.moves().phase() > 0 && begun[0] < 0) begun[0] = tick;
                if (!smith.workpiece().isEmpty()) weapon[0] = smith.workpiece().copy();
                if (held.isEmpty()) return false;
                given[0] = tick;
                helper.assertTrue(held.size() == 1 && ItemStack.matches(held.getFirst().item(), weapon[0]) && ForgedArms.metal(weapon[0]) == Metal.COPPER, "got " + held.stream().map(Scrap::item).toList() + " instead of " + weapon[0]);
                DevTest.LOG.info("Forged {} in {} ticks", weapon[0], tick - begun[0]);
                helper.assertTrue(begun[0] > 0 && tick - begun[0] > 180, "done after " + (tick - begun[0]));
            }
            set(smith, "smithRest", 999);
            // Nothing happens for a while, and it does not let go of it.
            if (tick < given[0] + 100) return false;
            if (tick == given[0] + 100) helper.assertTrue(held.size() == 1 && held.getFirst().distanceTo(nickel) < 4, "lost it");
            if (thrown[0] < 0) {
                nickel.setTarget(foe);
                if (foe.getHealth() > 396) return false;
                thrown[0] = tick;
                DevTest.LOG.info("{} took {} from {}", foe.getType(), 400 - foe.getHealth(), weapon[0]);
                nickel.setTarget(null);
                return false;
            }
            if (tick < thrown[0] + 90) return false;
            if (tick > thrown[0] + 90) return true;
            helper.assertTrue(held.stream().anyMatch(scrap -> scrap.item().is(weapon[0].getItem())), "left it behind");
            return false;
        });
    }

    /** There are two of each metal, with everything that belongs to them. */
    @GameTest(template = "pad", timeoutTicks = 100)
    public static void armsAreComplete(GameTestHelper helper) {
        Set<net.minecraft.world.item.Item> all = new HashSet<>();
        for (Metal metal : Metal.values()) {
            for (net.minecraft.world.item.Item item : ForgedArms.of(metal)) {
                ItemStack stack = item.getDefaultInstance();
                String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath();
                boolean sword = id.endsWith("_sword");
                ItemStack iron = new ItemStack(sword ? Items.IRON_SWORD : Items.IRON_AXE);
                all.add(item);
                helper.assertTrue(stack.getMaxDamage() == 2 * iron.getMaxDamage() && stack.getAttributeModifiers().equals(iron.getAttributeModifiers()), id + " is not like iron: " + stack.getAttributeModifiers());
                helper.assertTrue(stack.getDestroySpeed(Blocks.OAK_LOG.defaultBlockState()) == iron.getDestroySpeed(Blocks.OAK_LOG.defaultBlockState()), id + " is slow");
                helper.assertTrue(stack.is(sword ? net.minecraft.tags.ItemTags.SWORDS : net.minecraft.tags.ItemTags.AXES) && stack.is(Content.MAGNETIC_ITEMS) && stack.is(Content.FORGED_ARMS), id + " lacks a tag");
                helper.assertTrue(ForgedArms.metal(stack) == metal && id.contains(metal.getSerializedName()), id + " is of " + ForgedArms.metal(stack));
                for (String file : List.of("textures/item/" + id + ".png", "models/item/" + id + ".json")) helper.assertTrue(ForgedArms.class.getResource("/assets/the_brine/" + file) != null, "no " + file);
            }
        }
        helper.assertTrue(all.size() == 36, all.size() + " weapons");
        helper.succeed();
    }

    /** A hit in the middle of that, and the bars fall and the forgeling is angry. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void canBeInterrupted(GameTestHelper helper) {
        Sea sea = new Sea(helper, 11);
        sea.yard(SIZE, 5, 0, 2, 2);
        InvarBlaze blaze = blaze(sea, Metal.INVAR, 0, 0);
        blaze.targetSelector.removeAllGoals(goal -> true);
        Forgeling forgeling = make(sea, blaze, 1).getFirst();
        Husk foe = still(sea, EntityType.HUSK, 11, 0);
        int[] hit = {-1};
        sea.run(880, tick -> {
            if (hit[0] < 0) {
                set(blaze, "forgeRest", 0);
                if (forgeling.bars() < 3) return false;
                hit[0] = tick;
                blaze.hurt(sea.level.damageSources().mobAttack(foe), 1);
                helper.assertTrue(forgeling.bars() == -3 && !blaze.moves().is(Move.FORGE), "goes on: " + forgeling.bars());
                return false;
            }
            helper.assertTrue(sea.level.getEntitiesOfClass(Flicker.class, MetalTests.around(sea)).isEmpty(), "made one anyway");
            helper.assertTrue(forgeling.isAlive() && forgeling.getTarget() == foe, "aims at " + forgeling.getTarget());
            if (foe.getHealth() > 397) return false;
            DevTest.LOG.info("Avenged itself {} ticks later", tick - hit[0]);
            return true;
        });
    }

    /** Alone, it dives and comes back with forgelings. */
    @GameTest(template = "pad", timeoutTicks = 1200)
    public static void hidesInLava(GameTestHelper helper) {
        Sea sea = new Sea(helper, 12);
        sea.yard(SIZE, 5, 0, 2, 3);
        InvarBlaze blaze = blaze(sea, Metal.INVAR, 0, 0);
        blaze.targetSelector.removeAllGoals(goal -> true);
        Husk foe = still(sea, EntityType.HUSK, -4, 0);
        foe.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        double[] deepest = {9};
        sea.run(1180, tick -> {
            blaze.setTarget(foe);
            Vec3 at = sea.offset(blaze);
            deepest[0] = Math.min(deepest[0], at.y - YARD);
            long out = forgelings(sea).stream().filter(one -> one.state() == Forgeling.State.ORBIT).count();
            if (out < 3 || at.y < YARD + 0.3) return false;
            DevTest.LOG.info("Came out with {} after {} ticks, was {} deep", out, tick, -deepest[0]);
            helper.assertTrue(deepest[0] < -1.2, "did not hide: " + deepest[0]);
            return true;
        });
    }

    // Help from others

    /** One forgeling takes ten seconds, half as much with an iron one, and a quarter with two of them. With those it makes all six at once. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void worksAlone(GameTestHelper helper) {
        fanned(helper, 13, 0);
    }

    @GameTest(template = "pad", timeoutTicks = 700)
    public static void ironFansTheFire(GameTestHelper helper) {
        fanned(helper, 14, 1);
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void moreIronFansTheFire(GameTestHelper helper) {
        fanned(helper, 15, 2);
    }

    private static void fanned(GameTestHelper helper, int pad, int count) {
        Sea sea = new Sea(helper, pad);
        sea.yard(SIZE, 60, 60, 0, 0);
        InvarBlaze blaze = blaze(sea, Metal.INVAR, 0, 0);
        List<Mob> hands = new ArrayList<>();
        if (count > 0) hands.add(flicker(sea, Metal.IRON, 7, 3));
        if (count > 1) hands.add(MetalTests.blaze(sea, Metal.IRON, -6, 4));
        float[] health = {blaze.getHealth()};
        int[] began = {-1, -1, -1}, most = {0};
        set(blaze, "broodRest", 9999);
        sea.run(count > 1 ? 880 : 680, tick -> {
            // Those with a lot of help do not wait for that.
            if (tick == 160 && count < 2) set(blaze, "broodRest", 0);
            if (count > 1) set(blaze, "broodRest", 9999);
            most[0] = Math.max(most[0], blaze.fanned());
            int made = forgelings(sea).size();
            if (began[0] < 0 && blaze.moves().is(Move.BROOD)) began[0] = tick;
            if (began[1] < 0 && made > 0) {
                began[1] = tick;
                DevTest.LOG.info("With {} of iron: began after {} ticks, the first one took {}", count, began[0], tick - began[0]);
                int took = tick - began[0];
                helper.assertTrue(count == 0 ? took >= 200 && took < 205 : count == 1 ? took >= 100 && took < 125 : took >= 50 && took < 110, "took " + took);
                helper.assertTrue(most[0] == count, most[0] + " fan it");
            }
            helper.assertTrue(blaze.getHealth() == health[0] && !blaze.isOnFire() || count == 0, "got hurt");
            if (began[1] < 0) return false;
            if (count < 2) return true;
            if (made < 6) return false;
            if (began[2] < 0) {
                began[2] = tick;
                DevTest.LOG.info("All six took {} ticks", tick - began[0]);
                helper.assertTrue(tick - began[0] < 520, "all six took " + (tick - began[0]));
            }
            if (tick < began[2] + 120) return false;
            helper.assertTrue(hands.stream().noneMatch(one -> ((MetalMob) one).moves().is(Move.FAN)), "never stop");
            return true;
        });
    }

    /** They are magnetic, so nickel blazes can use them as well, but only those of their own side. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void nickelLiftsForgelings(GameTestHelper helper) {
        Sea sea = new Sea(helper, 16);
        sea.yard(SIZE, 60, 60, 0, 0);
        ServerPlayer owner = sea.player(0, YARD, 14);
        InvarBlaze maker = own(owner, blaze(sea, Metal.INVAR, -5, 0));
        maker.targetSelector.removeAllGoals(goal -> true);
        NickelBlaze nickel = own(owner, blaze(sea, Metal.NICKEL, 0, 0));
        nickel.targetSelector.removeAllGoals(goal -> true);
        List<Forgeling> all = make(sea, maker, 4);
        InvarBlaze stranger = blaze(sea, Metal.INVAR, 0, -9);
        stranger.targetSelector.removeAllGoals(goal -> true);
        Forgeling other = make(sea, stranger, 1).getFirst();
        Husk foe = still(sea, EntityType.HUSK, 8, 0);
        foe.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        boolean[] shot = {false};
        int[] up = {-1, -1};
        sea.run(680, tick -> {
            helper.assertTrue(other.lifter() == null, "takes those of others");
            long lifted = all.stream().filter(one -> one.lifter() == nickel).count();
            helper.assertTrue(lifted <= 3, lifted + " at once");
            if (up[1] >= 0) {
                if (lifted > 0) return false;
                DevTest.LOG.info("Let go of them {} ticks later", tick - up[1]);
                return true;
            }
            nickel.setTarget(foe);
            if (lifted == 3 && up[0] < 0) up[0] = tick;
            if (foe.getLastDamageSource() != null && foe.getLastDamageSource().getDirectEntity() instanceof Forgeling) shot[0] = true;
            if (up[0] < 0 || tick < up[0] + 120 || !shot[0]) return false;
            DevTest.LOG.info("Three after {} ticks, {} away, foe lost {}", up[0], all.stream().filter(one -> one.lifter() == nickel).map(nickel::distanceTo).toList(), 400 - foe.getHealth());
            for (Forgeling one : all) if (one.lifter() == nickel) helper.assertTrue(nickel.distanceTo(one) < 4, "it is " + nickel.distanceTo(one) + " away");
            up[1] = tick;
            foe.discard();
            nickel.setTarget(null);
            return false;
        });
    }
}
