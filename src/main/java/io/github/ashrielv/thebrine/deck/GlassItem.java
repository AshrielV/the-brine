package io.github.ashrielv.thebrine.deck;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.kindle.Kindling;
import io.github.ashrielv.thebrine.kindle.Sparkling;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.property.Properties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;

/** A glass that is empty until somebody finds a sparkling. */
public class GlassItem extends CaptiveItem {
    public GlassItem(Block block, Properties properties) {
        super(block, properties, "the_brine.foolglass.needs");
    }

    @Override
    public Component getName(ItemStack stack) {
        return Sparkling.isBlue(stack.get(Content.SOUL.get())) ? Component.translatable("block.the_brine.soul_sparkling_foolglass") : super.getName(stack);
    }

    @Override
    protected boolean isFor(Mob mob) {
        return mob instanceof Sparkling;
    }

    @Override
    protected void shut(ServerLevel level, Player player, Mob sparkling) {
        level.sendParticles(Kindling.spark(((Sparkling) sparkling).isBlue()), sparkling.getX(), sparkling.getY(0.6), sparkling.getZ(), 10, 0.15, 0.15, 0.15, 0.03);
        level.playSound(null, player, Content.GLASS_CATCH.get(), SoundSource.PLAYERS, 1, 1);
    }

    @Override
    protected void open(ServerLevel level, Player player, Mob sparkling) {
        level.sendParticles(Kindling.spark(((Sparkling) sparkling).isBlue()), sparkling.getX(), sparkling.getY(0.6), sparkling.getZ(), 10, 0.15, 0.15, 0.15, 0.04);
        level.playSound(null, sparkling, Content.SPARKLING_AMBIENT.get(), SoundSource.NEUTRAL, 0.8F, 1.1F);
        level.playSound(null, player, SoundEvents.BOTTLE_EMPTY, SoundSource.PLAYERS, 0.9F, 1.2F);
    }
}
