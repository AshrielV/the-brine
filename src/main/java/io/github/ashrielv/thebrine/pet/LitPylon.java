package io.github.ashrielv.thebrine.pet;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.kindle.Kindling;
import io.github.ashrielv.thebrine.metal.Glint;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.common.ItemAbilities;

/**
 * An empty pylon with a fire in it, like a burner of Create that somebody has lit. Nobody can move in, and it drops an ordinary one.
 * These are blocks of their own because other mods only look at the tags of a block, and Thick Air misses it if nothing but the state changes.
 */
public class LitPylon extends BlazePylon {
    public static final MapCodec<LitPylon> CODEC = RecordCodecBuilder.mapCodec(fields -> fields.group(propertiesCodec(), Codec.BOOL.fieldOf("soul").forGetter(LitPylon::isSoul)).apply(fields, LitPylon::new));
    public static final int LIGHT = 13, SOUL_LIGHT = 10;
    private final boolean soul;

    public LitPylon(Properties properties, boolean soul) {
        super(properties);
        this.soul = soul;
    }

    /** Whether its fire is a blue one. */
    public boolean isSoul() {
        return this.soul;
    }

    public int color() {
        return this.soul ? 0x25A9DE : 0xF0701A;
    }

    /** A click on an empty pylon. Runs on both sides. Returns whether that has lit it. */
    static boolean light(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand) {
        if (!stack.canPerformAction(ItemAbilities.FIRESTARTER_LIGHT) || !player.mayBuild()) return false;
        // A fire charge can do that as well, but only once.
        boolean lasts = stack.isDamageableItem();
        level.playSound(player, pos, lasts ? SoundEvents.FLINTANDSTEEL_USE : SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 1, 0.8F + level.random.nextFloat() * 0.4F);
        if (level.isClientSide) return true;
        if (lasts) stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
        else stack.consume(1, player);
        level.setBlockAndUpdate(pos, Content.LIT_PYLON.get().withPropertiesOf(state));
        return true;
    }

    /** Whatever soul fire burns on makes it blue, without being used up, and a shovel puts it out. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player.mayBuild() && !this.soul && stack.is(ItemTags.SOUL_FIRE_BASE_BLOCKS)) {
            level.playSound(player, pos, SoundEvents.SOUL_SAND_PLACE, SoundSource.BLOCKS, 1, 0.8F + level.random.nextFloat() * 0.4F);
            if (!level.isClientSide) level.setBlockAndUpdate(pos, Content.SOUL_LIT_PYLON.get().withPropertiesOf(state));
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (player.mayBuild() && stack.canPerformAction(ItemAbilities.SHOVEL_DOUSE)) {
            level.playSound(player, pos, SoundEvents.GENERIC_EXTINGUISH_FIRE, SoundSource.BLOCKS, 0.5F, 2);
            if (!level.isClientSide) {
                stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
                level.setBlockAndUpdate(pos, Content.BLAZE_PYLON.get().withPropertiesOf(state));
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    /** Every tick on clients. A closed cage has less fire and more sparks. */
    void burn(Level level, BlockPos pos, BlockState state) {
        RandomSource random = level.random;
        if (random.nextFloat() < (state.getValue(OPEN) ? 0.06F : 0.3F))
            level.addParticle(new Glint(Content.DRIFTING_SPARK.get(), this.color(), this.soul ? 0xD2FFFF : Kindling.spark().core(), 1), pos.getX() + 0.25 + random.nextDouble() * 0.5, pos.getY() + 0.5 + random.nextDouble() * 0.45, pos.getZ() + 0.25 + random.nextDouble() * 0.5, 0, 0.025 + random.nextFloat() * 0.025, 0);
        if (random.nextInt(14) == 0)
            level.addParticle(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 0.8 + random.nextDouble() * 0.3, pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0, 0.05, 0);
        if (this.soul && random.nextInt(60) == 0)
            level.addParticle(ParticleTypes.SOUL, pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 0.5 + random.nextDouble() * 0.4, pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0, 0.04 + random.nextDouble() * 0.03, 0);
        if (random.nextInt(70) == 0) level.playLocalSound(pos, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.3F + random.nextFloat() * 0.3F, 0.6F + random.nextFloat() * 0.7F, false);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return new ItemStack(Content.BLAZE_PYLON_ITEM.get());
    }

    @Override
    protected MapCodec<LitPylon> codec() {
        return CODEC;
    }
}
