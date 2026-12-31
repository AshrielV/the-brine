package io.github.ashrielv.thebrine.pet;

import io.github.ashrielv.thebrine.TheBrine;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;

/** Tells clients what the blaze in a pylon is up to, without all the rest that is known about it. */
public record PylonNews(BlockPos pos, boolean fueled, byte[] look) implements CustomPacketPayload {
    public static final Type<PylonNews> TYPE = new Type<>(TheBrine.id("pylon_news"));
    public static final StreamCodec<ByteBuf, PylonNews> STREAM_CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, PylonNews::pos, ByteBufCodecs.BOOL, PylonNews::fueled, ByteBufCodecs.BYTE_ARRAY, PylonNews::look, PylonNews::new);

    @Override
    public Type<PylonNews> type() {
        return TYPE;
    }

    public void handle(Player player) {
        Pylon pylon = Pylon.find(player.level(), this.pos);
        if (pylon != null) pylon.hear(this.fueled, this.look);
    }
}
