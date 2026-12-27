package io.github.ashrielv.thebrine.pet;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.entity.Flicker;
import io.github.ashrielv.thebrine.kindle.Kindle;
import io.github.ashrielv.thebrine.metal.BoneBlaze;
import io.github.ashrielv.thebrine.metal.CopperBlaze;
import io.github.ashrielv.thebrine.metal.Glint;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.MetalBlaze;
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
import net.minecraft.world.item.BucketItem;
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

import java.util.Optional;

/**
 * Water puts a Flicker out, lava lights it again and wins it over, and enough lava makes a blaze of it.
 * A molten metal does all that lava does, and makes a blaze of that metal. A bath in it makes a Flicker of that metal.
 */
public final class Taming {
    /** Buckets of lava until a Flicker is a blaze, counting the one that lit it. */
    public static final int LAVA_TO_MATURE = 10;
    private static final float LAVA_HEALING = 10;

    private Taming() {
    }

    public static void listen(IEventBus bus) {
        bus.addListener((PlayerInteractEvent.EntityInteract event) -> {
            if (!(event.getTarget() instanceof Mob mob) || !(mob instanceof Flicker || mob instanceof Blaze || mob instanceof Kindle) || mob instanceof BoneBlaze || !mob.isAlive() || event.getEntity().isSpectator()) return;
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
        // Water turns a blaze into a Flicker. The owner of one that would drink it has to sneak for that.
        boolean drinks = mob instanceof CopperBlaze && (owned ? !stack.is(Items.WATER_BUCKET) || !player.isSecondaryUseActive() : bond == null && !stack.is(Items.WATER_BUCKET));
        if (drinks && ((CopperBlaze) mob).pour(player, hand)) return true;
        if (mob instanceof Kindle) return owned && !(stack.getItem() instanceof BucketItem) && command(player, mob, bond, hand, stack);
        if (stack.is(Items.WATER_BUCKET)) {
            if (doused || bond != null && !owned) return false;
            if (mob.level() instanceof ServerLevel level) {
                empty(player, hand, stack);
                if (mob instanceof Blaze blaze) shrink(level, blaze);
                else douse(level, (Flicker) mob);
            }
            return true;
        }
        Metal metal = Metal.in(stack);
        if (stack.is(Items.LAVA_BUCKET) || metal != null) {
            if (!(mob instanceof Flicker flicker) || !(owned || bond == null && doused)) return false;
            if (mob.level() instanceof ServerLevel level) {
                empty(player, hand, stack);
                // While it is out, one of copper forgets what it was made of.
                boolean plain = metal == null && doused && flicker.metal() == Metal.COPPER;
                feed(level, plain ? revert(level, flicker) : flicker, player, metal);
            }
            return true;
        }
        return owned && command(player, mob, bond, hand, stack);
    }

    /** Their owners tell them what to do with an empty hand, or anything that is of no use here. */
    private static boolean command(Player player, Mob mob, Bond bond, InteractionHand hand, ItemStack stack) {
        if (hand != InteractionHand.MAIN_HAND || stack.is(Items.NAME_TAG) || stack.getItem() instanceof SpawnEggItem) return false;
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

    /** @param metal what the bucket holds, or null for lava */
    private static void feed(ServerLevel level, Flicker flicker, Player player, @Nullable Metal metal) {
        Bond bond = Bond.of(flicker);
        boolean tamed = bond == null;
        if (tamed) bond = new Bond(player.getUUID(), Order.FOLLOW, flicker.blockPosition(), 0, Optional.empty());
        // One that burns with a metal gets warm from lava, but does not grow from it.
        boolean grows = metal != null || flicker.metal() == null;
        if (grows) bond = bond.fed(metal);
        Bond.set(flicker, bond);
        flicker.setDoused(false);
        flicker.onFed(metal);
        flicker.heal(LAVA_HEALING);
        flicker.playSound(SoundEvents.BUCKET_EMPTY_LAVA, 0.7F, 1.1F);
        flicker.playSound(Content.FLICKER_SHOOT.get(), 0.8F, 1.3F);
        burst(level, flicker, fire(metal), 14);
        burst(level, flicker, ParticleTypes.LAVA, 4);
        if (tamed) burst(level, flicker, ParticleTypes.HEART, 7);
        if (grows && bond.lava() >= LAVA_TO_MATURE) {
            mature(level, flicker, player, metal);
            return;
        }
        Component name = flicker.getDisplayName(), food = metal != null ? metal.molten() : Component.translatable("the_brine.molten.lava");
        String state = tamed ? "the_brine.tamed" : "the_brine.fed";
        player.displayClientMessage(grows ? Component.translatable(state, name, bond.lava(), LAVA_TO_MATURE, food)
                : Component.translatable(state + ".lava", name, flicker.metal().molten()), true);
    }

    /** Makes an ordinary Flicker of one that burnt with a metal. */
    private static Flicker revert(ServerLevel level, Flicker flicker) {
        if (!EventHooks.canLivingConvert(flicker, Content.FLICKER.get(), timer -> {
        })) return flicker;
        Bond bond = Bond.of(flicker);
        Flicker plain = flicker.convertTo(Content.FLICKER.get(), false);
        if (plain == null) return flicker;
        if (bond != null) Bond.set(plain, bond);
        EventHooks.onLivingConvert(flicker, plain);
        return plain;
    }

    private static ParticleOptions fire(@Nullable Metal metal) {
        return metal == null ? ParticleTypes.FLAME : Glint.flame(metal, 1);
    }

    private static void mature(ServerLevel level, Flicker flicker, Player player, @Nullable Metal metal) {
        Bond bond = Bond.of(flicker);
        EntityType<? extends Blaze> type = metal == null ? EntityType.BLAZE : Content.blaze(metal);
        if (!EventHooks.canLivingConvert(flicker, type, timer -> {
        })) return;
        Component name = flicker.getDisplayName();
        Blaze blaze = flicker.convertTo(type, false);
        if (blaze == null) return;
        Bond.set(blaze, bond.unfed());
        domesticate(blaze);
        burst(level, blaze, fire(metal), 40);
        burst(level, blaze, ParticleTypes.LAVA, 12);
        blaze.playSound(SoundEvents.FIRECHARGE_USE, 1, 0.8F);
        blaze.playSound(SoundEvents.BLAZE_AMBIENT, 1, 1);
        EventHooks.onLivingConvert(flicker, blaze);
        player.displayClientMessage(Component.translatable(metal == null ? "the_brine.matured" : "the_brine.matured.metal", name, metal == null ? "" : Component.translatable("the_brine.metal." + metal.getSerializedName())), true);
    }

    /** Turns a blaze back into a Flicker, still the same player's if it was tame. */
    @Nullable
    public static Flicker shrink(ServerLevel level, Blaze blaze) {
        Bond bond = Bond.of(blaze);
        EntityType<? extends Flicker> type = blaze instanceof MetalBlaze own ? Content.flicker(own.metal()) : Content.FLICKER.get();
        if (!EventHooks.canLivingConvert(blaze, type, timer -> {
        })) return null;
        LivingEntity target = blaze.getTarget();
        Flicker flicker = blaze.convertTo(type, false);
        if (flicker == null) return null;
        if (bond != null) Bond.set(flicker, bond);
        flicker.setTarget(target);
        burst(level, flicker, ParticleTypes.CLOUD, 16);
        burst(level, flicker, ParticleTypes.LARGE_SMOKE, 16);
        flicker.playSound(SoundEvents.FIRE_EXTINGUISH, 0.7F, 0.9F);
        EventHooks.onLivingConvert(blaze, flicker);
        return flicker;
    }

    /** A Flicker sits in a metal that is not its own. It takes on the color bit by bit, and then it is a Flicker of that metal. */
    public static void soak(ServerLevel level, Flicker flicker, Metal metal, boolean done) {
        burst(level, flicker, fire(metal), 2);
        if (flicker.tickCount % 12 == 0) flicker.playSound(SoundEvents.LAVA_POP, 0.6F, 0.8F + flicker.getRandom().nextFloat() * 0.5F);
        EntityType<? extends Flicker> type = Content.flicker(metal);
        if (!done || !EventHooks.canLivingConvert(flicker, type, timer -> {
        })) return;
        Bond bond = Bond.of(flicker);
        LivingEntity target = flicker.getTarget();
        boolean doused = flicker.isDoused();
        Flicker changed = flicker.convertTo(type, false);
        if (changed == null) return;
        if (bond != null) Bond.set(changed, bond);
        changed.setDoused(doused);
        changed.setTarget(target);
        burst(level, changed, fire(metal), 40);
        burst(level, changed, ParticleTypes.LAVA, 10);
        changed.playSound(SoundEvents.FIRECHARGE_USE, 0.8F, 1.3F);
        changed.playSound(Content.FLICKER_SHOOT.get(), 0.8F, 1.2F);
        EventHooks.onLivingConvert(flicker, changed);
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
