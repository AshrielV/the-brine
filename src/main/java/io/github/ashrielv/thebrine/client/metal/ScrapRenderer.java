package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.ashrielv.thebrine.compat.Gunplay;
import io.github.ashrielv.thebrine.metal.Arms;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.metal.NickelBlaze;
import io.github.ashrielv.thebrine.metal.Scrap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Draws what a nickel blaze has got hold of, and the tether with which it does. */
public class ScrapRenderer extends EntityRenderer<Scrap> {
    /** How large blocks and things are drawn. A block is as large as it is until it is out of the ground. */
    private static final float BLOCK = 0.82F, THING = 0.8F, AMMO = 0.52F;
    static final float WEAPON = 1.05F;
    /** Where the point of a weapon is in its picture, once the game has turned that around. */
    static final Vector3f POINT = new Vector3f(-1, 1, 0).normalize();
    private final BlockRenderDispatcher blocks;
    private final ItemRenderer items;

    public ScrapRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.blocks = context.getBlockRenderDispatcher();
        this.items = context.getItemRenderer();
    }

    @Override
    public void render(Scrap entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        Scrap.State state = entity.state();
        float age = entity.tickCount + partialTick, since = entity.stateTicks(partialTick);
        Vec3 middle = entity.middle();
        NickelBlaze master = entity.master();
        float charge = master != null && state == Scrap.State.RAISED && master.moves().is(Move.HEAVE) && master.moves().phase() == NickelBlaze.RING ? Ease.part(master.moves().ticks(partialTick), 0, NickelBlaze.CHARGE) : 0;
        // It cannot wait to be off, and what holds it shakes along.
        Vector3f shake = NickelMotions.jitter(age, 0, charge);
        middle = middle.add(shake.x * 0.055, shake.y * 0.055, shake.z * 0.055);
        if (master != null) this.tether(entity, master, middle, age, since, charge, partialTick, poseStack, buffers);
        Vec3 heading = entity.heading();
        if (state == Scrap.State.THROWN) {
            // Less and less of that once it has gone through somebody.
            double speed = entity.getDeltaMovement().length();
            float strength = 0.75F * Mth.clamp((float) speed / 1.4F, 0, 1);
            Light.streak(poseStack, buffers, middle.subtract(heading.scale(Math.min(since, 3) * speed)), middle, entity.block().isAir() ? 0.16F : 0.34F, Arms.PULL, strength);
            Light.glow(poseStack, buffers, middle, 1.9F, Arms.PULL, strength);
        }
        if (state == Scrap.State.TEARING) return;
        if (entity.isGun()) this.rounds(entity, middle, partialTick, poseStack, buffers, light);
        poseStack.pushPose();
        poseStack.translate(middle.x, middle.y, middle.z);
        poseStack.mulPose(new Quaternionf().rotationXYZ(shake.y * 0.11F, shake.z * 0.11F, shake.x * 0.11F));
        if (!entity.block().isAir()) this.block(entity, state, heading, age, since, poseStack, buffers, light);
        else if (entity.isGun()) this.gun(entity, state, since, partialTick, poseStack, buffers, light);
        else this.thing(entity, state, heading, age, since, poseStack, buffers, light);
        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, buffers, light);
    }

    private void tether(Scrap entity, NickelBlaze master, Vec3 middle, float age, float since, float charge, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        Vec3 here = entity.getPosition(partialTick), from;
        float strength, pull = 0;
        switch (entity.state()) {
            case TEARING, PULLED -> {
                from = NickelMotions.hand(master, entity.slot(), partialTick);
                strength = entity.state() == Scrap.State.TEARING ? 0.5F + 0.5F * Ease.part(since, 0, 4) : 1;
            }
            case ORBITING, STOWED -> {
                if (entity.isWielded()) {
                    // This one it has to hold, and each shot pulls at that.
                    from = NickelMotions.hand(master, entity.slot(), partialTick);
                    strength = Math.max(0.35F, 0.8F * Ease.part(since, 0, 5));
                    pull = 1 - Ease.smooth(entity.sinceShot(partialTick), 0, 7);
                    break;
                }
                // Only for a moment. After that it stays there by itself, so to speak.
                from = NickelMotions.hand(master, entity.slot(), partialTick);
                strength = since > age - 1 ? 0 : 1 - Ease.part(since, 0, 10);
            }
            case RAISED -> {
                from = master.getPosition(partialTick).add(0, master.getBbHeight() + 0.02, 0);
                strength = 0.9F;
                pull = Ease.smooth(charge, 0.7F, 1);
            }
            default -> {
                return;
            }
        }
        Tether.draw(poseStack, buffers, from.subtract(here), middle, entity.getId(), age, pull, strength);
        // The whole of it glows in the color of what holds it.
        Light.glow(poseStack, buffers, middle, entity.block().isAir() ? 1.1F : 2, Tether.color(pull), (entity.state() == Scrap.State.RAISED ? 0.55F + 0.4F * charge : 0.4F) * strength);
    }

    private void block(Scrap entity, Scrap.State state, Vec3 heading, float age, float since, PoseStack poseStack, MultiBufferSource buffers, int light) {
        float size = state == Scrap.State.PULLED ? Mth.lerp(Ease.smooth(since, 0, 10), entity.item().isEmpty() ? 1 : 0.4F, BLOCK) : state == Scrap.State.LEAVING ? Mth.lerp(Ease.smooth(since, 0, 14), BLOCK, 1) : BLOCK;
        float spin = age * 0.09F + entity.getId();
        switch (state) {
            // Over its leading edge.
            case THROWN -> poseStack.mulPose(new Quaternionf().rotationAxis(since * 0.75F, axis(heading)));
            case RAISED -> poseStack.mulPose(new Quaternionf().rotationXYZ(Mth.sin(age * 0.23F) * 0.12F, spin, Mth.cos(age * 0.19F) * 0.12F));
            case PULLED, ORBITING -> poseStack.mulPose(new Quaternionf().slerp(new Quaternionf().rotationXYZ(spin * 0.7F, spin, spin * 0.4F), state == Scrap.State.PULLED ? Ease.smooth(since, 0, 12) : 1));
            // The way it was in the ground.
            default -> poseStack.mulPose(new Quaternionf().rotationXYZ(spin * 0.7F, spin, spin * 0.4F).slerp(new Quaternionf(), Ease.smooth(since, 0, 14)));
        }
        poseStack.scale(size, size, size);
        poseStack.translate(-0.5, -0.5, -0.5);
        this.blocks.renderSingleBlock(entity.block(), poseStack, buffers, light, OverlayTexture.NO_OVERLAY);
    }

    private void thing(Scrap entity, Scrap.State state, Vec3 heading, float age, float since, PoseStack poseStack, MultiBufferSource buffers, int light) {
        boolean weapon = Scrap.isWeapon(entity.item());
        float grown = state == Scrap.State.PULLED ? Mth.lerp(Ease.smooth(since, 0, 10), 0.5F, 1) : 1, size = (weapon ? WEAPON : entity.isAmmo() ? AMMO : THING) * grown;
        if (weapon && state != Scrap.State.LEAVING) {
            Quaternionf turn = new Quaternionf().rotationTo(POINT, heading.toVector3f());
            // Around its own axis: quickly in the air, and otherwise it only sways.
            float roll = state == Scrap.State.THROWN ? since * 1.1F : state == Scrap.State.RAISED ? Mth.sin(age * 0.2F) * 0.3F : age * 0.12F;
            poseStack.mulPose(turn.premul(new Quaternionf().rotationAxis(roll, heading.toVector3f())));
        } else if (state == Scrap.State.THROWN) poseStack.mulPose(new Quaternionf().rotationAxis(since * 0.9F, axis(heading)));
        else {
            poseStack.mulPose(Axis.YP.rotation(age * 0.12F + entity.getId()));
            poseStack.mulPose(Axis.ZP.rotation(Mth.sin(age * 0.11F) * 0.3F));
        }
        poseStack.scale(size, size, size);
        // The more of them there are, the larger the heap, as on the ground.
        int count = entity.item().getCount(), heap = !entity.isAmmo() ? 1 : count > 48 ? 5 : count > 32 ? 4 : count > 16 ? 3 : count > 1 ? 2 : 1;
        for (int i = 1; i < heap; i++) {
            poseStack.pushPose();
            poseStack.translate(Mth.sin(i * 2.4F) * 0.2F, Mth.cos(i * 3.1F) * 0.16F, Mth.cos(i * 2.4F) * 0.2F);
            poseStack.mulPose(Axis.YP.rotation(i * 1.3F));
            this.items.renderStatic(entity.item(), ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, poseStack, buffers, entity.level(), entity.getId() + i);
            poseStack.popPose();
        }
        this.items.renderStatic(entity.item(), ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, poseStack, buffers, entity.level(), entity.getId());
    }

    /** One round after the other goes from the heap into the gun while that is being loaded. */
    private void rounds(Scrap entity, Vec3 middle, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        Scrap from = entity.loadsFrom();
        float since = entity.sinceLoading(partialTick), last = Gunplay.reloadTicks(entity.item()) * 0.85F, fly = Math.min(9, last);
        int count = Math.min(entity.loads(), 6);
        if (from == null || from.item().isEmpty() || since > last) return;
        Vec3 start = from.getPosition(partialTick).add(from.middle()).subtract(entity.getPosition(partialTick));
        for (int i = 0; i < count; i++) {
            float t = (since - (count == 1 ? 0 : (last - fly) * i / (count - 1))) / fly;
            if (t <= 0 || t >= 1) continue;
            float eased = Ease.smooth(t, 0, 1), size = 0.42F * (1 - 0.5F * Ease.part(t, 0.8F, 1));
            Vec3 at = start.lerp(middle, eased).add(0, Mth.sin(Mth.PI * eased) * 0.35, 0);
            Light.glow(poseStack, buffers, at, 0.4F, Arms.PULL, 0.5F);
            poseStack.pushPose();
            poseStack.translate(at.x, at.y, at.z);
            poseStack.mulPose(Axis.YP.rotation(since * 0.5F + i));
            poseStack.scale(size, size, size);
            this.items.renderStatic(from.item(), ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, poseStack, buffers, entity.level(), entity.getId() + i);
            poseStack.popPose();
        }
    }

    /** The way a player would hold it, as it only moves its parts then. The barrel comes first, and each shot throws it back. */
    private void gun(Scrap entity, Scrap.State state, float since, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        Vec3 way = entity.aim(partialTick);
        float grown = state == Scrap.State.PULLED ? Mth.lerp(Ease.smooth(since, 0, 10), 0.6F, 1) : 1, shot = entity.sinceShot(partialTick), kick = shot < 1 ? shot : 1 - Ease.smooth(shot, 1, 8);
        poseStack.mulPose(new Quaternionf().rotationYXZ((float) Math.atan2(-way.x, -way.z), (float) Math.asin(Mth.clamp(way.y, -1, 1)) + kick * 0.3F, 0));
        poseStack.translate(0, 0, kick * 0.22F);
        poseStack.scale(grown, grown, grown);
        this.items.renderStatic(entity.item(), ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, light, OverlayTexture.NO_OVERLAY, poseStack, buffers, entity.level(), entity.getId());
    }

    /** Around which a thing tumbles that flies like this. */
    private static Vector3f axis(Vec3 heading) {
        return Math.abs(heading.y) > 0.98 ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0).cross(heading.toVector3f()).normalize();
    }

    /** What holds it is bright enough to see it in the dark. */
    @Override
    protected int getBlockLightLevel(Scrap entity, BlockPos pos) {
        return Math.max(10, super.getBlockLightLevel(entity, pos));
    }

    @Override
    @SuppressWarnings("deprecation")
    public ResourceLocation getTextureLocation(Scrap entity) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
