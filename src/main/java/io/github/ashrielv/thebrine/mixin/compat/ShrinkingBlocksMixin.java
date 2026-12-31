package io.github.ashrielv.thebrine.mixin.compat;

import com.mojang.blaze3d.shaders.Uniform;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.render.vanilla.VanillaChunkedSubLevelRenderData;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Sable draws the blocks of a sub-level in their own size, whatever its pose says. */
@Mixin(value = VanillaChunkedSubLevelRenderData.class, remap = false)
abstract class ShrinkingBlocksMixin {
    @Shadow
    @Final
    private ClientSubLevel subLevel;

    @ModifyVariable(method = "renderChunkedSubLevel", at = @At("HEAD"), argsOnly = true)
    private Matrix4f theBrine$shrink(Matrix4f view, RenderType layer, ShaderInstance shader, Matrix4f same, double x, double y, double z) {
        Pose3dc pose = this.subLevel.renderPose();
        float size = (float) pose.scale().x();
        if (size == 1) return view;
        float right = (float) (pose.position().x() - x), up = (float) (pose.position().y() - y), back = (float) (pose.position().z() - z);
        // The shader of Sable takes the length of this for how bright the sides are.
        Uniform normal = shader.getUniform("NormalMat");
        if (normal != null) {
            normal.set(view.normal(new Matrix3f()).scale(size));
            normal.upload();
        }
        return new Matrix4f(view).translate(right, up, back).scale(size).translate(-right, -up, -back);
    }
}
