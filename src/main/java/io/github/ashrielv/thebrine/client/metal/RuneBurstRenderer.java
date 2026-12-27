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
        int dots = InvarRune.dots(entity.sign()), color = Light.mix(0x3B4A4C, Metal.INVAR.flame, glow * 2), hot = Light.mix(color, 0xFFFFFF, glow * 1.6F - 0.7F);
        double lift = 0.03 + Ease.smooth(age, 2, RuneBurst.BURST) * 0.16, half = 1 / 32.0 * (1 + glow * 0.18);
        for (int dot = 0; dot < dots; dot++) {
            Vec3 at = InvarRune.dot(face, entity.sign(), dot, 0).subtract(middle);
            Vec3 moved = at.scale(1 + apart * 2.2).add(out.scale(lift + apart * 0.35 * (0.4 + dot * 7 % 5 * 0.25)));
            // One after the other begins to tremble.
            double shake = glow * glow * 0.012;
            moved = moved.add(Mth.sin(age * 4.3F + dot) * shake, Mth.sin(age * 5.1F + dot * 2) * shake, Mth.cos(age * 4.7F + dot) * shake);
            InvarMotions.dot(poseStack, buffers, moved, face, half * (1 - apart * 0.4), hot, 1);
        }
        Light.glow(poseStack, buffers, out.scale(lift), 0.9F + glow * 0.5F, Metal.INVAR.flame, glow * 0.75F);
        super.render(entity, yaw, partialTick, poseStack, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(RuneBurst entity) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
