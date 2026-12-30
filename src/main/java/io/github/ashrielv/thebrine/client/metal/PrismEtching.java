package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.metal.Etcher;
import io.github.ashrielv.thebrine.metal.InvarRune;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.PrismPower;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** How an invar blaze in a prism makes something: a white ray burns on the inventory, and around that its rods write a seal, each of them a quarter. Places are seen from the corner of the pylon, as nobody turns them here. */
final class PrismEtching {
    private static final int RODS = 4, WHITE = 0xFFFFFF, COLOR = Metal.INVAR.flame, CORE = Metal.INVAR.core;
    /** One dot of the seal, and how far away from the wall it is, so that no lock and no edge covers it. */
    private static final double DOT = 1 / 16.0, ABOVE = 0.075;
    /** The dots of the ring in pixels, one quarter after the other. */
    private static final List<int[]> RING = ring(7.5);
    /** How large the rods are over there, and half of how long that makes them. */
    private static final float SIZE = 0.8F, LENGTH = SIZE * 4 / 16;

    private PrismEtching() {
    }

    private static List<int[]> ring(double radius) {
        List<int[]> dots = new ArrayList<>();
        for (int x = -9; x <= 9; x++) for (int y = -9; y <= 9; y++) if (Math.abs(Math.sqrt(x * x + y * y) - radius) < 0.5) dots.add(new int[]{x, y});
        dots.sort(Comparator.comparingDouble(dot -> angle(dot[0], dot[1])));
        return dots;
    }

    private static double angle(double x, double y) {
        double angle = Math.atan2(y, x);
        return angle < 0 ? angle + Mth.TWO_PI : angle;
    }

    /** How much of the seal is there, from 0 to 1. */
    private static float written(float t) {
        return Ease.part(t, Etcher.THERE, Etcher.DONE - 9);
    }

    /** The wall that it writes on. */
    private record Wall(Vec3 middle, Vec3 across, Vec3 up, Vec3 out) {
        static Wall of(Etcher etcher, ClientLevel level, float partialTick) {
            Vec3 out = etcher.out(level, partialTick), up = etcher.up(level, partialTick);
            return new Wall(etcher.spot(level, partialTick), up.cross(out), up, out);
        }

        Vec3 at(double x, double y, double away) {
            return this.middle.add(this.across.scale(x)).add(this.up.scale(y)).add(this.out.scale(away));
        }
    }

    // The rods

    static void etch(Etcher etcher, PylonActs.Scene now) {
        ClientLevel level = Minecraft.getInstance().level;
        float t = etcher.ticks(now.partialTick());
        if (level == null || t < 0) return;
        Wall wall = Wall.of(etcher, level, now.partialTick());
        // There and back on the same way.
        float gone = Math.min(t, (Etcher.END - t) * 1.1F), written = written(t), hit = Ease.hit(t, Etcher.DONE, 8);
        for (int i = 0; i < RODS; i++) {
            Pose.Part rod = now.pose().rod(i), nozzle = PrismTethers.flared(i, RODS, now.spin(), now.age(), 0);
            // It hammers a little while it writes, and jumps back when everything is done.
            float around = (i + written) * Mth.HALF_PI, hammer = written > 0 && written < 1 ? 0.02F + 0.02F * Mth.sin(now.age() * 2.9F + i * 1.7F) : 0;
            Vec3 aside = wall.across.scale(Mth.cos(around)).add(wall.up.scale(Mth.sin(around))), axis = wall.out.scale(0.86).add(aside.scale(0.5));
            Vector3f at = now.place(wall.middle.add(aside.scale(7.5 * DOT)).add(axis.scale(LENGTH + ABOVE + hammer + hit * 0.22))), way = now.way(axis.scale(-1));
            Pose.Part there = PylonActs.part().at(at.x, at.y, at.z).point(way.x, way.y, way.z);
            there.size = SIZE;
            rod.mix(nozzle, Ease.smooth(gone - i * 0.4F, 0, 6)).mix(there, Ease.smooth(gone - i * 0.4F, 4.5F, Etcher.THERE - 1.5F));
            rod.heat = Math.max(Ease.smooth(gone, 2, Etcher.THERE) * 0.45F, hit);
        }
        float ray = ray(t);
        now.pose().head().move(Mth.sin(now.age() * 5.1F) * 0.25F * ray, 0, Mth.cos(now.age() * 4.3F) * 0.25F * ray).heat = Math.max(ray * 0.6F, hit);
    }

    private static float ray(float t) {
        return Ease.smooth(t, Etcher.THERE - 3, Etcher.THERE) * (1 - Ease.smooth(t, Etcher.DONE, Etcher.DONE + 4));
    }

    // The light

    static void etch(Etcher etcher, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        ClientLevel level = Minecraft.getInstance().level;
        float t = etcher.ticks(partialTick);
        if (level == null || t < 0) return;
        Wall wall = Wall.of(etcher, level, partialTick);
        float ray = ray(t), flare = Ease.hit(t, Etcher.DONE, 9), flutter = 0.88F + 0.12F * Mth.sin(age * 3.7F);
        Vec3 from = etcher.place(PrismPower.MUZZLE.add(0, -0.1, 0)), to = wall.at(0, 0, 0);
        if (ray > 0.01F) {
            Light.bar(poseStack, buffers, from, to, 0.15F * flutter * ray, COLOR, 0.3F * ray, true);
            Light.bar(poseStack, buffers, from, to, 0.085F * flutter * ray, CORE, 0.4F * ray, true);
            Light.bar(poseStack, buffers, from, to, 0.045F * ray, WHITE, 1, false);
            Light.glow(poseStack, buffers, from, 1.1F * ray * flutter, CORE, 0.8F * ray);
            Light.star(poseStack, buffers, wall.at(0, 0, 0.05), 2 + (int) (age * 1.3F) % 3, CORE, WHITE, ray);
            Light.glow(poseStack, buffers, wall.at(0, 0, 0.08), (1 + 0.2F * flutter) * ray, CORE, 0.6F * ray);
        }
        seal(etcher, wall, t, age, flare, poseStack, buffers);
        product(etcher, level, wall, t, poseStack, buffers);
        wells(etcher, level, t, age, partialTick, poseStack, buffers);
    }

    /** The ring that the rods write, and in the end a rune inside of it. All of it is hot at first. */
    private static void seal(Etcher etcher, Wall wall, float t, float age, float flare, PoseStack poseStack, MultiBufferSource buffers) {
        float left = 1 - Ease.smooth(t, Etcher.DONE + 3, Etcher.DONE + 10), written = written(t);
        if (written <= 0 || left <= 0) return;
        for (int[] dot : RING) {
            double quarter = angle(dot[0], dot[1]) / Mth.HALF_PI % 1;
            if (quarter > written) continue;
            float cold = Mth.clamp((float) (written - quarter) * 3, 0, 1);
            dot(poseStack, buffers, wall, dot[0] * DOT, dot[1] * DOT, Light.mix(Light.mix(WHITE, COLOR, cold), WHITE, flare), left);
        }
        // Where the hot ends are, there are sparks.
        if (written < 1) for (int i = 0; i < RODS; i++) {
            float around = (i + written) * Mth.HALF_PI;
            Light.star(poseStack, buffers, wall.at(Mth.cos(around) * 7.5 * DOT, Mth.sin(around) * 7.5 * DOT, ABOVE), 1 + (int) (age * 1.7F + i * 1.3F) % 3, CORE, WHITE, 0.9F);
        }
        int sign = etcher.sign(), all = InvarRune.dots(sign), done = Mth.floor(Ease.part(t, Etcher.DONE - 14, Etcher.DONE - 1) * all);
        for (int i = 0; i < done; i++) {
            Vec3 on = InvarRune.dot(Direction.SOUTH, sign, i, 0);
            dot(poseStack, buffers, wall, on.x - 0.5, on.y - 0.5, Light.mix(CORE, WHITE, flare), left);
        }
        Light.glow(poseStack, buffers, wall.at(0, 0, ABOVE), 1.6F + flare * 1.6F, COLOR, (0.35F * written + flare * 0.65F) * left);
    }

    private static void dot(PoseStack poseStack, MultiBufferSource buffers, Wall wall, double x, double y, int color, float strength) {
        Light.tile(poseStack, buffers, wall.at(x, y, ABOVE), wall.across.scale(DOT / 2), wall.up.scale(DOT / 2), color, strength);
    }

    /** It grows out of the ray, white hot, and sinks into the wall when it is done. */
    private static void product(Etcher etcher, ClientLevel level, Wall wall, float t, PoseStack poseStack, MultiBufferSource buffers) {
        float grown = Ease.smooth(t, Etcher.THERE + 6, Etcher.DONE - 6), gone = Ease.smooth(t, Etcher.DONE, Etcher.DONE + 6), size = 0.5F * grown * (1 - gone * 0.6F);
        if (size <= 0.02F || gone >= 1 || etcher.product().isEmpty()) return;
        Vec3 at = wall.at(0, 0, ABOVE + 0.22 - gone * 0.5);
        poseStack.pushPose();
        poseStack.translate(at.x, at.y, at.z);
        // Items show their back to where they look.
        poseStack.mulPose(new Quaternionf().setFromNormalized(new Matrix3f(wall.across.toVector3f().negate(), wall.up.toVector3f(), wall.out.toVector3f().negate())));
        poseStack.scale(size, size, size);
        float heat = 1 - Ease.smooth(t, Etcher.THERE + 14, Etcher.DONE - 2);
        Minecraft.getInstance().getItemRenderer().renderStatic(etcher.product(), ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT, OverlayTexture.pack(OverlayTexture.u(heat * 0.9F), OverlayTexture.v(false)), poseStack, buffers, level, 0);
        poseStack.popPose();
    }

    /** A rune on each side of every tank that it drinks from, and drops of light on their way into the prism. */
    private static void wells(Etcher etcher, ClientLevel level, float t, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float shown = Ease.smooth(t, 1, 8) * (1 - Ease.smooth(t, Etcher.DONE, Etcher.DONE + 8));
        if (shown <= 0.01F) return;
        Vec3 chamber = etcher.place(PrismPower.CHAMBER);
        for (Vec3 well : etcher.wells(level, partialTick)) {
            for (int side = 0; side < 4; side++) {
                float turn = side * Mth.HALF_PI;
                Vec3 across = new Vec3(Mth.cos(turn), 0, Mth.sin(turn)), up = new Vec3(0, 1, 0), out = across.cross(up).scale(-1);
                Wall wall = new Wall(well.add(out.scale(0.53)), out.cross(up).scale(-1), up, out);
                int all = InvarRune.dots(etcher.sign()), done = Mth.floor(Ease.part(t, 1, Etcher.THERE) * all);
                for (int i = 0; i < done; i++) {
                    Vec3 on = InvarRune.dot(Direction.SOUTH, etcher.sign(), i, 0);
                    Light.tile(poseStack, buffers, wall.at((on.x - 0.5) * 1.2, (on.y - 0.5) * 1.2, 0), wall.across.scale(DOT * 0.6), up.scale(DOT * 0.6), Light.mix(COLOR, WHITE, 0.3F + 0.3F * Mth.sin(age * 0.4F)), shown);
                }
            }
            Light.glow(poseStack, buffers, well, 2.2F, COLOR, 0.4F * shown);
            Vec3 way = chamber.subtract(well);
            for (int i = 0; i < 6; i++) {
                float along = Mth.frac(age * 0.045F + i / 6F), near = Mth.sin(along * Mth.PI);
                Light.star(poseStack, buffers, well.add(way.scale(along)).add(0, near * 0.35, 0), 1, COLOR, CORE, near * shown);
            }
        }
    }
}
