package io.github.ashrielv.thebrine.pet;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.entity.Flicker;
import io.github.ashrielv.thebrine.pet.Bond.Order;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobDespawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jetbrains.annotations.Nullable;

/** Water puts a Flicker out, lava lights it again and wins it over, and enough lava makes a blaze of it. */
public final class Taming {
    /** Buckets of lava until a Flicker is a blaze, counting the one that lit it. */
    public static final int LAVA_TO_MATURE = 10;
    private static final float LAVA_HEALING = 10;

    private Taming() {
    }

    public static void listen(IEventBus bus) {
        bus.addListener((PlayerInteractEvent.EntityInteract event) -> {
            if (!(event.getTarget() instanceof Mob mob) || !(mob instanceof Flicker || mob instanceof Blaze) || !mob.isAlive() || event.getEntity().isSpectator()) return;
            if (!interact(event.getEntity(), mob, event.getHand())) return;
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        });
        bus.addListener((EntityJoinLevelEvent event) -> {
            if (event.getLevel().isClientSide || !(event.getEntity() instanceof Mob mob)) return;
            Bond bond = Bond.of(mob);
            if (bond == null) return;
            Bond.apply(mob, bond);
            if (mob instanceof Blaze blaze) domesticate(blaze);
        });
        bus.addListener((LivingChangeTargetEvent event) -> {
            LivingEntity target = event.getNewAboutToBeSetTarget();
            if (target == null || !(event.getEntity() instanceof Mob mob)) return;
            // Golems go for everything that is a monster. A pet is only one if it attacks them.
            boolean harmless = mob instanceof AbstractGolem && target instanceof Mob pet && Bond.of(pet) != null && pet.getTarget() != mob;
            if (harmless || Bond.protects(mob, target)) event.setCanceled(true);
        });
        // Stray fireballs.
        bus.addListener((LivingIncomingDamageEvent event) -> {
            if (event.getSource().getEntity() instanceof Mob mob && mob != event.getEntity() && Bond.protects(mob, event.getEntity())) event.setCanceled(true);
        });
        // Pets stay in peaceful worlds, although blazes are monsters.
        bus.addListener((MobDespawnEvent event) -> {
            if (Bond.of(event.getEntity()) != null) event.setResult(MobDespawnEvent.Result.DENY);
        });
    }

    /** Runs on both sides. Returns whether the click meant something to the mob. */
    private static boolean interact(Player player, Mob mob, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        Bond bond = Bond.of(mob);
        boolean owned = bond != null && bond.owner().equals(player.getUUID());
        boolean doused = mob instanceof Flicker flicker && flicker.isDoused();
        if (stack.is(Items.WATER_BUCKET)) {
            if (doused || bond != null && !owned) return false;
            if (mob.level() instanceof ServerLevel level) {
                empty(player, hand, stack);
                if (mob instanceof Blaze blaze) shrink(level, blaze);
                else douse(level, (Flicker) mob);
            }
            return true;
        }
        if (stack.is(Items.LAVA_BUCKET)) {
            if (!(mob instanceof Flicker flicker) || !(owned || bond == null && doused)) return false;
            if (mob.level() instanceof ServerLevel level) {
                empty(player, hand, stack);
                feed(level, flicker, player);
            }
            return true;
        }
        if (!owned || hand != InteractionHand.MAIN_HAND || stack.is(Items.NAME_TAG) || stack.getItem() instanceof SpawnEggItem) return false;
        if (!mob.level().isClientSide) {
            Order order = player.isSecondaryUseActive() ? Order.WANDER : bond.order() == Order.FOLLOW ? Order.STAY : Order.FOLLOW;
            mob.getNavigation().stop();
            Bond.set(mob, bond.withOrder(order, mob.blockPosition()));
            player.displayClientMessage(Component.translatable("the_brine.order." + order.getSerializedName(), mob.getDisplayName()), true);
        }
        return true;
    }

    private static void empty(Player player, InteractionHand hand, ItemStack bucket) {
        player.setItemInHand(hand, ItemUtils.createFilledResult(bucket, player, new ItemStack(Items.BUCKET)));
    }

    private static void douse(ServerLevel level, Flicker flicker) {
        flicker.setDoused(true);
        burst(level, flicker, ParticleTypes.CLOUD, 12);
        burst(level, flicker, ParticleTypes.SPLASH, 20);
        flicker.playSound(SoundEvents.FIRE_EXTINGUISH, 0.7F, 1.2F);
    }

    private static void feed(ServerLevel level, Flicker flicker, Player player) {
        Bond bond = Bond.of(flicker);
        boolean tamed = bond == null;
        if (tamed) bond = new Bond(player.getUUID(), Order.FOLLOW, flicker.blockPosition(), 0);
        bond = bond.withLava(bond.lava() + 1);
        Bond.set(flicker, bond);
        flicker.setDoused(false);
        flicker.heal(LAVA_HEALING);
        flicker.playSound(SoundEvents.BUCKET_EMPTY_LAVA, 0.7F, 1.1F);
        flicker.playSound(Content.FLICKER_SHOOT.get(), 0.8F, 1.3F);
        burst(level, flicker, ParticleTypes.FLAME, 14);
        burst(level, flicker, ParticleTypes.LAVA, 4);
        if (tamed) burst(level, flicker, ParticleTypes.HEART, 7);
        if (bond.lava() >= LAVA_TO_MATURE) mature(level, flicker, player);
        else player.displayClientMessage(Component.translatable(tamed ? "the_brine.tamed" : "the_brine.fed", flicker.getDisplayName(), bond.lava(), LAVA_TO_MATURE), true);
    }

    private static void mature(ServerLevel level, Flicker flicker, Player player) {
        Bond bond = Bond.of(flicker);
        if (!EventHooks.canLivingConvert(flicker, EntityType.BLAZE, timer -> {
        })) return;
        Component name = flicker.getDisplayName();
        Blaze blaze = flicker.convertTo(EntityType.BLAZE, false);
        if (blaze == null) return;
        Bond.set(blaze, bond.withLava(0));
        domesticate(blaze);
        burst(level, blaze, ParticleTypes.FLAME, 40);
        burst(level, blaze, ParticleTypes.LAVA, 12);
        blaze.playSound(SoundEvents.FIRECHARGE_USE, 1, 0.8F);
        blaze.playSound(SoundEvents.BLAZE_AMBIENT, 1, 1);
        EventHooks.onLivingConvert(flicker, blaze);
        player.displayClientMessage(Component.translatable("the_brine.matured", name), true);
    }

    /** Turns a blaze back into a Flicker, still the same player's if it was tame. */
    @Nullable
    public static Flicker shrink(ServerLevel level, Blaze blaze) {
        Bond bond = Bond.of(blaze);
        if (!EventHooks.canLivingConvert(blaze, Content.FLICKER.get(), timer -> {
        })) return null;
        LivingEntity target = blaze.getTarget();
        Flicker flicker = blaze.convertTo(Content.FLICKER.get(), false);
        if (flicker == null) return null;
        if (bond != null) Bond.set(flicker, bond);
        flicker.setTarget(target);
        burst(level, flicker, ParticleTypes.CLOUD, 16);
        burst(level, flicker, ParticleTypes.LARGE_SMOKE, 16);
        flicker.playSound(SoundEvents.FIRE_EXTINGUISH, 0.7F, 0.9F);
        EventHooks.onLivingConvert(blaze, flicker);
        return flicker;
    }

    private static void burst(ServerLevel level, Mob mob, ParticleOptions particle, int count) {
        level.sendParticles(particle, mob.getX(), mob.getY(0.6), mob.getZ(), count, mob.getBbWidth() * 0.5, mob.getBbHeight() * 0.3, mob.getBbWidth() * 0.5, 0.03);
    }

    /** Gives a blaze the manners of a pet. */
    private static void domesticate(Blaze blaze) {
        if (blaze.goalSelector.getAvailableGoals().stream().anyMatch(goal -> goal.getGoal() instanceof StayGoal)) return;
        blaze.goalSelector.addGoal(1, new StayGoal(blaze));
        blaze.goalSelector.addGoal(5, new FollowOwnerGoal(blaze));
        blaze.targetSelector.removeAllGoals(goal -> true);
        blaze.targetSelector.addGoal(1, new DefendOwnerGoal(blaze));
        blaze.targetSelector.addGoal(2, new HurtByTargetGoal(blaze));
    }
}
