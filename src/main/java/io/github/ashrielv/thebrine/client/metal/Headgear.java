package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import io.github.ashrielv.thebrine.compat.Curio;
import io.github.ashrielv.thebrine.metal.MetalMob;
import io.github.ashrielv.thebrine.metal.Veiled;
import io.github.ashrielv.thebrine.pet.Outfit;
import net.minecraft.client.model.BlazeModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import top.theillusivec4.curios.api.client.CuriosRendererRegistry;

import java.util.HashSet;
import java.util.Set;

/**
 * What a blaze has on its head. Everything that players can wear is made for the head of a player, which is just as large, so there is a player
 * here who never moves and whose head is always where that of the blaze is. The game, or Curios, does the rest.
 */
final class Headgear {
    private static final Logger LOG = LogUtils.getLogger();
    /** Hats that only fit players, for whatever reason. Those are drawn like any other item. */
    private static final Set<Item> UNFIT = new HashSet<>();

    private final ItemInHandRenderer items;
    private final RenderLayerParent<LivingEntity, HumanoidModel<LivingEntity>> stand;
    private final HumanoidArmorLayer<LivingEntity, HumanoidModel<LivingEntity>, HumanoidModel<LivingEntity>> helmets;
    private final CustomHeadLayer<LivingEntity, HumanoidModel<LivingEntity>> others;

    Headgear(EntityModelSet models, ModelManager manager, ItemInHandRenderer items) {
        this.items = items;
        HumanoidModel<LivingEntity> model = new PlayerModel<>(models.bakeLayer(ModelLayers.PLAYER), false);
        // Models are children unless somebody says otherwise.
        model.young = false;
        this.stand = new RenderLayerParent<>() {
            @Override
            public HumanoidModel<LivingEntity> getModel() {
                return model;
            }

            @Override
            public ResourceLocation getTextureLocation(LivingEntity entity) {
                return ResourceLocation.withDefaultNamespace("textures/entity/blaze.png");
            }
        };
        this.helmets = new HumanoidArmorLayer<>(this.stand, new HumanoidModel<>(models.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)), new HumanoidModel<>(models.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), manager);
        this.others = new CustomHeadLayer<>(this.stand, models, items);
    }

    /** @param poseStack at the middle of its head, turned like that, in blocks, with y pointing down */
    void render(LivingEntity mob, PoseStack poseStack, MultiBufferSource buffers, int light, float partialTick, float age) {
        ItemStack hat = mob.getItemBySlot(EquipmentSlot.HEAD);
        if (hat.isEmpty()) return;
        // Whatever goes wrong in there cannot leave this one in disorder.
        PoseStack own = new PoseStack();
        own.last().pose().set(poseStack.last().pose());
        own.last().normal().set(poseStack.last().normal());
        // From the middle of the head to the neck.
        own.translate(0, 0.25F, 0);
        if (UNFIT.contains(hat.getItem())) {
            this.plain(mob, hat, own, buffers, light);
            return;
        }
        try {
            boolean helmet = Outfit.isHelmet(hat, mob);
            if (!helmet && Curio.LOADED && Curios.render(this.stand, mob, hat, own, buffers, light, partialTick, age)) return;
            this.helmets.render(own, buffers, light, mob, 0, 0, partialTick, age, 0, 0);
            this.others.render(own, buffers, light, mob, 0, 0, partialTick, age, 0, 0);
        } catch (RuntimeException | LinkageError e) {
            UNFIT.add(hat.getItem());
            LOG.warn("{} does not know how to sit on a blaze", hat.getItem(), e);
        }
    }

    private void plain(LivingEntity mob, ItemStack hat, PoseStack poseStack, MultiBufferSource buffers, int light) {
        CustomHeadLayer.translateToHead(poseStack, false);
        this.items.renderItem(mob, hat, ItemDisplayContext.HEAD, false, poseStack, buffers, light);
    }

    /** Only loaded while Curios is there. */
    private static final class Curios {
        static boolean render(RenderLayerParent<LivingEntity, HumanoidModel<LivingEntity>> stand, LivingEntity mob, ItemStack hat, PoseStack poseStack, MultiBufferSource buffers, int light, float partialTick, float age) {
            var renderer = CuriosRendererRegistry.getRenderer(hat.getItem());
            renderer.ifPresent(known -> known.render(hat, Curio.worn(mob), poseStack, stand, buffers, light, 0, 0, partialTick, age, 0, 0));
            return renderer.isPresent();
        }
    }

    /** For the blazes of the game. */
    static final class Plain<T extends Blaze> extends RenderLayer<T, BlazeModel<T>> {
        private final Headgear headgear;

        Plain(RenderLayerParent<T, BlazeModel<T>> parent, Headgear headgear) {
            super(parent);
            this.headgear = headgear;
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource buffers, int light, T blaze, float limbSwing, float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
            if (blaze.isInvisible() || blaze.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) return;
            poseStack.pushPose();
            this.getParentModel().root().getChild("head").translateAndRotate(poseStack);
            this.headgear.render(blaze, poseStack, buffers, light, partialTick, age);
            poseStack.popPose();
        }
    }

    /** For those of a metal, whose heads can be anywhere. */
    static final class Metallic<T extends Mob & MetalMob> extends RenderLayer<T, MetalModel<T>> {
        /** Nobody can fade a hat, so it is gone when less than this much of the blaze is left. */
        private static final float VISIBLE = 0.45F;
        private final Headgear headgear;

        Metallic(RenderLayerParent<T, MetalModel<T>> parent, Headgear headgear) {
            super(parent);
            this.headgear = headgear;
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource buffers, int light, T mob, float limbSwing, float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
            MetalModel<T> model = this.getParentModel();
            Pose.Part head = model.pose.head();
            if (mob.getItemBySlot(EquipmentSlot.HEAD).isEmpty() || model.presence < VISIBLE || head.size < 0.05F || (model.mask >> model.pose.rods & 1) == 0 || mob.isInvisible() && !(mob instanceof Veiled)) return;
            poseStack.pushPose();
            seat(poseStack, head);
            this.headgear.render(mob, poseStack, buffers, light, partialTick, age);
            poseStack.popPose();
        }
    }

    /** To the middle of this head, from the origin of its model. */
    static void seat(PoseStack poseStack, Pose.Part head) {
        poseStack.translate(head.at.x / 16, head.at.y / 16, head.at.z / 16);
        poseStack.mulPose(head.turn);
        poseStack.scale(head.size, head.size * head.stretch, head.size);
    }
}
