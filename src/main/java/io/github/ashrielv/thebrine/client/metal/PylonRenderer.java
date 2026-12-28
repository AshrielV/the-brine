package io.github.ashrielv.thebrine.client.metal;

import com.google.common.collect.MapMaker;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.metal.MetalBlaze;
import io.github.ashrielv.thebrine.pet.BlazePylon;
import io.github.ashrielv.thebrine.pet.Soul;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Optional;

/** What moves on a pylon: the two halves of its cage, and the blaze between them. The brazier itself is an ordinary block. */
public final class PylonRenderer implements BlockEntityRenderer<BlazePylon.Cell> {
    private static final ModelResourceLocation LEFT = ModelResourceLocation.standalone(TheBrine.id("block/blaze_pylon_cage_left")), RIGHT = ModelResourceLocation.standalone(TheBrine.id("block/blaze_pylon_cage_right"));
    private static final ResourceLocation ORDINARY = ResourceLocation.withDefaultNamespace("textures/entity/blaze.png");
    private static final RenderType FLAMES = RenderType.entityTranslucentEmissive(TheBrine.id("textures/entity/pylon_flames.png")), EMBERS = RenderType.entityTranslucentEmissive(TheBrine.id("textures/entity/pylon_embers.png"));
    /** How far the halves lean outwards when it is open, in degrees, and the height of their hinges, in pixels. */
    private static final float OPEN = 34, HINGE = 3;
    private static final int RODS = 4, FRAMES = 16;

    /** Who is in there, as somebody to look at. They are not in the world. */
    private static final Map<Soul, Optional<Blaze>> FACES = new MapMaker().weakKeys().makeMap();
    @Nullable
    private static Level level;
    /** The one that draws the blocks, which the items use as well. There is a new one whenever resources are loaded. */
    @Nullable
    private static PylonRenderer current;

    private final Pose pose = new Pose(RODS, -1);
    private final MetalModel<?> ordinary;
    private final Headgear headgear;

    public PylonRenderer(EntityModelSet models, Headgear headgear) {
        this.ordinary = MetalModel.plain(models.bakeLayer(MetalModel.LAYER), RODS);
        this.headgear = headgear;
        current = this;
    }

    static void registerModels(ModelEvent.RegisterAdditional event) {
        event.register(LEFT);
        event.register(RIGHT);
    }

    static void forgetAll() {
        FACES.clear();
        level = null;
    }

    @Nullable
    private static Blaze face(Soul soul) {
        Level now = Minecraft.getInstance().level;
        if (now == null) return null;
        if (level != now) FACES.clear();
        level = now;
        return FACES.computeIfAbsent(soul, one -> Optional.ofNullable(one.create(now))).orElse(null);
    }

    @Override
    public void render(BlazePylon.Cell cell, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        Direction front = cell.getBlockState().getValue(BlazePylon.FACING);
        float open = swing(cell.sinceOpened(partialTick)) + wobble(cell.sinceLeft(partialTick));
        poseStack.pushPose();
        poseStack.translate(0.5F, 0, 0.5F);
        poseStack.mulPose(Axis.YP.rotationDegrees(180 - front.toYRot()));
        poseStack.translate(-0.5F, 0, -0.5F);
        this.draw(cell.soul(), open, cell.yaw(partialTick), cell.pitch(partialTick), age(partialTick) + (cell.getBlockPos().hashCode() & 255), partialTick, poseStack, buffers, light, overlay);
        poseStack.popPose();
    }

    /** Its cage is wider than a block when it is open. */
    @Override
    public AABB getRenderBoundingBox(BlazePylon.Cell cell) {
        return new AABB(cell.getBlockPos()).inflate(0.6, 0.5, 0.6);
    }

    /** Does not need any ticks, so it also works where there are none. */
    private static float age(float partialTick) {
        Level now = Minecraft.getInstance().level;
        return now == null ? 0 : now.getGameTime() % 72000 + partialTick;
    }

    /** From 0 for shut to 1 for open. It snaps open, too far at first, and swings until it has come to rest. */
    private static float swing(float ticks) {
        return ticks >= BlazePylon.Cell.OPENING ? 1 : 1 - (float) Math.exp(-ticks * 0.24F) * Mth.cos(ticks * 0.62F);
    }

    /** Somebody has pushed past it. */
    private static float wobble(float ticks) {
        return ticks >= BlazePylon.Cell.OPENING ? 0 : (float) Math.exp(-ticks * 0.2F) * Mth.sin(ticks * 0.8F) * 0.32F;
    }

    /** From 1 to 0. Both halves clap together, bounce off each other, and stay shut. */
    private static float clap(float ticks) {
        if (ticks < 4) return 1 - ticks * ticks / 16;
        return ticks < 8 ? 0.16F * Mth.sin((ticks - 4) / 4 * Mth.PI) : ticks < 11 ? 0.05F * Mth.sin((ticks - 8) / 3 * Mth.PI) : 0;
    }

    /** In a block, with its front in the north. */
    private void draw(@Nullable Soul soul, float open, float yaw, float pitch, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        half(LEFT, 0, open, poseStack, buffers, light, overlay);
        half(RIGHT, 1, open, poseStack, buffers, light, overlay);
        Blaze blaze = soul == null ? null : face(soul);
        if (blaze == null) return;
        poseStack.pushPose();
        poseStack.translate(0.5F, 0, 0.5F);
        this.arrange(Mth.clamp(open, 0, 1), yaw, pitch, age);
        poseStack.scale(-1, -1, 1);
        this.blaze(blaze, age, partialTick, poseStack, buffers, light);
        poseStack.popPose();
        flames(soul, age, poseStack, buffers);
    }

    private static void half(ModelResourceLocation model, int side, float open, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        Minecraft minecraft = Minecraft.getInstance();
        poseStack.pushPose();
        poseStack.translate(side, HINGE / 16, 0);
        poseStack.mulPose(Axis.ZP.rotationDegrees(side == 0 ? open * OPEN : -open * OPEN));
        poseStack.translate(-side, -HINGE / 16, 0);
        minecraft.getBlockRenderer().getModelRenderer().renderModel(poseStack.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()), null, minecraft.getModelManager().getModel(model), 1, 1, 1, light, overlay, ModelData.EMPTY, RenderType.cutout());
        poseStack.popPose();
    }

    /** Only its head and a few of its rods fit in there. They keep closer to it while the cage is shut. In pixels, from the middle of the ground. */
    private void arrange(float open, float yaw, float pitch, float age) {
        this.pose.reset();
        this.pose.head().at(0, -10.2F + Mth.sin(age * 0.09F) * 0.35F, 0).turn.rotationYXZ(yaw * Mth.DEG_TO_RAD, pitch * Mth.DEG_TO_RAD + Mth.sin(age * 0.05F) * 0.03F, 0);
        for (int i = 0; i < RODS; i++) {
            float around = i * Mth.HALF_PI + age * 0.055F, out = Mth.lerp(open, 6.5F, 7.6F);
            Pose.Part rod = this.pose.rod(i).at(Mth.cos(around) * out, -12.4F + Mth.cos(i * 1.7F + age * 0.11F) * 0.6F, Mth.sin(around) * out);
            rod.size = 0.6F;
        }
    }

    @SuppressWarnings("unchecked")
    private void blaze(Blaze blaze, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        blaze.tickCount = (int) age;
        if (Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(blaze) instanceof MetalRenderer<?> renderer) {
            ((MetalRenderer<MetalBlaze>) renderer).caged((MetalBlaze) blaze, this.pose, age, partialTick, poseStack, buffers, light);
            return;
        }
        int lit = lit(light);
        this.ordinary.take(this.pose);
        this.ordinary.draw(poseStack, buffers.getBuffer(RenderType.entityCutoutNoCull(ORDINARY)), lit, OverlayTexture.NO_OVERLAY, -1, MetalModel.Pass.NORMAL);
        if (Rainbow.isOn(blaze)) this.ordinary.draw(poseStack, buffers.getBuffer(Rainbow.of(blaze)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, Rainbow.color(blaze, partialTick, 1), MetalModel.Pass.RAINBOW);
        poseStack.pushPose();
        Headgear.seat(poseStack, this.pose.head());
        this.headgear.render(blaze, poseStack, buffers, lit, partialTick, age);
        poseStack.popPose();
    }

    /** What a blaze looks like in this light: it is as bright as fire. */
    static int lit(int light) {
        return LightTexture.pack(15, LightTexture.sky(light));
    }

    /** Fire in its color comes up all around it from glowing coals, lower in front of its face. */
    private static void flames(Soul soul, float age, PoseStack poseStack, MultiBufferSource buffers) {
        int flame = FastColor.ARGB32.opaque(soul.flame()), core = FastColor.ARGB32.opaque(soul.core());
        VertexConsumer embers = buffers.getBuffer(EMBERS);
        PoseStack.Pose ground = poseStack.last();
        int glow = FastColor.ARGB32.color((int) (205 + 50 * Mth.sin(age * 0.13F)), flame);
        float near = 3 / 16F, far = 13 / 16F, top = 4.05F / 16, end = 10 / 16F;
        vertex(embers, ground, near, top, near, 0, 0, glow);
        vertex(embers, ground, near, top, far, 0, end, glow);
        vertex(embers, ground, far, top, far, end, end, glow);
        vertex(embers, ground, far, top, near, end, 0, glow);
        VertexConsumer buffer = buffers.getBuffer(FLAMES);
        for (int side = 0; side < 4; side++) {
            int frame = (int) (age * 0.5F + side * 5) % FRAMES, kind = side == 0 ? 2 : 0;
            poseStack.pushPose();
            poseStack.translate(0.5F, 0, 0.5F);
            poseStack.mulPose(Axis.YP.rotationDegrees(side * 90));
            sheet(buffer, poseStack.last(), frame, kind, -4.5F, flame);
            sheet(buffer, poseStack.last(), frame, kind + 1, -4.6F, core);
            poseStack.popPose();
        }
    }

    /** @param kind the column of the texture: tall flames, the hot part of them, and the same for low ones */
    private static void sheet(VertexConsumer buffer, PoseStack.Pose pose, int frame, int kind, float z, int color) {
        float u = kind * 0.25F, right = u + 10 / 64F, top = frame / (float) FRAMES, bottom = (frame + 1F) / FRAMES;
        float side = 5 / 16F, low = 4 / 16F, high = 1;
        vertex(buffer, pose, side, low, z / 16, u, bottom, color);
        vertex(buffer, pose, -side, low, z / 16, right, bottom, color);
        vertex(buffer, pose, -side, high, z / 16, right, top, color);
        vertex(buffer, pose, side, high, z / 16, u, top, color);
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, float u, float v, int color) {
        buffer.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }

    /** In somebody's hand, in a slot or on the ground: shut if there is somebody in it, and open if there is not. */
    static final class Carried extends BlockEntityWithoutLevelRenderer {
        /** Ticks since the cage in each hand of the player has shut. */
        private static final int[] SINCE = {100, 100};
        private static final boolean[] EMPTY = new boolean[2];

        Carried() {
            super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        }

        static void tick(ClientTickEvent.Post event) {
            LocalPlayer player = Minecraft.getInstance().player;
            for (InteractionHand hand : InteractionHand.values()) {
                int i = hand.ordinal();
                ItemStack stack = player == null ? ItemStack.EMPTY : player.getItemInHand(hand);
                boolean pylon = stack.is(Content.BLAZE_PYLON_ITEM.get()), full = pylon && stack.has(Content.SOUL.get());
                if (full && EMPTY[i]) SINCE[i] = 0;
                else if (SINCE[i] < 100) SINCE[i]++;
                EMPTY[i] = pylon && !full;
            }
        }

        @Override
        public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
            Minecraft minecraft = Minecraft.getInstance();
            minecraft.getBlockRenderer().renderSingleBlock(Content.BLAZE_PYLON.get().defaultBlockState(), poseStack, buffers, light, overlay);
            if (current == null) return;
            Soul soul = stack.get(Content.SOUL.get());
            float partialTick = minecraft.getTimer().getGameTimeDeltaPartialTick(true), open = soul == null ? 1 : 0;
            LocalPlayer player = minecraft.player;
            if (soul != null && context.firstPerson() && player != null) for (InteractionHand hand : InteractionHand.values()) if (player.getItemInHand(hand) == stack) open = clap(SINCE[hand.ordinal()] + partialTick);
            current.draw(soul, open, 0, 0, age(partialTick), partialTick, poseStack, buffers, light, overlay);
        }
    }
}
