package io.github.ashrielv.thebrine.compat.tether;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** A tether that turns another one instead of a prism, and only around its own axis. It only has one panel in the middle, for which of the two may turn, as a link on one of its sides says all the rest. */
public class BlazeSeeker extends BlazeTether {
    public static final MapCodec<BlazeSeeker> CODEC = simpleCodec(BlazeSeeker::new);

    public BlazeSeeker(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BlazeSeeker> codec() {
        return CODEC;
    }

    /** It is on their side. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && placer instanceof Player && level.getBlockEntity(pos) instanceof SeekerEntity seeker) seeker.setOwner(placer.getUUID());
    }

    @Override
    public BlockEntityType<? extends HolderEntity> getBlockEntityType() {
        return TetherParts.SEEKER_ENTITY.get();
    }
}
