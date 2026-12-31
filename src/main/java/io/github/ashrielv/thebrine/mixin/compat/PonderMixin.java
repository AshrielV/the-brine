package io.github.ashrielv.thebrine.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.ashrielv.thebrine.client.ponder.Ponders;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.ui.PonderUI;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/** Usually one ponders about a kind of item. With a pylon it also matters who is in there. */
@Mixin(value = PonderUI.class, remap = false)
public abstract class PonderMixin {
    @ModifyExpressionValue(method = "of(Lnet/minecraft/world/item/ItemStack;)Lnet/createmod/ponder/foundation/ui/PonderUI;", at = @At(value = "INVOKE", target = "Lnet/createmod/ponder/api/registration/SceneRegistryAccess;compile(Lnet/minecraft/resources/ResourceLocation;)Ljava/util/List;"))
    private static List<PonderScene> theBrine$addOwn(List<PonderScene> scenes, @Local(argsOnly = true) ItemStack stack) {
        return Ponders.about(stack, scenes);
    }
}
