package io.github.ashrielv.thebrine;

import com.mojang.serialization.Codec;
import io.github.ashrielv.thebrine.compat.CreateMod;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.compat.create.SeenPrism;
import io.github.ashrielv.thebrine.deck.BubbleCore;
import io.github.ashrielv.thebrine.deck.BubbleCoreEntity;
import io.github.ashrielv.thebrine.deck.BubblePylon;
import io.github.ashrielv.thebrine.deck.BubblePylonEntity;
import io.github.ashrielv.thebrine.deck.CoreItem;
import io.github.ashrielv.thebrine.deck.EnchantedBubble;
import io.github.ashrielv.thebrine.deck.EnchantedBubbleEntity;
import io.github.ashrielv.thebrine.deck.FlickerItem;
import io.github.ashrielv.thebrine.deck.FlickeringHelm;
import io.github.ashrielv.thebrine.deck.Foolglass;
import io.github.ashrielv.thebrine.deck.GlassItem;
import io.github.ashrielv.thebrine.deck.HelmEntity;
import io.github.ashrielv.thebrine.deck.SeafarersWand;
import io.github.ashrielv.thebrine.deck.Undertow;
import io.github.ashrielv.thebrine.effect.BubbledEffect;
import io.github.ashrielv.thebrine.effect.PinnedEffect;
import io.github.ashrielv.thebrine.entity.Brine;
import io.github.ashrielv.thebrine.entity.Ember;
import io.github.ashrielv.thebrine.entity.FlameWave;
import io.github.ashrielv.thebrine.entity.Flicker;
import io.github.ashrielv.thebrine.entity.WaterBolt;
import io.github.ashrielv.thebrine.entity.Wave;
import io.github.ashrielv.thebrine.hood.BlazeHood;
import io.github.ashrielv.thebrine.hood.CagedPipe;
import io.github.ashrielv.thebrine.hood.HoodEntity;
import io.github.ashrielv.thebrine.hood.HoodItem;
import io.github.ashrielv.thebrine.kindle.Kindle;
import io.github.ashrielv.thebrine.kindle.Scorchling;
import io.github.ashrielv.thebrine.kindle.Sparkling;
import io.github.ashrielv.thebrine.metal.Afterimage;
import io.github.ashrielv.thebrine.metal.AluminumBlaze;
import io.github.ashrielv.thebrine.metal.AluminumFlicker;
import io.github.ashrielv.thebrine.metal.Arc;
import io.github.ashrielv.thebrine.metal.BastionWalls;
import io.github.ashrielv.thebrine.metal.BoneBlaze;
import io.github.ashrielv.thebrine.metal.BrassBlaze;
import io.github.ashrielv.thebrine.metal.BrassFlicker;
import io.github.ashrielv.thebrine.metal.BronzeBlaze;
import io.github.ashrielv.thebrine.metal.BronzeCross;
import io.github.ashrielv.thebrine.metal.BronzeFlicker;
import io.github.ashrielv.thebrine.metal.BronzeRod;
import io.github.ashrielv.thebrine.metal.Chime;
import io.github.ashrielv.thebrine.metal.ConstantanBlaze;
import io.github.ashrielv.thebrine.metal.ConstantanFlicker;
import io.github.ashrielv.thebrine.metal.CopperBlaze;
import io.github.ashrielv.thebrine.metal.CopperFlicker;
import io.github.ashrielv.thebrine.metal.DawnstoneBlaze;
import io.github.ashrielv.thebrine.metal.DawnstoneFlicker;
import io.github.ashrielv.thebrine.metal.Dazzled;
import io.github.ashrielv.thebrine.metal.Drench;
import io.github.ashrielv.thebrine.metal.Droplet;
import io.github.ashrielv.thebrine.metal.ElectrumBlaze;
import io.github.ashrielv.thebrine.metal.ElectrumFlicker;
import io.github.ashrielv.thebrine.metal.ElectrumRod;
import io.github.ashrielv.thebrine.metal.Encore;
import io.github.ashrielv.thebrine.metal.FirstOfTag;
import io.github.ashrielv.thebrine.metal.Flourish;
import io.github.ashrielv.thebrine.metal.FluidCube;
import io.github.ashrielv.thebrine.metal.ForceField;
import io.github.ashrielv.thebrine.metal.Forged;
import io.github.ashrielv.thebrine.metal.ForgedArms;
import io.github.ashrielv.thebrine.metal.Forgeling;
import io.github.ashrielv.thebrine.metal.Glint;
import io.github.ashrielv.thebrine.metal.GoldBlaze;
import io.github.ashrielv.thebrine.metal.GoldFlicker;
import io.github.ashrielv.thebrine.metal.GuardNote;
import io.github.ashrielv.thebrine.metal.HurledRod;
import io.github.ashrielv.thebrine.metal.InvarBlaze;
import io.github.ashrielv.thebrine.metal.InvarFlicker;
import io.github.ashrielv.thebrine.metal.InvarRune;
import io.github.ashrielv.thebrine.metal.IronBlaze;
import io.github.ashrielv.thebrine.metal.IronFlicker;
import io.github.ashrielv.thebrine.metal.LeadBlaze;
import io.github.ashrielv.thebrine.metal.LeadBolt;
import io.github.ashrielv.thebrine.metal.LeadFlicker;
import io.github.ashrielv.thebrine.metal.LeadPin;
import io.github.ashrielv.thebrine.metal.LentRod;
import io.github.ashrielv.thebrine.metal.MasonMenu;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.MetalBlaze;
import io.github.ashrielv.thebrine.metal.MetalFlicker;
import io.github.ashrielv.thebrine.metal.MithrilBlaze;
import io.github.ashrielv.thebrine.metal.MithrilFlicker;
import io.github.ashrielv.thebrine.metal.MoltenGlob;
import io.github.ashrielv.thebrine.metal.Mote;
import io.github.ashrielv.thebrine.metal.NickelBlaze;
import io.github.ashrielv.thebrine.metal.NickelFlicker;
import io.github.ashrielv.thebrine.metal.NickelRod;
import io.github.ashrielv.thebrine.metal.NuclearBlast;
import io.github.ashrielv.thebrine.metal.Orders;
import io.github.ashrielv.thebrine.metal.OxidizedPile;
import io.github.ashrielv.thebrine.metal.PatternMenu;
import io.github.ashrielv.thebrine.metal.PlatinumBlaze;
import io.github.ashrielv.thebrine.metal.PlatinumFlicker;
import io.github.ashrielv.thebrine.metal.RadiationWave;
import io.github.ashrielv.thebrine.metal.Raised;
import io.github.ashrielv.thebrine.metal.Rattled;
import io.github.ashrielv.thebrine.metal.RuneBurst;
import io.github.ashrielv.thebrine.metal.Scrap;
import io.github.ashrielv.thebrine.metal.SilverBlaze;
import io.github.ashrielv.thebrine.metal.SilverFlicker;
import io.github.ashrielv.thebrine.metal.SilverSpear;
import io.github.ashrielv.thebrine.metal.SilverSpike;
import io.github.ashrielv.thebrine.metal.SoulCharge;
import io.github.ashrielv.thebrine.metal.Stain;
import io.github.ashrielv.thebrine.metal.StandIn;
import io.github.ashrielv.thebrine.metal.TinBlaze;
import io.github.ashrielv.thebrine.metal.TinFlicker;
import io.github.ashrielv.thebrine.metal.TinRod;
import io.github.ashrielv.thebrine.metal.Tune;
import io.github.ashrielv.thebrine.metal.Turret;
import io.github.ashrielv.thebrine.metal.UraniumBlaze;
import io.github.ashrielv.thebrine.metal.UraniumFlicker;
import io.github.ashrielv.thebrine.metal.ZincBlaze;
import io.github.ashrielv.thebrine.metal.ZincFlicker;
import io.github.ashrielv.thebrine.pet.BlazePylon;
import io.github.ashrielv.thebrine.pet.Bond;
import io.github.ashrielv.thebrine.pet.BrisingrHeart;
import io.github.ashrielv.thebrine.pet.LitPylon;
import io.github.ashrielv.thebrine.pet.PatrolCard;
import io.github.ashrielv.thebrine.pet.PylonItem;
import io.github.ashrielv.thebrine.pet.Soul;
import io.github.ashrielv.thebrine.prism.BlazePrism;
import io.github.ashrielv.thebrine.prism.PrismEntity;
import io.github.ashrielv.thebrine.prism.PrismItem;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.LongStream;
import io.github.ashrielv.thebrine.metal.GreatCharge;
import io.github.ashrielv.thebrine.metal.PylonCharge;
import io.github.ashrielv.thebrine.hood.CombineratorEntity;
import io.github.ashrielv.thebrine.hood.CombineratorItem;
import io.github.ashrielv.thebrine.hood.BlazeCombinerator;
import io.github.ashrielv.thebrine.hood.PipeEntity;
import io.github.ashrielv.thebrine.hood.CoiledPipe;

/** Everything the mod registers. */
public final class Content {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, TheBrine.MODID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(TheBrine.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, TheBrine.MODID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, TheBrine.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TheBrine.MODID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, TheBrine.MODID);
    private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, TheBrine.MODID);
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, TheBrine.MODID);
    private static final DeferredRegister<LootPoolEntryType> LOOT_ENTRIES = DeferredRegister.create(Registries.LOOT_POOL_ENTRY_TYPE, TheBrine.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, TheBrine.MODID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, TheBrine.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<Brine>> BRINE = ENTITIES.register("brine", id ->
            EntityType.Builder.of(Brine::new, MobCategory.MONSTER).sized(0.6F, 1.8F).eyeHeight(1.6F).clientTrackingRange(12).build(id.toString()));
    public static final DeferredHolder<EntityType<?>, EntityType<WaterBolt>> WATER_BOLT = ENTITIES.register("water_bolt", id ->
            EntityType.Builder.<WaterBolt>of(WaterBolt::new, MobCategory.MISC).sized(0.6F, 0.6F).updateInterval(1).noSummon().build(id.toString()));
    public static final DeferredHolder<EntityType<?>, EntityType<Wave>> WAVE = ENTITIES.register("wave", id ->
            EntityType.Builder.<Wave>of(Wave::new, MobCategory.MISC).sized(0.9F, 0.9F).updateInterval(1).noSummon().build(id.toString()));
    /** In a category of its own, so that all the monsters in the dark do not use up its chances. */
    public static final DeferredHolder<EntityType<?>, EntityType<Flicker>> FLICKER = ENTITIES.register("flicker", id ->
            EntityType.Builder.of(Flicker::new, MobCategory.valueOf("THE_BRINE_LAVA")).sized(0.6F, 1.25F).eyeHeight(1.05F).fireImmune().clientTrackingRange(8).build(id.toString()));
    /** The three that come before a Flicker. Scorchlings have a category of their own, as bats would use up all the chances. */
    public static final DeferredHolder<EntityType<?>, EntityType<Sparkling>> SPARKLING = ENTITIES.register("sparkling", id ->
            EntityType.Builder.of(Sparkling::new, MobCategory.MONSTER).sized(0.25F, 0.25F).eyeHeight(0.12F).fireImmune().clientTrackingRange(6).build(id.toString()));
    public static final DeferredHolder<EntityType<?>, EntityType<Sparkling>> SOUL_SPARKLING = ENTITIES.register("soul_sparkling", id ->
            EntityType.Builder.of(Sparkling::new, MobCategory.MONSTER).sized(0.25F, 0.25F).eyeHeight(0.12F).fireImmune().clientTrackingRange(6).build(id.toString()));
    public static final DeferredHolder<EntityType<?>, EntityType<Scorchling>> SCORCHLING = ENTITIES.register("scorchling", id ->
            EntityType.Builder.of(Scorchling::new, MobCategory.valueOf("THE_BRINE_COAL")).sized(0.5F, 0.6F).eyeHeight(0.38F).fireImmune().clientTrackingRange(6).build(id.toString()));
    public static final DeferredHolder<EntityType<?>, EntityType<Kindle>> KINDLE = ENTITIES.register("kindle", id ->
            EntityType.Builder.of(Kindle::new, MobCategory.MONSTER).sized(0.5F, 0.65F).eyeHeight(0.42F).fireImmune().clientTrackingRange(8).build(id.toString()));
    public static final DeferredHolder<EntityType<?>, EntityType<FlameWave>> FLAME_WAVE = ENTITIES.register("flame_wave", id ->
            EntityType.Builder.<FlameWave>of(FlameWave::new, MobCategory.MISC).sized(0.5F, 0.5F).fireImmune().noSave().noSummon().build(id.toString()));
    public static final DeferredHolder<EntityType<?>, EntityType<Ember>> EMBER = ENTITIES.register("ember", id ->
            EntityType.Builder.<Ember>of(Ember::new, MobCategory.MISC).sized(0.125F, 0.125F).fireImmune().clientTrackingRange(6).updateInterval(2).noSummon().build(id.toString()));

    private static final Map<Metal, DeferredHolder<EntityType<?>, EntityType<? extends MetalFlicker>>> METAL_FLICKERS = new EnumMap<>(Metal.class);
    private static final Map<Metal, DeferredHolder<EntityType<?>, EntityType<? extends MetalBlaze>>> METAL_BLAZES = new EnumMap<>(Metal.class);
    private static final Map<Metal, List<DeferredItem<Item>>> METAL_EGGS = new EnumMap<>(Metal.class);

    static {
        metal(Metal.LEAD, LeadFlicker::new, LeadBlaze::new);
        metal(Metal.PLATINUM, PlatinumFlicker::new, PlatinumBlaze::new);
        metal(Metal.GOLD, GoldFlicker::new, GoldBlaze::new);
        metal(Metal.IRON, IronFlicker::new, IronBlaze::new);
        metal(Metal.DAWNSTONE, DawnstoneFlicker::new, DawnstoneBlaze::new);
        metal(Metal.SILVER, SilverFlicker::new, SilverBlaze::new);
        metal(Metal.COPPER, CopperFlicker::new, CopperBlaze::new);
        metal(Metal.TIN, TinFlicker::new, TinBlaze::new);
        metal(Metal.ZINC, ZincFlicker::new, ZincBlaze::new);
        metal(Metal.ALUMINUM, AluminumFlicker::new, AluminumBlaze::new);
        metal(Metal.ELECTRUM, ElectrumFlicker::new, ElectrumBlaze::new);
        metal(Metal.NICKEL, NickelFlicker::new, NickelBlaze::new);
        metal(Metal.BRONZE, BronzeFlicker::new, BronzeBlaze::new);
        metal(Metal.BRASS, BrassFlicker::new, BrassBlaze::new);
        metal(Metal.CONSTANTAN, ConstantanFlicker::new, ConstantanBlaze::new);
        metal(Metal.INVAR, InvarFlicker::new, InvarBlaze::new);
        metal(Metal.MITHRIL, MithrilFlicker::new, MithrilBlaze::new);
        metal(Metal.URANIUM, UraniumFlicker::new, UraniumBlaze::new);
    }

    public static final DeferredHolder<EntityType<?>, EntityType<MoltenGlob>> MOLTEN_GLOB = projectile("molten_glob", MoltenGlob::new, 0.5F);
    public static final DeferredHolder<EntityType<?>, EntityType<HurledRod>> HURLED_ROD = projectile("hurled_rod", HurledRod::new, 0.3F);
    public static final DeferredHolder<EntityType<?>, EntityType<Mote>> MOTE = projectile("mote", Mote::new, 0.25F);
    public static final DeferredHolder<EntityType<?>, EntityType<SilverSpike>> SILVER_SPIKE = projectile("silver_spike", SilverSpike::new, 0.3F);
    /** What comes out of the prisms on top of pylons. The small one of lead is an arrow, and is saved as one. */
    public static final DeferredHolder<EntityType<?>, EntityType<SilverSpear>> SILVER_SPEAR = projectile("silver_spear", SilverSpear::new, 0.3F);
    /** Those of an ordinary blaze, but only the larger ones. All others are those of the game. */
    public static final DeferredHolder<EntityType<?>, EntityType<PylonCharge>> PYLON_CHARGE = projectile("pylon_charge", PylonCharge::new, 0.3125F);
    public static final DeferredHolder<EntityType<?>, EntityType<GreatCharge>> GREAT_CHARGE = projectile("great_charge", GreatCharge::new, 1);
    public static final DeferredHolder<EntityType<?>, EntityType<LeadBolt>> LEAD_BOLT = projectile("lead_bolt", LeadBolt::new, 0.6F);
    public static final DeferredHolder<EntityType<?>, EntityType<LeadPin>> LEAD_PIN = projectile("lead_pin", LeadPin::new, 0.3F);
    /** Its pylon knows what is in it, and it is gone when nobody is there to see it. */
    public static final DeferredHolder<EntityType<?>, EntityType<FluidCube>> FLUID_CUBE = ENTITIES.register("fluid_cube", id ->
            EntityType.Builder.<FluidCube>of(FluidCube::new, MobCategory.MISC).sized(0.5F, 0.5F).fireImmune().clientTrackingRange(12).updateInterval(1).noSummon().noSave().build(id.toString()));
    /** Saved, as it may carry something, and larger than it looks, as somebody has to hit it. */
    public static final DeferredHolder<EntityType<?>, EntityType<TinRod>> TIN_ROD = ENTITIES.register("tin_rod", id ->
            EntityType.Builder.<TinRod>of(TinRod::new, MobCategory.MISC).sized(0.45F, 0.5F).eyeHeight(0.25F).fireImmune().clientTrackingRange(6).updateInterval(1).noSummon().build(id.toString()));
    /** Seen from far away, as the lightning between them is. The one that its blaze flees to is saved, see there. */
    public static final DeferredHolder<EntityType<?>, EntityType<ElectrumRod>> ELECTRUM_ROD = ENTITIES.register("electrum_rod", id ->
            EntityType.Builder.<ElectrumRod>of(ElectrumRod::new, MobCategory.MISC).sized(0.5F, 0.5F).fireImmune().clientTrackingRange(8).updateInterval(1).noSummon().build(id.toString()));
    /** Both are seen from far away, as the tethers are a part of them. */
    public static final DeferredHolder<EntityType<?>, EntityType<NickelRod>> NICKEL_ROD = ENTITIES.register("nickel_rod", id ->
            EntityType.Builder.<NickelRod>of(NickelRod::new, MobCategory.MISC).sized(0.6F, 0.6F).fireImmune().clientTrackingRange(8).updateInterval(1).noSummon().build(id.toString()));
    public static final DeferredHolder<EntityType<?>, EntityType<LentRod>> LENT_ROD = ENTITIES.register("lent_rod", id ->
            EntityType.Builder.<LentRod>of(LentRod::new, MobCategory.MISC).sized(0.4F, 0.4F).fireImmune().clientTrackingRange(8).updateInterval(1).noSummon().noSave().build(id.toString()));
    public static final DeferredHolder<EntityType<?>, EntityType<Scrap>> SCRAP = ENTITIES.register("scrap", id ->
            EntityType.Builder.<Scrap>of(Scrap::new, MobCategory.MISC).sized(0.7F, 0.7F).fireImmune().clientTrackingRange(8).updateInterval(1).noSummon().build(id.toString()));

    /** Spinning flat through the air. */
    public static final DeferredHolder<EntityType<?>, EntityType<BronzeCross>> BRONZE_CROSS = projectile("bronze_cross", BronzeCross::new, 0.5F);
    public static final DeferredHolder<EntityType<?>, EntityType<BronzeRod>> BRONZE_ROD = ENTITIES.register("bronze_rod", id ->
            EntityType.Builder.<BronzeRod>of(BronzeRod::new, MobCategory.MISC).sized(0.4F, 0.8F).fireImmune().clientTrackingRange(8).updateInterval(1).noSummon().build(id.toString()));
    /** Only a tame bronze blaze raises them, and they are gone when that has no use for them any more. */
    public static final DeferredHolder<EntityType<?>, EntityType<BoneBlaze>> BONE_BLAZE = ENTITIES.register("bone_blaze", id ->
            EntityType.Builder.of(BoneBlaze::new, MobCategory.MONSTER).sized(0.6F, 1.8F).eyeHeight(1.53F).fireImmune().clientTrackingRange(8).build(id.toString()));
    public static final DeferredHolder<EntityType<?>, EntityType<SoulCharge>> SOUL_CHARGE = projectile("soul_charge", SoulCharge::new, 0.35F);

    /** Its size changes all the time, this is only what it starts with. */
    public static final DeferredHolder<EntityType<?>, EntityType<ForceField>> FORCE_FIELD = ENTITIES.register("force_field", id ->
            EntityType.Builder.<ForceField>of(ForceField::new, MobCategory.MISC).sized(1, 1).fireImmune().clientTrackingRange(8).updateInterval(1).noSummon().noSave().build(id.toString()));

    /** The solid side of the field around the pylon of a constantan blaze. All that there is to see of it comes from the pylon. */
    public static final DeferredHolder<EntityType<?>, EntityType<BastionWalls>> BASTION_WALLS = ENTITIES.register("bastion_walls", id ->
            EntityType.Builder.<BastionWalls>of(BastionWalls::new, MobCategory.MISC).sized(0.5F, 0.5F).fireImmune().clientTrackingRange(8).updateInterval(100).noSummon().noSave().build(id.toString()));

    /** Somebody that an invar blaze has made. It needs one to follow, so there is no way to summon it. */
    public static final DeferredHolder<EntityType<?>, EntityType<Forgeling>> FORGELING = ENTITIES.register("forgeling", id ->
            EntityType.Builder.<Forgeling>of(Forgeling::new, MobCategory.MISC).sized(Forgeling.SIZE, Forgeling.SIZE).eyeHeight(Forgeling.SIZE / 2).fireImmune().clientTrackingRange(8).updateInterval(1).noSummon().build(id.toString()));
    public static final DeferredHolder<EntityType<?>, EntityType<RuneBurst>> RUNE_BURST = ENTITIES.register("rune_burst", id ->
            EntityType.Builder.<RuneBurst>of(RuneBurst::new, MobCategory.MISC).sized(0.25F, 0.25F).fireImmune().clientTrackingRange(6).updateInterval(20).noSummon().noSave().build(id.toString()));
    /** What a mithril blaze leaves behind when it is fast, and the spark that comes of it. */
    public static final DeferredHolder<EntityType<?>, EntityType<Afterimage>> AFTERIMAGE = projectile("afterimage", Afterimage::new, 0.4F);
    /** What comes out of the rods of a uranium Flicker, and out of a uranium blaze that nobody has stopped in time. */
    public static final DeferredHolder<EntityType<?>, EntityType<RadiationWave>> RADIATION_WAVE = ENTITIES.register("radiation_wave", id ->
            EntityType.Builder.<RadiationWave>of(RadiationWave::new, MobCategory.MISC).sized(0.25F, 0.25F).fireImmune().clientTrackingRange(6).updateInterval(20).noSummon().noSave().build(id.toString()));
    public static final DeferredHolder<EntityType<?>, EntityType<NuclearBlast>> NUCLEAR_BLAST = ENTITIES.register("nuclear_blast", id ->
            EntityType.Builder.<NuclearBlast>of(NuclearBlast::new, MobCategory.MISC).sized(0.25F, 0.25F).fireImmune().clientTrackingRange(16).updateInterval(20).noSummon().noSave().build(id.toString()));
    public static final DeferredItem<Item> BRINE_SPAWN_EGG = ITEMS.register("brine_spawn_egg", () ->
            new DeferredSpawnEggItem(BRINE, 0x03CDFF, 0x00CC99, new Item.Properties()));
    /** Only a drop so far, it has no use yet. */
    public static final DeferredItem<Item> BRINE_ROD = ITEMS.registerSimpleItem("brine_rod");
    public static final DeferredItem<Item> FLICKER_SPAWN_EGG = ITEMS.register("flicker_spawn_egg", () ->
            new DeferredSpawnEggItem(FLICKER, 0x2A2220, 0xF0701A, new Item.Properties()));
    public static final DeferredItem<Item> SPARKLING_SPAWN_EGG = ITEMS.register("sparkling_spawn_egg", () ->
            new DeferredSpawnEggItem(SPARKLING, 0xFFA632, 0xFFF0B0, new Item.Properties()));
    public static final DeferredItem<Item> SOUL_SPARKLING_SPAWN_EGG = ITEMS.register("soul_sparkling_spawn_egg", () ->
            new DeferredSpawnEggItem(SOUL_SPARKLING, Sparkling.BLUE, Sparkling.BLUE_CORE, new Item.Properties()));
    public static final DeferredItem<Item> SCORCHLING_SPAWN_EGG = ITEMS.register("scorchling_spawn_egg", () ->
            new DeferredSpawnEggItem(SCORCHLING, 0x1F1F24, 0x6C6C78, new Item.Properties()));
    public static final DeferredItem<Item> KINDLE_SPAWN_EGG = ITEMS.register("kindle_spawn_egg", () ->
            new DeferredSpawnEggItem(KINDLE, 0x413127, 0xFFA632, new Item.Properties()));
    /** Burns three times as long as coal, see data/neoforge/data_maps/item/furnace_fuels.json. */
    public static final DeferredItem<Item> FLICKERING_ROD = ITEMS.registerSimpleItem("flickering_rod");

    /** What is left of a copper Flicker or blaze after too much time under water. */
    public static final DeferredBlock<OxidizedPile> OXIDIZED_PILE = BLOCKS.registerBlock("oxidized_copper_pile", OxidizedPile::new, BlockBehaviour.Properties.of()
            .mapColor(MapColor.WARPED_NYLIUM).strength(1.5F, 6).sound(SoundType.COPPER).noOcclusion().pushReaction(PushReaction.BLOCK));
    /** It is somebody, so there are no stacks of it. */
    public static final DeferredItem<BlockItem> OXIDIZED_PILE_ITEM = ITEMS.registerSimpleBlockItem(OXIDIZED_PILE, new Item.Properties().stacksTo(1));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<OxidizedPile.Remains>> REMAINS_ENTITY = BLOCK_ENTITIES.register("oxidized_copper_pile", () ->
            BlockEntityType.Builder.of(OxidizedPile.Remains::new, OXIDIZED_PILE.get()).build(null));
    /** Carved by invar Flickers. There is no item for it. */
    public static final DeferredBlock<InvarRune> INVAR_RUNE = BLOCKS.registerBlock("invar_rune", InvarRune::new, BlockBehaviour.Properties.of()
            .mapColor(MapColor.NONE).noCollission().instabreak().replaceable().noLootTable().noOcclusion().sound(SoundType.SCULK_VEIN).pushReaction(PushReaction.DESTROY)
            .lightLevel(state -> state.getValue(InvarRune.LIT) ? 6 : 0));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<InvarRune.Origin>> INVAR_RUNE_ENTITY = BLOCK_ENTITIES.register("invar_rune", () ->
            BlockEntityType.Builder.of(InvarRune.Origin::new, INVAR_RUNE.get()).build(null));
    /** All that is left of somebody whom a uranium blaze has hit. There is no item for it, it is only good for a piece of coal. */
    public static final DeferredBlock<Stain> STAIN = BLOCKS.registerBlock("stain", Stain::new, BlockBehaviour.Properties.of()
            .mapColor(MapColor.NONE).noCollission().instabreak().replaceable().noOcclusion().sound(SoundType.SCULK_VEIN).pushReaction(PushReaction.DESTROY));
    /** Holds ships together where a block is missing. There is no item for it. */
    public static final DeferredBlock<StandIn> STAND_IN = BLOCKS.registerBlock("stand_in", StandIn::new, BlockBehaviour.Properties.of()
            .mapColor(MapColor.NONE).noCollission().instabreak().replaceable().noLootTable().noOcclusion().noTerrainParticles().sound(SoundType.EMPTY).pushReaction(PushReaction.DESTROY));
    /** Holds a blaze, and lets it out again. */
    public static final DeferredBlock<BlazePylon> BLAZE_PYLON = BLOCKS.registerBlock("blaze_pylon", BlazePylon::new, BlockBehaviour.Properties.of()
            .mapColor(MapColor.TERRACOTTA_YELLOW).strength(3, 12).sound(SoundType.NETHERITE_BLOCK).noOcclusion().lightLevel(state -> state.getValue(BlazePylon.OCCUPIED) ? BlazePylon.LIGHT : 0));
    /** An empty one with a fire in it, and with a blue one. There are no items for them. */
    public static final DeferredBlock<LitPylon> LIT_PYLON = lit("lit_blaze_pylon", false), SOUL_LIT_PYLON = lit("soul_lit_blaze_pylon", true);

    private static DeferredBlock<LitPylon> lit(String name, boolean soul) {
        return BLOCKS.registerBlock(name, properties -> new LitPylon(properties, soul), BlockBehaviour.Properties.of()
                .mapColor(MapColor.TERRACOTTA_YELLOW).strength(3, 12).sound(SoundType.NETHERITE_BLOCK).noOcclusion().lightLevel(state -> soul ? LitPylon.SOUL_LIGHT : LitPylon.LIGHT).lootFrom(BLAZE_PYLON));
    }

    /** Copycats+ has the real one. Then that takes the place of this one, also where it has been in the world before. */
    @Nullable
    private static final DeferredBlock<Block> COPYCAT = ModList.get().isLoaded("copycats") ? null : BLOCKS.registerSimpleBlock("copycat_block", BlockBehaviour.Properties.of()
            .mapColor(MapColor.GLOW_LICHEN).strength(1.5F, 6).sound(SoundType.COPPER).noOcclusion().noLootTable());
    private static final ResourceLocation REAL_COPYCAT = ResourceLocation.fromNamespaceAndPath("copycats", "copycat_block");

    static {
        if (COPYCAT == null) BLOCKS.addAlias(TheBrine.id("copycat_block"), REAL_COPYCAT);
    }

    /** What zinc blazes in pylons put into holes. */
    public static BlockState copycat() {
        return (COPYCAT == null ? BuiltInRegistries.BLOCK.get(REAL_COPYCAT) : COPYCAT.get()).defaultBlockState();
    }

    /** Only with Create is there something in a pylon that has one. */
    public static final DeferredHolder<MenuType<?>, MenuType<MasonMenu>> MASON_MENU = MENUS.register("invar_pylon", () -> IMenuTypeExtension.create(MasonMenu::new));
    /** The window for what one of them makes in a prism. */
    public static final DeferredHolder<MenuType<?>, MenuType<PatternMenu>> PATTERN_MENU = MENUS.register("invar_prism", () -> IMenuTypeExtension.create(PatternMenu::new));
    public static final DeferredItem<PylonItem> BLAZE_PYLON_ITEM = ITEMS.register("blaze_pylon", () -> new PylonItem(BLAZE_PYLON.get(), new Item.Properties().fireResistant()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BlockEntity>> PYLON_ENTITY = BLOCK_ENTITIES.register("blaze_pylon", () ->
            BlockEntityType.Builder.of((pos, state) -> BLAZE_PYLON.get().newBlockEntity(pos, state), BLAZE_PYLON.get(), LIT_PYLON.get(), SOUL_LIT_PYLON.get()).build(null));
    /** Goes on top of one, and takes up two blocks. */
    public static final DeferredBlock<BlazePrism> BLAZE_PRISM = BLOCKS.registerBlock("blaze_prism", properties -> ModList.get().isLoaded("create") ? SeenPrism.create(properties) : new BlazePrism(properties), BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL).strength(3, 12).sound(SoundType.NETHERITE_BLOCK).noOcclusion().isRedstoneConductor((state, level, pos) -> false).isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false)
            .pushReaction(PushReaction.BLOCK).lightLevel(state -> state.getValue(BlazePrism.LIT) ? BlazePrism.LIGHT : 0));
    public static final DeferredItem<PrismItem> BLAZE_PRISM_ITEM = ITEMS.register("blaze_prism", () -> new PrismItem(BLAZE_PRISM.get(), new Item.Properties()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PrismEntity>> PRISM_ENTITY = BLOCK_ENTITIES.register("blaze_prism", () ->
            BlockEntityType.Builder.of((pos, state) -> CreateMod.isLoaded() ? (PrismEntity) CreateMod.newChamber(pos, state) : new PrismEntity(pos, state), BLAZE_PRISM.get()).build(null));
    /** On top of a pylon, it lets the blaze into a caged pipe instead, and that leads to a prism somewhere else. */
    public static final DeferredBlock<BlazeHood> BLAZE_HOOD = BLOCKS.registerBlock("blaze_hood", BlazeHood::new, BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL).strength(3, 12).sound(SoundType.NETHERITE_BLOCK).noOcclusion().isRedstoneConductor((state, level, pos) -> false).isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false)
            .lightLevel(state -> state.getValue(BlazeHood.LIT) ? BlazeHood.LIGHT : 0));
    public static final DeferredItem<HoodItem> BLAZE_HOOD_ITEM = ITEMS.register("blaze_hood", () -> new HoodItem(BLAZE_HOOD.get(), new Item.Properties()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HoodEntity>> HOOD_ENTITY = BLOCK_ENTITIES.register("blaze_hood", () ->
            BlockEntityType.Builder.of((pos, state) -> CreateMod.isLoaded() ? (HoodEntity) CreateMod.newHood(pos, state) : new HoodEntity(pos, state), BLAZE_HOOD.get()).build(null));
    public static final DeferredBlock<CagedPipe> CAGED_PIPE = BLOCKS.registerBlock("caged_network_pipe", CagedPipe::new, BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL).strength(2, 6).sound(SoundType.COPPER).noOcclusion().isRedstoneConductor((state, level, pos) -> false).isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false));
    public static final DeferredItem<BlockItem> CAGED_PIPE_ITEM = ITEMS.registerSimpleBlockItem(CAGED_PIPE);
    /** The same for what comes out of a combinerator. */
    public static final DeferredBlock<CoiledPipe> COILED_PIPE = BLOCKS.registerBlock("coiled_network_pipe", CoiledPipe::new, BlockBehaviour.Properties.of()
            .mapColor(MapColor.GOLD).strength(2, 6).sound(SoundType.COPPER).noOcclusion().isRedstoneConductor((state, level, pos) -> false).isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false));
    public static final DeferredItem<BlockItem> COILED_PIPE_ITEM = ITEMS.registerSimpleBlockItem(COILED_PIPE);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PipeEntity>> PIPE_ENTITY = BLOCK_ENTITIES.register("encased_network_pipe", () -> BlockEntityType.Builder.of(PipeEntity::new, CAGED_PIPE.get(), COILED_PIPE.get()).build(null));
    /** Makes all blazes that come in through its sides into a single stronger one. */
    public static final DeferredBlock<BlazeCombinerator> COMBINERATOR = BLOCKS.registerBlock("blaze_combinerator", BlazeCombinerator::new, BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL).strength(3, 12).sound(SoundType.NETHERITE_BLOCK).noOcclusion().isRedstoneConductor((state, level, pos) -> false).isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false)
            .lightLevel(state -> BlazeCombinerator.LIGHT));
    public static final DeferredItem<CombineratorItem> COMBINERATOR_ITEM = ITEMS.register("blaze_combinerator", () -> new CombineratorItem(COMBINERATOR.get(), new Item.Properties()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CombineratorEntity>> COMBINERATOR_ENTITY = BLOCK_ENTITIES.register("blaze_combinerator", () ->
            BlockEntityType.Builder.of((pos, state) -> CreateMod.isLoaded() ? (CombineratorEntity) CreateMod.newCombinerator(pos, state) : new CombineratorEntity(pos, state), COMBINERATOR.get()).build(null));
    /** On the item of a hood: the network that it is going to be a part of. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UUID>> HOOD_NETWORK = COMPONENTS.registerComponentType("hood_network", builder ->
            builder.persistent(UUIDUtil.CODEC).networkSynchronized(UUIDUtil.STREAM_CODEC));
    /** A lamp with a sparkling in it, which a blaze tether takes for a prism. */
    public static final DeferredBlock<Foolglass> FOOLGLASS = BLOCKS.registerBlock("sparkling_foolglass", Foolglass::new, BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL).strength(1.5F, 6).sound(SoundType.GLASS).noOcclusion().isRedstoneConductor((state, level, pos) -> false).isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false)
            .lightLevel(state -> !state.getValue(Foolglass.LIT) ? 0 : state.getValue(Foolglass.SOUL) ? Foolglass.SOUL_LIGHT : Foolglass.LIGHT));
    public static final DeferredItem<GlassItem> FOOLGLASS_ITEM = ITEMS.register("sparkling_foolglass", () -> new GlassItem(FOOLGLASS.get(), new Item.Properties().fireResistant()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BlockEntity>> FOOLGLASS_ENTITY = BLOCK_ENTITIES.register("sparkling_foolglass", () ->
            BlockEntityType.Builder.of((pos, state) -> FOOLGLASS.get().newBlockEntity(pos, state), FOOLGLASS.get()).build(null));
    /** Aims with all blaze tethers that are linked to it at once. */
    public static final DeferredBlock<FlickeringHelm> FLICKERING_HELM = BLOCKS.registerBlock("flickering_helm", FlickeringHelm::new, BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL).strength(3, 12).sound(SoundType.NETHERITE_BLOCK).noOcclusion().isRedstoneConductor((state, level, pos) -> false).isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false)
            .lightLevel(state -> state.getValue(FlickeringHelm.LIT) ? FlickeringHelm.LIGHT : 0));
    public static final DeferredItem<FlickerItem> FLICKERING_HELM_ITEM = ITEMS.register("flickering_helm", () -> new FlickerItem(FLICKERING_HELM.get(), new Item.Properties().fireResistant()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HelmEntity>> HELM_ENTITY = BLOCK_ENTITIES.register("flickering_helm", () ->
            BlockEntityType.Builder.of(HelmEntity::new, FLICKERING_HELM.get()).build(null));
    /** Fetches back whoever belongs to it. */
    public static final DeferredBlock<BubblePylon> BUBBLE_PYLON = BLOCKS.registerBlock("bubble_pylon", BubblePylon::new, BlockBehaviour.Properties.of()
            .mapColor(MapColor.WATER).strength(3, 6).sound(SoundType.GLASS).noOcclusion().isRedstoneConductor((state, level, pos) -> false).lightLevel(state -> state.getValue(BubblePylon.LIT) ? BubblePylon.LIGHT : 3));
    public static final DeferredItem<BlockItem> BUBBLE_PYLON_ITEM = ITEMS.registerSimpleBlockItem(BUBBLE_PYLON);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BubblePylonEntity>> BUBBLE_PYLON_ENTITY = BLOCK_ENTITIES.register("bubble_pylon", () ->
            BlockEntityType.Builder.of(BubblePylonEntity::new, BUBBLE_PYLON.get()).build(null));
    public static final DeferredHolder<EntityType<?>, EntityType<Undertow>> UNDERTOW = ENTITIES.register("undertow", id ->
            EntityType.Builder.<Undertow>of(Undertow::new, MobCategory.MISC).sized(0.6F, 1.8F).fireImmune().clientTrackingRange(12).updateInterval(1).noSummon().noSave().build(id.toString()));
    // These only make sense on a ship, so they are only there with Sable. Whoever asks for them has to know that.
    public static final DeferredBlock<BubbleCore> BUBBLE_CORE = SubLevels.isLoaded() ? BLOCKS.registerBlock("bubble_core", BubbleCore::new, BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_BLUE).strength(5, 1200).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).noOcclusion().isRedstoneConductor((state, level, pos) -> false).lightLevel(BubbleCore::light)) : null;
    public static final DeferredItem<CoreItem> BUBBLE_CORE_ITEM = SubLevels.isLoaded() ? ITEMS.registerItem("bubble_core", properties -> new CoreItem(BUBBLE_CORE.get(), properties)) : null;
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BubbleCoreEntity>> BUBBLE_CORE_ENTITY = SubLevels.isLoaded() ? BLOCK_ENTITIES.register("bubble_core", () ->
            BlockEntityType.Builder.of(BubbleCoreEntity::new, BUBBLE_CORE.get()).build(null)) : null;
    /** There is no item for it. */
    public static final DeferredBlock<EnchantedBubble> ENCHANTED_BUBBLE = SubLevels.isLoaded() ? BLOCKS.registerBlock("enchanted_bubble", EnchantedBubble::new, BlockBehaviour.Properties.of()
            .mapColor(MapColor.WATER).strength(-1, 3600000).noLootTable().pushReaction(PushReaction.BLOCK).sound(SoundType.AMETHYST).noOcclusion().isRedstoneConductor((state, level, pos) -> false).lightLevel(state -> 7)) : null;
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EnchantedBubbleEntity>> ENCHANTED_BUBBLE_ENTITY = SubLevels.isLoaded() ? BLOCK_ENTITIES.register("enchanted_bubble", () ->
            BlockEntityType.Builder.of(EnchantedBubbleEntity::new, ENCHANTED_BUBBLE.get()).build(null)) : null;
    public static final DeferredItem<SeafarersWand> SEAFARERS_WAND = SubLevels.isLoaded() ? ITEMS.registerItem("seafarers_wand", SeafarersWand::new, new Item.Properties().durability(32).rarity(Rarity.RARE)) : null;
    /** All that is left of a blaze with a totem. */
    public static final DeferredItem<BrisingrHeart> BRISINGR_HEART = ITEMS.register("brisingr_heart", () -> new BrisingrHeart(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.UNCOMMON)));
    /** On both of these: which blaze is in there. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Soul>> SOUL = COMPONENTS.registerComponentType("soul", builder ->
            builder.persistent(Soul.CODEC).networkSynchronized(Soul.STREAM_CODEC).cacheEncoding());

    /** What the config cards of Modular Golems show of the patrol of a bronze pylon. Nobody can hold it. */
    public static final DeferredItem<PatrolCard> BRONZE_BLAZE_FACE = ITEMS.register("bronze_blaze_face", () -> new PatrolCard(new Item.Properties().stacksTo(1)));
    /** On that: where the patrol goes. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<PatrolCard.Rounds>> ROUNDS = COMPONENTS.registerComponentType("rounds", builder ->
            builder.persistent(PatrolCard.Rounds.CODEC).networkSynchronized(PatrolCard.Rounds.STREAM_CODEC).cacheEncoding());

    /** On the item of such a pile: who it was. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> REMAINS = COMPONENTS.registerComponentType("remains", builder ->
            builder.persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).cacheEncoding());

    public static final DeferredHolder<SoundEvent, SoundEvent> BRINE_AMBIENT = sound("entity.brine.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRINE_HURT = sound("entity.brine.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRINE_DEATH = sound("entity.brine.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRINE_COLLAPSE = sound("entity.brine.collapse");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRINE_HAPPY = sound("entity.brine.happy");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRINE_SAD = sound("entity.brine.sad");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRINE_CAST = sound("entity.brine.cast");
    public static final DeferredHolder<SoundEvent, SoundEvent> WATER_BOLT_WOOSH = sound("entity.water_bolt.woosh");
    public static final DeferredHolder<SoundEvent, SoundEvent> WATER_BOLT_HIT = sound("entity.water_bolt.hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPARKLING_AMBIENT = sound("entity.sparkling.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPARKLING_IGNITE = sound("entity.sparkling.ignite");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPARKLING_DEATH = sound("entity.sparkling.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCORCHLING_AMBIENT = sound("entity.scorchling.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCORCHLING_STEP = sound("entity.scorchling.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCORCHLING_SPLASH = sound("entity.scorchling.splash");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCORCHLING_HURT = sound("entity.scorchling.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCORCHLING_DEATH = sound("entity.scorchling.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> KINDLE_AMBIENT = sound("entity.kindle.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> KINDLE_BURN = sound("entity.kindle.burn");
    public static final DeferredHolder<SoundEvent, SoundEvent> KINDLE_CATCH = sound("entity.kindle.catch");
    public static final DeferredHolder<SoundEvent, SoundEvent> KINDLE_DIVE = sound("entity.kindle.dive");
    public static final DeferredHolder<SoundEvent, SoundEvent> KINDLE_BUTT = sound("entity.kindle.butt");
    public static final DeferredHolder<SoundEvent, SoundEvent> KINDLE_BOUNCE = sound("entity.kindle.bounce");
    public static final DeferredHolder<SoundEvent, SoundEvent> KINDLE_HURT = sound("entity.kindle.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> KINDLE_DEATH = sound("entity.kindle.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLICKER_AMBIENT = sound("entity.flicker.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLICKER_BURN = sound("entity.flicker.burn");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLICKER_HURT = sound("entity.flicker.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLICKER_DEATH = sound("entity.flicker.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLICKER_CHARGE = sound("entity.flicker.charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLICKER_SHOOT = sound("entity.flicker.shoot");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLICKER_ERUPT = sound("entity.flicker.erupt");

    public static final DeferredHolder<SoundEvent, SoundEvent> LEAD_WHIRL = sound("entity.metal_flicker.lead_whirl");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEAD_SMACK = sound("entity.metal_flicker.lead_smack");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEAD_GATHER = sound("entity.metal_flicker.lead_gather");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEAD_SPIT = sound("entity.metal_flicker.lead_spit");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEAD_SPLASH = sound("entity.metal_flicker.lead_splash");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEAD_RAISE = sound("entity.metal_flicker.lead_raise");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEAD_RATTLE = sound("entity.metal_flicker.lead_rattle");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEAD_HURL = sound("entity.metal_flicker.lead_hurl");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEAD_IMPACT = sound("entity.metal_flicker.lead_impact");
    public static final DeferredHolder<SoundEvent, SoundEvent> PLATINUM_SLAM = sound("entity.metal_flicker.platinum_slam");
    public static final DeferredHolder<SoundEvent, SoundEvent> PLATINUM_FLASH = sound("entity.metal_flicker.platinum_flash");
    public static final DeferredHolder<SoundEvent, SoundEvent> PLATINUM_UNFOLD = sound("entity.metal_flicker.platinum_unfold");
    public static final DeferredHolder<SoundEvent, SoundEvent> PLATINUM_SHINE = sound("entity.metal_flicker.platinum_shine");
    public static final DeferredHolder<SoundEvent, SoundEvent> GOLD_GATHER = sound("entity.metal_flicker.gold_gather");
    public static final DeferredHolder<SoundEvent, SoundEvent> GOLD_SEND = sound("entity.metal_flicker.gold_send");
    public static final DeferredHolder<SoundEvent, SoundEvent> GOLD_BLESS = sound("entity.metal_flicker.gold_bless");
    public static final DeferredHolder<SoundEvent, SoundEvent> GOLD_TETHER = sound("entity.metal_flicker.gold_tether");
    public static final DeferredHolder<SoundEvent, SoundEvent> GOLD_LASH = sound("entity.metal_flicker.gold_lash");
    public static final DeferredHolder<SoundEvent, SoundEvent> IRON_CHARGE = sound("entity.metal_flicker.iron_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> IRON_FLASH = sound("entity.metal_flicker.iron_flash");
    public static final DeferredHolder<SoundEvent, SoundEvent> IRON_BREATH = sound("entity.metal_flicker.iron_breath");
    public static final DeferredHolder<SoundEvent, SoundEvent> IRON_INHALE = sound("entity.metal_flicker.iron_inhale");
    public static final DeferredHolder<SoundEvent, SoundEvent> IRON_FAN = sound("entity.metal_flicker.iron_fan");
    public static final DeferredHolder<SoundEvent, SoundEvent> IRON_BASH = sound("entity.metal_flicker.iron_bash");
    public static final DeferredHolder<SoundEvent, SoundEvent> IRON_GUARD = sound("entity.metal_flicker.iron_guard");
    public static final DeferredHolder<SoundEvent, SoundEvent> IRON_BLOCK = sound("entity.metal_flicker.iron_block");
    public static final DeferredHolder<SoundEvent, SoundEvent> DAWNSTONE_CHARGE = sound("entity.metal_flicker.dawnstone_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> SILVER_FORM = sound("entity.metal_flicker.silver_form");
    public static final DeferredHolder<SoundEvent, SoundEvent> SILVER_SHOOT = sound("entity.metal_flicker.silver_shoot");
    public static final DeferredHolder<SoundEvent, SoundEvent> SILVER_HIT = sound("entity.metal_flicker.silver_hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> SILVER_VEIL = sound("entity.metal_flicker.silver_veil");
    public static final DeferredHolder<SoundEvent, SoundEvent> COPPER_BONK = sound("entity.metal_flicker.copper_bonk");
    public static final DeferredHolder<SoundEvent, SoundEvent> COPPER_COCK = sound("entity.metal_flicker.copper_cock");
    public static final DeferredHolder<SoundEvent, SoundEvent> COPPER_TRUMPET = sound("entity.metal_flicker.copper_trumpet");
    public static final DeferredHolder<SoundEvent, SoundEvent> COPPER_KICK = sound("entity.metal_flicker.copper_kick");
    public static final DeferredHolder<SoundEvent, SoundEvent> COPPER_DIP = sound("entity.metal_flicker.copper_dip");
    public static final DeferredHolder<SoundEvent, SoundEvent> COPPER_OPEN = sound("entity.metal_flicker.copper_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> COPPER_JET = sound("entity.metal_flicker.copper_jet");
    public static final DeferredHolder<SoundEvent, SoundEvent> COPPER_GROAN = sound("entity.metal_flicker.copper_groan");
    public static final DeferredHolder<SoundEvent, SoundEvent> COPPER_CLATTER = sound("entity.metal_flicker.copper_clatter");
    public static final DeferredHolder<SoundEvent, SoundEvent> TIN_THROW = sound("entity.metal_flicker.tin_throw");
    public static final DeferredHolder<SoundEvent, SoundEvent> TIN_WHIRL = sound("entity.metal_flicker.tin_whirl");
    public static final DeferredHolder<SoundEvent, SoundEvent> TIN_LAND = sound("entity.metal_flicker.tin_land");
    public static final DeferredHolder<SoundEvent, SoundEvent> TIN_ROLL = sound("entity.metal_flicker.tin_roll");
    public static final DeferredHolder<SoundEvent, SoundEvent> TIN_REJOIN = sound("entity.metal_flicker.tin_rejoin");
    public static final DeferredHolder<SoundEvent, SoundEvent> TIN_GROW = sound("entity.metal_flicker.tin_grow");
    public static final DeferredHolder<SoundEvent, SoundEvent> TIN_BREAK = sound("entity.metal_flicker.tin_break");
    public static final DeferredHolder<SoundEvent, SoundEvent> TIN_SCATTER = sound("entity.metal_flicker.tin_scatter");
    public static final DeferredHolder<SoundEvent, SoundEvent> TIN_REFORM = sound("entity.metal_flicker.tin_reform");
    public static final DeferredHolder<SoundEvent, SoundEvent> TIN_INHALE = sound("entity.metal_flicker.tin_inhale");
    public static final DeferredHolder<SoundEvent, SoundEvent> TIN_SHRIEK = sound("entity.metal_flicker.tin_shriek");
    public static final DeferredHolder<SoundEvent, SoundEvent> TIN_TRANCE = sound("entity.metal_flicker.tin_trance");
    public static final DeferredHolder<SoundEvent, SoundEvent> TIN_PICK = sound("entity.metal_flicker.tin_pick");
    public static final DeferredHolder<SoundEvent, SoundEvent> ZINC_ZIP = sound("entity.metal_flicker.zinc_zip");
    public static final DeferredHolder<SoundEvent, SoundEvent> ZINC_MOUNT = sound("entity.metal_flicker.zinc_mount");
    public static final DeferredHolder<SoundEvent, SoundEvent> ZINC_GUARD = sound("entity.metal_flicker.zinc_guard");
    public static final DeferredHolder<SoundEvent, SoundEvent> ZINC_SNORT = sound("entity.metal_flicker.zinc_snort");
    public static final DeferredHolder<SoundEvent, SoundEvent> ZINC_BAT = sound("entity.metal_flicker.zinc_bat");
    public static final DeferredHolder<SoundEvent, SoundEvent> ZINC_OPEN = sound("entity.metal_flicker.zinc_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> ZINC_CAGE = sound("entity.metal_flicker.zinc_cage");
    public static final DeferredHolder<SoundEvent, SoundEvent> ZINC_SWING = sound("entity.metal_flicker.zinc_swing");
    public static final DeferredHolder<SoundEvent, SoundEvent> ZINC_TOSS = sound("entity.metal_flicker.zinc_toss");
    public static final DeferredHolder<SoundEvent, SoundEvent> ZINC_CHAR = sound("block.blaze_pylon.zinc_char");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALUMINUM_WIND = sound("entity.metal_flicker.aluminum_wind");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALUMINUM_DART = sound("entity.metal_flicker.aluminum_dart");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALUMINUM_LAND = sound("entity.metal_flicker.aluminum_land");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALUMINUM_JAB = sound("entity.metal_flicker.aluminum_jab");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALUMINUM_DANCE = sound("entity.metal_flicker.aluminum_dance");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALUMINUM_WHEEL = sound("entity.metal_flicker.aluminum_wheel");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALUMINUM_ROTOR = sound("entity.metal_flicker.aluminum_rotor");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALUMINUM_COIL = sound("entity.metal_flicker.aluminum_coil");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALUMINUM_PASS = sound("entity.metal_flicker.aluminum_pass");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALUMINUM_UPDRAFT = sound("entity.metal_flicker.aluminum_updraft");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALUMINUM_BUZZ = sound("entity.metal_flicker.aluminum_buzz");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALUMINUM_BLAST = sound("entity.metal_flicker.aluminum_blast");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALUMINUM_HIT = sound("entity.metal_flicker.aluminum_hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRUM_CHARGE = sound("entity.metal_flicker.electrum_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRUM_ZAP = sound("entity.metal_flicker.electrum_zap");
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRUM_BLINK = sound("entity.metal_flicker.electrum_blink");
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRUM_APPEAR = sound("entity.metal_flicker.electrum_appear");
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRUM_SHOOT = sound("entity.metal_flicker.electrum_shoot");
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRUM_LODGE = sound("entity.metal_flicker.electrum_lodge");
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRUM_CRACKLE = sound("entity.metal_flicker.electrum_crackle");
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRUM_CREAK = sound("entity.metal_flicker.electrum_creak");
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRUM_YANK = sound("entity.metal_flicker.electrum_yank");
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRUM_HIT = sound("entity.metal_flicker.electrum_hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRUM_RETURN = sound("entity.metal_flicker.electrum_return");
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRUM_HIDE = sound("entity.metal_flicker.electrum_hide");
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRUM_BREAK = sound("entity.metal_flicker.electrum_break");
    public static final DeferredHolder<SoundEvent, SoundEvent> NICKEL_CHARGE = sound("entity.metal_flicker.nickel_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> NICKEL_REACH = sound("entity.metal_flicker.nickel_reach");
    public static final DeferredHolder<SoundEvent, SoundEvent> NICKEL_WIND = sound("entity.metal_flicker.nickel_wind");
    public static final DeferredHolder<SoundEvent, SoundEvent> NICKEL_STRIKE = sound("entity.metal_flicker.nickel_strike");
    public static final DeferredHolder<SoundEvent, SoundEvent> NICKEL_HIT = sound("entity.metal_flicker.nickel_hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> NICKEL_CLANG = sound("entity.metal_flicker.nickel_clang");
    public static final DeferredHolder<SoundEvent, SoundEvent> NICKEL_RETRACT = sound("entity.metal_flicker.nickel_retract");
    public static final DeferredHolder<SoundEvent, SoundEvent> NICKEL_REJOIN = sound("entity.metal_flicker.nickel_rejoin");
    public static final DeferredHolder<SoundEvent, SoundEvent> NICKEL_SPIN = sound("entity.metal_flicker.nickel_spin");
    public static final DeferredHolder<SoundEvent, SoundEvent> NICKEL_PING = sound("entity.metal_flicker.nickel_ping");
    public static final DeferredHolder<SoundEvent, SoundEvent> NICKEL_GRAB = sound("entity.metal_flicker.nickel_grab");
    public static final DeferredHolder<SoundEvent, SoundEvent> NICKEL_TEAR = sound("entity.metal_flicker.nickel_tear");
    public static final DeferredHolder<SoundEvent, SoundEvent> NICKEL_RING = sound("entity.metal_flicker.nickel_ring");
    public static final DeferredHolder<SoundEvent, SoundEvent> NICKEL_HURL = sound("entity.metal_flicker.nickel_hurl");
    public static final DeferredHolder<SoundEvent, SoundEvent> NICKEL_THUD = sound("entity.metal_flicker.nickel_thud");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRONZE_CLANG = sound("entity.metal_flicker.bronze_clang");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRONZE_SLAM = sound("entity.metal_flicker.bronze_slam");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRONZE_HIT = sound("entity.metal_flicker.bronze_hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRONZE_CRASH = sound("entity.metal_flicker.bronze_crash");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRONZE_THROW = sound("entity.metal_flicker.bronze_throw");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRONZE_BOUNCE = sound("entity.metal_flicker.bronze_bounce");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRONZE_CATCH = sound("entity.metal_flicker.bronze_catch");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRONZE_SNORT = sound("entity.metal_flicker.bronze_snort");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRONZE_SWOOP = sound("entity.metal_flicker.bronze_swoop");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRONZE_LEAP = sound("entity.metal_flicker.bronze_leap");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRONZE_STRIKE = sound("entity.metal_flicker.bronze_strike");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRONZE_CALL = sound("entity.metal_flicker.bronze_call");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRONZE_TOLL = sound("entity.metal_flicker.bronze_toll");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRONZE_WARD = sound("entity.metal_flicker.bronze_ward");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRONZE_SEND = sound("entity.metal_flicker.bronze_send");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRONZE_PLANT = sound("entity.metal_flicker.bronze_plant");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRONZE_LIGHT = sound("entity.metal_flicker.bronze_light");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRASS_HOP = sound("entity.metal_flicker.brass_hop");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRASS_CHIME = sound("entity.metal_flicker.brass_chime");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRASS_FLUTE = sound("entity.metal_flicker.brass_flute");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRASS_WHISTLE = sound("entity.metal_flicker.brass_whistle");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRASS_BELL = sound("entity.metal_flicker.brass_bell");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRASS_HARP = sound("entity.metal_flicker.brass_harp");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRASS_KEEP = sound("entity.metal_flicker.brass_keep");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRASS_SNAP = sound("entity.metal_flicker.brass_snap");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRASS_TIGHTEN = sound("entity.metal_flicker.brass_tighten");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRASS_THRUM = sound("entity.metal_flicker.brass_thrum");
    public static final DeferredHolder<SoundEvent, SoundEvent> CONSTANTAN_SQUEEZE = sound("entity.metal_flicker.constantan_squeeze");
    public static final DeferredHolder<SoundEvent, SoundEvent> CONSTANTAN_RAISE = sound("entity.metal_flicker.constantan_raise");
    public static final DeferredHolder<SoundEvent, SoundEvent> CONSTANTAN_SPRING = sound("entity.metal_flicker.constantan_spring");
    public static final DeferredHolder<SoundEvent, SoundEvent> CONSTANTAN_HIT = sound("entity.metal_flicker.constantan_hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> CONSTANTAN_SHATTER = sound("entity.metal_flicker.constantan_shatter");
    public static final DeferredHolder<SoundEvent, SoundEvent> CONSTANTAN_RUSH = sound("entity.metal_flicker.constantan_rush");
    public static final DeferredHolder<SoundEvent, SoundEvent> CONSTANTAN_FAINT = sound("entity.metal_flicker.constantan_faint");
    public static final DeferredHolder<SoundEvent, SoundEvent> CONSTANTAN_RATTLE = sound("entity.metal_flicker.constantan_rattle");
    public static final DeferredHolder<SoundEvent, SoundEvent> CONSTANTAN_SHRINK = sound("entity.metal_flicker.constantan_shrink");
    public static final DeferredHolder<SoundEvent, SoundEvent> CONSTANTAN_SLAM = sound("entity.metal_flicker.constantan_slam");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVAR_CRY = sound("block.blaze_pylon.invar_cry");
    // What the powers of the prism sound like. Some of them go on and on, see PrismHum.
    public static final DeferredHolder<SoundEvent, SoundEvent> PRISM_WELD = sound("block.blaze_prism.lead_weld");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRISM_FROST = sound("block.blaze_prism.silver_frost");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRISM_BUBBLES = sound("block.blaze_prism.copper_bubbles");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRISM_PULL = sound("block.blaze_prism.zinc_pull");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRISM_TEAR = sound("block.blaze_prism.electrum_tear");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRISM_STREAK = sound("block.blaze_prism.electrum_streak");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRISM_SWISH = sound("block.blaze_prism.electrum_swish");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRISM_WHIP = sound("block.blaze_prism.electrum_whip");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRISM_FIRE = sound("block.blaze_prism.dawnstone_fire");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRISM_DRILL = sound("block.blaze_prism.platinum_drill");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRISM_MAGNET = sound("block.blaze_prism.nickel_magnet");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRISM_SNAP = sound("block.blaze_prism.nickel_snap");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRISM_STRAIN = sound("block.blaze_prism.nickel_strain");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRISM_GEIGER = sound("block.blaze_prism.uranium_geiger");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRISM_FLASH = sound("block.blaze_prism.uranium_flash");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRISM_TUNE = sound("block.blaze_prism.brass_tune");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRISM_BELL = sound("block.blaze_prism.bronze_bell");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRISM_BLOW = sound("block.blaze_prism.iron_blow");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVAR_JOIN = sound("entity.metal_flicker.invar_join");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVAR_CARVE_SHORT = sound("entity.metal_flicker.invar_carve_short");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVAR_CARVE = sound("entity.metal_flicker.invar_carve");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVAR_CARVE_LONG = sound("entity.metal_flicker.invar_carve_long");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVAR_ETCHED = sound("entity.metal_flicker.invar_etched");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVAR_GLOW = sound("entity.metal_flicker.invar_glow");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVAR_EXAMINE = sound("entity.metal_flicker.invar_examine");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVAR_CHANGE = sound("entity.metal_flicker.invar_change");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVAR_SPARK = sound("entity.metal_flicker.invar_spark");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVAR_CAGE = sound("entity.metal_flicker.invar_cage");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVAR_BELLOWS = sound("entity.metal_flicker.invar_bellows");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVAR_BELLOWS_MIDDLE = sound("entity.metal_flicker.invar_bellows_middle");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVAR_BELLOWS_SHORT = sound("entity.metal_flicker.invar_bellows_short");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVAR_HATCH = sound("entity.metal_flicker.invar_hatch");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVAR_OPEN = sound("entity.metal_flicker.invar_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVAR_LAND = sound("entity.metal_flicker.invar_land");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVAR_ROLL = sound("entity.metal_flicker.invar_roll");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVAR_AIM = sound("entity.metal_flicker.invar_aim");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVAR_BLAST = sound("entity.metal_flicker.invar_blast");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVAR_COOLED = sound("entity.metal_flicker.invar_cooled");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVAR_RAM = sound("entity.metal_flicker.invar_ram");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVAR_BEREFT = sound("entity.metal_flicker.invar_bereft");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVAR_BREAK = sound("entity.metal_flicker.invar_break");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVAR_MUSTER = sound("entity.metal_flicker.invar_muster");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVAR_LIFT = sound("entity.metal_flicker.invar_lift");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVAR_DIP = sound("entity.metal_flicker.invar_dip");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVAR_DRAW = sound("entity.metal_flicker.invar_draw");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVAR_SINK = sound("entity.metal_flicker.invar_sink");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVAR_RISE = sound("entity.metal_flicker.invar_rise");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVAR_FORGED = sound("entity.metal_flicker.invar_forged");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVAR_WEAPON = sound("entity.metal_flicker.invar_weapon");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVAR_DROP = sound("entity.metal_flicker.invar_drop");
    public static final DeferredHolder<SoundEvent, SoundEvent> MITHRIL_PARRY = sound("entity.metal_flicker.mithril_parry");
    public static final DeferredHolder<SoundEvent, SoundEvent> MITHRIL_STAB = sound("entity.metal_flicker.mithril_stab");
    public static final DeferredHolder<SoundEvent, SoundEvent> MITHRIL_BROKEN = sound("entity.metal_flicker.mithril_broken");
    public static final DeferredHolder<SoundEvent, SoundEvent> MITHRIL_RESTORED = sound("entity.metal_flicker.mithril_restored");
    public static final DeferredHolder<SoundEvent, SoundEvent> MITHRIL_DASH = sound("entity.metal_flicker.mithril_dash");
    public static final DeferredHolder<SoundEvent, SoundEvent> MITHRIL_SWEEP = sound("entity.metal_flicker.mithril_sweep");
    public static final DeferredHolder<SoundEvent, SoundEvent> MITHRIL_SPARK = sound("entity.metal_flicker.mithril_spark");
    public static final DeferredHolder<SoundEvent, SoundEvent> MITHRIL_CLEANSE = sound("entity.metal_flicker.mithril_cleanse");
    public static final DeferredHolder<SoundEvent, SoundEvent> MITHRIL_IMPALE = sound("entity.metal_flicker.mithril_impale");
    public static final DeferredHolder<SoundEvent, SoundEvent> MITHRIL_PULSE = sound("entity.metal_flicker.mithril_pulse");
    public static final DeferredHolder<SoundEvent, SoundEvent> MITHRIL_FLASH = sound("entity.metal_flicker.mithril_flash");
    public static final DeferredHolder<SoundEvent, SoundEvent> MITHRIL_FLICK = sound("entity.metal_flicker.mithril_flick");
    public static final DeferredHolder<SoundEvent, SoundEvent> URANIUM_TAP = sound("entity.metal_flicker.uranium_tap");
    public static final DeferredHolder<SoundEvent, SoundEvent> URANIUM_CHARGE = sound("entity.metal_flicker.uranium_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> URANIUM_BEAM = sound("entity.metal_flicker.uranium_beam");
    public static final DeferredHolder<SoundEvent, SoundEvent> URANIUM_VAPORIZE = sound("entity.metal_flicker.uranium_vaporize");
    public static final DeferredHolder<SoundEvent, SoundEvent> URANIUM_DRAG = sound("entity.metal_flicker.uranium_drag");
    public static final DeferredHolder<SoundEvent, SoundEvent> URANIUM_MELTDOWN = sound("entity.metal_flicker.uranium_meltdown");
    public static final DeferredHolder<SoundEvent, SoundEvent> URANIUM_BLAST = sound("entity.metal_flicker.uranium_blast");
    public static final DeferredHolder<SoundEvent, SoundEvent> URANIUM_WHINE = sound("entity.metal_flicker.uranium_whine");
    public static final DeferredHolder<SoundEvent, SoundEvent> BUBBLE_HIT = sound("block.enchanted_bubble.hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> BUBBLE_IMPACT = sound("block.enchanted_bubble.impact");
    public static final DeferredHolder<SoundEvent, SoundEvent> BUBBLE_TUMBLE = sound("block.enchanted_bubble.tumble");
    public static final DeferredHolder<SoundEvent, SoundEvent> BUBBLE_AMBIENT = sound("block.enchanted_bubble.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> BUBBLE_CLOSE = sound("block.enchanted_bubble.close");
    public static final DeferredHolder<SoundEvent, SoundEvent> BUBBLE_OPEN = sound("block.enchanted_bubble.open");
    public static final DeferredHolder<SoundEvent, SoundEvent> BUBBLE_REFUSE = sound("block.enchanted_bubble.refuse");
    public static final DeferredHolder<SoundEvent, SoundEvent> CORE_HUM = sound("block.bubble_core.hum");
    public static final DeferredHolder<SoundEvent, SoundEvent> CORE_START = sound("block.bubble_core.start");
    public static final DeferredHolder<SoundEvent, SoundEvent> CORE_STOP = sound("block.bubble_core.stop");
    public static final DeferredHolder<SoundEvent, SoundEvent> CORE_CATCH = sound("block.bubble_core.catch");
    public static final DeferredHolder<SoundEvent, SoundEvent> BUBBLE_PYLON_TUNE = sound("block.bubble_pylon.tune");
    public static final DeferredHolder<SoundEvent, SoundEvent> BUBBLE_PYLON_BOND = sound("block.bubble_pylon.bond");
    public static final DeferredHolder<SoundEvent, SoundEvent> BUBBLE_PYLON_FETCH = sound("block.bubble_pylon.fetch");
    public static final DeferredHolder<SoundEvent, SoundEvent> HELM_RISE = sound("block.flickering_helm.rise");
    public static final DeferredHolder<SoundEvent, SoundEvent> HELM_CATCH = sound("block.flickering_helm.catch");
    public static final DeferredHolder<SoundEvent, SoundEvent> GLASS_CATCH = sound("block.sparkling_foolglass.catch");
    public static final DeferredHolder<SoundEvent, SoundEvent> BONE_RASP = sound("entity.bone_blaze.rasp");
    public static final DeferredHolder<SoundEvent, SoundEvent> BONE_HURT = sound("entity.bone_blaze.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> BONE_CRUMBLE = sound("entity.bone_blaze.crumble");
    public static final DeferredHolder<SoundEvent, SoundEvent> BONE_PUFF = sound("entity.bone_blaze.puff");

    /** A bubble that also survives out of the water, unlike vanilla's. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BUBBLE = PARTICLES.register("bubble", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> FOAM = PARTICLES.register("foam", () -> new SimpleParticleType(false));
    /** Only here to have its pictures loaded. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> CHAR = PARTICLES.register("char", () -> new SimpleParticleType(false));

    /** In the colors of a metal: licks of fire, points of light, and the flames of a long breath. */
    public static final DeferredHolder<ParticleType<?>, Glint.Type> METAL_FLAME = PARTICLES.register("metal_flame", Glint.Type::new);
    public static final DeferredHolder<ParticleType<?>, Glint.Type> GLOW = PARTICLES.register("glow", Glint.Type::new);
    /** What flies off metal that is struck. */
    public static final DeferredHolder<ParticleType<?>, Glint.Type> METAL_SPARK = PARTICLES.register("metal_spark", Glint.Type::new);
    /** One pixel that drifts up from a fire. */
    public static final DeferredHolder<ParticleType<?>, Glint.Type> DRIFTING_SPARK = PARTICLES.register("drifting_spark", Glint.Type::new);
    public static final DeferredHolder<ParticleType<?>, Glint.Type> FIRE_BREATH = PARTICLES.register("fire_breath", Glint.Type::new);
    /** What the stream of a copper blaze throws around, in the colors of the fluid. */
    public static final DeferredHolder<ParticleType<?>, Droplet.Type> DROPLET = PARTICLES.register("droplet", Droplet.Type::new);
    /** The lightning of the electrum ones. */
    public static final DeferredHolder<ParticleType<?>, Arc.Type> ARC = PARTICLES.register("arc", Arc.Type::new);
    /** Large things that come out of a prism. */
    public static final DeferredHolder<ParticleType<?>, Flourish.Type> FLOURISH = PARTICLES.register("flourish", Flourish.Type::new);
    /** The sound of a bronze blaze, on its way to somebody. */
    public static final DeferredHolder<ParticleType<?>, Chime.Type> CHIME = PARTICLES.register("chime", Chime.Type::new);
    /** The music of the brass ones. */
    public static final DeferredHolder<ParticleType<?>, Tune.Type> TUNE = PARTICLES.register("tune", Tune.Type::new);

    public static final DeferredHolder<MobEffect, PinnedEffect> PINNED = EFFECTS.register("pinned", PinnedEffect::new);
    public static final DeferredHolder<MobEffect, BubbledEffect> BUBBLED = EFFECTS.register("bubbled", BubbledEffect::new);
    /** The original, which only exists while Alex's Caves is installed. */
    public static final DeferredHolder<MobEffect, MobEffect> ALEXS_BUBBLED = DeferredHolder.create(Registries.MOB_EFFECT,
            ResourceLocation.fromNamespaceAndPath("alexscaves", "bubbled"));

    /** The radiation of Alex's Caves. */
    public static final DeferredHolder<MobEffect, MobEffect> IRRADIATED = DeferredHolder.create(Registries.MOB_EFFECT,
            ResourceLocation.fromNamespaceAndPath("alexscaves", "irradiated"));

    /** Tells clients which entities are inside a bubble. The game only tells players about their own effects. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> IN_BUBBLE = ATTACHMENTS.register("in_bubble", () ->
            AttachmentType.builder(() -> false).serialize(Codec.BOOL).sync(ByteBufCodecs.BOOL).build());
    /** On chunks: where the blocks of guarded ruins are. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<LongOpenHashSet>> RUIN_BLOCKS = positions("ruin_blocks");
    /** On chunks: where somebody placed lava. It stays after the lava is gone, as whatever comes there next is not natural either. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<LongOpenHashSet>> PLACED_LAVA = positions("placed_lava");
    /** On tamed Flickers and blazes. Never ask for it without checking, there is no default. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Bond>> BOND = ATTACHMENTS.register("bond", () ->
            AttachmentType.<Bond>builder(() -> {
                throw new IllegalStateException("not tamed");
            }).serialize(Bond.CODEC).sync(Bond.STREAM_CODEC).build());
    /** On the stand-in of a blaze that guards its pylon: whom it goes for. Never ask for it without checking, there is no default. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Turret>> TURRET = ATTACHMENTS.register("turret", () ->
            AttachmentType.<Turret>builder(() -> {
                throw new IllegalStateException("not a turret");
            }).build());
    /** On whoever is being hosed down by a copper blaze. Never ask for it without checking, there is no default. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Drench>> DRENCHED = ATTACHMENTS.register("drenched", () ->
            AttachmentType.<Drench>builder(() -> {
                throw new IllegalStateException("dry");
            }).sync(Drench.STREAM_CODEC).build());
    /** On players whose blow a bronze Flicker has beaten aside. Never ask for it without checking, there is no default. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Rattled>> RATTLED = ATTACHMENTS.register("rattled", () ->
            AttachmentType.<Rattled>builder(() -> {
                throw new IllegalStateException("steady");
            }).sync(Rattled.STREAM_CODEC).build());
    /** Players whom a blaze in a pylon is after although they are friends. Nobody saves that. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Set<UUID>>> MARKED = ATTACHMENTS.register("marked", () -> AttachmentType.<Set<UUID>>builder(() -> Set.of()).build());
    /** On players whom the flash of a rune has blinded. Never ask for it without checking, there is no default. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Dazzled>> DAZZLED = ATTACHMENTS.register("dazzled", () ->
            AttachmentType.<Dazzled>builder(() -> {
                throw new IllegalStateException("sees well");
            }).sync((holder, to) -> holder == to, Dazzled.STREAM_CODEC).build());
    /** On those under the command of a bronze blaze. Not saved, as neither is the command. Never ask for it without checking, there is no default. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Orders>> ORDERS = ATTACHMENTS.register("orders", () ->
            AttachmentType.<Orders>builder(() -> {
                throw new IllegalStateException("on its own");
            }).sync(Orders.STREAM_CODEC).build());
    /** On what a bronze blaze has raised. Never ask for it without checking, there is no default. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Raised>> RAISED = ATTACHMENTS.register("raised", () ->
            AttachmentType.<Raised>builder(() -> {
                throw new IllegalStateException("born");
            }).serialize(Raised.CODEC).sync(Raised.STREAM_CODEC).build());
    /** On a Flicker that an invar blaze is just making. Never ask for it without checking, there is no default. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Forged>> FORGED = ATTACHMENTS.register("forged", () ->
            AttachmentType.<Forged>builder(() -> {
                throw new IllegalStateException("not made by anybody");
            }).serialize(Forged.CODEC).sync(Forged.STREAM_CODEC).build());
    /** On monsters that run from a tame bronze blaze: until when. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> AFRAID = ATTACHMENTS.register("afraid", () ->
            AttachmentType.builder(() -> 0L).build());
    /** On those whom a note of a brass blaze keeps safe from the next hit. Never ask for it without checking, there is no default. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<GuardNote>> GUARD_NOTE = ATTACHMENTS.register("guard_note", () ->
            AttachmentType.<GuardNote>builder(() -> {
                throw new IllegalStateException("no note");
            }).serialize(GuardNote.CODEC).sync(GuardNote.STREAM_CODEC).build());
    /** On those whose effects a brass blaze in a prism makes last longer. Never ask for it without checking, there is no default. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Encore>> ENCORE = ATTACHMENTS.register("encore", () ->
            AttachmentType.<Encore>builder(() -> {
                throw new IllegalStateException("no encore");
            }).serialize(Encore.CODEC).build());
    /** On blazes: for how many ticks they have been away from the Nether. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Integer>> COOLING = ATTACHMENTS.register("cooling", () ->
            AttachmentType.builder(() -> 0).serialize(Codec.INT).build());

    /** On tame blazes that carry a totem. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> BLESSED = ATTACHMENTS.register("blessed", () ->
            AttachmentType.builder(() -> false).serialize(Codec.BOOL).build());
    /** On the heart of a blaze that lies in its molten metal: for how many ticks. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Integer>> REVIVAL = ATTACHMENTS.register("revival", () ->
            AttachmentType.builder(() -> 0).build());

    /** The rod of a metal, from any mod that has one. */
    public static final DeferredHolder<LootPoolEntryType, LootPoolEntryType> FIRST_OF_TAG = LOOT_ENTRIES.register("first_of_tag", () -> new LootPoolEntryType(FirstOfTag.CODEC));

    /** The fire of a Flicker. */
    public static final ResourceKey<DamageType> SCORCH = ResourceKey.create(Registries.DAMAGE_TYPE, TheBrine.id("scorch"));

    /** The beams of the platinum ones, and the spikes of the silver ones. */
    public static final ResourceKey<DamageType> LIGHT = ResourceKey.create(Registries.DAMAGE_TYPE, TheBrine.id("light"));
    public static final ResourceKey<DamageType> SILVER = ResourceKey.create(Registries.DAMAGE_TYPE, TheBrine.id("silver"));

    /** The lightning of the electrum ones, which no shield stops, and their rods, which hit all at once. */
    public static final ResourceKey<DamageType> SHOCK = ResourceKey.create(Registries.DAMAGE_TYPE, TheBrine.id("shock"));
    public static final ResourceKey<DamageType> SKEWER = ResourceKey.create(Registries.DAMAGE_TYPE, TheBrine.id("skewer"));

    /** The rods of a nickel Flicker, which can hit from two sides at once, and what a nickel blaze throws. */
    public static final ResourceKey<DamageType> POMMEL = ResourceKey.create(Registries.DAMAGE_TYPE, TheBrine.id("pommel"));
    public static final ResourceKey<DamageType> HURLED = ResourceKey.create(Registries.DAMAGE_TYPE, TheBrine.id("hurled"));

    /** A wall in the way of somebody whom a bronze Flicker has sent flying, and the blue fire of a bone blaze. */
    public static final ResourceKey<DamageType> SLAMMED = ResourceKey.create(Registries.DAMAGE_TYPE, TheBrine.id("slammed"));
    /** The ground and the ceiling, for somebody in the hands of a constantan blaze. */
    public static final ResourceKey<DamageType> BASHED = ResourceKey.create(Registries.DAMAGE_TYPE, TheBrine.id("bashed"));
    public static final ResourceKey<DamageType> SOUL_CHARGE_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, TheBrine.id("soul_charge"));

    /** What a zinc Flicker takes in for somebody else. */
    public static final ResourceKey<DamageType> STRAIN = ResourceKey.create(Registries.DAMAGE_TYPE, TheBrine.id("strain"));

    /** The waves of a uranium Flicker, which spare nobody, the beam of a uranium blaze, and what becomes of that in the end. */
    public static final ResourceKey<DamageType> RADIATION = ResourceKey.create(Registries.DAMAGE_TYPE, TheBrine.id("radiation"));
    public static final ResourceKey<DamageType> GAMMA = ResourceKey.create(Registries.DAMAGE_TYPE, TheBrine.id("gamma"));
    public static final ResourceKey<DamageType> MELTDOWN = ResourceKey.create(Registries.DAMAGE_TYPE, TheBrine.id("meltdown"));
    /** Whom radiation does nothing to, who does not run from it either, and what keeps it out, a quarter for each piece. */
    public static final TagKey<EntityType<?>> IMMUNE_TO_RADIATION = TagKey.create(Registries.ENTITY_TYPE, TheBrine.id("immune_to_radiation"));
    public static final TagKey<EntityType<?>> NOT_AFRAID_OF_RADIATION = TagKey.create(Registries.ENTITY_TYPE, TheBrine.id("not_afraid_of_radiation"));
    public static final TagKey<Item> KEEPS_RADIATION_OUT = TagKey.create(Registries.ITEM, TheBrine.id("keeps_radiation_out"));
    /** What a nuclear explosion leaves standing, besides everything that is as tough as obsidian. */
    public static final TagKey<Block> SURVIVES_MELTDOWNS = TagKey.create(Registries.BLOCK, TheBrine.id("survives_meltdowns"));

    /** What iron blazes in pylons can help, besides all that they find out by themselves, and what of it counts as fuel if it is a fluid. */
    public static final TagKey<Block> HEAT_PRODUCERS = TagKey.create(Registries.BLOCK, TheBrine.id("heat_producers"));
    public static final TagKey<Fluid> HEATING_FUELS = TagKey.create(Registries.FLUID, TheBrine.id("heating_fuels"));

    /** On whom no zinc Flicker sits, whom no zinc blaze carries off, and which shots its rods cannot do anything about. */
    public static final TagKey<EntityType<?>> TOO_BIG_TO_GUARD = TagKey.create(Registries.ENTITY_TYPE, TheBrine.id("too_big_to_guard"));
    /** What the runes of invar Flickers do to somebody: one of these. */
    public static final TagKey<MobEffect> RUNE_CURSES = TagKey.create(Registries.MOB_EFFECT, TheBrine.id("rune_effects"));
    public static final TagKey<EntityType<?>> CANNOT_BE_CAGED = TagKey.create(Registries.ENTITY_TYPE, TheBrine.id("cannot_be_caged"));
    public static final TagKey<EntityType<?>> CANNOT_BE_BATTED = TagKey.create(Registries.ENTITY_TYPE, TheBrine.id("cannot_be_batted"));
    /** What walls of force do not mind: fire and lightning. */
    public static final TagKey<DamageType> CANNOT_HURT_FORCE_FIELDS = TagKey.create(Registries.DAMAGE_TYPE, TheBrine.id("cannot_hurt_force_fields"));
    /** What the field around a pylon lets through, besides the friends of whoever has put it there: what does good. */
    public static final TagKey<EntityType<?>> PASSES_BASTIONS = TagKey.create(Registries.ENTITY_TYPE, TheBrine.id("passes_bastions"));
    /** Who does not care what a bronze blaze wants, and is not afraid of it either. */
    public static final TagKey<EntityType<?>> CANNOT_BE_COMMANDED = TagKey.create(Registries.ENTITY_TYPE, TheBrine.id("cannot_be_commanded"));

    /** What invar blazes forge. Nickel blazes hold on to these also when there is nobody to throw them at. */
    public static final TagKey<Item> FORGED_ARMS = TagKey.create(Registries.ITEM, TheBrine.id("forged_arms"));
    /** What wins over any Flicker and any blaze at once, but only for players in creative mode. */
    public static final TagKey<Item> TAMES_AT_ONCE = TagKey.create(Registries.ITEM, TheBrine.id("tames_at_once"));
    /** What tame blazes put on their heads besides helmets, and which of all that keeps them warm. */
    /** What makes a nickel blaze reach for guns, and for which ones. Those on neither list go with a tricorne. */
    public static final TagKey<Item> COWBOY_HATS = TagKey.create(Registries.ITEM, TheBrine.id("cowboy_hats")), TRICORNES = TagKey.create(Registries.ITEM, TheBrine.id("tricornes")),
            COWBOY_GUNS = TagKey.create(Registries.ITEM, TheBrine.id("cowboy_guns")), TRICORNE_GUNS = TagKey.create(Registries.ITEM, TheBrine.id("tricorne_guns"));
    public static final TagKey<Item> HATS = TagKey.create(Registries.ITEM, TheBrine.id("blaze_hats"));
    public static final TagKey<Item> KEEPS_WARM = TagKey.create(Registries.ITEM, TheBrine.id("keeps_blazes_warm"));
    /** What a nickel blaze can pick up and tear out: the lists of Alex's Caves, and whatever anybody adds to those or to these. */
    public static final TagKey<Item> MAGNETIC_ITEMS = TagKey.create(Registries.ITEM, TheBrine.id("magnetic_items"));
    public static final TagKey<Block> MAGNETIC_BLOCKS = TagKey.create(Registries.BLOCK, TheBrine.id("magnetic_blocks"));

    public static final TagKey<Structure> GUARDED_RUINS = TagKey.create(Registries.STRUCTURE, TheBrine.id("guarded_ruins"));
    public static final TagKey<Structure> OCEAN_MONUMENTS = TagKey.create(Registries.STRUCTURE, TheBrine.id("ocean_monuments"));

    private Content() {
    }

    /** The effect that a Brine puts on others: the one from Alex's Caves if there is one. */
    public static Holder<MobEffect> bubbled() {
        return ALEXS_BUBBLED.isBound() ? ALEXS_BUBBLED : BUBBLED;
    }

    public static EntityType<? extends MetalFlicker> flicker(Metal metal) {
        return METAL_FLICKERS.get(metal).get();
    }

    public static EntityType<? extends MetalBlaze> blaze(Metal metal) {
        return METAL_BLAZES.get(metal).get();
    }

    /** The spawn eggs of the Flicker and the blaze of this metal. */
    public static List<Item> eggs(Metal metal) {
        return METAL_EGGS.get(metal).stream().map(Supplier::get).toList();
    }

    /** They only come from molten metal, never on their own. */
    private static <F extends MetalFlicker, B extends MetalBlaze> void metal(Metal metal, EntityType.EntityFactory<F> flicker, EntityType.EntityFactory<B> blaze) {
        String name = metal.getSerializedName();
        DeferredHolder<EntityType<?>, EntityType<F>> flickerType = ENTITIES.register(name + "_flicker", id ->
                EntityType.Builder.of(flicker, MobCategory.valueOf("THE_BRINE_LAVA")).sized(0.6F, 1.25F).eyeHeight(1.05F).fireImmune().clientTrackingRange(8).build(id.toString()));
        DeferredHolder<EntityType<?>, EntityType<B>> blazeType = ENTITIES.register(name + "_blaze", id ->
                EntityType.Builder.of(blaze, MobCategory.MONSTER).sized(0.6F, 1.8F).eyeHeight(1.53F).fireImmune().clientTrackingRange(8).build(id.toString()));
        METAL_FLICKERS.put(metal, DeferredHolder.create(flickerType.getKey()));
        METAL_BLAZES.put(metal, DeferredHolder.create(blazeType.getKey()));
        METAL_EGGS.put(metal, List.of(
                ITEMS.register(name + "_flicker_spawn_egg", () -> new DeferredSpawnEggItem(flickerType, 0x2A2220, metal.flame, new Item.Properties())),
                ITEMS.register(name + "_blaze_spawn_egg", () -> new DeferredSpawnEggItem(blazeType, metal.dark, metal.light, new Item.Properties()))));
    }

    private static <T extends Entity> DeferredHolder<EntityType<?>, EntityType<T>> projectile(String name, EntityType.EntityFactory<T> factory, float size) {
        return ENTITIES.register(name, id -> EntityType.Builder.of(factory, MobCategory.MISC).sized(size, size).fireImmune().clientTrackingRange(6).updateInterval(1).noSummon().build(id.toString()));
    }

    private static DeferredHolder<AttachmentType<?>, AttachmentType<LongOpenHashSet>> positions(String name) {
        return ATTACHMENTS.register(name, () -> AttachmentType.builder(() -> new LongOpenHashSet())
                .serialize(Codec.LONG_STREAM.xmap(stream -> new LongOpenHashSet(stream.toArray()), set -> LongStream.of(set.toLongArray())))
                .build());
    }

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, id -> SoundEvent.createVariableRangeEvent(id));
    }

    static void register(IEventBus modBus) {
        ForgedArms.register(ITEMS);
        ENTITIES.register(modBus);
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
        ITEMS.register(modBus);
        SOUNDS.register(modBus);
        PARTICLES.register(modBus);
        EFFECTS.register(modBus);
        LOOT_ENTRIES.register(modBus);
        ATTACHMENTS.register(modBus);
        MENUS.register(modBus);
    }
}
