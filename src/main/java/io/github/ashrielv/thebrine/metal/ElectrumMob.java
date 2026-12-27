package io.github.ashrielv.thebrine.metal;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Someone of electrum, which is gold and silver: what friends of those two metals do for them. */
public interface ElectrumMob extends MetalMob, Veiled {
    /** What it has from the golden ones. */
    Surge surge();

    /** What it has from a silver one. */
    Cloak cloak();

    @Override
    default float presence(float partialTick) {
        return this.cloak().shown(partialTick);
    }

    @Override
    default float presence(float partialTick, @Nullable Player viewer) {
        return Veiled.presence((Mob) this, this.cloak().shown(partialTick), viewer);
    }

    /** Lightning that starts at this mob. While nobody can see that, there is only the very end of it. */
    default void discharge(ServerLevel level, Vec3 from, Vec3 to, int grow, int stay, int drain) {
        if (this.cloak().isVeiled()) {
            Vec3 way = from.subtract(to);
            from = to.add(way.scale(Math.min(0.5, 1.6 / Math.max(way.length(), 0.01))));
        }
        Arc.strike(level, from, to, grow, stay, drain);
    }
}
