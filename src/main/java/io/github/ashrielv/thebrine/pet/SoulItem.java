package io.github.ashrielv.thebrine.pet;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** An item that somebody is in. */
public class SoulItem extends Item {
    public SoulItem(Properties properties) {
        super(properties);
    }

    /** Shows who it is. */
    public static void describe(ItemStack stack, Item.TooltipContext context, List<Component> lines) {
        Soul soul = stack.get(Content.SOUL.get());
        if (soul != null && context.registries() != null) lines.add(soul.name(context.registries()).copy().withStyle(ChatFormatting.GRAY));
    }

    /** Neither fire nor explosions nor a cactus destroy somebody's pet while it lies around. */
    public static boolean isVulnerable(ItemStack stack, DamageSource source) {
        return !stack.has(Content.SOUL.get()) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        describe(stack, context, lines);
    }

    @Override
    public boolean canBeHurtBy(ItemStack stack, DamageSource source) {
        return isVulnerable(stack, source) && super.canBeHurtBy(stack, source);
    }
}
