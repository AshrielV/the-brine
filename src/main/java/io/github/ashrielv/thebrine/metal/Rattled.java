package io.github.ashrielv.thebrine.metal;

import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mojang.serialization.Codec;
import io.github.ashrielv.thebrine.Content;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * A player whose blow has been beaten aside by a bronze Flicker. Until they have got over that, no weapon in their hands is ready to strike,
 * however fast it usually is.
 *
 * @param since the time of the world at which it began
 * @param until the time at which their weapon is ready again
 */
public record Rattled(long since, long until) {
    public static final Codec<Rattled> CODEC = RecordCodecBuilder.create(fields -> fields.group(
            Codec.LONG.fieldOf("since").forGetter(Rattled::since), Codec.LONG.fieldOf("until").forGetter(Rattled::until)).apply(fields, Rattled::new));

    static void rattle(Player player, int ticks) {
        long now = player.level().getGameTime();
        Content.RATTLED.set(player, new Rattled(now, now + ticks));
        player.resetAttackStrengthTicker();
    }

    /** How ready the weapon of this player is, where the game thinks that it is this much. Runs on both sides. */
    public static float limit(Player player, float strength, float ahead) {
        Rattled rattled = Content.RATTLED.peek(player);
        if (rattled == null) return strength;
        long now = player.level().getGameTime();
        if (now >= rattled.until || now < rattled.since) return strength;
        return Math.min(strength, Mth.clamp((now - rattled.since + ahead) / (rattled.until - rattled.since), 0, 1));
    }
}
