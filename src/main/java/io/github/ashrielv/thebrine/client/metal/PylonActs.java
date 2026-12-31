package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.client.music.Jukeboxes;
import io.github.ashrielv.thebrine.metal.Bastion;
import io.github.ashrielv.thebrine.metal.Blower;
import io.github.ashrielv.thebrine.metal.CagedBlaze;
import io.github.ashrielv.thebrine.metal.ChargeTurret;
import io.github.ashrielv.thebrine.metal.ConstantanBlaze;
import io.github.ashrielv.thebrine.metal.Couriers;
import io.github.ashrielv.thebrine.metal.Cupbearers;
import io.github.ashrielv.thebrine.metal.GoldFlicker;
import io.github.ashrielv.thebrine.metal.DiscPlayer;
import io.github.ashrielv.thebrine.metal.Dynamo;
import io.github.ashrielv.thebrine.metal.EmberCaster;
import io.github.ashrielv.thebrine.metal.Fencer;
import io.github.ashrielv.thebrine.metal.GoldTender;
import io.github.ashrielv.thebrine.metal.LeadBlaze;
import io.github.ashrielv.thebrine.metal.LeadTurret;
import io.github.ashrielv.thebrine.metal.Mason;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.PlatinumBlaze;
import io.github.ashrielv.thebrine.metal.PlatinumFlicker;
import io.github.ashrielv.thebrine.metal.Patrol;
import io.github.ashrielv.thebrine.metal.PlatinumTurret;
import io.github.ashrielv.thebrine.metal.Plating;
import io.github.ashrielv.thebrine.metal.Reactor;
import io.github.ashrielv.thebrine.metal.Rods;
import io.github.ashrielv.thebrine.metal.Scavengers;
import io.github.ashrielv.thebrine.metal.Stoker;
import io.github.ashrielv.thebrine.metal.SilverTurret;
import io.github.ashrielv.thebrine.metal.Volley;
import io.github.ashrielv.thebrine.pet.Mount;
import io.github.ashrielv.thebrine.pet.PylonJob;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

/** What the blazes in pylons do while they work. All of it starts from how they usually float there, and the four rods and the head can go anywhere. */
final class PylonActs {
    private static final int RODS = 4;
    /** How fast the head of a platinum one spins while it shines, in radians per tick. */
    private static final float ROLL = 0.55F, SPIN_UP = 16;

    /**
     * One of them in this frame.
     *
     * @param mount which way the pylon points. The model belongs to one that stands on the ground, with its front in the north.
     */
    record Scene(Pose pose, Mount mount, float age, float partialTick, float fire, float spin) {
        /** From a direction in the block to one of the model. */
        Vector3f way(Vec3 way) {
            return this.wayHere(this.mount.wayBack(way));
        }

        /** The same if the direction is in a pylon that stands on the ground. */
        Vector3f wayHere(Vec3 way) {
            return new Vector3f((float) -way.x, (float) -way.y, (float) way.z);
        }

        /** From a place in the block to one of the model, in pixels. */
        Vector3f place(Vec3 at) {
            return this.placeHere(this.mount.placeBack(at));
        }

        /** The same if the place is in a pylon that stands on the ground. */
        Vector3f placeHere(Vec3 at) {
            return this.wayHere(at.subtract(0.5, 0, 0.5)).mul(16);
        }

        /** From a place in the model to one in the block. */
        Vec3 real(Vector3f at) {
            return this.mount.place(new Vec3(0.5 - at.x / 16, -at.y / 16, 0.5 + at.z / 16));
        }

        /** Turns the model into the block. */
        Quaternionf turn() {
            return this.mount.turn().rotateZ(Mth.PI);
        }

        /** Turns a head so that it looks this way in the block, and is upright in there. */
        Quaternionf looking(Vec3 way) {
            Quaternionf upright = this.mount.upright();
            return upright.mul(PylonActs.looking(new Quaternionf(upright).conjugate().transform(this.way(way))), new Quaternionf());
        }

        /** How a rod floats around while it does nothing. */
        float around(int rod) {
            return rod * Mth.HALF_PI + this.spin;
        }
    }

    private PylonActs() {
    }

    static Pose.Part part() {
        return new Pose(1, -1).rod(0);
    }

    static void pose(PylonJob job, Scene now) {
        if (job instanceof CagedBlaze caged) {
            float left = Ease.smooth(caged.fading(now.partialTick));
            if (left <= 0) {
                act(caged, now, caged.ticks(now.partialTick));
                return;
            }
            // It has had to stop in the middle of something, and goes back from there to what it does now.
            Pose usual = now.pose.copy();
            act(caged, now, caged.stopped());
            Pose stopped = now.pose.copy();
            now.pose.set(usual);
            act(caged, now, -1);
            now.pose.mix(stopped, left);
        } else if (job instanceof Couriers couriers) nickel(couriers, now);
        else if (job instanceof Cupbearers bearers) copper(bearers, now);
        else if (job instanceof Scavengers crew) tin(crew, now);
    }

    /** @param t since when it has been at it, or -1 */
    private static void act(CagedBlaze caged, Scene now, float t) {
        if (caged instanceof PlatinumTurret turret) platinum(turret, now, t);
        else if (caged instanceof LeadTurret turret) lead(turret, now, t);
        else if (caged instanceof ChargeTurret turret) ordinary(turret, now, t);
        else if (caged instanceof SilverTurret turret) silver(turret, now, t);
        else if (caged instanceof Blower blower) aluminum(blower, now);
        else if (caged instanceof Patrol patrol) bronze(patrol, now, t);
        else if (caged instanceof Fencer fencer) mithril(fencer, now, t);
        else if (caged instanceof GoldTender tender) gold(tender, now, t);
        else if (caged instanceof Bastion bastion) constantan(bastion, now, t);
        else if (caged instanceof Reactor reactor) uranium(reactor, now, t);
        else if (caged instanceof Stoker) iron(now, t);
        else if (caged instanceof EmberCaster caster) dawnstone(caster, now, t);
        else if (caged instanceof Dynamo dynamo) electrum(dynamo, now);
        else if (caged instanceof DiscPlayer player) brass(player, now);
        else if (caged instanceof Plating plating) zinc(plating, now, t);
        else if (caged instanceof Mason mason) MasonActs.pose(mason, now, t);
    }

    /** What glows. The origin is the corner of the block, and nothing is turned. */
    static void light(PylonJob job, Mount mount, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers, BlockPos pos, int light) {
        if (job instanceof PlatinumTurret turret) platinum(turret, mount, age, partialTick, poseStack, buffers);
        else if (job instanceof LeadTurret turret) lead(turret, mount, age, partialTick, poseStack, buffers);
        else if (job instanceof ChargeTurret turret) ordinary(turret, mount, age, partialTick, poseStack, buffers);
        else if (job instanceof Patrol patrol) bronze(patrol, mount, partialTick, poseStack, buffers);
        else if (job instanceof Blower blower) aluminum(blower, mount, age, partialTick, poseStack, buffers);
        else if (job instanceof SilverTurret turret) silver(turret, mount, age, partialTick, poseStack, buffers);
        else if (job instanceof Fencer fencer) mithril(fencer, mount, age, partialTick, poseStack, buffers);
        else if (job instanceof GoldTender tender) gold(tender, age, partialTick, poseStack, buffers);
        else if (job instanceof Bastion bastion) constantan(bastion, mount, age, partialTick, poseStack, buffers);
        else if (job instanceof Reactor reactor) uranium(reactor, mount, age, partialTick, poseStack, buffers);
        else if (job instanceof Stoker stoker) iron(stoker, mount, age, partialTick, poseStack, buffers);
        else if (job instanceof EmberCaster caster) dawnstone(caster, mount, age, partialTick, poseStack, buffers);
        else if (job instanceof Dynamo dynamo) electrum(dynamo, mount, age, partialTick, poseStack, buffers, pos);
        else if (job instanceof DiscPlayer player) brass(player, mount, age, partialTick, poseStack, buffers, light);
        else if (job instanceof Plating plating) zinc(plating, age, partialTick, poseStack, buffers);
        else if (job instanceof Mason mason) MasonActs.light(mason, age, partialTick, poseStack, buffers, light);
        else if (job instanceof Couriers couriers) nickel(couriers, mount, age, partialTick, poseStack, buffers, pos, light);
        else if (job instanceof Cupbearers bearers) copper(bearers, age, partialTick, poseStack, buffers, pos);
        else if (job instanceof Scavengers crew) tin(crew, mount, age, partialTick, poseStack, buffers, pos, light);
    }

    /** Turns a head so that it looks this way. */
    private static Quaternionf looking(Vector3f way) {
        return new Quaternionf().rotationYXZ((float) Mth.atan2(-way.x, -way.z), (float) Math.asin(Mth.clamp(way.y, -1, 1)), 0);
    }

    // Platinum

    private static void platinum(PlatinumTurret turret, Scene now, float t) {
        float height = Ease.smooth(turret.height(now.partialTick));
        if (height <= 0) return;
        Pose.Part head = now.pose.head();
        Quaternionf aim = now.looking(turret.aim(now.partialTick).normalize());
        head.at.y = Mth.lerp(height, head.at.y, -24 + Mth.sin(now.age * 0.09F) * 0.5F);
        head.turn.slerp(aim, height);
        if (turret.isStrong() && t >= 0) strong(now, aim, t, height);
        else {
            // The rods come along if there is enough heat for that.
            float along = height * Ease.smooth(now.fire);
            for (int i = 0; i < RODS; i++) now.pose.rod(i).mix(circling(now, i), along);
            if (t >= 0) weak(now, aim, t, along);
        }
    }

    /** Fast around the head, high up. */
    private static Pose.Part circling(Scene now, int rod) {
        float around = rod * Mth.HALF_PI + now.age * 0.34F;
        Pose.Part part = part().at(Mth.cos(around) * 9.5F, -23.5F + Mth.sin(now.age * 0.17F + rod * Mth.HALF_PI) * 1.4F, Mth.sin(around) * 9.5F).lean(around, -0.18F);
        part.size = 0.9F;
        return part;
    }

    /** The rods below it slam together, and the light goes up to the head and out of its eyes. */
    private static void weak(Scene now, Quaternionf aim, float t, float along) {
        float wide = Ease.smooth(t, 0, 7), slam = Ease.in(t, 7, PlatinumFlicker.SLAM), bounce = Ease.hit(t, PlatinumFlicker.SLAM, 6), charge = Ease.part(t, PlatinumFlicker.SLAM, PlatinumFlicker.FIRE);
        float fired = Ease.hit(t, PlatinumFlicker.FIRE, 14), back = Ease.smooth(t, PlatinumFlicker.DARK - 2, PlatinumFlicker.END), glow = charge * charge * (1 - Ease.smooth(t, PlatinumFlicker.FIRE + 1, PlatinumFlicker.DARK));
        for (int i = 0; i < RODS; i++) {
            Pose.Part rod = now.pose.rod(i), usual = part();
            usual.set(rod);
            float around = now.around(i), bundle = i * Mth.HALF_PI + now.age * 0.05F + charge * charge * 4;
            Pose.Part flung = part().at(Mth.cos(around) * 9.5F, -11.5F, Mth.sin(around) * 9.5F).lean(around, 0.6F);
            Pose.Part packed = part().at(Mth.cos(bundle) * (1.5F + bounce * 2.4F), -11.5F - charge * 2.2F, Mth.sin(bundle) * (1.5F + bounce * 2.4F)).lean(bundle, bounce * 0.35F);
            flung.size = 0.75F;
            packed.size = 0.85F;
            rod.mix(flung, wide).mix(packed, slam).move(Mth.cos(bundle) * fired * 5, fired * 3, Mth.sin(bundle) * fired * 5);
            rod.mix(usual, back);
            rod.heat = Math.max(bounce, glow);
        }
        Pose.Part head = now.pose.head();
        Vector3f kick = aim.transform(new Vector3f(0, 0, fired * 4));
        head.move(kick.x, kick.y + charge * (1 - back) * 1.5F - bounce, kick.z);
        head.heat = glow * 0.85F;
        if (t > PlatinumFlicker.SLAM && t < PlatinumFlicker.FIRE) head.move(Mth.sin(now.age * 5.1F) * charge * 0.3F, 0, Mth.cos(now.age * 4.3F) * charge * 0.3F);
    }

    /** All four of them make a wheel around where it looks, strike its temples, and are off again as the beam comes. The head spins with them. */
    private static void strong(Scene now, Quaternionf aim, float t, float height) {
        float done = PlatinumBlaze.FIRE + PlatinumBlaze.SHINE, since = t - PlatinumBlaze.SNAP, roll = since <= 0 ? 0 : since < SPIN_UP ? ROLL * since * since / (2 * SPIN_UP) : ROLL * (SPIN_UP / 2 + since - SPIN_UP);
        float power = Ease.part(t, PlatinumBlaze.SNAP, PlatinumBlaze.FIRE), start = Ease.hit(t, PlatinumBlaze.FIRE, 9), shining = Ease.smooth(t, PlatinumBlaze.FIRE, PlatinumBlaze.FIRE + 5), back = Ease.smooth(t, done, done + PlatinumBlaze.FOLD);
        float drive = Ease.in(t, 8, PlatinumBlaze.SNAP) * 9;
        for (int i = 0; i < RODS; i++) {
            float out = Ease.over(t, i * 1.6F, 15 + i * 1.6F), wheel = i * Mth.HALF_PI + now.age * 0.06F + drive, x = Mth.cos(wheel), y = Mth.sin(wheel);
            float draw = Ease.smooth(t, PlatinumBlaze.SNAP - 7, PlatinumBlaze.SNAP - 2), snap = Ease.in(t, PlatinumBlaze.SNAP - 3, PlatinumBlaze.SNAP), hit = Ease.hit(t, PlatinumBlaze.SNAP, 6);
            Vector3f at = aim.transform(new Vector3f(x, y, 0.05F).mul(10 + draw * (1 - snap) * 4)), way = aim.transform(new Vector3f(x, y, -0.1F));
            Pose.Part rod = now.pose.rod(i).mix(circling(now, i), height).mix(part().at(at.x, at.y - 24, at.z).point(way.x, way.y, way.z), Mth.clamp(out, 0, 1.1F));
            // While it shines they whirl around the beam, with their hot ends ahead.
            float turned = i * Mth.HALF_PI + roll * (1 + shining * 0.35F), near = 5.2F + hit * 1.2F + shining * 3.4F + start * 3 + Mth.sin(now.age * 0.5F + i) * shining * 0.5F, tx = Mth.cos(turned), ty = Mth.sin(turned);
            Vector3f temple = aim.transform(new Vector3f(tx * near, ty * near, -2.2F - power * 1.2F - shining * 1.5F)), ahead = aim.transform(new Vector3f(-tx * (0.05F + shining * 0.22F), -ty * (0.05F + shining * 0.22F), -1));
            rod.mix(part().at(temple.x, temple.y - 24, temple.z).point(ahead.x, ahead.y, ahead.z), snap);
            rod.heat = Math.max(power * 0.95F, hit) * (1 - back);
            rod.mix(circling(now, i), back);
        }
        Pose.Part head = now.pose.head();
        Vector3f recoil = aim.transform(new Vector3f(0, 0, (start * 3 + shining * 0.8F) * (1 - back)));
        // Whatever is left of a turn when the light is gone, it goes on to the next upright one.
        head.move(recoil.x, recoil.y, recoil.z).turn.mul(new Quaternionf().rotationZ(roll * (1 - back)));
        head.heat = power * 0.75F * (1 - back);
        float shake = (power * 0.18F + shining * 0.2F) * (1 - back);
        head.move(Mth.sin(now.age * 5.1F) * shake, Mth.sin(now.age * 6.3F) * shake, Mth.cos(now.age * 4.3F) * shake);
    }

    private static void platinum(PlatinumTurret turret, Mount mount, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float t = turret.ticks(partialTick), power = turret.beamPower(partialTick);
        if (t < 0) return;
        Vec3 aim = turret.aim(partialTick), way = aim.normalize(), head = turret.head(), eyes = head.add(way.scale(turret.isStrong() ? 0.5 : 0.32)), end = head.add(aim);
        int flame = Metal.PLATINUM.flame;
        if (turret.isStrong()) {
            float charge = Ease.part(t, PlatinumBlaze.SNAP, PlatinumBlaze.FIRE);
            Light.glow(poseStack, buffers, eyes, Ease.hit(t, PlatinumBlaze.SNAP, 7) * 3, Metal.PLATINUM.core, 0.9F);
            if (charge > 0 && t < PlatinumBlaze.FIRE) Light.flare(poseStack, buffers, eyes, charge * charge * 0.75F, flame, 0xFFFFFF, age);
            Light.beam(poseStack, buffers, eyes, end, 0.19F, flame, 0xFFFFFF, power, age);
            return;
        }
        float charge = Ease.part(t, PlatinumFlicker.SLAM, PlatinumFlicker.FIRE);
        Vec3 bundle = mount.place(new Vec3(0.5, 0.8, 0.5));
        Light.glow(poseStack, buffers, bundle, Ease.hit(t, PlatinumFlicker.SLAM, 7) * 2.4F, Metal.PLATINUM.core, 0.9F);
        if (t < PlatinumFlicker.FIRE) {
            // From the rods up to the head.
            Light.beam(poseStack, buffers, bundle, head.subtract(mount.way(new Vec3(0, 0.2, 0))), 0.045F, flame, 0xFFFFFF, charge, age);
            Light.glow(poseStack, buffers, eyes, charge * charge * 1.1F, flame, 0.9F);
        }
        Light.beam(poseStack, buffers, eyes, end, 0.11F, flame, 0xFFFFFF, power, age);
    }

    // Lead

    private static void lead(LeadTurret turret, Scene now, float t) {
        float pace = turret.spinner().pace(), drift = turret.spinner().drift(), out = Ease.smooth(turret.out(now.partialTick)), whirl = turret.spinner().angle(now.partialTick);
        if (out > 0) {
            Vec3 axis = turret.axis(now.partialTick);
            Quaternionf lean = new Quaternionf().rotationTo(new Vector3f(0, 1, 0), axis.toVector3f());
            for (int arm = 0; arm < LeadTurret.ARMS; arm++) {
                float around = whirl + arm * Mth.HALF_PI, x = Mth.cos(around), z = Mth.sin(around), radius = LeadTurret.armRadius(pace);
                Vector3f at = now.placeHere(new Vec3(lean.transform(new Vector3f(x * radius / 16, 0, z * radius / 16))).add(0.5, 0.55, 0.5)), way = now.wayHere(new Vec3(lean.transform(new Vector3f(x + z * drift * 0.22F, -0.1F * (1 - pace), z - x * drift * 0.22F))));
                Pose.Part rod = now.pose.rod(arm).mix(part().at(at.x, at.y, at.z).point(way.x, way.y, way.z), out);
                rod.size = Mth.lerp(out, rod.size, 1.15F);
                rod.heat = pace * 0.5F * out;
            }
            now.pose.head().move(0, Mth.sin(now.age * 1.3F) * pace * 0.35F, 0);
        }
        float grown = turret.grown(now.partialTick);
        now.pose.rod(0).size *= grown;
        if (grown < 1) now.pose.rod(0).heat = Math.max(now.pose.rod(0).heat, (1 - grown) * 0.9F);
        if (t < 0) return;
        float rise = Ease.smooth(t, 0, LeadBlaze.RAISED), aim = Ease.smooth(t, 6, 18), hot = Ease.part(t, LeadBlaze.RAISED, LeadBlaze.HOT), pull = Ease.smooth(t, LeadBlaze.HOT - 3, LeadBlaze.HURL - 1), kick = Ease.hit(t, LeadBlaze.HURL, 13);
        if (t < LeadBlaze.HURL) {
            Vector3f way = now.way(turret.aim(now.partialTick).normalize()), at = now.placeHere(LeadTurret.ROD);
            float shake = hot * hot * 0.9F;
            Pose.Part held = part().at(at.x - way.x * pull * 5 + Mth.sin(now.age * 4.9F) * shake, at.y - way.y * pull * 5 + Mth.sin(now.age * 6.1F) * shake * 0.7F, at.z - way.z * pull * 5 + Mth.cos(now.age * 5.3F) * shake);
            held.turn.slerp(part().point(way.x, way.y, way.z).turn, aim);
            held.size = 1 + 0.25F * hot;
            Pose.Part rod = now.pose.rod(0).mix(held, rise);
            rod.heat = hot;
        }
        // The others duck, and get blown apart when it goes off.
        for (int i = 1; i < RODS; i++) {
            float around = now.around(i);
            now.pose.rod(i).move(Mth.cos(around) * (kick * 3 - hot * 0.8F), hot * (1 - kick) * 1.2F, Mth.sin(around) * (kick * 3 - hot * 0.8F)).lean(around, kick * 0.6F);
        }
        now.pose.head().move(0, kick * 1.6F + hot * (1 - kick) * 0.6F, 0).turn.mul(new Quaternionf().rotationX(kick * 0.35F));
    }

    private static void lead(LeadTurret turret, Mount mount, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        poseStack.pushPose();
        poseStack.translate(0.5, 0.5, 0.5);
        poseStack.mulPose(mount.turn());
        // Around the middle of the whirl.
        poseStack.translate(0, 0.05, 0);
        poseStack.mulPose(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), turret.axis(partialTick).toVector3f()));
        poseStack.translate(0, -0.55, 0);
        Extras.trails(poseStack, buffers, turret.spinner(), LeadTurret.ARMS, LeadTurret.armRadius(turret.spinner().pace()) / 16, 0.55F, partialTick);
        poseStack.popPose();
        float t = turret.ticks(partialTick), hot = Ease.part(t, LeadBlaze.RAISED, LeadBlaze.HOT), flash = Ease.hit(t, LeadBlaze.HURL, 7);
        if (t < 0) return;
        Vec3 rod = mount.place(LeadTurret.ROD);
        if (t < LeadBlaze.HURL) Light.glow(poseStack, buffers, rod, hot * (1.5F + 0.15F * Mth.sin(age * 1.7F)), Metal.IRON.flame, hot * 0.8F);
        Light.glow(poseStack, buffers, rod, flash * 3, Metal.IRON.core, flash);
    }

    // An ordinary blaze

    private static final ItemStack CHARGE = new ItemStack(Items.FIRE_CHARGE);
    /** As large as the game draws one that flies. */
    private static final float CHARGE_SIZE = 0.75F;

    /** Its rods rise out of the cage and lean in on the charges until they are hot, and every shot kicks them apart. */
    private static void ordinary(ChargeTurret turret, Scene now, float t) {
        float look = Ease.smooth(turret.look(now.partialTick));
        Pose.Part head = now.pose.head();
        if (look > 0) head.turn.slerp(now.looking(turret.aim(now.partialTick).normalize()), look);
        if (t < 0) return;
        int last = turret.count() - 1;
        float wide = last > 0 ? 1.5F : 0, kick = 0, pull = 0, done = ChargeTurret.shot(last), up = Ease.smooth(t, 0, 10) * (1 - Ease.smooth(t, done + 2, done + 8));
        for (int i = 0; i <= last; i++) {
            kick = Math.max(kick, Ease.hit(t, ChargeTurret.shot(i), 9));
            if (t < ChargeTurret.shot(i)) pull = Math.max(pull, Ease.smooth(t, ChargeTurret.shot(i) - 7, ChargeTurret.shot(i) - 1));
        }
        for (int i = 0; i < RODS; i++) {
            float around = now.around(i) + Ease.smooth(t, 0, done) * Mth.PI, out = 7.6F + wide - pull * 1.3F + kick * 2.6F;
            Pose.Part raised = part().at(Mth.cos(around) * out, -20.5F + Mth.sin(now.age * 0.17F + i * Mth.HALF_PI) * 0.6F + kick * 1.4F, Mth.sin(around) * out).lean(around, -0.3F - pull * 0.2F + kick * 0.6F);
            raised.size = 0.7F;
            now.pose.rod(i).mix(raised, up);
        }
        // It ducks under them, and jumps when they go off.
        head.move(0, pull * 1.1F * (1 - kick) - kick * 1.3F, 0);
    }

    /** They come up out of the brazier, swell, and pull back a little before they fly. From then on they are not here any more. */
    private static void ordinary(ChargeTurret turret, Mount mount, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float t = turret.ticks(partialTick);
        if (t < 0) return;
        Vec3 aim = turret.aim(partialTick).normalize();
        int flame = turret.pylon().soul() == null ? 0xFFFFFF : turret.pylon().soul().flame(), core = turret.pylon().soul() == null ? 0xFFFFFF : turret.pylon().soul().core();
        for (int i = 0; i < turret.count(); i++) {
            Vec3 spot = turret.spot(i, aim);
            Light.glow(poseStack, buffers, spot, 1.7F, flame, Ease.hit(t, ChargeTurret.shot(i), 7));
            float since = t - i * ChargeTurret.STAGGER;
            if (i < turret.fired() || since <= 0) continue;
            float grown = Ease.over(since, 0, ChargeTurret.GROWTH), rise = Ease.out(since, 0, ChargeTurret.GROWTH), hot = Ease.smooth(t, ChargeTurret.shot(i) - 8, ChargeTurret.shot(i) - 1);
            float size = Math.max(grown, 0.05F) * (1 + hot * 0.12F), shake = hot * 0.018F;
            Vec3 at = mount.place(new Vec3(0.5, 0.95, 0.5)).lerp(spot, rise).subtract(aim.scale(hot * 0.1)).add(Mth.sin(age * 4.9F + i) * shake, Mth.sin(age * 0.23F + i * 2) * 0.02 + Mth.sin(age * 6.1F + i) * shake, Mth.cos(age * 5.3F + i) * shake);
            Light.glow(poseStack, buffers, at.add(0, 0.09, 0), size * (0.75F + hot * 0.35F), flame, 0.45F + hot * 0.35F);
            charge(poseStack, buffers, at, size * CHARGE_SIZE);
            Light.flame(poseStack, buffers, at.add(0, 0.2 + hot * 0.05, 0), size * (0.3F + hot * 0.12F), core, Light.flameFrame(age * 0.09F + i * 0.37F), 0.85F);
        }
    }

    /** It always faces whoever looks at it, as those that fly do. */
    static void charge(PoseStack poseStack, MultiBufferSource buffers, Vec3 at, float size) {
        Minecraft minecraft = Minecraft.getInstance();
        poseStack.pushPose();
        poseStack.translate(at.x, at.y, at.z);
        poseStack.mulPose(minecraft.getEntityRenderDispatcher().cameraOrientation());
        poseStack.scale(size, size, size);
        minecraft.getItemRenderer().renderStatic(CHARGE, ItemDisplayContext.GROUND, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, poseStack, buffers, minecraft.level, 0);
        poseStack.popPose();
    }

    // Silver

    /** Its rods stand behind the spikes like the ribs of a fan. While it hides something, they circle close around it, and it keeps its head down. */
    private static void silver(SilverTurret turret, Scene now, float t) {
        float look = Ease.smooth(turret.look(now.partialTick)), hush = Ease.smooth(turret.hush(now.partialTick)) * (1 - look);
        Pose.Part head = now.pose.head();
        for (int i = 0; i < RODS && hush > 0; i++) {
            float around = i * Mth.HALF_PI + now.age * 0.16F;
            Pose.Part circling = part().at(Mth.cos(around) * 7.4F, -13 + Mth.sin(now.age * 0.07F + i * Mth.PI) * 3, Mth.sin(around) * 7.4F).lean(around, 0.12F);
            circling.size = 0.8F;
            now.pose.rod(i).mix(circling, hush);
        }
        head.move(0, hush * (0.8F + Mth.sin(now.age * 0.07F) * 0.4F), 0).turn.mul(new Quaternionf().rotationX(hush * 0.3F));
        Vec3 aim = turret.aim(now.partialTick).normalize();
        if (look > 0) head.turn.slerp(now.looking(aim), look);
        if (t < 0) return;
        int last = turret.count() - 1;
        float kick = 0, done = Volley.shot(last), up = Ease.over(t, 0, 11) * (1 - Ease.smooth(t, done + 2, done + 8)), draw = 0;
        for (int i = 0; i <= last; i++) {
            kick = Math.max(kick, Ease.hit(t, Volley.shot(i), 9));
            if (t < Volley.shot(i)) draw = Math.max(draw, Ease.smooth(t, Volley.shot(i) - 7, Volley.shot(i) - 1));
        }
        Vector3f ahead = now.way(aim), top = now.way(Vec3.atLowerCornerOf(now.mount.top().getNormal())), side = new Vector3f(ahead).cross(top);
        side = side.lengthSquared() < 0.01F ? new Vector3f(1, 0, 0) : side.normalize();
        for (int i = 0; i < RODS; i++) {
            float angle = (i - 1.5F) * (0.62F + kick * 0.16F), out = 8.2F - draw * 1.2F + kick * 2;
            Vector3f way = new Vector3f(side).mul(Mth.sin(angle)).add(new Vector3f(top).mul(Mth.cos(angle)));
            Vector3f at = new Vector3f(way).mul(out).add(new Vector3f(ahead).mul(-3.2F - draw * 1.5F - kick * 1.5F)).add(0, -15.5F, 0);
            Pose.Part rib = part().at(at.x, at.y, at.z).point(way.x, way.y, way.z);
            rib.size = 0.72F;
            now.pose.rod(i).mix(rib, up);
            now.pose.rod(i).heat = Math.max(draw * 0.35F, kick * 0.7F) * Mth.clamp(up, 0, 1);
        }
        head.move(-ahead.x * kick * 2, -ahead.y * kick * 2 + draw * 0.9F * (1 - kick), -ahead.z * kick * 2);
    }

    /** They open from the middle, and the next one takes aim. */
    private static void silver(SilverTurret turret, Mount mount, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float hush = Ease.smooth(turret.hush(partialTick)), t = turret.ticks(partialTick);
        if (hush > 0) {
            Vec3 up = Vec3.atLowerCornerOf(mount.top().getNormal());
            for (int i = 0; i < 2; i++) {
                float since = Mth.frac(age / 46 + i * 0.5F);
                Light.ring(poseStack, buffers, mount.place(new Vec3(0.5, 0.35 + since * 1.1, 0.5)), up, 0.3F + Mth.sin(since * Mth.PI) * 0.32F, 0.05F, Metal.SILVER.flame, Mth.sin(since * Mth.PI) * 0.55F * hush);
            }
        }
        if (t < 0) return;
        Vec3 aim = turret.aim(partialTick).normalize();
        for (int i = 0; i < turret.count(); i++) {
            Light.glow(poseStack, buffers, turret.spot(i, aim), 1.6F, Metal.SILVER.flame, Ease.hit(t, Volley.shot(i), 7));
            float since = t - i * Volley.STAGGER, size = Ease.over(since, 0, Volley.GROWTH), aims = Ease.smooth(t, Volley.shot(i) - 9, Volley.shot(i) - 2);
            if (i < turret.fired() || since <= 0 || size <= 0) continue;
            Vec3 fan = turret.fan(i, aim), at = turret.spot(i, aim).subtract(fan.scale((1 - Mth.clamp(size, 0, 1)) * 0.35)).subtract(aim.scale(aims * 0.14)).add(0, Mth.sin(age * 0.14F + i) * 0.02, 0);
            Extras.spike(poseStack, buffers, at, fan.lerp(aim, aims).normalize(), size * 0.8F);
        }
    }

    // Bronze

    /** Its rods stand up like horns around the head that glares from between them. Now and then they strike above it, and while it leads its guards, two of them beat time. */
    private static void bronze(Patrol patrol, Scene now, float t) {
        float up = Ease.smooth(patrol.menace(now.partialTick)), command = Ease.smooth(patrol.command(now.partialTick)), draw = Ease.smooth(t, 0, Patrol.STRIKE - 5), clap = Ease.in(t, Patrol.STRIKE - 5, Patrol.STRIKE) * (1 - Ease.smooth(t, Patrol.STRIKE + 6, Patrol.STRIKE + 20)), hit = Ease.hit(t, Patrol.STRIKE, 12);
        if (up <= 0) return;
        draw *= 1 - Ease.part(t, Patrol.STRIKE - 5, Patrol.STRIKE);
        for (int i = 0; i < RODS; i++) {
            float around = i * Mth.HALF_PI + Mth.HALF_PI / 2, x = Mth.cos(around), z = Mth.sin(around), beat = i % 2 == 0 ? command * (1 - clap) * Mth.sin(now.age * 0.16F + i * Mth.HALF_PI) : 0;
            float away = Mth.lerp(clap, 0.42F + draw * 0.12F, 0.13F) + hit * 0.05F, lean = Mth.lerp(clap, 0.55F + draw * 0.35F, -0.3F);
            Vector3f at = now.placeHere(new Vec3(0.5 + x * away, 1.02 + clap * 0.3 + beat * 0.1, 0.5 + z * away)), way = now.wayHere(new Vec3(x * lean + z * beat * 0.5F, 1, z * lean - x * beat * 0.5F));
            Pose.Part horn = part().at(at.x + Mth.sin(now.age * 5.3F + i) * hit * 0.8F, at.y, at.z).point(way.x, way.y, way.z);
            horn.heat = Math.max(hit, draw * 0.4F);
            now.pose.rod(i).mix(horn, up);
        }
        Pose.Part head = now.pose.head();
        head.move(Mth.sin(now.age * 2.7F) * hit * 0.5F, (-0.5F - draw * 0.9F + hit * 1.3F) * up, 0).turn.mul(new Quaternionf().rotationX((0.22F + draw * 0.12F - hit * 0.3F) * up));
        head.heat = Math.max(head.heat, hit * 0.5F);
    }

    /** What everybody runs from flies out in rings. */
    private static void bronze(Patrol patrol, Mount mount, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float t = patrol.ticks(partialTick);
        if (t < Patrol.STRIKE) return;
        Vec3 up = Vec3.atLowerCornerOf(mount.top().getNormal()), at = mount.place(new Vec3(0.5, 1.35, 0.5));
        Light.glow(poseStack, buffers, at, 1.8F, Metal.BRONZE.flame, Ease.hit(t, Patrol.STRIKE, 9));
        for (int i = 0; i < 3; i++) {
            float since = Ease.part(t, Patrol.STRIKE + i * 6, Patrol.STRIKE + 26 + i * 6);
            if (since > 0 && since < 1) Light.ring(poseStack, buffers, at.subtract(up.scale(0.35 + since * 0.4)), up, 0.4F + since * 5, 0.12F + since * 0.3F, Metal.BRONZE.flame, (1 - since) * (1 - since) * (0.8F - i * 0.2F));
        }
    }

    // Aluminum

    /** Where its rods turn. */
    private static final float FAN = 1.16F;

    /** Its rods lie down on top of the cage and turn like the blades of a fan. The wind tugs at the head below them. */
    private static void aluminum(Blower blower, Scene now) {
        float pace = blower.fan().pace(), up = Ease.smooth(pace, 0, 0.35F), turned = blower.turned(now.partialTick), whirl = blower.fan().angle(now.partialTick) * (turned < 0 ? -1 : 1), flow = blower.flow(now.partialTick);
        if (up <= 0) return;
        for (int i = 0; i < RODS; i++) {
            float around = whirl + i * Mth.HALF_PI, x = Mth.cos(around), z = Mth.sin(around);
            Vector3f at = now.placeHere(new Vec3(0.5 + x * 0.46, FAN, 0.5 + z * 0.46)), way = now.wayHere(new Vec3(x, 0.12 * turned * pace, z));
            Pose.Part blade = part().at(at.x, at.y, at.z).point(way.x, way.y, way.z);
            blade.size = 0.95F;
            now.pose.rod(i).mix(blade, up);
        }
        Pose.Part head = now.pose.head();
        head.move(Mth.sin(now.age * 2.9F) * flow * 0.22F, (turned * -0.6F + Mth.sin(now.age * 0.4F) * 0.3F) * flow, Mth.cos(now.age * 3.3F) * flow * 0.22F);
        head.turn.mul(new Quaternionf().rotationX(-0.35F * flow * Mth.abs(turned)));
    }

    /** Wisps of wind that leave the fan to all sides, or come in from there, and the blur of the blades. */
    private static void aluminum(Blower blower, Mount mount, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float pace = blower.fan().pace(), flow = blower.flow(partialTick), turned = blower.turned(partialTick);
        if (pace > 0.15F) {
            poseStack.pushPose();
            poseStack.translate(0.5, 0.5, 0.5);
            poseStack.mulPose(mount.turn());
            poseStack.translate(0, -0.5, 0);
            if (turned < 0) poseStack.scale(1, 1, -1);
            for (int i = 0; i < RODS; i++) Light.trail(poseStack, buffers, FAN, 0.2F, 0.78F, blower.fan().angle(partialTick) + i * Mth.HALF_PI, pace * 1.35F, Metal.ALUMINUM.flame, pace * 0.4F);
            poseStack.popPose();
        }
        if (flow <= 0.05F) return;
        Vec3 heart = mount.place(new Vec3(0.5, FAN, 0.5));
        int wisps = flow > 0.7F ? 18 : 11;
        float far = 1.3F + flow * 2.4F;
        for (int i = 0; i < wisps; i++) {
            // Each of them has its own way every time that it starts over.
            float run = age * (0.055F + flow * 0.05F) + i * 0.618F, since = Mth.frac(run), seed = Mth.floor(run) * 7.31F + i * 2.399F;
            float height = 0.12F + 0.8F * Mth.frac(seed * 0.7548F), flat = Mth.sqrt(1 - height * height), swirl = seed + since * 0.7F * turned;
            float at = turned < 0 ? 1 - since : since, near = 0.35F + at * far, length = (0.22F + flow * 0.3F) * Mth.sin(since * Mth.PI);
            Vec3 way = mount.way(new Vec3(Mth.cos(swirl) * flat, height, Mth.sin(swirl) * flat));
            Light.wisp(poseStack, buffers, heart.add(way.scale(near)), heart.add(way.scale(near + length)), 0.035F, Light.mix(Metal.ALUMINUM.flame, 0xFFFFFF, 0.5F), Mth.sin(since * Mth.PI) * flow * 0.6F);
        }
    }

    // Constantan

    /** Its rods are the posts of a square that turns by a corner now and then. They pull together before a wall springs up, and get thrown apart by it. */
    private static void constantan(Bastion bastion, Scene now, float t) {
        float held = Ease.smooth(bastion.held(now.partialTick)), jolt = bastion.jolt(now.partialTick);
        if (held <= 0) return;
        float turns = now.age / 46, turned = Mth.floor(turns) % 4 + Ease.over(Mth.frac(turns), 0.7F, 1);
        float tight = t < 0 ? 0 : Ease.smooth(t, 0, ConstantanBlaze.SQUEEZE - 2) * (1 - Ease.out(t, ConstantanBlaze.SQUEEZE, ConstantanBlaze.SQUEEZE + 2));
        float open = t < ConstantanBlaze.SQUEEZE ? 0 : Ease.over(t, ConstantanBlaze.SQUEEZE, ConstantanBlaze.SQUEEZE + 4) * (1 - Ease.smooth(t, ConstantanBlaze.WALL_END - 6, ConstantanBlaze.WALL_END));
        jolt *= jolt;
        for (int i = 0; i < RODS; i++) {
            float around = (i + turned + 0.5F) * Mth.HALF_PI, x = Mth.cos(around), z = Mth.sin(around), breath = Mth.sin(now.age * 0.1F + i * Mth.HALF_PI);
            Pose.Part post = part().at(x * 10.5F, -12.5F + breath * 0.5F, z * 10.5F), pressed = part().at(x * 4.4F, -11, z * 4.4F).lean(around, -0.15F), flung = part().at(x * 14, -13, z * 14).lean(around, 0.45F);
            post.size = 0.85F;
            pressed.size = 0.7F;
            flung.size = 0.95F;
            Pose.Part rod = now.pose.rod(i).mix(post, held).mix(pressed, tight * held).mix(flung, Math.min(open, 1.1F) * held).move(x * jolt * 2.6F, 0, z * jolt * 2.6F);
            rod.heat = Math.max(Math.max(tight * 0.85F, open * 0.6F), jolt * 0.75F) * held;
        }
        Pose.Part head = now.pose.head();
        Vec3 spot = bastion.lookedAt();
        // It looks at where somebody tries to get in.
        if (spot.lengthSqr() > 0) head.turn.slerp(now.looking(spot.normalize()), Ease.smooth(bastion.glance(now.partialTick)) * held);
        head.move(Mth.sin(now.age * 5.1F) * tight * 0.35F, (tight * 1.6F - Math.min(open, 1.1F) * 1.4F + jolt) * held, Mth.cos(now.age * 4.3F) * tight * 0.35F);
        head.size *= 1 - 0.09F * tight;
        head.heat = Math.max(tight * 0.4F, jolt * 0.35F) * held;
    }

    private static void constantan(Bastion bastion, Mount mount, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float t = bastion.ticks(partialTick), glow = t < 0 || t >= ConstantanBlaze.SQUEEZE ? 0 : Ease.in(t, 0, ConstantanBlaze.SQUEEZE), burst = t < 0 ? 0 : Ease.hit(t, ConstantanBlaze.SQUEEZE, 8);
        Vec3 middle = mount.place(new Vec3(0.5, 0.7, 0.5));
        Light.glow(poseStack, buffers, middle, 1.2F + glow, Metal.CONSTANTAN.flame, glow * 0.8F);
        Light.glow(poseStack, buffers, middle, 1 + 3 * burst, Metal.CONSTANTAN.core, burst);
        FieldPanes.draw(bastion, age, partialTick, poseStack, buffers);
    }

    // Iron

    /** Its rods swing out above its head, two against two, and clash. They come away from that red-hot. */
    private static void iron(Scene now, float t) {
        if (t < 0) return;
        float raise = Ease.smooth(t, 0, 11), swing = Ease.in(t, 13, Stoker.STRIKE), hit = Ease.hit(t, Stoker.STRIKE, 9), back = Ease.smooth(t, Stoker.STRIKE + 6, Stoker.STRIKE + 20);
        float hot = t < Stoker.STRIKE ? 0 : 1 - Ease.smooth(t, Stoker.STRIKE, Stoker.STRIKE + 26);
        for (int i = 0; i < RODS; i++) {
            Pose.Part usual = part();
            usual.set(now.pose.rod(i));
            float around = now.around(i), x = Mth.cos(around), z = Mth.sin(around), out = 12.5F - swing * 9.8F + hit * 3.2F;
            Pose.Part held = part().at(x * out, -20.8F + hit * 1.2F, z * out).lean(around, 0.75F - swing * 0.75F + hit * 0.35F);
            held.size = 0.85F;
            now.pose.rod(i).mix(held, raise).mix(usual, back).heat = Math.max(hit, hot * 0.9F);
        }
        Pose.Part head = now.pose.head();
        head.move(0, (Ease.smooth(t, 4, 13) * (1 - swing) * -0.8F + hit * 1.7F) * (1 - back), 0);
        head.heat = hit * 0.5F;
    }

    /** From the blow a spark jumps to everything that has help, and a band of heat goes up around it. */
    private static void iron(Stoker stoker, Mount mount, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float t = stoker.ticks(partialTick), since = t - Stoker.STRIKE;
        if (since < 0) return;
        int flame = Metal.IRON.flame, core = Metal.IRON.core;
        Vec3 anvil = mount.place(Stoker.ANVIL);
        float flash = Ease.hit(since, 0, 9);
        Light.glow(poseStack, buffers, anvil, 2.4F, flame, flash);
        Light.star(poseStack, buffers, anvil, 3 + (int) (flash * 5), flame, 0xFFFFFF, flash);
        for (BlockPos place : stoker.warm()) {
            Vec3 goal = Vec3.atLowerCornerOf(place).add(0.5, 1, 0.5);
            float flight = stoker.arrival(place) - Stoker.STRIKE, gone = since / flight, landed = since - flight;
            if (gone < 1) {
                Vec3 at = arc(anvil, goal, gone);
                for (int i = 1; i <= 4; i++) {
                    float before = gone - i * 0.05F;
                    if (before > 0) Light.streak(poseStack, buffers, arc(anvil, goal, Math.max(before - 0.05F, 0)), arc(anvil, goal, before + 0.001F), 0.05F, flame, 0.9F - i * 0.2F);
                }
                Light.glow(poseStack, buffers, at, 0.75F, flame, 0.9F);
                Light.star(poseStack, buffers, at, 2 + ((int) (age * 0.5F) & 1), flame, 0xFFFFFF, 1);
                continue;
            }
            float strength = 1 - Ease.smooth(landed, 5, 14);
            if (strength <= 0) continue;
            // In steps of a pixel.
            double low = -0.03, high = 1.03, y = Mth.floor(Ease.out(landed, 0, 12) * 16) / 16.0;
            Vec3 corner = Vec3.atLowerCornerOf(place);
            for (int band = 0; band < 3; band++) {
                double height = y - band * 0.0625;
                if (height < 0) continue;
                int color = band == 0 ? core : flame;
                float power = strength * (1 - band * 0.3F);
                Vec3[] corners = {corner.add(low, height, low), corner.add(high, height, low), corner.add(high, height, high), corner.add(low, height, high)};
                for (int i = 0; i < 4; i++) Light.bar(poseStack, buffers, corners[i], corners[(i + 1) % 4], 0.0625F, color, power, true);
            }
        }
    }

    private static Vec3 arc(Vec3 from, Vec3 to, float along) {
        return from.lerp(to, along).add(0, Mth.sin(along * Mth.PI) * (0.3 + from.distanceTo(to) * 0.13), 0);
    }

    // Dawnstone

    /** Its rods are a crown above it, whose points draw the ember together. Each of them is thrown back towards somebody who gets some. */
    private static void dawnstone(EmberCaster caster, Scene now, float t) {
        float up = Ease.smooth(caster.raised(now.partialTick));
        if (up <= 0) return;
        float charge = t < 0 ? 0 : Ease.part(t, 1, EmberCaster.FIRE), kick = t < EmberCaster.FIRE ? 0 : 1 - Ease.smooth(t, EmberCaster.FIRE, EmberCaster.CYCLE);
        if (t < EmberCaster.FIRE) charge *= charge;
        else charge = 0;
        for (int i = 0; i < RODS; i++) {
            float around = i * Mth.HALF_PI + now.age * 0.045F, x = Mth.cos(around), z = Mth.sin(around), out = 8.6F - charge * 2.4F + kick * 4;
            Pose.Part held = part().at(x * out, -20.4F - charge * 1.1F + kick * 1.6F, z * out).lean(around, -0.62F - charge * 0.25F + kick * 1.15F);
            held.size = 0.78F;
            Pose.Part rod = now.pose.rod(i).mix(held, up);
            rod.heat = Math.max(charge * 0.9F, kick * 0.8F) * up;
        }
        Pose.Part head = now.pose.head();
        head.move(0, (charge * 1.1F + Ease.hit(t, EmberCaster.FIRE, 7) * 1.6F) * up, 0);
        head.heat = charge * 0.4F;
    }

    private static void dawnstone(EmberCaster caster, Mount mount, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float t = caster.ticks(partialTick);
        if (t < 0) return;
        int flame = Metal.DAWNSTONE.flame, core = Metal.DAWNSTONE.core;
        float large = caster.isStrong() ? 1.6F : 1;
        Vec3 heart = mount.place(EmberCaster.CROWN);
        if (t < EmberCaster.FIRE) {
            float charge = Ease.part(t, 1, EmberCaster.FIRE);
            Light.glow(poseStack, buffers, heart, (0.4F + charge * 1.1F) * large, flame, 0.85F * charge);
            Light.flame(poseStack, buffers, heart, (0.12F + 0.3F * charge) * large, core, Light.flameFrame(age * 0.11F), charge);
            Light.star(poseStack, buffers, heart, (int) (1 + charge * 4 * large), flame, core, charge);
            return;
        }
        float flash = Ease.hit(t, EmberCaster.FIRE, 7);
        Light.glow(poseStack, buffers, heart, 2.6F * large, flame, flash);
        Light.star(poseStack, buffers, heart, (int) (3 + flash * 6 * large), flame, 0xFFFFFF, flash);
        Light.pixelRing(poseStack, buffers, heart, mount.way(new Vec3(0, 1, 0)), 0.25F + (t - EmberCaster.FIRE) * 0.13F * large, 0.7F, flame, core, flash);
    }

    // Electrum

    /** Where a rod is on its way to the block that it feeds, and which way it points: up in the air at first, and then into the block. Seen from the corner of the pylon. */
    private static Vec3 landing(Dynamo.Tie tie, float out) {
        return Vec3.atCenterOf(tie.place()).add(Vec3.atLowerCornerOf(tie.face().getNormal()).scale(0.68 + (1 - out) * 0.5));
    }

    private static Vec3 flight(Dynamo.Tie tie, Vec3 home, float out) {
        Vec3 goal = landing(tie, out);
        return home.lerp(goal, out).add(Vec3.atLowerCornerOf(tie.face().getNormal()).scale(Mth.sin(out * Mth.PI) * (0.4 + home.distanceTo(goal) * 0.12)));
    }

    /** Where they shoot out. */
    private static Vec3 crown(Mount mount) {
        return mount.place(new Vec3(0.5, 1.2, 0.5));
    }

    private static Vec3 pointing(Dynamo.Tie tie, Vec3 home, float out) {
        Vec3 into = Vec3.atLowerCornerOf(tie.face().getNormal()).scale(-1), ahead = flight(tie, home, Math.min(out + 0.05F, 1)).subtract(flight(tie, home, Math.max(out - 0.05F, 0)));
        return ahead.lengthSqr() < 0.0001 ? into : ahead.normalize().lerp(into, Ease.smooth(out, 0.5F, 0.95F)).normalize();
    }

    /** The first four are its own rods. If there are more to feed, it makes more of them out of light, see below. */
    private static void electrum(Dynamo dynamo, Scene now) {
        float most = 0;
        for (int i = 0; i < Math.min(RODS, dynamo.ties().size()); i++) {
            Dynamo.Tie tie = dynamo.ties().get(i);
            float out = tie.out(now.partialTick);
            most = Math.max(most, out);
            Vec3 home = now.real(now.pose.rod(i).at), at = flight(tie, home, out), into = pointing(tie, home, out);
            Vector3f there = now.place(at), way = now.way(into);
            Pose.Part gone = part().at(there.x, there.y, there.z).point(way.x, way.y, way.z);
            gone.size = 0.8F;
            Pose.Part rod = now.pose.rod(i).mix(gone, Ease.smooth(out, 0, 0.25F));
            rod.at.set(there);
            rod.heat = Math.max(Ease.hit(out, 0.98F, 1) * 0.4F, 0.35F + 0.15F * Mth.sin(now.age * 0.7F + i)) * Math.min(out * 3, 1);
        }
        // It shivers a little from all that goes through it.
        now.pose.head().move(Mth.sin(now.age * 5.1F) * most * 0.22F, -Ease.smooth(most) * 1.2F, Mth.cos(now.age * 4.3F) * most * 0.22F).heat = most * 0.25F;
    }

    private static void electrum(Dynamo dynamo, Mount mount, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers, BlockPos pos) {
        Vec3 crown = crown(mount);
        float most = 0;
        for (int i = 0; i < dynamo.ties().size(); i++) {
            Dynamo.Tie tie = dynamo.ties().get(i);
            float out = tie.out(partialTick);
            if (out <= 0) continue;
            most = Math.max(most, out);
            Vec3 at = flight(tie, crown, out), into = pointing(tie, crown, out), end = at.subtract(into.scale(0.24));
            float pulse = Mth.sin(age * 0.45F + i * 2);
            if (i >= RODS) {
                Light.bar(poseStack, buffers, at.subtract(into.scale(0.22)), at.add(into.scale(0.22)), 0.11F, Metal.ELECTRUM.flame, 0.6F, true);
                Light.bar(poseStack, buffers, at.subtract(into.scale(0.2)), at.add(into.scale(0.2)), 0.06F, Metal.ELECTRUM.core, 1, false);
            }
            Lightning.draw(poseStack, buffers, crown, end, Lightning.flicker(pos.hashCode() * 31 + i, age), Lightning.WIDTH * (0.75F + 0.2F * pulse), 0.75F * Math.min(out * 4, 1));
            Light.glow(poseStack, buffers, end, 0.55F + 0.12F * pulse, Metal.ELECTRUM.flame, 0.6F * out);
            float landed = Ease.part(out, 0.86F, 1);
            if (landed > 0 && landed < 1) Light.star(poseStack, buffers, at.add(into.scale(0.18)), 2 + (int) ((1 - landed) * 5), Metal.ELECTRUM.flame, 0xFFFFFF, 1 - landed);
        }
        Light.glow(poseStack, buffers, crown, 0.9F + 0.1F * Mth.sin(age * 0.6F), Metal.ELECTRUM.flame, most * 0.6F);
    }

    // Brass

    /** Which way the arm of the needle comes from: from the front, on the right of whoever looks at the pylon. */
    private static final float ARM = -0.95F;

    /** How high its disc is above the ground, in pixels. */
    private static float discHeight(DiscPlayer player, float partialTick) {
        return Mth.lerp(Ease.smooth(player.raised(partialTick)), DiscPlayer.LOW, DiscPlayer.HIGH);
    }

    /** Three of its rods roll along under the disc and carry it, and the end of the last one is the needle. It nods to the music. */
    private static void brass(DiscPlayer player, Scene now) {
        float up = player.disc().isEmpty() ? 0 : Ease.smooth(player.held(now.partialTick));
        if (up <= 0) return;
        float high = discHeight(player, now.partialTick), spin = player.spin(now.partialTick), needle = Ease.smooth(player.needle(now.partialTick)), beat = now.age / 10, loud = 0.8F;
        Level level = player.pylon().level();
        Jukeboxes.Groove groove = needle <= 0 || level == null ? null : Jukeboxes.groove(SubLevels.outsideShown(level, player.pylon().pos(), Vec3.atCenterOf(player.pylon().pos()), now.partialTick));
        if (groove != null) {
            beat = (float) (groove.beat() % 2);
            loud = 0.35F + 0.65F * groove.loud();
        }
        beat *= Mth.PI;
        for (int i = 1; i < RODS; i++) {
            float around = spin + i * Mth.TWO_PI / 3, x = Mth.cos(around) * 5.4F, z = Mth.sin(around) * 5.4F;
            Pose.Part held = part().at(x, -(high - 3.4F), z).lean(around, 0.28F);
            held.size = 0.62F;
            now.pose.rod(i).mix(held, up);
        }
        // From the edge of the disc towards its middle, and while there is nothing to play it rests next to it.
        float out = Mth.lerp(player.progress(now.partialTick), 6.3F, 3.3F), lift = (1 - needle) * 3.2F, swing = ARM - (1 - needle) * 0.7F, bump = needle * 0.12F * Mth.sin(now.age * 1.9F);
        Vec3 tip = new Vec3(0.5 + Mth.cos(ARM) * out / 16, (high + 0.6F + lift + bump) / 16, 0.5 + Mth.sin(ARM) * out / 16);
        Vec3 back = new Vec3(Mth.cos(swing - 0.5F), 0.42, Mth.sin(swing - 0.5F)).normalize();
        float size = 1.05F;
        Vector3f at = now.placeHere(tip.add(back.scale(size * 4 / 16.0))), way = now.wayHere(back.scale(-1));
        Pose.Part arm = part().at(at.x, at.y, at.z).point(way.x, way.y, way.z);
        arm.size = size;
        now.pose.rod(0).mix(arm, up);
        now.pose.head().move(0, needle * loud * Math.abs(Mth.sin(beat)) * 1.1F * up, 0).turn.mul(new Quaternionf().rotationZ(needle * loud * 0.16F * Mth.sin(beat)));
    }

    private static void brass(DiscPlayer player, Mount mount, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        if (player.disc().isEmpty()) return;
        float high = discHeight(player, partialTick), needle = Ease.smooth(player.needle(partialTick));
        poseStack.pushPose();
        poseStack.translate(0.5, 0.5, 0.5);
        poseStack.mulPose(mount.turn());
        poseStack.translate(0, high / 16 - 0.5, 0);
        poseStack.mulPose(Axis.YN.rotation(player.spin(partialTick)));
        Records.draw(player.disc(), poseStack, buffers, PylonRenderer.lit(light));
        poseStack.popPose();
        if (needle <= 0 || !player.pylon().isFueled()) return;
        // The music can be seen as it leaves.
        float t = Mth.frac(age / 30);
        Light.pixelRing(poseStack, buffers, mount.place(new Vec3(0.5, high / 16, 0.5)), mount.way(new Vec3(0, 1, 0)), 0.6F + t * 1.3F, 0.7F, Metal.BRASS.flame, Metal.BRASS.core, needle * (1 - t) * Math.min(t * 5, 1) * 0.8F);
    }

    // Uranium

    /** Ticks from one pair of its rods dropping into the brazier to the other one, and when they have hit the ground. */
    private static final float STROKE = 34, LANDED = 5;
    /** When its rods are back after a beam, and how often each of them gets stuck on its way. */
    private static final int BACK = Reactor.FIRE + 30, JERKS = 3;

    /** Since one of the pairs has begun to drop. */
    private static float stroke(float age, int pair) {
        return Mth.positiveModulo(age - pair * STROKE, 2 * STROKE);
    }

    /** How deep a pair is in the brazier, from 0 to 1: it drops at once, bounces, stays for a moment, and gets drawn out slowly. */
    private static float depth(float t) {
        return t < LANDED ? Ease.in(t, 0, LANDED) : (1 - Ease.smooth(t, STROKE * 0.7F, 2 * STROKE - 6)) * (1 - 0.13F * Mth.sin(Ease.part(t, LANDED, LANDED + 7) * Mth.PI));
    }

    /** How far a rod has got on its way back after the beam, from 0 to 1: it hardly moves, and then a lot at once. */
    private static float drawn(int rod, float since) {
        float from = 5 + rod * 1.3F, step = (BACK - Reactor.FIRE - 3 - from) / JERKS;
        float part = Mth.clamp((since - from) / step, 0, JERKS);
        int count = Math.min((int) part, JERKS - 1);
        float left = part - count;
        return (count + 0.2F * Math.min(left / 0.65F, 1) + 0.8F * Ease.in(left, 0.65F, 1)) / JERKS;
    }

    /** Its rods drop into the brazier like those of a reactor. Before a beam they crowd around the light that grows between them, and then that throws them off. */
    private static void uranium(Reactor reactor, Scene now, float t) {
        float warm = Ease.smooth(reactor.warmth(now.partialTick)), since = t - Reactor.FIRE, thump = 0;
        if (warm <= 0) return;
        float charge = t < 0 || since >= 0 ? 0 : Ease.part(t, 2, Reactor.FIRE - 2), kick = t < 0 ? 0 : Ease.hit(since, 0, 10), wince = 0;
        // They only do that while there is nothing else to do.
        float busy = t < 0 ? 0 : Ease.smooth(t, 0, 8) * (1 - Ease.smooth(t, BACK, Reactor.CYCLE - 1) * 0.35F);
        for (int i = 0; i < RODS; i++) {
            float around = (i + 0.5F) * Mth.HALF_PI, x = Mth.cos(around), z = Mth.sin(around), stroke = stroke(now.age, i & 1), depth = depth(stroke);
            Pose.Part control = part().at(x * 6.9F, -17.5F + depth * 11, z * 6.9F);
            control.size = 0.75F;
            Pose.Part rod = now.pose.rod(i).mix(control, warm);
            rod.heat = Math.max(rod.heat, (0.25F + 0.6F * Ease.hit(stroke, LANDED, 12)) * warm);
            thump = Math.max(thump, Ease.hit(stroke, LANDED, 8) * (1 - busy));
            if (t < 0) continue;
            // There is less and less room for them while it gets brighter.
            float swell = charge * charge, whirl = now.age * 0.05F + i * Mth.HALF_PI + swell * 1.6F, cx = Mth.cos(whirl), cz = Mth.sin(whirl), out = 7 + swell * 3.5F;
            Pose.Part crowd = part().at(cx * out + Mth.sin(now.age * 5.1F + i) * swell * 0.5F, -11.5F - swell * 1.5F + Mth.sin(now.age * 6.3F + i * 2) * swell * 0.4F, cz * out + Mth.cos(now.age * 4.7F + i) * swell * 0.5F).lean(whirl, -0.5F * swell);
            crowd.size = 0.8F;
            rod.mix(crowd, busy);
            rod.heat = Math.max(rod.heat * (1 - busy), charge * 0.8F);
            if (since < 0) continue;
            // Off they go, and each of them has to be dragged back.
            float back = drawn(i, since), gone = Ease.out(since, 0, 3) * (1 - back), far = 17 + (i * 7 % 4) * 1.8F, bearing = i * Mth.HALF_PI + 0.6F + now.age * 0.004F, fx = Mth.cos(bearing), fz = Mth.sin(bearing);
            Pose.Part flung = part().at(fx * far, -15 - (i * 5 % 4) * 2.2F + Mth.sin(now.age * 0.12F + i) * 0.6F, fz * far);
            flung.turn.rotationXYZ(i * 1.7F + since * 0.03F, i * 2.3F, 1.1F - since * 0.02F).slerp(part().lean(bearing, 1.35F).turn, Ease.smooth(since, 6, 16));
            flung.size = 0.85F;
            rod.mix(flung, gone);
            float jerk = Mth.frac(back * JERKS);
            wince = Math.max(wince, since > 4 && since < BACK - Reactor.FIRE && jerk > 0.25F ? jerk * 0.6F : 0);
            rod.heat = Math.max(rod.heat, Ease.hit(since, 0, 14));
        }
        Pose.Part head = now.pose.head();
        if (t >= 0 && reactor.end().lengthSqr() > 0) {
            Vec3 way = reactor.end().subtract(reactor.core()).normalize();
            head.turn.slerp(now.looking(way), Ease.smooth(t, 0, 9) * (1 - Ease.smooth(t, BACK, Reactor.CYCLE - 1)));
            Vector3f recoil = now.way(way).mul(-kick * 3);
            head.move(recoil.x, recoil.y, recoil.z);
        }
        float shake = charge * charge * 0.5F;
        head.move(Mth.sin(now.age * 5.1F) * shake, (thump * 0.9F + wince * 0.9F) * warm - charge * 0.8F, Mth.cos(now.age * 4.3F) * shake);
        head.heat = Math.max(charge * 0.7F, kick);
    }

    private static void uranium(Reactor reactor, Mount mount, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float warm = Ease.smooth(reactor.warmth(partialTick)), t = reactor.ticks(partialTick), since = t - Reactor.FIRE;
        if (warm <= 0) return;
        int flame = Metal.URANIUM.flame, core = Metal.URANIUM.core;
        // The heat that comes out of the brazier when rods have dropped into it, and spreads over whatever the pylon is attached to.
        Vec3 coals = mount.place(new Vec3(0.5, 0.3, 0.5)), up = mount.way(new Vec3(0, 1, 0));
        for (int pair = 0; pair < 2; pair++) {
            float stroke = stroke(age, pair) - LANDED, wave = Ease.part(stroke, 0, 15), hit = Ease.hit(stroke, 0, 12);
            Light.glow(poseStack, buffers, coals, 1.1F + 0.9F * hit, flame, hit * warm * 0.9F);
            if (wave > 0 && wave < 1) Light.pixelRing(poseStack, buffers, mount.place(new Vec3(0.5, 0.05, 0.5)), up, 0.5F + 0.45F * Ease.out(wave, 0, 1), 0.8F, flame, core, (1 - wave) * warm * 0.9F);
        }
        Light.glow(poseStack, buffers, coals, 1.3F + 0.1F * Mth.sin(age * 0.17F), flame, 0.4F * warm);
        if (t < 0) return;
        Vec3 heart = reactor.core();
        if (since < 0) {
            float charge = Ease.part(t, 2, Reactor.FIRE - 2);
            Light.glow(poseStack, buffers, heart, 0.4F + charge * 2.1F, flame, 0.6F * charge);
            Light.glow(poseStack, buffers, heart, charge * charge, core, charge);
            Light.star(poseStack, buffers, heart, (int) (charge * charge * 7), flame, 0xFFFFFF, charge);
            return;
        }
        float flash = Ease.hit(since, 0, Reactor.BEAM), after = 1 - Ease.smooth(since, 0, 22);
        Light.glow(poseStack, buffers, heart, 1 + after * 1.2F, flame, after * 0.7F);
        if (since >= Reactor.BEAM) return;
        Vec3 end = reactor.end();
        Light.beam(poseStack, buffers, heart.add(end.subtract(heart).normalize().scale(0.3)), end, 0.05F, 0.24F, 0xB6FF8C, 0xFFFFFF, 1 - Ease.part(since, 2, Reactor.BEAM), age);
        Light.glow(poseStack, buffers, heart, 3.5F, 0xFFFFFF, flash * 0.8F);
        Light.star(poseStack, buffers, end, 4 + (int) (flash * 12), flame, 0xFFFFFF, flash);
        Light.pixelRing(poseStack, buffers, end, 0.4F + since * 0.16F, 0.8F, flame, 0xFFFFFF, flash);
    }

    // Gold

    /** Where the middle of the rod is that holds this tether, seen from the corner of the block. */
    static Vec3 hand(GoldTender tender, int tether) {
        float around = tether * Mth.TWO_PI / GoldTender.TETHERS;
        return tender.place(GoldTender.CROWN.add(Mth.cos(around) * 0.3, 0, Mth.sin(around) * 0.3));
    }

    private static void gold(GoldTender tender, Scene now, float t) {
        if (t >= 0) {
            float up = Ease.over(t, 0, 11) * (1 - Ease.smooth(t, 21, GoldFlicker.END)), open = Ease.hit(t, GoldFlicker.RELEASE, 9), gather = Ease.part(t, 6, GoldFlicker.RELEASE);
            for (int i = 0; i < RODS; i++) {
                float around = now.around(i) - Ease.in(t, 4, GoldFlicker.RELEASE) * 4, radius = 6.4F - gather * 1.8F + open * 5;
                Pose.Part crown = part().at(Mth.cos(around) * radius, -20.5F - open * 1.5F, Mth.sin(around) * radius).lean(around, 0.3F - gather * 0.7F + open * 1.4F);
                crown.size = 0.85F;
                now.pose.rod(i).mix(crown, up);
                now.pose.rod(i).heat = Math.max(gather * gather * Mth.clamp(up, 0, 1) * 0.9F, open);
            }
            now.pose.head().move(0, gather * Mth.clamp(up, 0, 1) - open * 1.6F, 0);
        }
        // Each of those that hold a tether points to whoever is at the other end.
        for (int i = 0; i < GoldTender.TETHERS; i++) {
            float tied = tender.tied(i, now.partialTick), out = Ease.smooth(Math.min(tied * 2, 1));
            Vec3 end = tied <= 0 ? null : tender.end(i, now.partialTick);
            if (end == null) continue;
            Vec3 hand = hand(tender, i);
            Vector3f at = now.place(hand), way = now.way(end.subtract(hand).normalize());
            Pose.Part rod = now.pose.rod(i).mix(part().at(at.x, at.y + Mth.sin(now.age * 0.11F + i * 2) * 0.4F, at.z).point(way.x, way.y, way.z), out);
            rod.size = Mth.lerp(out, rod.size, 0.8F);
            rod.heat = Math.max(rod.heat, out * (0.55F + 0.15F * Mth.sin(now.age * 0.4F + i)));
        }
    }

    private static void gold(GoldTender tender, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        GoldenFire.render(tender, partialTick, age, poseStack, buffers);
        float t = tender.ticks(partialTick), gather = Ease.part(t, 4, GoldFlicker.RELEASE), flash = Ease.hit(t, GoldFlicker.RELEASE, 6);
        if (t < 0) return;
        Vec3 crown = tender.place(GoldTender.CROWN);
        if (t < GoldFlicker.RELEASE) Light.flare(poseStack, buffers, crown, gather * 0.5F, Metal.GOLD.flame, 0xFFFFE8, age);
        else Light.glow(poseStack, buffers, crown, 1.2F + (1 - flash), Metal.GOLD.core, flash);
    }

    // Mithril

    /** How far one of its rods swings at a shot, in radians. */
    private static final float SWING = 2.2F;

    /** From the middle of the block to where it has beaten something back. */
    private static Vec3 outward(Fencer.Parry parry) {
        return parry.at.subtract(0.5, 0.5, 0.5).normalize();
    }

    /** Which way the rod at a shot points. It swings across the way of that, and every other one the other way around. */
    private static Vec3 blade(Fencer.Parry parry, float along) {
        Vec3 out = outward(parry), side = Math.abs(out.y) > 0.95 ? new Vec3(1, 0, 0) : out.cross(new Vec3(0, 1, 0)).normalize(), up = side.cross(out);
        double angle = (along - 0.5) * SWING * (parry.number % 2 == 0 ? 1 : -1) + parry.number * 0.9;
        return up.scale(Math.cos(angle)).add(side.scale(Math.sin(angle)));
    }

    /** Its rods stand around its head, slanted like the basket on the hilt of a rapier. One of them is at a shot before anybody sees it move, and comes back after that. */
    private static void mithril(Fencer fencer, Scene now, float t) {
        float held = Ease.smooth(fencer.held(now.partialTick)), draw = Ease.smooth(t, 0, Fencer.FLICK - 2) * (1 - Ease.smooth(t, Fencer.END - 8, Fencer.END)), flick = 0;
        for (int i = 0; i < 3; i++) flick = Math.max(flick, Ease.hit(t, Fencer.FLICK + i * Fencer.NEXT, Fencer.NEXT + 1));
        for (int i = 0; i < RODS; i++) {
            float around = i * Mth.HALF_PI + now.age * 0.03F, x = Mth.cos(around), z = Mth.sin(around), away = 0.44F - draw * 0.16F + flick * 0.06F, lean = 0.55F - draw * 0.4F;
            Vector3f at = now.placeHere(new Vec3(0.5 + x * away, 0.98 + draw * 0.22 + Mth.sin(now.age * 0.1F + i * Mth.HALF_PI) * 0.02, 0.5 + z * away)), way = now.wayHere(new Vec3(-z * lean + x * 0.12, 1, x * lean + z * 0.12));
            Pose.Part guard = part().at(at.x, at.y, at.z).point(way.x, way.y, way.z);
            guard.size = 0.95F;
            guard.heat = Math.max(flick, draw * 0.35F);
            now.pose.rod(i).mix(guard, held);
        }
        Pose.Part head = now.pose.head();
        head.move(0, (-0.6F * draw - 0.8F * flick) * held, 0);
        head.heat = Math.max(head.heat, flick * 0.4F);
        Fencer.Parry last = null;
        for (Fencer.Parry parry : fencer.parries()) {
            float age = parry.age(now.partialTick), out = Ease.smooth(age, 0, 1.5F) * (1 - Ease.smooth(age, 7, Fencer.PARRY));
            Vec3 spot = parry.at.subtract(outward(parry).scale(0.25)), blade = blade(parry, Ease.out(age, 0, 5));
            Vector3f at = now.place(spot), way = now.way(blade);
            Pose.Part struck = part().at(at.x, at.y, at.z).point(way.x, way.y, way.z);
            struck.heat = Ease.hit(age, 0, 9);
            now.pose.rod(Math.floorMod(parry.number, RODS)).mix(struck, out);
            last = parry;
        }
        if (last != null) head.turn.slerp(now.looking(outward(last)), Ease.smooth(fencer.glance(now.partialTick)));
    }

    /** What the rod draws behind it while it swings, and the light that it leaves on its way there. */
    private static void mithril(Fencer fencer, Mount mount, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float t = fencer.ticks(partialTick), held = Ease.smooth(fencer.held(partialTick));
        Vec3 crown = mount.place(Fencer.CROWN);
        if (held > 0 && fencer.pylonLevel() != null) RangeLine.draw(fencer, fencer.pylonLevel(), fencer.pos(), held, age, partialTick, poseStack, buffers);
        if (t >= 0 && t < Fencer.FLICK) Light.flare(poseStack, buffers, crown, Ease.part(t, 2, Fencer.FLICK) * 0.4F, Metal.MITHRIL.flame, 0xFFFFFF, age);
        for (int i = 0; i < 3; i++) {
            float flash = Ease.hit(t, Fencer.FLICK + i * Fencer.NEXT, 5);
            if (flash > 0 && i == 0) Light.star(poseStack, buffers, crown, 2 + (int) (flash * 5), Metal.MITHRIL.flame, 0xFFFFFF, flash);
        }
        for (Fencer.Parry parry : fencer.parries()) {
            float since = parry.age(partialTick), hit = Ease.hit(since, 0, 9), swung = Ease.out(since, 0, 5);
            if (hit <= 0) continue;
            Vec3 out = outward(parry), spot = parry.at.subtract(out.scale(0.2));
            Light.streak(poseStack, buffers, crown, spot, 0.07F, Metal.MITHRIL.flame, Ease.hit(since, 0, 5) * 0.8F);
            // A crescent of the places where the rod has just been.
            for (int i = 1; i <= 7; i++) {
                float along = swung - i * 0.11F;
                if (along < 0) break;
                Vec3 blade = blade(parry, along);
                for (int end = -1; end <= 1; end += 2) Light.bar(poseStack, buffers, spot.add(blade.scale(end * 0.22)), spot.add(blade.scale(end * 0.4)), 0.07F, Light.mix(0xFFFFFF, Metal.MITHRIL.flame, i / 7F), hit * (1 - i / 8F), true);
            }
            Light.star(poseStack, buffers, parry.at, 3 + (int) (hit * 6), Metal.MITHRIL.flame, 0xFFFFFF, hit);
            Light.pixelRing(poseStack, buffers, parry.at, out, 0.25F + since * 0.13F, 0.7F, Metal.MITHRIL.flame, Metal.MITHRIL.core, hit);
        }
    }

    // Zinc

    /** Its rods are a hoop above the cage. That closes around its head while it gathers its strength, and bursts open for each shine. If there is something to fill, they strike together after that. */
    private static void zinc(Plating plating, Scene now, float t) {
        float held = Ease.smooth(plating.held(now.partialTick));
        if (held <= 0) return;
        float since = plating.sinceShine(now.partialTick), struck = plating.sinceStrike(now.partialTick), length = Plating.length(plating.range() == Plating.FAR);
        float charge = t < 0 ? 1 - Ease.out(since, 0, 4) : Ease.smooth(t, 0, length), burst = Ease.out(since, 0, 4) * (1 - Ease.smooth(since, 9, 26)), flash = Ease.hit(since, 0, 12);
        float failed = plating.sinceFailure(now.partialTick), raised = plating.isMending() ? Ease.smooth(since, 13, Plating.STRIKE - 6) : Math.max(1 - Ease.smooth(struck, 5, 20), 1 - Ease.smooth(failed, 0, 9));
        float slam = plating.isMending() ? Ease.in(since, Plating.STRIKE - 5, Plating.STRIKE - 1) : failed < struck ? 0 : 1, bounce = Ease.hit(struck, 0, 8);
        float radius = 5.6F - charge * 1.5F + burst * 7, height = -19.5F + charge * 5.5F - burst * 2, wound = t < 0 ? 0 : charge * charge * charge * Mth.TWO_PI * 2;
        for (int i = 0; i < RODS; i++) {
            float around = i * Mth.HALF_PI + now.age * 0.05F + wound, x = Mth.cos(around), z = Mth.sin(around), shake = charge * charge * 0.35F;
            Pose.Part hoop = part().at(x * radius + Mth.sin(now.age * 4.7F + i) * shake, height + Mth.sin(now.age * 0.12F + i * Mth.HALF_PI) * 0.35F + Mth.sin(now.age * 5.9F + i * 2) * shake, z * radius + Mth.cos(now.age * 5.3F + i) * shake)
                    .point(-z * (1 - burst * 0.7F) + x * burst, -burst * 0.8F, x * (1 - burst * 0.7F) + z * burst);
            hoop.size = 0.85F;
            Pose.Part rod = now.pose.rod(i).mix(hoop, held);
            rod.heat = Math.max((0.12F + charge * charge * 0.75F) * held, flash);
            if (raised <= 0) continue;
            // Two on each side, like cymbals.
            float side = i < 2 ? 1 : -1, apart = 1.3F + (1 - slam) * 9 + bounce * 3.2F;
            Vector3f way = now.wayHere(new Vec3(1, 0, 0));
            Pose.Part cymbal = part().at(way.x * side * apart, -21 + (1 - slam) * 2.5F - bounce, (i % 2 == 0 ? 1.4F : -1.4F)).point(way.x * side * (1 - slam) * 0.6F, -1, 0);
            cymbal.size = 0.95F;
            rod.mix(cymbal, raised * held);
            rod.heat = Math.max(rod.heat, bounce);
        }
        Pose.Part head = now.pose.head();
        head.move(Mth.sin(now.age * 5.1F) * charge * charge * 0.25F, charge * 0.9F - burst * 1.6F + bounce * 1.2F, Mth.cos(now.age * 4.3F) * charge * charge * 0.25F);
        head.heat = Math.max(charge * charge * 0.4F * held, flash * 0.6F);
    }

    private static void zinc(Plating plating, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        Level level = plating.pylon().level();
        if (level == null) return;
        float t = plating.ticks(partialTick), since = plating.sinceShine(partialTick), struck = plating.sinceStrike(partialTick), flash = Ease.hit(since, 0, 9), hit = Ease.hit(struck, 0, 9);
        Vec3 heart = plating.heart();
        if (t >= 0) {
            float charge = Ease.part(t, 0, Plating.length(plating.range() == Plating.FAR));
            Light.flare(poseStack, buffers, heart, charge * charge * 0.45F, 0xC4D4DA, 0xFFFFFF, age);
        }
        Light.glow(poseStack, buffers, heart, 1 + (1 - flash) * 2.5F, 0xDCE8EC, flash);
        if (hit > 0) {
            Vec3 clash = plating.place(new Vec3(0.5, 1.32, 0.5));
            Light.star(poseStack, buffers, clash, 3 + (int) (hit * 7), 0xC4D4DA, 0xFFFFFF, hit);
            Light.pixelRing(poseStack, buffers, clash, 0.3F + struck * 0.17F, 0.7F, 0xC4D4DA, 0xFFFFFF, hit);
        }
        Sheen.render(plating, level, partialTick, poseStack, buffers);
        plating.growing().forEach((pos, ticks) -> grow(level, plating.pylon().pos(), pos, ticks + partialTick, partialTick, poseStack, buffers));
    }

    /** Something fills a hole from its middle, and shines until it is done. */
    private static void grow(Level level, BlockPos home, BlockPos pos, float t, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        Minecraft minecraft = Minecraft.getInstance();
        float size = 0.06F + 0.94F * Ease.out(t, 0, Plating.GROWTH - 3), shine = 1 - Ease.part(t, 2, Plating.GROWTH + 2);
        poseStack.pushPose();
        Sheen.enter(poseStack, level, home, pos, partialTick);
        poseStack.translate(0.5, 0.5, 0.5);
        poseStack.scale(size, size, size);
        poseStack.translate(-0.5, -0.5, -0.5);
        minecraft.getBlockRenderer().getModelRenderer().renderModel(poseStack.last(), buffers.getBuffer(Light.CAGE), null, minecraft.getModelManager().getModel(PylonRenderer.COPYCAT), 1, 1, 1, LevelRenderer.getLightColor(level, pos), OverlayTexture.NO_OVERLAY, ModelData.EMPTY, RenderType.cutoutMipped());
        for (Direction side : Direction.values()) {
            Vec3 out = Vec3.atLowerCornerOf(side.getNormal()), up = side.getAxis() == Direction.Axis.Y ? new Vec3(0, 0, 0.5) : new Vec3(0, 0.5, 0);
            Light.shine(poseStack, buffers, new Vec3(0.5, 0.5, 0.5).add(out.scale(0.506)), up.cross(out), up, 0xDCE8EC, shine * 0.6F);
        }
        poseStack.popPose();
    }

    // Copper

    private static void copper(Cupbearers bearers, Scene now) {
        for (int i = 0; i < Cupbearers.RODS; i++) {
            Cupbearers.Rod rod = bearers.rod(i);
            float out = Ease.smooth(rod.out(now.partialTick));
            if (out <= 0) continue;
            Vector3f at = now.place(rod.at(now.partialTick)), way = now.way(rod.axis(now.partialTick));
            now.pose.rod(i).mix(part().at(at.x, at.y, at.z).point(way.x, way.y, way.z), out);
            now.pose.rod(i).heat = (rod.stage() == Cupbearers.Stage.SCOOP || rod.stage() == Cupbearers.Stage.POUR ? 0.35F : 0.2F) * out;
        }
    }

    /** What the rods carry. It spirals up around the rod until it spins on its tip, and slips off when that tips over. */
    private static void copper(Cupbearers bearers, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers, BlockPos pos) {
        for (int i = 0; i < Cupbearers.RODS; i++) {
            Cupbearers.Rod rod = bearers.rod(i);
            float t = rod.ticks(partialTick), spin = age * 0.28F + i * 2;
            Vec3 tip = rod.tip(partialTick), mouth = rod.mouth(partialTick);
            FluidStack load = rod.load(), poured = rod.poured();
            if (!load.isEmpty()) {
                float drawn = rod.stage() == Cupbearers.Stage.SCOOP ? Ease.smooth(t, Cupbearers.SCOOPED, Cupbearers.SCOOP - 6) : 1, around = t * 0.6F + i * 2.1F;
                Vec3 at = mouth.lerp(tip, drawn).add(new Vec3(Mth.cos(around), 0, Mth.sin(around)).scale(0.24 * Mth.sin(drawn * Mth.PI)));
                Liquid.drop(load, at, (0.35F + 0.65F * drawn) * (0.6F + 0.4F * rod.out(partialTick)), 1 + 0.5F * Mth.sin(drawn * Mth.PI), spin, pos, poseStack, buffers);
            }
            if (poured.isEmpty()) continue;
            if (rod.stage() == Cupbearers.Stage.POUR && t < Cupbearers.POURED + 9) {
                float fallen = Ease.part(t, Cupbearers.POURED, Cupbearers.POURED + 8);
                Vec3 end = mouth.subtract(rod.ahead(partialTick).scale(0.15));
                Liquid.drop(poured, tip.lerp(end, fallen * fallen), 1 - 0.75F * Ease.smooth(fallen, 0.45F, 1), 1 + 0.7F * Mth.sin(fallen * Mth.PI), spin, pos, poseStack, buffers);
            } else if (rod.stage() == Cupbearers.Stage.SPILL && t < 10) {
                Liquid.drop(poured, tip.subtract(0, t * t * 0.012, 0), 1 - t / 10, 1 + t * 0.06F, spin, pos, poseStack, buffers);
            }
        }
    }

    // Tin

    /** Where each rod is that is about to be thrown, so that it goes on from there on its own. */
    private static final Map<Scavengers, TinMotions.Place[]> PLACES = new WeakHashMap<>();

    @Nullable
    static TinMotions.Place place(Scavengers crew, int rod) {
        TinMotions.Place[] places = PLACES.get(crew);
        return places == null ? null : places[rod & 3];
    }

    /** Where a rod stands that has something and cannot get rid of it, in a pylon that stands on the ground. */
    private static Vec3 perch(int rod, float age) {
        float around = rod * Mth.HALF_PI + age * 0.03F;
        return new Vec3(0.5 + Mth.cos(around) * 0.24, 1.02 + Mth.sin(age * 0.08F + rod * 1.9F) * 0.02, 0.5 + Mth.sin(around) * 0.24);
    }

    private static void tin(Scavengers crew, Scene now) {
        Level level = crew.pylon().level();
        float missing = 0, kick = 0;
        for (int i = 0; i < RODS; i++) {
            Scavengers.Slot slot = crew.slot(i);
            Pose.Part rod = now.pose.rod(i);
            float t = slot.ticks(now.partialTick), landed = slot.landed(now.partialTick);
            boolean out = slot.state() == Scavengers.State.OUT || slot.state() == Scavengers.State.GONE;
            if (out) missing += 0.25F;
            if (slot.state() == Scavengers.State.RAISED) {
                kick = Math.max(kick, Ease.hit(t, Scavengers.RELEASE - 2, 5));
                rod.mix(raised(now, slot.bearing(), t), Ease.smooth(t, 0, Scavengers.RELEASE - 3));
                rod.heat = Ease.smooth(t, 1, Scavengers.RELEASE) * 0.6F;
            } else if (!out && !slot.load().isEmpty()) {
                Vector3f at = now.placeHere(perch(i, now.age));
                Pose.Part held = part().at(at.x, at.y, at.z);
                held.size = 0.8F;
                rod.mix(held, Ease.smooth(t, 0, 8));
            } else if (slot.state() == Scavengers.State.HOME && t < 6) rod.size *= Ease.over(t, 0, 6);
            Rods.Arrival arrival = slot.arrival();
            if (arrival != null && level != null) {
                // The rest of the way into its place.
                Vec3 corner = Vec3.atLowerCornerOf(crew.pylon().pos());
                Vector3f at = now.place(SubLevels.insideShown(level, crew.pylon().pos(), arrival.at(), now.partialTick).subtract(corner));
                Pose.Part from = part().at(at.x, at.y, at.z);
                now.turn().conjugate().mul(arrival.turn(), from.turn);
                if (from.turn.dot(rod.turn) < 0) from.turn.mul(-1);
                if (!out) rod.size = Math.max(rod.size, 0.6F);
                rod.mix(from, 1 - Ease.smooth(landed / Scavengers.ARRIVAL));
                rod.heat = Math.max(rod.heat, Ease.hit(landed, Scavengers.ARRIVAL * 0.6F, 4) * 0.7F);
            } else if (out) rod.size = 0;
            if (!out && level != null) {
                Vec3 at = SubLevels.outside(level, crew.pylon().pos(), Vec3.atLowerCornerOf(crew.pylon().pos()).add(now.real(rod.at)));
                PLACES.computeIfAbsent(crew, one -> new TinMotions.Place[RODS])[i] = new TinMotions.Place(at, now.turn().mul(rod.turn));
            }
        }
        // Without its rods it cannot keep its balance, as usual.
        now.pose.head().move(Mth.sin(now.age * 0.19F) * missing * 1.1F, Mth.sin(now.age * 0.27F) * missing * 0.9F + kick * 1.3F, Mth.cos(now.age * 0.16F) * missing * 1.1F)
                .turn.premul(new Quaternionf().rotationXYZ(Mth.sin(now.age * 0.15F) * 0.16F * missing, 0, Mth.cos(now.age * 0.12F) * 0.2F * missing));
    }

    /** Up above the cage, back behind the head, and over the top like a javelin. */
    private static Pose.Part raised(Scene now, float bearing, float t) {
        float whip = Ease.in(t, Scavengers.RELEASE - 2.5F, Scavengers.RELEASE), swing = -1.9F * (1 - whip) + 0.35F * whip;
        Vector3f way = now.wayHere(new Vec3(Mth.cos(bearing), 0, Mth.sin(bearing)));
        return part().at(way.x * Mth.sin(swing) * 8, -14.5F - Mth.cos(swing) * 7, way.z * Mth.sin(swing) * 8).point(way.x * Mth.cos(swing), Mth.sin(swing), way.z * Mth.cos(swing));
    }

    /** What those carry that wait for some room in the chest. */
    private static void tin(Scavengers crew, Mount mount, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers, BlockPos pos, int light) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return;
        int lit = LevelRenderer.getLightColor(minecraft.level, pos.relative(mount.top()));
        for (int i = 0; i < RODS; i++) {
            Scavengers.Slot slot = crew.slot(i);
            if (slot.load().isEmpty() || slot.state() != Scavengers.State.HOME) continue;
            float grown = Ease.over(slot.ticks(partialTick), 0, 8) * 0.8F, middle = grown * 0.25F;
            // At its end, with the lower edge there if that is up.
            Vec3 at = mount.place(perch(i, age).add(0, 0.24 + middle, 0)).subtract(0, middle, 0);
            poseStack.pushPose();
            poseStack.translate(at.x, at.y, at.z);
            poseStack.mulPose(Axis.YP.rotation(age * 0.08F + i * 2));
            poseStack.scale(grown, grown, grown);
            minecraft.getItemRenderer().renderStatic(slot.load(), ItemDisplayContext.GROUND, LightTexture.pack(Math.max(LightTexture.block(lit), 9), LightTexture.sky(lit)), OverlayTexture.NO_OVERLAY, poseStack, buffers, minecraft.level, i);
            poseStack.popPose();
        }
    }

    // Nickel

    private static void nickel(Couriers couriers, Scene now) {
        for (int i = 0; i < Couriers.RODS; i++) {
            Couriers.Rod rod = couriers.rod(i);
            float out = rod.out(now.partialTick);
            if (out <= 0) continue;
            Vec3 there = rod.at(now.partialTick), ahead = there.subtract(couriers.home());
            Vector3f at = now.place(there), way = ahead.lengthSqr() < 0.0001 ? now.wayHere(new Vec3(0, 1, 0)) : now.way(ahead.normalize());
            float haste = rod.haste(now.partialTick), grip = rod.grip(now.partialTick);
            Pose.Part part = part().at(at.x, at.y, at.z).point(way.x, way.y, way.z);
            part.turn.premul(new Quaternionf().rotationXYZ(Mth.sin(now.age * 0.31F + i) * 0.1F, 0, Mth.cos(now.age * 0.27F + i) * 0.1F));
            now.pose.rod(i).mix(part, Ease.smooth(out));
            now.pose.rod(i).heat = Math.max(0.25F + haste * 0.35F, grip * 0.9F) * out;
        }
    }

    private static void nickel(Couriers couriers, Mount mount, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers, BlockPos pos, int light) {
        Minecraft minecraft = Minecraft.getInstance();
        Level level = minecraft.level;
        for (int i = 0; i < Couriers.RODS; i++) {
            Couriers.Rod rod = couriers.rod(i);
            float out = rod.out(partialTick);
            Vec3 home = couriers.home(), at = rod.at(partialTick), ahead = at.subtract(home);
            Vec3 way = ahead.lengthSqr() < 0.0001 ? mount.way(new Vec3(0, 1, 0)) : ahead.normalize();
            if (out > 0) Tether.draw(poseStack, buffers, home.add(way.scale(0.2)), at.subtract(way.scale(0.22)), i + pos.hashCode(), age, 0, out * (0.8F + 0.2F * Mth.sin(age * 0.9F + i)));
            ItemStack load = rod.load();
            if (load.isEmpty() || level == null) continue;
            // At the end of the rod, a little further out.
            Vec3 tip = at.add(way.scale(0.42 * out));
            Light.glow(poseStack, buffers, tip, 0.7F, Tether.color(0), 0.5F * out);
            poseStack.pushPose();
            poseStack.translate(tip.x, tip.y, tip.z);
            poseStack.mulPose(Axis.YP.rotation(age * 0.12F + i * 2));
            float size = 0.45F + 0.25F * out;
            poseStack.scale(size, size, size);
            BlockPos there = pos.offset(BlockPos.containing(tip));
            int lit = level.isLoaded(there) ? LevelRenderer.getLightColor(level, there) : light;
            minecraft.getItemRenderer().renderStatic(load, ItemDisplayContext.FIXED, LightTexture.pack(Math.max(LightTexture.block(lit), 9), LightTexture.sky(lit)), OverlayTexture.NO_OVERLAY, poseStack, buffers, level, 0);
            poseStack.popPose();
        }
    }
}
