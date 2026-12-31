package io.github.ashrielv.thebrine.compat.tether;

import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.deck.HelmEntity;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;

/** Somebody who aims with a tether, or steers with a helm, has pressed the key to attack, or has let go of it. */
public record Trigger(BlockPos tether, boolean down) implements CustomPacketPayload {
    public static final Type<Trigger> TYPE = new Type<>(TheBrine.id("tether_trigger"));
    public static final StreamCodec<ByteBuf, Trigger> STREAM_CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Trigger::tether, ByteBufCodecs.BOOL, Trigger::down, Trigger::new);

    @Override
    public Type<Trigger> type() {
        return TYPE;
    }

    public void handle(Player player) {
        if (!player.level().isLoaded(this.tether)) return;
        if (player.level().getBlockEntity(this.tether) instanceof TetherEntity tether) tether.setTrigger(player, this.down);
        else if (player.level().getBlockEntity(this.tether) instanceof HelmEntity helm) helm.setTrigger(player, this.down);
    }
}
