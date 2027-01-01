package io.github.ashrielv.thebrine.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.client.kindle.KindleRenderer;
import io.github.ashrielv.thebrine.client.kindle.ScorchlingRenderer;
import io.github.ashrielv.thebrine.client.kindle.SparklingRenderer;
import io.github.ashrielv.thebrine.client.metal.ArcParticle;
import io.github.ashrielv.thebrine.client.metal.BronzeFire;
import io.github.ashrielv.thebrine.client.metal.ChimeParticle;
import io.github.ashrielv.thebrine.client.metal.Cloaking;
import io.github.ashrielv.thebrine.client.metal.CoreHum;
import io.github.ashrielv.thebrine.client.metal.DeckClient;
import io.github.ashrielv.thebrine.client.metal.DoomSound;
import io.github.ashrielv.thebrine.client.metal.DropletParticle;
import io.github.ashrielv.thebrine.client.metal.FieldPanes;
import io.github.ashrielv.thebrine.client.metal.FlourishParticle;
import io.github.ashrielv.thebrine.client.metal.GlintParticle;
import io.github.ashrielv.thebrine.client.metal.GuardNotes;
import io.github.ashrielv.thebrine.client.metal.HumSound;
import io.github.ashrielv.thebrine.client.metal.Lightning;
import io.github.ashrielv.thebrine.client.metal.MetalRenderer;
import io.github.ashrielv.thebrine.client.metal.MithrilMotions;
import io.github.ashrielv.thebrine.client.metal.Overwater;
import io.github.ashrielv.thebrine.client.metal.PrismHum;
import io.github.ashrielv.thebrine.client.metal.PylonRenderer;
import io.github.ashrielv.thebrine.client.metal.Rainbow;
import io.github.ashrielv.thebrine.client.metal.Shock;
import io.github.ashrielv.thebrine.client.metal.TetherClient;
import io.github.ashrielv.thebrine.client.metal.TuneParticle;
import io.github.ashrielv.thebrine.client.music.Jukeboxes;
import io.github.ashrielv.thebrine.client.ponder.Ponders;
import io.github.ashrielv.thebrine.compat.CreateMod;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.compat.Tethers;
import io.github.ashrielv.thebrine.compat.create.ArmChoice;
import io.github.ashrielv.thebrine.compat.create.EtcherScreen;
import io.github.ashrielv.thebrine.compat.create.MasonScreen;
import io.github.ashrielv.thebrine.compat.create.PylonSummary;
import io.github.ashrielv.thebrine.compat.viewer.Conversions;
import io.github.ashrielv.thebrine.deck.BubbleCoreEntity;
import io.github.ashrielv.thebrine.metal.CharNews;
import io.github.ashrielv.thebrine.metal.ForceField;
import io.github.ashrielv.thebrine.metal.PrismPower;
import io.github.ashrielv.thebrine.metal.UraniumBlaze;
import io.github.ashrielv.thebrine.metal.ZincFlicker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.entity.BlazeRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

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
        MetalRenderer.registerItems(modBus);
        DeckClient.listen(modBus, NeoForge.EVENT_BUS);
        Conversions.listen(modBus);
        if (CreateMod.isLoaded()) {
            ArmChoice.listen(modBus, NeoForge.EVENT_BUS);
            MasonScreen.listen(modBus, NeoForge.EVENT_BUS);
            EtcherScreen.listen(modBus);
            modBus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(() -> {
                PylonSummary.register();
                Ponders.register();
            }));
        }
        if (Tethers.isLoaded()) TetherClient.listen(modBus, NeoForge.EVENT_BUS);
        modBus.addListener((RegisterGuiLayersEvent event) -> {
            event.registerBelowAll(TheBrine.id("inside_bubble"), BubbleOverlay::render);
            event.registerAboveAll(TheBrine.id("flash"), Shock::render);
        });
        NeoForge.EVENT_BUS.addListener(TheBrineClient::lookUpAndClick);
        NeoForge.EVENT_BUS.addListener(TheBrineClient::holdStill);
        NeoForge.EVENT_BUS.addListener(MithrilMotions::holdHead);
        NeoForge.EVENT_BUS.addListener(BronzeFire::render);
        NeoForge.EVENT_BUS.addListener(GuardNotes::render);
        // Before the next ones, as those only begin with some of what they draw at the very end.
        NeoForge.EVENT_BUS.addListener(Overwater::render);
        NeoForge.EVENT_BUS.addListener(FieldPanes::render);
        NeoForge.EVENT_BUS.addListener(PylonRenderer::renderLate);
        NeoForge.EVENT_BUS.addListener(Lightning::render);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (RenderLivingEvent.Pre<?, ?> event) -> BronzeFire.sink(event));
        NeoForge.EVENT_BUS.addListener((RenderLivingEvent.Post<?, ?> event) -> BronzeFire.unsink(event));
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> MetalRenderer.forgetAll());
        Jukeboxes.listen(NeoForge.EVENT_BUS);
        HumSound.listen(NeoForge.EVENT_BUS);
        Shock.listen(NeoForge.EVENT_BUS);
        Cloaking.listen(NeoForge.EVENT_BUS);
        ForceField.viewer = () -> Minecraft.getInstance().player;
        UraniumBlaze.listener = DoomSound::begin;
        PrismPower.listener = PrismHum::listen;
        if (SubLevels.isLoaded()) BubbleCoreEntity.hum = CoreHum::listen;
        CharNews.painter = CharParticle::peel;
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
        if (!event.getEntity().hasEffect(Content.PINNED)) return;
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
        event.registerEntityRenderer(Content.SOUL_SPARKLING.get(), SparklingRenderer::new);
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
        for (PlayerSkin.Model skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof LivingEntityRenderer renderer) renderer.addLayer(new BubbledLayer(renderer));
        }
        for (EntityType<?> type : event.getEntityTypes()) {
            EntityRenderer<?> entityRenderer = event.getRenderer(type);
            if (entityRenderer instanceof LivingEntityRenderer renderer) renderer.addLayer(new BubbledLayer(renderer));
            if (!(entityRenderer instanceof BlazeRenderer blaze)) continue;
            blaze.addLayer(new Rainbow.Layer<>(blaze));
            MetalRenderer.dress(blaze, event.getContext());
        }
    }

    private static void registerParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(Content.BUBBLE.get(), BubbleParticle.Provider::new);
        event.registerSpriteSet(Content.FOAM.get(), FoamParticle.Provider::new);
        event.registerSpriteSet(Content.CHAR.get(), CharParticle.Provider::new);
        event.registerSpriteSet(Content.METAL_FLAME.get(), sprites -> new GlintParticle.Provider(sprites, GlintParticle.Kind.FLAME));
        event.registerSpriteSet(Content.GLOW.get(), sprites -> new GlintParticle.Provider(sprites, GlintParticle.Kind.GLOW));
        event.registerSpriteSet(Content.FIRE_BREATH.get(), sprites -> new GlintParticle.Provider(sprites, GlintParticle.Kind.BREATH));
        event.registerSpriteSet(Content.METAL_SPARK.get(), sprites -> new GlintParticle.Provider(sprites, GlintParticle.Kind.SPARK));
        event.registerSpriteSet(Content.DRIFTING_SPARK.get(), sprites -> new GlintParticle.Provider(sprites, GlintParticle.Kind.DRIFT));
        event.registerSpecial(Content.DROPLET.get(), new DropletParticle.Provider());
        event.registerSpecial(Content.ARC.get(), new ArcParticle.Provider());
        event.registerSpecial(Content.FLOURISH.get(), new FlourishParticle.Provider());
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
