package io.github.ashrielv.thebrine.client.ponder;

import com.simibubi.create.AllItems;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.tether.BlazeTether;
import io.github.ashrielv.thebrine.compat.tether.LinkEntity;
import io.github.ashrielv.thebrine.compat.tether.TetherLink;
import io.github.ashrielv.thebrine.compat.tether.TetherParts;
import io.github.ashrielv.thebrine.pet.Mount;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.EntityElement;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3d;
import org.joml.Vector3d;

/** Turrets. Their blocks stay where they are, and only the picture of them turns. */
final class TetherScenes {
    private static final Mount WALL = Mount.of(AttachFace.WALL, Direction.NORTH);

    private TetherScenes() {
    }

    /** A turret whose nozzle points north as long as it rests, and how far it has turned. */
    static final class Turret {
        private final Stage stage;
        private final ElementLink<WorldSectionElement> section;
        private final BlockPos first, pylon, link;
        private final Vec3 pivot;
        private Vec3 angles = Vec3.ZERO;
        private double yaw, pitch;

        Turret(Stage stage, ElementLink<WorldSectionElement> section, BlockPos first, Vec3 pivot) {
            this(stage, section, first, first.north(3).above(), pivot);
        }

        Turret(Stage stage, ElementLink<WorldSectionElement> section, BlockPos first, BlockPos link, Vec3 pivot) {
            this.stage = stage;
            this.section = section;
            this.first = first;
            this.pylon = first.north();
            this.link = link;
            this.pivot = pivot;
            stage.world().configureCenterOfRotation(section, pivot);
        }

        /** First up by so many degrees, and then to the left. */
        private Matrix3d turned() {
            return new Matrix3d().rotateY(Math.toRadians(this.yaw)).rotateX(Math.toRadians(this.pitch));
        }

        void turn(double yaw, double pitch, int ticks) {
            this.yaw = yaw;
            this.pitch = pitch;
            // The scene does it the other way round, about the axes of the world.
            Vector3d angles = this.turned().getEulerAnglesXYZ(new Vector3d());
            Vec3 next = new Vec3(Math.toDegrees(angles.x), Math.toDegrees(angles.y), Math.toDegrees(angles.z));
            this.stage.world().rotateSection(this.section, next.x - this.angles.x, next.y - this.angles.y, next.z - this.angles.z, ticks);
            this.angles = next;
        }

        /** Where the nozzle is once it has turned. */
        Vec3 nozzle() {
            return this.where(new Vec3(this.first.getX() + 0.5, this.first.getY() + 0.5, this.first.getZ() - 3));
        }

        /** Where some place on it is once it has turned. */
        Vec3 where(Vec3 rests) {
            Vector3d at = this.turned().transform(new Vector3d(rests.x - this.pivot.x, rests.y - this.pivot.y, rests.z - this.pivot.z));
            return this.pivot.add(at.x, at.y, at.z);
        }

        /** Points it at something, or so many degrees above that. */
        void aim(Vec3 at, double above, int ticks) {
            Vec3 way = at.subtract(this.pivot);
            this.turn(Math.toDegrees(Math.atan2(-way.x, -way.z)), Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())) + above, ticks);
        }

        void signal(boolean on) {
            this.stage.set(this.link, TetherLink.POWERED, on);
        }

        void fire(int shots, ElementLink<EntityElement> target, Vec3 there) {
            this.stage.set(this.link, TetherLink.POWERED, true);
            for (int i = 0; i < shots; i++) {
                this.stage.power(this.pylon, false, 1);
                this.stage.fly(EntityType.SMALL_FIREBALL, this.nozzle(), there, 8, target);
                this.stage.idle(3);
            }
            this.stage.set(this.link, TetherLink.POWERED, false);
        }
    }

    private static Selection turret(SceneBuildingUtil util, BlockPos first) {
        return util.select().fromTo(first, first.north(3));
    }

    static void building(SceneBuilder builder, SceneBuildingUtil util) {
        Stage stage = new Stage(builder, util, "blaze_tether_building", "Building a Turret, Step by Step", 9);
        BlockPos tether = util.grid().at(4, 1, 6), first = tether.above(), link = first.north(3).above(), lever = tether.north(), cog = tether.west();
        Vec3 middle = util.vector().centerOf(tether), side = util.vector().blockSurface(tether, Direction.WEST);
        stage.say(70, util.vector().topOf(4, 0, 6), "A Blaze Tether turns a Blaze Prism into a turret. It is easiest to build in this order");
        ElementLink<EntityElement> flicker = stage.mob(Content.FLICKER.get(), util.vector().topOf(4, 0, 6), 160);
        stage.idle(15);
        stage.click(middle.add(0, 0.9, 0), 50).withItem(new ItemStack(TetherParts.BLAZE_TETHER_ITEM.get()));
        stage.say(60, middle, "1. Catch an ordinary Flicker with the empty tether");
        stage.remove(flicker);
        stage.burst(ParticleTypes.FLAME, middle, 12, 0.25, 0.03);
        stage.idle(10);
        stage.world().showSection(util.select().position(tether), Direction.DOWN);
        stage.idle(15);
        stage.say(50, middle, "2. Place it on the ground, a wall or a ceiling");
        ElementLink<WorldSectionElement> section = stage.world().showIndependentSection(util.select().position(first), Direction.DOWN);
        stage.idle(8);
        stage.world().showSectionAndMerge(util.select().position(first.north()), Direction.SOUTH, section);
        stage.idle(8);
        stage.world().showSectionAndMerge(util.select().fromTo(first.north(2), first.north(3)), Direction.SOUTH, section);
        stage.idle(15);
        stage.say(70, util.vector().centerOf(first.north(2)), "3. Build the turret on top of it, with a pylon and its prism");
        stage.scene.effects().indicateRedstone(first);
        stage.rise(first.north(), WALL, true);
        stage.say(80, util.vector().centerOf(first), "The pylon needs a signal of its own. A block of redstone in the turret will do");
        stage.scene.overlay().showOutline(PonderPalette.GREEN, "glue", util.select().fromTo(first, first.north()), 70);
        stage.scene.overlay().showControls(util.vector().topOf(first), Pointing.DOWN, 60).withItem(AllItems.SUPER_GLUE.asStack());
        stage.say(70, util.vector().centerOf(first), "4. Glue the block on the tether to the rest");
        stage.click(side, 40).withItem(new ItemStack(TetherParts.TETHER_LINK_ITEM.get()));
        stage.say(60, side, "5. Right-click the tether with a Flickering Link");
        stage.world().showSectionAndMerge(util.select().position(link), Direction.DOWN, section);
        stage.idle(15);
        stage.set(link, TetherLink.LINKED, true);
        stage.say(60, util.vector().centerOf(link), "6. Then put the link on the prism");
        stage.click(side, 50);
        stage.idle(15);
        Turret turret = new Turret(stage, section, first, util.vector().centerOf(first));
        stage.burst(ParticleTypes.FLAME, middle, 24, 0.35, 0.06);
        turret.turn(6, 4, 6);
        stage.idle(6);
        turret.turn(0, 0, 8);
        stage.say(80, side, "7. Right-click the tether with an empty hand. It assembles the turret into a sub-level");
        stage.world().showSection(util.select().position(cog), Direction.DOWN);
        stage.idle(15);
        spin(stage, util, tether, cog);
        stage.say(60, util.vector().centerOf(cog), "8. Drive the tether with a cogwheel. More speed means faster aiming");
        stage.world().showSection(util.select().position(lever), Direction.SOUTH);
        stage.idle(15);
        stage.lever(lever, true);
        stage.set(tether, BlazeTether.ACTIVE, true);
        stage.say(70, util.vector().centerOf(lever), "9. Last, power the side of the tether where it should aim");
        shootAt(stage, turret, util.vector().topOf(2, 0, 1), 0, null);
        turret.turn(0, 0, 15);
        stage.idle(20);
        stage.click(middle, 60).whileSneaking();
        stage.say(70, middle, "To rebuild a turret, sneak and right-click the tether first. This puts it back into the world");
        stage.scene.markAsFinished();
    }

    static void spin(Stage stage, SceneBuildingUtil util, BlockPos holder, BlockPos cog) {
        stage.world().setKineticSpeed(util.select().position(cog), 32);
        stage.world().setKineticSpeed(util.select().position(holder), -32);
    }

    /** All that the first scene builds, as fast as possible. */
    private static Turret ready(Stage stage, SceneBuildingUtil util, BlockPos tether) {
        BlockPos first = tether.above(), link = first.north(3).above();
        stage.world().showSection(util.select().position(tether).add(util.select().position(tether.east())), Direction.DOWN);
        ElementLink<WorldSectionElement> section = stage.world().showIndependentSection(turret(util, first).add(util.select().position(link)), Direction.DOWN);
        stage.set(link, TetherLink.LINKED, true);
        spin(stage, util, tether, tether.east());
        stage.rise(first.north(), WALL, true);
        return new Turret(stage, section, first, util.vector().centerOf(first));
    }

    static void aiming(SceneBuilder builder, SceneBuildingUtil util) {
        Stage stage = new Stage(builder, util, "blaze_tether_aiming", "Redstone and Settings of a Turret", 9);
        BlockPos tether = util.grid().at(4, 1, 6), lever = tether.north();
        Vec3 pivot = util.vector().centerOf(tether.above());
        Turret turret = ready(stage, util, tether);
        stage.world().showSection(util.select().position(lever), Direction.SOUTH);
        stage.idle(15);
        stage.lever(lever, true);
        stage.set(tether, BlazeTether.ACTIVE, true);
        stage.say(80, util.vector().centerOf(lever), "The tether needs a strong signal, such as from a lever, button or repeater. Dust is too weak");
        // Two lines that start at the same place would be the same one to it.
        stage.scene.overlay().showBigLine(PonderPalette.GREEN, pivot, pivot.add(-4, 0, -4), 80);
        stage.scene.overlay().showBigLine(PonderPalette.GREEN, pivot.add(4, 0, -4), pivot, 80);
        stage.say(80, util.vector().topOf(4, 0, 1), "It aims toward the powered side, within an arc of 90 degrees");
        stage.scene.overlay().showBigLine(PonderPalette.OUTPUT, pivot, pivot.add(-1.5, 0, -4), 70);
        stage.scene.overlay().showBigLine(PonderPalette.OUTPUT, pivot.add(1.5, 0, -4), pivot, 70);
        stage.say(70, util.vector().topOf(4, 0, 1), "Weaker signals make this arc narrower");
        stage.say(70, util.vector().blockSurface(tether, Direction.WEST), "You can power several sides. It ignores signals from above and below");
        shootAt(stage, turret, util.vector().topOf(1, 0, 2), 50, "When it has a target, the link fires the prism. No other wiring is needed");
        shootAt(stage, turret, util.vector().topOf(7, 0, 1), 0, null);
        turret.turn(0, 0, 15);
        stage.idle(20);
        Vec3 panel = util.vector().blockSurface(tether, Direction.WEST).add(0, -0.35, 0);
        stage.scene.overlay().showFilterSlotInput(panel.add(0, 0, 0.2), Direction.WEST, 180);
        stage.scene.overlay().showFilterSlotInput(panel.add(0, 0, -0.2), Direction.WEST, 180);
        stage.say(80, panel, "One panel at its base chooses who aims: the turret itself, or you by hand");
        stage.say(80, panel, "The other chooses whether it also fires, or only aims");
        stage.click(util.vector().blockSurface(tether, Direction.WEST), 60);
        stage.say(80, util.vector().blockSurface(tether, Direction.WEST), "By hand, right-click the tether to take over. Attack to fire, and sneak to let go");
        stage.scene.markAsFinished();
    }

    static void choosing(SceneBuilder builder, SceneBuildingUtil util) {
        Stage stage = new Stage(builder, util, "tether_link_choosing", "Choosing Targets with a Flickering Link", 9);
        BlockPos tether = util.grid().at(4, 1, 6), lever = tether.north(), link = tether.above().north(3).above();
        Turret turret = ready(stage, util, tether);
        stage.world().showSection(util.select().position(lever), Direction.SOUTH);
        stage.lever(lever, true);
        stage.set(tether, BlazeTether.ACTIVE, true);
        stage.idle(10);
        // The same places as in LinkSlot.
        Vec3 low = util.vector().topOf(link.below()).add(0, 0.19, 0), upper = low.add(0, 0, 0.125), lower = low.add(0, 0, -0.1875);
        stage.say(70, util.vector().centerOf(link), "The link on the prism decides what the turret aims at");
        stage.scene.overlay().showOutline(PonderPalette.BLUE, "link", util.select().position(link), 90);
        stage.click(upper, 80);
        stage.say(90, upper, "The upper slot chooses the kind of target, such as hostile mobs, everybody or sub-levels");
        stage.say(70, upper, "Which choices there are depends on the blaze in the prism");
        Vec3 left = util.vector().topOf(1, 0, 2), right = util.vector().topOf(6, 0, 1);
        ElementLink<EntityElement> husk = stage.mob(EntityType.HUSK, left, 0), zombie = stage.mob(EntityType.ZOMBIE, right, 0);
        stage.idle(10);
        ItemStack egg = new ItemStack(Items.ZOMBIE_SPAWN_EGG);
        stage.click(lower, 50).withItem(egg);
        stage.idle(10);
        stage.world().setFilterData(util.select().position(link), LinkEntity.class, egg);
        stage.note(90, lower, "The lower slot is a filter. With a spawn egg, it only aims at that kind of mob");
        stage.idle(30);
        shootAt(stage, turret, right, zombie);
        stage.idle(20);
        stage.click(lower, 70).withItem(new ItemStack(Items.IRON_BLOCK));
        stage.say(80, lower, "A block makes it aim at such blocks, or at those parts of a sub-level");
        stage.click(lower, 60).withItem(new ItemStack(Items.PLAYER_HEAD));
        stage.say(70, lower, "The head of a player stands for that player");
        ItemStack list = AllItems.FILTER.asStack();
        stage.click(lower, 70).withItem(list);
        stage.world().setFilterData(util.select().position(link), LinkEntity.class, list);
        stage.say(80, lower, "A List Filter holds several of these. Set it to deny to spare them instead");
        shootAt(stage, turret, left, husk);
        turret.turn(0, 0, 15);
        stage.idle(20);
        stage.scene.effects().indicateRedstone(link);
        stage.say(80, util.vector().centerOf(link), "While it fires, the link also emits a strong signal to all sides");
        stage.scene.overlay().showControls(util.vector().topOf(link), Pointing.DOWN, 60).rightClick().withItem(AllItems.WRENCH.asStack());
        for (int i = 14; i > 11; i--) {
            stage.set(link, TetherLink.STRENGTH, i);
            stage.idle(8);
        }
        stage.say(70, util.vector().centerOf(link), "Each click with a wrench makes this signal weaker by one");
        stage.scene.markAsFinished();
    }

    /** Somebody new comes, and does not stay for long. */
    private static void shootAt(Stage stage, Turret turret, Vec3 foot, int ticks, String text) {
        ElementLink<EntityElement> husk = stage.mob(EntityType.HUSK, foot, 0);
        stage.idle(8);
        if (text != null) stage.note(ticks + 30, turret.nozzle(), text);
        shootAt(stage, turret, foot, husk);
    }

    private static void shootAt(Stage stage, Turret turret, Vec3 foot, ElementLink<EntityElement> mob) {
        Vec3 chest = foot.add(0, 1.1, 0), way = chest.subtract(turret.pivot);
        turret.turn(Math.toDegrees(Math.atan2(-way.x, -way.z)), Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())), 14);
        stage.idle(15);
        turret.fire(5, mob, chest);
        stage.defeat(mob, chest);
        stage.idle(20);
    }

    /** A turret on the side of a column, and the seeker under that. */
    private record Tower(BlockPos seeker, BlockPos tether, BlockPos first, BlockPos link, BlockPos cog, Vec3 pivot) {
        static Tower of(SceneBuildingUtil util) {
            BlockPos seeker = util.grid().at(4, 1, 5), tether = util.grid().at(5, 3, 5);
            // Both turn about a point on the axis of the seeker that is as high as the tether.
            return new Tower(seeker, tether, tether.east(), seeker.north(), seeker.west(), util.vector().centerOf(4, 3, 5));
        }

        Selection column(SceneBuildingUtil util) {
            return util.select().fromTo(this.seeker.above(), this.seeker.above(3));
        }

        /** The tether, and what makes it turn and look. */
        Selection holder(SceneBuildingUtil util) {
            return util.select().position(this.tether).add(util.select().position(this.tether.north())).add(util.select().position(this.tether.above()));
        }

        Selection top(SceneBuildingUtil util) {
            return turret(util, this.first).add(util.select().position(this.first.north(3).above()));
        }

        void wake(Stage stage, SceneBuildingUtil util) {
            stage.world().setKineticSpeed(util.select().position(this.tether.above()).add(util.select().position(this.seeker.above(3))), 32);
            stage.world().setKineticSpeed(util.select().position(this.tether), -32);
            stage.lever(this.tether.north(), true);
            stage.set(this.tether, BlazeTether.ACTIVE, true);
            stage.set(this.first.north(3).above(), TetherLink.LINKED, true);
        }

        void look(Stage stage, SceneBuildingUtil util) {
            stage.set(this.link, TetherLink.LINKED, true);
            stage.set(this.seeker, BlazeTether.ACTIVE, true);
            spin(stage, util, this.seeker, this.cog);
        }
    }

    static void stacking(SceneBuilder builder, SceneBuildingUtil util) {
        Stage stage = new Stage(builder, util, "blaze_seeker_building", "Building on a Blaze Seeker", 9);
        stage.scene.scaleSceneView(0.9F);
        Tower tower = Tower.of(util);
        Vec3 side = util.vector().blockSurface(tower.seeker, Direction.WEST), tether = util.vector().centerOf(tower.tether);
        stage.world().showSection(util.select().position(tower.seeker), Direction.DOWN);
        stage.idle(15);
        stage.say(80, util.vector().centerOf(tower.seeker), "A Blaze Seeker turns a whole Blaze Tether, so its turret can aim all the way round");
        stage.say(70, util.vector().centerOf(tower.seeker), "1. Catch a Flicker with it, as with a tether, and place it");
        ElementLink<WorldSectionElement> platform = stage.world().showIndependentSection(tower.column(util), Direction.DOWN);
        stage.world().configureCenterOfRotation(platform, tower.pivot);
        stage.idle(8);
        stage.world().showSectionAndMerge(tower.holder(util), Direction.EAST, platform);
        stage.idle(15);
        stage.say(80, tether, "2. Build a column on it, with a tether on the side. The tether then takes care of the height");
        stage.scene.overlay().showOutline(PonderPalette.GREEN, "glue", tower.column(util).add(tower.holder(util)), 80);
        stage.say(80, util.vector().centerOf(tower.seeker.above(3)), "Its drive and its lever have to turn along with it, so glue them all together");
        ElementLink<WorldSectionElement> section = stage.world().showIndependentSection(tower.top(util), Direction.EAST);
        stage.world().configureCenterOfRotation(section, tower.pivot);
        stage.idle(20);
        stage.rise(tower.first.north(), WALL, true);
        stage.say(70, util.vector().centerOf(tower.first.north(2)), "3. Finish the turret with its Flickering Link, as on any tether");
        stage.click(tether, 50);
        stage.idle(10);
        stage.burst(ParticleTypes.FLAME, tether, 20, 0.35, 0.06);
        stage.say(70, tether, "4. Right-click the tether with an empty hand to assemble the turret");
        tower.wake(stage, util);
        stage.click(side, 50);
        stage.idle(10);
        stage.burst(ParticleTypes.FLAME, util.vector().centerOf(tower.seeker), 20, 0.35, 0.06);
        stage.say(70, side, "5. Then do the same with the seeker. Always assemble the tether first");
        stage.click(tether, 50).withItem(new ItemStack(TetherParts.TETHER_LINK_ITEM.get()));
        stage.say(70, tether, "6. Right-click the tether with another Flickering Link");
        stage.world().showSection(util.select().position(tower.link), Direction.SOUTH);
        stage.idle(15);
        stage.set(tower.link, TetherLink.LINKED, true);
        stage.say(70, util.vector().centerOf(tower.link), "7. Put this one on the side of the seeker where it should look");
        stage.world().showSection(util.select().position(tower.cog), Direction.DOWN);
        stage.idle(15);
        tower.look(stage, util);
        stage.say(60, util.vector().centerOf(tower.cog), "8. Drive the seeker with a cogwheel, too");
        stage.scene.markAsFinished();
    }

    static void seeking(SceneBuilder builder, SceneBuildingUtil util) {
        Stage stage = new Stage(builder, util, "blaze_seeker_turning", "Redstone and Settings of a Seeker", 9);
        stage.scene.scaleSceneView(0.9F);
        Tower tower = Tower.of(util);
        stage.world().showSection(util.select().position(tower.seeker).add(util.select().position(tower.cog)).add(util.select().position(tower.link)), Direction.DOWN);
        ElementLink<WorldSectionElement> platform = stage.world().showIndependentSection(tower.column(util).add(tower.holder(util)), Direction.DOWN);
        stage.world().configureCenterOfRotation(platform, tower.pivot);
        ElementLink<WorldSectionElement> section = stage.world().showIndependentSection(tower.top(util), Direction.DOWN);
        Turret turret = new Turret(stage, section, tower.first, tower.pivot);
        stage.idle(15);
        tower.wake(stage, util);
        tower.look(stage, util);
        stage.rise(tower.first.north(), WALL, true);
        stage.say(80, util.vector().centerOf(tower.link), "A seeker looks for targets on the side with its link, within an arc of 90 degrees");
        seek(stage, turret, platform, util.vector().topOf(1, 0, 1), 0, "The seeker turns to the side, and the tether up and down");
        seek(stage, turret, platform, util.vector().topOf(7, 0, 0), turret.yaw, null);
        double before = turret.yaw;
        turret.turn(0, 0, 20);
        stage.world().rotateSection(platform, 0, -before, 0, 20);
        stage.idle(25);
        Vec3 side = util.vector().blockSurface(tower.seeker, Direction.WEST);
        stage.say(80, side, "Strong signals on its other sides add those directions. Weaker ones have narrower arcs");
        stage.scene.overlay().showOutline(PonderPalette.RED, "tether", util.select().position(tower.tether), 80);
        stage.say(80, util.vector().centerOf(tower.tether), "The tether keeps a signal of its own, but leave at least one of its sides without");
        stage.scene.overlay().showOutline(PonderPalette.BLUE, "link", util.select().position(tower.link), 80);
        stage.say(80, util.vector().centerOf(tower.link), "The link on the seeker has the same two slots as the one on the prism");
        stage.scene.overlay().showOutline(PonderPalette.BLUE, "panel", util.select().position(tower.seeker), 80);
        stage.say(80, util.vector().centerOf(tower.seeker), "The panel at its base chooses whether seeker and tether may lean over, or only turn");
        stage.scene.markAsFinished();
    }

    private static void seek(Stage stage, Turret turret, ElementLink<WorldSectionElement> platform, Vec3 foot, double before, String text) {
        ElementLink<EntityElement> husk = stage.mob(EntityType.HUSK, foot, 0);
        stage.idle(8);
        Vec3 chest = foot.add(0, 1.1, 0), way = chest.subtract(turret.pivot);
        // The nozzle is two blocks to the right of the axis.
        double far = way.horizontalDistance(), yaw = Math.toDegrees(Math.atan2(-way.x, -way.z) + Math.asin(2 / far)), pitch = Math.toDegrees(Math.atan2(way.y, Math.sqrt(far * far - 4)));
        turret.turn(yaw, 0, 20);
        stage.world().rotateSection(platform, 0, yaw - before, 0, 20);
        if (text != null) stage.note(70, turret.nozzle(), text);
        stage.idle(22);
        turret.turn(yaw, pitch, 8);
        stage.idle(10);
        turret.fire(5, husk, chest);
        stage.defeat(husk, chest);
        stage.idle(15);
        turret.turn(yaw, 0, 8);
        stage.idle(10);
    }
}
