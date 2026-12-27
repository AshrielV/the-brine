package io.github.ashrielv.thebrine.client;

import net.minecraftforge.registries.ForgeRegistries;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.client.kindle.KindleRenderer;
import io.github.ashrielv.thebrine.client.kindle.ScorchlingRenderer;
import io.github.ashrielv.thebrine.client.kindle.SparklingRenderer;
import io.github.ashrielv.thebrine.client.metal.ArcParticle;
import io.github.ashrielv.thebrine.client.metal.BronzeFire;
import io.github.ashrielv.thebrine.client.metal.ChimeParticle;
import io.github.ashrielv.thebrine.client.metal.DropletParticle;
import io.github.ashrielv.thebrine.client.metal.GlintParticle;
import io.github.ashrielv.thebrine.client.metal.GuardNotes;
import io.github.ashrielv.thebrine.client.metal.HumSound;
import io.github.ashrielv.thebrine.client.metal.MetalRenderer;
import io.github.ashrielv.thebrine.client.metal.MithrilMotions;
import io.github.ashrielv.thebrine.client.metal.Rainbow;
import io.github.ashrielv.thebrine.client.metal.Shock;
import io.github.ashrielv.thebrine.client.metal.TuneParticle;
import io.github.ashrielv.thebrine.client.music.Jukeboxes;
import io.github.ashrielv.thebrine.metal.ForceField;
import io.github.ashrielv.thebrine.metal.ZincFlicker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.entity.BlazeRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.common.MinecraftForge;

import java.io.IOException;

public final class TheBrineClient {
    private TheBrineClient() {
    }

    public static void begin(IEventBus modBus) {
        modBus.addListener(TheBrineClient::registerRenderers);
        modBus.addListener(TheBrineClient::registerModels);
        modBus.addListener(TheBrineClient::addBubbles);
        modBus.addListener(TheBrineClient::registerParticles);
        modBus.addListener(TheBrineClient::registerShaders);
        modBus.addListener((RegisterGuiOverlaysEvent event) -> {
            event.registerBelowAll("inside_bubble", (gui, graphics, partialTick, width, height) -> BubbleOverlay.render(graphics, partialTick));
            event.registerAboveAll("flash", (gui, graphics, partialTick, width, height) -> Shock.render(graphics, partialTick));
        });
        MinecraftForge.EVENT_BUS.addListener(TheBrineClient::lookUpAndClick);
        MinecraftForge.EVENT_BUS.addListener(TheBrineClient::holdStill);
        MinecraftForge.EVENT_BUS.addListener(MithrilMotions::holdHead);
        MinecraftForge.EVENT_BUS.addListener(BronzeFire::render);
        MinecraftForge.EVENT_BUS.addListener(GuardNotes::render);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, (RenderLivingEvent.Pre<?, ?> event) -> BronzeFire.sink(event));
        MinecraftForge.EVENT_BUS.addListener((RenderLivingEvent.Post<?, ?> event) -> BronzeFire.unsink(event));
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> MetalRenderer.forgetAll());
        Jukeboxes.listen(MinecraftForge.EVENT_BUS);
        HumSound.listen(MinecraftForge.EVENT_BUS);
        Shock.listen(MinecraftForge.EVENT_BUS);
        ForceField.viewer = () -> Minecraft.getInstance().player;
    }

    /** Players cannot click on what sits on them, as they would get in the way of it all the time. So this is what looking up is for. */
    private static void lookUpAndClick(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (!event.isUseItem() || player == null || minecraft.gameMode == null || player.getXRot() > -60 || !(player.getFirstPassenger() instanceof ZincFlicker)) return;
        event.setCanceled(true);
        for (Entity rider = player.getFirstPassenger(); rider instanceof ZincFlicker guard; rider = guard.getFirstPassenger()) minecraft.gameMode.interact(player, guard, InteractionHand.MAIN_HAND);
    }

    /** Someone who is nailed to a wall cannot get away, in the air neither. */
    private static void holdStill(MovementInputUpdateEvent event) {
        if (!event.getEntity().hasEffect(Content.PINNED.get())) return;
        Input input = event.getInput();
        input.leftImpulse = input.forwardImpulse = 0;
        input.up = input.down = input.left = input.right = input.jumping = input.shiftKeyDown = false;
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Content.BRINE.get(), BrineRenderer::new);
        event.registerEntityRenderer(Content.WATER_BOLT.get(), WaterBoltRenderer::new);
        event.registerEntityRenderer(Content.WAVE.get(), WaveRenderer::new);
        event.registerEntityRenderer(Content.FLICKER.get(), FlickerRenderer::new);
        event.registerEntityRenderer(Content.SPARKLING.get(), SparklingRenderer::new);
        event.registerEntityRenderer(Content.SCORCHLING.get(), ScorchlingRenderer::new);
        event.registerEntityRenderer(Content.KINDLE.get(), KindleRenderer::new);
        event.registerEntityRenderer(Content.FLAME_WAVE.get(), FlameWaveRenderer::new);
        event.registerEntityRenderer(Content.EMBER.get(), EmberRenderer::new);
        MetalRenderer.register(event);
    }

    private static void registerModels(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(WaterBoltRenderer.LAYER, WaterBoltRenderer::createModel);
        event.registerLayerDefinition(WaveRenderer.LAYER, WaveRenderer::createModel);
        event.registerLayerDefinition(FlickerModel.LAYER, FlickerModel::createBodyLayer);
        event.registerLayerDefinition(SparklingRenderer.LAYER, SparklingRenderer.Model::create);
        event.registerLayerDefinition(ScorchlingRenderer.LAYER, ScorchlingRenderer.Model::create);
        event.registerLayerDefinition(KindleRenderer.LAYER, KindleRenderer.Model::create);
        MetalRenderer.registerModel(event);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void addBubbles(EntityRenderersEvent.AddLayers event) {
        for (String skin : event.getSkins()) {
            if ((Object) event.getSkin(skin) instanceof LivingEntityRenderer renderer) renderer.addLayer(new BubbledLayer(renderer));
        }
        for (EntityType<?> type : ForgeRegistries.ENTITY_TYPES) {
            EntityRenderer<?> entityRenderer = event.getRenderer((EntityType) type);
            if (entityRenderer instanceof LivingEntityRenderer renderer) renderer.addLayer(new BubbledLayer(renderer));
            if (entityRenderer instanceof BlazeRenderer blaze) blaze.addLayer(new Rainbow.Layer<>(blaze));
        }
    }

    private static void registerParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(Content.BUBBLE.get(), BubbleParticle.Provider::new);
        event.registerSpriteSet(Content.FOAM.get(), FoamParticle.Provider::new);
        event.registerSpriteSet(Content.METAL_FLAME.get(), sprites -> new GlintParticle.Provider(sprites, GlintParticle.Kind.FLAME));
        event.registerSpriteSet(Content.GLOW.get(), sprites -> new GlintParticle.Provider(sprites, GlintParticle.Kind.GLOW));
        event.registerSpriteSet(Content.FIRE_BREATH.get(), sprites -> new GlintParticle.Provider(sprites, GlintParticle.Kind.BREATH));
        event.registerSpriteSet(Content.METAL_SPARK.get(), sprites -> new GlintParticle.Provider(sprites, GlintParticle.Kind.SPARK));
        event.registerSpriteSet(Content.DRIFTING_SPARK.get(), sprites -> new GlintParticle.Provider(sprites, GlintParticle.Kind.DRIFT));
        event.registerSpecial(Content.DROPLET.get(), new DropletParticle.Provider());
        event.registerSpecial(Content.ARC.get(), new ArcParticle.Provider());
        event.registerSpriteSet(Content.CHIME.get(), ChimeParticle.Provider::new);
        event.registerSpriteSet(Content.TUNE.get(), TuneParticle.Provider::new);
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
