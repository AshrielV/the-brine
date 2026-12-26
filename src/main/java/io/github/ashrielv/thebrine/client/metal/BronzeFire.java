package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Orders;
import io.github.ashrielv.thebrine.metal.Raised;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/** The flames of a bronze blaze: above the heads of those that it commands, and on the rods that it has sent out. */
public final class BronzeFire {
    private static final double FAR = 64;

    private BronzeFire() {
    }

    /** @param white from 0 for its usual color to 1 */
    static void draw(PoseStack poseStack, MultiBufferSource buffers, Vec3 at, float size, float age, float white) {
        // It wavers in steps, like the pictures of the game do.
        int step = (int) (age / 3);
        float tall = size * (1 + 0.06F * ((step * 7 & 3) - 1.5F) + white * 0.35F);
        int outer = Light.mix(Metal.BRONZE.flame, 0xFFFFFF, white), inner = Light.mix(Metal.BRONZE.core, 0xFFFFFF, white);
        Light.glow(poseStack, buffers, at, size * (2 + white), outer, 0.4F + white * 0.4F);
        Light.flame(poseStack, buffers, at.add(0, tall * 0.1, 0), tall, outer, step & 1, 1);
        // The hot part, a little in front of the other.
        Vec3 near = new Vec3(Minecraft.getInstance().gameRenderer.getMainCamera().getLookVector()).scale(-0.02);
        Light.flame(poseStack, buffers, at.add(0, -tall * 0.1, 0).add(near), tall * 0.55F, inner, step + 1 & 1, 1);
    }

    /** Drawn after everybody, as this may be on any monster of any mod. */
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return;
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 camera = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        boolean any = false;
        for (Entity entity : minecraft.level.entitiesForRendering()) {
            Orders orders = Orders.of(entity);
            if (orders == null || !entity.isAlive() || entity.isInvisible() || entity.distanceToSqr(camera) > FAR * FAR || !event.getFrustum().isVisible(entity.getBoundingBoxForCulling().inflate(1))) continue;
            float up = Ease.smooth(Raised.height(entity, partialTick)), since = minecraft.level.getGameTime() - orders.flash() + partialTick;
            if (up < 0.3F) continue;
            float age = entity.tickCount + partialTick + entity.getId() * 13, white = Ease.hit(since, 0, Orders.FLASH);
            Vec3 at = entity.getPosition(partialTick).subtract(camera).add(0, entity.getBbHeight() + 0.42 - (1 - up) * entity.getBbHeight() + Mth.sin(age * 0.11F) * 0.03, 0);
            draw(event.getPoseStack(), buffers, at, 0.48F * Math.min((up - 0.3F) * 3, 1), age, white);
            any = true;
        }
        if (any) buffers.endBatch();
    }

    // Those that come out of the ground

    private static double below(LivingEntity mob, float partialTick) {
        return (1 - Ease.smooth(Raised.height(mob, partialTick))) * (mob.getBbHeight() + 0.25);
    }

    public static void sink(RenderLivingEvent.Pre<?, ?> event) {
        double below = below(event.getEntity(), event.getPartialTick());
        if (below > 0) event.getPoseStack().translate(0, -below, 0);
    }

    public static void unsink(RenderLivingEvent.Post<?, ?> event) {
        double below = below(event.getEntity(), event.getPartialTick());
        if (below > 0) event.getPoseStack().translate(0, below, 0);
    }
}
