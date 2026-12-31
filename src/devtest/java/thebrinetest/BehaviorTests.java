package thebrinetest;

import io.github.ashrielv.thebrine.Config;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.entity.Brine;
import io.github.ashrielv.thebrine.entity.Brine.Move;
import io.github.ashrielv.thebrine.entity.WaterBolt;
import io.github.ashrielv.thebrine.entity.Wave;
import io.github.ashrielv.thebrine.ruin.GuardPost;
import io.github.ashrielv.thebrine.ruin.RuinGuards;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@GameTestHolder("the_brine_behavior")
@PrefixGameTestTemplate(false)
public final class BehaviorTests {
    private BehaviorTests() {
    }

    private static AABB around(Sea sea) {
        return AABB.ofSize(sea.origin, 160, 80, 160);
    }

    /** Leaves players and guardians alone, and keeps its distance from guardians. */
    @GameTest(template = "pad", timeoutTicks = 2000)
    public static void keepsToItself(GameTestHelper helper) {
        Sea sea = new Sea(helper, 0);
        Guardian guardian = sea.still(EntityType.GUARDIAN, 0, 0, 0);
        ServerPlayer player = sea.player(-14, 0, 0);
        Brine brine = sea.brine(7, 0, 0);
        double[] nearest = {99};
        Set<BlockPos> places = new HashSet<>();
        sea.run(1300, tick -> {
            helper.assertTrue(brine.getTarget() == null, "picked a fight");
            helper.assertTrue(tick < 5 || brine.isInWater(), "left the water at " + sea.offset(brine));
            places.add(brine.blockPosition());
            if (tick > 300) nearest[0] = Math.min(nearest[0], brine.distanceTo(guardian));
            if (tick < 1200) return false;
            DevTest.LOG.info("KEEPS nearest to the guardian {}, {} places", nearest[0], places.size());
            helper.assertTrue(nearest[0] > 12, "came within " + nearest[0] + " of a guardian");
            helper.assertTrue(places.size() > 30, "only went to " + places.size() + " places");
            helper.assertTrue(sea.damage(brine, player) == 0 && sea.damage(brine, guardian) == 0, "hurt someone");
            return true;
        });
    }

    /** Joins a player who hits a guardian, leaves the other guardian alone until the player hits that one too, follows, and stops when the player leaves. */
    @GameTest(template = "pad", timeoutTicks = 6000)
    public static void aidsThePlayer(GameTestHelper helper) {
        Sea sea = new Sea(helper, 1);
        sea.claim(sea.generate(BuiltinStructures.OCEAN_MONUMENT, 1));
        Guardian first = sea.still(EntityType.GUARDIAN, 0, 0, 0), second = sea.still(EntityType.GUARDIAN, 3, 0, 3);
        ServerPlayer player = sea.player(-2, 0, 0);
        Brine brine = sea.brine(20, 0, 0);
        int[] phase = {0}, since = {0};
        sea.run(5000, tick -> {
            player.setHealth(20);
            brine.setHealth(brine.getMaxHealth());
            helper.assertTrue(brine.getTarget() != player, "turned on the player");
            int time = tick - since[0];
            switch (phase[0]) {
                case 0 -> {
                    if (tick < 40) return false;
                    helper.assertTrue(!brine.allegiance().isAiding(), "aids before anything happened");
                    sea.hit(player, first);
                    helper.assertTrue(brine.getTarget() == first, "did not join in, target " + brine.getTarget());
                    phase[0]++;
                    since[0] = tick;
                }
                case 1 -> {
                    helper.assertTrue(sea.damage(brine, second) == 0, "hurt a guardian the player never touched");
                    helper.assertTrue(time < 3000, "did not finish off the guardian, dealt " + sea.damage(brine, first));
                    if (first.isAlive()) return false;
                    DevTest.LOG.info("AIDS killed the guardian after {} ticks, dealt {}, its thorns took {}", time, sea.damage(brine, first), sea.damage(first, brine));
                    sea.put(player, -20, 0, -8);
                    phase[0]++;
                    since[0] = tick;
                }
                case 2 -> {
                    helper.assertTrue(brine.getTarget() == null, "fights on without being asked");
                    if (time < 200) return false;
                    helper.assertTrue(brine.distanceTo(player) < 9, "does not follow, " + brine.distanceTo(player) + " away");
                    sea.put(player, 1, 0, 3);
                    sea.hit(player, second);
                    helper.assertTrue(brine.getTarget() == second, "ignores the second guardian");
                    phase[0]++;
                    since[0] = tick;
                }
                case 3 -> {
                    if (time < 60) return false;
                    sea.put(player, 60, 0, 0);
                    phase[0]++;
                    since[0] = tick;
                }
                default -> {
                    if (time < 130) return false;
                    helper.assertTrue(!brine.allegiance().isAiding() && brine.getTarget() == null, "still helps after the player left");
                    return time > 160;
                }
            }
            return false;
        });
    }

    /** One stray hit is fine, again and again as long as the player hits guardians in between. Two in a row are not. */
    @GameTest(template = "pad", timeoutTicks = 4000)
    public static void forgivesOnce(GameTestHelper helper) {
        Sea sea = new Sea(helper, 2);
        sea.claim(sea.generate(BuiltinStructures.OCEAN_MONUMENT, 1));
        Guardian guardian = sea.still(EntityType.GUARDIAN, 0, 0, 0);
        ServerPlayer player = sea.player(-2, 0, 0);
        Brine brine = sea.brine(6, 0, 0);
        sea.run(3000, tick -> {
            guardian.setHealth(30);
            if (tick < 230) brine.setHealth(brine.getMaxHealth());
            if (tick < 400) player.setHealth(20);
            switch (tick) {
                case 80, 140, 180 -> sea.hit(player, guardian);
                case 120, 160, 200 -> {
                    sea.hit(player, brine);
                    helper.assertTrue(sea.damage(player, brine) > 0, "the hit did nothing");
                    helper.assertTrue(brine.allegiance().isAiding() && brine.getTarget() != player, "does not forgive the hit at " + tick);
                }
                case 220 -> {
                    helper.assertTrue(sea.damage(brine, player) == 0, "hurt the player it helps");
                    sea.hit(player, brine);
                    helper.assertTrue(!brine.allegiance().isAiding() && brine.getTarget() == player, "forgives the second hit in a row");
                }
                case 300 -> {
                    sea.hit(player, guardian);
                    helper.assertTrue(brine.getTarget() == player, "can be bought back");
                }
            }
            if (tick <= 300) return false;
            helper.assertTrue(player.isDeadOrDying() || brine.getTarget() == player, "gave up on the player");
            if (!player.isDeadOrDying()) return false;
            DevTest.LOG.info("FORGIVES player died at {}, took {}", tick, sea.damage(brine, player));
            return true;
        });
    }

    /** When the player it helps kills an elder guardian it collapses and leaves a heart of the sea. */
    @GameTest(template = "pad", timeoutTicks = 1000)
    public static void collapses(GameTestHelper helper) {
        Sea sea = new Sea(helper, 3);
        sea.claim(sea.generate(BuiltinStructures.OCEAN_MONUMENT, 1));
        ElderGuardian elder = sea.still(EntityType.ELDER_GUARDIAN, 0, 0, 0);
        ServerPlayer player = sea.player(-3, 0, 0);
        Brine brine = sea.brine(12, 0, 0);
        sea.run(400, tick -> {
            if (tick == 80) sea.hit(player, elder);
            if (tick == 100) {
                helper.assertTrue(brine.allegiance().isAiding(), "does not help");
                elder.setHealth(0.5F);
                sea.hit(player, elder);
                helper.assertTrue(elder.isDeadOrDying() && brine.isCollapsing(), "does not collapse");
                helper.assertTrue(!brine.hurt(brine.damageSources().playerAttack(player), 100), "can be hurt while it collapses");
                CompoundTag saved = brine.saveWithoutId(new CompoundTag());
                Brine copy = Content.BRINE.get().create(sea.level);
                copy.load(saved);
                helper.assertTrue(copy.isCollapsing(), "forgets that it is collapsing");
            }
            if (tick > 100 && tick < 175) helper.assertTrue(brine.isAlive() && brine.isCollapsing(), "gone too early at " + tick);
            if (tick < 190) return false;
            List<ItemEntity> hearts = sea.level.getEntitiesOfClass(ItemEntity.class, around(sea), item -> item.getItem().is(Items.HEART_OF_THE_SEA));
            helper.assertTrue(brine.isRemoved(), "still there");
            helper.assertTrue(rods(sea) == 0, "drops rods although nobody killed it");
            helper.assertTrue(hearts.size() == 1 && hearts.get(0).getItem().getCount() == 1, hearts.size() + " hearts of the sea");
            return true;
        });
    }

    /** Guardians sting whoever touches them. Its magic does not touch them, only the spin does. */
    @GameTest(template = "pad", timeoutTicks = 1500)
    public static void onlyTheSpinStings(GameTestHelper helper) {
        Sea sea = new Sea(helper, 14);
        sea.claim(sea.generate(BuiltinStructures.OCEAN_MONUMENT, 1));
        Guardian guardian = sea.still(EntityType.GUARDIAN, 0, 0, 0);
        ServerPlayer player = sea.player(-2, 0, 0);
        Brine brine = sea.brine(12, 0, 0);
        float[] before = {0, 0}, magic = {0}, spin = {0};
        int[] hits = {0};
        sea.run(1300, tick -> {
            guardian.setHealth(30);
            brine.setHealth(brine.getMaxHealth());
            if (tick == 80) sea.hit(player, guardian);
            float dealt = sea.damage(brine, guardian) - before[0], stung = sea.damage(guardian, brine) - before[1];
            before[0] += dealt;
            before[1] += stung;
            if (brine.getMove() == Move.SPIN) {
                spin[0] += stung;
            } else {
                helper.assertTrue(stung == 0, "stung for " + stung + " without spinning at " + tick);
                magic[0] += dealt;
                if (dealt > 0) hits[0]++;
            }
            if (tick < 1000) return false;
            DevTest.LOG.info("STINGS {} from the spin, 0 from {} hits with magic that dealt {}", spin[0], hits[0], magic[0]);
            helper.assertTrue(hits[0] >= 5, "only " + hits[0] + " hits with magic");
            return true;
        });
    }

    /** Heals under water, one health every four seconds, and not on land. */
    @GameTest(template = "pad", timeoutTicks = 1500)
    public static void healsUnderWater(GameTestHelper helper) {
        Sea sea = new Sea(helper, 15);
        sea.platform(-4, 4, -4, 4, Sea.SURFACE);
        Brine wet = sea.still(Content.BRINE.get(), 0, 0, 0), dry = sea.still(Content.BRINE.get(), 0, Sea.SURFACE + 1 - sea.origin.y, 0);
        sea.run(1300, tick -> {
            if (tick == 20) {
                wet.setHealth(5);
                dry.setHealth(5);
            }
            if (tick == 420) {
                helper.assertTrue(wet.getHealth() == 10, "has " + wet.getHealth() + " health after 20 seconds under water");
                wet.setHealth(17);
            }
            if (tick < 600) return false;
            helper.assertTrue(wet.getHealth() == 18, "has " + wet.getHealth() + " health in the end");
            helper.assertTrue(dry.getHealth() == 5, "heals on land, to " + dry.getHealth());
            return true;
        });
    }

    private static int rods(Sea sea) {
        return sea.level.getEntitiesOfClass(ItemEntity.class, around(sea), item -> item.getItem().is(Content.BRINE_ROD)).stream()
                .mapToInt(item -> item.getItem().getCount()).sum();
    }

    /** One or two rods from two in five of those that are killed, and nothing else. */
    @GameTest(template = "pad", timeoutTicks = 200)
    public static void dropsRods(GameTestHelper helper) {
        Sea sea = new Sea(helper, 13);
        sea.run(100, tick -> {
            if (tick < 40) return false;
            helper.assertTrue(sea.brine(0, 0, 0).getMaxHealth() == 18, "wrong health");
            for (int i = 0; i < 99; i++) sea.brine(0, 0, 0);
            for (Brine brine : sea.level.getEntitiesOfClass(Brine.class, around(sea))) brine.hurt(brine.damageSources().generic(), 18);
            int rods = rods(sea), items = sea.level.getEntitiesOfClass(ItemEntity.class, around(sea)).stream().mapToInt(item -> item.getItem().getCount()).sum();
            DevTest.LOG.info("DROPS {} rods from 100", rods);
            helper.assertTrue(rods > 28 && rods < 92 && rods == items, rods + " rods and " + (items - rods) + " other items");
            return true;
        });
    }

    /** An elder guardian that dies some other way changes nothing. */
    @GameTest(template = "pad", timeoutTicks = 1000)
    public static void onlyCollapsesForItsPlayer(GameTestHelper helper) {
        Sea sea = new Sea(helper, 4);
        sea.claim(sea.generate(BuiltinStructures.OCEAN_MONUMENT, 1));
        Guardian guardian = sea.still(EntityType.GUARDIAN, 0, 0, 0);
        ElderGuardian elder = sea.still(EntityType.ELDER_GUARDIAN, 6, 0, 6), other = sea.still(EntityType.ELDER_GUARDIAN, -6, 0, 6);
        ServerPlayer player = sea.player(-2, 0, 0), stranger = sea.player(-9, 0, 6);
        Brine brine = sea.brine(12, 0, 0);
        sea.run(400, tick -> {
            guardian.setHealth(30);
            if (tick == 80) sea.hit(player, guardian);
            if (tick == 100) elder.hurt(sea.level.damageSources().source(DamageTypes.GENERIC_KILL), Float.MAX_VALUE);
            if (tick == 120) {
                other.setHealth(0.5F);
                sea.hit(stranger, other);
            }
            if (tick < 200) return false;
            helper.assertTrue(elder.isDeadOrDying() && other.isDeadOrDying(), "elder guardians still alive");
            helper.assertTrue(brine.isAlive() && !brine.isCollapsing() && brine.allegiance().isAiding(), "collapsed for someone else's kill");
            return true;
        });
    }

    private record Ruins(StructureStart start, Brine guard, List<BlockPos> blocks, BlockPos chest) {
    }

    private static Ruins ruins(Sea sea, boolean needsChest) {
        GameTestHelper helper = sea.helper;
        for (long seed = 1; seed < 60; seed++) {
            StructureStart start = sea.generate(BuiltinStructures.OCEAN_RUIN_COLD, seed);
            BoundingBox box = start.getBoundingBox();
            double chance = Config.GUARDING_CHANCE.get();
            Config.GUARDING_CHANCE.set(1.0);
            try {
                box.intersectingChunks().forEach(chunk -> start.placeInChunk(sea.level, sea.level.structureManager(), sea.level.getChunkSource().getGenerator(),
                        sea.level.getRandom(), new BoundingBox(chunk.getMinBlockX(), sea.level.getMinBuildHeight(), chunk.getMinBlockZ(), chunk.getMaxBlockX(), sea.level.getMaxBuildHeight(), chunk.getMaxBlockZ()), chunk));
            } finally {
                Config.GUARDING_CHANCE.set(chance);
            }
            List<BlockPos> blocks = new ArrayList<>();
            BlockPos chest = null;
            for (BlockPos pos : BlockPos.betweenClosed(box.minX(), Sea.FLOOR - 4, box.minZ(), box.maxX(), Sea.FLOOR + 20, box.maxZ())) {
                if (!RuinGuards.isRuinBlock(sea.level, pos)) continue;
                blocks.add(pos.immutable());
                if (sea.level.getBlockState(pos).is(Blocks.CHEST)) chest = pos.immutable();
            }
            List<Brine> guards = sea.level.getEntitiesOfClass(Brine.class, around(sea));
            helper.assertTrue(guards.size() == 1, guards.size() + " guards");
            helper.assertTrue(guards.get(0).isGuarding(), "the guard has no post");
            helper.assertTrue(blocks.size() > 10, "only " + blocks.size() + " ruin blocks");
            if (chest != null || !needsChest) return new Ruins(start, guards.get(0), blocks, chest);
            guards.get(0).discard();
            blocks.forEach(pos -> sea.level.setBlock(pos, Blocks.WATER.defaultBlockState(), 2));
            box.intersectingChunks().forEach(chunk -> sea.level.getChunk(chunk.x, chunk.z).removeData(Content.RUIN_BLOCKS));
        }
        throw new IllegalStateException("no ruins with a chest");
    }

    /** Circles slowly, ignores players and what they do around the ruins, and attacks when they break a part of them. */
    @GameTest(templateNamespace = "the_brine_land", template = "pad", timeoutTicks = 6000)
    public static void guardsRuins(GameTestHelper helper) {
        Sea sea = new Sea(helper, 5);
        Ruins ruins = ruins(sea, false);
        Brine brine = ruins.guard;
        GuardPost post = brine.guardPost();
        Vec3 center = Vec3.atCenterOf(post.center());
        ServerPlayer player = sea.player(0, 0, 0);
        BlockPos sand = post.center().offset(post.radius() - 1, -1, 0);
        double[] turned = {0}, last = {0}, speed = {0}, range = {99, 0};
        sea.run(5500, tick -> {
            // Some ruins come with Drowned, which have nothing to do with this.
            sea.level.getEntitiesOfClass(net.minecraft.world.entity.monster.Drowned.class, around(sea)).forEach(net.minecraft.world.entity.Entity::discard);
            Vec3 arm = brine.position().subtract(center);
            double angle = Math.atan2(arm.z, arm.x);
            if (tick > 200 && tick <= 1700) {
                turned[0] += net.minecraft.util.Mth.wrapDegrees(Math.toDegrees(angle - last[0]));
                speed[0] += brine.position().distanceTo(new Vec3(brine.xo, brine.yo, brine.zo)) * 20 / 1500;
                range[0] = Math.min(range[0], arm.horizontalDistance());
                range[1] = Math.max(range[1], arm.horizontalDistance());
            }
            last[0] = angle;
            if (tick < 1750) helper.assertTrue(brine.getTarget() == null, "attacks for no reason at " + tick);
            if (tick == 600) {
                CompoundTag saved = brine.saveWithoutId(new CompoundTag());
                Brine copy = Content.BRINE.get().create(sea.level);
                copy.load(saved);
                helper.assertTrue(post.equals(copy.guardPost()) && copy.isPersistenceRequired(), "forgets its post");
            }
            if (tick == 1710) {
                DevTest.LOG.info("GUARDS turned {} degrees at {} blocks per second, {} to {} from the center, radius {}", turned[0], speed[0], range[0], range[1], post.radius());
                double expected = Math.toDegrees(speed[0] * 75 / post.radius());
                helper.assertTrue(Math.abs(turned[0]) > expected * 0.8, "turned " + turned[0] + " degrees, " + expected + " would be one steady round");
                helper.assertTrue(speed[0] > 0.5 && speed[0] < 2.5, "moves at " + speed[0]);
                helper.assertTrue(range[0] > post.radius() * 0.5 && range[1] < post.radius() + 5, "strays, " + range[0] + " to " + range[1]);
                helper.assertTrue(!RuinGuards.isRuinBlock(sea.level, sand), "sand next to the ruins counts as ruins");
                player.moveTo(Vec3.atCenterOf(sand.above()));
                helper.assertTrue(player.gameMode.destroyBlock(sand), "could not break the sand");
            }
            if (tick == 1750) {
                helper.assertTrue(player.isAlive(), "the player is dead");
                BlockPos part = ruins.blocks.stream().filter(pos -> !sea.level.getBlockState(pos).is(Blocks.CHEST)).findFirst().orElseThrow();
                player.moveTo(Vec3.atCenterOf(part.above()));
                helper.assertTrue(player.gameMode.destroyBlock(part), "could not break " + sea.level.getBlockState(part));
                helper.assertTrue(brine.getTarget() == player, "does not mind that its ruins get broken");
                helper.assertTrue(!RuinGuards.isRuinBlock(sea.level, part), "the broken block still counts");
            }
            if (tick < 1800 || !player.isDeadOrDying()) return false;
            helper.assertTrue(brine.getTarget() == null || brine.getTarget() == player, "found someone else to attack");
            if (brine.getTarget() != null || brine.position().subtract(center).horizontalDistance() > post.radius() + 5) return false;
            DevTest.LOG.info("GUARDS killed the player and was back at {}", tick);
            return true;
        });
    }

    /** Keeps circling its own ruins under a rock ceiling, which is the first sea floor from above, and next to a drop. */
    @GameTest(templateNamespace = "the_brine_land", template = "pad", timeoutTicks = 3000)
    public static void guardsRuinsBetweenIslands(GameTestHelper helper) {
        Sea sea = new Sea(helper, 20);
        Ruins ruins = ruins(sea, false);
        Brine brine = ruins.guard;
        GuardPost post = brine.guardPost();
        BlockPos middle = post.center();
        int reach = post.radius() + 10, ceiling = Sea.FLOOR + 22;
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-reach, 0, -reach).atY(ceiling), middle.offset(reach, 0, reach).atY(ceiling))) {
            sea.level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
        }
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(post.radius() - 2, 0, -reach).atY(Sea.FLOOR - 24), middle.offset(reach, 0, reach).atY(Sea.FLOOR - 1))) {
            sea.level.setBlock(pos, Blocks.WATER.defaultBlockState(), 2 | 16);
        }
        Vec3 center = Vec3.atCenterOf(middle);
        double[] turned = {0}, last = {0}, speed = {0}, height = {99, -99};
        sea.run(2500, tick -> {
            sea.level.getEntitiesOfClass(net.minecraft.world.entity.monster.Drowned.class, around(sea)).forEach(net.minecraft.world.entity.Entity::discard);
            Vec3 arm = brine.position().subtract(center);
            double angle = Math.atan2(arm.z, arm.x);
            if (tick > 200) {
                turned[0] += net.minecraft.util.Mth.wrapDegrees(Math.toDegrees(angle - last[0]));
                speed[0] += brine.position().distanceTo(new Vec3(brine.xo, brine.yo, brine.zo)) * 20 / 1500;
                height[0] = Math.min(height[0], arm.y);
                height[1] = Math.max(height[1], arm.y);
            }
            last[0] = angle;
            if (tick < 1700) return false;
            double expected = Math.toDegrees(speed[0] * 75 / post.radius());
            DevTest.LOG.info("BETWEEN turned {} of {} degrees at {} blocks per second, {} to {} over the floor of the ruins", turned[0], expected, speed[0], height[0], height[1]);
            helper.assertTrue(speed[0] > 0.5 && Math.abs(turned[0]) > expected * 0.8, "turned " + turned[0] + " degrees at " + speed[0] + " blocks per second, " + expected + " would be one steady round");
            helper.assertTrue(height[0] > -8 && height[1] < 12, "leaves the height of its ruins, " + height[0] + " to " + height[1]);
            return true;
        });
    }

    /** Mods with very tall worlds place a structure in slices, bottom to top. Still one guard, and every block counts once. */
    @GameTest(templateNamespace = "the_brine_land", template = "pad", timeoutTicks = 200)
    public static void oneGuardForAllSlices(GameTestHelper helper) {
        Sea sea = new Sea(helper, 21);
        Ruins ruins = ruins(sea, false);
        ruins.guard.discard();
        BoundingBox box = ruins.start.getBoundingBox();
        box.intersectingChunks().forEach(chunk -> sea.level.getChunk(chunk.x, chunk.z).removeData(Content.RUIN_BLOCKS));
        BlockPos middle = ruins.guard.guardPost().center();
        ChunkPos home = new ChunkPos(middle);
        double chance = Config.GUARDING_CHANCE.get();
        Config.GUARDING_CHANCE.set(1.0);
        try {
            for (int y = sea.level.getMinBuildHeight(); y < sea.level.getMaxBuildHeight(); y += 16) {
                BoundingBox slice = new BoundingBox(home.getMinBlockX(), y, home.getMinBlockZ(), home.getMaxBlockX(), y + 15, home.getMaxBlockZ());
                RuinGuards.whilePlacing(ruins.start, sea.level, slice, home, () -> {
                    for (int up = 0; up < 20; up++) {
                        BlockPos pos = middle.above(up);
                        if (slice.isInside(pos)) sea.level.setBlock(pos, Blocks.GOLD_BLOCK.defaultBlockState(), 2);
                    }
                });
            }
        } finally {
            Config.GUARDING_CHANCE.set(chance);
        }
        long guards = sea.level.getEntitiesOfClass(Brine.class, around(sea)).stream().filter(brine -> !brine.isRemoved()).count();
        int blocks = 0;
        for (int up = 0; up < 20; up++) if (RuinGuards.isRuinBlock(sea.level, middle.above(up))) blocks++;
        DevTest.LOG.info("SLICES {} guards, {} of 20 blocks", guards, blocks);
        helper.assertTrue(guards == 1, guards + " guards");
        helper.assertTrue(blocks == 20, blocks + " of 20 blocks count as ruins");
        helper.succeed();
    }

    @GameTest(templateNamespace = "the_brine_land", template = "pad", timeoutTicks = 1000)
    public static void guardsChests(GameTestHelper helper) {
        Sea sea = new Sea(helper, 6);
        Ruins ruins = ruins(sea, true);
        BlockPos own = BlockPos.containing(sea.origin);
        sea.level.setBlock(own, Blocks.CHEST.defaultBlockState(), 3);
        ServerPlayer player = sea.player(0, 1, 0);
        sea.run(200, tick -> {
            if (tick == 20) {
                open(player, own);
                helper.assertTrue(player.hasContainerOpen(), "could not open the other chest");
                helper.assertTrue(ruins.guard.getTarget() == null, "minds a chest that is not part of the ruins");
                player.closeContainer();
            }
            if (tick == 40) {
                for (BlockPos pos : BlockPos.betweenClosed(ruins.chest.above(), ruins.chest.above(2))) {
                    BlockState cover = sea.level.getBlockState(pos);
                    if (cover.getFluidState().isEmpty()) sea.level.setBlock(pos.immutable(), Blocks.WATER.defaultBlockState(), 2);
                }
                player.moveTo(Vec3.atCenterOf(ruins.chest.above()));
                open(player, ruins.chest);
                helper.assertTrue(player.hasContainerOpen(), "could not open the chest");
                helper.assertTrue(ruins.guard.getTarget() == player, "does not mind that its chest gets opened");
                return true;
            }
            return false;
        });
    }

    private static void open(ServerPlayer player, BlockPos chest) {
        player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(chest), Direction.UP, chest, false));
    }

    /** Strafes around whoever hit it, casts both spells, and spins when they come close. */
    @GameTest(template = "pad", timeoutTicks = 2000)
    public static void fightsInWater(GameTestHelper helper) {
        Sea sea = new Sea(helper, 7);
        ServerPlayer player = sea.player(0, 0, 0);
        Brine brine = sea.brine(3, 0, 0);
        int[] casts = {0}, spins = {0};
        Set<Integer> waves = new HashSet<>(), bolts = new HashSet<>();
        Move[] last = {Move.NONE};
        double[] moved = {0};
        sea.run(1500, tick -> {
            player.setHealth(20);
            player.removeAllEffects();
            if (tick < 70) return false;
            if (tick == 70) sea.hit(player, brine);
            helper.assertTrue(brine.getTarget() == player, "stopped fighting at " + tick);
            Move move = brine.getMove();
            if (move != last[0] && move == Move.CAST) casts[0]++;
            if (move != last[0] && move == Move.SPIN) spins[0]++;
            last[0] = move;
            moved[0] += brine.position().distanceTo(new Vec3(brine.xo, brine.yo, brine.zo));
            sea.level.getEntitiesOfClass(Wave.class, around(sea)).forEach(wave -> waves.add(wave.getId()));
            sea.level.getEntitiesOfClass(WaterBolt.class, around(sea)).forEach(bolt -> bolts.add(bolt.getId()));
            if (tick == 700) player.moveTo(brine.position().add(1, 0, 0));
            if (tick < 1270) return false;
            DevTest.LOG.info("FIGHTS casts {} waves {} bolts {} spins {} damage {} average speed {}", casts[0], waves.size(), bolts.size(), spins[0],
                    sea.damage(brine, player), moved[0] / 60);
            helper.assertTrue(casts[0] >= 12, casts[0] + " casts in a minute");
            helper.assertTrue(waves.size() >= 5 && waves.size() % 5 == 0, waves.size() + " waves");
            helper.assertTrue(bolts.size() >= 2, bolts.size() + " bolts");
            helper.assertTrue(spins[0] >= 1, "never spun");
            helper.assertTrue(sea.damage(brine, player) >= 20, "only dealt " + sea.damage(brine, player));
            return true;
        });
    }

    /** Follows its target onto land inside its bubble, bubbles them, and goes home when they are gone. */
    @GameTest(templateNamespace = "the_brine_land", template = "pad", timeoutTicks = 3000)
    public static void chasesOnLand(GameTestHelper helper) {
        Sea sea = new Sea(helper, 8);
        sea.platform(0, 40, -20, 20, Sea.SURFACE);
        double top = Sea.SURFACE + 1 - sea.origin.y;
        ServerPlayer player = sea.player(28, top, 0);
        Brine brine = sea.brine(-6, top - 5, 0);
        int[] dry = {0}, left = {0};
        boolean[] bubbled = {false};
        double[] nearest = {99};
        sea.run(2800, tick -> {
            if (left[0] == 0) {
                player.setHealth(20);
                if (tick == 70) brine.hurt(brine.damageSources().playerAttack(player), 1);
                if (tick > 70) helper.assertTrue(brine.getTarget() == player, "gave up at " + tick);
                if (!brine.isInWater()) dry[0]++;
                nearest[0] = Math.min(nearest[0], brine.distanceTo(player));
                if (tick % 200 == 0) DevTest.LOG.info("CHASES at {}: {}", tick, sea.offset(brine));
                if (player.hasEffect(Content.BUBBLED)) {
                    bubbled[0] = true;
                    helper.assertTrue(player.hasData(Content.IN_BUBBLE), "nobody can see the bubble");
                }
                if (tick < 1300) return false;
                DevTest.LOG.info("CHASES dry for {} ticks, nearest {}, damage {}, bubbled {}", dry[0], nearest[0], sea.damage(brine, player), bubbled[0]);
                helper.assertTrue(dry[0] > 600 && nearest[0] < 12, "did not follow onto land, nearest " + nearest[0]);
                helper.assertTrue(sea.damage(brine, player) >= 15, "only dealt " + sea.damage(brine, player));
                helper.assertTrue(bubbled[0], "never bubbled the player");
                sea.leave(player);
                left[0] = tick;
                return false;
            }
            if (!brine.isInWater() || tick < left[0] + 20) return false;
            DevTest.LOG.info("CHASES back in the water after {} ticks", tick - left[0]);
            return true;
        });
    }

    /** Comes along into a drained room, helps there, and stays with the player. */
    @GameTest(templateNamespace = "the_brine_land", template = "pad", timeoutTicks = 3000)
    public static void followsIntoDrainedRoom(GameTestHelper helper) {
        Sea sea = new Sea(helper, 10);
        sea.claim(sea.generate(BuiltinStructures.OCEAN_MONUMENT, 1));
        sea.drainedRoom(12, 8);
        Guardian guardian = sea.still(EntityType.GUARDIAN, 8, 0, 0);
        ServerPlayer player = sea.player(6, 0, 0);
        Brine brine = sea.brine(-20, 0, 0);
        int[] dead = {0};
        sea.run(2500, tick -> {
            player.setHealth(20);
            brine.setHealth(brine.getMaxHealth());
            if (tick == 5) {
                helper.assertTrue(!player.isInWater() && !guardian.isInWater(), "the room is not dry");
                sea.hit(player, guardian);
                helper.assertTrue(brine.allegiance().isAiding(), "does not help");
            }
            if (tick > 5) helper.assertTrue(brine.allegiance().isAiding(), "gave up on the player at " + tick);
            helper.assertTrue(sea.damage(brine, player) == 0, "hurt the player it helps");
            if (guardian.isAlive()) return false;
            if (dead[0] == 0) {
                dead[0] = tick;
                sea.put(player, 6, 0, 8);
                DevTest.LOG.info("DRAINED killed the guardian at {}, dealt {}", tick, sea.damage(brine, guardian));
                helper.assertTrue(!brine.isInWater(), "never came in");
            }
            if (tick < dead[0] + 200) return false;
            helper.assertTrue(!brine.isInWater() && brine.distanceTo(player) < 9, "does not stay with the player, " + brine.distanceTo(player) + " away");
            return true;
        });
    }

    /** The bubble drowns someone on dry land. Water washes it off. */
    @GameTest(templateNamespace = "the_brine_land", template = "pad", timeoutTicks = 1000)
    public static void bubbleDrowns(GameTestHelper helper) {
        Sea sea = new Sea(helper, 9);
        sea.divingGear = false;
        sea.platform(-2, 2, -2, 2, Sea.SURFACE);
        double top = Sea.SURFACE + 1 - sea.origin.y;
        ServerPlayer player = sea.player(0, top, 0);
        sea.run(500, tick -> {
            if (tick == 70) {
                helper.assertTrue(player.getAirSupply() == player.getMaxAirSupply(), "already out of breath");
                player.addEffect(new MobEffectInstance(Content.BUBBLED, 200));
            }
            if (tick == 80) {
                helper.assertTrue(player.hasData(Content.IN_BUBBLE), "nobody can see the bubble");
                Guardian copy = EntityType.GUARDIAN.create(sea.level), saved = EntityType.GUARDIAN.create(sea.level);
                saved.addEffect(new MobEffectInstance(Content.BUBBLED, 200));
                copy.load(saved.saveWithoutId(new CompoundTag()));
                helper.assertTrue(copy.hasEffect(Content.BUBBLED) && copy.hasData(Content.IN_BUBBLE), "the bubble is gone after a reload");
            }
            if (tick == 120) helper.assertTrue(player.getAirSupply() < 230, "still breathes, air " + player.getAirSupply());
            if (tick == 260) helper.assertTrue(player.getHealth() < 20, "does not drown, air " + player.getAirSupply());
            if (tick == 280) {
                helper.assertTrue(!player.hasEffect(Content.BUBBLED) && !player.hasData(Content.IN_BUBBLE), "the bubble never pops");
                player.addEffect(new MobEffectInstance(Content.BUBBLED, 200));
                sea.put(player, 10, 0, 0);
            }
            if (tick < 300) return false;
            helper.assertTrue(!player.hasEffect(Content.BUBBLED) && !player.hasData(Content.IN_BUBBLE), "water does not wash the bubble off");
            return true;
        });
    }

    /** Dances for a conduit, stays, fights monsters but nobody else, and leaves without a grudge once somebody breaks the frame. */
    @GameTest(template = "pad", timeoutTicks = 4000)
    public static void takesToConduits(GameTestHelper helper) {
        Sea sea = new Sea(helper, 22);
        BlockPos conduit = BlockPos.containing(sea.origin);
        sea.level.setBlockAndUpdate(conduit, net.minecraft.world.level.block.Blocks.CONDUIT.defaultBlockState().setValue(net.minecraft.world.level.block.ConduitBlock.WATERLOGGED, true));
        for (int i = -2; i <= 2; i++) for (int j = -2; j <= 2; j++) if (Math.abs(i) == 2 || Math.abs(j) == 2) {
            sea.level.setBlockAndUpdate(conduit.offset(i, 0, j), net.minecraft.world.level.block.Blocks.PRISMARINE.defaultBlockState());
        }
        Brine brine = sea.type(Content.BRINE.get(), 18, 0, 3);
        ServerPlayer player = sea.player(-6, 0, 0);
        net.minecraft.world.entity.monster.Drowned[] drowned = new net.minecraft.world.entity.monster.Drowned[1];
        int[] phase = {0}, since = {0};
        double[] far = {0};
        Set<BlockPos> places = new HashSet<>();
        sea.run(3800, tick -> {
            int time = tick - since[0];
            helper.assertTrue(brine.getTarget() != player, "is angry at the player");
            switch (phase[0]) {
                case 0 -> {
                    helper.assertTrue(time < 700, "does not dance, at " + sea.offset(brine) + " found " + brine.haven().found() + " " + brine.getMove());
                    if (brine.getMove() != Brine.Move.DANCE) return false;
                    helper.assertTrue(!brine.requiresCustomPersistence() && brine.haven().found() != null, "stays before it has danced");
                }
                case 1 -> {
                    helper.assertTrue(time < 80, "does not settle");
                    if (!brine.haven().isSettled()) return false;
                    helper.assertTrue(time > 55 && brine.requiresCustomPersistence() && conduit.equals(brine.haven().home()), "danced only for " + time);
                    Brine copy = Content.BRINE.get().create(sea.level);
                    copy.load(brine.saveWithoutId(new CompoundTag()));
                    helper.assertTrue(conduit.equals(copy.haven().home()), "forgets it");
                }
                case 2 -> {
                    places.add(brine.blockPosition());
                    far[0] = Math.max(far[0], Math.sqrt(conduit.distToCenterSqr(brine.position())));
                    if (time < 800) return false;
                    DevTest.LOG.info("CONDUIT {} places, up to {} away", places.size(), far[0]);
                    helper.assertTrue(places.size() > 30 && far[0] < 22, "patrols " + places.size() + " places, up to " + far[0] + " away");
                    drowned[0] = sea.still(EntityType.DROWNED, -9, 0, -7);
                }
                case 3 -> {
                    helper.assertTrue(time < 1200, "leaves the drowned alone, target " + brine.getTarget());
                    brine.setHealth(brine.getMaxHealth());
                    if (drowned[0].isAlive()) return false;
                    helper.assertTrue(sea.damage(brine, drowned[0]) > 0 && sea.damage(brine, player) == 0, "somebody else did that");
                    DevTest.LOG.info("CONDUIT drowned is gone after {}", time);
                }
                case 4 -> {
                    if (time < 60) return false;
                    player.gameMode.destroyBlock(conduit.offset(2, 0, 0));
                    sea.level.destroyBlock(conduit.offset(2, 0, 0), false);
                }
                case 5 -> {
                    helper.assertTrue(time < 80, "does not mind");
                    if (brine.getMove() != Brine.Move.MOPE) return false;
                    helper.assertTrue(!brine.haven().isSettled() && !brine.requiresCustomPersistence() && brine.getTarget() == null, "stays anyway");
                }
                default -> {
                    if (time < 200) return false;
                    helper.assertTrue(brine.getMove() == Brine.Move.NONE && !brine.haven().isSettled(), "still mopes");
                    return true;
                }
            }
            phase[0]++;
            since[0] = tick;
            return false;
        });
    }
}
