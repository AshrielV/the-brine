package io.github.ashrielv.thebrine.client.ponder;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.entity.Flicker;
import io.github.ashrielv.thebrine.metal.Glint;
import io.github.ashrielv.thebrine.metal.Metal;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.EntityElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** How to get blazes, and how to get them back. */
final class FlickerScenes {
    /** Out of the pool, and in the middle of it. */
    private static final Vec3 SHORE = new Vec3(1.2, 1, 1.4), BATH = new Vec3(3, 0.45, 3);
    private static final float LOOK = 150;

    private FlickerScenes() {
    }

    private static Vec3 middle(Vec3 foot) {
        return foot.add(0, 0.6, 0);
    }

    /** Somebody turns into somebody else. */
    private static ElementLink<EntityElement> turn(Stage stage, ElementLink<EntityElement> before, EntityType<?> after, Vec3 foot, ParticleOptions fire) {
        stage.remove(before);
        stage.burst(fire, middle(foot), 36, 0.3, 0.05);
        return stage.mob(after, foot, LOOK);
    }

    private static void douse(Stage stage, ElementLink<EntityElement> mob, Vec3 foot, boolean doused) {
        stage.world().modifyEntity(mob, one -> ((Flicker) one).setDoused(doused));
        if (!doused) return;
        stage.burst(ParticleTypes.CLOUD, middle(foot), 10, 0.25, 0.03);
        stage.burst(ParticleTypes.SPLASH, middle(foot), 20, 0.3, 0.1);
    }

    static void taming(SceneBuilder builder, SceneBuildingUtil util) {
        Stage stage = new Stage(builder, util, "flicker_taming", "Taming a Flicker", 5);
        Vec3 shore = middle(SHORE), above = SHORE.add(0, 1.4, 0);
        ItemStack water = new ItemStack(Items.WATER_BUCKET), lava = new ItemStack(Items.LAVA_BUCKET);
        ElementLink<EntityElement> flicker = stage.mob(Content.FLICKER.get(), BATH, LOOK);
        stage.idle(20);
        stage.say(70, middle(BATH), "Wild Flickers live in lava pools of the Overworld");
        stage.glide(flicker, SHORE.subtract(BATH).add(0, 0.2, 0), 16);
        stage.glide(flicker, new Vec3(0, -0.2, 0), 4);
        stage.click(above, 50).withItem(water);
        stage.idle(12);
        douse(stage, flicker, SHORE, true);
        stage.say(80, shore, "Lure one out of the lava, and put it out with a bucket of water");
        stage.click(above, 50).withItem(lava);
        stage.idle(12);
        douse(stage, flicker, SHORE, false);
        stage.burst(ParticleTypes.FLAME, shore, 14, 0.25, 0.03);
        stage.burst(ParticleTypes.HEART, shore.add(0, 0.5, 0), 6, 0.35, 0);
        stage.say(70, shore, "Light it again with a bucket of lava, and it is yours");
        stage.click(above, 60);
        stage.say(70, shore, "Right-click it to make it stay or follow you. Sneak as well to let it wander around");
        stage.note(80, shore, "More lava makes it grow. After ten buckets, counting the first, it is a tame blaze");
        for (int i = 0; i < 4; i++) {
            stage.click(above, 14).withItem(lava);
            stage.idle(10);
            stage.burst(ParticleTypes.LAVA, shore, 4, 0.2, 0);
            stage.burst(ParticleTypes.FLAME, shore, 10, 0.25, 0.03);
            stage.idle(10);
        }
        ElementLink<EntityElement> blaze = turn(stage, flicker, EntityType.BLAZE, SHORE, ParticleTypes.FLAME);
        stage.idle(40);
        stage.click(above.add(0, 0.6, 0), 50).withItem(water);
        stage.idle(12);
        turn(stage, blaze, Content.FLICKER.get(), SHORE, ParticleTypes.CLOUD);
        stage.say(80, shore, "A bucket of water turns any blaze back into a Flicker. Yours stay tame");
        stage.say(80, shore, "Wild blazes also cool down to Flickers after 15 seconds outside of the Nether");
        stage.scene.markAsFinished();
    }

    static void metals(SceneBuilder builder, SceneBuildingUtil util) {
        Stage stage = new Stage(builder, util, "flicker_metals", "Flickers and Blazes of Metal", 5);
        // Without any mod that has these, there is only lava to see. But the words are always the same.
        Metal there = Stage.molten(Metal.COPPER, Metal.GOLD), metal = there == null ? Metal.COPPER : there, second = Stage.molten(metal == Metal.GOLD ? Metal.IRON : Metal.GOLD), other = second == null || second == metal ? Metal.GOLD : second;
        ItemStack bucket = new ItemStack(there == null ? Items.LAVA_BUCKET : Stage.source(metal).getBucket()), otherBucket = new ItemStack(Stage.source(other) == null ? Items.LAVA_BUCKET : Stage.source(other).getBucket()), water = new ItemStack(Items.WATER_BUCKET);
        ParticleOptions fire = Glint.flame(metal, 1), otherFire = Glint.flame(other, 1);
        Vec3 shore = middle(SHORE), above = SHORE.add(0, 1.4, 0);
        if (there != null) stage.world().setBlocks(util.select().fromTo(2, 0, 2, 3, 0, 3), Stage.pool(metal), false);
        ElementLink<EntityElement> flicker = stage.mob(Content.FLICKER.get(), SHORE, LOOK);
        stage.idle(20);
        stage.say(70, middle(BATH), "Flickers can also turn into metal, if a mod adds it in molten form");
        stage.glide(flicker, BATH.subtract(SHORE), 16);
        for (int i = 0; i < 10; i++) {
            stage.burst(fire, middle(BATH), 3, 0.25, 0.02);
            stage.idle(6);
        }
        flicker = turn(stage, flicker, Content.flicker(metal), BATH, fire);
        stage.say(80, middle(BATH), "An ordinary one takes on a metal after 3 seconds in it. Tame ones stay tame");
        stage.glide(flicker, SHORE.subtract(BATH), 16);
        stage.note(80, shore, "Ten buckets of its own metal make a tame one grow into a blaze");
        for (int i = 0; i < 4; i++) {
            stage.click(above, 14).withItem(bucket);
            stage.idle(10);
            stage.burst(fire, shore, 12, 0.25, 0.03);
            stage.idle(10);
        }
        ElementLink<EntityElement> blaze = turn(stage, flicker, Content.blaze(metal), SHORE, fire);
        stage.idle(50);
        stage.click(above.add(0, 0.6, 0), 50).withItem(water);
        stage.idle(12);
        flicker = turn(stage, blaze, Content.flicker(metal), SHORE, ParticleTypes.CLOUD);
        stage.say(80, shore, "Water turns it back into a Flicker of the same metal. Sneak for that if it is your copper one");
        stage.click(above, 40).withItem(water);
        stage.idle(12);
        douse(stage, flicker, SHORE, true);
        stage.idle(35);
        stage.click(above, 50).withItem(otherBucket);
        stage.idle(12);
        flicker = turn(stage, flicker, Content.flicker(other), SHORE, otherFire);
        stage.say(90, shore, "To change its metal, put the Flicker out, and light it with a bucket of another one");
        stage.say(70, shore, "This also tames wild ones. Lava does as well, but keeps the metal as it is");
        stage.scene.markAsFinished();
    }

    static void kindles(SceneBuilder builder, SceneBuildingUtil util) {
        Stage stage = new Stage(builder, util, "flicker_kindles", "Kindles", 5);
        Vec3 shore = middle(SHORE), above = SHORE.add(0, 1.2, 0);
        ElementLink<EntityElement> coal = stage.mob(Content.SCORCHLING.get(), SHORE, LOOK);
        stage.idle(20);
        stage.say(70, SHORE.add(0, 0.4, 0), "Scorchlings are harmless lumps of coal, found deep underground");
        stage.click(above, 50).withItem(new ItemStack(Items.FLINT_AND_STEEL));
        stage.idle(12);
        ElementLink<EntityElement> kindle = turn(stage, coal, Content.KINDLE.get(), SHORE, ParticleTypes.FLAME);
        stage.say(80, SHORE.add(0, 0.5, 0), "Light one with flint and steel or a fire charge, and it becomes a tame kindle");
        stage.glide(kindle, BATH.subtract(SHORE), 14);
        stage.note(80, middle(BATH), "After a minute in lava, a kindle is a Flicker. In molten metal, it takes on that metal, too");
        for (int i = 0; i < 12; i++) {
            stage.burst(ParticleTypes.FLAME, middle(BATH), 2, 0.25, 0.02);
            if (i % 3 == 0) stage.burst(ParticleTypes.LAVA, middle(BATH), 2, 0.2, 0);
            stage.idle(7);
        }
        turn(stage, kindle, Content.FLICKER.get(), BATH, ParticleTypes.FLAME);
        stage.idle(20);
        stage.say(70, middle(BATH), "A tame kindle becomes a tame Flicker");
        stage.scene.markAsFinished();
    }
}
