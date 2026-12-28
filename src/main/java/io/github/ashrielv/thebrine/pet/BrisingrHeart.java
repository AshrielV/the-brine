package io.github.ashrielv.thebrine.pet;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.metal.Glint;
import io.github.ashrielv.thebrine.metal.Metal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

/** What a blaze with a totem leaves behind. Its own molten metal, or lava if it had none, makes it whole again. */
public class BrisingrHeart extends SoulItem {
    /** Ticks in there until it is back, and how often it beats before that. */
    public static final int REVIVAL = 60;
    private static final int[] BEATS = {1, 16, 28, 37, 44, 50, 55};

    public BrisingrHeart(Properties properties) {
        super(properties);
    }

    static void leave(ServerLevel level, Blaze blaze) {
        ItemStack heart = new ItemStack(Content.BRISINGR_HEART.get());
        heart.set(Content.SOUL.get(), Soul.of(blaze).healed(blaze.getMaxHealth()));
        ItemEntity item = new ItemEntity(level, blaze.getX(), blaze.getY(0.5), blaze.getZ(), heart, 0, 0.25, 0);
        item.setDefaultPickUpDelay();
        level.addFreshEntity(item);
        // The golden light of a totem, and its sound.
        level.broadcastEntityEvent(blaze, EntityEvent.TALISMAN_ACTIVATE);
        if (Bond.owner(blaze) instanceof ServerPlayer owner) owner.sendSystemMessage(Component.translatable("the_brine.heart", blaze.getDisplayName(), blaze.getBlockX(), blaze.getBlockY(), blaze.getBlockZ()));
    }

    /** Whether this is what it burns with. */
    private static boolean suits(Soul soul, FluidState fluid) {
        if (fluid.isEmpty()) return false;
        Metal own = soul.metal(), metal = Metal.of(fluid);
        return own != null ? own == metal : metal == null && fluid.is(FluidTags.LAVA);
    }

    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity item) {
        Soul soul = stack.get(Content.SOUL.get());
        if (soul == null || !(item.level() instanceof ServerLevel level)) return false;
        // It floats, and may just be above the surface.
        if (!suits(soul, level.getFluidState(item.blockPosition())) && !suits(soul, level.getFluidState(BlockPos.containing(item.getX(), item.getY() - 0.2, item.getZ())))) {
            item.removeData(Content.REVIVAL);
            return false;
        }
        int ticks = item.getData(Content.REVIVAL) + 1;
        item.setData(Content.REVIVAL, ticks);
        // Nobody should fish it out by accident now.
        item.setPickUpDelay(10);
        Metal metal = soul.metal();
        ParticleOptions flame = metal == null ? ParticleTypes.FLAME : Glint.flame(metal, 0.9F);
        float done = ticks / (float) REVIVAL;
        if (ticks % 2 == 0) level.sendParticles(flame, item.getX(), item.getY() + 0.3, item.getZ(), 1 + (int) (done * 4), 0.12 + done * 0.25, 0.1 + done * 0.3, 0.12 + done * 0.25, 0.01 + done * 0.03);
        for (int beat : BEATS) {
            if (ticks != beat) continue;
            level.playSound(null, item, SoundEvents.WARDEN_HEARTBEAT, SoundSource.NEUTRAL, 1 + done, 1 + done * 0.6F);
            level.playSound(null, item, SoundEvents.LAVA_POP, SoundSource.NEUTRAL, 0.5F, 0.8F + done * 0.5F);
            level.sendParticles(ParticleTypes.LAVA, item.getX(), item.getY() + 0.3, item.getZ(), 1 + (int) (done * 3), 0.1, 0.05, 0.1, 0);
        }
        if (ticks >= REVIVAL) this.revive(level, item, stack, soul, flame);
        return false;
    }

    private void revive(ServerLevel level, ItemEntity item, ItemStack stack, Soul soul, ParticleOptions flame) {
        Vec3 at = item.position();
        if (soul.kind().isPresent()) at = Soul.room(level, soul.kind().get(), at, at.add(0, 0.5, 0), at.add(0, 1, 0), at.add(1, 0.5, 0), at.add(-1, 0.5, 0), at.add(0, 0.5, 1), at.add(0, 0.5, -1));
        Blaze blaze = soul.release(level, at, level.random.nextFloat() * 360);
        if (blaze == null) {
            item.removeData(Content.REVIVAL);
            return;
        }
        stack.shrink(1);
        if (stack.isEmpty()) item.discard();
        else item.setItem(stack.copy());
        blaze.setDeltaMovement(0, 0.45, 0);
        level.sendParticles(flame, blaze.getX(), blaze.getY(0.5), blaze.getZ(), 60, 0.35, 0.6, 0.35, 0.08);
        level.sendParticles(ParticleTypes.LAVA, blaze.getX(), blaze.getY(0.3), blaze.getZ(), 14, 0.3, 0.2, 0.3, 0);
        blaze.playSound(SoundEvents.FIRECHARGE_USE, 1, 0.8F);
        blaze.playSound(SoundEvents.BLAZE_AMBIENT, 1, blaze.getVoicePitch());
        if (Bond.owner(blaze) instanceof ServerPlayer owner) owner.displayClientMessage(Component.translatable("the_brine.heart.revived", blaze.getDisplayName()), true);
    }

    /** Nobody loses it only because they were too slow. */
    @Override
    public int getEntityLifespan(ItemStack stack, Level level) {
        return Integer.MAX_VALUE;
    }
}
