package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.client.kindle.SparklingRenderer;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.deck.CageBlock;
import io.github.ashrielv.thebrine.deck.Captive;
import io.github.ashrielv.thebrine.kindle.Sparkling;
import io.github.ashrielv.thebrine.pet.Mount;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import io.github.ashrielv.thebrine.pet.Soul;

/** The rods around a foolglass, and the sparkling in it, which bobs up and down and never takes its eyes off whoever looks at it. */
final class GlassRenderer implements BlockEntityRenderer<BlockEntity> {
    private static final int RODS = 4;
    /** How far away from the middle the rods are, how far if there is something in their way, and how large they are. */
    private static final float WIDE = 8.1F, CLOSE = 6.4F, ROD = 0.8F;
    private static final float SPARKLING = 1.55F, MIDDLE = 8.2F;
    private static final int FLAME = 0xFFA632, CORE = 0xFFF0B0, BLUE_FLAME = 0x35C4E8, BLUE_CORE = 0xC4FBFF;

    private final FlickerParts flicker;
    private final SparklingRenderer.Model model;
    /** There is only one of each kind, as all of them look the same. */
    @Nullable
    private Sparkling sparkling, blue;

    GlassRenderer(EntityModelSet models) {
        this.flicker = new FlickerParts(models);
        this.model = new SparklingRenderer.Model(models.bakeLayer(SparklingRenderer.LAYER));
    }

    @Override
    public void render(BlockEntity glass, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        Level level = glass.getLevel();
        if (level == null || !(glass instanceof Captive.Holder holder) || !(glass.getBlockState().getBlock() instanceof CageBlock)) return;
        BlockPos pos = glass.getBlockPos();
        Mount mount = CageBlock.mount(glass.getBlockState());
        float age = PylonRenderer.age(pos, partialTick);
        boolean full = !holder.captive().isEmpty(), blue = Sparkling.isBlue(holder.captive().soul());
        boolean[] held = new boolean[4];
        for (Direction side : Direction.Plane.HORIZONTAL) held[side.get2DDataValue()] = !level.getBlockState(pos.relative(mount.way(side))).isAir();
        poseStack.pushPose();
        DeckClient.turn(mount, poseStack);
        this.rods(full, blue, age, held, poseStack, buffers, light);
        poseStack.popPose();
        if (!full) return;
        Vec3 middle = mount.place(new Vec3(0.5, MIDDLE / 16, 0.5));
        Vec3 way = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(SubLevels.outsideShown(level, pos, Vec3.atLowerCornerOf(pos).add(middle), partialTick));
        way = SubLevels.turnInside(level, pos, way);
        // In a picture of the world, such as a ponder scene, whoever looks at it is always in front of that.
        if (level != Minecraft.getInstance().level) way = new Vec3(-1, 0.9, -1);
        this.sparkling(level, blue, middle, (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90, Mth.clamp((float) -(Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG), -70, 70), age, poseStack, buffers);
    }

    private void rods(boolean lit, boolean blue, float age, boolean[] held, PoseStack poseStack, MultiBufferSource buffers, int light) {
        // Those around a soul sparkling go the other way round.
        float spin = age * (lit ? blue ? -0.07F : 0.07F : 0.02F);
        for (int i = 0; i < RODS; i++) {
            float angle = spin + i * Mth.HALF_PI, x = Mth.cos(angle) * WIDE, z = -Mth.sin(angle) * WIDE;
            // They slip through behind whatever is next to the glass.
            if (held[Direction.EAST.get2DDataValue()]) x = Math.min(x, CLOSE);
            if (held[Direction.WEST.get2DDataValue()]) x = Math.max(x, -CLOSE);
            if (held[Direction.SOUTH.get2DDataValue()]) z = Math.min(z, CLOSE);
            if (held[Direction.NORTH.get2DDataValue()]) z = Math.max(z, -CLOSE);
            poseStack.pushPose();
            poseStack.translate(0.5F + x / 16, (8.5F + (lit ? 0.8F : 0.3F) * Mth.sin(age * 0.09F + i * 1.7F)) / 16, 0.5F + z / 16);
            poseStack.mulPose(Axis.YP.rotation(angle));
            this.flicker.rod(i, ROD, lit, blue, age, poseStack, buffers, light);
            poseStack.popPose();
        }
    }

    private void sparkling(Level level, boolean blue, Vec3 at, float yaw, float pitch, float age, PoseStack poseStack, MultiBufferSource buffers) {
        if (this.sparkling == null || this.blue == null || this.sparkling.level() != level) {
            this.sparkling = new Sparkling(Content.SPARKLING.get(), level);
            this.blue = new Sparkling(Content.SOUL_SPARKLING.get(), level);
        }
        at = at.add(0, 0.055 * Mth.sin(age * 0.1F), 0);
        poseStack.pushPose();
        poseStack.translate(at.x, at.y, at.z);
        SparklingRenderer.draw(this.model, blue ? this.blue : this.sparkling, age, yaw, pitch, SPARKLING, poseStack, buffers);
        poseStack.popPose();
        Light.glow(poseStack, buffers, at, 1.25F + 0.06F * Mth.sin(age * 0.23F), blue ? BLUE_FLAME : FLAME, 0.7F);
        Light.glow(poseStack, buffers, at, 0.6F, blue ? BLUE_CORE : CORE, 0.6F);
    }

    void carry(@Nullable Soul soul, float age, PoseStack poseStack, MultiBufferSource buffers, int light) {
        boolean full = soul != null, blue = Sparkling.isBlue(soul);
        this.rods(full, blue, age, new boolean[4], poseStack, buffers, light);
        Level level = Minecraft.getInstance().level;
        if (full && level != null) this.sparkling(level, blue, new Vec3(0.5, MIDDLE / 16, 0.5), 0, 0, age, poseStack, buffers);
    }

    @Override
    public AABB getRenderBoundingBox(BlockEntity glass) {
        return new AABB(glass.getBlockPos()).inflate(0.3);
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}
