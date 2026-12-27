package io.github.ashrielv.thebrine.data;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import io.github.ashrielv.thebrine.TheBrine;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.ChunkDataEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import org.slf4j.Logger;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;

/** All that one entity or chunk carries around, see {@link Attachment}. */
public final class Attached {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String KEY = "the_brine:attached", VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(TheBrine.id("attached"), () -> VERSION, VERSION::equals, VERSION::equals);
    private final Map<Attachment<?>, Object> values = new IdentityHashMap<>(2);

    /** Entities and chunks are these, see EntityMixin and ChunkAccessMixin. */
    public interface Holder {
        /** @param needed whether to make one if there is none yet */
        @Nullable
        Attached theBrine$attached(boolean needed);

        void theBrine$attach(@Nullable Attached attached);
    }

    @Nullable
    @SuppressWarnings("unchecked")
    <T> T get(Attachment<T> kind) {
        return (T) this.values.get(kind);
    }

    @Nullable
    Object put(Attachment<?> kind, @Nullable Object value) {
        return value == null ? this.values.remove(kind) : this.values.put(kind, value);
    }

    // Saving

    /** To be called for whatever is being saved. */
    public static void save(Object holder, CompoundTag tag) {
        Attached attached = ((Holder) holder).theBrine$attached(false);
        if (attached == null || attached.values.isEmpty()) return;
        CompoundTag all = new CompoundTag();
        attached.values.forEach((kind, value) -> {
            Tag written = encode(kind, kind.saved, value);
            if (written != null) all.put(kind.name, written);
        });
        if (!all.isEmpty()) tag.put(KEY, all);
    }

    public static void load(Object holder, CompoundTag tag) {
        CompoundTag all = tag.getCompound(KEY);
        Attached old = ((Holder) holder).theBrine$attached(false);
        if (old != null) old.values.keySet().removeIf(kind -> kind.saved != null);
        if (all.isEmpty()) return;
        Attached attached = ((Holder) holder).theBrine$attached(true);
        for (Attachment<?> kind : Attachment.ALL) {
            Tag written = all.get(kind.name);
            if (kind.saved != null && written != null) attached.put(kind, read(kind, kind.saved, written));
        }
    }

    @Nullable
    @SuppressWarnings("unchecked")
    private static <T> Tag encode(Attachment<?> kind, @Nullable Codec<T> codec, Object value) {
        return codec == null ? null : codec.encodeStart(NbtOps.INSTANCE, (T) value).resultOrPartial(error -> LOGGER.error("Could not write {}: {}", kind.name, error)).orElse(null);
    }

    @Nullable
    private static Object read(Attachment<?> kind, Codec<?> codec, Tag tag) {
        return codec.parse(NbtOps.INSTANCE, tag).resultOrPartial(error -> LOGGER.error("Could not read {}: {}", kind.name, error)).orElse(null);
    }

    // Telling clients

    /** @param value what it is now, or null if it is gone */
    record Update(int entity, int kind, @Nullable Tag value) {
        private static final String VALUE = "v";

        static Update of(Entity entity, Attachment<?> kind) {
            Object value = kind.peek(entity);
            return new Update(entity.getId(), kind.number, value == null ? null : encode(kind, kind.sent, value));
        }

        static Update read(FriendlyByteBuf buffer) {
            int entity = buffer.readVarInt(), kind = buffer.readVarInt();
            CompoundTag value = buffer.readNbt();
            return new Update(entity, kind, value == null ? null : value.get(VALUE));
        }

        void write(FriendlyByteBuf buffer) {
            buffer.writeVarInt(this.entity).writeVarInt(this.kind);
            CompoundTag tag = this.value == null ? null : new CompoundTag();
            if (tag != null) tag.put(VALUE, this.value);
            buffer.writeNbt(tag);
        }

        void sendToAll(Entity entity) {
            CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> entity), this);
        }
    }

    /** Only loaded on clients. */
    private static final class Client {
        static void receive(Update update) {
            Entity entity = Minecraft.getInstance().level == null ? null : Minecraft.getInstance().level.getEntity(update.entity);
            if (entity == null || update.kind < 0 || update.kind >= Attachment.ALL.size()) return;
            Attachment<?> kind = Attachment.ALL.get(update.kind);
            if (kind.sent != null) ((Holder) entity).theBrine$attached(true).put(kind, update.value == null ? null : read(kind, kind.sent, update.value));
        }
    }

    /** Tells one player about all that this one carries. */
    private static void tell(ServerPlayer player, Entity entity) {
        Attached attached = ((Holder) entity).theBrine$attached(false);
        if (attached == null) return;
        for (Attachment<?> kind : attached.values.keySet()) if (kind.sent != null) CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), Update.of(entity, kind));
    }

    public static void listen(IEventBus bus) {
        CHANNEL.registerMessage(0, Update.class, Update::write, Update::read, (update, context) -> {
            context.get().enqueueWork(() -> Client.receive(update));
            context.get().setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        bus.addListener((PlayerEvent.StartTracking event) -> {
            if (event.getEntity() instanceof ServerPlayer player) tell(player, event.getTarget());
        });
        // Nobody tracks themselves.
        bus.addListener((PlayerEvent.PlayerLoggedInEvent event) -> tell((ServerPlayer) event.getEntity(), event.getEntity()));
        bus.addListener((PlayerEvent.PlayerRespawnEvent event) -> tell((ServerPlayer) event.getEntity(), event.getEntity()));
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> tell((ServerPlayer) event.getEntity(), event.getEntity()));
        bus.addListener((ChunkDataEvent.Save event) -> save(event.getChunk(), event.getData()));
        bus.addListener((ChunkDataEvent.Load event) -> load(event.getChunk(), event.getData()));
    }
}
