package io.github.ashrielv.thebrine.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.xkmc.modulargolems.content.capability.PathConfig;
import dev.xkmc.modulargolems.content.entity.common.AbstractGolemEntity;
import dev.xkmc.modulargolems.content.item.card.PathRecordCard;
import io.github.ashrielv.thebrine.compat.Golems;
import io.github.ashrielv.thebrine.pet.PatrolCard;
import java.util.ArrayList;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Modular Golems only looks at its own path recorders. This one knows the way of a bronze pylon as well. */
@Mixin(value = PathConfig.class, remap = false)
abstract class GolemPathMixin implements Golems.Paths {
    @Shadow
    @Final
    protected ArrayList<ItemStack> path;

    @Override
    public ArrayList<ItemStack> the_brine$paths() {
        return this.path;
    }

    @WrapOperation(method = "getPath", at = @At(value = "INVOKE", target = "Ldev/xkmc/modulargolems/content/capability/PathConfig;getList()Ldev/xkmc/modulargolems/content/item/card/PathRecordCard$Pos;"))
    private static PathRecordCard.Pos theBrine$joinPatrol(PathConfig config, Operation<PathRecordCard.Pos> original, @Local(argsOnly = true) AbstractGolemEntity<?, ?> golem) {
        PatrolCard.Rounds rounds = Golems.rounds(((Golems.Paths) config).the_brine$paths());
        return rounds == null ? original.call(config) : new PathRecordCard.Pos(rounds.dimension().location(), Golems.places(golem.level(), rounds));
    }
}
