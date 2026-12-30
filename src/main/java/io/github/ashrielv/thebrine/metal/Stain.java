package io.github.ashrielv.thebrine.metal;

import com.mojang.serialization.MapCodec;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.Tags;
import org.joml.Vector3f;

/** A black splatter on the ground where somebody has stood. Lies there like an {@link InvarRune}, but does nothing. Whoever scrapes it off gets a piece of coal. */
public class Stain extends HorizontalDirectionalBlock {
    public static final MapCodec<Stain> CODEC = simpleCodec(Stain::new);
    public static final int SHAPES = 4;
    public static final IntegerProperty SHAPE = IntegerProperty.create("shape", 0, SHAPES - 1);
    private static final VoxelShape OUTLINE = Block.box(1, 0, 1, 15, 1, 15);
    /** How far down it falls from somebody who was in the air. */
    private static final int DEPTH = 8;

    public Stain(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SHAPE, 0));
    }

    /** Somebody has died in a flash: they are gone at once, and there is black smoke where they were. */
    static void vaporize(ServerLevel level, LivingEntity victim) {
        vaporize(level, victim, true);
    }

    /** @param loud whether one can hear it. A whole crowd at once would be too much */
    static void vaporize(ServerLevel level, LivingEntity victim, boolean loud) {
        double wide = victim.getBbWidth() * 0.35, high = victim.getBbHeight() * 0.3, y = victim.getY(0.5);
        int amount = (int) Math.min(60, 14 + victim.getBbWidth() * victim.getBbHeight() * 14);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, victim.getX(), y, victim.getZ(), amount, wide, high, wide, 0.02);
        level.sendParticles(ParticleTypes.SQUID_INK, victim.getX(), y, victim.getZ(), amount / 3, wide, high, wide, 0.03);
        level.sendParticles(new DustParticleOptions(new Vector3f(0.03F, 0.03F, 0.03F), 4), victim.getX(), y, victim.getZ(), amount / 2, wide * 1.3, high, wide * 1.3, 0);
        if (loud) level.playSound(null, victim.getX(), y, victim.getZ(), Content.URANIUM_VAPORIZE.get(), victim.getSoundSource(), 1, 0.95F + level.random.nextFloat() * 0.1F);
        leave(level, victim);
        // Those have their own way to go. For everybody else this is what the game does itself a second later, only without the white puff.
        if (!victim.getType().is(Tags.EntityTypes.BOSSES)) victim.remove(Entity.RemovalReason.KILLED);
    }

    private static void leave(ServerLevel level, LivingEntity victim) {
        if (SubLevels.isLoaded()) {
            Vec3 feet = victim.position().add(0, 0.1, 0);
            BlockHitResult deck = SubLevels.clip(level, new ClipContext(feet, feet.add(0, -DEPTH, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
            // It stays aboard then.
            if (deck.getType() != HitResult.Type.MISS && SubLevels.isOn(level, deck.getBlockPos())) {
                sticks(level, deck.getBlockPos().above());
                return;
            }
        }
        for (int down = 0; down <= DEPTH; down++) if (sticks(level, victim.blockPosition().below(down))) return;
    }

    /** Returns whether it has come to an end there, with or without a stain. */
    private static boolean sticks(ServerLevel level, BlockPos at) {
        BlockState there = level.getBlockState(at);
        if (there.is(Content.STAIN) || !there.canBeReplaced() || !there.getFluidState().isEmpty()) return true;
        BlockState stain = Content.STAIN.get().defaultBlockState().setValue(FACING, Direction.from2DDataValue(level.random.nextInt(4))).setValue(SHAPE, level.random.nextInt(SHAPES));
        return stain.canSurvive(level, at) && level.setBlock(at, stain, Block.UPDATE_ALL);
    }

    @Override
    protected MapCodec<Stain> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SHAPE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return OUTLINE;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        BlockState ground = level.getBlockState(below);
        return ground.isFaceSturdy(level, below, Direction.UP) || ground.is(BlockTags.LEAVES);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return side == Direction.DOWN && !this.canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return ItemStack.EMPTY;
    }
}
