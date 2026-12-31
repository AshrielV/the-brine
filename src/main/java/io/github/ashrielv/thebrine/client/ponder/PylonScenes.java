package io.github.ashrielv.thebrine.client.ponder;

import com.simibubi.create.AllItems;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.metal.ChargeThrower;
import io.github.ashrielv.thebrine.pet.Mount;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.EntityElement;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** The pylon and its prism. Both show an ordinary blaze, as everybody has one of those. */
final class PylonScenes {
    private PylonScenes() {
    }

    static void catching(SceneBuilder builder, SceneBuildingUtil util) {
        Stage stage = new Stage(builder, util, "blaze_pylon_catching", "Catching a Blaze", 5);
        BlockPos pos = util.grid().at(2, 1, 2);
        Vec3 middle = util.vector().centerOf(pos);
        ItemStack pylon = new ItemStack(Content.BLAZE_PYLON_ITEM.get());
        ElementLink<EntityElement> blaze = stage.mob(EntityType.BLAZE, util.vector().topOf(2, 0, 2), 150);
        stage.idle(20);
        stage.click(middle.add(0, 1.6, 0), 50).withItem(pylon);
        stage.say(70, middle.add(0, 0.5, 0), "Right-click a blaze with an empty pylon to catch it");
        stage.remove(blaze);
        stage.burst(ParticleTypes.FLAME, middle, 16, 0.3, 0.03);
        stage.idle(15);
        stage.occupy(pos, EntityType.BLAZE);
        stage.world().showSection(util.select().position(pos), Direction.DOWN);
        stage.idle(15);
        stage.say(60, middle, "Place the pylon, and the blaze goes to work there");
        stage.world().showSection(util.select().fromTo(4, 1, 4, 4, 4, 4).add(util.select().position(4, 4, 3)), Direction.DOWN);
        stage.idle(10);
        stage.world().showSection(util.select().position(3, 2, 4), Direction.EAST);
        stage.idle(5);
        stage.world().showSection(util.select().position(4, 3, 3), Direction.UP);
        stage.idle(10);
        stage.say(60, util.vector().centerOf(3, 2, 4), "It also fits on walls and ceilings");
        stage.click(middle.add(0, 0.6, 0), 40);
        stage.idle(10);
        stage.open(pos, true);
        stage.say(70, middle, "An empty hand keeps its cage open, or lets it close again. This is only for looks");
        stage.scene.overlay().showControls(util.vector().topOf(1, 0, 0), Pointing.DOWN, 60).rightClick().whileSneaking().withItem(pylon);
        stage.say(80, util.vector().topOf(1, 0, 0), "Sneak and use the pylon on the ground to let the blaze go");
        stage.scene.markAsFinished();
    }

    static void working(SceneBuilder builder, SceneBuildingUtil util) {
        Stage stage = new Stage(builder, util, "blaze_pylon_working", "Putting a Blaze to Work", 7);
        BlockPos pos = util.grid().at(3, 2, 4), lever = util.grid().at(2, 2, 4), lid = pos.above();
        Vec3 middle = util.vector().centerOf(pos), foot = util.vector().topOf(3, 0, 0), chest = foot.add(0, 1.1, 0);
        stage.world().showSection(util.select().fromTo(2, 1, 4, 5, 1, 4), Direction.DOWN);
        stage.idle(5);
        stage.world().showSection(util.select().position(pos), Direction.DOWN);
        stage.idle(5);
        stage.world().showSection(util.select().position(lever), Direction.DOWN);
        stage.idle(15);
        stage.say(70, middle, "Pylons only work with a redstone signal");
        ElementLink<EntityElement> husk = stage.mob(EntityType.HUSK, foot, 0);
        stage.idle(10);
        stage.lever(lever, true);
        stage.open(pos, true);
        stage.idle(12);
        stage.note(70, middle.add(0, 0.8, 0), "What they do depends on the metal of the blaze. An ordinary one guards the place");
        stage.shoot(pos, 1, husk, chest);
        stage.idle(25);
        stage.shoot(pos, 1, husk, chest);
        stage.idle(25);
        stage.world().showSection(util.select().position(lid), Direction.DOWN);
        stage.idle(12);
        stage.open(pos, false);
        stage.complain(pos);
        stage.scene.overlay().showOutline(PonderPalette.RED, lid, util.select().position(lid), 70);
        stage.say(70, util.vector().centerOf(lid), "Keep the block at the top of the cage free. Only a Blaze Prism may go there");
        stage.world().hideSection(util.select().position(lid), Direction.UP);
        stage.idle(15);
        stage.world().setBlock(lid, Blocks.AIR.defaultBlockState(), false);
        stage.open(pos, true);
        stage.world().modifyBlockEntity(util.grid().at(5, 1, 4), FluidTankBlockEntity.class, tank -> tank.getTankInventory().fill(new FluidStack(Fluids.LAVA, 8000), IFluidHandler.FluidAction.EXECUTE));
        stage.world().setKineticSpeed(util.select().position(4, 1, 4), 32);
        stage.idle(10);
        stage.fuel(pos, true);
        stage.say(80, util.vector().topOf(3, 1, 4), "Fuel makes them stronger. It goes in through the base, by pipe or bucket");
        stage.say(70, middle, "Ordinary blazes burn lava, and all others the molten metal that they are made of");
        stage.shoot(pos, 3, husk, chest);
        stage.defeat(husk, chest);
        stage.idle(30);
        stage.lever(lever, false);
        stage.fuel(pos, false);
        stage.open(pos, false);
        stage.idle(10);
        stage.say(60, middle, "Without a signal, they rest and burn no fuel");
        stage.scene.overlay().showFilterSlotInput(util.vector().blockSurface(pos, Direction.NORTH).add(0, -0.3, 0), Direction.NORTH, 70);
        stage.say(80, util.vector().blockSurface(pos, Direction.NORTH).add(0, -0.3, 0), "The plaques on the front and back hold the settings, if there are any");
        stage.say(70, middle, "The tooltip of a pylon tells what the blaze inside can do");
        stage.scene.markAsFinished();
    }

    static void rising(SceneBuilder builder, SceneBuildingUtil util) {
        Stage stage = new Stage(builder, util, "blaze_prism_rising", "Raising a Blaze into a Prism", 5);
        BlockPos pos = util.grid().at(2, 1, 2), low = util.grid().at(1, 1, 2), high = util.grid().at(1, 3, 2);
        Vec3 nozzle = util.vector().topOf(2, 3, 2);
        stage.world().showSection(util.select().position(pos), Direction.DOWN);
        stage.idle(10);
        stage.world().showSection(util.select().fromTo(2, 2, 2, 2, 3, 2), Direction.DOWN);
        stage.idle(15);
        stage.say(70, util.vector().centerOf(2, 2, 2), "A Blaze Prism goes on the top of a pylon and gives its blaze a new power");
        stage.world().showSection(util.select().position(low), Direction.DOWN);
        stage.idle(15);
        stage.lever(low, true);
        stage.note(70, util.vector().centerOf(low), "First signal: power the pylon, and the blaze rises into the glass");
        stage.rise(pos, Mount.of(AttachFace.FLOOR, Direction.NORTH), true);
        stage.idle(30);
        stage.say(60, util.vector().centerOf(2, 2, 2), "It doesn't do its usual job up there");
        stage.world().showSection(util.select().position(high), Direction.EAST);
        stage.idle(15);
        stage.lever(high, true);
        stage.note(80, util.vector().centerOf(high), "Second signal: power the prism, and it fires where the nozzle points");
        for (int i = 0; i < 8; i++) {
            stage.power(pos, false, 1);
            stage.fly(EntityType.SMALL_FIREBALL, nozzle.add(0, 0.2, 0), nozzle.add(0, 4, 0), 9, null);
            stage.idle(1);
        }
        stage.lever(high, false);
        stage.idle(20);
        stage.lever(low, false);
        stage.note(60, util.vector().centerOf(low), "Without the first signal, the blaze returns to its cage");
        stage.rise(pos, Mount.of(AttachFace.FLOOR, Direction.NORTH), false);
        stage.idle(20);
        stage.scene.markAsFinished();
    }

    static void connecting(SceneBuilder builder, SceneBuildingUtil util) {
        Stage stage = new Stage(builder, util, "blaze_prism_connecting", "Connecting a Blaze Prism", 9);
        BlockPos pos = util.grid().at(4, 2, 7), low = util.grid().at(3, 2, 7), high = util.grid().at(3, 2, 5);
        Vec3 nozzle = util.vector().blockSurface(util.grid().at(4, 2, 5), Direction.NORTH), foot = util.vector().topOf(4, 1, 1), chest = foot.add(0, 0.6, 0.3);
        Mount mount = Mount.of(AttachFace.WALL, Direction.NORTH);
        stage.world().showSection(util.select().fromTo(4, 1, 5, 4, 2, 8).add(util.select().position(3, 1, 7)).add(util.select().position(low)), Direction.DOWN);
        stage.world().showSection(util.select().position(4, 1, 1), Direction.DOWN);
        stage.idle(15);
        stage.scene.overlay().showOutline(PonderPalette.RED, "pylon", util.select().position(pos), 70);
        stage.say(70, util.vector().centerOf(pos), "The signal for the pylon only raises the blaze");
        stage.lever(low, true);
        stage.rise(pos, mount, true);
        stage.scene.overlay().showOutline(PonderPalette.OUTPUT, "prism", util.select().fromTo(4, 2, 5, 4, 2, 6), 80);
        stage.say(80, util.vector().centerOf(4, 2, 5), "The signal that fires it can go into either block of the prism, from any side");
        ElementLink<EntityElement> husk = stage.mob(EntityType.HUSK, foot, 0);
        stage.world().showSection(util.select().position(high), Direction.EAST);
        stage.idle(15);
        stage.lever(high, true);
        for (int i = 0; i < 5; i++) {
            stage.power(pos, false, 1);
            stage.fly(EntityType.SMALL_FIREBALL, nozzle, chest, 9, husk);
            stage.idle(3);
        }
        stage.lever(high, false);
        stage.idle(15);
        stage.click(util.vector().blockSurface(pos, Direction.UP), 50).withItem(new ItemStack(Items.LAVA_BUCKET));
        stage.idle(10);
        stage.fuel(pos, true);
        stage.say(70, util.vector().centerOf(pos), "Fuel still goes into the pylon, not into the prism");
        stage.lever(high, true);
        stage.power(pos, true, 0);
        stage.idle(ChargeThrower.SHOT);
        stage.fly(EntityType.FIREBALL, nozzle.add(0, 0, -0.8), chest, 8, husk);
        stage.burst(ParticleTypes.EXPLOSION, chest, 4, 0.5, 0);
        stage.defeat(husk, chest);
        stage.idle(ChargeThrower.END - ChargeThrower.SHOT - 8);
        stage.power(pos, false, 0);
        stage.lever(high, false);
        stage.idle(20);
        BlockPos glass = util.grid().at(4, 2, 6);
        stage.scene.overlay().showOutline(PonderPalette.INPUT, "port", util.select().position(glass.west()), 80);
        stage.say(80, util.vector().blockSurface(glass, Direction.WEST), "The glass has two input points, on opposite sides. Some blazes take items or fluids there");
        stage.world().showSection(util.select().position(glass.west()), Direction.EAST);
        stage.idle(15);
        stage.say(70, util.vector().centerOf(glass.west()), "Attach funnels or pipes to them, just like to any machine");
        stage.click(util.vector().blockSurface(glass, Direction.UP), 60).withItem(AllItems.GOGGLES.asStack());
        stage.say(70, util.vector().blockSurface(glass, Direction.UP), "Goggles show what a prism is doing, and what it still needs");
        stage.scene.overlay().showOutline(PonderPalette.BLUE, "settings", util.select().position(pos), 70);
        stage.say(70, util.vector().centerOf(pos), "While there is a prism, the plaques of the pylon hold its settings");
        stage.scene.markAsFinished();
    }

    /** Only for those that have a lead blaze in their pylon. */
    static void gyroscope(SceneBuilder builder, SceneBuildingUtil util) {
        Stage stage = new Stage(builder, util, "blaze_pylon_gyroscope", "Lead Blazes as Gyroscopes", 7);
        BlockPos pos = util.grid().at(3, 3, 3), side = util.grid().at(2, 3, 3), base = pos.below();
        Vec3 middle = util.vector().centerOf(pos), top = util.vector().blockSurface(pos, Direction.UP), plaque = util.vector().blockSurface(pos, Direction.NORTH).add(0, -0.3, 0);
        ElementLink<WorldSectionElement> ship = stage.world().showIndependentSection(util.select().fromTo(2, 2, 0, 4, 2, 5).add(util.select().position(pos)), Direction.DOWN);
        stage.world().configureCenterOfRotation(ship, util.vector().centerOf(base));
        stage.idle(20);
        stage.say(70, middle, "On a sub-level, a lead blaze can act as a gyroscope");
        stage.scene.overlay().showFilterSlotInput(plaque, Direction.NORTH, 70);
        stage.say(70, plaque, "Set its plaque to 'Always attack' for that. Its rods still hit whoever comes close");
        stage.scene.overlay().showOutline(PonderPalette.RED, "base", util.select().position(base), 80);
        stage.scene.effects().indicateRedstone(base);
        stage.open(pos, true);
        stage.whirl(pos, true);
        stage.say(80, util.vector().blockSurface(base, Direction.WEST), "With a signal from its base, it only holds its axis. That is the line out of the top of the cage");
        stage.scene.overlay().showBigLine(PonderPalette.GREEN, top, top.add(0, 1.6, 0), 130);
        stage.world().rotateSection(ship, 0, 0, 24, 14);
        stage.idle(18);
        stage.note(80, top, "If the ship tilts, it pushes the axis back to where it was when the ship was assembled");
        stage.world().rotateSection(ship, 0, 0, -24, 45);
        stage.idle(90);
        stage.world().rotateSection(ship, 0, -50, 0, 50);
        stage.say(70, middle, "The ship can still turn around this axis");
        stage.world().rotateSection(ship, 0, 50, 0, 30);
        stage.idle(35);
        stage.world().setBlock(base, Blocks.SPRUCE_PLANKS.defaultBlockState(), true);
        stage.world().showSectionAndMerge(util.select().position(side), Direction.DOWN, ship);
        stage.idle(20);
        stage.lever(side, true);
        stage.note(90, util.vector().centerOf(side), "With a signal from one of its other sides, it also turns the ship. Its face goes to where that side was at first");
        stage.scene.overlay().showBigLine(PonderPalette.OUTPUT, middle, middle.add(-3.4, 0, 0), 90);
        stage.idle(20);
        stage.world().rotateSection(ship, 0, 90, 0, 60);
        stage.idle(85);
        stage.say(80, middle, "So a signal from the side that was in the west always turns the ship to the real west");
        stage.say(80, middle, "On walls the axis lies level, and keeps pointing the same way instead of up");
        stage.say(80, middle, "Stronger signals push harder, and so does molten lead. Heavy ships need several pylons");
        stage.scene.markAsFinished();
    }
}
