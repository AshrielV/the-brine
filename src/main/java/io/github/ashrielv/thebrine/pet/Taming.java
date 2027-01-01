package io.github.ashrielv.thebrine.pet;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.deck.CaptiveItem;
import io.github.ashrielv.thebrine.entity.Flicker;
import io.github.ashrielv.thebrine.kindle.Kindle;
import io.github.ashrielv.thebrine.metal.BoneBlaze;
import io.github.ashrielv.thebrine.metal.CopperBlaze;
import io.github.ashrielv.thebrine.metal.Glint;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.MetalBlaze;
import io.github.ashrielv.thebrine.metal.NickelBlaze;
import io.github.ashrielv.thebrine.pet.Bond.Order;
import net.minecraft.core.particles.ItemParticleOption;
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
import io.github.ashrielv.thebrine.metal.CopperMob;
import net.neoforged.neoforge.common.ItemAbilities;

/**
 * Water puts a Flicker out, lava lights it again and wins it over, and enough lava makes a blaze of it.
 * A molten metal does all that lava does, and makes a blaze of that metal. A bath in it makes a Flicker of that metal of an ordinary one,
 * and a bucket of it does the same with any that is out. Those of a metal also eat nuggets and ingots of it.
 */
public final class Taming {
    /** Buckets of lava until a Flicker is a blaze, counting the one that lit it. */
    public static final int LAVA_TO_MATURE = 10;
    private static final float LAVA_HEALING = 10;

    private Taming() {
    }

    public static void listen(IEventBus bus) {
        Outfit.listen(bus);
        bus.addListener((PlayerInteractEvent.EntityInteract event) -> {
            if (!(event.getTarget() instanceof Mob mob) || !mob.isAlive() || event.getEntity().isSpectator()) return;
            boolean caught = CaptiveItem.capture(event.getEntity(), mob, event.getHand(), event.getItemStack());
            if (!caught && !((mob instanceof Flicker || mob instanceof Blaze || mob instanceof Kindle) && interact(event.getEntity(), mob, event.getHand()))) return;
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
        if (bond == null && player.isCreative() && stack.is(Content.TAMES_AT_ONCE) && !(mob instanceof Kindle)) {
            if (mob.level() instanceof ServerLevel level) tame(level, mob, player, stack);
            return true;
        }
        if (PylonItem.capture(player, mob, hand, stack)) return true;
        // Nobody tells these what to do.
        if (mob instanceof BoneBlaze) return false;
        boolean owned = bond != null && bond.owner().equals(player.getUUID());
        boolean doused = mob instanceof Flicker flicker && flicker.isDoused();
        if (owned && mob instanceof NickelBlaze nickel && nickel.load(player, stack)) return true;
        if (owned && mob instanceof CopperMob copper && stack.is(Items.HONEYCOMB)) {
            if (mob.level() instanceof ServerLevel level) wax(level, mob, copper, player, stack);
            return true;
        }
        // Nothing to scrape off means that it is an order, as with anything else in the hand.
        if (owned && mob instanceof CopperMob copper && !copper.isStiff() && (copper.isWaxed() || copper.oxidation() > 0) && stack.canPerformAction(ItemAbilities.AXE_SCRAPE)) {
            if (mob.level() instanceof ServerLevel level) scrape(level, mob, copper, player, stack, hand);
            return true;
        }
        if (owned && nourish(player, mob, stack, hand)) return true;
        if (owned && mob instanceof Blaze blaze && Outfit.interact(player, blaze, hand, stack)) return true;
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
                // While it is out it takes on the fire of whatever lights it again. Lava only brings back its own.
                boolean turns = metal != null && doused && flicker.metal() != metal;
                feed(level, turns ? turn(level, flicker, metal) : flicker, player, metal);
            }
            return true;
        }
        return owned && command(player, mob, bond, hand, stack);
    }

    /** Skips the water and the lava. */
    private static void tame(ServerLevel level, Mob mob, Player player, ItemStack treat) {
        Bond.set(mob, new Bond(player.getUUID(), Order.FOLLOW, mob.blockPosition(), 0, Optional.empty()));
        if (mob instanceof Blaze blaze) domesticate(blaze);
        if (mob instanceof Flicker flicker) flicker.setDoused(false);
        mob.setTarget(null);
        mob.playSound(SoundEvents.GENERIC_EAT, 0.6F, 1.3F);
        burst(level, mob, new ItemParticleOption(ParticleTypes.ITEM, treat.copyWithCount(1)), 6);
        burst(level, mob, ParticleTypes.HEART, 7);
        player.displayClientMessage(Component.translatable("the_brine.tamed.at_once", mob.getDisplayName()), true);
    }

    /** As with a block of copper. Another honeycomb would be wasted on it. */
    private static void wax(ServerLevel level, Mob mob, CopperMob copper, Player player, ItemStack honeycomb) {
        if (copper.isStiff()) return;
        if (!copper.isWaxed()) {
            copper.wax(true);
            honeycomb.consume(1, player);
            mob.playSound(SoundEvents.HONEYCOMB_WAX_ON, 1, 1);
            burst(level, mob, ParticleTypes.WAX_ON, 20);
        }
        player.displayClientMessage(Component.translatable("the_brine.waxed", mob.getDisplayName()), true);
    }

    /** As with a block of copper again: the wax comes off first, then the green, bit by bit. */
    private static void scrape(ServerLevel level, Mob mob, CopperMob copper, Player player, ItemStack axe, InteractionHand hand) {
        boolean waxed = copper.isWaxed();
        copper.scrape();
        mob.playSound(waxed ? SoundEvents.AXE_WAX_OFF : SoundEvents.AXE_SCRAPE, 1, 1);
        burst(level, mob, waxed ? ParticleTypes.WAX_OFF : ParticleTypes.SCRAPE, 20);
        axe.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
    }

    /** One that grows or shrinks keeps its wax. */
    private static void keepWax(Mob before, Mob after) {
        if (before instanceof CopperMob old && after instanceof CopperMob copper) copper.wax(old.isWaxed());
    }

    /** Heals one with its own metal, bit by bit or all at once. Flickers grow from buckets, so those are not only medicine to them. */
    private static boolean nourish(Player player, Mob mob, ItemStack stack, InteractionHand hand) {
        Metal metal = mob instanceof MetalBlaze blaze ? blaze.metal() : mob instanceof Flicker flicker ? flicker.metal() : null;
        float healing = metal == null ? 0 : metal.healing(stack);
        boolean bucket = Metal.in(stack) != null, hurt = mob.getHealth() < mob.getMaxHealth();
        // One of copper that feels fine drinks it like anything else.
        if (healing <= 0 || bucket && (mob instanceof Flicker || mob instanceof CopperBlaze && !hurt)) return false;
        if (!hurt || !(mob.level() instanceof ServerLevel level)) return true;
        if (bucket) {
            empty(player, hand, stack);
            mob.playSound(SoundEvents.BUCKET_EMPTY_LAVA, 0.7F, 1.1F);
            burst(level, mob, ParticleTypes.LAVA, 4);
        } else {
            burst(level, mob, new ItemParticleOption(ParticleTypes.ITEM, stack.copyWithCount(1)), 6);
            mob.playSound(SoundEvents.GENERIC_EAT, 0.6F, 1.3F + mob.getRandom().nextFloat() * 0.2F);
            stack.consume(1, player);
        }
        mob.heal(healing);
        mob.playSound(SoundEvents.LAVA_POP, 0.8F, 1.2F);
        burst(level, mob, Glint.flame(metal, 1), bucket ? 24 : healing > 1 ? 12 : 4);
        return true;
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
        flicker.heal(metal == null ? LAVA_HEALING : flicker.getMaxHealth());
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

    /** Makes a Flicker of this metal of any other one. If something does not allow that it is still the same one. */
    private static Flicker turn(ServerLevel level, Flicker flicker, Metal metal) {
        EntityType<? extends Flicker> type = Content.flicker(metal);
        if (!EventHooks.canLivingConvert(flicker, type, timer -> {
        })) return flicker;
        Bond bond = Bond.of(flicker);
        LivingEntity target = flicker.getTarget();
        boolean doused = flicker.isDoused();
        Flicker changed = flicker.convertTo(type, false);
        if (changed == null) return flicker;
        if (bond != null) Bond.set(changed, bond);
        changed.setDoused(doused);
        changed.setTarget(target);
        burst(level, changed, fire(metal), 40);
        burst(level, changed, ParticleTypes.LAVA, 10);
        changed.playSound(SoundEvents.FIRECHARGE_USE, 0.8F, 1.3F);
        changed.playSound(Content.FLICKER_SHOOT.get(), 0.8F, 1.2F);
        EventHooks.onLivingConvert(flicker, changed);
        return changed;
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
        keepWax(flicker, blaze);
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
        Outfit.shed(blaze);
        Flicker flicker = blaze.convertTo(type, false);
        if (flicker == null) return null;
        if (bond != null) Bond.set(flicker, bond);
        keepWax(blaze, flicker);
        flicker.setTarget(target);
        burst(level, flicker, ParticleTypes.CLOUD, 16);
        burst(level, flicker, ParticleTypes.LARGE_SMOKE, 16);
        flicker.playSound(SoundEvents.FIRE_EXTINGUISH, 0.7F, 0.9F);
        EventHooks.onLivingConvert(blaze, flicker);
        return flicker;
    }

    /**
     * An ordinary Flicker sits in a metal. It takes on the color bit by bit, and then it is a Flicker of that metal. One that is out burns again
     * after that, in lava as well, but that does not make it anybody's pet.
     *
     * @param metal what it takes on, or null if it stays what it is
     */
    public static void soak(ServerLevel level, Flicker flicker, @Nullable Metal metal, boolean done) {
        burst(level, flicker, fire(metal == null ? flicker.metal() : metal), 2);
        if (flicker.tickCount % 12 == 0) flicker.playSound(SoundEvents.LAVA_POP, 0.6F, 0.8F + flicker.getRandom().nextFloat() * 0.5F);
        if (!done) return;
        Flicker now = metal == null ? flicker : turn(level, flicker, metal);
        if (!now.isDoused()) return;
        now.setDoused(false);
        burst(level, now, fire(now.metal()), 14);
        burst(level, now, ParticleTypes.LAVA, 4);
        if (now == flicker) now.playSound(Content.FLICKER_SHOOT.get(), 0.8F, 1.3F);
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
