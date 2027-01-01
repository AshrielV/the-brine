# The Brine

Elementals of water and fire for Minecraft 1.21.1 on NeoForge.

- The **Brine** is a water elemental. Some wander the ocean and fight guardians at your side. Others guard ocean ruins from you.
- The **[Flicker](#flickers)** is a blaze that has nearly burnt out. It sits in lava pools of the Overworld, and you can tame it and raise it into a blaze. With a mod that adds molten metals there are [18 more kinds](#metal-flickers-and-blazes) of both.
- [Sparklings, scorchlings and kindles](#sparklings-scorchlings-and-kindles) are what a Flicker is before it is one.

![Brines](docs/brine.png)

The Brine is the one from [Kiwi's Elementals](https://www.curseforge.com/minecraft/mc-mods/kiwis-elementals) by JustaKiwii with new behavior. The model, textures and sounds are used with their permission. It fights like the Deep One Mage from [Alex's Caves](https://www.curseforge.com/minecraft/mc-mods/alexs-caves) by AlexModGuy. You need neither of those mods.

Requires Minecraft 1.21.1, NeoForge 21.1.219 or newer, and [GeckoLib](https://www.curseforge.com/minecraft/mc-mods/geckolib) 4.7.5 or newer.

## Wandering Brines

They spawn in every ocean, rarely, and one at a time. They leave you alone unless you attack them, and they stay about 16 blocks away from guardians.

**They take your side against guardians.** When a Brine sees you hurt a guardian, it joins in and follows you from then on. It only goes after guardians that you have hit, never the others. Once you have been away from the ocean monument for 5 seconds, it goes back to wandering.

**It forgives one hit.** If you hit the Brine that is helping you, nothing happens the first time. Hit it again without hurting a guardian in between, and it turns on you for good.

**It ends with the elder guardian.** When you kill one with a Brine at your side, its head sinks into its body, its rods draw in, and it shakes and vanishes. It leaves a heart of the sea. The kill also counts if the Brine lands the last blow.

![The head sinks, the rods draw in, and it falls apart](docs/collapse.png)

## Brines and conduits

A wandering Brine that comes within 32 blocks of an active conduit swims there, burbles happily and dances. Hearts rise above its head, and from then on it stays: it circles the conduit, does not despawn, and goes after monsters within 16 blocks of it. Its waves do not hurt anybody else there.

If the conduit stops, because somebody has broken it or its frame, the Brine hangs its head for a moment and goes back to wandering the ocean. It does not turn on whoever did that.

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

When you kill one, there is a 40% chance that it drops one or two Brine Rods. They are for [things that have to do with ships and bubbles](#ships-and-bubbles). A Brine that falls apart after the elder guardian only leaves the heart of the sea.

## With Alex's Caves

If Alex's Caves is installed too, the water bolt gives you the Bubbled effect of that mod instead of the Brine's own copy.

## With Cruor

[Cruor](https://www.curseforge.com/minecraft/mc-mods/cruor) adds blood. With it, those in this mod bleed in their own colors, and all of it glows in the dark: drops, stains, wounds, and what sticks to your sword.

![A copper, uranium, gold and platinum Flicker and an ordinary one next to a cow and a zombie at night. Only the blood of the Flickers glows](docs/blood.png)

- Flickers and blazes of a [metal](#metal-flickers-and-blazes) bleed that metal, molten. It gets darker as it dries.
- Soul sparklings bleed blue fire. Ordinary Flickers, sparklings and kindles bleed lava, and so do ordinary blazes, which do not bleed in Cruor alone.
- The Brine bleeds bright blue water. Scorchlings and bone blazes do not bleed.

A resource pack can change the colors in `assets/the_brine/blood_types`. It can also make any other blood glow, with `"emissive": true` in its file. If you give some blood another color in the config of Cruor, it does not glow.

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

With Create, hold W over a Flickering Rod in your inventory to ponder about all of this. Pylons, prisms, tethers, seekers and Flickering Links have such scenes, too, and a pylon with a lead blaze in it has one more about [how it holds a ship](#working-pylons).

1. **Put it out** with a bucket of water. It turns to charred wood, shivers, barely moves and cannot attack. Three seconds in lava or molten metal light it again, and a wild one stays wild then, so lure it out of its pool first, or be quick.
2. **Light it** with a bucket of lava. Now it is yours, follows you and fights at your side. If it is of some [metal](#metal-flickers-and-blazes), it stays that way.
3. **Raise it.** With the tenth bucket of lava, counting the first, it becomes a full blaze that is still yours. Each bucket also heals it.

| Your Flicker or blaze | |
|---|---|
| Right-click | Switches between staying and following. |
| Sneak and right-click | It wanders around that spot. |
| Bucket of water | Turns a blaze back into a Flicker, and puts a Flicker out. It stays yours. |
| Helmet or hat | Your blaze [wears it](#hats-and-hearts). Shears take it off again. |
| Totem of Undying | If your blaze dies, it leaves its [heart](#hats-and-hearts). |
| Blaze Pylon | Your blaze is [in there](#blaze-pylon) now. |

In creative mode there is a shortcut: a creative blaze cake from [Create](https://www.curseforge.com/minecraft/mc-mods/create) tames any wild Flicker or blaze at once. And a click on a Blaze Pylon with the spawn egg of a blaze puts that blaze into it, also in place of another one.

It does not follow you into water, which hurts it. Rain does not. Its fire does not hurt you or your other pets.

### Hats and hearts

These are for your own blazes, of any [metal](#metal-flickers-and-blazes) or of none. Flickers are too small.

- **Hats:** give it any helmet, and it has its armor and enchantments. Pumpkins and heads fit as well, and with [Curios](https://www.curseforge.com/minecraft/mc-mods/curios) everything that goes into its head slot. Those hats are only for show, except that warm ones keep it [warm](#cold). Another hat swaps the two. It drops what it wears when it dies, turns back into a Flicker, or becomes a pile of [copper](#copper).
- **Hearts:** give it a Totem of Undying. The totem does not save it, but when it is killed, it leaves a **Brisingr Heart** in the colors of its fire. That is your blaze, with its name, its hat and everything else about it. Throw it into its own molten metal, or into lava if it was an ordinary blaze, and after 3 seconds it is back in full health. It needs a new totem then. Nothing destroys the heart as long as it lies around, except the void.

### Blaze Pylon

A brazier with a cage that carries one blaze. Click on a grown blaze with it, wild or your own, and the cage snaps shut around it. Click on the ground to put the pylon down with the blaze inside. Sneak while you click, and the blaze is free again. The block never lets it out. An empty hand makes the cage stay open even when the blaze has nothing to do, so that you see who is in there with its hat on, and another click undoes that. Break it, or sneak and click on it with a wrench, and the blaze comes along in the item. Nothing about it changes in there. That is also true on contraptions of Create and on the sub-levels of Sable.

The base of a pylon goes on whatever you click: the ground, a wall or the ceiling. The top of the cage points away from it, and the blaze keeps its head upright.

![Pylons under a ceiling and on a wall, with their cages open](docs/pylons_hanging.png)

The cage opens into the block at its top, so you can only put a pylon down where there is air. If there is not, a red frame shows how much room it needs, as for a large water wheel. The pylon does not take that room up, and nothing stops you from putting a block there later. Only the blaze has something against that: it bumps its head into the lid until the cage rattles, and complains loudly. It does so again when it gets a redstone signal or you tell it to stay open.

An empty pylon can be a fireplace. An empty hand opens and shuts its cage, flint and steel lights a fire in it, and soul sand or soul soil turns that fire blue, without being used up. A shovel puts it out. The fire pokes out of an open cage. A closed one cuts it off, but more sparks drift out of it. Open or shut, it heats the cooking pot and the skillet of [Farmer's Delight](https://www.curseforge.com/minecraft/mc-mods/farmers-delight), and a blue one gives blue air with Thick Air. To catch a blaze with it, you have to take it down first.

![Four empty pylons with an orange and a blue fire, each with an open and a shut cage](docs/pylons_lit.png)

| | | |
|:-:|:-:|:-:|
| Flickering Rod | Brass Plate | Flickering Rod |
| Brass Plate | Broken Anchor | Brass Plate |
| Flickering Rod | Brass Plate | Flickering Rod |

With [Create](https://www.curseforge.com/minecraft/mc-mods/create), blazes [work](#working-pylons) in there. Without it, they only sit in their open cage and look at you.

Hold Shift over a pylon to read what the blaze in it does, with and without fuel, and in a [Blaze Prism](#blaze-prism).

![The tooltips of a brass and an invar pylon while Shift is held](docs/pylon_summary.png)

The plates are those of Create. Without any brass plates, it takes dawnstone plates from Embers Re-Ignited, and without those, gold ingots. The anchor is from [Better Respawn (The Death of Mindthemoods)](https://www.curseforge.com/minecraft/mc-mods/better-respawn-the-death-of-mindthemoods). Without that mod, it takes a netherite ingot.

### Working pylons

These need Create, a redstone signal, and air at the top of the cage. Without a signal the blaze is idle: it does nothing, burns no fuel, and the cage is shut unless you have told it to stay open. When the signal goes out in the middle of something, the rods come home first.

![A nickel, platinum, lead, copper and ordinary blaze in their pylons, without fuel and with it](docs/pylons.png)

**Fuel:** pump lava through the base into a pylon with an ordinary blaze, or its own molten metal into one with a metal blaze. Nothing else goes in. You can also right-click it with a bucket of that, and so can a deployer. A whole bucket only fits if it is empty. It holds 1000 mB and takes 5 mB every 5 seconds, so an ingot of 90 mB lasts for 90 seconds. If the ingots of your pack are 144 mB, set `pylonFuel` to 8 in the [settings](#settings). While there is fuel, the blaze looks straight ahead, its eyes glow, and rings of its fire shoot up around it.

The brass plaques in the front and in the back show how the pylon is set. On a wall they are on its upper and on its lower side. Hold right click on one of them to change that, like on any machine of Create.

| Blaze | Without fuel | With fuel |
|---|---|---|
| Nickel | Works like a mechanical arm: click on inputs and outputs with the pylon in your hand, then put it down. Three of its rods carry things at the same time, and nothing is in their way. It reaches as far as a mechanical arm, which is 5 blocks. Packages are fine as well. The plaque has the settings of the arm. If the signal goes out while they carry something, that ends up on top of the pylon. | It reaches 15 blocks. |
| Copper | [Carries fluids](#copper-pylons) from one container to any number of others, a bucket at a time, up to 16 blocks away. | Up to three inputs at the same time, and 32 blocks. |
| Tin | [Picks up items](#tin-pylons) within 5 blocks and brings them to one place. | Within 15 blocks. It tosses its rods most of the way, and they sprint. |
| Gold | Sends sparks to whoever needs them within 15 blocks, like a Gold Flicker. | Ties itself to up to three friends within 15 blocks. Each of them has regeneration, fire resistance and resistance for as long as the tether holds. |
| Ordinary | A fire charge grows above its cage, and it shoots it at somebody up to 48 blocks away. It hurts and burns like that of a free blaze. | Three of them side by side, a little more often. |
| Platinum | Its head comes up as soon as there is somebody to shoot at within 15 blocks. It flashes at them like a Platinum Flicker, but twice as hard, until they are all dead. | All four rods circle around its head, and it burns them with the beam of the free blaze. |
| Zinc | [Covers all blocks](#zinc-pylons) within 10 blocks with something that takes the first blow. It needs 10 seconds to put that back. | Within 15 blocks and in 5 seconds. It also fills holes. |
| Invar | [Builds schematics](#invar-pylons) like a schematicannon, only faster and without gunpowder. It also pours the fluids. | Keeps the place around it as it was, and puts back whatever breaks there. |
| Iron | [Halves the fuel](#iron-pylons) that one furnace, blaze burner or other machine needs. | Up to nine of them. |
| Dawnstone | [Throws ember](#dawnstone-pylons) at receivers of Embers Re-Ignited within 16 blocks. | Within 32 blocks, ten times as much at once, and it makes a lot more of it. |
| Electrum | [A battery](#electrum-pylons) for 54 million FE. | Makes 360 FE per tick, and charges other blocks from a distance. |
| Silver | Shoots one [silver spike](#silver-pylons) at a time, at enemies within 48 blocks. | Three to five in a row, and hides the sub-level that it is on. |
| Aluminum | [Blows everybody away](#aluminum-pylons), or pulls them in, like a nozzle of Create on a fast fan. It also makes sub-levels hover. | Three times as far and three times as strong. |
| Bronze | [Scares mobs away](#bronze-pylons) within 24 blocks. | Ten bone blazes walk the patrol you planned and fight whoever they meet. |
| Mithril | [Sends shots back](#mithril-pylons) before they get within 5 blocks, and washes bad effects off a friend every ten seconds. | 15 blocks, and up to three friends every five seconds. |
| Brass | [Plays music discs](#brass-pylons), and everybody within 16 blocks gets an effect that depends on the disc. | Within 32 blocks, level II, and it lasts for 90 seconds. |
| Uranium | [Heats boilers and basins](#uranium-pylons) from below, and makes everybody nearby ill. | Superheats up to 18 blaze burners within 15 blocks with its beam. |
| Constantan | [Keeps a cube of force up](#constantan-pylons) around itself, 9 blocks wide. | 17 blocks wide, and joined with others of its kind. |
| Lead | When somebody comes within 5 blocks, its rods whirl around the pylon and hit as hard as those of the free blaze. On a wall they whirl up and down along it. Whoever dies of it drops the same as if a player had done it. | It raises a rod out of the cage until it glows, and hurls it at somebody up to 72 blocks away. The rod pins them like that of the free blaze. |

![A nickel pylon carries three things at once, a platinum one burns a husk with its beam, and lead ones whirl their rods and heat one of them up](docs/pylon_work.png)

![An ordinary blaze lets a fire charge grow above its cage, and with fuel three of them in a fan](docs/pylon_ordinary.png)

The plaque of an ordinary blaze, platinum and lead says whom they go for: hostile mobs only, or everybody. Lead also has **Always attack**: then its rods whirl at full speed all the time and hit everybody. With fuel it also hurls them at everybody. On a sub-level of Sable the whirl works like a gyroscope, and with fuel like one that is three times as strong:

- **It holds the ship.** The axis of the pylon, which points out of the top of the cage, stays where it was in the world when the ship was put together. A pylon on the floor or on the ceiling keeps the ship upright that way, and rolls it back if it has tipped over. One on a wall keeps pointing north, for example. The ship still turns freely around that axis.
- **It turns the ship.** With a redstone signal from one of its four sides it turns the ship around that axis, twice as hard as it holds it, until its face points to where that side was when the ship was put together. So the side that was in the east always means the real east, wherever the ship is heading now, and also if you place the pylon later. The face is where the blaze looks, and on a wall it is the upper side: a signal from above keeps the ship upright there, and one from below turns it upside down. Goggles tell you where it tries to face.
- **A signal from its base**, the face that it is attached with, means that it only holds the ship, whatever the sides say. That goes for the floor, the ceiling and walls.
- The stronger the signal, the harder it pushes. With 1 it has a fifteenth of the force that it has with 15. If several sides have one, the strongest counts.

Its rods whirl against the turn of the ship, and lean to where the axis should be. They need a while to change their direction, but the force does not. The heavier and wider the ship is, the more pylons it takes.

"Everybody" includes players, except for the owner and their team. It never includes the pets, Flickers and blazes of the owner. The owner is whoever has put the pylon down, no matter whose blaze is in it. If the server does not allow PvP, players are safe. All three also fight from the sub-levels of Sable, and hit those who stand on one.

![A gold pylon has tied itself to three villagers](docs/pylon_gold.png)

The plaque of gold says whom it helps: everyone, or only its owner and their pets. Everyone means all players, villagers, golems and the pets of anybody, but not animals that just happen to be there. It never helps enemies of its owner: monsters, players of another team, whoever goes after the owner or their pets, and whoever has fought with them within the last minute.

### Copper pylons

![A copper pylon draws water, lava and molten copper out of three containers and tips them into others](docs/pylon_copper.png)

Before you put it down, click on containers with the pylon in your hand. The first one is an input, and the ones after that are its outputs. Click on an output a second time to make it another input, and the next outputs belong to that one. There can be three inputs.

- An output of an earlier input takes fluid from both if you click on it once more. Click twice in a row to make it an input.
- If you turn one output into an input and the next one right after it, the first of them is dropped.
- A left click takes a container out again.
- Blue frames are inputs and yellow ones are outputs. Those that have nothing to do with the current input are darker.
- Other pylons can be outputs too. A copper pylon looks at what is in its inputs and brings each of them the lava or molten metal that it burns, from any input, no matter which one you assigned it to. It fills them up when they are less than half full.
- With Sable, inputs, outputs and the pylon itself can be on different sub-levels, or some of them on the ground. All that counts is how far apart they really are: 16 blocks, or 32 with fuel. The rods follow a ship that moves, and the pylon still knows its containers after they have become a part of a ship. What is too far away has to wait until it comes closer.

It fills tanks, basins and spouts of Create, the containers of Embers, jars of Supplementaries, cauldrons, and everything else that holds fluids. The plaque has the same settings as that of a mechanical arm. A container with several tanks, such as the mixer centrifuge of Embers, gets each fluid in a tank of its own.

What does not fit into the outputs goes back into the input. If the input does not take it, the rod waits outside the cage until there is room for it. The only way to lose fluid is to turn off the redstone signal while neither the input nor any output has room for it.

### Tin pylons

![A tin pylon sends out its rods for items and drops them into an open chest](docs/pylon_tin.png)

Before you put it down, click on a chest with the pylon in your hand, or on anything else that holds items or takes them from a mechanical arm, such as a depot or a basin. If you click on several, the last one counts. It has to be within 5 blocks, or within 15 if the pylon has fuel.

Its four rods hop off and roll to whatever lies around, one stack each, and jump into the chest with it. The chest is open while something is on its way, and closes after the last item. Rods do not go out for things that do not fit in. They also go from the world to the sub-levels of Sable and back. The pylon and its chest can be on different ones, or one of them on the ground: all that counts is how far apart they really are. So a tin pylon on a turret can fill a chest next to it.

- The plaque is a filter like that of a funnel: click on it with an item, a list filter, an attribute filter or a package filter, and they only pick up what matches.
- A rod that has not finished after 15 seconds is back on top of the pylon at once, together with what it has. It tries again if it has something, and leaves things alone for 30 seconds that it could not get.
- Without fuel, anybody but the owner can strike the rods down. They drop what they carry and grow back after 10 seconds.
- If the signal goes out, they come home and leave what they carry on top of the pylon.

### Constantan pylons

![A constantan pylon in its cube of force, a wall that has been hit, one that bursts, and two large cubes that have become one](docs/pylon_constantan.png)

The pylon is in the middle of a cube of 9 x 9 x 9 blocks, or 17 x 17 x 17 with fuel. Each of its six walls takes 10 damage and then bursts. It is back after 2 seconds.

- The walls swallow everything that somebody shoots at them from the outside, also the shells of Create Big Cannons, which do not go off. The wall takes as much damage as you would have. Whatever is shot from the inside gets out. Tridents drop to the ground, and those with loyalty return.
- An explosion outside does nothing to the blocks and creatures inside, not even if it is strong enough to burst the wall.
- The plaque says what else cannot get through: projectiles only, entities as well, or also the sub-levels of Sable. The owner, their team, their pets, items and experience can always pass. Others can break a wall with their hands and weapons.
- Sub-levels bounce off, the harder the faster and heavier they are, and slip a little to a side, so that none stays on top. If one weighs more kg than the wall has health left, the wall bursts as well.
- On a sub-level the cube turns with it. There it only stops projectiles and explosions.

Large cubes that overlap become one if they belong to the same owner or team. There are no walls where they overlap, and each cube makes the walls of all others 10 points stronger. Those without fuel stay on their own.

### Uranium pylons

![Two uranium pylons on a boiler, the beam on its way to a blaze burner, the rods that it throws off, and normal, superheated and irradiated blaze burners](docs/pylon_uranium.png)

Whatever the base sits on gets hot, with or without fuel:

- **Boilers** of Create have one more level of heat for each uranium pylon on any side of them, no matter how hot they are already. Nine burning blaze burners and one pylon are level 10, and 18 is still the most. This also works with the fluid vessels of [Create Connected](https://www.curseforge.com/minecraft/mc-mods/create-connected).
- **Basins** are as hot as with a burning blaze burner below them.
- With Legendary Survival Overhaul, the pylon itself is a very hot block, a little hotter than lava.

The uranium makes everybody within 5 blocks ill, or 12 blocks and much worse with fuel. Walls do not help, and it does not spare its owner. It is the same radiation as that of the [Uranium Blaze](#uranium): poison, or the irradiation of Alex's Caves, against which its hazmat suit helps.

With fuel, the blaze also superheats blaze burners. Before you place the pylon, right-click the blaze burners with it, as with a mechanical arm. A left click removes one again, and a wrench shows them later. They have to be within 15 blocks.

Every 3 seconds its beam hits the next one, which then burns green and is superheated for 60 seconds. After that it leaves the burner alone until less than 10 seconds of the heat are left. So it keeps 18 blaze burners hot for as long as it has fuel. You can choose more, but then some of them cool down in between. An [iron pylon](#iron-pylons) that looks after a burner makes that heat last twice as long as well, so with enough of them it is 36. The beam goes through blocks and hurts nobody. A blaze burner saves the fuel that it had, and goes on with it afterwards.

### Iron pylons

![The rods of an iron pylon clash, a spark jumps to a furnace and a band of heat climbs up on it, and with fuel that happens to nine of them](docs/pylon_iron.png)

Fuel lasts twice as long in whatever an iron pylon looks after: a coal smelts 16 things instead of 8, a blaze burner stays lit for twice the time, also if it is the beam of a [uranium pylon](#uranium-pylons) that has lit it, a machine of Embers Re-Ignited needs half the ember, and one that burns lava half the lava. Everything else about them stays the same, also how fast they are.

Before you place the pylon, right-click the machines with it, as with a mechanical arm. A left click removes one again, and a wrench shows them later. They have to be within 9 blocks. Without fuel, only the first one has help. With fuel, the first nine have. You can choose more, and if one is gone, the next one takes its place.

- **What works:** furnaces of all kinds, blaze burners, other pylons, the machines of [Embers Re-Ignited](https://www.curseforge.com/minecraft/mc-mods/embers-re-ignited), the forge of Aetherworks with everything on it, the smeltery and the melter of Castbound, and the burners of More Burners and Create Crafts & Additions that run on ember or on liquids. From other mods, it takes every machine that holds items and can be lit.
- Packs can add more with the block tag `#the_brine:heat_producers`. Which fluids count as fuel is up to the fluid tag `#the_brine:heating_fuels`, which is only lava.
- Several pylons on one machine do not add up.
- A machine that makes lava itself saves none, or it could make more out of nothing.

### Dawnstone pylons

![A dawnstone pylon throws four packets of ember at receivers, and an electrum pylon is tied to six accumulators by lightning](docs/pylon_links.png)

Needs [Embers Re-Ignited](https://www.curseforge.com/minecraft/mc-mods/embers-re-ignited). The pylon holds 24000 ember, as much as a Copper Cell, and takes it in on every side, for example from an Ember Receiver on its base. Emitters can also be linked to the pylon itself with a Tinker's Hammer, and a Beam Cannon charges it by shooting at it. It also makes some on its own, with or without a redstone signal: 4 ember per second, or 80 with fuel.

Before you place the pylon, right-click ember receivers, funnels, relays or anything else that ember can be sent to, up to 32 of them. A left click removes one again, and a wrench shows them later. With a redstone signal, the blaze throws a packet at each of them every second, and all packets are the same size: up to 40 ember like those of an Ember Emitter, or up to 400 with fuel, like those of an Ember Ejector. It leaves out receivers that are full or will be once everything has arrived that is still flying. This works from and to sub-levels of Sable.

### Brass pylons

![A brass pylon plays a disc with one of its rods as the needle, and 19 pylons with one disc each](docs/pylon_brass.png)

Right-click the pylon with a music disc to put it in, and with an empty hand to take it out again. Sneak to open or shut the cage instead. Hoppers can also put discs in, and take them out when the music has stopped. With a redstone signal, the blaze plays the disc like a jukebox. The plaque says what it does when the disc ends: play it again, or stop until the next signal.

All players within 16 blocks get the effect of the disc for 8 seconds, again and again as long as they stay. So do your own bone blazes, whether they are on [patrol](#bronze-pylons) or follow you. With fuel, that is 32 blocks, 90 seconds and level II. Instant effects, such as Instant Health, come once every 8 seconds.

Which disc has which effect depends on the order of the game: 13 is the first disc and gives the first good effect, which is Speed, Cat gives Haste, and so on up to Precipice with Hero of the Village. The good effects of other mods belong to the discs of other mods. If there are more discs than effects, the rest starts again with Speed. The pylon says which effect it is when you put a disc in, and [Jade](https://www.curseforge.com/minecraft/mc-mods/jade) shows it as well.

### Silver pylons

![A silver pylon opens a fan of spikes, and a sub-level fades together with everything on it](docs/pylon_silver.png)

The plaque says whom it shoots at: hostile mobs, everybody except your team and all pets, or nobody.

With fuel and a redstone signal it also hides the sub-level of [Sable](https://modrinth.com/mod/sable) that it is on, and everything that is attached to that, such as what turns on a bearing. Everybody aboard is hidden as well. Whoever is aboard still sees all of it, and standing on the uppermost deck counts as aboard. When somebody or something comes aboard or leaves, be it a player, a mob, an item or a spike of the pylon, everybody can see the sub-level for two seconds.

### Aluminum pylons

![An aluminum pylon turns its rods like a fan, and four of them carry a sub-level](docs/pylon_aluminum.png)

It works like a nozzle of Create on a fan at 256 RPM. Whoever comes within half of its reach gets blown away, or pulled in if the plaque says so, and so do items. Walls keep the wind off. Sneaking helps against it, and so does flying in creative mode. How far it reaches depends on the settings of Create for fans, which is 20 blocks if you did not change them.

On a sub-level of [Sable](https://modrinth.com/mod/sable), the wind pushes off from the ground, from water and from other sub-levels, as that of a nozzle does. Point a few of them down and it hovers. If they pull, it is drawn towards the ground instead.

With fuel, it reaches three times as far and is three times as strong. That goes for the cushion as well.

How strong the redstone signal is decides how hard it blows: 15 is all it can do, and 1 is a fifteenth of that. With Sable, the air counts as well, also for pylons that are not on a sub-level. The higher up it is, the thinner the air and the weaker the wind, and where there is no air there is no wind.

### Bronze pylons

![A bronze pylon knocks its rods together, and bone blazes on patrol shoot at a husk](docs/pylon_bronze.png)

Mobs within 24 blocks run away from it. The plaque says whether that goes for hostile ones only or for all of them. Your pets, your team, bosses and copper blazes are never afraid. On a sub-level of [Sable](https://modrinth.com/mod/sable), it scares those around the sub-level as well.

Before you place it, right-click the ground to plan a patrol: up to 64 points, each less than 16 blocks from the one before, and the last one less than 16 blocks from the first. Lines show the route while you hold the pylon. Left-click a point to remove it. If the ends do not meet, there is no patrol. **Sneak and right-click the ground to place this pylon.** To let the blaze out of the item instead, sneak and right-click the air.

With fuel and a redstone signal, it raises ten bone blazes that spread out along the route and walk it, and stop to shoot at every enemy they meet, up to 20 blocks away from the route. It replaces those that die, or get stuck far away, after five seconds. Without fuel or without the signal, all of them fall apart. On a sub-level they move along with it and stay on board. If some or all of them are missing, look at the pylon with the goggles of Create, which tell you why.

With [Modular Golems](https://www.curseforge.com/minecraft/mc-mods/modular-golems), right-click the pylon with a config card. That puts the face of a bronze blaze into the card, and golems with that card follow the patrol, with or without fuel in the pylon.

### Mithril pylons

![A mithril pylon beats arrows back, and sends sparks to three golems that are poisoned](docs/pylon_mithril.png)

Whatever somebody shoots, be it an arrow, a potion, a fireball or a shell of [Create Big Cannons](https://modrinth.com/mod/create-big-cannons), turns around 5 blocks from the pylon and flies back the way it came. That goes for the shots of its owner as well. What is shot from the inside gets out. With fuel, nothing gets closer than 15 blocks. A shimmering line runs over the ground and all other blocks where this area ends.

Every ten seconds it looks for friends with bad effects in the same area, and sends one of them a spark that washes those away. With fuel it does so every five seconds, and for three of them at once. The plaque says whether that is for all allies, for the owner and their pets, or for the owner only.

### Electrum pylons

It holds 54 million FE. Cables and machines can put energy in and take it out on every side, with or without a redstone signal. If you break the pylon, the energy is gone.

Before you place it, right-click up to 16 blocks that take energy, within 15 blocks. With fuel and a redstone signal, the blaze makes 360 FE per tick and shoots its rods into those blocks. Lightning feeds them with up to 10,000 FE per tick in total, the same for each. If one is full, the others get its share. The lightning hurts nobody.

### Zinc pylons

![A shine runs from a zinc pylon over the blocks around it, char peels off of a wall, an explosion only takes off black flakes, and copycat blocks fill a hole](docs/pylon_zinc.png)

A silvery shine runs from the pylon over all blocks within 10 blocks, or 15 with fuel. From then on they do not break the first time. You mine them as usual, but instead of the block a layer of black char comes off with a crack, floats up and falls apart. That goes for everything that breaks blocks: tools, explosions, fire, water, endermen, zombies, pistons, the drills of Create, the shells of Create Big Cannons, and the bombs, mines, volcanoes and giants of Alex's Caves. You do not see on a block whether there is still something on it.

- As soon as one block has lost its layer, the blaze starts to gather its strength for 10 seconds, or 5 with fuel. Then the next shine puts it back on all of them.
- Until then the block breaks like any other. Whatever happens to it within half a second, other than mining, is still the same blow, so a bomb that explodes twice does not get through. Water does not wash anything away while it waits.
- Blocks that lose their hold fall off as always, such as a torch on a block that is gone.
- Sub-levels of Sable are covered as well if they are close enough, and a pylon aboard also covers the ground around the ship.

With fuel, it also fills holes. Where a whole block has broken nevertheless, the blaze strikes its rods together after the next shine, and a copycat block grows into the hole, unless its plaque says to leave them empty. It waits if somebody stands in there. The block looks like that of [Create: Copycats+](https://www.curseforge.com/minecraft/mc-mods/copycats), but does nothing and drops nothing. If you have that mod, it is a real one, and those that are in your world already become real ones as well once you add it.

### Invar pylons

![An invar pylon builds out of a barrel, marks where water belongs, puts a wall back, marks what is in the way and what it lacks, and holds the cage of a zinc pylon shut](docs/pylon_invar.png)

Click on one of the plaques to open the window of the pylon. It has a slot for a schematic of Create and the buttons of a schematicannon. Everything it builds with comes out of the containers right next to it.

**Without fuel** it builds. Deploy a schematic as you would for a schematicannon, put it into the slot, and the blaze lifts one block after the other out of the containers and puts it in its place on a thin beam of light.

- You choose what it does with blocks that are in the way, whether it goes on without what is missing, and whether it leaves chests and other blocks with something in them alone.
- Without a redstone signal it takes a break.
- Once all blocks are there, it takes care of the fluids. Put a tank next to the pylon. The blaze clangs its rods together, the same rune appears over the tank and wherever the fluid belongs, and when the runes flare up, it is there. If there is not enough of it, it begins at the bottom.

**With fuel** it is a save point. Put the pylon down, take a schematic of the place around it with a Schematic and Quill, and put that into the slot. You do not have to deploy it. The pylon has to be on it, and it can be 24 blocks long, wide and high.

- Whatever breaks in there leaves a white spark and does not drop. The blaze puts it back at once, also if it would not have dropped at all, such as in the beam of a Tremorzilla. What only falls off because the block below or behind it is gone, such as rails, redstone and torches, does not drop either. If another mod removes a block in a way of its own, the blaze takes what drops of it, and if that is nothing, it needs a new one out of a container. That also goes for tools that put a block right into your inventory before it breaks, so nothing is ever there twice. Belts go back on, pipes have their connections again, and a shulker box still has everything in it. What was in a chest drops as usual.
- As soon as it runs out of fuel, or has no redstone signal, the schematic pops out and the blaze forgets the place. What it had not put back yet goes into a container next to it, or drops. Put the schematic back in to go on. Whatever has gone in the meantime has to come out of a container. If it is not in there, a red rune floats where it is missing. Put the block there yourself if you like: click on the rune with it.
- If there is another block where something belongs, and the blaze has what belongs there, it gives a little cry and puts a rune on that block. A few seconds later the rune flares up and the block breaks. It goes into a container next to the pylon, or drops.
- When a fueled zinc blaze is about to fill a hole that the invar blaze wants to fill, that burbles, sends two of its rods over and holds the cage of the zinc blaze shut.
- To change something in there, turn the pylon off first. If you take the schematic out, the blaze gives back what it has not put back yet.
- This works on sub-levels of Sable as well, and they do not come apart in there. Wherever a block is missing, something takes its place at once that holds the ship together until the real one is back. You can walk through it, and build in its place. Without it, for example when the pylon goes off, everything that hangs on it falls off.

With [Jade](https://www.curseforge.com/minecraft/mc-mods/jade) you see who is in a pylon and how much fuel it has. For a dawnstone one that also goes for its ember, and you can look at the prism on top of it as well.

### Blaze Prism

![An iron blaze up in a prism, and what comes out of the nozzle: a jet of fire, the rod of a lead one, the cube of water that a copper one fetches, and the spear of a silver one](docs/pylon_prism.png)

A glass chamber with a burner on top of it, two blocks high. It goes on top of a Blaze Pylon, whichever way that points, and does not shut it. A redstone signal on the pylon makes the blaze fly up into the glass, its rods come out at the top and circle around it, and the spikes around the nozzle flare open. While it is up there, it does not do its usual job. Instead, a **second signal, on one of the two blocks of the prism**, sets off a power that goes where the nozzle points. Levers and buttons fit on the sides of the upper one. Fuel still goes into the base of the pylon. Without Create, a prism does nothing.

You make it with mechanical crafters, five wide and six high. Any clear glass will do.

| | | | | |
|:-:|:-:|:-:|:-:|:-:|
| | Block of Industrial Iron | Smooth Quartz Block | Block of Industrial Iron | |
| | Block of Industrial Iron | Redstone Dust | Block of Industrial Iron | |
| Block of Industrial Iron | Flickering Rod | Tinted Glass | Flickering Rod | Block of Industrial Iron |
| Brass Sheet | Glass | | Glass | Brass Sheet |
| Brass Sheet | Glass | | Glass | Brass Sheet |
| Block of Industrial Iron | Flickering Rod | Tinted Glass | Flickering Rod | Block of Industrial Iron |

Without Create there are no mechanical crafters. Then it is an amethyst cluster between two iron bars, a flickering rod between two iron ingots, and an iron ingot between two blocks of glass, from top to bottom.

![Six more powers: the beam of a dawnstone one, the thin beam and the cubic shock waves of a platinum one, the wall of a constantan one, the lightning of an electrum one, the anchor of a nickel one, and the large fireball of an ordinary one](docs/pylon_prism_powers.png)

| Blaze | Without fuel | With fuel |
|---|---|---|
| Iron | A jet of fire, 12 blocks long, that burns like the breath of the free blaze. It pushes a sub-level of Sable the other way. The weaker the signal, the less it burns and pushes, and the shorter it is: a signal of 5 gives a third of the force. That goes for the blow of a fueled one, too. | Twice as strong. It also saves up force while there is no signal, for up to 20 seconds. The chamber glows brighter and the blaze shakes. The next signal lets go of all that in one blow. |
| Gold | An aura in front of the nozzle, 2 blocks long and 1 block wide. Friends in there get half a golden heart every second, up to 6 hearts. | 3 blocks long, wide and high, and 12 golden hearts at once. |
| Copper | If the nozzle points at water within 64 blocks, it fetches a cube of 3 by 3 by 3 blocks, or whatever is left in there. The chamber holds 27 buckets. Pump them out of the ports in its sides. As long as there is a signal, it goes back for more. | Any fluid, and 5 by 5 by 5 blocks. What does not fit in waits in front of the nozzle, also while the ship moves. Without a signal, the cube falls and becomes fluid again where it lands. |
| Lead | Its rods weld a large one that flies off glowing, deals 30 damage and goes through several blocks, the fewer the harder they are. It takes 8 seconds for the next one. | Three small ones per second that pin people to walls. They stay for 5 minutes, and on a sub-level each of them weighs 1 kpg. |
| Silver | A long spear every 4 seconds. It takes 30 % of the full health that somebody can have, and 10 points from bosses. | For every 2 seconds that it waits it takes 10 % more, up to 50 %. Moons circle around it once it is fully charged. Bosses lose 3 % of their full health and 3 % more for each step, up to 12 %, but at least 10 points. |
| Ordinary | Two of its small fireballs every second. They pass by friends and pets. | A fireball like that of a ghast every 3 seconds. It explodes and leaves fire behind, but not where `mobGriefing` is off, and the blast does not hurt friends either. |
| Tin | A shriek in a cone of 64 blocks that makes everybody in it weak, or only enemies. Again every 8 seconds. | 128 blocks, twice as weak, and slow as well. |
| Bronze | An aura of soulfire, 2 blocks long. Players who step into it get 2 skeletons of blazes that follow them for 3 minutes. Stepping into it again brings back those that are gone. | 3 blocks long, wide and high, with 4 of them for 6 minutes. Two of those four fall apart as soon as the pylon has no fuel or no signal, or is not loaded. |
| Brass | A soft melody in an aura of 2 blocks. All effects of friends in there last for at least 3 minutes. | 3 blocks long, wide and high, and 6 minutes. Three of them are gone again when the music stops. |
| Constantan | A wall of force in front of the nozzle, 9 blocks wide and high. The stronger the signal, the further away it is, up to 15 blocks. It takes 30 damage, and stops the same things as the cube of its pylon. | 15 blocks wide and high, and 60 damage. |
| Platinum | A thin beam that digs a tunnel of 3 by 3 blocks, 16 long, as fast as an iron pickaxe: where it ends, cubes of light shake the rock loose. It burns whoever is in the beam or right where it digs for 5 damage twice a second, like the beam of the free one. You choose whether the blocks drop anything. With a signal below 8, it is only 1 block wide. | 9 by 9 blocks with a signal of 14 or 15, 7 by 7 from 10 on, 5 by 5 from 6 on, 3 by 3 from 2 on, and a single block with 1. Always 32 long, as fast as a diamond pickaxe with Efficiency. |
| Uranium | Charges for up to 10 seconds while there is no signal. Then it strikes whatever is within 64 blocks, and deals up to 30 damage and radiation to everybody around that. Whoever dies from it turns to black smoke, as in the beam of the free one, leaves a stain, and drops nothing. Only players still drop what they carry. Do not look at it, unless you wear the Citrine Spectacles of Subterrous. A signal that stays on only makes the prism radiate. | 128 blocks, twice as wide, up to 60 damage, and a crater that swallows all drops. |
| Electrum | A bolt of lightning, up to 128 blocks long. Everybody in the 3 blocks in front of the nozzle comes out at its other end, or only friends. Again every 10 seconds. | For a second one can hear it tear the air, and then it takes along the whole sub-level that it is on, with all that is on it. If it stands on the ground, it takes along every sub-level that reaches into the 3 blocks in front of the nozzle, and everybody there as well. The heavier that is, the longer it rests, and goggles tell you for how long. If the world is not loaded that far, it crackles on until it is. |
| Mithril | The sub-level dashes up to 32 blocks ahead, as far as you set. It stops short of solid blocks, but goes right through other ships. The heavier it is, the longer it rests: the marks around the nozzle light up one after the other, and goggles show the seconds. | Up to 128 blocks. Two strands of light wind up along the prism instead of the marks. |
| Dawnstone | A burning beam of 32 blocks that brings 100 ember per tick to the receptor it hits. The glass takes that from cells and crystals beside it, or through the mechanical core of Embers, like any machine of that. It also fills up the pylon that way, at any time, with up to 24000 ember for when they run dry. | 3 blocks wide, 64 long and 200 ember per tick, shared by all receptors in it. It breaks the blocks in its way. Only a receptor or a block of dawnstone in its middle stops it. |
| Nickel | Its rods fly off as one large anchor, up to 64 blocks. It slides along the wall that it hits, and its link holds the sub-level at the distance that you set: blue while it pushes, red while it pulls. If the signal comes from one side of the prism only, the anchor stays on a rail in that direction. The link is [stiff](#how-a-nickel-one-holds-on). | 128 blocks, and five times as strong. |
| Zinc | A tractor beam that picks up mobs within 32 blocks and puts them down on a block of zinc within 3 blocks of the prism. The cage stays shut. | Its other four rods take hold of a sub-level up to 64 blocks away. That stays in front of the nozzle at the distance that you set, also while the prism turns. If the prism is on a sub-level and there is only the ground in front of it, it holds on to that, and pulls or lifts its own sub-level there instead. The heavier what it moves is, the more zinc that takes. |
| Aluminum | Wind like that of a fan at full speed, 32 blocks long. It washes and smokes things like one, and pushes a sub-level twice as hard. Thin air makes it weaker. | 3 by 3 blocks, and nine times as hard as a fan. With blaze powder in its glass it blasts things and pushes twice as hard as that. |
| Invar | Makes things out of what is in its glass and puts them into an inventory within 7 blocks, see [below](#laser-crafting). | The same with the recipes of the machines of Create and of some other mods. |

The contraption diagram of Create Aeronautics draws an arrow for everything that pushes or pulls a sub-level, just as strong as it is at that moment: iron, aluminum and zinc prisms and aluminum pylons as propulsion, and nickel prisms as magnetic force. The diagram hides magnetic forces at first, so switch those on there.

Armor protects against all of this as usual. The rod of a lead blaze only breaks blocks if `mobGriefing` is on. If there is something to choose, such as a distance or whom an aura is for, you do that on the panel of the pylon. It has its own settings for the prism, and still knows the old ones when that is gone. How strong some of these are is in the [settings](#settings).

#### How a nickel one holds on

- With a signal from one side, the sub-level hangs from its anchor like a door from a hinge: it slides and swings along the rail, and does not tip any other way.
- With signals from all four sides around the nozzle, the anchor stays where it is, and the sub-level does not turn at all.
- With any other signal the anchor slides freely, and the link only keeps the sub-level from rolling around it.

A comparator next to either block of the prism tells how much the link has to bear. Small loads get most of the steps: 4 is a twentieth of what it can take, 6 a tenth, 9 a quarter, 12 half of it, and 15 all of it. While it pulls something closer or pushes it away, that counts as well. Without an anchor on anything it is 0.

A heavy sub-level sags a little, and swings back when the load is gone. Two prisms that point away from each other carry it like a hammock that does not tip over. When the pull gets close to what a link can take, it flickers and buzzes. Beyond that the sub-level gives way.

#### Laser crafting

![The window with the recipe of a precision mechanism, four rods etch a piston into a chest, the finished rune on it, and goggles that list what is missing](docs/pylon_prism_invar.png)

An invar blaze in a prism makes things without a crafting table. Its rods fly to the first inventory in front of the nozzle, a chest, a depot, a belt or a vault, and etch them right into it.

1. Click the panel of the pylon, and then the slot with whatever it shall make. You keep the item. A list filter of Create works as well, and stands for everything that is on it.
2. If there are several recipes, choose one. With EMI or JEI, or both, you see them as in there, otherwise by their names.
3. Put the ingredients into the glass, by hand or through the ports in its sides: with hoppers, funnels, pipes, or a packager. There is a slot for each place in the crafting grid, or for each round of an assembly line, and each of them holds a whole stack. For pistons that makes 3 stacks of planks, 4 of cobblestone, one of iron and one of redstone. Of things that do not stack there is only one in a slot. More than that stays outside. If all of them come through the same hopper or belt, do not send in more of one than there is room for, or it blocks the way for the others.
4. Every redstone signal makes it use up as much of that as it can. A signal that stays keeps it going.

With molten invar it also does what the machines of Create do: mechanical crafting, mixing, pressing, compacting, deploying, filling, also of buckets, bottles and potions, applying things to blocks, and whole assembly lines, with all of their loops and the same chance to fail. It only needs the ingredients. Fluids come through the ports, or right out of tanks within 3 blocks of the prism, which get a rune while it drinks from them.

It also knows the recipes of these mods, with molten invar as well:

- **[Create: Vintage Improvements](https://modrinth.com/mod/create-vintage-unofficial-port):** all of its machines. There is nowhere to put a fluid that one of them makes, so that is lost. The head for a curving press and the block that a hammer needs below it go into the glass as well. Heads wear off as usual, those blocks do not. It also does what the hammer does on a smithing table, upgrades and trims, and shakes saplings, sticks and apples out of leaves like the vibrating table.
- **[Immersive Engineering](https://www.curseforge.com/minecraft/mc-mods/immersive-engineering):** the alloy kiln, the arc furnace with its slag, the metal press, the bottling machine, and the engineer's blueprints. The mold or the blueprint goes into the glass and stays there. As with the crushing and milling of Create, it does not replace machines that only turn one thing into another, such as the crusher and the sawmill.
- **[Farmer's Delight](https://www.curseforge.com/minecraft/mc-mods/farmers-delight):** the cutting board. The knife, axe or shovel goes into the glass and wears off.

Goggles tell you what is missing. Nothing comes out of the glass again until you break it. If it holds something that a new recipe does not need, it waits until you change that back.

Right-click a prism with a casing of Create to encase it, or with any other block in the tag `create:casing`. The casing is not used up. It connects to its other half and to the casings around it like any other. Its ports stay open, and its end is only a dark hole. A wrench takes the casing off.

The distances of mithril, nickel and zinc prisms are for a signal of 15 into the pylon. A weaker one makes them shorter in proportion.

### Blaze Hood and Caged Network Pipes

![A silver blaze that has gone from its pylon through a hood and pipes into a prism, next to a hood that is only a block, and prisms in four kinds of casings](docs/blaze_hood.png)

With these, a prism can be anywhere, and several pylons can share one. A hood goes on top of a pylon, a pipe goes on top of the hood, and its other end leads into the back of a prism. Pipes connect like those for fluids, of any length, and may split up and join. They also go through [Blaze Tethers](#blaze-tether) and [Blaze Seekers](#blaze-seeker) from the bottom to the top, so all the pylons of a turret can hide below it.

1. Put a hood on a pylon with a blaze. That starts a network.
2. Right-click this hood with other hoods and put them on other pylons with the same kind of blaze. They join the network, and all of them share the settings for the prism.
3. Right-click a prism with a new Flickering Link, and place that on any hood of the network. Without Sable there are no Flickering Links: right-click the prism with a hood of the network instead.

Embers smolder behind the grate of a hood as long as it has a way to its prism. If it stays dark, goggles say what is missing. With a signal at its pylon the hood unfolds over the open cage, and the blaze shows up in the prism as if that was right on top of it. Two pylons at work make a prism charge and reload twice as fast, three of them three times as fast, and so on. Powers that never wait for anything gain nothing from that. Each pylon burns its own fuel, and one of them with fuel is enough for the stronger power. A pylon that loses its blaze, or gets one of another kind, leaves the network.

Ten pipes:

| | | |
|:-:|:-:|:-:|
| Block of Industrial Iron | Tinted Glass | Block of Industrial Iron |
| Brass Sheet | | Brass Sheet |
| Block of Industrial Iron | Tinted Glass | Block of Industrial Iron |

And a hood:

| | | |
|:-:|:-:|:-:|
| Block of Industrial Iron | Tinted Glass | Block of Industrial Iron |
| Brass Sheet | Soul Sand | Brass Sheet |
| Block of Industrial Iron | Propeller | Block of Industrial Iron |

Without Create, iron and gold ingots take the place of the industrial iron and the brass, and a furnace that of the propeller.

Right-click a pipe with a casing of Create to put it around that, as with fluid pipes. It then stays open only where it is connected at that moment. A wrench takes the casing off again. This works for both kinds of pipes.

### Blaze Combinerator

![Two Blaze Combinerators on prisms that point into them, with a Coiled Network Pipe from one to the other, and Caged Network Pipes from there to the last prism](docs/blaze_combinerator.png)

More hoods in a network make a prism faster. Through a combinerator, they make its power larger instead. All blazes of the same kind that come in through its four sides leave it at the top as a single one, and that is as strong as all of them. It recharges as slowly as one alone.

1. Point a prism directly into a side. It can sit on its own pylon, or have hoods and pipes of its own. It no longer uses its power then, needs no signal, and sends its blaze into the combinerator as soon as the pylon has a signal. Hoods are only linked to this prism.
2. Lead Caged Network Pipes from the crystal to the back of the prism that should get all of it.
3. Right-click that prism with a new Flickering Link, and place the link anywhere on the combinerator. If all four sides are in use, the bottom is still free.

A side only takes the power of one pylon from a prism. If there are more pylons behind that, the others are wasted, and goggles say so. It is fine to have a second one there in case the first one runs out of fuel. The first kind of blaze that comes in keeps any other kind out.

**Coiled Network Pipes** chain combinerators together, and that is all they do: they only connect to each other and to combinerators, and neither to prisms nor to Blaze Tethers or Blaze Seekers. The first combinerator of a chain has prisms at its sides. A coiled pipe takes its output into a side of the next one, which can have prisms at its other sides, and so on. All of the power in the pipe goes in there, no matter how many blazes that is, but never twice if it reaches several sides. The last one leads to a prism with Caged Network Pipes, and is the only one that needs a link. Never connect the outputs of two combinerators with coiled pipes: as soon as there is a blaze in one of them, the pipes blow up where they meet.

With Create Crafts & Additions, a Caged Network Pipe between two Electrum Wires makes one of them. Otherwise it takes a Caged Network Pipe and a Brass Sheet, or a Gold Ingot without Create.

A prism belongs either to a combinerator or directly to hoods. Linking a combinerator to it takes it away from all hoods, and as long as that link is there, no hood gets it back. All pylons that lead to the same combinerator share their settings for the prism.

A wrench turns the output to the side that you click on, and takes the combinerator down while you crouch. Without Sable there are no Flickering Links: right-click the combinerator with another one and then the prism with that.

Every distance is N times as long with N blazes: how far something shoots, blows, pulls or digs, how far a teleport or a dash goes, and how far away from the nozzle it can hold something. Tethers look for targets that far away as well. What fills an area grows more slowly, so that four blazes make it twice as wide. Everything that becomes larger:

| Blaze | |
|-|-|
| Ordinary | Size and damage of its fireballs, the explosion, and how far a tether aims |
| Lead | Size, damage and range of its shots, and the hole they make, but not how fast it fires |
| Silver | Size and range of the spear, and what it takes away: each blaze after the first adds half as much as the one before it. With 30 % that is 45 % for two blazes, 56 % for four, and never quite 60 %. The same goes for bosses. |
| Iron | Range, damage and thrust of the jet and of the pulse |
| Gold, Bronze, Brass | The field |
| Platinum | Length of the tunnel, its width for up to 8 blazes, and the damage |
| Uranium | N times the range and the damage, a wider beam and a blast with a radius of up to 40 blocks |
| Electrum | The cube that it takes along, and N times the distance |
| Mithril | N times the distance |
| Nickel | N times the reach and the force of the tether |
| Zinc | N times the range, and its speed |
| Tin | Range and strength of its cry |
| Copper | N times the fluid, from N times as far away |
| Aluminum | Width, reach and thrust of the wind |
| Constantan | The shield, how much it takes, and N times the distance |
| Dawnstone | Range, damage and width of the beam, and N times the ember |
| Invar | N times the room in the glass, N items at once, and N times the reach |

With up to 16 blazes, or whatever `combineratorMost` in the config says. As soon as one of them burns molten metal, only those that do count, so each needs its own. The same goes for hoods that are linked to a prism directly.

| | | |
|:-:|:-:|:-:|
| Block of Industrial Iron | Smooth Quartz Block | Block of Industrial Iron |
| Tinted Glass | Beacon | Tinted Glass |
| Block of Industrial Iron | Tinted Glass | Block of Industrial Iron |

Without Create, iron ingots take the place of the industrial iron.

### Blaze Tether

With [Create](https://www.curseforge.com/minecraft/mc-mods/create) and [Sable](https://www.curseforge.com/minecraft/mc-mods/sable) installed, a tether turns a prism into a turret. Without both of them there is no such block.

![A turret on a Blaze Tether next to a cogwheel leans down and shoots a large fireball, with lava from a pipe on top of the tether and a Flickering Link on its prism, and the two panels at the base of the tether](docs/blaze_tether.png)

The tether, in a crafting table:

| | | |
|:-:|:-:|:-:|
| Flickering Rod | Block of Industrial Iron | Flickering Rod |
| Block of Industrial Iron | Broken Anchor | Block of Industrial Iron |
| Flickering Rod | Swivel Bearing | Flickering Rod |

Without Better Respawn, a lodestone takes the place of the Broken Anchor. Without Create Aeronautics, a block of redstone takes the place of the Swivel Bearing.

And its link:

| | | |
|:-:|:-:|:-:|
| | Flickering Rod | |
| Brass Plate | Transmitter | Brass Plate |
| | Brass Plate | |

Right-click an ordinary Flicker with the empty tether to catch it. Put that down, on the ground, a wall or a ceiling, build the turret on top of it, and right-click it with an empty hand. The Flicker sighs, fire bursts out of its cage, and the tether takes the block above it, and everything glued or attached to that, as a sub-level of its own: up to 1024 blocks, or as many as a Swivel Bearing takes with Create Aeronautics, and then also whatever its honey glue holds together. Crouch and right-click it, and everything goes back to where you built it. Blocks that are in the way by then drop as items. If one of them cannot be broken, the turret stays up, and goggles say why. Without a Flicker, and with one, it passes fluids between its bottom and whatever is on top of it, also into pipes, so you can fuel the pylon of the turret from below. Break the tether, and the turret is a sub-level like any other: nothing holds it any more.

**Aiming.** Right-click the tether with a Flickering Link, and put that link on the prism of the turret, on any side of the glass or of the nozzle. It lines up with the prism. Once both have found each other, its antenna smolders like a match and throws sparks. The pylon of the turret also needs a redstone signal of its own, like any pylon, for example from a block of redstone next to it. Then the tether needs two things:

- A strong redstone signal, for example from a lever on one of its four sides. Buttons, and repeaters that point at it, also work. Redstone dust and blocks of redstone are too weak, and it ignores every signal from above or below. Then the rods of the Flicker come out like the teeth of a cogwheel.
- A cogwheel next to it. The faster that is, the faster the turret turns. It takes 4 SU per rpm, and more for each kpg that it carries.

The side with the signal is also where it aims: anywhere within 45 degrees around that direction, so 90 degrees in all. That is for a signal of 15, and each step below that makes it 6 degrees narrower, to the sides as well as up and down. An Analog Lever or a comparator is good for that. Two sides next to each other with a signal of 15 cover everything in between as well. Weaker ones, and those on opposite sides, only count for themselves. It never aims more than 45 degrees up or down. If you need that, put the tether on a wall: there "up" is away from the wall, so with a signal from above it aims at the sky, and with one from the side along the wall. The turret takes the shortest way that is free. It never turns into blocks, and whatever it could only hit by turning through one is no target. The same goes for what is behind a wall, unless its prism [can break that](#breaking-through). Without a target it goes back to how you built it.

**Chain reactions.** While the link sets off its prism, it gives off a strong redstone signal on all of its sides. Dust or a lamp next to it, a second prism, or whatever is behind a solid block next to it goes off at the same time. The signal is 15 at first. Right-click the link with a wrench, anywhere but on its slots, and the ember moves a bit down its antenna: each step makes the signal weaker by one. After the last one, with a signal of 1, it goes back to the top. Its prism goes off all the same, but the jet of an iron blaze gets weaker with it, the tunnel of a platinum one narrower, and the wall of a constantan one gets closer.

**Settings.** The two panels at the base of the tether choose who aims, and whether the prism fires by itself:

- **Finds targets itself** or **Aimed by hand**. By hand, click it with an empty hand: the turret points wherever you look, the attack key fires, and sneaking lets go. You have to stay within 8 blocks. Hold the attack key, and a prism that has to load first fires as soon as it is ready. Middle-click within a second after a shot, and your camera flies along with it: the mouse goes around it, and any key or click brings you back. It also ends a moment after the first block is hit, or when the shot leaves your render distance. This works with everything that throws something, also cannons of other mods, but not with beams.
- **Sets off its prism** or **Only aims**, if you want to fire with redstone of your own. The attack key always fires. A silver or uranium one gets its signal when it is charged, all others for as long as there is a target.

The link has two slots. The upper one says what to aim at, and the lower one takes something to be more precise:

| Prism | Upper slot | Lower slot |
| --- | --- | --- |
| Ordinary, iron, lead, uranium | Hostile mobs, everybody but you, your team and pets, or sub-levels | A spawn egg, a block or a player head |
| Silver | The same, or bosses only | The same |
| Platinum, lead without fuel, ordinary and uranium with fuel | Also blocks of the kind in the lower slot | The same |
| Tin, aluminum | Hostile mobs or everybody | A spawn egg or a player head |
| Zinc | With fuel: the ground, if the tether is on a sub-level itself, or other sub-levels. Without fuel: mobs | A block or a spawn egg |
| Nickel | The ground or sub-levels | A block |
| Copper | Fluids in the world or on sub-levels | A bucket or a bottle |
| Dawnstone | Whatever takes ember, in the world or on sub-levels, or mobs. With fuel also blocks of the kind in the lower slot | A block, a spawn egg or a player head |

**Display Links.** On a tether, a Display Link of Create shows its whole status, or one thing that you choose: state, target, distance, prism, heading, elevation, weight, stress, who aims, or whether it fires. On a prism it shows how that is doing, how long it still has to rest as a bar, in percent or in seconds, or what is in the glass of an invar one and how much is missing.

An egg stands for all mobs of that kind and for nothing else, whatever the upper slot says, also for babies, and also if they are friendly. With the [Field Guide](https://github.com/evanbones/FieldGuide), a page about a mob does the same. Everything that only works right in front of the nozzle or on its own ship, such as gold, bronze, brass, electrum, invar, constantan and mithril, can only be aimed by hand.

A List Filter of Create in the lower slot holds many of these at once. Out of a list, only what fits the upper slot counts: with a pig, a husk and a block of gold in it, a prism that is set to hostile mobs only fires at husks, and one that is set to blocks only at gold. If nothing in the list fits, it is as if the slot was empty. A list that is set to deny stands for everything but what is in it.

**Player heads.** With the upper slot set to everybody, the head of a player in the lower one makes the turret aim at that player and nobody else, also if they are on your team. A plain player head stands for all players, but still spares you and your team. Only your own head makes it aim at you. Where the server does not let players fight each other, it leaves all others alone. Heads work in list filters, too: a list that is set to deny with the heads of your friends in it spares them.

**Blocks.** Set to blocks, the turret looks for the kind of block in the lower slot, and breaks it. In the world it only finds those that it can see. Set to sub-levels, the block in the lower slot is the part of a sub-level that it aims at, for example its engines, and it finds that deep inside a hull as well.

Crouch and right-click with a full tether in your hand, on the ground or in the air, to let the Flicker out again.

**Several turrets.** Turrets on the same sub-level share out their targets: each goes for the closest one that no other turret there is after. Only if it can't turn to any of those, can't see them, or its link does not allow them, it helps with a target that another one already has, until there is something else for it. Other sub-levels count as one target, so it rather goes for another ship, and otherwise for another block of the same one. A seeker and the tether on top of it count as one turret.

#### Breaking through

Some prisms break blocks: lead without fuel, dawnstone, uranium and the ordinary one with fuel, and platinum either way. If there is nothing in plain sight, a turret with one of these goes for the closest target behind something, and shoots at what is in the way until it is through. As soon as it sees another one, it turns to that. It only tries that if its prism gets through every block in between. Lead stops at obsidian, and the large fireballs of an ordinary blaze only get through soft blocks such as dirt, wood and glass.

It never shoots through a sub-level that it is on, or that is connected to that by a tether, a bearing or the like. It does not spare anything else, so keep in mind that there may be monsters in the caves below your base. Without the game rule `mobGriefing`, only dawnstone and platinum break anything.

### Blaze Seeker

A seeker is the base for a turret that turns all the way round. It holds what is on top of it like a tether does, but it does not aim a prism, but a Blaze Tether. It turns to the side as far as it has to, so that the tether mostly takes care of the height.

![A Blaze Seeker with a Flickering Link at its side has turned a column with a Blaze Tether on it, and the turret of that shoots](docs/blaze_seeker.png)

Put an empty Blaze Tether into any crafting table, by itself, to get one. One with a Flicker in it does not work. A seeker needs a Flicker as well, and you catch it, let it out, assemble what is on top and put that back in the same way. It also passes fluids through, right into a tether on top of it.

A turret with both of them works like this:

1. Put down the seeker, a block or two on top of it, and a Blaze Tether on the side of those, so that it hangs like on a wall. Glue the blocks, the tether, and whatever turns the cogwheel of the tether together: all of that goes round with the seeker, so the tether cannot get its power from the ground.
2. Give the tether its lever and its turret as usual, and assemble that. Then assemble what is on the seeker.
3. Right-click the tether with a Flickering Link, and put the link on one of the four sides of the seeker. The rods of the seeker come out, and it needs a cogwheel next to it.

The seeker looks for targets by itself, anywhere within 45 degrees to the left and right of the side with the link, no matter how high they are. Strong redstone signals on its other sides add those directions, and the weaker they are, the narrower, as with a tether. The side with the link always counts as a signal of 15. It turns until the middle of a powered side of the tether is in front of the target. If a block on the seeker hides the target from the turret, or is in the way of that, the seeker turns up to 40 degrees further, so that the tether can point past it. If that does not help, or the target is too high, the seeker also leans over with all that it holds, by up to 45 degrees and no more than it has to. It needs room for that: a wide platform right above the ground cannot lean far. If several sides of that are powered, it takes the one that gets there first from where it is. If all four are, there is nothing to line up: it does nothing, and says so if you look at it through goggles. If the tether only has a signal from above or below, it turns the tether so that this only has to turn and not to tip over. Without a target it goes back to how you built it after three seconds, like the tether. It leaves out everything that the tether could not point at from there, and it never looks further than the prism on the tether reaches. If you aim with the tether by hand, the seeker follows your eyes as well.

**Settings.** Seekers and tethers can lean over in any direction while they turn. The panel at the base of the seeker locks them to their axis, which points straight away from their top. One that is locked still turns around that, but does not lean over:

- **Both pivot freely.** The seeker turns, and leans over if that helps the tether. This is what it starts with.
- **Seeker locked to its axis.** The seeker only turns, and the tether does the rest in any direction.
- **Tether locked to its axis.** The tether only turns, and the seeker leans over for it.
- **Both locked to their axes.** Each of them only turns. That is all it takes if the tether has another axis than the seeker, for example at the side of a column on it: the seeker turns to the side, and the tether up and down. If both have the same axis, they only hit what is as high as the nozzle.

If you link a tether that has another axis than the seeker, the panel changes to "Both locked to their axes" by itself. You can still choose something else.

The link on a seeker also has two slots. The upper one is for hostile mobs, everybody, sub-levels or the world, and the lower one works like on a prism. For the world it needs a block in there, unless the seeker is on a sub-level itself, or the prism knows what it wants, like one of copper.

Seekers go on walls and ceilings, too, and on top of each other: right-click a seeker with a link that is not tuned to anything, and put that link on the seeker below it. A link that is tuned to a tether goes onto the seeker instead. Crouch if you want it the other way round.

### Sparkling Foolglass

A jar with a dark cap and four flickering rods around it. Right-click a [sparkling](#sparklings-scorchlings-and-kindles) with it to catch that, and it lights up. It is made from a jar of [Supplementaries](https://modrinth.com/mod/supplementaries), or from a block of glass without that mod. It goes on the ground, on walls and on ceilings.

With a soul sparkling in it, it is a **Soul Sparkling Foolglass**: the glass and the rods around it burn blue, and it is as bright as a soul lantern. Its rods go the other way round, and its panel is for something else, see below.

On a turret it takes the place of a powered prism. It needs no pylon and no signal: the Blaze Tether points its cap at the target. Put a Flickering Link on it as on a prism. That gives its signal as soon as the glass points at the target, so it can set off any other weapon next to it.

The panel around its base sets an arc of up to 80 degrees. The tether then aims so far above its target, for weapons whose shots drop. How much of that it uses depends on the redstone signal into the bottom of the glass: nothing without one, and all of it at 15. Set to 15 degrees, every step of the signal is one degree. If the glass sits right on top of a tether, a signal into the bottom of that does the same. "Above" always means away from gravity, no matter how the ship lies.

**For moving targets, take a soul one.** The panel of a Soul Sparkling Foolglass sets the projectile velocity of your weapon instead, up to 400 blocks per second. The tether then aims where the target will be when a shot of that speed gets there. Redstone from below works in the same way: a weaker signal means slower shots, and without one it aims right at the target.

**To get both, put the two kinds next to each other,** so that any of their faces touch. A Flickering Link on either of them uses the arc of one and the velocity of the other, and goggles show both on the link. The glass with the link is the one that points at the target. Each of them has its own signal from below, but if one stands on top of the other, a signal into the lower one is enough for both.

Without Sable or Create it is a lamp.

### Flickering Helm

A cage for an ordinary Flicker on a slab with brass filigree. It also heats a cooking pot of [Farmer's Delight](https://modrinth.com/mod/farmers-delight).

1. Right-click it with a Flickering Link.
2. Put that link on the side of a Blaze Tether where that should aim. This also sets the tether to aim by hand, which you can change on its panel. Power other sides of the tether to add those directions.
3. Do the same with as many tethers as you like.
4. Right-click the helm with an empty hand. Its cage rises into the block above, which has to be free, and all of its tethers aim at the spot that you look at. The rods stand out like the spokes of a ship's wheel and turn with your view.

Attack to fire, and middle-click right after that to follow the shot. Sneak or go more than 8 blocks away to let go. If a Blaze Seeker holds one of the tethers, the seeker turns along, and only its own directions count. It needs no link to the helm.

Without Sable or Create the cage rises by itself when somebody comes close. A click with an empty hand turns that off and on.

### Blazes

A bucket of water turns any blaze into a Flicker. Wild blazes also turn into Flickers by themselves after 15 seconds outside the Nether, and shiver until then. Blazes that you raised with lava stay blazes.

### Cold

Flickers and blazes shiver where it is freezing, and take damage after about 20 seconds. That is anywhere under the open sky where it can snow.

With [Legendary Survival Overhaul](https://www.curseforge.com/minecraft/mc-mods/legendary-survival-overhaul), its temperature decides instead. They shiver where it is cold for you, such as in a snowy plain by day, and take damage where you would get frostbite, such as in the same place at night. Fires and lava nearby keep them warm.

A blaze with something warm on its head, such as a leather cap, does not mind the cold at all. With Legendary Survival Overhaul, that is everything that gives you resistance to cold or warms you. Bone blazes never mind it, nor powder snow and snowballs.

## Ships and bubbles

These are made with brine rods. The core and the wand need [Sable](https://modrinth.com/mod/sable).

### Bubble Pylon

Right-click it, and it watches over you: its rods lean together and it gives off bubbles. If you leave the area of 24 x 24 x 24 blocks around it too fast, it puts you into a bubble and pulls you back, right through walls. That uses up a bucket of water from a tank, a cauldron or any other block right below it that holds fluids. If there is none, it uses up one block of water next to it, or the water that it stands in. Without any water it does nothing. Crouch and right-click to end that. It only watches over one player at a time.

On a sub-level it does the same when you fall off that. It also slows the ship down until you are back on board.

It starts with a limit of 74 blocks a second. Each click with a trident pulls the rods closer together and makes it stricter, down to the speed of somebody who runs. The next click takes it back to the start.

### Bubble Core

Right-click a Brine with it to catch that. It holds 60 buckets of water, which you can pump in from any side, and uses one a second for as long as it has a redstone signal.

While it runs, there is a bubble around the whole ship that keeps the water out, and you see as if you were not under water. A ship that is under water rises. With [Thick Air](https://modrinth.com/mod/thick-air) the air in the bubble is good to breathe, and with Create: Deep Seas there is no pressure on the ship.

### Seafarer's Wand

Right-click a running Bubble Core with it, and the bubble closes with the whole ship in it, until only a single block is left: the Enchanted Bubble. That rolls around as a sub-level of its own and weighs a hundredth of the ship. Nothing breaks it, not even a player in creative mode. If the ship has a name, goggles or the wand in your hand show it.

Right-click the Enchanted Bubble with the wand, and the ship is back, the way round that it was. You can place blocks on the bubble, but it does not pop until they are gone again. A Physics Assembler never takes a sub-level apart that has the bubble on it. If there is not enough room for the ship, the bubble refuses to pop, too. Water is no obstacle. The wand can put away 32 ships, and takes Unbreaking and Mending.

## Sparklings, scorchlings and kindles

![A sparkling, a scorchling, a kindle and a Flicker next to each other, a sparkling on the run, a scorchling glows in its bath, a kindle butts a husk, and one grows its rods](docs/kindles.png)

**Sparklings** are sparks that have come alive. Now and then one jumps out of a fire, whoever lit it. It runs at you and sets fire to the ground under your feet, which is the end of it. It has 2 health, water kills it, and it cannot climb a whole block, so one step up is enough to be safe. It likes scorchlings even better than you.

**Soul sparklings** are the same in blue, and come out of soul fire. Theirs sets you alight directly, wherever you stand, and on soul sand or soul soil it also leaves soul fire on the ground. With [Soul Fire'd](https://modrinth.com/mod/soul-fire-d) you burn with real soul fire, which hurts twice as much. Without that mod it is ordinary fire.

**Scorchlings** are lumps of coal with stubs for arms and legs. They walk about deep underground, rarely, also in peaceful worlds. They do no harm unless you hit them, and drop a coal or two. They love lava pools and swim in them, glowing more and more.

**Kindles** are what a scorchling turns into when it burns. They look like the head of a Flicker, black as coal, and float right above the ground.

| Who lights the scorchling | |
|---|---|
| You, with flint and steel or a fire charge | The kindle is yours. It follows you, fights at your side, and listens to the same [clicks](#taming-one) as a Flicker. |
| A sparkling that gets to it | A wild kindle. |
| Lava, after 5 seconds | A wild kindle that stays in there. |

A kindle has 8 health and butts you for 1.5 damage, which sets you alight. Every blow sends it flying, and it bounces and rolls until it has caught itself. Wild ones attack you, but run from the first scratch and only come back once they have got over it. Yours are not afraid.

As soon as a kindle sees lava or molten metal within 16 blocks, it drops everything and dives in. After a minute in there it is a Flicker, or one of that [metal](#metal-flickers-and-blazes), and still yours if it was before. Tell it to stay if you do not want that.

## Metal Flickers and blazes

![The Flickers and blazes of lead, platinum, gold, iron, dawnstone, silver, copper, tin, zinc, aluminum, electrum, nickel, bronze, brass, constantan, invar, mithril and uranium](docs/metals.png)

These need a mod with molten metals. [Embers Re-Ignited](https://www.curseforge.com/minecraft/mc-mods/embers-re-ignited) has all of them, but any other mod does as well if its fluids have the usual tags, such as `#c:molten_copper`. Without molten metal, they only come from spawn eggs.

- **Flicker:** let an ordinary Flicker bathe in a molten metal for 3 seconds. It takes on that metal and stays yours if you had tamed it. One that has a metal already does not change in there. If it was out, it burns again after that.
- **Another metal:** put a Flicker out with water and light it with a bucket of the other molten metal. A bucket of lava lights it as well, but it keeps the metal that it has.
- **Blaze:** feed your Flicker 10 buckets of the same molten metal. It does not matter whether it has bathed before. A bucket of another metal, or of lava, starts the count anew.
- **Food:** a nugget of their own metal heals them by 1, an ingot by 9, and a bucket of it completely.
- **Back:** a bucket of water turns a metal blaze into a Flicker of the same metal. Sneak for that with your own [copper](#copper) one.

They never turn up in the wild, and metal blazes do not cool down outside the Nether. Everything else about [taming](#taming-one) and the [cold](#cold) stays the same, except that [copper](#copper), [tin](#tin), [zinc](#zinc), [aluminum](#aluminum), [electrum](#electrum), [nickel](#nickel), [bronze](#bronze), [brass](#brass), [constantan](#constantan), [invar](#invar), [mithril](#mithril) and [uranium](#uranium) have their own ways.

![An attack of each of them](docs/metal_attacks.png)

| | Health | Flicker |
|---|---|---|
| **Lead** | 18 | Holds a rod out on either side and whirls toward you, faster and faster but never quicker on its feet. It keeps hitting you as it spins. From afar it lobs a glob of molten lead that sets fire to the ground, or slows and burns you. |
| **Platinum** | 14 | Drifts away from you. Its rods slam together below its head, and a flash of light hits you for 4 damage from up to 30 blocks away. |
| **Gold** | 10 | Quick, and runs from a fight. It sends motes of light to its allies that give them Strength, Regeneration or Resistance. The undead get the effect that heals them. |
| **Iron** | 24 | Heats up for 4 seconds, flashes white, and then breathes a cone of fire for 3.5 seconds. Bumps into you if you are too close. |
| **Dawnstone** | 22 | Fires the shot of an Ancient Golem every 3 seconds, or twice as often while it is in lava or molten dawnstone. |
| **Silver** | 14 | Keeps its distance, circles you, and vanishes for 3 seconds at a time. Its spikes take 10% of your maximum health, or 5 from bosses, less what your armor, enchantments and effects keep off. The undead are afraid of it. |
| **Copper** | 20 | Kicks a rod out at you from up to 4.5 blocks away. That does only 2 damage, but sends you flying. |
| **Tin** | 14 | Stands back and hurls its rods at you in high arcs, 2 damage each. They roll back to it on their own. |
| **Zinc** | 16 | Does not fight. It darts about, runs from players, and sits on top of a monster to protect it. |
| **Aluminum** | 12 | Takes off like a helicopter and comes down on you like a dart for 5 damage. Then it stabs you for 2 and dances away. |
| **Electrum** | 14 | Circles you and shoots lightning, 4 damage up to 14 blocks away. A shield does not stop it. Come too close, and it is somewhere else. |
| **Nickel** | 14 | Stays far away and hits you with two of its rods, on magnetic tethers up to 24 blocks long. 3 damage each. If you hide behind a shield, they come from two sides at once. |
| **Bronze** | 20 | Waits behind a cross of two rods and stops every blow from the front. Then no weapon of yours is ready for 3 seconds, and it slams you away for 4 damage, and 4 more if you hit a wall. |
| **Brass** | 12 | Never attacks. It hops about and plays a chime, a flute and a whistle that heal and strengthen its friends, and wither or blind its enemies. Alone, it runs. |
| **Constantan** | 14 | Sits in a cube of force that takes 20 damage, and only moves in straight lines. It pushes you into walls, where you suffocate, or off cliffs. |
| **Invar** | 16 | Carves runes into floors and walls that curse whoever touches them. It looks other metal Flickers and blazes up and down and copies what they can do, one rod for each metal. |
| **Mithril** | 14 | A fencer. It parries every blow and every shot and stabs back at once. Only what breaks shields, such as an axe, gets through. It dashes sideways around you and stabs as soon as you look away from it. |
| **Uranium** | 20 | Slow, and never runs. It taps its rods together, and every tap sends out a cube of radiation, 10 blocks far. That hits everyone, its friends as well, for 2.5 damage. The less health it has left, the faster it taps. |

| | Health | Blaze |
|---|---|---|
| **Lead** | 26 | Whirls with a rod on all four sides. Also raises a rod above its head until it glows red, and hurls it. That throws you far back, and pins you if you hit a wall. |
| **Platinum** | 24 | Its rods unfold into three wheels around its head. The inner ones snap to its temples, the head starts to spin, and it fires a beam for 4.5 seconds. The beam turns slowly, so you can outrun it. It breaks no blocks. |
| **Gold** | 14 | Quick, and hovers two blocks up. It ties itself to an ally with a cord of golden fire that heals, feeds, and protects from fire. With nobody to look after, it floats above its target and lashes down with up to four arms of the same fire. |
| **Iron** | 30 | Breathes fire at anyone within 5 blocks, without ever stopping. Its rods lock into four crosses that it turns toward its attacker. Each takes one blow and is back after 5 seconds, or after 10 if you used an axe. |
| **Dawnstone** | 26 | Raises a rod next to its head and fires a Blazing Ray with it, which a shield stops. The rod then stays gray for 20 seconds. Now and then it backs off, spreads its rods, and calls down the largest fireball of a Cinder Staff. |
| **Silver** | 20 | Nobody sees it before it attacks, except its owner, who sees it faintly. It fans out 3 to 5 spikes above its head and fires them one after the other. Each takes 10% of your maximum health, or 8 from bosses. Armor helps here too. |
| **Copper** | 28 | Kicks with rods from all three rings in turn, twice a second and up to 6 blocks far. Hurt it, and it washes you away with the fluid in its heart. |
| **Tin** | 22 | Spins four rods above its head and slings them, 3 damage each. With enough of them on the ground, it shrieks: you get Weakness for 8 seconds, and its rods come back twice as fast for 6. |
| **Zinc** | 26 | Locks you up between its rods, carries you off, and throws you into lava or off a cliff. No shot hits it. |
| **Aluminum** | 22 | Swims through the air, shoots past you right above the ground for 7 damage, and tosses you up into the air. Shots bend away from it. It also hovers above you and draws everybody and everything up, and tosses them into the air. |
| **Electrum** | 22 | Shoots four rods into the ground and the ceiling around you and ties them together with lightning. Then all of them go through you at once, 4 damage each. |
| **Nickel** | 26 | Pulls iron things and whole blocks to itself, keeps up to six of them in orbit, and shoots them at you. A sword hits as hard as it does in your hand, a block as hard as it is to mine. With nothing magnetic around it fights like the Flicker, with three rods. |
| **Bronze** | 28 | Does not fight. It sends all monsters around it at you and keeps them from hurting each other. If there are fewer than 10, skeletons rise from the ground. |
| **Brass** | 24 | Rings like a bell, and everyone from up to 48 blocks around comes for you. Its harp gives them notes that each stop a hit. Its hum is unbearable: Slowness IV, Blindness and Wither for up to 8 seconds. |
| **Constantan** | 24 | Puts up walls of force around you, one every 2 seconds. Then they close in on you and bash you against the ground and the ceiling, 3 damage each time. |
| **Invar** | 26 | Makes up to six forgelings, small cubes with one glowing eye that roll after it and shoot fire. In lava or molten metal it turns them into Flickers. |
| **Mithril** | 24 | Sweeps around you in wide curves. The images it leaves behind turn into sparks that take away your good effects. Then it waits for your blow, runs you through, and lifts you up on its lance. Hits for 10 damage make it let go, but do not cost it any health. |
| **Uranium** | 28 | Flies at you while a green light grows inside it. Then a white beam does up to 30 damage at once and blinds you. Its rods fly off, and it takes 5 seconds to get them back. Badly hurt, it blows up. |

Wild gold and brass ones help the monsters around them, tamed ones help you and your pets. Gold ones look after you first, and after your pets once you are fine. They also slowly heal themselves.

Only ordinary Flickers and those of dawnstone and zinc look for lava or molten metal to sit in. The others have no use for it.

### Together

![Nickel and copper help constantan catch somebody, an electrum blaze plants silver spikes, a bronze blaze takes the heads of tin ones, and copper ones trumpet along with brass](docs/together.png)

Alloys get help from the metals that they are made of. They have to be on the same side: all of them wild, or all of them yours.

**Constantan and nickel.** A nickel Flicker grabs one of the walls of a constantan blaze with a blue tether, and moves it to wherever you are trying to get out. It does not fight meanwhile. With four of them, running does not get you anywhere. A nickel blaze moves up to two walls and still has an arm left to fight. The walls that a constantan blaze hides behind stay where they are. A constantan Flicker only gets a short zap for its cube. Whatever they have touched turns blue and takes 10 more damage, once.

- **Hit the nickel Flicker,** and it lets go and defends itself for the next 10 seconds.

**Constantan and copper.** A copper Flicker lends up to four of its rods, a copper blaze up to eight. They float at the corners of a cube or a wall and point outward. Each takes one whole hit, no matter how hard, and then flies back to its owner. They also come back if their owner is more than 15 blocks away. A copper blaze cannot drink while it has lent any.

**Electrum and gold.** The motes of a gold Flicker charge up one of electrum for 8 seconds, and the cord of a gold blaze does for as long as it lasts. Lightning runs along all of its rods then. The lightning of a Flicker and the fences of a blaze do twice the damage. Hit it with something magnetic, such as an iron sword, and you get a stroke of 4 damage yourself.

**Electrum and silver.** One of silver looks for one of electrum and stays with it. Within 8 blocks a white tether runs between them. When the electrum one flies up, the silver one rises with it, so the tether holds. When the silver one is invisible, so is the other one, with its tether and its lightning. When the electrum one leaves in a flash, both of them are at the new place. That startles a silver Flicker so much that both vanish right away.

While it is tied to a silver one, an electrum blaze keeps its rods. It shoots four silver spikes into the ground around you instead, with the same fences between them. When it calls them back, each one that goes through you takes 10% of your full health. Bosses only take 4 damage.

**Bronze and tin.** When a bronze blaze rings its bell, up to three tin ones nearby fall into a trance. Their eyes turn white, and their heads fly up to the blaze and circle it, above and below. Their rods drop to the ground, steam, turn to the color of bronze, and raise a skeleton each. With three tin blazes that makes an army of 46. Your own bronze blaze also gets skeletons that fight for you that way.

- **Hit the heads.** With a head, all of its skeletons are gone. You can also break the rods in the ground.

A tin Flicker or blaze gives a bronze Flicker two of its rods, which holds up to four of them. It crosses them at its sides like its own, to block, swing and throw with them. A shield of tin breaks after 8 damage, or at one blow of an axe, and its rods roll back to the Flicker.

**Bronze and copper.** Up to two copper ones guard a bronze blaze and go for whoever comes near it. A copper blaze takes the place of a copper Flicker. They do not listen to its bell, and are not afraid of it either. Copper ones near a bronze Flicker go for the same target and surround it.

**Brass and zinc.** What a brass one plays for a zinc one lasts for 90 seconds. All the effects that a zinc Flicker has also work on whom it sits on, for as long as it sits there. That goes for bad ones, too. With a zinc Flicker on top, those of brass dash away from you when you get too close.

**Brass and copper.** Up to two copper ones join in when a brass one plays. They repeat the tune a little later on their own rods, like trumpets. Each of them makes every effect one level stronger. Blindness lasts longer instead, and golden notes stop one more hit. They hum along as well, which makes that stronger in the same way.

- **Hit a copper one while it hums,** and it stops.

**Iron and invar.** Iron ones fan the fire of an [invar blaze](#invar).

### In trial chambers

They can also turn up in trial spawners. That is off unless you turn on `flickersInTrialSpawners` in the [settings](#settings). A quarter of the trial spawners in trial chambers then spawns Flickers of one metal. With a bad omen they are blazes, and fewer of them. The rewards stay the same.

Those that break blocks, take them away or set fire to them are left out: the Flickers of lead, dawnstone, nickel, invar and uranium, and the blazes of dawnstone, copper, nickel and uranium. You can change that with the tags `#the_brine:trial_flickers` and `#the_brine:trial_blazes`.

### Copper

![A copper Flicker kicks, a blaze drinks and sprays, and what is left of them after too long under water](docs/copper.png)

**It can dive.** Copper ones follow you under water, fight there, and give off bubbles instead of smoke. But the water turns them green, and the greener they are, the slower they get. After 5 minutes under water they fall to pieces, and an **Oxidized Copper Pile** is all that is left. The green burns off again in the air, in half that time, and much faster in lava or molten copper.

**Honeycomb keeps it bright.** Right-click your copper Flicker or blaze with a honeycomb to wax it. It stays just as green as it is then: no more grows under water, and none burns off in the air or in lava. The wax stays on when it grows into a blaze or shrinks back. An axe scrapes the wax off again. Without wax, each scrape takes off a quarter of the green.

**An axe brings it back.** Scrape the pile, and a Flicker gets up that is out and shivers, still yours and with its old name. A bucket of molten copper or of lava lights it. You can also mine the pile and carry it somewhere else first.

**It is a bodyguard.** A tame one stays close to you and goes for whatever enemy is closest to you, no matter whom you hit yourself. It goes up to 12 blocks away from you for that, and less far the more enemies there are.

**Copper Flickers are afraid of Brines.** They never fight one.

**Copper blazes drink.** They take up fluids nearby, up to 10 buckets of one kind, by dipping their rings into it one after the other. A small cube of it then turns in their heart. When somebody hurts the blaze or its owner, its rings fold out of the way, and it sprays the attacker until they are 15 blocks away or the fluid runs out. That uses half a bucket per second.

The stream does whatever the fluid does to those who stand in it. Lava burns, water puts fires out, and fluids from other mods do what they do there. With Legendary Survival Overhaul, water makes you wet.

They only drink the fluid without using it up if `mobGriefing` is off, and not at all while they are told to stay.

**You can fill them with a bucket.** Use a full bucket on one that is empty, or that holds the same fluid. It takes no other fluid until it is empty again. An empty bucket takes one bucket out of it. Fluids that only exist in buckets work too, such as milk from other mods. The stream only pushes with those.

A wild one still turns into a Flicker if you use a water bucket on it. Your own drinks the water, so sneak if you want to shrink it.

### Tin

![A tin Flicker hurls its rods, a blaze shrieks, one lies in pieces, and a rod brings its owner a pickaxe](docs/tin.png)

**Its rods are alive.** A Flicker has 8 of them, a blaze 12. What it has thrown tumbles back to it end over end, up steps and over walls, joins it again and gets thrown again. You can kill the rods on their way. One that cannot get back is gone after a minute.

**It loses its balance.** The more rods are out, the worse it wobbles, and with only one left it staggers about like a plate on a stick. It never throws that one. It flees from its enemies instead, or hides behind its owner if it is tame.

**It falls to pieces.** A deadly blow knocks its head away with one rod under it, and scatters the others. They scamper back and put it together again, with half its health if all of them make it, and less for every one that you kill first. It is dead for good if you hit the head while it only has that one rod. Only blows, shots and explosions scatter it. Anything else that kills it, such as drowning or poison, kills it right away.

**Healing grows new rods.** So does time for a blaze: one every 30 seconds while nobody bothers it.

**It is light.** Blows send it farther than others.

**A tame blaze fetches things.** It sends up to four rods at a time for any items within 12 blocks of it, and they carry them to you. They leave alone what does not fit into your inventory.

### Zinc

![A zinc Flicker sits on a husk, another one darts off, and a blaze bats an arrow away and swings a husk in its cage](docs/zinc.png)

**A Flicker makes monsters tough.** It looks for a monster and leaps onto it. Its head then floats above that monster, and its rods circle around it. That adds 20 armor, but the Flicker also feels 10% of the damage that gets through. A second one can sit on top of the first for another 20 armor, and so on. Then each of them feels those 10%.

**Hit its head to get rid of it.** It snorts and leaves when its monster dies, or when it is down to 20% of its health itself. It does not sit on bosses, wardens, elder guardians and shulkers.

**It hides in lava.** Hurt or chased, it dives into the nearest lava or molten metal, where nobody follows it. It regains 1 health every 4 seconds, and twice as much in there.

**A tame one sits on you.** You get the 20 armor, and see its rods pass by at the bottom of the screen. Look up and use an item or an empty hand to make it get off. It stays there until you tell it to follow you again. It comes along through portals.

**A blaze bats away whatever is shot at it.** Arrows, fireballs and all other projectiles fly off again. A tame one stays close to its owner and does the same for them, up to 6 blocks away.

**The cage.** Come too close, and its rods close around you. It looks for lava, molten metal or a drop of 9 blocks or more within about 20 blocks, flies there with you, swings you back and forth, and lets go. If there is nothing like that around, it takes you 20 blocks straight up instead. Sneaking does not get you out, but you can hit it from inside, and you are free if you kill it. It cannot fly up as fast as it flies sideways.

Bosses, wardens, elder guardians, shulkers, and mobs that are too big for the cage get hit with a rod instead.

### Aluminum

![An aluminum Flicker takes off, does a pirouette, and does a cartwheel, and a blaze shoots past somebody](docs/aluminum.png)

**A Flicker is an acrobat.** Its rods spread into a fan that carries it up to 6 blocks high. At the top it points them over its head, does a pirouette, and falls on you. It picks the spot just before it falls, so step aside when the pirouette ends. The fall does not hurt it.

**Hit it when it lands.** It needs a second to get its breath back. If you hit it in that time, it leaves right away. If you do not, it stabs you first. Under a low ceiling it cannot take off, and only stabs.

**It does cartwheels.** It rolls out of the way of arrows, fireballs and other projectiles, but not in the middle of a leap, and not right after the last cartwheel.

**A blaze swims through the air.** The rods in its middle are a rotor, and it lies along the line on which it flies. It does not turn around to go back. Its head slips through its rods and comes out at the other end.

**It also is a nozzle.** Now and then it hovers above you and draws in everybody within 12 blocks, whom it then tosses high into the air. Run out from below it, or hide behind a wall. If you hit it in the middle of that, it buzzes angrily and blows everybody away.

**It needs air.** With Sable, the air gets thinner the higher up you are, and the blaze is slower and weaker by as much. Where there is none, it falls to the ground and lies there until there is some again.

**It rams you.** It pulls itself together until the fire shoots out of it, and dives. Whoever it hits flies about 5 blocks up, and nobody knows in which direction.

**Shots bend away from it.** They need some distance for that, so shoot from close by, or use a sword. Those of its owner fly straight.

**Breezes are afraid of it.** They forget about you and get away from it as soon as it is within 14 blocks.

### Electrum

![Electrum Flickers shoot lightning and vanish, and a blaze puts its rods around somebody](docs/electrum.png)

**A Flicker never stands still.** It circles you at 5 to 10 blocks and charges two of its rods in front of its face. It has made up its mind where to shoot a moment before it does, so keep moving. The lightning goes through shields, but not through walls.

**It leaves when you get close.** Lightning runs to where it is going to be, up to 9 blocks away, and then it is there itself. It does the same to catch up if you get too far away or hide. A blow stops it from shooting and sends it off right away. After that it is dim for 2 seconds. It can neither shoot nor vanish again until it is bright.

**A blaze puts you in a trap.** It rises up to 3 blocks for a better view and shoots a rod behind you, two in front of you, and one into the ceiling or a high wall. Under the open sky it puts all four in a square around you. Lightning runs between them, and running into that does 2 damage. The rods stay where they are when you leave, so get out while you can.

**Then it calls them back.** The rods start to shake and creak, louder and higher, for a second and a half. Then they tear loose and go right through you, all four of them, and swoop back to the blaze. Each one does its 4 damage. A shield stops those that come from the front.

**It has a way out.** When you are not close to it, it quietly sticks a fifth rod somewhere far away from you. A blow that would kill the blaze only sends it to that rod, with the health that it had before. All that tells you where it went is the lightning that leads there. It keeps quiet for 3 seconds then, and it takes about half a minute until it hides another one.

**Find that rod and break it.** It takes a few blows, and falls out if you break the block. The blaze grows a new one in its place, but until that is hidden again it can die.

### Nickel

![A nickel Flicker sends out its arms, they catch somebody with a shield from two sides, a blaze collects things and blocks to throw, and one without any of those strikes with three arms](docs/nickel.png)

**A Flicker lets its arms do the work.** It keeps 11 to 19 blocks away from you, and its two arms hover around you and strike in turn. Blue tethers push them out, red ones pull them back. They do not go through walls, so cover helps, and so does a bow.

**Hit the arms.** That does not hurt the Flicker, but 9 damage to its arms make it take them back. Then it does a spin and starts over, which gives you about 3 seconds.

**A shield makes it careful.** As long as you hold one up, one arm goes in front of you and the other one behind you, and they strike at the same moment.

**A blaze collects everything magnetic.** That is what lies around within 14 blocks, and blocks within 7, which it rips out of the ground. It takes the best ones first, up to three at a time, and does not stop for that while it gets ready to throw.

**Watch what is above its head.** That is what it throws next. A red ring runs up its body, the thing and the rods that hold it begin to shake, and when the ring gets to the top, it flies. Enchantments of a weapon count, too.

**Blocks go right through you.** They hit everyone in their way and are put on the ground behind them. Only a shield stops them, and then they come down in front of it.

**Without anything magnetic around it fights like the Flicker,** but with three arms. They take 13.5 damage until it pulls them back. As soon as it gets hold of something, it goes back to throwing.

**Nothing gets lost.** Things that are not blocks fall to the ground where they hit, so you can take the sword that was thrown at you, but the blaze may want it back. After the fight it puts blocks that it has not thrown back into their places. It leaves blocks alone that have something in them. With the game rule `mobGriefing` off it only has its arms.

**Give it a hat and it becomes a gunslinger.** This needs [Iron's Arms 'n Artifice](https://modrinth.com/mod/irons-artifice). A nickel blaze with one of the hats of that mod on pulls in guns that lie around within 14 blocks, and holds one on each of its three tethers, in a fan behind its head.

![A nickel blaze with a cowboy hat and three guns on its tethers, one that lets go of a gun to sweep up bullets, and one with a tricorne that fires](docs/gunslinger.png)

- **Each hat has its guns.** With a cowboy hat it wields the arquebus, the blackpowder revolver and the six shooter, with a tricorne the flintlock, the musket and the blunderbuss. The clockwork rifle goes with both. If you swap the hats, it drops the guns that do not go with the new one.
- **It needs bullets.** Click on your own blaze with a stack of them, and the whole stack circles it. It loads its guns out of that. It can have six stacks.
- **Or throw them on the ground nearby.** It sweeps them up with a tether. If there is a gun on each of them, it lets go of one, which circles it until the tether is free again.
- **With guns on its tethers it cannot do anything else with them:** it neither grabs nor throws things. Once all guns are empty and there are no bullets left, the guns only circle it, and it fights as usual until it gets more.
- It shoots at whomever it fights within 32 blocks, and the bullets pass its friends by. Whatever is built into a gun works, too.
- It drops its guns and bullets when it dies or loses the hat. With the game rule `mobGriefing` off it does not take anything from the ground.
- The item tags `the_brine:cowboy_hats`, `tricornes`, `cowboy_guns` and `tricorne_guns` say what goes with what.

**Effects do nothing to either of them,** no matter whether they are good or bad. A shine runs over their body then, with a bright ping, but only once every 4 seconds.

### Bronze

![A bronze Flicker stops a blow, four of them advance in a line, skeletons rise around the rods of a blaze, and bone blazes fight for the owner of a tame one](docs/bronze.png)

**A Flicker lets you strike first.** It circles you slowly with only its eyes above the cross, and likes to have a wall behind it. A blow from the front does nothing but take your weapon out of the fight for 3 seconds, no matter which one you switch to. Its answer is a slam that throws you far back. Look away, and it slams you right away.

**Then it stays on you.** It throws the cross at you again and again, 3 damage each, and catches it on its way back. Hit it, and it goes back to waiting. It is open from behind, and while the cross is in the air.

**Several enemies make it nervous.** With three or more around it, it backs off with clanging snorts and sweeps the cross all the way around itself, up to 3.6 blocks far. Then it leaps on the weakest one and does not let go until that one is dead.

**Shields make it angry.** After three blocked throws it snorts and attacks without a pause, and never goes back to waiting in that fight.

**A blaze commands.** It strikes two rods together, and the sound flies to all monsters within 24 blocks. A bronze flame burns above those that heard it. They go for the target of the blaze and cannot hurt each other: arrows and explosions of the others only make the flame flash white. The blaze itself stays far away from you and a little higher up.

**The dead fill the ranks.** With fewer than 10 monsters it tolls like a bell and sends out a rod for each one that is missing. A skeleton rises where a rod lands, every second one with a sword and a shield. The rod only returns when its skeleton is gone, so a blaze with a large army has few rods left. Without the blaze they all crumble. They drop nothing.

**Flickers under its command fight together.** They walk toward you side by side with their crosses in front, and leap on the same weak target at the same moment.

**A tame blaze scares monsters away** with the same sound. They run for 4 to 6 seconds, but about one in seven does not care. Its rods raise bone blazes that fight for you: 12 health, the skull of a skeleton, and rods of charred bone. Each fires a blue fire charge every 3 seconds, for 1 damage and 4 seconds of fire. With [Soul Fire'd](https://www.curseforge.com/minecraft/mc-mods/soul-fire-d) that is real soul fire. They crumble 5 seconds after the fight.

### Brass

![A brass Flicker sways its rods like a chime, the harp of a blaze gives a note to each of its friends, a blaze hums, and both of them nod to a jukebox](docs/brass.png)

**A Flicker has three instruments** and does no damage by itself. It moves in short series of hops.

- **Chime:** its head circles between its rods and makes them sway. Three random friends within 14 blocks get Speed and Regeneration II for 8 seconds.
- **Flute:** its upper rods pop up one after the other. One friend gets Strength II for 8 seconds.
- **Whistle:** its head pops up. Enemies within 10 blocks get Wither for 8 seconds or, the next time, Blindness for 4 seconds. Monsters always get Wither, as they do not mind the dark.

**With no friends around it runs,** and whistles all the way.

**The bell of a blaze is an alarm.** Its upper rods fly out and clang against its head. Monsters within 48 blocks that have nobody to attack yet go for its target, those that do stay with theirs, and all of them get Speed II, Haste and Regeneration II for 10 seconds.

**Its harp protects.** Up to six friends within 20 blocks get a golden note that floats above their heads for a minute. It stops the next hit completely, and breaks like a string. Only a hit by somebody uses it up, or an explosion, but not a fall or fire.

**Its hum is for one alone.** All of its rods stand still and shake. As long as it hums, for up to 8 seconds, its target has Slowness IV, Blindness and Wither. Hit it, get out of its sight, or get 21 blocks away, and it is over.

**The undead** get Poison II instead of Regeneration, and this one time it heals them.

**Both love music.** They nod to the beat of any jukebox within 24 blocks, and a blaze sings along in the voice of a tin can. That works with the discs of every mod, as it sings whatever the jukebox plays. Up to three of them sing at once.

### Constantan

![A constantan Flicker pushes a husk into a wall and lies on the ground without its cube, a blaze walls in a husk and bashes it, and hides behind its own walls](docs/constantan.png)

**A Flicker lives in a cube of force.** Friends walk right through it. For everyone else it is solid, and it takes their blows and shots. It breaks after 20 damage, but fire and lightning do nothing to it.

**It pushes.** It only moves along straight lines, like the bullet of a shulker: north, south, east, west, up or down, and turns on the spot. Steps and walls do not stop it, it just goes up. When it squeezes its rods together, it is about to shoot toward you, and it picks a side from which there is a wall, a cliff or lava behind you. It pushes you right into the blocks, holds you there for up to 3 seconds, and backs off. The push itself does no damage.

**In the open it comes from above.** With nothing around to push you into, it rises above you and presses you straight down into the ground.

**Break the cube,** and the Flicker drops to the ground for 2 seconds. Then it slowly rises, shakes its head, and squeezes until its fire is lit again. All of that takes 6 seconds, and then the cube is back.

**A blaze walls you in.** The first wall, 3 by 3 blocks, comes between you and itself, and the others around you and on top. Each takes a short squeeze. Friends walk through them, too. A wall breaks after 10 damage, and again fire and lightning do nothing.

**Then the walls close in** until they fit you like a box, and jerk you up and down six times. If there is a low ceiling, you hit your head on that as well. Breaking any of the walls sets you free, at any time. Bosses, Wardens and those that are too big are only held for 3 seconds.

**Badly hurt, it hides** behind its own walls, or closes the tunnel between you with a single one if that is narrow enough. It regains 1 health every 1.5 seconds and comes out again at 70%.

### Invar

![An invar Flicker carves a rune into the ground and one into a wall, looks a copper Flicker up and down and gets a copper rod, an invar blaze has forgelings in its orbit, and pulls bars out of lava around a forgeling](docs/invar.png)

**A Flicker carves runes** when it has nothing to do. It touches the tips of its lower rods together and burns a sign into the middle of a block with a thin ray, on the floor or up on a wall. It needs full blocks for that, and it stops if `mobGriefing` is off. Otherwise it never stops: given time, it covers every floor and wall that it can get to, up to 12 blocks high. You can break them, but you never get one.

**Runes curse enemies.** Whoever touches one that was not carved by a friend makes it glow and burst, and gets a random bad effect for 8 seconds. Runes of wild Flickers hit players, pets and golems. Those of your own hit monsters, and players that you may fight. Which effects there are is up to the tag `the_brine:rune_effects`.

**Others charge its runes.** When Flickers and blazes of other metals come by a rune of their own side, each has its own way to fill it. The rune then glows in the color of their metal and does something else:

| | A rune that it has charged |
|---|---|
| **Lead** | Makes you so heavy that you barely get off the ground, for 5 seconds. |
| **Platinum** | A pillar of light burns whoever stands in it. |
| **Gold** | Sends gold motes to up to five friends of whoever carved it. |
| **Iron** | A burst of fire. |
| **Dawnstone** | An explosion that breaks no blocks. |
| **Silver** | A silver spike shoots up out of the ground and takes 20% of your maximum health, or 5 from bosses. |
| **Copper** | Launches you straight up. |
| **Tin** | A shriek. Everyone within 11 blocks gets Weakness for 10 seconds. |
| **Zinc** | Swats you away. |
| **Aluminum** | A whirlwind picks you up. |
| **Electrum** | Lightning that jumps on to up to five others. |
| **Nickel** | Pulls everyone within 7 blocks to it for 3.5 seconds. |
| **Bronze** | A bell. Up to eight monsters within 28 blocks come for you, or the pets of whoever owns the rune. |
| **Brass** | A whistle. Everyone within 9 blocks gets Wither for 7 seconds. |
| **Constantan** | Walls of force shut you in for 5.5 seconds, unless you break one. |
| **Invar** | Two curses at once. Only the blaze does that. |
| **Mithril** | Takes away all of your good effects. |
| **Uranium** | A flash that leaves you blind and deaf for a while. |

**It copies others.** It walks up to a Flicker or blaze of another metal, looks it up and down, and holds one of its own rods in front of its eyes until that shakes and turns into the other metal. From then on it can do a weaker version of what that one does: one rod whirls instead of two, one barrel shoots, the wall of force is small and does not last. It learns each metal once, and has eight rods for that. Without anything to copy it spits sparks from close by, but would rather stay away.

**A blaze makes forgelings.** With no lava around, it goes down, closes its rods to a cage, and heats that up for 10 seconds until there is a white-hot cube in it. A new forgeling has 6 health. It cools down within a minute, and then has 12. A blaze has up to six of them. They roll after it, swim in lava and molten metal, and nothing hot can hurt them.

**Iron ones help.** Iron Flickers and blazes nearby gather around it and fan its fire. Each of them halves the time, up to three at once. With at least two, it makes one forgeling after the other until it has all six.

**In a fight** it lifts three of them into its orbit. Forgelings turn their eye to the enemy and shoot a thin blast of fire, 2 damage up to 9 blocks away, which kicks them back head over heels. Without any left, the blaze hides in lava or molten metal and makes new ones, or spits sparks. Kill it, and its forgelings lose their fire and come rolling at you.

**Nickel blazes** can lift forgelings of their own side as well, up to three that the invar blaze does not need.

**It makes Flickers.** Near lava or molten metal, it sends a forgeling into the pool, hovers above it, and pulls eight molten bars out with its rods. The forgeling sinks, and rises again as the Flicker of that metal, or as a plain one from lava. It belongs to whoever owns the blaze. Hit the blaze before that, and the bars fall, and the forgeling comes for you. With four Flickers around a pool, it stops.

**It forges weapons for nickel blazes.** With a nickel blaze of its own side and a pool of molten metal nearby, it slowly pulls a sword or an axe out of it, all of that metal, and the nickel blaze takes it. Lava will not do. There is one of each kind for all 18 metals, such as the Blaze-Forged Copper Axe, as good as iron and twice as durable. A nickel blaze keeps up to four of them, throws them at you, and drops them when it dies. There is no recipe for them.

### Mithril

![A mithril Flicker parries a sword and stabs back, an axe breaks its guard, a mithril blaze leaves images on its way around a husk, the images fly at it as sparks, and the blaze holds it up on its lance](docs/mithril.png)

**They parry everything.** Blows from all sides and shots bounce off, and do no damage. Fire, magic and explosions cannot be parried. A weapon that breaks shields, such as an axe, breaks their guard: it does its damage with a loud clang, and until the ringing is over after 5 seconds, everything else hurts them as well.

**A Flicker fences** from up close. Whoever hits it gets stabbed back in the same moment, for its full 4 damage. It also strikes first, but only at your side or your back: as soon as you look 90 degrees or more away from it, it stabs. So it keeps dashing sideways around you. Keep facing it, and it only answers your blows. Mobs cannot turn that fast, so it stabs them right after a dash.

**A blaze sweeps around you** once or twice, and leaves images of itself along the way. After a second or so each of them folds up into a spark that flies at you on a crooked path. A spark does only 2 damage, but takes away all of your good effects. A shield stops it, and those that can hit shots away can do that with sparks, too.

**Then it is on guard.** It hovers in front of you for up to 7 seconds and waits for your blow. Strike it, and it parries, runs you through with a lance of five rods for 9 damage, and lifts you off the ground. You cannot get down. It flashes white and sends a pulse through the lance every 0.7 seconds, the first for 1 damage, the next for 2, and so on. Hit it for 10 damage in total, and it flashes, jumps back and lets go of you. While it holds somebody it cannot parry, but these hits do not cost it any health. A shield stops the lance, and big mobs and bosses only take the damage.

**Your own blaze looks after you.** Every now and then it flicks a spark at you, sooner if you need it, that takes away all bad effects and does no damage.

### Uranium

![A uranium Flicker taps its rods together, a cube of radiation spreads over a husk, a uranium blaze fires its beam and loses its rods, points them at its white head, and blows up in a mushroom cloud](docs/uranium.png)

**Everyone is afraid of them.** Mobs run from uranium Flickers and blazes, monsters and animals alike. Only bosses, invar Flickers, the natives of the Toxic Caves, and pets that were told to stay do not.

**A Flicker taps** as soon as it has an enemy within about 8 blocks. Two of its rods lie flat below its head, draw apart, and strike each other with a loud chirp and a blue flash. Out of that grows a cube of radiation that turns green and reaches 10 blocks far.

- It hits everyone once, also behind walls and shields: 2.5 damage that armor does not stop, and a small push. **That includes you and your pets**, even if the Flicker is yours. Only uranium ones are immune.
- Without Alex's Caves there is a chance of 35% to be poisoned for 5 seconds.
- **The less health it has left, the faster it taps.** Its beat speeds up with every bit of damage, up to 1.6 times. On top of that, two more rods join in for every quarter of its health that is gone, each pair to a beat of its own. When all eight tap, they hang below its head in a row. In all, one that is almost dead sends out about seven times as many waves as an unhurt one.

**A blaze looms.** It rises two blocks into the air and comes for you while the light in it grows for 2.5 seconds. From up to 13 blocks away it fires a white beam, a narrow cone that is almost as wide as you where it hits. It does 30 damage, less with armor, and turns your screen white. Whoever dies from that is gone in a puff of black smoke, and a stain on the ground is all that is left. Break the stain for a piece of coal.

- **A shield stops the beam**, and breaks for good. You cannot raise another one for 5 seconds.
- **Then it is your turn.** The beam throws all of its rods away. They come back in painful little jerks, and it can do nothing until it has them all.

**It melts down** when it has less than 30% of its health left. It flies up out of reach, its rods point at its head from all sides and close in, and its head flashes white. After 8.5 seconds it explodes and leaves a crater about 25 blocks wide. Kill it before that, and nothing happens. **A tame one does the same**, so keep an eye on its health. With `mobGriefing` off, no blocks break.

**With [Alex's Caves](https://www.curseforge.com/minecraft/mc-mods/alexs-caves)** they irradiate you instead of poisoning you, a hazmat suit keeps the radiation out, a quarter with each piece, the meltdown sets off nuclear sirens, and the explosion is the one of its Nucleeper, with its mushroom cloud and its ring of fire.

Do you get a headache from flashing lights? Turn on "Hide Lightning Flashes" in the accessibility settings, and these flashes are a lot weaker.

### Drops

If any mod adds a rod of their metal, they drop that instead of Flickering Rods and blaze rods. They go by the common tag `c:rods/<metal>`, such as `c:rods/nickel`, so it does not matter which mod it is. If several mods have one, it is always the first one in the tag. Without any, they drop their usual rods.

For example, [Create Vintage](https://modrinth.com/mod/create-vintage-unofficial-port) has rods of lead, silver, tin, zinc, nickel, bronze, constantan, invar and uranium, and [Create Crafts & Additions](https://modrinth.com/mod/createaddition) has those of iron, gold, copper, electrum and brass.

Data packs can use the same kind of drop: the loot table entry `the_brine:first_of_tag` gives the first item of the tag in `name`, and lets the next entry of a `minecraft:alternatives` have its turn if the tag is empty.

## Settings

In `config/the_brine-common.toml`, or in the game under Mods:

| | Default | |
|---|---|---|
| `wanderingRarity` | 200 | Only one in this many attempts to spawn a wandering Brine succeeds. Higher is rarer. With 200, one spawns within 128 blocks of a player in the ocean about every 6 minutes. |
| `flickerCaveRarity` | 400 | The same for Flickers in lava underground. With 400, one spawns within 48 blocks of a player deep down, where there is the most lava, about every 7 minutes. |
| `flickerSurfaceRarity` | 10 | The same for Flickers in lava pools under the open sky. With 10, a pool near a player gets one about every 7 minutes. |
| `sparklingRarity` | 2500 | Every fire has a chance of one in this many, about every 2 seconds, that a sparkling jumps out of it, or a soul sparkling out of soul fire. With 2500, that is one in 80 minutes for a single fire that keeps burning, and none within 24 blocks of another one. |
| `scorchlingRarity` | 1000 | The same as for Brines, for scorchlings underground. With 1000, one spawns within 48 blocks of a player deep down about every 8 minutes. |
| `guardingChance` | 0.15 | The chance that a newly generated ocean ruin has a guard. |
| `flickersInTrialSpawners` | false | Whether metal Flickers and blazes turn up in [trial spawners](#in-trial-chambers). |
| `trialSpawnerChance` | 0.25 | The share of trial spawners that does that. |
| `trialFlickers` | 5 | How many Flickers one player has to beat there. Every other player adds 2. |
| `trialBlazes` | 2 | The same for blazes with a bad omen. Every other player adds 1. |
| `pylonFuel` | 5 | How many mB a fueled Blaze Pylon takes every 5 seconds. Use 8 if the ingots of your pack are 144 mB. |
| `leadGyroscope` | 900 | How hard a lead pylon on **Always attack** holds a sub-level of Sable with a signal of 15. It turns it twice as hard. The heavier and wider the ship, the more it takes. 0 turns both off. |
| `leadGyroscopeFueled` | 2700 | The same for one with fuel. |
| `ironPrismThrust` | 300 | How hard the jet of an iron blaze in a [Blaze Prism](#blaze-prism) pushes a sub-level of Sable, in pN. With 1 pN, a block of 1 kpg gets 1 m/s faster every second. |
| `ironPrismThrustFueled` | 600 | The same for one with fuel. |
| `ironPrismBurst` | 6000 | The blow after 20 seconds of waiting, in pN for one second. |
| `electrumPrismCooldown` | 0.1 | For how many seconds a fueled electrum one rests after it has taken a sub-level along, for each kpg of that. |
| `mithrilPrismCooldown` | 0.05 | The same after a dash of a mithril one. |
| `nickelPrismForce` | 2000 | How hard a nickel one keeps its distance to the anchor at most, in pN. |
| `nickelPrismForceFueled` | 10000 | The same for one with fuel. |
| `aluminumPrismPowder` | 200 | For how many ticks one blaze powder keeps the wind of an aluminum one hot. |
| `blazeTetherStress` | 0.25 | How much more stress a [Blaze Tether](#blaze-tether) or a [Blaze Seeker](#blaze-seeker) puts on whatever turns it for each kpg that it carries, in SU per rpm. |

With a data pack you can change these tags:

- `#the_brine:spawns_brines` (biomes): where Brines wander.
- `#the_brine:spawns_flickers` (biomes): where Flickers live, if there is natural lava. Biomes of any dimension can be added or left out.
- `#the_brine:spawns_scorchlings` (biomes): where scorchlings live, on natural stone and well below the surface.
- `#the_brine:guarded_ruins` (structures): what Brines guard.
- `#the_brine:ocean_monuments` (structures): where a Brine keeps helping you. Monuments from YUNG's Better Ocean Monuments are included.
- `#the_brine:magnetic_items` and `#the_brine:magnetic_blocks`: what nickel blazes pull to themselves. These are the lists of Alex's Caves, and whatever is added to the ones of that mod, `#alexscaves:ferromagnetic_items` and `#alexscaves:ferromagnetic_blocks`, counts as well.
- `#the_brine:tames_at_once` (items): what tames any wild Flicker or blaze at once, in creative mode only. The creative blaze cake of Create is in it.
- `#the_brine:blaze_hats` (items): what your blazes put on besides helmets. The head slot of Curios is in it.
- `#the_brine:keeps_blazes_warm` (items): what keeps the cold away from whoever wears it, which is all leather armor.
- `#the_brine:trial_flickers` and `#the_brine:trial_blazes` (entity types): who turns up in trial spawners.
- `#the_brine:cannot_be_commanded` (entity types): who does not listen to bronze and brass blazes. Bosses are in it, and Wardens and Elder Guardians.
- `#the_brine:not_afraid_of_radiation` and `#the_brine:immune_to_radiation` (entity types): who does not run from uranium ones, and whom their waves do not hurt. The mobs in `#alexscaves:resists_radiation` are in both.
- `#the_brine:keeps_radiation_out` (items): armor against those waves. Each piece keeps off a quarter.
- `#the_brine:survives_meltdowns` (blocks): what a meltdown does not destroy, such as obsidian, and everything in `#alexscaves:nuke_proof`. Alex's Caves only goes by its own tag.

To change what they drop, override the files in `data/the_brine/loot_table/entities`.

## For other mods

Everything that a redstone signal tunes in these blocks implements `io.github.ashrielv.thebrine.api.Tunable`:

```java
Tunable arc = Tunable.at(level, pos, ResourceLocation.parse("the_brine:foolglass_arc"));
if (arc != null) {
    arc.set(40);      // as at the panel
    arc.force(7);     // as if the redstone signal was 7, until release()
    double now = arc.value();
}
```

`Tunable.at(level, pos)` lists all that a block has: the arc of a foolglass, the projectile velocity of a soul one (`the_brine:foolglass_velocity`), the four side arcs of a tether, the strength and the distance of a prism, the wall of a constantan prism, the wind of aluminum, the gyroscope of lead, the bubble of a Bubble Core, and the plain signals into pylons and prisms.

There are a few more interfaces in the same package, each with a static `at(level, pos)`:

| Block | Interface | Set or read |
|---|---|---|
| Flickering Link | `TargetLink` | which ships to spare, or the only one to go after, the kind of target, the filter, and whether the tether fires or only aims |
| Blaze Tether and Blaze Seeker | `ShipHolder` | take hold, let go, and which ship it holds |
| Blaze Tether | `Turret` | where it points, and a place to point at instead of its own targets |
| Blaze Pylon | `Tunable`, `the_brine:pylon_signal` | the strength of its signal |
| Blaze Prism | `Prism` | the signal on, off and how strong, from which side for nickel, and whether it is ready or fully charged, for example with silver or uranium |
| Iron prism | `Prism.setHeldBack` | wait without building up a blow |
| Copper prism | `Prism.fire`, `Prism.fetched` | fetch or not, and which fluid it holds and how much |
| Sparkling Foolglass | `ArcGlass` | its arc in degrees, no matter what the panel and redstone say |
| Soul Sparkling Foolglass | `SpeedGlass` | the same for its projectile velocity in blocks per second |

## Building

`./gradlew build` writes the jar to `build/libs`. `./gradlew runBehaviorTests runLandTests runOceanTests runRarityTests runFlickerTests runLavarityTests runMetalTests runMetalmoreTests runFluidsTests runPetsTests runCopperTests runTinTests runZincTests runAluminumTests runElectrumTests runNickelTests runBronzeTests runBrassTests runConstantanTests runInvarTests runMithrilTests runUraniumTests runPylonsTests` checks behavior, world generation and spawning on test servers. `./gradlew runAlexscavesTests` checks the game with Alex's Caves, once that mod and Citadel are in `run/alexscaves-tests/mods`, and `./gradlew runSurvivalTests` the one with Legendary Survival Overhaul in `run/survival-tests/mods`. `./gradlew runEmbersTests` needs Embers Re-Ignited, Create, Create Vintage, Create Crafts & Additions, and Soul Fire'd with Prometheus and Cobweb in `run/embers-tests/mods`, `./gradlew runCreateTests` Create, Embers Re-Ignited and Sable in `run/create-tests/mods`, `./gradlew runBastionTests` the same three, Create Big Cannons and Ritchie's Projectile Library in `run/bastion-tests/mods`, `./gradlew runPlatingTests` the same five in `run/plating-tests/mods`, with or without Copycats+, `./gradlew runMasonTests` the same five in `run/mason-tests/mods`, `./gradlew runReactorTests` the first three, Create Connected and Legendary Survival Overhaul in `run/reactor-tests/mods`, `./gradlew runHearthTests` the first three, Castbound, More Burners with its addon for Embers, and Create Crafts & Additions in `run/hearth-tests/mods`, `./gradlew runGolemTests` Create, Embers Re-Ignited, Sable, Modular Golems and L2 Library in `run/golem-tests/mods`, with or without Sable: Pathfinder, and `./gradlew runBeyondTests` The Beyond in `run/beyond-tests/mods`. `./gradlew runShots`, `runFlickerShots` and `runMetalShots` take screenshots in a real client. `art` has the scripts that made the animations, the textures and sounds of the Flicker, the textures of the metal ones, the pile and the bonk of the copper ones, and the sounds of the other metal ones.

## Credits and license

- Model, textures, sounds and the two idle animations of the Brine: JustaKiwii, from Kiwi's Elementals.
- Combat, water bolt, wave and bubble, with their textures and sounds: AlexModGuy, from Alex's Caves. The ported files say so at the top.
- The lists of what is magnetic, and the tethers after the ones of its Galena Gauntlet: AlexModGuy, from Alex's Caves.
- Embers: from [Dry Twigs](https://github.com/AshrielV/dry-twigs) by AshrielV, with their sounds.
- The molten metals, and the shots, rays and fireballs of the dawnstone ones: from Embers Re-Ignited (MIT). The mod uses them if it is installed and does not contain any of it.
- The soul fire of the bone blazes: from Soul Fire'd by Crystal Nest. The mod uses it if it is installed and does not contain any of it.
- The blood: from Cruor by raiiiden. The mod only adds its own colors and the glow if it is installed, and does not contain any of it.
- How a ship goes into a bubble and comes back: after [Sable in Bottle](https://modrinth.com/mod/sable-in-bottle) by Clownfish170 ([MIT](licenses/sable_in_bottle.txt)).
- How the silver pylon hides a sub-level: from the Aero Cloaking Core by Fireboy ([MIT](licenses/aerocloakingcore.txt)).
- How the lightning of the electrum ones wanders: from [Kismet Lite](https://github.com/AshrielV/kismet-lite), and before that from Kismet by Scouter456 and Crydigo ([MIT](licenses/kismet.txt)).
- Sounds of the Flicker: made from two CC0 recordings, [Fire Staff Sound Effects](https://opengameart.org/content/fire-staff-sound-effects) by LEGIT Audio and [Torch 3](https://freesound.org/s/848457) by lfyaudio.
- Bonk of the copper rods: made from a CC0 [recording](https://freesound.org/s/466202) by Harrisando.
- Tin rods: made from two CC0 recordings, [one](https://freesound.org/s/489767) by nickronk123 for the rolling and [one](https://freesound.org/s/874532) by BenParamoreAudio for falling apart. The shriek of the tin blaze is made from scratch.
- Zinc: made from four CC0 recordings. [A horse](https://freesound.org/s/479792) by craigsmith and [a pan](https://freesound.org/s/568786) by tomwilkinson for the snort, [two pipes](https://freesound.org/s/271170) by Zott820 for batting, and [a gate](https://freesound.org/s/571419) by FartMuffin for the cage.
- Aluminum: made from four CC0 recordings. [A whirled tube](https://freesound.org/s/577327) by TRP for the take-off, [a stick](https://freesound.org/s/802461) by Sadiquecat for the dive, and [a pipe](https://freesound.org/s/327512) by DavidFrbr and [another stick](https://freesound.org/s/802449) by Sadiquecat for the pass.
- Electrum: made from three CC0 recordings. [A high voltage discharge](https://freesound.org/s/403252) by The_Chemical_Workshop for the lightning, [a blip](https://freesound.org/s/135513) by MichellePamelaLyons for vanishing, and [creaking metal](https://freesound.org/s/119468) by ingudios for the rods.
- Nickel: made from four CC0 recordings. [A shine](https://freesound.org/s/641389) by WhiteFire43 for the ping, [a magnetic field](https://freesound.org/s/743979) by emadb for the tethers, [a machine](https://freesound.org/s/701702) by StavSounds for the ring, and [a railgun](https://freesound.org/s/881261) by Qvantor for the throw.
- Bronze: made from six CC0 recordings. [A shield](https://freesound.org/s/370203) by nekoninja for the parry, and with [a horse](https://freesound.org/s/479792) by craigsmith for the snort, [iron rods](https://freesound.org/s/371353) by Mrthenoronha for the call, [a temple bell](https://freesound.org/s/668647) by tec_studio for the deep one, and [a guiro](https://freesound.org/s/517614) by SamuelGremaud and [a monster](https://freesound.org/s/132864) by ecfike for the bone blazes.
- Brass: made from three CC0 recordings. [A triangle](https://freesound.org/s/349504) by cabled_mess for the chime, [a harp](https://freesound.org/s/347626) by tarane468, and [a guitar string](https://freesound.org/s/677237) by mealticketalex for the note that breaks. The flute, the whistle, the alarm, the hum and the singing voice are made from scratch.
- Constantan: made from five CC0 recordings. [A force field that lands](https://freesound.org/s/584173) by unfa for the walls, [a force field](https://freesound.org/s/702771) by LilMati and [a whoosh](https://freesound.org/s/683101) by florianreichelt for the rush, [a power down](https://freesound.org/s/577960) by colorsCrimsonTears for the fire that goes out, and [a drain](https://freesound.org/s/742835) by qubodup for the walls that close in. The rest is made from scratch.
- Invar: made from nine CC0 recordings. [An engraver](https://freesound.org/s/432286) by vintprox for the ray, [a magic circle](https://freesound.org/s/432287) by Ari_Glitch for the runes, [a robot](https://freesound.org/s/375943) by Glitchedtones for the rod that changes, [bellows](https://freesound.org/s/368498) by lensson for the fire, [steam](https://freesound.org/s/90143) by pengo_au for new forgelings, [fire](https://freesound.org/s/530355) by danielpodlovics for their shots, [lava](https://freesound.org/s/385166) by eyoudell and [a sword](https://freesound.org/s/467291) by XfiXy8 for the bars, and [a wing](https://freesound.org/s/561009) by TurboFool for the iron fans. The rolling is made from scratch.
- Mithril: made from six CC0 recordings. [A sword](https://freesound.org/s/439538) by ethanchase7744 for the parry, [a dash](https://freesound.org/s/688551) by d4nhardt, [magic missiles](https://freesound.org/s/249817) by spookymodem for the sparks, [chimes](https://freesound.org/s/789596) by 13712885766 for the effects that are washed away, [an impact](https://freesound.org/s/547042) by CogFireStudios for the lance, and [a shock wave](https://freesound.org/s/814053) by qubodup for the pulses and the flash. The jab, the ringing of the broken guard and the sound of its return are made from scratch.
- Uranium: made from five CC0 recordings. [A pickaxe](https://freesound.org/s/760567) by NoisyRedFox for the taps, [dark energy](https://freesound.org/s/886827) by Qvantor for the growing light and the meltdown, [a particle cannon](https://freesound.org/s/404851) by zombiefish17 for the beam, [cracking bones](https://freesound.org/s/621977) by rydra_wong for the rods, and [an explosion](https://freesound.org/s/741174) by qubodup. The puff of smoke is made from scratch.
- Teamwork: made from four CC0 recordings. [A muted trumpet](https://freesound.org/s/374142) by sgossner for the copper ones, [a singing saw](https://freesound.org/s/846421) by NikoletB for the trance, and [a blade](https://freesound.org/s/320521) by a user who is gone and [steam](https://freesound.org/s/365071) by sniperous for a new weapon. The ringing in the ears is made from scratch.
- Pylons: made from two CC0 recordings. [Cracking ice](https://freesound.org/s/262635) by j_p_higgins for the char, and [a sad robot](https://freesound.org/s/521775) by Jerimee for the cry of the invar blaze.
- Blaze Prism: made from 16 CC0 recordings. [Sliding metal](https://freesound.org/s/323369) by WasabiWielder and [a gate](https://freesound.org/s/571419) by FartMuffin for the rods of lead, [freezing ice](https://freesound.org/s/452645) by kyles for the spear of silver, [bubbles](https://freesound.org/s/852478) by KolbyRFX and [more bubbles](https://freesound.org/s/478653) by xUMR for the fluids of copper, [sparks](https://freesound.org/s/871766) by harrisonlace and [an explosion](https://freesound.org/s/741174) by qubodup for the ships of electrum, [a flame](https://freesound.org/s/581078) by magnuswaker and [a flamethrower](https://freesound.org/s/867029) by raphavpires for the beam of dawnstone, [a ray](https://freesound.org/s/584191) by unfa for the laser of platinum, [magnets](https://freesound.org/s/803547) by TuneSeeker for the anchor of nickel, [a Geiger counter](https://freesound.org/s/555934) by cookies+policy for uranium, [a burst of flame](https://freesound.org/s/592572) by magnuswaker and [rattling bones](https://freesound.org/s/202102) by spookymodem for the bell of bronze, and [another explosion](https://freesound.org/s/259300) by unfa and [hissing metal](https://freesound.org/s/50620) by vibe_crc for the blow of iron. The pull of zinc, the bolt of electrum, the magnet of nickel, the flash of uranium and the music box of brass are made from scratch.
- Foolglass, helm and bubbles: made from 15 CC0 recordings. [A glass jar](https://freesound.org/s/767043) by ThabzMalik for how the enchanted bubble tumbles, [a balloon](https://freesound.org/s/878410) by debbicar and [swirling water](https://freesound.org/s/193755) by Jaturo for how it bounces, for the start of the core and for the brine that it catches, [a champagne cork](https://freesound.org/s/392624) by KenRT, [a bottle](https://freesound.org/s/553954) by isbeorn and [bursting bubbles](https://freesound.org/s/683100) by florianreichelt for how it closes and bursts, [a drop](https://freesound.org/s/348022) by LilMati for the tuning of the bubble pylon, [a crank](https://freesound.org/s/138260) by genel, [another one](https://freesound.org/s/214851) by kikuchiyo and [a burst of flame](https://freesound.org/s/592572) by magnuswaker for the helm, [a gate](https://freesound.org/s/571419) by FartMuffin and [a chain](https://freesound.org/s/162156) by Mediapaja2009 for its cage, and [a swoosh](https://freesound.org/s/445963) by Breviceps, [a cork](https://freesound.org/s/335358) by Andre_Desartistes and [glass](https://freesound.org/s/171939) by qubodup for the foolglass. The happy and the sad brine are made from its own voice, and the rest from scratch.
- The whirl of lead, and the buzz of the aluminum blaze and of a strained nickel link: made from two CC0 recordings. [A bullroarer](https://freesound.org/s/269049) by tubbers, and [a bumblebee](https://freesound.org/s/466795) by Breviceps.

[GPL-3.0](LICENSE), like both of those mods.
