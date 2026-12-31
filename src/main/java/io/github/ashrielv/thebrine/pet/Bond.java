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
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.scores.Team;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.Set;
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

    public static void set(Mob mob, Bond bond) {
        mob.setData(Content.BOND, bond);
        apply(mob, bond);
    }

    /** Whether it has been told to stay where it is. */
    public static boolean stays(Mob mob) {
        Bond bond = of(mob);
        return bond != null && bond.order == Order.STAY;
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

    /** The owner of this pet if they are in the same world. */
    @Nullable
    public static Player owner(Mob mob) {
        Bond bond = of(mob);
        return bond == null ? null : mob.level().getPlayerByUUID(bond.owner);
    }

    /** Whose pet this is, no matter of what kind, or null if it is nobody's. */
    @Nullable
    public static UUID master(Entity entity) {
        Bond bond = of(entity);
        return bond != null ? bond.owner : entity instanceof OwnableEntity own ? own.getOwnerUUID() : null;
    }

    /** What a pet shoots remembers whose it is, as the pet may be gone before it hits something. */
    public static void lend(Mob pet, Projectile shot) {
        Bond bond = of(pet);
        if (bond != null) shot.setData(Content.BOND, bond);
    }

    /** Whether a shot passes this one by. */
    public static boolean spares(Projectile shot, Entity other) {
        Entity shooter = shot.getOwner();
        return other == shooter || protects(shooter != null ? shooter : shot, other);
    }

    /** Whether this one belongs together with a pet: its owner, their other pets, and their team. */
    public static boolean befriends(Entity pet, Entity other) {
        Bond bond = of(pet);
        if (bond == null) return false;
        if (other.getUUID().equals(bond.owner)) return true;
        Bond theirs = of(other);
        if (theirs != null && theirs.owner.equals(bond.owner)) return true;
        return other instanceof OwnableEntity own && bond.owner.equals(own.getOwnerUUID()) || other.isAlliedTo(bond.team(pet));
    }

    /** Whether a pet, or its shot, must not hurt this one: its friends, and players whom its owner cannot fight. */
    public static boolean protects(Entity pet, Entity other) {
        Bond bond = of(pet);
        if (bond == null) return false;
        // Whoever puts in their own head wants that.
        if (isMarked(pet, other)) return !other.getUUID().equals(bond.owner) && !bond.canFight(pet, (Player) other);
        return befriends(pet, other) || other instanceof Player player && !bond.canFight(pet, player);
    }

    /** From now on it is after these players, no matter whose friends they are. Only the rules of the server still count. */
    public static void mark(Entity pet, Set<UUID> players) {
        if (!players.equals(pet.getExistingData(Content.MARKED).orElse(Set.of()))) pet.setData(Content.MARKED, Set.copyOf(players));
    }

    private static boolean isMarked(Entity pet, Entity other) {
        Set<UUID> marked = other instanceof Player ? pet.getExistingDataOrNull(Content.MARKED) : null;
        return marked != null && marked.contains(other.getUUID());
    }

    /** Whether this one is on another team than the owner of the pet. Those without any team are on nobody's side. */
    public static boolean opposes(Entity pet, Entity other) {
        Bond bond = of(pet);
        Team ours = bond == null ? null : bond.team(pet), theirs = other.getTeam();
        return ours != null && theirs != null && !ours.isAlliedTo(theirs);
    }

    private boolean canFight(Entity pet, Player player) {
        Player owner = this.findOwner(pet);
        if (owner != null) return owner.canHarmPlayer(player);
        return pet.getServer() == null || pet.getServer().isPvpAllowed();
    }

    /** The team of the owner, who may be offline. */
    @Nullable
    private Team team(Entity pet) {
        Player owner = this.findOwner(pet);
        if (owner != null) return owner.getTeam();
        MinecraftServer server = pet.getServer();
        if (server == null || server.getProfileCache() == null) return null;
        return server.getProfileCache().get(this.owner).map(profile -> pet.level().getScoreboard().getPlayersTeam(profile.getName())).orElse(null);
    }

    /** The owner, also if they are in another dimension. */
    @Nullable
    private Player findOwner(Entity pet) {
        Player here = pet.level().getPlayerByUUID(this.owner);
        return here != null || pet.getServer() == null ? here : pet.getServer().getPlayerList().getPlayer(this.owner);
    }
}
