package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.metal.Arc;
import io.github.ashrielv.thebrine.metal.ElectrumBlaze;
import io.github.ashrielv.thebrine.metal.ElectrumFlicker;
import io.github.ashrielv.thebrine.metal.ElectrumMob;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.MetalBlaze;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.metal.Rods;
import io.github.ashrielv.thebrine.metal.Surge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** How those of electrum crackle, take aim, tear at their rods, and vanish. Called after they have been put in their usual circles. */
final class ElectrumMotions {
    /** Where the motion keeps what it knows about each rod. */
    private static final int GROWN = 8;
    /** The two rods of the Flicker that the lightning jumps from, and how far to the side of its eyes they are, in pixels. */
    private static final int[] PRONGS = {4, 6};
    private static final float APART = 4.6F;

    private ElectrumMotions() {
    }

    // The Flicker

    static void flicker(ElectrumFlicker flicker, Moment now) {
        float glow = flicker.glow(now.partialTick);
        // With less in them the rods hang lower.
        for (int i = 0; i < FlickerMotions.RODS; i++) {
            Pose.Part rod = now.pose.rod(i);
            rod.move(0, (1 - glow) * (i < 4 ? 2.2F : 3), 0).lean((float) Mth.atan2(rod.at.z, rod.at.x), (1 - glow) * 0.16F);
        }
        now.pose.head().move(0, (1 - glow) * 1.2F, 0);
        if (now.move == Move.ZAP) zap(now);
        else if (now.move == Move.BLINK) blink(now, flicker.way(), 6, 0.875F);
    }

    /** Two rods stand in front of its face like a fork, and the others drive them from behind. */
    private static void zap(Moment now) {
        float t = now.ticks, fire = ElectrumFlicker.FIRE, up = Ease.over(t, 0, 8) * (1 - Ease.smooth(t, fire + 4, ElectrumFlicker.END));
        float charge = Ease.part(t, 4, fire) * (t < fire ? 1 : 0), kick = Ease.hit(t, fire, 9), held = Mth.clamp(up, 0, 1);
        for (int i = 0; i < FlickerMotions.RODS; i++) {
            Pose.Part rod = now.pose.rod(i);
            int prong = i == PRONGS[0] ? -1 : i == PRONGS[1] ? 1 : 0;
            if (prong != 0) {
                // They close in while it charges, and get thrown apart.
                float aside = prong * (APART - charge * 1.5F + kick * 4.5F), tremble = Mth.sin(now.age * 5.1F + i) * charge * charge * 0.45F;
                Vector3f at = now.aimed(aside + tremble, tremble * 0.6F, -6.5F - charge * 1.5F + kick * 6), way = now.aimed(-prong * 0.22F * (1 - kick) + prong * kick * 0.9F, 0, -1);
                rod.mix(new Pose(1, 1).rod(0).at(at.x, at.y + 4, at.z).point(way.x, way.y, way.z), up);
                rod.stretch = 1 + 0.25F * held;
                rod.heat = Math.max(charge * charge, kick);
                continue;
            }
            // A ring around the back of its head, that turns faster and faster.
            int place = i < 4 ? i : 4 + (i == 5 ? 0 : 1);
            float around = place * Mth.TWO_PI / 6 + now.age * 0.12F + charge * charge * 5, x = Mth.cos(around), y = Mth.sin(around), radius = 7.2F - charge * 1.2F + kick * 4;
            Vector3f at = now.aimed(x * radius, y * radius, 4.2F + kick * 3), way = now.aimed(x, y, 0.35F);
            rod.mix(new Pose(1, 1).rod(0).at(at.x, at.y + 4, at.z).point(way.x, way.y, way.z), up * 0.92F);
            rod.heat = Math.max(charge * 0.55F, kick * 0.7F);
        }
        Vector3f back = now.aimed(0, 0, kick * 3.5F - charge * 0.8F);
        now.pose.head().move(back.x, back.y, back.z).turn.mul(new Quaternionf().rotationX(-kick * 0.3F + charge * 0.12F));
        now.pose.head().heat = Math.max(charge * charge * 0.5F, kick * 0.9F);
        if (charge > 0.4F) now.shake((charge - 0.4F) * 0.35F);
        now.blend = 4;
    }

    /**
     * All of it is drawn out along its way until it is only a line, and at the other end it bursts out of that again.
     *
     * @param middle the height of the middle of it in the model, in pixels
     */
    private static void blink(Moment now, Vec3 way, float middle, float size) {
        boolean leaves = now.phase == 0;
        float t = now.ticks, thin = leaves ? Ease.in(t, 0, Arc.VANISH) : 1 - Ease.over(t, 0, Arc.APPEAR - 1), hot = leaves ? Ease.part(t, 0, Arc.VANISH - 1) : Ease.hit(t, 0, Arc.APPEAR + 3);
        Vector3f along = way.lengthSqr() < 0.01 ? new Vector3f(0, -1, 0) : now.local(way.normalize(), size).normalize();
        int count = now.pose.rods;
        for (int i = 0; i < count; i++) {
            Pose.Part rod = now.pose.rod(i);
            // One behind the other, where it is going to be first.
            float place = (i + 0.5F) / count * 2 - 1, reach = leaves ? 7 + 9 * thin : 5;
            Pose.Part line = new Pose(1, 1).rod(0).at(along.x * place * reach, middle + along.y * place * reach, along.z * place * reach).point(along.x, along.y, along.z);
            rod.mix(line, thin);
            float squeezed = Mth.clamp(thin, 0, 1);
            rod.size *= 1 - 0.75F * squeezed;
            rod.stretch = 1 + 2.4F * squeezed;
            rod.heat = Math.max(rod.heat, hot);
        }
        Pose.Part head = now.pose.head();
        head.at.lerp(new Vector3f(0, middle, 0), Mth.clamp(thin, 0, 1));
        head.size = Math.max(0.05F, 1 - 0.92F * thin);
        head.heat = hot;
        now.blend = leaves ? 2 : 0.01F;
    }

    // The blaze

    static void blaze(ElectrumBlaze blaze, Moment now) {
        for (int i = 0; i < MetalBlaze.RODS; i++) {
            // New ones grow, and those that come back are led into their places at the end.
            boolean gone = blaze.isSpecial(i);
            float size = now.motion.approach(GROWN + i, gone ? 0 : 1, gone || blaze.arrival(i) != null ? 1 : 0.08F);
            now.pose.rod(i).size = size;
            now.pose.rod(i).heat = gone ? 0 : (1 - size) * 0.9F;
        }
        if (now.move == Move.BLINK) blink(now, Vec3.ZERO, 8, 1);
        else if (now.move == Move.SNARE) snare(blaze, now);
    }

    private static Pose.Part part() {
        return new Pose(1, -1).rod(0);
    }

    private static void snare(ElectrumBlaze blaze, Moment now) {
        float t = now.ticks;
        switch (now.phase) {
            case 0 -> {
                // On its way up it gathers them.
                float ready = Ease.smooth(t, 0, ElectrumBlaze.RISE);
                for (int i = 0; i < MetalBlaze.RODS; i++) {
                    Pose.Part rod = now.pose.rod(i);
                    float around = (float) Mth.atan2(rod.at.z, rod.at.x);
                    rod.move(Mth.cos(around) * ready * 1.5F, ready * (i < 4 ? 1.5F : i < 8 ? 0 : -3), Mth.sin(around) * ready * 1.5F).lean(around, ready * 0.35F);
                    rod.heat = Math.max(rod.heat, ready * 0.25F);
                }
            }
            case 1 -> {
                int shot = (int) (t / ElectrumBlaze.SHOT), hand = (shot & 1) * 2 - 1;
                float part = t % ElectrumBlaze.SHOT / ElectrumBlaze.SHOT, kick = shot > 0 ? Ease.hit(part, 0, 0.75F) : 0, cocked = Ease.smooth(part, 0, 0.75F);
                // What it shoots may not be its own.
                int loaded = blaze.isSilvern() ? -1 : blaze.next(0), after = blaze.isSilvern() ? -1 : blaze.next(1);
                for (int i = 0; i < MetalBlaze.RODS; i++) {
                    Pose.Part rod = now.pose.rod(i);
                    if (i == loaded && shot < 4) aim(now, rod, hand, cocked, Ease.in(part, 0.4F, 0.95F));
                    else if (i == after && shot < 3) aim(now, rod, -hand, cocked * 0.35F, 0);
                    else {
                        float around = (float) Mth.atan2(rod.at.z, rod.at.x);
                        rod.move(Mth.cos(around) * (1.5F + kick * 3), i < 4 ? 1.5F : 0, Mth.sin(around) * (1.5F + kick * 3)).lean(around, 0.35F + kick * 0.4F);
                    }
                }
                Vector3f back = now.aimed(0, 0, kick * 3.2F);
                now.pose.head().move(back.x, back.y, back.z).turn.mul(new Quaternionf().rotationZ(-hand * 0.12F * cocked)).mul(new Quaternionf().rotationX(-kick * 0.25F));
                now.pose.head().heat = kick * 0.5F;
                now.blend = 3;
            }
            case 2, 3 -> {
                // It holds on to them with all it has left, and leans back.
                float pull = now.phase == 2 ? 0 : Ease.part(t, 0, ElectrumBlaze.CHARGE), hold = now.phase == 2 ? Ease.smooth(t, 0, 6) : 1, tight = pull * pull;
                for (int i = 0; i < MetalBlaze.RODS; i++) {
                    Pose.Part rod = now.pose.rod(i);
                    float around = (float) Mth.atan2(rod.at.z, rod.at.x), radius = 8.5F - i / 4 * 0.8F - tight * 2.6F;
                    float tremble = Mth.sin(now.age * 4.3F + i * 1.9F) * tight * 0.7F;
                    // Like the prongs of a fork that rings.
                    Pose.Part up = part().at(Mth.cos(around) * radius + tremble, 1 + i / 4 * 5.5F, Mth.sin(around) * radius - tremble).lean(around, 0.75F - tight * 1.25F);
                    rod.mix(up, hold);
                    rod.stretch = 1 + tight * 0.3F;
                    rod.heat = Math.max(rod.heat, 0.15F + tight * (0.65F + 0.2F * Mth.sin(now.age * 1.7F + i)));
                }
                Vector3f lean = now.aimed(0, 0, tight * 4);
                now.pose.head().move(lean.x, lean.y - tight * 1.5F, lean.z).turn.mul(new Quaternionf().rotationX(-0.42F * tight));
                now.pose.head().heat = tight * 0.75F;
                now.shake(tight * 0.4F);
                now.blend = 5;
            }
            default -> {
                // One yank, and it has to wait for them.
                float yank = Ease.hit(t, 0, 13), out = Ease.out(t, 0, 4) * (1 - Ease.smooth(t, 14, 30));
                for (int i = 0; i < MetalBlaze.RODS; i++) {
                    Pose.Part rod = now.pose.rod(i);
                    float around = (float) Mth.atan2(rod.at.z, rod.at.x);
                    rod.move(Mth.cos(around) * out * 4.5F, yank * 2, Mth.sin(around) * out * 4.5F).lean(around, out * 1.05F);
                    rod.heat = Math.max(rod.heat, yank);
                }
                Vector3f forward = now.aimed(0, 0, -yank * 4);
                now.pose.head().move(forward.x, forward.y, forward.z).turn.mul(new Quaternionf().rotationX(yank * 0.55F));
                now.pose.head().heat = yank * 0.8F;
                now.blend = 2;
            }
        }
    }

    /** Next to its head, pointing where it looks, and drawn back just before it leaves. */
    private static void aim(Moment now, Pose.Part rod, int hand, float share, float drawn) {
        Vector3f at = now.aimed(hand * 8.5F, -1, -3 + drawn * 5), way = now.aimed(0, 0, -1);
        rod.mix(part().at(at.x, at.y, at.z).point(way.x, way.y, way.z), share);
        rod.heat = Math.max(rod.heat, share * 0.4F + drawn * 0.6F);
        rod.stretch = 1 + 0.2F * share;
    }

    /** Leads the rods that have just come back into their places. Nothing may change the pose after this. */
    static void finish(ElectrumBlaze blaze, Moment now) {
        for (int i = 0; i < MetalBlaze.RODS; i++) {
            Rods.Arrival arrival = blaze.arrival(i);
            if (arrival != null && !blaze.isSpecial(i)) TinMotions.lead(now.pose.rod(i), arrival, blaze, now);
        }
    }

    // What is between the rods

    /** Where this rod is now, seen from the feet of its mob, or null if nobody has drawn it yet. */
    @Nullable
    private static Vec3 end(LivingEntity mob, int rod, float partialTick, float along) {
        TinMotions.Place place = TinMotions.place(mob, rod, partialTick);
        if (place == null) return null;
        Vector3f axis = place.turn().transform(new Vector3f(0, along, 0));
        return place.at().add(axis.x, axis.y, axis.z).subtract(mob.getPosition(partialTick));
    }

    /** Lightning between the ends of two rods. */
    private static void link(LivingEntity mob, int a, int b, float along, float strength, float width, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        Vec3 from = end(mob, a, partialTick, along), to = end(mob, b, partialTick, along);
        if (from == null || to == null) return;
        Lightning.draw(poseStack, buffers, from, to, Lightning.flicker(mob.getId() * 31 + a * 5 + b, mob.tickCount + partialTick), width, strength);
    }

    /** Now and then, for a moment, something jumps from one rod to the next one. */
    private static void crackle(LivingEntity mob, int rods, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        int beat = (mob.tickCount + mob.getId() * 17) / 4, chance = Math.floorMod(beat * 0x5DEECE6D + mob.getId() * 7919, 97);
        if (chance > 22) return;
        int a = chance % rods, b = (a + 1 + chance % 3) % rods;
        if (mob instanceof ElectrumBlaze blaze && (blaze.isSpecial(a) || blaze.isSpecial(b))) return;
        link(mob, a, b, 0, 0.9F, Lightning.WIDTH * 0.55F, partialTick, poseStack, buffers);
    }

    /** With a gift from somebody golden there is lightning all along its rings, and up and down between them. */
    private static void surge(LivingEntity mob, Surge surge, int rods, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float strength = surge.shown(partialTick);
        if (strength <= 0.02F) return;
        float beat = 0.8F + 0.2F * Mth.sin((mob.tickCount + partialTick) * 0.9F), width = Lightning.WIDTH * 0.75F * strength;
        for (int rod = 0; rod < rods; rod++) {
            int next = rod / 4 * 4 + (rod + 1) % 4, below = rod + 4;
            if (isAway(mob, rod)) continue;
            // High and low in turn, so that it runs around them like a wire.
            if (!isAway(mob, next)) link(mob, rod, next, (rod & 1) == 0 ? 0.16F : -0.16F, strength * beat, width, partialTick, poseStack, buffers);
            if (below < rods && !isAway(mob, below)) link(mob, rod, below, 0, strength * beat * 0.85F, width * 0.8F, partialTick, poseStack, buffers);
        }
        Light.glow(poseStack, buffers, new Vec3(0, mob.getBbHeight() * 0.5, 0), 1.3F, Metal.ELECTRUM.flame, 0.35F * strength * beat);
    }

    private static boolean isAway(LivingEntity mob, int rod) {
        return mob instanceof ElectrumBlaze blaze && blaze.isSpecial(rod);
    }

    /** Whether there is somebody to see at all. Lightning would tell where it is. */
    private static boolean isSeen(ElectrumMob mob, float partialTick) {
        return mob.presence(partialTick, Minecraft.getInstance().player) > 0.7F && !mob.moves().is(Move.BLINK);
    }

    static void extras(ElectrumFlicker flicker, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        if (flicker.isDoused() || !isSeen(flicker, partialTick)) return;
        surge(flicker, flicker.surge(), FlickerMotions.RODS, partialTick, poseStack, buffers);
        if (flicker.moves().idle() && !flicker.isSpent()) crackle(flicker, FlickerMotions.RODS, partialTick, poseStack, buffers);
        if (!flicker.moves().is(Move.ZAP)) return;
        float t = flicker.moves().ticks(partialTick), charge = Ease.part(t, 4, ElectrumFlicker.FIRE);
        if (t < 4 || t > ElectrumFlicker.FIRE + 3) return;
        Vec3 front = new Vec3(0, flicker.getEyeHeight(), 0).add(flicker.getViewVector(partialTick).scale(ElectrumFlicker.MUZZLE));
        if (t < ElectrumFlicker.FIRE) {
            // Between the tips of the fork, more of it all the time.
            for (int i = 0; i < 1 + (int) (charge * 2.5F); i++) {
                link(flicker, PRONGS[0], PRONGS[1], 0.22F - i * 0.13F, 0.55F + 0.45F * charge, Lightning.WIDTH * (0.5F + 0.4F * charge), partialTick + i * 3, poseStack, buffers);
            }
            Light.glow(poseStack, buffers, front, charge * charge * 1.1F, Metal.ELECTRUM.flame, 0.9F);
        } else Light.glow(poseStack, buffers, front, 2, Metal.ELECTRUM.core, Ease.hit(t, ElectrumFlicker.FIRE, 5));
    }

    static void extras(ElectrumBlaze blaze, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        if (!isSeen(blaze, partialTick)) return;
        surge(blaze, blaze.surge(), MetalBlaze.RODS, partialTick, poseStack, buffers);
        if (blaze.moves().idle()) crackle(blaze, MetalBlaze.RODS, partialTick, poseStack, buffers);
        if (!blaze.moves().is(Move.SNARE)) return;
        float t = blaze.moves().ticks(partialTick);
        if (blaze.isSilvern() && blaze.moves().phase() == 1 && t < ElectrumBlaze.SHOT * 4) {
            // One spike after the other grows in front of its face.
            float part = t % ElectrumBlaze.SHOT / ElectrumBlaze.SHOT;
            Vec3 look = blaze.getViewVector(partialTick);
            Extras.spike(poseStack, buffers, new Vec3(0, blaze.getEyeHeight(), 0).add(look.scale(0.85 - 0.2 * Ease.smooth(part, 0.4F, 0.9F))), look, Ease.over(part, 0, 0.6F));
        }
        if (blaze.moves().phase() == 3) {
            // From rod to rod around it, until there is a crown of it.
            float pull = Ease.part(t, 0, ElectrumBlaze.CHARGE);
            int last = -1, first = -1, shown = 0;
            for (int i = 0; i < MetalBlaze.RODS; i++) {
                if (blaze.isSpecial(i)) continue;
                if (first < 0) first = i;
                if (last >= 0 && shown++ < 1 + pull * 9) link(blaze, last, i, -0.2F, 0.4F + 0.6F * pull, Lightning.WIDTH * 0.7F, partialTick, poseStack, buffers);
                last = i;
            }
            Light.glow(poseStack, buffers, new Vec3(0, 1.5, 0), 0.6F + pull * pull * 2.2F, Metal.ELECTRUM.flame, pull * 0.8F);
        } else if (blaze.moves().phase() == 4) Light.glow(poseStack, buffers, new Vec3(0, 1.4, 0), 3, Metal.ELECTRUM.core, Ease.hit(t, 0, 8));
    }
}
