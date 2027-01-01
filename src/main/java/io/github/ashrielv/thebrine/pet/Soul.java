package io.github.ashrielv.thebrine.pet;

import com.mojang.serialization.Codec;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.metal.Metal;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

/** All that a blaze is and has, while it is in an item or in a block. Nothing ever changes in it. */
public final class Soul {
    /** What is only true for the moment and the place in which it was taken. */
    private static final String[] PASSING = {"Pos", "Motion", "Rotation", "Passengers", "leash", "OnGround", "FallDistance", "HurtTime", "HurtByTimestamp", "DeathTime", "Fire", "Air", "TicksFrozen", "PortalCooldown", "Refuge"};
    /** The fire of the ordinary ones: like that of a metal, the hottest part of it, and what it looks like when it is cold. */
    public static final int FLAME = 0xFF8A1F, CORE = 0xFFF2B8, DARK = 0x6A2C10;

    public static final Codec<Soul> CODEC = CompoundTag.CODEC.xmap(Soul::new, soul -> soul.blaze);
    public static final StreamCodec<ByteBuf, Soul> STREAM_CODEC = ByteBufCodecs.TRUSTED_COMPOUND_TAG.map(Soul::new, soul -> soul.blaze);

    private final CompoundTag blaze;
    private final int hash;
    /** What kind of mob it is, and its metal. Those who draw it ask for that many times in every picture, so it only looks that up once. */
    @Nullable
    private volatile Kind kind;

    private record Kind(@Nullable EntityType<?> type, @Nullable Metal metal) {
    }

    private Soul(CompoundTag blaze) {
        this.blaze = blaze;
        this.hash = blaze.hashCode();
    }

    /** The blaze itself is still there afterwards. */
    public static Soul of(Mob blaze) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(blaze.getType()).toString());
        blaze.saveWithoutId(tag);
        for (String key : PASSING) tag.remove(key);
        return new Soul(tag);
    }

    /** Puts one of these into an item, about which nothing else is known. */
    public static ItemStack fill(ItemStack stack, EntityType<?> kind) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(kind).toString());
        stack.set(Content.SOUL.get(), new Soul(tag));
        return stack;
    }

    /** The same one in full health. */
    Soul healed(float health) {
        CompoundTag tag = this.blaze.copy();
        tag.putFloat("Health", health);
        return new Soul(tag);
    }

    private Kind known() {
        Kind kind = this.kind;
        if (kind != null) return kind;
        ResourceLocation id = ResourceLocation.tryParse(this.blaze.getString("id"));
        EntityType<?> type = id == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
        return this.kind = new Kind(type, metal(type));
    }

    @Nullable
    private EntityType<?> type() {
        return this.known().type;
    }

    /** Null for an ordinary one. */
    @Nullable
    public Metal metal() {
        return this.known().metal;
    }

    @Nullable
    private static Metal metal(@Nullable EntityType<?> type) {
        for (Metal metal : Metal.values()) if (Content.blaze(metal) == type) return metal;
        return null;
    }

    /** Whether this is the spawn egg of a blaze, of any metal or of none. */
    public static boolean isEgg(ItemStack stack) {
        return stack.getItem() instanceof SpawnEggItem egg && (egg.getType(stack) == EntityType.BLAZE || metal(egg.getType(stack)) != null);
    }

    /** Whether it is made of this: molten metal of its kind, or lava for an ordinary one. */
    public boolean burns(FluidState fluid) {
        if (fluid.isEmpty()) return false;
        Metal own = this.metal(), metal = Metal.of(fluid);
        return own != null ? own == metal : metal == null && fluid.is(FluidTags.LAVA);
    }

    public int flame() {
        Metal metal = this.metal();
        return metal == null ? FLAME : metal.flame;
    }

    public int core() {
        Metal metal = this.metal();
        return metal == null ? CORE : metal.core;
    }

    public int dark() {
        Metal metal = this.metal();
        return metal == null ? DARK : metal.dark;
    }

    /** What somebody has called it, or else what it is. */
    public Component name(HolderLookup.Provider registries) {
        Component given = this.blaze.contains("CustomName") ? Component.Serializer.fromJson(this.blaze.getString("CustomName"), registries) : null;
        if (given != null) return given;
        EntityType<?> type = this.type();
        return type == null ? Component.literal(this.blaze.getString("id")) : type.getDescription();
    }

    /** One like it, which is not in the world yet. Null if there are no such blazes, because their mod is gone. */
    @Nullable
    public Blaze create(Level level) {
        return this.somebody(level) instanceof Blaze blaze ? blaze : null;
    }

    /** The same for somebody who may not be a blaze. */
    @Nullable
    public Mob somebody(Level level) {
        return EntityType.create(this.blaze.copy(), level).orElse(null) instanceof Mob mob ? mob : null;
    }

    /** Puts it back into the world. Null if that did not work, then it is still only in here. */
    @Nullable
    public Mob release(ServerLevel level, Vec3 at, float yaw) {
        Mob blaze = this.somebody(level);
        if (blaze == null) return null;
        // Somebody in creative mode has made more of it.
        if (isAround(level, blaze.getUUID())) blaze.setUUID(UUID.randomUUID());
        blaze.moveTo(at.x, at.y, at.z, yaw, 0);
        blaze.yBodyRot = blaze.yHeadRot = yaw;
        blaze.setPersistenceRequired();
        if (!level.addFreshEntity(blaze)) return null;
        // Wherever it was told to stay before, it is here now.
        Bond bond = Bond.of(blaze);
        if (bond != null) Bond.set(blaze, bond.withOrder(bond.order(), blaze.blockPosition()));
        return blaze;
    }

    private static boolean isAround(ServerLevel level, UUID id) {
        for (ServerLevel any : level.getServer().getAllLevels()) {
            Entity entity = any.getEntity(id);
            if (entity != null && !entity.isRemoved()) return true;
        }
        return false;
    }

    /** Where there is room for a blaze: right there, or else on one of these sides. */
    public static Vec3 room(ServerLevel level, EntityType<?> type, Vec3 at, Vec3... others) {
        if (level.noCollision(type.getSpawnAABB(at.x, at.y, at.z))) return at;
        for (Vec3 other : others) if (level.noCollision(type.getSpawnAABB(other.x, other.y, other.z))) return other;
        return at;
    }

    public Optional<EntityType<?>> kind() {
        return Optional.ofNullable(this.type());
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof Soul soul && soul.hash == this.hash && soul.blaze.equals(this.blaze);
    }

    @Override
    public int hashCode() {
        return this.hash;
    }
}
