package io.github.ashrielv.thebrine.client.metal;

import io.github.ashrielv.thebrine.metal.Fan;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Iron ones that fan a fire: four rods are spread like a hand fan. The Flicker has one of those, and the blaze one on each side. */
final class FanMotions {
    private static final int BLADES = 4;

    private FanMotions() {
    }

    static void flicker(Moment now, float head) {
        float open = open(now), beat = hand(now, 0, 1, 0, new Vector3f(0, 4.5F, -8.5F), head, 0, open);
        nod(now, open, beat, 0);
    }

    static void blaze(Moment now) {
        float open = open(now), right = hand(now, 0, -1, 0, new Vector3f(-8.5F, 6, -6), 0, -0.3F, open), left = hand(now, BLADES, -1, Fan.BEAT / 2F, new Vector3f(8.5F, 6, -6), 0, 0.3F, open);
        nod(now, open, Math.max(right, left), (right - left) * 0.12F);
    }

    private static float open(Moment now) {
        return switch (now.phase) {
            case Fan.UNFOLD -> Ease.over(now.ticks, 0, Fan.UNFOLDED);
            case Fan.BEATING -> 1;
            default -> 1 - Ease.smooth(now.ticks, 0, Fan.FOLDED);
        };
    }

    /** The head goes along with it. */
    private static void nod(Moment now, float open, float beat, float roll) {
        Vector3f lean = now.aimed(0, 0, -beat * 1.6F * open);
        now.pose.head().move(lean.x, lean.y, lean.z).turn.mul(new Quaternionf().rotationXYZ(beat * 0.2F * open, 0, roll * open));
        now.blend = 3;
    }

    /** From -1 when it is drawn back all the way to 1 when it has come down. */
    private static float swing(float t) {
        t = Mth.positiveModulo(t, Fan.BEAT);
        // Slowly back, down at once, and a little rest there.
        if (t < Fan.STRIKE - 2.5F) return Mth.lerp(Ease.smooth(t, 0, Fan.STRIKE - 2.5F), 0.2F, -1);
        if (t < Fan.STRIKE + 1) return Mth.lerp(Ease.smooth(t, Fan.STRIKE - 2.5F, Fan.STRIKE + 1), -1, 1);
        return Mth.lerp(Ease.smooth(t, Fan.STRIKE + 1.5F, Fan.BEAT), 1, 0.2F);
    }

    /**
     * Four rods with one end at the same point.
     *
     * @param pivot where that is, seen from the head
     * @param tilt  how far it leans to the side
     */
    private static float hand(Moment now, int first, int hot, float ahead, Vector3f pivot, float head, float tilt, float open) {
        float t = now.phase == Fan.BEATING ? now.ticks + ahead : ahead == 0 ? 0 : Fan.BEAT - 1;
        for (int i = 0; i < BLADES; i++) {
            // It opens like one, and the outer blades come a little later, as if there were some air in between.
            float side = i - (BLADES - 1) / 2F, spread = side * 0.4F * Mth.clamp(open, 0, 1.2F) + tilt, bend = swing(t - Math.abs(side) * 0.45F) * 0.75F + 0.12F;
            Vector3f way = new Vector3f(Mth.sin(spread), -Mth.cos(spread) * Mth.cos(bend), -Mth.cos(spread) * Mth.sin(bend));
            Vector3f at = now.aimed(pivot.x + way.x * 6, pivot.y + way.y * 6, pivot.z + way.z * 6), to = now.aimed(way.x, way.y, way.z);
            Pose.Part rod = now.pose.rod(first + i);
            rod.mix(new Pose(1, hot).rod(0).at(at.x, at.y + head, at.z).point(to.x, to.y, to.z), open);
            rod.heat = Math.max(rod.heat, Ease.hit(Mth.positiveModulo(t, Fan.BEAT), Fan.STRIKE - 1, 6) * 0.55F * Mth.clamp(open, 0, 1));
        }
        return swing(t);
    }
}
