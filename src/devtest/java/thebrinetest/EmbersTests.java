package thebrinetest;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.entity.Flicker;
import io.github.ashrielv.thebrine.metal.BoneBlaze;
import io.github.ashrielv.thebrine.metal.CopperBlaze;
import io.github.ashrielv.thebrine.metal.DawnstoneBlaze;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.MetalBlaze;
import io.github.ashrielv.thebrine.metal.MetalFlicker;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.pet.Bond;
import io.github.ashrielv.thebrine.pet.Soul;
import it.crystalnest.prometheus.api.FireManager;
import it.crystalnest.prometheus.api.type.FireTyped;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static thebrinetest.Sea.YARD;

/** With Embers Re-Ignited, Create Vintage and Create Crafts & Additions: molten metals, borrowed weapons and metal rods. */
@GameTestHolder("the_brine_embers")
@PrefixGameTestTemplate(false)
public final class EmbersTests {
    private EmbersTests() {
    }

    private static Item bucket(String metal) {
        Item item = item("embers:molten_" + metal + "_bucket");
        if (item == Items.AIR) throw new IllegalStateException("no bucket of " + metal);
        return item;
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }

    private static BlockState molten(String metal) {
        BlockState state = BuiltInRegistries.FLUID.get(ResourceLocation.parse("embers:molten_" + metal)).defaultFluidState().createLegacyBlock();
        if (state.isAir()) throw new IllegalStateException("no molten " + metal);
        return state;
    }

    /** Turns the lava of the yard into something else. */
    private static void fill(Sea sea, BlockState state) {
        List<BlockPos> lava = new ArrayList<>();
        BlockPos.betweenClosedStream(MetalTests.around(sea).deflate(30, 10, 30)).filter(pos -> sea.level.getFluidState(pos).isSource() && sea.level.getBlockState(pos).is(Blocks.LAVA)).forEach(pos -> lava.add(pos.immutable()));
        sea.helper.assertTrue(!lava.isEmpty(), "no pool");
        lava.forEach(pos -> sea.level.setBlock(pos, state, 2));
    }

    @GameTest(template = "pad", timeoutTicks = 500)
    public static void leadBath(GameTestHelper helper) {
        bathe(helper, 40, Metal.LEAD);
    }

    @GameTest(template = "pad", timeoutTicks = 500)
    public static void platinumBath(GameTestHelper helper) {
        bathe(helper, 41, Metal.PLATINUM);
    }

    @GameTest(template = "pad", timeoutTicks = 500)
    public static void goldBath(GameTestHelper helper) {
        bathe(helper, 42, Metal.GOLD);
    }

    @GameTest(template = "pad", timeoutTicks = 500)
    public static void ironBath(GameTestHelper helper) {
        bathe(helper, 43, Metal.IRON);
    }

    @GameTest(template = "pad", timeoutTicks = 500)
    public static void dawnstoneBath(GameTestHelper helper) {
        bathe(helper, 44, Metal.DAWNSTONE);
    }

    @GameTest(template = "pad", timeoutTicks = 500)
    public static void silverBath(GameTestHelper helper) {
        bathe(helper, 45, Metal.SILVER);
    }

    @GameTest(template = "pad", timeoutTicks = 500)
    public static void copperBath(GameTestHelper helper) {
        bathe(helper, 51, Metal.COPPER);
    }

    @GameTest(template = "pad", timeoutTicks = 500)
    public static void tinBath(GameTestHelper helper) {
        bathe(helper, 54, Metal.TIN);
    }

    @GameTest(template = "pad", timeoutTicks = 500)
    public static void zincBath(GameTestHelper helper) {
        bathe(helper, 55, Metal.ZINC);
    }

    @GameTest(template = "pad", timeoutTicks = 500)
    public static void aluminumBath(GameTestHelper helper) {
        bathe(helper, 56, Metal.ALUMINUM);
    }

    @GameTest(template = "pad", timeoutTicks = 500)
    public static void electrumBath(GameTestHelper helper) {
        bathe(helper, 57, Metal.ELECTRUM);
    }

    @GameTest(template = "pad", timeoutTicks = 500)
    public static void nickelBath(GameTestHelper helper) {
        bathe(helper, 58, Metal.NICKEL);
    }

    @GameTest(template = "pad", timeoutTicks = 500)
    public static void bronzeBath(GameTestHelper helper) {
        bathe(helper, 59, Metal.BRONZE);
    }

    @GameTest(template = "pad", timeoutTicks = 500)
    public static void brassBath(GameTestHelper helper) {
        bathe(helper, 61, Metal.BRASS);
    }

    @GameTest(template = "pad", timeoutTicks = 500)
    public static void constantanBath(GameTestHelper helper) {
        bathe(helper, 62, Metal.CONSTANTAN);
    }

    @GameTest(template = "pad", timeoutTicks = 500)
    public static void invarBath(GameTestHelper helper) {
        bathe(helper, 63, Metal.INVAR);
    }

    /** Embers calls it dwarven mithril. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void mithrilBath(GameTestHelper helper) {
        bathe(helper, 71, Metal.MITHRIL);
    }

    @GameTest(template = "pad", timeoutTicks = 500)
    public static void uraniumBath(GameTestHelper helper) {
        bathe(helper, 72, Metal.URANIUM);
    }

    /** What an invar blaze makes depends on what is in the pool. */
    @GameTest(template = "pad", timeoutTicks = 1200)
    public static void forgesCopper(GameTestHelper helper) {
        Sea sea = new Sea(helper, 64);
        sea.yard(20, 5, 0, 2, 2);
        fill(sea, molten("copper"));
        InvarTests.forge(helper, sea, Content.flicker(Metal.COPPER));
    }

    /** With Soul Fire'd the blue fire of a bone blaze is the real one. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void soulFire(GameTestHelper helper) {
        Sea sea = new Sea(helper, 60);
        sea.yard(20, 60, 60, 0, 0);
        BoneBlaze blaze = sea.add(Content.BONE_BLAZE.get(), 6, YARD, 0);
        Husk husk = MetalTests.dummy(sea, -4, 0, 200);
        sea.run(380, tick -> {
            blaze.setTarget(husk);
            if (!husk.isOnFire()) return false;
            DevTest.LOG.info("burns with {}", ((FireTyped) husk).getFireType());
            helper.assertTrue(((FireTyped) husk).getFireType().equals(FireManager.SOUL_FIRE_TYPE), "burns with " + ((FireTyped) husk).getFireType());
            return true;
        });
    }

    /** And so is that of a soul sparkling, also where no soul fire could stay. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void soulSparklings(GameTestHelper helper) {
        Sea sea = new Sea(helper, 75);
        sea.yard(20, 60, 60, 0, 0);
        var player = sea.player(7.5, YARD, 0.5);
        // Too hungry to heal.
        player.getFoodData().setFoodLevel(10);
        var sparkling = sea.add(Content.SOUL_SPARKLING.get(), 0, YARD, 0);
        float[] health = {0};
        int[] lit = {0};
        sea.run(380, tick -> {
            if (sparkling.isAlive()) return false;
            if (lit[0] == 0) {
                lit[0] = tick;
                health[0] = player.getHealth();
                helper.assertTrue(player.isOnFire() && ((FireTyped) player).getFireType().equals(FireManager.SOUL_FIRE_TYPE), "burns with " + ((FireTyped) player).getFireType());
            }
            if (tick < lit[0] + 70) return false;
            DevTest.LOG.info("SOUL SPARKLING: {} health lost in 70 ticks", health[0] - player.getHealth());
            helper.assertTrue(health[0] - player.getHealth() >= 4, "hurts no more than ordinary fire: " + (health[0] - player.getHealth()));
            return true;
        });
    }

    /** The stream burns like the molten metal in it, which is up to Embers. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void moltenStream(GameTestHelper helper) {
        Sea sea = new Sea(helper, 52);
        sea.yard(26, 60, 60, 0, 0);
        var fluid = molten("tin").getFluidState().getType();
        CopperBlaze blaze = CopperTests.fill(MetalTests.blaze(sea, Metal.COPPER, 0, 0), fluid, 2);
        Husk husk = MetalTests.dummy(sea, 9, 0, 200);
        husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        Set<String> sources = new TreeSet<>();
        java.util.function.Consumer<LivingDamageEvent.Post> record = event -> {
            if (event.getEntity() == husk) sources.add(event.getSource().getMsgId() + " " + event.getNewDamage());
        };
        NeoForge.EVENT_BUS.addListener(record);
        boolean[] sprayed = {false};
        sea.run(380, tick -> {
            husk.moveTo(sea.origin.add(9, YARD, 0));
            if (tick == 5) blaze.hurt(sea.level.damageSources().mobAttack(husk), 1);
            sprayed[0] |= blaze.moves().is(Move.JET);
            helper.assertTrue(tick < 60 || sprayed[0], "no stream");
            if (!sprayed[0] || blaze.moves().is(Move.JET)) return false;
            DevTest.LOG.info("EMBERS: the stream of {} did {}", fluid, sources);
            helper.assertTrue(husk.isOnFire() && sources.stream().anyMatch(source -> source.startsWith("lava")), "did " + sources);
            NeoForge.EVENT_BUS.unregister(record);
            return true;
        });
    }

    /** One that is out can be lit with its own metal or with lava, and stays what it is. Only the metal of another one makes it one of those. */
    @GameTest(template = "pad", timeoutTicks = 200)
    public static void copperRelights(GameTestHelper helper) {
        Sea sea = new Sea(helper, 53);
        sea.yard(20, 60, 60, 0, 0);
        ServerPlayer player = sea.player(0, YARD, 0);
        MetalFlicker flicker = MetalTests.flicker(sea, Metal.COPPER, 2, 0);
        flicker.setDoused(true);
        MetalTests.use(player, flicker, bucket("copper"));
        helper.assertTrue(flicker.isAlive() && !flicker.isDoused() && Bond.owner(flicker) == player && Bond.of(flicker).lava() == 1, "not lit: " + Bond.of(flicker));
        flicker.setDoused(true);
        MetalTests.use(player, flicker, Items.LAVA_BUCKET);
        List<Flicker> all = sea.level.getEntitiesOfClass(Flicker.class, MetalTests.around(sea));
        helper.assertTrue(all.size() == 1 && all.get(0) == flicker && !flicker.isDoused(), "lava made " + all);
        // While it burns, that only does it good.
        flicker.setHealth(3);
        MetalTests.use(player, flicker, bucket("copper"));
        helper.assertTrue(flicker.getHealth() == flicker.getMaxHealth(), "copper healed it to " + flicker.getHealth());
        flicker.setDoused(true);
        MetalTests.use(player, flicker, bucket("tin"));
        all = sea.level.getEntitiesOfClass(Flicker.class, MetalTests.around(sea));
        helper.assertTrue(all.size() == 1 && all.get(0).metal() == Metal.TIN && !all.get(0).isDoused() && Bond.owner(all.get(0)) == player, "tin made " + all);
        sea.run(5, tick -> true);
    }

    /** A creative blaze cake from Create wins over anybody at once, but only in creative mode, and nobody who already belongs to somebody. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void cakeTames(GameTestHelper helper) {
        Sea sea = new Sea(helper, 65);
        sea.yard(20, 60, 60, 0, 0);
        ServerPlayer player = sea.player(0, YARD, 0), other = sea.player(0, YARD, 1);
        Item cake = item("create:creative_blaze_cake");
        helper.assertTrue(cake != Items.AIR, "no cake");
        List<EntityType<? extends Mob>> types = new ArrayList<>(List.of(Content.FLICKER.get(), EntityType.BLAZE, Content.BONE_BLAZE.get()));
        for (Metal metal : Metal.values()) types.addAll(List.of(Content.flicker(metal), Content.blaze(metal)));
        for (EntityType<? extends Mob> type : types) {
            Mob mob = sea.add(type, 2, YARD, 0);
            if (mob instanceof Flicker flicker) flicker.setDoused(true);
            else mob.setTarget(player);
            player.setGameMode(GameType.SURVIVAL);
            MetalTests.use(player, mob, cake);
            helper.assertTrue(Bond.of(mob) == null, "tamed " + type + " in survival");
            player.setGameMode(GameType.CREATIVE);
            helper.assertTrue(MetalTests.use(player, mob, cake).is(cake), "ate the whole cake");
            helper.assertTrue(mob.isAlive() && Bond.owner(mob) == player && Bond.of(mob).order() == Bond.Order.FOLLOW && mob.getTarget() == null, type + ": " + Bond.of(mob));
            helper.assertTrue(!(mob instanceof Flicker flicker) || !flicker.isDoused(), type + " is still out");
            player.setGameMode(GameType.SURVIVAL);
            mob.setTarget(player);
            helper.assertTrue(mob.getTarget() == null, type + " still attacks its owner");
            other.setGameMode(GameType.CREATIVE);
            MetalTests.use(other, mob, cake);
            helper.assertTrue(Bond.owner(mob) == player, type + " changed sides");
            mob.discard();
        }
        // A kindle is neither of the two.
        Mob kindle = sea.add(Content.KINDLE.get(), 2, YARD, 0);
        MetalTests.use(other, kindle, cake);
        helper.assertTrue(Bond.of(kindle) == null, "tamed a kindle");
        sea.run(5, tick -> true);
    }

    /** Takes on the metal it bathes in, keeps its owner and its name, and takes no harm. */
    private static void bathe(GameTestHelper helper, int place, Metal metal) {
        Sea sea = new Sea(helper, place);
        sea.yard(20, 0, 0, 2, 2);
        fill(sea, molten(metal.getSerializedName()));
        ServerPlayer player = sea.player(8, YARD, 0);
        Flicker flicker = sea.add(Content.FLICKER.get(), 0, YARD - 1.5, 0);
        MetalTests.use(player, flicker, Items.WATER_BUCKET);
        MetalTests.use(player, flicker, Items.LAVA_BUCKET);
        helper.assertTrue(Bond.of(flicker) != null, "not tamed");
        flicker.setCustomName(net.minecraft.network.chat.Component.literal("Wick"));
        int[] turned = {0};
        sea.run(450, tick -> {
            List<MetalFlicker> all = sea.level.getEntitiesOfClass(MetalFlicker.class, MetalTests.around(sea));
            if (all.isEmpty()) return false;
            if (turned[0] == 0) {
                turned[0] = tick;
                DevTest.LOG.info("{} Flicker after {} ticks", metal, tick);
            }
            MetalFlicker now = all.get(0);
            helper.assertTrue(now.metal() == metal && flicker.isRemoved(), "became " + now);
            helper.assertTrue(Bond.of(now) != null && Bond.owner(now) == player, "forgot its owner");
            helper.assertTrue(now.hasCustomName() && now.getCustomName().getString().equals("Wick"), "forgot its name");
            helper.assertTrue(now.getHealth() == now.getMaxHealth() || tick < turned[0] + 5, "health " + now.getHealth() + " of " + now.getMaxHealth());
            return tick > turned[0] + 60;
        });
    }

    /** Oil is no home for anybody, and lava changes nothing. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void otherBaths(GameTestHelper helper) {
        Sea sea = new Sea(helper, 46);
        sea.yard(20, 0, 0, 2, 2);
        Flicker flicker = sea.add(Content.FLICKER.get(), 0, YARD - 1.5, 0);
        sea.run(300, tick -> {
            helper.assertTrue(flicker.isAlive() && sea.level.getEntitiesOfClass(MetalFlicker.class, MetalTests.around(sea)).isEmpty(), "it changed");
            if (tick == 120) fill(sea, BuiltInRegistries.BLOCK.get(ResourceLocation.parse("embers:dwarven_oil_block")).defaultBlockState());
            return tick > 280;
        });
    }

    /** Ten buckets of the same metal make a blaze of it. Another one starts the count anew. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void tenBuckets(GameTestHelper helper) {
        Sea sea = new Sea(helper, 47);
        sea.yard(20, 60, 60, 0, 0);
        ServerPlayer player = sea.player(0, YARD, 0);
        for (Metal metal : Metal.values()) {
            for (boolean own : new boolean[]{false, true}) {
                Flicker flicker = own ? sea.add(Content.flicker(metal), 2, YARD, 0) : sea.add(Content.FLICKER.get(), 2, YARD, 0);
                MetalTests.use(player, flicker, Items.WATER_BUCKET);
                // Lava would make an ordinary one of copper.
                MetalTests.use(player, flicker, own && metal == Metal.COPPER ? bucket("copper") : Items.LAVA_BUCKET);
                Item bucket = bucket(metal.getSerializedName()), other = bucket(metal == Metal.LEAD ? "iron" : "lead");
                for (int i = 0; i < 3; i++) MetalTests.use(player, flicker, other);
                for (int i = 0; i < 9; i++) helper.assertTrue(MetalTests.use(player, flicker, bucket).is(Items.BUCKET), "did not drink molten " + metal);
                helper.assertTrue(flicker.isAlive() && Bond.of(flicker).lava() == 9 && Bond.of(flicker).feed().orElseThrow() == metal, "counts " + Bond.of(flicker));
                MetalTests.use(player, flicker, bucket);
                List<Blaze> blazes = sea.level.getEntitiesOfClass(Blaze.class, MetalTests.around(sea));
                helper.assertTrue(flicker.isRemoved() && blazes.size() == 1 && blazes.get(0) instanceof MetalBlaze blaze && blaze.metal() == metal, metal + ": became " + blazes);
                helper.assertTrue(Bond.owner(blazes.get(0)) == player && Bond.of(blazes.get(0)).lava() == 0, "forgot its owner");
                // And back. One of copper would drink it, unless its owner sneaks.
                player.setShiftKeyDown(true);
                MetalTests.use(player, blazes.get(0), Items.WATER_BUCKET);
                player.setShiftKeyDown(false);
                List<Flicker> small = sea.level.getEntitiesOfClass(Flicker.class, MetalTests.around(sea));
                helper.assertTrue(small.size() == 1 && small.get(0) instanceof MetalFlicker again && again.metal() == metal && Bond.owner(again) == player, metal + ": water left " + small);
                small.get(0).discard();
            }
        }
        // One that nobody has tamed is not fed but tamed, if it is wet.
        Flicker wild = sea.add(Content.FLICKER.get(), 2, YARD, 0);
        helper.assertTrue(!MetalTests.use(player, wild, bucket("lead")).is(Items.BUCKET) && Bond.of(wild) == null, "tamed a dry one");
        // Oil is nothing for them.
        MetalTests.use(player, wild, Items.WATER_BUCKET);
        MetalTests.use(player, wild, Items.LAVA_BUCKET);
        MetalTests.use(player, wild, item("embers:dwarven_oil_bucket"));
        helper.assertTrue(Bond.of(wild).lava() == 1 && Bond.of(wild).feed().isEmpty(), "counts oil");
        sea.run(5, tick -> true);
    }

    /** It shoots like an Ancient Golem, and twice as fast in its own metal. */
    @GameTest(template = "pad", timeoutTicks = 1300)
    public static void golemShots(GameTestHelper helper) {
        Sea sea = new Sea(helper, 48);
        sea.yard(26, 0, 0, 2, 2);
        fill(sea, molten("dawnstone"));
        IronGolem golem = sea.still(EntityType.IRON_GOLEM, 12, YARD, 0);
        MetalFlicker[] flicker = {MetalTests.flicker(sea, Metal.DAWNSTONE, 5, 0)};
        List<Integer> shots = new ArrayList<>(), dry = new ArrayList<>();
        Set<String> projectiles = new TreeSet<>();
        boolean[] shooting = {false};
        sea.run(1200, tick -> {
            flicker[0].setTarget(golem);
            boolean now = flicker[0].moves().is(Move.SHOOT);
            if (now && !shooting[0]) shots.add(tick);
            shooting[0] = now;
            collect(sea, projectiles);
            if (dry.isEmpty()) {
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
            DevTest.LOG.info("with Embers: every {} ticks, in molten dawnstone every {}, {}, the golem lost {}", slow, fast, projectiles, 100 - golem.getHealth());
            helper.assertTrue(Math.abs(slow - 60) <= 3 && Math.abs(fast - 30) <= 2, "shoots every " + slow + " and " + fast + " ticks");
            helper.assertTrue(golem.getHealth() < 100 && projectiles.stream().anyMatch(name -> name.startsWith("embers:")), "no shots of Embers hit: " + projectiles);
            return true;
        });
    }

    /** Blazing rays and now and then a cinder staff. */
    @GameTest(template = "pad", timeoutTicks = 1500)
    public static void raysAndComets(GameTestHelper helper) {
        Sea sea = new Sea(helper, 49);
        sea.yard(26, 60, 60, 0, 0);
        IronGolem golem = sea.still(EntityType.IRON_GOLEM, 12, YARD, 0);
        DawnstoneBlaze blaze = MetalTests.blaze(sea, Metal.DAWNSTONE, 0, 0);
        Set<String> projectiles = new TreeSet<>();
        Set<Float> rays = new TreeSet<>(), comets = new TreeSet<>();
        Move[] last = {Move.NONE};
        sea.run(1400, tick -> {
            blaze.setTarget(golem);
            if (!blaze.moves().is(Move.NONE)) last[0] = blaze.moves().current();
            float lost = golem.getMaxHealth() - golem.getHealth();
            if (lost > 0) (last[0] == Move.COMET ? comets : rays).add(lost);
            golem.setHealth(golem.getMaxHealth());
            collect(sea, projectiles);
            if (rays.isEmpty() || comets.isEmpty()) return false;
            DevTest.LOG.info("with Embers: rays for {}, comets for {}, {}", rays, comets, projectiles);
            return true;
        });
    }

    private static void collect(Sea sea, Set<String> names) {
        for (Entity entity : sea.level.getEntities((Entity) null, MetalTests.around(sea), entity -> !(entity instanceof Mob))) {
            names.add(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
        }
    }

    /** Whatever has the tag for rods of their metal: those of Create Vintage, or of Create Crafts & Additions, which Vintage builds on for iron and gold. */
    @GameTest(template = "pad", timeoutTicks = 600)
    public static void metalRods(GameTestHelper helper) {
        Sea sea = new Sea(helper, 50);
        sea.yard(20, 60, 60, 0, 0);
        ServerPlayer player = sea.player(0, YARD, 0);
        for (Metal metal : Metal.values()) {
            for (Mob mob : List.<Mob>of(MetalTests.flicker(sea, metal, 3, 0), MetalTests.blaze(sea, metal, 3, 0))) {
                Item rod = switch (metal) {
                    case LEAD -> item("vintage:lead_rod");
                    case SILVER -> item("vintage:silver_rod");
                    case IRON -> item("createaddition:iron_rod");
                    case GOLD -> item("createaddition:gold_rod");
                    case COPPER -> item("createaddition:copper_rod");
                    case ELECTRUM -> item("createaddition:electrum_rod");
                    case TIN -> item("vintage:tin_rod");
                    case ZINC -> item("vintage:zinc_rod");
                    case NICKEL -> item("vintage:nickel_rod");
                    case BRONZE -> item("vintage:bronze_rod");
                    case BRASS -> item("createaddition:brass_rod");
                    case CONSTANTAN -> item("vintage:constantan_rod");
                    case INVAR -> item("vintage:invar_rod");
                    case URANIUM -> item("vintage:uranium_rod");
                    // Vintage 1.6.5 has pictures of a platinum and an aluminum rod, but not the rods.
                    case PLATINUM, ALUMINUM, DAWNSTONE, MITHRIL -> MetalTests.strangeRod(metal, mob);
                };
                helper.assertTrue(rod != Items.AIR, "no rod of " + metal);
                Set<Item> drops = new HashSet<>(MetalTests.drops(sea, player, mob));
                helper.assertTrue(drops.equals(Set.of(rod)), mob.getType() + " dropped " + drops);
            }
        }
        sea.run(5, tick -> true);
    }

    /** With Create it is made of its brass plates, and of an anchor if Better Respawn is there. */
    @GameTest(template = "pad", timeoutTicks = 100)
    public static void pylonRecipe(GameTestHelper helper) {
        Item anchor = item("better_respawn:broken_anchor");
        DevTest.LOG.info("EMBERS the anchor is {}", anchor);
        PylonTests.crafts(helper, item("create:brass_sheet"), anchor == Items.AIR ? Items.NETHERITE_INGOT : anchor);
        helper.succeed();
    }

    /** A mechanical bearing lifts the pylon off, turns it, and puts it back. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void pylonTravels(GameTestHelper helper) {
        travel(helper, 66, false);
    }

    /** Something unbreakable is in the way when it comes back, so it has to drop, with the blaze in it. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void pylonHasNoRoom(GameTestHelper helper) {
        travel(helper, 67, true);
    }

    /** The goggles of Create go into the hat slot of Curios. */
    @GameTest(template = "pad", timeoutTicks = 100)
    public static void goggles(GameTestHelper helper) {
        Sea sea = new Sea(helper, 69);
        sea.yard(12, 20, 20, 0, 0);
        ServerPlayer player = sea.player(3, YARD, 0);
        MetalBlaze blaze = PylonTests.give(player, MetalTests.blaze(sea, Metal.BRASS, 0, 0));
        helper.assertTrue(MetalTests.use(player, blaze, item("create:goggles")).isEmpty() && blaze.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(item("create:goggles")), "does not wear the goggles");
        sea.run(5, tick -> true);
    }

    /** Sable moves it to a sub-level, whose blocks are far away from where it shows them. Only with Sable in the folder. */
    @GameTest(template = "pad", timeoutTicks = 300)
    public static void pylonOnSubLevel(GameTestHelper helper) {
        if (!net.neoforged.fml.ModList.get().isLoaded("sable")) {
            helper.succeed();
            return;
        }
        Sea sea = new Sea(helper, 68);
        sea.yard(12, 60, 60, 0, 0);
        ServerPlayer player = sea.player(4, YARD, 0);
        MetalBlaze blaze = PylonTests.give(player, MetalTests.blaze(sea, Metal.BRASS, 0, 0));
        blaze.setCustomName(net.minecraft.network.chat.Component.literal("Chime"));
        MetalTests.use(player, blaze, Items.IRON_HELMET);
        net.minecraft.world.item.ItemStack full = MetalTests.use(player, blaze, Content.BLAZE_PYLON_ITEM.get());
        Soul soul = full.get(Content.SOUL.get());
        BlockPos floor = BlockPos.containing(sea.origin.add(0, YARD, 0)), pylon = floor.above();
        sea.level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
        PylonTests.place(player, full, floor);
        helper.assertTrue(soul.equals(PylonTests.cell(sea, pylon).soul()), "not placed");
        BlockPos[] there = {null};
        sea.run(200, tick -> {
            if (tick == 5) try {
                Class<?> box = Class.forName("dev.ryanhcode.sable.companion.math.BoundingBox3i"), bounds = Class.forName("dev.ryanhcode.sable.companion.math.BoundingBox3ic");
                Object sub = Class.forName("dev.ryanhcode.sable.api.SubLevelAssemblyHelper").getMethod("assembleBlocks", net.minecraft.server.level.ServerLevel.class, BlockPos.class, Iterable.class, bounds)
                        .invoke(null, sea.level, floor, List.of(floor, pylon), box.getConstructor(BlockPos.class, BlockPos.class).newInstance(floor, pylon));
                Object plot = sub.getClass().getMethod("getPlot").invoke(sub);
                there[0] = ((BlockPos) plot.getClass().getMethod("getCenterBlock").invoke(plot)).above();
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            if (tick == 15) {
                helper.assertTrue(sea.level.getBlockState(pylon).isAir(), "it is still here");
                helper.assertTrue(soul.equals(PylonTests.cell(sea, there[0]).soul()), "lost who was in there");
                helper.assertTrue(sea.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, MetalTests.around(sea)).isEmpty(), "dropped something");
                PylonTests.letOut(player, there[0]);
            }
            if (tick < 20) return false;
            List<MetalBlaze> out = sea.level.getEntitiesOfClass(MetalBlaze.class, MetalTests.around(sea));
            DevTest.LOG.info("EMBERS on a sub-level at {}, still in there: {}, came out: {}, far away: {}", there[0], PylonTests.cell(sea, there[0]).soul() != null, out,
                    sea.level.getEntitiesOfClass(MetalBlaze.class, new net.minecraft.world.phys.AABB(there[0]).inflate(16)));
            helper.assertTrue(out.size() == 1 && out.get(0).getCustomName().getString().equals("Chime") && Bond.owner(out.get(0)) == player && out.get(0).getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(Items.IRON_HELMET), "came out as " + out);
            helper.assertTrue(out.get(0).distanceToSqr(Vec3.atCenterOf(pylon)) < 64, "came out far away, at " + out.get(0).position());
            return true;
        });
    }

    private static void travel(GameTestHelper helper, int place, boolean blocked) {
        Sea sea = new Sea(helper, place);
        sea.yard(12, 60, 60, 0, 0);
        ServerPlayer player = sea.player(5, YARD, 0);
        MetalBlaze blaze = PylonTests.give(player, MetalTests.blaze(sea, Metal.BRASS, 0, 0));
        blaze.setCustomName(net.minecraft.network.chat.Component.literal("Chime"));
        MetalTests.use(player, blaze, Items.IRON_HELMET);
        net.minecraft.world.item.ItemStack full = MetalTests.use(player, blaze, Content.BLAZE_PYLON_ITEM.get());
        Soul soul = full.get(Content.SOUL.get());
        BlockPos motor = BlockPos.containing(sea.origin.add(0, YARD, 0)), bearing = motor.above(), pylon = bearing.above();
        sea.level.setBlockAndUpdate(bearing, up("create:mechanical_bearing"));
        PylonTests.place(player, full, bearing);
        helper.assertTrue(soul.equals(PylonTests.cell(sea, pylon).soul()), "not placed");
        int[] away = {0};
        sea.run(400, tick -> {
            if (tick == 5) sea.level.setBlockAndUpdate(motor, up("create:creative_motor"));
            boolean there = sea.level.getBlockState(pylon).is(Content.BLAZE_PYLON.get());
            var items = sea.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, MetalTests.around(sea), item -> item.getItem().is(Content.BLAZE_PYLON_ITEM.get()));
            if (away[0] == 0) {
                helper.assertTrue(items.isEmpty(), "dropped as it left");
                if (there) return false;
                away[0] = tick;
            }
            if (tick == away[0] + 30) {
                helper.assertTrue(!there, "came back on its own");
                if (blocked) sea.level.setBlockAndUpdate(pylon, Blocks.BEDROCK.defaultBlockState());
                sea.level.setBlockAndUpdate(motor, Blocks.AIR.defaultBlockState());
            }
            if (tick < away[0] + 32 || (blocked ? items.isEmpty() : !there)) return false;
            DevTest.LOG.info("EMBERS the pylon left on tick {} and was back on {}, items {}", away[0], tick, items.size());
            if (blocked) helper.assertTrue(items.size() == 1 && soul.equals(items.get(0).getItem().get(Content.SOUL.get())), "dropped " + items.stream().map(net.minecraft.world.entity.item.ItemEntity::getItem).toList());
            else {
                helper.assertTrue(items.isEmpty() && soul.equals(PylonTests.cell(sea, pylon).soul()), "lost who was in there");
                PylonTests.letOut(player, pylon);
                List<MetalBlaze> out = sea.level.getEntitiesOfClass(MetalBlaze.class, MetalTests.around(sea));
                helper.assertTrue(out.size() == 1 && out.get(0).getCustomName().getString().equals("Chime") && Bond.owner(out.get(0)) == player && out.get(0).getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(Items.IRON_HELMET), "came out as " + out);
            }
            return true;
        });
    }

    private static BlockState up(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id)).defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, net.minecraft.core.Direction.UP);
    }
}
