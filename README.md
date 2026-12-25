# The Brine

Two elementals for Minecraft 1.21.1 on NeoForge.

- The **Brine** is a water elemental. Some wander the ocean and fight guardians at your side. Others guard ocean ruins from you.
- The **[Flicker](#flickers)** is a blaze that has nearly burnt out. It sits in lava pools of the Overworld, and you can tame it and raise it into a blaze.

![Brines](docs/brine.png)

The Brine is the one from [Kiwi's Elementals](https://www.curseforge.com/minecraft/mc-mods/kiwis-elementals) by JustaKiwii with new behavior. The model, textures and sounds are used with their permission. It fights like the Deep One Mage from [Alex's Caves](https://www.curseforge.com/minecraft/mc-mods/alexs-caves) by AlexModGuy. You need neither of those mods.

Requires Minecraft 1.21.1, NeoForge 21.1.219 or newer, and [GeckoLib](https://www.curseforge.com/minecraft/mc-mods/geckolib) 4.7.5 or newer.

## Wandering Brines

They spawn in every ocean, rarely, and one at a time. They leave you alone unless you attack them, and they stay about 16 blocks away from guardians.

**They take your side against guardians.** When a Brine sees you hurt a guardian, it joins in and follows you from then on. It only goes after guardians that you have hit, never the others. Once you have been away from the ocean monument for 5 seconds, it goes back to wandering.

**It forgives one hit.** If you hit the Brine that is helping you, nothing happens the first time. Hit it again without hurting a guardian in between, and it turns on you for good.

**It ends with the elder guardian.** When you kill one with a Brine at your side, its head sinks into its body, its rods draw in, and it shakes and vanishes. It leaves a heart of the sea. The kill also counts if the Brine lands the last blow.

![The head sinks, the rods draw in, and it falls apart](docs/collapse.png)

## Guarding Brines

Some ocean ruins have a Brine that slowly circles them. It ignores you until you break a block of the ruins or open one of their chests. Blocks that you placed yourself do not count.

Guards only appear at ruins that generate after you install the mod.

## In a fight

A Brine has 18 health and regains one every 4 seconds under water. It keeps moving around its target and throws one of two spells every 2 seconds or so:

| | |
|---|---|
| **Waves** | Five waves that roll out in a fan, climb over steps and knock you back. |
| **Water bolt** | Bends toward you and splashes everything within 2 blocks. Half of them trap you in a bubble for 10 seconds, where you are slowed and start to drown. Going into water pops it. |
| **Spin** | If you get close, it spins into you and hits everything around it. |

It also follows you out of the water. On land, or in a monument that you have drained, it floats around in a bubble of its own.

When you kill one, there is a 40% chance that it drops one or two Brine Rods. They have no use yet. A Brine that falls apart after the elder guardian only leaves the heart of the sea.

## With Alex's Caves

If Alex's Caves is installed too, the water bolt gives you the Bubbled effect of that mod instead of the Brine's own copy.

## Flickers

![A Flicker next to a blaze, one in its lava, and one that is out](docs/flicker.png)

They live in natural lava pools of the Overworld, above and below ground, and are rare. Lava that somebody placed does not count, and neither does lava that flows. Most of the time only the head looks out. They are hostile like blazes and come out for you if you get within 20 blocks. A Flicker has 14 health and regains one every 4 seconds in lava.

It has two attacks. Before each it pulls its rods in around its head, shakes and glows cherry red. In lava it attacks more than twice as often.

| | |
|---|---|
| **Flame wave** | An arc of fire that spreads 7 blocks and sets you alight. Walls and water stop it. |
| **Ember fountain** | Throws 3 to 6 embers out of its head. They light a fire where they land, unless `mobGriefing` or `doFireTick` is off. |

![It heats up, sends out a flame wave, and throws embers](docs/flicker_attacks.png)

Once it is down to a third of its health, it flees to its lava and stays there until it has recovered. A Flicker that you spawn yourself looks for lava within 16 blocks. If there is none, it stands its ground.

Killed by a player, it drops up to one Flickering Rod, more with Looting. The rod is only good as furnace fuel, and burns three times as long as coal.

### Taming one

1. **Put it out** with a bucket of water. It turns to charred wood, shivers, barely moves and cannot attack.
2. **Light it** with a bucket of lava. Now it is yours, follows you and fights at your side.
3. **Raise it.** With the tenth bucket of lava, counting the first, it becomes a full blaze that is still yours. Each bucket also heals it.

| Your Flicker or blaze | |
|---|---|
| Right-click | Switches between staying and following. |
| Sneak and right-click | It wanders around that spot. |
| Bucket of water | Turns a blaze back into a Flicker, and puts a Flicker out. It stays yours. |

It does not follow you into water, which hurts it. Rain does not. Its fire does not hurt you or your other pets.

### Blazes

A bucket of water turns any blaze into a Flicker. Wild blazes also turn into Flickers by themselves after 15 seconds outside the Nether, and shiver until then. Blazes that you raised with lava stay blazes.

### Cold

Flickers and blazes shiver where it is freezing, and take damage after about 20 seconds. That is anywhere under the open sky where it can snow.

With [Legendary Survival Overhaul](https://www.curseforge.com/minecraft/mc-mods/legendary-survival-overhaul), its temperature decides instead. They shiver where it is cold for you, such as in a snowy plain by day, and take damage where you would get frostbite, such as in the same place at night. Fires and lava nearby keep them warm.

## Settings

In `config/the_brine-common.toml`, or in the game under Mods:

| | Default | |
|---|---|---|
| `wanderingRarity` | 200 | Only one in this many attempts to spawn a wandering Brine succeeds. Higher is rarer. With 200, one spawns within 128 blocks of a player in the ocean about every 6 minutes. |
| `flickerCaveRarity` | 400 | The same for Flickers in lava underground. With 400, one spawns within 48 blocks of a player deep down, where there is the most lava, about every 7 minutes. |
| `flickerSurfaceRarity` | 10 | The same for Flickers in lava pools under the open sky. With 10, a pool near a player gets one about every 7 minutes. |
| `guardingChance` | 0.15 | The chance that a newly generated ocean ruin has a guard. |

With a data pack you can change these tags:

- `#the_brine:spawns_brines` (biomes): where Brines wander.
- `#the_brine:spawns_flickers` (biomes): where Flickers live, if there is natural lava. Biomes of any dimension can be added or left out.
- `#the_brine:guarded_ruins` (structures): what Brines guard.
- `#the_brine:ocean_monuments` (structures): where a Brine keeps helping you. Monuments from YUNG's Better Ocean Monuments are included.

To change what they drop, override `brine.json` and `flicker.json` in `data/the_brine/loot_table/entities`.

## Building

`./gradlew build` writes the jar to `build/libs`. `./gradlew runBehaviorTests runLandTests runOceanTests runRarityTests runFlickerTests runLavarityTests` checks behavior, world generation and spawning on test servers. `./gradlew runAlexscavesTests` checks the game with Alex's Caves, once that mod and Citadel are in `run/alexscaves-tests/mods`, and `./gradlew runSurvivalTests` the one with Legendary Survival Overhaul in `run/survival-tests/mods`. `./gradlew runShots` and `runFlickerShots` take screenshots in a real client. `art` has the scripts that made the animations, and the textures and sounds of the Flicker.

## Credits and license

- Model, textures, sounds and the two idle animations of the Brine: JustaKiwii, from Kiwi's Elementals.
- Combat, water bolt, wave and bubble, with their textures and sounds: AlexModGuy, from Alex's Caves. The ported files say so at the top.
- Embers: from [Dry Twigs](https://github.com/AshrielV/dry-twigs) by AshrielV, with their sounds.
- Sounds of the Flicker: made from two CC0 recordings, [Fire Staff Sound Effects](https://opengameart.org/content/fire-staff-sound-effects) by LEGIT Audio and [Torch 3](https://freesound.org/s/848457) by lfyaudio.

[GPL-3.0](LICENSE), like both of those mods.
