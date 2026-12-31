package io.github.ashrielv.thebrine.deck;

import com.mojang.serialization.MapCodec;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.Aboard;
import io.github.ashrielv.thebrine.compat.SubLevels;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.property.Properties;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import org.jetbrains.annotations.Nullable;

/** A whole ship in one bubble. Nothing at all breaks it: that only makes runes flicker over it. */
public class EnchantedBubble extends BaseEntityBlock {
    public static final MapCodec<EnchantedBubble> CODEC = simpleCodec(EnchantedBubble::new);

    public EnchantedBubble(Properties properties) {
        super(properties);
    }

    public static void listen(IEventBus bus) {
        // It is alone on its sub-level, so that nobody can put that back into the world.
        bus.addListener((BlockEvent.EntityPlaceEvent event) -> {
            if (event.getLevel() instanceof Level level && Aboard.isBubble(level, event.getPos())) event.setCanceled(true);
        });
        bus.addListener((ExplosionEvent.Detonate event) -> {
            if (event.getLevel() instanceof ServerLevel level) EnchantedBubbleEntity.shake(level, event.getExplosion().center(), event.getExplosion().radius() * 2);
        });
    }

    @Override
    protected MapCodec<? extends EnchantedBubble> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof EnchantedBubbleEntity bubble) bubble.touch(player);
    }

    /** Not even in creative mode. */
    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, boolean harvest, FluidState fluid) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof EnchantedBubbleEntity bubble) bubble.touch(player);
        return false;
    }

    @Override
    public boolean canEntityDestroy(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
        return false;
    }

    @Override
    protected void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile) {
        if (!level.isClientSide && level.getBlockEntity(hit.getBlockPos()) instanceof EnchantedBubbleEntity bubble) bubble.ripple(SubLevels.inside(level, hit.getBlockPos(), projectile.position()));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EnchantedBubbleEntity(pos, state);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, Content.ENCHANTED_BUBBLE_ENTITY.get(), (there, pos, now, bubble) -> bubble.tick());
    }
}
