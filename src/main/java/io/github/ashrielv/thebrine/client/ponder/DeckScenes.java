package io.github.ashrielv.thebrine.client.ponder;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.client.metal.Ease;
import io.github.ashrielv.thebrine.compat.tether.BlazeTether;
import io.github.ashrielv.thebrine.compat.tether.TetherLink;
import io.github.ashrielv.thebrine.compat.tether.TetherParts;
import io.github.ashrielv.thebrine.deck.FlickeringHelm;
import io.github.ashrielv.thebrine.deck.HelmEntity;
import io.github.ashrielv.thebrine.client.ponder.TetherScenes.Turret;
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
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** What one puts on a turret to aim with something else, and what one steers it with. */
final class DeckScenes {
    private static final Mount WALL = Mount.of(AttachFace.WALL, Direction.NORTH);

    /** How far to the side one has to go to see below a barrel, in degrees. */
    private static final float TURN = -40;

    private DeckScenes() {
    }

    static void glass(SceneBuilder builder, SceneBuildingUtil util) {
        Stage stage = new Stage(builder, util, "sparkling_foolglass_aiming", "Aiming Other Weapons with a Foolglass", 9);
        stage.scene.scaleSceneView(0.8F);
        stage.scene.setSceneOffsetY(-1);
        BlockPos tether = util.grid().at(4, 1, 6), first = tether.above(), glass = first.north(), link = glass.above(), weapon = first.above(2), lever = tether.north(), cog = tether.east();
        Vec3 middle = util.vector().centerOf(glass), pivot = util.vector().centerOf(first), side = util.vector().blockSurface(tether, Direction.WEST);
        Vec3 ground = util.vector().topOf(4, 0, 5);
        ElementLink<EntityElement> sparkling = stage.mob(Content.SPARKLING.get(), ground, 160);
        stage.idle(15);
        stage.click(ground.add(0, 0.7, 0), 50).withItem(new ItemStack(Content.FOOLGLASS_ITEM.get()));
        stage.say(70, ground.add(0, 0.3, 0), "Right-click a sparkling with an empty Sparkling Foolglass to catch it");
        stage.remove(sparkling);
        stage.burst(ParticleTypes.FLAME, ground.add(0, 0.3, 0), 10, 0.2, 0.03);
        stage.idle(10);
        stage.world().showSection(util.select().position(tether).add(util.select().position(cog)), Direction.DOWN);
        stage.idle(8);
        ElementLink<WorldSectionElement> section = stage.world().showIndependentSection(util.select().fromTo(first, first.above()), Direction.DOWN);
        stage.idle(8);
        stage.world().showSectionAndMerge(util.select().position(glass), Direction.SOUTH, section);
        stage.idle(15);
        stage.say(80, middle, "On a Blaze Tether it takes the place of a prism, and needs no pylon and no redstone. Its cap points at the target");
        stage.world().showSectionAndMerge(util.select().position(weapon), Direction.DOWN, section);
        stage.idle(10);
        stage.say(70, util.vector().centerOf(weapon), "So a tether can aim with any other weapon. Point that the same way as the glass");
        stage.click(side, 40).withItem(new ItemStack(TetherParts.TETHER_LINK_ITEM.get()));
        stage.idle(30);
        stage.world().showSectionAndMerge(util.select().position(link), Direction.DOWN, section);
        stage.idle(15);
        stage.set(link, TetherLink.LINKED, true);
        stage.say(70, util.vector().centerOf(link), "Right-click the tether with a Flickering Link, and put that on the glass");
        stage.scene.overlay().showOutline(PonderPalette.GREEN, "glue", util.select().fromTo(first, weapon).add(util.select().position(glass)), 60);
        stage.click(side, 50);
        stage.idle(10);
        stage.burst(ParticleTypes.FLAME, util.vector().centerOf(tether), 20, 0.35, 0.06);
        stage.say(70, side, "Glue it all together and assemble the turret with an empty hand, as usual");
        Turret turret = new Turret(stage, section, first, link, pivot);
        TetherScenes.spin(stage, util, tether, cog);
        stage.world().showSection(util.select().position(lever), Direction.SOUTH);
        stage.idle(12);
        stage.lever(lever, true);
        stage.set(tether, BlazeTether.ACTIVE, true);
        Vec3 mouth = new Vec3(weapon.getX() + 0.5, weapon.getY() + 0.5, weapon.getZ() - 0.1);
        Vec3 foot = util.vector().topOf(1, 0, 1), chest = foot.add(0, 1, 0);
        ElementLink<EntityElement> husk = stage.mob(EntityType.HUSK, foot, 0);
        stage.idle(8);
        turret.aim(chest, 0, 15);
        stage.idle(17);
        turret.signal(true);
        stage.scene.effects().indicateRedstone(link);
        stage.note(80, turret.where(util.vector().centerOf(link)), "As soon as the glass points at a target, the link emits its signal. That can set off the weapon");
        Vec3 from = turret.where(mouth);
        // Not far enough.
        shot(stage, from, foot.add(1.1, 0.1, 1.5), 0.25, 9);
        turret.signal(false);
        stage.idle(75);
        stage.say(60, foot.add(1.1, 0, 1.5), "The shots of many weapons drop on their way");
        Vec3 panel = turret.where(new Vec3(glass.getX() + 0.15, glass.getY() + 0.5, glass.getZ() + 0.875));
        stage.scene.overlay().showFilterSlotInput(panel, Direction.WEST, 80);
        stage.note(80, panel, "Set an arc on the panel at the base of the glass. It then aims so many degrees above its targets");
        stage.idle(30);
        turret.aim(chest, 25, 20);
        stage.idle(60);
        turret.signal(true);
        shot(stage, turret.where(mouth), chest, 1.5, 14);
        stage.defeat(husk, chest);
        stage.idle(10);
        turret.signal(false);
        stage.idle(20);
        stage.scene.markAsFinished();
    }

    static void soulGlass(SceneBuilder builder, SceneBuildingUtil util) {
        Stage stage = new Stage(builder, util, "sparkling_foolglass_leading", "Hitting Moving Targets with a Soul Sparkling", 9);
        stage.scene.scaleSceneView(0.8F);
        stage.scene.setSceneOffsetY(-1);
        BlockPos tether = util.grid().at(4, 1, 6), first = tether.above(), glass = first.north(), other = glass.west(), link = glass.above(), weapon = first.above(2), lever = tether.north(), cog = tether.east();
        Vec3 pivot = util.vector().centerOf(first);
        stage.world().showSection(util.select().position(tether).add(util.select().position(cog)), Direction.DOWN);
        stage.idle(5);
        ElementLink<WorldSectionElement> section = stage.world().showIndependentSection(util.select().fromTo(first, weapon).add(util.select().position(glass)).add(util.select().position(link)), Direction.DOWN);
        Turret turret = new Turret(stage, section, first, link, pivot);
        stage.set(link, TetherLink.LINKED, true);
        TetherScenes.spin(stage, util, tether, cog);
        stage.world().showSection(util.select().position(lever), Direction.SOUTH);
        stage.idle(12);
        stage.lever(lever, true);
        stage.set(tether, BlazeTether.ACTIVE, true);
        stage.say(70, util.vector().centerOf(glass), "With a soul sparkling in it, a foolglass is for targets that move");
        Vec3 mouth = new Vec3(weapon.getX() + 0.5, weapon.getY() + 0.5, weapon.getZ() - 0.1), chest = new Vec3(0, 1, 0);
        Vec3 right = util.vector().topOf(7, 0, 1), way = new Vec3(-2.2, 0, 0), left = right.add(way.scale(2));
        ElementLink<EntityElement> husk = stage.mob(EntityType.HUSK, right, 90);
        stage.idle(8);
        turret.aim(right.add(chest), 0, 12);
        stage.idle(15);
        // Right at it, so it is gone by then.
        turret.signal(true);
        shot(stage, turret.where(mouth), right.add(chest), 0, 16, husk, way);
        turret.signal(false);
        stage.idle(10);
        Vec3 panel = turret.where(new Vec3(glass.getX() + 0.15, glass.getY() + 0.5, glass.getZ() + 0.875));
        stage.scene.overlay().showFilterSlotInput(panel, Direction.WEST, 80);
        stage.say(80, panel, "Set the velocity of your projectiles on its panel, in blocks per second");
        turret.aim(left.add(chest), 0, 15);
        stage.note(70, turret.where(mouth), "It then aims where the target will be when they arrive");
        stage.idle(20);
        turret.signal(true);
        shot(stage, turret.where(mouth), left.add(chest), 0, 16, husk, way);
        stage.defeat(husk, left.add(chest));
        turret.signal(false);
        stage.idle(40);
        turret.turn(0, 0, 15);
        stage.idle(20);
        stage.world().showSectionAndMerge(util.select().fromTo(other, other.south()), Direction.EAST, section);
        stage.idle(15);
        stage.say(70, util.vector().centerOf(other), "An ordinary sparkling sets how far above the target to aim, for shots that drop");
        stage.scene.overlay().showOutline(PonderPalette.GREEN, "both", util.select().fromTo(other, glass), 80);
        stage.say(80, util.vector().centerOf(link), "Put both side by side, and a Flickering Link on either of them uses both settings");
        stage.say(80, util.vector().blockSurface(glass, Direction.DOWN), "Redstone into the bottom of a glass controls how much of its setting it uses. Without any, it uses none");
        stage.scene.markAsFinished();
    }

    /** Something heavy that drops on its way, and how far it rises above the straight line before that. */
    private static void shot(Stage stage, Vec3 from, Vec3 to, double high, int ticks) {
        shot(stage, from, to, high, ticks, null, Vec3.ZERO);
    }

    /** @param mob somebody who walks that far in the meantime, or null */
    private static void shot(Stage stage, Vec3 from, Vec3 to, double high, int ticks, @Nullable ElementLink<EntityElement> mob, Vec3 way) {
        ElementLink<EntityElement> ball = stage.world().createEntity(level -> {
            Snowball one = EntityType.SNOWBALL.create(level);
            one.setItem(new ItemStack(Items.COAL_BLOCK));
            one.setNoGravity(true);
            one.moveTo(from.x, from.y, from.z, 0, 0);
            return one;
        });
        stage.burst(ParticleTypes.SMOKE, from, 8, 0.08, 0.03);
        for (int i = 1; i <= ticks; i++) {
            double part = (double) i / ticks;
            Vec3 at = from.lerp(to, part).add(0, high * 4 * part * (1 - part), 0);
            if (mob != null) stage.world().modifyEntity(mob, one -> one.setPos(one.position().add(way.scale(1.0 / ticks))));
            stage.idle(1);
            stage.world().modifyEntity(ball, one -> {
                one.setDeltaMovement(Vec3.ZERO);
                one.setPos(at);
            });
        }
        stage.remove(ball);
        stage.burst(ParticleTypes.SMOKE, to, 10, 0.15, 0.03);
    }

    static void helm(SceneBuilder builder, SceneBuildingUtil util) {
        Stage stage = new Stage(builder, util, "flickering_helm_steering", "Steering Turrets with a Flickering Helm", 9);
        stage.scene.scaleSceneView(0.9F);
        BlockPos helm = util.grid().at(4, 1, 2), left = util.grid().at(2, 1, 7), right = util.grid().at(6, 1, 7);
        Vec3 middle = util.vector().centerOf(helm), top = util.vector().topOf(helm);
        ElementLink<EntityElement> flicker = stage.mob(Content.FLICKER.get(), util.vector().topOf(4, 0, 2), 160);
        stage.idle(15);
        stage.click(middle.add(0, 0.9, 0), 50).withItem(new ItemStack(Content.FLICKERING_HELM_ITEM.get()));
        stage.say(70, middle, "Right-click an ordinary Flicker with an empty Flickering Helm to catch it");
        stage.remove(flicker);
        stage.burst(ParticleTypes.FLAME, middle, 12, 0.25, 0.03);
        stage.idle(10);
        stage.world().showSection(util.select().position(helm), Direction.DOWN);
        stage.idle(15);
        stage.scene.overlay().showOutline(PonderPalette.RED, "room", util.select().position(helm.above()), 70);
        stage.say(70, util.vector().centerOf(helm.above()), "Leave the block above it free, as its cage rises into that");
        Turret one = turret(stage, util, left);
        stage.say(60, util.vector().centerOf(left.above()), "It steers Blaze Tethers that already hold their turrets");
        ItemStack item = new ItemStack(TetherParts.TETHER_LINK_ITEM.get());
        stage.click(top, 50).withItem(item);
        stage.say(60, middle, "Right-click the helm with a Flickering Link");
        // The barrel is in the way of the side below it.
        stage.scene.rotateCameraY(TURN);
        stage.idle(15);
        link(stage, util, left);
        stage.say(80, util.vector().centerOf(left.north()), "Then put the link on the side of the tether where it should aim. This also sets the tether to aim by hand");
        stage.say(80, util.vector().blockSurface(left, Direction.WEST), "To add more directions, power other sides of the tether, as usual");
        stage.scene.rotateCameraY(-TURN);
        Turret other = turret(stage, util, right);
        link(stage, util, right);
        stage.say(70, util.vector().centerOf(right.north()), "One helm can steer as many tethers as you like");
        stage.click(top, 50);
        stage.idle(10);
        stage.set(helm, FlickeringHelm.RAISED, true);
        stage.idle(15);
        Vec3 wheel = util.vector().centerOf(helm.above());
        stage.say(70, wheel, "Right-click the helm with an empty hand to take over all of them");
        Vec3 near = util.vector().topOf(1, 0, 0).add(0, 1.1, 0), far = util.vector().topOf(7, 0, 0).add(0, 1.1, 0);
        ElementLink<EntityElement> husk = stage.mob(EntityType.HUSK, near.add(0, -1.1, 0), 0), zombie = stage.mob(EntityType.ZOMBIE, far.add(0, -1.1, 0), 0);
        stage.idle(8);
        stage.note(80, wheel, "The rods turn with your view, and every turret aims at the spot that you look at");
        look(stage, helm, 180, 130, near, one, other);
        volley(stage, near, husk, one, other);
        stage.idle(30);
        stage.note(70, one.nozzle(), "Attack to fire all of them at once");
        look(stage, helm, 130, 230, far, one, other);
        volley(stage, far, zombie, one, other);
        stage.idle(40);
        look(stage, helm, 230, 180, util.vector().centerOf(4, 2, -20), one, other);
        stage.say(80, util.vector().centerOf(left), "A Blaze Seeker below a tether turns along to help it. It needs no link to the helm");
        stage.scene.overlay().showControls(wheel.add(0, 0.6, 0), Pointing.DOWN, 50).whileSneaking();
        stage.idle(10);
        stage.set(helm, FlickeringHelm.RAISED, false);
        stage.say(70, middle, "Sneak or walk away from the helm to let go");
        stage.scene.markAsFinished();
    }

    private static Turret turret(Stage stage, SceneBuildingUtil util, BlockPos tether) {
        BlockPos first = tether.above(), cog = tether.east();
        stage.world().showSection(util.select().position(tether).add(util.select().position(cog)), Direction.DOWN);
        ElementLink<WorldSectionElement> section = stage.world().showIndependentSection(util.select().fromTo(first, first.north(3)).add(util.select().position(first.north(3).above())), Direction.DOWN);
        stage.set(first.north(3).above(), TetherLink.LINKED, true);
        TetherScenes.spin(stage, util, tether, cog);
        stage.rise(first.north(), WALL, true);
        return new Turret(stage, section, first, util.vector().centerOf(first));
    }

    private static void link(Stage stage, SceneBuildingUtil util, BlockPos tether) {
        stage.world().showSection(util.select().position(tether.north()), Direction.SOUTH);
        stage.idle(15);
        stage.set(tether.north(), TetherLink.LINKED, true);
        stage.set(tether, BlazeTether.ACTIVE, true);
    }

    /** Somebody at the helm turns around, and everything follows. */
    private static void look(Stage stage, BlockPos helm, float from, float to, Vec3 at, Turret... turrets) {
        int ticks = 25;
        for (Turret turret : turrets) turret.aim(at, 0, ticks);
        for (int i = 1; i <= ticks; i++) {
            float yaw = Mth.lerp(Ease.smooth((float) i / ticks, 0, 1), from, to);
            stage.act(level -> {
                if (level.getBlockEntity(helm) instanceof HelmEntity one) one.look(yaw, 8);
            });
            stage.idle(1);
        }
        stage.idle(5);
    }

    private static void volley(Stage stage, Vec3 at, ElementLink<EntityElement> mob, Turret... turrets) {
        for (Turret turret : turrets) turret.fire(3, mob, at);
        stage.defeat(mob, at);
    }
}
