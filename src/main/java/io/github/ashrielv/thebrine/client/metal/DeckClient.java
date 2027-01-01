package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.deck.Undertow;
import io.github.ashrielv.thebrine.hood.HoodEntity;
import io.github.ashrielv.thebrine.pet.Mount;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.util.FastColor;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderBlockScreenEffectEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

import java.util.function.Function;
import io.github.ashrielv.thebrine.hood.CombineratorEntity;
import io.github.ashrielv.thebrine.hood.BlazeCombinerator;
import org.jetbrains.annotations.Nullable;
import io.github.ashrielv.thebrine.deck.Foolglass;
import io.github.ashrielv.thebrine.kindle.Sparkling;
import io.github.ashrielv.thebrine.pet.Soul;

/** The renderers of the blocks for ships, also in somebody's hand. */
public final class DeckClient {
    /** Draws one of them on its own, with its lower corner at the origin. The soul is whoever is in there, or null. */
    interface Painter {
        void draw(@Nullable Soul soul, float age, PoseStack poseStack, MultiBufferSource buffers, int light);
    }

    /** The crystal of a combinerator without any blaze in it. */
    private static final int CRYSTAL = 0xFFD2F4FA;

    private DeckClient() {
    }

    public static void listen(IEventBus modBus, IEventBus bus) {
        // Whoever is pulled through a wall sees their bubble, and not that.
        bus.addListener((RenderBlockScreenEffectEvent event) -> {
            if (event.getPlayer().getVehicle() instanceof Undertow) event.setCanceled(true);
        });
        if (SubLevels.isLoaded()) modBus.addListener((RegisterGuiLayersEvent event) -> event.registerAboveAll(TheBrine.id("bubble_name"), EnchantedBubbleRenderer::name));
        modBus.addListener(CasedModel::replace);
        modBus.addListener(HoodRenderer::registerModels);
        // What smolders in a hood is that of its blaze.
        modBus.addListener((RegisterColorHandlersEvent.Block event) -> event.register((state, level, pos, tint) ->
                level != null && pos != null && level.getBlockEntity(pos) instanceof HoodEntity hood && hood.pylon() instanceof Pylon pylon && pylon.soul() != null ? FastColor.ARGB32.opaque(pylon.soul().flame()) : -1, Content.BLAZE_HOOD.get()));
        modBus.addListener((RegisterColorHandlersEvent.Block event) -> event.register((state, level, pos, tint) -> level != null && pos != null && level.getBlockEntity(pos) instanceof CombineratorEntity combinerator && state.getValue(BlazeCombinerator.LIT) ? FastColor.ARGB32.opaque(combinerator.color()) : CRYSTAL, Content.COMBINERATOR.get()));
        modBus.addListener((RegisterColorHandlersEvent.Item event) -> event.register((stack, tint) -> CRYSTAL, Content.COMBINERATOR_ITEM.get()));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> {
            event.registerBlockEntityRenderer(Content.FOOLGLASS_ENTITY.get(), context -> new GlassRenderer(context.getModelSet()));
            event.registerBlockEntityRenderer(Content.BUBBLE_PYLON_ENTITY.get(), context -> new BubblePylonRenderer());
            if (SubLevels.isLoaded()) {
                event.registerBlockEntityRenderer(Content.BUBBLE_CORE_ENTITY.get(), context -> new BubbleCoreRenderer());
                event.registerBlockEntityRenderer(Content.ENCHANTED_BUBBLE_ENTITY.get(), context -> new EnchantedBubbleRenderer());
            }
            event.registerEntityRenderer(Content.UNDERTOW.get(), NoopRenderer::new);
            event.registerBlockEntityRenderer(Content.HOOD_ENTITY.get(), context -> new HoodRenderer());
            event.registerBlockEntityRenderer(Content.HELM_ENTITY.get(), context -> new HelmRenderer(context.getModelSet()));
        });
        modBus.addListener((RegisterClientExtensionsEvent event) -> {
            event.registerItem(carried(models -> new GlassRenderer(models)::carry), Content.FOOLGLASS_ITEM.get());
            if (SubLevels.isLoaded()) event.registerItem(carried(models -> BubbleCoreRenderer::carry), Content.BUBBLE_CORE_ITEM.get());
            event.registerItem(carried(models -> BubblePylonRenderer::carry), Content.BUBBLE_PYLON_ITEM.get());
            event.registerItem(carried(models -> new HelmRenderer(models)::carry), Content.FLICKERING_HELM_ITEM.get());
        });
    }

    private static IClientItemExtensions carried(Function<EntityModelSet, Painter> painter) {
        return new IClientItemExtensions() {
            private Carried renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (this.renderer == null) this.renderer = new Carried(painter.apply(Minecraft.getInstance().getEntityModels()));
                return this.renderer;
            }
        };
    }

    /** One of the models that are no block, in the middle of a pose. */
    static void model(ModelResourceLocation model, PoseStack poseStack, MultiBufferSource buffers, int light) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.getBlockRenderer().getModelRenderer().renderModel(poseStack.last(), buffers.getBuffer(Light.CAGE), null, minecraft.getModelManager().getModel(model), 1, 1, 1, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, RenderType.cutout());
    }

    /** Turns everything after that as the block is turned. */
    static void turn(Mount mount, PoseStack poseStack) {
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.mulPose(mount.turn());
        poseStack.translate(-0.5F, -0.5F, -0.5F);
    }

    /** As bright as it is there, but at least like this. */
    static int atLeast(int own, int light) {
        return LightTexture.pack(Math.max(LightTexture.block(light), own), LightTexture.sky(light));
    }

    private static final class Carried extends BlockEntityWithoutLevelRenderer {
        private final Painter painter;

        private Carried(Painter painter) {
            super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
            this.painter = painter;
        }

        @Override
        public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
            Minecraft minecraft = Minecraft.getInstance();
            Soul soul = stack.get(Content.SOUL.get());
            BlockState state = ((BlockItem) stack.getItem()).getBlock().defaultBlockState();
            if (state.hasProperty(Foolglass.SOUL)) state = state.setValue(Foolglass.SOUL, Sparkling.isBlue(soul));
            if (state.getRenderShape() == RenderShape.MODEL) minecraft.getBlockRenderer().renderSingleBlock(state, poseStack, buffers, light, overlay);
            this.painter.draw(soul, PylonRenderer.age(BlockPos.ZERO, minecraft.getTimer().getGameTimeDeltaPartialTick(true)), poseStack, buffers, light);
        }
    }
}
