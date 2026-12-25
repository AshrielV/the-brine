package io.github.ashrielv.thebrine.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.ashrielv.thebrine.ruin.RuinGuards;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(StructureStart.class)
abstract class StructureStartMixin {
    @WrapMethod(method = "placeInChunk")
    private void the_brine$guardRuins(WorldGenLevel level, StructureManager manager, ChunkGenerator generator, RandomSource random,
                                      BoundingBox area, ChunkPos chunk, Operation<Void> original) {
        RuinGuards.whilePlacing((StructureStart) (Object) this, level, area, chunk,
                () -> original.call(level, manager, generator, random, area, chunk));
    }
}
