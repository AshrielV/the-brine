package io.github.ashrielv.thebrine.compat.tether;

import io.github.ashrielv.thebrine.TheBrine;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Somebody who aims with a tether wants to look after the shot that has just left it, or has seen enough. */
public record Follow(boolean on) implements CustomPacketPayload {
    public static final Type<Follow> TYPE = new Type<>(TheBrine.id("tether_follow"));
    public static final StreamCodec<ByteBuf, Follow> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Follow::on, Follow::new);

    @Override
    public Type<Follow> type() {
        return TYPE;
    }

    public void handle(Player player) {
        if (!(player instanceof ServerPlayer watcher)) return;
        if (this.on) Chase.begin(watcher);
        else Chase.end(watcher);
    }
}
