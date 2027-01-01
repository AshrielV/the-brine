# Changelog

## 1.8.4

- **A Soul Sparkling Foolglass aims ahead of moving targets.** Its panel sets the projectile velocity of your weapon in blocks per second instead of an arc, and redstone from below turns that down. Other mods can set it, too.
- **Put both kinds of foolglass next to each other**, and a Flickering Link on either of them uses the arc of one and the velocity of the other.
- **The signal into a platinum prism sets how wide its tunnel is**, from a single block up to all of it. It may also change while it digs.
- Turrets lead fast targets better. They used to shoot a little behind those that fly away, and a little ahead of those that come closer.
- The rods of a Soul Sparkling Foolglass go the other way round.
- A Flickering Helm has no rods as long as there is no Flicker in it.

## 1.8.3

- **Much better frame rates around prisms**, above all those that feed a Blaze Combinerator. In a hall with 24 of them, a picture takes less than half the time that it did.
- **Soul sparklings** jump out of soul fire now and then. Their attack sets you on soul fire, which is the real one with [Soul Fire'd](https://modrinth.com/mod/soul-fire-d), and on soul sand and soul soil they leave soul fire behind.
- A Sparkling Foolglass can catch them, too, and is a **Soul Sparkling Foolglass** then: its glass, its light and the rods around it turn blue.
- Sparklings can set fire to soul sand now. They used to miss it, as it is not quite a whole block.
- **All distances now grow with a Blaze Combinerator**, N times as far with N blazes. Iron, tin, platinum, aluminum and dawnstone prisms used to grow more slowly, and copper, constantan and invar ones, the shots of lead and silver, and what most tethers aim at did not reach any further at all.
- The spear of a silver prism gets less out of every further blaze: each adds half as much damage as the one before it, also against bosses.
- **Wax your copper Flickers and blazes** with a honeycomb, and they stay just as green as they are. An axe scrapes the wax off, or the green if there is no wax.
- **The strength of an iron prism depends on its redstone signal.** A weaker one makes the jet shorter, and it burns and pushes less. A signal of 15 is as strong as before.
- The panels of aluminum, mithril, nickel and zinc prisms show the distances that they really have through a combinerator. Nickel and zinc ones can hold things that much further away.
- **Teleports and dashes get as far as they should.** They used to stop where the world was no longer loaded, so that a combinerator often made no difference. Now they load what is ahead of them first, which may take a few seconds on a long way.
- Teleports and dashes take along whatever is riveted or otherwise fixed to a sub-level, for example with Simulated Rivets, instead of leaving it behind.
- Players and mobs on seats come along on teleports and dashes instead of being left behind.
- No rods circle around a prism while it is encased. Only what has flown off, like the anchor of a nickel blaze, is still there to see.
- Platinum prisms no longer look at all of their tunnel again after each block that they break.

## 1.8.2

- **New way into a Blaze Combinerator.** A prism has to point directly into a side now. Hoods are only linked to that prism, and no longer to the combinerator. Each side takes the power of one pylon from a prism, and goggles say if there are more behind it. Combinerators from 1.8.1 have to be connected again.
- **Coiled Network Pipes** chain combinerators together. They lead from the output of one into a side of the next one, with all of its power, and connect to nothing else. Only the last combinerator needs a link, and Caged Network Pipes lead from there to the prism. Two outputs in the same coiled pipes explode as soon as one of them is active.
- Nothing sticks out of a prism that points into a combinerator: no spears, shots, beams or open crowns. Instead of the head of the blaze, its glass is full of light, so the only head is the one in the last prism.
- Caged and Coiled Network Pipes can be put into casings of Create, like fluid pipes.
- The Tether Link is called Flickering Link now. Using it in the air makes it forget what it is tuned to.
- Fixed the sounds of charging silver and lead prisms piling up and going on after the prism has stopped. They play faster when several pylons make the prism faster, and so does the ticking of uranium.
- Fixed the walls of constantan prisms behind a Blaze Hood, which were there to see but did not stop anything.
- Fixed the sides of a Blaze Hood folding down the wrong way on pylons that face east or west. They always open where the cage below does now.
- The sleeve that slides down over a blaze below a prism or a hood is made of layered metal shingles now, like the sides of a hood.
- The Blaze Combinerator has a new look: windows with the beacon behind them, a crystal at its output, and no brass. It is as bright as a beacon, and its outline matches its shape.
- Descriptions of items are shorter, and only highlight the words that matter.
- Long lines in what goggles say about hoods, combinerators, prisms, pylons, tethers and Flickering Links are wrapped now instead of running across the screen.

## 1.8.1

- **Blaze Combinerator.** Lead up to four Caged Network Pipes into its sides and one from its top to a prism. All blazes of the same kind that come in become a single one that is that much stronger: larger shots and fields, longer teleports and dashes, a stronger pulse, more room in the prism of an invar blaze, and so on for every power. It does not recharge any faster than a single one. Combinerators can lead into each other. A prism belongs either to a combinerator or directly to a network of hoods, so nothing gets larger and faster at once.
- Several invar blazes in a network now etch that many times as fast.
- When the sides of a Blaze Hood fold down, a curved bellows of metal shingles now unfolds between them and the hood.
- **Every blaze in a network needs its own fuel now.** As soon as one of them burns molten metal, only those that do make the prism faster or stronger.
- Tin prisms with many blazes no longer claim to be ready before their cry is over.
- Fixed prisms behind a Blaze Hood stopping for a moment after the world was loaded. Nickel ones let go of whatever hung on them.
- Fixed gold prisms with Legendary Survival Overhaul: that turns golden hearts into shield hearts, and without fuel the aura gave a whole one every second, up to all 10 of them. Now it is half a heart per second up to 6 hearts, and with fuel as many as that mod allows.
- Fixed two hood networks with Tether Links to the same prism taking it from each other over and over. The one that was linked last keeps it, and the other link says so. If that link is taken down, the other network gets the prism back.

## 1.8.0

- **Blaze Hoods and Caged Network Pipes.** A prism no longer has to sit on its pylon. Put a hood on a pylon and lead a pipe from there to the prism, also through Blaze Tethers and Blaze Seekers. Link the prism to the hood with a Tether Link. Several pylons with the same kind of blaze can share a prism, which then charges and reloads that many times as fast.
- **Cased prisms.** Right-click a prism with a casing of Create, or any other block in its tag `create:casing`, and it is encased. It connects to its other half and to the casings around it. The ports stay open. A wrench takes the casing off.
- A redstone signal into the bottom of a Sparkling Foolglass scales its arc: none without a signal, and all that is set on its panel at 15. **Foolglasses without a signal now aim straight at the target.** A signal into the bottom of the Blaze Tether below it counts as well.
- The distances of mithril, nickel and zinc prisms scale with the signal into their pylon in the same way.
- For other mods: everything that redstone tunes can be read, set and driven through `io.github.ashrielv.thebrine.api.Tunable`. The interfaces next to that do the same for the targets of Tether Links, for what tethers and seekers hold and aim at, and for firing prisms, see the README.

## 1.7.4

Nickel blazes with the guns of Iron's Arms 'n Artifice:

- They hold up to three guns, one on each tether, and neither grab nor throw things meanwhile.
- They need bullets now. Click on your blaze with a stack of them and it circles the blaze, which loads its guns out of that. It also sweeps up bullets from the ground, and lets one of its three guns circle it for as long as it needs the tether.
- With all guns empty and no bullets left they fight as usual.
- The arquebus, the blackpowder revolver and the six shooter need a cowboy hat, the flintlock, the musket and the blunderbuss a tricorne. The clockwork rifle goes with both.
- The item tag `the_brine:gunslinger_hats` has been replaced by `cowboy_hats`, `tricornes`, `cowboy_guns` and `tricorne_guns`.

## 1.7.3

- With [Iron's Arms 'n Artifice](https://modrinth.com/mod/irons-artifice), a nickel blaze that wears a cowboy hat or a tricorne pulls in the guns that lie around, up to seven. They spread out in a fan behind its head, aim at whomever it fights, and fire without ever running out of ammunition. It drops them when it dies or loses the hat.

## 1.7.2

- The Bubble Pylon can take its water out of a tank, a cauldron or any other block right below it that holds fluids: one bucket each time. It does so before it uses up any water around it.
- You can build onto the Enchanted Bubble. It does not pop as long as there is anything on it. Before, the blocks that you tried to place there were lost. A Physics Assembler does not take a sub-level apart that has the bubble on it.
- The Enchanted Bubble is much quieter while nothing happens to it, and makes that sound far less often.
- Fixed: with Create: Deep Seas one could see through the ground inside the bubble of a Bubble Core.
- Fixed: the edges of the Bubble Core and of the cage of the Blaze Pylon flickered next to other blocks.

## 1.7.1

- While you aim Blaze Tethers yourself, at the tether or with a Flickering Helm, middle-click within a second after a shot, and your camera goes along with it. The mouse goes around the shot meanwhile, and your own view stays as it was. The camera stays for a moment at the first block that is hit, then you are back. Any key or click ends it at once, and so does a shot that gets out of your render distance. Beams have nothing to follow.

## 1.7.0

- New: the Sparkling Foolglass, a jar with a sparkling in it. On a Blaze Tether it takes the place of a powered prism, so a tether can aim with any other weapon. The link on it gives its signal as soon as the glass points at a target. The panel around its base sets an arc: so many degrees above the target, up to 80, for weapons whose shots drop. Without Sable or Create it is a bright lamp.
- New: the Flickering Helm, which steers Blaze Tethers from afar. Right-click it with a Tether Link, and put that on the side of a tether where that should aim. An empty hand takes over all of its tethers at once, and they aim at the spot that you look at. The rods around its cage turn with your view. Without Sable or Create its cage rises when somebody comes close.
- New: the Bubble Pylon. It watches over one player and brings them back in a bubble, through walls, if they leave too fast. On a sub-level it does so if they fall off, and slows the ship down until they are back. A trident makes it stricter.
- New, with Sable: the Bubble Core. With a brine, water and a redstone signal it puts a bubble around the whole ship, with breathable air and no water inside, and lifts it if it is sunken. Thick Air and Create: Deep Seas know about it.
- New, with Sable: the Seafarer's Wand. It closes the bubble of a running core until the whole ship is in a single block, the Enchanted Bubble. Nothing breaks that. Another click with the wand brings the ship back.
- Brines like conduits. One that finds an active conduit dances for it, stays, and fights the monsters around it. If somebody breaks the conduit or its frame, it hangs its head and moves on, but holds that against nobody.
- The edge of the area of a mithril pylon shimmers where it meets the ground and other blocks.
- Sparklings do not run from a player who is on fire.
- With Create and JEI, the mysterious conversions show which block needs which mob.
- There are ponder scenes about the Sparkling Foolglass and the Flickering Helm.

## 1.6.10

- There is a lot to ponder about now. Hold W over one of these in your inventory:
  - Blaze Pylon: catching a blaze, redstone, fuel and settings. If there is a lead blaze in it, also how that works as a gyroscope.
  - Blaze Prism: its two signals, where they go, and the input points for items and fluids.
  - Blaze Tether and Blaze Seeker: how to build them step by step, in the order that works best, and how to power them and set them up.
  - Tether Link: how to choose targets with its slots and filters.
  - Flickering Rod: taming Flickers, growing them into blazes and back, taking on metals, and kindles.
- With molten invar, laser crafting also knows the recipes of three more mods:
  - Create: Vintage Improvements: all of its machines. Whatever fluid one of them also makes is lost. The head for a curving press has to be in the glass and wears off. The block that a hammer needs below it has to be in there as well, and lasts. It also upgrades and trims gear like a smithing table, and shakes saplings, sticks and apples out of leaves.
  - Immersive Engineering: the alloy kiln, the arc furnace, the metal press, the bottling machine and the engineer's blueprints. Molds and blueprints have to be in the glass and stay there. The crusher and other machines that only turn one thing into another are not a part of this.
  - Farmer's Delight: the cutting board. The knife, or whatever else a recipe asks for, has to be in the glass and wears off.
- Tin pylons measure how far away their chest really is, also between a sub-level and the world or another sub-level. One on a turret can fill a chest next to the turret now, and knows where its chest is after either of them has become part of a sub-level.
- Nothing can strike down the rods of a tin pylon while it has fuel.
- Several Blaze Tethers on the same sub-level now aim at separate targets. Two of them only go for the same one if there is nothing else that they can turn to, see, and are allowed to aim at. The same goes for those on Blaze Seekers.
- Right-click a Tether Link with a wrench, anywhere but on its slots, to tweak its signal: the ember moves down its antenna step by step, and each of them makes the signal weaker by one, from 15 to 1. Then it starts at the top again. Goggles say how strong it is.
- The large fireballs of an ordinary blaze in a prism go off where they touch something, and no longer almost a block before that. That was too far away for them to break planks.
- The guards of a bronze pylon do not get lost any more. One that had an enemy close to it followed that one no matter how far it went. If it got to where nothing moves, it stayed there for good, and the pylon waited for it instead of raising another one. Now they turn back 20 blocks away from their route, and one that is stuck far away is replaced.
- Two bone blazes that fight each other no longer rise higher and higher.
- The disc of a brass pylon is also good for the bone blazes of its owner: those on patrol, and those that a bronze prism raises.
- The shot of a uranium prism with fuel tears a hole into a sub-level that it hits, even if that is in water or right next to the ground. Water used to keep all of it off.
- If a block on its own platform is between a turret and its target, or in the way of the turret, the Blaze Seeker turns a bit further so that the tether can point past it, or leans over if that is not enough. It used to line up with the target and leave it at that.
- If a seeker does not have enough room to lean over, it leans as far as it can while you aim by hand. Otherwise goggles say that it cannot turn to its target, and no longer that it looks for one.

## 1.6.9

- The chamber of an invar prism has slots now that follow from the recipe: one for each place in the crafting grid, or for each round of an assembly line, with a whole stack in each. Every ingredient has its own, so nothing takes up the room of something else. Eggs, empty buckets and whatever else only stacks to 16 get in 16 at a time per slot, no longer 64.
- Those slots tell others how much they hold. The chamber used to say that there is room for a single item in each, so threshold switches could not tell how full it is.
- Comparators next to a nickel prism tell how much its link has to bear. Small loads get most of the steps: 4 is a twentieth of what it can take, 12 half of it, and 15 all of it.
- If somebody made a ship out of the deck that a turret stands on, that turret sometimes took it for the ship of somebody else, and kept aiming at it.

## 1.6.8

- The panel of the Blaze Seeker does what it was meant for: it locks the seeker, the tether, both or none of them to their own axis. One that is locked still turns around that axis, but no longer leans over. If the seeker is free, it leans over with everything on it when the tether cannot reach its target from there. A tether with another axis than the seeker sets it to "Both locked to their axes". Seekers that you have already built start with that, or with "Both pivot freely", once more.
- A player head in the lower slot of a Tether Link that is set to everybody makes the turret aim at that player only. A plain one stands for all players but the owner. Only the head of the owner makes it aim at them.
- Turrets that can break blocks go for targets behind walls, and break through if there is nothing in plain sight: lead without fuel, dawnstone, uranium and the ordinary blaze with fuel, and platinum. They never shoot through the sub-levels that hold them.
- The same prisms can look for a kind of block now, as platinum could before. In the world they only find what they see. A block in the link of a turret that is set to sub-levels also counts deep inside one.
- The Citrine Spectacles of Subterrous protect from the flash of a uranium prism, but not from that of a rune. Other mods and data packs can add more to the item tag `the_brine:dims_flashes`.

## 1.6.7

- The Blaze Seeker has a panel now, in the middle of the bottom edge on two of its sides. It says which of the two may turn to the side: both, only the tether, only the seeker, or none of them. A locked tether still aims up and down. If you link a tether that has another axis than the seeker, the panel changes to "Tether locked" by itself, and you can change it back. That also goes for those that you have already built.
- The strength of the redstone signal sets how wide the arc of a Blaze Tether or a Blaze Seeker is at that side: 90 degrees at 15, and 6 less for each step below that. Sides next to each other only grow together if both have a signal of 15.
- If all four sides of the tether are powered, a Blaze Seeker does nothing, and says so through goggles.

## 1.6.6

- New: the Blaze Seeker, a base for turrets that turns all the way round. Put an empty Blaze Tether into a crafting table by itself to get one. It needs a Flicker, holds what is on top of it, and turns a Blaze Tether on that towards its targets, so that the tether only has to aim up and down. A Tether Link that is tuned to the tether goes on one of the sides of the seeker, and says where and what it looks for. Seekers go on top of each other as well.
- Crouch and right-click with a full Blaze Tether to let the Flicker out, now also in the air.
- List Filters of Create work in the lower slot of a Tether Link. Out of a list only that counts what fits the upper slot. Pages of the Field Guide in it work as well.
- A turret on a sub-level that another Blaze Tether holds no longer takes the ship below all of that for a target.
- A lever on a Blaze Tether hangs on a clean plate. There was a bit of the Tether Link in the picture of that.

## 1.6.5

- A Tether Link that sets off its prism now also gives off a strong redstone signal on all of its sides, so other things can go off together with the prism: dust, lamps, more prisms, or whatever is behind a block next to the link.
- One can see fluids go through a Blaze Tether. They come in at one end, fill the cage around the head of the Flicker, and run out at the other end, up or down.
- There is the mouth of a pipe in the bottom of a Blaze Pylon, where its molten metal goes in.

## 1.6.4

- A Blaze Tether no longer takes what is on top of it by itself. Right-click it with an empty hand to assemble that, as with a Swivel Bearing. Crouch and right-click to put it back. The Flicker in it sighs, and fire bursts out of its cage. With Create Aeronautics it also takes what honey glue holds together. Turrets that are already up stay up.
- A Tether Link lines up with the prism that it is on, also if it is already there. It goes on any side of the glass or of the nozzle, and a click on the narrow ledges of the glass works as well.
- The antenna of a Tether Link throws the sparks of a sparkling.
- Aiming by hand, the attack key also fires if the tether is set to "Only aims", and no click is too short for it. If nothing comes out, the game says why: the pylon has no redstone signal, its blaze is still on its way up, or the prism is not ready yet.
- There is less brass on the Blaze Tether.
- The glass of the Blaze Prism has flat mouths of pipes in it instead of the flanges that stuck out of its sides.
- One can no longer look through the corners of the Blaze Prism.
- The cage of an open Blaze Pylon no longer flickers where it leans over the block next to it.
- A Blaze Tether also goes on walls and ceilings. The area that it aims in tilts along: everything within 45 degrees around the sides that have a signal, but not straight away from the wall or into it.
- The link of a nickel prism is stiff. A sub-level that hangs from it no longer tips over at the nozzle, and only sags a little under its weight. If the anchor is on a rail, the sub-level can still swing in the direction of that rail, as on a hinge. With two anchors it cannot roll around the line between them either.
- When a nickel prism is close to losing its hold, its link flickers and buzzes.
- Display Links of Create read Blaze Prisms: how they are doing, how long they still have to rest, and what an invar one has in its glass. They also read Blaze Tethers: state, target, distance, prism, heading, elevation, weight, stress, and its two settings.
- The contraption diagram of Create Aeronautics draws the forces of whatever pushes a sub-level: aluminum pylons, and iron, aluminum and zinc prisms as propulsion, nickel prisms as magnetic force.
- In creative mode, a click with the spawn egg of a blaze puts that blaze into a pylon, also in place of another one.
- No more rings around the spear of a fully charged silver prism. The moons stay.
- Breaking a block with many rods of a lead prism in it no longer makes the game stutter. Rods that fall down are cold and hurt nobody.

## 1.6.3

- Whoever dies in the shot of a uranium prism turns to black smoke, as in the beam of the free blaze. They leave a stain, and drop neither things nor experience. Players still drop what they carry.
- The stains of uranium blazes and prisms stay on the deck of a sub-level.
- The glass of the Blaze Prism is clear, without any brass on it, so that you can see the blaze.
- The spikes around the nozzle lie flat against it, and flare open when the blaze is up there and the crystal lights up.
- Levers, buttons and torches fit on the sides of the nozzle block.
- An electrum prism with fuel that stands on the ground takes along every sub-level that reaches into the area in front of its nozzle, and everybody in there as before. It rests the longer the more they weigh.
- Goggles show how long an electrum or mithril prism still has to rest, and how long that takes with the ship that it is on.
- A mithril prism shows how far it has recovered: marks around its nozzle light up one after the other. With fuel, two strands of light wind up along the whole prism instead.
- When a silver prism is fully charged, a ring of light bursts out of the spear, and moons circle around it.
- The spear of a silver prism takes a share of somebody's full health, no matter how much they have left.
- A dawnstone prism also fills up its pylon with ember from whatever is at its ports, so that there is some left when they run dry. Jade shows how much is in there, on the pylon and on the prism.
- The additional companions of a fueled bronze prism fall to pieces when the pylon runs out of fuel, loses its signal, breaks, or is somewhere that is not loaded.
- Bone blazes do not mind the cold.
- A mithril blaze that has somebody on its lance loses no health. It still lets go after taking 10 damage.
- Laser crafting knows filling, the job of spouts: also buckets, bottles and potions, which have no recipes of their own.
- Everything that glows shows up in full in front of water and clouds: beams, spears, flames, halos, lightning. The game used to paint those over it, even from far behind. What is under water or behind stained glass still looks like that.
- With Create, a Blaze Prism comes out of mechanical crafters: 8 blocks of industrial iron, 4 flickering rods, 4 brass sheets, 4 blocks of clear glass, 2 of tinted glass, a smooth quartz block and redstone. The old recipe for the crafting table is only there without Create.
- With both JEI and EMI, the window for laser crafting often showed the names of recipes instead of pictures. That also was so right after joining a world.
- Jade shows again how much ember a pylon has, what an invar one lacks, and which disc a brass one plays. Since 1.6.2 it only did that for a few.
- Blaze Tether, with Create and Sable: it holds what is on top of it as a sub-level of its own, and passes fluids through from below. Right-click an ordinary Flicker with it to catch that. It is made of four flickering rods, three blocks of industrial iron, a Broken Anchor of Better Respawn or else a lodestone, and a Swivel Bearing of Create Aeronautics or else a block of redstone. With a strong redstone signal the rods of the Flicker come out and take power from cogwheels, and the heavier the turret is, the more stress that takes.
- Tether Link, made of a transmitter, a flickering rod and three brass sheets: tune it to a tether, and put it on the Blaze Prism on top of that. Then the turret finds targets by itself, turns to them without hitting anything on its way, and sets off the prism, or you aim it by hand. It aims within 45 degrees around each of its four sides with a signal, and never further up or down than that. What it looks for depends on the blaze: hostile mobs, everybody, bosses, sub-levels, the ground, blocks, fluids or whatever takes ember. A spawn egg, a page of the Field Guide, a block or a bucket in its lower slot narrows that down.
- A fueled zinc prism on a sub-level holds on to the ground if there is nothing else in front of it, and pulls or lifts its own sub-level there. How much zinc that takes depends on what the sub-level weighs.
- Copper pylons carry fluids between sub-levels, and between them and the ground. Only their real distance counts. They also remember containers that have become a part of a ship since you picked them.

## 1.6.2

- A Flicker that is out burns again after 3 seconds in lava or molten metal. It keeps its metal if it has one, and a wild one stays wild.
- With Cruor, the Flickers, blazes and other creatures of this mod bleed in their own colors: molten metal, lava, or the blue water of the Brine. It glows in the dark. Scorchlings and bone blazes do not bleed.
- In creative mode, a creative blaze cake from Create tames any wild Flicker or blaze at once.
- Your blazes wear helmets, with all their armor, and hats: pumpkins, heads, and whatever goes into the head slot of Curios. Shears take them off.
- Something warm on its head, such as a leather cap, keeps the cold away from a blaze.
- Give your blaze a Totem of Undying, and it leaves a Brisingr Heart when it is killed. In its own molten metal, or in lava for an ordinary one, the heart becomes that blaze again, with everything it had.
- Blaze Pylon: carries a blaze. A click on the ground puts it down, a click while sneaking lets the blaze out, and a wrench takes the pylon away. An empty hand keeps the cage open. Name, owner, health and hat stay the same, also on contraptions of Create and sub-levels of Sable.
- With Create, blazes work in their pylons as long as there is a redstone signal. Lava or their own molten metal through the base makes them stronger. Each kind has a job of its own: nickel ones do the work of a mechanical arm with three rods at a time, platinum ones shoot at monsters, or at everybody who is not on your team, lead ones whirl their rods around the pylon or hurl them over 72 blocks, gold ones send sparks or tie themselves to three friends, copper ones carry fluids between tanks, spouts, basins, jars, cauldrons and the machines of Embers, and bring other pylons the fuel that each of them burns, tin ones send out their rods to pick up items, with a filter, and bring them to a chest, constantan ones put up a cube of force that stops projectiles, shells of Create Big Cannons and explosions, and if you want also mobs, players and sub-levels, uranium ones heat the boiler or basin that they sit on, radiate, and superheat up to 18 blaze burners with their beam, zinc ones cover all blocks around them with something that peels off instead of the block breaking, and grow copycat blocks into holes, invar ones build schematics with all of their fluids, or put back whatever breaks in a place that you have saved, iron ones halve the fuel that furnaces and burners need, dawnstone ones throw ember, electrum ones store and make energy, silver ones shoot spikes and hide sub-levels, aluminum ones blow like a fan and carry sub-levels, bronze ones scare mobs away or send out a patrol, mithril ones send shots back and heal, brass ones play music discs that help everybody around, and ordinary ones shoot fire charges.
- Pylons also go on walls and ceilings. The cage always opens away from the base, and everything the blaze does starts from there.
- A pylon needs air at the top of its cage, and shows that like a large water wheel. A blaze that gets a block there later complains, and bumps its head into the lid.
- Blaze Prism: a glass chamber with a burner that goes on top of a pylon. The blaze flies up into it, and a second redstone signal sets off another power where the nozzle points. All 18 metals and the ordinary blaze have one, and another with fuel: jets, auras, beams and spears, a tractor beam (zinc), a magnetic anchor for ships (nickel), a shield in front of them (constantan), a dash (mithril), a teleport (electrum), a tunnel (platinum), and so on. The README has all of them.
- The powers of the prism have sounds of their own, 15 of them, and the lasting ones follow the beam, also on ships.
- An invar blaze in a prism crafts: up to 64 things at once, right into an inventory within 7 blocks. With fuel it also does the recipes of the machines of Create, up to whole assembly lines, with fluids from tanks nearby. You choose the recipe in a window, with EMI or JEI by their pictures.
- New looks for the spikes and spears of silver blazes: painted pixel by pixel on two crossed pieces, like a flower. The large spear has a crescent below its blade.
- Jade shows who is in a pylon, and how much fuel it has.
- With Sable, beams and shots end at the blocks of a sub-level. Until now they went on for millions of blocks and did no damage, and drawing the light of a platinum blaze could take up all memory and crash the game. This was also so for blazes outside of pylons.
- New textures for all 36 Blaze-Forged weapons: plain swords and axes with proper shading, and a small touch for each metal.

## 1.6.1

- Invar Flickers no longer stop at ten runes in one place. Given time, they cover every floor and wall that they can get to, up to 12 blocks high.
- Silver Flickers and blazes rise along with the electrum one that they are tied to, so the tether no longer breaks when it flies up.

## 1.6.0

- Flickers and blazes charge the runes of invar Flickers. Each metal has its own way to do that, and its own effect: a silver spike, a flash, a launch into the air, a cage of force, and so on.
- Nickel Flickers and blazes move the walls of constantan blazes to wherever somebody tries to get out, and make walls and cubes of force stronger.
- Copper Flickers and blazes lend their rods to walls and cubes of force. Each rod takes one hit.
- Gold ones charge those of electrum: twice the damage, and a stroke for everyone who hits them with something magnetic.
- Silver ones pair up with those of electrum. They share their invisibility and leave together. The blazes then shoot silver spikes instead of their own rods.
- Bronze Blazes put up to three tin ones in a trance. Their heads circle the blaze, and their rods raise more skeletons.
- Tin ones give two of their rods to bronze Flickers, which cross them to block, swing and throw with.
- Copper ones guard bronze blazes, surround the targets of bronze Flickers, and are deaf to the bell.
- Copper ones play along with those of brass and make every effect stronger, with up to two of them.
- What brass ones play for zinc ones lasts for 90 seconds. A zinc Flicker shares its effects with whom it sits on, and lets those of brass dash.
- Invar Blazes forge swords and axes for nickel blazes, one of each for all 18 metals. They pull each of them out of a pool of that very metal.
- Metal Flickers can turn up in trial spawners, and blazes with a bad omen. That is off by default.
- Constantan Flickers move along straight lines like the bullet of a shulker, fly up over steps and walls, and press you into the ground from above.
- Nuggets, ingots and buckets of their own metal heal Flickers and blazes.
- Gold ones slowly heal themselves, help other friends once their owner is fine, and stay where they are told to.
- A bath in another molten metal no longer changes a metal Flicker, and most of them no longer look for pools. To change one, put it out and light it with a bucket of the other metal. A bucket of lava lights it and keeps its metal.
- The beam of the Uranium Blaze does 30 damage instead of 20, but armor helps against it.
- The meltdown of a Uranium Blaze falls silent when somebody kills it in time.
- A shield stops the ray of the Dawnstone Blaze.
- Tame Tin Blazes fetch all items around them, also those that you threw away.
- Tin ones wobble less, and more slowly.
- Nickel ones shine at most once every 4 seconds.
- The fire charges of bone blazes do 1 damage instead of 4.
- Kindles bob up and down while they float.

## 1.5.0

- Tin Flickers and Tin Blazes, from molten tin. They throw their rods, which roll back to them on their own, and fall to pieces instead of dying as long as they have more than one rod.
- Tin Blazes have a shriek that weakens players and makes their rods twice as fast. Tame ones send out their rods to fetch items for their owner.
- Zinc Flickers, from molten zinc. They sit on monsters, or on their owner, and protect them like a suit of armor. They run from players and hide in lava.
- Zinc Blazes bat away everything that is shot at them or their owner, and carry off whoever comes too close in a cage of their rods.
- Aluminum Flickers, from molten aluminum. They leap high into the air, dive at their target, and do cartwheels out of the way of shots.
- Aluminum Blazes swim through the air, ram people in a low and very fast pass, and bend shots away from them. Breezes run from them.
- Electrum Flickers, from molten electrum. They circle their target, shoot lightning that no shield stops, and are suddenly somewhere else when somebody gets too close.
- Electrum Blazes shoot their rods into the ground and the ceiling around somebody, tie them together with lightning, and call them back right through their target. A hidden rod saves them from death once, unless somebody finds it.
- Nickel Flickers, from molten nickel. They hit you from far away with two of their rods on magnetic tethers, from two sides at once if you hold up a shield. Hit the rods, and they take them back.
- Nickel Blazes pull magnetic items and whole blocks to themselves and shoot them at you. Blocks go through you and are put on the ground behind you. With nothing magnetic around they fight like the Flicker, with three rods. What they can take is in two new tags, with the lists of Alex's Caves.
- Effects do nothing to nickel ones. They shine and ping instead.
- Bronze Flickers, from molten bronze. They wait behind a cross of two rods, stop your blow, slam you away, and stay on you until you hit them. They sweep away crowds, and shields make them furious.
- Bronze Blazes command all monsters around them, which then cannot hurt each other, and raise skeletons if there are too few. Bronze Flickers under their command advance in a line of shields.
- Tame Bronze Blazes scare monsters away and raise bone blazes, which fire blue fire charges. With Soul Fire'd these set real soul fire.
- Brass Flickers, from molten brass. They hop about and never attack, but their chime heals, their flute strengthens, and their whistle withers or blinds.
- Brass Blazes ring an alarm that calls everyone from far away, give their friends golden notes that each stop a hit, and hum so that nobody can stand it. A hit makes them stop humming.
- Brass Flickers and Blazes nod to the beat of jukeboxes, and the blazes sing along in the voice of a tin can. That works with the music discs of all mods.
- Constantan Flickers, from molten constantan. They sit in a cube of force, move in straight lines, and push you into walls and off cliffs. Break the cube, and they lie on the ground for a while.
- Constantan Blazes put up walls of force around you that close in and bash you against the ground and the ceiling. Badly hurt, they hide behind such walls.
- Invar Flickers, from molten invar. They carve runes into floors and walls that curse their enemies, and copy a weaker version of what other metal Flickers and blazes can do.
- Invar Blazes make forgelings, small cubes with a glowing eye that roll after them and shoot fire. In lava or molten metal they turn them into Flickers of that metal.
- Iron Flickers and Blazes fan the fire of Invar Blazes, which makes that faster. Nickel Blazes can lift forgelings, too.
- Mithril Flickers, from molten mithril. They parry every blow and shot, stab back at once, and dash around you to stab you from the side or from behind. Only what breaks shields gets through their guard.
- Mithril Blazes sweep around you, and their images turn into sparks that take away good effects. Strike them while they wait, and they lift you up on their lance. Tame ones take away your bad effects.
- Uranium Flickers, from molten uranium. They tap their rods together and send out cubes of radiation that hurt everyone, friends as well. The more you hurt them, the faster they tap, and the more rods join in.
- Uranium Blazes fire a beam that does 20 damage at once and blinds you, and leaves nothing but a stain of those it kills. Badly hurt, they fly up and explode like a nuclear bomb.
- All mobs run from uranium ones, except for those of the Toxic Caves. With Alex's Caves they irradiate, set off nuclear sirens, and hazmat suits help against them.
- New mob: the sparkling, a spark with eyes that rarely jumps out of a fire, runs at players and sets fire to the ground under their feet. It cannot climb whole blocks.
- New mob: the scorchling, a neutral little lump of coal that rarely spawns deep underground, drops coal and loves to swim in lava.
- New mob: the kindle, the head of a Flicker without its rods. A sparkling or lava makes a wild one of a scorchling, and flint and steel one that is yours. It dives into lava or molten metal and is a Flicker of that after a minute.
- Copper Blazes can be filled with a bucket and emptied with an empty one, also with fluids that only exist in buckets. Sneak to shrink your own to a Flicker with a water bucket.
- The stream of the Copper Blaze is drawn flat and in pixels, and splashes in the colors of its fluid where it hits.
- Flickers and blazes drop the rod of their metal from any mod that has one, by its tag `c:rods/<metal>`, not only from Create Vintage and Create Crafts & Additions.
- Gold Flickers help friends up to 26 blocks away instead of 16. Before, they could do nothing for a friend on the other side of the player they were running from.

## 1.4.0

- Copper Flickers and Copper Blazes, from the molten copper of Embers Re-Ignited. They kick their enemies away, can dive, and guard their owner.
- Copper Blazes drink up to 10 buckets of a fluid and spray it at whoever hurts them or their owner. The stream has the real effect of that fluid, also of fluids from other mods.
- Copper ones turn green under water and in the end fall to pieces. An axe brings the pile back to life.
- The spikes of silver Flickers and blazes no longer ignore armor, enchantments and effects.

## 1.3.0

- Flickers and blazes of six molten metals from Embers Re-Ignited: lead, platinum, gold, iron, dawnstone and silver. Each of the twelve has its own look, attacks and animations.
- A Flicker takes on the metal it bathes in. Ten buckets of a molten metal turn a tamed Flicker into a blaze of that metal.
- They drop the rods of their metal if Create Vintage is installed, and their usual rods otherwise.
- The embers and flame waves of a tamed Flicker no longer hurt its owner if the Flicker is gone before they land.
- Pets respect teams and the PvP setting of a server while their owner is offline or in another dimension.

## 1.2.1

- Wild Flickers only spawn in natural lava pools, not in lava that somebody placed and not in flowing lava. Lava that was placed before this version still counts as natural.

## 1.2.0

- New mob: the Flicker, a small, nearly burnt out blaze that lives in lava pools of the Overworld. It attacks with a wave of flame and a fountain of embers, and flees to its lava when it is badly hurt.
- Put a Flicker out with a bucket of water and light it with a bucket of lava to tame it. Ten buckets of lava make a blaze of it.
- Water turns blazes into Flickers. Wild blazes also turn into Flickers when they are away from the Nether for 15 seconds.
- Flickers and blazes freeze in the cold. Legendary Survival Overhaul decides where that is, if it is installed.
- Flickering Rods, a furnace fuel that burns three times as long as coal.

## 1.1.2

- Brines keep circling their own ruins when there is an island over them or a drop next to them, as in mods with very tall worlds.
- One guard for each of the ruins, also in worlds that are generated in slices.

## 1.1.1

- Brines slowly heal under water, one health every 4 seconds.

## 1.1.0

- With Alex's Caves installed, water bolts give the Bubbled effect of that mod instead of the Brine's own copy.
- Brines have 18 health instead of 80, as in Kiwi's Elementals.
- Killed Brines have a 40% chance to drop one or two Brine Rods, as in Kiwi's Elementals. The rods have no use yet.

## 1.0.0

First release for NeoForge 1.21.1.

- The Brine from Kiwi's Elementals, with new behavior, new attacks and three new animations.
- Wandering Brines that side with players against guardians, and leave a heart of the sea when the elder guardian falls.
- Guarding Brines at some ocean ruins.
