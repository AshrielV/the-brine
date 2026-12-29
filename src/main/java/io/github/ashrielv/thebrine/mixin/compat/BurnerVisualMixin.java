package io.github.ashrielv.thebrine.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerVisual;
import com.simibubi.create.content.processing.burner.ScrollInstance;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.instance.ColoredLitInstance;
import dev.engine_room.flywheel.lib.instance.TransformedInstance;
import dev.engine_room.flywheel.lib.visual.AbstractBlockEntityVisual;
import io.github.ashrielv.thebrine.compat.create.GreenFire;
import io.github.ashrielv.thebrine.compat.create.Irradiated;
import net.createmod.catnip.render.SpriteShiftEntry;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The fire of an irradiated blaze burner is green. */
@Mixin(value = BlazeBurnerVisual.class, remap = false)
abstract class BurnerVisualMixin extends AbstractBlockEntityVisual<BlazeBurnerBlockEntity> {
    @Shadow
    @Final
    private TransformedInstance head;
    @Shadow
    private TransformedInstance smallRods;
    @Shadow
    private TransformedInstance largeRods;
    @Shadow
    private ScrollInstance flame;
    @Unique
    private boolean theBrine$green;

    private BurnerVisualMixin(VisualizationContext context, BlazeBurnerBlockEntity burner, float partialTick) {
        super(context, burner, partialTick);
    }

    /** There is a new flame as soon as the old one is gone. */
    @Inject(method = "animate", require = 0, at = @At("HEAD"))
    private void theBrine$change(float partialTicks, CallbackInfo info) {
        boolean green = ((Irradiated) this.blockEntity).theBrine$isIrradiated();
        if (green == this.theBrine$green) return;
        this.theBrine$green = green;
        if (this.flame != null) this.flame.delete();
        this.flame = null;
    }

    @ModifyExpressionValue(method = "setupFlameInstance", require = 0, at = @At(value = "FIELD", target = "Lcom/simibubi/create/AllSpriteShifts;SUPER_BURNER_FLAME:Lnet/createmod/catnip/render/SpriteShiftEntry;"))
    private SpriteShiftEntry theBrine$burnGreen(SpriteShiftEntry usual) {
        return this.theBrine$green ? GreenFire.FLAME : usual;
    }

    @Inject(method = "animate", require = 0, at = @At("TAIL"))
    private void theBrine$dye(float partialTicks, CallbackInfo info) {
        int color = this.theBrine$green ? Irradiated.GREEN : 0xFFFFFF;
        theBrine$dye(this.head, color);
        theBrine$dye(this.smallRods, color);
        theBrine$dye(this.largeRods, color);
    }

    /** Some of them come and go, so each knows for itself. */
    @Unique
    private static void theBrine$dye(ColoredLitInstance part, int color) {
        if (part == null || part.red == (byte) (color >> 16) && part.green == (byte) (color >> 8) && part.blue == (byte) color) return;
        part.colorRgb(color);
        part.setChanged();
    }
}
