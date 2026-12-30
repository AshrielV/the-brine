package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.metal.AluminumBlaze;
import io.github.ashrielv.thebrine.metal.AluminumFlicker;
import io.github.ashrielv.thebrine.metal.BrassBlaze;
import io.github.ashrielv.thebrine.metal.BrassFlicker;
import io.github.ashrielv.thebrine.metal.BronzeBlaze;
import io.github.ashrielv.thebrine.metal.BronzeFlicker;
import io.github.ashrielv.thebrine.metal.ConstantanBlaze;
import io.github.ashrielv.thebrine.metal.CopperBlaze;
import io.github.ashrielv.thebrine.metal.CopperFlicker;
import io.github.ashrielv.thebrine.metal.DawnstoneBlaze;
import io.github.ashrielv.thebrine.metal.DawnstoneFlicker;
import io.github.ashrielv.thebrine.metal.ElectrumBlaze;
import io.github.ashrielv.thebrine.metal.ElectrumFlicker;
import io.github.ashrielv.thebrine.metal.ElectrumMob;
import io.github.ashrielv.thebrine.metal.GoldBlaze;
import io.github.ashrielv.thebrine.metal.GoldFlicker;
import io.github.ashrielv.thebrine.metal.InvarBlaze;
import io.github.ashrielv.thebrine.metal.InvarFlicker;
import io.github.ashrielv.thebrine.metal.LeadBlaze;
import io.github.ashrielv.thebrine.metal.LeadFlicker;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.MetalBlaze;
import io.github.ashrielv.thebrine.metal.MetalMob;
import io.github.ashrielv.thebrine.metal.MithrilBlaze;
import io.github.ashrielv.thebrine.metal.MithrilFlicker;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.metal.NickelBlaze;
import io.github.ashrielv.thebrine.metal.PlatinumBlaze;
import io.github.ashrielv.thebrine.metal.PlatinumFlicker;
import io.github.ashrielv.thebrine.metal.SilverBlaze;
import io.github.ashrielv.thebrine.metal.SilverFlicker;
import io.github.ashrielv.thebrine.metal.Spinner;
import io.github.ashrielv.thebrine.metal.Tandem;
import io.github.ashrielv.thebrine.metal.TinBlaze;
import io.github.ashrielv.thebrine.metal.UraniumBlaze;
import io.github.ashrielv.thebrine.metal.UraniumFlicker;
import io.github.ashrielv.thebrine.metal.Veiled;
import io.github.ashrielv.thebrine.metal.ZincBlaze;
import io.github.ashrielv.thebrine.metal.ZincFlicker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** All that belongs to the attacks but is not part of the body. Drawn around the feet of the mob, in the directions of the world. */
final class Extras {
    private Extras() {
    }

    static void render(LivingEntity mob, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float age = mob.tickCount + partialTick;
        NickelMotions.sparkle(mob, partialTick, poseStack, buffers);
        switch (mob) {
            case LeadFlicker lead -> {
                trails(poseStack, buffers, lead.spinner(), LeadFlicker.ARMS, LeadFlicker.armRadius(lead.spinner().pace()) * 0.875F / 16, 0.79F, partialTick);
                if (lead.moves().is(Move.LOB) && lead.moves().ticks() < LeadFlicker.LOB) gather(lead, partialTick, poseStack, buffers);
            }
            case LeadBlaze lead -> trails(poseStack, buffers, lead.spinner(), LeadBlaze.ARMS, LeadBlaze.armRadius(lead.spinner().pace()) / 16, 0.85F, partialTick);
            case PlatinumFlicker platinum -> beam(platinum, partialTick, age, poseStack, buffers);
            case PlatinumBlaze platinum -> beam(platinum, partialTick, age, poseStack, buffers);
            case GoldFlicker gold -> mote(gold, partialTick, age, poseStack, buffers);
            case GoldBlaze gold -> GoldenFire.render(gold, partialTick, age, poseStack, buffers);
            case DawnstoneFlicker dawnstone -> barrels(dawnstone, partialTick, age, poseStack, buffers);
            case DawnstoneBlaze dawnstone -> rifle(dawnstone, partialTick, age, poseStack, buffers);
            case SilverFlicker silver -> {
                arrow(silver, partialTick, poseStack, buffers);
                tie(silver, silver.tandem(), partialTick, age, poseStack, buffers);
            }
            case SilverBlaze silver -> {
                halo(silver, partialTick, poseStack, buffers);
                tie(silver, silver.tandem(), partialTick, age, poseStack, buffers);
            }
            case CopperFlicker copper -> {
                Liquid.streak(copper, copper.getBbHeight() / 2, partialTick, poseStack, buffers);
                CopperMotions.extras(copper, partialTick, poseStack, buffers);
            }
            case CopperBlaze copper -> {
                Liquid.render(copper, partialTick, age, poseStack, buffers);
                CopperMotions.extras(copper, partialTick, poseStack, buffers);
            }
            case TinBlaze tin -> shriek(tin, partialTick, poseStack, buffers);
            case ZincFlicker zinc -> ward(zinc, partialTick, poseStack, buffers);
            case ZincBlaze zinc -> cage(zinc, partialTick, age, poseStack, buffers);
            case AluminumFlicker aluminum -> fan(aluminum, partialTick, poseStack, buffers);
            case AluminumBlaze aluminum -> rotor(aluminum, partialTick, poseStack, buffers);
            case ElectrumFlicker electrum -> ElectrumMotions.extras(electrum, partialTick, poseStack, buffers);
            case ElectrumBlaze electrum -> ElectrumMotions.extras(electrum, partialTick, poseStack, buffers);
            case NickelBlaze nickel -> NickelMotions.extras(nickel, partialTick, poseStack, buffers);
            case BronzeFlicker bronze -> BronzeMotions.extras(bronze, partialTick, poseStack, buffers);
            case BronzeBlaze bronze -> BronzeMotions.extras(bronze, partialTick, poseStack, buffers);
            case BrassFlicker brass -> BrassMotions.extras(brass, partialTick, poseStack, buffers);
            case BrassBlaze brass -> BrassMotions.extras(brass, partialTick, poseStack, buffers);
            case MithrilFlicker mithril -> MithrilMotions.extras(mithril, partialTick, poseStack, buffers);
            case MithrilBlaze mithril -> MithrilMotions.extras(mithril, partialTick, poseStack, buffers);
            case UraniumFlicker uranium -> UraniumMotions.extras(uranium, partialTick, poseStack, buffers);
            case UraniumBlaze uranium -> UraniumMotions.extras(uranium, partialTick, age, poseStack, buffers);
            case InvarFlicker invar -> InvarMotions.extras(invar, partialTick, age, poseStack, buffers);
            case InvarBlaze invar -> InvarMotions.extras(invar, partialTick, age, poseStack, buffers);
            case ConstantanBlaze constantan -> ConstantanMotions.extras(constantan, partialTick, poseStack, buffers);
            default -> {
            }
        }
    }

    /** The white tether between a silver one and one of electrum. Whoever does not see them does not see that either. */
    private static <T extends Mob & Veiled> void tie(T silver, Tandem tandem, float partialTick, float age, PoseStack poseStack, MultiBufferSource buffers) {
        Mob other = tandem.seen();
        float shown = tandem.shown(partialTick);
        if (shown <= 0.02F || !(other instanceof ElectrumMob electrum) || electrum.moves().is(Move.BLINK)) return;
        Player viewer = Minecraft.getInstance().player;
        float seen = Math.min(silver.presence(partialTick, viewer), electrum.presence(partialTick, viewer));
        shown *= Mth.clamp((seen - 0.5F) * 2, 0, 1);
        if (shown <= 0.02F) return;
        Vec3 from = new Vec3(0, silver.getBbHeight() * 0.55, 0), to = other.getPosition(partialTick).subtract(silver.getPosition(partialTick)).add(0, other.getBbHeight() * 0.55, 0);
        long seed = Lightning.flicker(silver.getId() * 31 + other.getId(), age);
        Lightning.draw(poseStack, buffers, from, to, seed, Lightning.WIDTH * 0.8F, shown, 0, 1, Vec3.ZERO, 0xC9D4F0, 0xFFFFFF);
        Lightning.draw(poseStack, buffers, from, to, seed + 7919, Lightning.WIDTH * 0.45F, shown * 0.7F, 0, 1, Vec3.ZERO, 0xC9D4F0, 0xFFFFFF);
        Light.glow(poseStack, buffers, from, 0.5F, 0xE6ECFF, shown * 0.6F);
        Light.glow(poseStack, buffers, to, 0.5F, 0xE6ECFF, shown * 0.6F);
    }

    private static Vec3 eyes(LivingEntity mob, float height, double ahead, float partialTick) {
        return new Vec3(0, height, 0).add(mob.getViewVector(partialTick).scale(ahead));
    }

    static void trails(PoseStack poseStack, MultiBufferSource buffers, Spinner spinner, int arms, float radius, float height, float partialTick) {
        float pace = spinner.pace();
        if (pace < 0.15F) return;
        float span = Math.signum(spinner.drift()) * Math.min(pace * 2.4F, Mth.TWO_PI / arms * 0.9F);
        int color = Light.mix(Metal.LEAD.flame, 0xFF6A3A, pace * 0.6F);
        for (int i = 0; i < arms; i++) {
            Light.trail(poseStack, buffers, height, radius - 0.3F, radius + 0.3F, spinner.angle(partialTick) + i * Mth.TWO_PI / arms, span, color, (pace - 0.15F) * 0.6F);
        }
    }

    /** The glob that the lead Flicker is about to spit. */
    private static void gather(LeadFlicker lead, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float t = lead.moves().ticks(partialTick), size = Ease.over(t, 6, 22), dip = Ease.smooth(t, 18, 25);
        if (size <= 0) return;
        MoltenGlobRenderer.draw(poseStack, buffers, new Vec3(0, lead.getBbHeight() + 0.7 - dip * 0.16, 0), size * 0.8F, Metal.LEAD, lead.tickCount + partialTick);
    }

    private static void beam(PlatinumFlicker platinum, float partialTick, float age, PoseStack poseStack, MultiBufferSource buffers) {
        if (!platinum.moves().is(Move.BEAM)) return;
        float t = platinum.moves().ticks(partialTick), power = platinum.beamPower(partialTick), charge = Ease.part(t, PlatinumFlicker.SLAM, PlatinumFlicker.FIRE);
        Vec3 eyes = eyes(platinum, 1.09F, 0.32, partialTick);
        if (t < PlatinumFlicker.FIRE) {
            Light.glow(poseStack, buffers, eyes, charge * charge * 1.1F, Metal.PLATINUM.flame, 0.9F);
            Light.glow(poseStack, buffers, new Vec3(0, 0.55, 0), Ease.hit(t, PlatinumFlicker.SLAM, 7) * 2.4F, Metal.PLATINUM.core, 0.9F);
        }
        Light.beam(poseStack, buffers, eyes, platinum.beamEnd(partialTick), 0.11F, Metal.PLATINUM.flame, 0xFFFFFF, power, age);
    }

    private static void beam(PlatinumBlaze platinum, float partialTick, float age, PoseStack poseStack, MultiBufferSource buffers) {
        if (!platinum.moves().is(Move.BEAM)) return;
        float t = platinum.moves().ticks(partialTick), power = platinum.beamPower(partialTick);
        Vec3 eyes = eyes(platinum, 1.5F, 0.55, partialTick);
        if (platinum.moves().phase() == 0) {
            float charge = Ease.part(t, PlatinumBlaze.SNAP, PlatinumBlaze.FIRE);
            Light.glow(poseStack, buffers, eyes(platinum, 1.5F, 0.3, partialTick), Ease.hit(t, PlatinumBlaze.SNAP, 7) * 3, Metal.PLATINUM.core, 0.9F);
            if (charge > 0) Light.flare(poseStack, buffers, eyes, charge * charge * 0.75F, Metal.PLATINUM.flame, 0xFFFFFF, age);
        }
        Light.beam(poseStack, buffers, eyes, platinum.beamEnd(partialTick), 0.19F, Metal.PLATINUM.flame, 0xFFFFFF, power, age);
    }

    /** The mote grows between the points of the crown. */
    private static void mote(GoldFlicker gold, float partialTick, float age, PoseStack poseStack, MultiBufferSource buffers) {
        if (!gold.moves().is(Move.BLESS)) return;
        float t = gold.moves().ticks(partialTick), gather = Ease.part(t, 4, GoldFlicker.RELEASE), flash = Ease.hit(t, GoldFlicker.RELEASE, 6);
        Vec3 at = new Vec3(0, gold.getBbHeight() + 0.5, 0);
        if (t < GoldFlicker.RELEASE) Light.flare(poseStack, buffers, at, gather * 0.5F, Metal.GOLD.flame, 0xFFFFE8, age);
        else Light.glow(poseStack, buffers, at, 1.2F + (1 - flash), Metal.GOLD.core, flash);
    }

    private static void barrels(DawnstoneFlicker dawnstone, float partialTick, float age, PoseStack poseStack, MultiBufferSource buffers) {
        if (!dawnstone.moves().is(Move.SHOOT)) return;
        float t = dawnstone.moves().ticks(partialTick), charge = Ease.part(t, 4, DawnstoneFlicker.FIRE), flash = Ease.hit(t, DawnstoneFlicker.FIRE, 5);
        Vec3 at = eyes(dawnstone, 1.09F, 0.75, partialTick);
        if (t < DawnstoneFlicker.FIRE) Light.flare(poseStack, buffers, at, charge * 0.42F, Metal.DAWNSTONE.flame, Metal.DAWNSTONE.core, age);
        else Light.glow(poseStack, buffers, at, 1.7F, Metal.DAWNSTONE.core, flash);
    }

    private static void rifle(DawnstoneBlaze dawnstone, float partialTick, float age, PoseStack poseStack, MultiBufferSource buffers) {
        float t = dawnstone.moves().ticks(partialTick);
        if (dawnstone.moves().is(Move.RAY)) {
            float charge = Ease.part(t, 6, DawnstoneBlaze.FIRE), flash = Ease.hit(t, DawnstoneBlaze.FIRE, 6);
            Vec3 look = dawnstone.getViewVector(partialTick), side = new Vec3(-look.z, 0, look.x).normalize().scale(dawnstone.activeSide() * 0.56);
            Vec3 at = eyes(dawnstone, 1.5F, 0.62, partialTick).add(side);
            if (t < DawnstoneBlaze.FIRE) Light.flare(poseStack, buffers, at, charge * charge * 0.45F, Metal.DAWNSTONE.flame, Metal.DAWNSTONE.core, age);
            else Light.glow(poseStack, buffers, at, 2, Metal.DAWNSTONE.core, flash);
        } else if (dawnstone.moves().is(Move.COMET) && dawnstone.moves().phase() == 1) {
            // Without Embers this is all there is to see of the ball, with it the ball glows by itself.
            float full = Ease.part(t, 0, DawnstoneBlaze.GATHER);
            Light.glow(poseStack, buffers, new Vec3(0, DawnstoneBlaze.BALL, 0), 0.4F + full * 3.2F, Metal.DAWNSTONE.flame, 0.8F);
            Light.flare(poseStack, buffers, new Vec3(0, DawnstoneBlaze.BALL, 0), full * 1.1F, Metal.DAWNSTONE.flame, Metal.DAWNSTONE.core, age);
        } else if (dawnstone.moves().is(Move.COMET) && dawnstone.moves().phase() == 2) {
            Light.glow(poseStack, buffers, new Vec3(0, DawnstoneBlaze.BALL, 0), 4.5F, Metal.DAWNSTONE.core, Ease.hit(t, 0, 7));
        }
    }

    private static final RenderType SPIKE = RenderType.entityTranslucentEmissive(TheBrine.id("textures/entity/metal/silver_spike.png"));

    static RenderType spikes() {
        return SPIKE;
    }

    /** A spike that is not ready to fly yet, such as the one on the bow of the silver Flicker. */
    static void spike(PoseStack poseStack, MultiBufferSource buffers, Vec3 at, Vec3 look, float size) {
        SilverShape.SPIKE.draw(poseStack, Overwater.of(buffers).getBuffer(SPIKE), at, look, size, 0.4F + 0.6F * Math.min(size, 1));
        Light.glow(poseStack, buffers, at.add(look.scale(0.35)), size * 0.7F, Metal.SILVER.flame, 0.6F);
    }

    private static void arrow(SilverFlicker silver, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        if (!silver.moves().is(Move.SPIKE) || silver.moves().ticks() >= SilverFlicker.FIRE) return;
        float t = silver.moves().ticks(partialTick), size = Ease.over(t, 5, SilverFlicker.FORMED), drawn = Ease.smooth(t, 9, SilverFlicker.FIRE - 1);
        Vec3 look = silver.getViewVector(partialTick), at = new Vec3(0, silver.getBbHeight() + 0.55 - 0.03, 0).subtract(look.scale(drawn * 0.18));
        spike(poseStack, buffers, at, look, size);
    }

    /** The fan of the silver blaze. The spikes appear one by one and turn to the target before they leave. */
    private static void halo(SilverBlaze silver, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        if (!silver.moves().is(Move.HALO) || silver.moves().phase() > 1) return;
        int count = silver.spikes(), fired = silver.fired();
        float t = silver.moves().ticks(partialTick), open = BlazeMotions.fan(silver.moves().phase(), t), yaw = Mth.rotLerp(partialTick, silver.yBodyRotO, silver.yBodyRot);
        Vec3 look = silver.getViewVector(partialTick);
        for (int shot = fired; shot < count; shot++) {
            int spike = SilverBlaze.order(shot, count);
            float size = silver.moves().phase() == 0 ? Ease.over(t, 2 + spike * 3, 10 + spike * 3) : 1, angle = SilverBlaze.spread(spike, count) * open;
            if (size <= 0) continue;
            Vec3 at = SilverBlaze.place(angle, yaw, 0.55 + 0.45 * open);
            // Outwards like the feathers of a tail. The next one takes aim.
            Vec3 way = at.subtract(0, 1.62, 0).normalize();
            if (silver.moves().phase() == 1 && shot == fired) way = way.lerp(look, Ease.smooth((t - 1) % SilverBlaze.INTERVAL, 1, 8)).normalize();
            at = at.add(0, Mth.sin((silver.tickCount + partialTick) * 0.14F + spike) * 0.025, 0);
            SilverShape.SPIKE.draw(poseStack, Overwater.of(buffers).getBuffer(SPIKE), at, way, size, Math.min(size, 1));
            Light.glow(poseStack, buffers, at, size * 0.8F, Metal.SILVER.flame, 0.45F);
        }
    }

    /** Rings of sound that leave its face one after the other and get wider. */
    private static void shriek(TinBlaze tin, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        if (!tin.moves().is(Move.SHRIEK)) return;
        float t = tin.moves().ticks(partialTick);
        Vec3 look = tin.getViewVector(partialTick), mouth = eyes(tin, 1.5F, 0.5, partialTick);
        Light.glow(poseStack, buffers, mouth, Ease.hit(t, TinBlaze.SHRIEK, 9) * 3, Metal.TIN.core, 0.9F);
        for (float start = TinBlaze.SHRIEK; start < TinBlaze.HUSH; start += 3) {
            float age = (t - start) / 11;
            if (age <= 0 || age >= 1) continue;
            Light.ring(poseStack, buffers, mouth.add(look.scale(0.4 + age * 6.5)), look, 0.35F + age * 2.6F, 0.1F + age * 0.22F, Metal.TIN.flame, (1 - age) * (1 - age) * 0.75F);
        }
    }

    /** A ring of light runs up around the one it sits on whenever it takes a blow for them, and it leaves a streak when it darts off. */
    private static void ward(ZincFlicker zinc, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        LivingEntity ward = zinc.ward();
        float jolt = zinc.jolt(partialTick);
        if (ward != null && jolt > 0.02F) {
            Vec3 feet = ward.getPosition(partialTick).subtract(zinc.getPosition(partialTick));
            float radius = ward.getBbWidth() / 2 + 0.35F;
            for (int i = 0; i < 2; i++) {
                float up = 1 - jolt + i * 0.2F;
                Light.ring(poseStack, buffers, feet.add(0, ward.getBbHeight() * Math.min(up, 1), 0), new Vec3(0, 1, 0), radius, 0.16F, Metal.ZINC.flame, jolt * (0.8F - i * 0.3F));
            }
        }
        streak(zinc, partialTick, poseStack, buffers);
    }

    /** What it leaves behind when it darts off. */
    static <T extends LivingEntity & MetalMob> void streak(T mob, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        if (!mob.moves().is(Move.ZIP) || mob.moves().phase() == 0) return;
        float left = mob.moves().phase() == 1 ? Math.min(mob.moves().ticks(partialTick) / 3, 1) : 1 - Ease.part(mob.moves().ticks(partialTick), 0, 4);
        Vec3 middle = new Vec3(0, 0.85, 0), back = mob.getViewVector(partialTick).multiply(1, 0, 1).normalize().scale(-2.6 * left);
        Light.streak(poseStack, buffers, middle.add(back), middle, 0.3F, Metal.ZINC.flame, left * 0.55F);
    }

    /** Sparks where a rod hits something, a ring when the cage snaps shut, and a burst when it opens. */
    private static void cage(ZincBlaze zinc, float partialTick, float age, PoseStack poseStack, MultiBufferSource buffers) {
        for (int rod = 0; rod < MetalBlaze.RODS; rod++) {
            ZincBlaze.Bat bat = zinc.bat(rod);
            if (bat == null) continue;
            float t = zinc.tickCount - bat.since() + partialTick - ZincBlaze.LEAD + 0.6F, flash = Ease.hit(t, 0, 5);
            if (flash <= 0) continue;
            Light.flare(poseStack, buffers, bat.at(), 0.35F + 0.35F * flash, Metal.ZINC.flame, Metal.ZINC.core, age);
            Light.ring(poseStack, buffers, bat.at(), bat.at().subtract(0, 0.9, 0).normalize(), 0.15F + (1 - flash) * 0.75F, 0.12F, Metal.ZINC.flame, flash * 0.8F);
        }
        if (!zinc.moves().is(Move.CAGE)) return;
        float t = zinc.moves().ticks(partialTick);
        Entity victim = zinc.getFirstPassenger();
        Vec3 middle = zinc.cage(partialTick, victim == null ? 1.8 : victim.getBbHeight());
        float wide = victim == null ? 0.6F : victim.getBbWidth();
        if (zinc.moves().phase() == 1) {
            float slam = Ease.hit(t, 0, 7);
            if (slam > 0) Light.ring(poseStack, buffers, middle, new Vec3(0, 1, 0), wide / 2 + 0.3F + (1 - slam) * 1.4F, 0.25F, Metal.ZINC.flame, slam * 0.9F);
        } else if (zinc.moves().phase() == 3) {
            float burst = Ease.hit(t, 0, 10);
            Light.glow(poseStack, buffers, middle, 2 + (1 - burst) * 2, Metal.ZINC.core, burst * 0.8F);
            Light.ring(poseStack, buffers, middle, new Vec3(0, 1, 0), 0.4F + (1 - burst) * 2.4F, 0.3F, Metal.ZINC.flame, burst * 0.9F);
        }
    }

    /** The blur of the fan, a tail of light behind the dart, and a ring on the ground where it came down. */
    private static void fan(AluminumFlicker aluminum, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        if (!aluminum.moves().is(Move.LEAP)) return;
        float t = aluminum.moves().ticks(partialTick);
        Vec3 middle = new Vec3(0, 0.82, 0), heading = aluminum.heading();
        switch (aluminum.moves().phase()) {
            case 0 -> blur(poseStack, buffers, new Vec3(0, 0.62, 0), new Vec3(0, 1, 0), 0.62F, Ease.part(t, 5, AluminumFlicker.WIND) * 0.4F);
            case 1 -> {
                float share = t / AluminumFlicker.RISE;
                Vec3 way = AluminumFlicker.slope(heading, share);
                blur(poseStack, buffers, middle, way, 0.66F, 0.4F);
                Light.wake(poseStack, buffers, middle, way.scale(-1), 0.6F, 1.6F * (1 - share), 4, t * 1.15F, 1.6F, Metal.ALUMINUM.flame, 0.5F);
            }
            case 2 -> blur(poseStack, buffers, middle, new Vec3(0, 1, 0), 0.66F, 0.4F * (1 - Ease.part(t, 0, 5)));
            case 3 -> Light.wake(poseStack, buffers, middle.subtract(heading.scale(0.5)), heading.scale(-1), 0.42F, Math.min(t * 0.5F, 3), 4, t * 0.6F, 0.4F, Metal.ALUMINUM.flame, 0.55F);
            default -> {
                float fresh = Ease.hit(t, 0, 9);
                Light.ring(poseStack, buffers, new Vec3(0, 0.06, 0), new Vec3(0, 1, 0), 0.3F + (1 - fresh) * 1.3F, 0.22F, Metal.ALUMINUM.flame, fresh * 0.9F);
            }
        }
    }

    /** What the eye makes of blades that turn too fast for it. */
    private static void blur(PoseStack poseStack, MultiBufferSource buffers, Vec3 middle, Vec3 axis, float radius, float strength) {
        Light.ring(poseStack, buffers, middle, axis, radius, 0.09F, Metal.ALUMINUM.flame, strength);
        Light.ring(poseStack, buffers, middle, axis, radius * 0.6F, 0.24F, Metal.ALUMINUM.flame, strength * 0.4F);
    }

    /** Its rotor, and what it leaves in the air when it shoots past somebody. */
    private static void rotor(AluminumBlaze aluminum, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        Vec3 middle = new Vec3(0, 0.9, 0), axis = aluminum.axis(partialTick), front = axis.scale(aluminum.slip(partialTick) < 0 ? -1 : 1);
        blur(poseStack, buffers, middle.add(axis.scale(0.075)), axis, 0.6F, (0.14F + 0.14F * Math.min(aluminum.haste(partialTick), 1)) * (1 - Math.min(aluminum.fallen(partialTick) * 2, 1)));
        if (aluminum.moves().is(Move.UPDRAFT)) {
            float t = aluminum.moves().ticks(partialTick);
            if (aluminum.moves().phase() == 2) Light.glow(poseStack, buffers, middle, 1.8F, Metal.ALUMINUM.core, Ease.in(t, 0, AluminumBlaze.BUZZ) * 0.7F);
            float burst = aluminum.moves().phase() == 3 ? Ease.hit(t, 0, AluminumBlaze.BLAST) : 0;
            if (burst > 0) Light.ring(poseStack, buffers, middle, new Vec3(0, 1, 0), 0.6F + (1 - burst) * 7, 0.5F, Metal.ALUMINUM.core, burst * 0.9F);
        }
        if (!aluminum.moves().is(Move.PASS)) return;
        float t = aluminum.moves().ticks(partialTick);
        if (aluminum.moves().phase() == 1) {
            Light.wake(poseStack, buffers, middle, front.scale(-1), 0.75F, Math.min(t * 0.9F, 4.5F), 4, aluminum.rotor(partialTick), 0.8F, Metal.ALUMINUM.flame, 0.55F);
            float burst = Ease.hit(t, 0, 7);
            Light.ring(poseStack, buffers, middle.subtract(front.scale(t * 1.1)), front, 0.4F + (1 - burst) * 1.5F, 0.3F, Metal.ALUMINUM.core, burst * 0.9F);
        } else if (aluminum.moves().phase() == 0) Light.glow(poseStack, buffers, middle, 1.6F, Metal.ALUMINUM.core, Ease.in(t, 0, AluminumBlaze.COIL) * 0.6F);
    }

    /** Where the middle of another entity is, seen from the feet of this one. */
    static Vec3 towards(LivingEntity mob, Entity other, float partialTick) {
        return other.getPosition(partialTick).add(0, other.getBbHeight() * 0.55, 0).subtract(mob.getPosition(partialTick));
    }
}
