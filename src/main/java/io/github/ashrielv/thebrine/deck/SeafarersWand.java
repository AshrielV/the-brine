package io.github.ashrielv.thebrine.deck;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.Stowage;
import io.github.ashrielv.thebrine.compat.SubLevels;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.property.Properties;

/** Closes the bubble of a bubble core with the whole ship in it, and opens it again. */
public class SeafarersWand extends Item {
    public SeafarersWand(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        BlockEntity entity = level.getBlockEntity(pos);
        if (player == null || !(entity instanceof EnchantedBubbleEntity) && !(entity instanceof BubbleCoreEntity)) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        Vec3 at = SubLevels.outside(level, pos, Vec3.atCenterOf(pos));
        if (entity instanceof EnchantedBubbleEntity bubble) {
            String refusal = Stowage.open(server, bubble);
            if (refusal != null) {
                player.displayClientMessage(Component.translatable(refusal), true);
                level.playSound(null, at.x, at.y, at.z, Content.BUBBLE_REFUSE.get(), SoundSource.BLOCKS, 1, 1);
                return InteractionResult.FAIL;
            }
            level.playSound(null, at.x, at.y, at.z, Content.BUBBLE_OPEN.get(), SoundSource.BLOCKS, 3, 1);
            server.sendParticles(Content.BUBBLE.get(), at.x, at.y, at.z, 60, 1, 1, 1, 0.3);
            return InteractionResult.CONSUME;
        }
        BubbleCoreEntity core = (BubbleCoreEntity) entity;
        if (!core.isRunning() || core.isClosing()) return InteractionResult.PASS;
        if (!core.close(server)) {
            player.displayClientMessage(Component.translatable("the_brine.wand.held"), true);
            return InteractionResult.FAIL;
        }
        // It takes as long as the bubble needs to close, and snaps right then.
        level.playSound(null, at.x, at.y, at.z, Content.BUBBLE_CLOSE.get(), SoundSource.BLOCKS, 3, 1);
        context.getItemInHand().hurtAndBreak(1, player, LivingEntity.getSlotForHand(context.getHand()));
        return InteractionResult.CONSUME;
    }

    @Override
    public int getEnchantmentValue() {
        return 14;
    }
}
