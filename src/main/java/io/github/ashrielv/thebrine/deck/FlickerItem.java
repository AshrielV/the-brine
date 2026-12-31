package io.github.ashrielv.thebrine.deck;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.entity.Flicker;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.property.Properties;
import org.jetbrains.annotations.Nullable;

/** One that holds a Flicker. Those of metal are too heavy to lean on their rods. */
public class FlickerItem extends CaptiveItem {
    public FlickerItem(Block block, Properties properties) {
        super(block, properties, "the_brine.tether.needs");
    }

    @Override
    protected boolean isFor(Mob mob) {
        return mob instanceof Flicker;
    }

    @Override
    @Nullable
    protected Component refuse(Mob mob) {
        boolean doused = mob instanceof Flicker flicker && flicker.isDoused();
        return doused || mob.getType() != Content.FLICKER.get() ? Component.translatable(doused ? "the_brine.tether.doused" : "the_brine.tether.metal", mob.getDisplayName()) : null;
    }

    @Override
    protected void shut(ServerLevel level, Player player, Mob flicker) {
        level.sendParticles(ParticleTypes.SMALL_FLAME, flicker.getX(), flicker.getY(0.5), flicker.getZ(), 24, 0.2, 0.3, 0.2, 0.03);
        level.sendParticles(ParticleTypes.SMOKE, flicker.getX(), flicker.getY(0.4), flicker.getZ(), 8, 0.2, 0.3, 0.2, 0.01);
        level.playSound(null, player, Content.HELM_CATCH.get(), SoundSource.PLAYERS, 1, 1);
    }

    @Override
    protected void open(ServerLevel level, Player player, Mob flicker) {
        level.sendParticles(ParticleTypes.SMALL_FLAME, flicker.getX(), flicker.getY(0.4), flicker.getZ(), 24, 0.2, 0.3, 0.2, 0.04);
        level.playSound(null, flicker, SoundEvents.FIRECHARGE_USE, SoundSource.NEUTRAL, 0.5F, 1.4F);
        level.playSound(null, player, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.PLAYERS, 0.9F, 0.9F);
    }
}
