package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.content.equipment.goggles.GogglesItem;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.client.Bubble;
import io.github.ashrielv.thebrine.compat.CreateMod;
import io.github.ashrielv.thebrine.deck.EnchantedBubbleEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** A bubble that is full of water running down, with a ripple of light every now and then, and with runes wherever something has hit it. */
final class EnchantedBubbleRenderer implements BlockEntityRenderer<EnchantedBubbleEntity> {
    private static final int WATER = 0x58A6FF, SHEEN = 0xBFF4FF;
    /** Runes and fields of light in a row on each side. */
    private static final int RUNES = 4, FIELDS = 8;
    /** Ticks between two ripples of light, and how long one takes. */
    private static final float EVERY = 130, SWEEP = 26;
    /** Ticks that the runes need for a block, and that each of them is there. */
    private static final float SPREAD = 9, GLOW = 11;

    @Override
    public void render(EnchantedBubbleEntity bubble, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        float age = PylonRenderer.age(bubble.getBlockPos(), partialTick), since = bubble.since(partialTick);
        BubbleCoreRenderer.water(poseStack, buffers, new AABB(0.06, 0.06, 0.06, 0.94, 0.94, 0.94), true, 0xFF000000 | WATER, DeckClient.atLeast(12, light));
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        Bubble.skin(poseStack, buffers, 1.02F, -1, DeckClient.atLeast(12, light));
        float sweep = age % EVERY;
        for (Direction side : Direction.values()) {
            Vec3 out = Vec3.atLowerCornerOf(side.getNormal()), up = side.getAxis().isVertical() ? new Vec3(0, 0, 1) : new Vec3(0, 1, 0), right = up.cross(out);
            if (sweep < SWEEP) sheen(sweep / SWEEP, out, up, right, poseStack, Overwater.of(buffers));
            if (since < 2 * SPREAD + GLOW) runes(bubble, since, side, out, up, right, poseStack, Overwater.of(buffers));
        }
        poseStack.popPose();
    }

    private static void sheen(float done, Vec3 out, Vec3 up, Vec3 right, PoseStack poseStack, MultiBufferSource buffers) {
        double front = Mth.lerp(done, -1.8, 1.8), half = 0.5 / FIELDS;
        for (int i = 0; i < FIELDS; i++) for (int j = 0; j < FIELDS; j++) {
            Vec3 at = out.scale(0.5).add(right.scale((i + 0.5) / FIELDS - 0.5)).add(up.scale((j + 0.5) / FIELDS - 0.5));
            double near = 1 - Math.abs(at.x + at.y + at.z - front) / 0.3;
            if (near > 0) Light.shine(poseStack, buffers, at.add(out.scale(0.02)), right.scale(half), up.scale(half), SHEEN, (float) (Math.ceil(near * 3) / 3 * 0.45));
        }
    }

    private static void runes(EnchantedBubbleEntity bubble, float since, Direction side, Vec3 out, Vec3 up, Vec3 right, PoseStack poseStack, MultiBufferSource buffers) {
        double half = 0.5 / RUNES;
        for (int i = 0; i < RUNES; i++) for (int j = 0; j < RUNES; j++) {
            Vec3 at = out.scale(0.525).add(right.scale((i + 0.5) / RUNES - 0.5)).add(up.scale((j + 0.5) / RUNES - 0.5));
            float here = since - (float) at.distanceTo(bubble.at()) * SPREAD;
            if (here < 0 || here > GLOW) continue;
            int seed = Mth.murmurHash3Mixer(side.ordinal() * 64 + i * 8 + j + Math.round(since - here) * 131);
            // They flicker, and do not simply fade.
            float strength = Mth.sin(here / GLOW * Mth.PI) * ((seed >> (int) here & 1) == 0 ? 1 : 0.55F);
            VertexConsumer buffer = buffers.getBuffer(RenderType.eyes(ResourceLocation.withDefaultNamespace("textures/particle/sga_" + (char) ('a' + Math.floorMod(seed, 26)) + ".png")));
            int shade = Mth.clamp((int) (strength * 255), 0, 255), color = 0xFF000000 | shade << 16 | shade << 8 | shade;
            for (int k = 0; k < 4; k++) {
                int x = k == 1 || k == 2 ? 1 : -1, y = k > 1 ? 1 : -1;
                Vec3 corner = at.add(right.scale(x * half * 0.8)).add(up.scale(y * half * 0.8));
                buffer.addVertex(poseStack.last(), (float) corner.x, (float) corner.y, (float) corner.z).setColor(color).setUv(x > 0 ? 1 : 0, y > 0 ? 0 : 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
            }
        }
    }

    /** Whoever has goggles or the wand can read which ship is in there. */
    static void name(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || minecraft.options.hideGui || minecraft.screen != null || !(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        if (!(minecraft.level.getBlockEntity(hit.getBlockPos()) instanceof EnchantedBubbleEntity bubble) || bubble.name().isEmpty()) return;
        if (!minecraft.player.isHolding(Content.SEAFARERS_WAND.get()) && !(CreateMod.isLoaded() && Goggles.isWearing(minecraft.player))) return;
        graphics.renderTooltip(minecraft.font, List.of(Component.translatable("block.the_brine.enchanted_bubble").withStyle(ChatFormatting.AQUA).getVisualOrderText(), Component.literal(bubble.name()).getVisualOrderText()), graphics.guiWidth() / 2 + 12, graphics.guiHeight() / 2 + 12);
    }

    /** Only ever loaded together with Create. */
    private static final class Goggles {
        static boolean isWearing(Player player) {
            return GogglesItem.isWearingGoggles(player);
        }
    }

    @Override
    public AABB getRenderBoundingBox(EnchantedBubbleEntity bubble) {
        return new AABB(bubble.getBlockPos()).inflate(0.1);
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
