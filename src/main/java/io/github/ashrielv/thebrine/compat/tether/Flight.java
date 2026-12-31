package io.github.ashrielv.thebrine.compat.tether;

import io.github.ashrielv.thebrine.TheBrine;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;

/** What becomes of the shot that somebody looks after. */
public record Flight(int shot, News news, Vec3 at) implements CustomPacketPayload {
    public static final Type<Flight> TYPE = new Type<>(TheBrine.id("tether_flight"));
    public static final StreamCodec<ByteBuf, Flight> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Flight::shot, ByteBufCodecs.idMapper(id -> News.values()[Math.floorMod(id, News.values().length)], News::ordinal), Flight::news,
            ByteBufCodecs.DOUBLE, flight -> flight.at.x, ByteBufCodecs.DOUBLE, flight -> flight.at.y, ByteBufCodecs.DOUBLE, flight -> flight.at.z, (shot, news, x, y, z) -> new Flight(shot, news, new Vec3(x, y, z)));
    /** Only for clients. */
    public static Consumer<Flight> listener = flight -> {
    };

    /** Lost ones are too far away to be seen. */
    public enum News {
        BEGINS, GOES_ON, HITS, IS_LOST
    }

    @Override
    public Type<Flight> type() {
        return TYPE;
    }
}
