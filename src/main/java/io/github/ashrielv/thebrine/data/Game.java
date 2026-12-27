package io.github.ashrielv.thebrine.data;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** Small things that later versions of the game can do by themselves. */
public final class Game {
    /** Farther than that in one tick, and somebody has not walked there. */
    private static final double TELEPORTED = 8;
    private static final Map<ServerPlayer, Steps> STEPS = new WeakHashMap<>();

    private Game() {
    }

    public static void listen(IEventBus bus) {
        bus.addListener((TickEvent.PlayerTickEvent event) -> {
            if (event.phase == TickEvent.Phase.START && event.player instanceof ServerPlayer player) STEPS.computeIfAbsent(player, any -> new Steps()).step(player.position());
        });
    }

    // Damage

    public static DamageSource source(Level level, ResourceKey<DamageType> type, @Nullable Entity direct, @Nullable Entity by) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(type), direct, by);
    }

    public static DamageSource source(Level level, ResourceKey<DamageType> type, @Nullable Entity by) {
        return source(level, type, by, by);
    }

    public static DamageSource source(Level level, ResourceKey<DamageType> type) {
        return source(level, type, null, null);
    }

    /** What somebody has been hit with, if it was in their hand. */
    public static ItemStack weapon(DamageSource source) {
        return !source.isIndirect() && source.getEntity() instanceof LivingEntity attacker ? attacker.getMainHandItem() : ItemStack.EMPTY;
    }

    // Movement

    /** How somebody moves. Players do that on their own computer, so the server only sees where they turn up. */
    public static Vec3 movement(Entity entity) {
        if (entity.getControllingPassenger() instanceof ServerPlayer rider && rider.isAlive()) return movement(rider);
        if (!(entity instanceof ServerPlayer player)) return entity.getDeltaMovement();
        Steps steps = STEPS.get(player);
        return steps == null ? Vec3.ZERO : steps.last;
    }

    private static final class Steps {
        private Vec3 at, last = Vec3.ZERO;

        void step(Vec3 to) {
            this.last = this.at == null || to.distanceToSqr(this.at) > TELEPORTED * TELEPORTED ? Vec3.ZERO : to.subtract(this.at);
            this.at = to;
        }
    }

    /** Whether there are no blocks in the way, no matter who else is. */
    public static boolean isFree(Level level, @Nullable Entity entity, AABB box) {
        for (VoxelShape shape : level.getBlockCollisions(entity, box)) if (!shape.isEmpty()) return false;
        return true;
    }

    public static BlockPathTypes pathType(Mob mob, BlockPos pos) {
        return WalkNodeEvaluator.getBlockPathTypeStatic(mob.level(), pos.mutable());
    }

    // Attributes

    /** One that can always be found again by its name. */
    public static AttributeModifier modifier(String name, double amount, AttributeModifier.Operation operation) {
        return new AttributeModifier(id(name), "the_brine:" + name, amount, operation);
    }

    public static UUID id(String name) {
        return UUID.nameUUIDFromBytes(("the_brine:" + name).getBytes(StandardCharsets.UTF_8));
    }

    public static void put(AttributeInstance attribute, AttributeModifier modifier) {
        attribute.removeModifier(modifier.getId());
        attribute.addTransientModifier(modifier);
    }

    // The rest

    public static void finalizeSpawn(Mob mob, ServerLevel level, MobSpawnType reason) {
        ForgeEventFactory.onFinalizeSpawn(mob, level, level.getCurrentDifficultyAt(mob.blockPosition()), reason, null, null);
    }

    @Nullable
    public static BlockPos readBlockPos(CompoundTag tag, String key) {
        return tag.contains(key, Tag.TAG_COMPOUND) ? NbtUtils.readBlockPos(tag.getCompound(key)) : null;
    }

    public static void shuffle(List<?> list, RandomSource random) {
        for (int i = list.size(); i > 1; i--) Collections.swap(list, i - 1, random.nextInt(i));
    }
}
