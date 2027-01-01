package io.github.ashrielv.thebrine.client.ponder;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.compat.Tethers;
import io.github.ashrielv.thebrine.compat.tether.TetherParts;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.pet.Soul;
import net.createmod.ponder.api.registration.MultiTagBuilder;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.registration.PonderTagRegistrationHelper;
import net.createmod.ponder.foundation.PonderIndex;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.PonderStoryBoardEntry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** What there is to ponder about. It comes with Create, and so do the blocks that all of this is about. */
public final class Ponders implements PonderPlugin {
    private static final ResourceLocation BLAZES = TheBrine.id("blazes");

    private Ponders() {
    }

    public static void register() {
        PonderIndex.addPlugin(new Ponders());
    }

    /** What there is to see about this very pylon, after what there is about all of them. */
    public static List<PonderScene> about(ItemStack stack, List<PonderScene> scenes) {
        Soul soul = stack.is(Content.BLAZE_PYLON_ITEM.get()) && Tethers.isLoaded() ? stack.get(Content.SOUL.get()) : null;
        if (soul == null || soul.metal() != Metal.LEAD) return scenes;
        List<PonderScene> all = new ArrayList<>(scenes);
        all.addAll(gyroscope());
        return all;
    }

    /** It is not in the index, as that only knows blocks and not who is in them. */
    public static List<PonderScene> gyroscope() {
        return PonderIndex.getSceneAccess().compile(List.of(new PonderStoryBoardEntry(PylonScenes::gyroscope, TheBrine.MODID, "blaze_pylon/gyroscope", Content.BLAZE_PYLON.getId())));
    }

    @Override
    public String getModId() {
        return TheBrine.MODID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(Content.BLAZE_PYLON.getId()).addStoryBoard("blaze_pylon/catching", PylonScenes::catching, BLAZES).addStoryBoard("blaze_pylon/working", PylonScenes::working);
        helper.forComponents(Content.BLAZE_PRISM.getId()).addStoryBoard("blaze_prism/rising", PylonScenes::rising, BLAZES).addStoryBoard("blaze_prism/connecting", PylonScenes::connecting);
        helper.forComponents(Content.FLICKERING_ROD.getId()).addStoryBoard("flickering_rod/pool", FlickerScenes::taming, BLAZES).addStoryBoard("flickering_rod/pool", FlickerScenes::metals).addStoryBoard("flickering_rod/hearth", FlickerScenes::kindles);
        if (Tethers.isLoaded()) Turrets.scenes(helper);
    }

    @Override
    public void registerTags(PonderTagRegistrationHelper<ResourceLocation> helper) {
        helper.registerTag(BLAZES).addToIndex().item(Content.FLICKERING_ROD.get()).title("Blazes at Work").description("Tame blazes, and what they do for you").register();
        MultiTagBuilder.Tag<ResourceLocation> tag = helper.addToTag(BLAZES).add(Content.FLICKERING_ROD.getId()).add(Content.BLAZE_PYLON.getId()).add(Content.BLAZE_PRISM.getId()).add(Content.BLAZE_HOOD.getId()).add(Content.COMBINERATOR.getId()).add(Content.CAGED_PIPE.getId()).add(Content.COILED_PIPE.getId());
        if (Tethers.isLoaded()) Turrets.tag(tag);
    }

    /** These blocks are only there with Sable. */
    private static final class Turrets {
        static void scenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
            helper.forComponents(TetherParts.BLAZE_TETHER.getId()).addStoryBoard("blaze_tether/turret", TetherScenes::building, BLAZES).addStoryBoard("blaze_tether/turret", TetherScenes::aiming);
            helper.forComponents(TetherParts.TETHER_LINK.getId(), TetherParts.BLAZE_TETHER.getId()).addStoryBoard("blaze_tether/turret", TetherScenes::choosing, BLAZES);
            helper.forComponents(TetherParts.BLAZE_SEEKER.getId()).addStoryBoard("blaze_seeker/turret", TetherScenes::stacking, BLAZES).addStoryBoard("blaze_seeker/turret", TetherScenes::seeking);
            helper.forComponents(Content.FOOLGLASS.getId()).addStoryBoard("sparkling_foolglass/turret", DeckScenes::glass, BLAZES).addStoryBoard("sparkling_foolglass/soul", DeckScenes::soulGlass, BLAZES);
            helper.forComponents(Content.BLAZE_HOOD.getId(), Content.CAGED_PIPE.getId()).addStoryBoard("blaze_hood/network", HoodScenes::network, BLAZES).addStoryBoard("blaze_hood/turret", HoodScenes::turret);
            helper.forComponents(Content.COMBINERATOR.getId(), Content.COILED_PIPE.getId()).addStoryBoard("blaze_hood/combinerator", HoodScenes::combining, BLAZES).addStoryBoard("blaze_hood/chain", HoodScenes::chaining);
            helper.forComponents(Content.FLICKERING_HELM.getId()).addStoryBoard("flickering_helm/turrets", DeckScenes::helm, BLAZES);
        }

        static void tag(MultiTagBuilder.Tag<ResourceLocation> tag) {
            tag.add(TetherParts.BLAZE_TETHER.getId()).add(TetherParts.BLAZE_SEEKER.getId()).add(TetherParts.TETHER_LINK.getId()).add(Content.FOOLGLASS.getId()).add(Content.FLICKERING_HELM.getId());
        }
    }
}
