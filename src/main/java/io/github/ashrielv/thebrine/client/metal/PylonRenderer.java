package io.github.ashrielv.thebrine.client.metal;

import com.google.common.collect.MapMaker;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.compat.CreateMod;
import io.github.ashrielv.thebrine.compat.create.FilterSlot;
import io.github.ashrielv.thebrine.hood.BlazeHood;
import io.github.ashrielv.thebrine.metal.Bastion;
import io.github.ashrielv.thebrine.metal.Mason;
import io.github.ashrielv.thebrine.metal.MetalBlaze;
import io.github.ashrielv.thebrine.metal.PrismPower;
import io.github.ashrielv.thebrine.metal.ZincBeam;
import io.github.ashrielv.thebrine.pet.BlazePylon;
import io.github.ashrielv.thebrine.pet.LitPylon;
import io.github.ashrielv.thebrine.pet.Mount;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.pet.PylonJob;
import io.github.ashrielv.thebrine.pet.Soul;
import io.github.ashrielv.thebrine.prism.Ascent;
import io.github.ashrielv.thebrine.prism.BlazePrism;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;

/** What moves on a pylon: the two halves of its cage, and the blaze between them. The brazier itself is an ordinary block. */
public final class PylonRenderer implements BlockEntityRenderer<BlockEntity> {
    private static final ModelResourceLocation LEFT = ModelResourceLocation.standalone(TheBrine.id("block/blaze_pylon_cage_left")), RIGHT = ModelResourceLocation.standalone(TheBrine.id("block/blaze_pylon_cage_right"));
    /** What grows into holes near zinc blazes. It is only there with Create. */
    static final ModelResourceLocation COPYCAT = ModelResourceLocation.standalone(TheBrine.id("block/copycat_block"));
    private static final ResourceLocation ORDINARY = ResourceLocation.withDefaultNamespace("textures/entity/blaze.png");
    private static final RenderType EYES = RenderType.beaconBeam(TheBrine.id("textures/entity/pylon_eyes.png"), true), GLARE = RenderType.eyes(TheBrine.id("textures/entity/pylon_glare.png")), JETS = RenderType.entityTranslucentEmissive(TheBrine.id("textures/entity/pylon_jets.png"));
    private static final RenderType FLAMES = RenderType.entityTranslucentEmissive(TheBrine.id("textures/entity/pylon_flames.png")), EMBERS = RenderType.entityTranslucentEmissive(TheBrine.id("textures/entity/pylon_embers.png"));
    private static final RenderType CAMPFIRE = RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS);
    private static final ResourceLocation FIRE = ResourceLocation.withDefaultNamespace("block/campfire_fire"), SOUL_FIRE = ResourceLocation.withDefaultNamespace("block/soul_campfire_fire");
    /** How far the halves lean outwards when it is open, in degrees, and the height of their hinges, in pixels. */
    static final float OPEN = 34;
    private static final float HINGE = 3;
    private static final int RODS = 4, FRAMES = 16;
    /** The rings of fire: how many there are at a time, how long one takes, in how many pieces and pictures it is, and how far out it is, in pixels. */
    private static final int RINGS = 2, RING_TICKS = 24, PIECES = 8, JET_FRAMES = 8;
    private static final float RING = 7.25F;

    /** Who is in there, as somebody to look at. They are not in the world. */
    private static final Map<Soul, Optional<Blaze>> FACES = new MapMaker().weakKeys().makeMap();
    @Nullable
    private static Level level;
    /** The one that draws the blocks, which the items use as well. There is a new one whenever resources are loaded. */
    @Nullable
    private static PylonRenderer current;

    /** How much each half is larger than its half of the block, in blocks. It would flicker otherwise where it is in the same plane as the sides of what is next to it. Two that lean over each other from opposite directions are not in the same plane either. */
    private static final float SPARE = 0.01F, MORE = 0.014F;

    /** For everything that a blaze does outside of its cage. */
    private static final Later LATER = new Later();

    private final Pose pose = new Pose(RODS, -1), more = new Pose(RODS, -1);
    private final MetalModel<?> ordinary;
    private final Headgear headgear;

    public PylonRenderer(EntityModelSet models, Headgear headgear) {
        this.ordinary = MetalModel.plain(models.bakeLayer(MetalModel.LAYER), RODS);
        this.headgear = headgear;
        Records.forget();
        Overwater.forget();
        current = this;
    }

    static void registerModels(ModelEvent.RegisterAdditional event) {
        event.register(LEFT);
        event.register(RIGHT);
        HelmRenderer.registerModels(event);
        if (CreateMod.isLoaded()) event.register(COPYCAT);
    }

    static void forgetAll() {
        FACES.clear();
        Records.forget();
        level = null;
    }

    @Nullable
    static Blaze face(Soul soul) {
        Level now = Minecraft.getInstance().level;
        if (now == null) return null;
        if (level != now) FACES.clear();
        level = now;
        return FACES.computeIfAbsent(soul, one -> Optional.ofNullable(one.create(now))).orElse(null);
    }

    @Override
    public void render(BlockEntity entity, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        if (!(entity instanceof Pylon.Holder holder)) return;
        Pylon pylon = holder.pylon();
        PylonJob job = pylon.job();
        BlockPos pos = entity.getBlockPos();
        Mount mount = pylon.mount();
        float open = open(pylon, partialTick), age = age(pos, partialTick), spin = age * Pylon.SPIN + pylon.ascent().drift(partialTick);
        Ascent ascent = pylon.ascent();
        BlockPos chamber = entity.getLevel() == null ? null : BlazePrism.on(entity.getLevel(), pos, entity.getBlockState());
        boolean hood = entity.getLevel() != null && BlazeHood.on(entity.getLevel(), pos, entity.getBlockState()) != null, cased = chamber != null && entity.getLevel().getBlockState(chamber).getValue(BlazePrism.CASED);
        Way way = hood ? Way.HOOD : cased ? Way.CASED : Way.FREE;
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.mulPose(mount.turn());
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        this.plugged = pylon.isPlugged();
        this.draw(pylon.soul(), job, hood ? null : pylon.shown(), ascent, mount, open, chamber != null || hood, way, pylon.yaw(partialTick), pylon.pitch(partialTick), pylon.fire(partialTick), pylon.fit(partialTick), age, spin, partialTick, poseStack, buffers, light, overlay);
        if (entity.getBlockState().getBlock() instanceof LitPylon lit) {
            boolean free = entity.getLevel() == null || !BlazePylon.isCovered(entity.getLevel(), pos, entity.getBlockState());
            burn(lit, mount, free ? Mth.clamp(open, 0, 1) : 0, age, poseStack, buffers);
        }
        poseStack.popPose();
        if (job != null) LATER.add(poseStack, buffers, (turned, to) -> PylonActs.light(job, mount, age, partialTick, turned, to, pos, light));
        PylonJob power = pylon.shown();
        if (!hood && power != null && ascent.isAway()) LATER.add(poseStack, buffers, (turned, to) -> PrismActs.light(power, mount, age, partialTick, turned, to));
        if (CreateMod.isLoaded()) FilterSlot.render(entity, partialTick, poseStack, buffers, light, overlay);
    }

    /** Where a blaze is on its way to, which decides how much one can see of it. */
    private enum Way {
        FREE,
        /** Up into a prism that is cased. All of it is out of sight then, and so are the rods that would circle around it. */
        CASED,
        /** Into a hood, and there it gets smaller until it is gone. */
        HOOD,
        /** Out of a pipe into a prism. */
        PIPE,
        /** The same into one that is cased. */
        CASED_PIPE;

        private boolean isCased() {
            return this == CASED || this == CASED_PIPE;
        }

        /** How large something is there, that far above the floor of the pylon, in pixels. */
        private float size(float height) {
            float shrunk = this == HOOD ? 1 - Ease.smooth(height, 14, 25) : 1;
            if (this == PIPE || this == CASED_PIPE) shrunk = Ease.smooth(height, 13, 22);
            // Those that have left through the nozzle, such as an anchor, are far away from the casing.
            if (this.isCased()) shrunk = Math.max(Math.min(shrunk, 1 - Ease.smooth(height, 20, 28)), Ease.smooth(height, 58, 74));
            return shrunk;
        }

        private void squeeze(Pose pose) {
            if (this == FREE) return;
            for (Pose.Part part : pose.parts) {
                float size = this.size(-part.at.y);
                // Nothing circles around a casing, not even around its foot.
                if (this.isCased() && -part.at.y < 58 && Math.max(Math.abs(part.at.x), Math.abs(part.at.z)) > 7) size = Math.min(size, 1 - Ease.smooth(-part.at.y, 9, 15));
                part.size *= size;
                if (this != CASED) part.at.mul(Mth.lerp(size, 0.4F, 1), 1, Mth.lerp(size, 0.4F, 1));
            }
        }
    }

    /** Whoever comes out of a pipe into this prism. */
    static void guest(Pylon pylon, boolean cased, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        Ascent ascent = pylon.ascent();
        Blaze blaze = pylon.soul() == null ? null : face(pylon.soul());
        if (blaze == null || !ascent.isAway() || current == null) return;
        Mount mount = pylon.mount();
        float age = age(pylon.pos(), partialTick), spin = age * Pylon.SPIN + ascent.drift(partialTick);
        poseStack.pushPose();
        // All of that is measured from where the pylon would be.
        poseStack.translate(mount.base().getStepX(), mount.base().getStepY(), mount.base().getStepZ());
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.mulPose(mount.turn());
        poseStack.translate(0, -0.5F, 0);
        current.arrange(mount, 1, pylon.yaw(partialTick), pylon.pitch(partialTick), age, spin);
        PylonJob power = pylon.shown();
        current.plugged = pylon.isPlugged();
        current.creature(blaze, null, power, ascent, mount, cased ? Way.CASED_PIPE : Way.PIPE, pylon.fire(partialTick), age, spin, partialTick, poseStack, buffers, light);
        poseStack.popPose();
        if (power != null) LATER.add(poseStack, buffers, (turned, to) -> PrismActs.light(power, mount, age, partialTick, turned, to));
        poseStack.popPose();
    }

    /** For the prism on top of it. */
    static void later(PoseStack poseStack, MultiBufferSource buffers, BiConsumer<PoseStack, MultiBufferSource> painter) {
        LATER.add(poseStack, buffers, painter);
    }

    static void last(PoseStack poseStack, MultiBufferSource buffers, BiConsumer<PoseStack, MultiBufferSource> painter) {
        LATER.addLast(poseStack, buffers, painter);
    }

    static MultiBufferSource solid(MultiBufferSource buffers) {
        return LATER.solid(buffers);
    }

    /** The game paints chests, signs and the like after all other blocks that move. */
    public static void renderLate(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) LATER.open(true);
        else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) LATER.paint();
    }

    /** Some of them reach far beyond the part of the world that they are in, and that may be out of sight. */
    @Override
    public boolean shouldRenderOffScreen(BlockEntity entity) {
        return true;
    }

    /** A field of force, whatever flies to a building site, and what comes out of a prism can be seen from further away than a blaze. */
    @Override
    public boolean shouldRender(BlockEntity entity, Vec3 camera) {
        double far = entity instanceof Pylon.Holder holder && (holder.pylon().job() instanceof Bastion || holder.pylon().job() instanceof Mason || holder.pylon().power() instanceof PrismPower && holder.pylon().ascent().isAway()) ? 160 : this.getViewDistance();
        return Vec3.atCenterOf(entity.getBlockPos()).closerThan(camera, far);
    }

    /** Its cage is wider than a block when it is open, and its blaze may reach out of it. */
    @Override
    public AABB getRenderBoundingBox(BlockEntity entity) {
        AABB box = new AABB(entity.getBlockPos()).inflate(0.6);
        if (!(entity instanceof Pylon.Holder holder)) return box;
        Pylon pylon = holder.pylon();
        if (pylon.job() != null) box = box.minmax(pylon.job().extent().move(entity.getBlockPos()));
        if (!pylon.ascent().isAway()) return box;
        return box.minmax((pylon.power() != null ? pylon.power().extent() : pylon.mount().box(new AABB(-1, 0, -1, 2, 3, 2))).move(entity.getBlockPos()));
    }

    static float age(BlockPos pos, float partialTick) {
        return age(partialTick) + (pos.hashCode() & 255);
    }

    /** Does not need any ticks, so it also works where there are none. */
    private static float age(float partialTick) {
        Level now = Minecraft.getInstance().level;
        return now == null ? 0 : now.getGameTime() % 72000 + partialTick;
    }

    /** From 0 for shut to 1 for open, and a bit more or less while it swings. */
    static float open(Pylon pylon, float partialTick) {
        float moved = pylon.sinceMoved(partialTick);
        return pylon.isOpen() ? swing(moved) : clap(moved);
    }

    /** From 0 for shut to 1 for open. It snaps open, too far at first, and swings until it has come to rest. */
    private static float swing(float ticks) {
        return ticks >= Pylon.SWING ? 1 : 1 - (float) Math.exp(-ticks * 0.24F) * Mth.cos(ticks * 0.62F);
    }

    /** From 1 to 0. Both halves clap together, bounce off each other, and stay shut. */
    private static float clap(float ticks) {
        if (ticks >= 11) return 0;
        if (ticks < 4) return 1 - ticks * ticks / 16;
        return ticks < 8 ? 0.16F * Mth.sin((ticks - 4) / 4 * Mth.PI) : ticks < 11 ? 0.05F * Mth.sin((ticks - 8) / 3 * Mth.PI) : 0;
    }

    /**
     * In a pylon that stands on the ground, with its front in the north.
     *
     * @param power what it does in a prism, and how far it has got on its way there
     * @param mount how that has been turned
     * @param prism whether there is one on top of it, or a hood
     * @param way   what that is
     * @param fire  from 0 to 1, how much of the fire of molten metal there is
     * @param fit   how long it has been bumping its head into the lid, see {@link Rattle}
     */
    private void draw(@Nullable Soul soul, @Nullable PylonJob job, @Nullable PylonJob power, @Nullable Ascent ascent, Mount mount, float open, boolean prism, Way way, float yaw, float pitch, float fire, float fit, float age, float spin, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        float dip = prism ? dip(open) : 0;
        half(LEFT, 0, mount, open, dip, fit, poseStack, buffers, light, overlay);
        half(RIGHT, 1, mount, open, dip, fit, poseStack, buffers, light, overlay);
        Blaze blaze = soul == null ? null : face(soul);
        if (blaze == null) return;
        poseStack.pushPose();
        poseStack.translate(0.5F, 0, 0.5F);
        this.arrange(mount, Mth.clamp(open, 0, 1), yaw, pitch, age, spin);
        Rattle.pose(this.pose, mount.top(), fit);
        this.creature(blaze, job, power, ascent, mount, way, fire, age, spin, partialTick, poseStack, buffers, light);
        if (fire > 0) this.eyes(soul, fire, age, poseStack, buffers);
        poseStack.popPose();
        // Fire is as bright as if it was lit from above, no matter which way it burns.
        Vector3f up = poseStack.last().transformNormal(mount.level().transform(new Vector3f(0, 1, 0)), new Vector3f());
        flames(soul, mount, up, fire, age, poseStack, buffers);
        // The sleeve is as wide as the first of them.
        if (fire > 0) jets(soul, mount, up, fire, ascent == null ? 1 : 1 + 0.07F * Ease.smooth(ascent.ticks(partialTick), Ascent.CAGE, Ascent.SLEEVE), age, poseStack, buffers);
    }

    /** Whoever is in there, wherever they are right now. After that, whatever comes next is upside down like they are. */
    /** Whether the one that is painted right now only feeds a combinerator. */
    private boolean plugged;

    private void creature(Blaze blaze, @Nullable PylonJob job, @Nullable PylonJob power, @Nullable Ascent ascent, Mount mount, Way way, float fire, float age, float spin, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        PylonActs.Scene scene = new PylonActs.Scene(this.pose, mount, age, partialTick, fire, spin);
        if (job != null) PylonActs.pose(job, scene);
        if (ascent != null && ascent.isAway()) {
            if (way != Way.HOOD && power instanceof PrismPower one && one.staysHome()) PrismTethers.climb(this.pose, ascent, spin, age, partialTick);
            else PrismActs.climb(this.pose, ascent, spin, age, partialTick);
            if (power != null) PrismActs.pose(power, scene);
        }
        way.squeeze(this.pose);
        // Its head only shows up in the last prism. In all others before that there is nothing but light.
        if (this.plugged) this.pose.head().size *= way == Way.PIPE || way == Way.CASED_PIPE ? 0 : 1 - Ease.smooth(-this.pose.head().at.y, 16, 23);
        poseStack.scale(-1, -1, 1);
        this.blaze(blaze, this.pose, age, partialTick, poseStack, buffers, light);
        if (power instanceof ZincBeam beam && ascent != null && ascent.isAway() && beam.more(partialTick) > 0) {
            PrismTethers.more(beam, scene, this.more);
            if (way.isCased()) way.squeeze(this.more);
            this.blaze(blaze, this.more, age, partialTick, poseStack, buffers, light);
        }
    }

    /** How far the cage gets out of the way of the lower edge of a prism while its halves swing past that, in pixels. */
    private static float dip(float open) {
        float angle = open * OPEN * Mth.DEG_TO_RAD, x = 8 * Mth.cos(angle) - 13 * Mth.sin(angle), y = HINGE + 8 * Mth.sin(angle) + 13 * Mth.cos(angle);
        return Math.max(y - 16, 0) * Ease.smooth(x, 0.4F, 2);
    }

    /** The color of its fire, but as strong as it gets, so that its eyes stand out from a face that is nearly the same. */
    private static int vivid(int color) {
        float red = FastColor.ARGB32.red(color), green = FastColor.ARGB32.green(color), blue = FastColor.ARGB32.blue(color), most = Math.max(red, Math.max(green, blue)), pale = Math.min(red, Math.min(green, blue)) / most;
        float more = pale >= 1 ? 1 : Math.min(1.6F + 0.3F / (1 - pale), 1 / (1 - pale));
        return FastColor.ARGB32.colorFromFloat(1, 1 - (1 - red / most) * more, 1 - (1 - green / most) * more, 1 - (1 - blue / most) * more);
    }

    /** Nothing but light in its eyes. */
    private void eyes(Soul soul, float fire, float age, PoseStack poseStack, MultiBufferSource buffers) {
        int color = vivid(soul.flame());
        this.ordinary.take(this.pose);
        this.ordinary.draw(poseStack, buffers.getBuffer(EYES), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, Light.fadeAlpha(color, fire), MetalModel.Pass.HEAD);
        this.ordinary.draw(poseStack, buffers.getBuffer(GLARE), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, Light.fade(color, fire * (0.8F + 0.2F * Mth.sin(age * 0.4F))), MetalModel.Pass.HEAD);
    }

    /** Rings of fire shoot out of the brazier around it, one after the other, and go out at the other end. They leave its face alone. If that looks out of the cage they are nowhere near it. */
    private static void jets(Soul soul, Mount mount, Vector3f up, float fire, float wider, float age, PoseStack poseStack, MultiBufferSource buffers) {
        VertexConsumer buffer = Overwater.of(buffers).getBuffer(JETS);
        float side = RING * (float) Math.tan(Math.PI / PIECES) / 16, high = 6 / 16F;
        for (int ring = 0; ring < RINGS; ring++) {
            float t = Mth.frac(age / RING_TICKS + ring / (float) RINGS), alpha = fire * Math.min(t * 8, 1) * (1 - Ease.smooth(t, 0.55F, 1)), y = 2.5F + 17 * Ease.out(t, 0, 1);
            if (alpha < 0.03F) continue;
            float before = mount.isOnWall() ? 0 : Math.min(Ease.smooth(y, 1, 4.5F), 1 - Ease.smooth(y, 11, 14));
            int frame = (int) (age * 0.6F + ring * 3) % JET_FRAMES;
            poseStack.pushPose();
            poseStack.translate(0.5F, y / 16, 0.5F);
            // Each of them is a little wider at the end.
            float wide = (0.92F + 0.12F * t) * wider;
            poseStack.scale(wide, 1, wide);
            for (int piece = 0; piece < PIECES; piece++) {
                // The first one is in front, with one more on each side of it.
                float there = alpha * (1 - before * (piece == 0 ? 1 : piece == 1 || piece == PIECES - 1 ? 0.75F : 0));
                for (int hot = 0; hot < 2; hot++) {
                    float u = piece / (float) PIECES, right = (piece + 1F) / PIECES, top = (frame * 2 + hot) / (2F * JET_FRAMES), bottom = top + 1 / (2F * JET_FRAMES), z = -(RING - hot * 0.08F) / 16;
                    int color = Light.fadeAlpha(hot == 0 ? soul.flame() : soul.core(), there);
                    vertex(buffer, poseStack.last(), up, side, 0, z, u, bottom, color);
                    vertex(buffer, poseStack.last(), up, -side, 0, z, right, bottom, color);
                    vertex(buffer, poseStack.last(), up, -side, high, z, right, top, color);
                    vertex(buffer, poseStack.last(), up, side, high, z, u, top, color);
                }
                poseStack.mulPose(Axis.YP.rotation(Mth.TWO_PI / PIECES));
            }
            poseStack.popPose();
        }
    }

    private static void half(ModelResourceLocation model, int side, Mount mount, float open, float dip, float fit, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        Minecraft minecraft = Minecraft.getInstance();
        poseStack.pushPose();
        float angle = open * OPEN + Rattle.gap(fit, side);
        poseStack.translate(side, (HINGE - dip) / 16, 0.5F);
        poseStack.mulPose(Axis.ZP.rotationDegrees(side == 0 ? angle : -angle));
        poseStack.mulPose(Axis.XP.rotationDegrees(Rattle.tilt(fit, side)));
        // From the middle of both halves and from the lower edge, so they still meet there.
        float spare = Direction.getNearest(mount.way(new Vec3(side == 0 ? -1 : 1, 0, 0))).getAxisDirection() == Direction.AxisDirection.POSITIVE ? MORE : SPARE, wide = 1 + 2 * spare;
        poseStack.translate(0.5F - side, 0, 0);
        poseStack.scale(wide, 1 + spare / (1 - HINGE / 16), wide);
        poseStack.translate(-0.5F, -HINGE / 16, -0.5F);
        minecraft.getBlockRenderer().getModelRenderer().renderModel(poseStack.last(), buffers.getBuffer(Light.CAGE), null, minecraft.getModelManager().getModel(model), 1, 1, 1, light, overlay, ModelData.EMPTY, RenderType.cutout());
        poseStack.popPose();
    }

    /** Only its head and a few of its rods fit in there. They keep closer to it while the cage is shut. In pixels, from the middle of the ground. */
    private void arrange(Mount mount, float open, float yaw, float pitch, float age, float spin) {
        this.pose.reset();
        this.pose.head().at(0, -10.2F + Mth.sin(age * 0.09F) * 0.35F, 0).turn.set(mount.upright()).rotateYXZ(yaw * Mth.DEG_TO_RAD, pitch * Mth.DEG_TO_RAD + Mth.sin(age * 0.05F) * 0.03F, 0);
        for (int i = 0; i < RODS; i++) {
            float around = i * Mth.HALF_PI + spin, out = Mth.lerp(open, 6.5F, 7.6F);
            Pose.Part rod = this.pose.rod(i).at(Mth.cos(around) * out, -12.4F + Mth.cos(i * 1.7F + age * 0.11F) * 0.6F, Mth.sin(around) * out);
            rod.size = 0.6F;
        }
    }

    @SuppressWarnings("unchecked")
    private void blaze(Blaze blaze, Pose pose, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        blaze.tickCount = (int) age;
        if (Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(blaze) instanceof MetalRenderer<?> renderer) {
            ((MetalRenderer<MetalBlaze>) renderer).caged((MetalBlaze) blaze, pose, age, partialTick, poseStack, buffers, light);
            return;
        }
        int lit = lit(light);
        this.ordinary.take(pose);
        this.ordinary.draw(poseStack, buffers.getBuffer(RenderType.entityCutoutNoCull(ORDINARY)), lit, OverlayTexture.NO_OVERLAY, -1, MetalModel.Pass.NORMAL);
        if (Rainbow.isOn(blaze)) this.ordinary.draw(poseStack, buffers.getBuffer(Rainbow.of(blaze)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, Rainbow.color(blaze, partialTick, 1), MetalModel.Pass.RAINBOW);
        poseStack.pushPose();
        Headgear.seat(poseStack, pose.head());
        this.headgear.render(blaze, poseStack, buffers, lit, partialTick, age);
        poseStack.popPose();
    }

    /** What a blaze looks like in this light: it is as bright as fire. */
    static int lit(int light) {
        return LightTexture.pack(15, LightTexture.sky(light));
    }

    /** Fire in its color comes up all around it from glowing coals, lower in front of its face. It burns upwards no matter where the coals are. */
    private static void flames(Soul soul, Mount mount, Vector3f up, float fire, float age, PoseStack poseStack, MultiBufferSource buffers) {
        int flame = FastColor.ARGB32.opaque(soul.flame()), core = FastColor.ARGB32.opaque(soul.core());
        coals(flame, up, age, poseStack, buffers);
        VertexConsumer buffer = Overwater.of(buffers).getBuffer(FLAMES);
        // As much room as there is for it, from the middle of the block.
        float low = mount.top() == Direction.UP ? -4 : -6.5F, stretch = 1 + fire * (mount.top() == Direction.UP ? 0.3F : mount.isOnWall() ? 0.1F : 0);
        for (int side = 0; side < 4; side++) {
            poseStack.pushPose();
            // On a wall the head is further away from the coals than from the sides.
            poseStack.translate(0.5F, mount.isOnWall() ? 10.2F / 16 : 0.5F, 0.5F);
            poseStack.mulPose(mount.level().rotateY(side * Mth.HALF_PI));
            sheet(buffer, poseStack.last(), up, age, side, -4.5F, low, stretch, flame, core);
            poseStack.popPose();
        }
    }

    /** What the fire burns on. */
    private static void coals(int flame, Vector3f up, float age, PoseStack poseStack, MultiBufferSource buffers) {
        VertexConsumer embers = Overwater.of(buffers).getBuffer(EMBERS);
        PoseStack.Pose ground = poseStack.last();
        int glow = FastColor.ARGB32.color((int) (205 + 50 * Mth.sin(age * 0.13F)), flame);
        float near = 3 / 16F, far = 13 / 16F, top = 4.05F / 16, end = 10 / 16F;
        vertex(embers, ground, up, near, top, near, 0, 0, glow);
        vertex(embers, ground, up, near, top, far, 0, end, glow);
        vertex(embers, ground, up, far, top, far, end, end, glow);
        vertex(embers, ground, up, far, top, near, end, 0, glow);
    }

    /**
     * The fire in an empty one is that of a campfire, which Create also uses in its burners.
     *
     * @param open from 0 to 1, how far it may reach out of the block. The cage cuts it off otherwise.
     */
    private static void burn(LitPylon lit, Mount mount, float open, float age, PoseStack poseStack, MultiBufferSource buffers) {
        Vector3f up = poseStack.last().transformNormal(mount.level().transform(new Vector3f(0, 1, 0)), new Vector3f());
        coals(FastColor.ARGB32.opaque(lit.color()), up, age, poseStack, buffers);
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(lit.isSoul() ? SOUL_FIRE : FIRE);
        VertexConsumer buffer = buffers.getBuffer(CAMPFIRE);
        // In pixels, from the middle of the block. Under a ceiling the brazier is in the way.
        float low = mount.top() == Direction.UP ? -4 : -5.5F, lid = 4.9F, high = mount.top() == Direction.DOWN ? lid : Mth.lerp(open, lid, low + 16), wide = 4.8F / 16;
        float top = sprite.getV(1 - (high - low) / 16), bottom = sprite.getV1(), left = sprite.getU0(), right = sprite.getU1();
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.mulPose(mount.level());
        for (int side = -1; side <= 1; side += 2) {
            vertex(buffer, poseStack.last(), up, -wide, low / 16, -wide * side, left, bottom, -1);
            vertex(buffer, poseStack.last(), up, wide, low / 16, wide * side, right, bottom, -1);
            vertex(buffer, poseStack.last(), up, wide, high / 16, wide * side, right, top, -1);
            vertex(buffer, poseStack.last(), up, -wide, high / 16, -wide * side, left, top, -1);
        }
        poseStack.popPose();
    }

    static VertexConsumer flames(MultiBufferSource buffers) {
        return Overwater.of(buffers).getBuffer(FLAMES);
    }

    /** One side of a fire with its hot part. The one in front is lower. */
    static void sheet(VertexConsumer buffer, PoseStack.Pose pose, Vector3f up, float age, int side, float z, float low, float stretch, int flame, int core) {
        int frame = (int) (age * 0.5F + side * 5) % FRAMES, kind = side == 0 ? 2 : 0;
        sheet(buffer, pose, up, frame, kind, z, low, stretch, flame);
        sheet(buffer, pose, up, frame, kind + 1, z - 0.1F, low, stretch, core);
    }

    /** @param kind the column of the texture: tall flames, the hot part of them, and the same for low ones */
    private static void sheet(VertexConsumer buffer, PoseStack.Pose pose, Vector3f up, int frame, int kind, float z, float low, float stretch, int color) {
        float u = kind * 0.25F, right = u + 10 / 64F, top = frame / (float) FRAMES, bottom = (frame + 1F) / FRAMES;
        float side = 5 / 16F, ground = low / 16, high = ground + 12 / 16F * stretch;
        vertex(buffer, pose, up, side, ground, z / 16, u, bottom, color);
        vertex(buffer, pose, up, -side, ground, z / 16, right, bottom, color);
        vertex(buffer, pose, up, -side, high, z / 16, right, top, color);
        vertex(buffer, pose, up, side, high, z / 16, u, top, color);
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, Vector3f up, float x, float y, float z, float u, float v, int color) {
        buffer.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(up.x, up.y, up.z);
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
            current.draw(soul, null, null, null, Mount.USUAL, open, false, Way.FREE, 0, 0, 0, Pylon.FIT, age(partialTick), age(partialTick) * Pylon.SPIN, partialTick, poseStack, buffers, light, overlay);
        }
    }
}
