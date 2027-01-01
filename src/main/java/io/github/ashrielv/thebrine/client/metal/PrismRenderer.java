package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.pet.Mount;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.pet.Soul;
import io.github.ashrielv.thebrine.prism.Ascent;
import io.github.ashrielv.thebrine.prism.BlazePrism;
import io.github.ashrielv.thebrine.prism.PrismEntity;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseTorchBlock;
import net.minecraft.world.level.block.RedstoneWallTorchBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** All of a prism that moves, except for the blaze, which belongs to the pylon: the sleeve that comes down over that, the fire and the fluid in the chamber, the crown around the nozzle, and the light in the crystal. */
public final class PrismRenderer implements BlockEntityRenderer<PrismEntity> {
    private static final RenderType SLEEVE = RenderType.entityCutoutNoCull(TheBrine.id("textures/entity/prism_sleeve.png"));
    private static final RenderType LENS = RenderType.entityTranslucent(TheBrine.id("textures/entity/prism_lens.png"));
    /** The ribs of the sleeve: how many there are, how high one is while they are folded up and while they are not, and how far out they are at the edges and in between, all in pixels. */
    private static final int RIBS = 6;
    private static final float FOLDED = 0.28F, UNFOLDED = 2.25F, OUTER = 6.95F, INNER = 6.55F, TOP = 17.6F - 16;
    /** The middle of the crystal and half its size, in pixels above the chamber. */
    private static final float LENS_HEIGHT = 16 + 13.6F, LENS_SIZE = 2.75F;
    private static final int PALE = 0xEEF6FF;
    /** What the block itself looks like, and how large that picture is. */
    private static final RenderType STEEL = RenderType.entityCutout(TheBrine.id("textures/block/blaze_prism.png"));
    private static final float SHEET = 64;
    /** The crown around the nozzle: how high its hinge is while it lies flat against the wire and while it is open, how far that is from the axis, half of how wide it is, how long it is, and how far it leans out, in pixels above the chamber. */
    private static final float SHUT_HEIGHT = 16 + 11, OPEN_HEIGHT = 16 + 12.5F, SHUT_OUT = 4.7F, OPEN_OUT = 4.6F, SHUT_WIDE = 4.7F, OPEN_WIDE = 5.5F, CROWN = 4, LEAN = 22.5F * Mth.DEG_TO_RAD;
    /** In blocks. The crown should be there for as long as one can see the nozzle. */
    private static final int FAR = 256;

    @Override
    public void render(PrismEntity prism, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        Mount mount = prism.mount();
        Pylon pylon = prism.pylon();
        Soul soul = pylon == null ? null : pylon.soul();
        float t = soul == null ? 0 : pylon.ascent().ticks(partialTick), fire = soul == null ? 0 : pylon.fire(partialTick), age = PylonRenderer.age(prism.getBlockPos(), partialTick);
        boolean guest = pylon != null && pylon.isGuest(), cased = prism.getBlockState().getValue(BlazePrism.CASED);
        if (guest) PylonRenderer.guest(pylon, cased, partialTick, poseStack, buffers, light);
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.mulPose(mount.turn());
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        // Some of them only send their rods up here.
        boolean home = pylon != null && pylon.staysHome();
        if (!home && !guest) sleeve(Ease.smooth(t, Ascent.CAGE - 2, Ascent.SLEEVE), poseStack, buffers, light, overlay);
        // Nobody sees any of the rest in a casing.
        if (cased) {
            poseStack.popPose();
            return;
        }
        int above = prism.getLevel() == null ? light : LevelRenderer.getLightColor(prism.getLevel(), prism.getBlockPos().relative(mount.top()));
        crown(Ease.over(t, Ascent.LIT, Ascent.TOP), mount, poseStack, buffers, above, overlay);
        for (Direction side : Direction.values()) if (holds(prism, mount, side)) bracket(side, mount, poseStack, buffers, above, overlay);
        float full = prism.height(partialTick);
        if (full > 0 && !prism.shown().isEmpty()) Liquid.basin(prism.shown(), prism.getBlockPos(), mount, full, age, poseStack, buffers);
        float there = home ? 0 : Ease.smooth(t, Ascent.HEAD, Ascent.IN_CHAMBER) * fire;
        if (there > 0) flames(soul, mount, there, age, poseStack, buffers);
        poseStack.popPose();
        float lit = Ease.smooth(t, Ascent.LIT, Ascent.TOP);
        PylonRenderer.later(poseStack, buffers, (turned, to) -> lens(soul, mount, lit, age, turned, to, light, overlay));
    }

    /** Folds down out of the lower ring. */
    static void sleeve(float out, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        if (out <= 0) return;
        VertexConsumer buffer = buffers.getBuffer(SLEEVE);
        float high = Mth.lerp(out, FOLDED, UNFOLDED), y = TOP;
        for (int rib = 0; rib < RIBS; rib++) {
            ring(buffer, poseStack.last(), y, INNER, y - high / 2, OUTER, 0, light, overlay);
            ring(buffer, poseStack.last(), y - high / 2, OUTER, y - high, INNER, 2, light, overlay);
            y -= high;
        }
        // The last one ends in a flat edge.
        ring(buffer, poseStack.last(), y, INNER, y - 0.5F, INNER, 8, light, overlay);
        ring(buffer, poseStack.last(), y - 0.5F, INNER, y - 0.5F, INNER - 0.7F, 9, light, overlay);
    }

    /**
     * Four sides around the axis, in pixels.
     *
     * @param row the first of the two rows of the picture that go on it, from the upper to the lower edge
     */
    private static void ring(VertexConsumer buffer, PoseStack.Pose pose, float top, float topOut, float bottom, float bottomOut, int row, int light, int overlay) {
        for (int side = 0; side < 4; side++) {
            float nx = side == 0 ? 0 : side == 1 ? 1 : side == 2 ? 0 : -1, nz = side == 0 ? -1 : side == 1 ? 0 : side == 2 ? 1 : 0, rise = topOut < bottomOut ? 0.35F : topOut > bottomOut ? -0.35F : 0;
            float v = row / 16F, end = (row + (row < 8 ? 2 : 1)) / 16F, length = 1 / Mth.sqrt(1 + rise * rise);
            for (int i = 0; i < 4; i++) {
                boolean low = i == 1 || i == 2;
                float along = i < 2 ? -1 : 1, out = low ? bottomOut : topOut, x = nx * out - nz * along * out, z = nz * out + nx * along * out;
                buffer.addVertex(pose, 0.5F + x / 16, (low ? bottom : top) / 16, 0.5F + z / 16).setColor(-1).setUv((along + 1) * 7 / 16, low ? end : v).setOverlay(overlay).setLight(light).setNormal(pose, nx * length, rise * length, nz * length);
            }
        }
    }

    /** Four rows of points around the nozzle. They lie flat against its wire, and rise and flare when the crystal lights up. */
    private static void crown(float open, Mount mount, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        VertexConsumer buffer = buffers.getBuffer(STEEL);
        PoseStack.Pose pose = poseStack.last();
        float lean = LEAN * open, low = Mth.lerp(open, SHUT_HEIGHT, OPEN_HEIGHT), high = low + CROWN * Mth.cos(lean), near = Mth.lerp(open, SHUT_OUT, OPEN_OUT), far = near + CROWN * Mth.sin(lean), wide = Mth.lerp(open, SHUT_WIDE, OPEN_WIDE);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            for (int back = 0; back < 2; back++) {
                int shade = shade(mount, back == 0 ? side : side.getOpposite());
                for (int i = 0; i < 4; i++) {
                    boolean bottom = i == 1 || i == 2;
                    float along = i < 2 == (back == 0) ? 1 : -1, out = bottom ? near : far;
                    vertex(buffer, pose, 8 + side.getStepX() * out - side.getStepZ() * along * wide, bottom ? low : high, 8 + side.getStepZ() * out + side.getStepX() * along * wide, 45.5F + along * 5.5F, (back == 0 ? 17 : 22) + (bottom ? 4 : 0), shade, light, overlay);
                }
            }
        }
    }

    /** Whether there is a lever, a button or a torch on this side of the burner, as seen from the prism itself. That is a bit narrower than a block, so they would hang in the air. */
    private static boolean holds(PrismEntity prism, Mount mount, Direction side) {
        if (prism.getLevel() == null || side.getAxis() == Direction.Axis.Y) return false;
        Vec3 way = mount.way(Vec3.atLowerCornerOf(side.getNormal()));
        Direction out = Direction.getNearest(way);
        return hangs(prism.getLevel(), prism.getBlockPos().relative(mount.top()), out);
    }

    /** Whether there is something like that on this side of a block. */
    static boolean hangs(BlockGetter level, BlockPos pos, Direction out) {
        BlockState state = level.getBlockState(pos.relative(out));
        if (state.hasProperty(BlockStateProperties.ATTACH_FACE)) {
            AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
            return out == (face == AttachFace.FLOOR ? Direction.UP : face == AttachFace.CEILING ? Direction.DOWN : state.getOptionalValue(BlockStateProperties.HORIZONTAL_FACING).orElse(null));
        }
        if (state.getBlock() instanceof WallTorchBlock || state.getBlock() instanceof RedstoneWallTorchBlock) return state.getValue(BlockStateProperties.HORIZONTAL_FACING) == out;
        return out == Direction.UP && state.getBlock() instanceof BaseTorchBlock;
    }

    /** A plate of steel from the burner to the edge of its block. */
    private static void bracket(Direction side, Mount mount, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        VertexConsumer buffer = buffers.getBuffer(STEEL);
        PoseStack.Pose pose = poseStack.last();
        // Along the wall, up, and out of it. The plate is eight pixels wide and as high, and its middle is that of the block.
        Vector3f along = new Vector3f(side.getStepZ(), 0, -side.getStepX()), up = new Vector3f(0, 1, 0), out = side.step();
        plate(buffer, pose, out, along, up, 4, 4, 8, 26, 19, shade(mount, side), light, overlay);
        for (Direction edge : Direction.values()) {
            if (edge.getAxis() == side.getAxis()) continue;
            // Two pixels deep, and lit like any other side.
            Vector3f normal = edge.step(), across = new Vector3f(out).cross(normal);
            plate(buffer, pose, normal, across, new Vector3f(out), 4, 1, 4, 24, 8, shade(mount, edge), light, overlay, new Vector3f(out).mul(7));
        }
    }

    private static void plate(VertexConsumer buffer, PoseStack.Pose pose, Vector3f normal, Vector3f across, Vector3f up, float wide, float high, float far, float u, float v, int shade, int light, int overlay) {
        plate(buffer, pose, normal, across, up, wide, high, far, u, v, shade, light, overlay, new Vector3f());
    }

    /**
     * A flat piece around the middle of the burner.
     *
     * @param wide half of that
     * @param high the same
     * @param far  how far it is from there in the direction that it looks
     * @param more where else it is
     */
    private static void plate(VertexConsumer buffer, PoseStack.Pose pose, Vector3f normal, Vector3f across, Vector3f up, float wide, float high, float far, float u, float v, int shade, int light, int overlay, Vector3f more) {
        for (int i = 0; i < 4; i++) {
            float a = i < 2 ? -wide : wide, b = i == 1 || i == 2 ? -high : high;
            Vector3f at = new Vector3f(normal).mul(far).add(more).add(new Vector3f(across).mul(a)).add(new Vector3f(up).mul(b)).add(8, 24, 8);
            vertex(buffer, pose, at.x, at.y, at.z, u + wide + a, v + high - b, shade, light, overlay);
        }
    }

    /** The game makes some sides of a block darker than others, and this has to look like a part of one. */
    private static int shade(Mount mount, Direction side) {
        Direction way = Direction.getNearest(mount.way(Vec3.atLowerCornerOf(side.getNormal())));
        float bright = way.getAxis() == Direction.Axis.Z ? 0.8F : way.getAxis() == Direction.Axis.X ? 0.6F : way == Direction.UP ? 1 : 0.5F;
        return FastColor.ARGB32.colorFromFloat(1, bright, bright, bright);
    }

    /** In pixels, both the place and the part of the picture. */
    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, float u, float v, int color, int light, int overlay) {
        buffer.addVertex(pose, x / 16, y / 16, z / 16).setColor(color).setUv(u / SHEET, v / SHEET).setOverlay(overlay).setLight(light).setNormal(0, 1, 0);
    }

    /** The same fire as in the brazier, all around its head. */
    private static void flames(Soul soul, Mount mount, float strength, float age, PoseStack poseStack, MultiBufferSource buffers) {
        Vector3f up = poseStack.last().transformNormal(mount.level().transform(new Vector3f(0, 1, 0)), new Vector3f());
        int flame = Light.fadeAlpha(soul.flame(), strength), core = Light.fadeAlpha(soul.core(), strength);
        VertexConsumer buffer = PylonRenderer.flames(buffers);
        for (int side = 0; side < 4; side++) {
            poseStack.pushPose();
            poseStack.translate(0.5F, 0.5F, 0.5F);
            poseStack.mulPose(mount.level().rotateY(side * Mth.HALF_PI));
            PylonRenderer.sheet(buffer, poseStack.last(), up, age, side, -5.7F, -5.8F, 0.95F, flame, core);
            poseStack.popPose();
        }
    }

    /** Pale as long as nobody is there, and in the color of the blaze after that. */
    private static void lens(@Nullable Soul soul, Mount mount, float lit, float age, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.mulPose(mount.turn());
        poseStack.translate(0, (LENS_HEIGHT - 8) / 16, 0);
        int color = FastColor.ARGB32.opaque(soul == null ? PALE : Light.mix(PALE, soul.flame(), lit * 0.8F)), glow = LightTexture.pack(Math.max(LightTexture.block(light), (int) (15 * lit)), LightTexture.sky(light));
        if (soul != null) Light.glow(poseStack, buffers, Vec3.ZERO, 0.95F * lit * (1 + 0.04F * Mth.sin(age * 0.21F)), soul.flame(), 0.75F * lit);
        VertexConsumer buffer = buffers.getBuffer(LENS);
        PoseStack.Pose pose = poseStack.last();
        float half = LENS_SIZE / 16, edge = 10 / 16F;
        for (int axis = 0; axis < 3; axis++) {
            for (int side = -1; side <= 1; side += 2) {
                for (int i = 0; i < 4; i++) {
                    float a = i == 1 || i == 2 ? half : -half, b = i > 1 ? half : -half, c = side * half;
                    buffer.addVertex(pose, axis == 0 ? c : a, axis == 1 ? c : b, axis == 2 ? c : axis == 0 ? a : b).setColor(color).setUv(a > 0 ? edge : 0, b > 0 ? 0 : edge).setOverlay(overlay).setLight(glow)
                            .setNormal(pose, axis == 0 ? side : 0, axis == 1 ? side : 0, axis == 2 ? side : 0);
                }
            }
        }
        poseStack.popPose();
    }

    @Override
    public int getViewDistance() {
        return FAR;
    }

    /** It reaches down to the pylon and up to the end of the nozzle. */
    @Override
    public AABB getRenderBoundingBox(PrismEntity prism) {
        AABB box = prism.mount().box(new AABB(-0.1, -1, -0.1, 1.1, 2.1, 1.1)).move(prism.getBlockPos());
        Pylon pylon = prism.pylon();
        return pylon == null || !pylon.isGuest() || pylon.power() == null || !pylon.ascent().isAway() ? box : box.minmax(pylon.power().extent().move(pylon.pos()));
    }
}
