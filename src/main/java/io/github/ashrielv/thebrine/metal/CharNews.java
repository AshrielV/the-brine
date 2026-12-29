package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.TheBrine;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.function.BiConsumer;

/** Tells clients which blocks should have broken, but have only lost what a zinc blaze has put on them. */
public record CharNews(List<BlockPos> blocks) implements CustomPacketPayload {
    public static final Type<CharNews> TYPE = new Type<>(TheBrine.id("char_news"));
    public static final StreamCodec<ByteBuf, CharNews> STREAM_CODEC = BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(Plating.MOST)).map(CharNews::new, CharNews::blocks);
    /** Shows it. Only clients have somebody for that. */
    public static BiConsumer<Level, List<BlockPos>> painter = (level, blocks) -> {
    };

    @Override
    public Type<CharNews> type() {
        return TYPE;
    }

    public void handle(Player player) {
        Plating.strip(player.level(), this.blocks);
        painter.accept(player.level(), this.blocks);
    }
}
