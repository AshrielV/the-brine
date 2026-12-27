package io.github.ashrielv.thebrine;

import io.github.ashrielv.thebrine.client.TheBrineClient;
import io.github.ashrielv.thebrine.data.Attached;
import io.github.ashrielv.thebrine.data.Blows;
import io.github.ashrielv.thebrine.data.Deflection;
import io.github.ashrielv.thebrine.data.Game;
import io.github.ashrielv.thebrine.effect.BubbledEffect;
import io.github.ashrielv.thebrine.effect.PinnedEffect;
import io.github.ashrielv.thebrine.entity.Allegiance;
import io.github.ashrielv.thebrine.entity.BlazeCooling;
import io.github.ashrielv.thebrine.entity.Brine;
import io.github.ashrielv.thebrine.entity.Flicker;
import io.github.ashrielv.thebrine.kindle.Kindle;
import io.github.ashrielv.thebrine.kindle.Scorchling;
import io.github.ashrielv.thebrine.kindle.Sparkling;
import io.github.ashrielv.thebrine.metal.AluminumBlaze;
import io.github.ashrielv.thebrine.metal.BoneBlaze;
import io.github.ashrielv.thebrine.metal.CopperBlaze;
import io.github.ashrielv.thebrine.metal.ForceField;
import io.github.ashrielv.thebrine.metal.Forged;
import io.github.ashrielv.thebrine.metal.Forgeling;
import io.github.ashrielv.thebrine.metal.GuardNote;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Orders;
import io.github.ashrielv.thebrine.metal.Raised;
import io.github.ashrielv.thebrine.metal.Strength;
import io.github.ashrielv.thebrine.metal.TinRod;
import io.github.ashrielv.thebrine.metal.Truce;
import io.github.ashrielv.thebrine.metal.ZincBlaze;
import io.github.ashrielv.thebrine.metal.ZincFlicker;
import io.github.ashrielv.thebrine.pet.Taming;
import io.github.ashrielv.thebrine.ruin.RuinGuards;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod(TheBrine.MODID)
public final class TheBrine {
    public static final String MODID = "the_brine";

    public TheBrine() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        Content.register(modBus);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        Attached.listen(MinecraftForge.EVENT_BUS);
        if (FMLEnvironment.dist == Dist.CLIENT) TheBrineClient.begin(modBus);

        modBus.addListener((EntityAttributeCreationEvent event) -> {
            event.put(Content.BRINE.get(), Brine.createAttributes().build());
            event.put(Content.FLICKER.get(), Flicker.createAttributes().build());
            event.put(Content.SPARKLING.get(), Sparkling.createAttributes().build());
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
        modBus.addListener((SpawnPlacementRegisterEvent event) -> {
            event.register(Content.BRINE.get(), SpawnPlacements.Type.IN_WATER,
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Brine::checkSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE);
            event.register(Content.FLICKER.get(), SpawnPlacements.Type.IN_LAVA,
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Flicker::checkSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE);
            event.register(Content.SCORCHLING.get(), SpawnPlacements.Type.ON_GROUND,
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Scorchling::checkSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE);
        });
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
                event.accept(Content.BRINE_SPAWN_EGG.get());
                event.accept(Content.SPARKLING_SPAWN_EGG.get());
                event.accept(Content.SCORCHLING_SPAWN_EGG.get());
                event.accept(Content.KINDLE_SPAWN_EGG.get());
                event.accept(Content.FLICKER_SPAWN_EGG.get());
                for (Metal metal : Metal.values()) Content.eggs(metal).forEach(event::accept);
            }
            if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) event.accept(Content.OXIDIZED_PILE_ITEM.get());
            if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
                event.accept(Content.BRINE_ROD.get());
                event.accept(Content.FLICKERING_ROD.get());
            }
        });

        Blows.listen(MinecraftForge.EVENT_BUS);
        Game.listen(MinecraftForge.EVENT_BUS);
        PinnedEffect.listen(MinecraftForge.EVENT_BUS);
        Deflection.listen(MinecraftForge.EVENT_BUS);
        Allegiance.listen(MinecraftForge.EVENT_BUS);
        RuinGuards.listen(MinecraftForge.EVENT_BUS);
        BubbledEffect.listen(MinecraftForge.EVENT_BUS);
        Taming.listen(MinecraftForge.EVENT_BUS);
        BlazeCooling.listen(MinecraftForge.EVENT_BUS);
        Truce.listen(MinecraftForge.EVENT_BUS);
        CopperBlaze.listen();
        ZincFlicker.listen(MinecraftForge.EVENT_BUS);
        ZincBlaze.listen(MinecraftForge.EVENT_BUS);
        Orders.listen(MinecraftForge.EVENT_BUS);
        Raised.listen(MinecraftForge.EVENT_BUS);
        GuardNote.listen(MinecraftForge.EVENT_BUS);
        ForceField.listen(MinecraftForge.EVENT_BUS);
        Forged.listen(MinecraftForge.EVENT_BUS);
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(MODID, path);
    }
}
