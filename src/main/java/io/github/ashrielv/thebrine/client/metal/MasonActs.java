package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.ashrielv.thebrine.metal.InvarRune;
import io.github.ashrielv.thebrine.metal.Mason;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.pet.Mount;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** What an invar blaze in a pylon does while it builds something, or watches over a place: its beams, its runes, and how it keeps others out of its business. */
final class MasonActs {
    private static final int RODS = Mason.RODS;
    /** What its beams and runes are made of, and the color of what is missing. */
    private static final int LIGHT = 0xC4D0D0, WHITE = 0xFFFFFF, RED = 0xFF3A2E, PALE_RED = 0xFFB4A0;
    /** Ticks in which a block comes up out of its container. */
    private static final float LIFT = 5;
    /** How large it is on its way, and half as long as a dot of a rune, in blocks. */
    private static final float SMALL = 0.42F, DOT = 1 / 32F;
    /** Ticks for one step of a pair of dividers. */
    private static final float STEP = 26;

    private MasonActs() {
    }

    // Where things are

    /** Where the rod floats that holds this beam, in a pylon that stands on the ground. */
    private static Vec3 perch(int rod, float age) {
        float around = rod * Mth.HALF_PI + Mth.PI / 4 + age * 0.012F;
        return new Vec3(0.5 + Mth.cos(around) * 0.52, 1.02 + Mth.sin(age * 0.1F + rod * 1.7F) * 0.03, 0.5 + Mth.sin(around) * 0.52);
    }

    /** Where something is that is on its way, seen from the corner of the pylon: straight up at first, and then over there. */
    private static Vec3 carried(Mason mason, Mason.Flight flight, float t, float partialTick) {
        Vec3 from = mason.seen(flight.from, partialTick), to = mason.seen(flight.to, partialTick);
        boolean own = flight.from.equals(mason.pylon().pos());
        Vec3 up = own ? mason.place(new Vec3(0.5, 1.5, 0.5)) : from.add(0, 1.15, 0);
        if (own) from = mason.place(new Vec3(0.5, 0.7, 0.5));
        float lift = own ? LIFT * 0.4F : LIFT;
        if (t < lift) return from.lerp(up, Ease.out(t, 0, lift));
        float along = Ease.smooth(t, lift, flight.length);
        // A little higher in the middle, so that it does not go through everything in between.
        return up.lerp(to, along).add(0, Mth.sin(along * Mth.PI) * Math.min(up.distanceTo(to) * 0.12, 2.5), 0);
    }

    /** The one that this rod holds, the last one first, or null. */
    @Nullable
    private static Mason.Flight held(Mason mason, int rod) {
        Mason.Flight held = null;
        for (Mason.Flight flight : mason.flights()) if (flight.rod == rod && (held == null || !flight.hasLanded())) held = flight;
        return held;
    }

    // Rods and head

    static void pose(Mason mason, PylonActs.Scene now, float t) {
        float guard = Ease.smooth(mason.guard(now.partialTick())), busy = Ease.smooth(mason.busy(now.partialTick()));
        if (guard > 0) for (int i = 0; i < RODS; i++) now.pose().rod(i).mix(dividers(now, i), guard);
        Vec3 heart = mason.place(new Vec3(0.5, 0.65, 0.5)), sum = Vec3.ZERO;
        float kick = 0;
        for (int i = 0; i < RODS; i++) {
            Mason.Flight flight = held(mason, i);
            Pose.Part rod = now.pose().rod(i);
            if (flight == null) {
                if (busy > 0) {
                    // It stays up there for a moment, in case that something else comes.
                    Vector3f at = now.placeHere(perch(i, now.age()));
                    Pose.Part ready = PylonActs.part().at(at.x, at.y, at.z);
                    ready.size = 0.85F;
                    rod.mix(ready, busy * (1 - guard * 0.6F));
                }
                continue;
            }
            float ticks = flight.ticks(now.partialTick()), up = Ease.out(ticks, 0, 4) * (1 - Ease.smooth(ticks, flight.length + 1, flight.length + 6)), start = Ease.hit(ticks, 0, 7), end = Ease.hit(ticks, flight.length, 6);
            Vec3 perch = mason.place(perch(i, now.age())), way = carried(mason, flight, Math.min(ticks, flight.length), now.partialTick()).subtract(perch).normalize();
            sum = sum.add(way.scale(up));
            Vector3f at = now.place(perch), ahead = now.way(way);
            float back = start * 2.2F + end * 1.2F;
            Pose.Part aiming = PylonActs.part().at(at.x - ahead.x * back, at.y - ahead.y * back, at.z - ahead.z * back).point(ahead.x, ahead.y, ahead.z);
            aiming.size = 0.9F;
            rod.mix(aiming, Math.max(up, busy * 0.9F));
            rod.heat = Math.max(rod.heat, Math.max(0.45F * up, end));
            kick = Math.max(kick, end);
        }
        Pose.Part head = now.pose().head();
        // It looks after what it has just sent away.
        if (sum.lengthSqr() > 0.001) head.turn.slerp(now.looking(sum.normalize()), busy * 0.75F);
        else if (guard > 0) head.turn.rotateY(Mth.sin(now.age() * 0.045F) * 0.5F * guard * (1 - busy));
        head.move(0, -kick * 0.5F, 0);
        if (t >= 0) clang(now, t);
        grip(mason, now);
        head.heat = Math.max(head.heat, kick * 0.3F);
    }

    /** Two of them are a pair of dividers that walks around above the cage, one leg after the other, as if it was measuring something. */
    private static Pose.Part dividers(PylonActs.Scene now, int rod) {
        int pair = rod / 2, side = rod % 2 == 0 ? 1 : -1;
        float steps = now.age() / STEP + pair * 0.5F, step = Mth.floor(steps), part = Ease.smooth(Mth.frac(steps), 0.25F, 0.85F), lifted = Mth.sin(part * Mth.PI);
        // The leg that stands still is the other one with each step.
        boolean swings = (Mth.floor(step) & 1) == (side > 0 ? 0 : 1);
        float around = pair * Mth.PI + (step + part) * 0.42F, turn = around + (step + part) * Mth.HALF_PI * 0.5F, spread = 0.42F + 0.16F * lifted;
        float x = Mth.cos(around) * 8.4F, z = Mth.sin(around) * 8.4F, legX = Mth.cos(turn) * side, legZ = Mth.sin(turn) * side;
        // From the hinge down to its foot. In the model, up is negative.
        float length = 4.6F, apex = -23.5F - lifted * 0.7F;
        Pose.Part leg = PylonActs.part().at(x + legX * Mth.sin(spread) * length, apex + Mth.cos(spread) * length - (swings ? lifted * 0.8F : 0), z + legZ * Mth.sin(spread) * length)
                .point(legX * Mth.sin(spread), Mth.cos(spread), legZ * Mth.sin(spread));
        leg.size = 0.82F;
        leg.heat = 0.1F + 0.25F * Ease.hit(Mth.frac(steps) * STEP, STEP * 0.85F, 6);
        return leg;
    }

    /** All four of them go up and strike together over its head. Then they stay there, and shake until the runes flare up. */
    private static void clang(PylonActs.Scene now, float t) {
        float wide = Ease.smooth(t, 0, Mason.CLANG - 3), slam = Ease.in(t, Mason.CLANG - 3, Mason.CLANG), hit = Ease.hit(t, Mason.CLANG, 9), back = Ease.smooth(t, Mason.FLARE + 3, Mason.POURED - 1), glow = Ease.smooth(t, Mason.CLANG, Mason.FLARE), flare = Ease.hit(t, Mason.FLARE, 10);
        for (int i = 0; i < RODS; i++) {
            float around = i * Mth.HALF_PI + now.age() * 0.03F * (1 - slam), x = Mth.cos(around), z = Mth.sin(around), out = 1.5F + (1 - slam) * 8.5F + hit * 2.8F * Math.abs(Mth.cos(t * 1.1F)) + flare * 6, shake = glow * (1 - back) * 0.35F;
            Pose.Part bell = PylonActs.part().at(x * out + Mth.sin(now.age() * 5.1F + i) * shake, -22 + (1 - slam) * 2 - flare * 1.5F, z * out + Mth.cos(now.age() * 4.6F + i) * shake).lean(around, (1 - slam) * 0.55F + flare * 0.5F);
            bell.size = 0.95F;
            Pose.Part rod = now.pose().rod(i).mix(bell, wide * (1 - back));
            rod.heat = Math.max(rod.heat, Math.max(hit, Math.max(glow * 0.6F * (1 - back), flare)));
        }
        now.pose().head().move(0, hit * 1.4F - flare, 0);
    }

    /** Two of them fly to the pylon of somebody else, and press the halves of its cage together. */
    private static void grip(Mason mason, PylonActs.Scene now) {
        float t = mason.grip(now.partialTick());
        Level level = mason.pylon().level();
        BlockPos captive = mason.captive();
        if (t < 0 || level == null || captive == null) return;
        Pylon other = Pylon.at(level, captive);
        Mount mount = other == null ? mason.pylon().mount() : other.mount();
        float there = Ease.smooth(t, 0, Mason.REACH) * (1 - Ease.smooth(t, Mason.RELEASE, Mason.BACK)), fit = other == null ? Pylon.FIT : other.fit(now.partialTick());
        for (int side = 0; side < 2; side++) {
            // They lie across the outside of each half, close to the top, and get pushed away a little whenever the blaze in there tries to get out.
            float pushed = (float) Math.tan(Rattle.gap(fit, side) * Mth.DEG_TO_RAD) * 9 / 16, apart = (1 - Ease.in(t, Mason.REACH - 3, Mason.REACH + 1)) * 0.5F, sign = side == 0 ? -1 : 1;
            Vec3 at = mount.place(new Vec3(0.5 + sign * (0.58 + pushed + apart), 0.7 + Mth.sin(now.age() * 1.9F + side) * 0.01, 0.5));
            Vec3 way = mount.way(new Vec3(0, 0, 1));
            Vec3 seen = across(level, mason.pylon().pos(), captive, at, now.partialTick()), ahead = across(level, mason.pylon().pos(), captive, at.add(way), now.partialTick()).subtract(seen);
            Vector3f place = now.place(seen), turn = now.way(ahead.normalize());
            Pose.Part bar = PylonActs.part().at(place.x, place.y, place.z).point(turn.x, turn.y, turn.z), rod = now.pose().rod(2 + side);
            bar.size = 1.05F;
            // In an arc, not through the ground.
            rod.mix(bar, there).move(0, -Mth.sin(there * Mth.PI) * 9, 0);
            rod.heat = Math.max(rod.heat, there * (0.35F + 0.65F * Ease.hit(t, Mason.REACH, 8)));
        }
        // It is annoyed, and shakes its head.
        Pose.Part head = now.pose().head();
        float fuss = (1 - Ease.smooth(t, 22, 30)) * Ease.smooth(t, 0, 4);
        Vec3 way = mason.seen(captive, now.partialTick()).subtract(0.5, 0.5, 0.5);
        if (way.lengthSqr() > 0.01) head.turn.slerp(now.looking(way.normalize()), Ease.smooth(t, 0, 6) * (1 - Ease.smooth(t, Mason.RELEASE, Mason.BACK)));
        head.turn.rotateY(Mth.sin(t * 1.5F) * 0.4F * fuss);
        head.move(0, Mth.sin(t * 2.3F) * 0.5F * fuss, 0);
    }

    private static Vec3 across(Level level, BlockPos home, BlockPos there, Vec3 at, float partialTick) {
        return Sheen.shown(level, home, there, Vec3.atLowerCornerOf(there).add(at), partialTick);
    }

    // Light

    static void light(Mason mason, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        Level level = mason.pylon().level();
        if (level == null) return;
        for (Mason.Flight flight : mason.flights()) carry(mason, flight, level, age, partialTick, poseStack, buffers, light);
        float t = mason.ticks(partialTick), hit = t < 0 ? 0 : Ease.hit(t, Mason.CLANG, 9);
        if (hit > 0) {
            Vec3 clash = mason.place(new Vec3(0.5, 1.38, 0.5));
            Light.star(poseStack, buffers, clash, 3 + (int) (hit * 7), LIGHT, WHITE, hit);
            Light.pixelRing(poseStack, buffers, clash, 0.3F + (t - Mason.CLANG) * 0.17F, 0.7F, LIGHT, WHITE, hit);
        }
        BlockPos home = mason.pylon().pos();
        if (t >= Mason.CLANG && mason.well() != null) pour(mason, level, home, t, age, partialTick, poseStack, buffers);
        // All that it watches over is in the same place as the pylon, so there is nothing to turn.
        for (Mason.Rune rune : mason.runes()) {
            Vec3 corner = Vec3.atLowerCornerOf(rune.pos.subtract(home));
            float since = rune.ticks(partialTick);
            if (rune.doom) doom(level, rune, corner, since, poseStack, buffers);
            else {
                float shown = Ease.smooth(since, 0, 12);
                floating(poseStack, buffers, corner.add(0.5, 0.5 + Mth.sin(age * 0.09F + rune.sign()) * 0.05, 0.5), age * 0.045F + rune.sign(), rune.sign(), 1.25F, RED, PALE_RED, shown * (0.8F + 0.2F * Mth.sin(age * 0.13F + rune.sign())));
            }
        }
        mason.flashes().forEach((pos, ticks) -> {
            float since = ticks + partialTick, left = 1 - since / Mason.SPARK;
            if (left <= 0) return;
            Vec3 at = Vec3.atCenterOf(pos.subtract(home));
            Light.star(poseStack, buffers, at, 1 + (int) (left * left * 9), WHITE, WHITE, left);
            Light.glow(poseStack, buffers, at, 0.5F + left, LIGHT, left * 0.7F);
        });
    }

    /** The beam from the rod, and what is at the end of it. */
    private static void carry(Mason mason, Mason.Flight flight, Level level, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        float t = flight.ticks(partialTick), landed = t - flight.length;
        Vec3 at = carried(mason, flight, Math.min(t, flight.length), partialTick), to = mason.seen(flight.to, partialTick), perch = mason.place(perch(flight.rod, age));
        Vec3 way = at.subtract(perch).normalize(), tip = perch.add(way.scale(0.22));
        float power = Ease.smooth(t, 0, 3) * (1 - Ease.part(landed, 0, 5)), flutter = 0.85F + 0.15F * Mth.sin(age * 3.1F + flight.rod);
        boolean bare = flight.state.isAir() && flight.stack.isEmpty();
        // Without anything to carry it is there at once.
        Vec3 end = bare ? to : at;
        Light.bar(poseStack, buffers, tip, end, 0.09F * flutter, LIGHT, 0.3F * power, true);
        Light.bar(poseStack, buffers, tip, end, 0.035F, WHITE, power, false);
        Light.flare(poseStack, buffers, tip, 0.12F * flutter * power, LIGHT, WHITE, age);
        if (landed >= 0) {
            float flash = 1 - Ease.part(landed, 0, 6);
            Light.glow(poseStack, buffers, to, 1.5F, LIGHT, flash * 0.7F);
            if (bare) Light.star(poseStack, buffers, to, 1 + (int) (flash * 5), LIGHT, WHITE, flash);
            return;
        }
        if (bare) return;
        Light.glow(poseStack, buffers, at, 0.9F, LIGHT, 0.45F * power);
        // It grows into its place, and is straight again when it gets there.
        float near = Ease.smooth(t, flight.length - 5, flight.length), size = Mth.lerp(near, SMALL * Ease.out(t, 0, 4), 0.98F), spin = (1 - near) * (age * 0.16F + flight.rod * 1.3F);
        BlockPos here = mason.pylon().pos().offset(BlockPos.containing(at));
        int lit = level.isLoaded(here) ? LevelRenderer.getLightColor(level, here) : light;
        lit = LightTexture.pack(Math.max(LightTexture.block(lit), 9), LightTexture.sky(lit));
        poseStack.pushPose();
        poseStack.translate(at.x, at.y, at.z);
        poseStack.mulPose(Axis.YP.rotation(spin));
        poseStack.mulPose(Axis.XP.rotation(spin * 0.35F));
        poseStack.scale(size, size, size);
        if (flight.state.isAir() || flight.state.getRenderShape() == RenderShape.INVISIBLE) Minecraft.getInstance().getItemRenderer().renderStatic(flight.stack, ItemDisplayContext.FIXED, lit, OverlayTexture.NO_OVERLAY, poseStack, buffers, level, 0);
        else {
            poseStack.translate(-0.5, -0.5, -0.5);
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(flight.state, poseStack, buffers, lit, OverlayTexture.NO_OVERLAY);
        }
        poseStack.popPose();
    }

    // Runes

    /** The one over the tank, and the same one lying in every place that the fluid is for. */
    private static void pour(Mason mason, Level level, BlockPos home, float t, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float flare = Ease.hit(t, Mason.FLARE, Mason.POURED - Mason.FLARE), after = Ease.part(t, Mason.FLARE, Mason.POURED), charge = Ease.part(t, Mason.FLARE - 14, Mason.FLARE), shown = 1 - Ease.smooth(after, 0.3F, 1);
        int color = Light.mix(LIGHT, WHITE, Math.max(charge, flare));
        Vec3 well = mason.seen(mason.well(), partialTick);
        float early = Ease.over(t, Mason.CLANG, Mason.CLANG + 8);
        floating(poseStack, buffers, well.add(0, Mth.sin(age * 0.1F) * 0.05, 0), age * 0.05F, mason.sign(), (1.3F + flare * 0.5F) * early, color, WHITE, shown);
        Light.glow(poseStack, buffers, well, 1.4F + flare * 2, LIGHT, (0.3F + charge * 0.4F) * shown);
        if (mason.pools().isEmpty()) return;
        BlockPos first = mason.pools().getFirst();
        poseStack.pushPose();
        Sheen.enter(poseStack, level, home, first, partialTick);
        int i = 0;
        for (BlockPos pos : mason.pools()) {
            // One after the other.
            float late = Mason.CLANG + 2 + 12F * i++ / mason.pools().size(), here = Ease.smooth(t, late, late + 6) * shown;
            if (here <= 0.02F) continue;
            Vec3 middle = Vec3.atCenterOf(pos.subtract(first));
            lying(poseStack, buffers, middle, mason.sign(), 1.35F + flare * 0.5F, color, here);
            if (charge > 0 || flare > 0) Light.shine(poseStack, buffers, middle, new Vec3(0.5, 0, 0), new Vec3(0, 0, 0.5), LIGHT, (charge * 0.3F + flare * 0.7F) * here);
        }
        poseStack.popPose();
    }

    /** On all sides of a block that somebody can see. It is written dot by dot, and flares up in the end. */
    private static void doom(Level level, Mason.Rune rune, Vec3 corner, float t, PoseStack poseStack, MultiBufferSource buffers) {
        int sign = rune.sign(), all = InvarRune.dots(sign), done = Math.min((int) (t * 1.6F), all);
        float flare = Ease.in(t, Mason.DOOM - 16, Mason.DOOM), pulse = 0.75F + 0.25F * Mth.sin(t * 0.35F);
        BlockState state = level.getBlockState(rune.pos);
        for (Direction face : Direction.values()) {
            BlockPos next = rune.pos.relative(face);
            if (face == Direction.DOWN || level.getBlockState(next).isSolidRender(level, next)) continue;
            // It is on the outside of the block, however large that is.
            double high = face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? state.getShape(level, rune.pos).max(face.getAxis()) - 1 : -state.getShape(level, rune.pos).min(face.getAxis());
            Vec3 front = corner.add(Vec3.atLowerCornerOf(face.getNormal()).scale(1 + (Double.isFinite(high) ? high : 0)));
            for (int dot = 0; dot < done; dot++) {
                int color = Light.mix(Light.mix(WHITE, Metal.INVAR.flame, Math.min((t - dot / 1.6F) / 14, 1)), WHITE, flare);
                InvarMotions.dot(poseStack, buffers, front.add(InvarRune.dot(face, sign, dot, 0.012)), face, DOT, color, Math.max(pulse, flare));
            }
            Light.glow(poseStack, buffers, front.add(InvarRune.middle(face)).add(Vec3.atLowerCornerOf(face.getNormal()).scale(0.08)), 0.7F + flare * 1.6F, Metal.INVAR.flame, 0.25F + flare * 0.7F);
        }
    }

    /** One that stands in the air and turns around slowly. */
    private static void floating(PoseStack poseStack, MultiBufferSource buffers, Vec3 middle, float turn, int sign, float size, int color, int core, float strength) {
        if (strength <= 0.02F || size <= 0) return;
        Vec3 across = new Vec3(Mth.cos(turn), 0, Mth.sin(turn)), up = new Vec3(0, 1, 0), out = across.cross(up).scale(DOT * 0.9);
        for (int dot = 0; dot < InvarRune.dots(sign); dot++) {
            Vec3 on = InvarRune.dot(Direction.SOUTH, sign, dot, 0).subtract(0.5, 0.5, 0), at = middle.add(across.scale(on.x * size)).add(up.scale(on.y * size));
            // From behind it is a mirror image, and a little bit thick.
            Light.bar(poseStack, buffers, at.subtract(out), at.add(out), DOT * 2 * size, color, strength, false);
        }
        Light.glow(poseStack, buffers, middle, 1.1F * size, color, 0.35F * strength);
        Light.glow(poseStack, buffers, middle, 0.4F * size, core, 0.25F * strength);
    }

    private static void lying(PoseStack poseStack, MultiBufferSource buffers, Vec3 middle, int sign, float size, int color, float strength) {
        Vec3 across = new Vec3(DOT * size, 0, 0), along = new Vec3(0, 0, DOT * size);
        for (int dot = 0; dot < InvarRune.dots(sign); dot++) Light.tile(poseStack, buffers, middle.add(InvarRune.dot(Direction.UP, sign, dot, 0).subtract(0.5, 0, 0.5).scale(size)), across, along, color, strength);
    }
}
