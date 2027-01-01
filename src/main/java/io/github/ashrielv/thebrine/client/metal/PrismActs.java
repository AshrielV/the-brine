package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.ashrielv.thebrine.metal.Bulwark;
import io.github.ashrielv.thebrine.metal.ChargeThrower;
import io.github.ashrielv.thebrine.metal.CopperSiphon;
import io.github.ashrielv.thebrine.metal.Aura;
import io.github.ashrielv.thebrine.metal.ElectrumGate;
import io.github.ashrielv.thebrine.metal.EmberBeam;
import io.github.ashrielv.thebrine.metal.Etcher;
import io.github.ashrielv.thebrine.metal.Gale;
import io.github.ashrielv.thebrine.metal.MithrilDash;
import io.github.ashrielv.thebrine.metal.NickelTether;
import io.github.ashrielv.thebrine.metal.PlatinumDrill;
import io.github.ashrielv.thebrine.metal.TinCry;
import io.github.ashrielv.thebrine.metal.IronJet;
import io.github.ashrielv.thebrine.metal.LeadForge;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.PrismPower;
import io.github.ashrielv.thebrine.metal.SilverLauncher;
import io.github.ashrielv.thebrine.metal.UraniumCannon;
import io.github.ashrielv.thebrine.metal.ZincBeam;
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
        if (power instanceof ChargeThrower thrower) ordinary(thrower, now);
        else if (power instanceof IronJet jet) iron(jet, now);
        else if (power instanceof Aura aura) PrismFields.aura(aura, now);
        else if (power instanceof TinCry cry) PrismFields.cry(cry, now);
        else if (power instanceof Bulwark bulwark) PrismFields.bulwark(bulwark, now);
        else if (power instanceof Gale gale) PrismGusts.gale(gale, now);
        else if (power instanceof PlatinumDrill drill) PrismBeams.drill(drill, now);
        else if (power instanceof EmberBeam beam) PrismBeams.ember(beam, now);
        else if (power instanceof NickelTether tether) PrismTethers.tether(tether, now);
        else if (power instanceof ZincBeam beam) PrismTethers.beam(beam, now);
        else if (power instanceof Etcher etcher) PrismEtching.etch(etcher, now);
        else if (power instanceof UraniumCannon cannon) PrismBeams.cannon(cannon, now);
        else if (power instanceof ElectrumGate gate) PrismBeams.gate(gate, now);
        else if (power instanceof MithrilDash dash) PrismBeams.dash(dash, now);
        else if (power instanceof CopperSiphon siphon) copper(siphon, now);
        else if (power instanceof LeadForge forge) lead(forge, now);
        else if (power instanceof SilverLauncher launcher) silver(launcher, now);
    }

    /** What glows. The origin is the corner of the pylon, and nothing is turned. */
    static void light(PylonJob power, Mount mount, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        // These know by themselves which way they point.
        if (power instanceof Bulwark bulwark) FieldPanes.draw(bulwark.shield(), age, partialTick, poseStack, buffers);
        else if (power instanceof NickelTether tether) PrismTethers.tether(tether, age, partialTick, poseStack, buffers);
        else if (power instanceof ZincBeam beam) PrismTethers.beam(beam, age, partialTick, poseStack, buffers);
        else if (power instanceof ChargeThrower thrower) ordinary(thrower, age, partialTick, poseStack, buffers);
        else if (power instanceof Etcher etcher) PrismEtching.etch(etcher, age, partialTick, poseStack, buffers);
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.mulPose(mount.turn());
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        if (power instanceof IronJet jet) iron(jet, age, partialTick, poseStack, buffers);
        else if (power instanceof Aura aura) PrismFields.aura(aura, age, partialTick, poseStack, buffers);
        else if (power instanceof TinCry cry) PrismFields.cry(cry, age, partialTick, poseStack, buffers);
        else if (power instanceof Bulwark bulwark) PrismFields.bulwark(bulwark, age, partialTick, poseStack, buffers);
        else if (power instanceof Gale gale) PrismGusts.gale(gale, age, partialTick, poseStack, buffers);
        else if (power instanceof PlatinumDrill drill) PrismBeams.drill(drill, age, partialTick, poseStack, buffers);
        else if (power instanceof EmberBeam beam) PrismBeams.ember(beam, age, partialTick, poseStack, buffers);
        else if (power instanceof UraniumCannon cannon) PrismBeams.cannon(cannon, age, partialTick, poseStack, buffers);
        else if (power instanceof ElectrumGate gate) PrismBeams.gate(gate, age, partialTick, poseStack, buffers);
        else if (power instanceof MithrilDash dash) PrismBeams.dash(dash, age, partialTick, poseStack, buffers);
        else if (power instanceof LeadForge forge) lead(forge, age, partialTick, poseStack, buffers);
        else if (power instanceof SilverLauncher launcher) silver(launcher, age, partialTick, poseStack, buffers);
        poseStack.popPose();
    }

    /** Fills the glass with light. */
    static void fill(PoseStack poseStack, MultiBufferSource buffers, int color, int core, float strength, float age) {
        if (strength <= 0.01F) return;
        float near = 2.4F / 16, far = 1 - near, low = 1 + 2.1F / 16, high = 1 + 13.9F / 16;
        box(poseStack, Light.bright(buffers), new AABB(near, low, near, far, high, far), Light.fadeAlpha(color, 0.34F * strength), Light.fadeAlpha(color, 0.34F * strength));
        float pulse = 1 + 0.05F * Mth.sin(age * 0.5F);
        Light.glow(poseStack, buffers, PrismPower.CHAMBER, (1.2F + strength) * pulse, color, strength * 0.9F);
        Light.glow(poseStack, buffers, PrismPower.CHAMBER, 0.9F * strength * pulse, core, strength * strength * 0.7F);
    }

    /** All sides of a box, with one color for its lower and one for its upper end. */
    static void box(PoseStack poseStack, VertexConsumer buffer, AABB box, int low, int high) {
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

    // An ordinary blaze

    /** One rod after the other jumps with each small one. A large one draws all of them around itself, faster and faster, and throws them apart when it flies off. */
    private static void ordinary(ChargeThrower thrower, PylonActs.Scene now) {
        float t = thrower.ticks(now.partialTick());
        Pose.Part head = now.pose().head();
        if (t < 0) {
            float kick = Ease.hit(thrower.sinceShot(now.partialTick()), 0, 8);
            Pose.Part rod = now.pose().rod(Math.floorMod(thrower.shots(), RODS));
            rod.move(0, -kick * 7, 0).heat = kick;
            head.move(0, kick * 1.2F, 0).heat = kick * 0.5F;
            return;
        }
        float grown = Ease.smooth(t, 0, ChargeThrower.GROWN), kick = Ease.hit(t, ChargeThrower.SHOT, 10), there = grown * (1 - Ease.smooth(t, ChargeThrower.SHOT + 3, ChargeThrower.END)), pull = Ease.smooth(t, ChargeThrower.GROWN, ChargeThrower.SHOT) * (t < ChargeThrower.SHOT ? 1 : 0);
        for (int i = 0; i < RODS; i++) {
            float around = now.around(i) + grown * grown * Mth.TWO_PI, out = 13.5F - pull * 1.8F + kick * 5;
            Pose.Part ring = PylonActs.part().at(Mth.cos(around) * out, -(float) ChargeThrower.PLACE.y * 16 + 3 + pull * 1.5F, Mth.sin(around) * out).lean(around, -0.35F - pull * 0.25F + kick * 0.9F);
            Pose.Part rod = now.pose().rod(i);
            rod.move(0, -there * (1 - there) * 14, 0).mix(ring, there);
            rod.heat = Math.max(grown * there * 0.6F, kick);
        }
        head.move(0, -pull * 0.8F + kick * 2.5F, 0).heat = Math.max(there * 0.5F, kick);
    }

    /** It swells, and ducks a little before it flies. From then on it is not here any more. */
    private static void ordinary(ChargeThrower thrower, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float t = thrower.ticks(partialTick), flash = t >= 0 ? Ease.hit(t, ChargeThrower.SHOT, 7) : Ease.hit(thrower.sinceShot(partialTick), 0, 6) * 0.45F;
        int flame = thrower.pylon().soul() == null ? 0xFFFFFF : thrower.pylon().soul().flame(), core = thrower.pylon().soul() == null ? 0xFFFFFF : thrower.pylon().soul().core();
        Light.glow(poseStack, buffers, thrower.place(PrismPower.MUZZLE.add(0, 0.2, 0)), 4 * flash, flame, flash);
        if (t < 0 || t >= ChargeThrower.SHOT) return;
        float grown = Ease.over(t, 0, ChargeThrower.GROWN), hot = Ease.smooth(t, ChargeThrower.GROWN - 4, ChargeThrower.SHOT), shake = hot * 0.03F;
        // A larger one needs more room in front of the nozzle.
        float bulk = (float) PrismPower.bulk(thrower.might());
        Vec3 at = thrower.place(PrismPower.MUZZLE.add(0, 0.1, 0).lerp(ChargeThrower.PLACE.add(0, (bulk - 1) * 0.5 - hot * 0.18, 0), Ease.smooth(t, 0, ChargeThrower.GROWN))).add(Mth.sin(age * 4.9F) * shake, Mth.sin(age * 6.1F) * shake, Mth.cos(age * 5.3F) * shake);
        Light.glow(poseStack, buffers, at, (2.2F + hot) * grown * bulk, flame, 0.5F + hot * 0.4F);
        // The game draws that of a ghast three times as large as an item.
        PylonActs.charge(poseStack, buffers, at.add(0, -0.25 * grown * bulk, 0), 3 * bulk * grown * (1 + hot * 0.08F));
        Light.glow(poseStack, buffers, at, 1.1F * grown * bulk, core, hot * 0.6F);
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
        float swell = jet.swell(partialTick) * (0.35F + 0.65F * jet.share()), glow = jet.glow(partialTick), t = jet.ticks(partialTick), blast = t >= 0 ? Ease.smooth(t, 0, 4) : jet.fading(partialTick), since = jet.sinceBurst(partialTick);
        fill(poseStack, buffers, Light.mix(0xC01808, 0xFF3A10, glow), 0xFFB070, glow, age * (1 + glow));
        Vec3 mouth = PrismPower.MUZZLE;
        Light.glow(poseStack, buffers, mouth.add(0, 0.2, 0), 2.2F * swell * blast * (1 + 0.08F * Mth.sin(age * 1.7F)), Metal.IRON.flame, 0.9F);
        Light.glow(poseStack, buffers, mouth, 1.1F * swell * blast, 0xFFF0D0, 0.9F);
        if (since < 0 || since > 14) return;
        float left = 1 - since / 14, strength = 0.4F + 0.6F * jet.strength();
        Light.glow(poseStack, buffers, mouth.add(0, 0.4, 0), 7 * swell * strength * left, 0xFFC080, left);
        for (int i = 0; i < 2; i++) Light.pixelRing(poseStack, buffers, mouth.add(0, 0.1 + i * 0.5 * since / 14, 0), 0.4F + (float) Math.sqrt(since) * (0.75F - i * 0.25F) * strength * swell, 1.6F, Metal.IRON.flame, 0xFFF0D0, left * left);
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
        float bulk = (float) PrismPower.bulk(forge.might());
        Vec3 at = LeadForge.ANVIL.add(0, (bulk - 1) * 0.5, 0).add(Mth.sin(age * 4.9F) * shake, -hot * 0.12, Mth.cos(age * 5.3F) * shake);
        LeadBoltRenderer.draw(poseStack, buffers, at, new Vec3(0, 1, 0), grown, 0.65F + 0.35F * hot, bulk);
        Light.glow(poseStack, buffers, at, (1.4F * grown + hot) * bulk, Metal.IRON.flame, 0.55F + 0.35F * hot);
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
            float full = launcher.sinceFull(partialTick), hop = full < 0 ? 0 : Ease.hit(full, 0, 12);
            Vec3 at = mouth.add(0, 0.7 * grown - 0.2 + Mth.sin(age * 0.11F) * 0.015 + 0.2 * hop, 0);
            SilverShape.SPEAR.draw(poseStack, Overwater.of(buffers).getBuffer(Extras.spikes()), at, new Vec3(0, 1, 0), grown * (float) PrismPower.bulk(launcher.might()), Math.min(grown * 1.5F, 1));
            Light.glow(poseStack, buffers, at.add(0, 0.9 * grown, 0), 1.1F * grown + 0.6F * glow, MOONLIGHT, 0.22F + 0.2F * glow);
            if (full >= 0) full(at, full, age, poseStack, buffers);
            else glint(at, launcher.sinceLoaded(partialTick), GLINT * 2, 3, poseStack, buffers);
        }
        float flash = Ease.hit(since, 0, 9);
        Light.glow(poseStack, buffers, mouth.add(0, 0.3, 0), 3 * flash, 0xE8F2FF, flash);
        if (flash > 0) Light.pixelRing(poseStack, buffers, mouth.add(0, 0.15, 0), 0.25F + since * 0.09F, 1.2F, MOONLIGHT, 0xFFFFFF, flash);
    }

    /** A new moon, pixel by pixel. */
    private static final String[] CRESCENT = {
            "..+##..",
            ".+##...",
            "+##....",
            "+##....",
            "+##....",
            ".+##...",
            "..+##.."};
    private static final int DUSK = 0x6C9CF0;
    /** Ticks from one glint on the spear to the next one while it is as strong as it can get, and how far it runs along that. */
    private static final int GLINT = 30, MOONS = 4;
    private static final double BLADE = 2.3;

    /** It cannot get any stronger: it flashes, and from then on moons circle around the spear, and light runs up along it again and again. */
    private static void full(Vec3 at, float since, float age, PoseStack poseStack, MultiBufferSource buffers) {
        float burst = Ease.hit(since, 0, 16), there = Ease.over(since, 2, 14);
        if (burst > 0) {
            Light.star(poseStack, buffers, at.add(0, BLADE, 0), 2 + Math.round(6 * burst), MOONLIGHT, 0xFFFFFF, burst);
            Light.glow(poseStack, buffers, at.add(0, 0.8, 0), 3.4F * burst, 0xE8F2FF, burst * 0.8F);
        }
        for (int i = 0; i < MOONS; i++) {
            float around = age * 0.07F + i * Mth.TWO_PI / MOONS;
            Vec3 moon = at.add(Mth.cos(around) * 0.72 * there, 1.5 + 0.12 * Mth.sin(age * 0.13F + i * Mth.HALF_PI), Mth.sin(around) * 0.72 * there);
            Light.glow(poseStack, buffers, moon, 0.7F * there, MOONLIGHT, 0.3F);
            Light.picture(poseStack, buffers, moon, CRESCENT, 0.9F, DUSK, 0xFFFFFF, Math.min(there, 1));
        }
        glint(at, since - 10, GLINT, 4, poseStack, buffers);
    }

    /** A star that runs up along the spear and goes out at its tip, over and over. */
    private static void glint(Vec3 at, float since, int every, int size, PoseStack poseStack, MultiBufferSource buffers) {
        if (since < 0) return;
        float t = since % every / 12;
        if (t < 1) Light.star(poseStack, buffers, at.add(0, BLADE * Ease.smooth(t), 0), Math.round(size * (0.5F + 0.5F * t)), MOONLIGHT, 0xFFFFFF, Mth.sin(t * Mth.PI));
    }
}
