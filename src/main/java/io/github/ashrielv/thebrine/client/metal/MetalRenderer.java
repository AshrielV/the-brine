package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.entity.Flicker;
import io.github.ashrielv.thebrine.metal.AluminumBlaze;
import io.github.ashrielv.thebrine.metal.BoneBlaze;
import io.github.ashrielv.thebrine.metal.ConstantanFlicker;
import io.github.ashrielv.thebrine.metal.CopperMob;
import io.github.ashrielv.thebrine.metal.ElectrumFlicker;
import io.github.ashrielv.thebrine.metal.InvarFlicker;
import io.github.ashrielv.thebrine.metal.IronFlicker;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.MetalBlaze;
import io.github.ashrielv.thebrine.metal.MetalFlicker;
import io.github.ashrielv.thebrine.metal.MetalMob;
import io.github.ashrielv.thebrine.metal.MithrilBlaze;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.metal.TinMob;
import io.github.ashrielv.thebrine.metal.UraniumBlaze;
import io.github.ashrielv.thebrine.metal.Veiled;
import io.github.ashrielv.thebrine.pet.Soul;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.BlazeModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Blaze;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.function.BiConsumer;
import java.util.Map;

/** Draws the Flickers and blazes of all metals. Only their textures and their animations differ. */
public class MetalRenderer<T extends Mob & MetalMob> extends MobRenderer<T, MetalModel<T>> {
    private static final ResourceLocation DOUSED = TheBrine.id("textures/entity/flicker/flicker_doused.png");
    private static final float FLICKER_SCALE = 0.875F;
    private static final int FLICKER_LIGHT = 9;

    private final ResourceLocation texture;
    private final boolean flicker, embers;
    /** The light where a pylon is that somebody is in, or -1 if this one is free. */
    private int caged = -1;

    private MetalRenderer(EntityRendererProvider.Context context, Metal metal, boolean flicker, int rods, BiConsumer<T, Moment> animation) {
        this(context, MetalModel.LAYER, metal.getSerializedName() + (flicker ? "_flicker" : "_blaze"), flicker, flicker, rods, animation);
        String name = "textures/entity/metal/" + metal.getSerializedName() + (flicker ? "_flicker" : "_blaze");
        if (metal == Metal.COPPER) this.addLayer(new Patina<>(this, name));
        if (metal == Metal.ALUMINUM && !flicker) this.addLayer(new Breathless<>(this, name));
        if (metal == Metal.CONSTANTAN && flicker) this.addLayer(new Rekindled<>(this, name));
        if (metal == Metal.NICKEL || metal == Metal.MITHRIL) this.addLayer(new Shine<>(this));
        if (metal == Metal.INVAR && flicker) this.addLayer(new Borrowed<>(this));
        if (metal == Metal.TIN) this.addLayer(new Staring<>(this));
        if (metal == Metal.BRONZE && flicker) SpareCrosses.bake(context.bakeLayer(MetalModel.LAYER));
        if (metal == Metal.ZINC && flicker) RidingBars.bake(context.bakeLayer(MetalModel.LAYER));
        if (!flicker) this.addLayer(new Headgear.Metallic<>(this, headgear(context)));
    }

    /** @param embers whether it glows only here and there, and not all over */
    private MetalRenderer(EntityRendererProvider.Context context, ModelLayerLocation model, String name, boolean flicker, boolean embers, int rods, BiConsumer<T, Moment> animation) {
        super(context, new MetalModel<>(context.bakeLayer(model), rods, flicker ? 1 : -1, animation), flicker ? 0.35F : 0.5F);
        this.texture = TheBrine.id("textures/entity/metal/" + name + ".png");
        this.flicker = flicker;
        this.embers = embers;
        this.addLayer(new Fire<>(this, "textures/entity/metal/" + name));
        if (name.equals("uranium_blaze")) this.addLayer(new Whiteout<>(this));
    }

    private static MetalRenderer<BoneBlaze> bones(EntityRendererProvider.Context context) {
        MetalRenderer<BoneBlaze> renderer = new MetalRenderer<>(context, MetalModel.BONES, "bone_blaze", false, true, MetalBlaze.RODS, BlazeMotions::animate);
        renderer.addLayer(new Skull(renderer));
        return renderer;
    }

    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        for (Metal metal : Metal.values()) {
            event.registerEntityRenderer(Content.flicker(metal), context -> new MetalRenderer<MetalFlicker>(context, metal, true, FlickerMotions.RODS, FlickerMotions::animate));
            event.registerEntityRenderer(Content.blaze(metal), context -> new MetalRenderer<MetalBlaze>(context, metal, false, MetalBlaze.RODS, BlazeMotions::animate));
        }
        event.registerEntityRenderer(Content.MOLTEN_GLOB.get(), MoltenGlobRenderer::new);
        event.registerEntityRenderer(Content.HURLED_ROD.get(), HurledRodRenderer::new);
        event.registerEntityRenderer(Content.MOTE.get(), MoteRenderer::new);
        event.registerEntityRenderer(Content.SILVER_SPIKE.get(), context -> new SilverSpikeRenderer(context, SilverShape.SPIKE, 0.9F, 0));
        event.registerEntityRenderer(Content.SILVER_SPEAR.get(), context -> new SilverSpikeRenderer(context, SilverShape.SPEAR, 1.8F, 1.2F));
        event.registerEntityRenderer(Content.PYLON_CHARGE.get(), context -> new ChargeRenderer<>(context, 0.75F));
        event.registerEntityRenderer(Content.GREAT_CHARGE.get(), context -> new ChargeRenderer<>(context, 3));
        event.registerEntityRenderer(Content.LEAD_BOLT.get(), LeadBoltRenderer::new);
        event.registerEntityRenderer(Content.LEAD_PIN.get(), LeadBoltRenderer::new);
        event.registerEntityRenderer(Content.FLUID_CUBE.get(), FluidCubeRenderer::new);
        event.registerBlockEntityRenderer(Content.PRISM_ENTITY.get(), context -> new PrismRenderer());
        event.registerEntityRenderer(Content.TIN_ROD.get(), TinRodRenderer::new);
        event.registerEntityRenderer(Content.ELECTRUM_ROD.get(), ElectrumRodRenderer::new);
        event.registerEntityRenderer(Content.NICKEL_ROD.get(), NickelRodRenderer::new);
        event.registerEntityRenderer(Content.LENT_ROD.get(), LentRodRenderer::new);
        event.registerEntityRenderer(Content.SCRAP.get(), ScrapRenderer::new);
        event.registerEntityRenderer(Content.BRONZE_CROSS.get(), BronzeCrossRenderer::new);
        event.registerEntityRenderer(Content.BRONZE_ROD.get(), BronzeRodRenderer::new);
        event.registerEntityRenderer(Content.BONE_BLAZE.get(), MetalRenderer::bones);
        event.registerEntityRenderer(Content.SOUL_CHARGE.get(), SoulChargeRenderer::new);
        event.registerEntityRenderer(Content.FORCE_FIELD.get(), ForceFieldRenderer::new);
        event.registerEntityRenderer(Content.BASTION_WALLS.get(), NoopRenderer::new);
        event.registerEntityRenderer(Content.FORGELING.get(), ForgelingRenderer::new);
        event.registerEntityRenderer(Content.RUNE_BURST.get(), RuneBurstRenderer::new);
        event.registerBlockEntityRenderer(Content.INVAR_RUNE_ENTITY.get(), RuneRenderer::new);
        event.registerBlockEntityRenderer(Content.PYLON_ENTITY.get(), context -> new PylonRenderer(context.getModelSet(), new Headgear(context.getModelSet(), Minecraft.getInstance().getModelManager(), context.getEntityRenderer().getItemInHandRenderer())));
        event.registerEntityRenderer(Content.AFTERIMAGE.get(), AfterimageRenderer::new);
        event.registerEntityRenderer(Content.RADIATION_WAVE.get(), RadiationWaveRenderer::new);
        event.registerEntityRenderer(Content.NUCLEAR_BLAST.get(), NuclearBlastRenderer::new);
    }

    /** The item of a pylon draws itself, and the heart of a blaze has the colors of its fire. */
    public static void registerItems(IEventBus modBus) {
        modBus.addListener(PylonRenderer::registerModels);
        modBus.addListener((RegisterClientExtensionsEvent event) -> event.registerItem(new IClientItemExtensions() {
            private PylonRenderer.Carried renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (this.renderer == null) this.renderer = new PylonRenderer.Carried();
                return this.renderer;
            }
        }, Content.BLAZE_PYLON_ITEM.get()));
        modBus.addListener((RegisterColorHandlersEvent.Item event) -> event.register((stack, layer) -> {
            Soul soul = stack.get(Content.SOUL.get());
            int color = soul == null ? 0xB0A8A0 : layer == 0 ? soul.dark() : layer == 1 ? soul.flame() : soul.core();
            return FastColor.ARGB32.opaque(color);
        }, Content.BRISINGR_HEART.get()));
        NeoForge.EVENT_BUS.addListener(PylonRenderer.Carried::tick);
    }

    public static void registerModel(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(MetalModel.LAYER, MetalModel::createLayer);
        event.registerLayerDefinition(MetalModel.BONES, MetalModel::createBones);
        event.registerLayerDefinition(ForgelingRenderer.LAYER, ForgelingRenderer::createLayer);
    }

    private static Headgear headgear(EntityRendererProvider.Context context) {
        return new Headgear(context.getModelSet(), context.getModelManager(), context.getItemInHandRenderer());
    }

    /** The blazes of the game wear the same hats. */
    public static <T extends Blaze> void dress(LivingEntityRenderer<T, BlazeModel<T>> renderer, EntityRendererProvider.Context context) {
        renderer.addLayer(new Headgear.Plain<>(renderer, headgear(context)));
    }

    /** To be called when the player leaves a world. */
    public static void forgetAll() {
        Motion.forgetAll();
        AfterimageRenderer.forgetAll();
        PylonRenderer.forgetAll();
    }

    @Override
    public ResourceLocation getTextureLocation(T mob) {
        return isDoused(mob) || mob instanceof ConstantanFlicker constantan && ConstantanMotions.fire(constantan, 0) < 1 ? DOUSED : this.texture;
    }

    private static boolean isDoused(Mob mob) {
        return mob instanceof Flicker flicker && flicker.isDoused();
    }

    /** The more of it is green, the less of it glows. */
    private static float oxidation(Mob mob) {
        return mob instanceof CopperMob copper ? copper.oxidation() : 0;
    }

    /** How much of its glow is left, from 0 to 1. */
    private static float brightness(Mob mob, float partialTick) {
        return switch (mob) {
            case ElectrumFlicker electrum -> 0.45F + 0.55F * electrum.glow(partialTick);
            case ConstantanFlicker constantan -> ConstantanMotions.fire(constantan, partialTick);
            default -> 1 - oxidation(mob);
        };
    }

    private static float presence(Mob mob, float partialTick) {
        return mob instanceof Veiled veiled ? veiled.presence(partialTick, Minecraft.getInstance().player) : 1;
    }

    @Override
    public void render(T mob, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        this.model.presence = presence(mob, partialTick);
        int hurt = mob.hurtTime;
        // What frees somebody from its lance makes it flash white, and red would win.
        if (mob instanceof MithrilBlaze && mob.moves().is(Move.IMPALE) && mob.moves().phase() == 4) mob.hurtTime = 0;
        super.render(mob, yaw, partialTick, poseStack, buffers, light);
        mob.hurtTime = hurt;
        if (mob.isAlive()) Extras.render(mob, partialTick, poseStack, buffers);
    }

    /** Draws one in a pylon, which does nothing but float there. The origin is in the middle of the ground. */
    void caged(T mob, Pose pose, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        this.model.take(pose);
        this.caged = light;
        int lit = PylonRenderer.lit(light);
        this.model.draw(poseStack, buffers.getBuffer(RenderType.entityCutoutNoCull(this.texture)), lit, OverlayTexture.NO_OVERLAY, -1, MetalModel.Pass.NORMAL);
        // What others have added does not know what to do with somebody who is not in the world.
        for (RenderLayer<T, MetalModel<T>> layer : this.layers) if (layer.getClass().getPackage() == MetalRenderer.class.getPackage()) layer.render(poseStack, buffers, lit, mob, 0, 0, partialTick, age, 0, 0);
        this.caged = -1;
    }

    /** The ones that fade do that on their own terms, whether the game thinks that they are invisible or not. */
    @Override
    @Nullable
    protected RenderType getRenderType(T mob, boolean visible, boolean translucent, boolean glowing) {
        if (!(mob instanceof Veiled) || this.model.presence >= 1 && visible) return super.getRenderType(mob, visible, translucent, glowing);
        if (this.model.presence > 0.02F) return RenderType.entityTranslucent(this.getTextureLocation(mob));
        return glowing ? RenderType.outline(this.getTextureLocation(mob)) : null;
    }

    @Override
    protected float getShadowRadius(T mob) {
        return super.getShadowRadius(mob) * this.model.presence;
    }

    @Override
    protected int getBlockLightLevel(T mob, BlockPos pos) {
        if (!this.embers) return 15;
        int light = super.getBlockLightLevel(mob, pos);
        if (mob instanceof BoneBlaze) return Math.max(light, mob.moves().idle() ? 5 : 9);
        return isDoused(mob) ? light : Math.max(light, (int) ((mob.moves().idle() ? FLICKER_LIGHT : 13) * brightness(mob, 1)));
    }

    @Override
    protected void scale(T mob, PoseStack poseStack, float partialTick) {
        if (this.flicker) poseStack.scale(FLICKER_SCALE, FLICKER_SCALE, FLICKER_SCALE);
    }

    /** The iron Flicker flashes like a creeper just before its fire comes, and a mithril blaze with every pulse. */
    @Override
    protected float getWhiteOverlayProgress(T mob, float partialTick) {
        if (mob instanceof MithrilBlaze mithril) return MithrilMotions.flash(mithril, partialTick);
        if (!(mob instanceof IronFlicker) || !mob.moves().is(Move.BREATH) || mob.moves().phase() != 0) return 0;
        float ticks = mob.moves().ticks(partialTick) - IronFlicker.FLASH;
        return ticks < 0 ? 0 : Math.max(0, Mth.sin(ticks * Mth.TWO_PI / 5 - 0.6F)) * 0.9F;
    }

    /** The green on copper, which spreads until nothing else is left. It does not glow. */
    private static class Patina<T extends Mob & MetalMob> extends RenderLayer<T, MetalModel<T>> {
        private static final int STAGES = 8;
        private final MetalRenderer<T> renderer;
        private final RenderType[] stages = new RenderType[STAGES];
        private final RenderType blank;

        Patina(MetalRenderer<T> renderer, String name) {
            super(renderer);
            this.renderer = renderer;
            for (int i = 0; i < STAGES; i++) this.stages[i] = RenderType.entityTranslucent(TheBrine.id(name + "_patina_" + (i + 1) + ".png"));
            this.blank = RenderType.entityCutoutNoCull(TheBrine.id(name + "_blank.png"));
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource buffers, int light, T mob, float limbSwing, float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
            float stage = oxidation(mob) * STAGES;
            if (stage <= 0 || mob.isInvisible()) return;
            int real = this.renderer.caged >= 0 ? this.renderer.caged : LevelRenderer.getLightColor(mob.level(), BlockPos.containing(mob.getEyePosition(partialTick))), overlay = LivingEntityRenderer.getOverlayCoords(mob, 0), full = (int) stage;
            if (full > 0) this.getParentModel().draw(poseStack, buffers.getBuffer(this.stages[full - 1]), real, overlay, -1, MetalModel.Pass.NORMAL);
            // The next spots fade in.
            if (full < STAGES) this.getParentModel().draw(poseStack, buffers.getBuffer(this.stages[full]), real, overlay, FastColor.ARGB32.color((int) (255 * (stage - full)), -1), MetalModel.Pass.NORMAL);
            if (CopperMotions.isBlank(mob)) this.getParentModel().draw(poseStack, buffers.getBuffer(this.blank), real, overlay, -1, MetalModel.Pass.NORMAL);
        }
    }

    /** Those of tin have nothing but white in their eyes while a bronze blaze rings in their heads. */
    private static class Staring<T extends Mob & MetalMob> extends RenderLayer<T, MetalModel<T>> {
        private static final RenderType WHITE = RenderType.eyes(TheBrine.id("textures/entity/metal/tin_trance.png"));

        Staring(MetalRenderer<T> renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource buffers, int light, T mob, float limbSwing, float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
            float white = mob instanceof TinMob tin ? tin.trance().white(partialTick) : 0;
            if (white > 0.02F && !mob.isInvisible()) this.getParentModel().draw(poseStack, buffers.getBuffer(WHITE), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.colorFromFloat(1, white, white, white), MetalModel.Pass.HEAD);
        }
    }

    /** An aluminum blaze without any air: nobody looks out of its eyes. */
    private static class Breathless<T extends Mob & MetalMob> extends RenderLayer<T, MetalModel<T>> {
        private final RenderType blank;

        Breathless(MetalRenderer<T> renderer, String name) {
            super(renderer);
            this.blank = RenderType.entityCutoutNoCull(TheBrine.id(name + "_blank.png"));
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource buffers, int light, T mob, float limbSwing, float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
            if (mob.isInvisible() || !(mob instanceof AluminumBlaze blaze) || blaze.fallen(partialTick) < 0.85F) return;
            this.getParentModel().draw(poseStack, buffers.getBuffer(this.blank), light, LivingEntityRenderer.getOverlayCoords(mob, 0), -1, MetalModel.Pass.HEAD);
        }
    }

    /** A constantan Flicker without a fire: nobody looks out of its eyes at first, and its metal only comes back with the fire. */
    private static class Rekindled<T extends Mob & MetalMob> extends RenderLayer<T, MetalModel<T>> {
        private final RenderType blank, metal;

        Rekindled(MetalRenderer<T> renderer, String name) {
            super(renderer);
            this.blank = RenderType.entityCutoutNoCull(TheBrine.id(name + "_blank.png"));
            this.metal = RenderType.entityTranslucent(TheBrine.id(name + ".png"));
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource buffers, int light, T mob, float limbSwing, float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
            if (mob.isInvisible() || !(mob instanceof ConstantanFlicker flicker)) return;
            int overlay = LivingEntityRenderer.getOverlayCoords(mob, 0);
            float fire = ConstantanMotions.fire(flicker, partialTick);
            if (ConstantanMotions.isBlank(flicker)) this.getParentModel().draw(poseStack, buffers.getBuffer(this.blank), light, overlay, -1, MetalModel.Pass.NORMAL);
            else if (fire > 0 && fire < 1) this.getParentModel().draw(poseStack, buffers.getBuffer(this.metal), light, overlay, FastColor.ARGB32.color((int) (255 * fire), -1), MetalModel.Pass.NORMAL);
        }
    }

    /** The rods of an invar Flicker that look like those of somebody else. */
    private static class Borrowed<T extends Mob & MetalMob> extends RenderLayer<T, MetalModel<T>> {
        private record Look(RenderType metal, RenderType heat, RenderType glow) {
        }

        private final Map<Metal, Look> looks = new EnumMap<>(Metal.class);

        Borrowed(MetalRenderer<T> renderer) {
            super(renderer);
            for (Metal metal : Metal.values()) {
                String name = "textures/entity/metal/" + metal.getSerializedName() + "_flicker";
                this.looks.put(metal, new Look(RenderType.entityCutoutNoCull(TheBrine.id(name + ".png")), RenderType.entityTranslucentEmissive(TheBrine.id(name + "_heat.png")), RenderType.eyes(TheBrine.id(name + "_glow.png"))));
            }
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource buffers, int light, T mob, float limbSwing, float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
            if (!(mob instanceof InvarFlicker invar) || mob.isInvisible() || invar.isDoused()) return;
            MetalModel<T> model = this.getParentModel();
            int own = model.mask, overlay = LivingEntityRenderer.getOverlayCoords(mob, 0);
            for (int rod = 0; rod < InvarFlicker.RODS; rod++) {
                Metal metal = invar.copied(rod);
                if (metal == null) continue;
                Look look = this.looks.get(metal);
                model.mask = 1 << rod;
                model.draw(poseStack, buffers.getBuffer(look.metal), light, overlay, -1, MetalModel.Pass.NORMAL);
                model.draw(poseStack, buffers.getBuffer(look.heat), LightTexture.FULL_BRIGHT, overlay, -1, MetalModel.Pass.HEAT);
                int brightness = (int) (255 * (0.78F + 0.2F * Mth.sin(age * 0.19F + rod * 1.9F)));
                model.draw(poseStack, buffers.getBuffer(look.glow), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color(255, brightness, brightness, brightness), MetalModel.Pass.NORMAL);
            }
            model.mask = own;
        }
    }

    /** The head of a bone blaze is that of a skeleton, however those look in the resource pack at hand. */
    private static class Skull extends RenderLayer<BoneBlaze, MetalModel<BoneBlaze>> {
        private static final RenderType SKELETON = RenderType.entityCutoutNoCull(ResourceLocation.withDefaultNamespace("textures/entity/skeleton/skeleton.png"));

        Skull(MetalRenderer<BoneBlaze> renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource buffers, int light, BoneBlaze mob, float limbSwing, float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
            if (!mob.isInvisible()) this.getParentModel().draw(poseStack, buffers.getBuffer(SKELETON), light, LivingEntityRenderer.getOverlayCoords(mob, 0), -1, MetalModel.Pass.HEAD);
        }
    }

    /** The head of a uranium blaze that is about to blow up. */
    private static class Whiteout<T extends Mob & MetalMob> extends RenderLayer<T, MetalModel<T>> {
        private static final RenderType WHITE = RenderType.eyes(TheBrine.id("textures/entity/metal/uranium_blaze_white.png"));

        Whiteout(MetalRenderer<T> renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource buffers, int light, T mob, float limbSwing, float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
            float white = mob instanceof UraniumBlaze uranium ? UraniumMotions.whiteness(uranium, partialTick) : 0;
            // This is light that gets added, so nothing shades it, and there is less of it the darker it is.
            if (white > 0.02F && !mob.isInvisible()) this.getParentModel().draw(poseStack, buffers.getBuffer(WHITE), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.colorFromFloat(1, white, white, white), MetalModel.Pass.HEAD);
        }
    }

    /** What glows: the embers of a Flicker, the heat of an attack, and the rods that have gone cold. */
    private static class Fire<T extends Mob & MetalMob> extends RenderLayer<T, MetalModel<T>> {
        private final MetalRenderer<T> renderer;
        private final RenderType heat;
        @Nullable
        private final RenderType embers, dull;

        Fire(MetalRenderer<T> renderer, String name) {
            super(renderer);
            this.renderer = renderer;
            this.heat = RenderType.entityTranslucentEmissive(TheBrine.id(name + "_heat.png"));
            this.embers = renderer.embers ? RenderType.eyes(TheBrine.id(name + "_glow.png")) : null;
            this.dull = renderer.embers ? null : RenderType.entityTranslucent(TheBrine.id(name + "_dull.png"));
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource buffers, int light, T mob, float limbSwing, float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
            MetalModel<T> model = this.getParentModel();
            if (isDoused(mob) || model.presence <= 0.02F || mob.isInvisible() && !(mob instanceof Veiled)) return;
            int overlay = LivingEntityRenderer.getOverlayCoords(mob, this.renderer.getWhiteOverlayProgress(mob, partialTick));
            if (this.dull != null) model.draw(poseStack, buffers.getBuffer(this.dull), light, overlay, -1, MetalModel.Pass.DULL);
            model.draw(poseStack, buffers.getBuffer(this.heat), LightTexture.FULL_BRIGHT, overlay, -1, MetalModel.Pass.HEAT);
            if (this.embers != null) this.glow(poseStack, buffers, mob, partialTick, age);
            if (Rainbow.isOn(mob)) model.draw(poseStack, buffers.getBuffer(Rainbow.of(mob)), LightTexture.FULL_BRIGHT, overlay, Rainbow.color(mob, partialTick, brightness(mob, partialTick)), MetalModel.Pass.RAINBOW);
        }

        private void glow(PoseStack poseStack, MultiBufferSource buffers, T mob, float partialTick, float age) {
            MetalModel<T> model = this.getParentModel();
            // Never quite still, like those of the plain Flicker.
            float wobble = age + mob.getId() * 7;
            float glow = 0.72F + 0.12F * Mth.sin(wobble * 0.13F) + 0.09F * Mth.sin(wobble * 0.41F) + 0.07F * Mth.sin(wobble * 1.07F);
            int brightness = (int) (255 * Math.min(glow, 1) * model.presence * brightness(mob, partialTick));
            model.draw(poseStack, buffers.getBuffer(this.embers), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color(255, brightness, brightness, brightness), MetalModel.Pass.NORMAL);
        }
    }
}
