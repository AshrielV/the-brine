package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.ashrielv.thebrine.metal.CopperSiphon;
import io.github.ashrielv.thebrine.metal.GoldAura;
import io.github.ashrielv.thebrine.metal.IronJet;
import io.github.ashrielv.thebrine.metal.LeadForge;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.PrismPower;
import io.github.ashrielv.thebrine.metal.SilverLauncher;
import io.github.ashrielv.thebrine.pet.Mount;
import io.github.ashrielv.thebrine.pet.PylonJob;
import io.github.ashrielv.thebrine.prism.Ascent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** How a blaze flies up into a prism and what it does there. Heights are in pixels from the ground of the pylon: its prism begins at 16, and the nozzle ends at 48. */
final class PrismActs {
    private static final int RODS = 4;
    /** Where the head and the rods stay, how far out those are, and where the holes in the burner are. */
    private static final float CHAMBER = 24, ORBIT = 11, HOLES = 38.5F;
    /** How large the rods are while they are on their way through the prism. */
    private static final float SMALL = 0.42F;
    private static final int MOONLIGHT = 0xA8C8FF;

    private PrismActs() {
    }

    // On its way

    static void climb(Pose pose, Ascent ascent, float spin, float age, float partialTick) {
        float t = ascent.ticks(partialTick);
        if (t <= 0) return;
        for (int i = 0; i < RODS; i++) {
            float since = t - Ascent.FIRST_ROD - i * Ascent.NEXT_ROD, around = i * Mth.HALF_PI + spin, x = Mth.cos(around), z = Mth.sin(around);
            if (since <= 0) continue;
            // Close to the middle, up through the chamber, on its side out of its hole, and down again around the glass.
            float out = Mth.lerp(Ease.smooth(since, 11, 15.5F), 1.6F, 10.5F);
            Pose.Part upright = PylonActs.part().at(x * 3.2F, -Mth.lerp(Ease.smooth(since, 2, 11), 13, HOLES - 1), z * 3.2F), lying = PylonActs.part().at(x * out, -HOLES, z * out).point(x, 0, z);
            upright.size = lying.size = SMALL;
            pose.rod(i).mix(upright, Ease.smooth(since, 0, 5)).mix(lying, Ease.smooth(since, 7.5F, 11)).mix(orbiting(i, around, age), Ease.smooth(since, 14, Ascent.ROD));
        }
        float up = t >= Ascent.IN_CHAMBER ? 1 : Ease.over(t, Ascent.HEAD, Ascent.IN_CHAMBER);
        Pose.Part head = pose.head();
        head.at.y = Mth.lerp(up, head.at.y, -CHAMBER + Mth.sin(age * 0.09F) * 0.4F);
    }

    private static Pose.Part orbiting(int rod, float around, float age) {
        return PylonActs.part().at(Mth.cos(around) * ORBIT, -CHAMBER + Mth.sin(rod * 1.7F + age * 0.11F) * 0.7F, Mth.sin(around) * ORBIT);
    }

    // What it does there

    static void pose(PylonJob power, PylonActs.Scene now) {
        if (power instanceof IronJet jet) iron(jet, now);
        else if (power instanceof GoldAura aura) gold(aura, now);
        else if (power instanceof CopperSiphon siphon) copper(siphon, now);
        else if (power instanceof LeadForge forge) lead(forge, now);
        else if (power instanceof SilverLauncher launcher) silver(launcher, now);
    }

    /** What glows. The origin is the corner of the pylon, and nothing is turned. */
    static void light(PylonJob power, Mount mount, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.mulPose(mount.turn());
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        if (power instanceof IronJet jet) iron(jet, age, partialTick, poseStack, buffers);
        else if (power instanceof GoldAura aura) gold(aura, age, partialTick, poseStack, buffers);
        else if (power instanceof LeadForge forge) lead(forge, age, partialTick, poseStack, buffers);
        else if (power instanceof SilverLauncher launcher) silver(launcher, age, partialTick, poseStack, buffers);
        poseStack.popPose();
    }

    /** Fills the glass with light. */
    private static void fill(PoseStack poseStack, MultiBufferSource buffers, int color, int core, float strength, float age) {
        if (strength <= 0.01F) return;
        float near = 2.4F / 16, far = 1 - near, low = 1 + 2.1F / 16, high = 1 + 13.9F / 16;
        box(poseStack, Light.bright(buffers), new AABB(near, low, near, far, high, far), Light.fadeAlpha(color, 0.34F * strength), Light.fadeAlpha(color, 0.34F * strength));
        float pulse = 1 + 0.05F * Mth.sin(age * 0.5F);
        Light.glow(poseStack, buffers, PrismPower.CHAMBER, (1.2F + strength) * pulse, color, strength * 0.9F);
        Light.glow(poseStack, buffers, PrismPower.CHAMBER, 0.9F * strength * pulse, core, strength * strength * 0.7F);
    }

    /** All sides of a box, with one color for its lower and one for its upper end. */
    private static void box(PoseStack poseStack, VertexConsumer buffer, AABB box, int low, int high) {
        PoseStack.Pose pose = poseStack.last();
        float x0 = (float) box.minX, y0 = (float) box.minY, z0 = (float) box.minZ, x1 = (float) box.maxX, y1 = (float) box.maxY, z1 = (float) box.maxZ;
        float[][] corners = {{x0, z0}, {x1, z0}, {x1, z1}, {x0, z1}};
        for (int i = 0; i < 4; i++) {
            float[] a = corners[i], b = corners[(i + 1) % 4];
            buffer.addVertex(pose, a[0], y0, a[1]).setColor(low);
            buffer.addVertex(pose, b[0], y0, b[1]).setColor(low);
            buffer.addVertex(pose, b[0], y1, b[1]).setColor(high);
            buffer.addVertex(pose, a[0], y1, a[1]).setColor(high);
        }
        for (float[] corner : corners) buffer.addVertex(pose, corner[0], y0, corner[1]).setColor(low);
        for (float[] corner : corners) buffer.addVertex(pose, corner[0], y1, corner[1]).setColor(high);
    }

    // Iron

    /** Its head shakes the more the longer it holds its breath. The rods stay where they are and tremble while it blows, and get thrown up when it lets go of everything. */
    private static void iron(IronJet jet, PylonActs.Scene now) {
        float t = jet.ticks(now.partialTick()), glow = jet.glow(now.partialTick()), blast = t >= 0 ? Ease.smooth(t, 0, 4) : jet.fading(now.partialTick());
        float since = jet.sinceBurst(now.partialTick()), jolt = since < 0 ? 0 : (Ease.hit(since, 0, 16) + 0.25F * Mth.sin(Math.min(since, 22) / 22 * Mth.PI)) * (0.35F + 0.65F * jet.strength()), age = now.age(), shake = glow * glow * 0.5F + blast * 0.12F;
        Pose.Part head = now.pose().head();
        head.move(Mth.sin(age * 5.1F) * shake, Mth.sin(age * 6.3F) * shake * 0.6F + jolt * 2.5F, Mth.cos(age * 4.3F) * shake);
        head.heat = Math.max(glow * 0.85F, blast * 0.4F);
        for (int i = 0; i < RODS; i++) {
            Pose.Part rod = now.pose().rod(i);
            float around = now.around(i), x = Mth.cos(around), z = Mth.sin(around);
            rod.move(x * jolt * 2.5F, -jolt * 9, z * jolt * 2.5F);
            // Pressed down a little, each of them trembles on its own.
            rod.move(Mth.sin(age * 3.7F + i * 2) * 0.35F * blast, blast * 1.4F + Mth.sin(age * 4.9F + i) * 0.4F * blast, Mth.cos(age * 4.1F + i * 3) * 0.35F * blast);
            rod.lean(around, blast * (0.16F + Mth.sin(age * 3.1F + i * 1.7F) * 0.05F) + jolt * 0.5F);
            rod.heat = Math.max(glow * 0.6F, Math.max(blast * 0.5F, jolt));
        }
    }

    private static void iron(IronJet jet, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float glow = jet.glow(partialTick), t = jet.ticks(partialTick), blast = t >= 0 ? Ease.smooth(t, 0, 4) : jet.fading(partialTick), since = jet.sinceBurst(partialTick);
        fill(poseStack, buffers, Light.mix(0xC01808, 0xFF3A10, glow), 0xFFB070, glow, age * (1 + glow));
        Vec3 mouth = PrismPower.MUZZLE;
        Light.glow(poseStack, buffers, mouth.add(0, 0.2, 0), 2.2F * blast * (1 + 0.08F * Mth.sin(age * 1.7F)), Metal.IRON.flame, 0.9F);
        Light.glow(poseStack, buffers, mouth, 1.1F * blast, 0xFFF0D0, 0.9F);
        if (since < 0 || since > 14) return;
        float left = 1 - since / 14, strength = 0.4F + 0.6F * jet.strength();
        Light.glow(poseStack, buffers, mouth.add(0, 0.4, 0), 7 * strength * left, 0xFFC080, left);
        for (int i = 0; i < 2; i++) Light.pixelRing(poseStack, buffers, mouth.add(0, 0.1 + i * 0.5 * since / 14, 0), 0.4F + (float) Math.sqrt(since) * (0.75F - i * 0.25F) * strength, 1.6F, Metal.IRON.flame, 0xFFF0D0, left * left);
    }

    // Gold

    /** They open like a crown. */
    private static void gold(GoldAura aura, PylonActs.Scene now) {
        float shown = Ease.smooth(aura.shown(now.partialTick()));
        if (shown <= 0) return;
        for (int i = 0; i < RODS; i++) {
            float around = now.around(i);
            now.pose().rod(i).move(Mth.cos(around) * shown, -shown * (13 + Mth.sin(now.age() * 0.13F + i * Mth.HALF_PI) * 0.8F), Mth.sin(around) * shown).lean(around, shown * 0.42F);
            now.pose().rod(i).heat = shown * 0.35F;
        }
        now.pose().head().heat = shown * 0.3F;
    }

    /** A pale box of light through which bright squares rise. */
    private static void gold(GoldAura aura, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float shown = Ease.smooth(aura.shown(partialTick)), wide = Ease.smooth(aura.wide(partialTick));
        if (shown <= 0) return;
        AABB small = GoldAura.SMALL, large = GoldAura.LARGE;
        double half = Mth.lerp(wide, small.getXsize(), large.getXsize()) / 2, low = small.minY + 0.04, high = low + Mth.lerp(wide, small.getYsize(), large.getYsize()) * shown;
        int color = Metal.GOLD.flame, core = Metal.GOLD.core;
        // It covers what is behind it, as adding to a bright sky would only turn it white.
        box(poseStack, Light.solid(buffers), new AABB(0.5 - half, low, 0.5 - half, 0.5 + half, high, 0.5 + half), Light.fadeAlpha(color, 0.4F * shown), Light.fadeAlpha(core, 0.1F * shown));
        int rings = 3 + (int) (wide * 2);
        for (int i = 0; i < rings; i++) {
            float rise = Mth.frac(age * 0.014F + i / (float) rings), strength = shown * Math.min(Math.min(rise * 6, (1 - rise) * 3), 1);
            // By whole pixels, like everything else.
            double y = Math.round(Mth.lerp(rise, low, high) * 16) / 16.0;
            square(poseStack, buffers, y, half, color, core, strength * 0.75F);
        }
        square(poseStack, buffers, low, half, color, core, shown);
        Light.glow(poseStack, buffers, PrismPower.MUZZLE.add(0, 0.1, 0), 1.6F * shown, color, 0.6F);
    }

    private static void square(PoseStack poseStack, MultiBufferSource buffers, double y, double half, int color, int core, float strength) {
        Vec3[] corners = {new Vec3(0.5 - half, y, 0.5 - half), new Vec3(0.5 + half, y, 0.5 - half), new Vec3(0.5 + half, y, 0.5 + half), new Vec3(0.5 - half, y, 0.5 + half)};
        for (int i = 0; i < 4; i++) {
            Light.bar(poseStack, buffers, corners[i], corners[(i + 1) % 4], 2 * Light.PIXEL, color, strength * 0.5F, false);
            Light.bar(poseStack, buffers, corners[i], corners[(i + 1) % 4], Light.PIXEL * 0.75F, core, strength * 0.9F, false);
        }
    }

    // Copper

    /** They fly to the cube, go round it like a fence, and come back with it. */
    private static void copper(CopperSiphon siphon, PylonActs.Scene now) {
        float out = siphon.out(now.partialTick());
        ClientLevel level = Minecraft.getInstance().level;
        if (out <= 0 || level == null) return;
        Vector3f middle = now.place(siphon.cube(level, now.partialTick()));
        float size = siphon.size(), radius = size * 13.4F + 3;
        for (int i = 0; i < RODS; i++) {
            float there = Ease.smooth(Mth.clamp(out * 1.3F - i * 0.1F, 0, 1)), around = i * Mth.HALF_PI + now.age() * 0.16F;
            Pose.Part post = PylonActs.part().at(middle.x + Mth.cos(around) * radius, middle.y + Mth.sin(now.age() * 0.2F + i * Mth.HALF_PI) * 1.5F, middle.z + Mth.sin(around) * radius).lean(around, -0.12F);
            post.size = 1 + 0.3F * Math.min(size, 3);
            now.pose().rod(i).mix(post, there);
            now.pose().rod(i).heat = there * 0.4F;
        }
    }

    // Lead

    /** Each of them strikes the new one again and again until that is done, and ducks when it flies off. Small ones make one rod after the other jump. */
    private static void lead(LeadForge forge, PylonActs.Scene now) {
        float t = forge.ticks(now.partialTick()), age = now.age();
        if (t >= 0) {
            float back = Ease.smooth(t, LeadForge.SHOT + 2, LeadForge.END), anvil = (float) LeadForge.ANVIL.y * 16;
            for (int i = 0; i < RODS; i++) {
                float there = Ease.smooth(t, i, LeadForge.GATHERED + i * 0.5F) * (1 - back), around = i * Mth.HALF_PI + now.spin() + t * 0.16F;
                float work = Ease.part(t, LeadForge.GATHERED, LeadForge.GATHERED + 2) * (1 - Ease.part(t, LeadForge.WELDED, LeadForge.WELDED + 3)), beat = Math.abs(Mth.sin((t + i * 2) * Mth.PI / 8)), away = Ease.smooth(t, LeadForge.WELDED, LeadForge.SHOT) * 2.5F + Ease.hit(t, LeadForge.SHOT, 10) * 5;
                float near = 7.5F - work * (1 - beat) * 2 + away, x = Mth.cos(around), z = Mth.sin(around);
                // Every second one works on the other end.
                float high = anvil + (i % 2 == 0 ? 5 : -5) * Mth.cos(t * 0.21F);
                now.pose().rod(i).mix(PylonActs.part().at(x * near, -high, z * near).point(-x, 0.25F * Mth.sin(age * 0.7F + i), -z), there);
                now.pose().rod(i).heat = there * (0.5F + 0.5F * (1 - beat) * work);
            }
            now.pose().head().heat = Ease.part(t, 4, LeadForge.WELDED) * (1 - back) * 0.6F;
            return;
        }
        float kick = Ease.hit(forge.sinceShot(now.partialTick()), 0, 7);
        Pose.Part rod = now.pose().rod(Math.floorMod(forge.shots(), RODS));
        rod.move(0, -kick * 6, 0).heat = kick;
        now.pose().head().move(0, kick * 0.8F, 0);
    }

    private static void lead(LeadForge forge, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float t = forge.ticks(partialTick), kick = Ease.hit(forge.sinceShot(partialTick), 0, 6);
        Light.glow(poseStack, buffers, PrismPower.MUZZLE.add(0, 0.1, 0), 1.5F * kick, Metal.IRON.flame, 0.9F);
        if (t < LeadForge.GATHERED || t > LeadForge.SHOT + 1) return;
        float grown = Ease.smooth(t, LeadForge.GATHERED, LeadForge.WELDED), hot = Ease.part(t, LeadForge.WELDED - 6, LeadForge.SHOT), shake = hot * hot * 0.03F;
        Vec3 at = LeadForge.ANVIL.add(Mth.sin(age * 4.9F) * shake, -hot * 0.12, Mth.cos(age * 5.3F) * shake);
        LeadBoltRenderer.draw(poseStack, buffers, at, new Vec3(0, 1, 0), grown, 0.65F + 0.35F * hot);
        Light.glow(poseStack, buffers, at, 1.4F * grown + hot, Metal.IRON.flame, 0.55F + 0.35F * hot);
        // A star wherever one of the rods strikes.
        if (t < LeadForge.WELDED) for (int i = 0; i < 2; i++) {
            float beat = Ease.hit((t + i * 4) % 8, 0, 4);
            Light.star(poseStack, buffers, at.add(0, (i == 0 ? 0.32 : -0.32) * Mth.cos(t * 0.21F), 0), (int) (2 + beat * 5), Metal.IRON.flame, 0xFFF6DC, beat);
        }
    }

    // Silver

    /** The more of the next spear there is, the closer they come to it. */
    private static void silver(SilverLauncher launcher, PylonActs.Scene now) {
        float loaded = Ease.smooth(launcher.loaded(now.partialTick())), glow = launcher.glow(now.partialTick()), kick = Ease.hit(launcher.sinceShot(now.partialTick()), 0, 12);
        for (int i = 0; i < RODS; i++) {
            float around = now.around(i);
            now.pose().rod(i).move(-Mth.cos(around) * loaded * 0.6F, -loaded * 3 + kick * 4, -Mth.sin(around) * loaded * 0.6F).lean(around, -0.14F * loaded + kick * 0.7F);
            now.pose().rod(i).heat = Math.max(glow * 0.5F, kick);
        }
        now.pose().head().move(0, kick * 2, 0).heat = Math.max(glow * 0.6F, kick * 0.8F);
    }

    private static void silver(SilverLauncher launcher, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float loaded = launcher.loaded(partialTick), glow = launcher.glow(partialTick), grown = Ease.smooth(loaded, 0.3F, 1), since = launcher.sinceShot(partialTick);
        fill(poseStack, buffers, MOONLIGHT, 0xF4FAFF, glow, age * 0.4F);
        Vec3 mouth = PrismPower.MUZZLE;
        if (grown > 0) {
            Vec3 at = mouth.add(0, 0.7 * grown - 0.2 + Mth.sin(age * 0.11F) * 0.015, 0);
            SilverSpikeRenderer.draw(poseStack, buffers.getBuffer(Extras.spikes()), at, new Vec3(0, 1, 0), 1.6F * grown, 2, Math.min(grown * 1.5F, 1));
            Light.glow(poseStack, buffers, at, 0.8F * grown + glow, MOONLIGHT, 0.35F + 0.4F * glow);
        }
        float flash = Ease.hit(since, 0, 9);
        Light.glow(poseStack, buffers, mouth.add(0, 0.3, 0), 3 * flash, 0xE8F2FF, flash);
        if (flash > 0) Light.pixelRing(poseStack, buffers, mouth.add(0, 0.15, 0), 0.25F + since * 0.09F, 1.2F, MOONLIGHT, 0xFFFFFF, flash);
    }
}
