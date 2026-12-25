package io.github.ashrielv.thebrine;

import com.mojang.serialization.Codec;
import io.github.ashrielv.thebrine.effect.BubbledEffect;
import io.github.ashrielv.thebrine.entity.Brine;
import io.github.ashrielv.thebrine.entity.Ember;
import io.github.ashrielv.thebrine.entity.FlameWave;
import io.github.ashrielv.thebrine.entity.Flicker;
import io.github.ashrielv.thebrine.entity.WaterBolt;
import io.github.ashrielv.thebrine.entity.Wave;
import io.github.ashrielv.thebrine.pet.Bond;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.stream.LongStream;

/** Everything the mod registers. */
public final class Content {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, TheBrine.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TheBrine.MODID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, TheBrine.MODID);
    private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, TheBrine.MODID);
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, TheBrine.MODID);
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
    public static final DeferredHolder<EntityType<?>, EntityType<FlameWave>> FLAME_WAVE = ENTITIES.register("flame_wave", id ->
            EntityType.Builder.<FlameWave>of(FlameWave::new, MobCategory.MISC).sized(0.5F, 0.5F).fireImmune().noSave().noSummon().build(id.toString()));
    public static final DeferredHolder<EntityType<?>, EntityType<Ember>> EMBER = ENTITIES.register("ember", id ->
            EntityType.Builder.<Ember>of(Ember::new, MobCategory.MISC).sized(0.125F, 0.125F).fireImmune().clientTrackingRange(6).updateInterval(2).noSummon().build(id.toString()));

    public static final DeferredItem<Item> BRINE_SPAWN_EGG = ITEMS.register("brine_spawn_egg", () ->
            new DeferredSpawnEggItem(BRINE, 0x03CDFF, 0x00CC99, new Item.Properties()));
    /** Only a drop so far, it has no use yet. */
    public static final DeferredItem<Item> BRINE_ROD = ITEMS.registerSimpleItem("brine_rod");
    public static final DeferredItem<Item> FLICKER_SPAWN_EGG = ITEMS.register("flicker_spawn_egg", () ->
            new DeferredSpawnEggItem(FLICKER, 0x2A2220, 0xF0701A, new Item.Properties()));
    /** Burns three times as long as coal, see data/neoforge/data_maps/item/furnace_fuels.json. */
    public static final DeferredItem<Item> FLICKERING_ROD = ITEMS.registerSimpleItem("flickering_rod");

    public static final DeferredHolder<SoundEvent, SoundEvent> BRINE_AMBIENT = sound("entity.brine.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRINE_HURT = sound("entity.brine.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRINE_DEATH = sound("entity.brine.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRINE_COLLAPSE = sound("entity.brine.collapse");
    public static final DeferredHolder<SoundEvent, SoundEvent> BRINE_CAST = sound("entity.brine.cast");
    public static final DeferredHolder<SoundEvent, SoundEvent> WATER_BOLT_WOOSH = sound("entity.water_bolt.woosh");
    public static final DeferredHolder<SoundEvent, SoundEvent> WATER_BOLT_HIT = sound("entity.water_bolt.hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLICKER_AMBIENT = sound("entity.flicker.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLICKER_BURN = sound("entity.flicker.burn");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLICKER_HURT = sound("entity.flicker.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLICKER_DEATH = sound("entity.flicker.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLICKER_CHARGE = sound("entity.flicker.charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLICKER_SHOOT = sound("entity.flicker.shoot");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLICKER_ERUPT = sound("entity.flicker.erupt");

    /** A bubble that also survives out of the water, unlike vanilla's. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BUBBLE = PARTICLES.register("bubble", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> FOAM = PARTICLES.register("foam", () -> new SimpleParticleType(false));

    public static final DeferredHolder<MobEffect, BubbledEffect> BUBBLED = EFFECTS.register("bubbled", BubbledEffect::new);
    /** The original, which only exists while Alex's Caves is installed. */
    public static final DeferredHolder<MobEffect, MobEffect> ALEXS_BUBBLED = DeferredHolder.create(Registries.MOB_EFFECT,
            ResourceLocation.fromNamespaceAndPath("alexscaves", "bubbled"));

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
    /** On blazes: for how many ticks they have been away from the Nether. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Integer>> COOLING = ATTACHMENTS.register("cooling", () ->
            AttachmentType.builder(() -> 0).serialize(Codec.INT).build());

    /** The fire of a Flicker. */
    public static final ResourceKey<DamageType> SCORCH = ResourceKey.create(Registries.DAMAGE_TYPE, TheBrine.id("scorch"));

    public static final TagKey<Structure> GUARDED_RUINS = TagKey.create(Registries.STRUCTURE, TheBrine.id("guarded_ruins"));
    public static final TagKey<Structure> OCEAN_MONUMENTS = TagKey.create(Registries.STRUCTURE, TheBrine.id("ocean_monuments"));

    private Content() {
    }

    /** The effect that a Brine puts on others: the one from Alex's Caves if there is one. */
    public static Holder<MobEffect> bubbled() {
        return ALEXS_BUBBLED.isBound() ? ALEXS_BUBBLED : BUBBLED;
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
        ENTITIES.register(modBus);
        ITEMS.register(modBus);
        SOUNDS.register(modBus);
        PARTICLES.register(modBus);
        EFFECTS.register(modBus);
        ATTACHMENTS.register(modBus);
    }
}
