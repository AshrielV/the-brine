package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.ashrielv.thebrine.metal.Couriers;
import io.github.ashrielv.thebrine.metal.LeadBlaze;
import io.github.ashrielv.thebrine.metal.LeadTurret;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.PlatinumBlaze;
import io.github.ashrielv.thebrine.metal.PlatinumFlicker;
import io.github.ashrielv.thebrine.metal.PlatinumTurret;
import io.github.ashrielv.thebrine.pet.PylonJob;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** What the blazes in pylons do while they work. All of it starts from how they usually float there, and the four rods and the head can go anywhere. */
final class PylonActs {
    private static final int RODS = 4;
    /** How fast the head of a platinum one spins while it shines, in radians per tick. */
    private static final float ROLL = 0.55F, SPIN_UP = 16;

    /**
     * One of them in this frame.
     *
     * @param front how far its front is turned away from the north, in radians
     */
    record Scene(Pose pose, float front, float age, float partialTick, float fire) {
        /** From a direction in the block to one of the model. */
        Vector3f way(Vec3 way) {
            Vector3f turned = way.toVector3f().rotateY(-this.front);
            return turned.set(-turned.x, -turned.y, turned.z);
        }

        /** From a place in the block to one of the model, in pixels. */
        Vector3f place(Vec3 at) {
            return this.way(at.subtract(0.5, 0, 0.5)).mul(16);
        }

        /** How a rod floats around while it does nothing. */
        float around(int rod) {
            return rod * Mth.HALF_PI + this.age * 0.055F;
        }
    }

    private PylonActs() {
    }

    private static Pose.Part part() {
        return new Pose(1, -1).rod(0);
    }

    static void pose(PylonJob job, Scene now) {
        if (job instanceof PlatinumTurret turret) platinum(turret, now);
        else if (job instanceof LeadTurret turret) lead(turret, now);
        else if (job instanceof Couriers couriers) nickel(couriers, now);
    }

    /** What glows. The origin is the corner of the block, and nothing is turned. */
    static void light(PylonJob job, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers, BlockPos pos, int light) {
        if (job instanceof PlatinumTurret turret) platinum(turret, age, partialTick, poseStack, buffers);
        else if (job instanceof LeadTurret turret) lead(turret, age, partialTick, poseStack, buffers);
        else if (job instanceof Couriers couriers) nickel(couriers, age, partialTick, poseStack, buffers, pos, light);
    }

    /** Turns a head so that it looks this way. */
    private static Quaternionf looking(Vector3f way) {
        return new Quaternionf().rotationYXZ((float) Mth.atan2(-way.x, -way.z), (float) Math.asin(Mth.clamp(way.y, -1, 1)), 0);
    }

    // Platinum

    private static void platinum(PlatinumTurret turret, Scene now) {
        float height = Ease.smooth(turret.height(now.partialTick));
        if (height <= 0) return;
        Pose.Part head = now.pose.head();
        Quaternionf aim = looking(now.way(turret.aim(now.partialTick).normalize()));
        head.at.y = Mth.lerp(height, head.at.y, -24 + Mth.sin(now.age * 0.09F) * 0.5F);
        head.turn.slerp(aim, height);
        float t = turret.ticks(now.partialTick);
        if (turret.isStrong()) strong(now, aim, t, height);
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

    private static void platinum(PlatinumTurret turret, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float t = turret.ticks(partialTick), power = turret.beamPower(partialTick);
        if (t < 0) return;
        Vec3 aim = turret.aim(partialTick), way = aim.normalize(), head = PlatinumTurret.HEAD, eyes = head.add(way.scale(turret.isStrong() ? 0.5 : 0.32)), end = head.add(aim);
        int flame = Metal.PLATINUM.flame;
        if (turret.isStrong()) {
            float charge = Ease.part(t, PlatinumBlaze.SNAP, PlatinumBlaze.FIRE);
            Light.glow(poseStack, buffers, eyes, Ease.hit(t, PlatinumBlaze.SNAP, 7) * 3, Metal.PLATINUM.core, 0.9F);
            if (charge > 0 && t < PlatinumBlaze.FIRE) Light.flare(poseStack, buffers, eyes, charge * charge * 0.75F, flame, 0xFFFFFF, age);
            Light.beam(poseStack, buffers, eyes, end, 0.19F, flame, 0xFFFFFF, power, age);
            return;
        }
        float charge = Ease.part(t, PlatinumFlicker.SLAM, PlatinumFlicker.FIRE);
        Vec3 bundle = new Vec3(0.5, 0.8, 0.5);
        Light.glow(poseStack, buffers, bundle, Ease.hit(t, PlatinumFlicker.SLAM, 7) * 2.4F, Metal.PLATINUM.core, 0.9F);
        if (t < PlatinumFlicker.FIRE) {
            // From the rods up to the head.
            Light.beam(poseStack, buffers, bundle, head.subtract(0, 0.2, 0), 0.045F, flame, 0xFFFFFF, charge, age);
            Light.glow(poseStack, buffers, eyes, charge * charge * 1.1F, flame, 0.9F);
        }
        Light.beam(poseStack, buffers, eyes, end, 0.11F, flame, 0xFFFFFF, power, age);
    }

    // Lead

    private static void lead(LeadTurret turret, Scene now) {
        float pace = turret.spinner().pace(), out = Ease.smooth(turret.out(now.partialTick)), whirl = turret.spinner().angle(now.partialTick);
        if (out > 0) {
            for (int arm = 0; arm < LeadTurret.ARMS; arm++) {
                float around = whirl + arm * Mth.HALF_PI, x = Mth.cos(around), z = Mth.sin(around), radius = LeadTurret.armRadius(pace);
                Vector3f at = now.place(new Vec3(0.5 + x * radius / 16, 0.55, 0.5 + z * radius / 16)), way = now.way(new Vec3(x + z * pace * 0.22F, -0.1F * (1 - pace), z - x * pace * 0.22F));
                Pose.Part rod = now.pose.rod(arm).mix(part().at(at.x, at.y, at.z).point(way.x, way.y, way.z), out);
                rod.size = Mth.lerp(out, rod.size, 1.15F);
                rod.heat = pace * 0.5F * out;
            }
            now.pose.head().move(0, Mth.sin(now.age * 1.3F) * pace * 0.35F, 0);
        }
        float grown = turret.grown(now.partialTick), t = turret.ticks(now.partialTick);
        now.pose.rod(0).size *= grown;
        if (grown < 1) now.pose.rod(0).heat = Math.max(now.pose.rod(0).heat, (1 - grown) * 0.9F);
        if (t < 0) return;
        float rise = Ease.smooth(t, 0, LeadBlaze.RAISED), aim = Ease.smooth(t, 6, 18), hot = Ease.part(t, LeadBlaze.RAISED, LeadBlaze.HOT), pull = Ease.smooth(t, LeadBlaze.HOT - 3, LeadBlaze.HURL - 1), kick = Ease.hit(t, LeadBlaze.HURL, 13);
        if (t < LeadBlaze.HURL) {
            Vector3f way = now.way(turret.aim(now.partialTick).normalize()), at = now.place(LeadTurret.ROD);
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

    private static void lead(LeadTurret turret, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        poseStack.pushPose();
        poseStack.translate(0.5, 0, 0.5);
        Extras.trails(poseStack, buffers, turret.spinner(), LeadTurret.ARMS, LeadTurret.armRadius(turret.spinner().pace()) / 16, 0.55F, partialTick);
        poseStack.popPose();
        float t = turret.ticks(partialTick), hot = Ease.part(t, LeadBlaze.RAISED, LeadBlaze.HOT), flash = Ease.hit(t, LeadBlaze.HURL, 7);
        if (t < 0) return;
        if (t < LeadBlaze.HURL) Light.glow(poseStack, buffers, LeadTurret.ROD, hot * (1.5F + 0.15F * Mth.sin(age * 1.7F)), Metal.IRON.flame, hot * 0.8F);
        Light.glow(poseStack, buffers, LeadTurret.ROD, flash * 3, Metal.IRON.core, flash);
    }

    // Nickel

    private static void nickel(Couriers couriers, Scene now) {
        for (int i = 0; i < Couriers.RODS; i++) {
            Couriers.Rod rod = couriers.rod(i);
            float out = rod.out(now.partialTick);
            if (out <= 0) continue;
            Vec3 there = rod.at(now.partialTick), ahead = there.subtract(Couriers.HOME);
            Vector3f at = now.place(there), way = now.way(ahead.lengthSqr() < 0.0001 ? new Vec3(0, 1, 0) : ahead.normalize());
            float haste = rod.haste(now.partialTick), grip = rod.grip(now.partialTick);
            Pose.Part part = part().at(at.x, at.y, at.z).point(way.x, way.y, way.z);
            part.turn.premul(new Quaternionf().rotationXYZ(Mth.sin(now.age * 0.31F + i) * 0.1F, 0, Mth.cos(now.age * 0.27F + i) * 0.1F));
            now.pose.rod(i).mix(part, Ease.smooth(out));
            now.pose.rod(i).heat = Math.max(0.25F + haste * 0.35F, grip * 0.9F) * out;
        }
    }

    private static void nickel(Couriers couriers, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers, BlockPos pos, int light) {
        Minecraft minecraft = Minecraft.getInstance();
        Level level = minecraft.level;
        for (int i = 0; i < Couriers.RODS; i++) {
            Couriers.Rod rod = couriers.rod(i);
            float out = rod.out(partialTick);
            Vec3 at = rod.at(partialTick), ahead = at.subtract(Couriers.HOME);
            Vec3 way = ahead.lengthSqr() < 0.0001 ? new Vec3(0, 1, 0) : ahead.normalize();
            if (out > 0) Tether.draw(poseStack, buffers, Couriers.HOME.add(way.scale(0.2)), at.subtract(way.scale(0.22)), i + pos.hashCode(), age, 0, out * (0.8F + 0.2F * Mth.sin(age * 0.9F + i)));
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
