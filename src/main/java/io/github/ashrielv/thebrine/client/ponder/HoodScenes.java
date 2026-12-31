package io.github.ashrielv.thebrine.client.ponder;

import com.simibubi.create.AllItems;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.client.ponder.TetherScenes.Turret;
import io.github.ashrielv.thebrine.compat.tether.BlazeTether;
import io.github.ashrielv.thebrine.compat.tether.TetherLink;
import io.github.ashrielv.thebrine.compat.tether.TetherParts;
import io.github.ashrielv.thebrine.hood.BlazeHood;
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
import net.minecraft.world.phys.Vec3;

/** How blazes get from their pylons to a prism that is somewhere else. */
final class HoodScenes {
    private HoodScenes() {
    }

    /** Two pylons, one pipe and one prism. */
    static void network(SceneBuilder builder, SceneBuildingUtil util) {
        Stage stage = new Stage(builder, util, "blaze_hood_network", "Sharing a Prism with Blaze Hoods", 9);
        stage.scene.scaleSceneView(0.9F);
        BlockPos one = util.grid().at(6, 1, 4), two = util.grid().at(4, 1, 4), first = one.above(), second = two.above(), lever = one.west(), other = two.west(), glass = util.grid().at(2, 3, 4), link = first.north();
        stage.world().showSection(util.select().position(one).add(util.select().position(lever)), Direction.DOWN);
        stage.idle(15);
        stage.world().showSection(util.select().position(first), Direction.DOWN);
        stage.idle(10);
        stage.say(80, util.vector().blockSurface(first, Direction.WEST), "A Blaze Hood on top of a pylon with a blaze starts a new network");
        stage.world().showSection(util.select().position(two).add(util.select().position(other)), Direction.DOWN);
        stage.click(util.vector().blockSurface(first, Direction.NORTH), 50).withItem(new ItemStack(Content.BLAZE_HOOD_ITEM.get()));
        stage.say(70, util.vector().blockSurface(first, Direction.NORTH), "Right-click that hood with other ones before you place them, and they join its network");
        stage.world().showSection(util.select().position(second), Direction.DOWN);
        stage.idle(10);
        stage.scene.overlay().showOutline(PonderPalette.BLUE, "both", util.select().position(one).add(util.select().position(two)), 80);
        stage.say(80, util.vector().blockSurface(two, Direction.WEST), "All pylons of a network hold the same kind of blaze, and share the settings for the prism");
        stage.world().showSection(util.select().fromTo(1, 3, 4, 2, 3, 4).add(util.select().position(1, 3, 3)), Direction.DOWN);
        stage.idle(10);
        for (int x = 6; x >= 3; x--) {
            stage.world().showSection(util.select().position(x, 3, 4), Direction.DOWN);
            stage.idle(3);
        }
        stage.idle(12);
        stage.say(80, util.vector().centerOf(5, 3, 4), "Caged Network Pipes lead from the hoods to the end of a prism. They may be of any length, split up and join");
        stage.click(util.vector().blockSurface(glass, Direction.UP), 50).withItem(new ItemStack(TetherParts.TETHER_LINK_ITEM.get()));
        stage.say(70, util.vector().blockSurface(glass, Direction.UP), "Right-click the prism with a new Tether Link");
        stage.world().showSection(util.select().position(link), Direction.SOUTH);
        stage.idle(12);
        stage.set(link, TetherLink.LINKED, true);
        for (BlockPos pos : new BlockPos[]{first, second}) stage.set(pos, BlazeHood.LIT, true);
        stage.say(80, util.vector().centerOf(link), "Then place it on any hood. Now the whole network looks for a way to this prism");
        stage.say(70, util.vector().blockSurface(second, Direction.NORTH), "Embers smolder behind the grate of a hood as long as all is well");
        stage.lever(lever, true);
        stage.visit(glass, EntityType.BLAZE, true, one);
        stage.say(80, util.vector().centerOf(glass), "With a signal at its pylon, a blaze shows up in the prism as if that was right on top of it");
        stage.lever(other, true);
        stage.visit(glass, EntityType.BLAZE, true, two);
        stage.say(80, util.vector().blockSurface(second, Direction.NORTH), "Each further pylon with a signal makes the prism charge and reload faster: two of them take half the time");
        stage.scene.overlay().showControls(util.vector().blockSurface(first, Direction.UP), Pointing.DOWN, 60).withItem(AllItems.GOGGLES.asStack());
        stage.say(70, util.vector().blockSurface(first, Direction.NORTH), "If a grate stays dark, goggles tell you what is missing");
        stage.scene.markAsFinished();
    }

    /** The same through the floor of a turret. */
    static void turret(SceneBuilder builder, SceneBuildingUtil util) {
        Stage stage = new Stage(builder, util, "blaze_hood_turret", "Feeding a Turret from Below", 9);
        stage.scene.scaleSceneView(0.8F);
        stage.scene.setSceneOffsetY(-1.5F);
        BlockPos pylon = util.grid().at(4, 1, 6), hood = pylon.above(), tether = pylon.above(3), first = tether.above(), glass = first.north(), link = glass.north().above(), cog = tether.east(), lever = tether.north(), low = pylon.west();
        Vec3 pivot = util.vector().centerOf(first);
        stage.world().showSection(util.select().fromTo(pylon, hood).add(util.select().position(low)), Direction.DOWN);
        stage.idle(8);
        stage.world().showSection(util.select().position(pylon.above(2)), Direction.DOWN);
        stage.idle(8);
        stage.world().showSection(util.select().position(tether).add(util.select().position(cog)), Direction.DOWN);
        stage.idle(15);
        stage.say(80, util.vector().blockSurface(tether, Direction.WEST), "Caged Network Pipes also connect to the bottom of a Blaze Tether or a Blaze Seeker, and go on at its top");
        ElementLink<WorldSectionElement> section = stage.world().showIndependentSection(util.select().fromTo(first, glass.north()).add(util.select().position(link)), Direction.DOWN);
        stage.idle(15);
        stage.set(hood, BlazeHood.LIT, true);
        stage.set(link, TetherLink.LINKED, true);
        stage.say(80, util.vector().centerOf(glass), "So the pylons can stay below, and the turret only has to carry the prism");
        Turret turret = new Turret(stage, section, first, link, pivot);
        stage.click(util.vector().blockSurface(tether, Direction.WEST), 40);
        stage.idle(10);
        stage.burst(ParticleTypes.FLAME, util.vector().centerOf(tether), 20, 0.35, 0.06);
        TetherScenes.spin(stage, util, tether, cog);
        stage.lever(low, true);
        stage.visit(glass, EntityType.BLAZE, true, pylon);
        stage.world().showSection(util.select().position(lever), Direction.SOUTH);
        stage.idle(12);
        stage.lever(lever, true);
        stage.set(tether, BlazeTether.ACTIVE, true);
        Vec3 foot = util.vector().topOf(1, 0, 1), chest = foot.add(0, 1, 0), nozzle = new Vec3(glass.getX() + 0.5, glass.getY() + 0.5, glass.getZ() - 1);
        ElementLink<EntityElement> husk = stage.mob(EntityType.HUSK, foot, 0);
        stage.idle(8);
        turret.aim(chest, 0, 15);
        stage.idle(17);
        turret.signal(true);
        stage.note(80, turret.where(nozzle), "The blaze stays up there while the turret turns");
        for (int i = 0; i < 4; i++) {
            stage.fly(EntityType.SMALL_FIREBALL, turret.where(nozzle), chest, 9, husk);
            stage.idle(4);
        }
        stage.defeat(husk, chest);
        turret.signal(false);
        stage.idle(40);
        stage.say(80, util.vector().centerOf(pylon.above(2)), "One pipe can carry several networks. On the turret it splits up, and each blaze finds the prism that its hood is linked to");
        stage.scene.markAsFinished();
    }
}
