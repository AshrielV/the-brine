package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.metal.InvarRune;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.RuneBurst;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;

/** The sign that somebody has touched: it lifts off the block, gets brighter, and flies apart. */
public class RuneBurstRenderer extends EntityRenderer<RuneBurst> {
    public RuneBurstRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(RuneBurst entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        float age = entity.tickCount + partialTick, glow = Ease.smooth(age, 0, RuneBurst.BURST - 4), apart = Ease.in(age, RuneBurst.BURST - 4, RuneBurst.BURST + 2);
        Direction face = entity.face();
        Vec3 middle = InvarRune.middle(face), out = Vec3.atLowerCornerOf(face.getNormal());
        Metal metal = entity.metal(), shown = entity.color();
        if (metal != null) power(entity, metal, age, poseStack, buffers);
        if (age > RuneBurst.BURST + 2) return;
        // One with power in it glows already.
        int dots = InvarRune.dots(entity.sign()), color = Light.mix(metal == null ? 0x3B4A4C : shown.flame, shown.flame, glow * 2), hot = Light.mix(color, 0xFFFFFF, glow * 1.6F - 0.7F);
        double lift = 0.03 + Ease.smooth(age, 2, RuneBurst.BURST) * 0.16, half = 1 / 32.0 * (1 + glow * 0.18);
        for (int dot = 0; dot < dots; dot++) {
            Vec3 at = InvarRune.dot(face, entity.sign(), dot, 0).subtract(middle);
            Vec3 moved = at.scale(1 + apart * 2.2).add(out.scale(lift + apart * 0.35 * (0.4 + dot * 7 % 5 * 0.25)));
            // One after the other begins to tremble.
            double shake = glow * glow * 0.012;
            moved = moved.add(Mth.sin(age * 4.3F + dot) * shake, Mth.sin(age * 5.1F + dot * 2) * shake, Mth.cos(age * 4.7F + dot) * shake);
            InvarMotions.dot(poseStack, buffers, moved, face, half * (1 - apart * 0.4), hot, 1);
        }
        Light.glow(poseStack, buffers, out.scale(lift), 0.9F + glow * 0.5F, shown.flame, Math.max(glow * 0.75F, metal == null ? 0 : 0.4F) * (1 - apart));
        super.render(entity, yaw, partialTick, poseStack, buffers, light);
    }

    /** What comes out of the ground. */
    private static void power(RuneBurst entity, Metal metal, float age, PoseStack poseStack, MultiBufferSource buffers) {
        float t = age - RuneBurst.BURST;
        if (t < 0) return;
        Vec3 spot = entity.spot();
        if (metal == Metal.SILVER) {
            float grown = Ease.over(t, 0, 5) * (1 - Ease.in(t, RuneBurst.SPIKE - 8, RuneBurst.SPIKE));
            if (grown <= 0) return;
            // A large one in the middle, and three small ones that lean away from it.
            for (int i = 0; i < 4; i++) {
                float around = i * Mth.TWO_PI / 3 + entity.getId(), size = i == 0 ? 1 : 0.5F, late = i == 0 ? grown : Mth.clamp(grown * 1.4F - 0.4F, 0, 1.1F);
                Vec3 way = i == 0 ? new Vec3(0, 1, 0) : new Vec3(Mth.cos(around) * 0.5, 1, Mth.sin(around) * 0.5).normalize(), at = i == 0 ? spot : spot.add(Mth.cos(around) * 0.3, 0, Mth.sin(around) * 0.3);
                // Its lower end stays in the ground.
                SilverShape.SPIRE.draw(poseStack, Overwater.of(buffers).getBuffer(Extras.spikes()), at.add(way.scale(size * (1.04 - 3.5 * (1 - late)))), way, size, 1);
            }
            Light.glow(poseStack, buffers, spot.add(0, 0.7, 0), 2.4F, Metal.SILVER.flame, 0.55F * grown);
        } else if (metal == Metal.PLATINUM) {
            float power = Ease.out(t, 0, 4) * (1 - Ease.smooth(t, 18, 26));
            if (power <= 0) return;
            Light.beam(poseStack, buffers, spot, spot.add(0, RuneBurst.PILLAR * Ease.out(t, 0, 5), 0), 0.5F, Metal.PLATINUM.flame, 0xFFFFFF, power, age);
            Light.glow(poseStack, buffers, spot.add(0, 0.2, 0), 3.4F, Metal.PLATINUM.core, power * 0.9F);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(RuneBurst entity) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
