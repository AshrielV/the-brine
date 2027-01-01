package io.github.ashrielv.thebrine.mixin.compat;

import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Leaves out the mixins for mods that are not there, so that nothing in the log complains about missing classes. */
public final class Wanted implements IMixinConfigPlugin {
    /** For the blood of Cruor, which is all on the client. */
    private static final List<String> CRUOR = List.of("BloodTypes", "StainMesher", "Droplets", "Bit", "Ripple", "Clouds", "PlantBlood", "WoundLayer", "LayerWounds", "Coat", "GearBlood");

    private static boolean isLoaded(String mod) {
        return LoadingModList.get().getModFileById(mod) != null;
    }

    @Override
    public boolean shouldApplyMixin(String target, String mixin) {
        return true;
    }

    @Override
    public List<String> getMixins() {
        List<String> wanted = new ArrayList<>();
        boolean client = FMLLoader.getDist().isClient();
        if (isLoaded("legendarysurvivaloverhaul")) wanted.addAll(List.of("WetnessMixin", "HotBlockMixin"));
        if (isLoaded("create")) wanted.addAll(List.of("ContraptionMixin", "ArmPointInvoker", "BlazePylonMixin", "BoilerMixin", "BasinMixin", "BurnerMixin", "MachineBreakageMixin", "SeatMixin"));
        if (isLoaded("create") && client) wanted.addAll(List.of("BurnerRendererMixin", "BurnerVisualMixin", "SchematicHandlerMixin", "PonderMixin"));
        if (isLoaded("embers")) wanted.add("EmberCellMixin");
        if (isLoaded("embers") && isLoaded("create")) wanted.add("EmberPylonMixin");
        if (isLoaded("createaddition")) wanted.add("LiquidBurnerMixin");
        if (isLoaded("create_connected")) wanted.add("VesselBoilerMixin");
        if (isLoaded("createbigcannons")) wanted.addAll(List.of("CannonExplosionMixin", "ShellMixin"));
        if (isLoaded("alexscaves")) wanted.addAll(List.of("NuclearExplosionMixin", "CaveExplosionMixin", "TremorzillaMixin", "LuxtructosaurusMixin", "SauropodMixin"));
        if (isLoaded("sable") && client) wanted.addAll(List.of("ShaderCloakMixin", "ShipBlocksCloakMixin", "ShipCloakMixin", "EntityCloakMixin", "BlockEntityCloakMixin", "ParticleCloakMixin"));
        if (isLoaded("sable") && isLoaded("create") && client) wanted.addAll(List.of("FlywheelCloakMixin", "ContraptionCloakMixin"));
        if (isLoaded("sable") && isLoaded("create")) wanted.addAll(List.of("BlazeTetherMixin", "MovedBlocksMixin", "ShotRangeMixin"));
        if (isLoaded("sable") && isLoaded("create") && client) wanted.addAll(List.of("ShotCameraMixin", "ShotMouseMixin"));
        if (isLoaded("sable")) wanted.addAll(List.of("BubbleMassMixin", "BubbleKnockMixin", "JointMixin"));
        if (isLoaded("sable") && isLoaded("simulated")) wanted.addAll(List.of("AssemblerMixin", "DisassemblyMixin"));
        if (isLoaded("sable") && client) wanted.addAll(List.of("ShrinkingMixin", "ShrinkingBlocksMixin"));
        if (isLoaded("sable") && isLoaded("thick_air")) wanted.add("ThickAirMixin");
        if (isLoaded("sable") && isLoaded("create_submarine")) wanted.add("PressureMixin");
        if (isLoaded("sable") && isLoaded("create_submarine") && client) wanted.add("BubbleSodiumMixin");
        if (isLoaded("irons_artifice")) wanted.add("BulletMixin");
        if (isLoaded("modulargolems")) wanted.addAll(List.of("GolemPathMixin", "GolemCardMixin"));
        if (isLoaded("cruor") && client) for (String name : CRUOR) wanted.add("cruor." + name + "Mixin");
        return wanted;
    }

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public void acceptTargets(Set<String> targets, Set<String> others) {
    }

    @Override
    public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {
    }

    @Override
    public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {
    }
}
