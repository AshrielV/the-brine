package io.github.ashrielv.thebrine.client.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.prism.BlazePrism;
import io.github.ashrielv.thebrine.prism.PrismEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec2;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import io.github.ashrielv.thebrine.hood.CagedPipe;
import io.github.ashrielv.thebrine.hood.Cased;

/**
 * A prism or a pipe in a casing. Its model has a picture of its own wherever that casing is, and this puts the real one there, whatever mod it is from.
 * The model of the casing says what it would look like at this place, so it also connects to its other half and to the casings around it like any other block of that, see {@link BlazePrism#getAppearance}.
 */
final class CasedModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<Block> CASING = new ModelProperty<>();
    /** What its model knows about the blocks around it. */
    private static final ModelProperty<ModelData> AROUND = new ModelProperty<>();
    /** What is in its place in the model, and which casing it is if nobody knows. */
    private static final ResourceLocation BLANK = TheBrine.id("block/prism_casing");

    private CasedModel(BakedModel model) {
        super(model);
    }

    static void replace(ModelEvent.ModifyBakingResult event) {
        for (Block block : List.of(Content.BLAZE_PRISM.get(), Content.CAGED_PIPE.get(), Content.COILED_PIPE.get())) for (BlockState state : block.getStateDefinition().getPossibleStates()) {
            if (state.getValue(block instanceof CagedPipe ? CagedPipe.CASED : BlazePrism.CASED)) event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state), (id, model) -> new CasedModel(model));
        }
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        Block casing = Cased.at(level, pos);
        if (casing == null) return data;
        BlockState wanted = casing.defaultBlockState();
        return data.derive().with(CASING, casing).with(AROUND, model(wanted).getModelData(level, pos, wanted, ModelData.EMPTY)).build();
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType type) {
        List<BakedQuad> quads = super.getQuads(state, side, random, data, type);
        Block casing = data.get(CASING);
        if (casing == null || quads.isEmpty()) return quads;
        BlockState wanted = casing.defaultBlockState();
        BakedModel model = model(wanted);
        ModelData around = data.get(AROUND) == null ? ModelData.EMPTY : data.get(AROUND);
        List<BakedQuad> result = new ArrayList<>(quads.size());
        for (BakedQuad quad : quads) result.add(quad.getSprite().contents().name().equals(BLANK) ? painted(quad, model, wanted, around, random) : quad);
        return result;
    }

    private static BakedModel model(BlockState state) {
        return Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
    }

    /** The same shape with whatever that casing has there. */
    private static BakedQuad painted(BakedQuad quad, BakedModel model, BlockState state, ModelData around, RandomSource random) {
        Direction side = quad.getDirection();
        List<BakedQuad> faces = model.getQuads(state, side, random, around, null);
        for (BakedQuad face : faces) {
            Picture picture = Picture.of(face);
            if (picture != null) return picture.on(quad);
        }
        return whole(quad, faces.isEmpty() ? model.getParticleIcon(ModelData.EMPTY) : faces.getFirst().getSprite());
    }

    /** The same part of another picture. */
    private static BakedQuad whole(BakedQuad quad, TextureAtlasSprite sprite) {
        int[] vertices = quad.getVertices().clone();
        TextureAtlasSprite before = quad.getSprite();
        for (int i = 0; i < 4; i++) {
            int at = i * IQuadTransformer.STRIDE + IQuadTransformer.UV0;
            float u = before.getUOffset(Float.intBitsToFloat(vertices[at])), v = before.getVOffset(Float.intBitsToFloat(vertices[at + 1]));
            vertices[at] = Float.floatToRawIntBits(sprite.getU(u));
            vertices[at + 1] = Float.floatToRawIntBits(sprite.getV(v));
        }
        return new BakedQuad(vertices, -1, quad.getDirection(), sprite, quad.isShade(), quad.hasAmbientOcclusion());
    }

    /**
     * What is on a whole side of a block, and which way it lies there.
     *
     * @param across one of the two axes along that side, and
     * @param along  the other one
     * @param start  the place on the atlas where both are 0
     * @param right  how far it is from there to the other end of the first axis
     * @param down   and of the second one
     */
    private record Picture(TextureAtlasSprite sprite, int across, int along, Vec2 start, Vec2 right, Vec2 down) {
        /** @return null if that is only a part of a side */
        @Nullable
        static Picture of(BakedQuad face) {
            int normal = face.getDirection().getAxis().ordinal(), across = normal == 0 ? 1 : 0, along = normal == 2 ? 1 : 2;
            Vec2[] corners = new Vec2[4];
            for (int i = 0; i < 4; i++) {
                float a = place(face, i, across), b = place(face, i, along);
                if (Math.abs(a - Math.round(a)) > 0.001F || Math.abs(b - Math.round(b)) > 0.001F) return null;
                int at = i * IQuadTransformer.STRIDE + IQuadTransformer.UV0, corner = Math.round(a) + 2 * Math.round(b);
                if (corner < 0 || corner > 3) return null;
                corners[corner] = new Vec2(Float.intBitsToFloat(face.getVertices()[at]), Float.intBitsToFloat(face.getVertices()[at + 1]));
            }
            for (Vec2 corner : corners) if (corner == null) return null;
            return new Picture(face.getSprite(), across, along, corners[0], corners[1].add(corners[0].negated()), corners[2].add(corners[0].negated()));
        }

        private static float place(BakedQuad quad, int vertex, int axis) {
            return Float.intBitsToFloat(quad.getVertices()[vertex * IQuadTransformer.STRIDE + IQuadTransformer.POSITION + axis]);
        }

        BakedQuad on(BakedQuad quad) {
            int[] vertices = quad.getVertices().clone();
            for (int i = 0; i < 4; i++) {
                Vec2 at = this.start.add(this.right.scale(place(quad, i, this.across))).add(this.down.scale(place(quad, i, this.along)));
                vertices[i * IQuadTransformer.STRIDE + IQuadTransformer.UV0] = Float.floatToRawIntBits(at.x);
                vertices[i * IQuadTransformer.STRIDE + IQuadTransformer.UV0 + 1] = Float.floatToRawIntBits(at.y);
            }
            return new BakedQuad(vertices, -1, quad.getDirection(), this.sprite, quad.isShade(), quad.hasAmbientOcclusion());
        }
    }
}
