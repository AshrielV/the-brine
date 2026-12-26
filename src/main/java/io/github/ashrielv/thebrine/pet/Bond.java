package io.github.ashrielv.thebrine.pet;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.metal.Metal;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

/**
 * What ties a tamed Flicker, or the blaze it grew into, to its player.
 *
 * @param post where it was told to stay or to wander
 * @param lava how many buckets it has been fed since it was tamed, or since it was last a blaze
 * @param feed what was in them: a molten metal, or lava if this is empty
 */
public record Bond(UUID owner, Order order, BlockPos post, int lava, Optional<Metal> feed) {
    public enum Order implements StringRepresentable {
        FOLLOW("follow"), STAY("stay"), WANDER("wander");

        static final Codec<Order> CODEC = StringRepresentable.fromEnum(Order::values);
        static final StreamCodec<ByteBuf, Order> STREAM_CODEC = ByteBufCodecs.idMapper(i -> values()[i], Order::ordinal);
        private final String name;

        Order(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return this.name;
        }
    }

    public static final Codec<Bond> CODEC = RecordCodecBuilder.create(fields -> fields.group(
            UUIDUtil.CODEC.fieldOf("owner").forGetter(Bond::owner),
            Order.CODEC.fieldOf("order").forGetter(Bond::order),
            BlockPos.CODEC.fieldOf("post").forGetter(Bond::post),
            Codec.INT.optionalFieldOf("lava", 0).forGetter(Bond::lava),
            Metal.CODEC.optionalFieldOf("feed").forGetter(Bond::feed)
    ).apply(fields, Bond::new));
    public static final StreamCodec<ByteBuf, Bond> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, Bond::owner, Order.STREAM_CODEC, Bond::order, BlockPos.STREAM_CODEC, Bond::post, ByteBufCodecs.VAR_INT, Bond::lava,
            ByteBufCodecs.optional(ByteBufCodecs.idMapper(i -> Metal.values()[i], Metal::ordinal)), Bond::feed, Bond::new);
    /** How far it strays from its post when it wanders. */
    private static final int WANDER_RADIUS = 8;

    /** The bond of this entity, or null if it is wild. */
    @Nullable
    public static Bond of(Entity entity) {
        return entity.getExistingDataOrNull(Content.BOND);
    }

    static void set(Mob mob, Bond bond) {
        mob.setData(Content.BOND, bond);
        apply(mob, bond);
    }

    /** What the game does not save itself. */
    static void apply(Mob mob, Bond bond) {
        mob.setPersistenceRequired();
        if (bond.order == Order.WANDER) mob.restrictTo(bond.post, WANDER_RADIUS);
        else mob.clearRestriction();
    }

    Bond withOrder(Order order, BlockPos post) {
        return new Bond(this.owner, order, post, this.lava, this.feed);
    }

    /** One bucket more. Something else than last time starts the count over. */
    Bond fed(@Nullable Metal metal) {
        Optional<Metal> feed = Optional.ofNullable(metal);
        return new Bond(this.owner, this.order, this.post, feed.equals(this.feed) ? this.lava + 1 : 1, feed);
    }

    Bond unfed() {
        return new Bond(this.owner, this.order, this.post, 0, Optional.empty());
    }

    @Nullable
    public static Player owner(Mob mob) {
        Bond bond = of(mob);
        return bond == null ? null : mob.level().getPlayerByUUID(bond.owner);
    }

    /** Whether this mob must not hurt that one: its owner, their other pets, and players they cannot fight. */
    public static boolean protects(Mob mob, Entity other) {
        Bond bond = of(mob);
        if (bond == null) return false;
        if (other.getUUID().equals(bond.owner)) return true;
        Bond theirs = of(other);
        if (theirs != null && theirs.owner.equals(bond.owner)) return true;
        if (other instanceof OwnableEntity pet && bond.owner.equals(pet.getOwnerUUID())) return true;
        LivingEntity owner = owner(mob);
        return owner != null && (other.isAlliedTo(owner) || other instanceof Player player && !((Player) owner).canHarmPlayer(player));
    }
}
