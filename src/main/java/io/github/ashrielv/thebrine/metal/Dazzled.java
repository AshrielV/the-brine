package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.compat.Curio;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

/**
 * A player who has looked into the flash of a sign with the power of uranium in it, and sees nothing but white at first.
 *
 * @param since the time of the world at which that began
 * @param until the time at which they see as well as ever
 */
public record Dazzled(long since, long until) {
    public static final StreamCodec<ByteBuf, Dazzled> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_LONG, Dazzled::since, ByteBufCodecs.VAR_LONG, Dazzled::until, Dazzled::new);
    private static final TagKey<Item> SHADES = TagKey.create(Registries.ITEM, TheBrine.id("dims_flashes"));
    /** The part of the time for which there is nothing to see at all. */
    private static final float BLANK = 0.45F;

    static void dazzle(Player player, int ticks) {
        long now = player.level().getGameTime();
        Dazzled before = player.getExistingDataOrNull(Content.DAZZLED);
        if (before == null || before.until < now + ticks) player.setData(Content.DAZZLED, new Dazzled(now, now + ticks));
    }

    /** Whether they wear something in front of their eyes that is made for looking at the sun. Nothing helps against a rune. */
    static boolean isShaded(Player player) {
        return player.getItemBySlot(EquipmentSlot.HEAD).is(SHADES) || Curio.LOADED && Curio.wears(player, stack -> stack.is(SHADES));
    }

    /** How white everything is for this player, from 0 to 1. */
    public static float whiteness(Player player, float partialTick) {
        Dazzled dazzled = player.getExistingDataOrNull(Content.DAZZLED);
        if (dazzled == null || dazzled.until <= dazzled.since) return 0;
        float passed = (player.level().getGameTime() - dazzled.since + partialTick) / (dazzled.until - dazzled.since);
        if (passed < 0 || passed >= 1) return 0;
        float left = 1 - Math.max(0, (passed - BLANK) / (1 - BLANK));
        return left * left * (3 - 2 * left);
    }
}
