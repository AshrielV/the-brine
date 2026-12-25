package thebrinetest;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.entity.Brine;
import io.github.ashrielv.thebrine.entity.Flicker;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.player.Player;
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
    private boolean creating;

    public Shots() {
        String plan = System.getProperty("the_brine.shots");
        if (plan == null) return;
        if (plan.equals("shots")) this.plan();
        else if (plan.equals("flickerShots")) this.planFlicker();
        else this.planBubbles();
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> this.tick());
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
        return level.getEntities(EntityType.IRON_GOLEM, golem -> true).get(0);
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

    private void tick() {
        if (MC.player == null || MC.level == null) {
            if (!this.creating && MC.screen instanceof TitleScreen && MC.getOverlay() == null) {
                this.creating = true;
                createWorld();
            }
            return;
        }
        if (--this.wait > 0) return;

        MC.options.pauseOnLostFocus = false;
        if (this.next > 0) {
            Scene done = this.scenes.get(this.next - 1);
            if (done.name != null) Screenshot.grab(MC.gameDirectory, done.name + ".png", MC.getMainRenderTarget(), message -> DevTest.LOG.info("SHOT {}", done.name));
        }
        if (this.next == this.scenes.size()) {
            DevTest.LOG.info("SHOTS DONE");
            MC.stop();
            return;
        }
        Scene scene = this.scenes.get(this.next++);
        MC.options.setCameraType("third_person".equals(scene.name) ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
        MC.options.hideGui = scene.name == null || !Set.of("egg", "flicker_egg", "bubbled_all", "inside").contains(scene.name);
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
