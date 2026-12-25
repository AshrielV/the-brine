package io.github.ashrielv.thebrine.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.TheBrine;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.EntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

import java.io.IOException;

@Mod(value = TheBrine.MODID, dist = Dist.CLIENT)
public final class TheBrineClient {
    public TheBrineClient(IEventBus modBus, ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        modBus.addListener(TheBrineClient::registerRenderers);
        modBus.addListener(TheBrineClient::registerModels);
        modBus.addListener(TheBrineClient::addBubbles);
        modBus.addListener(TheBrineClient::registerParticles);
        modBus.addListener(TheBrineClient::registerShaders);
        modBus.addListener((RegisterGuiLayersEvent event) -> event.registerBelowAll(TheBrine.id("inside_bubble"), BubbleOverlay::render));
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Content.BRINE.get(), BrineRenderer::new);
        event.registerEntityRenderer(Content.WATER_BOLT.get(), WaterBoltRenderer::new);
        event.registerEntityRenderer(Content.WAVE.get(), WaveRenderer::new);
        event.registerEntityRenderer(Content.FLICKER.get(), FlickerRenderer::new);
        event.registerEntityRenderer(Content.FLAME_WAVE.get(), FlameWaveRenderer::new);
        event.registerEntityRenderer(Content.EMBER.get(), EmberRenderer::new);
    }

    private static void registerModels(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(WaterBoltRenderer.LAYER, WaterBoltRenderer::createModel);
        event.registerLayerDefinition(WaveRenderer.LAYER, WaveRenderer::createModel);
        event.registerLayerDefinition(FlickerModel.LAYER, FlickerModel::createBodyLayer);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void addBubbles(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof LivingEntityRenderer renderer) renderer.addLayer(new BubbledLayer(renderer));
        }
        for (EntityType<?> type : event.getEntityTypes()) {
            EntityRenderer<?> entityRenderer = event.getRenderer(type);
            if (entityRenderer instanceof LivingEntityRenderer renderer) renderer.addLayer(new BubbledLayer(renderer));
        }
    }

    private static void registerParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(Content.BUBBLE.get(), BubbleParticle.Provider::new);
        event.registerSpriteSet(Content.FOAM.get(), FoamParticle.Provider::new);
    }

    private static void registerShaders(RegisterShadersEvent event) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), TheBrine.id("rendertype_bubbled"), DefaultVertexFormat.NEW_ENTITY),
                    shader -> Bubble.shader = shader);
        } catch (IOException e) {
            throw new IllegalStateException("Could not load the bubble shader", e);
        }
    }
}
