package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.metal.GuardNote;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Orders;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** The notes that float above the heads of those whom a brass blaze keeps safe. */
public final class GuardNotes {
    private static final RenderType NOTE = RenderType.entityTranslucentEmissive(TheBrine.id("textures/particle/tune_0.png"));
    private static final double FAR = 64;
    private static final float SIZE = 0.56F;

    private GuardNotes() {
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
            GuardNote note = GuardNote.of(entity);
            if (note == null || !entity.isAlive() || entity.isInvisible() || entity.distanceToSqr(camera) > FAR * FAR || !event.getFrustum().isVisible(entity.getBoundingBoxForCulling().inflate(1.5))) continue;
            // Players do not see what is above their own head.
            if (entity == minecraft.getCameraEntity() && minecraft.options.getCameraType().isFirstPerson()) continue;
            float left = note.until() - minecraft.level.getGameTime() - partialTick, age = minecraft.level.getGameTime() + partialTick - note.since();
            if (left <= 0) continue;
            Vec3 at = entity.getPosition(partialTick).subtract(camera).add(0, entity.getBbHeight() + 0.5 + (Orders.of(entity) != null ? 0.55 : 0), 0);
            // Next to each other, as seen from the camera.
            Vec3 aside = new Vec3(at.z, 0, -at.x).normalize().scale(0.42);
            for (int i = 0; i < note.hits(); i++) draw(event.getPoseStack(), buffers, at.add(aside.scale(i - (note.hits() - 1) / 2.0)), age + entity.getId() * 7 + i * 9, Ease.over(age, 0, 7) * Ease.smooth(left, 0, 12), age, left);
            any = true;
        }
        if (any) buffers.endBatch();
    }

    private static void draw(PoseStack poseStack, MultiBufferSource buffers, Vec3 at, float age, float size, float sung, float left) {
        // It swings to and fro, in steps like everything else that is made of pixels. In the last seconds it flickers.
        float swing = Math.round(Mth.sin(age * 0.12F) * 4) / 4F * 0.16F, lift = Math.round(Mth.sin(age * 0.09F) * 3) / 3F * 0.05F;
        float bright = left < 60 && (int) (left / 5) % 2 == 0 ? 0.45F : 1, flash = Ease.hit(sung, 0, 10);
        Vec3 place = at.add(0, lift, 0);
        Light.glow(poseStack, buffers, place, SIZE * size * (1.7F + flash * 1.5F), Metal.BRASS.flame, 0.32F * bright + flash * 0.6F);
        Light.sprite(poseStack, Overwater.of(buffers).getBuffer(NOTE), place, SIZE * size, swing, Light.fadeAlpha(0xFFFFFF, bright), 0, 1);
    }
}
