package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.client.Bubble;
import io.github.ashrielv.thebrine.compat.Bubbles;
import io.github.ashrielv.thebrine.deck.BubbleCoreEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ModelEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jetbrains.annotations.Nullable;
import io.github.ashrielv.thebrine.pet.Soul;

/** The brine in a bubble core with its water and its rods, and the bubble around the ship. */
final class BubbleCoreRenderer implements BlockEntityRenderer<BubbleCoreEntity> {
    private static final ModelResourceLocation HEAD = ModelResourceLocation.standalone(TheBrine.id("block/brine_head"));
    private static final ResourceLocation STILL = ResourceLocation.withDefaultNamespace("block/water_still"), FLOW = ResourceLocation.withDefaultNamespace("block/water_flow");
    private static final int WATER = 0x3F8FE8, RODS = 4;

    static void registerModels(ModelEvent.RegisterAdditional event) {
        event.register(HEAD);
    }

    @Override
    public void render(BubbleCoreEntity core, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        float age = PylonRenderer.age(core.getBlockPos(), partialTick);
        inside(!core.captive().isEmpty(), core.isRunning(), core.level(), core.spin(partialTick), age, poseStack, buffers, light);
        Bubbles.Bubble bubble = core.bubble();
        if (bubble == null) return;
        Vec3 middle = bubble.box().getCenter().subtract(Vec3.atLowerCornerOf(core.getBlockPos()));
        AABB box = bubble.box();
        poseStack.pushPose();
        poseStack.translate(middle.x, middle.y, middle.z);
        float size = (float) box.getXsize();
        if (box.getYsize() != box.getXsize() || box.getZsize() != box.getXsize()) poseStack.scale(1, (float) (box.getYsize() / size), (float) (box.getZsize() / size));
        Bubble.skin(poseStack, buffers, size - 0.05F, 0xB0FFFFFF, LightTexture.FULL_BRIGHT);
        poseStack.popPose();
    }

    private static void inside(boolean full, boolean running, float level, float spin, float age, PoseStack poseStack, MultiBufferSource buffers, int light) {
        int bright = DeckClient.atLeast(running ? 14 : 7, light);
        if (full) {
            poseStack.pushPose();
            poseStack.translate(0.5F, 0.5F + 0.02F * Mth.sin(age * 0.07F), 0.5F);
            float shake = running ? 1 : 0.12F;
            poseStack.translate(0.025F * shake * Mth.sin(age * 2.3F), 0.02F * shake * Mth.sin(age * 2.9F + 1), 0.025F * shake * Mth.cos(age * 2.6F));
            poseStack.mulPose(Axis.YP.rotationDegrees(running ? 9 * Mth.sin(age * 1.7F) + spin * 2 : 25 * Mth.sin(age * 0.03F)));
            poseStack.mulPose(Axis.ZP.rotationDegrees(6 * shake * Mth.sin(age * 2.1F)));
            poseStack.scale(0.85F, 0.85F, 0.85F);
            DeckClient.model(HEAD, poseStack, buffers, bright);
            poseStack.popPose();
        }
        if (running) for (int i = 0; i < RODS; i++) {
            // Each on its own way, like the wind in a conduit.
            poseStack.pushPose();
            poseStack.translate(0.5F, 0.5F, 0.5F);
            poseStack.mulPose(new Quaternionf().rotationAxis(spin * (0.11F + 0.017F * i) + i * 1.9F, new Vector3f(Mth.sin(spin * 0.013F + i * 2.1F), 1, Mth.cos(spin * 0.017F + i)).normalize()));
            poseStack.translate(0.98F + 0.08F * Mth.sin(spin * 0.19F + i * 2), 0.15F * Mth.sin(spin * 0.23F + i), 0);
            poseStack.mulPose(Axis.ZP.rotation(0.5F * Mth.sin(spin * 0.16F + i * 1.3F)));
            DeckClient.model(BubblePylonRenderer.ROD, poseStack, buffers, bright);
            poseStack.popPose();
        }
        if (level > 0) water(poseStack, buffers, new AABB(0.03, 0.03, 0.03, 0.97, 0.03 + 0.94 * level, 0.97), false, 0x9A000000 | WATER, bright);
    }

    /** A box of water. With a color that nothing shines through, it is solid. */
    static void water(PoseStack poseStack, MultiBufferSource buffers, AABB box, boolean flows, int color, int light) {
        VertexConsumer buffer = buffers.getBuffer(color >>> 24 == 0xFF ? Sheets.solidBlockSheet() : Sheets.translucentCullBlockSheet());
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(flows ? FLOW : STILL);
        // What flows is twice as large in the atlas.
        float part = flows ? 0.5F : 1;
        for (Direction side : Direction.values()) {
            Vec3 middle = box.getCenter(), out = Vec3.atLowerCornerOf(side.getNormal()), up = side.getAxis().isVertical() ? new Vec3(0, 0, 1) : new Vec3(0, 1, 0), right = up.cross(out);
            Vec3 half = new Vec3(box.getXsize() / 2, box.getYsize() / 2, box.getZsize() / 2);
            for (int i = 0; i < 4; i++) {
                int x = i == 1 || i == 2 ? 1 : -1, y = i > 1 ? 1 : -1;
                Vec3 at = middle.add(out.add(right.scale(x)).add(up.scale(y)).multiply(half));
                float width = (float) Math.abs(right.dot(half)) * 2, height = (float) Math.abs(up.dot(half)) * 2;
                buffer.addVertex(poseStack.last(), (float) at.x, (float) at.y, (float) at.z).setColor(color).setUv(sprite.getU(x > 0 ? width * part : 0), sprite.getV(y > 0 ? 0 : height * part)).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
            }
        }
    }

    static void carry(@Nullable Soul soul, float age, PoseStack poseStack, MultiBufferSource buffers, int light) {
        inside(soul != null, false, 0, 0, age, poseStack, buffers, light);
    }

    @Override
    public AABB getRenderBoundingBox(BubbleCoreEntity core) {
        return core.bubble() == null ? new AABB(core.getBlockPos()).inflate(1) : core.bubble().box();
    }

    @Override
    public boolean shouldRenderOffScreen(BubbleCoreEntity core) {
        return core.bubble() != null;
    }

    @Override
    public int getViewDistance() {
        return 256;
    }
}
