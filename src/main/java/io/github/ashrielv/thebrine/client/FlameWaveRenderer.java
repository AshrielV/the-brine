package io.github.ashrielv.thebrine.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.ashrielv.thebrine.entity.FlameWave;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Rows of vanilla's own flames, side by side along the arc. */
public class FlameWaveRenderer extends EntityRenderer<FlameWave> {
    private static final int ROWS = 3;
    private static final float ROW_DISTANCE = 0.55F, WIDTH = 0.85F;

    public FlameWaveRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected int getBlockLightLevel(FlameWave wave, BlockPos pos) {
        return 15;
    }

    @Override
    public void render(FlameWave wave, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        float front = wave.front(partialTick), age = wave.age(partialTick);
        // Shoots up, then sinks into the ground towards the end.
        float height = Math.min(age * 6, 1) * (1 - age * age * age * 0.8F);
        VertexConsumer buffer = buffers.getBuffer(Sheets.cutoutBlockSheet());
        PoseStack.Pose pose = poseStack.last();
        for (int row = 0; row < ROWS; row++) {
            float distance = front - row * ROW_DISTANCE;
            if (distance < 0.25F) continue;
            // As many flames as fit along the arc.
            int count = Math.max(2, Mth.ceil(distance * FlameWave.SPREAD * 2 * Mth.DEG_TO_RAD / (WIDTH * 0.62F)));
            for (int i = 0; i < count; i++) {
                float ray = (FlameWave.RAYS - 1) * (i + (row % 2 == 0 ? 0.5F : 0.2F)) / count;
                if (distance > wave.reach(Math.round(ray))) continue;
                int seed = wave.getId() * 31 + i * 17 + row * 7;
                float size = (1 + (seed * 13 & 15) / 25F) * (1 - row * 0.22F);
                TextureAtlasSprite sprite = ((seed & 1) == 0 ? ModelBakery.FIRE_0 : ModelBakery.FIRE_1).sprite();
                this.flame(buffer, pose, wave.ray(ray), distance, size, height, (seed & 2) == 0, sprite);
            }
        }
        super.render(wave, yaw, partialTick, poseStack, buffers, light);
    }

    /** One flame that stands across its ray and leans forward a little. Only the upper part of it is above ground. */
    private void flame(VertexConsumer buffer, PoseStack.Pose pose, Vec3 ray, float distance, float size, float part, boolean mirrored, TextureAtlasSprite sprite) {
        float height = size * part, bottomV = Mth.lerp(part, sprite.getV0(), sprite.getV1());
        Vec3 bottom = ray.scale(distance).add(0, -0.65, 0), forward = new Vec3(ray.x, 0, ray.z);
        Vec3 side = new Vec3(-forward.z, 0, forward.x).scale(WIDTH / 2), top = bottom.add(0, height, 0).add(forward.scale(height * 0.35));
        float left = mirrored ? sprite.getU1() : sprite.getU0(), right = mirrored ? sprite.getU0() : sprite.getU1();
        this.vertex(buffer, pose, bottom.subtract(side), left, bottomV);
        this.vertex(buffer, pose, bottom.add(side), right, bottomV);
        this.vertex(buffer, pose, top.add(side), right, sprite.getV0());
        this.vertex(buffer, pose, top.subtract(side), left, sprite.getV0());
        // Seen from behind as well.
        this.vertex(buffer, pose, top.subtract(side), left, sprite.getV0());
        this.vertex(buffer, pose, top.add(side), right, sprite.getV0());
        this.vertex(buffer, pose, bottom.add(side), right, bottomV);
        this.vertex(buffer, pose, bottom.subtract(side), left, bottomV);
    }

    private void vertex(VertexConsumer buffer, PoseStack.Pose pose, Vec3 at, float u, float v) {
        buffer.vertex(pose.pose(), (float) at.x, (float) at.y, (float) at.z).color(-1).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT).normal(pose.normal(), 0, 1, 0).endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(FlameWave wave) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
