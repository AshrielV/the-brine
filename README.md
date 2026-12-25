# The Brine

A water elemental for Minecraft 1.21.1 on NeoForge. Some Brines wander the ocean and fight guardians at your side. Others guard ocean ruins from you.

![Brines](docs/brine.png)

This is the Brine from [Kiwi's Elementals](https://www.curseforge.com/minecraft/mc-mods/kiwis-elementals) by JustaKiwii with new behavior. The model, textures and sounds are used with their permission. It fights like the Deep One Mage from [Alex's Caves](https://www.curseforge.com/minecraft/mc-mods/alexs-caves) by AlexModGuy. You need neither of those mods.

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

## Settings

In `config/the_brine-common.toml`, or in the game under Mods:

| | Default | |
|---|---|---|
| `wanderingRarity` | 200 | Only one in this many attempts to spawn a wandering Brine succeeds. Higher is rarer. With 200, one spawns within 128 blocks of a player in the ocean about every 6 minutes. |
| `guardingChance` | 0.15 | The chance that a newly generated ocean ruin has a guard. |

With a data pack you can change these tags:

- `#the_brine:spawns_brines` (biomes): where Brines wander.
- `#the_brine:guarded_ruins` (structures): what Brines guard.
- `#the_brine:ocean_monuments` (structures): where a Brine keeps helping you. Monuments from YUNG's Better Ocean Monuments are included.

To change what Brines drop, override `data/the_brine/loot_table/entities/brine.json`.

## Building

`./gradlew build` writes the jar to `build/libs`. `./gradlew runBehaviorTests runLandTests runOceanTests runRarityTests` checks behavior, world generation and spawning on four test servers. `./gradlew runAlexscavesTests` checks the game with Alex's Caves, once that mod and Citadel are in `run/alexscaves-tests/mods`. `./gradlew runShots` takes screenshots in a real client.

## Credits and license

- Model, textures, sounds and the two idle animations: JustaKiwii, from Kiwi's Elementals.
- Combat, water bolt, wave and bubble, with their textures and sounds: AlexModGuy, from Alex's Caves. The ported files say so at the top.

[GPL-3.0](LICENSE), like both of those mods.
