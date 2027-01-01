package thebrinetest;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.entity.Brine;
import io.github.ashrielv.thebrine.entity.Flicker;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;

/** With -Dthe_brine.shots=shots, flickerShots, or alexscavesShots for the bubbles only: opens the sea world, sets up one scene after another, screenshots each and quits. */
@Mod(value = "the_brine_devtest", dist = Dist.CLIENT)
public final class Shots {
    private static final Minecraft MC = Minecraft.getInstance();

    /** Runs the commands and the action on the server, waits, then takes a screenshot unless the name is null. */
    private record Scene(String name, int ticks, Consumer<ServerLevel> action, String... commands) {
    }

    private final List<Scene> scenes = new ArrayList<>();
    private int next;
    private int wait = 60;
    private long drawn, shown;
    /** For {@link #time}. The server runs in a thread of its own. */
    private final java.util.Collection<Long> frames = new java.util.concurrent.ConcurrentLinkedQueue<>(), serverTicks = new java.util.concurrent.ConcurrentLinkedQueue<>();
    private volatile long frameStart, tickStart;
    private volatile int heard;
    private boolean creating;

    public Shots() {
        String plan = System.getProperty("the_brine.shots");
        if (plan == null) return;
        if (plan.equals("shots")) this.plan();
        else if (plan.equals("flickerShots")) this.planFlicker();
        else if (plan.equals("metalShots") || !System.getProperty("the_brine.scenes", "").isEmpty()) this.planMetals(List.of(System.getProperty("the_brine.scenes", "").split(",")));
        else this.planBubbles();
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> this.tick());
        if (net.neoforged.fml.ModList.get().isLoaded("create")) NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> Ponder.hurry());
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderFrameEvent.Pre event) -> this.frameStart = System.nanoTime());
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderFrameEvent.Post event) -> {
            this.drawn++;
            this.frames.add(System.nanoTime() - this.frameStart);
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.ServerTickEvent.Pre event) -> this.tickStart = System.nanoTime());
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) -> this.serverTicks.add(System.nanoTime() - this.tickStart));
        // It is muted, so this is the only way to know what would be heard, and whether the game can read it.
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.sound.PlaySoundEvent event) -> this.hear(event.getOriginalSound()));
        // A golem in flames would hide what is done to it.
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.EntityTickEvent.Pre event) -> {
            if (event.getEntity() instanceof IronGolem) event.getEntity().clearFire();
        });
    }

    private void plan() {
        String clear = "kill @e[type=!player]", turned = "{NoAI:1b,Rotation:[%sf,0f]}";
        // Everything happens on and around a stone platform at the surface, and right under water next to it.
        this.add(null, 60, "gamerule doMobSpawning false", "gamerule doDaylightCycle false", "gamerule sendCommandFeedback false", "gamerule doMobLoot false",
                "gamerule doWeatherCycle false", "time set 5000", "gamemode spectator", "tp @s 0.5 65 -20", "fill -14 62 -14 14 62 14 smooth_stone",
                "effect give @s night_vision infinite 0 true", clear);
        this.add("water_front", 40, "tp @s 0.5 50.2 -24 0 0", "summon the_brine:brine 0.5 50 -20 " + turned.formatted(180));
        this.add("water_side", 10, "tp @s 4.5 50.2 -20 90 0");
        this.series("water_cast", 5, 5, this::cast, "tp @s 0.5 50.2 -24 0 0");
        this.add(null, 25, clear);
        this.add("land_front", 40, "tp @s 0.5 63.2 -4 0 0", "summon the_brine:brine 0.5 63 0 " + turned.formatted(180));
        this.series("land_cast", 5, 5, this::cast);
        this.add(null, 30);
        this.series("land_spin", 4, 7, this::spin);
        this.add(null, 60);
        this.series("land_collapse", 8, 9, this::collapse);
        this.add(null, 30, clear);
        this.add("water_collapse_start", 30, "tp @s 0.5 50.2 -24 0 0", "summon the_brine:brine 0.5 50 -20 " + turned.formatted(180));
        this.series("water_collapse", 7, 10, this::collapse);
        this.add("heart", 12);
        this.add(null, 20, clear);
        // A real fight against a golem on land, seen from the side.
        this.add(null, 10, "tp @s 0.5 66 -13 0 14", "summon the_brine:brine -7 63 0", "summon iron_golem 7 63 0 {NoAI:1b,Health:1000f,attributes:[{id:\"minecraft:generic.max_health\",base:1000}]}");
        this.series("fight", 14, 9, level -> brine(level).setTarget(golem(level)));
        this.add(null, 20, clear);
        this.add("bubbled", 20, level -> level.getEntities(EntityType.PIG, pig -> true).forEach(this::bubble), "tp @s 0.5 64 -5 0 8", "summon pig 2 63 0 " + turned.formatted(150),
                "summon villager 0 63 0 " + turned.formatted(180), "summon husk -2.5 63 0 " + turned.formatted(200));
        this.add("bubbled_all", 10, level -> level.getAllEntities().forEach(entity -> {
            if (entity instanceof LivingEntity living) this.bubble(living);
        }), "gamemode creative");
        // For the README: ruins and their guard, a cast on land, and the end of a Brine.
        this.add(null, 20, clear, "gamemode spectator", "effect clear @s", "effect give @s night_vision infinite 0 true", "tp @s 100 40 100");
        for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) for (int y = 0; y < 2; y++) {
            this.add(null, 1, "fillbiome %d %d %d %d %d %d warm_ocean".formatted(60 + x * 32, 24 + y * 20, 60 + z * 32, 91 + x * 32, 43 + y * 20, 91 + z * 32));
        }
        this.add(null, 40, "place structure ocean_ruin_warm 100 28 100", "setblock 98 28 90 seagrass", "setblock 104 28 88 seagrass", "setblock 105 28 90 seagrass",
                "setblock 99 28 87 sea_pickle[pickles=3]", "setblock 96 28 92 seagrass", "setblock 106 28 93 seagrass", "setblock 103 28 91 seagrass", "setblock 97 28 89 seagrass");
        this.add("doc_ruins_a", 40, "tp @s 100 32 84 0 8", "summon the_brine:brine 101.5 31 88 " + turned.formatted(165));
        this.add("doc_ruins_b", 5, "tp @s 92 33 88 -60 10");
        this.series("doc_collapse", 7, 11, this::collapse, "tp @s 101.5 31.6 84.8 0 4");
        this.add(null, 40, clear, "tp @s 3.5 64.6 -4.5 40 8", "summon the_brine:brine 0.5 63.4 0 " + turned.formatted(215));
        this.series("doc_cast", 4, 5, this::cast);
        this.add("egg", 10, clear, "gamemode creative", "give @s the_brine:brine_spawn_egg", "give @s the_brine:brine_rod 2", "effect clear @s");
    }

    private void planFlicker() {
        String clear = "kill @e[type=!player]", turned = "{NoAI:1b,Rotation:[%sf,0f]}";
        this.add(null, 60, "gamerule doMobSpawning false", "gamerule doDaylightCycle false", "gamerule sendCommandFeedback false", "gamerule doMobLoot false", "gamerule doFireTick false",
                "gamerule doWeatherCycle false", "time set 5000", "gamemode spectator", "tp @s 0.5 66 -6", "fill -14 58 -14 14 62 14 smooth_stone", "fill -14 63 9 14 69 9 smooth_stone",
                "fill 5 60 -3 11 62 3 lava", clear);
        // Next to its big sibling.
        this.add("flicker_pair", 40, "tp @s 0.5 63.3 -3.2 0 5", "summon the_brine:flicker -0.7 63 0 " + turned.formatted(180), "summon blaze 1.7 63 0 " + turned.formatted(180));
        this.add("flicker_side", 15, "tp @s -3.6 63.1 0 -90 5", "kill @e[type=blaze]");
        this.series("flicker_front", 3, 9, level -> {
        }, "tp @s -0.7 62.9 -2.3 0 3");
        this.series("flicker_wave_front", 9, 6, level -> flicker(level).startAttack(Flicker.Attack.WAVE), "tp @s -0.7 63.4 -4.6 0 8");
        this.add(null, 80);
        this.series("flicker_wave_side", 6, 4, level -> {
        }, "tp @s 5 66 -5 52 22");
        this.add(null, 10);
        this.add(null, 29, level -> flicker(level).startAttack(Flicker.Attack.WAVE));
        this.series("flicker_wave", 6, 3, level -> {
        });
        this.add(null, 80);
        this.add(null, 27, level -> flicker(level).startAttack(Flicker.Attack.FOUNTAIN), "tp @s -0.7 64 -5.5 0 5");
        this.series("flicker_fountain", 8, 4, level -> {
        });
        this.add("flicker_doused", 30, level -> flicker(level).setDoused(true), "tp @s -0.7 62.9 -2.3 0 3");
        this.add("flicker_doused_side", 10, "tp @s -2.6 63.6 -2 -45 15");
        this.add(null, 5, clear, "fill -14 63 -8 14 64 8 air replace fire", "tp @s 8 62.9 -4.5 0 8");
        this.add("flicker_lava", 80, "summon the_brine:flicker 8.5 62 0 {Rotation:[180f,0f]}");
        this.add("flicker_night", 30, "time set 18000", "tp @s 8 64.2 -5 0 18");
        this.add("flicker_egg", 15, clear, "time set 5000", "gamemode creative", "give @s the_brine:flicker_spawn_egg", "give @s the_brine:flickering_rod", "give @s blaze_rod", "give @s the_brine:brine_rod", "give @s charcoal", "item replace entity @s weapon.offhand with the_brine:flickering_rod");
    }

    /** Every attack of every metal, from the side, against a target that does not move. */
    private void planMetals(List<String> wanted) {
        String clear = "kill @e[type=!player]", turned = "{NoAI:1b,Rotation:[%sf,0f]}", foe = "{NoAI:1b,Silent:1b,Rotation:[90f,0f],Health:900f,attributes:[{id:\"minecraft:generic.max_health\",base:900}]}";
        this.add(null, 60, "gamerule doMobSpawning false", "gamerule doDaylightCycle false", "gamerule sendCommandFeedback false", "gamerule doMobLoot false", "gamerule doFireTick false",
                "gamerule doWeatherCycle false", "time set 5000", "gamemode spectator", "tp @s 0.5 66 -6", "fill -16 58 -16 16 62 16 smooth_stone", "fill -16 63 9 16 72 9 gray_concrete",
                "effect give @s night_vision infinite 0 true", clear);
        java.util.function.Predicate<String> has = name -> wanted.contains("") || wanted.contains(name);
        if (has.test("lineup")) {
            int count = io.github.ashrielv.thebrine.metal.Metal.values().length;
            List<String> summons = new ArrayList<>(List.of("tp @s 0.5 63 %s 0 4".formatted(-0.56 * (count + 1.2))));
            for (var metal : io.github.ashrielv.thebrine.metal.Metal.values()) {
                double x = 0.5 + (count - 1) * 0.7 - metal.ordinal() * 1.4 - (metal.compareTo(io.github.ashrielv.thebrine.metal.Metal.CONSTANTAN) > 0 ? 0.8 : -0.8);
                // That one needs its mind for its shield, and some room.
                if (metal == io.github.ashrielv.thebrine.metal.Metal.CONSTANTAN) {
                    summons.add("summon the_brine:constantan_blaze %s 64.3 3 ".formatted(x) + turned.formatted(180));
                    summons.add("summon the_brine:constantan_flicker %s 63 0 {Rotation:[180f,0f],attributes:[{id:\"minecraft:generic.movement_speed\",base:0}]}".formatted(x - 0.45));
                    continue;
                }
                summons.add("summon the_brine:%s_blaze %s 64.3 3 ".formatted(metal.getSerializedName(), x) + turned.formatted(180));
                summons.add("summon the_brine:%s_flicker %s 63 0 ".formatted(metal.getSerializedName(), x) + turned.formatted(180));
            }
            this.add(null, 2, "fill -30 63 9 30 72 9 gray_concrete");
            this.add(null, 45, summons.toArray(String[]::new));
            // Nobody would see that one otherwise.
            this.add("lineup", 19, level -> force((io.github.ashrielv.thebrine.metal.MetalMob) level.getEntities(Content.blaze(io.github.ashrielv.thebrine.metal.Metal.SILVER), mob -> true).get(0), io.github.ashrielv.thebrine.metal.Move.HALO));
            this.add(null, 2, "fill 17 63 9 30 72 9 air", "fill -30 63 9 -17 72 9 air");
            this.wipe();
        }
        if (has.test("eggs")) {
            for (String kind : List.of("flicker", "blaze")) {
                List<String> items = new ArrayList<>(List.of("gamemode creative", "clear @s"));
                // There are only nine slots, so the newest ones win.
                for (var metal : io.github.ashrielv.thebrine.metal.Metal.values())
                    items.add("item replace entity @s hotbar.%d with the_brine:%s_%s_spawn_egg".formatted(Math.floorMod(metal.ordinal() - 6, 9), metal.getSerializedName(), kind));
                this.add("eggs_" + kind, 30, items.toArray(String[]::new));
            }
            this.add(null, 5, "clear @s", "gamemode spectator");
        }
        // Distance of the camera, name, distance to the target, ticks until the first picture, pictures, and ticks between them.
        this.fight(has, "lead_flicker", 3, "whirl", 2, 30, 14, 6);
        this.fight(has, "lead_flicker", 3.2, "lob", 13, 60, 25, 2);
        this.fight(has, "lead_blaze", 3.4, "whirl", 2.5, 30, 14, 6);
        this.fight(has, "lead_blaze", 4, "hurl", 11, 40, 30, 2);
        this.fight(has, "platinum_flicker", 3.2, "beam", 9, 1, 24, 2);
        this.fight(has, "platinum_blaze", 4.5, "beam", 9, 1, 34, 3);
        this.fight(has, "gold_blaze", "2 64.2 -5.5 0 0", "lash", 5, 60, 20, 3);
        this.fight(has, "platinum_blaze", "-1 63.3 -0.6 90 2", "front", 9, 1, 24, 4);
        this.fight(has, "iron_blaze", "1.4 62.8 -0.4 84 3", "front", 6, 10, 9, 4);
        this.fight(has, "silver_blaze", "0.2 63.8 -0.6 85 0", "front", 9, 2, 25, 3);
        this.fight(has, "iron_flicker", 3.4, "breath", 5, 10, 24, 5);
        this.fight(has, "iron_blaze", 3.4, "breath", 3, 1, 16, 3);
        this.fight(has, "dawnstone_flicker", 3, "shoot", 8, 1, 14, 2);
        this.fight(has, "dawnstone_blaze", 3.4, "ray", 9, 1, 24, 2);
        this.fight(has, "silver_flicker", 3, "spike", 9, 1, 18, 2);
        this.fight(has, "silver_blaze", 3.8, "halo", 9, 2, 30, 3);
        if (has.test("gold_flicker")) {
            this.wipe();
            this.add(null, 5, "tp @s 0.5 62.8 -5.5 0 3");
            this.add(null, 5, "summon the_brine:gold_flicker -2.5 63 0 {Rotation:[-90f,0f]}", "summon pillager 3 63 0 " + turned.formatted(90), "summon iron_golem -9 63 4 " + foe);
            this.series("gold_flicker_bless", 26, 2, level -> {
                var gold = (net.minecraft.world.entity.Mob) level.getEntities(Content.flicker(io.github.ashrielv.thebrine.metal.Metal.GOLD), mob -> true).get(0);
                level.getEntities(EntityType.PILLAGER, mob -> true).get(0).setTarget(golem(level));
                gold.setTarget(golem(level));
            });
        }
        if (has.test("gold_tether")) {
            this.wipe();
            this.add(null, 5, "tp @s 0.5 63.2 -6 0 3");
            this.add(null, 40, "summon the_brine:gold_blaze -3 65 0", "summon pillager 2 63 0 " + turned.formatted(90), "summon iron_golem 9 63 6 " + foe);
            this.series("gold_tether", 14, 4, level -> level.getEntities(EntityType.PILLAGER, mob -> true).get(0).setTarget(golem(level)));
        }
        if (has.test("iron_shields")) {
            this.fight(name -> true, "iron_blaze", 4.5, "guard", 6, 1, 10, 3);
            this.series("iron_blaze_blocked", 12, 2, level -> blockOne(level));
            for (int blow = 0; blow < 3; blow++) {
                this.add(null, 14, Shots::blockOne);
                this.add("iron_blaze_left_%d".formatted(3 - blow), 1);
            }
        }
        if (has.test("lead_fall")) {
            // How long a frame and a tick take while hundreds of small rods come loose at once.
            this.wipe();
            this.add(null, 40, "gamemode spectator", "setblock 3 65 0 stone", "tp @s 0.5 65 -5 -25 5");
            for (int i = 0; i < 40; i++) this.add(null, 1, level -> {
                for (int j = 0; j < 10; j++) {
                    var pin = Content.LEAD_PIN.get().create(level);
                    pin.setPos(1.5, 65.1 + level.random.nextDouble() * 0.8, 0.1 + level.random.nextDouble() * 0.8);
                    pin.shoot(1, 0, 0, 2.2F, 0);
                    level.addFreshEntity(pin);
                }
            });
            this.add(null, 70);
            this.add("lead_fall_stuck", 1, level -> this.time(null));
            this.add(null, 30);
            this.add(null, 1, level -> this.time("stuck"), "setblock 3 65 0 air");
            this.series("lead_fall", 4, 3, level -> {
            });
            this.add(null, 1, level -> this.time("falling"));
            this.add(null, 30);
            this.add(null, 1, level -> this.time("landed"));
            this.add("lead_fall_lying", 30);
            this.add(null, 1, level -> this.time("lying"));
        }
        if (has.test("lead_pin")) {
            this.wipe();
            this.add(null, 4, "fill 9 63 -5 9 69 6 stone_bricks", "tp @s 5.5 62.8 -4 0 3");
            this.add(null, 4, "summon the_brine:lead_blaze -4 63.1 0.5 {Rotation:[-90f,0f]}", "summon villager 6.5 63 0.5 {Silent:1b,Rotation:[90f,0f],Health:900f,attributes:[{id:\"minecraft:generic.max_health\",base:900},{id:\"minecraft:generic.movement_speed\",base:0}]}");
            this.add(null, 74, level -> level.getEntities(Content.blaze(io.github.ashrielv.thebrine.metal.Metal.LEAD), mob -> true).get(0).setTarget(level.getEntities(EntityType.VILLAGER, mob -> true).get(0)));
            this.series("lead_blaze_pin", 24, 2, level -> {
            });
            this.add(null, 2, "fill 9 63 -5 9 69 6 air");
        }
        if (has.test("silver_ghost")) {
            this.wipe();
            this.add(null, 5, "gamemode creative", "tp @s 0.5 63 -3 0 3", "summon the_brine:silver_blaze -0.6 63.4 0 " + turned.formatted(200), "summon the_brine:silver_blaze 1.6 63.4 0 " + turned.formatted(160));
            this.add("silver_ghost", 60, level -> {
                var pet = level.getEntities(Content.blaze(io.github.ashrielv.thebrine.metal.Metal.SILVER), mob -> mob.getX() < 0).get(0);
                pet.setData(Content.BOND, new io.github.ashrielv.thebrine.pet.Bond(level.players().get(0).getUUID(), io.github.ashrielv.thebrine.pet.Bond.Order.FOLLOW, pet.blockPosition(), 0, java.util.Optional.empty()));
            });
            this.add(null, 2, "gamemode spectator");
        }
        this.fight(has, "copper_flicker", 3, "kick", 4.5, 1, 20, 2);
        this.fight(has, "copper_blaze", 3.4, "kick", 5.5, 1, 26, 1);
        this.planCopper(has);
        this.planTin(has);
        this.planZinc(has);
        this.planAluminum(has);
        this.planElectrum(has);
        this.planNickel(has);
        this.planBronze(has);
        this.planBrass(has);
        this.planConstantan(has);
        this.planInvar(has);
        this.planSigns(has);
        this.planAlloys(has);
        this.planMithril(has);
        this.planUranium(has);
        this.planKindles(has);
        this.planPets(has);
        this.planWork(has);
        this.planTethers(has);
        this.planBlood(has);
        if (has.test("dawnstone_comet")) {
            this.wipe();
            this.add(null, 5, "tp @s -2.4 63.8 -5 0 -4");
            this.add(null, 5, "summon the_brine:dawnstone_blaze -3 63.5 0 {Rotation:[-90f,0f]}", "summon iron_golem 7 63 0 " + foe);
            this.series("dawnstone_blaze_comet", 36, 4, level -> {
                var blaze = (io.github.ashrielv.thebrine.metal.DawnstoneBlaze) level.getEntities(Content.blaze(io.github.ashrielv.thebrine.metal.Metal.DAWNSTONE), mob -> true).get(0);
                try {
                    var rest = blaze.getClass().getDeclaredField("cometRest");
                    rest.setAccessible(true);
                    rest.setInt(blaze, 0);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
                blaze.setTarget(golem(level));
            });
        }
    }

    /** Blazes in pylons, with things on their heads, and what is left of those with a totem. */
    private void planPets(java.util.function.Predicate<String> has) {
        Runnable clean = () -> {
            this.wipe();
            this.add(null, 4, "fill -16 63 -16 16 70 16 air", "fill -16 62 -16 16 62 16 smooth_stone", "effect clear @s", "time set 5000", "gamemode spectator");
        };
        String still = "{NoAI:1b,Silent:1b,Rotation:[%sf,0f]%s}", hat = ",ArmorItems:[{},{},{},{id:\"%s\",count:1}]";
        java.util.function.BiFunction<String, String, String> soul = (id, more) -> "Soul:{id:\"%s\"%s}".formatted(id, more);
        List<String> all = new ArrayList<>(List.of("minecraft:blaze"));
        for (var metal : io.github.ashrielv.thebrine.metal.Metal.values()) all.add("the_brine:" + metal.getSerializedName() + "_blaze");
        if (has.test("pylon_row")) {
            clean.run();
            List<String> blocks = new ArrayList<>(List.of("tp @s 0.5 65.2 -5.4 0 24"));
            for (int i = 0; i < all.size(); i++) blocks.add("setblock %d %d %d the_brine:blaze_pylon[occupied=true]{%s}".formatted(6 - i % 7 * 2, 63 + i / 7, i / 7 * 3, soul.apply(all.get(i), "")));
            for (int row = 1; row < 3; row++) blocks.add(1, "fill -8 63 %d 8 %d %d smooth_stone".formatted(row * 3 - 1, 62 + row, row * 3 + 1));
            this.add("pylon_row", 40, blocks.toArray(String[]::new));
        }
        if (has.test("pylon_close")) {
            clean.run();
            this.add("pylon_close_front", 40, "setblock 0 63 0 the_brine:blaze_pylon[occupied=true]{%s}".formatted(soul.apply("the_brine:platinum_blaze", "")), "tp @s 0.5 62.9 -1.6 0 14");
            this.add("pylon_close_side", 15, "tp @s -1.6 63.6 -1.3 -48 25");
            this.add("pylon_close_back", 15, "tp @s 1.8 63.9 2.2 142 30");
            this.add("pylon_close_top", 15, "tp @s 0.5 64.6 -1.2 0 55");
            this.add("pylon_empty_front", 15, "setblock 0 63 0 air", "setblock 0 63 0 the_brine:blaze_pylon", "tp @s 0.5 62.9 -1.6 0 14");
            this.add("pylon_empty_side", 15, "tp @s -1.6 63.6 -1.3 -48 25");
            this.add("pylon_night", 40, "time set 18000", "setblock 0 63 0 the_brine:blaze_pylon[occupied=true]{%s}".formatted(soul.apply("the_brine:uranium_blaze", "")), "tp @s -1.6 63.6 -1.3 -48 25");
        }
        if (has.test("pylon_open")) {
            clean.run();
            this.add(null, 40, "setblock 0 63 0 the_brine:blaze_pylon[occupied=true]{%s}".formatted(soul.apply("the_brine:copper_blaze", "")), "tp @s 0.2 63.1 -1.9 -4 14");
            // Somebody pushes past the cage, which is how they leave.
            this.series("pylon_open", 16, 1, level -> level.blockEvent(new net.minecraft.core.BlockPos(0, 63, 0), Content.BLAZE_PYLON.get(), 0, 0));
        }
        if (has.test("pylon_hats")) {
            clean.run();
            List<String> hats = List.of("diamond_helmet", "leather_helmet", "carved_pumpkin", "turtle_helmet", "golden_helmet", "dragon_head", "iron_helmet"), who = List.of("the_brine:platinum_blaze", "the_brine:iron_blaze", "minecraft:blaze", "the_brine:zinc_blaze", "the_brine:lead_blaze", "the_brine:mithril_blaze", "the_brine:copper_blaze");
            List<String> blocks = new ArrayList<>(List.of("tp @s 0.5 64.3 -4.4 0 17"));
            for (int i = 0; i < 7; i++) blocks.add("setblock %d 63 0 the_brine:blaze_pylon[occupied=true]{%s}".formatted(6 - i * 2, soul.apply(who.get(i), hat.formatted(hats.get(i)))));
            this.add("pylon_hats", 40, blocks.toArray(String[]::new));
        }
        // Needs Create, and Curios for the way it draws them.
        if (has.test("curio_hats")) {
            clean.run();
            List<String> who = List.of("the_brine:brass_blaze", "minecraft:blaze", "the_brine:lead_blaze", "the_brine:tin_blaze");
            List<String> summons = new ArrayList<>(List.of("tp @s 0.5 64.0 -4.2 0 8"));
            for (int i = 0; i < 4; i++) summons.add("summon %s %s 63 0.5 %s".formatted(who.get(i), 3.5 - i * 2, still.formatted(180, hat.replace("minecraft:", "").formatted("create:goggles"))));
            this.add("curio_hats", 40, summons.toArray(String[]::new));
            this.add("curio_hats_near", 10, "tp @s 2.5 64.3 -2.0 0 5");
        }
        if (has.test("blaze_hats")) {
            clean.run();
            List<String> hats = List.of("diamond_helmet", "leather_helmet", "carved_pumpkin", "turtle_helmet", "golden_helmet", "skeleton_skull", "netherite_helmet"), who = List.of("the_brine:platinum_blaze", "the_brine:iron_blaze", "minecraft:blaze", "the_brine:zinc_blaze", "the_brine:lead_blaze", "the_brine:silver_blaze", "the_brine:copper_blaze");
            List<String> summons = new ArrayList<>(List.of("tp @s 0.5 64.4 -5.5 0 10"));
            for (int i = 0; i < 7; i++) summons.add("summon %s %s 63 0.5 %s".formatted(who.get(i), 6.5 - i * 2, still.formatted(180, hat.formatted(hats.get(i)))));
            this.add("blaze_hats", 40, summons.toArray(String[]::new));
            this.add("blaze_hats_near", 10, "tp @s 4.5 64.4 -2.6 0 5");
            this.add("blaze_hats_moving", 60, level -> level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(-16, 58, -16, 16, 70, 16)).forEach(mob -> mob.setNoAi(false)), "tp @s 0.5 65.4 -7.5 0 10");
        }
        if (has.test("pylon_hand")) {
            clean.run();
            this.add("pylon_hand_empty", 40, "gamemode survival", "clear @s", "tp @s 0.5 63 -2.2 0 0", "item replace entity @s weapon.mainhand with the_brine:blaze_pylon", "summon the_brine:gold_blaze 0.5 63 0.5 " + still.formatted(180, hat.formatted("iron_helmet")));
            this.series("pylon_hand_catch", 14, 1, level -> level.players().get(0).interactOn(level.getEntities(Content.blaze(io.github.ashrielv.thebrine.metal.Metal.GOLD), mob -> true).get(0), net.minecraft.world.InteractionHand.MAIN_HAND));
            this.add("pylon_hand_full", 20);
            this.add("third_person_pylon", 20);
            this.add(null, 5, "clear @s", "gamemode spectator");
        }
        if (has.test("pet_items")) {
            clean.run();
            List<String> gives = new ArrayList<>(List.of("gamemode creative", "clear @s", "tp @s 0.5 63 -3 0 10", "item replace entity @s hotbar.0 with the_brine:blaze_pylon"));
            for (int i = 0; i < 4; i++) gives.add("item replace entity @s hotbar.%d with the_brine:blaze_pylon[the_brine:soul={id:\"%s\"}]".formatted(i + 1, all.get(i * 5)));
            for (int i = 0; i < 4; i++) gives.add("item replace entity @s hotbar.%d with the_brine:brisingr_heart[the_brine:soul={id:\"%s\"}]".formatted(i + 5, all.get(i * 5)));
            for (int i = 0; i < 19; i++) gives.add("item replace entity @s inventory.%d with the_brine:brisingr_heart[the_brine:soul={id:\"%s\"}]".formatted(i, all.get(i)));
            this.add(null, 60, gives.toArray(String[]::new));
            this.series("pet_items_bar", 32, 1, level -> {
            }, "summon item 1.5 63 -0.5 {Age:-32768,PickupDelay:32767,Item:{id:\"the_brine:blaze_pylon\",count:1,components:{\"the_brine:soul\":{id:\"the_brine:gold_blaze\"}}}}", "summon item -0.5 63 -0.5 {Age:-32768,PickupDelay:32767,Item:{id:\"the_brine:brisingr_heart\",count:1,components:{\"the_brine:soul\":{id:\"the_brine:uranium_blaze\"}}}}");
            this.add("pet_items_heart", 10, level -> net.minecraft.client.Minecraft.getInstance().execute(() -> net.minecraft.client.Minecraft.getInstance().player.getInventory().selected = 6));
            this.add("pet_items_open", 15, level -> net.minecraft.client.Minecraft.getInstance().execute(() -> net.minecraft.client.Minecraft.getInstance().setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(net.minecraft.client.Minecraft.getInstance().player))), "gamemode survival");
            this.add(null, 5, level -> net.minecraft.client.Minecraft.getInstance().execute(() -> net.minecraft.client.Minecraft.getInstance().setScreen(null)), "clear @s", "gamemode spectator");
        }
    }

    /** The same with Sable: tethers, their links, and turrets on top of them. */
    private void planTethers(java.util.function.Predicate<String> has) {
        Runnable clean = () -> {
            this.wipe();
            this.add(null, 4, "fill -20 63 -16 16 70 16 air", "fill -20 71 -16 16 95 16 air", "fill -16 62 -16 16 62 16 smooth_stone", "effect clear @s", "clear @s", "time set 5000", "gamemode spectator");
            // A turret without its tether is a ship like any other.
            if (net.neoforged.fml.ModList.get().isLoaded("sable")) this.add(null, 2, level -> Glue.clear(level), "kill @e[type=item]");
        };
        String full = "the_brine:blaze_tether[occupied=true,axis=%s]{Soul:{id:\"the_brine:flicker\"},Id:[I;1,2,3,%d]}", link = "the_brine:tether_link[facing=%s]{Tether:[I;1,2,3,%d]}";
        java.util.function.Consumer<ServerLevel> nothing = level -> {
        };
        if (has.test("hood_looks")) {
            clean.run();
            String stand = "the_brine:blaze_pylon[face=floor,facing=north,occupied=true]{Soul:{id:\"the_brine:%s_blaze\"}}", prism = "the_brine:blaze_prism[facing=%s,part=%s,axis=x]", pipe = "the_brine:caged_network_pipe";
            // A pylon with a hood at rest, one that works, and a prism that the pipe leads to. Next to that, some casings.
            this.add(null, 30, "tp @s 1.5 65.8 -4.2 0 18", "setblock -2 63 0 " + stand.formatted("iron"), "setblock -2 64 0 the_brine:blaze_hood[face=floor,facing=north]", "setblock 0 62 0 redstone_block", "setblock 0 63 0 " + stand.formatted("silver"), "setblock 0 64 0 the_brine:blaze_hood[face=floor,facing=north]",
                    "setblock 0 65 0 " + pipe, "setblock 1 65 0 " + pipe, "setblock 2 65 0 " + pipe, "setblock 2 66 0 " + pipe, "setblock 1 65 1 " + pipe, "setblock 1 64 1 " + pipe, "setblock 1 63 1 " + pipe,
                    "setblock 3 65 0 " + prism.formatted("east", "chamber"), "setblock 4 65 0 " + prism.formatted("east", "burner"));
            this.add(null, 5, level -> Decks.join(level, new net.minecraft.core.BlockPos(0, 64, 0), new net.minecraft.core.BlockPos(3, 65, 0)));
            this.series("hood_looks", 14, 6, nothing);
            this.add("hood_near", 4, "tp @s -1.2 63.6 -2.0 -32 10");
            this.add("hood_night", 20, "time set 18000");
            this.add("hood_back", 20, "time set 5000", "tp @s 1.9 65.2 2.4 150 32");
            this.add("hood_rest", 4, "time set 5000", "tp @s -2.4 65.3 -1.9 12 35");
            this.add("hood_side", 4, "tp @s 0.5 62.9 -2.2 0 0");
            this.add("hood_pipe", 4, "tp @s 1.2 66.5 -2.2 -10 28");
            this.add("hood_end", 4, "tp @s 0.9 65.3 -4.6 0 14");
            for (String one : new String[]{"andesite", "brass", "copper", "railway"}) {
                int x = java.util.List.of("andesite", "brass", "copper", "railway").indexOf(one) * 2 - 3;
                if (x == -3) this.add(null, 4, "fill -8 63 -8 8 70 8 air", "setblock 0 62 0 smooth_stone");
                this.add(null, 10, "setblock " + x + " 63 0 " + prism.formatted("up", "chamber"), "setblock " + x + " 64 0 " + prism.formatted("up", "burner"));
                this.add(null, 5, level -> io.github.ashrielv.thebrine.prism.BlazePrism.encase(level, new net.minecraft.core.BlockPos(x, 63, 0), net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create", one + "_casing"))));
            }
            this.add("cased_all", 15, "tp @s 0.5 65.2 -4.4 0 24");
            this.add("cased_ports", 6, "tp @s -4.6 63.4 -1.9 -45 10");
            this.add("cased_side", 6, "tp @s 0.5 64.2 -4 0 14", "fill -8 63 -8 8 70 8 air", "setblock 0 63 0 " + prism.formatted("north", "chamber").replace("63", "63"), "setblock 0 63 -1 " + prism.formatted("north", "burner"));
            this.add(null, 5, level -> io.github.ashrielv.thebrine.prism.BlazePrism.encase(level, new net.minecraft.core.BlockPos(0, 63, 0), net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse("create:brass_casing"))));
            this.add("cased_level", 10, "tp @s -1.8 64.4 -3.4 -40 20");
            this.add("cased_joined", 10, "setblock 0 64 0 create:brass_casing", "setblock 0 64 -1 create:brass_casing", "setblock 0 63 1 create:brass_casing", "setblock 0 64 1 create:brass_casing", "tp @s -3 64.4 -2.4 -60 14");
        }
        // No rods around any prism that is encased. The last one is not.
        if (has.test("cased_rods")) {
            clean.run();
            String[] metals = {"iron", "aluminum", "zinc", "nickel", "gold", "lead", "silver"};
            for (int i = 0; i < metals.length; i++) {
                int x = i * 3 - 9;
                this.add(null, i == 0 ? 20 : 2, "setblock %d 62 0 redstone_block".formatted(x), "setblock %d 63 0 the_brine:blaze_pylon[face=floor,facing=north,occupied=true]{Soul:{id:\"the_brine:%s_blaze\"}}".formatted(x, metals[i]), "setblock %d 64 0 the_brine:blaze_prism[facing=up,part=chamber,axis=x]".formatted(x), "setblock %d 65 0 the_brine:blaze_prism[facing=up,part=burner,axis=x]".formatted(x), "setblock %d 64 1 redstone_block".formatted(x));
            }
            this.add(null, 10, level -> {
                for (int i = 0; i < metals.length - 1; i++) io.github.ashrielv.thebrine.prism.BlazePrism.encase(level, new net.minecraft.core.BlockPos(i * 3 - 9, 64, 0), net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse("create:brass_casing")));
            });
            this.add("cased_rods", 90, "tp @s 0.5 65.6 -9 0 10", "setblock -9 62 1 stone");
        }
        // Hoods at work on pylons that look in every direction, also on a ceiling and on walls.
        if (has.test("hood_turned")) {
            clean.run();
            List<String> blocks = new java.util.ArrayList<>(List.of("tp @s 0.5 67.5 -7.5 0 25", "fill -6 69 0 6 69 0 smooth_stone", "fill -6 63 5 6 66 5 smooth_stone"));
            String[] ways = {"north", "east", "south", "west"};
            String pylon = "the_brine:blaze_pylon[face=%s,facing=%s,occupied=true]{Soul:{id:\"the_brine:constantan_blaze\"},KeepOpen:1b}", hood = "the_brine:blaze_hood[face=%s,facing=%s]";
            for (int i = 0; i < 4; i++) {
                int x = i * 3 - 4;
                blocks.add("setblock %d 63 0 ".formatted(x) + pylon.formatted("floor", ways[i]));
                blocks.add("setblock %d 64 0 ".formatted(x) + hood.formatted("floor", ways[i]));
                blocks.add("setblock %d 68 0 ".formatted(x) + pylon.formatted("ceiling", ways[i]));
                blocks.add("setblock %d 67 0 ".formatted(x) + hood.formatted("ceiling", ways[i]));
            }
            blocks.add("setblock 0 64 4 " + pylon.formatted("wall", "north"));
            blocks.add("setblock 0 64 3 " + hood.formatted("wall", "north"));
            blocks.add("setblock -7 64 2 " + pylon.formatted("wall", "east"));
            blocks.add("setblock -6 64 2 " + hood.formatted("wall", "east"));
            this.add(null, 30, blocks.toArray(String[]::new));
            this.add("hood_turned", 30, "tp @s 0.5 66.5 -5 0 12");
            this.add("hood_turned_low", 6, "tp @s 2 64.4 -3.2 0 8");
            this.add("hood_turned_west", 6, "tp @s 3 64.9 -1.6 -52 18");
            this.add("hood_turned_wall", 6, "tp @s -4.2 66.2 3.9 90 40");
            // And what goggles say about one without a link, as somebody in creative mode sees it.
            // The sleeve on its way down, below a hood and below a prism.
            this.add(null, 30, "fill -8 63 -8 8 70 8 air", "gamemode spectator", "tp @s 0.5 65.2 -2.6 0 22", "setblock -1 63 0 the_brine:blaze_pylon[face=floor,facing=north,occupied=true]{Soul:{id:\"the_brine:silver_blaze\"}}", "setblock -1 64 0 the_brine:blaze_hood[face=floor,facing=north]", "setblock -1 65 0 the_brine:caged_network_pipe", "setblock -1 66 0 the_brine:blaze_prism[facing=up,part=chamber,axis=x]", "setblock -1 67 0 the_brine:blaze_prism[facing=up,part=burner,axis=x]",
                    "setblock 2 63 0 the_brine:blaze_pylon[face=floor,facing=north,occupied=true]{Soul:{id:\"the_brine:silver_blaze\"}}", "setblock 2 64 0 the_brine:blaze_prism[facing=up,part=chamber,axis=x]", "setblock 2 65 0 the_brine:blaze_prism[facing=up,part=burner,axis=x]");
            this.add(null, 20, level -> Decks.join(level, new net.minecraft.core.BlockPos(-1, 64, 0), new net.minecraft.core.BlockPos(-1, 66, 0)));
            this.add(null, 1, "setblock -1 62 0 redstone_block", "setblock 2 62 0 redstone_block");
            this.series("sleeve", 14, 2, level -> {
            });
            this.add("sleeve_down", 40, "tp @s 0.5 64.6 -2.2 0 14");
            this.add(null, 20, "fill -8 62 -2 8 62 2 smooth_stone", "fill -8 63 -2 8 70 2 air", "setblock -1 63 0 the_brine:blaze_pylon[face=floor,facing=east,occupied=true]{Soul:{id:\"the_brine:constantan_blaze\"},KeepOpen:1b}", "setblock -1 64 0 the_brine:blaze_hood[face=floor,facing=east]");
            this.add("prism_notes_hood", 50, "item replace entity @s armor.head with create:goggles", "gamemode creative", "setblock -1 65 0 the_brine:caged_network_pipe", "fill -1 66 0 -1 68 0 air", "setblock -1 65 1 the_brine:caged_network_pipe", "setblock -1 65 2 the_brine:blaze_prism[facing=south,part=chamber,axis=x]", "setblock -1 65 3 the_brine:blaze_prism[facing=south,part=burner,axis=x]", "tp @s -0.5 63 -3 0 4");
            this.add("prism_notes_comb", 40, "setblock -1 64 -1 the_brine:blaze_combinerator");
        }
        if (has.test("comb_looks")) {
            clean.run();
            String stand = "the_brine:blaze_pylon[face=floor,facing=north,occupied=true]{Soul:{id:\"the_brine:%s_blaze\"}}", prism = "the_brine:blaze_prism[facing=%s,part=%s,axis=x]", pipe = "the_brine:caged_network_pipe", hood = "the_brine:blaze_hood[face=floor,facing=north]";
            this.add(null, 30, "tp @s 0.5 67 -5.5 0 24", "setblock 0 65 0 the_brine:blaze_combinerator", "setblock -4 63 -2 the_brine:blaze_combinerator");
            for (int x : new int[]{-4, 4}) {
                String way = x < 0 ? "east" : "west";
                int in = x < 0 ? 1 : -1;
                this.add(null, 4, "setblock " + x + " 62 0 redstone_block", "setblock " + x + " 63 0 " + stand.formatted("lead"), "setblock " + x + " 64 0 " + hood, "setblock " + (x + 2 * in) + " 65 0 " + prism.formatted(way, "chamber").replace("axis=x", "axis=z"), "setblock " + (x + 3 * in) + " 65 0 " + prism.formatted(way, "burner").replace("axis=x", "axis=z"));
                this.add(null, 2, "setblock " + x + " 65 0 " + pipe, "setblock " + (x + in) + " 65 0 " + pipe);
            }
            this.add(null, 10, "setblock 0 66 0 " + pipe, "setblock 0 67 0 " + prism.formatted("up", "chamber"), "setblock 0 68 0 " + prism.formatted("up", "burner"));
            this.add(null, 10, level -> {
                Decks.link(level, new net.minecraft.core.BlockPos(0, 65, 0), new net.minecraft.core.BlockPos(0, 67, 0));
                for (int x : new int[]{-1, 1}) Decks.link(level, new net.minecraft.core.BlockPos(4 * x, 64, 0), new net.minecraft.core.BlockPos(2 * x, 65, 0));
            });
            this.add("comb_all", 90, "time set 5000");
            this.add("comb_glow", 4, "tp @s -1.2 66.0 -2.6 8 10");
            this.add("comb_docs", 6, "tp @s 0.5 66.3 -6.6 0 8", "setblock -4 63 -2 air");
            this.add(null, 2, "setblock -4 63 -2 the_brine:blaze_combinerator");
            this.add("comb_near", 4, "tp @s -1.3 66.2 -2.0 -32 22");
            this.add("comb_low", 4, "tp @s 1.6 64.4 -1.9 35 -2");
            this.add("comb_rest", 4, "tp @s -5.0 64.6 -4.4 -25 28");
            this.add("comb_close", 4, "tp @s -4.6 63.0 -3.5 -28 27");
            this.add(null, 4, "setblock -6 63 -2 the_brine:blaze_combinerator[facing=west]");
            this.add("prism_notes_outline", 30, "gamemode creative", "effect give @s night_vision 9 0 true", "tp @s -2.6 63.0 -3.6 42 31");
            this.add("prism_notes_outline_west", 10, "tp @s -5.0 63.0 -3.8 15 33");
            this.add("prism_notes_held", 10, "item replace entity @s weapon.mainhand with the_brine:blaze_combinerator", "tp @s -4 63.0 -5.5 180 0");
        }
        // Both kinds of pipes next to each other, straight and around corners, and in casings.
        if (has.test("coil_looks")) {
            clean.run();
            this.add(null, 20, "tp @s 0.5 66 -4.6 0 26");
            int row = 0;
            for (String kind : new String[]{"caged", "coiled"}) {
                int x = row++ * 6 - 5;
                String pipe = "the_brine:" + kind + "_network_pipe";
                for (int[] at : new int[][]{{0, 0, 0}, {0, 1, 0}, {0, 2, 0}, {1, 2, 0}, {2, 2, 0}, {3, 2, 0}, {3, 1, 0}, {1, 0, 0}, {2, 0, 0}, {2, 0, -1}, {2, 0, -2}}) this.add(null, 1, "setblock %d %d %d ".formatted(x + at[0], 63 + at[1], at[2]) + pipe);
                this.add(null, 2, level -> {
                    net.minecraft.world.level.block.Block brass = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse("create:brass_casing")), copper = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse("create:copper_casing"));
                    io.github.ashrielv.thebrine.hood.CagedPipe.encase(level, new net.minecraft.core.BlockPos(x + 1, 65, 0), brass);
                    io.github.ashrielv.thebrine.hood.CagedPipe.encase(level, new net.minecraft.core.BlockPos(x + 2, 65, 0), brass);
                    io.github.ashrielv.thebrine.hood.CagedPipe.encase(level, new net.minecraft.core.BlockPos(x + 2, 63, -2), copper);
                });
            }
            this.add(null, 4, "setblock 1 63 2 the_brine:blaze_combinerator", "setblock 1 64 2 the_brine:coiled_network_pipe");
            this.add("coil_all", 30, "time set 5000", "item replace entity @s weapon.mainhand with the_brine:coiled_network_pipe");
            this.add("coil_near", 6, "tp @s 1.6 64.2 -2.4 2 8");
            this.add("coil_cased", 6, "tp @s 1.2 64.6 -3.2 -28 12");
            this.add("coil_top", 6, "tp @s 0.2 66.4 -2.2 -32 42");
            this.add("caged_cased", 6, "tp @s -5 64.6 -3.4 -28 12");
            this.add("prism_notes_items", 10, "gamemode creative", "item replace entity @s hotbar.0 with the_brine:coiled_network_pipe", "item replace entity @s hotbar.1 with the_brine:caged_network_pipe", "tp @s 1.5 63 -5.5 0 10");
        }
        // All of them in prisms that point into something. Nothing may stick out of those, and they are full of light.
        if (has.test("comb_plugged")) {
            clean.run();
            String prism = "the_brine:blaze_prism[facing=up,part=%s,axis=z]";
            List<String> kinds = List.of("silver", "lead", "iron", "gold", "platinum", "uranium", "mithril", "nickel", "zinc", "tin", "constantan", "dawnstone");
            this.add(null, 10, "tp @s 0.5 67.5 -8.5 0 14", "fill -16 62 -8 16 62 12 smooth_stone");
            for (int i = 0; i < kinds.size(); i++) {
                int x = i % 6 * 3 - 8, z = i / 6 * 6;
                this.add(null, 2, "setblock %d 63 %d the_brine:blaze_pylon[face=floor,facing=north,occupied=true]{Soul:{id:\"the_brine:%s_blaze\"}}".formatted(x, z, kinds.get(i)), "setblock %d 64 %d ".formatted(x, z) + prism.formatted("chamber"), "setblock %d 65 %d ".formatted(x, z) + prism.formatted("burner"), "setblock %d 66 %d the_brine:blaze_combinerator[facing=south]".formatted(x, z),
                        "setblock %d 66 %d the_brine:blaze_prism[facing=south,part=chamber,axis=x]".formatted(x, z + 2), "setblock %d 66 %d the_brine:blaze_prism[facing=south,part=burner,axis=x]".formatted(x, z + 3), "setblock %d 66 %d the_brine:caged_network_pipe[north=end,south=end]".formatted(x, z + 1));
                this.add(null, 1, level -> io.github.ashrielv.thebrine.pet.Pylon.at(level, new net.minecraft.core.BlockPos(x, 63, z)).setPlacer(java.util.UUID.randomUUID()));
                this.add(null, 1, "setblock %d 62 %d redstone_block".formatted(x, z));
            }
            this.add(null, 20);
            this.add(null, 20, level -> {
                for (int i = 0; i < kinds.size(); i++) Decks.link(level, new net.minecraft.core.BlockPos(i % 6 * 3 - 8, 66, i / 6 * 6), new net.minecraft.core.BlockPos(i % 6 * 3 - 8, 66, i / 6 * 6 + 2));
            });
            this.add("comb_plugged", 160, "time set 5000");
            this.add("comb_plugged_near", 5, "tp @s -3.5 67.2 -3.6 0 24");
            this.add("comb_plugged_night", 20, "time set 18000");
            // How long a picture takes, without what the game does around it.
            for (int i = 0; i < 2; i++) {
                this.add(null, 120, level -> MC.execute(Frames::start));
                this.add(null, 2, level -> MC.execute(Frames::stop));
            }
        }
        // The weaker the signal, the weaker the fire.
        if (has.test("iron_signal")) {
            clean.run();
            this.add(null, 10, "tp @s 0.5 69 -13 0 4", "fill -12 62 -4 12 62 4 smooth_stone", "time set 5000");
            int[] signals = {15, 8, 3};
            for (int i = 0; i < 3; i++) {
                int x = 6 - i * 6, signal = signals[i];
                this.add(null, 2, "setblock " + x + " 63 0 the_brine:blaze_pylon[face=floor,facing=north,occupied=true]{Soul:{id:\"the_brine:iron_blaze\"}}", "setblock " + x + " 64 0 the_brine:blaze_prism[facing=up,part=chamber,axis=z]", "setblock " + x + " 65 0 the_brine:blaze_prism[facing=up,part=burner,axis=z]");
                this.add(null, 1, level -> io.github.ashrielv.thebrine.pet.Pylon.at(level, new net.minecraft.core.BlockPos(x, 63, 0)).setPlacer(java.util.UUID.randomUUID()));
                this.add(null, 1, "setblock " + x + " 62 0 redstone_block", "setblock " + (x + 1) + " 64 0 smooth_stone");
                this.add(null, 1, "setblock " + (x + 1) + " 65 0 light_weighted_pressure_plate[power=" + signal + "]");
            }
            this.add("iron_signal", 120);
        }
        // The weaker the signal, the narrower the tunnel, which is as wide as what lights up on the ceiling.
        if (has.test("drill_signal")) {
            clean.run();
            this.add(null, 10, "tp @s 0.5 64 -15 0 -12", "fill -18 62 -6 18 62 6 smooth_stone", "fill -18 73 -6 18 73 6 obsidian", "time set 18000");
            int[] signals = {15, 10, 6, 2};
            for (int i = 0; i < 4; i++) {
                int x = 12 - i * 8, signal = signals[i];
                this.add(null, 2, "setblock " + x + " 63 0 the_brine:blaze_pylon[face=floor,facing=north,occupied=true]{Soul:{id:\"the_brine:platinum_blaze\"}}", "setblock " + x + " 64 0 the_brine:blaze_prism[facing=up,part=chamber,axis=z]", "setblock " + x + " 65 0 the_brine:blaze_prism[facing=up,part=burner,axis=z]");
                this.add(null, 1, level -> {
                    var pylon = io.github.ashrielv.thebrine.pet.Pylon.at(level, new net.minecraft.core.BlockPos(x, 63, 0));
                    pylon.setPlacer(java.util.UUID.randomUUID());
                    var base = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK, new net.minecraft.core.BlockPos(x, 63, 0), net.minecraft.core.Direction.DOWN);
                    DevTest.LOG.info("DRILL takes {}", base.fill(new net.neoforged.neoforge.fluids.FluidStack(CreateTests.Inside.molten("platinum"), 1000), net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE));
                });
                this.add(null, 1, "setblock " + x + " 62 0 redstone_block", "setblock " + (x + 1) + " 64 0 smooth_stone");
                this.add(null, 1, "setblock " + (x + 1) + " 65 0 light_weighted_pressure_plate[power=" + signal + "]");
            }
            this.add(null, 120);
            this.series("drill_signal", 4, 4, nothing);
        }
        // One after the other.
        if (has.test("comb_chain")) {
            clean.run();
            String stand = "the_brine:blaze_pylon[face=floor,facing=north,occupied=true]{Soul:{id:\"the_brine:lead_blaze\"}}", prism = "the_brine:blaze_prism[facing=%s,part=%s,axis=%s]";
            this.add(null, 20, "tp @s 0.5 67.2 -6.0 0 20", "setblock -3 66 0 the_brine:blaze_combinerator[facing=east]", "setblock 0 66 0 the_brine:blaze_combinerator[facing=north]");
            for (int x : new int[]{-3, 0}) {
                this.add(null, 2, "setblock " + x + " 63 0 " + stand, "setblock " + x + " 64 0 " + prism.formatted("up", "chamber", "z"), "setblock " + x + " 65 0 " + prism.formatted("up", "burner", "z"));
                this.add(null, 1, level -> io.github.ashrielv.thebrine.pet.Pylon.at(level, new net.minecraft.core.BlockPos(x, 63, 0)).setPlacer(java.util.UUID.randomUUID()));
                this.add(null, 1, "setblock " + x + " 62 0 redstone_block");
            }
            this.add(null, 2, "setblock 2 66 -1 " + prism.formatted("east", "chamber", "z"), "setblock 3 66 -1 " + prism.formatted("east", "burner", "z"));
            for (String pos : new String[]{"-2 66 0 the_brine:coiled", "-1 66 0 the_brine:coiled", "0 66 -1 the_brine:caged", "1 66 -1 the_brine:caged"}) this.add(null, 1, "setblock " + pos + "_network_pipe");
            this.add(null, 20);
            this.add(null, 20, level -> Decks.link(level, new net.minecraft.core.BlockPos(0, 66, 0), new net.minecraft.core.BlockPos(2, 66, -1)));
            this.add("comb_chain", 160, "time set 5000");
            this.add("comb_chain_near", 4, "tp @s -2.5 68.2 -4.4 -28 28");
        }
        // What goggles say about a prism with two pylons that points into a side.
        if (has.test("comb_waste")) {
            clean.run();
            String stand = "the_brine:blaze_pylon[face=floor,facing=north,occupied=true]{Soul:{id:\"the_brine:lead_blaze\"}}", prism = "the_brine:blaze_prism[facing=west,part=%s,axis=z]", pipe = "the_brine:caged_network_pipe", hood = "the_brine:blaze_hood[face=floor,facing=north]";
            this.add(null, 30, "tp @s 0.5 67 -5.5 0 24", "setblock 0 65 0 the_brine:blaze_combinerator", "setblock 1 65 0 " + prism.formatted("burner"), "setblock 2 65 0 " + prism.formatted("chamber"), "setblock 4 62 0 redstone_block", "setblock 6 62 0 redstone_block", "setblock 4 63 0 " + stand, "setblock 6 63 0 " + stand, "setblock 4 64 0 " + hood, "setblock 6 64 0 " + hood);
            for (int x = 3; x < 7; x++) this.add(null, 1, "setblock " + x + " 65 0 " + pipe);
            this.add(null, 5, "setblock 0 66 0 " + pipe, "setblock 0 67 0 the_brine:blaze_prism[facing=up,part=chamber,axis=x]", "setblock 0 68 0 the_brine:blaze_prism[facing=up,part=burner,axis=x]");
            this.add(null, 20);
            this.add(null, 10, level -> {
                Decks.link(level, new net.minecraft.core.BlockPos(0, 65, 0), new net.minecraft.core.BlockPos(0, 67, 0));
                Decks.link(level, new net.minecraft.core.BlockPos(4, 64, 0), new net.minecraft.core.BlockPos(2, 65, 0));
                io.github.ashrielv.thebrine.hood.HoodEntity one = (io.github.ashrielv.thebrine.hood.HoodEntity) level.getBlockEntity(new net.minecraft.core.BlockPos(4, 64, 0)), two = (io.github.ashrielv.thebrine.hood.HoodEntity) level.getBlockEntity(new net.minecraft.core.BlockPos(6, 64, 0));
                net.minecraft.nbt.CompoundTag tag = two.saveWithFullMetadata(level.registryAccess());
                tag.putUUID("Network", one.network());
                two.loadWithComponents(tag, level.registryAccess());
            });
            this.add("prism_notes_waste", 90, "gamemode creative", "item replace entity @s armor.head with create:goggles", "tp @s 2.5 64 -3 0 0");
            this.add("prism_notes_waste_hub", 10, "tp @s 0.5 64 -3 0 0");
        }
        if (has.test("comb_powers")) {
            clean.run();
            String stand = "the_brine:blaze_pylon[face=floor,facing=north,occupied=true]{Soul:{id:\"%s\"}}", prism = "the_brine:blaze_prism[facing=up,part=%s,axis=z]";
            // The same one alone, and with a combinerator that has four of them.
            for (String one : new String[]{"the_brine:lead_blaze", "minecraft:blaze", "the_brine:gold_blaze", "the_brine:platinum_blaze", "the_brine:electrum_blaze", "the_brine:iron_blaze", "the_brine:dawnstone_blaze", "the_brine:silver_blaze"}) {
                this.add(null, 6, "fill -12 62 -8 12 62 8 smooth_stone", "fill -12 63 -8 12 80 8 air", "tp @s 0.5 67.5 -12.5 0 -4");
                for (int x : new int[]{-4, 4}) this.add(null, 2, "setblock " + x + " 63 0 " + stand.formatted(one), "setblock " + x + " 64 0 " + prism.formatted("chamber"), "setblock " + x + " 65 0 " + prism.formatted("burner"));
                this.add(null, 4, level -> {
                    for (int x : new int[]{-4, 4}) io.github.ashrielv.thebrine.pet.Pylon.at(level, new net.minecraft.core.BlockPos(x, 63, 0)).setPlacer(level.players().getFirst().getUUID());
                    io.github.ashrielv.thebrine.pet.Pylon.at(level, new net.minecraft.core.BlockPos(-4, 63, 0)).setMagnitude(4);
                });
                this.add(null, 90, "setblock -4 62 0 redstone_block", "setblock 4 62 0 redstone_block");
                this.add(null, 1, "setblock -4 65 1 redstone_block", "setblock 4 65 1 redstone_block", "fill -8 76 -4 8 77 4 dirt");
                this.series("power_" + (one.startsWith("minecraft") ? "blaze" : one.replaceAll(".*:|_blaze", "")), 9, 7, nothing);
            }
        }
        // Both of them side by side, which way their rods go, and the panel of the blue one. A helm without and with a Flicker.
        if (has.test("glass_twins")) {
            clean.run();
            this.add(null, 30, "tp @s 0.5 64.3 -2.4 0 26", "setblock 0 63 0 the_brine:sparkling_foolglass[facing=up,lit=true,soul=true]{Soul:{id:\"the_brine:soul_sparkling\"},Velocity:160}", "setblock 1 63 0 the_brine:sparkling_foolglass[facing=up,lit=true]{Soul:{id:\"the_brine:sparkling\"},ScrollValue:25}",
                    "setblock -1 63 0 the_brine:flickering_helm", "setblock -2 63 0 the_brine:flickering_helm[lit=true]{Soul:{id:\"the_brine:flicker\"}}");
            this.series("glass_twins", 4, 3, nothing);
            this.add("glass_panel", 10, level -> MC.execute(() -> Ponder.panel(new net.minecraft.core.BlockPos(0, 63, 0))));
            this.add(null, 2, level -> MC.execute(() -> MC.setScreen(null)));
        }
        // The glass with either of them, and empty, by day and by night, and in hands.
        if (has.test("soul_glass")) {
            clean.run();
            String glass = "the_brine:sparkling_foolglass[facing=up,lit=true,soul=%s]{Soul:{id:\"the_brine:%s\"}}";
            this.add(null, 20, "tp @s 0.5 64.1 -2.2 0 20", "setblock -1 63 0 the_brine:sparkling_foolglass", "setblock 0 63 0 " + glass.formatted(true, "soul_sparkling"), "setblock 1 63 0 " + glass.formatted(false, "sparkling"));
            this.series("soul_glass", 4, 5, nothing);
            this.add("soul_glass_night", 10, "time set 18000");
            this.add(null, 10, "time set 6000", "summon item_display -0.5 65 0.5 {item:{id:\"the_brine:sparkling_foolglass\",components:{\"the_brine:soul\":{id:\"the_brine:soul_sparkling\"}}},item_display:\"gui\"}", "summon item_display 1.2 65 0.5 {item:{id:\"the_brine:soul_sparkling_spawn_egg\"},item_display:\"gui\"}");
            this.add("soul_glass_items", 10, "tp @s 0.5 63.6 -2.2 0 0");
            clean.run();
            this.add(null, 10, "tp @s 0.5 61.85 -0.6 0 8", "summon the_brine:soul_sparkling 0.25 63 0.5 {NoAI:1b,Silent:1b,Rotation:[165f,0f]}", "summon the_brine:sparkling 0.8 63 0.5 {NoAI:1b,Silent:1b,Rotation:[195f,0f]}");
            this.series("soul_mob", 4, 5, nothing);
        }
        if (has.test("deck_glass")) {
            clean.run();
            String glass = "the_brine:sparkling_foolglass[facing=%s,lit=true]{Soul:{id:\"the_brine:sparkling\"}}", helm = "the_brine:flickering_helm[facing=%s,lit=true]{Soul:{id:\"the_brine:flicker\"}}";
            this.add(null, 20, "tp @s 0.5 65.2 -3.4 0 16", "fill -4 63 2 5 67 2 stone_bricks", "fill -4 67 0 5 67 1 stone_bricks", "setblock -2 63 0 the_brine:sparkling_foolglass", "setblock 0 63 0 " + glass.formatted("up"), "setblock 1 64 1 " + glass.formatted("north"), "setblock 0 66 0 " + glass.formatted("down"),
                    "setblock 2 63 0 " + helm.formatted("up"), "setblock 3 65 1 " + helm.formatted("north"), "setblock -2 66 0 " + helm.formatted("down"), "setblock -3 63 1 the_brine:flickering_helm");
            this.series("deck_glass", 4, 5, nothing);
            this.add("deck_glass_near", 5, "tp @s 0.2 63.1 -1.6 -5 14");
            this.add("deck_helm_near", 5, "tp @s 2.2 63.6 -1.7 -5 24");
            this.add("deck_night", 10, "time set 18000", "tp @s 0.5 65.2 -4.4 0 16");
            // As if somebody was at the helm.
            if (net.neoforged.fml.ModList.get().isLoaded("sable")) {
            this.add(null, 3, "time set 5000", "fill -4 67 0 5 67 1 air", "tp @s 2.5 65.4 -3.2 0 10");
            this.series("deck_helm_rise", 10, 2, level -> Decks.steer(level, new net.minecraft.core.BlockPos(2, 63, 0)));
            this.add("deck_helm_turn_0", 6, "tp @s 2.5 65.4 -3.2 14 10");
            this.add("deck_helm_turn_1", 6, "tp @s 2.5 65.4 -3.2 14 30");
            this.add("deck_helm_turn_2", 6, "tp @s 2.5 64.4 -2.6 0 -5");
            }
        }
        if (has.test("deck_bubble")) {
            clean.run();
            String brine = "{Soul:{id:\"the_brine:brine\"},Water:{Fluid:{id:\"minecraft:water\",amount:%d}}}";
            this.add(null, 20, "time set 5000", "tp @s 0.5 65.2 -3.4 0 16", "fill -4 63 2 5 67 2 stone_bricks", "setblock -2 63 0 the_brine:bubble_pylon", "setblock -1 63 1 the_brine:bubble_pylon", "setblock 0 63 0 the_brine:bubble_core", "setblock 2 63 0 the_brine:bubble_core[lit=true]" + brine.formatted(24000), "setblock 1 65 1 the_brine:enchanted_bubble");
            this.series("deck_bubble", 4, 5, nothing);
            this.add(null, 14, level -> Decks.lean(level, new net.minecraft.core.BlockPos(-2, 63, 0), 0));
            this.series("deck_bubble_on", 3, 4, level -> Decks.lean(level, new net.minecraft.core.BlockPos(-1, 63, 1), 14));
            this.add("deck_core_near", 5, "tp @s 2.5 63.4 -1.5 0 24");
            this.add(null, 10, "tp @s 1.5 64.6 -1.2 0 18");
            this.series("deck_runes", 8, 2, level -> Decks.hit(level, new net.minecraft.core.BlockPos(1, 65, 1)));
            this.series("deck_sheen", 14, 10, nothing);
        }
        if (has.test("deck_jei")) {
            // Which mob belongs into which block. Needs JEI and Create.
            for (int page = 0; page < 3; page++) {
                int at = page;
                this.add("deck_jei_" + page, 15, level -> MC.execute(() -> conversions(at)));
            }
            this.add(null, 5, level -> MC.execute(() -> MC.setScreen(null)));
        }
        if (has.test("deck_conduit")) {
            // A brine in a glass of water with a conduit, that dances, and mopes.
            clean.run();
            this.add(null, 60, "time set 5000", "effect give @s night_vision infinite 0 true", "tp @s 0.5 64.2 -5.6 0 4", "fill -5 63 -7 5 69 5 water", "setblock 0 65 2 conduit[waterlogged=true]", "fill -2 65 0 2 65 0 prismarine", "fill -2 65 4 2 65 4 prismarine", "fill -2 65 0 -2 65 4 prismarine", "fill 2 65 0 2 65 4 prismarine",
                    "summon the_brine:brine 0.5 63.4 -1.6 {NoAI:1b,Rotation:[180f,0f]}");
            this.series("deck_dance", 16, 4, level -> force(level, Brine.Move.DANCE));
            this.series("deck_mope", 10, 4, level -> force(level, Brine.Move.MOPE));
            this.add(null, 5, "effect clear @s night_vision", "kill @e[type=the_brine:brine]", "fill -5 63 -7 5 69 5 air");
        }
        if (has.test("deck_ship")) {
            // A raft in the open air that goes into its bubble.
            clean.run();
            this.add(null, 20, "time set 5000", "tp @s 0.5 74 -17 0 12", "fill -3 70 -3 3 70 3 oak_planks", "fill -3 71 -3 3 71 -3 oak_fence", "fill 2 71 2 2 74 2 oak_log", "fill 2 73 -1 2 74 1 white_wool", "setblock 0 71 0 the_brine:bubble_core[lit=true]{Soul:{id:\"the_brine:brine\"},Water:{Fluid:{id:\"minecraft:water\",amount:60000}}}", "setblock 1 71 0 redstone_block", "fill -3 69 -3 3 69 3 stone_bricks");
            this.add(null, 30, level -> Decks.sail(level, new net.minecraft.core.BlockPos(-3, 70, -3), new net.minecraft.core.BlockPos(3, 74, 3)));
            this.add("deck_ship", 5, nothing);
            this.add("deck_ship_inside", 5, "tp @s -1.5 71.1 -2 -30 0");
            this.add("deck_ship_core", 5, "tp @s -0.9 71.1 -1.6 -35 25");
            this.add(null, 5, "tp @s 0.5 74 -17 0 12");
            this.series("deck_close", 14, 2, level -> Decks.wave(level));
            this.series("deck_open", 14, 2, level -> Decks.wave(level));
        }
        if (has.test("deck_ground")) {
            // A tower that stands on the ground, with a bubble that reaches into that. Then the core next to other blocks.
            clean.run();
            this.add(null, 20, "time set 5000", "tp @s 7 69 -8 40 32", "fill -1 63 -1 1 67 1 sandstone", "setblock 0 68 0 the_brine:bubble_core[lit=true]{Soul:{id:\"the_brine:brine\"},Water:{Fluid:{id:\"minecraft:water\",amount:60000}}}", "setblock 1 68 0 redstone_block", "fill -7 63 -3 -5 63 2 water", "setblock -1 68 0 sandstone");
            this.add(null, 40, level -> Decks.sail(level, new net.minecraft.core.BlockPos(-1, 63, -1), new net.minecraft.core.BlockPos(1, 68, 1)));
            this.add("deck_ground_0", 5, nothing);
            this.add("deck_ground_1", 5, "tp @s -6 68 -6 -45 35");
            this.series("deck_ground_edge", 4, 3, nothing, "tp @s 0.9 69.2 -2.6 20 28");
        }
        if (has.test("deck_mithril")) {
            clean.run();
            this.add(null, 60, "time set 5000", "tp @s 0.5 68.5 -9 0 32", "setblock 0 62 0 redstone_block", "setblock 0 63 0 the_brine:blaze_pylon[occupied=true,open=false]{Soul:{id:\"the_brine:mithril_blaze\"}}", "fill 3 63 -4 4 64 -2 stone_bricks", "setblock -3 63 -3 stone_brick_stairs", "setblock -4 63 -2 stone_brick_slab");
            this.series("deck_mithril", 4, 6, nothing);
            this.add("deck_mithril_near", 5, "tp @s 1.5 64.4 -7.4 -8 34");
            this.add("deck_mithril_dusk", 20, "time set 13200", "tp @s 0.5 68.5 -9 0 32");
            this.add(null, 5, "time set 5000");
        }
        if (has.test("tether_sides")) {
            // On all six sides of something, and then with rods that hold on to levers.
            clean.run();
            String side = "the_brine:blaze_tether[facing=%s,axis=%s%s]", soul = ",occupied=true]{Soul:{id:\"the_brine:flicker\"},Id:[I;1,2,3,%d]}";
            this.add("tether_sides", 30, "tp @s 1.6 66.6 -4.2 14 18", "fill -2 64 0 2 64 0 smooth_stone", "setblock 1 65 0 " + side.formatted("up", "z", ""), "setblock 1 63 0 " + side.formatted("down", "z", ""), "setblock 0 64 -1 " + side.formatted("north", "z", ""), "setblock 1 64 -1 " + side.formatted("north", "x", ""),
                    "setblock 3 64 0 " + side.formatted("east", "z", ""), "setblock -3 64 0 " + side.formatted("west", "x", ""), "setblock -1 65 0 " + side.formatted("up", "x", soul.formatted(4)).replace("]]", "]"), "setblock -1 64 -1 " + side.formatted("north", "z", soul.formatted(5)).replace("]]", "]"));
            this.add("tether_sides_left", 5, "tp @s -5.4 65.6 -3 -58 16");
            this.add("tether_sides_right", 5, "tp @s 5.6 65.6 -3 58 16");
            this.add("tether_sides_below", 5, "tp @s 2.6 62.6 -2.2 32 -14");
        }
        if (has.test("tether_wall")) {
            clean.run();
            this.add(null, 5, level -> Glue.span(level, new net.minecraft.core.BlockPos(1, 66, -3), new net.minecraft.core.BlockPos(1, 66, 0)), "tp @s -5.5 67.4 -5.2 -72 14", "fill 3 63 -6 3 70 5 stone_bricks", "setblock 3 65 0 create:creative_motor[facing=west]{ScrollValue:64}", "setblock 2 65 0 create:cogwheel[axis=x]",
                    "setblock 2 66 0 the_brine:blaze_tether[facing=west,axis=z,occupied=true]{Soul:{id:\"the_brine:flicker\"},Id:[I;1,2,3,4]}", "setblock 1 66 0 redstone_block", "setblock 1 66 -1 the_brine:blaze_pylon[occupied=true,open=false,face=wall,facing=north]{Soul:{id:\"minecraft:blaze\"}}",
                    "setblock 1 66 -2 the_brine:blaze_prism[part=chamber,facing=north,axis=x]", "setblock 1 66 -3 the_brine:blaze_prism[part=burner,facing=north,axis=x]", "setblock 1 67 -3 " + link.formatted("up", 4));
            this.add(null, 125, level -> Glue.click(level, new net.minecraft.core.BlockPos(2, 66, 0)));
            this.add("tether_wall_rest", 5, nothing);
            this.add(null, 50, "setblock 2 67 0 lever[face=floor,facing=north,powered=true]", "setblock 2 66 -1 lever[face=wall,facing=north,powered=true]", "summon husk -1.5 72.5 -4.5 {NoAI:1b,NoGravity:1b,Silent:1b,Rotation:[270f,0f],Health:900f,attributes:[{id:\"minecraft:generic.max_health\",base:900}]}");
            this.series("tether_wall", 24, 2, nothing);
            this.add("tether_wall_near", 5, "tp @s -0.6 66.2 -2.6 -58 6");
        }
        if (has.test("nickel_hang")) {
            // All of its weight is on the anchor, which may only slide to the side.
            clean.run();
            String prism = "setblock %d 74 0 the_brine:blaze_prism[part=%s,facing=west,axis=z]";
            this.add(null, 150, "tp @s 3 77.5 -8.5 28 28", "fill -9 63 0 -9 82 0 stone_bricks", "setblock 0 74 1 lever[face=wall,facing=south,powered=true]", "fill 3 73 0 4 74 0 sandstone", "fill 3 73 -1 3 73 1 sandstone", "setblock 3 74 0 redstone_block", prism.formatted(1, "chamber"), prism.formatted(0, "burner"),
                    "setblock 2 74 0 the_brine:blaze_pylon[occupied=true,open=false,face=wall,facing=west]{Soul:{id:\"the_brine:nickel_blaze\"},Tank:{Fluid:{id:\"embers:molten_nickel\",amount:1000}}}");
            this.add("nickel_hang_before", 1, nothing);
            this.add(null, 60, level -> Ship.assemble(level, new net.minecraft.core.BlockPos(0, 73, -1), new net.minecraft.core.BlockPos(4, 74, 1)));
            this.series("nickel_hang", 6, 10, nothing);
            this.add("nickel_hang_side", 5, "tp @s -3 74 -11 0 2");
        }
        if (has.test("ship_diagram")) {
            // Everything that gives thrust on one raft, and what the contraption diagram of Create Aeronautics draws of that.
            clean.run();
            List<String> raft = new ArrayList<>(List.of("tp @s 9 72.5 0.5 90 30", "fill -9 63 -8 -9 90 8 stone_bricks", "fill 0 70 -3 6 70 3 iron_block", "setblock 5 70 0 gold_block", "setblock 3 70 0 redstone_block",
                    "setblock 3 69 0 the_brine:blaze_pylon[occupied=true,open=false,face=ceiling,facing=north]{Soul:{id:\"the_brine:aluminum_blaze\"},Tank:{Fluid:{id:\"embers:molten_aluminum\",amount:1000}}}",
                    "setblock 0 71 -3 lever[face=wall,facing=north,powered=true]", "setblock 0 72 0 lever[face=floor,facing=north,powered=true]", "setblock 0 70 2 redstone_block", "setblock 0 72 2 redstone_block", "setblock 0 71 1 redstone_block", "setblock 0 71 3 redstone_block"));
            for (var one : java.util.Map.of("iron", -2, "aluminum", 0, "nickel", 2).entrySet()) {
                raft.add("setblock 3 71 %d redstone_block".formatted(one.getValue()));
                raft.add("setblock 1 71 %d the_brine:blaze_prism[part=chamber,facing=west,axis=z]".formatted(one.getValue()));
                raft.add("setblock 0 71 %d the_brine:blaze_prism[part=burner,facing=west,axis=z]".formatted(one.getValue()));
                raft.add("setblock 2 71 %d the_brine:blaze_pylon[occupied=true,open=false,face=wall,facing=west]{Soul:{id:\"the_brine:%s_blaze\"},Tank:{Fluid:{id:\"embers:molten_%2$s\",amount:1000}}}".formatted(one.getValue(), one.getKey()));
            }
            this.add(null, 170, raft.toArray(String[]::new));
            this.add(null, 80, level -> Ship.assemble(level, new net.minecraft.core.BlockPos(0, 69, -3), new net.minecraft.core.BlockPos(6, 72, 3)));
            this.add("ship_diagram_raft", 1, "tp @s 3 75 -9 10 25");
            this.add(null, 1, "tp @s 9 72.5 0.5 90 30");
            this.add(null, 20, level -> Ship.diagram(level, false));
            this.series("ship_diagram", 6, 10, nothing);
            this.add(null, 20, level -> Ship.diagram(level, true));
            this.series("ship_diagram_all", 6, 10, nothing);
        }
        if (has.test("nickel_strain")) {
            clean.run();
            String prism = "setblock %d 66 0 the_brine:blaze_prism[part=%s,facing=west,axis=z]";
            this.add(null, 160, "tp @s -1 67.6 -5 5 22", "fill -7 63 -2 -7 69 2 stone_bricks", "setblock 0 66 1 lever[face=wall,facing=south,powered=true]", "setblock 3 66 0 redstone_block", prism.formatted(1, "chamber"), prism.formatted(0, "burner"),
                    "setblock 2 66 0 the_brine:blaze_pylon[occupied=true,open=false,face=wall,facing=west]{Soul:{id:\"the_brine:nickel_blaze\"}}");
            this.add("nickel_strain_none", 2, nothing);
            for (int strain : new int[]{3, 10}) {
                // The server knows better, and says so every now and then.
                for (int i = 0; i < 28; i++) this.add(i < 16 ? null : "nickel_strain_%02d_%02d".formatted(strain, i - 16), 1, level -> net.minecraft.client.Minecraft.getInstance().execute(() -> strain(new net.minecraft.core.BlockPos(2, 66, 0), strain)));
            }
        }
        if (has.test("tether_look")) {
            clean.run();
            this.add("tether_look", 30, "tp @s 0.5 63.4 -3.4 0 20", "setblock 2 63 0 the_brine:blaze_tether", "setblock 0 63 0 " + full.formatted("z", 4), "setblock -2 63 0 " + full.formatted("x", 5), "setblock 1 63 2 smooth_stone", "setblock 1 64 2 the_brine:tether_link", "setblock -1 63 2 smooth_stone", "setblock -1 63 1 the_brine:tether_link[facing=north]");
            this.add("tether_look_near", 5, "tp @s -0.6 62.9 -1.6 -35 26");
            this.add("tether_look_top", 5, "tp @s 0.5 65.4 -2 0 50");
            this.add("tether_look_lever", 10, "tp @s 1.9 63.2 -2 40 26", "setblock -1 63 0 air", "setblock 0 63 -1 lever[face=wall,facing=north]", "setblock 1 63 0 stone_button[face=wall,facing=east]");
            this.add("tether_look_night", 10, "time set 18000", "tp @s 0.5 63.4 -3.4 0 20");
        }
        if (has.test("tether_fluid")) {
            clean.run();
            // Two with their rods close, two with those out, one where it comes down, and one without anybody in there.
            String[] fluids = {"minecraft:lava", "embers:molten_copper", "minecraft:water", "embers:molten_copper", "minecraft:lava", "minecraft:water"};
            List<String> row = new ArrayList<>(List.of("tp @s 0.5 62.6 -1.7 0 12"));
            for (int i = 0; i < 6; i++) {
                int x = 3 * i - 6;
                row.add("setblock %d 63 0 %s".formatted(x, i == 5 ? "the_brine:blaze_tether" : full.formatted("z", 10 + i)));
                row.add("setblock %d 64 0 create:fluid_tank".formatted(x));
                if (i == 2 || i == 3) row.add("setblock %d 63 1 lever[face=wall,facing=south,powered=true]".formatted(x));
            }
            this.add(null, 20, row.toArray(String[]::new));
            java.util.function.BiFunction<ServerLevel, net.minecraft.core.BlockPos, net.neoforged.neoforge.fluids.capability.IFluidHandler> tank = (level, pos) -> level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK, pos, net.minecraft.core.Direction.DOWN);
            java.util.function.BiFunction<Integer, Integer, net.neoforged.neoforge.fluids.FluidStack> some = (i, amount) -> new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.core.registries.BuiltInRegistries.FLUID.get(net.minecraft.resources.ResourceLocation.parse(fluids[i])), amount);
            var now = net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
            this.add(null, 10, level -> tank.apply(level, new net.minecraft.core.BlockPos(6, 64, 0)).fill(some.apply(4, 8000), now));
            java.util.function.Consumer<ServerLevel> flows = level -> {
                for (int i = 0; i < 6; i++) {
                    var through = tank.apply(level, new net.minecraft.core.BlockPos(3 * i - 6, 63, 0));
                    int amount = i == 4 ? through.drain(50, now).getAmount() : through.fill(some.apply(i, 50), now);
                    if (amount < 50) DevTest.LOG.info("SHOTS only {} of {} went through", amount, fluids[i]);
                }
            };
            for (int i = 0; i < 12; i++) this.add("tether_fluid_%02d".formatted(i), 1, flows);
            for (int i = 0; i < 6; i++) this.add("tether_fluid_near_%d".formatted(i), 4, flows, "tp @s %s 62.3 -0.7 16 14".formatted(3 * i - 6 + 0.9));
            this.add(null, 4, flows, "tp @s 9.5 62.3 -1 0 8");
            for (int i = 0; i < 24; i++) this.add("tether_fluid_out_%02d".formatted(i), 1);
        }
        if (has.test("pylon_bottom")) {
            clean.run();
            String pylon = "the_brine:blaze_pylon[occupied=true,face=%s,facing=north]{Soul:{id:\"the_brine:%s_blaze\"}}";
            this.add("pylon_bottom", 40, "tp @s 1.6 63.2 -1.4 24 -44", "setblock 0 67 0 " + pylon.formatted("floor", "copper"), "setblock 2 67 0 the_brine:blaze_tether", "setblock -2 67 0 " + pylon.formatted("floor", "gold"), "setblock -2 66 0 create:fluid_pipe[up=true,down=true,north=false,south=false,east=false,west=false]", "setblock 0 67 -3 " + pylon.formatted("wall", "tin"));
            this.add("pylon_bottom_wall", 5, "tp @s 1.6 66.4 0.6 142 14");
        }
        for (String[] shot : new String[][]{{"tether_turret", "", "", "40"}, {"tether_silver", "silver", "", "70"}, {"tether_platinum", "platinum", "1000", "30"}}) {
            if (!has.test(shot[0])) continue;
            clean.run();
            String soul = shot[1].isEmpty() ? "minecraft:blaze" : "the_brine:" + shot[1] + "_blaze", tank = shot[2].isEmpty() ? "" : ",Tank:{Fluid:{id:\"embers:molten_%s\",amount:%s}}".formatted(shot[1], shot[2]);
            this.add(null, 5, level -> Glue.span(level, new net.minecraft.core.BlockPos(-3, 64, 0), new net.minecraft.core.BlockPos(0, 64, 0)), "tp @s -1 65 -6 0 18", "setblock 1 62 0 create:creative_motor[facing=up]{ScrollValue:64}", "setblock 1 63 0 create:cogwheel[axis=y]", "setblock 0 63 0 " + full.formatted("z", 4), "setblock 0 64 0 redstone_block",
                    "setblock -1 64 0 the_brine:blaze_pylon[occupied=true,open=false,face=wall,facing=west]{Soul:{id:\"%s\"}%s}".formatted(soul, tank), "setblock -2 64 0 the_brine:blaze_prism[part=chamber,facing=west,axis=z]", "setblock -3 64 0 the_brine:blaze_prism[part=burner,facing=west,axis=z]", "setblock -3 65 0 " + link.formatted("up", 4));
            this.add(null, 125, Glue::click);
            this.add(shot[0] + "_rest", 5, nothing);
            this.series(shot[0], Integer.parseInt(shot[3]), 2, nothing, "setblock -1 63 0 lever[face=wall,facing=west,powered=true]", "summon husk -9.5 63 -4.5 {NoAI:1b,Silent:1b,Rotation:[270f,0f],Health:900f,attributes:[{id:\"minecraft:generic.max_health\",base:900}]}");
            this.add(shot[0] + "_near", 5, "tp @s 0.9 62.9 -2.1 18 20");
            this.add(shot[0] + "_link", 5, "tp @s -1 64.4 -3.2 40 24");
        }
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        java.util.function.Consumer<ServerLevel> down = level -> mc.execute(() -> Work.hold(true)), up = level -> mc.execute(() -> Work.hold(false)), last = level -> mc.execute(Work::last);
        String turret = "setblock -1 64 0 the_brine:blaze_pylon[occupied=true,open=false,face=wall,facing=west]{Soul:{id:\"minecraft:blaze\"}}";
        String seeker = "the_brine:blaze_seeker[occupied=true]{Soul:{id:\"the_brine:flicker\"},Id:[I;1,2,3,%d]}";
        if (has.test("seeker_look")) {
            clean.run();
            this.add("seeker_look", 30, "tp @s 0.5 63.4 -3.4 0 20", "setblock 2 63 0 the_brine:blaze_seeker", "setblock 0 63 0 " + seeker.formatted(4), "setblock -2 63 0 " + full.formatted("z", 5));
            this.add("seeker_look_top", 5, "tp @s 0.5 65.4 -2 0 50");
            this.add("seeker_look_link", 10, "setblock 0 63 -1 the_brine:tether_link[facing=north]", "setblock -1 63 0 lever[face=wall,facing=west]", "setblock 2 63 -1 lever[face=wall,facing=north]", "tp @s -1.4 63.6 -2.6 -38 24");
            this.add("seeker_look_lever", 5, "tp @s 3.6 63.2 -2 40 26");
        }
        if (has.test("seeker_docs")) {
            clean.run();
            net.minecraft.core.BlockPos foot = new net.minecraft.core.BlockPos(0, 64, 0), base = foot.below();
            this.add(null, 10, level -> {
                Glue.span(level, foot, foot.offset(1, 2, 0));
                Glue.span(level, foot.offset(2, 1, 0), foot.offset(2, 1, -1));
            }, "tp @s -4.6 65.6 -4.6 -45 14", "setblock 1 62 0 create:creative_motor[facing=up]{ScrollValue:48}", "setblock 1 63 0 create:cogwheel[axis=y]", "setblock 0 63 0 " + seeker.formatted(5), "fill 0 64 0 0 65 0 create:industrial_iron_block", "setblock 0 66 0 create:creative_motor[facing=east]{ScrollValue:48}", "setblock 1 66 0 create:cogwheel[axis=x]",
                    "setblock 1 65 0 the_brine:blaze_tether[facing=east,axis=x,occupied=true]{Soul:{id:\"the_brine:flicker\"},Id:[I;1,2,3,4]}", "setblock 1 65 -1 lever[face=wall,facing=north,powered=true]", "setblock 2 65 0 redstone_block",
                    "setblock 2 65 -1 the_brine:blaze_pylon[occupied=true,open=false,face=wall,facing=north]{Soul:{id:\"minecraft:blaze\"},Tank:{Fluid:{id:\"minecraft:lava\",amount:1000}}}", "setblock 2 65 -2 the_brine:blaze_prism[part=chamber,facing=north,axis=x]", "setblock 2 65 -3 the_brine:blaze_prism[part=burner,facing=north,axis=x]", "setblock 2 66 -3 " + link.formatted("up", 4));
            // Nobody knows whether the commands or the click get there first if they are sent together.
            this.add(null, 125, level -> Glue.click(level, foot.offset(1, 1, 0)));
            this.add("seeker_docs_rest", 30, level -> Glue.click(level, base));
            this.series("seeker_docs", 40, 2, nothing, "setblock -1 63 0 " + link.formatted("west", 4), "summon husk -9.5 63 -2.5 {NoAI:1b,Silent:1b,Rotation:[270f,0f],Health:900f,attributes:[{id:\"minecraft:generic.max_health\",base:900}]}");
            this.series("seeker_docs_side", 12, 2, nothing, "tp @s -4.4 65 3.4 -136 14");
            this.series("seeker_docs_near", 4, 3, nothing, "tp @s -2 62.9 1.9 -128 24");
            this.series("seeker_docs_high", 30, 2, nothing, "tp @s -4.6 65.6 -4.6 -45 14", "kill @e[type=husk]", "summon husk -7.5 72.5 2.5 {NoAI:1b,NoGravity:1b,Silent:1b,Rotation:[270f,0f],Health:900f,attributes:[{id:\"minecraft:generic.max_health\",base:900}]}");
            this.add("seeker_lock", 10, "gamemode creative", "tp @s 0.5 62.9 -1.7 0 41");
            this.add("seeker_lock_open", 24, down);
            this.add("seeker_lock_set", 15, last);
            this.add("seeker_docs_panel", 10, "gamemode creative", "tp @s -2.2 62.9 0.5 -90 26");
            this.add("seeker_docs_panel_open", 24, down);
            this.add("seeker_docs_panel_set", 15, last);
            this.add("seeker_docs_filter", 10, "tp @s -2.2 62.9 0.5 -90 35", "item replace entity @s hotbar.0 with create:filter");
            this.add(null, 5, "clear @s", "gamemode spectator");
        }
        if (has.test("seeker_lean")) {
            clean.run();
            net.minecraft.core.BlockPos foot = new net.minecraft.core.BlockPos(0, 64, 0);
            this.add(null, 10, level -> {
                Glue.span(level, foot, foot.offset(0, 1, -1));
                Glue.span(level, foot.offset(-3, 2, 0), foot.offset(0, 2, 0));
            }, "tp @s -4.6 65.6 -4.6 -45 14", "setblock 0 62 1 create:creative_motor[facing=up]{ScrollValue:48}", "setblock 0 63 1 create:cogwheel[axis=y]", "setblock 0 63 0 " + seeker.formatted(5), "setblock 0 64 0 create:industrial_iron_block", "setblock 0 64 -1 create:creative_motor[facing=up]{ScrollValue:48}", "setblock 0 65 -1 create:cogwheel[axis=y]",
                    "setblock 0 65 0 " + full.formatted("z", 4), "setblock -1 65 0 lever[face=wall,facing=west,powered=true]", "setblock 0 66 0 redstone_block",
                    "setblock -1 66 0 the_brine:blaze_pylon[occupied=true,open=false,face=wall,facing=west]{Soul:{id:\"minecraft:blaze\"}}", "setblock -2 66 0 the_brine:blaze_prism[part=chamber,facing=west,axis=z]", "setblock -3 66 0 the_brine:blaze_prism[part=burner,facing=west,axis=z]", "setblock -3 67 0 " + link.formatted("up", 4));
            this.add(null, 125, level -> Glue.click(level, foot.above()));
            this.add("seeker_lean_rest", 30, level -> Glue.click(level, foot.below()));
            // Too high for the tether alone.
            this.series("seeker_lean", 40, 2, nothing, "setblock -1 63 0 " + link.formatted("west", 4), "summon husk -7.5 80 -1.5 {NoAI:1b,NoGravity:1b,Silent:1b,Health:900f,attributes:[{id:\"minecraft:generic.max_health\",base:900}]}");
            this.series("seeker_lean_side", 12, 2, nothing, "tp @s -1.5 65 6 -160 8");
        }
        if (has.test("tether_docs")) {
            clean.run();
            // Lava comes up from below, through the tether, and around a bend into the pylon.
            this.add(null, 5, level -> {
                Glue.span(level, new net.minecraft.core.BlockPos(-1, 64, 0), new net.minecraft.core.BlockPos(0, 64, 0));
                Glue.span(level, new net.minecraft.core.BlockPos(-1, 64, 0), new net.minecraft.core.BlockPos(-1, 65, 0));
            }, "tp @s -1.4 64 -4 0 14", "setblock 1 62 0 create:creative_motor[facing=up]{ScrollValue:64}", "setblock 1 63 0 create:cogwheel[axis=y]", "setblock 0 63 0 " + full.formatted("z", 4), "setblock 0 64 0 create:fluid_pipe[down=true,west=true,up=false,east=false,north=false,south=false]", "setblock -1 65 0 redstone_block", turret,
                    "setblock -2 64 0 the_brine:blaze_prism[part=chamber,facing=west,axis=z]", "setblock -3 64 0 the_brine:blaze_prism[part=burner,facing=west,axis=z]", "setblock -3 65 0 " + link.formatted("up", 4));
            this.add(null, 125, Glue::click);
            java.util.function.Consumer<ServerLevel> lava = level -> level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK, new net.minecraft.core.BlockPos(0, 63, 0), net.minecraft.core.Direction.DOWN).fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.LAVA, 20), net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            this.add("tether_docs_rest", 5, lava);
            this.series("tether_docs", 30, 2, lava, "setblock -1 63 0 lever[face=wall,facing=west,powered=true]", "summon husk -9.5 63 -3.5 {NoAI:1b,Silent:1b,Rotation:[270f,0f],Health:900f,attributes:[{id:\"minecraft:generic.max_health\",base:900}]}");
            this.series("tether_docs_near", 6, 2, lava, "tp @s 0.6 62.8 -1.7 12 18");
            this.series("tether_docs_link", 6, 2, lava, "tp @s -1.2 64.6 -2.9 48 30");
        }
        if (has.test("tether_panel")) {
            clean.run();
            this.add("tether_panel_control", 30, "gamemode creative", "setblock 0 63 0 " + full.formatted("z", 4), "tp @s 0.75 63 -1.2 0 50");
            this.add("tether_panel_control_open", 24, down);
            this.add("tether_panel_control_set", 15, last);
            this.add("tether_panel_fire", 10, "tp @s 0.25 63 -1.2 0 50");
            this.add("tether_panel_fire_open", 24, down);
            this.add("tether_panel_fire_set", 15, last);
            this.add(null, 5, "gamemode spectator");
        }
        // Pipes at the mouths in the glass.
        if (has.test("tether_ports")) {
            clean.run();
            this.add("tether_ports", 20, nothing, "tp @s 1.4 64.6 -2.4 20 20", "setblock 0 63 0 the_brine:blaze_prism[part=chamber,facing=up,axis=x]", "setblock 0 64 0 the_brine:blaze_prism[part=burner,facing=up,axis=x]", "setblock 1 63 0 create:fluid_pipe[east=true,west=true,north=false,south=false,up=false,down=false]", "setblock 2 63 0 create:fluid_tank", "setblock -1 63 0 create:fluid_pipe[east=true,west=true,north=false,south=false,up=false,down=false]", "setblock -2 63 0 create:fluid_tank");
            this.add("tether_ports_near", 5, "tp @s 1.6 63.6 -1.3 45 25");
        }
        // Links on both halves of prisms that stand, hang and lie.
        if (has.test("tether_links")) {
            clean.run();
            this.add("tether_links", 20, nothing, "tp @s 0.5 65.6 -4.2 0 28", "setblock 4 63 0 the_brine:blaze_prism[part=chamber,facing=up,axis=x]", "setblock 4 64 0 the_brine:blaze_prism[part=burner,facing=up,axis=x]", "setblock 4 63 -1 " + link.formatted("north", 4), "setblock 3 64 0 " + link.formatted("west", 4),
                    "setblock 0 63 0 the_brine:blaze_prism[part=chamber,facing=west,axis=z]", "setblock -1 63 0 the_brine:blaze_prism[part=burner,facing=west,axis=z]", "setblock 0 64 0 " + link.formatted("up", 4), "setblock -1 63 -1 " + link.formatted("north", 4), "setblock 0 63 -1 " + link.formatted("north", 4),
                    "setblock -4 63 1 the_brine:blaze_prism[part=chamber,facing=north,axis=x]", "setblock -4 63 0 the_brine:blaze_prism[part=burner,facing=north,axis=x]", "setblock -4 64 1 " + link.formatted("up", 4), "setblock -3 63 0 " + link.formatted("east", 4));
            this.add("tether_links_near", 5, "tp @s 0.9 64.2 -2.6 20 18");
            this.add("tether_links_side", 5, "tp @s -1.6 64.4 -1.8 62 24");
            this.add("tether_links_up", 5, "tp @s 2.6 64.2 -2.6 -42 14");
        }
        // The ember in all of its places.
        if (has.test("link_tweaks")) {
            clean.run();
            // The stones first, or the links would fall off.
            List<String> stones = new ArrayList<>(List.of("tp @s 0.5 64.7 -3.6 0 16")), links = new ArrayList<>();
            int[] strengths = {15, 14, 11, 6, 1};
            for (int i = 0; i < 5; i++) {
                int far = 4 - i * 2;
                String look = (i % 2 == 0 ? ",linked=true,powered=true" : ",linked=true") + ",strength=" + strengths[i];
                stones.addAll(List.of("setblock %d 63 0 stone".formatted(far), "setblock %d 67 0 stone".formatted(far)));
                links.addAll(List.of("setblock %d 63 -1 the_brine:tether_link[facing=north%s]".formatted(far, look), "setblock %d 64 0 the_brine:tether_link[facing=up%s]".formatted(far, look), "setblock %d 66 0 the_brine:tether_link[facing=down%s]".formatted(far, look)));
            }
            this.add("link_tweaks_before", 5, nothing, stones.toArray(String[]::new));
            this.add("link_tweaks", 20, nothing, links.toArray(String[]::new));
        }
        // Somebody clicks it, and it takes the turret with a sigh and a burst of fire. Then it puts it back.
        if (has.test("tether_burst")) {
            clean.run();
            this.add("tether_burst_before", 30, level -> Glue.span(level, new net.minecraft.core.BlockPos(-1, 64, 0), new net.minecraft.core.BlockPos(0, 64, 0)), "tp @s 1.6 63.4 -2.9 24 18", "setblock 0 63 0 " + full.formatted("z", 4), "setblock 0 64 0 redstone_block", turret);
            this.series("tether_burst", 24, 1, Glue::click);
            this.add("tether_burst_after", 30, Glue::click);
        }
        if (has.test("tether_filter")) {
            clean.run();
            this.add(null, 5, level -> Glue.span(level, new net.minecraft.core.BlockPos(-1, 64, 0), new net.minecraft.core.BlockPos(0, 64, 0)), "gamemode creative", "setblock -3 64 -2 smooth_stone", "tp @s -2.5 65 -1.3 0 36.6", "setblock 0 63 0 " + full.formatted("z", 4), "setblock 0 64 0 redstone_block", turret,
                    "setblock -2 64 0 the_brine:blaze_prism[part=chamber,facing=west,axis=z]", "setblock -3 64 0 the_brine:blaze_prism[part=burner,facing=west,axis=z]", "setblock -3 65 0 " + link.formatted("up", 4));
            this.add(null, 65, Glue::click);
            this.add("tether_filter_rest", 5, nothing);
            this.add("tether_filter_open", 24, down);
            this.add("tether_filter_set", 15, last);
            this.add("tether_filter_lower", 15, "tp @s -2.5 65 -1.3 0 41.6", "item replace entity @s weapon.mainhand with sheep_spawn_egg");
            this.add(null, 3, down);
            this.add("tether_filter_egg", 20, up);
            this.add("tether_filter_away", 20, "clear @s", "gamemode spectator", "tp @s -1.4 64.6 -1.6 40 30");
        }
        if (has.test("tether_chase")) {
            clean.run();
            this.add(null, 5, level -> Glue.span(level, new net.minecraft.core.BlockPos(-1, 64, 0), new net.minecraft.core.BlockPos(0, 64, 0)), "gamemode creative", "tp @s 0.5 63 -2.2 0 25", "setblock 1 62 0 create:creative_motor[facing=up]{ScrollValue:64}", "setblock 1 63 0 create:cogwheel[axis=y]", "setblock 0 63 0 " + full.formatted("z", 4).replace("{Soul", "{Control:\"MANUAL\",Soul"), "setblock 0 64 0 redstone_block", turret,
                    "setblock -2 64 0 the_brine:blaze_prism[part=chamber,facing=west,axis=z]", "setblock -3 64 0 the_brine:blaze_prism[part=burner,facing=west,axis=z]", "setblock -3 65 0 " + link.formatted("up", 4), "setblock -1 63 0 lever[face=wall,facing=west,powered=true]");
            this.add(null, 125, Glue::click);
            this.add("tether_chase_before", 5, nothing);
            this.add(null, 3, down);
            this.add("tether_chase_taken", 10, up);
            this.add(null, 5, "fill -26 60 -4 -26 74 5 stone_bricks");
            this.add("tether_chase_aimed", 60, "tp @s 0.5 63 -2.2 85 -8");
            this.add(null, 2, level -> mc.execute(() -> mc.options.keyAttack.setDown(true)));
            this.add(null, 5, level -> mc.execute(() -> mc.options.keyAttack.setDown(false)));
            this.add(null, 1, level -> mc.execute(() -> net.minecraft.client.KeyMapping.click(mc.options.keyPickItem.getKey())));
            for (int i = 0; i < 24; i++) {
                int turn = i;
                this.add("tether_chase_%02d".formatted(i), 2, level -> mc.execute(() -> {
                    // The mouse goes around it, and in the end somebody presses a key.
                    if (turn > 2 && turn < 9) io.github.ashrielv.thebrine.client.metal.ShotCamera.turnsPlayer(60, 10);
                    DevTest.LOG.info("CHASE {} looks at {} from {}, the player looks {}, {}", turn, io.github.ashrielv.thebrine.client.metal.ShotCamera.isActive() ? io.github.ashrielv.thebrine.client.metal.ShotCamera.at(1) : null, mc.gameRenderer.getMainCamera().getPosition(), mc.player.getYRot(), mc.player.getXRot());
                }));
            }
            // Any key ends it, and that one does not open the menu.
            for (int key : new int[]{org.lwjgl.glfw.GLFW.GLFW_KEY_W, org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE, -1}) {
                Runnable[] look = {() -> DevTest.LOG.info("CHASE key {}: follows {}, screen {}", key, io.github.ashrielv.thebrine.client.metal.ShotCamera.isActive(), mc.screen)};
                this.add(null, 60, nothing);
                this.add(null, 2, level -> mc.execute(() -> mc.options.keyAttack.setDown(true)));
                this.add(null, 5, level -> mc.execute(() -> mc.options.keyAttack.setDown(false)));
                this.add(null, 4, level -> mc.execute(() -> net.minecraft.client.KeyMapping.click(mc.options.keyPickItem.getKey())));
                this.add(null, 1, level -> mc.execute(() -> {
                    look[0].run();
                    if (key > 0) mc.keyboardHandler.keyPress(mc.getWindow().getWindow(), key, 0, 1, 0);
                    else net.neoforged.neoforge.client.ClientHooks.onMouseButtonPre(2, 1, 0);
                }));
                this.add(null, 1, level -> mc.execute(() -> {
                    look[0].run();
                    if (key > 0) mc.keyboardHandler.keyPress(mc.getWindow().getWindow(), key, 0, 0, 0);
                }));
            }
            this.add(null, 5, "gamemode spectator");
        }
        if (has.test("tether_steer")) {
            clean.run();
            this.add(null, 5, level -> Glue.span(level, new net.minecraft.core.BlockPos(-1, 64, 0), new net.minecraft.core.BlockPos(0, 64, 0)), "gamemode creative", "tp @s 0.5 63 -2.2 0 25", "setblock 1 62 0 create:creative_motor[facing=up]{ScrollValue:64}", "setblock 1 63 0 create:cogwheel[axis=y]", "setblock 0 63 0 " + full.formatted("z", 4).replace("{Soul", "{Control:\"MANUAL\",Soul"), "setblock 0 64 0 redstone_block", turret,
                    "setblock -2 64 0 the_brine:blaze_prism[part=chamber,facing=west,axis=z]", "setblock -3 64 0 the_brine:blaze_prism[part=burner,facing=west,axis=z]", "setblock -3 65 0 " + link.formatted("up", 4), "setblock -1 63 0 lever[face=wall,facing=west,powered=true]");
            this.add(null, 125, Glue::click);
            this.add("tether_steer_before", 5, nothing);
            this.add(null, 3, down);
            this.add("tether_steer_taken", 10, up);
            this.series("tether_steer_low", 5, 6, nothing, "tp @s 0.5 63 -2.2 75 20");
            this.series("tether_steer_high", 5, 6, nothing, "tp @s 0.5 63 -2.2 100 -20");
            this.add(null, 2, level -> mc.execute(() -> mc.options.keyAttack.setDown(true)));
            this.series("tether_steer_fire", 10, 3, nothing);
            this.add("tether_steer_end", 40, level -> mc.execute(() -> mc.options.keyAttack.setDown(false)));
            this.add(null, 5, "gamemode spectator");
        }
        if (has.test("tether_click")) {
            clean.run();
            this.add(null, 5, level -> Glue.span(level, new net.minecraft.core.BlockPos(-1, 64, 0), new net.minecraft.core.BlockPos(0, 64, 0)), "gamemode creative", "tp @s 0.5 63 -2.2 0 25", "setblock 1 62 0 create:creative_motor[facing=up]{ScrollValue:64}", "setblock 1 63 0 create:cogwheel[axis=y]", "setblock 0 63 0 " + full.formatted("z", 4).replace("{Soul", "{Control:\"MANUAL\",Fire:\"NONE\",Soul"), "setblock 0 64 0 redstone_block", turret.replace("minecraft:blaze", "the_brine:silver_blaze"),
                    "setblock -2 64 0 the_brine:blaze_prism[part=chamber,facing=west,axis=z]", "setblock -3 64 0 the_brine:blaze_prism[part=burner,facing=west,axis=z]", "setblock -3 65 0 " + link.formatted("up", 4), "setblock -1 63 0 lever[face=wall,facing=west,powered=true]");
            this.add(null, 125, Glue::click);
            this.add("tether_click_before", 5, nothing);
            this.add(null, 3, down);
            this.add("tether_click_taken", 10, up);
            this.add("tether_click_ready", 100, "tp @s 0.5 63 -2.2 75 10");
            // The mouse button is down for two ticks.
            this.add(null, 2, level -> mc.execute(() -> {
                mc.options.keyAttack.setDown(true);
                net.minecraft.client.KeyMapping.click(mc.options.keyAttack.getKey());
            }));
            this.series("tether_click", 12, 1, level -> mc.execute(() -> mc.options.keyAttack.setDown(false)));
            // Too early for the next one.
            this.add(null, 2, level -> mc.execute(() -> {
                mc.options.keyAttack.setDown(true);
                net.minecraft.client.KeyMapping.click(mc.options.keyAttack.getKey());
            }));
            this.add("tether_click_loading", 4, level -> mc.execute(() -> mc.options.keyAttack.setDown(false)));
            this.add(null, 5, "gamemode spectator");
        }
        if (has.test("tether_items")) {
            clean.run();
            java.util.function.Consumer<ServerLevel> open = level -> net.minecraft.client.Minecraft.getInstance().execute(() -> net.minecraft.client.Minecraft.getInstance().setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(net.minecraft.client.Minecraft.getInstance().player)));
            this.add("tether_items_hand", 30, "gamemode survival", "tp @s 0.5 63 -3 0 10", "item replace entity @s hotbar.0 with the_brine:blaze_tether[the_brine:soul={id:\"the_brine:flicker\"}]", "item replace entity @s hotbar.1 with the_brine:blaze_tether", "item replace entity @s hotbar.2 with the_brine:tether_link", "item replace entity @s hotbar.3 with the_brine:tether_link[the_brine:tether=[I;1,2,3,4]]", "item replace entity @s hotbar.4 with create:redstone_link", "item replace entity @s hotbar.5 with the_brine:blaze_prism",
                    "summon item 1.5 63 0.5 {Age:-32768,PickupDelay:32767,Item:{id:\"the_brine:blaze_tether\",count:1,components:{\"the_brine:soul\":{id:\"the_brine:flicker\"}}}}", "summon item -0.5 63 0.5 {Age:-32768,PickupDelay:32767,Item:{id:\"the_brine:tether_link\",count:1}}");
            this.add("tether_items_link", 15, level -> net.minecraft.client.Minecraft.getInstance().execute(() -> net.minecraft.client.Minecraft.getInstance().player.getInventory().selected = 2));
            this.add("tether_items_open", 15, open);
            this.add(null, 5, level -> net.minecraft.client.Minecraft.getInstance().execute(() -> net.minecraft.client.Minecraft.getInstance().setScreen(null)), "clear @s", "gamemode spectator");
        }
    }

    /** Only ever loaded together with Create. */
    private static final class Glue {
        /** As if somebody had clicked the tether that is always there. */
        static void click(ServerLevel level) {
            click(level, new net.minecraft.core.BlockPos(0, 63, 0));
        }

        static void click(ServerLevel level, net.minecraft.core.BlockPos pos) {
            var tether = (io.github.ashrielv.thebrine.compat.tether.HolderEntity) level.getBlockEntity(pos);
            if (!tether.click(false)) tether.click(true);
        }

        static void clear(ServerLevel level) {
            var container = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(level);
            java.util.List.copyOf(container.getAllSubLevels()).forEach(ship -> container.removeSubLevel(ship, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED));
        }

        static void span(ServerLevel level, net.minecraft.core.BlockPos from, net.minecraft.core.BlockPos to) {
            level.addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(level, com.simibubi.create.content.contraptions.glue.SuperGlueEntity.span(from, to)));
        }
    }

    /** With Create, Embers and Jade in the mods folder: what blazes do in their pylons. */
    private void planWork(java.util.function.Predicate<String> has) {
        Runnable clean = () -> {
            this.wipe();
            this.add(null, 4, "fill -16 63 -16 16 70 16 air", "fill -16 71 -16 16 80 16 air", "fill -16 62 -16 16 62 16 smooth_stone", "setblock 0 62 0 redstone_block", "setblock 40 63 2 air", "setblock -20 63 2 air", "effect clear @s", "clear @s", "time set 5000", "gamemode spectator");
        };
        java.util.function.BiFunction<String, Integer, String> pylon = (metal, fuel) -> "the_brine:blaze_pylon[occupied=true,open=false]{Soul:{id:\"%s\"},Tank:{Fluid:{id:\"%s\",amount:%d}}}"
                .formatted(metal.isEmpty() ? "minecraft:blaze" : "the_brine:" + metal + "_blaze", metal.isEmpty() ? "minecraft:lava" : "embers:molten_" + metal, Math.max(fuel, 1)).replace(fuel == 0 ? ",Tank:{Fluid:{id:\"" + (metal.isEmpty() ? "minecraft:lava" : "embers:molten_" + metal) + "\",amount:1}}" : "none", "");
        String foe = "summon husk %s 63 %s {NoAI:1b,Silent:1b,Rotation:[%sf,0f],Health:900f,attributes:[{id:\"minecraft:generic.max_health\",base:900}]}";
        java.util.function.Consumer<ServerLevel> nothing = level -> {
        };
        // Cages that lean over blocks and over each other.
        if (has.test("work_cage")) {
            clean.run();
            this.add("work_cage", 40, nothing, "setblock 3 62 0 redstone_block", "setblock -1 62 0 redstone_block", "tp @s 0.5 65.4 -4.4 0 28", "setblock 3 63 0 " + pylon.apply("", 0).replace("open=false", "open=true").replace("{Soul", "{KeepOpen:1b,Soul"), "setblock 2 63 0 polished_andesite", "setblock 4 63 0 polished_andesite", "setblock 3 63 1 polished_andesite",
                    "setblock 0 63 0 " + pylon.apply("", 0).replace("open=false", "open=true").replace("{Soul", "{KeepOpen:1b,Soul"), "setblock -1 63 0 " + pylon.apply("", 0).replace("open=false", "open=true,facing=south").replace("{Soul", "{KeepOpen:1b,Soul"), "setblock -4 63 0 " + pylon.apply("", 0), "setblock -5 63 0 polished_andesite", "setblock -3 63 0 polished_andesite", "setblock -4 64 0 polished_andesite");
            this.series("work_cage_open", 4, 1, nothing, "tp @s 2.2 64.4 -2.6 -30 12");
            this.series("work_cage_two", 4, 1, nothing, "tp @s 0 64.6 -2.8 0 18");
            this.series("work_cage_shut", 4, 1, nothing, "tp @s -2.4 64.6 -2.6 30 16");
        }
        if (has.test("work_row")) {
            clean.run();
            List<String> who = List.of("nickel", "platinum", "lead", "copper", ""), blocks = new ArrayList<>(List.of("tp @s 0.5 63.6 -3.6 0 12", "fill -4 62 0 4 62 0 redstone_block"));
            for (int i = 0; i < 5; i++) blocks.add("setblock %d 63 0 ".formatted(4 - i * 2) + pylon.apply(who.get(i), 0));
            this.add("work_row_shut", 40, blocks.toArray(String[]::new));
            for (int i = 0; i < 5; i++) blocks.set(i + 2, "setblock %d 63 0 ".formatted(4 - i * 2) + pylon.apply(who.get(i), 1000));
            blocks.add(1, "fill -6 63 0 6 63 0 air");
            this.add("work_row_fueled", 50, blocks.toArray(String[]::new));
            this.add("work_row_near", 5, "tp @s 3 62.9 -2 0 12");
            this.add("work_row_side", 5, "tp @s -5 64 -2.4 -50 22");
            this.add("work_row_night", 10, "time set 18000", "tp @s 0.5 63.6 -3.6 0 12");
        }
        // What a blaze does in a prism: one on the ground, and one on a wall that shoots to the left.
        String half = "setblock %d %d 0 the_brine:blaze_prism[part=%s,facing=%s,axis=%s]";
        java.util.function.BiFunction<String, Integer, List<String>> prismStands = (metal, fuel) -> new ArrayList<>(List.of("fill 0 63 0 0 65 1 air", half.formatted(0, 64, "chamber", "up", "x"), half.formatted(0, 65, "burner", "up", "x"), "setblock 0 63 0 " + pylon.apply(metal, fuel)));
        java.util.function.BiFunction<String, Integer, List<String>> prismHangs = (metal, fuel) -> new ArrayList<>(List.of("fill 5 64 0 7 64 1 air", "fill 8 63 0 8 65 0 smooth_stone", half.formatted(6, 64, "chamber", "west", "z"), half.formatted(5, 64, "burner", "west", "z"), "setblock 8 64 0 redstone_block",
                "setblock 7 64 0 " + pylon.apply(metal, fuel).replace("blaze_pylon[", "blaze_pylon[face=wall,facing=west,")));
        String prismSignal = "setblock 0 65 1 redstone_block", prismSide = "setblock 5 65 0 redstone_block", prismNear = "tp @s -1.7 64.3 -2.7 -35 14";
        // Over the open sea, behind colored glass, half in the water, and deep in it: light has to be in front of what is behind it, and behind what is in front of it.
        for (String look : List.of("sea", "sea_best")) {
            if (!has.test(look)) continue;
            clean.run();
            var graphics = look.equals("sea") ? net.minecraft.client.GraphicsStatus.FANCY : net.minecraft.client.GraphicsStatus.FABULOUS;
            java.util.function.IntFunction<List<String>> row = y -> {
                List<String> blocks = new ArrayList<>(List.of("time set 6000"));
                String[] who = {"mithril", "silver", "ember"};
                for (int i = 0; i < 3; i++) {
                    int x = 4 - i * 4;
                    if (i < 2) blocks.addAll(List.of("setblock %d %d -40 the_brine:blaze_prism[part=chamber,facing=up,axis=x]".formatted(x, y + 1), "setblock %d %d -40 the_brine:blaze_prism[part=burner,facing=up,axis=x]".formatted(x, y + 2)));
                    blocks.add("setblock %d %d -40 ".formatted(x, y) + pylon.apply(i < 2 ? who[i] : "gold", 1000));
                    blocks.add("setblock %d %d -40 redstone_block".formatted(x, y - 1));
                }
                return blocks;
            };
            this.add(null, 5, level -> MC.execute(() -> {
                MC.options.graphicsMode().set(graphics);
                MC.levelRenderer.allChanged();
            }), "tp @s 0.5 70 -46 0 45", "fill -8 63 -44 8 72 -36 air");
            List<String> all = row.apply(64);
            all.addAll(List.of("summon the_brine:electrum_flicker 2.5 64 -38 {NoAI:1b,NoGravity:1b,Rotation:[180f,0f]}", "summon the_brine:uranium_blaze -1.5 64 -38 {NoAI:1b,NoGravity:1b,Rotation:[180f,0f]}", "summon the_brine:kindle -6 64.5 -38 {NoAI:1b,NoGravity:1b,Rotation:[180f,0f]}"));
            this.add(null, 260, all.toArray(String[]::new));
            this.add(look + "_above", 10);
            this.add(look + "_steep", 10, "tp @s 0.5 74 -43 0 72");
            this.add(look + "_low", 10, "tp @s 0.5 62.2 -46 0 -14");
            this.series(look + "_arcs", 10, 2, level -> {
                var way = new org.joml.Vector3f(-9, 1, 0);
                for (var player : level.players()) {
                    level.sendParticles(player, new io.github.ashrielv.thebrine.metal.Arc(way, 3, 12, 4), true, 5, 67, -39, 1, 0, 0, 0, 0);
                    for (var metal : List.of(io.github.ashrielv.thebrine.metal.Metal.MITHRIL, io.github.ashrielv.thebrine.metal.Metal.ELECTRUM))
                        level.sendParticles(player, new io.github.ashrielv.thebrine.metal.Flourish(metal, way, 1.5F, 24), true, 5, metal == io.github.ashrielv.thebrine.metal.Metal.MITHRIL ? 64 : 69, -37, 1, 0, 0, 0, 0);
                }
            }, "tp @s 0.5 70 -46 0 45");
            this.add(null, 5, "fill -8 63 -43 0 72 -43 blue_stained_glass", "tp @s 0.5 67 -48 0 14");
            this.add(look + "_glass", 10);
            this.wipe();
            this.add(null, 5, "fill -8 63 -44 8 72 -36 air", "tp @s 0.5 67 -46 0 32");
            for (int y : new int[]{61, 56}) {
                List<String> low = row.apply(y);
                low.addAll(0, List.of("fill -8 53 -44 8 62 -36 water"));
                this.add(null, 260, low.toArray(String[]::new));
                this.add(look + (y == 61 ? "_half" : "_deep"), 10);
                this.add(look + (y == 61 ? "_half" : "_deep") + "_steep", 10, "tp @s 0.5 70 -43.5 0 72");
                this.add(look + (y == 61 ? "_half" : "_deep") + "_dive", 10, "tp @s 0.5 56 -46 0 " + (y == 61 ? -30 : 4));
                this.add(null, 5, "fill -8 53 -44 8 62 -36 water", "fill -8 63 -44 8 72 -36 air", "tp @s 0.5 67 -46 0 32");
            }
            this.add(null, 5, level -> MC.execute(() -> {
                MC.options.graphicsMode().set(net.minecraft.client.GraphicsStatus.FANCY);
                MC.levelRenderer.allChanged();
            }));
        }
        // From close up: what is behind the glass.
        for (String[] shot : new String[][]{{"prism_near_iron", "iron", "400"}, {"prism_near_silver", "silver", "200"}}) {
            if (!has.test(shot[0])) continue;
            clean.run();
            this.add(null, 80, Stream.concat(Stream.of("tp @s -0.9 64.4 -1.5 -35 10"), prismStands.apply(shot[1], 1000).stream()).toArray(String[]::new));
            for (int i = 1; i < 5; i++) this.add(shot[0] + "_" + i, Integer.parseInt(shot[2]) / 4, nothing);
            this.series(shot[0] + "_shot", 40, 1, nothing, prismSignal);
        }
        if (has.test("prism_near_copper")) {
            clean.run();
            for (int i = 0; i < 4; i++) {
                List<String> blocks = new ArrayList<>(List.of("tp @s -0.9 64.4 -1.5 -35 10"));
                blocks.addAll(prismStands.apply("copper", 0));
                blocks.set(2, blocks.get(2) + "{Tank:{Fluid:{id:\"%s\",amount:%d}}}".formatted(i == 3 ? "embers:molten_gold" : i == 2 ? "lava" : "water", 27000 / (4 - i)));
                this.add("prism_near_copper_" + i, i == 0 ? 90 : 60, blocks.toArray(String[]::new));
            }
        }
        // How it recovers after a dash, as if that had just been.
        for (int fuel = 0; fuel <= 1000; fuel += 1000) {
            String name = fuel == 0 ? "prism_rest" : "prism_rests";
            if (!has.test(name)) continue;
            clean.run();
            List<String> blocks = prismStands.apply("mithril", fuel);
            blocks.set(blocks.size() - 1, blocks.getLast().replaceFirst("\\}$", ",Power:{Rest:180,Long:110}}"));
            this.add(null, 80, Stream.concat(Stream.of("tp @s -1.9 65.4 -2.6 -38 14"), blocks.stream()).toArray(String[]::new));
            this.series(name, 130, 1, nothing);
        }
        for (int fuel = 0; fuel <= 1000; fuel += 1000) {
            String name = fuel == 0 ? "prism_loaded" : "prism_full";
            if (!has.test(name)) continue;
            clean.run();
            this.add(null, fuel == 0 ? 125 : 235, Stream.concat(Stream.of("tp @s -2.6 66 -3.6 -36 2"), prismStands.apply("silver", fuel).stream()).toArray(String[]::new));
            this.series(name, 70, 1, nothing);
        }
        if (has.test("prism_levers")) {
            clean.run();
            this.add(null, 80, Stream.concat(Stream.of("tp @s -1.9 65.9 -2.4 -38 20"), prismStands.apply("iron", 0).stream()).toArray(String[]::new));
            this.add("prism_levers_upright", 10, "setblock -1 65 0 lever[face=wall,facing=west]", "setblock 0 65 -1 stone_button[face=wall,facing=north]");
            this.add(null, 5, "setblock -1 65 0 air", "setblock 0 65 -1 air");
            this.add("prism_levers_torch", 10, "setblock -1 65 0 redstone_wall_torch[facing=west]", "setblock 0 65 -1 lever[face=wall,facing=north,powered=true]");
            clean.run();
            this.add(null, 80, Stream.concat(Stream.of("tp @s 3.4 64.9 -2.6 -30 14", "setblock 5 65 0 air"), prismHangs.apply("iron", 0).stream()).toArray(String[]::new));
            this.add("prism_levers_lying", 10, "setblock 5 65 0 lever[face=floor,facing=north]", "setblock 5 64 -1 lever[face=wall,facing=north]", "setblock 5 63 0 lever[face=ceiling,facing=north]");
            this.add(null, 5, "setblock 5 65 0 air", "setblock 5 64 -1 air", "setblock 5 63 0 air");
        }
        if (has.test("prism_climb")) {
            clean.run();
            this.series("prism_climb", 84, 1, nothing, Stream.concat(Stream.of(prismNear), prismStands.apply("iron", 0).stream()).toArray(String[]::new));
            this.series("prism_drop", 70, 1, nothing, "setblock 0 62 0 stone");
        }
        for (String metal : List.of("iron", "gold", "copper", "lead", "silver", "tin")) if (has.test("prism_look_" + metal)) {
            clean.run();
            this.add("prism_empty", 20, prismNear, half.formatted(0, 64, "chamber", "up", "x"), half.formatted(0, 65, "burner", "up", "x"), "setblock 0 63 0 the_brine:blaze_pylon");
            this.add("prism_look_" + metal, 100, prismStands.apply(metal, 1000).toArray(String[]::new));
            this.add("prism_look_" + metal + "_night", 20, "time set 18000");
        }
        for (String[] shot : new String[][]{{"prism_jet", "iron", "0", "50"}, {"prism_burst", "iron", "1000", "50"}, {"prism_spear", "silver", "0", "110"}, {"prism_moon", "silver", "1000", "40"}, {"prism_forge", "lead", "0", "70"}, {"prism_pins", "lead", "1000", "50"}}) {
            if (!has.test(shot[0])) continue;
            clean.run();
            boolean fueled = !shot[2].equals("0");
            this.add(null, 80, Stream.concat(Stream.of("tp @s 1.5 65.4 -7 0 10", "fill -9 63 -1 -9 67 1 stone_bricks", "setblock 5 65 0 air"), prismHangs.apply(shot[1], Integer.parseInt(shot[2])).stream()).toArray(String[]::new));
            if (fueled && !shot[0].equals("prism_pins")) this.add(shot[0] + "_glow", shot[1].equals("iron") ? 400 : 200, nothing);
            this.series(shot[0], Integer.parseInt(shot[3]), 1, nothing, prismSide, foe.formatted("-2.5", "0.5", "270").replace(" 63 ", " 64 "), "setblock -3 63 0 stone_bricks");
        }
        for (String[] shot : new String[][]{{"prism_gold", "0", "tp @s -2.2 65.6 -4.6 -28 6"}, {"prism_golds", "1000", "tp @s -2.6 65.8 -6 -26 2"}}) {
            if (!has.test(shot[0])) continue;
            clean.run();
            this.add(null, 2, Stream.concat(Stream.of(shot[2], "setblock 0 62 0 stone"), prismStands.apply("gold", Integer.parseInt(shot[1])).stream()).toArray(String[]::new));
            this.add(null, 80, level -> {
                io.github.ashrielv.thebrine.pet.Pylon.at(level, new net.minecraft.core.BlockPos(0, 63, 0)).setPlacer(level.players().get(0).getUUID());
                level.setBlockAndUpdate(new net.minecraft.core.BlockPos(0, 62, 0), net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState());
            });
            this.series(shot[0], 60, 1, nothing, prismSignal);
        }
        for (String[] shot : new String[][]{{"prism_siphon", "0", "water"}, {"prism_siphons", "1000", "lava"}}) {
            if (!has.test(shot[0])) continue;
            clean.run();
            // A basin on the left, and the nozzle right above the edge of that.
            this.add(null, 80, Stream.concat(Stream.of("tp @s 0.5 66.6 -8.5 0 14", "fill -9 63 -3 -4 67 3 glass", "fill -8 63 -2 -4 67 2 " + shot[2]), prismHangs.apply("copper", Integer.parseInt(shot[1])).stream()).toArray(String[]::new));
            this.series(shot[0], 110, 1, nothing, prismSide);
            this.series(shot[0] + "_off", 40, 1, nothing, "setblock 5 65 0 air");
        }
        // Those of the second batch. The ones with an s at the end have fuel.
        for (String[] shot : new String[][]{{"prism_cry", "tin", "45", "1", "tp @s -4 68 -13 8 14"}, {"prism_drill", "platinum", "50", "1", "tp @s 1.5 67 -8.5 6 18"}, {"prism_ray", "uranium", "45", "200", "tp @s 0.5 67 -11 4 14"}, {"prism_gate", "electrum", "60", "20", "tp @s 1.5 66.4 -8 0 12"}}) {
            for (int fuel = 0; fuel <= 1000; fuel += 1000) {
                String name = shot[0] + (fuel == 0 ? "" : "s");
                if (!has.test(name)) continue;
                clean.run();
                boolean digs = shot[1].equals("platinum");
                this.add(null, 80, Stream.concat(Stream.of(shot[4], digs ? "fill -10 63 -5 -3 68 5 stone" : "fill -11 63 -3 -10 68 3 stone_bricks", "setblock 5 65 0 air"), prismHangs.apply(shot[1], fuel).stream()).toArray(String[]::new));
                this.series(name + "_wait", 10, Math.max(Integer.parseInt(shot[3]) / 10, 1), nothing);
                this.series(name, Integer.parseInt(shot[2]), 1, nothing, Stream.concat(Stream.of(prismSide, "summon pig 3.5 63 0.5 {NoAI:1b,Silent:1b,Rotation:[270f,0f]}"),
                        // Some more who turn to smoke.
                        shot[1].equals("uranium") ? Stream.of("summon cow 0.5 63 3 {NoAI:1b,Silent:1b,Rotation:[200f,0f]}", "summon sheep 1 63 -2.5 {NoAI:1b,Silent:1b,Rotation:[160f,0f]}", "summon husk -1.5 63 0.5 {NoAI:1b,Silent:1b,Rotation:[270f,0f]}") : Stream.of()).toArray(String[]::new));
            }
        }
        for (String[] shot : new String[][]{{"prism_tether", "nickel", "0"}, {"prism_tethers", "nickel", "1000"}, {"prism_charges", "", "0"}, {"prism_fireball", "", "1000"}, {"prism_lift", "zinc", "0"}, {"prism_lifts", "zinc", "1000"}}) {
            if (!has.test(shot[0])) continue;
            clean.run();
            boolean lifts = shot[1].equals("zinc");
            this.add(null, 80, Stream.concat(Stream.of("tp @s 1 67.4 -9.5 6 20", "setblock 5 65 0 air", lifts ? "fill 3 63 3 3 64 3 create:zinc_block" : "fill -7 63 -4 -7 69 4 stone_bricks"), prismHangs.apply(shot[1], Integer.parseInt(shot[2])).stream()).toArray(String[]::new));
            this.series(shot[0], lifts ? 70 : 45, 1, nothing, prismSide, lifts ? "summon cow -1.5 63 0.5 {Silent:1b,Rotation:[90f,0f]}" : "time set noon");
        }
        // A spear that cannot get any stronger.
        if (has.test("prism_full")) {
            clean.run();
            this.add(null, 170, Stream.concat(Stream.of("tp @s 3.2 65.4 -3.4 0 34"), prismHangs.apply("silver", 1000).stream()).toArray(String[]::new));
            this.series("prism_full", 60, 4, nothing);
        }
        // An invar one: from afar, from close up, and with a tank, and its window.
        for (String[] shot : new String[][]{{"prism_etch", "0", "tp @s 1 67.4 -9.5 6 20"}, {"prism_etch_near", "0", "tp @s 4.2 64 -2.6 52 14"}, {"prism_etch_tank", "1000", "tp @s 0.5 67.2 -8.5 -10 22"}, {"prism_etch_well", "1000", "tp @s 4.1 63.4 -5 -38 8"}}) {
            if (!has.test(shot[0])) continue;
            clean.run();
            boolean fueled = !shot[1].equals("0");
            this.add(null, 20, Stream.concat(Stream.of(shot[2], "setblock 5 65 0 air", "setblock 1 63 0 smooth_stone", "setblock 1 64 0 " + (fueled ? "barrel[facing=east]" : "chest[facing=east]"), fueled ? "fill 6 63 -2 6 64 -2 create:fluid_tank" : "time set noon"), prismHangs.apply("invar", Integer.parseInt(shot[1])).stream()).toArray(String[]::new));
            this.add(null, 100, level -> Etching.prepare(level, fueled));
            this.series(shot[0], 64, 1, nothing, prismSide);
        }
        // What all of them sound like. The numbers: fuel, how long it waits, and how long the signal stays.
        boolean allHeard = has.test("prism_heard");
        if (allHeard || Stream.of("zinc", "brass", "bronze").anyMatch(metal -> has.test("prism_heard_" + metal))) {
            clean.run();
            this.add(null, 20, level -> turnOn(net.minecraft.sounds.SoundSource.BLOCKS));
            for (String[] one : new String[][]{{"iron", "1000", "100", "20"}, {"lead", "0", "0", "70"}, {"silver", "0", "90", "20"}, {"copper", "0", "0", "100"}, {"zinc", "0", "0", "100"}, {"electrum", "0", "0", "40"}, {"dawnstone", "0", "0", "100"}, {"platinum", "0", "0", "100"},
                    {"nickel", "0", "0", "100"}, {"uranium", "0", "60", "30"}, {"brass", "0", "0", "100"}, {"bronze", "0", "0", "70"}}) {
                if (!allHeard && !has.test("prism_heard_" + one[0])) continue;
                List<String> blocks = new ArrayList<>(List.of("difficulty easy", "tp @s 1 67.4 -9.5 6 20", "setblock 5 65 0 air", "fill -11 63 -4 4 69 4 air", "kill @e[type=!player]"));
                if (one[0].equals("copper")) blocks.addAll(List.of("fill -9 63 -3 -4 67 3 glass", "fill -8 63 -2 -4 67 2 water"));
                else if (one[0].equals("zinc")) blocks.add("fill 3 63 3 3 64 3 create:zinc_block");
                else if (!List.of("brass", "bronze").contains(one[0])) blocks.add("fill -7 63 -4 -7 69 4 stone_bricks");
                blocks.addAll(prismHangs.apply(one[0], Integer.parseInt(one[1])));
                this.add(null, 5, mark(one[0] + " goes up"), blocks.toArray(String[]::new));
                // An aura is for the friends of somebody.
                this.add(null, 90 + Integer.parseInt(one[2]), level -> io.github.ashrielv.thebrine.pet.Pylon.at(level, new net.minecraft.core.BlockPos(7, 64, 0)).setPlacer(level.players().getFirst().getUUID()));
                String more = switch (one[0]) {
                    case "zinc" -> "summon cow -1.5 63 0.5 {Silent:1b,Rotation:[90f,0f]}";
                    case "electrum" -> "summon pig 3.5 63 0.5 {NoAI:1b,Silent:1b}";
                    case "brass", "bronze" -> "tp @s 2.5 63 0.5 -90 0";
                    default -> "time set noon";
                };
                // Nobody calls skeletons for a spectator.
                if (one[0].equals("bronze")) this.add(null, 2, "gamemode creative");
                this.add(null, Integer.parseInt(one[3]), mark(one[0] + " on"), prismSide, more);
                this.add(null, 45, mark(one[0] + " off"), "setblock 5 65 0 air");
            }
            // Gone in the middle of it.
            if (allHeard) this.add(null, 95, mark("dawnstone goes up"), Stream.concat(Stream.of("tp @s 1 67.4 -9.5 6 20"), prismHangs.apply("dawnstone", 0).stream()).toArray(String[]::new));
            if (allHeard) this.add(null, 40, mark("dawnstone on"), prismSide);
            if (allHeard) this.add(null, 40, mark("dawnstone broken"), "setblock 7 64 0 air");
            this.add(null, 5, level -> MC.execute(() -> MC.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(0.0)));
        }
        // What comes out of a silver rune, with somebody on it.
        if (has.test("silver_spire")) {
            clean.run();
            this.add(null, 20, "tp @s 0.5 63.6 -4.2 0 0", "time set noon", "setblock 5 65 0 air");
            this.add(null, 14, level -> {
                var pig = net.minecraft.world.entity.EntityType.PIG.create(level);
                pig.moveTo(2.5, 63, 2.5, 180, 0);
                pig.setNoAi(true);
                level.addFreshEntity(pig);
                try {
                    var type = io.github.ashrielv.thebrine.metal.RuneBurst.class;
                    var make = java.util.Arrays.stream(type.getDeclaredConstructors()).filter(one -> one.getParameterCount() == 7).findFirst().orElseThrow();
                    make.setAccessible(true);
                    level.addFreshEntity((net.minecraft.world.entity.Entity) make.newInstance(level, new net.minecraft.core.BlockPos(0, 63, 2), net.minecraft.core.Direction.UP, 1, io.github.ashrielv.thebrine.metal.Metal.SILVER, pig, null));
                } catch (ReflectiveOperationException e) {
                    DevTest.LOG.error("No spire", e);
                }
            });
            this.series("silver_spire", 26, 1, nothing);
        }
        if (has.test("silver_shapes")) {
            clean.run();
            this.add(null, 60, Stream.concat(Stream.of("tp @s 3 64 -3.2 8 4", "setblock 5 65 0 air", "time set noon"), prismHangs.apply("silver", 0).stream()).toArray(String[]::new));
            this.add("silver_shapes_loaded", 60, nothing);
            this.add("silver_shapes_ready", 2, nothing);
            this.series("silver_shapes_shot", 8, 1, nothing, prismSide);
            // Spikes as they fly, but these stay where they are.
            this.add(null, 5, "kill @e[type=item]", "fill 5 64 0 8 65 0 air", "tp @s 0.5 63.2 -2.2 0 0");
            this.add("silver_shapes_spikes", 2, level -> {
                for (int i = 0; i < 3; i++) {
                    var spike = (i == 1 ? io.github.ashrielv.thebrine.Content.SILVER_SPEAR : io.github.ashrielv.thebrine.Content.SILVER_SPIKE).get().create(level);
                    spike.setNoGravity(true);
                    spike.moveTo(1.6 - i * 1.2, 64.2 + i * 0.5, 0.5 + (i == 1 ? 1.5 : 0), 90, i * 20 - 20);
                    spike.setDeltaMovement(net.minecraft.world.phys.Vec3.directionFromRotation(20 - i * 20, 90).scale(0.02));
                    level.addFreshEntity(spike);
                }
            });
            this.add("silver_shapes_spikes_later", 4, nothing);
            this.add("silver_shapes_behind", 4, "tp @s 4.4 63.9 0.9 90 6");
        }
        if (has.test("prism_window")) {
            clean.run();
            this.add(null, 20, Stream.concat(Stream.of("gamemode creative", "effect give @s levitation 1 0", "tp @s 4.5 63 -3 -30 10", "setblock 5 65 0 air", "give @s create:filter", "give @s iron_block 3"), prismHangs.apply("invar", 1000).stream()).toArray(String[]::new));
            for (Etching.Step step : Etching.STEPS) this.add("prism_window_" + step.name(), 25, step::act);
            this.add(null, 5, level -> MC.execute(() -> MC.setScreen(null)), "gamemode spectator", "clear @s");
        }
        if (has.test("prism_notes_rest")) {
            for (String metal : List.of("electrum", "mithril")) {
                clean.run();
                List<String> blocks = prismHangs.apply(metal, 1000);
                blocks.set(blocks.size() - 1, blocks.getLast().replaceFirst("\\}$", ",Power:{Rest:180,Long:150}}"));
                this.add(null, 20, Stream.concat(Stream.of("item replace entity @s armor.head with create:goggles", "gamemode creative", "tp @s 6.5 63 -2.6 0 3", "setblock 5 65 0 air"), blocks.stream()).toArray(String[]::new));
                this.add("prism_notes_rest_" + metal, 80, nothing);
                this.add("prism_notes_ready_" + metal, 140, nothing);
            }
            this.add(null, 5, "gamemode spectator", "clear @s");
        }
        if (has.test("prism_notes")) {
            clean.run();
            this.add(null, 20, Stream.concat(Stream.of("item replace entity @s armor.head with create:goggles", "gamemode creative", "tp @s 6.5 63 -2.6 0 3", "setblock 5 65 0 air", "setblock 1 63 0 smooth_stone", "setblock 1 64 0 barrel[facing=east]", "setblock 3 64 0 glass"), prismHangs.apply("invar", 0).stream()).toArray(String[]::new));
            this.add("prism_notes_empty", 40, nothing);
            this.add("prism_notes_blocked", 40, level -> Etching.lack(level));
            this.add("prism_notes_waiting", 40, nothing, "setblock 3 64 0 air");
            this.add("prism_notes_ready", 40, level -> Etching.prepare(level, false));
            this.add("prism_notes_strange", 40, level -> Etching.power(level).setFilter(new ItemStack(net.minecraft.world.item.Items.GOLD_BLOCK)));
            this.add(null, 5, "gamemode spectator", "clear @s");
        }
        for (int fuel = 0; fuel <= 1000; fuel += 1000) {
            String name = fuel == 0 ? "prism_beam" : "prism_beams";
            if (!has.test(name)) continue;
            clean.run();
            this.add(null, 80, Stream.concat(Stream.concat(Stream.of("tp @s -4 68 -13 8 14", "setblock -13 64 0 obsidian", "setblock -12 64 0 embers:ember_receiver[facing=east]", "setblock 5 65 0 air"), fuel == 0 ? Stream.of() : Stream.of("fill -5 63 -4 -4 68 4 stone_bricks")), prismHangs.apply("dawnstone", fuel).stream()).toArray(String[]::new));
            this.series(name, 40, 1, nothing, prismSide, "summon pig 0.5 63 0.5 {NoAI:1b,Silent:1b,Rotation:[270f,0f],Health:1000f,attributes:[{id:\"generic.max_health\",base:1000}]}");
        }
        for (String[] shot : new String[][]{{"prism_souls", "bronze"}, {"prism_chime", "brass"}}) for (int fuel = 0; fuel <= 1000; fuel += 1000) {
            String name = shot[0] + (fuel == 0 ? "" : "s");
            if (!has.test(name)) continue;
            clean.run();
            this.add(null, 2, Stream.concat(Stream.of(fuel == 0 ? "tp @s -2.2 65.6 -4.6 -28 6" : "tp @s -2.6 65.8 -6 -26 2", "setblock 0 62 0 stone"), prismStands.apply(shot[1], fuel).stream()).toArray(String[]::new));
            this.add(null, 80, level -> {
                io.github.ashrielv.thebrine.pet.Pylon.at(level, new net.minecraft.core.BlockPos(0, 63, 0)).setPlacer(level.players().get(0).getUUID());
                level.setBlockAndUpdate(new net.minecraft.core.BlockPos(0, 62, 0), net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState());
            });
            this.series(name, 60, 1, nothing, prismSignal);
        }
        for (String[] shot : new String[][]{{"prism_wind", "0", "0"}, {"prism_winds", "1000", "0"}, {"prism_blast", "1000", "16"}}) {
            if (!has.test(shot[0])) continue;
            clean.run();
            boolean hot = !shot[2].equals("0");
            this.add(null, 80, Stream.concat(Stream.of("tp @s -1.5 67 -9 8 16", "setblock 5 65 0 air", "fill -14 63 0 -14 66 0 stone_bricks", hot ? "setblock 1 64 0 air" : "setblock 1 64 0 water_cauldron[level=3]"), prismHangs.apply("aluminum", Integer.parseInt(shot[1])).stream()).toArray(String[]::new));
            this.series(shot[0], 50, 1, level -> {
                if (hot && level.getBlockEntity(new net.minecraft.core.BlockPos(6, 64, 0)) instanceof io.github.ashrielv.thebrine.prism.PrismEntity chamber) chamber.store().add(new ItemStack(net.minecraft.world.item.Items.BLAZE_POWDER, 16));
            }, prismSide, "summon pig 0.5 63 0.5 {Silent:1b}");
        }
        for (int fuel = 0; fuel <= 1000; fuel += 1000) {
            String name = fuel == 0 ? "prism_wall" : "prism_walls";
            if (!has.test(name)) continue;
            clean.run();
            this.add(null, 80, Stream.concat(Stream.of("tp @s 3.5 68 -13 12 12", "setblock 5 65 0 air"), prismHangs.apply("constantan", fuel).stream()).toArray(String[]::new));
            this.series(name, 40, 1, nothing, "setblock 5 65 0 light_weighted_pressure_plate[power=5]");
            this.series(name + "_far", 40, 1, nothing, "setblock 5 65 0 light_weighted_pressure_plate[power=9]");
            this.series(name + "_hit", 40, 1, nothing, "summon arrow -12 66 1.5 {Motion:[2.5,0.1,0.0]}", "summon arrow -12 65 -1.5 {Motion:[2.5,0.1,0.0]}");
        }
        if (has.test("lit_row")) {
            clean.run();
            List<String> blocks = new ArrayList<>(List.of("tp @s 0.5 63.9 -3.9 0 14", "fill -6 62 0 6 62 0 smooth_stone"));
            for (int i = 0; i < 4; i++) blocks.add("setblock %d 63 0 the_brine:%s[open=%s]".formatted(3 - i * 2, i < 2 ? "lit_blaze_pylon" : "soul_lit_blaze_pylon", i % 2 == 0));
            this.add(null, 80, blocks.toArray(String[]::new));
            this.series("lit_row", 24, 2, nothing);
            this.add("lit_row_near", 20, "tp @s 2 63.4 -1.7 -10 12");
            this.add("lit_row_blue", 20, "tp @s -2 63.4 -1.7 10 12");
            this.add("lit_row_night", 40, "time set 18000", "tp @s 0.5 64.6 -3.6 0 24");
        }
        if (has.test("lit_sides")) {
            clean.run();
            this.add(null, 4, "fill -6 62 0 6 62 0 smooth_stone", "fill -6 66 0 6 66 0 smooth_stone", "fill -6 63 2 6 66 2 smooth_stone", "tp @s 0.5 63.6 -2.8 0 4");
            this.add("lit_sides", 80, "setblock 3 65 0 the_brine:lit_blaze_pylon[face=ceiling,open=true]", "setblock 1 65 0 the_brine:soul_lit_blaze_pylon[face=ceiling,open=false]", "setblock -1 64 1 the_brine:lit_blaze_pylon[face=wall,facing=north,open=true]", "setblock -3 64 1 the_brine:soul_lit_blaze_pylon[face=wall,facing=north,open=false]");
        }
        if (has.test("lit_pot")) {
            clean.run();
            this.add("lit_pot", 80, "fill -6 62 0 6 62 0 smooth_stone", "setblock 1 63 0 the_brine:lit_blaze_pylon[open=true]", "setblock -1 63 0 the_brine:soul_lit_blaze_pylon[open=false]", "setblock 1 64 0 farmersdelight:cooking_pot[support=tray]", "setblock -1 64 0 farmersdelight:cooking_pot[support=tray]", "tp @s 0.5 63.9 -3 0 14");
        }
        if (has.test("work_fuel")) {
            clean.run();
            this.add(null, 40, "setblock 0 63 0 " + pylon.apply("lead", 0), "tp @s 0.5 62.9 -1.7 0 12");
            this.series("work_fuel", 40, 1, nothing, "data merge block 0 63 0 {Tank:{Fluid:{id:\"embers:molten_lead\",amount:100}}}");
            this.series("work_fuel_end", 20, 1, nothing);
        }
        for (String[] turret : new String[][]{{"work_flash", "platinum", "", "tp @s -2.6 63.2 -4.4 -25 8", "5.5", "80"}, {"work_beam", "platinum", "x", "tp @s -2.6 63.2 -4.4 -25 8", "5.5", "160"}, {"work_beam_close", "platinum", "x", "tp @s -1.2 63.2 -2.2 -30 4", "5.5", "160"},
                {"work_whirl", "lead", "", "tp @s -2 64.4 -3 -33 32", "2.1", "90"}, {"work_rod", "lead", "x", "tp @s -1.8 63.2 -3 -28 4", "9.5", "100"}, {"work_charge", "", "", "tp @s -2 63.2 -3.4 -28 4", "9.5", "70"}, {"work_charges", "", "x", "tp @s 3.2 62.9 -1.1 59 -2", "9.5", "70"}, {"work_spike", "silver", "", "tp @s -2 63.2 -3.4 -28 4", "9.5", "70"}, {"work_spikes", "silver", "x", "tp @s 3.2 62.9 -1.1 59 -2", "9.5", "90"}}) {
            if (!has.test(turret[0])) continue;
            clean.run();
            this.add(null, 40, "setblock 0 63 0 " + pylon.apply(turret[1], turret[2].isEmpty() ? 0 : 1000), turret[3]);
            this.series(turret[0], Integer.parseInt(turret[5]), 1, nothing, foe.formatted(turret[4], "0.5", "90"));
        }
        for (String[] shot : new String[][]{{"work_iron", "0", "tp @s -1.6 63.9 -4.6 -20 12"}, {"work_irons", "1000", "tp @s 0.5 65.6 -7.6 0 20"}}) {
            if (!has.test(shot[0])) continue;
            clean.run();
            int[][] places = {{3, 63, 0}, {-3, 63, 1}, {4, 63, 3}, {-4, 63, 4}, {1, 63, 5}, {-2, 63, 6}, {3, 63, 6}, {5, 63, -1}, {-5, 63, -1}};
            List<String> blocks = new ArrayList<>(List.of(shot[2], "setblock 0 63 0 " + pylon.apply("iron", Integer.parseInt(shot[1]))));
            for (int i = 0; i < places.length; i++) blocks.add("setblock %s %s %s %s".formatted(places[i][0], places[i][1], places[i][2], i == 1 ? "create:blaze_burner[blaze=kindled]" : (i % 3 == 0 ? "furnace" : i % 3 == 1 ? "blast_furnace" : "smoker") + "[lit=true]"));
            this.add(null, 40, blocks.toArray(String[]::new));
            this.series(shot[0], 90, 1, level -> Work.shoot(level, 0, places));
        }
        for (String scene : List.of("work_dawnstone", "work_dawnstones")) {
            if (!has.test(scene)) continue;
            clean.run();
            boolean strong = scene.endsWith("s");
            int[][] places = {{5, 63, 2}, {-5, 63, 3}, {1, 63, 7}, {-2, 64, 6}};
            List<String> blocks = new ArrayList<>(List.of("tp @s -1.6 64.4 -4.8 -18 8", "setblock -2 63 6 smooth_stone", "setblock 0 62 0 stone", "setblock 0 63 0 " + pylon.apply("dawnstone", strong ? 1000 : 0)));
            for (int[] at : places) blocks.add("setblock %d %d %d embers:ember_receiver[facing=up]".formatted(at[0], at[1], at[2]));
            this.add(null, 30, blocks.toArray(String[]::new));
            this.add(null, 10, level -> Work.shoot(level, 0, places));
            this.series(scene, 50, 1, level -> Work.load(level, 24000), "setblock 0 62 0 redstone_block");
        }
        for (String scene : List.of("work_brass", "work_brasses")) {
            if (!has.test(scene)) continue;
            clean.run();
            this.add(null, 40, "tp @s -0.9 65 -2.6 -18 24", "setblock 0 62 0 stone", "setblock 0 63 0 " + pylon.apply("brass", scene.endsWith("es") ? 1000 : 0));
            this.series(scene, 60, 2, level -> Work.play(level, scene.endsWith("es") ? net.minecraft.world.item.Items.MUSIC_DISC_CREATOR : net.minecraft.world.item.Items.MUSIC_DISC_CAT), "setblock 0 62 0 redstone_block");
            this.series(scene + "_off", 20, 2, nothing, "setblock 0 62 0 stone");
        }
        for (String scene : List.of("work_wind", "work_winds")) {
            if (!has.test(scene)) continue;
            clean.run();
            this.add(null, 40, "tp @s -1.6 64.6 -3.4 -26 14", "setblock 0 62 0 stone", "setblock 0 63 0 " + pylon.apply("aluminum", scene.endsWith("s") ? 1000 : 0));
            this.series(scene, 60, 1, nothing, "setblock 0 62 0 redstone_block");
            this.series(scene + "_pull", 40, 1, level -> ((com.simibubi.create.foundation.blockEntity.SmartBlockEntity) level.getBlockEntity(new net.minecraft.core.BlockPos(0, 63, 0))).getBehaviour(com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour.TYPE).setValue(1));
        }
        if (has.test("work_fear")) {
            clean.run();
            this.add(null, 40, "tp @s -2.2 65.2 -4.2 -28 18", "setblock 0 62 0 stone", "setblock 0 63 0 " + pylon.apply("bronze", 0));
            this.series("work_fear", 70, 1, nothing, "setblock 0 62 0 redstone_block");
        }
        if (has.test("work_patrol")) {
            clean.run();
            int[][] square = {{-7, 63, -5}, {7, 63, -5}, {7, 63, 9}, {-7, 63, 9}};
            this.add(null, 20, "gamemode spectator", "tp @s 0.5 72 -11 0 40", "setblock 0 62 0 redstone_block", "setblock 0 63 0 " + pylon.apply("bronze", 1000));
            this.add(null, 8, level -> io.github.ashrielv.thebrine.compat.create.ArmPlacement.assignBurners(level, new net.minecraft.core.BlockPos(0, 63, 0), java.util.Arrays.stream(square).map(at -> new net.minecraft.core.BlockPos(at[0], at[1] - 63, at[2])).map(at -> at.above(63)).toList()));
            this.series("work_patrol", 48, 4, nothing);
            this.series("work_patrol_fight", 24, 4, nothing, foe.formatted("1.5", "3.5", "180"));
            this.add(null, 10, "kill @e[type=husk]");
        }
        if (has.test("patrol_plan")) {
            clean.run();
            this.add(null, 30, "gamemode creative", "clear @s", "tp @s 0.5 63 -2.2 0 38", "setblock 0 62 0 redstone_block", "item replace entity @s weapon.mainhand with the_brine:blaze_pylon[the_brine:soul={id:\"the_brine:bronze_blaze\"}]");
            int[][] route = {{-5, 1}, {-3, 9}, {5, 10}, {6, 2}};
            for (int i = 0; i < 4; i++) {
                int[] at = route[i];
                this.add("patrol_plan_" + i, 8, level -> MC.execute(() -> Work.click(new net.minecraft.core.BlockPos(at[0], 62, at[1]))));
            }
            this.add("patrol_plan_far", 8, level -> MC.execute(() -> Work.click(new net.minecraft.core.BlockPos(-14, 62, 9))));
            this.add(null, 4, level -> MC.execute(() -> MC.options.keyShift.setDown(true)));
            this.add("patrol_plan_placed", 12, level -> MC.execute(() -> Work.click(new net.minecraft.core.BlockPos(0, 62, 0))));
            this.add("patrol_plan_wrench", 12, level -> MC.execute(() -> MC.options.keyShift.setDown(false)), "item replace entity @s weapon.mainhand with create:wrench");
        }
        if (has.test("work_fence")) {
            clean.run();
            this.add(null, 40, "gamemode spectator", "tp @s 1.5 66.6 -7.5 6 24", "setblock 0 62 0 stone", "setblock 0 63 0 " + pylon.apply("mithril", 0));
            this.add(null, 20, level -> io.github.ashrielv.thebrine.pet.Pylon.at(level, new net.minecraft.core.BlockPos(0, 63, 0)).setPlacer(level.players().getFirst().getUUID()), "setblock 0 62 0 redstone_block");
            this.series("work_fence", 40, 1, level -> {
                double[][] from = {{-13, 2, -3}, {11, 5, 6}, {2, 9, -9}, {-9, 7, 9}, {13, 1.5, -2}};
                for (int i = 0; i < from.length; i++) {
                    var arrow = net.minecraft.world.entity.EntityType.ARROW.create(level);
                    var at = new net.minecraft.world.phys.Vec3(0.5 + from[i][0] * (1 + i * 0.25), 63.5 + from[i][1] * (1 + i * 0.25), 0.5 + from[i][2] * (1 + i * 0.25));
                    arrow.moveTo(at);
                    arrow.setNoGravity(true);
                    arrow.shoot(0.5 - at.x, 63.6 - at.y, 0.5 - at.z, 1.8F, 0);
                    level.addFreshEntity(arrow);
                }
            });
            // Somebody who feels unwell.
            String unwell = "summon iron_golem %s 63 %s {NoAI:1b,PlayerCreated:1b,active_effects:[{id:\"poison\",duration:6000,amplifier:0}]}";
            this.add(null, 5, "kill @e[type=arrow]", "tp @s 0.5 65.8 -5 0 20", "setblock 0 62 0 stone", "setblock 0 63 0 air", "setblock 0 63 0 " + pylon.apply("mithril", 1000));
            this.add(null, 5, level -> io.github.ashrielv.thebrine.pet.Pylon.at(level, new net.minecraft.core.BlockPos(0, 63, 0)).setPlacer(level.players().getFirst().getUUID()));
            this.series("work_fence_spark", 44, 2, nothing, unwell.formatted("4", "3"), unwell.formatted("-3", "3"), unwell.formatted("0.5", "5"), "setblock 0 62 0 redstone_block");
        }
        if (has.test("work_discs")) {
            clean.run();
            List<net.minecraft.world.item.Item> discs = net.minecraft.core.registries.BuiltInRegistries.ITEM.stream().filter(item -> item.components().has(net.minecraft.core.component.DataComponents.JUKEBOX_PLAYABLE)).limit(21).toList();
            List<String> blocks = new ArrayList<>(List.of("tp @s 0.5 70.5 -0.2 0 78"));
            for (int i = 0; i < discs.size(); i++) blocks.add("setblock %d 63 %d ".formatted(6 - i % 7 * 2, i / 7 * 2) + pylon.apply("brass", 0));
            this.add(null, 40, blocks.toArray(String[]::new));
            this.add("work_discs", 30, level -> {
                for (int i = 0; i < discs.size(); i++) Work.play(level, new net.minecraft.core.BlockPos(6 - i % 7 * 2, 63, i / 7 * 2), discs.get(i));
            });
        }
        if (has.test("work_electrum")) {
            clean.run();
            int[][] places = {{4, 63, 2}, {-4, 63, 3}, {1, 63, 6}, {-2, 64, 7}, {5, 63, 6}, {-6, 63, 0}};
            List<String> blocks = new ArrayList<>(List.of("tp @s -1.4 64.8 -5.4 -14 10", "setblock -2 63 7 smooth_stone", "setblock 0 62 0 stone", "setblock 0 63 0 " + pylon.apply("electrum", 1000)));
            for (int[] at : places) blocks.add("setblock %d %d %d createaddition:modular_accumulator".formatted(at[0], at[1], at[2]));
            this.add(null, 30, blocks.toArray(String[]::new));
            this.add(null, 10, level -> Work.shoot(level, 0, places));
            this.series("work_electrum", 60, 1, level -> Work.load(level, 20000000), "setblock 0 62 0 redstone_block");
            this.series("work_electrum_off", 30, 1, nothing, "setblock 0 62 0 stone");
        }
        if (has.test("work_nickel")) {
            clean.run();
            List<String> blocks = new ArrayList<>(List.of("tp @s 0.5 65.4 -6.2 0 24", "setblock 0 63 0 " + pylon.apply("nickel", 1000), "fill 3 63 1 3 65 1 smooth_stone", "summon item 0 50 0 {Item:{id:\"stone\",count:1}}"));
            int[][] in = {{5, -1}, {5, 1}, {4, 3}}, out = {{-4, -1}, {-5, 1}, {-3, 3}};
            for (int[] at : in) blocks.add("setblock %d 63 %d create:depot".formatted(at[0], at[1]));
            for (int[] at : out) blocks.add("setblock %d 63 %d create:depot".formatted(at[0], at[1]));
            this.add(null, 40, blocks.toArray(String[]::new));
            this.series("work_nickel", 60, 1, level -> Work.start(level, in, out));
            this.series("work_nickel_near", 40, 1, level -> Work.start(level, out, in), "tp @s -0.6 64 -2.8 -12 22");
        }
        if (has.test("work_panel")) {
            clean.run();
            this.add("work_panel_plaque", 30, "gamemode creative", "setblock 0 63 0 " + pylon.apply("nickel", 0), "tp @s 0.5 63 -1.6 0 43");
            this.add("work_panel_nickel", 24, level -> MC.execute(() -> Work.hold(true)));
            this.add(null, 10, level -> MC.execute(() -> Work.hold(false)));
            this.add("work_panel_target", 30, "setblock 0 63 0 air", "setblock 0 63 0 " + pylon.apply("lead", 0));
            this.add("work_panel_lead", 24, level -> MC.execute(() -> Work.hold(true)));
            this.add(null, 10, level -> MC.execute(() -> Work.hold(false)));
            this.add("work_panel_away", 10, "tp @s 0.5 63 -1.9 0 20");
        }
        if (has.test("work_notes")) {
            clean.run();
            List<String> blocks = new ArrayList<>(List.of("gamemode creative", "tp @s 0.5 63 -3 0 24", "item replace entity @s weapon.mainhand with the_brine:blaze_pylon[the_brine:soul={id:\"the_brine:nickel_blaze\"}]", "fill -12 63 2 12 63 2 air"));
            for (int x : new int[]{-3, -1, 2, 9, 16}) blocks.add("setblock %d 63 2 create:depot".formatted(x));
            this.add(null, 40, blocks.toArray(String[]::new));
            this.add("work_notes_choice", 8, level -> MC.execute(() -> Work.choose(new int[]{-3, -1, 2, 9, 16}, 2)));
            this.add("work_notes_placed", 12, level -> MC.execute(() -> Work.click(new net.minecraft.core.BlockPos(0, 62, 0))));
            this.add(null, 5, "clear @s");
            this.add("work_notes_wrench", 20, "item replace entity @s weapon.mainhand with create:wrench", "tp @s 0.5 63 -2.4 0 30");
        }
        if (has.test("work_spark") || has.test("work_tethers")) {
            String friend = "summon villager %s 63 %s {NoAI:1b,Silent:1b,Rotation:[%sf,0f],Health:%sf}";
            for (String scene : List.of("work_spark", "work_tethers")) {
                if (!has.test(scene)) continue;
                clean.run();
                boolean strong = scene.equals("work_tethers");
                this.add(null, 20, "tp @s -3.4 64.6 -4.6 -28 14", "setblock 0 62 0 stone", "setblock 0 63 0 " + pylon.apply("gold", strong ? 1000 : 0), friend.formatted("5.5", "1.5", "90", "9"), friend.formatted("-3.5", "4.5", "215", "12"), friend.formatted("4.5", "-3.5", "50", "15"));
                // It only knows friends if it has an owner.
                this.series(scene, strong ? 60 : 110, 1, level -> {
                    var pos = new net.minecraft.core.BlockPos(0, 63, 0);
                    level.getBlockState(pos).getBlock().setPlacedBy(level, pos, level.getBlockState(pos), level.players().get(0), net.minecraft.world.item.ItemStack.EMPTY);
                }, "setblock 0 62 0 redstone_block");
                if (!strong) continue;
                this.series(scene + "_near", 30, 1, nothing, "tp @s -1.5 64 -2 -28 6");
                this.series(scene + "_end", 40, 1, nothing, "setblock 0 62 0 stone");
            }
        }
        // The tethers pass in front of the cage, another pylon and a chest.
        if (has.test("work_tether_front")) {
            clean.run();
            String friend = "summon villager %s 63 %s {NoAI:1b,Silent:1b,Rotation:[%sf,0f],Health:%sf}";
            this.add(null, 20, "tp @s 1.6 64.9 -5.4 6 14", "setblock 0 62 0 stone", "setblock 0 63 0 " + pylon.apply("gold", 1000), "setblock 3 63 0 stone", "setblock 3 64 0 " + pylon.apply("iron", 0), "setblock 5 63 -1 stone", "setblock 5 64 -1 chest",
                    friend.formatted("6.5", "-2.5", "70", "9"), friend.formatted("-1.8", "-2.6", "-30", "12"));
            this.series("work_tether_front", 60, 1, level -> {
                var pos = new net.minecraft.core.BlockPos(0, 63, 0);
                level.getBlockState(pos).getBlock().setPlacedBy(level, pos, level.getBlockState(pos), level.players().get(0), net.minecraft.world.item.ItemStack.EMPTY);
            }, "setblock 0 62 0 redstone_block");
        }
        if (has.test("work_copper")) {
            clean.run();
            this.add(null, 30, "tp @s 0.5 65.4 -6.2 0 24", "setblock 0 63 0 " + pylon.apply("copper", 1000), "setblock 5 63 1 create:fluid_tank", "setblock 4 63 4 create:fluid_tank", "setblock 5 63 -2 embers:fluid_vessel", "setblock -4 63 -2 create:spout", "setblock -5 63 1 create:spout", "setblock -3 63 4 create:fluid_tank");
            this.series("work_copper", 120, 1, level -> Work.pour(level, new int[][]{{5, 1}, {4, 4}, {5, -2}}, new int[][]{{-4, -2}, {-5, 1}, {-3, 4}}, "minecraft:water", "minecraft:lava", "embers:molten_copper"));
            this.series("work_copper_stop", 60, 1, nothing, "setblock 0 62 0 stone");
        }
        // Each of them belongs to an input with something that it does not burn.
        if (has.test("work_feeds")) {
            clean.run();
            this.add(null, 30, "tp @s 0.5 65.4 -6.2 0 24", "setblock 0 63 0 " + pylon.apply("copper", 1000), "setblock 5 63 1 create:fluid_tank", "setblock 4 63 4 create:fluid_tank", "setblock 5 63 -2 create:fluid_tank",
                    "setblock -4 62 -2 redstone_block", "setblock -5 62 1 redstone_block", "setblock -3 62 4 redstone_block", "setblock -4 63 -2 " + pylon.apply("lead", 0), "setblock -5 63 1 " + pylon.apply("gold", 0), "setblock -3 63 4 " + pylon.apply("", 0));
            this.series("work_feeds", 150, 1, level -> Work.pour(level, new int[][]{{5, 1}, {4, 4}, {5, -2}}, new int[][]{{-4, -2}, {-5, 1}, {-3, 4}}, "embers:molten_gold", "embers:molten_lead", "minecraft:lava"));
        }
        for (String[] close : new String[][]{{"work_scoop", "tp @s 1.2 64.6 -1.6 -46 6"}, {"work_pour", "tp @s -0.2 64.6 -1.6 46 6"}, {"work_side", "tp @s 1.2 64.2 -2 -40 14"}}) {
            if (!has.test(close[0])) continue;
            clean.run();
            boolean side = close[0].equals("work_side");
            this.add(null, 30, close[1], "setblock 0 63 0 " + pylon.apply("copper", 1), "setblock 3 63 1 create:fluid_tank", "setblock -3 63 1 create:spout", side ? "setblock 3 64 1 stone" : "setblock 8 63 8 stone", side ? "setblock -3 64 1 stone" : "setblock 8 63 8 stone");
            this.series(close[0], 110, 1, level -> Work.pour(level, new int[][]{{3, 1}}, new int[][]{{-3, 1}}, "embers:molten_copper"));
        }
        if (has.test("work_perch")) {
            clean.run();
            this.add(null, 30, "tp @s -2.6 64.6 -3.4 -30 8", "setblock 0 63 0 " + pylon.apply("copper", 1), "setblock 3 63 1 lava_cauldron", "setblock -3 63 1 create:spout");
            this.add(null, 80, level -> Work.pour(level, new int[][]{{3, 1}}, new int[][]{{-3, 1}}, ""));
            this.series("work_perch", 40, 2, nothing);
        }
        if (has.test("work_pipes")) {
            clean.run();
            List<String> blocks = new ArrayList<>(List.of("gamemode creative", "tp @s 0.5 63 -3 0 24", "item replace entity @s weapon.mainhand with the_brine:blaze_pylon[the_brine:soul={id:\"the_brine:copper_blaze\"}]"));
            for (int x : new int[]{-3, -1, 1, 3, -20, 40}) blocks.add("setblock %d 63 2 create:fluid_tank".formatted(x));
            this.add(null, 40, blocks.toArray(String[]::new));
            this.add("work_pipes_one", 8, level -> MC.execute(() -> Work.click(-3, -1)));
            this.add("work_pipes_two", 8, level -> MC.execute(() -> Work.click(3, 3, 1, -20, 40)));
            this.add("work_pipes_shared", 8, level -> MC.execute(() -> Work.click(-1)));
            this.add("work_pipes_placed", 12, level -> MC.execute(() -> Work.click(new net.minecraft.core.BlockPos(0, 62, 0))));
            this.add(null, 5, "clear @s");
            this.add("work_pipes_wrench", 20, "item replace entity @s weapon.mainhand with create:wrench", "tp @s 0.5 63 -2.4 0 30");
            this.add(null, 5, "clear @s", "setblock 0 63 0 air", "setblock 0 63 0 " + pylon.apply("gold", 0), "tp @s 0.5 63 -1.6 0 43");
            this.add("work_pipes_gold", 24, level -> MC.execute(() -> Work.hold(true)));
            this.add(null, 10, level -> MC.execute(() -> Work.hold(false)));
        }
        if (has.test("work_tin")) {
            clean.run();
            String thing = "summon item %s 63.2 %s {Item:{id:\"%s\",count:%s},Motion:[0.0,0.0,0.0]}";
            List<String> near = new ArrayList<>(List.of("tp @s 0.5 65.4 -6.2 0 24", "setblock 0 62 0 stone", "setblock 0 63 0 " + pylon.apply("tin", 0), "setblock -3 63 1 chest"));
            this.add(null, 30, near.toArray(String[]::new));
            java.util.function.Consumer<ServerLevel> assign = level -> io.github.ashrielv.thebrine.compat.create.ArmPlacement.assign(level, new net.minecraft.core.BlockPos(0, 63, 0), new net.minecraft.core.BlockPos(-3, 63, 1));
            this.series("work_tin", 130, 1, assign, "setblock 0 62 0 redstone_block", thing.formatted("3.5", "-1.5", "apple", 5), thing.formatted("4", "2.5", "iron_ingot", 9), thing.formatted("2.5", "4", "oak_log", 3), thing.formatted("0.5", "-3", "diamond", 2), thing.formatted("4.5", "0.5", "emerald", 2));
            // They have fuel now, and what they are after is far away.
            this.add(null, 30, "tp @s -5 68 -9 -34 24", "setblock 0 62 0 stone", "setblock 0 63 0 air", "setblock 0 63 0 " + pylon.apply("tin", 1000));
            this.series("work_tin_far", 110, 1, assign, "setblock 0 62 0 redstone_block", thing.formatted("9.5", "5.5", "apple", 5), thing.formatted("7", "9.5", "iron_ingot", 9), thing.formatted("11", "1.5", "oak_log", 3), thing.formatted("2.5", "12", "diamond", 2));
            // The chest is gone, so they wait with what they have.
            this.add(null, 30, "tp @s -1.6 64.8 -2.6 -30 14", "setblock 0 62 0 stone", "setblock 0 63 0 air", "setblock 0 63 0 " + pylon.apply("tin", 0));
            this.add(null, 42, assign, "setblock 0 62 0 redstone_block", thing.formatted("3.5", "-1.5", "apple", 5), thing.formatted("4", "2.5", "iron_ingot", 9), thing.formatted("2.5", "4", "oak_log", 3), thing.formatted("0.5", "4", "diamond", 2));
            this.series("work_tin_waits", 110, 1, nothing, "setblock -3 63 1 air");
        }
        if (has.test("work_filter")) {
            clean.run();
            List<String> blocks = new ArrayList<>(List.of("gamemode creative", "tp @s 0.5 63 -3 0 24", "item replace entity @s weapon.mainhand with the_brine:blaze_pylon[the_brine:soul={id:\"the_brine:tin_blaze\"}]", "setblock -2 63 2 chest", "setblock 2 63 2 create:depot", "setblock 9 63 2 barrel"));
            this.add(null, 40, blocks.toArray(String[]::new));
            this.add("work_notes_tin", 8, level -> MC.execute(() -> Work.click(-2)));
            this.add("work_notes_tin_other", 8, level -> MC.execute(() -> Work.click(2, 9)));
            this.add("work_notes_tin_placed", 12, level -> MC.execute(() -> Work.click(new net.minecraft.core.BlockPos(0, 62, 0))));
            this.add(null, 5, "item replace entity @s weapon.mainhand with create:wrench", "tp @s 0.5 63 -2.4 0 30");
            this.add("work_notes_tin_wrench", 20, "tp @s 0.5 63 -2.4 0 30");
            this.add("work_panel_filter", 30, "item replace entity @s weapon.mainhand with golden_apple", "tp @s 0.5 63 -1.6 0 43");
            this.add("work_panel_filter_set", 20, level -> MC.execute(() -> Work.hold(true)));
            this.add(null, 10, level -> MC.execute(() -> Work.hold(false)), "clear @s");
            this.add("work_panel_filter_away", 20, "gamemode spectator", "tp @s -0.6 63.4 -1.6 -32 24");
        }
        if (has.test("work_lid")) {
            clean.run();
            this.add(null, 40, "tp @s -0.7 62.75 -1.75 -28 8", "setblock 0 62 0 redstone_block", "setblock 0 63 0 " + pylon.apply("zinc", 0));
            this.series("work_lid", 70, 1, nothing, "setblock 0 64 0 smooth_stone");
            this.series("work_lid_plain", 60, 1, nothing, "setblock 0 64 0 air", "setblock 0 63 0 air", "setblock 0 63 0 " + pylon.apply("", 0), "setblock 0 64 0 glass");
            clean.run();
            this.add(null, 30, "gamemode creative", "tp @s 0.5 63 -3 0 14", "setblock 0 64 1 smooth_stone", "setblock 1 64 1 smooth_stone", "setblock 1 63 1 smooth_stone", "item replace entity @s weapon.mainhand with the_brine:blaze_pylon[the_brine:soul={id:\"the_brine:gold_blaze\"}]");
            this.add("work_notes_room", 4, level -> MC.execute(() -> Work.click(new net.minecraft.core.BlockPos(0, 62, 1))));
            this.add("work_notes_room_fades", 8, nothing);
            this.add(null, 5, "clear @s");
        }
        String arrow = "summon arrow %s 65 -11 {Motion:[0.0,0.0,%s]}";
        if (has.test("shield_small")) {
            clean.run();
            this.add(null, 30, "tp @s -5.5 67 -10.5 -30 18", "setblock 0 62 0 stone", "setblock 0 63 0 " + pylon.apply("constantan", 0));
            this.series("shield_rise", 36, 1, nothing, "setblock 0 62 0 redstone_block");
            this.add("shield_small", 5, nothing);
            this.series("shield_hit", 20, 1, nothing, arrow.formatted("1.5", "1.5"));
            this.add(null, 20, arrow.formatted("-1.5", "1.5"));
            this.add("shield_worn", 30, nothing);
            this.series("shield_break", 66, 1, nothing, arrow.formatted("2.5", "8.0"));
            this.add("shield_inside", 10, "tp @s -2.6 64.4 -2.4 -30 14");
            this.series("shield_inside_hit", 20, 1, nothing, "summon arrow 3 65 11 {Motion:[0.0,0.0,-1.5]}");
            this.add(null, 10, "tp @s -5.5 67 -10.5 -30 18");
            this.series("shield_off", 14, 1, nothing, "setblock 0 62 0 stone");
        }
        if (has.test("shield_large")) {
            clean.run();
            this.add(null, 60, "tp @s -11 76 -21 -26 28", "setblock 0 63 0 " + pylon.apply("constantan", 0));
            this.series("shield_grow", 24, 1, nothing, "data merge block 0 63 0 {Tank:{Fluid:{id:\"embers:molten_constantan\",amount:1000}}}");
            this.add("shield_large", 10, nothing);
            this.add("shield_joined", 60, "tp @s -14 80 -24 -30 32", "setblock 10 62 5 redstone_block", "setblock 10 63 5 " + pylon.apply("constantan", 1000));
            this.series("shield_joined_hit", 16, 1, nothing, "summon arrow 3 68 -13 {Motion:[0.0,0.0,1.5]}");
            this.add("shield_joined_inside", 10, "tp @s 1 65 -5 -42 0");
            this.add("shield_joined_night", 20, "time set 18000", "tp @s -14 80 -24 -30 32");
        }
        if (has.test("shield_panel")) {
            clean.run();
            this.add("shield_panel_plaque", 40, "gamemode creative", "setblock 0 63 0 " + pylon.apply("constantan", 0), "tp @s 0.5 63 -1.6 0 43");
            this.add("shield_panel", 24, level -> MC.execute(() -> Work.hold(true)));
            this.add(null, 10, level -> MC.execute(() -> Work.hold(false)));
            this.add(null, 5, "gamemode spectator");
        }
        String burner = "setblock %d %d %d create:blaze_burner[blaze=%s]{%s}", cold = "smouldering", creative = "isCreative:1b";
        // Needs Sable in the mods folder.
        if (has.test("ship_beam")) {
            clean.run();
            this.add(null, 30, "tp @s 5 67.5 -9 0 20", "fill -2 63 -2 12 63 2 oak_planks", "fill 10 64 -2 12 67 2 oak_planks", "setblock 0 63 0 redstone_block", "setblock 0 64 0 " + pylon.apply("platinum", 1000), foe.formatted("7.5", "0.5", "90").replace(" 63 ", " 64 "));
            this.add(null, 10, level -> Ship.assemble(level, new net.minecraft.core.BlockPos(-2, 63, -2), new net.minecraft.core.BlockPos(12, 67, 2)));
            this.series("ship_beam", 110, 1, nothing);
        }
        if (has.test("ship_wind")) {
            clean.run();
            String hangs = pylon.apply("aluminum", 0).replaceFirst("blaze_pylon(\\[[^\\]]*\\])?", "blaze_pylon[face=ceiling]");
            this.add(null, 30, "tp @s 0.5 66 -11 0 8", "fill -3 65 -3 3 65 3 oak_planks", "setblock -3 65 -3 redstone_block", "setblock 3 65 -3 redstone_block", "setblock -3 65 3 redstone_block", "setblock 3 65 3 redstone_block",
                    "setblock -3 64 -3 " + hangs, "setblock 3 64 -3 " + hangs, "setblock -3 64 3 " + hangs, "setblock 3 64 3 " + hangs);
            this.add(null, 2, level -> Ship.assemble(level, new net.minecraft.core.BlockPos(-3, 64, -3), new net.minecraft.core.BlockPos(3, 65, 3)));
            this.series("ship_wind", 100, 1, nothing);
        }
        if (has.test("ship_prism")) {
            // It waits on a pillar until the prism has built up enough.
            clean.run();
            List<String> blocks = new ArrayList<>(List.of("fill 8 63 -2 16 63 2 iron_block"));
            blocks.addAll(prismHangs.apply("iron", 1000));
            blocks.addAll(List.of("setblock 14 64 -2 lantern", "fill 16 64 -2 16 64 2 oak_fence"));
            blocks.replaceAll(command -> command.replace(" 65 ", " 71 ").replace(" 64 ", " 70 ").replace(" 63 ", " 69 "));
            blocks.addAll(List.of("fill 10 63 -1 14 68 1 stone_bricks", "tp @s 9.5 73.5 -15 0 14"));
            this.add(null, 20, blocks.toArray(String[]::new));
            this.add(null, 500, level -> Ship.assemble(level, new net.minecraft.core.BlockPos(5, 69, -2), new net.minecraft.core.BlockPos(16, 71, 2)));
            this.add("ship_prism_ready", 4, Ship::trigger);
            this.series("ship_prism", 50, 1, nothing);
        }
        for (String[] shot : new String[][]{{"ship_tether", "nickel"}, {"ship_lift", "zinc"}}) {
            if (!has.test(shot[0])) continue;
            clean.run();
            List<String> blocks = new ArrayList<>(List.of("tp @s 1 70.5 -14 6 20", "setblock 5 65 0 air", "fill -8 64 -2 -4 64 2 oak_planks", "fill -8 65 -2 -8 65 2 oak_fence", "fill -8 65 2 -4 65 2 oak_fence", "setblock -4 65 -2 lantern"));
            blocks.addAll(prismHangs.apply(shot[1], 1000));
            this.add(null, 78, blocks.toArray(String[]::new));
            this.add(null, 2, level -> Ship.assemble(level, new net.minecraft.core.BlockPos(-8, 64, -2), new net.minecraft.core.BlockPos(-4, 65, 2)));
            this.series(shot[0], 70, 1, nothing, prismSide);
        }
        // On the open sea, with all of the water behind it.
        if (has.test("ship_sea")) {
            clean.run();
            this.add(null, 20, "tp @s 0.5 76 -47 0 42", "time set 6000", "fill -1 58 -41 1 65 -39 stone_bricks", "fill -2 66 -42 2 66 -38 oak_planks", "setblock 0 66 -40 redstone_block", "setblock -2 67 -42 lantern", half.formatted(0, 68, "chamber", "up", "x").replace(" 0 the_brine", " -40 the_brine"),
                    half.formatted(0, 69, "burner", "up", "x").replace(" 0 the_brine", " -40 the_brine"), "setblock 0 67 -40 " + pylon.apply("silver", 1000));
            this.add(null, 260, level -> Ship.assemble(level, new net.minecraft.core.BlockPos(-2, 66, -42), new net.minecraft.core.BlockPos(2, 69, -38)));
            this.add("ship_sea_above", 10);
            this.add("ship_sea_low", 10, "tp @s -3.5 64 -47 -25 -14");
        }
        // The tank has been chosen while it was still on the ground. Later its deck leans, and turns.
        if (has.test("ship_copper")) {
            clean.run();
            this.add(null, 30, "tp @s 0.5 66.5 -8.5 0 17", "setblock 0 63 0 " + pylon.apply("copper", 1000), "setblock 4 63 1 create:fluid_tank", "fill -6 63 -1 -4 63 1 oak_planks", "setblock -4 63 -1 lantern", "setblock -5 64 0 create:fluid_tank");
            this.add(null, 2, level -> {
                Work.pour(level, new int[][]{{4, 1}}, new int[][]{{-5, 0}}, "embers:molten_copper");
                var pipes = new io.github.ashrielv.thebrine.metal.Pipework();
                pipes.click(new net.minecraft.core.BlockPos(4, 63, 1));
                pipes.click(new net.minecraft.core.BlockPos(-5, 64, 0));
                io.github.ashrielv.thebrine.compat.create.ArmPlacement.assign(level, new net.minecraft.core.BlockPos(0, 63, 0), pipes);
                Ship.assemble(level, new net.minecraft.core.BlockPos(-6, 63, -1), new net.minecraft.core.BlockPos(-4, 64, 1));
                Ship.lean(-5, 65.5, 0.5, 0.45);
            });
            int[] tick = {0};
            for (int i = 0; i < 110; i++) this.add("ship_copper_%03d".formatted(i), 1, level -> Ship.turn(tick[0]++ < 60 ? 0 : 0.6));
        }
        if (has.test("ship_gate")) {
            clean.run();
            List<String> blocks = new ArrayList<>(List.of("tp @s 0.5 70 -14 8 18", "setblock 5 65 0 air", "fill 1 64 -2 3 64 2 oak_planks", "fill 1 65 -2 1 65 2 oak_fence", "setblock 3 65 -2 lantern"));
            blocks.addAll(prismHangs.apply("electrum", 1000));
            this.add(null, 78, blocks.toArray(String[]::new));
            this.add(null, 2, level -> Ship.assemble(level, new net.minecraft.core.BlockPos(1, 64, -2), new net.minecraft.core.BlockPos(3, 65, 2)), "summon pig 2.5 65 0.5 {NoAI:1b,Silent:1b,Rotation:[90f,0f]}");
            this.series("ship_gate", 45, 1, nothing, prismSide);
        }
        for (String[] shot : new String[][]{{"ship_dash", "mithril"}, {"ship_bolt", "electrum"}}) {
            if (!has.test(shot[0])) continue;
            clean.run();
            List<String> blocks = new ArrayList<>(List.of("fill 8 63 -2 16 63 2 iron_block"));
            blocks.addAll(prismHangs.apply(shot[1], shot[1].equals("electrum") ? 1000 : 0));
            blocks.addAll(List.of("setblock 14 64 -2 lantern", "fill 16 64 -2 16 64 2 oak_fence"));
            blocks.replaceAll(command -> command.replace(" 65 ", " 71 ").replace(" 64 ", " 70 ").replace(" 63 ", " 69 "));
            blocks.addAll(List.of("fill 10 63 -1 14 68 1 stone_bricks", "tp @s -4 75 -26 0 8", "fill -20 70 -2 -20 72 2 stone"));
            this.add(null, 20, blocks.toArray(String[]::new));
            this.add(null, 110, level -> Ship.assemble(level, new net.minecraft.core.BlockPos(5, 69, -2), new net.minecraft.core.BlockPos(16, 71, 2)));
            this.add(shot[0] + "_ready", 4, Ship::trigger);
            this.series(shot[0], 50, 1, nothing);
        }
        // Somebody on a seat, as a real client sees it.
        if (has.test("seat_leap")) {
            clean.run();
            List<String> blocks = new ArrayList<>(List.of("gamemode creative", "fill 8 63 -2 16 63 2 iron_block"));
            blocks.addAll(prismHangs.apply("electrum", 1000));
            blocks.add("setblock 13 64 0 create:red_seat");
            blocks.replaceAll(command -> command.replace(" 65 ", " 71 ").replace(" 64 ", " 70 ").replace(" 63 ", " 69 "));
            blocks.addAll(List.of("fill 10 63 -1 14 68 1 stone_bricks", "tp @s 13 75 0 90 20"));
            this.add(null, 20, blocks.toArray(String[]::new));
            this.add(null, 90, level -> Ship.assemble(level, new net.minecraft.core.BlockPos(5, 69, -2), new net.minecraft.core.BlockPos(16, 71, 2)));
            this.add("seat_before", 30, level -> Ship.sit(level));
            this.add(null, 1, Ship::trigger);
            for (int i = 0; i < 12; i++) this.add("seat_leap_%02d".formatted(i), 10, level -> Ship.whereabouts(level));
        }
        if (has.test("disc_idle")) {
            clean.run();
            this.add(null, 20, "tp @s 0.5 64.6 -2.6 0 22", "setblock 0 62 0 stone", "setblock 0 63 0 " + pylon.apply("brass", 0));
            this.add(null, 5, level -> Work.play(level, net.minecraft.world.item.Items.MUSIC_DISC_CAT), "data merge block 0 63 0 {KeepOpen:1b}");
            this.series("disc_idle", 60, 1, nothing);
            this.series("disc_plays", 60, 1, nothing, "setblock 0 62 0 redstone_block");
        }
        if (has.test("fills_panel")) {
            clean.run();
            this.add("fills_plaque", 40, "gamemode creative", "setblock 0 62 0 stone", "setblock 0 63 0 " + pylon.apply("zinc", 0), "tp @s 0.5 63 -1.6 0 43");
            this.add("fills_panel", 24, level -> MC.execute(() -> Work.hold(true)));
            this.add(null, 10, level -> MC.execute(() -> Work.hold(false)));
            this.add(null, 5, "gamemode spectator");
        }
        if (has.test("ship_gyro")) {
            clean.run();
            this.add(null, 30, "tp @s 0.5 73.5 -6.5 0 12", "fill -5 69 -3 5 71 3 iron_block", "setblock 0 71 0 redstone_block", "setblock 0 72 0 " + pylon.apply("lead", 0).replaceFirst("\\{Soul", "{ScrollValue:2,Soul"),
                    "setblock -4 72 0 " + pylon.apply("copper", 0), "setblock 4 72 0 " + pylon.apply("gold", 0));
            this.add(null, 20, level -> Ship.assemble(level, new net.minecraft.core.BlockPos(-5, 69, -3), new net.minecraft.core.BlockPos(5, 74, 3)));
            int[] tick = {0};
            this.series("ship_gyro", 80, 1, level -> Ship.hold(tick[0]++ < 14 ? 3 : 0));
        }
        if (has.test("ship_steer")) {
            clean.run();
            this.add(null, 30, "tp @s 0.5 76.5 -4.5 0 50", "fill -5 69 -3 5 71 3 iron_block", "setblock 0 72 0 " + pylon.apply("lead", 0).replaceFirst("\\{Soul", "{ScrollValue:2,Soul"),
                    "setblock 1 72 0 redstone_block", "setblock 4 72 0 " + pylon.apply("gold", 0));
            this.add(null, 1, level -> Ship.assemble(level, new net.minecraft.core.BlockPos(-5, 69, -3), new net.minecraft.core.BlockPos(5, 74, 3)));
            int[] tick = {0};
            this.series("ship_steer", 100, 1, level -> Ship.hold(0));
        }
        if (has.test("ship_cloak")) {
            clean.run();
            this.add(null, 30, "tp @s 1 68.5 -10 0 24", "kill @e[type=sheep]", "fill 5 63 4 6 65 8 bricks", "fill -3 63 -2 5 63 3 oak_planks", "fill 3 64 1 5 66 3 oak_planks", "setblock 0 63 0 redstone_block", "setblock 0 64 0 " + pylon.apply("silver", 0),
                    "setblock -2 64 -1 chest", "setblock 2 64 -2 create:large_cogwheel[axis=z]", "setblock 4 64 0 create:cogwheel[axis=y]", "setblock -2 64 2 glass", "summon sheep -1.5 64 1.5 {NoAI:1b,Silent:1b}");
            this.add(null, 20, level -> Ship.assemble(level, new net.minecraft.core.BlockPos(-3, 63, -2), new net.minecraft.core.BlockPos(5, 66, 3)));
            this.series("ship_cloak", 40, 1, level -> Ship.fuel(level, "embers:molten_silver"));
            this.add("ship_cloak_later", 4, Ship::report);
            this.add("ship_cloak_aboard", 30, "tp @s -2 64.2 -1 -60 10");
            this.series("ship_cloak_away", 40, 1, nothing, "tp @s 1 68.5 -10 0 24");
        }
        // Zinc: a few walls to run over, and something that breaks them.
        String[] walls = {"fill -6 63 3 6 66 3 oak_planks", "fill -3 63 5 3 68 5 bricks", "fill 5 63 -1 6 65 2 stone_bricks", "fill -7 63 0 -6 64 1 spruce_log", "setblock 3 63 1 oak_stairs", "setblock -3 63 1 lantern"};
        if (has.test("armor_shine")) {
            clean.run();
            this.add(null, 20, walls);
            this.series("armor_shine", 46, 1, nothing, "tp @s 0.5 66.4 -8.4 0 18", "setblock 0 63 0 " + pylon.apply("zinc", 1000));
        }
        if (has.test("armor_peel")) {
            clean.run();
            this.add(null, 60, walls);
            this.add(null, 60, "tp @s 0.8 64.4 -0.4 0 2", "setblock -1 63 -1 " + pylon.apply("zinc", 0), "setblock -1 62 -1 redstone_block");
            this.series("armor_peel", 44, 1, level -> level.destroyBlock(new net.minecraft.core.BlockPos(0, 64, 3), true));
        }
        if (has.test("armor_blast")) {
            clean.run();
            this.add(null, 20, walls);
            this.add(null, 60, "tp @s 2.5 65.4 -7.4 14 8", "setblock 0 63 0 " + pylon.apply("zinc", 1000));
            this.series("armor_blast", 70, 1, level -> level.explode(null, 0.5, 64.8, 2.2, 5, net.minecraft.world.level.Level.ExplosionInteraction.TNT));
            // Twice, and the second time nothing is left to save them.
            this.add(null, 40, "setblock 0 63 0 " + pylon.apply("zinc", 1000));
            this.add(null, 14, level -> level.explode(null, -1.5, 65, 2.2, 3, net.minecraft.world.level.Level.ExplosionInteraction.TNT));
            this.series("armor_holes", 80, 1, level -> level.explode(null, -1.5, 65, 2.2, 3, net.minecraft.world.level.Level.ExplosionInteraction.TNT));
            this.series("armor_grow", 90, 1, nothing);
        }
        // On the left, the one of Create.
        if (has.test("copycats")) {
            clean.run();
            this.add(null, 30, "fill -4 63 4 5 66 4 red_wool", "tp @s 0.5 64.2 -2.4 0 12", "setblock 2 63 1 create:copycat_base", "setblock -1 63 1 the_brine:copycat_block", "setblock -1 64 1 the_brine:copycat_block");
            this.series("copycats", 10, 5, nothing);
        }
        // Invar: a hut out of a schematic.
        java.util.function.Consumer<ServerLevel> hut = level -> Work.hut(level, new net.minecraft.core.BlockPos(4, 63, 1));
        net.minecraft.core.BlockPos hutFrom = new net.minecraft.core.BlockPos(4, 63, 1), hutTo = new net.minecraft.core.BlockPos(8, 67, 5);
        String box = "setblock -1 63 0 barrel[facing=up]{Items:[{Slot:0b,id:\"stone_bricks\",count:64},{Slot:1b,id:\"oak_planks\",count:64},{Slot:2b,id:\"oak_stairs\",count:64},{Slot:3b,id:\"oak_door\",count:4},{Slot:4b,id:\"torch\",count:9},{Slot:5b,id:\"glass_pane\",count:9}]}";
        for (String[] build : new String[][]{{"mason_build", "tp @s 3.4 65.4 -6.6 -4 14"}, {"mason_beam", "tp @s -0.6 64.7 -2.6 -18 16"}}) {
            if (!has.test(build[0])) continue;
            clean.run();
            this.add(null, 5, hut);
            this.add(null, 30, level -> Work.clear(level, hutFrom, hutTo, Work.save(level, "hut", hutFrom, hutTo)), build[1], box, "setblock 0 63 0 " + pylon.apply("invar", 0));
            this.series(build[0], 100, 1, level -> Work.build(level, "hut", hutFrom));
            if (build[0].equals("mason_build")) this.series("mason_build_later", 40, 6, nothing);
        }
        if (has.test("mason_pour")) {
            clean.run();
            net.minecraft.core.BlockPos from = new net.minecraft.core.BlockPos(2, 63, 1), to = from.offset(4, 1, 4);
            this.add(null, 5, "fill 2 63 1 6 64 5 stone_bricks", "fill 3 64 2 5 64 4 water");
            this.add(null, 20, level -> Work.save(level, "basin", from, to), "tp @s 1.4 66.4 -4.4 -14 27", "setblock 0 63 0 " + pylon.apply("invar", 0), "setblock -1 63 0 create:creative_fluid_tank");
            this.add(null, 20, "fill 3 64 2 5 64 4 air", "setblock 0 63 1 create:creative_fluid_tank", "setblock -1 63 0 air");
            this.series("mason_pour", 90, 1, level -> {
                Work.water(level, new net.minecraft.core.BlockPos(0, 63, 1));
                Work.build(level, "basin", from);
            });
        }
        net.minecraft.core.BlockPos placeFrom = new net.minecraft.core.BlockPos(-2, 63, -2), placeTo = new net.minecraft.core.BlockPos(8, 68, 6);
        if (has.test("mason_save")) {
            clean.run();
            this.add(null, 30, hut, "tp @s 2.4 66.6 -7.6 -6 17", "setblock 0 63 0 " + pylon.apply("invar", 1000));
            this.add(null, 60, level -> Work.watch(level, "place", placeFrom, placeTo));
            this.series("mason_idle", 60, 1, nothing, "tp @s 0.5 65.1 -2.3 0 22");
            this.series("mason_save", 110, 1, level -> level.explode(null, 5.5, 65, 2, 4, net.minecraft.world.level.Level.ExplosionInteraction.TNT), "tp @s 2.4 66.6 -7.6 -6 17");
            this.series("mason_save_near", 40, 1, level -> level.explode(null, 5.5, 65, 2, 4, net.minecraft.world.level.Level.ExplosionInteraction.TNT), "tp @s -1.6 65 -2.6 -38 14");
        }
        if (has.test("mason_doom")) {
            clean.run();
            this.add(null, 30, "fill 2 63 2 5 65 2 bricks", "tp @s 1.9 64.8 -3.4 -10 10", "setblock 0 63 0 " + pylon.apply("invar", 1000), "setblock -1 63 0 barrel[facing=up]{Items:[{Slot:0b,id:\"bricks\",count:9}]}");
            this.add(null, 40, level -> Work.watch(level, "wall", placeFrom, placeTo));
            this.series("mason_doom", 120, 1, nothing, "setblock 3 64 2 dirt", "setblock 5 63 2 oak_log");
            this.add(null, 10, "setblock -1 63 0 barrel[facing=up]");
            this.series("mason_red", 60, 1, nothing, "setblock 3 64 2 air", "setblock 5 65 2 air", "setblock 2 65 2 air");
        }
        if (has.test("mason_hold")) {
            clean.run();
            this.add(null, 30, "setblock 2 63 3 bricks", "setblock 3 62 0 redstone_block", "tp @s 1.9 65 -3.6 4 20", "setblock 0 63 0 " + pylon.apply("invar", 1000), "setblock 3 63 0 " + pylon.apply("zinc", 1000));
            this.add(null, 30, level -> Work.watch(level, "brick", placeFrom, new net.minecraft.core.BlockPos(2, 66, 6)));
            this.add(null, 40, "setblock 2 63 3 air");
            this.add(null, 96, level -> Work.miss(level, new net.minecraft.core.BlockPos(3, 63, 0), new net.minecraft.core.BlockPos(2, 63, 3)));
            this.series("mason_hold", 120, 1, nothing);
            this.add(null, 60, "tp @s 4.9 64.3 -1.7 38 24");
            this.add(null, 96, level -> Work.miss(level, new net.minecraft.core.BlockPos(3, 63, 0), new net.minecraft.core.BlockPos(2, 63, 3)));
            this.series("mason_grip", 110, 1, nothing);
        }
        if (has.test("summaries")) for (int page = 0; page < 11; page++) {
            int first = page * 2;
            this.add("summaries_" + page, 15, level -> MC.execute(() -> MC.setScreen(new Summaries(first))));
        }
        if (has.test("work_panel_mason")) {
            clean.run();
            this.add(null, 20, hut, "gamemode creative", box, "setblock 0 63 0 " + pylon.apply("invar", 1000), "tp @s 0.5 63 -1.9 0 38");
            this.add("work_panel_mason_plaque", 20, level -> Work.watch(level, "place", placeFrom, placeTo));
            this.add("work_panel_mason_open", 20, level -> Work.open(level));
            this.add(null, 10, level -> MC.execute(() -> MC.setScreen(null)));
            this.add("work_panel_mason_side", 10, "tp @s -0.7 63.2 -1.7 -30 50");
            this.add("work_panel_mason_lacks", 60, level -> Work.open(level), "setblock 5 64 1 air", "setblock -1 63 0 barrel[facing=up]");
            this.add(null, 5, level -> MC.execute(() -> MC.setScreen(null)), "gamemode spectator");
        }
        if (has.test("reactor_rods")) {
            clean.run();
            this.add(null, 60, "tp @s 0.5 63.6 -2.6 0 22", "setblock 0 63 0 " + pylon.apply("uranium", 0));
            this.series("reactor_rods", 70, 1, nothing);
            this.series("reactor_cool", 24, 1, nothing, "setblock 0 62 0 stone");
        }
        if (has.test("reactor_beam")) {
            clean.run();
            this.add(null, 40, "tp @s 0.5 65.6 -7.4 0 18", burner.formatted(5, 63, 1, cold, ""), burner.formatted(-5, 63, 2, cold, ""), burner.formatted(3, 63, -3, cold, ""), "setblock 0 63 0 " + pylon.apply("uranium", 1000));
            this.series("reactor_beam", 130, 1, level -> Work.shoot(level, 0, new int[][]{{5, 63, 1}, {-5, 63, 2}, {3, 63, -3}}));
            this.series("reactor_near", 70, 1, nothing, "tp @s 0.5 63.9 -3.4 0 18");
            this.add("reactor_night", 30, "time set 18000", "tp @s 0.5 65.6 -7.4 0 18");
        }
        if (has.test("reactor_burners")) {
            clean.run();
            // Usual fire, blue fire, and that of a uranium blaze: without anything on top of them, and below a tank.
            this.add(null, 20, "tp @s 1.5 64.3 -3.6 0 10", burner.formatted(3, 63, 0, "kindled", creative), burner.formatted(1, 63, 0, "seething", creative), burner.formatted(-1, 63, 0, cold, ""), burner.formatted(3, 63, 3, "kindled", creative), burner.formatted(1, 63, 3, "seething", creative), burner.formatted(-1, 63, 3, cold, ""), "fill -1 64 3 3 64 3 create:basin", "setblock 0 64 3 air", "setblock 2 64 3 air", "setblock 0 62 9 redstone_block", "setblock 0 63 9 " + pylon.apply("uranium", 1000));
            this.add(null, 130, level -> Work.shoot(level, 9, new int[][]{{-1, 63, 0}, {-1, 63, 3}}));
            this.series("reactor_burners", 20, 2, nothing);
            this.series("reactor_flames", 20, 2, nothing, "tp @s 1.5 64 1.2 0 6");
        }
        if (has.test("reactor_boiler")) {
            clean.run();
            List<String> blocks = new ArrayList<>(List.of("tp @s -4.6 66 -5.4 -38 12", "item replace entity @s armor.head with create:goggles", "gamemode creative", "effect give @s levitation 1 0 true"));
            for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) blocks.add(burner.formatted(x, 63, z, "kindled", creative));
            blocks.addAll(List.of("fill 0 64 0 2 69 2 create:fluid_tank", "setblock 0 66 -1 create:steam_engine[face=wall,facing=north]", "setblock 1 63 -1 redstone_block", "setblock 1 64 -1 " + pylon.apply("uranium", 0).replace("[occupied", "[face=wall,facing=north,occupied"), "setblock -1 65 1 " + pylon.apply("uranium", 0).replace("[occupied", "[face=wall,facing=west,occupied"), "setblock -1 64 1 redstone_block"));
            this.add("reactor_boiler", 60, blocks.toArray(String[]::new));
            this.add("reactor_goggles", 30, "tp @s -2.4 63 -2.4 -45 -5");
            this.add(null, 5, "gamemode spectator", "item replace entity @s armor.head with air");
        }
        if (has.test("work_notes_burners")) {
            clean.run();
            List<String> blocks = new ArrayList<>(List.of("tp @s 0.5 65 -5.5 0 24", "gamemode creative", "item replace entity @s weapon.mainhand with the_brine:blaze_pylon[the_brine:soul={id:\"the_brine:uranium_blaze\"}]"));
            // One is too far away, and there is one more than it can keep hot.
            List<net.minecraft.core.BlockPos> burners = new ArrayList<>(List.of(new net.minecraft.core.BlockPos(0, 63, 15)));
            for (int i = 0; i < 19; i++) burners.add(new net.minecraft.core.BlockPos(6 - i % 7 * 2, 63, 1 + i / 7 * 2));
            for (net.minecraft.core.BlockPos at : burners) blocks.add(burner.formatted(at.getX(), at.getY(), at.getZ(), cold, ""));
            this.add(null, 20, blocks.toArray(String[]::new));
            this.add("work_notes_burners", 6, level -> MC.execute(() -> burners.forEach(Work::click)));
            this.add("work_notes_burners_placed", 12, level -> MC.execute(() -> Work.click(new net.minecraft.core.BlockPos(0, 62, -2))));
            this.add(null, 5, "clear @s", "gamemode spectator");
        }
        if (has.test("work_notes_hearths")) {
            clean.run();
            List<String> blocks = new ArrayList<>(List.of("tp @s 0.5 65 -5.5 0 24", "gamemode creative", "item replace entity @s weapon.mainhand with the_brine:blaze_pylon[the_brine:soul={id:\"the_brine:iron_blaze\"}]"));
            // One is too far away, two are more than it can help, and a chest is none.
            List<net.minecraft.core.BlockPos> hearths = new ArrayList<>(List.of(new net.minecraft.core.BlockPos(0, 63, 11)));
            for (int i = 0; i < 11; i++) hearths.add(new net.minecraft.core.BlockPos(5 - i % 6 * 2, 63, 1 + i / 6 * 2));
            for (int i = 0; i < hearths.size(); i++) blocks.add("setblock %d 63 %d ".formatted(hearths.get(i).getX(), hearths.get(i).getZ()) + new String[]{"furnace", "smoker", "create:blaze_burner[blaze=smouldering]"}[i % 3]);
            this.add(null, 20, blocks.toArray(String[]::new));
            this.add("work_notes_hearths", 6, level -> MC.execute(() -> hearths.forEach(Work::click)));
            this.add("work_notes_hearths_placed", 12, level -> MC.execute(() -> Work.click(new net.minecraft.core.BlockPos(0, 62, -2))));
            this.add("work_notes_hearths_wrench", 20, "item replace entity @s weapon.mainhand with create:wrench", "tp @s 0.5 64 -4.5 0 32");
            this.add(null, 5, "clear @s", "gamemode spectator");
        }
        // On a wall that looks to the south, and under a ceiling. Whoever takes the pictures stands in front of the wall.
        java.util.function.BiFunction<String, String, String> hung = (block, how) -> block.replace("[occupied", "[" + how + ",occupied");
        String onWall = "face=wall,facing=north", under = "face=ceiling,facing=north";
        for (String scene : List.of("hang_row", "hang_fueled")) {
            if (!has.test(scene)) continue;
            clean.run();
            List<String> who = List.of("nickel", "platinum", "lead", "copper", "gold"), blocks = new ArrayList<>(List.of("tp @s 0.5 64.4 -4.6 0 4", "fill -6 63 1 6 66 1 smooth_stone", "fill -6 67 -1 6 67 1 smooth_stone", "fill -4 64 1 4 64 1 redstone_block", "fill -4 67 0 4 67 0 redstone_block"));
            for (int i = 0; i < 5; i++) {
                blocks.add("setblock %d 64 0 ".formatted(4 - i * 2) + hung.apply(pylon.apply(who.get(i), scene.equals("hang_row") ? 0 : 1000), onWall));
                blocks.add("setblock %d 66 0 ".formatted(4 - i * 2) + hung.apply(pylon.apply(who.get(i), scene.equals("hang_row") ? 0 : 1000), under));
            }
            blocks.add("setblock 5 64 0 the_brine:blaze_pylon[face=wall,facing=north]");
            blocks.add("setblock 5 66 0 the_brine:blaze_pylon[face=ceiling,facing=north]");
            this.add(scene, 50, blocks.toArray(String[]::new));
            this.add(scene + "_near", 8, "tp @s 2.6 63.6 -1.9 -14 8");
            this.add(scene + "_side", 8, "tp @s -3.4 64.2 -2.6 -60 2");
            this.add(scene + "_high", 8, "tp @s 1.5 65.3 -2 0 -10");
            this.add(scene + "_above", 8, "tp @s 1.6 64.6 -1.4 -20 50");
        }
        // Each of them at work: the metal, whether it has fuel, how long, and where the camera is.
        for (String[] work : new String[][]{{"hang_beam", "platinum", "x", "150", "tp @s -3.4 64 -3.6 -42 6"}, {"hang_flash", "platinum", "", "80", "tp @s -3.4 64 -3.6 -42 6"}, {"hang_whirl", "lead", "", "90", "tp @s -3 65.4 -3.8 -35 18"}, {"hang_rod", "lead", "x", "100", "tp @s -3 65 -3.8 -35 12"},
                {"hang_tethers", "gold", "x", "60", "tp @s -3.6 65 -5.4 -30 10"}, {"hang_spark", "gold", "", "70", "tp @s -3.6 65 -5.4 -30 10"}, {"hang_nickel", "nickel", "x", "60", "tp @s 0.5 66 -6.4 0 20"}, {"hang_copper", "copper", "x", "120", "tp @s 0.5 66 -6.4 0 20"}, {"hang_tin", "tin", "x", "130", "tp @s 0.5 66 -6.4 0 20"}}) {
            for (boolean wall : new boolean[]{true, false}) {
                String name = work[0] + (wall ? "_wall" : "_under");
                if (!has.test(work[0]) && !has.test(name)) continue;
                clean.run();
                int y = work[1].equals("lead") && work[2].isEmpty() ? 64 : wall ? 65 : 66;
                net.minecraft.core.BlockPos pos = new net.minecraft.core.BlockPos(0, y, 0), base = wall ? pos.south() : pos.above();
                String at = "setblock %d %d %d ".formatted(base.getX(), base.getY(), base.getZ());
                List<String> blocks = new ArrayList<>(List.of(work[4], "setblock 0 62 0 stone", wall ? "fill -5 63 1 5 68 1 smooth_stone" : "fill -5 %d -1 5 %d 2 smooth_stone".formatted(y + 1, y + 1), "setblock 0 %d 0 ".formatted(y) + hung.apply(pylon.apply(work[1], work[2].isEmpty() ? 0 : 1000), wall ? onWall : under)));
                int[][] in = {{3, -2}, {4, 0}}, out = {{-3, -2}, {-4, 0}};
                List<String> start = new ArrayList<>(List.of(at + "redstone_block"));
                java.util.function.Consumer<ServerLevel> then = nothing;
                switch (work[1]) {
                    case "platinum", "lead" -> start.add(work[2].isEmpty() && work[1].equals("lead") ? foe.formatted(wall ? "2.1" : "2.2", "0.3", "90") : foe.formatted("4.5", "-3.5", "50"));
                    case "gold" -> {
                        for (String[] one : new String[][]{{"4.5", "-2.5", "60"}, {"-2.5", "-1.5", "215"}, {"1.5", "-4.5", "20"}}) blocks.add("summon villager %s 63 %s {NoAI:1b,Silent:1b,Rotation:[%sf,0f],Health:9f}".formatted((Object[]) one));
                        then = level -> level.getBlockState(pos).getBlock().setPlacedBy(level, pos, level.getBlockState(pos), level.players().get(0), net.minecraft.world.item.ItemStack.EMPTY);
                    }
                    case "nickel" -> {
                        for (int[][] side : new int[][][]{in, out}) for (int[] one : side) blocks.add("setblock %d 63 %d create:depot".formatted(one[0], one[1]));
                        then = level -> Work.start(level, pos, in, out);
                    }
                    case "copper" -> {
                        for (int[] one : in) blocks.add("setblock %d 63 %d create:fluid_tank".formatted(one[0], one[1]));
                        for (int[] one : out) blocks.add("setblock %d 63 %d create:spout".formatted(one[0], one[1]));
                        then = level -> Work.pour(level, pos, in, out, "minecraft:water", "embers:molten_copper");
                    }
                    case "tin" -> {
                        blocks.add("setblock -3 63 -1 chest");
                        for (String[] one : new String[][]{{"3.5", "-1.5", "apple"}, {"4", "-3.5", "iron_ingot"}, {"2.5", "-4", "oak_log"}, {"0.5", "-3", "diamond"}}) start.add("summon item %s 63.2 %s {Item:{id:\"%s\",count:3},Motion:[0.0,0.0,0.0]}".formatted((Object[]) one));
                        then = level -> io.github.ashrielv.thebrine.compat.create.ArmPlacement.assign(level, pos, new net.minecraft.core.BlockPos(-3, 63, -1));
                    }
                    default -> {
                    }
                }
                this.add(null, 30, blocks.toArray(String[]::new));
                this.series(name, Integer.parseInt(work[3]), 1, then, start.toArray(String[]::new));
            }
        }
        if (has.test("hang_lid")) {
            clean.run();
            this.add(null, 40, "tp @s -1.3 63.3 -0.5 -78 12", "fill -3 63 1 3 68 1 smooth_stone", "setblock 0 64 1 redstone_block", "setblock 0 64 0 " + hung.apply(pylon.apply("zinc", 0), onWall));
            this.series("hang_lid_wall", 60, 1, nothing, "setblock 0 64 -1 glass");
            this.add(null, 30, "setblock 0 64 -1 air", "setblock 0 64 0 air", "tp @s -1.1 63.5 -1.5 -36 -2", "setblock 0 66 0 redstone_block", "setblock 0 65 0 " + hung.apply(pylon.apply("zinc", 0), under));
            this.series("hang_lid_under", 60, 1, nothing, "setblock 0 64 0 smooth_stone");
            clean.run();
            this.add(null, 30, "gamemode creative", "tp @s 0.5 63 -3.4 0 6", "fill -3 63 1 3 68 1 smooth_stone", "setblock 0 64 -1 smooth_stone", "setblock 2 66 0 smooth_stone", "setblock 2 64 0 smooth_stone", "item replace entity @s weapon.mainhand with the_brine:blaze_pylon[the_brine:soul={id:\"the_brine:gold_blaze\"}]");
            this.add("hang_room_wall", 4, level -> MC.execute(() -> Work.click(new net.minecraft.core.BlockPos(0, 64, 1), net.minecraft.core.Direction.NORTH)));
            this.add(null, 30, nothing);
            this.add("hang_room_under", 4, level -> MC.execute(() -> Work.click(new net.minecraft.core.BlockPos(2, 66, 0), net.minecraft.core.Direction.DOWN)));
            this.add(null, 5, "clear @s");
        }
        if (has.test("hang_panel")) {
            clean.run();
            this.add("hang_panel_wall", 30, "gamemode creative", "fill -3 63 1 3 68 1 smooth_stone", "setblock 0 63 0 " + hung.apply(pylon.apply("tin", 0), onWall), "setblock 0 63 -2 smooth_stone", "item replace entity @s weapon.mainhand with golden_apple", "tp @s 0.5 64 -1.1 0 40");
            this.add("hang_panel_wall_set", 20, level -> MC.execute(() -> Work.hold(true)));
            this.add(null, 10, level -> MC.execute(() -> Work.hold(false)), "clear @s");
            this.add("hang_panel_under", 30, "fill -3 66 0 3 66 0 smooth_stone", "setblock 0 65 0 " + hung.apply(pylon.apply("lead", 0), under), "tp @s 0.5 63 -1.6 0 -37", "setblock 0 63 -2 air");
            this.add("hang_panel_high", 30, "setblock 0 65 0 air", "setblock 0 66 0 " + hung.apply(pylon.apply("lead", 0), onWall), "tp @s 0.5 63 -0.9 0 -38");
        }
        if (has.test("work_jade_ember")) {
            clean.run();
            List<String> blocks = prismStands.apply("dawnstone", 1000);
            this.add("work_jade_ember_pylon", 60, Stream.concat(Stream.of("gamemode creative", "clear @s", "tp @s 0.5 63 -2 0 25", "setblock 1 64 0 embers:copper_cell"), blocks.stream()).toArray(String[]::new));
            this.add("work_jade_ember_chamber", 20, "tp @s 0.5 63 -2 0 0");
            this.add("work_jade_ember_burner", 20, "tp @s 0.5 63 -2 0 -22");
            this.add(null, 5, "setblock 1 64 0 air", "gamemode spectator");
        }
        if (has.test("work_jade")) {
            clean.run();
            this.add("work_jade_lead", 40, "gamemode creative", "setblock 0 63 0 " + pylon.apply("lead", 640), "tp @s 0.5 63 -2 0 25");
            this.add("work_jade_empty", 20, "setblock 0 63 0 air", "setblock 0 63 0 the_brine:blaze_pylon");
            this.add("work_jade_blaze", 20, "setblock 0 63 0 air", "setblock 0 63 0 " + pylon.apply("", 0));
        }
    }

    /** Only touched if there is Create. */
    private static final class Work {
        private static final net.minecraft.core.BlockPos USUAL = new net.minecraft.core.BlockPos(0, 63, 0);

        static io.github.ashrielv.thebrine.metal.Mason mason(ServerLevel level) {
            return (io.github.ashrielv.thebrine.metal.Mason) io.github.ashrielv.thebrine.pet.Pylon.at(level, USUAL).job();
        }

        static void hut(ServerLevel level, net.minecraft.core.BlockPos corner) {
            var stone = net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState();
            var planks = net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState();
            var stairs = net.minecraft.world.level.block.Blocks.OAK_STAIRS.defaultBlockState();
            for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++) {
                level.setBlockAndUpdate(corner.offset(x, 0, z), stone);
                if (x == 0 || x == 4 || z == 0 || z == 4) for (int y = 1; y < 4; y++) level.setBlockAndUpdate(corner.offset(x, y, z), planks);
                level.setBlockAndUpdate(corner.offset(x, 4, z), stairs);
            }
            var door = net.minecraft.world.level.block.Blocks.OAK_DOOR.defaultBlockState().setValue(net.minecraft.world.level.block.DoorBlock.FACING, net.minecraft.core.Direction.NORTH);
            for (int y = 1; y < 3; y++) level.setBlock(corner.offset(2, y, 0), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2 | 16);
            level.setBlock(corner.offset(2, 1, 0), door, 2 | 16);
            level.setBlock(corner.offset(2, 2, 0), door.setValue(net.minecraft.world.level.block.DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 2 | 16);
        }

        static net.minecraft.world.item.ItemStack save(ServerLevel level, String name, net.minecraft.core.BlockPos from, net.minecraft.core.BlockPos to) {
            var template = new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate();
            template.fillFromWorld(level, from, to.subtract(from).offset(1, 1, 1), true, net.minecraft.world.level.block.Blocks.AIR);
            var file = com.simibubi.create.foundation.utility.CreatePaths.UPLOADED_SCHEMATICS_DIR.resolve("tester").resolve(name + ".nbt");
            try {
                java.nio.file.Files.createDirectories(file.getParent());
                net.minecraft.nbt.NbtIo.writeCompressed(template.save(new net.minecraft.nbt.CompoundTag()), file);
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
            return com.simibubi.create.content.schematics.SchematicItem.create(level, name + ".nbt", "tester");
        }

        static void clear(ServerLevel level, net.minecraft.core.BlockPos from, net.minecraft.core.BlockPos to, net.minecraft.world.item.ItemStack saved) {
            for (var pos : net.minecraft.core.BlockPos.betweenClosed(from, to)) level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2 | 16);
        }

        /** What has been saved before, in this place. */
        static void build(ServerLevel level, String name, net.minecraft.core.BlockPos anchor) {
            var paper = com.simibubi.create.content.schematics.SchematicItem.create(level, name + ".nbt", "tester");
            paper.set(com.simibubi.create.AllDataComponents.SCHEMATIC_ANCHOR, anchor);
            paper.set(com.simibubi.create.AllDataComponents.SCHEMATIC_DEPLOYED, true);
            mason(level).setSchematic(paper);
        }

        static void watch(ServerLevel level, String name, net.minecraft.core.BlockPos from, net.minecraft.core.BlockPos to) {
            mason(level).setSchematic(save(level, name, from, to));
        }

        static void water(ServerLevel level, net.minecraft.core.BlockPos tank) {
            ((com.simibubi.create.content.fluids.tank.CreativeFluidTankBlockEntity.CreativeSmartFluidTank) ((com.simibubi.create.content.fluids.tank.FluidTankBlockEntity) level.getBlockEntity(tank)).getTankInventory()).setContainedFluid(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1000));
        }

        /** A zinc blaze thinks that a whole block has broken there. */
        static void miss(ServerLevel level, net.minecraft.core.BlockPos zinc, net.minecraft.core.BlockPos hole) {
            var job = io.github.ashrielv.thebrine.pet.Pylon.at(level, zinc).job();
            try {
                var missing = io.github.ashrielv.thebrine.metal.Plating.class.getDeclaredField("missing");
                missing.setAccessible(true);
                @SuppressWarnings("unchecked") var holes = (java.util.Collection<net.minecraft.core.BlockPos>) missing.get(job);
                holes.add(hole);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        static void open(ServerLevel level) {
            mason(level).open(level.players().get(0));
        }

        static void start(ServerLevel level, int[][] in, int[][] out) {
            start(level, USUAL, in, out);
        }

        static void start(ServerLevel level, net.minecraft.core.BlockPos pylon, int[][] in, int[][] out) {
            List<com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint> points = new ArrayList<>();
            String[] things = {"iron_ingot", "apple", "oak_log"};
            int half = in.length;
            for (int i = 0; i < 2 * half; i++) {
                int[] at = (i < half ? in : out)[i % half];
                var pos = new net.minecraft.core.BlockPos(at[0], 63, at[1]);
                var items = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, pos, net.minecraft.core.Direction.UP);
                items.extractItem(0, 64, false);
                if (i < half) items.insertItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.withDefaultNamespace(things[i])), 16), false);
                var point = com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint.create(level, pos, level.getBlockState(pos));
                if (i < half) point.cycleMode();
                points.add(point);
            }
            io.github.ashrielv.thebrine.compat.create.ArmPlacement.assign(level, pylon, points);
        }

        static void click(net.minecraft.core.BlockPos pos) {
            click(pos, net.minecraft.core.Direction.UP);
        }

        static void click(net.minecraft.core.BlockPos pos, net.minecraft.core.Direction side) {
            var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos).relative(side, side == net.minecraft.core.Direction.UP ? 0.4 : 0.5), side, pos, false);
            DevTest.LOG.info("CLICKED {}: {}", pos, MC.gameMode.useItemOn(MC.player, net.minecraft.world.InteractionHand.MAIN_HAND, hit));
        }

        /** The first ones are inputs and are full of these fluids, and all of them go to all the others. */
        static void pour(ServerLevel level, int[][] in, int[][] out, String... fluids) {
            pour(level, USUAL, in, out, fluids);
        }

        static void pour(ServerLevel level, net.minecraft.core.BlockPos pylon, int[][] in, int[][] out, String... fluids) {
            var pipes = new io.github.ashrielv.thebrine.metal.Pipework();
            for (int i = 0; i < in.length; i++) {
                var pos = new net.minecraft.core.BlockPos(in[i][0], 63, in[i][1]);
                if (!fluids[i].isEmpty()) level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK, pos, net.minecraft.core.Direction.NORTH)
                        .fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.core.registries.BuiltInRegistries.FLUID.get(net.minecraft.resources.ResourceLocation.parse(fluids[i])), 8000), net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                if (i > 0) pipes.click(pos);
                pipes.click(pos);
                pipes.click(new net.minecraft.core.BlockPos(out[i][0], 63, out[i][1]));
            }
            if (fluids[0].isEmpty()) level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK, new net.minecraft.core.BlockPos(out[0][0], 63, out[0][1]), net.minecraft.core.Direction.NORTH)
                    .fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.LAVA, 500), net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            io.github.ashrielv.thebrine.compat.create.ArmPlacement.assign(level, pylon, pipes);
        }

        static void play(ServerLevel level, net.minecraft.world.item.Item disc) {
            play(level, new net.minecraft.core.BlockPos(0, 63, 0), disc);
        }

        static void play(ServerLevel level, net.minecraft.core.BlockPos pos, net.minecraft.world.item.Item disc) {
            if (io.github.ashrielv.thebrine.pet.Pylon.at(level, pos).job() instanceof io.github.ashrielv.thebrine.metal.DiscPlayer player) player.insertItem(0, new ItemStack(disc), false);
        }

        /** Fills what the pylon keeps for others. */
        static void load(ServerLevel level, int amount) {
            var job = io.github.ashrielv.thebrine.pet.Pylon.at(level, new net.minecraft.core.BlockPos(0, 63, 0)).job();
            if (job instanceof io.github.ashrielv.thebrine.metal.EmberCaster caster) caster.add(amount, true);
            if (job instanceof io.github.ashrielv.thebrine.metal.Dynamo dynamo) dynamo.receiveEnergy(amount, false);
        }

        /** Which blaze burners the uranium blaze shoots at. */
        static void shoot(ServerLevel level, int z, int[][] burners) {
            io.github.ashrielv.thebrine.compat.create.ArmPlacement.assignBurners(level, new net.minecraft.core.BlockPos(0, 63, z), java.util.Arrays.stream(burners).map(at -> new net.minecraft.core.BlockPos(at[0], at[1], at[2])).toList());
        }

        static void click(int... places) {
            for (int x : places) click(new net.minecraft.core.BlockPos(x, 63, 2));
        }

        /** The first two are inputs, the others outputs. */
        static void choose(int[] places, int z) {
            for (int i = 0; i < places.length; i++) for (int clicks = 0; clicks < (i < 2 ? 1 : 2); clicks++) click(new net.minecraft.core.BlockPos(places[i], 63, z));
        }

        /** Lets go over the last thing that there is to choose. */
        static void last() {
            MC.options.keyUse.setDown(false);
            if (MC.screen instanceof com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsScreen screen) screen.mouseReleased(screen.width, screen.height / 2.0, 1);
            else DevTest.LOG.warn("SHOT without a panel: {}", MC.screen);
        }

        static void hold(boolean down) {
            MC.options.keyUse.setDown(down);
            if (down) net.minecraft.client.KeyMapping.click(MC.options.keyUse.getKey());
            else MC.setScreen(null);
        }
    }

    /** Only ever loaded together with Sable. */
    private static final class Frames {
        private static boolean listens;
        private static long began, spent;
        private static int count = -1;

        static void start() {
            if (!listens) net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderLevelStageEvent event) -> {
                if (count < 0) return;
                if (event.getStage() == net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_SKY) began = System.nanoTime();
                else if (event.getStage() == net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_LEVEL && began != 0) {
                    spent += System.nanoTime() - began;
                    count++;
                }
            });
            listens = true;
            began = spent = count = 0;
        }

        static void stop() {
            DevTest.LOG.info("FRAMES {} pictures, {} ms each", count, spent / 1e6 / Math.max(count, 1));
            count = -1;
        }
    }

    private static final class Ship {
        private static dev.ryanhcode.sable.sublevel.ServerSubLevel ship;

        static void report(ServerLevel level) {
            var box = ship.getPlot().getBoundingBox();
            for (var pos : net.minecraft.core.BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                var pylon = io.github.ashrielv.thebrine.pet.Pylon.at(level, pos);
                if (pylon != null) DevTest.LOG.info("SHIP {} cloaked {} fueled {} strength {} idle {}", ship.getUniqueId(), ((io.github.ashrielv.thebrine.metal.SilverTurret) pylon.job()).isCloaked(), pylon.isFueled(), io.github.ashrielv.thebrine.client.metal.Cloaking.of(ship.getUniqueId()), io.github.ashrielv.thebrine.compat.Cloaks.isIdle());
            }
        }

        /** Hangs a contraption diagram on the gold block of the last one, if there is none yet, and opens that. */
        static void diagram(ServerLevel level, boolean all) {
            var box = ship.getPlot().getBoundingBox();
            var player = level.players().get(0);
            for (var pos : net.minecraft.core.BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                if (!level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.GOLD_BLOCK)) continue;
                var space = new net.minecraft.world.phys.AABB(pos).inflate(3);
                java.util.function.Predicate<net.minecraft.world.entity.Entity> one = entity -> net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString().equals("simulated:contraption_diagram");
                var stack = new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("simulated:contraption_diagram")));
                // Spectators do not put anything up.
                player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                if (level.getEntities((net.minecraft.world.entity.Entity) null, space, one).isEmpty()) DevTest.LOG.info("SHIP diagram: {}", stack.useOn(new net.minecraft.world.item.context.UseOnContext(level, player, net.minecraft.world.InteractionHand.MAIN_HAND, stack,
                        new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos).add(0, 0.5, 0), net.minecraft.core.Direction.UP, pos.immutable(), false))));
                for (var entity : level.getEntities((net.minecraft.world.entity.Entity) null, space, one)) {
                    if (all) try {
                        // As if somebody had switched on what it hides at first.
                        var field = entity.getClass().getDeclaredField("config");
                        field.setAccessible(true);
                        @SuppressWarnings("unchecked") var groups = (List<net.minecraft.resources.ResourceLocation>) field.get(entity).getClass().getMethod("enabledForceGroups").invoke(field.get(entity));
                        for (String name : List.of("magnetic_force", "gravity")) groups.add(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("sable", name));
                    } catch (ReflectiveOperationException e) {
                        throw new IllegalStateException(e);
                    }
                    player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
                    DevTest.LOG.info("SHIP opens {}", entity.interactAt(player, net.minecraft.world.phys.Vec3.ZERO, net.minecraft.world.InteractionHand.MAIN_HAND));
                }
                return;
            }
        }

        /** Holds the last one in the air, and turns it over at this speed. */
        static void hold(double roll) {
            var handle = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
            var fall = handle.getLinearVelocity(new org.joml.Vector3d()).negate();
            handle.addLinearAndAngularVelocity(fall, roll == 0 ? new org.joml.Vector3d() : handle.getAngularVelocity(new org.joml.Vector3d()).negate().add(0, 0, roll));
        }

        /** Puts the last one here, tilted by this much. */
        static void lean(double x, double y, double z, double angle) {
            dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(ship.getLevel()).physicsSystem().getPipeline().teleport(ship, new org.joml.Vector3d(x, y, z), new org.joml.Quaterniond().rotationZ(angle));
        }

        /** Holds the last one in the air, and turns it around like a leaf in the water. */
        static void turn(double speed) {
            var handle = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
            handle.addLinearAndAngularVelocity(handle.getLinearVelocity(new org.joml.Vector3d()).negate(), handle.getAngularVelocity(new org.joml.Vector3d()).negate().add(0, speed, 0));
        }

        /** A signal for the prisms on the last one, as long as they point to the west. */
        static void trigger(ServerLevel level) {
            var box = ship.getPlot().getBoundingBox();
            for (var pos : net.minecraft.core.BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()))
                if (io.github.ashrielv.thebrine.pet.Pylon.at(level, pos) != null) level.setBlockAndUpdate(pos.west(2).above(), net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState());
        }

        /** Fills all the pylons on the last one. */
        static void fuel(ServerLevel level, String fluid) {
            var box = ship.getPlot().getBoundingBox();
            for (var pos : net.minecraft.core.BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                if (io.github.ashrielv.thebrine.pet.Pylon.at(level, pos) == null) continue;
                int in = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK, pos, net.minecraft.core.Direction.DOWN).fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.core.registries.BuiltInRegistries.FLUID.get(net.minecraft.resources.ResourceLocation.parse(fluid)), 1000), net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                DevTest.LOG.info("SHIP takes {} of {}, signal {}, above {}, open {}", in, fluid, level.hasNeighborSignal(pos), level.getBlockState(pos.above()), level.getBlockState(pos));
            }
        }

        static void sit(ServerLevel level) {
            var box = ship.getPlot().getBoundingBox();
            for (var pos : net.minecraft.core.BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()))
                if (level.getBlockState(pos).getBlock() instanceof com.simibubi.create.content.contraptions.actors.seat.SeatBlock) com.simibubi.create.content.contraptions.actors.seat.SeatBlock.sitDown(level, pos.immutable(), level.players().get(0));
            whereabouts(level);
        }

        static void whereabouts(ServerLevel level) {
            var player = level.players().get(0);
            DevTest.LOG.info("SEAT server: {} sits {}, the ship is at {}, gone {}", player.position(), player.isPassenger(), ship.logicalPose().position(), ship.isRemoved());
            MC.execute(() -> DevTest.LOG.info("SEAT client: {} sits {}", MC.player.position(), MC.player.isPassenger()));
        }

        static void assemble(ServerLevel level, net.minecraft.core.BlockPos first, net.minecraft.core.BlockPos last) {
            List<net.minecraft.core.BlockPos> blocks = new ArrayList<>();
            net.minecraft.core.BlockPos.betweenClosed(first, last).forEach(pos -> blocks.add(pos.immutable()));
            ship = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.assembleBlocks(level, first, blocks, new dev.ryanhcode.sable.companion.math.BoundingBox3i(first, last));
        }
    }

    /** With Cruor in the mods folder: what they bleed, at night. */
    private void planBlood(java.util.function.Predicate<String> has) {
        // A new floor has no stains.
        Runnable clean = () -> {
            this.wipe();
            this.add(null, 4, "fill -16 62 -16 16 62 16 air");
            this.add(null, 4, "fill -16 62 -16 16 62 16 smooth_stone", "effect clear @s", "time set 18000");
        };
        String still = "{NoAI:1b,Silent:1b,Rotation:[180f,0f]}";
        // A cow and a zombie on the right, for comparison.
        java.util.Map<String, List<String>> rows = new java.util.LinkedHashMap<>();
        rows.put("blood_flickers", List.of("the_brine:copper_flicker", "the_brine:uranium_flicker", "the_brine:gold_flicker", "the_brine:platinum_flicker", "the_brine:flicker", "cow", "zombie"));
        rows.put("blood_blazes", List.of("the_brine:iron_blaze", "the_brine:lead_blaze", "the_brine:mithril_blaze", "the_brine:silver_blaze", "blaze", "the_brine:bone_blaze", "zombie"));
        rows.put("blood_small", List.of("the_brine:brine", "the_brine:kindle", "the_brine:scorchling", "the_brine:sparkling", "the_brine:zinc_flicker", "the_brine:brass_blaze", "cow"));
        rows.forEach((name, mobs) -> {
            if (!has.test(name)) return;
            clean.run();
            List<String> summons = new ArrayList<>(List.of("tp @s 0.5 64.4 -6.5 0 14"));
            for (int i = 0; i < mobs.size(); i++) summons.add("summon %s %s 63 0.5 ".formatted(mobs.get(i), 6.5 - i * 2) + still);
            this.add(null, 40, summons.toArray(String[]::new));
            for (int blow = 0; blow < 3; blow++) {
                this.add(null, 3, Shots::hitAll);
                this.series(name + "_hit%d".formatted(blow), 4, 2, level -> {
                });
                this.add(null, 8);
            }
            this.add(name + "_after", 40);
            this.add(name + "_close", 5, "tp @s 0.5 64.4 -4.6 0 14");
            this.add(name + "_near", 5, "tp @s 4.5 64 -2.4 0 30");
            this.add(name + "_stains", 20, level -> level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(-16, 58, -16, 16, 70, 16)).forEach(net.minecraft.world.entity.Entity::discard), "tp @s 0.5 65.5 -5 0 35");
        });
        if (has.test("blood_sword")) {
            clean.run();
            this.add(null, 30, "gamemode survival", "item replace entity @s weapon.mainhand with iron_sword", "tp @s 0.5 63 -2 0 10", "summon the_brine:copper_blaze 0.5 63 0.5 " + still);
            for (int blow = 0; blow < 3; blow++) this.add("blood_sword_%d".formatted(blow), 14, level -> level.players().get(0).attack(level.getEntities(Content.blaze(io.github.ashrielv.thebrine.metal.Metal.COPPER), mob -> true).get(0)));
            this.add("blood_sword_after", 30, "kill @e[type=!player]");
            this.add(null, 2, "clear @s", "gamemode spectator");
        }
        if (has.test("blood_water")) {
            clean.run();
            // The camera is in there too.
            this.add(null, 40, "fill -7 63 -7 8 68 7 glass", "fill -6 63 -6 7 67 6 water", "tp @s 0.5 64 -4.5 0 6", "summon the_brine:brine 2 64 0.5 " + still, "summon cow -1 64 0.5 " + still);
            for (int blow = 0; blow < 3; blow++) {
                this.add(null, 6, Shots::hitAll);
                this.series("blood_water_%d".formatted(blow), 3, 6, level -> {
                });
            }
            this.add(null, 2, "fill -7 63 -7 8 68 7 air");
        }
    }

    private static void hitAll(ServerLevel level) {
        level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(-16, 58, -16, 16, 70, 16)).forEach(mob -> {
            mob.invulnerableTime = 0;
            mob.setHealth(mob.getMaxHealth());
            mob.hurt(level.damageSources().playerAttack(level.players().get(0)), 6);
        });
    }

    /** What only those of tin do. */
    private void planTin(java.util.function.Predicate<String> has) {
        String foe = "{NoAI:1b,Silent:1b,Rotation:[90f,0f],Health:900f,attributes:[{id:\"minecraft:generic.max_health\",base:900}]}", clean = "fill -16 63 -16 16 66 8 air replace fire";
        for (String kind : List.of("flicker", "blaze")) {
            int rods = kind.equals("flicker") ? 8 : 12;
            String mob = "tin_" + kind;
            if (has.test(mob + "_wobble")) {
                // From whole to nearly nothing.
                this.wipe();
                List<String> summons = new ArrayList<>(List.of(clean, "tp @s 0.5 62.9 -4.6 0 2"));
                int[] left = rods == 8 ? new int[]{8, 6, 4, 2, 1} : new int[]{12, 8, 5, 2, 1};
                for (int i = 0; i < 5; i++) summons.add("summon the_brine:%s %s 63.1 0.5 {NoAI:1b,Rotation:[180f,0f],Rods:%d}".formatted(mob, 4.3 - i * 1.9, (1 << rods) - (1 << rods - left[i])));
                this.add(null, 30, summons.toArray(String[]::new));
                this.series(mob + "_wobble", 8, 3, level -> {
                });
            }
            if (has.test(mob + "_scatter")) {
                this.wipe();
                this.add(null, 5, clean, "tp @s 1.5 63.6 -5.6 0 14");
                this.add(null, 14, "summon the_brine:%s 0.5 63.1 0.5 {Rotation:[90f,0f]}".formatted(mob), "summon iron_golem -3.5 63 0.5 " + foe.replace("90f", "-90f"));
                this.series(mob + "_scatter", 40, 3, level -> level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(-5, 60, -5, 5, 68, 5),
                        one -> one instanceof io.github.ashrielv.thebrine.metal.TinMob).forEach(one -> one.hurt(level.damageSources().mobAttack(golem(level)), 90)));
            }
        }
        this.fight(has, "tin_flicker", 4.2, "throw", 7, 26, 30, 2);
        this.fight(has, "tin_blaze", 4.6, "sling", 7, 20, 30, 2);
        if (has.test("tin_blaze_shriek")) {
            this.wipe();
            this.add(null, 5, clean, "tp @s 0.2 63.4 -4.4 0 6");
            this.add(null, 10, "summon the_brine:tin_blaze -2.5 63.4 0.5 {Rotation:[-90f,0f],Rods:4081}", "summon iron_golem 4.5 63 0.5 " + foe);
            this.series("tin_blaze_shriek", 24, 2, level -> {
                var blaze = level.getEntities(Content.blaze(io.github.ashrielv.thebrine.metal.Metal.TIN), mob -> true).get(0);
                blaze.setTarget(golem(level));
                force(blaze, io.github.ashrielv.thebrine.metal.Move.SHRIEK);
            });
        }
        if (has.test("tin_roll")) {
            // Along the camera, so that one can see them turn.
            this.wipe();
            this.add(null, 5, clean, "tp @s 0.5 62.2 -3.2 0 10");
            this.add(null, 12, "summon the_brine:tin_flicker 7 63 0.5 {NoAI:1b,Rotation:[90f,0f]}", "setblock 2 63 0 stone_slab");
            this.series("tin_roll", 30, 1, level -> {
                var flicker = (io.github.ashrielv.thebrine.metal.TinFlicker) level.getEntities(Content.flicker(io.github.ashrielv.thebrine.metal.Metal.TIN), mob -> true).get(0);
                try {
                    var launch = io.github.ashrielv.thebrine.metal.Rods.class.getDeclaredMethod("launch", ServerLevel.class, int.class, net.minecraft.world.phys.Vec3.class, net.minecraft.world.phys.Vec3.class, float.class, int.class);
                    launch.setAccessible(true);
                    for (int i = 0; i < 6; i++) launch.invoke(flicker.rods(), level, i, new net.minecraft.world.phys.Vec3(-3 - i * 0.9, 63.3, i % 2 * 0.8), net.minecraft.world.phys.Vec3.ZERO, 0F, 0);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            });
        }
        if (has.test("tin_fetch")) {
            this.wipe();
            this.add(null, 5, clean, "gamemode survival", "tp @s 0.5 63 -5 0 8");
            this.add(null, 5, level -> {
                var blaze = Content.blaze(io.github.ashrielv.thebrine.metal.Metal.TIN).create(level);
                blaze.moveTo(-1.5, 63.6, 0.5, 180, 0);
                blaze.setData(Content.BOND, new io.github.ashrielv.thebrine.pet.Bond(level.players().get(0).getUUID(), io.github.ashrielv.thebrine.pet.Bond.Order.STAY, blaze.blockPosition(), 0, java.util.Optional.empty()));
                level.addFreshEntity(blaze);
                String[] things = {"diamond", "emerald", "iron_pickaxe", "blaze_rod"};
                for (int i = 0; i < 4; i++) level.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(level, 0.5 + i * 1.3, 63.2, 1.5 + i % 2 * 2, new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.withDefaultNamespace(things[i])))));
            });
            this.series("tin_fetch", 30, 4, level -> {
            });
            this.add(null, 2, "clear @s", "gamemode spectator");
        }
    }

    /** What only those of zinc do. */
    private void planZinc(java.util.function.Predicate<String> has) {
        String still = "{NoAI:1b,Silent:1b,Rotation:[%sf,0f],Health:900f,attributes:[{id:\"minecraft:generic.max_health\",base:900}]}", clean = "fill -16 63 -16 16 90 8 air replace fire";
        String weak = "{Silent:1b,Rotation:[%sf,0f],Health:200f,attributes:[{id:\"minecraft:generic.max_health\",base:200},{id:\"minecraft:generic.movement_speed\",base:0},{id:\"minecraft:generic.follow_range\",base:0}]}";
        var zinc = io.github.ashrielv.thebrine.metal.Metal.ZINC;
        // Name, who it sits on, how far away the camera is and how high.
        for (String[] ride : new String[][]{{"zinc_ride", "husk", "3.2", "63"}, {"zinc_ride_big", "ravager", "4.6", "63.4"}, {"zinc_ride_wide", "spider", "3.4", "62.9"}}) {
            if (!has.test(ride[0])) continue;
            this.wipe();
            this.add(null, 5, clean, "tp @s 0.5 %s %s 0 4".formatted(ride[3], 0.5 - Double.parseDouble(ride[2])));
            this.add(null, 60, "summon %s 0.5 63 0.5 ".formatted(ride[1]) + still.formatted(200).replace("{NoAI", "{Passengers:[{id:\"the_brine:zinc_flicker\"}],NoAI"));
            this.series(ride[0], 6, 5, level -> {
            });
            this.series(ride[0] + "_hit", 9, 1, level -> zincFlicker(level).ward().hurt(level.damageSources().generic(), 30));
        }
        if (has.test("zinc_stack")) {
            this.wipe();
            this.add(null, 5, clean, "tp @s 0.5 63.4 -3.6 0 2");
            this.add(null, 60, "summon husk 0.5 63 0.5 " + still.formatted(200).replace("{NoAI", "{Passengers:[{id:\"the_brine:zinc_flicker\",Passengers:[{id:\"the_brine:zinc_flicker\",Passengers:[{id:\"the_brine:zinc_flicker\"}]}]}],NoAI"));
            this.series("zinc_stack", 4, 8, level -> {
            });
        }
        if (has.test("zinc_mount")) {
            this.wipe();
            this.add(null, 5, clean, "tp @s -0.6 62.9 -3.8 0 3");
            this.add(null, 5, "summon husk 1.5 63 0.5 " + still.formatted(90));
            this.series("zinc_mount", 60, 1, level -> {
            }, "summon the_brine:zinc_flicker -2.5 63.1 0.5 {Rotation:[-90f,0f]}");
        }
        if (has.test("zinc_snort")) {
            this.wipe();
            this.add(null, 5, clean, "tp @s 0.5 63.3 -3 0 0");
            this.add(null, 60, "summon husk 0.5 63 0.5 " + still.formatted(180).replace("{NoAI", "{Passengers:[{id:\"the_brine:zinc_flicker\"}],NoAI"));
            this.series("zinc_snort", 34, 1, level -> zincFlicker(level).ward().kill());
        }
        if (has.test("zinc_zip")) {
            this.wipe();
            this.add(null, 5, clean, "tp @s 0.5 62.7 -4.6 0 2");
            this.add(null, 10, "summon the_brine:zinc_flicker -3.5 63.1 0.5 {Rotation:[-90f,0f]}");
            this.series("zinc_zip", 34, 1, level -> {
                try {
                    var dart = io.github.ashrielv.thebrine.metal.ZincFlicker.class.getDeclaredMethod("dart", net.minecraft.world.phys.Vec3.class);
                    dart.setAccessible(true);
                    DevTest.LOG.info("darts: {}", dart.invoke(zincFlicker(level), new net.minecraft.world.phys.Vec3(3.5, 63, 0.5)));
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            });
        }
        if (has.test("zinc_first")) {
            this.wipe();
            this.add(null, 5, clean, "gamemode survival", "tp @s 0.5 63 -5 0 0", "item replace entity @s weapon.mainhand with iron_sword", "summon husk 0.5 63 1.5 " + still.formatted(180));
            this.add(null, 80, level -> {
                var pet = Content.flicker(zinc).create(level);
                pet.moveTo(0.5, 63, -4, 180, 0);
                pet.setData(Content.BOND, new io.github.ashrielv.thebrine.pet.Bond(level.players().get(0).getUUID(), io.github.ashrielv.thebrine.pet.Bond.Order.FOLLOW, pet.blockPosition(), 0, java.util.Optional.empty()));
                level.addFreshEntity(pet);
            });
            this.series("zinc_first", 8, 4, level -> {
            });
            this.series("zinc_first_hit", 6, 1, level -> level.players().get(0).hurt(level.damageSources().generic(), 3));
            this.add("third_person_ride", 10);
            // Clicking ahead does nothing, clicking while looking up makes it get off.
            for (int pitch : new int[]{0, -75}) {
                this.add(null, 5, "tp @s ~ ~ ~ 0 " + pitch);
                this.add(null, 12, level -> MC.execute(() -> net.minecraft.client.KeyMapping.click(MC.options.keyUse.getKey())));
                this.add(null, 1, level -> DevTest.LOG.info("CLICK at {}: {}, {}", pitch, level.players().get(0).getFirstPassenger(), io.github.ashrielv.thebrine.pet.Bond.of(zincFlicker(level)).order()));
            }
            this.add(null, 5, "clear @s", "gamemode spectator");
        }
        if (has.test("zinc_bat")) {
            this.wipe();
            this.add(null, 5, clean, "tp @s 0.5 63.2 -3.9 0 0");
            this.add(null, 30, "summon the_brine:zinc_blaze 0.5 63.4 0.5 {Rotation:[90f,0f]}");
            this.series("zinc_bat", 36, 1, level -> {
                var blaze = level.getEntities(Content.blaze(zinc), mob -> true).get(0);
                for (int i = 0; i < 3; i++) {
                    var arrow = new net.minecraft.world.entity.projectile.Arrow(EntityType.ARROW, level);
                    var from = blaze.getBoundingBox().getCenter().add(i == 1 ? 14 : -10 - i * 7, 0.4, i - 1);
                    arrow.setPos(from);
                    arrow.setDeltaMovement(blaze.getBoundingBox().getCenter().add(0, i * 0.3, 0).subtract(from).normalize().scale(1.8));
                    level.addFreshEntity(arrow);
                }
            });
        }
        if (has.test("zinc_swat")) {
            this.wipe();
            this.add(null, 5, clean, "tp @s 0.2 63.3 -4 0 4");
            this.add(null, 10, "summon the_brine:zinc_blaze -1.2 63.4 0.5 {Rotation:[-90f,0f]}", "summon ravager 1.9 63 0.5 " + still.formatted(90));
            this.series("zinc_swat", 26, 1, level -> level.getEntities(Content.blaze(zinc), mob -> true).get(0).setTarget(level.getEntities(EntityType.RAVAGER, mob -> true).get(0)));
        }
        // The camera, a pool of lava or none, pictures, and ticks between them.
        for (Object[] cage : new Object[][]{{"zinc_cage", "tp @s -3.8 63.4 -4.2 0 4", true, 26, 1}, {"zinc_toss", "tp @s 3.5 65 -9.5 0 6", true, 60, 2}, {"zinc_up", "tp @s 0.5 63 -14 0 -25", false, 50, 3}, {"zinc_swing", "tp @s 1.6 66.6 -3.9 0 4", true, 84, 1}}) {
            if (!has.test((String) cage[0])) continue;
            this.wipe();
            this.add(null, 5, clean, (String) cage[1], (boolean) cage[2] ? "fill 8 61 -1 11 62 2 lava" : "fill 8 61 -1 11 62 2 smooth_stone");
            this.add(null, 10, "summon the_brine:zinc_blaze -5 63.4 0.5 {Rotation:[-90f,0f]}", "summon husk -2.6 63 0.5 " + weak.formatted(90));
            this.series((String) cage[0], (int) cage[3], (int) cage[4], level -> level.getEntities(Content.blaze(zinc), mob -> true).get(0).setTarget(level.getEntities(EntityType.HUSK, mob -> true).get(0)));
            this.add(null, 2, "fill 8 61 -1 11 62 2 smooth_stone");
        }
    }

    private static io.github.ashrielv.thebrine.metal.ZincFlicker zincFlicker(ServerLevel level) {
        return (io.github.ashrielv.thebrine.metal.ZincFlicker) level.getEntities(Content.flicker(io.github.ashrielv.thebrine.metal.Metal.ZINC), mob -> true).get(0);
    }

    /** What only those of aluminum do. */
    private void planAluminum(java.util.function.Predicate<String> has) {
        var aluminum = io.github.ashrielv.thebrine.metal.Metal.ALUMINUM;
        String clean = "fill -16 63 -16 16 72 8 air replace fire", foe = "{NoAI:1b,Silent:1b,Rotation:[90f,0f],Health:900f,attributes:[{id:\"minecraft:generic.max_health\",base:900}]}";
        if (has.test("aluminum_idle")) {
            this.wipe();
            this.add(null, 5, clean, "tp @s 0.5 63.3 -4 0 4");
            this.add(null, 50, "summon the_brine:aluminum_flicker 2 63 0.5 {NoAI:1b,Rotation:[160f,0f]}", "summon the_brine:aluminum_blaze -1 63.6 0.5 {NoAI:1b,Rotation:[200f,0f]}");
            this.series("aluminum_idle", 8, 3, level -> {
            });
        }
        // From the side, and with the camera going along: which one, how far away the target is, how far away the camera is, and pictures.
        for (Object[] scene : new Object[][]{{"aluminum_leap", false, 7.0, 0.0, 100}, {"aluminum_leap_close", false, 7.0, 2.6, 100}, {"aluminum_pass", true, 9.0, 0.0, 120}, {"aluminum_pass_close", true, 9.0, 3.4, 120}}) {
            String name = (String) scene[0];
            boolean blaze = (boolean) scene[1];
            double distance = (double) scene[2], close = (double) scene[3];
            if (!has.test(name)) continue;
            this.wipe();
            this.add(null, 5, clean, blaze ? "tp @s 0.5 65.5 -11 0 6" : "tp @s -0.5 65.6 -8 0 3");
            this.add(null, blaze ? 25 : 10, "summon the_brine:aluminum_%s %s %s 0.5 {Rotation:[-90f,0f]}".formatted(blaze ? "blaze" : "flicker", -distance / 2, blaze ? 67 : 63), "summon iron_golem %s 63 0.5 ".formatted(distance / 2) + foe);
            for (int i = 0; i < (int) scene[4]; i++) {
                boolean first = i == 0;
                this.add("%s_%03d".formatted(name, i), 1, level -> {
                    var mob = metalMob(level, aluminum, blaze);
                    if (first) mob.setTarget(golem(level));
                    if (close > 0) level.players().get(0).teleportTo(level, mob.getX(), Math.max(mob.getY() - 0.8, 62.2), mob.getZ() - close, 0, 0);
                });
            }
        }
        for (String name : new String[]{"aluminum_updraft", "aluminum_retort", "aluminum_grounded"}) if (has.test(name)) {
            boolean retort = name.endsWith("retort"), grounded = name.endsWith("grounded");
            this.wipe();
            this.add(null, 5, clean, "fill -4 63 -8 4 66 4 air", grounded ? "tp @s 0.5 64.2 -2.6 0 25" : "tp @s 0.5 64.5 -9 0 -3");
            this.add(null, grounded ? 20 : 5, "summon the_brine:aluminum_blaze 0.5 %s 0.5 {Rotation:[180f,0f]}".formatted(grounded ? "64" : "68"), grounded ? "time set 6000" : "summon husk 0.5 63 0.5 {PersistenceRequired:1b,Silent:1b,Health:500f,attributes:[{id:\"minecraft:generic.max_health\",base:500},{id:\"minecraft:generic.movement_speed\",base:0}]}",
                    grounded ? "time set 6000" : "summon pig 3.5 63 1.5", grounded ? "time set 6000" : "summon pig -2.5 63 2.5");
            for (int i = 0; i < (grounded ? 60 : 110); i++) {
                int tick = i;
                this.add("%s_%03d".formatted(name, i), 1, level -> {
                    var mob = (io.github.ashrielv.thebrine.metal.AluminumBlaze) metalMob(level, aluminum, true);
                    if (grounded) {
                        if (tick == 0) {
                            mob.setPos(0.5, 64.2, 0.5);
                            mob.setDeltaMovement(0, 0, 0);
                        }
                        noAir(mob, tick > 5);
                        return;
                    }
                    if (tick == 0) force(mob, io.github.ashrielv.thebrine.metal.Move.UPDRAFT);
                    for (var husk : level.getEntitiesOfClass(net.minecraft.world.entity.monster.Husk.class, mob.getBoundingBox().inflate(30))) {
                        mob.setTarget(husk);
                        if (retort && tick == 50) mob.hurt(level.damageSources().mobAttack(husk), 1);
                    }
                });
            }
        }
        if (has.test("aluminum_slip")) {
            this.wipe();
            this.add(null, 5, clean, "tp @s 0.5 64.4 -3 0 0");
            this.add(null, 5, "summon the_brine:aluminum_blaze -1.5 64.4 0.5 {NoAI:1b,Rotation:[-90f,0f]}");
            double[] state = {-3.5, 0.26};
            for (int i = 0; i < 46; i++) {
                int tick = i;
                this.add("aluminum_slip_%02d".formatted(i), 1, level -> {
                    // It turns back as quickly as it does by itself.
                    state[1] += ((tick < 14 ? 0.26 : -0.26) - state[1]) * 0.12;
                    metalMob(level, aluminum, true).setPos(state[0] += state[1], 64.4, 0.5);
                });
            }
        }
        if (has.test("aluminum_swim")) {
            this.wipe();
            this.add(null, 5, clean, "tp @s 0.5 65 -5 0 0");
            this.add(null, 30, "summon the_brine:aluminum_blaze 0.5 65 0.5 {Rotation:[-90f,0f]}");
            for (int i = 0; i < 80; i++) this.add("aluminum_swim_%03d".formatted(i), 2, level -> {
                var mob = metalMob(level, aluminum, true);
                level.players().get(0).teleportTo(level, mob.getX(), Math.max(mob.getY() - 0.8, 62.2), mob.getZ() - 3.4, 0, 0);
            });
        }
        for (boolean blaze : new boolean[]{false, true}) {
            String name = blaze ? "aluminum_bend" : "aluminum_wheel";
            if (!has.test(name)) continue;
            this.wipe();
            this.add(null, 5, clean, blaze ? "tp @s 0.5 66 -9 0 12" : "tp @s 4 63.2 0.5 90 0");
            this.add(null, 20, "summon the_brine:aluminum_%s 0.5 63.4 0.5 {Rotation:[90f,0f]}".formatted(blaze ? "blaze" : "flicker"));
            this.series(name, blaze ? 24 : 22, 1, level -> {
                var mob = metalMob(level, aluminum, blaze);
                for (int i = 0; i < (blaze ? 6 : 1); i++) {
                    var arrow = new net.minecraft.world.entity.projectile.Arrow(EntityType.ARROW, level);
                    var from = mob.getBoundingBox().getCenter().add(-14 - i * 0.6, 0.6, blaze ? (i - 2.5) * 0.25 : 0);
                    arrow.setPos(from);
                    arrow.setDeltaMovement(mob.getBoundingBox().getCenter().add(0, 0.3, blaze ? (i - 2.5) * 0.2 : 0).subtract(from).normalize().scale(1.6));
                    level.addFreshEntity(arrow);
                }
            });
        }
    }

    /** What only those of electrum do. */
    private void planElectrum(java.util.function.Predicate<String> has) {
        var electrum = io.github.ashrielv.thebrine.metal.Metal.ELECTRUM;
        String clean = "fill -16 63 -16 16 80 16 air replace smooth_stone", foe = "{NoAI:1b,Silent:1b,Rotation:[%sf,0f],Health:900f,attributes:[{id:\"minecraft:generic.max_health\",base:900}]}";
        if (has.test("electrum_idle")) {
            this.wipe();
            this.add(null, 5, clean, "tp @s 0.5 63.3 -4 0 4");
            this.add(null, 50, "summon the_brine:electrum_flicker 2 63 0.5 {NoAI:1b,Rotation:[160f,0f]}", "summon the_brine:electrum_blaze -1 63.6 0.5 {NoAI:1b,Rotation:[200f,0f]}");
            this.series("electrum_idle", 16, 2, level -> {
            });
        }
        // The camera, the time, and whether it is dragged along with it.
        for (Object[] scene : new Object[][]{{"electrum_zap", "tp @s -0.6 63.6 -5.6 0 4", false, "6000"}, {"electrum_zap_close", "tp @s 1 63.4 -2.2 45 4", true, "6000"}, {"electrum_zap_night", "tp @s -0.6 63.6 -5.6 0 4", false, "18000"}}) {
            if (!has.test((String) scene[0])) continue;
            this.wipe();
            this.add(null, 5, clean, (String) scene[1], "time set " + scene[3]);
            this.add(null, 10, "summon the_brine:electrum_flicker -3 63 0.5 {Rotation:[-90f,0f]}", "summon iron_golem 3.6 63 0.5 " + foe.formatted(90));
            for (int i = 0; i < 40; i++) {
                boolean first = i == 0;
                this.add("%s_%03d".formatted(scene[0], i), 1, level -> {
                    var mob = metalMob(level, electrum, false);
                    if (first) mob.setTarget(golem(level));
                    if ((boolean) scene[2]) {
                        var ahead = net.minecraft.world.phys.Vec3.directionFromRotation(0, mob.yHeadRot + 55).scale(2.1);
                        level.players().get(0).teleportTo(level, mob.getX() + ahead.x, 62.2, mob.getZ() + ahead.z, mob.yHeadRot + 55 + 180, 2);
                    }
                });
            }
            this.add(null, 2, "time set 6000");
        }
        if (has.test("electrum_blink")) {
            this.wipe();
            // Between two walls that nobody sees, so that it goes to the side.
            this.add(null, 5, clean, "tp @s -0.5 64.2 -5.5 0 6", "fill -16 63 -2 16 66 -2 barrier", "fill -16 63 3 16 66 3 barrier");
            this.add(null, 20, "summon the_brine:electrum_flicker 2 63 0.5 {Rotation:[-90f,0f]}", "summon iron_golem 4.2 63 0.5 " + foe.formatted(90));
            for (int i = 0; i < 80; i++) this.add("electrum_blink_%03d".formatted(i), 1, level -> {
                var mob = metalMob(level, electrum, false);
                mob.setTarget(golem(level));
                if (mob.tickCount == 26) mob.hurt(level.damageSources().mobAttack(golem(level)), 1);
            });
            this.add(null, 2, "fill -16 63 -2 16 66 3 air replace barrier");
        }
        for (Object[] scene : new Object[][]{{"electrum_square", "tp @s 1.2 67 -5.6 0 30", false, "6000"}, {"electrum_square_night", "tp @s 1.2 67 -5.6 0 30", false, "18000"}, {"electrum_tetra", "tp @s 0.5 65.2 -7 0 3", true, "6000"}, {"electrum_snare_close", "", false, "6000"}}) {
            if (!has.test((String) scene[0])) continue;
            boolean close = ((String) scene[1]).isEmpty();
            this.wipe();
            this.add(null, 5, clean, close ? "tp @s -2 64 -3 0 4" : (String) scene[1], "time set " + scene[3]);
            if ((boolean) scene[2]) this.add(null, 5, "fill -12 70 -4 12 70 8 smooth_stone");
            this.add(null, 5, "summon the_brine:electrum_blaze -5 63.4 0.5 {Rotation:[-90f,0f]}", "summon iron_golem 3 63 0.5 " + foe.formatted(90));
            for (int i = 0; i < 110; i++) {
                boolean first = i == 0;
                this.add("%s_%03d".formatted(scene[0], i), 1, level -> {
                    var mob = metalMob(level, electrum, true);
                    if (first) mob.setTarget(golem(level));
                    if (close) level.players().get(0).teleportTo(level, mob.getX() + 2, Math.max(mob.getY() - 0.6, 62.2), mob.getZ() - 3, 33, 0);
                });
            }
            this.add(null, 2, "time set 6000", clean);
        }
        for (String name : new String[]{"electrum_sea", "electrum_sea_low"}) if (has.test(name)) {
            this.wipe();
            this.add(null, 5, clean, "fill -12 61 0 12 62 14 water", name.endsWith("low") ? "tp @s 1.2 64.2 -5.6 0 6" : "tp @s 1.2 68 -5.6 0 34", "time set 6000");
            this.add(null, 5, "summon the_brine:electrum_blaze -5 63.4 4.5 {Rotation:[-90f,0f]}", "summon iron_golem 3 62 4.5 " + foe.formatted(90));
            for (int i = 0; i < 110; i++) {
                boolean first = i == 0;
                this.add("%s_%03d".formatted(name, i), 1, level -> {
                    if (first) metalMob(level, electrum, true).setTarget(golem(level));
                });
            }
            this.add(null, 2, clean, "fill -12 61 0 12 62 14 smooth_stone");
        }
        if (has.test("electrum_escape")) {
            this.wipe();
            this.add(null, 5, clean, "tp @s 0.5 66 -13 0 8");
            this.add(null, 5, "summon the_brine:electrum_blaze 4 63.4 0.5 {Rotation:[90f,0f]}", "summon iron_golem 9 63 0.5 " + foe.formatted(90));
            this.add(null, 1, level -> metalMob(level, electrum, true).setTarget(golem(level)));
            // It takes a while until it has hidden one.
            for (int i = 0; i < 400; i++) this.add(i > 390 ? "electrum_hide_%03d".formatted(i) : null, 1, level -> {
            });
            for (int i = 0; i < 34; i++) {
                boolean first = i == 0;
                this.add("electrum_escape_%03d".formatted(i), 1, level -> {
                    if (first) metalMob(level, electrum, true).hurt(level.damageSources().mobAttack(golem(level)), 500);
                });
            }
        }
    }

    /** What only those of nickel do. */
    private void planNickel(java.util.function.Predicate<String> has) {
        var nickel = io.github.ashrielv.thebrine.metal.Metal.NICKEL;
        String clean = "fill -16 63 -16 16 80 16 air replace smooth_stone", foe = "{NoAI:1b,Silent:1b,Rotation:[%sf,0f],Health:900f,attributes:[{id:\"minecraft:generic.max_health\",base:900}]}";
        for (String kind : List.of("day", "night")) if (has.test("nickel_shine_" + kind)) {
            this.wipe();
            this.add(null, 5, clean, "tp @s 0.5 63.3 -3.4 0 4", "time set " + (kind.equals("day") ? "6000" : "18000"));
            this.add(null, 50, "summon the_brine:nickel_flicker 1.6 63 0.5 {NoAI:1b,Rotation:[160f,0f]}", "summon the_brine:nickel_blaze -0.8 63.4 0.5 {NoAI:1b,Rotation:[200f,0f]}");
            this.series("nickel_shine_" + kind, 20, 1, level -> {
                for (boolean blaze : new boolean[]{false, true}) metalMob(level, nickel, blaze).addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 100));
            });
            this.add(null, 2, "time set 6000");
        }
        // The camera, the time, ticks between pictures, and whether it follows the Flicker.
        for (Object[] scene : new Object[][]{{"nickel_reach", "tp @s 0.5 66 -11.5 0 12", "6000", 3, false}, {"nickel_reach_night", "tp @s 0.5 66 -11.5 0 12", "18000", 3, false}, {"nickel_reach_close", "", "6000", 1, true}, {"nickel_strike", "tp @s 4.6 64.2 -4 0 5", "6000", 1, false}}) {
            if (!has.test((String) scene[0])) continue;
            this.wipe();
            this.add(null, 5, clean, "tp @s 0.5 66 -11.5 0 12", "time set " + scene[2]);
            this.add(null, 5, "summon the_brine:nickel_flicker -8 63 0.5 {Rotation:[-90f,0f]}", "summon iron_golem 6 63 0.5 " + foe.formatted(90));
            if (!((String) scene[1]).isEmpty()) this.add(null, 1, (String) scene[1]);
            for (int i = 0; i < 60; i++) {
                boolean first = i == 0;
                this.add("%s_%03d".formatted(scene[0], i), (int) scene[3], level -> {
                    var mob = metalMob(level, nickel, false);
                    if (first) mob.setTarget(golem(level));
                    if ((boolean) scene[4]) {
                        var ahead = net.minecraft.world.phys.Vec3.directionFromRotation(0, mob.yHeadRot + 50).scale(2.6);
                        level.players().get(0).teleportTo(level, mob.getX() + ahead.x, 62.5, mob.getZ() + ahead.z, mob.yHeadRot + 50 + 180, 4);
                    }
                });
            }
            this.add(null, 2, "time set 6000");
        }
        if (has.test("nickel_spin")) {
            this.wipe();
            this.add(null, 5, clean, "tp @s 0.5 66 -11.5 0 12");
            this.add(null, 60, "summon the_brine:nickel_flicker -8 63 0.5 {Rotation:[-90f,0f]}", "summon iron_golem 6 63 0.5 " + foe.formatted(90));
            this.add(null, 45, level -> metalMob(level, nickel, false).setTarget(golem(level)));
            for (int i = 0; i < 64; i++) {
                boolean first = i == 0;
                this.add("nickel_spin_%03d".formatted(i), 1, level -> {
                    var mob = metalMob(level, nickel, false);
                    if (first) level.getEntities(Content.NICKEL_ROD.get(), rod -> true).forEach(rod -> rod.hurt(level.damageSources().mobAttack(golem(level)), 6));
                    var ahead = net.minecraft.world.phys.Vec3.directionFromRotation(0, mob.yHeadRot + 40).scale(3);
                    level.players().get(0).teleportTo(level, mob.getX() + ahead.x, 62.5, mob.getZ() + ahead.z, mob.yHeadRot + 40 + 180, 4);
                });
            }
        }
        if (has.test("nickel_pincer")) {
            this.wipe();
            this.add(null, 5, clean, "tp @s 4.5 66.5 -7 -8 22");
            this.add(null, 5, "summon the_brine:nickel_flicker -8 63 0.5 {Rotation:[-90f,0f]}", "summon husk 6 63 0.5 {NoAI:1b,Silent:1b,Rotation:[90f,0f],HandItems:[{id:\"minecraft:shield\",count:1},{}],Health:900f,attributes:[{id:\"minecraft:generic.max_health\",base:900}]}");
            for (int i = 0; i < 70; i++) this.add("nickel_pincer_%03d".formatted(i), 1, level -> {
                var husk = level.getEntities(EntityType.HUSK, entity -> true).get(0);
                if (!husk.isUsingItem()) husk.startUsingItem(net.minecraft.world.InteractionHand.MAIN_HAND);
                metalMob(level, nickel, false).setTarget(husk);
            });
        }
        // Things and blocks; the camera, the time, and whether it follows the blaze.
        for (Object[] scene : new Object[][]{{"nickel_heave", "tp @s -1.5 65.6 -8 0 12", "6000", false}, {"nickel_heave_night", "tp @s -1.5 65.6 -8 0 12", "18000", false}, {"nickel_heave_close", "", "6000", true}, {"nickel_place", "tp @s 4.5 66 -9.5 0 14", "6000", false}, {"nickel_arms", "tp @s 0.5 66 -11.5 0 12", "6000", false}, {"nickel_arms_close", "", "6000", true}}) {
            if (!has.test((String) scene[0])) continue;
            this.wipe();
            this.add(null, 5, clean, "tp @s -1.5 65.6 -8 0 12", "time set " + scene[2]);
            boolean arms = ((String) scene[0]).startsWith("nickel_arms");
            // What it has thrown in the scene before this one.
            this.add(null, 1, "kill @e[type=item]", "kill @e[type=the_brine:scrap]");
            this.add(null, 3, "kill @e[type=item]");
            if (!arms) {
                this.add(null, 5, "setblock -7 62 -2 iron_block", "setblock -6 62 -2 iron_ore", "setblock -3 62 3 basalt", "setblock -2 62 3 iron_block", "setblock -8 63 3 lantern", "setblock -5 62 -3 raw_iron_block",
                        "summon item -6 63 3 {Item:{id:\"minecraft:iron_sword\",count:1}}", "summon item -3 63 -2 {Item:{id:\"minecraft:iron_axe\",count:1}}", "summon item -8 63 0 {Item:{id:\"minecraft:shield\",count:1}}", "summon item -4 63 4 {Item:{id:\"minecraft:netherite_sword\",count:1}}");
            }
            this.add(null, 5, "summon the_brine:nickel_blaze %s 63.4 0.5 {Rotation:[-90f,0f]}".formatted(arms ? -8 : -5), "summon iron_golem 4 63 0.5 " + foe.formatted(90));
            for (int i = 0; i < 130; i++) {
                boolean first = i == 0;
                this.add("%s_%03d".formatted(scene[0], i), 1, level -> {
                    var mob = metalMob(level, nickel, true);
                    if (first) mob.setTarget(golem(level));
                    if ((boolean) scene[3]) {
                        var ahead = net.minecraft.world.phys.Vec3.directionFromRotation(0, mob.yHeadRot + 40).scale(4.2);
                        level.players().get(0).teleportTo(level, mob.getX() + ahead.x, 62.8, mob.getZ() + ahead.z, mob.yHeadRot + 40 + 180, 0);
                    }
                });
            }
            this.add(null, 2, "time set 6000", "fill -16 62 -16 16 62 16 smooth_stone");
        }
        // With Iron's Arms 'n Artifice. The hat, how many guns, from where, and the time.
        String[] arsenal = {"musket", "blunderbuss", "flintlock", "clockwork_rifle", "six_shooter", "arquebus", "blackpowder_revolver"};
        for (Object[] scene : new Object[][]{{"gunslinger", "cowboy_hat", 3, "tp @s -1.5 64.6 -4.5 35 0", "6000"}, {"gunslinger_front", "cowboy_hat", 4, "tp @s 1.5 64.2 0.5 90 -4", "6000"}, {"gunslinger_back", "tricorne", 0, "tp @s -8.5 65.5 -3 -45 10", "6000"}, {"gunslinger_night", "tricorne", 0, "tp @s -1.5 64.6 -4.5 35 0", "18000"}}) {
            if (!has.test((String) scene[0])) continue;
            this.wipe();
            this.add(null, 5, clean, (String) scene[3], "time set " + scene[4]);
            this.add(null, 1, "kill @e[type=item]", "kill @e[type=the_brine:scrap]");
            this.add(null, 3, "kill @e[type=item]");
            for (int i = 0; i < 3; i++) this.add(null, 1, "summon item %s 63 3.5 {Item:{id:\"irons_artifice:%s\",count:1}}".formatted(-6 + i, arsenal[(int) scene[2] + i]));
            this.add(null, 60, "summon the_brine:nickel_blaze -5 63.4 0.5 {Rotation:[-90f,0f],ArmorItems:[{},{},{},{id:\"irons_artifice:%s\",count:1}],attributes:[{id:\"minecraft:generic.movement_speed\",base:0}]}".formatted(scene[1]));
            this.add(scene[0] + "_rest", 1);
            // It has to let go of one of them for these.
            this.add(null, 1, "summon item -3 63 -2.5 {Item:{id:\"irons_artifice:bullet\",count:64}}");
            for (int i = 0; i < 30; i++) this.add("%s_sweep_%03d".formatted(scene[0], i), 1);
            this.add(null, 10);
            this.add(null, 2, "summon iron_golem 9 63 0.5 " + foe.formatted(90));
            for (int i = 0; i < 80; i++) this.add("%s_%03d".formatted(scene[0], i), 2, level -> metalMob(level, nickel, true).setTarget(golem(level)));
            this.add(null, 2, "time set 6000");
        }
    }

    /** What only those of invar do. */
    private void planInvar(java.util.function.Predicate<String> has) {
        var invar = io.github.ashrielv.thebrine.metal.Metal.INVAR;
        String clean = "fill -16 63 -16 16 80 16 air replace smooth_stone", floor = "fill -16 58 -16 16 62 16 smooth_stone", foe = "{NoAI:1b,Silent:1b,Rotation:[90f,0f],Health:900f,attributes:[{id:\"minecraft:generic.max_health\",base:900}]}";
        String slow = "attributes:[{id:\"minecraft:generic.movement_speed\",base:0}]";
        if (has.test("invar_look")) {
            this.wipe();
            this.add(null, 5, clean, "tp @s 0.5 63.3 -3.4 0 4", "time set 6000");
            this.add("invar_look", 40, "summon the_brine:invar_flicker 1.6 63 0.5 {NoAI:1b,Rotation:[160f,0f]}", "summon the_brine:invar_blaze -0.9 63.4 0.5 {NoAI:1b,Rotation:[180f,0f]}");
            this.add("invar_look_night", 10, "time set 18000");
            this.add(null, 2, "time set 6000");
        }
        // Signs on the ground and on a wall.
        for (String name : List.of("invar_etch_floor", "invar_etch_wall", "invar_etch_floor_side", "invar_etch_wall_side", "invar_etch_night")) if (has.test(name)) {
            boolean wall = name.contains("wall"), side = name.endsWith("side");
            this.wipe();
            this.add(null, 5, clean, floor, "time set " + (name.endsWith("night") ? 18000 : 6000), "gamerule mobGriefing false", side ? "tp @s -2.6 64 0.4 -90 15" : wall ? "tp @s -1.4 64.6 -1.9 -28 12" : "tp @s 0.5 64.5 -2.2 0 32");
            if (wall) this.add(null, 5, "fill -3 63 2 3 67 2 smooth_stone");
            this.add(null, 30, "summon the_brine:invar_flicker 0.5 63 0.5 {Rotation:[0f,0f],PersistenceRequired:1b," + slow + "}");
            this.add(null, 1, level -> InvarTests.call(metalMob(level, invar, false), "etch", wall ? new BlockPos(0, 64, 1) : new BlockPos(0, 63, 0), wall ? net.minecraft.core.Direction.NORTH : net.minecraft.core.Direction.UP, 8));
            for (int i = 0; i < 44; i++) this.add("%s_%03d".formatted(name, i), 2);
            this.add(null, 2, "gamerule mobGriefing true", "time set 6000", clean);
        }
        // Every sign there is, on the ground and on all four walls, and what happens when somebody steps on them.
        if (has.test("invar_runes")) {
            this.wipe();
            this.add(null, 5, clean, floor, "time set 6000", "tp @s 0.5 66.6 -2.4 0 48", "fill -4 63 5 5 65 5 smooth_stone");
            this.add("invar_runes", 10, level -> {
                for (int sign = 0; sign < 16; sign++) {
                    InvarTests.call(io.github.ashrielv.thebrine.metal.InvarRune.class, "carve", level, new BlockPos(4 - sign % 8, 63, 2 - sign / 8), net.minecraft.core.Direction.UP, sign, null);
                    InvarTests.call(io.github.ashrielv.thebrine.metal.InvarRune.class, "carve", level, new BlockPos(4 - sign % 8, 65 - sign / 8, 4), net.minecraft.core.Direction.NORTH, sign, null);
                }
            });
            this.add("invar_runes_near", 5, "tp @s 1 64.2 -0.6 0 48");
            this.add("invar_runes_wall", 5, "tp @s 1 63.2 0.4 0 0");
            this.add(null, 5, "fill 0 63 0 0 65 0 smooth_stone", "tp @s 0.5 63 -1.6 0 8");
            for (var side : net.minecraft.core.Direction.Plane.HORIZONTAL) this.add("invar_runes_" + side, 5, level -> {
                for (int sign = 0; sign < 2; sign++) InvarTests.call(io.github.ashrielv.thebrine.metal.InvarRune.class, "carve", level, new BlockPos(0, 64 + sign, 0).relative(side), side, sign * 6, null);
                level.players().get(0).teleportTo(level, 0.5 + side.getStepX() * 2.1, 63, 0.5 + side.getStepZ() * 2.1, side.getOpposite().toYRot(), 0);
            });
        }
        if (has.test("invar_covered")) {
            this.wipe();
            this.add(null, 5, clean, floor, "time set 6000", "gamerule mobGriefing true", "tp @s 1 67 -2.6 0 42", "fill -2 63 -1 3 65 4 smooth_stone", "fill -1 63 -1 2 65 3 air", "fill -1 63 -1 2 64 -1 glass");
            this.add(null, 5, "summon the_brine:invar_flicker -0.5 63 0.5 {PersistenceRequired:1b}", "summon the_brine:invar_flicker 1.5 63 0.5 {PersistenceRequired:1b}", "summon the_brine:invar_flicker 0.5 63 2.5 {PersistenceRequired:1b}");
            for (int i = 0; i < 160; i++) this.add(i % 20 == 19 ? "invar_covered_%03d".formatted(i) : null, 12, level -> level.getEntities(io.github.ashrielv.thebrine.Content.flicker(invar), mob -> true).forEach(mob -> InvarTests.hurry((net.minecraft.world.entity.Mob) mob, "Etch")));
            this.add(null, 2, clean);
        }
        if (has.test("invar_burst")) {
            this.wipe();
            this.add(null, 5, clean, floor, "time set 6000", "tp @s 1.9 64 -1.2 28 28", "fill -2 63 -2 2 63 2 air");
            this.add(null, 5, level -> {
                InvarTests.call(io.github.ashrielv.thebrine.metal.InvarRune.class, "carve", level, new BlockPos(0, 63, 0), net.minecraft.core.Direction.UP, 15, java.util.UUID.randomUUID());
            });
            this.add(null, 1, "summon husk 0.1 63 0.5 {NoAI:1b,Silent:1b,Rotation:[-90f,0f]}");
            // It has no mind of its own, so somebody has to push it.
            for (int i = 0; i < 40; i++) this.add("invar_burst_%03d".formatted(i), 1, level -> {
                var husk = level.getEntities(EntityType.HUSK, mob -> true).get(0);
                husk.setNoAi(false);
                husk.setDeltaMovement(0, -0.1, 0);
            });
        }
        // It looks somebody up and down, and then at its own rod.
        for (boolean front : new boolean[]{true, false}) {
            String name = "invar_examine_" + (front ? "front" : "side");
            if (!has.test(name)) continue;
            this.wipe();
            this.add(null, 5, clean, floor, "time set 6000", front ? "tp @s 1.9 63.6 -1.9 38 8" : "tp @s -0.6 63.6 -3 0 6", "gamerule mobGriefing false");
            this.add(null, 20, "summon the_brine:copper_flicker 0.9 63 0.5 {NoAI:1b,Rotation:[90f,0f]}", "summon the_brine:invar_flicker -1 63 0.5 {Rotation:[-90f,0f],PersistenceRequired:1b," + slow + "}");
            this.add(null, 1, level -> InvarTests.call(metalMob(level, invar, false), "examine", metalMob(level, io.github.ashrielv.thebrine.metal.Metal.COPPER, false)));
            for (int i = 0; i < 62; i++) this.add("%s_%03d".formatted(name, i), 2);
            this.add(null, 2, "gamerule mobGriefing true");
        }
        // With one rod of everybody, though it could never get that many.
        for (var what : io.github.ashrielv.thebrine.metal.Imitation.values()) {
            String name = "invar_mimic_" + what.name().toLowerCase(java.util.Locale.ROOT);
            if (!has.test(name) && !has.test("invar_mimic")) continue;
            boolean close = List.of("KICK", "JAB", "WHIRL", "BREATH", "RIPOSTE", "CHIRP").contains(what.name());
            this.wipe();
            this.add(null, 5, clean, floor, "time set 6000", "tp @s 0.2 64 -3.6 0 8", "gamerule mobGriefing false");
            this.add(null, 20, "summon the_brine:invar_flicker -1 63 0.5 {Rotation:[-90f,0f],PersistenceRequired:1b," + slow + "}", "summon iron_golem " + (close ? 1.6 : 5) + " 63 0.5 " + foe);
            for (int i = 0; i < what.end / 2 + 4; i++) {
                int shot = i;
                this.add("%s_%03d".formatted(name, i), 2, level -> {
                    var mob = (io.github.ashrielv.thebrine.metal.InvarFlicker) metalMob(level, invar, false);
                    mob.setTarget(golem(level));
                    if (shot > 0) return;
                    InvarTests.call(mob, "copy", 0, what.metal);
                    InvarTests.call(mob, "copy", 1, io.github.ashrielv.thebrine.metal.Metal.GOLD);
                    InvarTests.set(mob, "rests", new int[]{0, 9000, 0, 0, 0, 0, 0, 0});
                    InvarTests.call(mob, "mimic", 0);
                });
            }
            this.add(null, 2, "gamerule mobGriefing true");
        }
        for (boolean blaze : new boolean[]{false, true}) {
            String name = "invar_spark" + (blaze ? "_blaze" : "");
            if (!has.test(name)) continue;
            this.wipe();
            this.add(null, 5, clean, floor, "time set 6000", blaze ? "tp @s 0.5 63.6 -4 0 4" : "tp @s 0.2 64 -3 0 10");
            this.add(null, 20, "summon the_brine:invar_%s -1 63 0.5 {Rotation:[-90f,0f],PersistenceRequired:1b,%s}".formatted(blaze ? "blaze" : "flicker", slow), "summon iron_golem 2 63 0.5 " + foe);
            for (int i = 0; i < 26; i++) {
                int shot = i;
                this.add("%s_%03d".formatted(name, i), 1, level -> {
                    metalMob(level, invar, blaze).setTarget(golem(level));
                    if (shot == 0) force((io.github.ashrielv.thebrine.metal.MetalMob) metalMob(level, invar, blaze), io.github.ashrielv.thebrine.metal.Move.SPARK);
                });
            }
        }
        // The smith at work.
        for (String name : List.of("invar_brood", "invar_brood_night")) if (has.test(name)) {
            this.wipe();
            this.add(null, 5, clean, floor, "time set " + (name.endsWith("night") ? 18000 : 6000), "tp @s 0.5 63.6 -3.6 0 8");
            this.add(null, 20, "summon the_brine:invar_blaze 0.5 63.4 0.5 {Rotation:[180f,0f],PersistenceRequired:1b}");
            this.add(null, 1, level -> InvarTests.set(metalMob(level, invar, true), "broodRest", 0));
            for (int i = 0; i < 82; i++) this.add("%s_%03d".formatted(name, i), 3);
            this.add(null, 2, "time set 6000");
        }
        // With somebody to fan its fire.
        for (String name : List.of("invar_fan", "invar_fan_near")) if (has.test(name)) {
            this.wipe();
            this.add(null, 5, clean, floor, "time set 6000", name.endsWith("near") ? "tp @s 0.5 63 -2.4 0 4" : "tp @s 0.5 64.4 -5 0 14");
            this.add(null, 26, "summon the_brine:invar_blaze 0.5 63.4 1.5 {Rotation:[180f,0f],PersistenceRequired:1b}", "summon the_brine:iron_flicker 3 63 1.3 {Rotation:[90f,0f],PersistenceRequired:1b}", "summon the_brine:iron_blaze -2.4 63.4 1.3 {Rotation:[-90f,0f],PersistenceRequired:1b}");
            for (int i = 0; i < 90; i++) this.add("%s_%03d".formatted(name, i), 1);
        }
        // Not its own, but it can lift them as well.
        if (has.test("invar_nickel")) {
            var nickel = io.github.ashrielv.thebrine.metal.Metal.NICKEL;
            this.wipe();
            this.add(null, 5, clean, floor, "time set 6000", "tp @s 0 65 -5 0 18");
            this.add(null, 8, "summon the_brine:invar_blaze 4 63.4 4 {Rotation:[-90f,0f],PersistenceRequired:1b," + slow + "}", "summon the_brine:nickel_blaze -1 63.4 0.5 {Rotation:[-90f,0f],PersistenceRequired:1b," + slow + "}", "summon iron_golem 7 63 0.5 " + foe,
                    "summon item -2 63.2 -1.5 {Item:{id:\"minecraft:iron_block\",count:1}}", "summon item -3 63.2 2 {Item:{id:\"minecraft:anvil\",count:1}}");
            this.add(null, 30, level -> forgelings(level, 3));
            for (int i = 0; i < 70; i++) this.add("invar_nickel_%03d".formatted(i), 2, level -> metalMob(level, nickel, true).setTarget(golem(level)));
        }
        for (String name : List.of("invar_fight", "invar_fight_near")) if (has.test(name)) {
            this.wipe();
            this.add(null, 5, clean, floor, "time set 6000", name.endsWith("near") ? "tp @s -1 64.4 -4.4 0 12" : "tp @s 1.5 66 -8 0 18");
            this.add(null, 8, "summon the_brine:invar_blaze -2 63.4 0.5 {Rotation:[-90f,0f],PersistenceRequired:1b," + slow + "}", "summon iron_golem 6 63 0.5 " + foe);
            this.add(null, 40, level -> forgelings(level, 5));
            for (int i = 0; i < 80; i++) this.add("%s_%03d".formatted(name, i), 2, level -> metalMob(level, invar, true).setTarget(golem(level)));
        }
        for (String name : List.of("invar_forge", "invar_forge_near", "invar_forge_drop")) if (has.test(name)) {
            boolean near = name.endsWith("near"), drop = name.endsWith("drop");
            this.wipe();
            this.add(null, 5, clean, floor, "time set 6000", near ? "tp @s 0.5 63.4 -2.6 0 18" : "tp @s 0.5 65 -4.6 0 22");
            this.add(null, 5, "fill -1 61 -1 2 62 2 lava");
            this.add(null, 8, "summon the_brine:invar_blaze 0.5 64 3.5 {Rotation:[180f,0f],PersistenceRequired:1b}");
            this.add(null, 5, level -> forgelings(level, 1));
            this.add(null, near ? 60 : 1, level -> InvarTests.set(metalMob(level, invar, true), "forgeRest", 0));
            for (int i = 0; i < (drop ? 55 : near ? 130 : 110); i++) {
                int shot = i;
                this.add("%s_%03d".formatted(name, i), near ? 3 : i < 30 ? 6 : 4, level -> {
                    if (drop && shot == 34) metalMob(level, invar, true).hurt(level.damageSources().magic(), 1);
                });
            }
            this.add(null, 5, floor);
        }
    }

    /** Later additions to the invar ones: a weapon for a nickel blaze, and signs that others have put something into. */
    private void planSigns(java.util.function.Predicate<String> has) {
        var invar = io.github.ashrielv.thebrine.metal.Metal.INVAR;
        String clean = "fill -16 63 -16 16 80 16 air replace smooth_stone", floor = "fill -16 58 -16 16 62 16 smooth_stone";
        for (String name : List.of("smith_sword", "smith_axe", "smith_near")) if (has.test(name)) {
            boolean near = name.endsWith("near");
            this.wipe();
            this.add(null, 5, clean, floor, "time set 6000", near ? "tp @s 0.5 63.6 -3 0 10" : "tp @s 0.5 65 -5 0 14");
            this.add(null, 5, "fill -1 61 -1 2 62 2 embers:molten_%s_block".formatted(near ? "nickel" : "dawnstone"));
            this.add(null, 8, "summon the_brine:invar_blaze 0.5 64 3.5 {Rotation:[180f,0f],PersistenceRequired:1b}", "summon the_brine:nickel_blaze 4.5 63 2.5 {Rotation:[90f,0f],PersistenceRequired:1b,attributes:[{id:\"minecraft:generic.movement_speed\",base:0}]}");
            for (int i = 0; i < 110; i++) {
                int shot = i;
                this.add("%s_%03d".formatted(name, i), 3, level -> {
                    var smith = (io.github.ashrielv.thebrine.metal.InvarBlaze) metalMob(level, invar, true);
                    if (shot < 5) InvarTests.set(smith, "smithRest", 0);
                    InvarTests.set(smith, "broodRest", 99);
                    // Always the same ones, so that one can compare.
                    if (!smith.workpiece().isEmpty()) InvarTests.call(smith, "setWorkpiece", io.github.ashrielv.thebrine.metal.ForgedArms.of(near ? io.github.ashrielv.thebrine.metal.Metal.NICKEL : io.github.ashrielv.thebrine.metal.Metal.DAWNSTONE).get(name.endsWith("axe") ? 1 : 0).getDefaultInstance());
                });
            }
            this.add(null, 5, floor);
        }
        if (has.test("smith_arms")) {
            this.wipe();
            this.add(null, 5, clean, floor, "time set 6000", "tp @s 0.5 65 -4.4 0 14");
            for (int part = 0; part < 2; part++) {
                int half = part;
                this.add("smith_arms_" + part, 10, level -> {
                    level.getEntities(EntityType.ITEM_DISPLAY, entity -> true).forEach(net.minecraft.world.entity.Entity::discard);
                    for (int i = 0; i < 18; i++) {
                        ItemStack stack = io.github.ashrielv.thebrine.metal.ForgedArms.of(io.github.ashrielv.thebrine.metal.Metal.values()[i]).get(half).getDefaultInstance();
                        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(), "summon item_display %s %s 1.5 {item:{id:\"%s\",count:1},Rotation:[180f,0f],brightness:{sky:15,block:15}}"
                                .formatted(4.5 - i % 9, 65.4 - i / 9 * 1.2, net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem())));
                    }
                });
            }
        }
        // One of each kind next to its sign, and what the sign does.
        for (var metal : io.github.ashrielv.thebrine.metal.Metal.values()) for (boolean blaze : new boolean[]{false, true}) {
            String name = "attune_" + metal.getSerializedName() + (blaze ? "_blaze" : "_flicker");
            if (!has.test(name) && !has.test(blaze ? "attune_blazes" : "attune_flickers") || metal == invar && !blaze) continue;
            this.wipe();
            this.add(null, 5, clean, floor, "time set 6000", blaze ? "tp @s 3 63.9 -3.2 42 20" : "tp @s 2.4 63.3 -2.7 42 24");
            this.add(null, 1, level -> InvarTests.call(io.github.ashrielv.thebrine.metal.InvarRune.class, "carve", level, new BlockPos(0, 63, -2), net.minecraft.core.Direction.UP, 3, null));
            this.add(null, 12, "summon the_brine:%s_%s 0.5 63 0.5 {Rotation:[180f,0f],PersistenceRequired:1b,attributes:[{id:\"minecraft:generic.movement_speed\",base:0}]}".formatted(metal.getSerializedName(), blaze ? "blaze" : "flicker"));
            for (int i = 0; i < 26; i++) this.add("%s_%03d".formatted(name, i), 2, level -> {
                for (var wrapped : metalMob(level, metal, blaze).goalSelector.getAvailableGoals()) if (wrapped.getGoal().getClass().getSimpleName().equals("AttuneGoal")) InvarTests.set(wrapped.getGoal(), "wait", 0);
            });
        }
        if (has.test("signs_all")) for (String time : List.of("6000", "18000")) {
            this.wipe();
            this.add(null, 5, clean, floor, "time set " + time, "tp @s 0.5 66.6 -2.4 0 48");
            this.add("signs_all_" + time, 20, level -> {
                for (int i = 0; i < 18; i++) {
                    BlockPos pos = new BlockPos(4 - i % 9, 63, 2 - i / 9 * 2);
                    InvarTests.call(io.github.ashrielv.thebrine.metal.InvarRune.class, "carve", level, pos, net.minecraft.core.Direction.UP, i % 16, null);
                    InvarTests.call(io.github.ashrielv.thebrine.metal.InvarRune.class, "attune", level, pos, io.github.ashrielv.thebrine.metal.Metal.values()[i]);
                }
            });
            this.add(null, 2, "time set 6000");
        }
        for (var metal : io.github.ashrielv.thebrine.metal.Metal.values()) {
            String name = "sign_" + metal.getSerializedName();
            if (!has.test(name) && !has.test("sign_each")) continue;
            this.wipe();
            this.add(null, 5, clean, floor, "time set 6000", metal == io.github.ashrielv.thebrine.metal.Metal.PLATINUM || metal == io.github.ashrielv.thebrine.metal.Metal.COPPER ? "tp @s 0.5 66 -7 0 5" : "tp @s 0.5 64.4 -4 0 14");
            this.add(null, 3, level -> {
                InvarTests.call(io.github.ashrielv.thebrine.metal.InvarRune.class, "carve", level, new BlockPos(0, 63, 0), net.minecraft.core.Direction.UP, 3, java.util.UUID.randomUUID());
                InvarTests.call(io.github.ashrielv.thebrine.metal.InvarRune.class, "attune", level, new BlockPos(0, 63, 0), metal);
            });
            this.add(null, 1, "summon husk 0.5 63 0.5 {Silent:1b,PersistenceRequired:1b,Rotation:[180f,0f],Health:900f,attributes:[{id:\"minecraft:generic.max_health\",base:900},{id:\"minecraft:generic.movement_speed\",base:0}]}");
            for (int i = 0; i < 36; i++) this.add("%s_%03d".formatted(name, i), i < 24 ? 1 : 2);
        }
    }

    private static void bind(ServerLevel level, net.minecraft.world.entity.LivingEntity target) {
        for (net.minecraft.world.entity.Entity entity : level.getAllEntities()) if (entity instanceof net.minecraft.world.entity.Mob mob && mob instanceof io.github.ashrielv.thebrine.metal.MetalMob && target != null) {
            if (io.github.ashrielv.thebrine.pet.Bond.of(mob) == null) AlloyTests.own(level.players().getFirst(), mob);
            mob.setTarget(target);
        }
    }

    /** What alloys and the metals they are made of do for each other. */
    private void planAlloys(java.util.function.Predicate<String> has) {
        var nickel = io.github.ashrielv.thebrine.metal.Metal.NICKEL;
        var constantan = io.github.ashrielv.thebrine.metal.Metal.CONSTANTAN;
        var electrum = io.github.ashrielv.thebrine.metal.Metal.ELECTRUM;
        var silver = io.github.ashrielv.thebrine.metal.Metal.SILVER;
        String clean = "fill -16 63 -16 16 80 16 air replace smooth_stone", floor = "fill -16 58 -16 16 62 16 smooth_stone";
        String still = "PersistenceRequired:1b,attributes:[{id:\"minecraft:generic.movement_speed\",base:0}]}";
        if (has.test("alloy_walls")) {
            this.wipe();
            this.add(null, 5, clean, floor, "time set 6000", "gamemode creative", "tp @s 0.5 71 -11.5 0 34");
            this.add(null, 5, "summon husk -9 63 0.5 {Tags:[\"runs\"],PersistenceRequired:1b,Silent:1b,attributes:[{id:\"minecraft:generic.max_health\",base:900}],Health:900f}", "summon the_brine:constantan_blaze -4 63 7 {PersistenceRequired:1b}",
                    "summon the_brine:nickel_flicker -8 63 9 {PersistenceRequired:1b}", "summon the_brine:nickel_flicker 0 63 10 {PersistenceRequired:1b}", "summon the_brine:nickel_flicker 8 63 9 {PersistenceRequired:1b}", "summon the_brine:copper_blaze -1 63 4 {PersistenceRequired:1b}");
            for (int i = 0; i < 150; i++) this.add("alloy_walls_%03d".formatted(i), 2, level -> {
                var husk = (net.minecraft.world.entity.Mob) level.getEntities(EntityType.HUSK, entity -> true).getFirst();
                husk.setTarget(null);
                bind(level, husk);
                if (!husk.isPassenger()) husk.setDeltaMovement(husk.getX() > 9 ? -0.35 : 0.35, husk.getDeltaMovement().y, 0);
            });
        }
        if (has.test("alloy_cube")) {
            this.wipe();
            this.add(null, 5, clean, floor, "time set 6000", "tp @s 1.6 64.6 -4 20 14");
            this.add(null, 5, "summon the_brine:constantan_flicker 0.5 63 0.5 {Rotation:[180f,0f]," + still, "summon the_brine:copper_flicker -3 63 1.5 {Rotation:[180f,0f]," + still, "summon the_brine:copper_blaze 3.5 63 3 {Rotation:[180f,0f]," + still);
            for (int i = 0; i < 70; i++) {
                int shot = i;
                this.add("alloy_cube_%03d".formatted(i), 3, level -> {
                    if (shot == 32) level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(), "summon the_brine:nickel_flicker -1.5 63 4 {Rotation:[180f,0f]," + still);
                    var flicker = (io.github.ashrielv.thebrine.metal.ConstantanFlicker) metalMob(level, constantan, false);
                    if (shot == 50 || shot == 56) flicker.shield().hurt(level.damageSources().magic(), 5);
                });
            }
        }
        if (has.test("alloy_surge")) for (boolean blaze : new boolean[]{false, true}) {
            this.wipe();
            this.add(null, 5, clean, floor, "time set " + (blaze ? 6000 : 18000), blaze ? "tp @s 0.5 63.8 -2.6 0 6" : "tp @s 0.5 63.4 -2 0 10");
            this.add(null, 20, "summon the_brine:electrum_%s 0.5 63 0.5 {Rotation:[180f,0f],".formatted(blaze ? "blaze" : "flicker") + still);
            for (int i = 0; i < 12; i++) this.add("alloy_surge_%s_%03d".formatted(blaze ? "blaze" : "flicker", i), 3, level -> InvarTests.call(io.github.ashrielv.thebrine.metal.Surge.class, "give", metalMob(level, electrum, blaze), 40));
        }
        if (has.test("alloy_tandem")) {
            this.wipe();
            this.add(null, 5, clean, floor, "time set 6000", "tp @s 0.5 63.4 -3.4 0 8");
            this.add(null, 5, "summon the_brine:electrum_flicker 2.5 63 0.5 {Rotation:[180f,0f]," + still, "summon the_brine:silver_flicker -1.5 63 0.5 {Rotation:[180f,0f]," + still);
            for (int i = 0; i < 40; i++) {
                int shot = i;
                this.add("alloy_tandem_%03d".formatted(i), 3, level -> {
                    if (shot == 14) InvarTests.call(metalMob(level, silver, false), "startle");
                });
            }
        }
        var bronze = io.github.ashrielv.thebrine.metal.Metal.BRONZE;
        var brass = io.github.ashrielv.thebrine.metal.Metal.BRASS;
        var copper = io.github.ashrielv.thebrine.metal.Metal.COPPER;
        String foe = "{NoAI:1b,Silent:1b,Rotation:[90f,0f],Health:900f,attributes:[{id:\"minecraft:generic.max_health\",base:900}]}", dressed = ",attributes:[{id:\"minecraft:generic.max_health\",base:300}],Health:300f}";
        if (has.test("constantan_plunge")) {
            this.wipe();
            this.add(null, 5, "fill -16 63 -16 16 80 8 air", floor, "time set 6000", "tp @s 0.5 65.4 -8 0 2");
            this.add(null, 5, "summon husk -2.5 63 0.5 {PersistenceRequired:1b,Silent:1b,Rotation:[-90f,0f],Health:900f,attributes:[{id:\"minecraft:generic.max_health\",base:900},{id:\"minecraft:generic.movement_speed\",base:0}]}", "summon the_brine:constantan_flicker 5 63 0.5 {Rotation:[90f,0f],PersistenceRequired:1b}");
            for (int i = 0; i < 120; i++) this.add("constantan_plunge_%03d".formatted(i), 2, level -> metalMob(level, constantan, false).setTarget(level.getEntities(EntityType.HUSK, mob -> true).getFirst()));
        }
        if (has.test("alloy_spikes")) {
            this.wipe();
            this.add(null, 5, clean, floor, "time set 6000", "tp @s 0.5 65.4 -8.5 0 16");
            this.add(null, 20, "summon the_brine:electrum_blaze -5 63.6 1.5 {Rotation:[-90f,0f],PersistenceRequired:1b}", "summon the_brine:silver_flicker -5 63 3.5 {Rotation:[-90f,0f]," + still, "summon iron_golem 4 63 0.5 " + foe);
            for (int i = 0; i < 90; i++) this.add("alloy_spikes_%03d".formatted(i), 2, level -> {
                metalMob(level, electrum, true).setTarget(golem(level));
                metalMob(level, silver, false).setTarget(null);
            });
        }
        for (boolean ofBlaze : new boolean[]{false, true}) if (has.test("alloy_rise_" + (ofBlaze ? "blaze" : "flicker"))) {
            this.wipe();
            this.add(null, 5, clean, floor, "time set 6000", "tp @s 0.5 66 -8 0 4");
            this.add(null, 40, "summon the_brine:electrum_blaze 2.5 63.6 1.5 {Rotation:[180f,0f],PersistenceRequired:1b}", "summon the_brine:silver_%s -1 63 1.5 {Rotation:[180f,0f],PersistenceRequired:1b}".formatted(ofBlaze ? "blaze" : "flicker"), "summon iron_golem 0.5 63 -14 " + foe);
            for (int i = 0; i < 60; i++) {
                double up = Math.min(i * 0.32, 5);
                this.add("alloy_rise_%s_%03d".formatted(ofBlaze ? "blaze" : "flicker", i), 2, level -> {
                    var high = metalMob(level, electrum, true);
                    high.goalSelector.removeAllGoals(goal -> true);
                    high.setPos(2.5, 63.6 + up, 1.5);
                    // Otherwise nobody would see a silver blaze.
                    metalMob(level, silver, ofBlaze).setTarget(golem(level));
                });
            }
        }
        if (has.test("alloy_trance")) {
            this.wipe();
            this.add(null, 5, clean, floor, "time set 18000", "tp @s 0.5 66.6 -10.5 0 16");
            this.add(null, 5, "summon the_brine:bronze_blaze 0.5 65 3 {Rotation:[180f,0f],PersistenceRequired:1b}", "summon the_brine:tin_blaze -4 63.4 0 {Rotation:[180f,0f],PersistenceRequired:1b}", "summon the_brine:tin_blaze 0.5 63.4 -2.5 {Rotation:[180f,0f],PersistenceRequired:1b}",
                    "summon the_brine:tin_flicker 5 63 0 {Rotation:[180f,0f],PersistenceRequired:1b}", "summon iron_golem 0.5 63 -15 " + foe);
            for (int i = 0; i < 130; i++) this.add("alloy_trance_%03d".formatted(i), 3, level -> metalMob(level, bronze, true).setTarget(golem(level)));
        }
        if (has.test("alloy_crosses")) {
            this.wipe();
            this.add(null, 5, clean, floor, "time set 6000", "tp @s 0.2 63.2 -2.7 0 10");
            this.add(null, 5, "summon the_brine:bronze_flicker 0.8 63 0.5 {Rotation:[180f,0f]," + still, "summon the_brine:tin_flicker -1.6 63 1.6 {Rotation:[180f,0f]," + still, "summon the_brine:tin_flicker 3 63 2 {Rotation:[180f,0f]," + still);
            for (int i = 0; i < 40; i++) this.add("alloy_crosses_give_%03d".formatted(i), 3);
            this.add(null, 5, "kill @e[type=the_brine:tin_flicker]", "attribute @e[type=the_brine:bronze_flicker,limit=1] minecraft:generic.movement_speed base set 0.25", "attribute @e[type=the_brine:bronze_flicker,limit=1] minecraft:generic.max_health base set 300", "data merge entity @e[type=the_brine:bronze_flicker,limit=1] {Health:300f}", "tp @e[type=the_brine:bronze_flicker] 0.5 63 0.5 -90 0", "summon iron_golem 4.5 63 0.5 " + foe, "tp @s 2.2 64 -3.4 0 12");
            for (int i = 0; i < 110; i++) {
                int shot = i;
                this.add("alloy_crosses_fight_%03d".formatted(i), 2, level -> {
                    var flicker = metalMob(level, bronze, false);
                    flicker.setTarget(golem(level));
                    // Somebody keeps hitting it, until one of them breaks.
                    if (shot > 20 && shot % 14 == 0) {
                        flicker.invulnerableTime = 0;
                        flicker.hurt(level.damageSources().mobAttack(golem(level)), 5);
                    }
                });
            }
        }
        if (has.test("alloy_guards")) {
            this.wipe();
            this.add(null, 5, clean, floor, "time set 18000", "tp @s 0.5 67 -9 0 24");
            this.add(null, 5, "summon the_brine:bronze_blaze 0.5 65 4 {Rotation:[180f,0f],PersistenceRequired:1b" + dressed, "summon the_brine:copper_blaze -6 63.4 2 {PersistenceRequired:1b" + dressed, "summon the_brine:copper_flicker 7 63 2 {PersistenceRequired:1b" + dressed,
                    "summon zombie -1 63 -5 {Tags:[\"foe\"],PersistenceRequired:1b,Silent:1b" + dressed);
            for (int i = 0; i < 70; i++) this.add("alloy_guards_%03d".formatted(i), 3, level -> {
                var husk = level.getEntities(EntityType.ZOMBIE, mob -> true).getFirst();
                var blaze = metalMob(level, bronze, true);
                bind(level, husk);
                husk.setTarget(blaze);
            });
        }
        if (has.test("alloy_surround")) {
            this.wipe();
            this.add(null, 5, clean, floor, "time set 6000", "tp @s 0.5 71 -6 0 50");
            this.add(null, 5, "summon the_brine:bronze_flicker 7 63 0.5 {Rotation:[90f,0f],PersistenceRequired:1b" + dressed, "summon iron_golem 0.5 63 0.5 " + foe);
            for (int i = 0; i < 4; i++) this.add(null, 1, "summon the_brine:copper_flicker 9 63 %d {Rotation:[90f,0f],PersistenceRequired:1b".formatted(-4 + i * 3) + dressed);
            for (int i = 0; i < 60; i++) this.add("alloy_surround_%03d".formatted(i), 3, level -> metalMob(level, bronze, false).setTarget(golem(level)));
        }
        if (has.test("alloy_trumpet")) for (boolean blaze : new boolean[]{false, true}) {
            this.wipe();
            this.add(null, 5, clean, floor, "time set 6000", "tp @s 0.5 64.2 -4.6 0 8");
            this.add(null, 5, "summon the_brine:brass_%s 0.5 63.2 1.5 {Rotation:[180f,0f],".formatted(blaze ? "blaze" : "flicker") + still, "summon the_brine:copper_flicker 3 63 0.5 {Rotation:[90f,0f]," + still, "summon the_brine:copper_blaze -2 63.4 0.5 {Rotation:[-90f,0f]," + still,
                    "summon pillager 0.5 63 7 {NoAI:1b}", "summon iron_golem 0.5 63 -13 " + foe);
            for (int i = 0; i < 90; i++) this.add("alloy_trumpet_%s_%03d".formatted(blaze ? "blaze" : "flicker", i), 2, level -> {
                level.getEntities(EntityType.PILLAGER, mob -> true).getFirst().setTarget(golem(level));
                metalMob(level, brass, blaze).setTarget(golem(level));
            });
        }
        if (has.test("alloy_thrum")) {
            this.wipe();
            this.add(null, 5, clean, floor, "time set 6000", "tp @s 0.5 64.4 -6 0 8");
            this.add(null, 5, "summon the_brine:brass_blaze -4 63.4 0.5 {Rotation:[-90f,0f]," + still, "summon the_brine:copper_blaze -3 63.4 3.5 {Rotation:[-90f,0f]," + still, "summon the_brine:copper_flicker -2.2 63 -1.6 {Rotation:[-90f,0f]," + still, "summon iron_golem 5.5 63 0.5 " + foe);
            for (int i = 0; i < 24; i++) {
                int shot = i;
                this.add("alloy_thrum_%03d".formatted(i), 3, level -> {
                    var mob = metalMob(level, brass, true);
                    mob.setTarget(golem(level));
                    if (shot > 0) return;
                    InvarTests.set(mob, "victim", golem(level));
                    force((io.github.ashrielv.thebrine.metal.MetalMob) mob, io.github.ashrielv.thebrine.metal.Move.THRUM);
                });
            }
        }
        if (has.test("alloy_dash")) for (boolean blaze : new boolean[]{false, true}) {
            this.wipe();
            this.add(null, 5, clean, floor, "time set 6000", "tp @s 1.5 64.6 -6.5 0 10");
            this.add(null, 4, "summon the_brine:brass_%s -4 63 0.5 {PersistenceRequired:1b,Passengers:[{id:\"the_brine:zinc_flicker\",PersistenceRequired:1b}]}".formatted(blaze ? "blaze" : "flicker"), "summon iron_golem -7 63 0.5 " + foe);
            for (int i = 0; i < 24; i++) this.add("alloy_dash_%s_%03d".formatted(blaze ? "blaze" : "flicker", i), 1, level -> metalMob(level, brass, blaze).setTarget(golem(level)));
        }
        if (has.test("alloy_notes")) {
            this.wipe();
            this.add(null, 5, clean, floor, "time set 6000", "tp @s 0.5 64 -3.6 0 0", "summon pillager 0.5 63 0.5 {NoAI:1b,Rotation:[180f,0f]}");
            for (int i = 0; i < 3; i++) {
                int hits = 3 - i;
                this.add("alloy_notes_%d".formatted(hits), 12, level -> level.getEntities(EntityType.PILLAGER, mob -> true).getFirst().setData(Content.GUARD_NOTE, new io.github.ashrielv.thebrine.metal.GuardNote(level.getGameTime(), level.getGameTime() + 1200, hits)));
            }
        }
    }

    /** What only those of mithril do. */
    private void planMithril(java.util.function.Predicate<String> has) {
        var mithril = io.github.ashrielv.thebrine.metal.Metal.MITHRIL;
        String clean = "fill -16 63 -16 16 80 16 air replace smooth_stone", floor = "fill -16 58 -16 16 62 16 smooth_stone", slow = "attributes:[{id:\"minecraft:generic.movement_speed\",base:0}]";
        String foe = "summon husk %s 63 0.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[90f,0f],Health:900f,HandItems:[{id:\"minecraft:%s\",count:1},{}],attributes:[{id:\"minecraft:generic.max_health\",base:900},{id:\"minecraft:generic.knockback_resistance\",base:1}]}";
        java.util.function.Function<ServerLevel, net.minecraft.world.entity.Mob> husk = level -> level.getEntities(EntityType.HUSK, LivingEntity::isAlive).get(0);
        if (has.test("mithril_look")) {
            this.wipe();
            this.add(null, 5, clean, "tp @s 0.5 63.3 -3.4 0 4", "time set 6000");
            this.add("mithril_look", 40, "summon the_brine:mithril_flicker 1.6 63 0.5 {NoAI:1b,Rotation:[160f,0f]}", "summon the_brine:mithril_blaze -0.9 63.4 0.5 {NoAI:1b,Rotation:[180f,0f]}");
            this.add("mithril_look_night", 10, "time set 18000");
            this.add(null, 2, "time set 6000");
        }
        // Close to somebody, from both sides, and blows that it answers.
        for (String name : List.of("mithril_fence", "mithril_fence_front", "mithril_parry", "mithril_parry_front", "mithril_broken", "mithril_shot")) if (has.test(name)) {
            boolean front = name.endsWith("front"), broken = name.endsWith("broken"), fence = name.contains("fence"), shot = name.endsWith("shot");
            this.wipe();
            this.add(null, 5, clean, floor, "time set 6000", front ? "tp @s 2.6 64.2 -2 42 14" : fence ? "tp @s 0.5 65.2 -2.7 0 32" : "tp @s 0.1 64 -3 0 11");
            this.add(null, 20, "summon the_brine:mithril_flicker -0.9 63 0.5 {Rotation:[-90f,0f],PersistenceRequired:1b" + (fence ? "" : ",attributes:[{id:\"minecraft:generic.movement_speed\",base:0},{id:\"minecraft:generic.knockback_resistance\",base:1}]") + "}", foe.formatted(shot ? 6 : 1.1, broken ? "iron_axe" : "iron_sword"));
            this.add(null, 12, level -> {
                metalMob(level, mithril, false).setTarget(husk.apply(level));
                InvarTests.set(metalMob(level, mithril, false), "rest", 100);
                InvarTests.set(metalMob(level, mithril, false), "dashRest", fence ? 14 : 100);
            });
            for (int i = 0; i < (fence ? 90 : broken ? 50 : 30); i++) {
                int at = i;
                this.add("%s_%03d".formatted(name, i), fence ? 1 : broken && i > 24 ? 4 : 1, level -> {
                    var mob = metalMob(level, mithril, false);
                    mob.setTarget(husk.apply(level));
                    if (fence) {
                        // Somebody who does not let it get behind them.
                        var other = husk.apply(level);
                        other.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, mob.getEyePosition());
                        other.setYHeadRot(other.getYRot());
                        other.setYBodyRot(other.getYRot());
                        return;
                    }
                    InvarTests.set(mob, "rest", 100);
                    InvarTests.set(mob, "dashRest", 100);
                    if (at == 4 && !shot) mob.hurt(level.damageSources().mobAttack(husk.apply(level)), 3);
                    if (at == 4 && shot) {
                        var arrow = new net.minecraft.world.entity.projectile.Arrow(level, husk.apply(level), new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), null);
                        arrow.setPos(mob.getX() + 4, mob.getY() + 0.8, mob.getZ());
                        arrow.shoot(-1, 0.05, 0, 1.4F, 0);
                        level.addFreshEntity(arrow);
                    }
                });
            }
        }
        for (String name : List.of("mithril_sweep", "mithril_sweep_night", "mithril_sweep_near")) if (has.test(name)) {
            boolean near = name.endsWith("near");
            this.wipe();
            this.add(null, 5, clean, floor, "time set " + (name.endsWith("night") ? 18000 : 6000), near ? "tp @s 0.5 65 -9.5 0 6" : "tp @s 0.5 71 -13 0 30");
            this.add(null, 5, "fill -16 63 9 16 72 9 air");
            this.add(null, 20, "summon the_brine:mithril_blaze -5 63.4 0.5 {Rotation:[-90f,0f],PersistenceRequired:1b}", foe.formatted(0.5, "iron_sword"));
            for (int i = 0; i < 70; i++) this.add("%s_%03d".formatted(name, i), i < 40 ? 1 : 2, level -> metalMob(level, mithril, true).setTarget(husk.apply(level)));
            this.add(null, 5, "time set 6000", "fill -16 63 9 16 72 9 gray_concrete");
        }
        for (String name : List.of("mithril_garde", "mithril_garde_front", "mithril_impale", "mithril_impale_front", "mithril_impale_night", "mithril_axe")) if (has.test(name)) {
            boolean front = name.endsWith("front"), waits = name.contains("garde"), axe = name.endsWith("axe");
            this.wipe();
            this.add(null, 5, clean, floor, "time set " + (name.endsWith("night") ? 18000 : 6000), front ? "tp @s 3.6 64.8 -2.9 46 10" : waits || axe ? "tp @s -0.2 64.4 -4 0 10" : "tp @s 0.2 65.2 -5.6 0 6");
            this.add(null, 20, "summon the_brine:mithril_blaze -1.4 63.4 0.5 {Rotation:[-90f,0f],PersistenceRequired:1b," + slow + "}", foe.formatted(1.5, axe ? "iron_axe" : "iron_sword"));
            this.add(null, 26, level -> {
                metalMob(level, mithril, true).setTarget(husk.apply(level));
                InvarTests.set(metalMob(level, mithril, true), "patience", 1000);
                force((io.github.ashrielv.thebrine.metal.MetalMob) metalMob(level, mithril, true), io.github.ashrielv.thebrine.metal.Move.EN_GARDE);
            });
            for (int i = 0; i < (waits ? 24 : axe ? 50 : 84); i++) {
                int at = i;
                this.add("%s_%03d".formatted(name, i), waits ? 3 : axe ? i < 24 ? 1 : 4 : i < 24 ? 1 : 2, level -> {
                    var mob = metalMob(level, mithril, true);
                    mob.setTarget(husk.apply(level));
                    if (axe) InvarTests.set(mob, "rest", 100);
                    if (!waits && at == 4) mob.hurt(level.damageSources().mobAttack(husk.apply(level)), 3);
                    if (!waits && !axe && at == 66) mob.hurt(level.damageSources().magic(), 11);
                });
            }
        }
        // Through the eyes of whoever is on the lance.
        if (has.test("mithril_victim")) {
            this.wipe();
            this.add(null, 5, clean, floor, "time set 6000", "gamemode survival", "effect clear @s", "tp @s 0.5 63 -2 0 0", "attribute @s minecraft:generic.max_health base set 400", "effect give @s minecraft:instant_health 1 9");
            this.add(null, 20, "summon the_brine:mithril_blaze 0.5 63.4 1.2 {Rotation:[180f,0f],PersistenceRequired:1b," + slow + "}");
            this.add(null, 26, level -> {
                metalMob(level, mithril, true).setTarget(level.players().get(0));
                InvarTests.set(metalMob(level, mithril, true), "patience", 1000);
                force((io.github.ashrielv.thebrine.metal.MetalMob) metalMob(level, mithril, true), io.github.ashrielv.thebrine.metal.Move.EN_GARDE);
            });
            // Turned away, so that it has to turn them around.
            this.add(null, 4, "tp @s 0.5 63 -2 70 -10");
            for (int i = 0; i < 74; i++) {
                int at = i;
                this.add("mithril_victim_%03d".formatted(i), i < 24 ? 1 : 2, level -> {
                    var mob = metalMob(level, mithril, true);
                    mob.setTarget(level.players().get(0));
                    if (at == 2) force((io.github.ashrielv.thebrine.metal.MetalMob) mob, io.github.ashrielv.thebrine.metal.Move.EN_GARDE);
                    if (at == 3) mob.hurt(level.damageSources().playerAttack(level.players().get(0)), 3);
                    if (at == 60) mob.hurt(level.damageSources().playerAttack(level.players().get(0)), 11);
                });
            }
            this.add(null, 5, "attribute @s minecraft:generic.max_health base set 20", "clear @s", "gamemode spectator", "effect give @s night_vision infinite 0 true");
        }
        if (has.test("mithril_gift")) {
            this.wipe();
            this.add(null, 5, clean, floor, "time set 6000", "tp @s 0.5 64.2 -4 0 6");
            this.add(null, 30, "summon the_brine:mithril_blaze 0.5 63.4 0.5 {Rotation:[180f,0f],PersistenceRequired:1b}");
            this.add(null, 10, level -> {
                var owner = level.players().get(0);
                metalMob(level, mithril, true).setData(Content.BOND, new io.github.ashrielv.thebrine.pet.Bond(owner.getUUID(), io.github.ashrielv.thebrine.pet.Bond.Order.STAY, new BlockPos(0, 63, 0), 0, java.util.Optional.empty()));
            });
            for (int i = 0; i < 40; i++) {
                int at = i;
                this.add("mithril_gift_%03d".formatted(i), 1, level -> {
                    if (at == 0) force((io.github.ashrielv.thebrine.metal.MetalMob) metalMob(level, mithril, true), io.github.ashrielv.thebrine.metal.Move.BESTOW);
                });
            }
        }
    }

    private void planKindles(java.util.function.Predicate<String> has) {
        String clean = "fill -16 63 -16 16 80 16 air replace smooth_stone", floor = "fill -16 58 -16 16 62 16 smooth_stone", still = "{NoAI:1b,PersistenceRequired:1b,Rotation:[%sf,0f]}";
        String foe = "summon husk %s 63 0.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[90f,0f],Health:900f,attributes:[{id:\"minecraft:generic.max_health\",base:900},{id:\"minecraft:generic.knockback_resistance\",base:1}]}";
        java.util.function.Function<ServerLevel, net.minecraft.world.entity.Mob> husk = level -> level.getEntities(EntityType.HUSK, LivingEntity::isAlive).stream().findFirst().orElse(null);
        for (String kind : List.of("", "_night")) if (has.test("kindle_look" + kind)) {
            this.wipe();
            this.add(null, 5, clean, floor, "tp @s 0.5 63.3 -2.4 0 10", "time set " + (kind.isEmpty() ? 6000 : 18000));
            this.add(null, 30, "summon the_brine:sparkling 1.7 63 0.2 " + still.formatted(165), "summon the_brine:scorchling 0.8 63 0.2 " + still.formatted(170), "summon the_brine:kindle -0.2 63 0.2 " + still.formatted(190), "summon the_brine:flicker -1.4 63 0.5 " + still.formatted(195));
            for (int i = 0; i < 60; i++) this.add("kindle_look%s_%03d".formatted(kind, i), 2);
            this.add(null, 2, "time set 6000");
        }
        for (String kind : List.of("", "_night")) if (has.test("ronald" + kind)) {
            this.wipe();
            this.add(null, 5, clean, floor, "tp @s 0.5 66 -6 0 14", "time set " + (kind.isEmpty() ? 6000 : 18000));
            var metals = io.github.ashrielv.thebrine.metal.Metal.values();
            List<String> summons = new ArrayList<>(List.of("summon blaze -5.8 63.2 -0.5 {NoAI:1b,PersistenceRequired:1b,Rotation:[180f,0f],CustomName:'\"Ronald\"'}", "summon the_brine:bone_blaze -5.8 63.2 5 {NoAI:1b,PersistenceRequired:1b,Rotation:[180f,0f],CustomName:'\"Ronald\"'}"));
            for (int i = 0; i < metals.length; i++) summons.add("summon the_brine:%s_blaze %s %s %s {NoAI:1b,PersistenceRequired:1b,Rotation:[180f,0f],CustomName:'\"%s\"'}".formatted(metals[i].getSerializedName(), 6 - i % 6 * 2.1, 63.2 + i / 6 * 0.6, i / 6 * 2.8, i == 5 ? "Robert" : "Ronald"));
            this.add(null, 20, summons.toArray(String[]::new));
            for (int i = 0; i < 24; i++) this.add("ronald%s_%02d".formatted(kind, i), 10);
            this.add(null, 2, "time set 6000");
        }
        for (String metal : List.of("tin", "electrum", "mithril", "lead")) if (has.test("ronald_" + metal)) {
            this.wipe();
            this.add(null, 5, clean, floor, "tp @s 0.5 65.5 -7 0 12", "time set 6000");
            this.add(null, 20, "summon the_brine:%s_blaze -4 63.2 0.5 {PersistenceRequired:1b,Rotation:[-90f,0f],CustomName:'\"Ronald\"'}".formatted(metal), foe.formatted("4"));
            for (int i = 0; i < 50; i++) this.add("ronald_%s_%02d".formatted(metal, i), 2, level -> metalMob(level, io.github.ashrielv.thebrine.metal.Metal.valueOf(metal.toUpperCase(java.util.Locale.ROOT)), true).setTarget(husk.apply(level)));
        }
        for (String name : List.of("kindle_small", "kindle_coal", "kindle_head")) if (has.test(name)) {
            String mob = name.endsWith("small") ? "sparkling" : name.endsWith("coal") ? "scorchling" : "kindle";
            this.wipe();
            this.add(null, 5, clean, floor, mob.equals("sparkling") ? "tp @s 0.5 61.75 -0.35 0 6" : "tp @s 0.5 62.2 -1 0 10");
            this.add(null, 30, "summon the_brine:%s 0.5 63 0.6 ".formatted(mob) + still.formatted(155));
            for (int i = 0; i < 90; i++) this.add("%s_%03d".formatted(name, i), 1);
        }
        // Runs at somebody, and the camera with it.
        for (String name : List.of("kindle_run", "kindle_walk", "kindle_float")) if (has.test(name)) {
            var type = name.endsWith("run") ? Content.SPARKLING : name.endsWith("walk") ? Content.SCORCHLING : Content.KINDLE;
            this.wipe();
            this.add(null, 5, clean, floor, "tp @s -6 63 -3 0 12");
            this.add(null, 10, "summon the_brine:%s -7 63 0.5 {PersistenceRequired:1b,Rotation:[-90f,0f]}".formatted(type.getId().getPath()), foe.formatted("6"));
            for (int i = 0; i < 70; i++) this.add("%s_%03d".formatted(name, i), 1, level -> {
                var mob = (net.minecraft.world.entity.Mob) level.getEntities(type.get(), entity -> true).stream().findFirst().orElse(null);
                if (mob == null || husk.apply(level) == null) return;
                mob.setTarget(husk.apply(level));
                if (name.endsWith("walk")) mob.getNavigation().moveTo(6, 63, 0.5, 1);
                level.players().get(0).teleportTo(level, mob.getX() + 0.5, 61.9, mob.getZ() - 1.5, 12, 12);
            });
        }
        if (has.test("kindle_bath")) {
            this.wipe();
            this.add(null, 5, clean, floor, "fill -2 62 -1 3 62 4 lava", "tp @s 0.5 62.6 -1 0 28");
            this.add(null, 1, "summon the_brine:scorchling 0.5 62.6 1.5 {PersistenceRequired:1b,Rotation:[180f,0f]}");
            for (int i = 0; i < 80; i++) this.add("kindle_bath_%03d".formatted(i), 2);
        }
        for (String name : List.of("kindle_butt", "kindle_light", "kindle_thrown")) if (has.test(name)) {
            this.wipe();
            this.add(null, 5, clean, floor, name.endsWith("thrown") ? "tp @s -1.5 63.4 -5 0 14" : name.endsWith("light") ? "tp @s 0.5 62.4 -2.2 0 10" : "tp @s 0 62.4 -2.6 0 10");
            this.add(null, 20, name.endsWith("light") ? "summon the_brine:scorchling 0.5 63 0.5 {PersistenceRequired:1b,Rotation:[160f,0f]}" : "summon the_brine:kindle -0.5 63 0.5 {PersistenceRequired:1b,Rotation:[-90f,0f]}", name.endsWith("light") ? "say" : foe.formatted("1.6"));
            for (int i = 0; i < 90; i++) {
                int tick = i;
                this.add("%s_%03d".formatted(name, i), 1, level -> {
                    if (name.endsWith("light")) {
                        if (tick == 6) level.getEntities(Content.SCORCHLING.get(), one -> true).forEach(one -> io.github.ashrielv.thebrine.kindle.Kindling.light(level, one, level.players().get(0)));
                        return;
                    }
                    var mob = level.getEntities(Content.KINDLE.get(), one -> true).stream().findFirst().orElse(null);
                    if (mob == null) return;
                    if (name.endsWith("butt")) mob.setTarget(husk.apply(level));
                    else if (tick == 4) mob.hurt(level.damageSources().mobAttack(husk.apply(level)), 1);
                });
            }
        }
        // How far it has got, out of the lava, so that there is something to see.
        if (has.test("kindle_ripe")) for (String into : List.of("", "gold", "copper")) {
            this.wipe();
            this.add(null, 5, clean, floor, "tp @s 0.5 64.6 -4.4 0 12");
            for (int i = 0; i < 6; i++) this.add(null, 1, "summon the_brine:kindle %s 64 0.5 {NoAI:1b,NoGravity:1b,PersistenceRequired:1b,Rotation:[180f,0f],Soaked:%d%s}".formatted(4 - i * 1.4, new int[]{0, 350, 640, 800, 960, 1190}[i], into.isEmpty() ? "" : ",Into:\"" + into + "\""));
            for (int i = 0; i < 4; i++) this.add("kindle_ripe%s_%d".formatted(into, i), 8);
        }
        if (has.test("kindle_dive")) {
            this.wipe();
            this.add(null, 5, clean, floor, "fill 1 62 -1 4 62 2 lava", "tp @s 0.7 62.9 -3 0 20");
            this.add(null, 1, "summon the_brine:kindle -3.5 63 0.5 {PersistenceRequired:1b,Rotation:[-90f,0f]}");
            for (int i = 0; i < 80; i++) this.add("kindle_dive_%03d".formatted(i), 1);
        }
    }

    private void planUranium(java.util.function.Predicate<String> has) {
        var uranium = io.github.ashrielv.thebrine.metal.Metal.URANIUM;
        String clean = "fill -16 63 -16 16 80 16 air replace smooth_stone", floor = "fill -16 58 -16 16 62 16 smooth_stone", slow = "attributes:[{id:\"minecraft:generic.movement_speed\",base:0}]";
        String foe = "summon husk %s 63 0.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[90f,0f],Health:%sf,attributes:[{id:\"minecraft:generic.max_health\",base:900},{id:\"minecraft:generic.knockback_resistance\",base:1}]}";
        java.util.function.Function<ServerLevel, net.minecraft.world.entity.Mob> husk = level -> level.getEntities(EntityType.HUSK, LivingEntity::isAlive).stream().findFirst().orElse(null);
        if (has.test("uranium_look")) {
            this.wipe();
            this.add(null, 5, clean, "tp @s 0.5 63.3 -3.4 0 4", "time set 6000");
            this.add("uranium_look", 40, "summon the_brine:uranium_flicker 1.6 63 0.5 {NoAI:1b,Rotation:[160f,0f]}", "summon the_brine:uranium_blaze -0.9 63.4 0.5 {NoAI:1b,Rotation:[180f,0f]}");
            this.add("uranium_look_night", 10, "time set 18000");
            this.add(null, 2, "time set 6000");
        }
        // Close to its rods, with one pair more each time, and from far enough away to see a wave.
        for (int pairs = 1; pairs <= 4; pairs++) for (String kind : List.of("tap", "wave", "wave_night")) {
            String name = "uranium_" + kind + pairs;
            if (!has.test(name)) continue;
            boolean wave = !kind.equals("tap");
            float health = 20 * (1.1F - pairs * 0.25F);
            this.wipe();
            this.add(null, 5, clean, floor, "fill -16 63 9 16 72 9 " + (wave ? "air" : "gray_concrete"), "time set " + (kind.endsWith("night") ? 18000 : 6000), wave ? "tp @s 0.5 74 -22 0 24" : "tp @s 0.5 64 -2.6 0 12");
            this.add(null, 20, "summon the_brine:uranium_flicker 0.5 63 0.5 {Rotation:[180f,0f],PersistenceRequired:1b," + slow + "}", foe.formatted("5.5", 900));
            for (int i = 0; i < (wave ? 52 : 70); i++) this.add("%s_%03d".formatted(name, i), i < 4 ? 3 : 1, level -> {
                metalMob(level, uranium, false).setHealth(health);
                metalMob(level, uranium, false).setTarget(husk.apply(level));
            });
            this.add(null, 5, "time set 6000", "fill -16 63 9 16 72 9 gray_concrete");
        }
        // The beam: from the side, close to its rods, and what is left of somebody.
        for (String name : List.of("uranium_beam", "uranium_beam_night", "uranium_rods", "uranium_stain")) if (has.test(name)) {
            boolean rods = name.endsWith("rods"), stain = name.endsWith("stain");
            this.wipe();
            this.add(null, 5, clean, floor, "fill -16 63 -8 16 64 8 air", "fill -16 63 9 16 72 9 " + (name.endsWith("beam") || name.endsWith("night") ? "air" : "gray_concrete"), "time set " + (name.endsWith("night") ? 18000 : 6000),
                    rods ? "tp @s -4.5 65 -5 0 6" : stain ? "tp @s 5.5 65.6 -3.2 0 34" : "tp @s 0.5 67.5 -11 0 14");
            this.add(null, 20, "summon the_brine:uranium_blaze -4.5 63.4 0.5 {Rotation:[-90f,0f],PersistenceRequired:1b," + slow + "}", foe.formatted("5.5", stain ? 10 : 900));
            if (stain) this.add(null, 44, level -> metalMob(level, uranium, true).setTarget(husk.apply(level)));
            for (int i = 0; i < (stain ? 40 : 100); i++) this.add("%s_%03d".formatted(name, i), stain ? 1 : i < 8 ? 5 : i < 30 ? 1 : 2, level -> {
                var victim = husk.apply(level);
                if (victim != null) metalMob(level, uranium, true).setTarget(victim);
            });
            this.add(null, 5, "time set 6000", "fill -16 63 9 16 72 9 gray_concrete");
        }
        // Through the eyes of whoever gets hit, with a wave and with a beam.
        for (boolean beam : new boolean[]{false, true}) {
            String name = beam ? "uranium_victim_beam" : "uranium_victim_wave";
            if (!has.test(name)) continue;
            this.wipe();
            this.add(null, 5, clean, floor, "time set 6000", "gamemode survival", "effect clear @s", "tp @s 0.5 63 -5 0 0", "attribute @s minecraft:generic.max_health base set 400", "effect give @s minecraft:instant_health 1 9");
            this.add(null, 30, "summon the_brine:uranium_%s 0.5 63.4 2.5 {Rotation:[180f,0f],PersistenceRequired:1b,%s}".formatted(beam ? "blaze" : "flicker", slow));
            if (beam) this.add(null, 46, level -> metalMob(level, uranium, true).setTarget(level.players().get(0)));
            for (int i = 0; i < (beam ? 60 : 50); i++) this.add("%s_%03d".formatted(name, i), 1, level -> metalMob(level, uranium, beam).setTarget(level.players().get(0)));
            this.add(null, 5, "attribute @s minecraft:generic.max_health base set 20", "clear @s", "gamemode spectator", "effect give @s night_vision infinite 0 true");
        }
        // The end, close to it and from far away. Afterwards the place has to be built again.
        for (String name : List.of("uranium_end", "uranium_end_night", "uranium_blast", "uranium_blast_night")) if (has.test(name)) {
            boolean blast = name.contains("blast");
            this.wipe();
            this.add(null, 5, clean, floor, "fill -16 63 9 16 72 9 air", "time set " + (name.endsWith("night") ? 18000 : 6000), blast ? "tp @s 0.5 76 -54 0 0" : "tp @s 0.5 70.4 -4.5 0 0");
            this.add(null, 20, "summon the_brine:uranium_blaze 0.5 63.4 0.5 {Rotation:[180f,0f],PersistenceRequired:1b}");
            this.add(null, blast ? 168 : 2, level -> metalMob(level, uranium, true).setHealth(5));
            for (int i = 0; i < (blast ? 72 : 82); i++) this.add("%s_%03d".formatted(name, i), blast ? i < 24 ? 1 : 4 : i < 60 ? 2 : 1);
            this.add(null, 20, "time set 6000", floor, clean, "fill -16 63 9 16 72 9 gray_concrete");
        }
    }

    /** Some of them for the invar blaze that is there. */
    private static void forgelings(ServerLevel level, int count) {
        var blaze = metalMob(level, io.github.ashrielv.thebrine.metal.Metal.INVAR, true);
        InvarTests.make(level, (io.github.ashrielv.thebrine.metal.InvarBlaze) blaze, count);
    }

    /** The camera goes around whoever it looks at. */
    private static void look(ServerLevel level, net.minecraft.world.entity.Mob mob, double away, float side, double height, float down) {
        float yaw = mob.yHeadRot + side;
        var ahead = net.minecraft.world.phys.Vec3.directionFromRotation(0, yaw).scale(away);
        level.players().get(0).teleportTo(level, mob.getX() + ahead.x, mob.getY() + height, mob.getZ() + ahead.z, yaw + 180, down);
    }

    private void planConstantan(java.util.function.Predicate<String> has) {
        var constantan = io.github.ashrielv.thebrine.metal.Metal.CONSTANTAN;
        String clean = "fill -16 63 -16 16 80 16 air replace smooth_stone", foe = "{NoAI:1b,Silent:1b,Rotation:[90f,0f],Health:900f,attributes:[{id:\"minecraft:generic.max_health\",base:900}]}";
        String slow = "attributes:[{id:\"minecraft:generic.movement_speed\",base:0}]";
        if (has.test("constantan_look")) {
            this.wipe();
            this.add(null, 5, clean, "tp @s 0.5 63.3 -3.4 0 4", "time set 6000");
            this.add("constantan_look", 40, "summon the_brine:constantan_flicker 1.6 63 0.5 {Rotation:[160f,0f],PersistenceRequired:1b," + slow + "}", "summon the_brine:constantan_blaze -0.9 63.4 0.5 {NoAI:1b,Rotation:[180f,0f]}");
            this.add("constantan_look_night", 10, "time set 18000");
            this.add(null, 2, "time set 6000");
        }
        // The shield breaks, and it gets a new one.
        for (boolean front : new boolean[]{true, false}) {
            String name = "constantan_daze_" + (front ? "front" : "side");
            if (!has.test(name)) continue;
            this.wipe();
            this.add(null, 45, clean, "tp @s 0.5 66 -11.5 0 12", "time set 6000", "summon the_brine:constantan_flicker 0 63 0.5 {Rotation:[-90f,0f],PersistenceRequired:1b," + slow + "}", "summon iron_golem 9 63 0.5 " + foe);
            for (int i = 0; i < 72; i++) {
                int shot = i;
                this.add("%s_%03d".formatted(name, i), 2, level -> {
                    var mob = (io.github.ashrielv.thebrine.metal.ConstantanFlicker) metalMob(level, constantan, false);
                    if (shot == 2 || shot == 4) mob.hurt(level.damageSources().mobAttack(golem(level)), shot == 2 ? 6 : 30);
                    look(level, mob, 2.9, front ? 25 : 90, -0.7, 4);
                });
            }
        }
        // It pushes somebody into a wall, or over an edge.
        if (has.test("constantan_ram")) {
            this.wipe();
            this.add(null, 5, clean, "tp @s 0.5 65.2 -7.2 0 14", "time set 6000", "fill 6 63 -3 7 66 4 smooth_stone");
            this.add(null, 45, "summon the_brine:constantan_flicker -5 63 0.5 {Rotation:[-90f,0f],PersistenceRequired:1b}", "summon husk 1 63 0.5 {Silent:1b,PersistenceRequired:1b,Rotation:[90f,0f],Health:900f,attributes:[{id:\"minecraft:generic.max_health\",base:900},{id:\"minecraft:generic.movement_speed\",base:0}]}");
            for (int i = 0; i < 70; i++) this.add("constantan_ram_%03d".formatted(i), 2, level -> metalMob(level, constantan, false).setTarget(level.getEntities(EntityType.HUSK, husk -> true).get(0)));
            this.add(null, 2, clean);
        }
        for (Object[] scene : new Object[][]{{"wall", 1, 26, 3.4}, {"crush", 2, 80, 3.4}}) for (boolean front : new boolean[]{true, false}) {
            String name = "constantan_" + scene[0] + (front ? "_front" : "_side");
            if (!has.test(name) && !has.test("constantan_" + scene[0])) continue;
            boolean wall = scene[0].equals("wall");
            this.wipe();
            this.add(null, wall ? 14 : 212, level -> {
                metalMob(level, constantan, true).setTarget(golem(level));
            }, clean, "tp @s 0.5 66 -11.5 0 12", "time set 6000", "summon the_brine:constantan_blaze 0 63 0.5 {Rotation:[-90f,0f]," + slow + "}", "summon iron_golem 9 63 0.5 " + foe);
            for (int i = 0; i < (int) scene[2]; i++) {
                int shot = i;
                this.add("%s_%03d".formatted(name, i), (int) scene[1], level -> {
                    var mob = metalMob(level, constantan, true);
                    mob.setTarget(golem(level));
                    if (wall && shot == 1) force((io.github.ashrielv.thebrine.metal.MetalMob) mob, io.github.ashrielv.thebrine.metal.Move.WALL);
                    look(level, mob, (double) scene[3], front ? 25 : 90, -0.55, 0);
                });
            }
        }
        // All of it from afar: the walls, how they close in, and the bashing, with and without a ceiling.
        for (String name : List.of("constantan_cage", "constantan_ceiling", "constantan_cage_night")) if (has.test(name)) {
            this.wipe();
            this.add(null, 5, clean, "tp @s 1.5 65.4 -7.4 0 12", "time set " + (name.endsWith("night") ? 18000 : 6000));
            if (name.endsWith("ceiling")) this.add(null, 2, "fill 1 67 -2 7 67 3 smooth_stone");
            this.add(null, 5, level -> metalMob(level, constantan, true).setTarget(level.getEntities(EntityType.HUSK, husk -> true).get(0)), "summon the_brine:constantan_blaze -3.5 63 0.5 {Rotation:[-90f,0f]," + slow + "}",
                    "summon husk 4 63 0.5 {Silent:1b,PersistenceRequired:1b,Rotation:[90f,0f],Health:900f,attributes:[{id:\"minecraft:generic.max_health\",base:900},{id:\"minecraft:generic.movement_speed\",base:0}]}");
            for (int i = 0; i < 118; i++) this.add("%s_%03d".formatted(name, i), i < 50 ? 4 : 2, level -> metalMob(level, constantan, true).setTarget(level.getEntities(EntityType.HUSK, husk -> true).get(0)));
            this.add(null, 2, clean, "time set 6000");
        }
        if (has.test("constantan_fort")) {
            this.wipe();
            this.add(null, 5, clean, "tp @s 1.5 65.4 -7.4 0 12", "time set 6000");
            this.add(null, 5, "summon the_brine:constantan_blaze -1 63 0.5 {Rotation:[-90f,0f],Health:6f}", "summon iron_golem 6 63 0.5 " + foe);
            for (int i = 0; i < 40; i++) {
                int shot = i;
                this.add("constantan_fort_%03d".formatted(i), 4, level -> {
                    metalMob(level, constantan, true).setTarget(golem(level));
                    // Somebody breaks one of them.
                    if (shot == 30) level.getEntities(Content.FORCE_FIELD.get(), field -> field.side() == net.minecraft.core.Direction.NORTH).get(0).hurt(level.damageSources().mobAttack(golem(level)), 20);
                });
            }
        }
        // The real thing: a player who moves on their own computer gets pushed into a wall, and suffocates, and is walled in.
        if (has.test("constantan_player")) {
            this.wipe();
            this.add(null, 5, clean, "fill 6 63 -4 7 66 5 smooth_stone", "tp @s 2.5 63 0.5 90 0", "gamemode survival", "effect clear @s", "time set 6000", "gamerule naturalRegeneration false");
            this.add(null, 45, "summon the_brine:constantan_flicker -4 63 0.5 {Rotation:[-90f,0f],PersistenceRequired:1b}");
            for (int i = 0; i < 60; i++) this.add("constantan_player_%03d".formatted(i), 3, level -> {
                Player player = level.players().get(0);
                metalMob(level, constantan, false).setTarget(player);
                DevTest.LOG.info("PLAYER at {} {} {}, health {}, in a wall: {}", player.getX(), player.getY(), player.getZ(), player.getHealth(), player.isInWall());
            });
            this.add(null, 5, clean, "effect give @s instant_health 1 10");
            this.wipe();
            this.add(null, 5, "tp @s 2.5 63 0.5 90 0", "summon the_brine:constantan_blaze -5 63 0.5 {Rotation:[-90f,0f]," + slow + "}");
            for (int i = 0; i < 110; i++) this.add("constantan_player_%03d".formatted(i + 60), 3, level -> {
                Player player = level.players().get(0);
                metalMob(level, constantan, true).setTarget(player);
                DevTest.LOG.info("PLAYER at {} {} {}, health {}, on {}", player.getX(), player.getY(), player.getZ(), player.getHealth(), player.getVehicle());
            });
            this.add(null, 5, "gamemode spectator", "gamerule naturalRegeneration true");
        }
    }

    private void planBrass(java.util.function.Predicate<String> has) {
        var brass = io.github.ashrielv.thebrine.metal.Metal.BRASS;
        String clean = "fill -16 63 -16 16 80 16 air replace smooth_stone", foe = "{NoAI:1b,Silent:1b,Rotation:[90f,0f],Health:900f,attributes:[{id:\"minecraft:generic.max_health\",base:900}]}";
        String stuck = "{Silent:1b,Rotation:[%sf,0f],PersistenceRequired:1b,attributes:[{id:\"minecraft:generic.movement_speed\",base:0}]}";
        if (has.test("brass_look")) {
            this.wipe();
            this.add(null, 5, clean, "tp @s 0.5 63.3 -3.4 0 4", "time set 6000");
            this.add("brass_look", 30, "summon the_brine:brass_flicker 1.4 63 0.5 {NoAI:1b,Rotation:[160f,0f]}", "summon the_brine:brass_blaze -0.6 63.4 0.5 {NoAI:1b,Rotation:[180f,0f]}");
            this.add("brass_look_night", 10, "time set 18000");
            this.add(null, 2, "time set 6000");
        }
        // Name, ticks between two pictures, how many of them, and how far away the camera is.
        for (Object[] scene : new Object[][]{{"chime", 2, 34, 2.3}, {"flute", 2, 32, 2.4}, {"whistle", 1, 28, 2.4}, {"bell", 2, 34, 3.4}, {"harp", 2, 36, 2.4}, {"thrum", 2, 30, 2.6}}) for (boolean front : new boolean[]{true, false}) {
            String name = "brass_" + scene[0] + (front ? "_front" : "_side");
            if (!has.test(name) && !has.test("brass_" + scene[0])) continue;
            boolean big = List.of("bell", "harp", "thrum").contains((String) scene[0]);
            this.wipe();
            this.add(null, 5, clean, "tp @s 0.5 66 -11.5 0 12", "time set 6000");
            this.add(null, 25, "summon the_brine:brass_%s 0 63 0.5 {Rotation:[-90f,0f],attributes:[{id:\"minecraft:generic.movement_speed\",base:0}]}".formatted(big ? "blaze" : "flicker"), "summon iron_golem 9 63 0.5 " + foe);
            for (int i = 0; i < (int) scene[2]; i++) {
                int shot = i;
                this.add("%s_%03d".formatted(name, i), (int) scene[1], level -> {
                    var mob = metalMob(level, brass, big);
                    mob.setTarget(golem(level));
                    // It cannot hum without knowing at whom.
                    if (scene[0].equals("thrum")) start((io.github.ashrielv.thebrine.metal.MetalMob) mob, io.github.ashrielv.thebrine.metal.Move.THRUM, golem(level));
                    else if (shot == 1) force((io.github.ashrielv.thebrine.metal.MetalMob) mob, io.github.ashrielv.thebrine.metal.Move.valueOf(((String) scene[0]).toUpperCase(java.util.Locale.ROOT)));
                    look(level, mob, (double) scene[3], front ? 25 : 90, big ? -0.55 : -0.7, big ? 0 : 4);
                });
            }
        }
        if (has.test("brass_hop")) {
            this.wipe();
            this.add(null, 5, clean, "tp @s 0.5 64 -3.8 0 12", "time set 6000");
            this.add(null, 10, "summon the_brine:brass_flicker 5 63 0.5 {Rotation:[90f,0f]}");
            for (int i = 0; i < 70; i++) this.add("brass_hop_%03d".formatted(i), 1, level -> metalMob(level, brass, false).getNavigation().moveTo(-7, 63, 0.5, 1));
        }
        // All of them together: the camera, the instrument, pictures, and ticks between them.
        for (Object[] scene : new Object[][]{{"brass_help", "tp @s 0.3 65 -4.6 0 18", "CHIME", false, 40, 2}, {"brass_strength", "tp @s 0.3 65 -4.6 0 18", "FLUTE", false, 40, 2}, {"brass_alarm", "tp @s 0.5 67 -7.5 0 22", "BELL", true, 40, 2},
                {"brass_notes", "tp @s 0.3 65 -4.6 0 16", "HARP", true, 60, 2}, {"brass_hum", "tp @s 1.5 65.5 -8 0 14", "THRUM", true, 40, 2}, {"brass_hum_night", "tp @s 1.5 65.5 -8 0 14", "THRUM", true, 40, 2}}) {
            String name = (String) scene[0];
            if (!has.test(name)) continue;
            this.wipe();
            this.add(null, 5, clean, (String) scene[1], "time set " + (name.endsWith("night") ? 18000 : 6000));
            List<String> summons = new ArrayList<>(List.of("summon the_brine:brass_%s 0 63 2 {Rotation:[-90f,0f],attributes:[{id:\"minecraft:generic.movement_speed\",base:0}]}".formatted((boolean) scene[3] ? "blaze" : "flicker"), "summon iron_golem 8 63 1 " + foe));
            if (!name.startsWith("brass_hum")) for (int i = 0; i < 5; i++) summons.add("summon %s %s 63 %s ".formatted(List.of("spider", "husk", "creeper", "pillager", "witch").get(i), -4 + i * 1.9, i % 2 * 3.4 - 0.4) + stuck.formatted(200 - i * 10));
            this.add(null, 25, summons.toArray(String[]::new));
            for (int i = 0; i < (int) scene[4]; i++) {
                int shot = i;
                this.add("%s_%03d".formatted(name, i), (int) scene[5], level -> {
                    var mob = metalMob(level, brass, (boolean) scene[3]);
                    mob.setTarget(golem(level));
                    if (mob.tickCount < 40 && shot > 0 || shot == 0) start((io.github.ashrielv.thebrine.metal.MetalMob) mob, io.github.ashrielv.thebrine.metal.Move.valueOf((String) scene[2]), golem(level));
                });
            }
            this.add(null, 2, "time set 6000");
        }
        if (has.test("brass_note_close")) {
            // The note above a head, before and after the hit that it takes.
            this.wipe();
            this.add(null, 5, clean, "tp @s 0.5 63.9 -2.9 0 -2", "time set 6000");
            this.add(null, 20, "summon husk 0.5 63 0.5 " + stuck.formatted(180), "summon creeper 2 63 0.5 " + stuck.formatted(170), "summon the_brine:bronze_flicker -1 63 0.5 {NoAI:1b,Rotation:[190f,0f]}");
            for (int i = 0; i < 34; i++) {
                int shot = i;
                this.add("brass_note_close_%03d".formatted(i), 2, level -> {
                    for (var entity : level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(net.minecraft.world.entity.Mob.class), mob -> true)) {
                        if (shot == 0) entity.setData(Content.GUARD_NOTE, new io.github.ashrielv.thebrine.metal.GuardNote(level.getGameTime(), level.getGameTime() + 1200, 1));
                        if (shot == 24 && entity.getType() == EntityType.HUSK) entity.hurt(level.damageSources().mobAttack(level.getEntities(EntityType.CREEPER, mob -> true).get(0)), 5);
                    }
                });
            }
        }
        for (String disc : List.of("pigstep", "otherside", "cat")) if (has.test("brass_sing_" + disc)) this.planSinging("minecraft:music_disc_" + disc);
        for (String name : List.of("brass_music", "brass_music_close")) if (has.test(name)) {
            // No sound comes out of this game, but they nod to it anyway.
            this.wipe();
            this.add(null, 5, clean, name.endsWith("close") ? "tp @s 0.5 63.1 -2.9 0 0" : "tp @s 0.5 64.5 -5 0 10", "time set 6000", "setblock 0 63 2 jukebox");
            this.add(null, 90, level -> {
                if (level.getBlockEntity(new net.minecraft.core.BlockPos(0, 63, 2)) instanceof net.minecraft.world.level.block.entity.JukeboxBlockEntity jukebox) jukebox.setTheItem(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.MUSIC_DISC_OTHERSIDE));
            }, "summon the_brine:brass_flicker 1.6 63 0.5 {NoAI:1b,Rotation:[170f,0f]}", "summon the_brine:brass_blaze -0.6 63.3 0.5 {NoAI:1b,Rotation:[185f,0f]}");
            for (int i = 0; i < 44; i++) this.add("%s_%03d".formatted(name, i), 1);
            this.add(null, 2, "setblock 0 63 2 air");
        }
    }

    /** Turns only this one on, and only if all of it ends up in a file. */
    private static boolean turnOn(net.minecraft.sounds.SoundSource loud) {
        String device = org.lwjgl.openal.ALC10.alcGetString(org.lwjgl.openal.ALC10.alcGetContextsDevice(org.lwjgl.openal.ALC10.alcGetCurrentContext()), org.lwjgl.openal.ALC11.ALC_ALL_DEVICES_SPECIFIER);
        DevTest.LOG.info("SOUND goes to {}", device);
        if (device == null || !device.contains("Wave")) return false;
        MC.execute(() -> {
            for (var source : net.minecraft.sounds.SoundSource.values())
                MC.options.getSoundSourceOptionInstance(source).set(source == net.minecraft.sounds.SoundSource.MASTER || source == loud ? 1.0 : 0.0);
        });
        return true;
    }

    /** Says when something happens, to find it in the recording. */
    private static Consumer<ServerLevel> mark(String what) {
        return level -> DevTest.LOG.info("MARK {}", what);
    }

    /**
     * Records what the game plays with the jukebox on the left and a blaze on the right, who comes in later, and with a break in between.
     * Only for a game that writes its sound into a file, by means of ALSOFT_CONF: anywhere else it stays silent.
     */
    private void planSinging(String disc) {
        this.wipe();
        this.add(null, 5, "fill -16 63 -16 16 80 16 air replace smooth_stone", "tp @s 0.5 63 0.5 0 0", "time set 6000", "setblock 3 64 0 jukebox");
        this.add(null, 60, level -> {
            if (!turnOn(net.minecraft.sounds.SoundSource.RECORDS)) return;
            var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(disc));
            MC.getSingleplayerServer().execute(() -> {
                if (level.getBlockEntity(new net.minecraft.core.BlockPos(3, 64, 0)) instanceof net.minecraft.world.level.block.entity.JukeboxBlockEntity jukebox) jukebox.setTheItem(new net.minecraft.world.item.ItemStack(item));
            });
        });
        String blaze = "summon the_brine:brass_blaze -2.5 63 0.5 {NoAI:1b,Rotation:[180f,0f]}";
        this.add(null, 140, blaze);
        // The music stands still in the first break, but not in the second one.
        this.add(null, 50, level -> MC.execute(() -> MC.pauseGame(false)));
        this.add(null, 120, level -> MC.execute(() -> MC.setScreen(null)));
        this.add(null, 50, level -> MC.execute(() -> MC.setScreen(new net.minecraft.client.gui.screens.PauseScreen(true))));
        this.add(null, 40, level -> MC.execute(() -> MC.setScreen(null)));
        // Somebody else has to find the place by what is known about it now.
        this.add(null, 20, level -> metalMob(level, io.github.ashrielv.thebrine.metal.Metal.BRASS, true).discard());
        this.add(null, 150, blaze);
        this.add(null, 40, "setblock 3 64 0 air");
        this.add(null, 5, level -> MC.execute(() -> MC.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(0.0)));
    }

    /** Lets it play for real, with everything that it needs to know for that. */
    private static void start(io.github.ashrielv.thebrine.metal.MetalMob mob, io.github.ashrielv.thebrine.metal.Move move, LivingEntity target) {
        if (mob.moves().is(move)) return;
        try {
            for (String rest : List.of("bellRest", "harpRest", "humRest", "chimeRest", "fluteRest", "whistleRest")) {
                try {
                    var field = mob.getClass().getDeclaredField(rest);
                    field.setAccessible(true);
                    field.setInt(mob, rest.startsWith(switch (move) {
                        case BELL -> "bell";
                        case HARP -> "harp";
                        case THRUM -> "hum";
                        case CHIME -> "chime";
                        case FLUTE -> "flute";
                        default -> "whistle";
                    }) ? 0 : 1000);
                } catch (NoSuchFieldException ignored) {
                }
            }
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private void planBronze(java.util.function.Predicate<String> has) {
        var bronze = io.github.ashrielv.thebrine.metal.Metal.BRONZE;
        String clean = "fill -16 63 -16 16 80 16 air replace smooth_stone", foe = "{NoAI:1b,Silent:1b,Rotation:[%sf,0f],Health:900f,attributes:[{id:\"minecraft:generic.max_health\",base:900}]}";
        if (has.test("bronze_look")) {
            this.wipe();
            this.add(null, 5, clean, "tp @s 0.5 63.3 -3.4 0 4", "time set 6000");
            this.add("bronze_look", 30, "summon the_brine:bronze_flicker 2 63 0.5 {NoAI:1b,Rotation:[160f,0f]}", "summon the_brine:bronze_blaze 0.4 63.4 0.5 {NoAI:1b,Rotation:[180f,0f]}", "summon the_brine:bone_blaze -1.4 63.4 0.5 {NoAI:1b,Rotation:[200f,0f]}");
            this.add("bronze_look_night", 10, "time set 18000");
            this.add(null, 2, "time set 6000");
        }
        // One move at a time, seen from the front and from the side.
        for (String name : List.of("guard", "parry", "slam", "toss", "clangor", "swoop", "pounce")) for (boolean front : new boolean[]{true, false}) {
            String scene = "bronze_" + name + (front ? "_front" : "_side");
            if (!has.test(scene) && !has.test("bronze_" + name)) continue;
            this.wipe();
            double away = name.equals("pounce") ? 5 : name.equals("swoop") ? 5.5 : 2.2;
            this.add(null, 5, clean, "tp @s 0.5 66 -11.5 0 12", "time set 6000");
            this.add(null, 25, "summon the_brine:bronze_flicker 0 63 0.5 {Rotation:[-90f,0f]}", "summon iron_golem %s 63 0.5 ".formatted(2.4 + (name.equals("pounce") || name.equals("toss") ? 4 : 0)) + foe.formatted(90));
            for (int i = 0; i < 44; i++) {
                int shot = i;
                this.add("%s_%03d".formatted(scene, i), 1, level -> {
                    var mob = metalMob(level, bronze, false);
                    mob.setTarget(golem(level));
                    if (shot == 8 && !name.equals("guard")) {
                        if (name.equals("parry")) mob.hurt(level.damageSources().mobAttack(golem(level)), 3);
                        else force((io.github.ashrielv.thebrine.metal.MetalMob) mob, io.github.ashrielv.thebrine.metal.Move.valueOf(name.toUpperCase(java.util.Locale.ROOT)));
                    }
                    float yaw = mob.yHeadRot + (front ? 28 : 90);
                    var ahead = net.minecraft.world.phys.Vec3.directionFromRotation(0, yaw).scale(away);
                    level.players().get(0).teleportTo(level, mob.getX() + ahead.x, name.equals("swoop") ? 64.2 : 62.4, mob.getZ() + ahead.z, yaw + 180, name.equals("swoop") ? 22 : 6);
                });
            }
        }
        // The camera, ticks until the first picture, pictures, ticks between them, others that are there, and what is forced on the blaze.
        for (Object[] scene : new Object[][]{{"bronze_call", "tp @s 0.5 67 -10.5 0 16", 1, 60, 1, 5, "CALL", false}, {"bronze_toll", "tp @s 0.5 67.5 -11.5 0 20", 1, 130, 2, 0, "TOLL", false}, {"bronze_toll_night", "tp @s 0.5 67.5 -11.5 0 20", 1, 130, 2, 0, "TOLL", false}, {"bronze_call_close", "", 1, 34, 1, 0, "CALL", false},
                {"bronze_toll_close", "", 1, 90, 1, 0, "TOLL", false}, {"bronze_conduct_close", "", 60, 44, 1, 5, "CALL", false}, {"bronze_bones", "tp @s 0.5 67.5 -11.5 0 20", 1, 130, 2, 0, "TOLL", true}}) {
            String name = (String) scene[0];
            if (!has.test(name)) continue;
            boolean close = ((String) scene[1]).isEmpty(), tame = (boolean) scene[7];
            this.wipe();
            this.add(null, 5, clean, "tp @s 0.5 66 -11.5 0 12", "time set " + (name.endsWith("night") ? 18000 : 6000));
            List<String> summons = new ArrayList<>(List.of("summon iron_golem 9 63 0.5 " + foe.formatted(90)));
            for (int i = 0; i < (int) scene[5]; i++) summons.add("summon %s %s 63 %s {Rotation:[-90f,0f],Silent:1b}".formatted(List.of("husk", "skeleton", "creeper", "zombie", "spider").get(i), -6 + i * 1.6, i % 2 * 5 - 2));
            this.add(null, 2, summons.toArray(String[]::new));
            this.add(null, (int) scene[2], level -> {
                var blaze = Content.blaze(bronze).create(level);
                blaze.moveTo(-3, 63.5, 1, -90, 0);
                if (tame) blaze.setData(Content.BOND, new io.github.ashrielv.thebrine.pet.Bond(java.util.UUID.randomUUID(), io.github.ashrielv.thebrine.pet.Bond.Order.FOLLOW, blaze.blockPosition(), 0, java.util.Optional.empty()));
                level.addFreshEntity(blaze);
                blaze.setTarget(golem(level));
            });
            for (int i = 0; i < (int) scene[3]; i++) {
                boolean first = i == 0 && !name.equals("bronze_conduct_close");
                this.add("%s_%03d".formatted(name, i), (int) scene[4], level -> {
                    var mob = metalMob(level, bronze, true);
                    mob.setTarget(golem(level));
                    if (first) force((io.github.ashrielv.thebrine.metal.MetalMob) mob, io.github.ashrielv.thebrine.metal.Move.valueOf((String) scene[6]));
                    if (!close) return;
                    var ahead = net.minecraft.world.phys.Vec3.directionFromRotation(0, mob.yHeadRot + 20).scale(3.4);
                    level.players().get(0).teleportTo(level, mob.getX() + ahead.x, mob.getY() - 0.7, mob.getZ() + ahead.z, mob.yHeadRot + 20 + 180, 0);
                });
            }
            this.add(null, 2, "time set 6000");
        }
        if (has.test("bronze_puff")) {
            this.wipe();
            this.add(null, 5, clean, "tp @s 0.5 64.5 -5 0 6", "time set 6000");
            this.add(null, 5, "summon the_brine:bone_blaze -3 63.4 0.5 {Rotation:[-90f,0f]}", "summon iron_golem 5 63 0.5 " + foe.formatted(90));
            for (int i = 0; i < 40; i++) this.add("bronze_puff_%03d".formatted(i), 1, level -> level.getEntities(Content.BONE_BLAZE.get(), mob -> true).get(0).setTarget(golem(level)));
        }
        if (has.test("bronze_flash")) {
            // The sound on its way to them, and what happens when one of them hits another.
            this.wipe();
            this.add(null, 5, clean, "tp @s -0.6 64 -5 0 2", "time set 18000");
            this.add(null, 5, "summon iron_golem 9 63 0.5 " + foe.formatted(90), "summon husk 0 63 0.5 {Silent:1b,Rotation:[180f,0f],attributes:[{id:\"minecraft:generic.movement_speed\",base:0}]}", "summon creeper 2 63 0.5 {Silent:1b,Rotation:[180f,0f],attributes:[{id:\"minecraft:generic.movement_speed\",base:0}]}", "summon the_brine:bronze_blaze -4.5 63.5 1 {Rotation:[-90f,0f]}");
            for (int i = 0; i < 60; i++) {
                int shot = i;
                this.add("bronze_flash_%03d".formatted(i), 1, level -> {
                    var blaze = metalMob(level, bronze, true);
                    blaze.setTarget(golem(level));
                    if (shot == 0) force((io.github.ashrielv.thebrine.metal.MetalMob) blaze, io.github.ashrielv.thebrine.metal.Move.CALL);
                    var husk = level.getEntities(EntityType.HUSK, entity -> true).get(0);
                    if (shot == 40) husk.hurt(level.damageSources().mobAttack(level.getEntities(EntityType.CREEPER, entity -> true).get(0)), 3);
                });
            }
            this.add(null, 2, "time set 6000");
        }
        for (String name : List.of("bronze_line", "bronze_line_low")) if (has.test(name)) {
            this.wipe();
            this.add(null, 5, clean, name.endsWith("low") ? "tp @s 5.5 62.6 -3 55 0" : "tp @s 0.5 67.5 -10.5 0 24", "time set 6000");
            this.add(null, 20, "summon iron_golem 7 63 0.5 " + foe.formatted(90), "summon the_brine:bronze_blaze -9 63.4 0.5 {Rotation:[-90f,0f]}", "summon the_brine:bronze_flicker -6 63 -3 {Rotation:[-90f,0f]}", "summon the_brine:bronze_flicker -7 63 0 {Rotation:[-90f,0f]}", "summon the_brine:bronze_flicker -6 63 3 {Rotation:[-90f,0f]}", "summon the_brine:bronze_flicker -8 63 5 {Rotation:[-90f,0f]}");
            for (int i = 0; i < 90; i++) this.add("%s_%03d".formatted(name, i), 3, level -> metalMob(level, bronze, true).setTarget(golem(level)));
        }
    }

    /** The mob types are not there yet when the scenes are planned. */
    private static net.minecraft.world.entity.Mob metalMob(ServerLevel level, io.github.ashrielv.thebrine.metal.Metal metal, boolean blaze) {
        EntityType<? extends net.minecraft.world.entity.Mob> type = blaze ? Content.blaze(metal) : Content.flicker(metal);
        return level.getEntities(type, entity -> true).get(0);
    }

    /** What only those of copper do. */
    private void planCopper(java.util.function.Predicate<String> has) {
        String turned = "{NoAI:1b,Rotation:[%sf,0f]}", foe = "{NoAI:1b,Silent:1b,Rotation:[90f,0f],Health:900f,attributes:[{id:\"minecraft:generic.max_health\",base:900}]}";
        String clean = "fill -16 63 -16 16 66 8 air replace fire";
        if (has.test("copper_stages")) {
            this.wipe();
            this.add(null, 5, "tp @s 0.5 62.9 -5.2 0 2");
            List<String> summons = new ArrayList<>();
            for (int i = 0; i < 6; i++) {
                summons.add("summon the_brine:copper_flicker %s 63 0 {NoAI:1b,Rotation:[180f,0f],Oxidation:%d}".formatted(4.5 - i * 1.6, i * 1190));
                summons.add("summon the_brine:copper_blaze %s 64.3 2.5 {NoAI:1b,Rotation:[180f,0f],Oxidation:%d}".formatted(5.0 - i * 1.8, i * 1190));
            }
            this.add("copper_stages", 12, summons.toArray(String[]::new));
        }
        for (String kind : List.of("flicker", "blaze")) {
            if (has.test("copper_" + kind + "_collapse")) {
                this.wipe();
                this.add(null, 5, clean, "tp @s 0.5 62.6 -2.6 0 12");
                this.add(null, 5, "summon the_brine:copper_%s 0.5 63 0.5 {Rotation:[180f,0f],Oxidation:5990}".formatted(kind));
                this.series("copper_" + kind + "_collapse", 27, 3, level -> level.getEntities((net.minecraft.world.entity.Entity) null, new net.minecraft.world.phys.AABB(-5, 60, -5, 5, 68, 5),
                        mob -> mob instanceof io.github.ashrielv.thebrine.metal.CopperMob).forEach(mob -> {
                            // Out of the water it would never happen, but there it is hard to see.
                            CopperTests.edit(mob, tag -> tag.putInt("Oxidation", 6000));
                            force((io.github.ashrielv.thebrine.metal.MetalMob) mob, io.github.ashrielv.thebrine.metal.Move.COLLAPSE);
                        }));
                this.add("copper_" + kind + "_pile", 5);
                this.series("copper_" + kind + "_awaken", 18, 3, level -> {
                    try {
                        var awaken = io.github.ashrielv.thebrine.metal.OxidizedPile.class.getDeclaredMethod("awaken", ServerLevel.class, net.minecraft.core.BlockPos.class, net.minecraft.world.level.block.state.BlockState.class);
                        awaken.setAccessible(true);
                        var pos = new net.minecraft.core.BlockPos(0, 63, 0);
                        awaken.invoke(null, level, pos, level.getBlockState(pos));
                    } catch (ReflectiveOperationException e) {
                        throw new IllegalStateException(e);
                    }
                });
            }
        }
        if (has.test("copper_piles")) {
            this.wipe();
            List<String> blocks = new ArrayList<>(List.of("tp @s 0.5 63.2 -3.6 0 22"));
            String[] facing = {"north", "east", "south", "west"};
            for (int i = 0; i < 4; i++) for (boolean blaze : new boolean[]{false, true}) blocks.add("setblock %d 63 %d the_brine:oxidized_copper_pile[facing=%s,blaze=%s]".formatted(2 - i * 2 + (blaze ? 1 : 0), blaze ? 2 : 0, facing[i], blaze));
            this.add("copper_piles", 15, blocks.toArray(String[]::new));
String shown = "summon item_display %s 64.6 0.5 {item:{id:\"the_brine:%s\",count:1},item_display:\"%s\",Rotation:[180f,0f]}";
            this.add("copper_pile_item", 15, shown.formatted(2.5, "oxidized_copper_pile", "gui"), shown.formatted(1.2, "oxidized_copper_pile", "ground"), shown.formatted(0, "copper_flicker_spawn_egg", "gui"), shown.formatted(-1.3, "copper_blaze_spawn_egg", "gui"));
            this.add(null, 3, "kill @e[type=item_display]", "fill -8 63 -2 8 63 4 air");
        }
        if (has.test("copper_drink")) {
            this.wipe();
            for (String fluid : List.of("water", "lava")) {
                this.add(null, 5, clean, "tp @s 0.5 62.9 -3.4 0 8", "setblock 0 62 0 " + fluid);
                this.add(null, 1, "summon the_brine:copper_blaze 0.5 63.2 0.5 {Rotation:[180f,0f]}");
                this.series("copper_drink_" + fluid, 30, 3, level -> {
                });
                this.wipe();
                this.add(null, 2, "setblock 0 62 0 smooth_stone");
            }
        }
        for (String fluid : List.of("water", "lava", "milk", "bucketed")) {
            if (!has.test("copper_jet") && !has.test("copper_jet_" + fluid)) continue;
            String id = fluid.equals("milk") ? "the_beyond:gellid_void" : "minecraft:" + (fluid.equals("bucketed") ? "milk" : fluid);
            this.wipe();
            this.add(null, 5, clean, "tp @s 0.5 63.3 -5.6 0 6");
            this.add(null, 12, "summon the_brine:copper_blaze -4 63.4 0.5 {Rotation:[-90f,0f],Fluid:\"%s\",FluidAmount:400}".formatted(id), "summon iron_golem 5 63 0.5 " + foe);
            this.series("copper_jet_" + fluid, 16, 2, level -> level.getEntities(Content.blaze(io.github.ashrielv.thebrine.metal.Metal.COPPER), mob -> true).get(0).hurt(level.damageSources().mobAttack(golem(level)), 1));
            this.add("copper_jet_" + fluid + "_close", 4, "tp @s -3.2 63.4 -3 10 8");
        }
        if (has.test("copper_scared")) {
            this.wipe();
            this.add("copper_scared_before", 25, clean, "tp @s 0.5 62.8 -2.8 0 5", "summon the_brine:copper_flicker 0.5 63 0 " + turned.formatted(180));
            this.series("copper_scared", 6, 5, level -> {
            }, "summon the_brine:brine 4 63 1 " + turned.formatted(90));
        }
        boolean ponders = net.neoforged.fml.ModList.get().isLoaded("create");
        // Alone, as it registers all of them once more.
        if (ponders && has.test("ponder_lang")) this.add(null, 20, level -> MC.execute(Ponder::texts));
        if (ponders) for (String scene : Ponder.SCENES) {
            if (!has.test("ponder_" + scene)) continue;
            // They are long, so they run at four times their speed.
            this.add(null, 5, level -> MC.execute(() -> Ponder.open(scene)));
            this.series("ponder_" + scene, 20, 18, level -> {
            });
            this.add(null, 5, level -> MC.execute(() -> MC.setScreen(null)));
        }
        if (has.test("copper_diving")) {
            this.wipe();
            this.add(null, 10, "tp @s 0.5 50.2 -24.5 0 0", "summon the_brine:copper_flicker -0.7 50.6 -20 {Rotation:[180f,0f]}", "summon the_brine:copper_blaze 1.4 50.5 -20 " + turned.formatted(180));
            this.series("copper_diving", 6, 8, level -> {
            });
        }
    }

    /** An arrow from the front knocks down a cross. */
    private static void blockOne(ServerLevel level) {
        var blaze = level.getEntities(Content.blaze(io.github.ashrielv.thebrine.metal.Metal.IRON), mob -> true).get(0);
        blaze.invulnerableTime = 0;
        blaze.hurt(level.damageSources().mobAttack(golem(level)), 3);
    }

    private void fight(java.util.function.Predicate<String> has, String mob, double away, String name, double distance, int before, int count, int interval) {
        double x = -distance / 2;
        this.fight(has, mob, "%s 62.7 %s 0 3".formatted(x + (distance > 4 ? 2.2 : 1), 0.5 - away), name, distance, before, count, interval);
    }

    private void fight(java.util.function.Predicate<String> has, String mob, String camera, String name, double distance, int before, int count, int interval) {
        if (!has.test(mob) && !has.test(mob + "_" + name)) return;
        double x = -distance / 2;
        this.wipe();
        this.add(null, 4, "fill -16 63 -16 16 66 8 air replace fire", "tp @s " + camera);
        this.add(null, 4, "summon the_brine:%s %s 63.1 0.5 {Rotation:[-90f,0f]}".formatted(mob, x),
                "summon iron_golem %s 63 0.5 {NoAI:1b,Silent:1b,Rotation:[90f,0f],Health:900f,attributes:[{id:\"minecraft:generic.max_health\",base:900}]}".formatted(distance / 2));
        this.add(null, before, level -> level.getAllEntities().forEach(entity -> {
            if (entity instanceof net.minecraft.world.entity.Mob fighter && entity instanceof io.github.ashrielv.thebrine.metal.MetalMob) fighter.setTarget(golem(level));
        }));
        this.series(mob + "_" + name, count, interval, level -> {
        });
    }

    /** Kill would leave a cloud and someone who takes a second to fall over. */
    /** As if it were far above the clouds. */
    private static void noAir(io.github.ashrielv.thebrine.metal.AluminumBlaze blaze, boolean none) {
        try {
            var field = io.github.ashrielv.thebrine.metal.AluminumBlaze.class.getDeclaredField("AIR");
            field.setAccessible(true);
            @SuppressWarnings("unchecked") var air = (net.minecraft.network.syncher.EntityDataAccessor<Float>) field.get(null);
            blaze.getEntityData().set(air, none ? 0F : 1F);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private void wipe() {
        for (int again = 0; again < 2; again++) this.add(null, 2, level -> {
            List<net.minecraft.world.entity.Entity> all = new ArrayList<>();
            level.getAllEntities().forEach(all::add);
            all.stream().filter(entity -> !(entity instanceof Player)).forEach(net.minecraft.world.entity.Entity::discard);
        }, "fill -16 63 -16 16 80 16 air replace the_brine:invar_rune");
        this.add("wipe", 2);
    }

    private static void force(io.github.ashrielv.thebrine.metal.MetalMob mob, io.github.ashrielv.thebrine.metal.Move move) {
        try {
            var start = mob.moves().getClass().getDeclaredMethod("start", io.github.ashrielv.thebrine.metal.Move.class);
            start.setAccessible(true);
            start.invoke(mob.moves(), move);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Flicker flicker(ServerLevel level) {
        return level.getEntities(Content.FLICKER.get(), flicker -> true).get(0);
    }

    /** Everyone should have exactly one bubble, no matter which mod draws it. */
    private void planBubbles() {
        String turned = "{NoAI:1b,Rotation:[%sf,0f]}";
        this.add(null, 60, "gamerule doMobSpawning false", "gamerule doDaylightCycle false", "gamerule sendCommandFeedback false", "gamerule doWeatherCycle false",
                "time set 5000", "gamemode creative", "fill -14 62 -14 14 62 14 smooth_stone", "tp @s 0.5 63 -5 0 8", "effect give @s night_vision infinite 0 true",
                "kill @e[type=!player]");
        this.add("mobs_before", 40, "summon pig 2 63 0 " + turned.formatted(150), "summon villager 0 63 0 " + turned.formatted(180), "summon husk -2.5 63 0 " + turned.formatted(200));
        this.add("mobs", 20, level -> level.getAllEntities().forEach(entity -> {
            if (entity instanceof LivingEntity living && !(entity instanceof Player)) this.bubble(living);
        }));
        this.add("inside", 20, level -> level.players().forEach(this::bubble));
        this.add("third_person", 20);
        this.add("mobs_after", 220);
    }

    private void bubble(LivingEntity entity) {
        entity.addEffect(new MobEffectInstance(Content.bubbled(), 200));
    }

    private static Brine brine(ServerLevel level) {
        return level.getEntities(Content.BRINE.get(), brine -> true).get(0);
    }

    private static IronGolem golem(ServerLevel level) {
        return level.getEntities(EntityType.IRON_GOLEM, LivingEntity::isAlive).get(0);
    }

    private void cast(ServerLevel level) {
        force(level, Brine.Move.CAST);
    }

    private void spin(ServerLevel level) {
        force(level, Brine.Move.SPIN);
    }

    private void collapse(ServerLevel level) {
        brine(level).collapse();
    }

    private static void force(ServerLevel level, Brine.Move move) {
        try {
            var method = Brine.class.getDeclaredMethod("setMove", Brine.Move.class);
            method.setAccessible(true);
            method.invoke(brine(level), move);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Only with Create: what an invar blaze makes in the prism that hangs there. */
    private static final class Etching {
        record Step(String name, java.util.function.Consumer<ServerLevel> action) {
            void act(ServerLevel level) {
                this.action.accept(level);
            }
        }

        static final List<Step> STEPS = List.of(new Step("empty", level -> power(level).open(level.players().get(0))), new Step("one", level -> power(level).setFilter(new ItemStack(net.minecraft.world.item.Items.IRON_BLOCK))),
                new Step("several", level -> power(level).setFilter(item("create:andesite_alloy"))), new Step("chosen", level -> {
                    power(level).choose(item("create:andesite_alloy"), net.minecraft.resources.ResourceLocation.parse("create:mixing/andesite_alloy"));
                    point(0.56, 0.36);
                }), new Step("sequence", level -> {
                    power(level).setFilter(item("create:precision_mechanism"));
                    point(0.5, 0.3);
                }), new Step("pressed", level -> {
                    point(0.02, 0.02);
                    power(level).setFilter(item("create:iron_sheet"));
                }), new Step("cake", level -> power(level).setFilter(item("create:blaze_cake"))), new Step("bucket", level -> power(level).setFilter(new ItemStack(net.minecraft.world.item.Items.LAVA_BUCKET))), new Step("potion", level -> {
                    power(level).setFilter(net.minecraft.world.item.alchemy.PotionContents.createItemStack(net.minecraft.world.item.Items.POTION, net.minecraft.world.item.alchemy.Potions.SWIFTNESS));
                }), new Step("list", level -> {
                    point(0.02, 0.02);
                    ItemStack filter = item("create:filter");
                    filter.set(com.simibubi.create.AllDataComponents.FILTER_ITEMS, net.minecraft.world.item.component.ItemContainerContents.fromItems(java.util.stream.Stream.of("minecraft:stick", "minecraft:iron_block", "minecraft:bedrock", "create:crushing_wheel", "create:track", "minecraft:cake", "create:cogwheel", "minecraft:torch").map(Etching::item).toList()));
                    power(level).setFilter(filter);
                }));

        /** Puts the mouse there, as a part of the screen. */
        private static void point(double x, double y) {
            MC.execute(() -> org.lwjgl.glfw.GLFW.glfwSetCursorPos(MC.getWindow().getWindow(), x * MC.getWindow().getScreenWidth(), y * MC.getWindow().getScreenHeight()));
        }

        static ItemStack item(String name) {
            return new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(name)));
        }

        static io.github.ashrielv.thebrine.metal.Etcher power(ServerLevel level) {
            return (io.github.ashrielv.thebrine.metal.Etcher) io.github.ashrielv.thebrine.pet.Pylon.at(level, new net.minecraft.core.BlockPos(7, 64, 0)).power();
        }

        private static io.github.ashrielv.thebrine.prism.PrismEntity chamber(ServerLevel level) {
            return (io.github.ashrielv.thebrine.prism.PrismEntity) level.getBlockEntity(new net.minecraft.core.BlockPos(6, 64, 0));
        }

        static void lack(ServerLevel level) {
            power(level).setFilter(new ItemStack(net.minecraft.world.item.Items.PISTON));
            chamber(level).store().add(new ItemStack(net.minecraft.world.item.Items.OAK_PLANKS, 2));
        }

        static void prepare(ServerLevel level, boolean fueled) {
            chamber(level).store().take(one -> true, 1000);
            power(level).setFilter(fueled ? item("create:dough") : new ItemStack(net.minecraft.world.item.Items.PISTON));
            if (!fueled) {
                for (Object[] one : new Object[][]{{"oak_planks", 60}, {"cobblestone", 64}, {"cobblestone", 16}, {"iron_ingot", 20}, {"redstone", 20}}) chamber(level).store().add(item("minecraft:" + one[0]).copyWithCount((int) one[1]));
                return;
            }
            power(level).choose(item("create:dough"), net.minecraft.resources.ResourceLocation.parse("create:mixing/dough_by_mixing"));
            chamber(level).store().add(item("create:wheat_flour").copyWithCount(16));
            level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK, new net.minecraft.core.BlockPos(6, 63, -2), null)
                    .fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 16000), net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        }
    }

    /** Only for the client: as if this much was pulling at the link of this one. */
    private static void strain(net.minecraft.core.BlockPos pos, int strain) {
        try {
            var field = io.github.ashrielv.thebrine.metal.NickelTether.class.getDeclaredField("strain");
            field.setAccessible(true);
            field.set(io.github.ashrielv.thebrine.pet.Pylon.at(net.minecraft.client.Minecraft.getInstance().level, pos).power(), strain);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Says how long the frames and the ticks since the last time have taken. */
    private void time(String what) {
        if (what != null) System.out.println("TIME " + what + ": frames " + times(this.frames) + ", ticks " + times(this.serverTicks) + ", sounds " + this.heard);
        this.frames.clear();
        this.serverTicks.clear();
        this.heard = 0;
    }

    private static String times(java.util.Collection<Long> all) {
        long[] sorted = all.stream().mapToLong(Long::longValue).sorted().toArray();
        return sorted.length == 0 ? "none" : "%d, median %.1f ms, worst %.1f ms".formatted(sorted.length, sorted[sorted.length / 2] / 1e6, sorted[sorted.length - 1] / 1e6);
    }

    private void add(String name, int ticks, String... commands) {
        this.add(name, ticks, level -> {
        }, commands);
    }

    private void add(String name, int ticks, Consumer<ServerLevel> action, String... commands) {
        this.scenes.add(new Scene(name, ticks, action, commands));
    }

    private void series(String name, int count, int interval, Consumer<ServerLevel> action, String... commands) {
        for (int i = 0; i < count; i++) {
            if (i == 0) this.add("%s_%02d".formatted(name, i), interval, action, commands);
            else this.add("%s_%02d".formatted(name, i), interval);
        }
    }

    /** JEI is not there while this is compiled. */
    private static void conversions(int page) {
        try {
            var field = Class.forName("io.github.ashrielv.thebrine.compat.viewer.JeiViews").getDeclaredField("runtime");
            field.setAccessible(true);
            Object runtime = field.get(null), recipes = Class.forName("mezz.jei.api.runtime.IJeiRuntime").getMethod("getRecipeManager").invoke(runtime), gui = Class.forName("mezz.jei.api.runtime.IJeiRuntime").getMethod("getRecipesGui").invoke(runtime);
            Class<?> kind = Class.forName("mezz.jei.api.recipe.RecipeType");
            Object type = ((java.util.Optional<?>) Class.forName("mezz.jei.api.recipe.IRecipeManager").getMethod("getRecipeType", net.minecraft.resources.ResourceLocation.class).invoke(recipes, net.minecraft.resources.ResourceLocation.parse("create:mystery_conversion"))).orElseThrow();
            DevTest.LOG.info("JEI knows {}", kind.getMethod("getUid").invoke(type));
            if (page == 0) Class.forName("mezz.jei.api.runtime.IRecipesGui").getMethod("showTypes", java.util.List.class).invoke(gui, java.util.List.of(type));
            else MC.screen.mouseScrolled(MC.getWindow().getGuiScaledWidth() / 2.0, MC.getWindow().getGuiScaledHeight() / 2.0, 0, -1);
        } catch (ReflectiveOperationException e) {
            DevTest.LOG.error("JEI", e);
        }
    }

    /** The scenes that Create shows if one ponders. Only this knows its classes. */
    private static final class Ponder {
        static final java.util.List<String> SCENES = java.util.List.of("pylon0", "pylon1", "pylon2", "prism0", "prism1", "tether0", "tether1", "link0", "seeker0", "seeker1", "rod0", "rod1", "rod2", "glass0", "glass1", "helm0", "hood0", "hood1", "combi0", "combi1");

        /** Whatever they say, for the language file. */
        static void texts() {
            io.github.ashrielv.thebrine.client.ponder.Ponders.gyroscope();
            net.createmod.ponder.foundation.PonderIndex.getLangAccess().provideLang("the_brine", (key, text) -> DevTest.LOG.info("PONDER {}\t{}", key, text));
        }

        /** What somebody gets to see who holds the mouse button down on the panel of this block. */
        static void panel(net.minecraft.core.BlockPos pos) {
            var panel = com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour.get(MC.level, pos, com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour.TYPE);
            MC.setScreen(new com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsScreen(pos, panel.createBoard(MC.player, null), panel.getValueSettings(), settings -> {
            }, 0));
        }

        /** Just as if somebody holds the key over the item. */
        static void open(String scene) {
            net.minecraft.world.item.ItemStack stack = switch (scene.replaceAll("[0-9]", "")) {
                case "pylon" -> packed(io.github.ashrielv.thebrine.metal.Metal.LEAD);
                case "prism" -> new net.minecraft.world.item.ItemStack(io.github.ashrielv.thebrine.Content.BLAZE_PRISM_ITEM.get());
                case "tether" -> new net.minecraft.world.item.ItemStack(io.github.ashrielv.thebrine.compat.tether.TetherParts.BLAZE_TETHER_ITEM.get());
                case "link" -> new net.minecraft.world.item.ItemStack(io.github.ashrielv.thebrine.compat.tether.TetherParts.TETHER_LINK_ITEM.get());
                case "seeker" -> new net.minecraft.world.item.ItemStack(io.github.ashrielv.thebrine.compat.tether.TetherParts.BLAZE_SEEKER_ITEM.get());
                case "glass" -> new net.minecraft.world.item.ItemStack(io.github.ashrielv.thebrine.Content.FOOLGLASS_ITEM.get());
                case "hood" -> new net.minecraft.world.item.ItemStack(io.github.ashrielv.thebrine.Content.BLAZE_HOOD_ITEM.get());
                case "combi" -> new net.minecraft.world.item.ItemStack(io.github.ashrielv.thebrine.Content.COMBINERATOR_ITEM.get());
                case "helm" -> new net.minecraft.world.item.ItemStack(io.github.ashrielv.thebrine.Content.FLICKERING_HELM_ITEM.get());
                default -> new net.minecraft.world.item.ItemStack(io.github.ashrielv.thebrine.Content.FLICKERING_ROD.get());
            };
            var ui = net.createmod.ponder.foundation.ui.PonderUI.of(stack);
            MC.setScreen(ui);
            try {
                var scenes = net.createmod.ponder.foundation.ui.PonderUI.class.getDeclaredField("scenes");
                scenes.setAccessible(true);
                java.util.List<?> all = (java.util.List<?>) scenes.get(ui);
                DevTest.LOG.info("PONDER about {}: {} scenes, that is {} of them", stack, all.size(), scene);
                var scroll = net.createmod.ponder.foundation.ui.PonderUI.class.getDeclaredMethod("scroll", boolean.class);
                scroll.setAccessible(true);
                for (int i = scene.charAt(scene.length() - 1) - '0'; i > 0; i--) scroll.invoke(ui, true);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        static net.minecraft.world.item.ItemStack packed(io.github.ashrielv.thebrine.metal.Metal metal) {
            net.minecraft.world.item.ItemStack stack = new net.minecraft.world.item.ItemStack(io.github.ashrielv.thebrine.Content.BLAZE_PYLON_ITEM.get());
            stack.set(io.github.ashrielv.thebrine.Content.SOUL.get(), io.github.ashrielv.thebrine.pet.Soul.of(io.github.ashrielv.thebrine.Content.blaze(metal).create(MC.level)));
            return stack;
        }

        static void hurry() {
            if (MC.screen instanceof net.createmod.ponder.foundation.ui.PonderUI ui) for (int i = 0; i < 3; i++) ui.tick();
        }
    }

    private void hear(net.minecraft.client.resources.sounds.SoundInstance sound) {
        this.heard++;
        if (MC.level == null || !sound.getLocation().getNamespace().equals("the_brine") || sound.resolve(MC.getSoundManager()) == null || !sound.getSound().getLocation().getNamespace().equals("the_brine")) return;
        try (var stream = new net.minecraft.client.sounds.JOrbisAudioStream(MC.getResourceManager().open(sound.getSound().getPath()))) {
            float seconds = stream.readAll().remaining() / 2F / stream.getFormat().getSampleRate() / stream.getFormat().getChannels();
            DevTest.LOG.info("HEARD at {}: {} from {}, {} s, volume {}, pitch {}, {}", MC.level.getGameTime(), sound.getLocation().getPath(), sound.getSound().getPath().getPath(), seconds, sound.getVolume(), sound.getPitch(), sound.getClass().getSimpleName());
        } catch (java.io.IOException e) {
            DevTest.LOG.error("Cannot read {}", sound.getSound().getPath(), e);
        }
    }

    private void tick() {
        if (MC.level != null) MC.level.entitiesForRendering().forEach(entity -> {
            if (entity instanceof io.github.ashrielv.thebrine.metal.CopperMob copper && !copper.moves().idle()) {
                int[] hurt = {0};
                MC.level.entitiesForRendering().forEach(other -> {
                    if (other instanceof IronGolem golem) hurt[0] = golem.hurtTime;
                });
                DevTest.LOG.info("CLIENT {} {} {} tick {}, golem hurt {}, y {}", MC.level.getGameTime(), entity.getType(), copper.moves().current(), copper.moves().ticks(), hurt[0], entity.getY());
            }
        });
        if (MC.player == null || MC.level == null) {
            if (!this.creating && MC.screen instanceof TitleScreen && MC.getOverlay() == null) {
                this.creating = true;
                createWorld();
            }
            return;
        }
        if (--this.wait > 0) return;
        // Several ticks at once after a hitch would only give the same picture again.
        if (this.drawn == this.shown) return;
        this.shown = this.drawn;

        MC.options.pauseOnLostFocus = false;
        if (this.next > 0) {
            Scene done = this.scenes.get(this.next - 1);
            if ("wipe".equals(done.name)) MC.particleEngine.setLevel(MC.level);
            else if (done.name != null) Screenshot.grab(MC.gameDirectory, done.name + ".png", MC.getMainRenderTarget(), message -> DevTest.LOG.info("SHOT {}", done.name));
        }
        if (this.next == this.scenes.size()) {
            DevTest.LOG.info("SHOTS DONE");
            MC.stop();
            return;
        }
        Scene scene = this.scenes.get(this.next++);
        MC.options.setCameraType(scene.name != null && scene.name.startsWith("third_person") ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
        MC.options.hideGui = scene.name == null || java.util.stream.Stream.of("prism_notes", "work_panel", "patrol_plan", "work_notes", "work_pipes", "work_jade").noneMatch(scene.name::startsWith) && !scene.name.startsWith("zinc_first") && !scene.name.startsWith("blood_sword") && !scene.name.startsWith("pylon_hand") && !scene.name.startsWith("pet_items") && !scene.name.startsWith("mithril_victim") && !Set.of("egg", "flicker_egg", "eggs_flicker", "eggs_blaze", "bubbled_all", "inside").contains(scene.name);
        // Nobody wants to read what the commands have to say.
        if (scene.name != null && scene.name.startsWith("work_")) MC.gui.getChat().clearMessages(false);
        for (String command : scene.commands) MC.player.connection.sendCommand(command);
        var server = MC.getSingleplayerServer();
        server.execute(() -> scene.action.accept(server.overworld()));
        this.wait = scene.ticks;
    }

    private static void createWorld() {
        MC.createWorldOpenFlows().createFreshLevel("shots", new LevelSettings("shots", GameType.CREATIVE, false, Difficulty.NORMAL,
                        true, new GameRules(), WorldDataConfiguration.DEFAULT), new WorldOptions(1L, false, false),
                access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), MC.screen);
    }
}
