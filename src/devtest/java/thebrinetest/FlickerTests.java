package thebrinetest;

import io.github.ashrielv.thebrine.Config;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.entity.BlazeCooling;
import io.github.ashrielv.thebrine.entity.Ember;
import io.github.ashrielv.thebrine.entity.Flicker;
import io.github.ashrielv.thebrine.entity.Flicker.Attack;
import io.github.ashrielv.thebrine.pet.Bond;
import io.github.ashrielv.thebrine.pet.Bond.Order;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.commands.FillBiomeCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static thebrinetest.Sea.YARD;

@GameTestHolder("the_brine_flicker")
@PrefixGameTestTemplate(false)
public final class FlickerTests {
    private FlickerTests() {
    }

    private static AABB around(Sea sea) {
        return AABB.ofSize(sea.origin.add(0, YARD, 0), 80, 40, 80);
    }

    private static Flicker flicker(Sea sea, double x, double z) {
        return sea.add(Content.FLICKER.get(), x, YARD, z);
    }

    /** A click with this in the hand. Returns what is in the hand afterwards. */
    private static ItemStack use(ServerPlayer player, Mob mob, Item item) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        player.interactOn(mob, InteractionHand.MAIN_HAND);
        return player.getMainHandItem();
    }

    private static Flicker tamed(Sea sea, ServerPlayer owner, double x, double z) {
        Flicker flicker = flicker(sea, x, z);
        use(owner, flicker, Items.WATER_BUCKET);
        use(owner, flicker, Items.LAVA_BUCKET);
        owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        sea.helper.assertTrue(Bond.of(flicker) != null, "not tamed");
        return flicker;
    }

    /** Walks into its pool, sits there with only the head out, heals, and moves about. */
    @GameTest(template = "pad", timeoutTicks = 2000)
    public static void soaksInLava(GameTestHelper helper) {
        Sea sea = new Sea(helper, 0);
        sea.yard(16, 6, 0, 3, 3);
        Flicker flicker = flicker(sea, -8, 0);
        flicker.setHealth(5);
        int[] arrived = {0};
        double[] range = {99, -99};
        Set<BlockPos> places = new HashSet<>();
        sea.run(1700, tick -> {
            helper.assertTrue(flicker.isAlive(), "died");
            if (arrived[0] == 0) {
                if (flicker.isInLava()) arrived[0] = tick;
                helper.assertTrue(tick < 300, "did not find its lava, is at " + sea.offset(flicker));
                return false;
            }
            int since = tick - arrived[0];
            helper.assertTrue(since < 40 || flicker.isInLava(), "left the lava at " + sea.offset(flicker));
            if (since > 60) {
                // The surface of a lava source is 1/9 below the top of its block.
                double head = flicker.getY() + flicker.getEyeHeight() - (sea.origin.y + YARD - 1 / 9.0);
                range[0] = Math.min(range[0], head);
                range[1] = Math.max(range[1], head);
                places.add(flicker.blockPosition());
            }
            if (since < 1200) return false;
            DevTest.LOG.info("SOAKS after {} ticks, eyes {} to {} above the lava, {} places, health {}", arrived[0], range[0], range[1], places.size(), flicker.getHealth());
            helper.assertTrue(range[0] > 0.05 && range[1] < 0.6, "eyes from " + range[0] + " to " + range[1] + " above the lava");
            helper.assertTrue(places.size() > 2, "never moved");
            helper.assertTrue(flicker.getHealth() == flicker.getMaxHealth(), "did not heal");
            return true;
        });
    }

    /** Wild ones only come out of lava from world generation, which writes into the chunk itself. Not out of what anyone put there later, and not out of what flows. */
    @GameTest(template = "pad", timeoutTicks = 200)
    public static void spawnsInNaturalLavaOnly(GameTestHelper helper) {
        Sea sea = new Sea(helper, 11);
        ServerLevel level = sea.level;
        BlockPos natural = BlockPos.containing(sea.origin).above(40), placed = natural.east(3), poured = natural.east(6), refilled = natural.south(3), flowing = natural.south(6);
        LevelChunk chunk = level.getChunkAt(natural);
        int cave = Config.FLICKER_CAVE_RARITY.get(), surface = Config.FLICKER_SURFACE_RARITY.get();
        Config.FLICKER_CAVE_RARITY.set(1);
        Config.FLICKER_SURFACE_RARITY.set(1);
        try {
            BlockState lava = Blocks.LAVA.defaultBlockState();
            chunk.setBlockState(natural, lava, false);
            level.setBlock(placed, lava, 2);
            ((BucketItem) Items.LAVA_BUCKET).emptyContents(null, level, poured, null);
            chunk.setBlockState(refilled, lava, false);
            level.setBlock(refilled, Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(refilled, lava, 2);
            chunk.setBlockState(flowing, lava.setValue(LiquidBlock.LEVEL, 2), false);
            List<Boolean> spawns = new ArrayList<>();
            for (BlockPos pos : List.of(natural, placed, poured, refilled, flowing)) {
                helper.assertTrue(level.getFluidState(pos).is(FluidTags.LAVA), "no lava at " + pos);
                spawns.add(Flicker.checkSpawnRules(Content.FLICKER.get(), level, MobSpawnType.NATURAL, pos, level.getRandom()));
            }
            DevTest.LOG.info("NATURAL spawns in lava that is natural, placed, poured, taken and refilled, flowing: {}", spawns);
            helper.assertTrue(spawns.equals(List.of(true, false, false, false, false)), "spawns in the wrong lava: " + spawns);
        } finally {
            Config.FLICKER_CAVE_RARITY.set(cave);
            Config.FLICKER_SURFACE_RARITY.set(surface);
            for (BlockPos pos : List.of(natural, placed, poured, refilled, flowing)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
        helper.succeed();
    }

    /** How often it attacks in lava and on land, with what, and what that does. */
    @GameTest(template = "pad", timeoutTicks = 3000)
    public static void attacksFasterInLava(GameTestHelper helper) {
        Sea sea = new Sea(helper, 1);
        sea.yard(24, 14, 0, 2, 2);
        Flicker land = flicker(sea, -14, 0), bather = flicker(sea, 14, 0);
        // Neither moves, but one of them can bathe. Nobody burns to death.
        ServerPlayer first = sea.player(-11, YARD, 0), second = sea.player(18, YARD, 0);
        int[] waves = {0, 0}, fountains = {0, 0}, charged = {0, 0};
        Attack[] last = {Attack.NONE, Attack.NONE};
        Set<Integer> embers = new HashSet<>();
        int[] fires = {0}, burning = {0};
        // Off on test servers.
        sea.level.getGameRules().getRule(GameRules.RULE_DOFIRETICK).set(true, sea.level.getServer());
        sea.run(1300, tick -> {
            for (ServerPlayer player : List.of(first, second)) {
                player.setHealth(20);
                player.getFoodData().setFoodLevel(10);
                if (player.isOnFire()) burning[0]++;
            }
            land.setHealth(14);
            bather.setHealth(14);
            for (int i = 0; i < 2; i++) {
                Flicker flicker = i == 0 ? land : bather;
                Attack attack = flicker.getAttack();
                if (attack != last[i] && attack != Attack.NONE) (attack == Attack.WAVE ? waves : fountains)[i]++;
                last[i] = attack;
            }
            for (Ember ember : sea.level.getEntitiesOfClass(Ember.class, around(sea))) embers.add(ember.getId());
            if (tick % 5 == 0) {
                BlockPos floor = BlockPos.containing(sea.origin).above(YARD);
                for (BlockPos pos : BlockPos.betweenClosed(floor.offset(-24, 0, -10), floor.offset(24, 0, 10))) {
                    if (sea.level.getBlockState(pos).is(Blocks.FIRE)) {
                        fires[0]++;
                        sea.level.removeBlock(pos.immutable(), false);
                    }
                }
            }
            if (tick < 1200) return false;
            float byLand = sea.damage(land, first), byBather = sea.damage(bather, second);
            DevTest.LOG.info("ATTACKS in 60 s on land: {} waves, {} fountains, {} damage; in lava: {} waves, {} fountains, {} damage; {} embers, {} fires, {} ticks burning",
                    waves[0], fountains[0], byLand, waves[1], fountains[1], byBather, embers.size(), fires[0], burning[0]);
            helper.assertTrue(waves[0] > 3 && waves[1] > 3 && fountains[0] + fountains[1] > 3, "too few attacks");
            helper.assertTrue(waves[1] + fountains[1] > 2 * (waves[0] + fountains[0]), "not much faster in lava");
            helper.assertTrue(byLand > 10 && byBather > byLand, "hardly hurt anyone");
            helper.assertTrue(embers.size() >= 3 * (fountains[0] + fountains[1] - 2) && embers.size() <= 6 * (fountains[0] + fountains[1]), "wrong number of embers");
            helper.assertTrue(fires[0] > 3 && burning[0] > 100, "lit nothing");
            return true;
        });
    }

    /** Badly hurt it runs home and heals before it comes back. With no lava around it stands its ground. */
    @GameTest(template = "pad", timeoutTicks = 3000)
    public static void fleesHome(GameTestHelper helper) {
        Sea sea = new Sea(helper, 2);
        sea.yard(20, 12, 0, 2, 3);
        Flicker flicker = flicker(sea, -2, 0);
        ServerPlayer player = sea.player(-5, YARD, 0);
        int[] phase = {0}, since = {0};
        sea.run(2500, tick -> {
            player.setHealth(20);
            int time = tick - since[0];
            switch (phase[0]) {
                case 0 -> {
                    if (time < 40) return false;
                    helper.assertTrue(!flicker.isFrightened(), "frightened for no reason");
                    sea.hit(player, flicker);
                    flicker.setHealth(5);
                    sea.hit(player, flicker);
                    helper.assertTrue(flicker.isFrightened() && flicker.isAlive(), "not frightened at " + flicker.getHealth());
                    phase[0] = 1;
                    since[0] = tick;
                }
                case 1 -> {
                    helper.assertTrue(time < 200, "did not get home, is at " + sea.offset(flicker));
                    if (!flicker.isInLava()) return false;
                    DevTest.LOG.info("FLEES home in {} ticks", time);
                    phase[0] = 2;
                    since[0] = tick;
                }
                default -> {
                    if (flicker.isFrightened()) {
                        helper.assertTrue(time < 20 || flicker.isInLava(), "left its shelter at " + sea.offset(flicker));
                        helper.assertTrue(time < 900, "never calmed down, has " + flicker.getHealth());
                        return false;
                    }
                    DevTest.LOG.info("FLEES calm again with {} health after {} ticks", flicker.getHealth(), time);
                    helper.assertTrue(flicker.getHealth() > 9, "calm too early");
                    return true;
                }
            }
            return false;
        });
    }

    @GameTest(template = "pad", timeoutTicks = 1500)
    public static void standsItsGroundWithoutLava(GameTestHelper helper) {
        Sea sea = new Sea(helper, 3);
        sea.yard(16, 0, 0, -1, 0);
        Flicker flicker = flicker(sea, 2, 0);
        ServerPlayer player = sea.player(-2, YARD, 0);
        boolean[] attacked = {false};
        sea.run(700, tick -> {
            player.setHealth(20);
            if (tick < 20) return false;
            if (tick == 20) {
                flicker.setHealth(6);
                sea.hit(player, flicker);
                helper.assertTrue(flicker.lava() == null, "knows of lava at " + flicker.lava());
            }
            helper.assertTrue(!flicker.isFrightened(), "frightened with nowhere to go");
            helper.assertTrue(flicker.distanceTo(player) < 8, "ran away");
            attacked[0] |= flicker.getAttack() != Attack.NONE;
            return tick > 300 && attacked[0];
        });
    }

    /** It sets off once its owner is 6 blocks away, so it can be a little farther than that for a moment. */
    private static final double FOLLOWS = 8;

    /** Water puts it out, lava wins it over, clicks give orders, ten buckets make a blaze, and water undoes that. */
    @GameTest(template = "pad", timeoutTicks = 3000)
    public static void tamesAndMatures(GameTestHelper helper) {
        Sea sea = new Sea(helper, 4);
        sea.yard(24, 20, 20, 1, 2);
        Flicker flicker = flicker(sea, 3, 0);
        ServerPlayer player = sea.player(0, YARD, 0), stranger = sea.player(0, YARD, 20);
        Mob[] pet = {flicker};
        double[] at = {0};
        sea.run(2500, tick -> {
            player.setHealth(20);
            switch (tick) {
                case 5 -> {
                    helper.assertTrue(use(player, flicker, Items.LAVA_BUCKET).is(Items.LAVA_BUCKET), "a lit wild one took lava");
                    helper.assertTrue(use(player, flicker, Items.WATER_BUCKET).is(Items.BUCKET), "the bucket is not empty");
                    helper.assertTrue(flicker.isDoused() && BlazeCooling.isShivering(flicker) && Bond.of(flicker) == null, "not put out");
                }
                case 300 -> {
                    helper.assertTrue(sea.damage(flicker, player) == 0 && flicker.getTarget() == null && flicker.getAttack() == Attack.NONE, "attacks although it is out");
                    helper.assertTrue(flicker.isPersistenceRequired(), "would despawn");
                    double speed = flicker.getAttributeValue(Attributes.MOVEMENT_SPEED);
                    helper.assertTrue(speed < 0.1, "still fast: " + speed);
                    helper.assertTrue(use(player, flicker, Items.LAVA_BUCKET).is(Items.BUCKET), "the bucket is not empty");
                    helper.assertTrue(!flicker.isDoused() && Bond.owner(flicker) == player && Bond.of(flicker).order() == Order.FOLLOW, "not tamed");
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    sea.put(player, -12, YARD, 0);
                }
                case 460 -> {
                    helper.assertTrue(flicker.distanceTo(player) < FOLLOWS, "did not follow, is " + flicker.distanceTo(player) + " away");
                    helper.assertTrue(use(stranger, flicker, Items.WATER_BUCKET).is(Items.WATER_BUCKET), "a stranger put it out");
                    use(player, flicker, Items.AIR);
                    helper.assertTrue(Bond.of(flicker).order() == Order.STAY, "does not stay");
                    at[0] = flicker.getX();
                    sea.put(player, 5, YARD, 0);
                }
                case 600 -> {
                    helper.assertTrue(Math.abs(flicker.getX() - at[0]) < 1, "did not stay");
                    use(player, flicker, Items.AIR);
                    helper.assertTrue(Bond.of(flicker).order() == Order.FOLLOW, "does not follow again");
                }
                case 760 -> {
                    helper.assertTrue(flicker.distanceTo(player) < FOLLOWS, "did not follow again");
                    player.setShiftKeyDown(true);
                    use(player, flicker, Items.AIR);
                    player.setShiftKeyDown(false);
                    helper.assertTrue(Bond.of(flicker).order() == Order.WANDER, "does not wander");
                    at[0] = flicker.getX();
                    sea.put(player, -20, YARD, -20);
                }
                case 1400 -> {
                    helper.assertTrue(Bond.of(flicker).post().getCenter().distanceTo(flicker.position()) < 11, "wandered off to " + sea.offset(flicker));
                    use(player, flicker, Items.AIR);
                    sea.put(player, 0, YARD, 0);
                    CompoundTag saved = new CompoundTag();
                    helper.assertTrue(flicker.save(saved), "not saved");
                    Flicker copy = Content.FLICKER.get().create(sea.level);
                    copy.load(saved);
                    helper.assertTrue(Bond.of(flicker).equals(Bond.of(copy)), "forgot its owner: " + saved);
                    for (int i = 2; i < 10; i++) use(player, flicker, Items.LAVA_BUCKET);
                    helper.assertTrue(flicker.isAlive() && Bond.of(flicker).lava() == 9, "wrong count");
                    use(player, flicker, Items.LAVA_BUCKET);
                    helper.assertTrue(flicker.isRemoved(), "did not mature");
                    List<Blaze> blazes = sea.level.getEntitiesOfClass(Blaze.class, around(sea));
                    helper.assertTrue(blazes.size() == 1 && Bond.owner(blazes.get(0)) == player, blazes.size() + " blazes");
                    pet[0] = blazes.get(0);
                }
                case 1900 -> {
                    helper.assertTrue(pet[0].isAlive() && !BlazeCooling.isShivering(pet[0]), "a raised blaze cooled down");
                    helper.assertTrue(pet[0].getTarget() == null && sea.damage(pet[0], player) == 0, "a raised blaze attacks its owner");
                    helper.assertTrue(pet[0].distanceTo(player) < 8, "the blaze did not follow");
                    use(player, pet[0], Items.AIR);
                    helper.assertTrue(Bond.of(pet[0]).order() == Order.STAY, "the blaze does not stay");
                    helper.assertTrue(use(player, pet[0], Items.WATER_BUCKET).is(Items.BUCKET), "the bucket is not empty");
                    List<Flicker> flickers = sea.level.getEntitiesOfClass(Flicker.class, around(sea));
                    helper.assertTrue(pet[0].isRemoved() && flickers.size() == 1 && Bond.owner(flickers.get(0)) == player && !flickers.get(0).isDoused(), "did not shrink");
                    return true;
                }
                default -> {
                }
            }
            return false;
        });
    }

    /** Helps when its owner fights or is attacked. Its fire spares the owner, and iron golems spare it. */
    @GameTest(template = "pad", timeoutTicks = 2000)
    public static void defendsItsOwner(GameTestHelper helper) {
        Sea sea = new Sea(helper, 5);
        sea.yard(20, 16, 16, 1, 2);
        ServerPlayer owner = sea.player(0, YARD, 0);
        Flicker flicker = tamed(sea, owner, 2, 0);
        IronGolem golem = sea.add(EntityType.IRON_GOLEM, -5, YARD, -5);
        Husk husk = sea.add(EntityType.HUSK, 0, YARD, -1.3);
        husk.setTarget(owner);
        for (Mob mob : List.of(golem, husk)) mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 9999, 6));
        sea.run(1200, tick -> {
            owner.setHealth(20);
            husk.setHealth(20);
            flicker.setHealth(14);
            helper.assertTrue(golem.getTarget() != flicker, "the golem hunts the pet");
            helper.assertTrue(sea.damage(flicker, owner) == 0, "burnt its owner");
            if (tick < 600) return false;
            DevTest.LOG.info("DEFENDS {} damage to the husk", sea.damage(flicker, husk));
            helper.assertTrue(sea.damage(flicker, husk) > 5, "did not help");
            return true;
        });
    }

    /** It stays on the shore while its owner swims. Water hurts it, lava does not, and rain does not either. */
    @GameTest(template = "pad", timeoutTicks = 2000)
    public static void hatesWater(GameTestHelper helper) {
        Sea sea = new Sea(helper, 6);
        sea.yard(16, -12, -12, 1, 2);
        BlockPos floor = BlockPos.containing(sea.origin).above(YARD - 1);
        for (BlockPos pos : BlockPos.betweenClosed(floor.offset(4, -2, -8), floor.offset(14, 0, 8))) sea.level.setBlock(pos, Blocks.WATER.defaultBlockState(), 2 | 16);
        ServerPlayer owner = sea.player(0, YARD, 0);
        Flicker flicker = tamed(sea, owner, 1, 0);
        Flicker swimmer = sea.still(Content.FLICKER.get(), -8, YARD - 1, 8);
        for (BlockPos pos : BlockPos.betweenClosed(swimmer.blockPosition().offset(-1, 0, -1), swimmer.blockPosition().offset(1, 0, 1))) sea.level.setBlock(pos, Blocks.WATER.defaultBlockState(), 2 | 16);
        sea.run(900, tick -> {
            if (tick == 20) sea.put(owner, 10, YARD - 1.5, 0);
            helper.assertTrue(!flicker.isInWater(), "followed into the water");
            if (tick < 500) return false;
            helper.assertTrue(flicker.getHealth() == flicker.getMaxHealth(), "got hurt");
            helper.assertTrue(!swimmer.isAlive() || swimmer.getHealth() < 10, "water did not hurt: " + swimmer.getHealth());
            helper.assertTrue(flicker.fireImmune(), "burns");
            return true;
        });
    }

    /** Wild blazes shiver in the Overworld and burn down to Flickers after 15 seconds. */
    @GameTest(template = "pad", timeoutTicks = 1000)
    public static void blazesCoolDown(GameTestHelper helper) {
        Sea sea = new Sea(helper, 7);
        sea.yard(12, 0, 0, -1, 0);
        Blaze blaze = sea.add(EntityType.BLAZE, 0, YARD, 0);
        blaze.setCustomName(Component.literal("Sparky"));
        sea.run(600, tick -> {
            if (tick == 100) helper.assertTrue(BlazeCooling.isShivering(blaze), "does not shiver");
            List<Flicker> flickers = sea.level.getEntitiesOfClass(Flicker.class, around(sea));
            helper.assertTrue(blaze.isRemoved() == !flickers.isEmpty(), "vanished");
            if (flickers.isEmpty()) return false;
            DevTest.LOG.info("COOLS after {} ticks", tick);
            helper.assertTrue(tick > 290 && tick < 330, "after " + tick + " ticks");
            helper.assertTrue(flickers.get(0).hasCustomName() && flickers.get(0).isPersistenceRequired(), "lost its name");
            return true;
        });
    }

    /** Where snow falls they shiver, and after a while it hurts. A roof is enough to be spared. */
    @GameTest(template = "pad", timeoutTicks = 2000)
    public static void freezesInTheCold(GameTestHelper helper) {
        Sea sea = new Sea(helper, 8);
        sea.yard(12, 0, 0, -1, 0);
        BlockPos center = BlockPos.containing(sea.origin).above(YARD);
        FillBiomeCommand.fill(sea.level, center.offset(-16, -8, -16), center.offset(16, 8, 16),
                sea.level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.SNOWY_PLAINS));
        Flicker flicker = sea.still(Content.FLICKER.get(), 0, YARD, 0), sheltered = sea.still(Content.FLICKER.get(), 6, YARD, 0);
        Blaze blaze = sea.still(EntityType.BLAZE, -6, YARD, 0);
        sea.level.setBlock(sheltered.blockPosition().above(3), Blocks.STONE.defaultBlockState(), 2);
        int[] hurt = {0, 0};
        sea.run(900, tick -> {
            if (tick == 60) helper.assertTrue(BlazeCooling.isShivering(flicker) && BlazeCooling.isShivering(blaze) && !BlazeCooling.isShivering(sheltered), "wrong ones shiver");
            if (hurt[0] == 0 && flicker.getHealth() < flicker.getMaxHealth()) hurt[0] = tick;
            if (hurt[1] == 0 && blaze.getHealth() < blaze.getMaxHealth()) hurt[1] = tick;
            if (tick < 640) return false;
            DevTest.LOG.info("FREEZES from tick {} and {}, health {} and {}", hurt[0], hurt[1], flicker.getHealth(), blaze.getHealth());
            helper.assertTrue(hurt[0] > 300 && hurt[1] > 300, "hurt too early or never");
            helper.assertTrue(flicker.getHealth() > 6 && blaze.getHealth() > 12, "hurt too much");
            helper.assertTrue(sheltered.getHealth() == sheltered.getMaxHealth(), "hurt under a roof");
            return true;
        });
    }

    /** Drops rods for players only. A rod burns three times as long as coal. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void dropsFuel(GameTestHelper helper) {
        Sea sea = new Sea(helper, 9);
        sea.yard(8, 0, 0, -1, 0);
        ServerPlayer player = sea.player(5, YARD, 5);
        sea.level.getGameRules().getRule(GameRules.RULE_DOMOBLOOT).set(true, sea.level.getServer());
        sea.run(100, tick -> {
            if (tick != 5) return false;
            int rods = new ItemStack(Content.FLICKERING_ROD.get()).getBurnTime(RecipeType.SMELTING), coal = new ItemStack(Items.COAL).getBurnTime(RecipeType.SMELTING);
            helper.assertTrue(rods == 3 * coal, rods + " and " + coal);
            for (int i = 0; i < 80; i++) {
                Flicker flicker = sea.still(Content.FLICKER.get(), 0, YARD, 0);
                LivingEntity killer = i < 40 ? player : null;
                flicker.hurt(killer == null ? sea.level.damageSources().generic() : sea.level.damageSources().playerAttack(player), 1000);
                List<ItemEntity> drops = sea.level.getEntitiesOfClass(ItemEntity.class, around(sea));
                if (i == 39) {
                    int count = drops.stream().filter(drop -> drop.getItem().is(Content.FLICKERING_ROD.get())).mapToInt(drop -> drop.getItem().getCount()).sum();
                    DevTest.LOG.info("DROPS {} rods from 40", count);
                    helper.assertTrue(count > 8 && count < 32 && drops.stream().allMatch(drop -> drop.getItem().is(Content.FLICKERING_ROD.get())), count + " rods");
                    drops.forEach(ItemEntity::discard);
                } else if (i >= 40) helper.assertTrue(drops.isEmpty(), "drops without a player");
            }
            return true;
        });
    }

    /** Comes out of a deep pool for its target, up onto the shore. */
    @GameTest(template = "pad", timeoutTicks = 1500)
    public static void leavesThePoolToFight(GameTestHelper helper) {
        Sea sea = new Sea(helper, 10);
        sea.yard(24, -10, 0, 3, 4);
        Flicker flicker = sea.add(Content.FLICKER.get(), -10, YARD - 3, 0);
        ServerPlayer player = sea.player(6, YARD, 0);
        List<Double> way = new ArrayList<>();
        sea.run(800, tick -> {
            player.setHealth(20);
            if (tick % 40 == 0) way.add(Math.round(sea.offset(flicker).x * 10) / 10.0);
            if (sea.damage(flicker, player) == 0) return false;
            DevTest.LOG.info("LEAVES the pool and hits after {} ticks, x over time {}", tick, way);
            return true;
        });
    }
}
