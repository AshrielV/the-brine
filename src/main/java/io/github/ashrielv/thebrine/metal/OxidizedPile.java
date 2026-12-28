package io.github.ashrielv.thebrine.metal;

import com.mojang.serialization.MapCodec;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Bond;
import io.github.ashrielv.thebrine.pet.Outfit;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.ItemAbilities;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** A head and some rods, green all over: what is left of a copper Flicker or blaze that was under water for too long. An axe brings it back. */
public class OxidizedPile extends BaseEntityBlock implements SimpleWaterloggedBlock {
    public static final MapCodec<OxidizedPile> CODEC = simpleCodec(OxidizedPile::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    /** Whether it was a blaze, which leaves more rods. */
    public static final BooleanProperty BLAZE = BooleanProperty.create("blaze");
    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 7, 14);

    public OxidizedPile(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(WATERLOGGED, false).setValue(BLAZE, false));
    }

    // From a mob to a pile

    /**
     * Puts a pile in the place of the mob, which is up to the caller to remove.
     *
     * @return whether there was room for it. An item drops otherwise
     */
    public static boolean leave(ServerLevel level, Mob mob) {
        // A pile wears nothing, and neither does the Flicker that comes out of it.
        Outfit.shed(mob);
        Component name = mob.getDisplayName();
        CompoundTag remains = Remains.of(level, mob);
        BlockPos pos = room(level, mob.blockPosition());
        BlockState state = Content.OXIDIZED_PILE.get().defaultBlockState().setValue(FACING, Direction.fromYRot(mob.getYRot())).setValue(BLAZE, mob instanceof MetalBlaze);
        if (mob.getServer() != null && Bond.owner(mob) instanceof ServerPlayer owner) {
            owner.sendSystemMessage(Component.translatable("the_brine.oxidized", name, mob.getBlockX(), mob.getBlockY(), mob.getBlockZ()));
        }
        if (pos != null) {
            level.setBlock(pos, state.setValue(WATERLOGGED, level.getFluidState(pos).getType() == Fluids.WATER), Block.UPDATE_ALL);
            if (level.getBlockEntity(pos) instanceof Remains pile) pile.set(remains);
            level.playSound(null, pos, state.getSoundType(level, pos, null).getPlaceSound(), SoundSource.BLOCKS, 1, 0.7F);
            return true;
        }
        // Somebody has walled it in.
        ItemStack item = new ItemStack(Content.OXIDIZED_PILE.get());
        item.set(Content.REMAINS.get(), CustomData.of(remains));
        Block.popResource(level, mob.blockPosition(), item);
        return false;
    }

    @Nullable
    private static BlockPos room(ServerLevel level, BlockPos pos) {
        for (BlockPos near : BlockPos.withinManhattan(pos, 1, 1, 1)) if (level.getBlockState(near).canBeReplaced() && level.isInWorldBounds(near)) return near.immutable();
        return null;
    }

    // And back

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.canPerformAction(ItemAbilities.AXE_SCRAPE) || !player.mayBuild()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level instanceof ServerLevel server) {
            if (player instanceof ServerPlayer scraper) CriteriaTriggers.ITEM_USED_ON_BLOCK.trigger(scraper, pos, stack);
            level.playSound(null, pos, SoundEvents.AXE_SCRAPE, SoundSource.BLOCKS, 1, 1);
            level.levelEvent(null, LevelEvent.PARTICLES_SCRAPE, pos, 0);
            stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
            awaken(server, pos, state);
            level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void awaken(ServerLevel level, BlockPos pos, BlockState state) {
        CompoundTag remains = level.getBlockEntity(pos) instanceof Remains pile ? pile.get() : new CompoundTag();
        CopperFlicker flicker = (CopperFlicker) Content.flicker(Metal.COPPER).create(level);
        if (flicker == null) return;
        if (!remains.isEmpty()) flicker.load(remains);
        level.setBlock(pos, level.getFluidState(pos).createLegacyBlock(), Block.UPDATE_ALL);
        float yaw = state.getValue(FACING).toYRot();
        flicker.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0);
        flicker.yBodyRot = flicker.yHeadRot = yaw;
        flicker.awaken();
        level.addFreshEntity(flicker);
    }

    // The block

    @Override
    protected MapCodec<OxidizedPile> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, WATERLOGGED, BLAZE);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Remains(pos, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** It looks the way its placer looks towards, like the mob that it was. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(WATERLOGGED, context.getLevel().getFluidState(context.getClickedPos()).getType() == Fluids.WATER);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (state.getValue(WATERLOGGED)) level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        return super.updateShape(state, side, neighbor, level, pos, neighborPos);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    /** Remembers whose remains these are. */
    public static final class Remains extends BlockEntity {
        private static final String KEY = "Remains";
        private CompoundTag mob = new CompoundTag();

        public Remains(BlockPos pos, BlockState state) {
            super(Content.REMAINS_ENTITY.get(), pos, state);
        }

        /** All that makes this one what it is: its name, its owner, how well it is. One that was a blaze comes back as a Flicker. */
        private static CompoundTag of(ServerLevel level, Mob mob) {
            Mob flicker = mob;
            if (mob instanceof MetalBlaze) {
                flicker = Content.flicker(Metal.COPPER).create(level);
                flicker.setCustomName(mob.getCustomName());
                flicker.setCustomNameVisible(mob.isCustomNameVisible());
                Bond bond = Bond.of(mob);
                if (bond != null) flicker.setData(Content.BOND, bond);
            }
            CompoundTag tag = flicker.saveWithoutId(new CompoundTag());
            for (String key : new String[]{"UUID", "Pos", "Motion", "Rotation", "Passengers", "Oxidation", "leash", "FallDistance", "HurtTime", "DeathTime", "Fire", "PortalCooldown"}) tag.remove(key);
            return tag;
        }

        CompoundTag get() {
            return this.mob;
        }

        void set(CompoundTag mob) {
            this.mob = mob;
            this.setChanged();
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            if (!this.mob.isEmpty()) tag.put(KEY, this.mob);
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            this.mob = tag.getCompound(KEY);
        }

        @Override
        protected void applyImplicitComponents(DataComponentInput input) {
            super.applyImplicitComponents(input);
            this.mob = input.getOrDefault(Content.REMAINS.get(), CustomData.EMPTY).copyTag();
        }

        @Override
        protected void collectImplicitComponents(DataComponentMap.Builder builder) {
            super.collectImplicitComponents(builder);
            if (!this.mob.isEmpty()) builder.set(Content.REMAINS.get(), CustomData.of(this.mob));
        }

        @Override
        @Deprecated
        public void removeComponentsFromTag(CompoundTag tag) {
            tag.remove(KEY);
        }
    }

    /** Shows the name of the one that it was. */
    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        CustomData remains = stack.get(Content.REMAINS.get());
        if (remains == null || context.registries() == null || !remains.contains("CustomName")) return;
        Component name = Component.Serializer.fromJson(remains.copyTag().getString("CustomName"), context.registries());
        if (name != null) lines.add(name.copy().withStyle(ChatFormatting.GRAY));
    }
}
