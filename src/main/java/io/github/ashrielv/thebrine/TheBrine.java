package io.github.ashrielv.thebrine;

import io.github.ashrielv.thebrine.compat.CreateMod;
import io.github.ashrielv.thebrine.compat.Forces;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.compat.Tethers;
import io.github.ashrielv.thebrine.deck.BubblePylon;
import io.github.ashrielv.thebrine.deck.EnchantedBubble;
import io.github.ashrielv.thebrine.effect.BubbledEffect;
import io.github.ashrielv.thebrine.entity.Allegiance;
import io.github.ashrielv.thebrine.entity.BlazeCooling;
import io.github.ashrielv.thebrine.entity.Brine;
import io.github.ashrielv.thebrine.entity.Flicker;
import io.github.ashrielv.thebrine.hood.BlazeHood;
import io.github.ashrielv.thebrine.kindle.Kindle;
import io.github.ashrielv.thebrine.kindle.Scorchling;
import io.github.ashrielv.thebrine.kindle.Sparkling;
import io.github.ashrielv.thebrine.metal.AluminumBlaze;
import io.github.ashrielv.thebrine.metal.Bastion;
import io.github.ashrielv.thebrine.metal.BoneBlaze;
import io.github.ashrielv.thebrine.metal.Breakage;
import io.github.ashrielv.thebrine.metal.CharNews;
import io.github.ashrielv.thebrine.metal.CopperBlaze;
import io.github.ashrielv.thebrine.metal.Encore;
import io.github.ashrielv.thebrine.metal.Fencer;
import io.github.ashrielv.thebrine.metal.ForceField;
import io.github.ashrielv.thebrine.metal.Forged;
import io.github.ashrielv.thebrine.metal.ForgedArms;
import io.github.ashrielv.thebrine.metal.Forgeling;
import io.github.ashrielv.thebrine.metal.GuardNote;
import io.github.ashrielv.thebrine.metal.Lookout;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Orders;
import io.github.ashrielv.thebrine.metal.PatternMenu;
import io.github.ashrielv.thebrine.metal.Raised;
import io.github.ashrielv.thebrine.metal.Strength;
import io.github.ashrielv.thebrine.metal.Thrift;
import io.github.ashrielv.thebrine.metal.TinRod;
import io.github.ashrielv.thebrine.metal.Truce;
import io.github.ashrielv.thebrine.metal.Turret;
import io.github.ashrielv.thebrine.metal.UraniumCannon;
import io.github.ashrielv.thebrine.metal.ZincBlaze;
import io.github.ashrielv.thebrine.metal.ZincFlicker;
import io.github.ashrielv.thebrine.pet.BlazePylon;
import io.github.ashrielv.thebrine.pet.PylonNews;
import io.github.ashrielv.thebrine.pet.Taming;
import io.github.ashrielv.thebrine.prism.BlazePrism;
import io.github.ashrielv.thebrine.prism.PrismEntity;
import io.github.ashrielv.thebrine.ruin.RuinGuards;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.minecraft.world.item.ItemStack;
import io.github.ashrielv.thebrine.pet.Soul;

@Mod(TheBrine.MODID)
public final class TheBrine {
    public static final String MODID = "the_brine";

    public TheBrine(IEventBus modBus, ModContainer container) {
        Content.register(modBus);
        container.registerConfig(ModConfig.Type.COMMON, Config.SPEC);

        modBus.addListener((EntityAttributeCreationEvent event) -> {
            event.put(Content.BRINE.get(), Brine.createAttributes().build());
            event.put(Content.FLICKER.get(), Flicker.createAttributes().build());
            event.put(Content.SPARKLING.get(), Sparkling.createAttributes().build());
            event.put(Content.SOUL_SPARKLING.get(), Sparkling.createAttributes().build());
            event.put(Content.SCORCHLING.get(), Scorchling.createAttributes().build());
            event.put(Content.KINDLE.get(), Kindle.createAttributes().build());
            event.put(Content.TIN_ROD.get(), TinRod.createAttributes().build());
            event.put(Content.FORGELING.get(), Forgeling.createAttributes().build());
            event.put(Content.BONE_BLAZE.get(), BoneBlaze.createAttributes().build());
            for (Metal metal : Metal.values()) {
                event.put(Content.flicker(metal), Strength.ofFlicker(metal).build());
                event.put(Content.blaze(metal), Strength.ofBlaze(metal).build());
            }
        });
        modBus.addListener((RegisterSpawnPlacementsEvent event) -> {
            event.register(Content.BRINE.get(), SpawnPlacementTypes.IN_WATER,
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Brine::checkSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
            event.register(Content.FLICKER.get(), SpawnPlacementTypes.IN_LAVA,
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Flicker::checkSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
            event.register(Content.SCORCHLING.get(), SpawnPlacementTypes.ON_GROUND,
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Scorchling::checkSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        });
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
                event.accept(Content.BRINE_SPAWN_EGG.get());
                event.accept(Content.SPARKLING_SPAWN_EGG.get());
                event.accept(Content.SOUL_SPARKLING_SPAWN_EGG.get());
                event.accept(Content.SCORCHLING_SPAWN_EGG.get());
                event.accept(Content.KINDLE_SPAWN_EGG.get());
                event.accept(Content.FLICKER_SPAWN_EGG.get());
                for (Metal metal : Metal.values()) Content.eggs(metal).forEach(event::accept);
            }
            if (event.getTabKey() == CreativeModeTabs.COMBAT) for (Metal metal : Metal.values()) ForgedArms.of(metal).forEach(event::accept);
            if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
                event.accept(Content.OXIDIZED_PILE_ITEM.get());
                event.accept(Content.BLAZE_PYLON_ITEM.get());
                event.accept(Content.BLAZE_PRISM_ITEM.get());
                event.accept(Content.BLAZE_HOOD_ITEM.get());
                event.accept(Content.COMBINERATOR_ITEM.get());
                event.accept(Content.CAGED_PIPE_ITEM.get());
                event.accept(Content.COILED_PIPE_ITEM.get());
                event.accept(Content.FOOLGLASS_ITEM.get());
                event.accept(Soul.fill(new ItemStack(Content.FOOLGLASS_ITEM.get()), Content.SPARKLING.get()));
                event.accept(Soul.fill(new ItemStack(Content.FOOLGLASS_ITEM.get()), Content.SOUL_SPARKLING.get()));
                event.accept(Content.FLICKERING_HELM_ITEM.get());
                event.accept(Content.BUBBLE_PYLON_ITEM.get());
                if (SubLevels.isLoaded()) {
                    event.accept(Content.BUBBLE_CORE_ITEM.get());
                    event.accept(Content.SEAFARERS_WAND.get());
                }
                Tethers.addItems(event::accept);
            }
            if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
                event.accept(Content.BRINE_ROD.get());
                event.accept(Content.FLICKERING_ROD.get());
            }
        });

        modBus.addListener((RegisterPayloadHandlersEvent event) -> event.registrar("1").optional().playToClient(PylonNews.TYPE, PylonNews.STREAM_CODEC, (news, context) -> news.handle(context.player()))
                .playToClient(CharNews.TYPE, CharNews.STREAM_CODEC, (news, context) -> news.handle(context.player()))
                .playToServer(PatternMenu.Choice.TYPE, PatternMenu.Choice.STREAM_CODEC, (choice, context) -> choice.handle(context.player())));
        CreateMod.listen(modBus, NeoForge.EVENT_BUS);
        Tethers.listen(modBus, NeoForge.EVENT_BUS);

        Forces.listen(NeoForge.EVENT_BUS);
        Allegiance.listen(NeoForge.EVENT_BUS);
        RuinGuards.listen(NeoForge.EVENT_BUS);
        BubbledEffect.listen(NeoForge.EVENT_BUS);
        Taming.listen(NeoForge.EVENT_BUS);
        BlazeCooling.listen(NeoForge.EVENT_BUS);
        Truce.listen(NeoForge.EVENT_BUS);
        CopperBlaze.listen(NeoForge.EVENT_BUS);
        ZincFlicker.listen(NeoForge.EVENT_BUS);
        ZincBlaze.listen(NeoForge.EVENT_BUS);
        AluminumBlaze.listen(NeoForge.EVENT_BUS);
        Orders.listen(NeoForge.EVENT_BUS);
        Raised.listen(NeoForge.EVENT_BUS);
        UraniumCannon.listen(NeoForge.EVENT_BUS);
        GuardNote.listen(NeoForge.EVENT_BUS);
        Encore.listen(NeoForge.EVENT_BUS);
        ForceField.listen(NeoForge.EVENT_BUS);
        Forged.listen(NeoForge.EVENT_BUS);
        Lookout.listen(NeoForge.EVENT_BUS);
        Turret.listen(NeoForge.EVENT_BUS);
        Thrift.listen(NeoForge.EVENT_BUS);
        Bastion.listen(NeoForge.EVENT_BUS);
        Fencer.listen(NeoForge.EVENT_BUS);
        Breakage.listen(NeoForge.EVENT_BUS);
        BlazePylon.listen(NeoForge.EVENT_BUS);
        BlazePrism.listen(NeoForge.EVENT_BUS);
        BlazeHood.listen(NeoForge.EVENT_BUS);
        BubblePylon.listen(NeoForge.EVENT_BUS);
        if (SubLevels.isLoaded()) {
            EnchantedBubble.listen(NeoForge.EVENT_BUS);
            modBus.addListener((RegisterCapabilitiesEvent event) -> event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, Content.BUBBLE_CORE_ENTITY.get(), (core, side) -> core.tank()));
        }
        modBus.addListener(PrismEntity::register);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
