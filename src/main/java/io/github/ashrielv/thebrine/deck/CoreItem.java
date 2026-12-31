package io.github.ashrielv.thebrine.deck;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.entity.Brine;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.property.Properties;

/** A bubble core does nothing until there is a brine in it. */
public class CoreItem extends CaptiveItem {
    public CoreItem(Block block, Properties properties) {
        super(block, properties, "the_brine.bubble_core.needs");
    }

    @Override
    protected boolean isFor(Mob mob) {
        return mob instanceof Brine;
    }

    @Override
    protected void shut(ServerLevel level, Player player, Mob brine) {
        level.sendParticles(ParticleTypes.SPLASH, brine.getX(), brine.getY(0.5), brine.getZ(), 50, 0.4, 0.8, 0.4, 0.1);
        level.playSound(null, player, Content.CORE_CATCH.get(), SoundSource.PLAYERS, 1, 1);
    }

    @Override
    protected void open(ServerLevel level, Player player, Mob brine) {
        level.sendParticles(ParticleTypes.SPLASH, brine.getX(), brine.getY(0.5), brine.getZ(), 50, 0.4, 0.8, 0.4, 0.1);
        level.playSound(null, brine, Content.BRINE_AMBIENT.get(), SoundSource.HOSTILE, 1, 1);
        level.playSound(null, player, SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 1, 0.7F);
    }
}
