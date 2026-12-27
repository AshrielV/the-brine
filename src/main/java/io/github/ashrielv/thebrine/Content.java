package io.github.ashrielv.thebrine;

import javax.annotation.Nullable;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.ItemStack;
import io.github.ashrielv.thebrine.data.Attachment;
import com.mojang.serialization.Codec;
import io.github.ashrielv.thebrine.effect.BubbledEffect;
import io.github.ashrielv.thebrine.effect.PinnedEffect;
import io.github.ashrielv.thebrine.entity.Brine;
import io.github.ashrielv.thebrine.entity.Ember;
import io.github.ashrielv.thebrine.entity.FlameWave;
import io.github.ashrielv.thebrine.entity.Flicker;
import io.github.ashrielv.thebrine.entity.WaterBolt;
import io.github.ashrielv.thebrine.entity.Wave;
import io.github.ashrielv.thebrine.kindle.Kindle;
import io.github.ashrielv.thebrine.kindle.Scorchling;
import io.github.ashrielv.thebrine.kindle.Sparkling;
import io.github.ashrielv.thebrine.metal.Afterimage;
import io.github.ashrielv.thebrine.metal.AluminumBlaze;
import io.github.ashrielv.thebrine.metal.AluminumFlicker;
import io.github.ashrielv.thebrine.metal.Arc;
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
import io.github.ashrielv.thebrine.metal.Drench;
import io.github.ashrielv.thebrine.metal.Droplet;
import io.github.ashrielv.thebrine.metal.ElectrumBlaze;
import io.github.ashrielv.thebrine.metal.ElectrumFlicker;
import io.github.ashrielv.thebrine.metal.ElectrumRod;
import io.github.ashrielv.thebrine.metal.FirstOfTag;
import io.github.ashrielv.thebrine.metal.ForceField;
import io.github.ashrielv.thebrine.metal.Forged;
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
import io.github.ashrielv.thebrine.metal.LeadFlicker;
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
import io.github.ashrielv.thebrine.metal.PlatinumBlaze;
import io.github.ashrielv.thebrine.metal.PlatinumFlicker;
import io.github.ashrielv.thebrine.metal.RadiationWave;
import io.github.ashrielv.thebrine.metal.Raised;
import io.github.ashrielv.thebrine.metal.Rattled;
import io.github.ashrielv.thebrine.metal.RuneBurst;
import io.github.ashrielv.thebrine.metal.Scrap;
import io.github.ashrielv.thebrine.metal.SilverBlaze;
import io.github.ashrielv.thebrine.metal.SilverFlicker;
import io.github.ashrielv.thebrine.metal.SilverSpike;
import io.github.ashrielv.thebrine.metal.SoulCharge;
import io.github.ashrielv.thebrine.metal.Stain;
import io.github.ashrielv.thebrine.metal.TinBlaze;
import io.github.ashrielv.thebrine.metal.TinFlicker;
import io.github.ashrielv.thebrine.metal.TinRod;
import io.github.ashrielv.thebrine.metal.Tune;
import io.github.ashrielv.thebrine.metal.UraniumBlaze;
import io.github.ashrielv.thebrine.metal.UraniumFlicker;
import io.github.ashrielv.thebrine.metal.ZincBlaze;
import io.github.ashrielv.thebrine.metal.ZincFlicker;
import io.github.ashrielv.thebrine.pet.Bond;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.LongStream;

/** Everything the mod registers. */
public final class Content {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, TheBrine.MODID);
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, TheBrine.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, TheBrine.MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, TheBrine.MODID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, TheBrine.MODID);
    private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, TheBrine.MODID);
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, TheBrine.MODID);
    private static final DeferredRegister<LootPoolEntryType> LOOT_ENTRIES = DeferredRegister.create(Registries.LOOT_POOL_ENTRY_TYPE, TheBrine.MODID);

    /** Those of their own, see there. */
    private static final MobCategory LAVA = MobCategory.create("THE_BRINE_LAVA", "the_brine:lava", 3, false, false, 128);
    private static final MobCategory COAL = MobCategory.create("THE_BRINE_COAL", "the_brine:coal", 2, true, false, 128);

    public static final RegistryObject<EntityType<Brine>> BRINE = ENTITIES.register("brine", () ->
            EntityType.Builder.of(Brine::new, MobCategory.MONSTER).sized(0.6F, 1.8F).clientTrackingRange(12).build("brine"));
    public static final RegistryObject<EntityType<WaterBolt>> WATER_BOLT = ENTITIES.register("water_bolt", () ->
            EntityType.Builder.<WaterBolt>of(WaterBolt::new, MobCategory.MISC).sized(0.6F, 0.6F).updateInterval(1).noSummon().build("water_bolt"));
    public static final RegistryObject<EntityType<Wave>> WAVE = ENTITIES.register("wave", () ->
            EntityType.Builder.<Wave>of(Wave::new, MobCategory.MISC).sized(0.9F, 0.9F).updateInterval(1).noSummon().build("wave"));
    /** In a category of its own, so that all the monsters in the dark do not use up its chances. */
    public static final RegistryObject<EntityType<Flicker>> FLICKER = ENTITIES.register("flicker", () ->
            EntityType.Builder.of(Flicker::new, LAVA).sized(0.6F, 1.25F).fireImmune().clientTrackingRange(8).build("flicker"));
    /** The three that come before a Flicker. Scorchlings have a category of their own, as bats would use up all the chances. */
    public static final RegistryObject<EntityType<Sparkling>> SPARKLING = ENTITIES.register("sparkling", () ->
            EntityType.Builder.of(Sparkling::new, MobCategory.MONSTER).sized(0.25F, 0.25F).fireImmune().clientTrackingRange(6).build("sparkling"));
    public static final RegistryObject<EntityType<Scorchling>> SCORCHLING = ENTITIES.register("scorchling", () ->
            EntityType.Builder.of(Scorchling::new, COAL).sized(0.5F, 0.6F).fireImmune().clientTrackingRange(6).build("scorchling"));
    public static final RegistryObject<EntityType<Kindle>> KINDLE = ENTITIES.register("kindle", () ->
            EntityType.Builder.of(Kindle::new, MobCategory.MONSTER).sized(0.5F, 0.65F).fireImmune().clientTrackingRange(8).build("kindle"));
    public static final RegistryObject<EntityType<FlameWave>> FLAME_WAVE = ENTITIES.register("flame_wave", () ->
            EntityType.Builder.<FlameWave>of(FlameWave::new, MobCategory.MISC).sized(0.5F, 0.5F).fireImmune().noSave().noSummon().build("flame_wave"));
    public static final RegistryObject<EntityType<Ember>> EMBER = ENTITIES.register("ember", () ->
            EntityType.Builder.<Ember>of(Ember::new, MobCategory.MISC).sized(0.125F, 0.125F).fireImmune().clientTrackingRange(6).updateInterval(2).noSummon().build("ember"));

    private static final Map<Metal, RegistryObject<? extends EntityType<? extends MetalFlicker>>> METAL_FLICKERS = new EnumMap<>(Metal.class);
    private static final Map<Metal, RegistryObject<? extends EntityType<? extends MetalBlaze>>> METAL_BLAZES = new EnumMap<>(Metal.class);
    private static final Map<Metal, List<RegistryObject<Item>>> METAL_EGGS = new EnumMap<>(Metal.class);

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

    public static final RegistryObject<EntityType<MoltenGlob>> MOLTEN_GLOB = projectile("molten_glob", MoltenGlob::new, 0.5F);
    public static final RegistryObject<EntityType<HurledRod>> HURLED_ROD = projectile("hurled_rod", HurledRod::new, 0.3F);
    public static final RegistryObject<EntityType<Mote>> MOTE = projectile("mote", Mote::new, 0.25F);
    public static final RegistryObject<EntityType<SilverSpike>> SILVER_SPIKE = projectile("silver_spike", SilverSpike::new, 0.3F);
    /** Saved, as it may carry something, and larger than it looks, as somebody has to hit it. */
    public static final RegistryObject<EntityType<TinRod>> TIN_ROD = ENTITIES.register("tin_rod", () ->
            EntityType.Builder.<TinRod>of(TinRod::new, MobCategory.MISC).sized(0.45F, 0.5F).fireImmune().clientTrackingRange(6).updateInterval(1).noSummon().build("tin_rod"));
    /** Seen from far away, as the lightning between them is. The one that its blaze flees to is saved, see there. */
    public static final RegistryObject<EntityType<ElectrumRod>> ELECTRUM_ROD = ENTITIES.register("electrum_rod", () ->
            EntityType.Builder.<ElectrumRod>of(ElectrumRod::new, MobCategory.MISC).sized(0.5F, 0.5F).fireImmune().clientTrackingRange(8).updateInterval(1).noSummon().build("electrum_rod"));
    /** Both are seen from far away, as the tethers are a part of them. */
    public static final RegistryObject<EntityType<NickelRod>> NICKEL_ROD = ENTITIES.register("nickel_rod", () ->
            EntityType.Builder.<NickelRod>of(NickelRod::new, MobCategory.MISC).sized(0.6F, 0.6F).fireImmune().clientTrackingRange(8).updateInterval(1).noSummon().build("nickel_rod"));
    public static final RegistryObject<EntityType<Scrap>> SCRAP = ENTITIES.register("scrap", () ->
            EntityType.Builder.<Scrap>of(Scrap::new, MobCategory.MISC).sized(0.7F, 0.7F).fireImmune().clientTrackingRange(8).updateInterval(1).noSummon().build("scrap"));

    /** Spinning flat through the air. */
    public static final RegistryObject<EntityType<BronzeCross>> BRONZE_CROSS = projectile("bronze_cross", BronzeCross::new, 0.5F);
    public static final RegistryObject<EntityType<BronzeRod>> BRONZE_ROD = ENTITIES.register("bronze_rod", () ->
            EntityType.Builder.<BronzeRod>of(BronzeRod::new, MobCategory.MISC).sized(0.4F, 0.8F).fireImmune().clientTrackingRange(8).updateInterval(1).noSummon().build("bronze_rod"));
    /** Only a tame bronze blaze raises them, and they are gone when that has no use for them any more. */
    public static final RegistryObject<EntityType<BoneBlaze>> BONE_BLAZE = ENTITIES.register("bone_blaze", () ->
            EntityType.Builder.of(BoneBlaze::new, MobCategory.MONSTER).sized(0.6F, 1.8F).fireImmune().clientTrackingRange(8).build("bone_blaze"));
    public static final RegistryObject<EntityType<SoulCharge>> SOUL_CHARGE = projectile("soul_charge", SoulCharge::new, 0.35F);

    /** Its size changes all the time, this is only what it starts with. */
    public static final RegistryObject<EntityType<ForceField>> FORCE_FIELD = ENTITIES.register("force_field", () ->
            EntityType.Builder.<ForceField>of(ForceField::new, MobCategory.MISC).sized(1, 1).fireImmune().clientTrackingRange(8).updateInterval(1).noSummon().noSave().build("force_field"));

    /** Somebody that an invar blaze has made. It needs one to follow, so there is no way to summon it. */
    public static final RegistryObject<EntityType<Forgeling>> FORGELING = ENTITIES.register("forgeling", () ->
            EntityType.Builder.<Forgeling>of(Forgeling::new, MobCategory.MISC).sized(Forgeling.SIZE, Forgeling.SIZE).fireImmune().clientTrackingRange(8).updateInterval(1).noSummon().build("forgeling"));
    public static final RegistryObject<EntityType<RuneBurst>> RUNE_BURST = ENTITIES.register("rune_burst", () ->
            EntityType.Builder.<RuneBurst>of(RuneBurst::new, MobCategory.MISC).sized(0.25F, 0.25F).fireImmune().clientTrackingRange(6).updateInterval(20).noSummon().noSave().build("rune_burst"));
    /** What a mithril blaze leaves behind when it is fast, and the spark that comes of it. */
    public static final RegistryObject<EntityType<Afterimage>> AFTERIMAGE = projectile("afterimage", Afterimage::new, 0.4F);
    /** What comes out of the rods of a uranium Flicker, and out of a uranium blaze that nobody has stopped in time. */
    public static final RegistryObject<EntityType<RadiationWave>> RADIATION_WAVE = ENTITIES.register("radiation_wave", () ->
            EntityType.Builder.<RadiationWave>of(RadiationWave::new, MobCategory.MISC).sized(0.25F, 0.25F).fireImmune().clientTrackingRange(6).updateInterval(20).noSummon().noSave().build("radiation_wave"));
    public static final RegistryObject<EntityType<NuclearBlast>> NUCLEAR_BLAST = ENTITIES.register("nuclear_blast", () ->
            EntityType.Builder.<NuclearBlast>of(NuclearBlast::new, MobCategory.MISC).sized(0.25F, 0.25F).fireImmune().clientTrackingRange(16).updateInterval(20).noSummon().noSave().build("nuclear_blast"));
    public static final RegistryObject<Item> BRINE_SPAWN_EGG = ITEMS.register("brine_spawn_egg", () ->
            new ForgeSpawnEggItem(BRINE, 0x03CDFF, 0x00CC99, new Item.Properties()));
    /** Only a drop so far, it has no use yet. */
    public static final RegistryObject<Item> BRINE_ROD = ITEMS.register("brine_rod", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> FLICKER_SPAWN_EGG = ITEMS.register("flicker_spawn_egg", () ->
            new ForgeSpawnEggItem(FLICKER, 0x2A2220, 0xF0701A, new Item.Properties()));
    public static final RegistryObject<Item> SPARKLING_SPAWN_EGG = ITEMS.register("sparkling_spawn_egg", () ->
            new ForgeSpawnEggItem(SPARKLING, 0xFFA632, 0xFFF0B0, new Item.Properties()));
    public static final RegistryObject<Item> SCORCHLING_SPAWN_EGG = ITEMS.register("scorchling_spawn_egg", () ->
            new ForgeSpawnEggItem(SCORCHLING, 0x1F1F24, 0x6C6C78, new Item.Properties()));
    public static final RegistryObject<Item> KINDLE_SPAWN_EGG = ITEMS.register("kindle_spawn_egg", () ->
            new ForgeSpawnEggItem(KINDLE, 0x413127, 0xFFA632, new Item.Properties()));
    /** Burns three times as long as coal. */
    public static final RegistryObject<Item> FLICKERING_ROD = ITEMS.register("flickering_rod", () -> new Item(new Item.Properties()) {
        @Override
        public int getBurnTime(ItemStack stack, @Nullable RecipeType<?> recipe) {
            return 4800;
        }
    });

    /** What is left of a copper Flicker or blaze after too much time under water. */
    public static final RegistryObject<OxidizedPile> OXIDIZED_PILE = BLOCKS.register("oxidized_copper_pile", () -> new OxidizedPile(BlockBehaviour.Properties.of()
            .mapColor(MapColor.WARPED_NYLIUM).strength(1.5F, 6).sound(SoundType.COPPER).noOcclusion().pushReaction(PushReaction.BLOCK)));
    /** It is somebody, so there are no stacks of it. */
    public static final RegistryObject<BlockItem> OXIDIZED_PILE_ITEM = ITEMS.register("oxidized_copper_pile", () -> new BlockItem(OXIDIZED_PILE.get(), new Item.Properties().stacksTo(1)));
    public static final RegistryObject<BlockEntityType<OxidizedPile.Remains>> REMAINS_ENTITY = BLOCK_ENTITIES.register("oxidized_copper_pile", () ->
            BlockEntityType.Builder.of(OxidizedPile.Remains::new, OXIDIZED_PILE.get()).build(null));
    /** Carved by invar Flickers. There is no item for it. */
    public static final RegistryObject<InvarRune> INVAR_RUNE = BLOCKS.register("invar_rune", () -> new InvarRune(BlockBehaviour.Properties.of()
            .mapColor(MapColor.NONE).noCollission().instabreak().replaceable().noLootTable().noOcclusion().sound(SoundType.SCULK_VEIN).pushReaction(PushReaction.DESTROY)));
    public static final RegistryObject<BlockEntityType<InvarRune.Origin>> INVAR_RUNE_ENTITY = BLOCK_ENTITIES.register("invar_rune", () ->
            BlockEntityType.Builder.of(InvarRune.Origin::new, INVAR_RUNE.get()).build(null));
    /** All that is left of somebody whom a uranium blaze has hit. There is no item for it, it is only good for a piece of coal. */
    public static final RegistryObject<Stain> STAIN = BLOCKS.register("stain", () -> new Stain(BlockBehaviour.Properties.of()
            .mapColor(MapColor.NONE).noCollission().instabreak().replaceable().noOcclusion().sound(SoundType.SCULK_VEIN).pushReaction(PushReaction.DESTROY)));

    public static final RegistryObject<SoundEvent> BRINE_AMBIENT = sound("entity.brine.ambient");
    public static final RegistryObject<SoundEvent> BRINE_HURT = sound("entity.brine.hurt");
    public static final RegistryObject<SoundEvent> BRINE_DEATH = sound("entity.brine.death");
    public static final RegistryObject<SoundEvent> BRINE_COLLAPSE = sound("entity.brine.collapse");
    public static final RegistryObject<SoundEvent> BRINE_CAST = sound("entity.brine.cast");
    public static final RegistryObject<SoundEvent> WATER_BOLT_WOOSH = sound("entity.water_bolt.woosh");
    public static final RegistryObject<SoundEvent> WATER_BOLT_HIT = sound("entity.water_bolt.hit");
    public static final RegistryObject<SoundEvent> SPARKLING_AMBIENT = sound("entity.sparkling.ambient");
    public static final RegistryObject<SoundEvent> SPARKLING_IGNITE = sound("entity.sparkling.ignite");
    public static final RegistryObject<SoundEvent> SPARKLING_DEATH = sound("entity.sparkling.death");
    public static final RegistryObject<SoundEvent> SCORCHLING_AMBIENT = sound("entity.scorchling.ambient");
    public static final RegistryObject<SoundEvent> SCORCHLING_STEP = sound("entity.scorchling.step");
    public static final RegistryObject<SoundEvent> SCORCHLING_SPLASH = sound("entity.scorchling.splash");
    public static final RegistryObject<SoundEvent> SCORCHLING_HURT = sound("entity.scorchling.hurt");
    public static final RegistryObject<SoundEvent> SCORCHLING_DEATH = sound("entity.scorchling.death");
    public static final RegistryObject<SoundEvent> KINDLE_AMBIENT = sound("entity.kindle.ambient");
    public static final RegistryObject<SoundEvent> KINDLE_BURN = sound("entity.kindle.burn");
    public static final RegistryObject<SoundEvent> KINDLE_CATCH = sound("entity.kindle.catch");
    public static final RegistryObject<SoundEvent> KINDLE_DIVE = sound("entity.kindle.dive");
    public static final RegistryObject<SoundEvent> KINDLE_BUTT = sound("entity.kindle.butt");
    public static final RegistryObject<SoundEvent> KINDLE_BOUNCE = sound("entity.kindle.bounce");
    public static final RegistryObject<SoundEvent> KINDLE_HURT = sound("entity.kindle.hurt");
    public static final RegistryObject<SoundEvent> KINDLE_DEATH = sound("entity.kindle.death");
    public static final RegistryObject<SoundEvent> FLICKER_AMBIENT = sound("entity.flicker.ambient");
    public static final RegistryObject<SoundEvent> FLICKER_BURN = sound("entity.flicker.burn");
    public static final RegistryObject<SoundEvent> FLICKER_HURT = sound("entity.flicker.hurt");
    public static final RegistryObject<SoundEvent> FLICKER_DEATH = sound("entity.flicker.death");
    public static final RegistryObject<SoundEvent> FLICKER_CHARGE = sound("entity.flicker.charge");
    public static final RegistryObject<SoundEvent> FLICKER_SHOOT = sound("entity.flicker.shoot");
    public static final RegistryObject<SoundEvent> FLICKER_ERUPT = sound("entity.flicker.erupt");

    public static final RegistryObject<SoundEvent> LEAD_WHIRL = sound("entity.metal_flicker.lead_whirl");
    public static final RegistryObject<SoundEvent> LEAD_SMACK = sound("entity.metal_flicker.lead_smack");
    public static final RegistryObject<SoundEvent> LEAD_GATHER = sound("entity.metal_flicker.lead_gather");
    public static final RegistryObject<SoundEvent> LEAD_SPIT = sound("entity.metal_flicker.lead_spit");
    public static final RegistryObject<SoundEvent> LEAD_SPLASH = sound("entity.metal_flicker.lead_splash");
    public static final RegistryObject<SoundEvent> LEAD_RAISE = sound("entity.metal_flicker.lead_raise");
    public static final RegistryObject<SoundEvent> LEAD_RATTLE = sound("entity.metal_flicker.lead_rattle");
    public static final RegistryObject<SoundEvent> LEAD_HURL = sound("entity.metal_flicker.lead_hurl");
    public static final RegistryObject<SoundEvent> LEAD_IMPACT = sound("entity.metal_flicker.lead_impact");
    public static final RegistryObject<SoundEvent> PLATINUM_SLAM = sound("entity.metal_flicker.platinum_slam");
    public static final RegistryObject<SoundEvent> PLATINUM_FLASH = sound("entity.metal_flicker.platinum_flash");
    public static final RegistryObject<SoundEvent> PLATINUM_UNFOLD = sound("entity.metal_flicker.platinum_unfold");
    public static final RegistryObject<SoundEvent> PLATINUM_SHINE = sound("entity.metal_flicker.platinum_shine");
    public static final RegistryObject<SoundEvent> GOLD_GATHER = sound("entity.metal_flicker.gold_gather");
    public static final RegistryObject<SoundEvent> GOLD_SEND = sound("entity.metal_flicker.gold_send");
    public static final RegistryObject<SoundEvent> GOLD_BLESS = sound("entity.metal_flicker.gold_bless");
    public static final RegistryObject<SoundEvent> GOLD_TETHER = sound("entity.metal_flicker.gold_tether");
    public static final RegistryObject<SoundEvent> GOLD_LASH = sound("entity.metal_flicker.gold_lash");
    public static final RegistryObject<SoundEvent> IRON_CHARGE = sound("entity.metal_flicker.iron_charge");
    public static final RegistryObject<SoundEvent> IRON_FLASH = sound("entity.metal_flicker.iron_flash");
    public static final RegistryObject<SoundEvent> IRON_BREATH = sound("entity.metal_flicker.iron_breath");
    public static final RegistryObject<SoundEvent> IRON_INHALE = sound("entity.metal_flicker.iron_inhale");
    public static final RegistryObject<SoundEvent> IRON_FAN = sound("entity.metal_flicker.iron_fan");
    public static final RegistryObject<SoundEvent> IRON_BASH = sound("entity.metal_flicker.iron_bash");
    public static final RegistryObject<SoundEvent> IRON_GUARD = sound("entity.metal_flicker.iron_guard");
    public static final RegistryObject<SoundEvent> IRON_BLOCK = sound("entity.metal_flicker.iron_block");
    public static final RegistryObject<SoundEvent> DAWNSTONE_CHARGE = sound("entity.metal_flicker.dawnstone_charge");
    public static final RegistryObject<SoundEvent> SILVER_FORM = sound("entity.metal_flicker.silver_form");
    public static final RegistryObject<SoundEvent> SILVER_SHOOT = sound("entity.metal_flicker.silver_shoot");
    public static final RegistryObject<SoundEvent> SILVER_HIT = sound("entity.metal_flicker.silver_hit");
    public static final RegistryObject<SoundEvent> SILVER_VEIL = sound("entity.metal_flicker.silver_veil");
    public static final RegistryObject<SoundEvent> COPPER_BONK = sound("entity.metal_flicker.copper_bonk");
    public static final RegistryObject<SoundEvent> COPPER_COCK = sound("entity.metal_flicker.copper_cock");
    public static final RegistryObject<SoundEvent> COPPER_KICK = sound("entity.metal_flicker.copper_kick");
    public static final RegistryObject<SoundEvent> COPPER_DIP = sound("entity.metal_flicker.copper_dip");
    public static final RegistryObject<SoundEvent> COPPER_OPEN = sound("entity.metal_flicker.copper_open");
    public static final RegistryObject<SoundEvent> COPPER_JET = sound("entity.metal_flicker.copper_jet");
    public static final RegistryObject<SoundEvent> COPPER_GROAN = sound("entity.metal_flicker.copper_groan");
    public static final RegistryObject<SoundEvent> COPPER_CLATTER = sound("entity.metal_flicker.copper_clatter");
    public static final RegistryObject<SoundEvent> TIN_THROW = sound("entity.metal_flicker.tin_throw");
    public static final RegistryObject<SoundEvent> TIN_WHIRL = sound("entity.metal_flicker.tin_whirl");
    public static final RegistryObject<SoundEvent> TIN_LAND = sound("entity.metal_flicker.tin_land");
    public static final RegistryObject<SoundEvent> TIN_ROLL = sound("entity.metal_flicker.tin_roll");
    public static final RegistryObject<SoundEvent> TIN_REJOIN = sound("entity.metal_flicker.tin_rejoin");
    public static final RegistryObject<SoundEvent> TIN_GROW = sound("entity.metal_flicker.tin_grow");
    public static final RegistryObject<SoundEvent> TIN_BREAK = sound("entity.metal_flicker.tin_break");
    public static final RegistryObject<SoundEvent> TIN_SCATTER = sound("entity.metal_flicker.tin_scatter");
    public static final RegistryObject<SoundEvent> TIN_REFORM = sound("entity.metal_flicker.tin_reform");
    public static final RegistryObject<SoundEvent> TIN_INHALE = sound("entity.metal_flicker.tin_inhale");
    public static final RegistryObject<SoundEvent> TIN_SHRIEK = sound("entity.metal_flicker.tin_shriek");
    public static final RegistryObject<SoundEvent> TIN_PICK = sound("entity.metal_flicker.tin_pick");
    public static final RegistryObject<SoundEvent> ZINC_ZIP = sound("entity.metal_flicker.zinc_zip");
    public static final RegistryObject<SoundEvent> ZINC_MOUNT = sound("entity.metal_flicker.zinc_mount");
    public static final RegistryObject<SoundEvent> ZINC_GUARD = sound("entity.metal_flicker.zinc_guard");
    public static final RegistryObject<SoundEvent> ZINC_SNORT = sound("entity.metal_flicker.zinc_snort");
    public static final RegistryObject<SoundEvent> ZINC_BAT = sound("entity.metal_flicker.zinc_bat");
    public static final RegistryObject<SoundEvent> ZINC_OPEN = sound("entity.metal_flicker.zinc_open");
    public static final RegistryObject<SoundEvent> ZINC_CAGE = sound("entity.metal_flicker.zinc_cage");
    public static final RegistryObject<SoundEvent> ZINC_SWING = sound("entity.metal_flicker.zinc_swing");
    public static final RegistryObject<SoundEvent> ZINC_TOSS = sound("entity.metal_flicker.zinc_toss");
    public static final RegistryObject<SoundEvent> ALUMINUM_WIND = sound("entity.metal_flicker.aluminum_wind");
    public static final RegistryObject<SoundEvent> ALUMINUM_DART = sound("entity.metal_flicker.aluminum_dart");
    public static final RegistryObject<SoundEvent> ALUMINUM_LAND = sound("entity.metal_flicker.aluminum_land");
    public static final RegistryObject<SoundEvent> ALUMINUM_JAB = sound("entity.metal_flicker.aluminum_jab");
    public static final RegistryObject<SoundEvent> ALUMINUM_DANCE = sound("entity.metal_flicker.aluminum_dance");
    public static final RegistryObject<SoundEvent> ALUMINUM_WHEEL = sound("entity.metal_flicker.aluminum_wheel");
    public static final RegistryObject<SoundEvent> ALUMINUM_ROTOR = sound("entity.metal_flicker.aluminum_rotor");
    public static final RegistryObject<SoundEvent> ALUMINUM_COIL = sound("entity.metal_flicker.aluminum_coil");
    public static final RegistryObject<SoundEvent> ALUMINUM_PASS = sound("entity.metal_flicker.aluminum_pass");
    public static final RegistryObject<SoundEvent> ALUMINUM_HIT = sound("entity.metal_flicker.aluminum_hit");
    public static final RegistryObject<SoundEvent> ELECTRUM_CHARGE = sound("entity.metal_flicker.electrum_charge");
    public static final RegistryObject<SoundEvent> ELECTRUM_ZAP = sound("entity.metal_flicker.electrum_zap");
    public static final RegistryObject<SoundEvent> ELECTRUM_BLINK = sound("entity.metal_flicker.electrum_blink");
    public static final RegistryObject<SoundEvent> ELECTRUM_APPEAR = sound("entity.metal_flicker.electrum_appear");
    public static final RegistryObject<SoundEvent> ELECTRUM_SHOOT = sound("entity.metal_flicker.electrum_shoot");
    public static final RegistryObject<SoundEvent> ELECTRUM_LODGE = sound("entity.metal_flicker.electrum_lodge");
    public static final RegistryObject<SoundEvent> ELECTRUM_CRACKLE = sound("entity.metal_flicker.electrum_crackle");
    public static final RegistryObject<SoundEvent> ELECTRUM_CREAK = sound("entity.metal_flicker.electrum_creak");
    public static final RegistryObject<SoundEvent> ELECTRUM_YANK = sound("entity.metal_flicker.electrum_yank");
    public static final RegistryObject<SoundEvent> ELECTRUM_HIT = sound("entity.metal_flicker.electrum_hit");
    public static final RegistryObject<SoundEvent> ELECTRUM_RETURN = sound("entity.metal_flicker.electrum_return");
    public static final RegistryObject<SoundEvent> ELECTRUM_HIDE = sound("entity.metal_flicker.electrum_hide");
    public static final RegistryObject<SoundEvent> ELECTRUM_BREAK = sound("entity.metal_flicker.electrum_break");
    public static final RegistryObject<SoundEvent> NICKEL_CHARGE = sound("entity.metal_flicker.nickel_charge");
    public static final RegistryObject<SoundEvent> NICKEL_REACH = sound("entity.metal_flicker.nickel_reach");
    public static final RegistryObject<SoundEvent> NICKEL_WIND = sound("entity.metal_flicker.nickel_wind");
    public static final RegistryObject<SoundEvent> NICKEL_STRIKE = sound("entity.metal_flicker.nickel_strike");
    public static final RegistryObject<SoundEvent> NICKEL_HIT = sound("entity.metal_flicker.nickel_hit");
    public static final RegistryObject<SoundEvent> NICKEL_CLANG = sound("entity.metal_flicker.nickel_clang");
    public static final RegistryObject<SoundEvent> NICKEL_RETRACT = sound("entity.metal_flicker.nickel_retract");
    public static final RegistryObject<SoundEvent> NICKEL_REJOIN = sound("entity.metal_flicker.nickel_rejoin");
    public static final RegistryObject<SoundEvent> NICKEL_SPIN = sound("entity.metal_flicker.nickel_spin");
    public static final RegistryObject<SoundEvent> NICKEL_PING = sound("entity.metal_flicker.nickel_ping");
    public static final RegistryObject<SoundEvent> NICKEL_GRAB = sound("entity.metal_flicker.nickel_grab");
    public static final RegistryObject<SoundEvent> NICKEL_TEAR = sound("entity.metal_flicker.nickel_tear");
    public static final RegistryObject<SoundEvent> NICKEL_RING = sound("entity.metal_flicker.nickel_ring");
    public static final RegistryObject<SoundEvent> NICKEL_HURL = sound("entity.metal_flicker.nickel_hurl");
    public static final RegistryObject<SoundEvent> NICKEL_THUD = sound("entity.metal_flicker.nickel_thud");
    public static final RegistryObject<SoundEvent> BRONZE_CLANG = sound("entity.metal_flicker.bronze_clang");
    public static final RegistryObject<SoundEvent> BRONZE_SLAM = sound("entity.metal_flicker.bronze_slam");
    public static final RegistryObject<SoundEvent> BRONZE_HIT = sound("entity.metal_flicker.bronze_hit");
    public static final RegistryObject<SoundEvent> BRONZE_CRASH = sound("entity.metal_flicker.bronze_crash");
    public static final RegistryObject<SoundEvent> BRONZE_THROW = sound("entity.metal_flicker.bronze_throw");
    public static final RegistryObject<SoundEvent> BRONZE_BOUNCE = sound("entity.metal_flicker.bronze_bounce");
    public static final RegistryObject<SoundEvent> BRONZE_CATCH = sound("entity.metal_flicker.bronze_catch");
    public static final RegistryObject<SoundEvent> BRONZE_SNORT = sound("entity.metal_flicker.bronze_snort");
    public static final RegistryObject<SoundEvent> BRONZE_SWOOP = sound("entity.metal_flicker.bronze_swoop");
    public static final RegistryObject<SoundEvent> BRONZE_LEAP = sound("entity.metal_flicker.bronze_leap");
    public static final RegistryObject<SoundEvent> BRONZE_STRIKE = sound("entity.metal_flicker.bronze_strike");
    public static final RegistryObject<SoundEvent> BRONZE_CALL = sound("entity.metal_flicker.bronze_call");
    public static final RegistryObject<SoundEvent> BRONZE_TOLL = sound("entity.metal_flicker.bronze_toll");
    public static final RegistryObject<SoundEvent> BRONZE_WARD = sound("entity.metal_flicker.bronze_ward");
    public static final RegistryObject<SoundEvent> BRONZE_SEND = sound("entity.metal_flicker.bronze_send");
    public static final RegistryObject<SoundEvent> BRONZE_PLANT = sound("entity.metal_flicker.bronze_plant");
    public static final RegistryObject<SoundEvent> BRONZE_LIGHT = sound("entity.metal_flicker.bronze_light");
    public static final RegistryObject<SoundEvent> BRASS_HOP = sound("entity.metal_flicker.brass_hop");
    public static final RegistryObject<SoundEvent> BRASS_CHIME = sound("entity.metal_flicker.brass_chime");
    public static final RegistryObject<SoundEvent> BRASS_FLUTE = sound("entity.metal_flicker.brass_flute");
    public static final RegistryObject<SoundEvent> BRASS_WHISTLE = sound("entity.metal_flicker.brass_whistle");
    public static final RegistryObject<SoundEvent> BRASS_BELL = sound("entity.metal_flicker.brass_bell");
    public static final RegistryObject<SoundEvent> BRASS_HARP = sound("entity.metal_flicker.brass_harp");
    public static final RegistryObject<SoundEvent> BRASS_KEEP = sound("entity.metal_flicker.brass_keep");
    public static final RegistryObject<SoundEvent> BRASS_SNAP = sound("entity.metal_flicker.brass_snap");
    public static final RegistryObject<SoundEvent> BRASS_TIGHTEN = sound("entity.metal_flicker.brass_tighten");
    public static final RegistryObject<SoundEvent> BRASS_THRUM = sound("entity.metal_flicker.brass_thrum");
    public static final RegistryObject<SoundEvent> CONSTANTAN_SQUEEZE = sound("entity.metal_flicker.constantan_squeeze");
    public static final RegistryObject<SoundEvent> CONSTANTAN_RAISE = sound("entity.metal_flicker.constantan_raise");
    public static final RegistryObject<SoundEvent> CONSTANTAN_SPRING = sound("entity.metal_flicker.constantan_spring");
    public static final RegistryObject<SoundEvent> CONSTANTAN_HIT = sound("entity.metal_flicker.constantan_hit");
    public static final RegistryObject<SoundEvent> CONSTANTAN_SHATTER = sound("entity.metal_flicker.constantan_shatter");
    public static final RegistryObject<SoundEvent> CONSTANTAN_RUSH = sound("entity.metal_flicker.constantan_rush");
    public static final RegistryObject<SoundEvent> CONSTANTAN_FAINT = sound("entity.metal_flicker.constantan_faint");
    public static final RegistryObject<SoundEvent> CONSTANTAN_RATTLE = sound("entity.metal_flicker.constantan_rattle");
    public static final RegistryObject<SoundEvent> CONSTANTAN_SHRINK = sound("entity.metal_flicker.constantan_shrink");
    public static final RegistryObject<SoundEvent> CONSTANTAN_SLAM = sound("entity.metal_flicker.constantan_slam");
    public static final RegistryObject<SoundEvent> INVAR_JOIN = sound("entity.metal_flicker.invar_join");
    public static final RegistryObject<SoundEvent> INVAR_CARVE_SHORT = sound("entity.metal_flicker.invar_carve_short");
    public static final RegistryObject<SoundEvent> INVAR_CARVE = sound("entity.metal_flicker.invar_carve");
    public static final RegistryObject<SoundEvent> INVAR_CARVE_LONG = sound("entity.metal_flicker.invar_carve_long");
    public static final RegistryObject<SoundEvent> INVAR_ETCHED = sound("entity.metal_flicker.invar_etched");
    public static final RegistryObject<SoundEvent> INVAR_GLOW = sound("entity.metal_flicker.invar_glow");
    public static final RegistryObject<SoundEvent> INVAR_EXAMINE = sound("entity.metal_flicker.invar_examine");
    public static final RegistryObject<SoundEvent> INVAR_CHANGE = sound("entity.metal_flicker.invar_change");
    public static final RegistryObject<SoundEvent> INVAR_SPARK = sound("entity.metal_flicker.invar_spark");
    public static final RegistryObject<SoundEvent> INVAR_CAGE = sound("entity.metal_flicker.invar_cage");
    public static final RegistryObject<SoundEvent> INVAR_BELLOWS = sound("entity.metal_flicker.invar_bellows");
    public static final RegistryObject<SoundEvent> INVAR_BELLOWS_MIDDLE = sound("entity.metal_flicker.invar_bellows_middle");
    public static final RegistryObject<SoundEvent> INVAR_BELLOWS_SHORT = sound("entity.metal_flicker.invar_bellows_short");
    public static final RegistryObject<SoundEvent> INVAR_HATCH = sound("entity.metal_flicker.invar_hatch");
    public static final RegistryObject<SoundEvent> INVAR_OPEN = sound("entity.metal_flicker.invar_open");
    public static final RegistryObject<SoundEvent> INVAR_LAND = sound("entity.metal_flicker.invar_land");
    public static final RegistryObject<SoundEvent> INVAR_ROLL = sound("entity.metal_flicker.invar_roll");
    public static final RegistryObject<SoundEvent> INVAR_AIM = sound("entity.metal_flicker.invar_aim");
    public static final RegistryObject<SoundEvent> INVAR_BLAST = sound("entity.metal_flicker.invar_blast");
    public static final RegistryObject<SoundEvent> INVAR_COOLED = sound("entity.metal_flicker.invar_cooled");
    public static final RegistryObject<SoundEvent> INVAR_RAM = sound("entity.metal_flicker.invar_ram");
    public static final RegistryObject<SoundEvent> INVAR_BEREFT = sound("entity.metal_flicker.invar_bereft");
    public static final RegistryObject<SoundEvent> INVAR_BREAK = sound("entity.metal_flicker.invar_break");
    public static final RegistryObject<SoundEvent> INVAR_MUSTER = sound("entity.metal_flicker.invar_muster");
    public static final RegistryObject<SoundEvent> INVAR_LIFT = sound("entity.metal_flicker.invar_lift");
    public static final RegistryObject<SoundEvent> INVAR_DIP = sound("entity.metal_flicker.invar_dip");
    public static final RegistryObject<SoundEvent> INVAR_DRAW = sound("entity.metal_flicker.invar_draw");
    public static final RegistryObject<SoundEvent> INVAR_SINK = sound("entity.metal_flicker.invar_sink");
    public static final RegistryObject<SoundEvent> INVAR_RISE = sound("entity.metal_flicker.invar_rise");
    public static final RegistryObject<SoundEvent> INVAR_FORGED = sound("entity.metal_flicker.invar_forged");
    public static final RegistryObject<SoundEvent> INVAR_DROP = sound("entity.metal_flicker.invar_drop");
    public static final RegistryObject<SoundEvent> MITHRIL_PARRY = sound("entity.metal_flicker.mithril_parry");
    public static final RegistryObject<SoundEvent> MITHRIL_STAB = sound("entity.metal_flicker.mithril_stab");
    public static final RegistryObject<SoundEvent> MITHRIL_BROKEN = sound("entity.metal_flicker.mithril_broken");
    public static final RegistryObject<SoundEvent> MITHRIL_RESTORED = sound("entity.metal_flicker.mithril_restored");
    public static final RegistryObject<SoundEvent> MITHRIL_DASH = sound("entity.metal_flicker.mithril_dash");
    public static final RegistryObject<SoundEvent> MITHRIL_SWEEP = sound("entity.metal_flicker.mithril_sweep");
    public static final RegistryObject<SoundEvent> MITHRIL_SPARK = sound("entity.metal_flicker.mithril_spark");
    public static final RegistryObject<SoundEvent> MITHRIL_CLEANSE = sound("entity.metal_flicker.mithril_cleanse");
    public static final RegistryObject<SoundEvent> MITHRIL_IMPALE = sound("entity.metal_flicker.mithril_impale");
    public static final RegistryObject<SoundEvent> MITHRIL_PULSE = sound("entity.metal_flicker.mithril_pulse");
    public static final RegistryObject<SoundEvent> MITHRIL_FLASH = sound("entity.metal_flicker.mithril_flash");
    public static final RegistryObject<SoundEvent> MITHRIL_FLICK = sound("entity.metal_flicker.mithril_flick");
    public static final RegistryObject<SoundEvent> URANIUM_TAP = sound("entity.metal_flicker.uranium_tap");
    public static final RegistryObject<SoundEvent> URANIUM_CHARGE = sound("entity.metal_flicker.uranium_charge");
    public static final RegistryObject<SoundEvent> URANIUM_BEAM = sound("entity.metal_flicker.uranium_beam");
    public static final RegistryObject<SoundEvent> URANIUM_VAPORIZE = sound("entity.metal_flicker.uranium_vaporize");
    public static final RegistryObject<SoundEvent> URANIUM_DRAG = sound("entity.metal_flicker.uranium_drag");
    public static final RegistryObject<SoundEvent> URANIUM_MELTDOWN = sound("entity.metal_flicker.uranium_meltdown");
    public static final RegistryObject<SoundEvent> URANIUM_BLAST = sound("entity.metal_flicker.uranium_blast");
    public static final RegistryObject<SoundEvent> BONE_RASP = sound("entity.bone_blaze.rasp");
    public static final RegistryObject<SoundEvent> BONE_HURT = sound("entity.bone_blaze.hurt");
    public static final RegistryObject<SoundEvent> BONE_CRUMBLE = sound("entity.bone_blaze.crumble");
    public static final RegistryObject<SoundEvent> BONE_PUFF = sound("entity.bone_blaze.puff");

    /** A bubble that also survives out of the water, unlike vanilla's. */
    public static final RegistryObject<SimpleParticleType> BUBBLE = PARTICLES.register("bubble", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> FOAM = PARTICLES.register("foam", () -> new SimpleParticleType(false));

    /** In the colors of a metal: licks of fire, points of light, and the flames of a long breath. */
    public static final RegistryObject<Glint.Type> METAL_FLAME = PARTICLES.register("metal_flame", Glint.Type::new);
    public static final RegistryObject<Glint.Type> GLOW = PARTICLES.register("glow", Glint.Type::new);
    /** What flies off metal that is struck. */
    public static final RegistryObject<Glint.Type> METAL_SPARK = PARTICLES.register("metal_spark", Glint.Type::new);
    /** One pixel that drifts up from a fire. */
    public static final RegistryObject<Glint.Type> DRIFTING_SPARK = PARTICLES.register("drifting_spark", Glint.Type::new);
    public static final RegistryObject<Glint.Type> FIRE_BREATH = PARTICLES.register("fire_breath", Glint.Type::new);
    /** What the stream of a copper blaze throws around, in the colors of the fluid. */
    public static final RegistryObject<Droplet.Type> DROPLET = PARTICLES.register("droplet", Droplet.Type::new);
    /** The lightning of the electrum ones. */
    public static final RegistryObject<Arc.Type> ARC = PARTICLES.register("arc", Arc.Type::new);
    /** The sound of a bronze blaze, on its way to somebody. */
    public static final RegistryObject<Chime.Type> CHIME = PARTICLES.register("chime", Chime.Type::new);
    /** The music of the brass ones. */
    public static final RegistryObject<Tune.Type> TUNE = PARTICLES.register("tune", Tune.Type::new);

    public static final RegistryObject<PinnedEffect> PINNED = EFFECTS.register("pinned", PinnedEffect::new);
    public static final RegistryObject<BubbledEffect> BUBBLED = EFFECTS.register("bubbled", BubbledEffect::new);
    /** The original, which only exists while Alex's Caves is installed. */
    public static final RegistryObject<MobEffect> ALEXS_BUBBLED = RegistryObject.createOptional(new ResourceLocation("alexscaves", "bubbled"), Registries.MOB_EFFECT, TheBrine.MODID);

    /** The radiation of Alex's Caves. */
    public static final RegistryObject<MobEffect> IRRADIATED = RegistryObject.createOptional(new ResourceLocation("alexscaves", "irradiated"), Registries.MOB_EFFECT, TheBrine.MODID);

    /** Tells clients which entities are inside a bubble. The game only tells players about their own effects. */
    public static final Attachment<Boolean> IN_BUBBLE = new Attachment<>("in_bubble", () -> false, Codec.BOOL, Codec.BOOL);
    /** On chunks: where the blocks of guarded ruins are. */
    public static final Attachment<LongOpenHashSet> RUIN_BLOCKS = positions("ruin_blocks");
    /** On chunks: where somebody placed lava. It stays after the lava is gone, as whatever comes there next is not natural either. */
    public static final Attachment<LongOpenHashSet> PLACED_LAVA = positions("placed_lava");
    /** On tamed Flickers and blazes. Never ask for it without checking, there is no default. */
    public static final Attachment<Bond> BOND = new Attachment<>("bond", null, Bond.CODEC, Bond.CODEC);
    /** On whoever is being hosed down by a copper blaze. Never ask for it without checking, there is no default. */
    public static final Attachment<Drench> DRENCHED = new Attachment<>("drenched", null, null, Drench.CODEC);
    /** On players whose blow a bronze Flicker has beaten aside. Never ask for it without checking, there is no default. */
    public static final Attachment<Rattled> RATTLED = new Attachment<>("rattled", null, null, Rattled.CODEC);
    /** On those under the command of a bronze blaze. Not saved, as neither is the command. Never ask for it without checking, there is no default. */
    public static final Attachment<Orders> ORDERS = new Attachment<>("orders", null, null, Orders.CODEC);
    /** On what a bronze blaze has raised. Never ask for it without checking, there is no default. */
    public static final Attachment<Raised> RAISED = new Attachment<>("raised", null, Raised.CODEC, Raised.CODEC);
    /** On a Flicker that an invar blaze is just making. Never ask for it without checking, there is no default. */
    public static final Attachment<Forged> FORGED = new Attachment<>("forged", null, Forged.CODEC, Forged.CODEC);
    /** On monsters that run from a tame bronze blaze: until when. */
    public static final Attachment<Long> AFRAID = new Attachment<>("afraid", () -> 0L, null, null);
    /** On those whom a note of a brass blaze keeps safe from the next hit. Never ask for it without checking, there is no default. */
    public static final Attachment<GuardNote> GUARD_NOTE = new Attachment<>("guard_note", null, GuardNote.CODEC, GuardNote.CODEC);
    /** On blazes: for how many ticks they have been away from the Nether. */
    public static final Attachment<Integer> COOLING = new Attachment<>("cooling", () -> 0, Codec.INT, null);

    /** The rod of a metal, from any mod that has one. */
    public static final RegistryObject<LootPoolEntryType> FIRST_OF_TAG = LOOT_ENTRIES.register("first_of_tag", () -> new LootPoolEntryType(new FirstOfTag.Serializer()));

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

    /** On whom no zinc Flicker sits, whom no zinc blaze carries off, and which shots its rods cannot do anything about. */
    public static final TagKey<EntityType<?>> TOO_BIG_TO_GUARD = TagKey.create(Registries.ENTITY_TYPE, TheBrine.id("too_big_to_guard"));
    /** What the runes of invar Flickers do to somebody: one of these. */
    public static final TagKey<MobEffect> RUNE_CURSES = TagKey.create(Registries.MOB_EFFECT, TheBrine.id("rune_effects"));
    public static final TagKey<EntityType<?>> CANNOT_BE_CAGED = TagKey.create(Registries.ENTITY_TYPE, TheBrine.id("cannot_be_caged"));
    public static final TagKey<EntityType<?>> CANNOT_BE_BATTED = TagKey.create(Registries.ENTITY_TYPE, TheBrine.id("cannot_be_batted"));
    /** What of ours hurts without pushing anybody around. */
    public static final TagKey<DamageType> NO_KNOCKBACK = TagKey.create(Registries.DAMAGE_TYPE, TheBrine.id("no_knockback"));
    /** What walls of force do not mind: fire and lightning. */
    public static final TagKey<DamageType> CANNOT_HURT_FORCE_FIELDS = TagKey.create(Registries.DAMAGE_TYPE, TheBrine.id("cannot_hurt_force_fields"));
    /** Who does not care what a bronze blaze wants, and is not afraid of it either. */
    public static final TagKey<EntityType<?>> CANNOT_BE_COMMANDED = TagKey.create(Registries.ENTITY_TYPE, TheBrine.id("cannot_be_commanded"));

    /** What a nickel blaze can pick up and tear out: the lists of Alex's Caves, and whatever anybody adds to those or to these. */
    public static final TagKey<Item> MAGNETIC_ITEMS = TagKey.create(Registries.ITEM, TheBrine.id("magnetic_items"));
    public static final TagKey<Block> MAGNETIC_BLOCKS = TagKey.create(Registries.BLOCK, TheBrine.id("magnetic_blocks"));

    public static final TagKey<Structure> GUARDED_RUINS = TagKey.create(Registries.STRUCTURE, TheBrine.id("guarded_ruins"));
    public static final TagKey<Structure> OCEAN_MONUMENTS = TagKey.create(Registries.STRUCTURE, TheBrine.id("ocean_monuments"));

    private Content() {
    }

    /** The effect that a Brine puts on others: the one from Alex's Caves if there is one. */
    public static MobEffect bubbled() {
        return ALEXS_BUBBLED.isPresent() ? ALEXS_BUBBLED.get() : BUBBLED.get();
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
        RegistryObject<EntityType<F>> flickerType = ENTITIES.register(name + "_flicker", () ->
                EntityType.Builder.of(flicker, LAVA).sized(0.6F, 1.25F).fireImmune().clientTrackingRange(8).build(name + "_flicker"));
        RegistryObject<EntityType<B>> blazeType = ENTITIES.register(name + "_blaze", () ->
                EntityType.Builder.of(blaze, MobCategory.MONSTER).sized(0.6F, 1.8F).fireImmune().clientTrackingRange(8).build(name + "_blaze"));
        METAL_FLICKERS.put(metal, flickerType);
        METAL_BLAZES.put(metal, blazeType);
        METAL_EGGS.put(metal, List.of(
                ITEMS.register(name + "_flicker_spawn_egg", () -> new ForgeSpawnEggItem(flickerType, 0x2A2220, metal.flame, new Item.Properties())),
                ITEMS.register(name + "_blaze_spawn_egg", () -> new ForgeSpawnEggItem(blazeType, metal.dark, metal.light, new Item.Properties()))));
    }

    private static <T extends Entity> RegistryObject<EntityType<T>> projectile(String name, EntityType.EntityFactory<T> factory, float size) {
        return ENTITIES.register(name, () -> EntityType.Builder.of(factory, MobCategory.MISC).sized(size, size).fireImmune().clientTrackingRange(6).updateInterval(1).noSummon().build(name));
    }

    private static Attachment<LongOpenHashSet> positions(String name) {
        return new Attachment<>(name, LongOpenHashSet::new, Codec.LONG_STREAM.xmap(stream -> new LongOpenHashSet(stream.toArray()), set -> LongStream.of(set.toLongArray())), null);
    }

    private static RegistryObject<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(TheBrine.id(name)));
    }

    static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ITEMS.register(modBus);
        SOUNDS.register(modBus);
        PARTICLES.register(modBus);
        EFFECTS.register(modBus);
        LOOT_ENTRIES.register(modBus);
    }
}
