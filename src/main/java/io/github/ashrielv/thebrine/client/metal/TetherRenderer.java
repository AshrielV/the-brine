package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.client.FlickerModel;
import io.github.ashrielv.thebrine.compat.tether.BlazeTether;
import io.github.ashrielv.thebrine.compat.tether.HolderEntity;
import io.github.ashrielv.thebrine.compat.tether.SeekerEntity;
import io.github.ashrielv.thebrine.compat.tether.TetherLink;
import io.github.ashrielv.thebrine.pet.Mount;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** The Flicker in a tether: its head in the cage, and its rods, which stand close around that, or as far out as the teeth of a cogwheel, and turn like those. And whatever flows through the cage. */
public final class TetherRenderer implements BlockEntityRenderer<HolderEntity> {
    private static final RenderType FLICKER = RenderType.entityCutoutNoCull(TheBrine.id("textures/entity/flicker/flicker.png")), EMBERS = RenderType.eyes(TheBrine.id("textures/entity/flicker/flicker_glow.png"));
    private static final RenderType STEEL = RenderType.entityCutout(TheBrine.id("textures/block/blaze_tether.png")), ZINC = RenderType.entityCutout(TheBrine.id("textures/block/blaze_seeker.png"));
    private static final float SHEET = 64;
    private static final int RODS = 8, KINDS = 4;
    /** A rod is as large as that of a Flicker. Its head is smaller than usual, or it would not fit in there. */
    private static final float ROD = 0.875F, HEAD = 0.74F;
    /** How far the rods are from the middle while they stand around the cage and while they are teeth, and where their upper end is, in pixels. */
    private static final float CLOSE = 6, WIDE = 8, TOP = 11.5F;
    /** Where the fluid comes from and goes to. It is as wide as the pipes at both ends, but it has to get around a head if there is one, so it fills the cage there. */
    private static final float LOW = 3.9F, HIGH = 12.1F, PIPE = 2.5F;
    private static final float[] STRAIGHT = {LOW, HIGH}, AROUND = {LOW, 4.6F, 11.4F, HIGH}, NARROW = {PIPE}, WIDER = {PIPE, 4.85F, PIPE};
    /** At least as bright as a free one. */
    private static final int OWN_LIGHT = 11, FAR = 128;

    private final ModelPart head;
    private final ModelPart[] rods = new ModelPart[KINDS];

    TetherRenderer(EntityModelSet models) {
        ModelPart root = models.bakeLayer(FlickerModel.LAYER);
        this.head = root.getChild("head");
        this.head.setPos(0, 0, 0);
        for (int i = 0; i < KINDS; i++) this.rods[i] = root.getChild("rod" + i);
    }

    @Override
    public void render(HolderEntity tether, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        if (tether.getLevel() == null || !(tether.getBlockState().getBlock() instanceof BlazeTether)) return;
        BlockPos pos = tether.getBlockPos();
        Mount mount = tether.mount();
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.mulPose(mount.turn());
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        boolean[] held = new boolean[4];
        for (Direction side : Direction.Plane.HORIZONTAL) {
            boolean hangs = PrismRenderer.hangs(tether.getLevel(), pos, mount.way(side));
            held[side.get2DDataValue()] = hangs || isLink(tether.getLevel().getBlockState(pos.relative(mount.way(side))), mount.way(side));
            if (hangs) bracket(side, poseStack, buffers.getBuffer(tether instanceof SeekerEntity ? ZINC : STEEL), light, overlay);
        }
        boolean full = tether.soul() != null;
        float front = tether.front(partialTick), tail = tether.tail(partialTick);
        boolean wet = front > tail && !tether.flow().isEmpty();
        if (full) {
            // Seen from the other end, a cogwheel turns the other way round.
            float turn = KineticBlockEntityRenderer.getAngleForBe(tether, pos, mount.top().getAxis()) * mount.top().getAxisDirection().getStep();
            this.draw(tether.reach(partialTick), turn, tether.yaw(partialTick), tether.pitch(partialTick), PylonRenderer.age(pos, partialTick), held, wet, poseStack, buffers, light);
        }
        // One would not see the head through it if that came later.
        if (wet) {
            boolean rising = tether.isRising();
            Liquid.stream(tether.flow(), pos, full ? AROUND : STRAIGHT, full ? WIDER : NARROW, Mth.lerp(rising ? tail : 1 - front, LOW, HIGH), Mth.lerp(rising ? front : 1 - tail, LOW, HIGH), rising, poseStack, buffers);
        }
        poseStack.popPose();
    }

    /**
     * The origin is the corner of the block.
     *
     * @param reach how far the rods are out, from 0 to 1
     * @param turn  where the teeth of a cogwheel would be, in radians
     * @param held  on which sides there is something in their way
     * @param wet   whether there is a fluid around the head
     */
    private void draw(float reach, float turn, float yaw, float pitch, float age, boolean[] held, boolean wet, PoseStack poseStack, MultiBufferSource buffers, int light) {
        light = LightTexture.pack(Math.max(LightTexture.block(light), OWN_LIGHT), LightTexture.sky(light));
        int glow = Light.fade(0xFFFFFF, 0.55F + 0.12F * Mth.sin(age * 0.13F) + 0.08F * Mth.sin(age * 0.37F));
        for (int layer = 0; layer < 2; layer++) {
            VertexConsumer buffer = layer == 0 ? buffers.getBuffer(FLICKER) : Overwater.of(buffers).getBuffer(EMBERS);
            int color = layer == 0 ? -1 : glow;
            poseStack.pushPose();
            poseStack.translate(0.5F, 0.5F + 0.01F * Mth.sin(age * 0.11F), 0.5F);
            poseStack.mulPose(Axis.YP.rotationDegrees(180 - yaw));
            poseStack.scale(-HEAD, -HEAD, HEAD);
            this.head.xRot = pitch * Mth.DEG_TO_RAD;
            // The glow of a wet one shines through that, so it cannot wait until later.
            this.head.render(poseStack, layer == 1 && wet ? buffers.getBuffer(EMBERS) : buffer, light, OverlayTexture.NO_OVERLAY, color);
            poseStack.popPose();
            this.rods(Mth.sin(reach * Mth.HALF_PI), turn, age, held, poseStack, buffer, light, color);
        }
    }

    private void rods(float out, float turn, float age, boolean[] held, PoseStack poseStack, VertexConsumer buffer, int light, int color) {
        float gap = Mth.TWO_PI / RODS;
        // All of them are the same, so none has to go further than half of the way to the next one before it is a tooth.
        int steps = Mth.floor(turn / gap);
        float rest = turn - (steps + 0.5F) * gap;
        for (int i = 0; i < RODS; i++) {
            float place = (i + 0.5F) * gap, angle = place + rest * out, side = Math.round(place / Mth.HALF_PI - 1.0E-3F) * Mth.HALF_PI;
            // While they are close they stand in a square.
            float far = Mth.lerp(out, CLOSE / Mth.cos(place - side), WIDE), x = Mth.cos(angle) * far, z = -Mth.sin(angle) * far;
            // Whatever hangs there stays where it is, and they slip through behind it.
            if (held[Direction.EAST.get2DDataValue()]) x = Math.min(x, CLOSE);
            if (held[Direction.WEST.get2DDataValue()]) x = Math.max(x, -CLOSE);
            if (held[Direction.SOUTH.get2DDataValue()]) z = Math.min(z, CLOSE);
            if (held[Direction.NORTH.get2DDataValue()]) z = Math.max(z, -CLOSE);
            poseStack.pushPose();
            poseStack.translate(0.5F + x / 16, (TOP + (1 - out) * 0.3F * Mth.sin(age * 0.09F + i * 2.4F)) / 16, 0.5F + z / 16);
            poseStack.mulPose(Axis.YP.rotation(Mth.lerp(out, side, angle)));
            poseStack.scale(-ROD, -ROD, ROD);
            this.rods[Math.floorMod(i - steps, KINDS)].render(poseStack, buffer, light, OverlayTexture.NO_OVERLAY, color);
            poseStack.popPose();
        }
    }

    /** A link of a seeker is wide enough to do without a plate. */
    private static boolean isLink(BlockState state, Direction out) {
        return state.getBlock() instanceof TetherLink && state.getValue(TetherLink.FACING) == out;
    }

    /** There is only the cage behind whatever hangs on a side of it. So this plate goes from one end to the other. */
    private static void bracket(Direction side, PoseStack poseStack, VertexConsumer buffer, int light, int overlay) {
        PoseStack.Pose pose = poseStack.last();
        int ox = side.getStepX(), oz = side.getStepZ();
        for (int face = 0; face < 4; face++) {
            // From outside, from inside, and both edges.
            Direction way = face == 0 ? side : face == 1 ? side.getOpposite() : face == 2 ? side.getClockWise() : side.getCounterClockWise();
            float bright = way.getAxis() == Direction.Axis.Z ? 0.8F : 0.6F, half = face < 2 ? 4 : 0.5F, u = face < 2 ? 0 : face == 2 ? 7 : 0;
            float mx = face < 2 ? 8 + ox * (face == 0 ? 8 : 7) : 8 + ox * 7.5F + way.getStepX() * 4, mz = face < 2 ? 8 + oz * (face == 0 ? 8 : 7) : 8 + oz * 7.5F + way.getStepZ() * 4;
            int color = FastColor.ARGB32.colorFromFloat(1, bright, bright, bright);
            for (int i = 0; i < 4; i++) {
                boolean low = i == 1 || i == 2;
                float along = i < 2 ? -half : half;
                buffer.addVertex(pose, (mx + way.getStepZ() * along) / 16, (low ? 2 : 14) / 16F, (mz - way.getStepX() * along) / 16).setColor(color).setUv((u + half + along) / SHEET, (low ? 46 : 34) / SHEET).setOverlay(overlay).setLight(light).setNormal(0, 1, 0);
            }
        }
    }

    @Override
    public int getViewDistance() {
        return FAR;
    }

    @Override
    public AABB getRenderBoundingBox(HolderEntity tether) {
        return new AABB(tether.getBlockPos()).inflate(0.25);
    }

    /** The same in somebody's hand. */
    static final class Carried extends BlockEntityWithoutLevelRenderer {
        private static final boolean[] FREE = new boolean[4];
        private final TetherRenderer renderer;

        Carried() {
            super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
            this.renderer = new TetherRenderer(Minecraft.getInstance().getEntityModels());
        }

        @Override
        public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
            Minecraft minecraft = Minecraft.getInstance();
            minecraft.getBlockRenderer().renderSingleBlock(((BlockItem) stack.getItem()).getBlock().defaultBlockState(), poseStack, buffers, light, overlay);
            if (stack.has(Content.SOUL.get())) this.renderer.draw(0, 0, 0, 0, PylonRenderer.age(BlockPos.ZERO, minecraft.getTimer().getGameTimeDeltaPartialTick(true)), FREE, false, poseStack, buffers, light);
        }
    }
}
