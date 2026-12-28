package io.github.ashrielv.thebrine.pet;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.Climate;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/** What a tame blaze has on its head, and the totem that turns it into a heart when it dies. */
public final class Outfit {
    private Outfit() {
    }

    static void listen(IEventBus bus) {
        // Last of all, as others may still save it.
        bus.addListener(EventPriority.LOWEST, (LivingDeathEvent event) -> {
            if (event.getEntity() instanceof Blaze blaze && blaze.level() instanceof ServerLevel level) leaveHeart(level, blaze);
        });
    }

    /** Whether it goes on a head, as a helmet, or as a hat for Curios. */
    public static boolean isHeadgear(ItemStack stack, LivingEntity wearer) {
        return isHelmet(stack, wearer) || stack.is(Content.HATS);
    }

    /** Whether players can put it where helmets go. */
    public static boolean isHelmet(ItemStack stack, LivingEntity wearer) {
        // Whoever has no hands puts everything else there, so this has to be the head for sure.
        return !stack.isEmpty() && (stack.getEquipmentSlot() == EquipmentSlot.HEAD || Equipable.get(stack) instanceof Equipable gear && gear.getEquipmentSlot() == EquipmentSlot.HEAD);
    }

    /** Whether something that it wears keeps the cold out. */
    public static boolean isWarm(LivingEntity mob) {
        for (ItemStack piece : mob.getArmorSlots()) if (!piece.isEmpty() && (piece.is(Content.KEEPS_WARM) || Climate.warms(piece, mob))) return true;
        return false;
    }

    /** Its owner clicks on it with this. Runs on both sides. Returns whether that had something to do with what it has on. */
    static boolean interact(Player player, Blaze blaze, InteractionHand hand, ItemStack stack) {
        if (stack.is(Items.TOTEM_OF_UNDYING)) {
            if (blaze.level() instanceof ServerLevel level) bless(level, player, blaze, stack);
            return true;
        }
        ItemStack worn = blaze.getItemBySlot(EquipmentSlot.HEAD);
        if (!worn.isEmpty() && stack.canPerformAction(ItemAbilities.SHEARS_REMOVE_ARMOR)) {
            if (EnchantmentHelper.has(worn, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE) && !player.isCreative()) return true;
            if (!blaze.level().isClientSide) {
                stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
                blaze.playSound(SoundEvents.ARMOR_UNEQUIP_WOLF);
                blaze.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                blaze.spawnAtLocation(worn, blaze.getBbHeight());
            }
            return true;
        }
        if (!isHeadgear(stack, blaze)) return false;
        if (blaze.level().isClientSide || ItemStack.isSameItemSameComponents(worn, stack)) return true;
        boolean silent = !isHelmet(stack, blaze);
        blaze.setItemSlot(EquipmentSlot.HEAD, stack.consumeAndReturn(1, player));
        blaze.setGuaranteedDrop(EquipmentSlot.HEAD);
        // The game knows what helmets sound like, but not hats.
        if (silent) blaze.playSound(SoundEvents.ARMOR_EQUIP_LEATHER.value());
        if (worn.isEmpty()) return true;
        if (player.getItemInHand(hand).isEmpty()) player.setItemInHand(hand, worn);
        else player.getInventory().placeItemBackInInventory(worn);
        return true;
    }

    private static void bless(ServerLevel level, Player player, Blaze blaze, ItemStack totem) {
        boolean already = isBlessed(blaze);
        player.displayClientMessage(Component.translatable(already ? "the_brine.totem.already" : "the_brine.totem", blaze.getDisplayName()), true);
        if (already) return;
        totem.consume(1, player);
        blaze.setData(Content.BLESSED, true);
        blaze.playSound(SoundEvents.TOTEM_USE, 0.35F, 1.4F);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, blaze.getX(), blaze.getY(0.6), blaze.getZ(), 24, 0.35, 0.5, 0.35, 0.15);
    }

    public static boolean isBlessed(Mob mob) {
        return mob.hasData(Content.BLESSED);
    }

    /** It is killed. With a totem all that is left of it is its heart, and whatever it wears is still in there. */
    private static boolean leaveHeart(ServerLevel level, Blaze blaze) {
        if (!isBlessed(blaze)) return false;
        blaze.removeData(Content.BLESSED);
        BrisingrHeart.leave(level, blaze);
        blaze.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        return true;
    }

    /** It is about to be gone without a death that the game would notice. */
    public static void perish(ServerLevel level, Blaze blaze) {
        if (!leaveHeart(level, blaze)) shed(blaze);
    }

    /** Lets go of everything, before it turns into something that has no use for it. */
    public static void shed(Mob mob) {
        ItemStack worn = mob.getItemBySlot(EquipmentSlot.HEAD);
        if (!worn.isEmpty()) mob.spawnAtLocation(worn);
        mob.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        if (mob.removeData(Content.BLESSED) != null) mob.spawnAtLocation(Items.TOTEM_OF_UNDYING);
    }
}
